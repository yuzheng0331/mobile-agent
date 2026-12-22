package dev.phoneagent.app.shell

import android.annotation.TargetApi
import android.content.AttributionSource
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplayConfig
import android.media.ImageReader
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.Process
import dev.phoneagent.app.Background
import dev.phoneagent.app.CloneUsers
import java.lang.reflect.Proxy
import kotlin.system.exitProcess

/**
 * The background mode's shell server: runs as the shell user and does the few things an app may not,
 * that is create a virtual display, start apps on it and send it a key (docs/virtual-display-experiments.md).
 * app_process starts it from our APK: over adb for now (tools/probe/shell_start.sh), later from Shizuku or
 * our own wireless-debugging starter. It hands its binder to the app through [ShellProvider], serves only
 * that app's uid, and exits when the app dies, which removes its displays and closes the apps on them.
 */
@TargetApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE) // the display flags the experiment needs are Android 14's
object ShellServer {
    @JvmStatic
    fun main(args: Array<String>) {
        Looper.prepareMainLooper()
        val server = Server()
        val reply = attach(server)
        server.appUid = reply.getInt(ShellProvider.UID)
        server.attached.countDown()
        reply.getBinder(ShellProvider.APP)!!.linkToDeath({ exitProcess(0) }, 0)
        println("Phone Agent shell server attached to uid ${server.appUid}")
        Looper.loop()
    }

