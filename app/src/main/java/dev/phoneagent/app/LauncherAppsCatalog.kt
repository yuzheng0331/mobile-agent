package dev.phoneagent.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import android.os.Build
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import dev.phoneagent.core.run.Instance
import dev.phoneagent.core.run.InstanceCatalog
import dev.phoneagent.app.shell.Shell

/** Enumerates runnable instances of a package across system profiles via [LauncherApps]. */
class LauncherAppsCatalog(context: Context) : InstanceCatalog {
    private val appContext = context.applicationContext ?: context

    override fun list(packageName: String): List<Instance> {
        val launcherApps = appContext.getSystemService(LauncherApps::class.java) ?: return emptyList()
        val userManager = appContext.getSystemService(UserManager::class.java) ?: return emptyList()
        val myUser = Process.myUserHandle()

        val entries = mutableListOf<Entry>()
        var lastError: Throwable? = null
        val visible = (runCatching { launcherApps.profiles }.getOrDefault(emptyList()) +
            runCatching { userManager.userProfiles }.getOrDefault(emptyList()) + myUser).distinct()
        val shellUsers = runCatching { Shell.cloneServer()?.listUsers()?.let(CloneUsers::parse) }.getOrNull().orEmpty()
        // AOSP UserHandle.hashCode() is its user ID; getIdentifier() is hidden from the public SDK.
        val users = CloneUsers.merge(shellUsers + visible.map { profile ->
                val type = if (Build.VERSION.SDK_INT >= 35) {
                    runCatching { launcherApps.getLauncherUserInfo(profile)?.userType }.getOrNull().orEmpty()
                } else "" // On Android 14 and earlier the shell user list supplies user types when available.
                CloneUsers.User(profile.hashCode(), type = type)
            })
        val cloneIds = CloneUsers.discover(Build.MANUFACTURER, Build.BRAND, users).ifEmpty {
            if (shellUsers.isEmpty()) CloneUsers.discover(Build.MANUFACTURER, Build.BRAND, emptyList()) else emptyList()
        }
        val profiles = (visible + cloneIds.map { UserHandle.getUserHandleForUid(it * 100_000) }).distinct()
        for (profile in profiles) {
            val clone = profile != myUser
            if (clone && profile.hashCode() !in cloneIds) continue
            val serial = userSerial(userManager, profile, clone) ?: -1L
            val activities = runCatching { launcherApps.getActivityList(packageName, profile) }
                .onFailure { e ->
                    lastError = e
                    Log.w(TAG, "instances: getActivityList failed for $packageName", e)
                }
                .getOrNull()
                ?.map { it.componentName.className }
                ?.distinct()
                ?.sorted()
                .orEmpty().ifEmpty {
                    // OEMs may hide clone launchers from LauncherApps; the shell still starts the explicit component.
                    if (clone) listOfNotNull(appContext.packageManager.getLaunchIntentForPackage(packageName)?.component?.className)
                    else emptyList()
                }
            if (activities.isEmpty()) continue
            entries += Entry(clone = clone, userSerial = serial, userId = profile.hashCode(), activities = activities)
        }
        if (entries.isEmpty()) lastError?.let { throw it }

        val ordered = entries.sortedWith(compareBy<Entry>({ it.clone }, { cloneIds.indexOf(it.userId) }, { it.userSerial }))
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
                        "u${if (entry.userSerial >= 0) entry.userSerial.toString() else "id${entry.userId}"}/$className"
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
                            userId = entry.userId,
                        ),
                    )
                }
            }
        }
    }

    private data class Entry(val clone: Boolean, val userSerial: Long, val userId: Int, val activities: List<String>)

    companion object {
        private const val TAG = "PhoneAgent"

        internal fun userSerial(userManager: UserManager, profile: UserHandle, clone: Boolean): Long? {
            if (!clone) return 0L
            return runCatching { userManager.getSerialNumberForUser(profile) }.getOrNull()?.takeIf { it >= 0L }
        }

        internal fun resolveProfile(context: Context, instance: Instance): UserHandle? {
            instance.userId?.let { return UserHandle.getUserHandleForUid(it * 100_000) }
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
