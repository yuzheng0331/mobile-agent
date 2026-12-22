package dev.phoneagent.core.ext

import dev.phoneagent.core.pack.Step
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Target
import dev.phoneagent.core.run.TextHit
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** The v1 finders, expectations and actions. */
object Builtins {
    val registry = Registry(
        finders = mapOf(
            "text" to byField { it.text },
            "desc" to byField { it.desc },
            "id" to byField { it.id },
            "class" to Finder(::byClass),
            "listItem" to Finder(::listItem),
            "at" to Finder(::at),
            "lastMessage" to Finder(::lastMessage),
            "longestText" to Finder(::longestText),
            "allText" to Finder(::allText),
            "leftOf" to Finder(::leftOf),
            "rightOf" to Finder(::rightOf),
            // The same for an empty tree, from the screenshot's layout (WeChat).
            "lastBubble" to object : Finder {
                // Reads the screenshot, which runs only take when the pack needs OCR.
                override val needs = setOf("ocr")
                override fun find(frame: Frame, spec: JsonObject, registry: Registry) = frame.screenshot?.let(::lastBubble)?.let { Target(it) }
            },
            "chatRow" to object : Finder {
                override val needs = setOf("ocr")
                override fun find(frame: Frame, spec: JsonObject, registry: Registry) = chatRow(frame, spec)
            },
            // 读出「某块区域里是什么字」：`read` 用它存值（微信树是空的，昵称/账号只能靠 OCR 读）。
            "ocrCellRight" to object : Finder {
                override val needs = setOf("ocr")
                override fun find(frame: Frame, spec: JsonObject, registry: Registry) = ocrCellRight(frame, spec)
            },
            "ocrLine" to object : Finder {
                override val needs = setOf("ocr")
                override fun find(frame: Frame, spec: JsonObject, registry: Registry) = ocrLine(frame, spec)
            },
            "ocrText" to object : Finder {
                override val needs = setOf("ocr")
                override fun find(frame: Frame, spec: JsonObject, registry: Registry) = ocrText(frame, spec)
            },
            "ocrAt" to object : Finder {
                override val needs = setOf("ocr")
                override fun find(frame: Frame, spec: JsonObject, registry: Registry) = ocrAt(frame, spec)
            },
            "ocrAllText" to object : Finder {
                override val needs = setOf("ocr")
                override fun find(frame: Frame, spec: JsonObject, registry: Registry) = ocrAllText(frame, spec)
            },
            // 2026-12-18：锚点算出的点下方最近的纯数字 OCR（如爱心图标下方的点赞数）。
            "ocrUnder" to object : Finder {
                override val needs = setOf("ocr")
                override fun find(frame: Frame, spec: JsonObject, registry: Registry) = ocrUnder(frame, spec)
            },
        ),
        expectations = mapOf(
            "anyText" to Expectation { frame, arg -> texts(arg).let { (words, region) -> words.any { onScreen(frame, it, region) } } },
            "gone" to Expectation { frame, arg -> texts(arg).let { (words, region) -> words.none { onScreen(frame, it, region) } } },
            "toast" to Expectation { frame, arg ->
                val want = arg.jsonPrimitive.content
                frame.toasts.any { want in it }
            },
            "ocrAnyText" to object : Expectation {
                override val needs = setOf("ocr")
                override fun holds(frame: Frame, arg: JsonElement) = ocrAnyText(frame, arg)
            },
        ),
        actions = mapOf(
            "launch" to Action(needsTarget = false) { device, step, _ ->
                if (launchInstanceError(step) != null) return@Action false
                val wantClone = step.with["instance"]?.jsonPrimitive?.content == "clone"
                val url = step.with["url"]?.jsonPrimitive?.content
                val launched = device.launch(step.app!!, url)
                // A resolver can keep launch() from seeing the requested package in front, or appear shortly after.
                // Retry only resolver handling on a miss; never re-send startActivity.
                resolveCloneAfterLaunch(device, wantClone, if (wantClone) false else launched)
            },
            "tap" to Action(needsTarget = true) { device, _, target -> device.press(target!!, long = false) },
            "click" to Action(needsTarget = true) { device, _, target -> target?.node?.let(device::click) ?: false },
            "scrollTo" to Action(needsTarget = true) { _, _, _ -> true },
            "read" to Action(needsTarget = true) { _, _, _ -> true },
            "long" to Action(needsTarget = true) { device, _, target -> device.press(target!!, long = true) },
            "type" to Action(needsTarget = true) { device, step, target -> device.type(target!!, step.with.getValue("text").jsonPrimitive.content) },
            "clipboard" to Action(needsTarget = false) { device, step, _ -> device.setClipboard(step.with.getValue("text").jsonPrimitive.content) },
            "back" to Action(needsTarget = false) { device, _, _ -> device.back() },
            "backUntil" to Action(needsTarget = false) { device, step, _ -> backUntil(device, step) },
            "swipe" to Action(needsTarget = false) { device, step, _ ->
                val frame = device.capture()
                val fraction = step.with["unit"]?.jsonPrimitive?.content == "fraction"
                fun point(name: String): Box {
                    val pair = step.with.getValue(name).jsonArray
                    val x = if (fraction) Math.round(pair[0].jsonPrimitive.double * frame.width).toInt()
                        else Math.round(pair[0].jsonPrimitive.int * frame.density)
                    val y = if (fraction) Math.round(pair[1].jsonPrimitive.double * frame.height).toInt()
                        else Math.round(pair[1].jsonPrimitive.int * frame.density)
                    return Box(x, y, x + 1, y + 1)
                }
                device.swipe(point("from"), point("to"), step.with.getValue("ms").jsonPrimitive.long)
            },
        "wait" to Action(needsTarget = false) { _, _, _ -> true },
        "assert" to Action(needsTarget = false) { _, _, _ -> true },
        "progressGuard" to Action(needsTarget = false) { _, _, _ -> true },
        "progressDone" to Action(needsTarget = false) { _, _, _ -> true },
        "progressPending" to Action(needsTarget = false) { _, _, _ -> true },
        "verifyText" to Action(needsTarget = false) { _, _, _ -> true },
            // Reads rows, taps nothing; Runner.runStep calls collect(...) below to build the saved array.
            "collect" to Action(needsTarget = true) { _, _, _ -> true },
            // Registered so validate() accepts the name; Runner.submitProof calls the pack's Proof directly, never through perform.
            "submitProof" to Action(needsTarget = false) { _, _, _ -> true },
        ),
        // http: site calls (`do: "http"`), run by the Runner through its Http; see the security review in next-phase-design-review 2.3.
        // qr: app writes task.url as a QR PNG to the gallery before running the pack (container / scan routes).
        capabilities = setOf("ocr", "http", "qr"),
    )

