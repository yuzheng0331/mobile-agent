package dev.phoneagent.app

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Target

/**
 * Debug only, for the virtual-display experiment (docs/virtual-display-experiments.md): asks the
 * accessibility service what it can do on one display. Logs counts, sizes and results, never text.
 *
 * adb shell am broadcast -n dev.phoneagent.app/.DisplayProbeReceiver --ei display <id> --es do <what> ...
 *   clip                          current clipboard text length only (requires foreground read access)
 *   windows                       every display's windows: type, package, node count
 *   shot                          one screenshot of the display: size, time, mean brightness
 *   ocr --es label <label>        whole-display OCR: how many boxes, and where the boxes containing <label> are
 *   find --es label <label>       where the node whose text or description is exactly <label> is
 *   tap --ei x <px> --ei y <px>   a gesture at that point of the display
 *   click --es label <label>      a node action on the node whose text or description is exactly <label>
 *   own --es flags <F,F,...>      the app itself (no shell) makes a 1080x2316 virtual display with these
 *                                 DisplayManager.VIRTUAL_DISPLAY_FLAG_* names; kept until the process dies
 *   start --es pkg <package>      the app itself starts <package> on that display (ActivityOptions.setLaunchDisplayId)
 */
class DisplayProbeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getStringExtra("do") == "instances") {
            val pkg = intent.getStringExtra("pkg") ?: "com.xingin.xhs"
            val result = runCatching { LauncherAppsCatalog(context.applicationContext).list(pkg) }
            result.onSuccess { list ->
                Log.i(TAG, "instances pkg=$pkg count=${list.size} items=$list")
            }.onFailure { e ->
                Log.i(TAG, "instances pkg=$pkg error=$e")
            }
            return
        }
        val service = AgentService.instance
        if (service == null) {
            Log.i(TAG, "accessibility service not connected")
            return
        }
        val pending = goAsync()
        // Screenshots and gestures block until the system answers: off the main thread, where their callbacks land.
        Thread {
            try {
                probe(service, intent.getIntExtra("display", 0), intent)
            } catch (e: Exception) {
                Log.i(TAG, "probe failed: $e")
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun probe(service: AgentService, display: Int, intent: Intent) {
        when (val what = intent.getStringExtra("do")) {
            "clipset" -> {
                val text = intent.getStringExtra("text").orEmpty()
                val cm = service.getSystemService(android.content.ClipboardManager::class.java)
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("probe", text))
                Log.i(TAG, "clipset len=${text.length}")
            }
            "clip" -> {
                val clip = service.getSystemService(ClipboardManager::class.java).primaryClip
                val length = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).text?.length ?: 0 else 0
                Log.i(TAG, "clipboard length=$length")
            }
            "windows" -> {
                val all = service.windowsOnAllDisplays
                for (i in 0 until all.size()) {
                    val windows = all.valueAt(i).joinToString { w ->
                        "${w.type}:${w.root?.packageName ?: "-"}:${w.root?.let(::count) ?: 0}${if (w.isFocused) "*" else ""}"
                    }
                    Log.i(TAG, "display ${all.keyAt(i)}: $windows")
                }
            }
            "shot" -> {
                val start = SystemClock.uptimeMillis()
                val pixels = service.capture(display).screenshot
                val ms = SystemClock.uptimeMillis() - start
                if (pixels == null) {
                    Log.i(TAG, "shot display $display: failed after $ms ms")
                } else {
                    val luma = pixels.argb.filterIndexed { i, _ -> i % 997 == 0 }
                        .map { (299 * (it shr 16 and 0xff) + 587 * (it shr 8 and 0xff) + 114 * (it and 0xff)) / 1000 }.average()
                    Log.i(TAG, "shot display $display: ${pixels.width}x${pixels.height} in $ms ms, luma ${luma.toInt()}")
                }
            }
            "tap" -> {
                val x = intent.getIntExtra("x", -1)
                val y = intent.getIntExtra("y", -1)
                service.capture(display) // the gesture goes to the display of the last capture
                val done = service.press(Target(Box(x, y, x + 1, y + 1)), long = false)
                Log.i(TAG, "tap display $display at $x,$y: ${if (done) "completed" else "not completed"}")
            }
            "ocr" -> {
                // For apps whose tree is empty (WeChat): proves the display shows the real UI.
                val label = intent.getStringExtra("label")
                service.useOcr(true)
                val hits = service.capture(display).ocr()
                service.useOcr(false)
                Log.i(TAG, "ocr display $display: ${hits.size} boxes, $label at ${hits.filter { label != null && label in it.text }.map { it.bounds }}")
            }
            "ocrall" -> {
                // 把整屏 OCR 识别到的文字（含坐标）写进 probe.txt：排查"预期文字没被 OCR 认出来"
                service.useOcr(true)
                val frame = service.capture(display)
                val hits = frame.ocr()
                service.useOcr(false)
                val sb = StringBuilder("ocrall display=$display pkg=${frame.packageName} boxes=${hits.size}\n")
                hits.forEach { h -> sb.append("  (${h.bounds.left},${h.bounds.top},${h.bounds.right},${h.bounds.bottom}) \"${h.text}\"\n") }
                runCatching { java.io.File(service.filesDir, "probe.txt").writeText(sb.toString()) }
            }
            "dump" -> {
                // 把当前帧整棵树写到 probe.txt：排查"节点明明在却找不到"时用（只写文本/位置，不写截图）
                val frame = service.capture(display)
                val sb = StringBuilder("dump display=$display pkg=${frame.packageName} ${service.windowSummary(display)}\n")
                frame.tree?.walk()?.forEach { n ->
                    val t = n.text?.take(30) ?: ""
                    val d = n.desc?.take(30) ?: ""
                    val id = n.id?.take(60) ?: ""
                    if (t.isNotEmpty() || d.isNotEmpty() || id.isNotEmpty()) {
                        sb.append("  (${n.bounds?.left},${n.bounds?.top},${n.bounds?.right},${n.bounds?.bottom}) click=${n.clickable} id=\"$id\" text=\"$t\" desc=\"$d\"\n")
                    }
                }
                runCatching { java.io.File(service.filesDir, "probe.txt").writeText(sb.toString()) }
            }
            "find" -> {
                val label = intent.getStringExtra("label")
                val frame = service.capture(display)
                val node = frame.tree?.walk()?.firstOrNull { it.text == label || it.desc == label }
                val wins = service.windowSummary(display)
                val line = "find [$label] display=$display → ${node?.bounds ?: "no such node"} | pkg=${frame.packageName} | $wins\n"
                runCatching { java.io.File(service.filesDir, "probe.txt").appendText(line) }
                Log.i(TAG, line.trim())
            }
            "click" -> {
                val label = intent.getStringExtra("label")
                val node = service.capture(display).tree?.walk()?.firstOrNull { it.text == label || it.desc == label }
                val done = node != null && service.click(node)
                Log.i(TAG, "click display $display: ${if (node == null) "no such node" else if (done) "done" else "not done"}")
            }
            // Can Phone Agent do without the shell server, given a role's permissions (ADD_TRUSTED_DISPLAY, ...)?
            "ownrelease" -> {
                own?.release()
                ownReader?.close()
                own = null
                ownReader = null
                Log.i(TAG, "own released")
            }
            "own" -> {
                val names = intent.getStringExtra("flags").orEmpty().split(",").filter { it.isNotBlank() }
                val flags = names.fold(0) { all, name -> all or FLAGS.getValue(name.trim()) }
                val w = intent.getIntExtra("w", 1080)
                val h = intent.getIntExtra("h", 2316)
                val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
                reader.setOnImageAvailableListener({ it.acquireLatestImage()?.close() }, Handler(Looper.getMainLooper()))
                own = service.getSystemService(DisplayManager::class.java)
                    .createVirtualDisplay("phone-agent-own", w, h, 480, reader.surface, flags)
                ownReader = reader
                Log.i(TAG, "own display ${own?.display?.displayId}, size ${w}x$h, flags 0x${Integer.toHexString(flags)} ($names)")
            }
            "start" -> {
                val id = own?.display?.displayId
                val launch = service.packageManager.getLaunchIntentForPackage(intent.getStringExtra("pkg").orEmpty())
                if (id == null || launch == null) {
                    Log.i(TAG, "start: ${if (id == null) "no own display" else "no such app"}")
                } else {
                    service.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), ActivityOptions.makeBasic().setLaunchDisplayId(id).toBundle())
                    Log.i(TAG, "start on own display $id: sent")
                }
            }
            "frame" -> Log.i(TAG, service.debugFrameSummary())
            "image" -> {
                // T-003A 的唯一真实调用方：把一张测试图走 ImageInbox → PictureLibrary 写进相册。
                // 只看句柄和相册里的文件，不读界面内容。
                val inbox = dev.phoneagent.core.media.ImageInbox(
                    PictureLibrary(service),
                    dev.phoneagent.core.media.BinaryTransport { Result.success(testPng) },
                )
                val staged = inbox.stage("probe", "mem://test.png", System.currentTimeMillis())
                Log.i(TAG, "image stage=${staged.isSuccess} handle=${staged.getOrNull()}")
                if (intent.getBooleanExtra("release", false)) {
                    staged.getOrNull()?.let { Log.i(TAG, "image release=${inbox.release(it)}") }
                }
            }

            "qr" -> {
                // 浏览器/任务里的链接 → 本地生成二维码 → 写进相册，供微信扫一扫识别。
                // 全程本地：编码器在 core，不联网、不加载运行时代码。
                val text = intent.getStringExtra("text").orEmpty()
                if (text.isBlank()) {
                    Log.i(TAG, "qr: 缺少 --es text")
                } else {
                    val started = System.currentTimeMillis()
                    val matrix = dev.phoneagent.core.qr.QrCode.encode(text)
                    val bytes = QrPng.render(matrix, quiet = 4, scale = 12)
                    val saved = PictureLibrary(service).saveImage(
                        bytes,
                        "qr-" + System.currentTimeMillis() + ".png",
                    )
                    Log.i(TAG, "qr: ${matrix.size}x${matrix.size} ${bytes.size}B ${System.currentTimeMillis() - started}ms handle=${saved.getOrNull()} err=${saved.exceptionOrNull()}")
                    saved.getOrNull()?.let { handle ->
                        if (intent.getBooleanExtra("release", false)) {
                            Log.i(TAG, "qr release=${PictureLibrary(service).deleteImage(handle)}")
                        }
                    }
                }
            }

            "swipe" -> {
                val ok = service.swipe(
                    dev.phoneagent.core.run.Box(540, 1800, 540, 1800),
                    dev.phoneagent.core.run.Box(540, 900, 540, 900),
                    intent.getIntExtra("ms", 400).toLong(),
                )
                Log.i(TAG, "swipe result=$ok display=${intent.getIntExtra("display", 0)}")
            }
            "alltext" -> {
                val frame = service.capture()
                val spec = intent.getStringExtra("spec") ?: """{"allText":{"region":[0,0.60,1,0.95],"skip":"小红书号|如需更换"}}"""
                val hit = dev.phoneagent.core.ext.Builtins.registry.find(frame, kotlinx.serialization.json.Json.parseToJsonElement(spec) as kotlinx.serialization.json.JsonObject)
                Log.i(TAG, "allText hit=${hit?.node?.text?.replace("\n", " / ")}")
            }
            "launch" -> {
                val pkg = intent.getStringExtra("pkg") ?: "com.larus.nova"
                val li = service.packageManager.getLaunchIntentForPackage(pkg)
                Log.i(TAG, "launch probe pkg=$pkg component=${li?.component} type=${li?.type} action=${li?.action}")
                Log.i(TAG, "launch probe result=${service.launch(pkg, null)} foreground0=${service.foreground(0)}")
            }
            "launchInstance" -> {
                val pkg = intent.getStringExtra("pkg") ?: "com.xingin.xhs"
                val want = intent.getStringExtra("instance") ?: "main"
                val url = intent.getStringExtra("url")
                val list = LauncherAppsCatalog(service.applicationContext).list(pkg)
                val selected = when (want) {
                    "clone" -> list.firstOrNull { it.clone }
                    "auto" -> list.firstOrNull { !it.clone } ?: list.firstOrNull()
                    else -> list.firstOrNull { !it.clone }
                }
                if (selected == null) {
                    Log.i(TAG, "launchInstance probe pkg=$pkg want=$want selected=null list=$list")
                } else {
                    val ok = service.launchInstance(pkg, selected, url)
                    Log.i(TAG, "launchInstance probe pkg=$pkg want=$want selected=$selected url=$url result=$ok foreground0=${service.foreground(0)}")
                }
            }
            else -> Log.i(TAG, "unknown probe: $what")
        }
    }

    private fun count(node: AccessibilityNodeInfo): Int =
        1 + (0 until node.childCount).sumOf { i -> node.getChild(i)?.let(::count) ?: 0 }

    private companion object {
        const val TAG = "PhoneAgent"
        @Volatile var own: VirtualDisplay? = null
        @Volatile var ownReader: ImageReader? = null

        // DisplayManager.VIRTUAL_DISPLAY_FLAG_*: most are hidden, and an app may not read them by reflection.
        // Values as the shell tool printed them on Android 14 (docs/virtual-display-experiments.md).
        /** 1x1 白色 PNG：只用来验证「下载→写相册」这条链路，内容无意义。 */
        private val testPng: ByteArray = android.util.Base64.decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==",
            android.util.Base64.DEFAULT,
        )

        val FLAGS = mapOf(
            "PUBLIC" to 0x1, "OWN_CONTENT_ONLY" to 0x8, "SUPPORTS_TOUCH" to 0x40, "ROTATES_WITH_CONTENT" to 0x80,
            "DESTROY_CONTENT_ON_REMOVAL" to 0x100, "SHOULD_SHOW_SYSTEM_DECORATIONS" to 0x200, "TRUSTED" to 0x400,
            "OWN_DISPLAY_GROUP" to 0x800, "ALWAYS_UNLOCKED" to 0x1000, "TOUCH_FEEDBACK_DISABLED" to 0x2000,
            "OWN_FOCUS" to 0x4000, "DEVICE_DISPLAY_GROUP" to 0x8000, "STEAL_TOP_FOCUS_DISABLED" to 0x10000,
        )
    }
}
