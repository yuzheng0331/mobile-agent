package dev.phoneagent.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import dev.phoneagent.core.run.Instance
import dev.phoneagent.core.run.InstanceCatalog

/** Enumerates runnable instances of a package across system profiles via [LauncherApps]. */
class LauncherAppsCatalog(context: Context) : InstanceCatalog {
    private val appContext = context.applicationContext ?: context

    override fun list(packageName: String): List<Instance> {
        val launcherApps = appContext.getSystemService(LauncherApps::class.java) ?: return emptyList()
        val userManager = appContext.getSystemService(UserManager::class.java) ?: return emptyList()
        val myUser = Process.myUserHandle()

        val entries = mutableListOf<Entry>()
        var lastError: Throwable? = null
        for (profile in launcherApps.profiles) {
            val clone = profile != myUser
            val serial = userSerial(userManager, profile, clone) ?: continue
            val activities = runCatching { launcherApps.getActivityList(packageName, profile) }
                .onFailure { e ->
                    lastError = e
                    Log.w(TAG, "instances: getActivityList failed for $packageName", e)
                }
                .getOrNull()
                ?.map { it.componentName.className }
                ?.distinct()
                ?.sorted()
                .orEmpty()
            if (activities.isEmpty()) continue
            entries += Entry(clone = clone, userSerial = serial, activities = activities)
        }
        if (entries.isEmpty()) lastError?.let { throw it }

        val ordered = entries.sortedWith(compareBy<Entry>({ it.clone }, { it.userSerial }))
        val mainTotal = ordered.filter { !it.clone }.sumOf { it.activities.size }
        val cloneTotal = ordered.filter { it.clone }.sumOf { it.activities.size }
        var mainIndex = 0
        var cloneIndex = 0

        return buildList {
            for (entry in ordered) {
                for (className in entry.activities) {
                    val id = if (!entry.clone && entry.activities.size == 1) {
                        "main"
                    } else {
                        "u${entry.userSerial}/$className"
                    }
                    val label = if (!entry.clone) {
                        mainIndex++
                        if (mainTotal == 1) "本体" else "本体 $mainIndex"
                    } else {
                        cloneIndex++
                        if (cloneTotal == 1) "分身" else "分身 $cloneIndex"
                    }
                    add(
                        Instance(
                            id = id,
                            label = label,
                            userSerial = entry.userSerial,
                            clone = entry.clone,
                            activity = className,
                        ),
                    )
                }
            }
        }
    }

    private data class Entry(val clone: Boolean, val userSerial: Long, val activities: List<String>)

    companion object {
        private const val TAG = "PhoneAgent"

        internal fun userSerial(userManager: UserManager, profile: UserHandle, clone: Boolean): Long? {
            if (!clone) return 0L
            return userManager.getSerialNumberForUser(profile).takeIf { it >= 0L }
        }

        internal fun resolveProfile(context: Context, instance: Instance): UserHandle? {
            val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return null
            val userManager = context.getSystemService(UserManager::class.java) ?: return null
            val myUser = Process.myUserHandle()
            val matched = runCatching { launcherApps.profiles }.getOrNull()?.firstOrNull { profile ->
                val clone = profile != myUser
                clone == instance.clone && userSerial(userManager, profile, clone) == instance.userSerial
            }
            if (matched != null) return matched
            if (!instance.clone && instance.userSerial == 0L) return myUser
            val bySerial = runCatching { userManager.getUserForSerialNumber(instance.userSerial) }.getOrNull()
            return bySerial?.takeIf { (it != myUser) == instance.clone }
        }

        internal fun resolveComponent(
            launcherApps: LauncherApps,
            pkg: String,
            instance: Instance,
            profile: UserHandle,
        ): ComponentName? {
            instance.activity?.takeIf(String::isNotBlank)?.let { return ComponentName(pkg, it) }
            return runCatching { launcherApps.getActivityList(pkg, profile) }.getOrNull()
                ?.map { it.componentName }
                ?.sortedBy { it.className }
                ?.firstOrNull()
        }
    }
}