    private val RESOLVER_TITLES = listOf(
        "选择要使用的应用", "选择打开方式", "选择应用", "使用以下方式打开", "打开方式", "Open with",
        "Choose an app", "Select an app", "选择分身", "选择应用分身",
    )
    private val RESOLVER_CONTROLS = setOf("取消", "Cancel", "始终", "Always", "仅此一次", "Just once")

    private const val BACK_UNTIL_DEFAULT_MAX = 3
    private const val BACK_UNTIL_MAX_LIMIT = 5

    /**
     * 每轮先抓一帧：任一节点的 text 或 desc 包含 `with.text` 就立刻返回成功（不按返回）；
     * 否则执行一次系统返回并等界面稳定再判，最多按 `with.max` 次（缺省 3，上限 5）；
     * 按键后前台已不是原包时立即停止并返回失败。
     */
    private fun backUntil(device: Device, step: Step): Boolean {
        val want = (step.with["text"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
            ?: return false
        val max = ((step.with["max"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull ?: BACK_UNTIL_DEFAULT_MAX)
            .coerceIn(0, BACK_UNTIL_MAX_LIMIT)
        val initial = device.capture()
        if (hasNodeText(initial, want)) return true
        var originPkg = initial.packageName
        repeat(max) {
            if (!device.back()) return false
            device.awaitSettle(step.timeoutMs)
            val frame = device.capture()
            if (originPkg == null) originPkg = frame.packageName
            else if (frame.packageName != null && frame.packageName != originPkg) return false
            if (hasNodeText(frame, want)) return true
        }
        return false
    }

    private fun hasNodeText(frame: Frame, want: String): Boolean {
        if (frame.nodes().any { node -> node.text?.contains(want) == true || node.desc?.contains(want) == true }) return true
        val cleanWant = want.filterNot(Char::isWhitespace)
        return ocrHits(frame, null).any { cleanWant in it.second }
    }

    private fun isCloneResolver(frame: Frame): Boolean {
        // 不同厂商（vivo / 荣耀 / 小米 / OPPO ...）的选择器 activity 名或文案不一样：
        // 名字带 resolver/chooser、或用「打开方式」等系统选择器常见标题，都当作选择器让 selectResolverOption 去挑。
        val activity = frame.activityName.orEmpty().lowercase()
        if ("resolver" in activity || "chooser" in activity) return true
        val pkg = frame.packageName.orEmpty().lowercase()
        if ("resolver" in pkg || "chooser" in pkg || "intentresolver" in pkg) return true
        return frame.nodes().any { node ->
            node.text?.let { text -> RESOLVER_TITLES.any { it in text } } == true
        }
    }

    private fun isCloneOption(text: String): Boolean {
        val t = text.trim()
        return t.startsWith("Ⅱ") || "分身" in t || "双开" in t ||
            "clone" in t.lowercase() || "克隆" in t
    }

    private fun subtreeCount(node: UiNode): Int = 1 + node.children.sumOf { subtreeCount(it) }

    /** 选 clone 的依据，写进调试日志方便判断是哪一层起的作用。 */
    private data class ResolverPick(val node: UiNode?, val rule: String)

    /** 选项节点自己或子树里的标记（角标节点可能只是单字「2」/「②」或带 desc）。 */
    private fun hasCloneMarker(node: UiNode): Boolean {
        val own = node.text?.trim().orEmpty()
        if (isCloneOption(own) || own == "2" || own == "②") return true
        if (isCloneOption(node.desc.orEmpty())) return true
        return node.children.any { hasCloneMarker(it) }
    }

    /**
     * 选择器所在窗口的子树：frame 会并入状态栏等其它窗口的节点（荣耀实测状态栏 22:49 的
     * TextView 也被当成选项 → 点到时钟上空跑），选项只能在含选择器标题的那个窗口里找。
     */
    private fun resolverScopeNodes(frame: Frame): Sequence<UiNode> {
        val windows = frame.tree?.children
        if (!windows.isNullOrEmpty() && windows.size > 1) {
            val scope = windows.firstOrNull { root ->
                root.walk().any { n -> n.text?.let { t -> RESOLVER_TITLES.any { it in t } } == true }
            }
            val hasOption = scope?.walk()?.any { n ->
                val text = n.text?.trim().orEmpty()
                text.length > 1 && RESOLVER_TITLES.none { it in text } && text !in RESOLVER_CONTROLS
            } == true
            if (scope != null && hasOption) return scope.walk()
        }
        return frame.nodes()
    }

    /** 从候选选项里挑分身：关键词 → 角标标记 → 子树大小 → 阅读顺序（最后的兜底，不看坐标常量）。 */
    private fun pickClone(options: List<UiNode>): ResolverPick {
        options.firstOrNull { isCloneOption(it.text!!) }?.let { return ResolverPick(it, "keyword") }
        options.firstOrNull { hasCloneMarker(it) }?.let { return ResolverPick(it, "badge") }
        val group = options.groupBy { it.text!!.trim() }.values.firstOrNull { it.size == 2 }
            ?: return ResolverPick(null, "none")
        val (a, b) = group
        val sa = subtreeCount(a)
        val sb = subtreeCount(b)
        return when {
            sa > sb -> ResolverPick(a, "subtree")
            sb > sa -> ResolverPick(b, "subtree")
            // 最后一层兜底（荣耀实测两选项 text/id/desc/kids 完全同构，只差 bounds）：
            // 按阅读顺序（先上后左）第一项当本体、第二项当分身。
            else -> ResolverPick(
                listOf(a, b).sortedWith(compareBy<UiNode>({ it.bounds.top }, { it.bounds.left })).last(),
                "order",
            )
        }
    }

    private fun selectResolverOption(frame: Frame, wantClone: Boolean): ResolverPick {
        val scopeNodes = resolverScopeNodes(frame)
        val options = scopeNodes.filter { node ->
            val text = node.text?.trim().orEmpty()
            // 单字文本（荣耀的「②」角标常是独立小节点）不当成选项本身。
            text.length > 1 && RESOLVER_TITLES.none { it in text } && text !in RESOLVER_CONTROLS
        }.toList()
        val pick = pickClone(options)
        val cloneOption = pick.node
        if (wantClone) return pick
        if (cloneOption != null) {
            // vivo: 「Ⅱ·小红书」 vs 「小红书」；荣耀等: 「小红书分身」 vs 「小红书」。
            val base = cloneOption.text!!.trim()
                .removePrefix("Ⅱ").trimStart('·', '•', '.', '-', ' ')
                .replace("分身", "").replace("双开", "").replace("克隆", "")
                .replace("clone", "", ignoreCase = true)
                .trim().trim('（', ')', '(', '）', '·', '-', ' ')
            if (base.isNotEmpty()) {
                options.firstOrNull { it !== cloneOption && it.text!!.trim() == base }
                    ?.let { return ResolverPick(it, pick.rule + "+main") }
            }
        }
        val main = options.firstOrNull { !isCloneOption(it.text!!) && it !== cloneOption }
        return ResolverPick(main, pick.rule + "+main")
    }

    private fun pollFrame(device: Device, timeoutMs: Long, matches: (Frame) -> Boolean): Frame? {
        val deadline = device.nowMs() + timeoutMs
        while (true) {
            val frame = device.capture()
            if (matches(frame)) return frame
            val before = device.nowMs()
            val remaining = deadline - before
            if (remaining <= 0) return null
            // Poll even when accessibility events are quiet: the resolver can appear late.
            Thread.sleep(minOf(150L, remaining))
            if (device.nowMs() <= before) return null
        }
    }

    private fun resolveCloneResolverOnce(device: Device, wantClone: Boolean): Boolean? {
        val frame = pollFrame(device, 1200, ::isCloneResolver) ?: return null
        runCatching {
            val nodes = frame.nodes().toList()
            device.debugLog("resolver pkg=${frame.packageName} act=${frame.activityName} wantClone=$wantClone nodes=${nodes.size}")
            // 只记带文字的节点：荣耀的选择器里系统 UI 的空容器节点太多，take(60) 会把「小红书」选项截掉。
            nodes.filter { !it.text.isNullOrBlank() || !it.desc.isNullOrBlank() }.take(80).forEach { n ->
                device.debugLog("resolver text t=${n.text} d=${n.desc} id=${n.id} c=${n.className} kids=${n.children.size} b=${n.bounds}")
            }
        }
        val pick = selectResolverOption(frame, wantClone)
        runCatching { device.debugLog("resolver rule=${pick.rule}") }
        val option = pick.node ?: return false
        runCatching { device.debugLog("resolver picked t=${option.text} d=${option.desc} id=${option.id} c=${option.className} kids=${option.children.size} b=${option.bounds}") }
        return device.press(Target(option.bounds, option), long = false) &&
            pollFrame(device, 1500) { !isCloneResolver(it) } != null
    }

    /**
     * Reuses the existing resolver handling after [Device.launchInstance]: if a resolver appears
     * (e.g. vivo intercepting a clone launch), clicks the matching option with one retry; if no
     * resolver appears, preserves [launched].
     */
    internal fun resolveCloneAfterLaunch(device: Device, wantClone: Boolean, launched: Boolean): Boolean =
        when (resolveCloneResolverOnce(device, wantClone)) {
            true -> true
            null -> launched
            false -> resolveCloneResolverOnce(device, wantClone) == true
        }

    // Runner fills with before actions run; reject invalid results before launching anything.
    internal fun launchInstanceError(step: Step): String? {
        val instance = step.with["instance"] ?: return null
        return if (instance is JsonPrimitive && instance.isString && instance.content in setOf("main", "clone")) null
        else "launch with.instance 必须为 main 或 clone，实际值：$instance"
    }

    /**
     * The first chat-list row (from the screenshot, for an empty tree) whose name, read by OCR
     * beside the avatar, contains none of `skip`: entries that are not chats (official accounts,
     * news, the team account) are passed over. The target is the whole row.
     */
    private fun chatRow(frame: Frame, spec: JsonObject): Target? {
        val skip = spec["skip"]?.let(::strings).orEmpty().map { it.filterNot(Char::isWhitespace) }
        val shot = frame.screenshot ?: return null
        for ((avatar, name) in chatRows(shot)) {
            val read = frame.ocrLine(name)?.text?.filterNot(Char::isWhitespace) ?: continue
            if (skip.none { it in read }) return Target(Box(avatar.left, avatar.top, (0.95 * shot.width).toInt(), avatar.bottom))
        }
        return null
    }

    /**
     * Text read by OCR, for apps whose tree has no text (WeChat). `region` or `near` (see
     * [area]) limits it to part of the screen. Matching is the same as `text`
     * (whitespace ignored, since OCR spaces vary). The target is a point: no node.
     */
    /**
     * 区域里那一行字（只识别、不检测）：`{"ocrLine": {"region": [l,t,r,b]}}`，region 是屏幕比例。
     * 返回的 Target 带着识别出的文字，`read` 会把它存进变量——微信这类没有无障碍文本的界面靠这个读昵称。
     */
    private fun ocrLine(frame: Frame, spec: JsonObject): Target? {
        val r = (spec["ocrLine"] as? JsonObject)?.get("region")?.let(::region) ?: return null
        val box = Box((r[0] * frame.width).toInt(), (r[1] * frame.height).toInt(), (r[2] * frame.width).toInt(), (r[3] * frame.height).toInt())
        val hit = frame.ocrLine(box) ?: return null
        val text = hit.text.trim()
        if (text.isEmpty()) return null
        return Target(hit.bounds, UiNode(text = text, bounds = hit.bounds))
    }

    /**
     * OCR 锚点右边一格的中心点：`{"ocrCellRight": {"text": "拍摄照片", "cell": 0.25}}`。
     * 微信相册是自绘网格、无障碍树里没有任何节点，所以“相机按钮占掉第一格”只能靠 OCR 判断：
     * 认出「拍摄照片」那颗后，最新一张图就在它右边 `cell` 个屏宽处。
     */
    private fun ocrCellRight(frame: Frame, spec: JsonObject): Target? {
        val arg = (spec["ocrCellRight"] as? JsonObject) ?: return null
        val want = arg["text"]?.jsonPrimitive?.content?.filterNot(Char::isWhitespace) ?: return null
        val cell = arg["cell"]?.jsonPrimitive?.double ?: 0.25
        val box = area(frame, spec)
        val hit = ocrHits(frame, box).firstOrNull { it.second.contains(want) }?.first ?: return null
        val x = Math.round(hit.bounds.centerX + cell * frame.width).toInt()
        val y = hit.bounds.centerY
        if (x !in 0..frame.width) return null
        return Target(Box(x, y, x + 1, y + 1))
    }

    /** First OCR text match, offset from its center by fractions of the screen width/height. */
    private fun ocrAt(frame: Frame, spec: JsonObject): Target? {
        val arg = spec.getValue("ocrAt").jsonObject
        val want = arg.getValue("text").jsonPrimitive.content.filterNot(Char::isWhitespace)
        val dx = arg.getValue("dx").jsonPrimitive.double
        val dy = arg.getValue("dy").jsonPrimitive.double
        require(want.isNotEmpty() && dx.isFinite() && dy.isFinite()) { "ocrAt needs non-blank text and finite dx/dy" }
        val box = area(frame, spec)
        val hit = ocrHits(frame, box).firstOrNull { want in it.second }?.first ?: return null
        // unit=anchor：dx/dy 以锚点文字框的宽/高为单位（跟字体、dpi 一起缩放，跨设备比屏宽/屏高比例稳）
        val anchor = arg["unit"]?.jsonPrimitive?.content == "anchor"
        val bw = (hit.bounds.right - hit.bounds.left).toDouble().takeIf { anchor && it > 0 } ?: frame.width.toDouble()
        val bh = (hit.bounds.bottom - hit.bounds.top).toDouble().takeIf { anchor && it > 0 } ?: frame.height.toDouble()
        val x = Math.round(hit.bounds.centerX + dx * bw)
        val y = Math.round(hit.bounds.centerY + dy * bh)
        if (x < 0 || x >= frame.width || y < 0 || y >= frame.height) return null
        return Target(Box(x.toInt(), y.toInt(), x.toInt() + 1, y.toInt() + 1))
    }

    private fun ocrText(frame: Frame, spec: JsonObject): Target? {
        val want = spec.getValue("ocrText").jsonPrimitive.content.filterNot(Char::isWhitespace)
        val exact = spec["exact"]?.jsonPrimitive?.boolean == true
        val box = area(frame, spec) // validates region/near even when there is no screenshot yet (the dry run)
        frame.screenshot ?: return null
        return match(ocrHits(frame, box), want, exact)?.let { Target(it.bounds) }
    }

    /**
     * 截图 OCR 读出区域内全部文字（从上到下、同行从左到右），`\n` 拼接。
     * 供无障碍树为空的 App（微信）用：`read` 存整段文字，`collect` 把每行当作子项收成数组。
     * 支持可选 `region`、`skip`（`|` 分隔）与 `match`（正则，只保留匹配的 OCR 行）。
     */
    private fun ocrAllText(frame: Frame, spec: JsonObject): Target? {
        val obj = spec["ocrAllText"] as? JsonObject ?: throw IllegalArgumentException("ocrAllText needs an object")
        val regionSpec = obj["region"]?.let(::region)
        val skip = obj["skip"]?.jsonPrimitive?.content
            ?.split("|")?.map(String::trim)?.filter(String::isNotEmpty).orEmpty()
        val match = obj["match"]?.jsonPrimitive?.content?.let { Regex(it) }
        val shot = frame.screenshot ?: return null
        val box = regionSpec?.let { r ->
            Box((r[0] * shot.width).toInt(), (r[1] * shot.height).toInt(), (r[2] * shot.width).toInt(), (r[3] * shot.height).toInt())
        }
        val lines = frame.ocr(box)
            .map { hit -> hit to hit.text.filterNot(Char::isWhitespace) }
            .filter { (_, text) -> text.isNotEmpty() }
            .filter { (_, text) -> skip.none { w -> w.filterNot(Char::isWhitespace) in text } }
            .filter { (_, text) -> match == null || match.containsMatchIn(text) }
            .sortedWith(compareBy({ it.first.bounds.top }, { it.first.bounds.left }))
        if (lines.isEmpty()) return null
        val bounds = box ?: Box(0, 0, shot.width, shot.height)
        val children = lines.map { (hit, text) -> UiNode(text = text, bounds = hit.bounds) }
        return Target(bounds, UiNode(text = lines.joinToString("\n") { it.second }, bounds = bounds, children = children))
    }

    /**
     * 锚点文字按 ocrAt 的 dx/dy/unit 规则算出一个点，再取该点下方最近的纯数字 OCR 框的文本。
     * 用于「爱心图标下方的数字」：底栏数字的 OCR 顺序按框的 top 排（tiny y 差会打乱从左到右），
     * lastnum 会拿到别的数（2026-12-18 实测拿到了最左边的点赞数）。
     */
    private fun ocrUnder(frame: Frame, spec: JsonObject): Target? {
        val arg = spec.getValue("ocrUnder").jsonObject
        val want = arg.getValue("text").jsonPrimitive.content.filterNot(Char::isWhitespace)
        val dx = arg.getValue("dx").jsonPrimitive.double
        val dy = arg.getValue("dy").jsonPrimitive.double
        val anchor = arg["unit"]?.jsonPrimitive?.content == "anchor"
        val box = area(frame, spec)
        val hits = ocrHits(frame, box)
        val anchorHit = hits.firstOrNull { want in it.second }?.first ?: return null
        val bw = (anchorHit.bounds.right - anchorHit.bounds.left).toDouble().takeIf { anchor && it > 0 } ?: frame.width.toDouble()
        val bh = (anchorHit.bounds.bottom - anchorHit.bounds.top).toDouble().takeIf { anchor && it > 0 } ?: frame.height.toDouble()
        val px = anchorHit.bounds.centerX + dx * bw
        val py = anchorHit.bounds.centerY + dy * bh
        val below = hits.map { it.first }
            .filter { h ->
                val cx = h.bounds.centerX.toDouble()
                val cy = h.bounds.centerY.toDouble()
                val text = h.text.filterNot(Char::isWhitespace)
                text.isNotEmpty() && text.all(Char::isDigit) &&
                    kotlin.math.abs(cx - px) <= 0.9 * bw &&
                    cy > py + 0.3 * bh && cy < py + 3.0 * bh
            }
            .minByOrNull { kotlin.math.abs(it.bounds.centerY - py) }
            ?: return null
        val t = below.text.filterNot(Char::isWhitespace)
        return Target(below.bounds, UiNode(text = t, bounds = below.bounds))
    }

    /** OCR hits in `box` (null: whole screen), each paired with its text, whitespace stripped (OCR spaces vary). */
    private fun ocrHits(frame: Frame, box: Box?): List<Pair<TextHit, String>> = frame.ocr(box).map { it to it.text.filterNot(Char::isWhitespace) }

    /** The first hit equal to `want`, or (unless `exact`) the first containing it; both sides already whitespace-stripped. */
    private fun match(hits: List<Pair<TextHit, String>>, want: String, exact: Boolean): TextHit? =
        (hits.firstOrNull { it.second == want } ?: if (exact) null else hits.firstOrNull { want in it.second })?.first

    /** Exact match first, then the first node containing the text. */
    // `"exact": true` turns off the contains fallback, for short labels like "消息" that longer ones ("精华消息") contain.
    private fun byField(field: (UiNode) -> String?) = Finder { frame, spec, _ ->
        val want = spec.values.first().jsonPrimitive.content
        val exact = spec["exact"]?.jsonPrimitive?.boolean == true
        // `"clickable": true` 只认节点自己可点的那种：同屏里“0 关注”是统计标签（clickable=false），
        // 真正的关注按钮才 clickable=true，靠这一条把两者分开，不用坐标也不用 id（抖音的 id 是混淆串）。
        val onlyClickable = spec["clickable"]?.jsonPrimitive?.boolean == true
        val nodes = frame.nodes().filter { field(it) != null && (!onlyClickable || it.clickable) }.toList()
        val hit = nodes.firstOrNull { field(it)!!.trim() == want }
            ?: if (exact) null else nodes.firstOrNull { want in field(it)!! }
        hit?.let { Target(it.bounds, it) }
    }

    private val anchorFields = setOf("text", "desc", "id")

    /**
     * 锚点右边、同一行的第一个节点（`leftOf` 的镜像）。
     * 用在微信相册（`{"rightOf": "拍摄照片"}`）及小红书切号箭头（`{"rightOf": {"desc": "头像"}, "clickable": true, "allowBlank": true}`）。
     */
    private fun rightOf(frame: Frame, spec: JsonObject, registry: Registry): Target? =
        beside("rightOf", right = true, frame, spec, registry)

    private fun leftOf(frame: Frame, spec: JsonObject, registry: Registry): Target? =
        beside("leftOf", right = false, frame, spec, registry)

    private fun beside(name: String, right: Boolean, frame: Frame, spec: JsonObject, registry: Registry): Target? {
        val value = spec.getValue(name)
        val onlyClickable = spec["clickable"]?.jsonPrimitive?.boolean == true
        val allowBlank = spec["allowBlank"]?.jsonPrimitive?.boolean == true
        val onlyBlank = spec["blank"]?.jsonPrimitive?.boolean == true
        val overlap = spec["overlap"]?.jsonPrimitive?.boolean == true
        val anchorOnScreen = spec["anchorOnScreen"]?.jsonPrimitive?.boolean == true
        val anchorAbove = spec["anchorAbove"]?.takeIf { it is JsonPrimitive && it.isString }?.jsonPrimitive?.content
        val wantClass = spec["class"]?.let {
            require(it is JsonPrimitive && it.isString && it.content.isNotBlank()) { "$name class needs non-blank text" }
            it.content
        }
        val anchor = when (value) {
            is JsonPrimitive -> {
                require(value.isString && value.content.isNotBlank()) { "$name needs non-blank text" }
                frame.nodes().firstOrNull {
                    it.text?.contains(value.content) == true || it.desc?.contains(value.content) == true
                }
            }
            is JsonObject -> {
                val key = value.keys.firstOrNull()
                require(key in anchorFields && value.keys.count { it in anchorFields } == 1) {
                    "$name object needs one of text, desc, id"
                }
                val want = value.getValue(key!!)
                require(want is JsonPrimitive && want.isString && want.content.isNotBlank()) {
                    "$name.$key needs non-blank text"
                }
                registry.find(frame, value)?.node
            }
            else -> throw IllegalArgumentException("$name needs non-blank text or an anchor object")
        } ?: return null
        if (anchorOnScreen) {
            val b = anchor.bounds
            if (!(b.right > b.left && b.bottom > b.top && b.left >= 0 && b.top >= 0 &&
                    b.right <= frame.width && b.bottom <= frame.height)) return null
        }
        if (anchorAbove != null) {
            // 2026-12-19 小红书：文案还必须完全在「说点什么...」那一栏之上（树里底部输入条）。
            val bar = frame.nodes().firstOrNull {
                it.text?.contains(anchorAbove) == true || it.desc?.contains(anchorAbove) == true
            } ?: return null
            if (anchor.bounds.bottom > bar.bounds.top) return null
        }
        return frame.nodes().filter {
            it !== anchor &&
                (if (onlyBlank) it.text.isNullOrBlank() && it.desc.isNullOrBlank() else (allowBlank || !it.text.isNullOrBlank())) &&
                (!onlyClickable || it.clickable) &&
                (wantClass == null || it.className?.endsWith(wantClass, ignoreCase = true) == true) &&
                (if (overlap) anchor.bounds.top < it.bounds.bottom && it.bounds.top < anchor.bounds.bottom
                else anchor.bounds.centerY in it.bounds.top..it.bounds.bottom) &&
                (if (right) it.bounds.left >= anchor.bounds.right else it.bounds.right <= anchor.bounds.left)
        }.minByOrNull { if (right) it.bounds.left - anchor.bounds.right else anchor.bounds.left - it.bounds.right }
            ?.let { Target(it.bounds, it) }
    }

    /**
     * Node whose `className` ends with the wanted value: a bare name like `EditText` matches any
     * package (`android.widget.EditText`), and a fully qualified name matches itself too, since a
     * string trivially ends with itself. Multiple hits: the largest by area (the input box is
     * usually the biggest editable area), first found on a tie.
     */
    private fun byClass(frame: Frame, spec: JsonObject, registry: Registry): Target? {
        val want = spec.getValue("class").jsonPrimitive.content
        return frame.nodes().filter { it.className?.endsWith(want) == true }
            .maxByOrNull { it.bounds.area }
            ?.let { Target(it.bounds, it) }
    }

    /**
     * A point given as a dp offset from one horizontal edge and one vertical edge of the screen
     * (for trees with no usable bounds at all, e.g. WeChat's scan page and its own album preview:
     * a single node with bounds [0,0][0,0]). `px = round(dp * density)`, then anchored to
     * [Frame.width]/[Frame.height] so a `right`/`bottom` offset tracks the real edge rather than
     * a baked-in pixel. No node: the target is the point alone, as a 1×1 box.
     *
     * `fallback`: `[dx, dy]` dp offsets (same edges as the main point), tried in order after it.
     * The first candidate that lands on screen wins; this is what makes a coordinate patch
     * survive a screen size it was not tuned for (E2), rather than failing outright.
     */
    private fun at(frame: Frame, spec: JsonObject, registry: Registry): Target {
        val at = spec.getValue("at").jsonObject
        // `"unit": "fraction"`：值是 0..1 的比例（按屏幕宽/高），换机型不用改包；
        // 缺省 dp（× density）。比例坐标用在自绘页面上（微信扫一扫/相册），那里没有节点可找。
        val fraction = spec["unit"]?.jsonPrimitive?.content == "fraction"
        fun value(key: String): Double? = at[key]?.jsonPrimitive?.double
        val left = value("left")
        val right = value("right")
        val top = value("top")
        val bottom = value("bottom")
        require((left == null) != (right == null)) { "at needs exactly one of left, right" }
        require((top == null) != (bottom == null)) { "at needs exactly one of top, bottom" }
        val fallback = spec["fallback"]?.jsonArray?.map { pair ->
            pair.jsonArray.map { it.jsonPrimitive.int }.also { require(it.size == 2) { "fallback entries are [dx, dy]" } }
        }
        require(fallback == null || fallback.isNotEmpty()) { "fallback must not be empty" }
        fun px(v: Double, of: Int): Int {
            require(v >= 0) { "at values must be non-negative" }
            return Math.round(if (fraction) v * of else v * frame.density).toInt()
        }
        val offsets = listOf(0 to 0) + fallback.orEmpty().map { it[0] to it[1] }
        val box = offsets.firstNotNullOfOrNull { (dx, dy) ->
            val x = left?.let { px(it + dx, frame.width) } ?: (frame.width - px(right!! + dx, frame.width))
            val y = top?.let { px(it + dy, frame.height) } ?: (frame.height - px(bottom!! + dy, frame.height))
            Box(x, y, x + 1, y + 1).takeIf { x in 0..frame.width && y in 0..frame.height }
        } ?: error("at: every candidate is out of bounds")
        return Target(box)
    }

    /**
     * Item N (negative counts from the end) of a list: the direct children of the container
     * found by `in`, or of the scrollable node or list view with the most such children,
     * that hold something actionable, ordered top to bottom. The target is the item's largest
     * actionable node, innermost on a tie: QQ handles taps on an inner same-size row, and in
     * chats the message bubble rather than the (also long-clickable) avatar.
     * shortcut: tuned on QQ and Quark 2026-10 trees only; recheck for WeChat (M3).
     */
    private fun listItem(frame: Frame, spec: JsonObject, registry: Registry): Target? {
        val index = spec.getValue("listItem").jsonPrimitive.int
        val container = spec["in"]?.let { registry.find(frame, it.jsonObject)?.node }
            // Not just the largest scrollable: QQ and Quark wrap the real list in a same-size pager,
            // and a list that fits one screen is not scrollable (QQ with few chats).
            ?: frame.nodes().filter { it.scrollable || it.className?.endsWith("RecyclerView") == true || it.className?.endsWith("ListView") == true }
                .maxWithOrNull(compareBy<UiNode> { list -> list.children.count { it.walk().any(::actionable) } }.thenBy { it.bounds.area })
            ?: return null
        val items = container.children.filter { item -> item.walk().any(::actionable) }.sortedBy { it.bounds.top }
        val item = items.getOrNull(if (index < 0) items.size + index else index) ?: return null
        val actionables = item.walk().filter(::actionable).toList()
        val largest = actionables.maxOf { it.bounds.area }
        val node = actionables.last { it.bounds.area == largest }
        return Target(node.bounds, node)
    }

    /**
     * The bottom-most message bubble in the chat (the largest scrollable list). A message has a
     * long-pressable bubble narrower than the list; system notices (recalls, joins, 精华) are
     * full-width rows, so they are skipped. Based on QQ chat trees for text, image, video, voice.
     */
    private fun lastMessage(frame: Frame, spec: JsonObject, registry: Registry): Target? {
        val list = frame.nodes().filter { it.scrollable }.maxByOrNull { it.bounds.area } ?: return null
        val width = list.bounds.right - list.bounds.left
        for (item in list.children.sortedByDescending { it.bounds.top }) {
            val bubble = item.walk().filter { it.longClickable && it.bounds.right - it.bounds.left < width }
                .maxByOrNull { it.bounds.area } ?: continue
            return Target(bubble.bounds, bubble)
        }
        return null
    }

    /** Below this many characters, a hit doesn't count as a found reply (T-009). */
    private const val MIN_REPLY_LEN = 8

    /**
     * The node anywhere in the tree whose text (or, missing that, desc) is longest: a chat
     * app's reply, meant to be read once into a variable by the step's `save`. Skips `EditText`
     * and everything under it, so an input box's placeholder is never mistaken for the reply.
     * Below [MIN_REPLY_LEN] characters doesn't count as found.
     */
    private fun longestText(frame: Frame, spec: JsonObject, registry: Registry): Target? {
        fun candidates(node: UiNode): Sequence<UiNode> =
            if (node.className?.endsWith("EditText") == true) emptySequence()
            else sequenceOf(node) + node.children.asSequence().flatMap(::candidates)
        val best = (frame.tree?.let(::candidates) ?: emptySequence())
            .mapNotNull { node -> (node.text?.takeIf(String::isNotBlank) ?: node.desc?.takeIf(String::isNotBlank))?.let { node to it } }
            .maxByOrNull { it.second.length }
        return best?.takeIf { it.second.length >= MIN_REPLY_LEN }?.let { (node, _) -> Target(node.bounds, node) }
    }

    /**
     * Every text node in the tree, top to bottom (same top: left to right), newline-joined: a
     * provider's whole reply assembled from many text nodes (Doubao), for one `save` (T-023).
     * `{"allText": {"region": [left, top, right, bottom]}}` limits which nodes count to a
     * screen-fraction rectangle (omitted: the whole screen) — a caller should always give one,
     * or a title bar or toolbar's own text gets mixed in. Single characters (trimmed length < 2,
     * e.g. a counter badge) are skipped as noise. Reads the tree only: no screenshot, no OCR.
     * The target's node carries the joined text as its `text`, the way [longestText] does.
     */
    private fun allText(frame: Frame, spec: JsonObject, registry: Registry): Target? {
        val box = (spec["allText"] as? JsonObject)?.get("region")?.let(::region)?.let { r ->
            Box((r[0] * frame.width).toInt(), (r[1] * frame.height).toInt(), (r[2] * frame.width).toInt(), (r[3] * frame.height).toInt())
        }
        // 用两个锚点夹出区间，因为豆包把「我们的提问」「回复」「工具条」都画在同一个屏幕上：
        // `after`（提问的开头）决定从哪往下取，`before`（复制/重新生成这类工具条）决定到哪为止。
        // 任一锚点找不到就返回 null，让包里的 assert 中止整轮，绝不猜。
        val specObj = spec["allText"] as? JsonObject
        fun words(key: String): List<String>? = specObj?.get(key)?.jsonPrimitive?.content
            ?.split("|")?.map(String::trim)?.filter(String::isNotEmpty)
        fun hits(key: String): List<UiNode>? {
            val list = words(key) ?: return null
            return frame.nodes().filter { node -> list.any { w -> node.text?.contains(w) == true || node.desc?.contains(w) == true } }.toList()
        }
        val afterHits = hits("after")
        val beforeHits = hits("before")
        if (words("after") != null && afterHits.isNullOrEmpty()) return null
        if (words("before") != null && beforeHits.isNullOrEmpty()) return null
        val afterBottom = afterHits?.maxOfOrNull { it.bounds.bottom }
        // before 锚点只看 after 下面的命中：豆包多条回复各带一排「复制/重新生成」工具条，
        // 取全局最小 top 会把范围截在上一条回复的工具条上（什么都读不到）。
        val beforeTop = beforeHits
            ?.filter { afterBottom == null || it.bounds.top >= afterBottom }
            ?.minOfOrNull { it.bounds.top }
        // 豆包会在回复区里插检索提示条（"搜索 N 个关键词…"），用 skip 词表把它挡掉。
        val skip = words("skip").orEmpty()
        val lines = frame.nodes()
            .filter { node -> skip.none { w -> node.text?.contains(w) == true } }
            // 计数徽标是纯数字（如 "50"）：只丢这类，不再按长度丢——像「凤」这种一字账号名是真名字。
            .mapNotNull { node ->
                node.text?.trim()?.takeIf { it.isNotEmpty() && !it.all(Char::isDigit) }?.let { node.bounds to it }
            }
            .filter { (bounds, _) -> box == null || (bounds.centerX in box.left..box.right && bounds.centerY in box.top..box.bottom) }
            .filter { (bounds, _) -> afterBottom == null || bounds.top >= afterBottom!! }
            .filter { (bounds, _) -> beforeTop == null || bounds.bottom <= beforeTop!! }
            .sortedWith(compareBy({ it.first.top }, { it.first.left }))
        val joined = lines.joinToString("\n") { it.second }
        if (joined.isEmpty()) return null
        val bounds = box ?: Box(0, 0, frame.width, frame.height)
        return Target(bounds, UiNode(text = joined, bounds = bounds))
    }

    /**
     * The rows of a `collect` step (T-012): the container's direct children, each reduced to
     * [UiNode.label] (own text/desc, or the first one found below it); a null label, or one
     * matching any of `with.exclude`, is skipped. Never recurses into a row looking for more rows.
     */
    fun collect(container: UiNode?, with: Map<String, JsonElement>): JsonArray {
        val exclude = with["exclude"]?.let(::strings).orEmpty()
        val rows = container?.children.orEmpty().mapNotNull { it.label }.filter { label -> exclude.none { it in label } }
        return JsonArray(rows.map(::JsonPrimitive))
    }

    private fun actionable(node: UiNode) = node.clickable || node.longClickable

    private fun strings(arg: JsonElement): List<String> = arg.jsonArray.map { it.jsonPrimitive.content }

    /** `[left, top, right, bottom]` as fractions of the screen, checked when the pack loads. */
    private fun region(arg: JsonElement): List<Double> = arg.jsonArray.map { it.jsonPrimitive.double }.also { r ->
        require(r.size == 4 && r.all { it in 0.0..1.0 } && r[0] < r[2] && r[1] < r[3]) { "region is [left, top, right, bottom], fractions 0..1" }
    }

    /**
     * The part of the screen to OCR (null: all of it; a whole-screen OCR takes 3–5 s on the phone):
     * - `"region": [left, top, right, bottom]`, fractions of the screen;
     * - `"near": f`, a full-width band reaching f of the screen height above and below what the run
     *   last acted on ([Frame.focus]), e.g. the menu a long-press opens beside a message. A find on
     *   the frame an expectation just held on gets the same band, so it reuses that OCR.
     * Checked when the pack loads (the dry run has no screenshot, so only the arguments are read).
     */
    private fun area(frame: Frame, spec: JsonObject): Box? {
        val region = spec["region"]?.let(::region)
        val near = spec["near"]?.jsonPrimitive?.double?.also { require(it > 0 && it <= 1) { "near is a fraction of the screen height, 0..1" } }
        val shot = frame.screenshot ?: return null
        val (w, h) = shot.width to shot.height
        region?.let { r -> return Box((r[0] * w).toInt(), (r[1] * h).toInt(), (r[2] * w).toInt(), (r[3] * h).toInt()) }
        val focus = frame.focus ?: return null
        return near?.let { Box(0, maxOf(0, focus.top - (it * h).toInt()), w, minOf(h, focus.bottom + (it * h).toInt())) }
    }

    /** Words to look for: a list, or `{"text": [...]}` with `region` or `near` (see [area]) to OCR only part of the screen. */
    private fun texts(arg: JsonElement): Pair<List<String>, JsonObject?> =
        if (arg is JsonObject) strings(arg.getValue("text")) to arg else strings(arg) to null

    // The tree is still searched whole: it is cheap.
    private fun onScreen(frame: Frame, text: String, where: JsonObject? = null): Boolean =
        frame.nodes().any { node -> listOfNotNull(node.text, node.desc).any { text in it } } ||
            frame.ocr(where?.let { area(frame, it) }).any { text in it.text }

    /**
     * Whether OCR (not the tree) shows any of the words, for apps whose tree has no text
     * (WeChat). `arg` is one word or a list, or `{"text": …, "region": …, "near": …, "exact": …}`
     * like `anyText`'s object form, judged by OCR: `region`/`near` limit where OCR runs (see
     * [area]), `exact` turns off the contains fallback (see [match]). Matching ignores
     * whitespace, like `text`/`ocrText`.
     */
    private fun ocrAnyText(frame: Frame, arg: JsonElement): Boolean {
        val (words, where) = if (arg is JsonObject) wordsOf(arg.getValue("text")) to arg else wordsOf(arg) to null
        val exact = where?.get("exact")?.jsonPrimitive?.boolean == true
        val hits = ocrHits(frame, where?.let { area(frame, it) })
        return words.any { match(hits, it.filterNot(Char::isWhitespace), exact) != null }
    }

    private fun wordsOf(arg: JsonElement): List<String> = if (arg is JsonArray) strings(arg) else listOf(arg.jsonPrimitive.content)
}