    /** Calls our ShellProvider as the shell user, the way Shizuku hands out its binder. */
    private fun attach(server: IBinder): Bundle {
        val activityManager = Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null)!!
        val token = Binder()
        val holder = activityManager.javaClass
            .getMethod("getContentProviderExternal", String::class.java, Int::class.javaPrimitiveType, IBinder::class.java, String::class.java)
            .invoke(activityManager, ShellProvider.AUTHORITY, 0, token, null) ?: error("Phone Agent is not installed")
        try {
            val provider = holder.javaClass.getField("provider").get(holder)!!
            val source = AttributionSource.Builder(Process.myUid()).setPackageName(SHELL_PACKAGE).build()
            return provider.javaClass
                .getMethod("call", AttributionSource::class.java, String::class.java, String::class.java, String::class.java, Bundle::class.java)
                .invoke(provider, source, ShellProvider.AUTHORITY, ShellProvider.ATTACH, null, Bundle().apply { putBinder(ShellProvider.SHELL, server) }) as Bundle?
                ?: error("Phone Agent refused the shell server")
        } finally {
            activityManager.javaClass.getMethod("removeContentProviderExternal", String::class.java, IBinder::class.java)
                .invoke(activityManager, ShellProvider.AUTHORITY, token)
        }
    }

    private class Server : IShell.Stub() {
        @Volatile var appUid = -1
        // The app may call as soon as it has our binder (it asks for the role right away), before attach has
        // returned its uid to us: such a call waits for it instead of being refused.
        val attached = java.util.concurrent.CountDownLatch(1)
        private val main = Handler(Looper.getMainLooper())
        private val displays = HashMap<Int, Pair<ImageReader, Any>>()

        private val displayManager: Any by lazy {
            val service = Class.forName("android.os.ServiceManager").getMethod("getService", String::class.java)
                .invoke(null, Context.DISPLAY_SERVICE) as IBinder
            Class.forName("android.hardware.display.IDisplayManager\$Stub").getMethod("asInterface", IBinder::class.java).invoke(null, service)!!
        }

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            attached.await(ATTACH_WAIT_S, java.util.concurrent.TimeUnit.SECONDS)
            if (Binder.getCallingUid() != appUid) throw SecurityException("only Phone Agent may use its shell server")
            return super.onTransact(code, data, reply, flags)
        }

        @Synchronized
        override fun createDisplay(width: Int, height: Int, densityDpi: Int): Int {
            // Our own surface, drained as frames come: nobody reads it, the app takes screenshots through accessibility.
            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            reader.setOnImageAvailableListener({ it.acquireLatestImage()?.close() }, main)
            val config = VirtualDisplayConfig.Builder("phone-agent", width, height, densityDpi)
                .setFlags(FLAGS.fold(0) { all, name -> all or DisplayManager::class.java.getField("VIRTUAL_DISPLAY_FLAG_$name").getInt(null) })
                .setSurface(reader.surface)
                .build()
            // The system keeps the display while this binder lives: with this process, at the latest.
            val token = Binder()
            val callbackType = Class.forName("android.hardware.display.IVirtualDisplayCallback")
            val callback = Proxy.newProxyInstance(callbackType.classLoader, arrayOf(callbackType)) { _, method, args ->
                when {
                    method.declaringClass == Any::class.java -> method.invoke(token, *args.orEmpty())
                    method.name == "asBinder" -> token
                    else -> null
                }
            }
            val id = displayManager.javaClass.methods.first { it.name == "createVirtualDisplay" && it.parameterCount == 4 }
                .invoke(displayManager, config, callback, null, SHELL_PACKAGE) as Int
            displays[id] = reader to callback
            return id
        }

        @Synchronized
        override fun releaseDisplay(displayId: Int) {
            val (reader, callback) = displays.remove(displayId) ?: return
            displayManager.javaClass.methods.first { it.name == "releaseVirtualDisplay" }.invoke(displayManager, callback)
            reader.close()
        }

        override fun start(component: String, displayId: Int): Boolean =
            COMPONENT.matches(component) && ours(displayId) && run("am", "start", "--display", "$displayId", "-n", component)

        override fun key(displayId: Int, keyCode: Int): Boolean =
            ours(displayId) && run("input", "-d", "$displayId", "keyevent", "$keyCode")

        // The role is meant for companion device apps: the qualification check is lifted for this one call only.
        override fun grantRole(): Boolean {
            if (!run("cmd", "role", "set-bypassing-role-qualification", "true")) return false
            try {
                return run("cmd", "role", "add-role-holder", Background.ROLE, PACKAGE)
            } finally {
                run("cmd", "role", "set-bypassing-role-qualification", "false")
            }
        }

        override fun forceStop(packageName: String): Boolean =
            PACKAGE_NAME.matches(packageName) && packageName != PACKAGE && run("am", "force-stop", packageName)

        override fun protocolVersion() = 2

        override fun listUsers(): String {
            val verbose = command("cmd", "user", "list", "-v")
            return if (verbose.first && CloneUsers.parse(verbose.second).isNotEmpty()) verbose.second
            else command("pm", "list", "users").let { if (it.first) it.second else "" }
        }

        private fun isClone(userId: Int): Boolean = userId in CloneUsers.discover(
            Build.MANUFACTURER, Build.BRAND, CloneUsers.parse(listUsers()), allowGuess = false,
        )

        override fun startAsUser(component: String, userId: Int, allowedPackages: Array<out String>, url: String?): Boolean {
            if (!CloneUsers.canStart(component, userId, allowedPackages.asList(),
                    CloneUsers.discover(Build.MANUFACTURER, Build.BRAND, CloneUsers.parse(listUsers()), allowGuess = false))) return false
            if (url == null) return run("am", "start", "--user", "$userId", "-n", component)
            if (!CloneUsers.validUrl(url)) return false
            val pkg = component.substringBefore('/')
            val resolved = command("cmd", "package", "resolve-activity", "--brief", "--user", "$userId",
                "-a", "android.intent.action.VIEW", "-d", url, "-p", pkg)
            if (!resolved.first) return false
            val target = resolved.second.lineSequence().map(String::trim)
                .firstOrNull { COMPONENT.matches(it) && it.substringBefore('/') == pkg } ?: return false
            return run("am", "start", "--user", "$userId", "-a", "android.intent.action.VIEW", "-d", url, "-n", target)
        }

        @Synchronized
        override fun ensureCloneAccessibility(userId: Int): String {
            if (!isClone(userId)) return "NOT_CLONE_USER"
            return try {
                // Already installed is harmless; the subsequent settings read/write determines success.
                run("pm", "install-existing", "--user", "$userId", PACKAGE)
                val read = command("settings", "--user", "$userId", "get", "secure", "enabled_accessibility_services")
                if (!read.first) return "READ_SERVICES_FAILED"
                val services = CloneUsers.accessibilityServices(read.second, SERVICE)
                if (!run("settings", "--user", "$userId", "put", "secure", "enabled_accessibility_services", services)) return "WRITE_SERVICES_FAILED"
                if (!run("settings", "--user", "$userId", "put", "secure", "accessibility_enabled", "1")) return "ENABLE_FAILED"
                val checked = command("settings", "--user", "$userId", "get", "secure", "enabled_accessibility_services")
                val enabled = command("settings", "--user", "$userId", "get", "secure", "accessibility_enabled")
                if (checked.first && SERVICE in checked.second.trim().split(':') && enabled.first && enabled.second.trim() == "1") ""
                else "VERIFY_FAILED"
            } catch (e: Exception) {
                println("clone accessibility failed: $e")
                "COMMAND_FAILED"
            }
        }

        // Only on displays this server made: never the user's main display.
        @Synchronized
        private fun ours(displayId: Int) = displayId in displays || Background.owns(displayId)   // 角色模式自建屏也可用（2026-12-18）

        private fun run(vararg command: String): Boolean = command(*command).first

        private fun command(vararg command: String): Pair<Boolean, String> {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val output = StringBuilder()
            val drain = Thread { process.inputStream.bufferedReader().use { output.append(it.readText()) } }.apply { isDaemon = true; start() }
            if (!process.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly()
                drain.join(1_000)
                println("command timed out: ${command.joinToString(" ")}")
                return false to ""
            }
            drain.join(1_000)
            val result = output.toString()
            val ok = process.exitValue() == 0 && !Regex("(?im)^(Error|Failure|Exception|SecurityException)").containsMatchIn(result)
            if (!ok) println("failed (${process.exitValue()}): ${command.joinToString(" ")}\n$result")
            return ok to result
        }
    }

    private const val SERVICE = "dev.phoneagent.app/dev.phoneagent.app.AgentService"
    private const val SHELL_PACKAGE = "com.android.shell"
    private const val ATTACH_WAIT_S = 5L
    private const val PACKAGE = "dev.phoneagent.app"
    private val PACKAGE_NAME = Regex("[\\w.]+")
    private val COMPONENT = Regex("[\\w.]+/[\\w.$]+")

    // What docs/virtual-display-experiments.md settled on: scrcpy's --new-display set, plus STEAL_TOP_FOCUS_DISABLED
    // so typing on the main display keeps working; ALWAYS_UNLOCKED lets runs go on while the phone is locked.
    private val FLAGS = listOf(
        "PUBLIC", "OWN_CONTENT_ONLY", "SUPPORTS_TOUCH", "ROTATES_WITH_CONTENT", "DESTROY_CONTENT_ON_REMOVAL", "TRUSTED",
        "OWN_DISPLAY_GROUP", "ALWAYS_UNLOCKED", "TOUCH_FEEDBACK_DISABLED", "OWN_FOCUS", "DEVICE_DISPLAY_GROUP", "STEAL_TOP_FOCUS_DISABLED",
    )
}
