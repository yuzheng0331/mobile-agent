package dev.phoneagent.app

import android.accessibilityservice.AccessibilityService
import android.view.inputmethod.InputMethodManager
import android.provider.Settings
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.accessibilityservice.GestureDescription
import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserHandle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.TextView
import dev.phoneagent.core.run.awaitLaunchReady
import dev.phoneagent.core.run.clickWithAncestorFallback
import dev.phoneagent.core.run.isLaunchReady
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Instance
import dev.phoneagent.core.run.Target
import dev.phoneagent.core.ocr.PpOcr
import dev.phoneagent.core.run.Pixels
import dev.phoneagent.core.run.TextRecognizer
import dev.phoneagent.core.run.UiNode
import dev.phoneagent.app.shell.AdbLauncher
import dev.phoneagent.app.shell.Shell
import java.util.IdentityHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * The accessibility service, and the [Device] the runner drives. Reads the window
 * trees into [UiNode]s, acts through node actions (falling back to a gesture at the
 * node's centre) and reports when the UI has settled. Blocking calls must come from
 * a worker thread; events arrive on the main thread.
 */
class AgentService : AccessibilityService(), Device {
    // 防风控：落点/按压时长/滑动速度带随机抖动（synthetic gesture 的 pressure/size 改不了）
    private val jitterRnd = java.util.Random()


    @Volatile private var lastChangeAt = 0L
    private val mainHandler = Handler(Looper.getMainLooper())

    // OCR: loaded once per process, only by runs whose pack needs it. Recognition on the GPU (about
    // 3x faster, same readings), or LiteRT's CPU when the GPU refuses it; detection on the CPU.
    private val ocr by lazy {
        val start = SystemClock.uptimeMillis()
        val models = LiteRtModels(this)
        Log.i("PhoneAgent", "OCR 识别用 ${models.accelerator}，加载 ${SystemClock.uptimeMillis() - start} ms")
        PpOcr(models, assets.open("ocr/dict.txt").bufferedReader().readLines(), LiteRtModels.CONFIG)
    }
    private val ocrReader = object : TextRecognizer {
        // Sizes, counts and times only, never the text.
        override fun recognize(pixels: Pixels, region: Box?) = ocr.recognize(pixels, region).also {
            val area = region?.let { r -> "${r.right - r.left}x${r.bottom - r.top}" } ?: "整屏"
            Log.i("PhoneAgent", "OCR $area：${it.size} 框（${ocr.timings}）")
        }
        override fun readLine(pixels: Pixels, region: Box) = ocr.readLine(pixels, region)
    }
    @Volatile private var recognizer: TextRecognizer? = null

    /**
     * Turns OCR on for the next run (or off). On, it loads and warms up the models in the
     * background, so that cost overlaps launching the target app instead of the first OCR step.
     */
    fun useOcr(on: Boolean) {
        recognizer = if (on) ocrReader else null
        // The full display, as screenshots are (displayMetrics leaves out the navigation bar): a warm-up at
        // another size would leave the first whole-screen OCR to set up its own.
        if (on) Thread { getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds.let { ocr.warmUp(it.width(), it.height()) } }.start()
    }
    private val toasts = ArrayDeque<Pair<Long, String>>()

    // Nodes of the last capture, to act on the real node behind a target.
    @Volatile private var lastNodes: Map<UiNode, AccessibilityNodeInfo> = emptyMap()
    @Volatile private var lastDisplayId = 0
    private val windowActivities = java.util.concurrent.ConcurrentHashMap<Int, Pair<String, String>>()

    /**
     * The display runs act on: 0, or background mode's virtual display ([Shell]). Reading, screenshots and
     * gestures already go by display; launching and back go through the shell server there.
     */
    @Volatile var display = 0

    /**
     * How far the virtual display's content sits below the main display's top: the main status bar, which a
     * virtual display lacks (vivo draws none there, even with system decorations). The virtual display is made
     * that much shorter, and what we read of it is moved down by this and what we press moved up, so packs
     * see the same coordinates as on the main display (WeChat: title, list and tabs all line up).
     */
    @Volatile var displayTop = 0

    // The shift for what was read from / is done on a display.
    private fun shift(displayId: Int) = if (displayId != 0 && displayId == display) displayTop else 0

    override fun onServiceConnected() {
        instance = this
        onStateChange?.invoke()
        running(this, true)
        // A run cut short (crash, killed) may have left our input method selected: give the keyboard back.
        useFastCores(false)
        // At boot and after an update. Without the role, start the shell server over wireless debugging: it gives
        // the role back as it attaches. If that can't happen now (no Wi-Fi, not paired), a lost role is worth a word.
        if (Background.wanted(this) && !Background.hasRole(this)) Thread {
            // 无线调试关着时别自己去开（ColorOS 会弹「允许通过此网络进行无线调试吗」）——等用户点「去开无线调试」。
            val wifiDebugOn = Settings.Global.getInt(contentResolver, "adb_wifi_enabled", 0) == 1
            if (wifiDebugOn && !AdbLauncher.start(this) && Background.lostRole(this)) {
                showHint("妄想天使后援会-应援绳网：后台运行的授权没了（${AdbLauncher.problem}）。解决后再跑后台任务会自动恢复，在这之前任务在前台跑")
                mainHandler.postDelayed({ hideHint() }, ROLE_HINT_MS)
            }
        }.start()
    }

    /**
     * On: selects [AgentIme] so this process gets all cores while the target app is in front,
     * remembering the user's keyboard first (persisted, so a crash can still restore it). Off:
     * switches back to that keyboard. False when it couldn't, e.g. the user hasn't enabled
     * our input method in the system settings; the run then goes on, only slower.
     */
    fun useFastCores(on: Boolean): Boolean {
        val saved = getSharedPreferences(KEYBOARD_PREFS, MODE_PRIVATE)
        val ours = ComponentName(this, AgentIme::class.java).flattenToShortString()
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        if (!on) {
            val previous = saved.getString(PREVIOUS_KEYBOARD, null) ?: return true
            if (current == ours && !softKeyboardController.switchToInputMethod(previous)) return false
            saved.edit().remove(PREVIOUS_KEYBOARD).apply()
            return true
        }
        if (current == ours) return true
        if (!isEnabledInputMethod(ours)) return false
        saved.edit().putString(PREVIOUS_KEYBOARD, current).commit()
        return softKeyboardController.switchToInputMethod(ours)
    }

    private fun isEnabledInputMethod(id: String) =
        getSystemService(InputMethodManager::class.java).enabledInputMethodList.any { it.id == id }

    // Only a proper unbind gets here (the user turning the service off); a killed process never does.
    override fun onUnbind(intent: Intent?): Boolean {
        running(this, false)
        onStateChange?.invoke()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        onStateChange?.invoke()
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            val name = event.className?.toString()
            if (pkg != null && name != null) windowActivities[event.windowId] = pkg to name
        }
        if (event.packageName == packageName) return
        when (event.eventType) {
            // Not tied to the run's display: a toast from an app on the virtual display doesn't come with its id.
            AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED ->
                if (event.className?.contains("Toast") == true) {
                    synchronized(toasts) { toasts.addLast(SystemClock.uptimeMillis() to event.text.joinToString(" ")) }
                }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED,
            -> {
                // In background mode the user is busy on the main display: only the run's display says when the UI has settled.
                if (display != 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && event.displayId != display) return
                lastChangeAt = SystemClock.uptimeMillis()
            }
        }
    }

    // ---- Device

    override fun nowMs(): Long = SystemClock.uptimeMillis()

    /** Debug only: what a finder would see right now (counts and labels, no screenshots). */
    fun debugFrameSummary(): String {
        val frame = capture(0)
        val nodes = frame.nodes().toList()
        val labels = nodes.mapNotNull { it.text ?: it.desc }.take(30)
        return "pkg=${frame.packageName} nodes=${nodes.size} labels=$labels"
    }

    override fun capture(): Frame = capture(display)

    /** 服务是否还在提供窗口信息；false 通常是系统把它标记成 crashed，需要用户重新开关一次无障碍。 */
    /** 最近几帧的节点映射：Runner 手里的 UiNode 来自更早的帧，跨帧查询才点得到。 */
    private val lastNodesHistory = ArrayDeque<IdentityHashMap<UiNode, AccessibilityNodeInfo>>()

    /** 调试用：当前窗口列表摘要（包名:类型），用于判断插件窗口是否进得来。 */
    /**
     * 活动窗口的包名；活动窗口 root 为 null（插件式弹窗常见）时，退回到窗口列表里最上面那个有 root 的包。
     * null 只代表"这一帧读不到"，不代表走错 App。
     */
    private fun topRootPackage(): String? {
        rootInActiveWindow?.packageName?.toString()?.let { return it }
        val wins = windowsOnAllDisplays?.get(0) ?: return null
        return wins.firstNotNullOfOrNull { w -> runCatching { w.root?.packageName?.toString() }.getOrNull() }
    }

    /** 把 Runner 的诊断行写进 files/runner-debug.txt（只用于真机排查）。 */
    override fun debugLog(line: String) {
        runCatching {
            val f = java.io.File(filesDir, "runner-debug.txt")
            if (f.length() > 256 * 1024) f.delete()
            f.appendText(line + "\n")
        }
    }

    fun windowSummary(displayId: Int = 0): String {
        val wins = windowsOnAllDisplays?.get(displayId) ?: return "wins=null"
        val items = wins.joinToString(", ") { w ->
            val pkg = runCatching { w.root?.packageName?.toString() }.getOrNull() ?: "-"
            "$pkg:${w.type}"
        }
        return "wins=${wins.size} [$items]"
    }

    fun healthy(displayId: Int = 0): Boolean = windowsOnAllDisplays?.get(displayId) != null

    override fun capture(displayId: Int): Frame = try {
        captureUnguarded(displayId)
    } catch (t: Throwable) {
        // 任何节点级异常都不许把服务带崩：崩一次之后系统就不再供给窗口，整轮都会假失败。
        Log.e("PhoneAgent", "capture crashed: ${t.javaClass.simpleName}: ${t.message}")
        Frame(packageName = null, tree = UiNode(children = emptyList()), toasts = emptyList())
    }

    private fun captureUnguarded(displayId: Int): Frame {
        val nodes = IdentityHashMap<UiNode, AccessibilityNodeInfo>()
        var roots = (windowsOnAllDisplays[displayId] ?: emptyList())
            .mapNotNull { it.root }
            .filter { it.packageName != packageName }
        // windowsOnAllDisplays 只在服务收到窗口事件后更新，插件窗口（如小X的 stub）有时拿不到。
        // 列表为空时退一步用当前活动窗口，仍然排除本进程。
        var via = "windows"
        if (roots.isEmpty() && displayId == 0) {
            val active = rootInActiveWindow
            if (active != null && active.packageName != packageName) {
                roots = listOf(active); via = "activeRoot"
            }
        }
        Log.i("PhoneAgent", "capture display=$displayId via=$via wins=${windowsOnAllDisplays[displayId]?.size ?: -1} roots=${roots.size}")
        val tree = UiNode(children = roots.map { convert(it, nodes, shift(displayId)) })
        lastNodesHistory.addLast(nodes)
        while (lastNodesHistory.size > 4) lastNodesHistory.removeFirst()
        lastNodes = nodes
        lastDisplayId = displayId
        val since = nowMs() - TOAST_WINDOW_MS
        val recent = synchronized(toasts) {
            while (toasts.isNotEmpty() && toasts.first().first < since) toasts.removeFirst()
            toasts.map { it.second }
        }
        // displayMetrics is the main display's, which is also the coordinate space `bounds` are
        // reported in (shift() already moves the virtual display's into it): `at` anchors to this.
        val metrics = resources.displayMetrics
        val activeWindow = windowsOnAllDisplays[displayId]?.firstOrNull {
            if (displayId == 0) it.isActive else it.type == AccessibilityWindowInfo.TYPE_APPLICATION
        }
        val activity = activeWindow?.let { window ->
            windowActivities[window.id]?.takeIf { it.first == foreground(displayId) }?.second
        }
        return Frame(
            foreground(displayId), tree, recent, displayId, recognizer,
            shooter = { screenshot(displayId) },
            width = metrics.widthPixels, height = metrics.heightPixels, density = metrics.density,
            activityName = activity,
        )
    }

    /** The app in front on a display: the active window's on the main one, the topmost app window's elsewhere. */
    fun foreground(displayId: Int): String? =
        if (displayId == 0) topRootPackage()
        else windowsOnAllDisplays[displayId]?.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }?.root?.packageName?.toString()

    /**
     * Blocks the calling worker thread for one screenshot; the pixels stay in memory only. The
     * system refuses one taken too soon after the previous (Neo5: ~0.35–0.45 s apart), so a
     * refusal is retried until [SCREENSHOT_RETRY_MS] has passed. Null if it still fails.
     */
    private fun screenshot(displayId: Int): Pixels? {
        val deadline = nowMs() + SCREENSHOT_RETRY_MS
        while (true) {
            val (pixels, tooSoon) = screenshotOnce(displayId)
            if (pixels != null || !tooSoon || nowMs() >= deadline) return pixels
            Thread.sleep(SCREENSHOT_POLL_MS)
        }
    }

    /** One attempt: the pixels, or null and whether the system said it was too soon. */
    private fun screenshotOnce(displayId: Int): Pair<Pixels?, Boolean> {
        val done = CountDownLatch(1)
        // The system holds on to the callback long after it ran, and with it whatever the callback holds: a 10 MB
        // screenshot each, which filled the 256 MB heap within one background run. So the pixels only pass through
        // this slot, emptied below, and a callback that comes after we stopped waiting keeps nothing.
        val slot = AtomicReference<Pixels?>()
        val waiting = AtomicBoolean(true)
        val tooSoon = AtomicBoolean()
        // A black strip where the main display has its status bar (displayTop).
        val top = shift(displayId)
        takeScreenshot(displayId, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                result.hardwareBuffer.use { buffer ->
                    if (!waiting.get()) return
                    val bitmap = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)
                    if (bitmap != null) {
                        val argb = IntArray(bitmap.width * (top + bitmap.height))
                        bitmap.getPixels(argb, top * bitmap.width, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                        slot.set(Pixels(bitmap.width, top + bitmap.height, argb))
                        bitmap.recycle()
                    }
                }
                if (!waiting.get()) slot.set(null)
                done.countDown()
            }

            override fun onFailure(errorCode: Int) {
                tooSoon.set(errorCode == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT)
                if (!tooSoon.get()) Log.i("PhoneAgent", "screenshot failed: $errorCode")
                done.countDown()
            }
        })
        done.await(SCREENSHOT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        waiting.set(false)
        return slot.getAndSet(null) to tooSoon.get()
    }

    /** 没有 App 能处理这个意图（或 url 为空）时返回 false，别让一次坏输入崩掉整轮。 */
    private fun startSafely(intent: Intent, options: Bundle?): Boolean = try {
        if (options == null) startActivity(intent) else startActivity(intent, options)
        true
    } catch (e: ActivityNotFoundException) {
        android.util.Log.w("PhoneAgent", "launch: no activity for $intent", e)
        false
    } catch (e: SecurityException) {
        android.util.Log.w("PhoneAgent", "launch: refused $intent", e)
        false
    } catch (e: Exception) {
        android.util.Log.w("PhoneAgent", "launch: failed $intent", e)
        false
    }

    override fun launch(packageName: String, url: String?): Boolean {
        // 显式给 component：隐式 launcher intent 在 vivo 上有系统分身的包会弹「选择本体/分身」，
        // 拿到主用户的启动 Intent 直接起，避免每次 launch 都弹一次选择器。
        val intent = if (url != null) {
            val view = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(packageName)
            // 显式 component：有系统分身时隐式 VIEW 也会弹「选择本体/分身」，同用户的显式跳转不会。
            val info = runCatching { packageManager.resolveActivity(view, 0)?.activityInfo }.getOrNull()
            val component = info?.let { ComponentName(it.packageName, it.name) }
            if (component != null) view.setComponent(component) else view
        } else packageManager.getLaunchIntentForPackage(packageName)
                ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName)
        val display = display
        // 2026-12-18 实测：虚拟屏上用 MAIN/CATEGORY_LAUNCHER 的 launcher intent 起微信，会以 ~1 次/秒
        // 被系统 ActivityRelaunch 重建（UI 一闪一闪）；同一个组件换成「只有 component 的 intent」就稳定。
        val launchIntent = if (display != 0 && packageName == "com.tencent.mm" && intent.component != null)
            Intent().setComponent(intent.component) else intent
        android.util.Log.i("PhoneAgent", "launch pkg=$packageName url=$url display=$display fg0=${foreground(0)}")
        // An app is on one display at a time: starting it here would pull it from under the user (MainActivity says why).
        if (display != 0 && foreground(0) == packageName) return false
        if (display == 0) {
            repeat(2) { attempt ->
                if (!startSafely(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), null)) return false
                if (awaitLaunchReady(packageName, { foreground(0) }, ::nowMs)) return true
                // rootInActiveWindow 对插件式承载（小X 的 stub 等）经常报 null，
                // 这时再启动一次会让目标 App 重复冷启动、重复弹剪贴板提示。
                // 窗口列表里出现该包就说明已经起来了，按成功处理。
                if (windowsOnAllDisplays?.get(0)?.any { it.root?.packageName == packageName && it.isActive } == true) {
                    Log.i("PhoneAgent", "launch $packageName ready via windows (attempt $attempt)")
                    return true
                }
            }
            Log.i("PhoneAgent", "launch $packageName timed out after two attempts; active=${foreground(0)}")
            return false
        } else if (Background.owns(display)) {
            // Role mode: our display is trusted and public, so we may start other apps on it. The display is new
            // each run (Background.release), so the app starts at its start screen without a back key.
            // 2026-12-18 实测：带 FLAG_ACTIVITY_NEW_TASK 的 startActivity 起微信会触发 ~1/s 的 ActivityRelaunch；
            // shell 的 am start --display（不带 NEW_TASK）稳定。有 shell 服务时微信改走它。
            val comp = launchIntent.component
            val viaShell = packageName == "com.tencent.mm" && comp != null &&
                runCatching { Shell.server?.start(comp.flattenToString(), display) == true }.getOrDefault(false)
            if (!viaShell && !startSafely(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle())) return false
        } else {
            // An app may not start another app on a display it doesn't own; the shell user may.
            // intent.component is unset for a url launch (setPackage only), so resolve it (T-011).
            val component = intent.component ?: intent.resolveActivity(packageManager) ?: return false
            val started = runCatching { Shell.server?.start(component.flattenToString(), display) == true }.getOrDefault(false)
            if (!started) return false
        }
        // Only report success once the app is really in front: vivo may hold it behind a jump-confirm dialog.
        return awaitForeground(packageName, display)
    }

    private fun startMainActivitySafely(
        launcherApps: LauncherApps,
        component: ComponentName,
        profile: UserHandle,
        options: Bundle?,
    ): Boolean = try {
        launcherApps.startMainActivity(component, profile, null, options)
        true
    } catch (e: ActivityNotFoundException) {
        Log.w("PhoneAgent", "launchInstance: no activity for $component", e)
        false
    } catch (e: SecurityException) {
        Log.w("PhoneAgent", "launchInstance: refused $component", e)
        false
    } catch (e: Exception) {
        Log.w("PhoneAgent", "launchInstance: failed $component", e)
        false
    }

    private val cloneAccessibility by lazy { CloneAccessibility(this) }
    private var clonePackages: List<String> = emptyList()

    override fun prepareInstance(instance: Instance, allowedPackages: List<String>): String? {
        clonePackages = allowedPackages.toList()
        if (instance.clone && Shell.cloneServer() == null) {
            showHint("需要后台配对（无线调试）才能自动配置分身；已有分身权限时将直接尝试")
        }
        return cloneAccessibility.prepare(instance)
    }

    override fun instanceAccessibilityProblem(instance: Instance, allowedPackages: List<String>, launched: Boolean): String? =
        if (!launched) dev.phoneagent.core.run.CLONE_SKIPPED +
            if (Shell.cloneServer() == null) "需要后台配对（无线调试）并连接新版后台服务，才能自动配置分身及打开分身任务链接"
            else "分身未能启动，可关闭分身勾选继续跑本体"
        else cloneAccessibility.probe(instance, clonePackages, { capture() }, { awaitSettle(500); Thread.sleep(250) })

    /**
     * 等"前台是该包"或"窗口列表里出现该包"。插件式承载的 rootInActiveWindow 常为 null，
     * 只看前台会误判失败并二次启动，而二次启动会把第一次弹出的剪贴板提示顶掉。
     */
    private fun awaitLaunchReadyOrWindow(pkg: String, timeoutMs: Long = 6_000L): Boolean {
        val deadline = nowMs() + timeoutMs
        while (nowMs() < deadline) {
            if (isLaunchReady(foreground(0), pkg)) return true
            if (windowsOnAllDisplays?.get(0)?.any { it.root?.packageName == pkg } == true) return true
            Thread.sleep(150)
        }
        return false
    }

    private fun startInstanceMain(
        launcherApps: LauncherApps,
        pkg: String,
        component: ComponentName,
        profile: UserHandle,
        display: Int,
    ): Boolean {
        val options = if (display == 0) null else ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle()
        val wasForeground = foreground(display) == pkg
        if (display == 0) {
            // 只启动一次：判定"没起来"再启动会顶掉第一次弹出的剪贴板提示（剪贴板已消耗 → 再也不弹）。
            if (!startMainActivitySafely(launcherApps, component, profile, null)) return false
            if (wasForeground) awaitSettle(LAUNCH_POLL_MS)
            if (awaitLaunchReadyOrWindow(pkg)) {
                Log.i("PhoneAgent", "launchInstance $pkg ready")
                return true
            }
            return awaitForeground(pkg, 0)
        } else {
            if (!startMainActivitySafely(launcherApps, component, profile, options)) return false
            if (wasForeground) awaitSettle(LAUNCH_POLL_MS)
            return awaitForeground(pkg, display)
        }
    }

    override fun launchInstance(pkg: String, instance: Instance, url: String?): Boolean {
        val display = display
        Log.i(
            "PhoneAgent",
            "launchInstance pkg=$pkg id=${instance.id} serial=${instance.userSerial} clone=${instance.clone} activity=${instance.activity} url=$url display=$display fg0=${foreground(0)}",
        )
        if (url != null) {
            if (url.isBlank()) return false
            if (!instance.clone) return launch(pkg, url)
            if (pkg !in clonePackages || !CloneUsers.validUrl(url)) return false
            val shell = Shell.cloneServer()
            if (shell == null) {
                // No background shell (not paired): clone runs must not depend on Wi-Fi. An ordinary ACTION_VIEW
                // shows the OEM clone chooser; Builtins.resolveCloneAfterLaunch picks the clone (Ⅱ) option on vivo.
                Log.i("PhoneAgent", "launchInstance clone url without shell; fallback to ACTION_VIEW + resolver")
                return launch(pkg, url)
            }
            val profile = LauncherAppsCatalog.resolveProfile(this, instance) ?: return false
            val activity = instance.activity ?: packageManager.getLaunchIntentForPackage(pkg)?.component?.className ?: return false
            // An ordinary ACTION_VIEW is dispatched as our current user and can silently open the main account.
            val started = runCatching {
                shell.startAsUser(ComponentName(pkg, activity).flattenToString(), profile.hashCode(), clonePackages.toTypedArray(), url) == true
            }.getOrDefault(false)
            if (started) { awaitSettle(800); Thread.sleep(500); return true }
            Log.i("PhoneAgent", "launchInstance clone url shell start failed; fallback to ACTION_VIEW + resolver")
            return launch(pkg, url)
        }
        if (display != 0 && foreground(0) == pkg) return false
        val launcherApps = getSystemService(LauncherApps::class.java) ?: return false
        val profile = LauncherAppsCatalog.resolveProfile(this, instance) ?: run {
            Log.w("PhoneAgent", "launchInstance: profile not found for $instance")
            return false
        }
        val component = LauncherAppsCatalog.resolveComponent(launcherApps, pkg, instance, profile) ?: run {
            Log.w("PhoneAgent", "launchInstance: component not found for $pkg ($instance)")
            return false
        }
        if (instance.clone) {
            if (pkg !in clonePackages) return false
            val options = if (display == 0) null else ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle()
            val started = startMainActivitySafely(launcherApps, component, profile, options) ||
                (display == 0 && runCatching {
                    Shell.cloneServer()?.startAsUser(component.flattenToString(), profile.hashCode(), clonePackages.toTypedArray(), null) == true
                }.getOrDefault(false))
            if (started) { awaitSettle(800); Thread.sleep(500) }
            // Foreground visibility is checked by the clone probe, rather than the ordinary launch timeout.
            return started
        }
        return startInstanceMain(launcherApps, pkg, component, profile, display)
    }

    private fun awaitForeground(packageName: String, display: Int): Boolean {
        var deadline = nowMs() + LAUNCH_TIMEOUT_MS
        var asked = false
        try {
            while (nowMs() < deadline) {
                if (isLaunchReady(foreground(display), packageName)) return true
                // vivo blocks taps on this dialog from accessibility (node clicks and gestures), so ask the user.
                if (display == 0 && !asked && jumpDialogShown()) {
                    asked = true
                    deadline = nowMs() + USER_CONFIRM_TIMEOUT_MS
                    showHint("妄想天使后援会-应援绳网：请在下方弹窗里点“始终打开”，任务会继续")
                }
                // Short slices: a live camera preview never goes quiet, so a full settle would eat the whole timeout.
                awaitSettle(minOf(LAUNCH_POLL_MS, deadline - nowMs()))
            }
            Log.i("PhoneAgent", "launch $packageName timed out; active=${foreground(display)}")
            return false
        } finally {
            if (asked) hideHint()
        }
    }

    // A strip at the top of the screen, above the dialog at the bottom; touches pass through it.
    private var hint: TextView? = null

    /** A strip over the top of the screen; vivo drops toasts from a backgrounded app, this always shows. */
    fun showHint(text: String) = mainHandler.post {
        val view = TextView(this).apply {
            this.text = text
            textSize = 16f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.argb(220, 30, 30, 30))
            setPadding(48, 120, 48, 48)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP }
        // The window token dies with a service reconnect (e.g. after a long sleep): never let a
        // failed hint take the whole run down.
        runCatching { getSystemService(WindowManager::class.java).addView(view, params) }
            .onSuccess { hint = view }
            .onFailure { hint = null }
    }

    fun hideHint() = mainHandler.post {
        hint?.let { getSystemService(WindowManager::class.java).removeView(it) }
        hint = null
    }

    /** The system dialog "<this app> 想要打开 <target>"; the name and the phrase may sit in separate nodes. */
    private fun jumpDialogShown(): Boolean {
        val me = applicationInfo.loadLabel(packageManager).toString()
        return (windows.mapNotNull { it.root } + listOfNotNull(rootInActiveWindow)).any { root ->
            root.findAccessibilityNodeInfosByText("想要打开").isNotEmpty() &&
                root.findAccessibilityNodeInfosByText(me).isNotEmpty()
        }
    }

    override fun press(target: Target, long: Boolean): Boolean {
        val action = if (long) AccessibilityNodeInfo.ACTION_LONG_CLICK else AccessibilityNodeInfo.ACTION_CLICK
        val info = target.node?.let { lastNodes[it] }
        // Targets are in the packs' (main display) coordinates; the virtual display's are displayTop higher.
        val bounds = target.bounds.toRect().apply { offset(0, -shift(lastDisplayId)) }
        // The screen may have changed since capture (a new message moved the bubble, a menu closed): never act on
        // stale coordinates or a recycled view; report a miss so the runner finds the target again.
        if (info != null && (!info.refresh() || Rect().also(info::getBoundsInScreen) != bounds)) return false
        val node = info?.let { actionable(it, long) }
        if (node?.performAction(action) == true) return true
        val jx = (jitterRnd.nextFloat() - 0.5f) * minOf(bounds.width() * 0.35f, 36f)
        val jy = (jitterRnd.nextFloat() - 0.5f) * minOf(bounds.height() * 0.35f, 36f)
        val dur = if (long) LONG_PRESS_MS + (jitterRnd.nextInt(40) - 20) else 70L + jitterRnd.nextInt(70).toLong()
        return gesture(bounds.exactCenterX() + jx, bounds.exactCenterY() + jy, lastDisplayId, dur)
    }

    override fun click(node: UiNode): Boolean = runCatching {
        // Runner 手里的节点来自更早的帧；lastNodes 每帧重建，必须跨最近几帧查，否则永远查不到。
        val info = lastNodes[node]
            ?: lastNodesHistory.asReversed().firstNotNullOfOrNull { it[node] }
            ?: run {
                debugLog("click MISS node='${node.text}' bounds=${node.bounds} lastNodes=${lastNodes.size} history=${lastNodesHistory.size}")
                return@runCatching false
            }
        val clicked = clickWithAncestorFallback(
            node = info,
            parentOf = { it.parent },
            isClickable = { it.isClickable },
            performClick = { it.performAction(AccessibilityNodeInfo.ACTION_CLICK) },
        )
        debugLog("click node='${node.text}' bounds=${node.bounds} info=${info.packageName} clickable=${info.isClickable} ok=$clicked")
        clicked
    }.getOrDefault(false)

    // Android 10+ permits background writes but restricts reads: copy before switching to the target app.
    override fun setClipboard(text: String): Boolean = runCatching {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("", text))
        true
    }.getOrDefault(false)

    override fun type(target: Target, text: String): Boolean {
        val info = target.node?.let { lastNodes[it] } ?: return false
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        return runCatching { info.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args) }.getOrDefault(false)
    }

    /** A press at a point of a display, in that display's own coordinates; returns once it is over. */
    private fun gesture(x: Float, y: Float, displayId: Int, durationMs: Long): Boolean {
        val path = Path().apply { moveTo(x, y) }
        return gesture(path, displayId, durationMs)
    }

    override fun swipe(from: Box, to: Box, durationMs: Long): Boolean {
        val displayId = lastDisplayId
        val top = shift(displayId)
        // 滑动也带抖动：起点/终点各偏几个像素，时长 ±15%
        val jx1 = (jitterRnd.nextFloat() - 0.5f) * 16f
        val jy1 = (jitterRnd.nextFloat() - 0.5f) * 16f
        val jx2 = (jitterRnd.nextFloat() - 0.5f) * 16f
        val jy2 = (jitterRnd.nextFloat() - 0.5f) * 16f
        val path = Path().apply {
            moveTo(from.centerX + jx1, (from.centerY - top) + jy1)
            lineTo(to.centerX + jx2, (to.centerY - top) + jy2)
        }
        val jd = (durationMs * (0.85 + jitterRnd.nextDouble() * 0.30)).toLong().coerceAtLeast(50L)
        return gesture(path, displayId, jd)
    }

    private fun gesture(path: Path, displayId: Int, durationMs: Long): Boolean {
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).setDisplayId(displayId).build()
        // Wait until the press is over: dispatchGesture returns at once, and the settle that follows
        // would otherwise end mid-press, before the long-press menu exists (a wasted ~3 s OCR).
        val done = CountDownLatch(1)
        var completed = false
        val callback = object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription) { completed = true; done.countDown() }
            override fun onCancelled(gestureDescription: GestureDescription) = done.countDown()
        }
        if (!dispatchGesture(gesture, callback, mainHandler)) return false
        done.await(stroke.duration + GESTURE_GRACE_MS, TimeUnit.MILLISECONDS)
        return completed
    }

    /**
     * The global back goes to the top focused display, which stays the main one (the virtual display may not
     * steal focus), so a virtual display's back is never global: the shell server's key, or else the app's own
     * back button, or in role mode a tap where title bars keep it (WeChat's chat page has no nodes at all).
     * Whether that changed the screen is the caller's check (the runner compares screenshots).
     */

    override fun back(): Boolean {
        val display = display
        if (display == 0) return performGlobalAction(GLOBAL_ACTION_BACK)
        if (runCatching { Shell.server?.key(display, KeyEvent.KEYCODE_BACK) == true }.getOrDefault(false)) return true
        val button = windowsOnAllDisplays[display].orEmpty()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .firstNotNullOfOrNull { it.root?.let(::backButton) }
        if (button?.let { actionable(it, long = false) }?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return true
        // shortcut: one spot for every app (WeChat: arrow at x 0-130, title bar y 0-126 on the virtual display),
        // per-app spots in the pack if an app puts it elsewhere.
        if (!Background.owns(display)) return false
        val dp = resources.displayMetrics.density
        return gesture(BACK_X_DP * dp, BACK_Y_DP * dp, display, TAP_MS)
    }

    private fun backButton(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isVisibleToUser && (node.contentDescription?.toString() in BACK_LABELS || node.text?.toString() in BACK_LABELS)) return node
        return (0 until node.childCount).firstNotNullOfOrNull { i -> node.getChild(i)?.let(::backButton) }
    }

    override fun awaitSettle(timeoutMs: Long): Boolean {
        val start = nowMs()
        val deadline = start + timeoutMs
        while (nowMs() < deadline) {
            // Settled = no UI event for SETTLE_MS, counted from this call at the earliest.
            if (nowMs() - maxOf(start, lastChangeAt) >= SETTLE_MS) return true
            Thread.sleep(POLL_MS)
        }
        return false
    }

    /** [top]: how far to move the bounds down (see [displayTop]). */
    private fun convert(info: AccessibilityNodeInfo, nodes: MutableMap<UiNode, AccessibilityNodeInfo>, top: Int): UiNode {
        val rect = Rect().also(info::getBoundsInScreen)
        val node = UiNode(
            text = info.text?.toString(),
            desc = info.contentDescription?.toString(),
            id = info.viewIdResourceName,
            className = info.className?.toString(),
            bounds = Box(rect.left, rect.top + top, rect.right, rect.bottom + top),
            clickable = info.isClickable,
            longClickable = info.isLongClickable,
            scrollable = info.isScrollable,
            children = (0 until info.childCount).mapNotNull { info.getChild(it) }.map { convert(it, nodes, top) },
        )
        nodes[node] = info
        return node
    }

    private fun actionable(info: AccessibilityNodeInfo, long: Boolean): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = info
        repeat(MAX_ANCESTORS) {
            val node = current ?: return null
            if (if (long) node.isLongClickable else node.isClickable) return node
            current = node.parent
        }
        return null
    }

    companion object {
        @Volatile var instance: AgentService? = null
            private set

        /** 服务连上/断开时通知界面刷新（MainActivity 里那行「无障碍服务：已开启/未开启」）。 */
        @Volatile var onStateChange: (() -> Unit)? = null

        /**
         * Android doesn't rebind an accessibility service whose process was killed (a permission change, low
         * memory), and a force stop (swiping the app away on vivo) takes it off the enabled list. When ours went
         * down like that, without an unbind (the user turning it off does unbind), and we hold
         * WRITE_SECURE_SETTINGS (granted by the launcher), put it back: off and on again, since a listed but dead
         * service is only rebound when the list changes.
         */
        /** 已有 WRITE_SECURE_SETTINGS 时直接把自己写进无障碍启用列表（不跳系统设置）。 */
        @Synchronized
        fun enableSelf(context: Context): Boolean {
            if (context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) return false
            val resolver = context.contentResolver
            val me = ComponentName(context, AgentService::class.java)
            val enabled = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                .split(':').filter { it.isNotBlank() }
            val others = enabled.filter { ComponentName.unflattenFromString(it) != me }
            Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, (others + me.flattenToString()).joinToString(":"))
            Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            return true
        }

        @Synchronized
        fun revive(context: Context) {
            // Once per process.
            if (revived || instance != null || !context.getSharedPreferences(SERVICE_PREFS, MODE_PRIVATE).getBoolean(RUNNING, false)) return
            if (context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) return
            val resolver = context.contentResolver
            val me = ComponentName(context, AgentService::class.java)
            val enabled = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                .split(':').filter { it.isNotBlank() }
            val others = enabled.filter { ComponentName.unflattenFromString(it) != me }
            Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, others.joinToString(":"))
            Handler(Looper.getMainLooper()).postDelayed({
                Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, (others + me.flattenToString()).joinToString(":"))
                Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            }, REBIND_GAP_MS)
            revived = true
            Log.i("PhoneAgent", "无障碍服务被系统断开（进程被杀或强行停止），已重新打开")
        }

        private var revived = false

        private fun running(context: Context, on: Boolean) =
            context.getSharedPreferences(SERVICE_PREFS, MODE_PRIVATE).edit().putBoolean(RUNNING, on).commit()

        private const val SERVICE_PREFS = "service"
        private const val RUNNING = "running"
        private const val REBIND_GAP_MS = 500L

        private const val SETTLE_MS = 300L
        private const val POLL_MS = 50L
        private const val TAP_MS = 50L
        private const val LONG_PRESS_MS = 800L
        private const val GESTURE_GRACE_MS = 1_000L
        private const val MAX_ANCESTORS = 8
        private const val TOAST_WINDOW_MS = 5_000L
        private const val LAUNCH_TIMEOUT_MS = 8_000L
        private const val KEYBOARD_PREFS = "keyboard"
        private const val PREVIOUS_KEYBOARD = "previous"
        private const val SCREENSHOT_TIMEOUT_MS = 3_000L
        private const val SCREENSHOT_RETRY_MS = 1_000L
        private const val SCREENSHOT_POLL_MS = 50L
        private const val LAUNCH_POLL_MS = 300L
        private const val USER_CONFIRM_TIMEOUT_MS = 30_000L
        private const val ROLE_HINT_MS = 8_000L
        private val BACK_LABELS = setOf("返回", "Navigate up")
        private const val BACK_X_DP = 20f
        private const val BACK_Y_DP = 24f
    }
}

private fun Box.toRect() = Rect(left, top, right, bottom)
