package dev.phoneagent.core.run

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.ext.Registry
import dev.phoneagent.core.pack.Expr
import dev.phoneagent.core.pack.Pack
import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressKey
import dev.phoneagent.core.pack.Site
import dev.phoneagent.core.pack.Step
import dev.phoneagent.core.pack.TargetSpec
import dev.phoneagent.core.pack.eval
import dev.phoneagent.core.pack.fill
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private const val MAX_BACKS = 10
private const val LAUNCH_CHECK_MS = 5_000L   // 豆包这类冷启动要 3–4 秒；1.5 秒就按返回会把 App 按回去
private const val USER_WAIT_MS = 20_000L

/** Action steps a [Cadence] waits before (T-021); `launch` and non-action steps are excluded. */
/**
 * 单步硬上限：任何一步（含 OCR 期望、滚动、等待）超过它就中止整轮。
 * 存在的理由：微信这类树是空的界面只能靠 OCR，OCR 一帧要 1–3 秒；一旦某步的期望永远不成立，
 * 循环会一直转，用户看到的是“目标 App 卡住不动”。宁可报错，也不让机器人在手机上磨。
 */
private const val STEP_DEADLINE_MS = 60_000L
private const val DEFAULT_SCROLL_MAX = 200

private val DEFAULT_SCROLL_WITH = mapOf(
    "from" to JsonArray(listOf(JsonPrimitive(0.5), JsonPrimitive(0.75))),
    "to" to JsonArray(listOf(JsonPrimitive(0.5), JsonPrimitive(0.5))),
    "ms" to JsonPrimitive(400L),
    "unit" to JsonPrimitive("fraction"),
)

private val ACTIONS_WITH_CADENCE = setOf("tap", "click", "long", "type", "swipe", "submitProof")

/** How a step ended. The `SITE_` ones are `http` steps: see [answer]. */
enum class Outcome {
    SUCCESS, MISSING, WRONG_APP, NO_EFFECT, ACTION_FAILED,
    SITE_AUTH, SITE_DENIED, SITE_BUSY, SITE_DOWN, SITE_UNKNOWN, SITE_CHANGED, SITE_REFUSED,
}

/**
 * One step of the run trajectory: which finder hit, where, and how long each phase
 * took. No screen text, so it can be kept and later replayed by the learning mode.
 */
data class StepTrace(
    val index: Int,
    val action: String,
    val finderIndex: Int?,
    val bounds: Box?,
    val findMs: Long,
    val actMs: Long,
    val settleMs: Long,
    val checkMs: Long,
    val attempts: Int,
    val outcome: Outcome,
    val note: String? = null,
)

/** [reason]: why the run stopped, null if it finished. [skipped]: the failures the pack said to skip. */
data class RunResult(val packId: String, val steps: List<StepTrace>, val reason: String?, val skipped: List<String> = emptyList()) {
    val ok: Boolean get() = reason == null
}

/** 交卷：截图 → 上传 → 写提交记录。由 app 实现（它有 Device 与 Client）。 */
interface Proof {
    /** 成功返回提交记录的 id（或上传后的 url），失败返回站点/设备给的原因。 */
    fun submit(taskId: String): Result<String>
    fun submit(taskId: String, account: String, instance: String): Result<String> = submit(taskId)
}

/** Hears about a run while it goes, so the UI can draw progress. Teach / skip / stop for debug runs joins in M4. */
fun interface RunObserver {
    fun onStep(trace: StepTrace)

    /** A step failed. The run never waits for anyone: it skips the step or stops, as the pack says. */
    fun onStuck(reason: String) {}
}

/**
 * Runs a validated pack step by step: find (cheapest finder first), act, wait until
 * the UI settles, check the expectation. "Still loading" waits without using up a
 * retry; "no effect" retries the action, but only if the target is still there.
 * `http` steps call the pack's site through [http]; `let`, `when` and `forEach` bind
 * variables, branch and loop on what the site returned.
 */
class Runner(
    private val device: Device,
    private val registry: Registry = Builtins.registry,
    private val observer: RunObserver = RunObserver {},
    private val http: Http? = null,
    private val proof: Proof? = null,
    /** Vars the caller injects (e.g. `task.id`); merged under the built-in ones, which always win on a shared key. */
    private val initial: Map<String, JsonElement> = emptyMap(),
    /** Waits before an action step (T-021), so the run doesn't tap at machine speed. Null: no wait, current behaviour. */
    private val cadence: Cadence? = null,
    /** 任务级进度（T-019）：`progressGuard` / `progressDone` 用它查重与记账。Null：两个动作都当“没做过”。 */
    private val progress: Progress? = null,
    private val instances: InstanceCatalog? = null,
    /** 每步开始时与长等待中被询问；返回 true 就停在最近的边界上。 */
    private val cancel: () -> Boolean = { false },
) {
    /**
     * The frame the last expectation held on. Nothing has acted since, so the next step's first
     * find looks at it instead of capturing again: with OCR that saves a whole recognition (~3 s).
     */
    private var settled: Frame? = null
    /** 相位是否已经等过（每次 [run] 重置）。 */
    private var phased = false

    /** Where the last action landed: frames carry it as [Frame.focus]. */
    private var acted: Box? = null

    /** What the last screen step's expectation confirmed: the next step starts there. */
    private var screen: JsonObject? = null

    /** The last frame the runner perceived; a missing target is judged against the screen it saw. */
    private var lastSeen: Frame? = null

    /**
     * What the hit target gives the step's `save`, set by [runStep] the moment it finds a target
     * and read right back out by [screenStep] (I3: never through [StepTrace]). A plain action
     * saves the node's text as a [JsonPrimitive]; `collect` saves a [kotlinx.serialization.json.JsonArray]
     * of row labels. Cleared once read.
     */
    private var savedValue: JsonElement? = null
    private var instanceProblem: String? = null

    private val traces = mutableListOf<StepTrace>()
    private val skipped = mutableListOf<String>()
    private var cancelled = false

    fun run(pack: Pack): RunResult {
        phased = false
        cancelled = false
        traces.clear()
        skipped.clear()
        screen = null
        instanceProblem = null
        var vars = initial
        if (pack.site != null) {
            val http = http ?: return RunResult(pack.id, emptyList(), "这个任务包要连网站，但还没有登录网站")
            vars = vars + mapOf("me" to buildJsonObject { put("id", http.userId) })
        }
        val reason = block(pack, pack.steps, vars, "")
        return RunResult(pack.id, traces.toList(), reason, skipped.toList())
    }

    private fun recordCancel(index: Int, detail: String): String {
        val trace = StepTrace(index, "cancel", null, null, 0, 0, 0, 0, 0, Outcome.ACTION_FAILED, note = "已手动停止")
        traces += trace
        observer.onStep(trace)
        return "已手动停止（$detail）"
    }

    /** Runs [steps] in order with the variables in [outer]; returns why the run stops, or null. */
    private fun block(pack: Pack, steps: List<Step>, outer: Map<String, JsonElement>, at: String): String? {
        var vars = outer
        for ((index, step) in steps.withIndex()) {
            if (cancelled || cancel()) {
                cancelled = true
                return recordCancel(index, "${at}第 ${index + 1} 步前")
            }
            val where = "${at}第 ${index + 1} 步"
            // T-021: a human pause before tap/long/type/submitProof, not before launch or a non-action step.
            // 相位只在本次运行的首个动作前等一次；`launch` 不算动作，所以第一下通常落在暂停/点赞上。
            if (step.cadence && step.action in ACTIONS_WITH_CADENCE) {
                if (cadence != null) {
                    if (!phased) { phased = true; cadence.waitPhase() } else cadence.waitAction()
                }
            }
            val failure = when {
                step.let != null -> null.also { step.let.forEach { (name, text) -> vars = vars + (name to Expr.parse(text).eval(vars)) } }
                step.cond != null -> run {
                    val value = Expr.parse(step.cond).eval(vars)
                    val ok = runCatching { value.jsonPrimitive.boolean }.getOrDefault(false)
                    runCatching { device.debugLog("cond ${step.cond} = $value → $ok") }
                    if (ok) block(pack, step.then!!, vars, "$where › ") else null
                }
                step.forEach != null -> forEach(pack, step, vars, where, index)
                step.action == "wait" -> {
                // 显式等待：包用它把“评论之间的间隔”和“动作之间的抖动”分开。
                val start = device.nowMs()
                val kind = step.with["kind"]?.jsonPrimitive?.content
                when (kind) {
                    "comment" -> cadence?.waitComment()
                    // 等豆包把话说完：固定毫秒，不掺随机，避免抓半截
                    "reply" -> Thread.sleep(step.with["ms"]?.jsonPrimitive?.content?.toLong() ?: 8000L)
                    else -> cadence?.waitAction()
                }
                val trace = StepTrace(index, "wait", null, null, 0, device.nowMs() - start, 0, 0, 0, Outcome.SUCCESS)
                traces += trace
                observer.onStep(trace)
                null
            }
            step.action == "verifyText" -> {
                // tap 成功只说明点到了按钮：这里等界面真的出现这段文字，才认“发出去了”。
                val startedAt = device.nowMs()
                val want = fill(step.with.getValue("text"), vars).jsonPrimitive.content
                val seen = waitFor(step.timeoutMs) { frame ->
                    frame.takeIf { f -> f.nodes().any { n -> n.text?.contains(want) == true || n.desc?.contains(want) == true } }
                } != null
                if (cancelled) return recordCancel(index, "${where}等待中")
                val trace = StepTrace(index, "verifyText", null, null, 0, device.nowMs() - startedAt, 0, 0, 1,
                    if (seen) Outcome.SUCCESS else Outcome.MISSING)
                traces += trace
                observer.onStep(trace)
                if (seen) null else (step.with["message"]?.let { failureText(it, vars) } ?: "界面上没有出现这段文字")
            }
            step.action == "progressGuard" -> {
                // 查重：这条 (平台, 账号, 任务) 已经做过吗？结果写进 step.save，包用 `when: "!done"` 决定要不要做。
                val key = progressKey(step, vars)
                val done = key != null && progress?.isDone(key) == true
                if (step.save != null && key != null) vars = vars + (step.save to JsonPrimitive(done))
                val trace = StepTrace(index, "progressGuard", null, null, 0, 0, 0, 0, 0, Outcome.SUCCESS, "key=${key?.serialize() ?: "null"} done=$done")
                traces += trace
                observer.onStep(trace)
                null
            }
            step.action == "progressDone" -> {
                val key = progressKey(step, vars)
                if (key != null) try { progress?.mark(key, "uploaded") } catch (e: Exception) { /* 存不进去不该毁掉这一轮 */ }
                null
            }
            step.action == "progressPending" -> {
                // 2026-12-19：给包一个「还有哪些账号没做过」的列表；全满时跳过豆包生成/账号循环。
                val platform = step.with["platform"]?.let { fill(it, vars).jsonPrimitive.content } ?: ""
                val task = step.with["task"]?.let { fill(it, vars).jsonPrimitive.content } ?: ""
                val instance = step.with["instance"]?.let { fill(it, vars) as? JsonPrimitive }
                    ?.takeUnless { it is JsonNull }?.content?.trim().orEmpty()
                val varName = step.with["accountsVar"]?.jsonPrimitive?.content ?: "accounts"
                val accounts = (vars[varName] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
                val pending = if (platform.isBlank() || task.isBlank()) emptyList() else
                    accounts.filter { progress?.isDone(ProgressKey(platform, it, task, instance)) != true }
                if (step.save != null) vars = vars + (step.save to JsonArray(pending.map(::JsonPrimitive)))
                null
            }
            step.action == "assert" -> {
                val expr = Expr.parse(step.with.getValue("expr").jsonPrimitive.content)
                val ok = expr.eval(vars).jsonPrimitive.content.toBoolean()
                if (ok) null else (step.with["message"]?.let { failureText(it, vars) } ?: "校验没通过")
            }
            step.action == "http" -> {
                    val (value, failure) = call(pack.site!!, index, step, vars, where)
                    if (value != null && step.save != null) vars = vars + (step.save to value)
                    failure
                }
                step.action == "submitProof" -> {
                    val (value, failure) = submitProof(index, step, vars, where)
                    if (value != null && step.save != null) vars = vars + (step.save to value)
                    failure
                }
                else -> {
                    val (value, failure) = screenStep(pack, index, step, vars, where)
                    if (step.save != null) {
                        val bound = value ?: when {
                            failure == null || step.onStuck in setOf("ignore", "skip") ->
                                if (step.action == "collect") JsonArray(emptyList()) else JsonPrimitive("")
                            else -> null
                        }
                        if (bound != null) vars = vars + (step.save to bound)
                    }
                    failure
                }
            }
            if (failure != null && (cancelled || !skip(step, failure))) return failure
        }
        return null
    }

    /** A failure the pack says to skip is reported at the end instead of stopping the run. */
    /**
     * A failure the pack says it can live with. `ignore` is for "already done" (a toggle that must
     * not be re-run): nothing is reported. `skip` is for a real miss the user should hear about.
     */
    /** 从 `with` 里填出 (平台, 账号, 任务, 实例)；缺前三项任一项就返回 null，调用方当作“无可查”，instance 缺省为空。 */
    private fun progressKey(step: Step, vars: Map<String, JsonElement>): ProgressKey? {
        val platform = step.with["platform"]?.let { fill(it, vars).jsonPrimitive.content } ?: return null
        val account = step.with["account"]?.let { fill(it, vars).jsonPrimitive.content } ?: return null
        val task = step.with["task"]?.let { fill(it, vars).jsonPrimitive.content } ?: return null
        if (platform.isBlank() || account.isBlank() || task.isBlank()) return null
        val instance = step.with["instance"]?.let { fill(it, vars) as? JsonPrimitive }
            ?.takeUnless { it is JsonNull }?.content?.trim().orEmpty()
        return ProgressKey(platform, account, task, instance)
    }

    private fun skip(step: Step, failure: String) = when (step.onStuck) {
        "ignore" -> !failure.startsWith(CLONE_SKIPPED)
        "skip" -> if (failure.startsWith(CLONE_SKIPPED)) false else true.also { skipped += failure }
        else -> false
    }

    /** One round per item; `key` drops repeated items, and a failed round is skipped if the `forEach` says so. */
    private fun forEach(pack: Pack, step: Step, vars: Map<String, JsonElement>, where: String, index: Int): String? {
        val items = Expr.parse(step.forEach!!).eval(vars).jsonArray
        // max guards against a site gone wrong (ten thousand rows would mean ten thousand rounds).
        if (items.size > step.max!!) return "$where：有 ${items.size} 项，超过上限 ${step.max}".also(observer::onStuck)
        // 诊断（守 I3：只记长度，不记内容）。绑定错值会让整轮点什么都没有，先量清楚每一项有多长。
        // 站点返回的行是对象，不是字符串：对象没有"长度"可记，统一记 -1。
        fun itemLen(e: JsonElement): Int = (e as? JsonPrimitive)?.content?.length ?: -1
        observer.onStep(
            StepTrace(
                index, "forEach", null, null, 0, 0, 0, 0, 0, Outcome.SUCCESS,
                note = "items=" + items.size + " lens=" + items.joinToString(",") { itemLen(it).toString() },
            ),
        )
        val seen = mutableSetOf<JsonElement>()
        for ((round, item) in items.withIndex()) {
            val inner = vars + (step.item!! to item)
            if (step.key != null && !seen.add(Expr.parse(step.key).eval(inner))) continue
            val failure = block(pack, step.body!!, inner, "${where}第 ${round + 1} 轮 › ") ?: continue
            if (cancelled || !skip(step, failure)) return failure
        }
        return null
    }

    /** Calls the site; returns what it gave, or why the step failed. A write is sent once, never again. */
    private fun call(site: Site, index: Int, step: Step, vars: Map<String, JsonElement>, where: String): Pair<JsonElement?, String?> {
        val op = site.ops.getValue(step.call!!)
        val start = device.nowMs()
        val answer = answer(op, http!!.send(request(site, op, step.with.mapValues { fill(it.value, vars) })))
        val trace = StepTrace(index, "http", null, null, 0, device.nowMs() - start, 0, 0, 1, answer.outcome)
        traces += trace
        observer.onStep(trace)
        if (answer.outcome == Outcome.SUCCESS) return answer.value to null
        return null to reason(where, step, vars, answer.outcome, answer.detail).also(observer::onStuck)
    }

    /** Runs a submitProof step through [proof] (I3: never through [StepTrace], only the result code and timing). */
    private fun submitProof(index: Int, step: Step, vars: Map<String, JsonElement>, where: String): Pair<JsonElement?, String?> {
        if (proof == null) {
            val trace = StepTrace(index, step.action!!, null, null, 0, 0, 0, 0, 0, Outcome.ACTION_FAILED)
            traces += trace
            observer.onStep(trace)
            return null to reason(where, step, vars, Outcome.ACTION_FAILED, "没有交卷能力").also(observer::onStuck)
        }
        val taskId = fill(step.with.getValue("taskId"), vars).jsonPrimitive.content
        val start = device.nowMs()
        val account = step.with["account"]?.let { fill(it, vars).jsonPrimitive.content }.orEmpty()
        val instance = step.with["instance"]?.let { fill(it, vars).jsonPrimitive.content }.orEmpty()
        val result = proof.submit(taskId, account, instance)
        val outcome = if (result.isSuccess) Outcome.SUCCESS else Outcome.ACTION_FAILED
        val trace = StepTrace(index, step.action!!, null, null, 0, device.nowMs() - start, 0, 0, 1, outcome)
        traces += trace
        observer.onStep(trace)
        if (result.isSuccess) return JsonPrimitive(result.getOrThrow()) to null
        return null to reason(where, step, vars, Outcome.ACTION_FAILED, result.exceptionOrNull()?.message).also(observer::onStuck)
    }

    /**
     * A step on the phone's screen; `{path}` in its finders and expectation is filled from
     * [vars] first. Returns what the step's `save` should bind (null if it has none), or why it failed.
     */
    private fun screenStep(pack: Pack, index: Int, step: Step, vars: Map<String, JsonElement>, where: String): Pair<JsonElement?, String?> {
        var filled = step.copy(
            app = step.app?.let { fill(JsonPrimitive(it), vars).jsonPrimitive.content },
            target = step.target?.let { it.copy(find = it.find.map { spec -> fill(spec, vars).jsonObject }) },
            expect = step.expect?.let { fill(it, vars).jsonObject },
            // A typed comment is a variable: `{"text": "{t}"}`.
            with = step.with.mapValues { fill(it.value, vars) },
        )
        var selectionError: String? = null
        var selectedInstance: Instance? = null
        if (filled.action == "launch" && filled.app !in pack.requires) {
            selectionError = "启动包 ${filled.app} 不在 requires 中"
        }
        val catalog = instances
        if (selectionError == null && filled.action == "launch" && catalog != null) {
            val requested = filled.with["instance"] ?: JsonPrimitive("main")
            if (requested is JsonPrimitive && requested.isString && requested.content in setOf("main", "clone", "auto")) {
                val available = runCatching { catalog.list(filled.app!!) }.getOrNull()
                if (available.isNullOrEmpty()) {
                    if (requested.content == "clone") {
                        selectionError = CLONE_SKIPPED + "无法跑分身，可以只跑本体（未发现系统分身）"
                    }
                } else {
                    val selected = when (requested.content) {
                        "clone" -> available.firstOrNull { it.clone }
                        "auto" -> available.firstOrNull { !it.clone } ?: available.first()
                        else -> available.firstOrNull { !it.clone }
                    }
                    if (selected == null) {
                        selectionError = if (requested.content == "clone") CLONE_SKIPPED + "无法跑分身，可以只跑本体（未发现系统分身）" else "找不到本体实例"
                    } else {
                        selectedInstance = selected
                        filled = filled.copy(
                            target = (filled.target ?: TargetSpec()).copy(
                                intent = listOfNotNull(filled.target?.intent, selected.label).joinToString(" · "),
                            ),
                            with = filled.with + ("instance" to JsonPrimitive(if (selected.clone) "clone" else "main")),
                        )
                    }
                }
            }
        }
        if (selectionError == null && selectedInstance != null) {
            selectionError = device.prepareInstance(selectedInstance, pack.requires)
        }
        if (selectionError?.startsWith(CLONE_SKIPPED) == true) return null to selectionError
        var trace = if (selectionError != null) {
            StepTrace(index, filled.action!!, null, null, 0, 0, 0, 0, 0, Outcome.ACTION_FAILED)
        } else runStep(index, filled, pack.requires + pack.needs, screen, selectedInstance)
        if (cancelled) return null to recordCancel(index, "${where}等待中")
        instanceProblem?.let { return null to it }
        // `ignore` is for "already done" (a toggle that must not run twice): not a failure, no trace
        // line, no question to the user — the run just moves on.
        if (trace.outcome != Outcome.SUCCESS && filled.onStuck == "ignore") return null to null
        // Usually an app dialog (update, ad) is in the way: ask the user to close it, wait for the
        // screen to change, then try the step once more. Nothing is tapped meanwhile.
        // Missing on the screen the previous step confirmed: nothing is in the way, the target
        // just isn't there (e.g. no 复制 for a voice message), so stop now instead of waiting.
        val confirmed = trace.outcome == Outcome.MISSING && screen != null && lastSeen?.let { registry.holds(it, screen!!) } == true
        if (filled.action != "scrollTo" && trace.outcome != Outcome.SUCCESS && trace.outcome != Outcome.ACTION_FAILED && !confirmed) {
            traces += trace
            observer.onStep(trace)
            observer.onStuck(reason(where, filled, vars, trace.outcome, null))
            val blocked = capture().freeze()
            if (waitFor(USER_WAIT_MS) { frame -> frame.takeIf { !it.sameScreen(blocked) } } == null) {
                if (cancelled) return null to recordCancel(index, "${where}等待中")
                return null to reason(where, filled, vars, trace.outcome, null)
            }
            device.awaitSettle(filled.timeoutMs)
            trace = runStep(index, filled, pack.requires + pack.needs, screen, selectedInstance)
            if (cancelled) return null to recordCancel(index, "${where}等待中")
        }
        // What runStep found passes through a private field, never through StepTrace (I3): read it
        // once, right here, and clear it. A coordinate target (no node) has nothing to save
        // (`collect` always finds a node, so its empty list, unlike null, never trips this).
        var value: JsonElement? = null
        var noValue = false
        if (trace.outcome == Outcome.SUCCESS && filled.save != null) {
            val found = savedValue
            savedValue = null
            if (found == null) { trace = trace.copy(outcome = Outcome.ACTION_FAILED); noValue = true } else value = found
        }
        // `ignore` means "already done, nothing to say": such a step leaves no trace line at all,
        // so the list the user reads stays a list of things that actually happened.
        val quiet = trace.outcome != Outcome.SUCCESS && filled.onStuck == "ignore"
        if (!quiet) {
            traces += trace
            observer.onStep(trace)
        }
        // A failed step confirmed nothing, so the next one does not start from its expectation.
        screen = filled.expect.takeIf { trace.outcome == Outcome.SUCCESS }
        if (trace.outcome == Outcome.SUCCESS) return value to null
        if (selectionError != null) return null to "$where（launch）：$selectionError"
        return null to reason(where, filled, vars, trace.outcome, if (noValue) "坐标没有文字可读" else null)
    }

    private fun runStep(index: Int, step: Step, allowed: List<String>, screen: JsonObject?, selectedInstance: Instance? = null): StepTrace {
        runCatching { device.debugLog("step ${index + 1} ${step.action} timeout=${step.timeoutMs} max=${step.max}") }
        val action = registry.actions.getValue(step.action!!)
        var hit: IndexedValue<Target>? = null
        var attempts = 0
        var findMs = 0L
        var actMs = 0L
        var settleMs = 0L
        var checkMs = 0L
        fun trace(outcome: Outcome) = StepTrace(
            index, step.action, hit?.index, hit?.value?.bounds, findMs, actMs, settleMs, checkMs, attempts, outcome,
        )

        if (step.action == "scrollTo") {
            settled = null
            val minImages = step.target?.minImages
            if (minImages != null) {
                val deadline = device.nowMs() + minOf(step.timeoutMs, STEP_DEADLINE_MS)
                val maxSteps = step.max ?: DEFAULT_SCROLL_MAX
                val swipeStep = if (step.with.isEmpty()) step.copy(with = DEFAULT_SCROLL_WITH) else step
                while (true) {
                    var start = device.nowMs()
                    val frame = capture()
                    lastSeen = frame
                    if (isForeign(frame, allowed)) return trace(Outcome.WRONG_APP)
                    val enough = countBlankImages(frame) >= minImages
                    findMs += device.nowMs() - start
                    if (enough) {
                        settled = frame
                        return trace(Outcome.SUCCESS)
                    }
                    if (attempts >= maxSteps || device.nowMs() >= deadline) return trace(Outcome.MISSING)
                    attempts++
                    start = device.nowMs()
                    val done = registry.actions.getValue("swipe").perform(device, swipeStep, null)
                    actMs += device.nowMs() - start
                    if (!done) return trace(Outcome.ACTION_FAILED)
                    start = device.nowMs()
                    val remaining = deadline - start
                    if (remaining > 0) device.awaitSettle(minOf(step.timeoutMs, remaining))
                    settleMs += device.nowMs() - start
                }
            }
            val deadline = device.nowMs() + STEP_DEADLINE_MS
            while (true) {
                if (device.nowMs() > deadline) return trace(Outcome.MISSING)
                var start = device.nowMs()
                val frame = capture()
                lastSeen = frame
                if (isForeign(frame, allowed)) return trace(Outcome.WRONG_APP)
                hit = findTarget(step, frame)?.takeIf {
                    val bounds = it.value.bounds
                    bounds.right > bounds.left && bounds.bottom > bounds.top &&
                        minOf(bounds.right, frame.width) > maxOf(bounds.left, 0) &&
                        minOf(bounds.bottom, frame.height) > maxOf(bounds.top, 0) &&
                        (step.target?.fullVisible != true ||
                            (bounds.left >= 0 && bounds.top >= 0 && bounds.right <= frame.width && bounds.bottom <= frame.height))
                }
                findMs += device.nowMs() - start
                if (hit != null) {
                    settled = frame
                    // 2026-12-19：排查「scrollTo 说 SUCCESS 但截图没到目标」时记下命中的 bounds。
                    runCatching { device.debugLog("scrollTo hit ${hit?.value?.bounds} attempts=$attempts intent=${step.target?.intent?.take(40)}") }
                    if (step.save != null) savedValue = hit.value.node?.let { it.text ?: it.desc }?.let(::JsonPrimitive)
                    return trace(Outcome.SUCCESS)
                }
                if (attempts >= step.max!!) return trace(Outcome.MISSING)
                attempts++
                start = device.nowMs()
                val done = registry.actions.getValue("swipe").perform(device, step, null)
                actMs += device.nowMs() - start
                if (!done) return trace(Outcome.ACTION_FAILED)
                start = device.nowMs()
                device.awaitSettle(step.timeoutMs)
                settleMs += device.nowMs() - start
            }
        }

        val stepDeadline = device.nowMs() + STEP_DEADLINE_MS
        while (true) {
            if (device.nowMs() > stepDeadline) return trace(Outcome.ACTION_FAILED)
            if (action.needsTarget) {
                val start = device.nowMs()
                // Only ever touch the apps the pack declares; another app in front is waited out, then refused.
                val confirmed = settled
                settled = null
                // `read` 必须重新抓一帧：上一步的 expect 可能落在动画中间态（面板半展开），
                // 复用那一帧会读到"看起来有字、其实不是目标内容"的节点，然后立刻假成功。
                val seed = if (step.action == "read") null else confirmed
                hit = if (confirmed != null && readsScreenshot(step)) {
                    // The previous expectation read this very screenshot and found the screen ready, so
                    // the answer is final: no second screenshot and OCR (each ~0.4 s + ~3 s).
                    findTarget(step, confirmed)
                } else {
                    try {
                        waitFor(step.timeoutMs, seed) { frame ->
                            if (isForeign(frame, allowed)) null
                            else findTarget(step, frame) ?: run {
                                // 「已关注 / 已点赞」等 unless 词已经在屏幕上：这一步已经做过了，别再等超时。
                                if (unlessHit(step, frame)) throw UnlessDone else null
                            }
                        }
                    } catch (_: UnlessDone) {
                        null
                    }
                }
                findMs += device.nowMs() - start
                if (cancelled) return trace(Outcome.ACTION_FAILED)
                if (hit == null) {
                    return trace(if (isForeign(capture(), allowed)) Outcome.WRONG_APP else Outcome.MISSING)
                }
                // Mailbox for the step's `save` (I3: text never rides in StepTrace); a coordinate
                // target (no node) leaves it null, which screenStep reads as nothing to save
                // (`collect`'s container always has a node, so it never hits that case).
                if (step.save != null) savedValue = when (step.action) {
                    "collect" -> Builtins.collect(hit.value.node, step.with)
                    "read" -> hit.value.node?.let { it.text?.takeIf(String::isNotEmpty) ?: it.desc }?.let(::JsonPrimitive)
                    else -> hit.value.node?.let { it.text ?: it.desc }?.let(::JsonPrimitive)
                }
                if (step.save != null && step.action == "read") {
                    // 只进 debug 日志（不进 StepTrace）：排查 bottomBefore/bottomAfter 这类数字比较
                    val raw = (savedValue as? JsonPrimitive)?.content.orEmpty()
                    val nums = Regex("\\d+").findAll(raw).map { it.value }.toList()
                    runCatching { device.debugLog("read ${step.save} nums=$nums") }
                }
            }

            attempts++
            settled = null
            var start = device.nowMs()
            val done = if (selectedInstance != null) {
                val launched = device.launchInstance(step.app!!, selectedInstance, step.with["url"]?.jsonPrimitive?.content)
                val resolved = Builtins.resolveCloneAfterLaunch(device, selectedInstance.clone, launched)
                if (selectedInstance.clone) {
                    instanceProblem = device.instanceAccessibilityProblem(selectedInstance, allowed, resolved)
                }
                resolved && instanceProblem == null
            } else {
                action.perform(device, step, hit?.value)
            }
            if (done && step.action != "read") acted = hit?.value?.bounds ?: acted
            actMs += device.nowMs() - start
            // A target that moved or vanished before the action lands (e.g. a new chat message): find it again.
            if (!done && action.needsTarget && attempts <= step.maxRetry) continue
            if (!done) return trace(Outcome.ACTION_FAILED)

            // Nothing to check: don't wait for a screen that may never go quiet (e.g. a video feed).
            val expect = step.expect ?: return trace(Outcome.SUCCESS)

            start = device.nowMs()
            device.awaitSettle(step.timeoutMs)
            settleMs += device.nowMs() - start

            // The launched app is already in front, so a wrong start screen shows quickly: go back sooner.
            // shortcut: 1.5 s may be too short for a slow cold start, raise it if launch backs out of a splash.
            val checkFor = if (step.action == "launch") minOf(step.timeoutMs, LAUNCH_CHECK_MS) else step.timeoutMs
            start = device.nowMs()
            settled = waitFor(checkFor) { frame -> frame.takeIf { registry.holds(it, expect) } }
            checkMs += device.nowMs() - start
            if (cancelled) return trace(Outcome.ACTION_FAILED)
            if (settled != null) return trace(Outcome.SUCCESS)

            // A launch can resume the app mid-flow (e.g. inside a chat): press back toward its start screen.
            if (step.action == "launch") {
                start = device.nowMs()
                val back = backToStart(expect, allowed, step.timeoutMs)
                actMs += device.nowMs() - start
                return trace(if (back) Outcome.SUCCESS else Outcome.NO_EFFECT)
            }

            // Look again before repeating, so a menu or long-press is never triggered twice. "Still on the
            // same screen" is the previous step's expectation when it has one (the target itself may have
            // moved, e.g. a new message pushed the last bubble up); otherwise the same place and label,
            // since a positional finder (listItem) also hits on a different screen.
            val frame = capture()
            val again = if (action.needsTarget) findTarget(step, frame)?.value else null
            val before = hit?.value
            val sameScreen = screen?.let { registry.holds(frame, it) }
                ?: (again?.bounds == before?.bounds && again?.node?.label == before?.node?.label)
            val stillThere = again != null && sameScreen
            if (attempts > step.maxRetry || !stillThere) return trace(Outcome.NO_EFFECT)
        }
    }

    /**
     * Presses back toward the start screen while a required app is in front and each press still
     * changes the screen (a browser may be several pages deep); at most [MAX_BACKS] times.
     */
    private fun backToStart(expect: JsonObject, allowed: List<String>, timeoutMs: Long): Boolean {
        repeat(MAX_BACKS) {
            // The comparison below needs the screen as it was before the press.
            val before = capture().freeze()
            if (before.packageName !in allowed || !device.back()) return false
            device.awaitSettle(timeoutMs)
            val after = capture()
            if (registry.holds(after, expect)) return true
            if (after.sameScreen(before)) return false
        }
        return false
    }

    /** Re-perceives after each settle until [probe] answers or [timeoutMs] passes; [first] is tried before capturing. */
    private fun <T : Any> waitFor(timeoutMs: Long, first: Frame? = null, probe: (Frame) -> T?): T? {
        val deadline = device.nowMs() + timeoutMs
        var frame = first
        var seen: Frame? = null
        while (true) {
            if (cancel()) {
                cancelled = true
                return null
            }
            val now = frame ?: capture()
            frame = null
            // The same screen gives the same answer: skip it rather than run OCR again (~3 s).
            val unchanged = seen != null && now.packageName == seen.packageName && now.toasts == seen.toasts && now.sameScreen(seen)
            // 诊断：每帧记录包名与「查看笔记」是否存在，用来判断"是没进树"还是"被同屏跳过"。
            runCatching {
                val hasPrompt = now.nodes().any { it.text?.trim() == "查看笔记" }
                device.debugLog("waitFor pkg=${now.packageName} nodes=${now.nodes().count()} prompt=$hasPrompt unchanged=$unchanged")
            }
            if (!unchanged) {
                seen = now
                lastSeen = now
                probe(now)?.let { return it }
            }
            val left = deadline - device.nowMs()
            if (left <= 0) return null
            device.awaitSettle(left)
        }
    }

    private fun capture() = device.capture().also { it.focus = acted }

    /** 只有明确的“别的 App”才算走错；null 表示这一帧还没读到前台包名，继续等。 */
    private fun isForeign(frame: Frame, allowed: List<String>) =
        frame.packageName != null && frame.packageName !in allowed

    /** Whether every finder of the step reads the screenshot (OCR, layout) rather than the tree. */
    private fun readsScreenshot(step: Step) =
        step.target!!.find.all { spec -> registry.finders[spec.keys.first()]?.needs?.isNotEmpty() == true }

    private fun countBlankImages(frame: Frame): Int = frame.nodes().count {
        it.className?.endsWith("ImageView", ignoreCase = true) == true &&
            it.text.isNullOrBlank() && it.desc.isNullOrBlank()
    }

    private object UnlessDone : RuntimeException("除非已做")

    private fun unlessHit(step: Step, frame: Frame): Boolean =
        step.target?.find?.any { registry.unlessHit(frame, it) } == true

    private fun findTarget(step: Step, frame: Frame): IndexedValue<Target>? =
        step.target!!.find.withIndex().firstNotNullOfOrNull { (i, spec) ->
            registry.find(frame, spec)?.let { IndexedValue(i, it) }
        }

    private fun failureText(text: JsonElement, vars: Map<String, JsonElement>): String =
        when (val value = fill(text, vars)) {
            is JsonArray -> value.joinToString("/") { if (it is JsonPrimitive) it.content else it.toString() }
            else -> value.jsonPrimitive.content
        }

    private fun reason(where: String, step: Step, vars: Map<String, JsonElement>, outcome: Outcome, detail: String?): String {
        val what = step.target?.intent?.takeIf(String::isNotEmpty) ?: step.call ?: step.action
        val why = when (outcome) {
            Outcome.MISSING -> step.ifMissing?.let { failureText(JsonPrimitive(it), vars) } ?: "找不到目标"
            Outcome.WRONG_APP -> "前台不是任务包允许操作的 App，已停止"
            Outcome.NO_EFFECT -> "操作后没有出现预期的界面"
            // The only way `type` reports failure: `at` gives a point with no node to write into.
            Outcome.ACTION_FAILED -> when (step.action) {
                "launch" -> Builtins.launchInstanceError(step) ?: "操作没有执行成功"
                "type" -> "坐标目标不能输入"
                else -> "操作没有执行成功"
            }
            Outcome.SITE_AUTH -> "网站登录已过期，请重新登录"
            Outcome.SITE_DENIED -> "网站说没有权限"
            Outcome.SITE_BUSY -> "网站说请求太频繁，稍后再试"
            Outcome.SITE_DOWN -> "网站连不上或出错了"
            Outcome.SITE_UNKNOWN -> "发给网站后没收到回复，不知道成没成功，没有重发"
            Outcome.SITE_CHANGED -> "网站接口和任务包对不上，任务包要更新"
            Outcome.SITE_REFUSED -> "网站拒绝了这次请求"
            Outcome.SUCCESS -> "成功"
        }
        return "$where（$what）：$why" + (detail?.let { "：$it" } ?: "")
    }
}
