package dev.phoneagent.core.pack

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.ext.Registry
import dev.phoneagent.core.run.Frame
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import java.net.URI

private val EMPTY_FRAME = Frame(packageName = null, tree = null)

/** The most steps one run may take, counting every `forEach` at its `max`. */
const val MAX_STEPS = 10_000L

private val NAME = Regex("[A-Za-z_][A-Za-z0-9_]*")
private val FUNCTION = Regex("[A-Za-z0-9_-]+")
private val ORDER = Regex("[A-Za-z_][A-Za-z0-9_]*\\.(asc|desc)")
private val PARAM = Regex("""\{(\w+)\}""")

/** `me`, the logged-in user, in packs with a site. */
private val ME = Type.Obj(mapOf("id" to STRING))

/** `task`, what `site.taskVariables` hands a run as `initial` (T-018): always in scope, whether a pack reads it or not. */
private val TASK = Type.Obj(mapOf(
    "id" to STRING, "name" to STRING, "description" to STRING, "platform" to STRING, "linkUrl" to STRING, "url" to STRING,
    "appUrl" to STRING, "commentAccount" to STRING, "wechatAccount" to STRING, "instance" to STRING, "inst" to STRING,
    "containerClone" to STRING, "carrierKind" to STRING, "carrierPkg" to STRING, "carrierClone" to STRING,
    "carrierHomeText" to STRING,
    "stamp" to NUMBER,
    "commentsPerAccount" to NUMBER,
    "actions" to Type.Obj(mapOf("like" to BOOL, "favorite" to BOOL, "follow" to BOOL, "comment" to BOOL, "heart" to BOOL)),
))

/**
 * Checks a pack against what this build can run, before it runs: unknown names,
 * malformed arguments, launches outside `requires`, the site's operations, and every
 * variable and expression (defined before use, assigned once, fields that exist, types
 * that match), and the most steps a run can take. Returns the problems found; an empty
 * list means the pack can be loaded.
 */
fun validate(pack: Pack, registry: Registry = Builtins.registry): List<String> {
    val problems = mutableListOf<String>()
    if (pack.schemaVersion != Packs.SCHEMA_VERSION) problems += "unsupported schemaVersion ${pack.schemaVersion}"
    // needs also carries registered capabilities such as ocr in existing packs.
    (pack.needs - registry.capabilities).forEach {
        if (it.isBlank() || '.' !in it || !it.split('.').all { part -> NAME.matches(part) }) {
            problems += "needs invalid package name $it"
        }
    }
    pack.needs.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        .forEach { problems += "needs duplicate entry $it" }
    if (pack.steps.isEmpty()) problems += "no steps"
    pack.site?.let { checkSite(it, problems) }
    all(pack.steps).mapNotNull { it.id }.groupBy { it }.filterValues { it.size > 1 }.keys
        .forEach { problems += "step id $it is used more than once" }
    val scope = mapOf("task" to TASK) + (if (pack.site != null) mapOf("me" to ME) else emptyMap())
    Checker(pack, registry, problems).block(pack.steps, scope, "step ")
    val bound = bound(pack.steps)
    if (bound > MAX_STEPS) problems += "a run may take more than $MAX_STEPS steps: lower a forEach max"
    return problems
}

private class Checker(val pack: Pack, val registry: Registry, val problems: MutableList<String>) {
    fun block(steps: List<Step>, outer: Map<String, Type>, prefix: String) {
        var scope = outer
        steps.forEachIndexed { index, step -> scope = step(step, scope, "$prefix${index + 1}") }
    }

    /** Checks one step; returns the scope after it, with what it saved or let. */
    private fun step(step: Step, scope: Map<String, Type>, at: String): Map<String, Type> {
        val kinds = listOfNotNull(
            step.action?.let { "do" }, step.let?.let { "let" }, step.cond?.let { "when" }, step.forEach?.let { "forEach" },
        )
        if (kinds.size != 1) {
            problems += "$at: a step is exactly one of do, let, when, forEach"
            return scope
        }
        misplaced(step).forEach { problems += "$at: $it does not belong in a ${kinds.single()} step" }
        if (step.onStuck !in setOf("stop", "skip", "ignore")) problems += "$at: onStuck is stop, skip or ignore"
        if (step.timeoutMs <= 0 || step.maxRetry < 0) problems += "$at: timeoutMs and maxRetry must be positive"
        return when {
            step.let != null -> step.let.entries.fold(scope) { inner, (name, text) ->
                check(at) { Expr.parse(text).type(inner) }?.let { bind(inner, name, it, at) } ?: inner
            }
            step.cond != null -> scope.also {
                check(at) { require(Expr.parse(step.cond).type(scope) == BOOL) { "when needs a bool that is never null" } }
                if (step.then.isNullOrEmpty()) problems += "$at: when has no then"
                block(step.then.orEmpty(), scope, "$at.")
            }
            step.forEach != null -> scope.also { forEach(step, scope, at) }
            step.action == "http" -> http(step, scope, at)
            else -> action(step, scope, at)
        }
    }

    private fun forEach(step: Step, scope: Map<String, Type>, at: String) {
        val item = check(at) { Expr.parse(step.forEach!!).type(scope) as? Type.ListOf ?: error("forEach needs a list") }?.item
        if (step.max == null || step.max <= 0) problems += "$at: forEach needs a max above 0"
        if (step.item == null) problems += "$at: forEach needs as"
        if (step.body.isNullOrEmpty()) problems += "$at: forEach has no body"
        if (item == null || step.item == null) return
        val inner = bind(scope, step.item, item, at)
        step.key?.let { key ->
            check(at) { require(Expr.parse(key).type(inner).let { it is Type.Scalar && !it.nullable }) { "key is a single value that is never null" } }
        }
        block(step.body.orEmpty(), inner, "$at.")
    }

    /**
     * A site call, checked against the pack's own operations: the parameters it needs are
     * present and typed, and what it returns is bound like a `let`.
     */
    private fun http(step: Step, scope: Map<String, Type>, at: String): Map<String, Type> {
        if ("http" !in registry.capabilities) problems += "$at: this build cannot call sites"
        val op = step.call?.let { pack.site?.ops?.get(it) }
        when {
            pack.site == null -> problems += "$at: http needs the pack's site"
            step.call == null -> problems += "$at: http needs call"
            op == null -> problems += "$at: unknown site operation ${step.call}"
        }
        if (op == null) return scope
        // A malformed type is reported with the site.
        val params = runCatching { op.params.mapValues { (_, type) -> parseType(type) } }.getOrNull() ?: return scope
        (params.keys - step.with.keys).forEach { problems += "$at: ${step.call} needs $it" }
        (step.with.keys - params.keys).forEach { problems += "$at: ${step.call} has no param $it" }
        step.with.forEach { (name, value) ->
            val want = params[name] ?: return@forEach
            check(at) { require(want.admits(argType(value, scope))) { "$name of ${step.call} takes ${describe(want)}" } }
        }
        val row = runCatching { Type.Obj(op.returns.mapValues { (_, type) -> parseType(type) }) }.getOrNull() ?: return scope
        return step.save?.let { bind(scope, it, if (op.select != null) Type.ListOf(row) else row, at) } ?: scope
    }

    /** Checks a screen step; the node it hits may feed `save` (T-009), bound as a plain string. */
    private fun action(step: Step, scope: Map<String, Type>, at: String): Map<String, Type> {
        val action = registry.actions[step.action]
        if (action == null) problems += "$at: unknown action ${step.action}"
        if (action?.needsTarget == true && step.target == null) problems += "$at: ${step.action} needs a target"
        if (step.action == "launch") {
            val app = step.app
            if (app != null && templates(app).isNotEmpty()) {
                check(at) {
                    val type = templateType(app, scope)
                    require(type is Type.Scalar && type.kind == "string" && !type.nullable) {
                        "launch app template must be a string that is never null"
                    }
                }
            } else if (app !in pack.requires) {
                problems += "$at: launches ${step.app}, which is not in requires"
            }
        }
        if (step.action == "type" || step.action == "clipboard") {
            val text = step.with["text"]
            if (text !is JsonPrimitive || !text.isString) problems += "$at: ${step.action} needs with.text as a string"
            else check(at) { templateType(text.content, scope) }
        }
        if (step.action == "backUntil") {
            (step.with.keys - setOf("text", "max")).forEach { problems += "$at: backUntil's with has no param $it" }
            val text = step.with["text"]
            if (text !is JsonPrimitive || !text.isString || text.content.isBlank()) {
                problems += "$at: backUntil needs with.text as a non-empty string"
            } else check(at) { templateType(text.content, scope) }
            step.with["max"]?.let { max ->
                if (max !is JsonPrimitive || max.isString || (max.intOrNull ?: 0) <= 0) {
                    problems += "$at: backUntil needs with.max as a positive integer"
                }
            }
        }
        if (step.action == "launch") {
            (step.with.keys - setOf("url", "instance")).forEach { problems += "$at: launch's with only takes url and instance" }
            step.with["url"]?.let { url -> if (url !is JsonPrimitive || !url.isString) problems += "$at: launch needs with.url as a string" }
            step.with["instance"]?.let { instance ->
                if (instance !is JsonPrimitive || !instance.isString ||
                    (instance.content !in setOf("main", "clone", "auto") && templates(instance.content).isEmpty())) {
                    problems += "$at: launch needs with.instance as main, clone, auto or a template string"
                } else check(at) { templateType(instance.content, scope) }
            }
        }
        if (step.action == "submitProof") {
            (step.with.keys - setOf("taskId", "account", "instance")).forEach { problems += "$at: submitProof's with has no param $it" }
            for (name in listOf("account", "instance")) {
                val value = step.with[name]
                if (value != null && (value !is JsonPrimitive || !value.isString)) problems += "$at: submitProof needs with.$name as a string"
            }
            val taskId = step.with["taskId"]
            if (taskId !is JsonPrimitive || !taskId.isString) problems += "$at: submitProof needs with.taskId as a string"
        }
        val minImagesScroll = step.action == "scrollTo" && step.target?.minImages != null
        if (step.action == "swipe" || (step.action == "scrollTo" && (!minImagesScroll || step.with.isNotEmpty()))) {
            (step.with.keys - setOf("from", "to", "ms", "unit")).forEach { problems += "$at: ${step.action}'s with has no param $it" }
            val unit = step.with["unit"]
            if (unit != null && (unit !is JsonPrimitive || !unit.isString || unit.content !in setOf("dp", "fraction"))) {
                problems += "$at: ${step.action} needs with.unit as dp or fraction"
            }
            val fraction = unit is JsonPrimitive && unit.content == "fraction"
            for (name in listOf("from", "to")) {
                val point = step.with[name]
                if (point !is JsonArray || point.size != 2 || point.any {
                    it !is JsonPrimitive || it.isString || if (fraction) {
                        it.doubleOrNull?.let { value -> value in 0.0..1.0 } != true
                    } else (it.intOrNull ?: -1) < 0
                }) problems += if (fraction) "$at: ${step.action} needs with.$name as two fraction numbers in 0..1"
                    else "$at: ${step.action} needs with.$name as two non-negative dp integers"
            }
            val ms = step.with["ms"]
            if (ms !is JsonPrimitive || ms.isString || (ms.longOrNull ?: 0L) <= 0L) {
                problems += "$at: ${step.action} needs with.ms as a positive integer"
            }
        }
        if (step.action == "scrollTo" && if (minImagesScroll) (step.max != null && step.max <= 0) else (step.max == null || step.max <= 0)) {
            problems += "$at: scrollTo needs a max above 0"
        }
        if (step.action == "collect") {
            if (step.save == null) problems += "$at: collect needs save"
            (step.with.keys - setOf("exclude", "name")).forEach { problems += "$at: collect's with has no param $it" }
            step.with["exclude"]?.let { exclude ->
                if (exclude !is JsonArray || exclude.any { it !is JsonPrimitive || !it.isString }) {
                    problems += "$at: collect's exclude must be a string array"
                }
            }
            step.with["name"]?.let { name ->
                if (name !is JsonPrimitive || !name.isString || name.content != "firstText") {
                    problems += "$at: collect's name only supports firstText"
                }
            }
        }
        // Values from the site may fill a finder's or expectation's text: `{t.name}`.
        (step.target?.find.orEmpty() + listOfNotNull(step.expect)).flatMap(::strings)
            .forEach { text -> check(at) { templateType(text, scope) } }
        step.target?.let { target ->
            if (target.fullVisible == true && step.action != "scrollTo") problems += "$at: fullVisible is only for scrollTo"
            if (target.minImages != null) {
                if (step.action != "scrollTo") problems += "$at: minImages is only for scrollTo"
                if (target.minImages <= 0) problems += "$at: minImages must be above 0"
                if (target.find.isNotEmpty()) problems += "$at: target cannot have both minImages and find"
            } else {
                if (target.intent == null) problems += "$at: target needs intent"
                if (target.find.isEmpty()) problems += "$at: target has no finders"
                target.find.forEach { checkFinder(it, registry, pack.needs, at, problems) }
            }
        }
        step.expect?.forEach { (name, arg) ->
            val expectation = registry.expectations[name]
            if (expectation == null) {
                problems += "$at: unknown expectation $name"
            } else {
                // Without the capability the run has no recognizer and the expectation could never hold.
                (expectation.needs - pack.needs.toSet()).forEach { problems += "$at: $name needs \"$it\" in the pack's needs" }
                // A dry run on an empty frame surfaces a malformed argument now, not mid-task.
                runCatching { expectation.holds(EMPTY_FRAME, arg) }
                    .onFailure { problems += "$at: bad argument for $name: ${it.message}" }
            }
        }
        val saved = when (step.action) {
            "collect" -> Type.ListOf(STRING)
            "read" -> STRING
            // progressGuard 的 save 是“做过吗”，布尔，包用它做 `when: "!done"`。
            "progressGuard" -> BOOL
            else -> STRING
        }
        return step.save?.let { bind(scope, it, saved, at) } ?: scope
    }

    /** Variables are assigned once: a name already in scope is refused. */
    private fun bind(scope: Map<String, Type>, name: String, type: Type, at: String): Map<String, Type> {
        if (!NAME.matches(name)) problems += "$at: $name is not a name"
        if (name in scope) problems += "$at: $name is already defined"
        return scope + (name to type)
    }

    private fun <T> check(at: String, block: () -> T): T? =
        runCatching(block).onFailure { problems += "$at: ${it.message}" }.getOrNull()
}

/** A `with` value: a literal, or a string with `{path}` templates. */
private fun argType(value: JsonElement, scope: Map<String, Type>): Type = when {
    value is JsonNull -> Type.Null
    value is JsonPrimitive && value.isString -> templateType(value.content, scope)
    value is JsonPrimitive -> if (value.content in setOf("true", "false")) BOOL else NUMBER
    else -> error("a param takes a single value")
}

private fun describe(type: Type.Scalar) = (type.oneOf?.joinToString("/") ?: type.kind) + if (type.nullable) " or null" else ""

private fun strings(arg: JsonElement): List<String> = when (arg) {
    is JsonObject -> arg.values.flatMap(::strings)
    is JsonArray -> arg.flatMap(::strings)
    is JsonPrimitive -> if (arg.isString) listOf(arg.content) else emptyList()
}

private fun misplaced(step: Step): List<String> = buildList {
    if (step.action == null || step.action == "http") {
        listOf("app" to step.app, "target" to step.target, "expect" to step.expect, "ifMissing" to step.ifMissing)
            .filter { it.second != null }.forEach { add(it.first) }
    }
    if (step.action != "http") {
        listOf("call" to step.call).filter { it.second != null }.forEach { add(it.first) }
    }
    // `save` also reads a screen step's hit node now (T-009): misplaced only outside any `do` step.
    if (step.action == null && step.save != null) add("save")
    // Text actions accept `with.text`; the other actions below have their own parameters.
    if (step.action != "http" && step.action != "type" && step.action != "clipboard" && step.action != "backUntil" && step.action != "launch" && step.action != "collect" && step.action != "submitProof" && step.action != "swipe" && step.action != "scrollTo" && step.action != "wait" && step.action != "assert" && step.action != "verifyText" && step.action != "progressGuard" && step.action != "progressDone" && step.action != "progressPending" && step.with.isNotEmpty()) add("with")
    if (step.cond == null && step.then != null) add("then")
    if (step.forEach == null) {
        listOf("as" to step.item, "key" to step.key, "max" to step.max.takeUnless { step.action == "scrollTo" }, "body" to step.body).filter { it.second != null }.forEach { add(it.first) }
    }
}

private fun checkSite(site: Site, problems: MutableList<String>) {
    val uri = runCatching { URI(site.base) }.getOrNull()
    val local = uri?.host in setOf("127.0.0.1", "localhost")
    val ok = uri != null && uri.host != null && uri.rawQuery == null && uri.rawFragment == null && uri.rawUserInfo == null &&
        !site.base.endsWith("/") && (uri.scheme == "https" || uri.scheme == "http" && local)
    // Every request is built under base, so base is the whole of what the pack may reach.
    if (!ok) problems += "site base is https://host/prefix (http only for this computer), with no query or trailing /"
    if (site.ops.isEmpty()) problems += "site has no operations"
    site.ops.forEach { (name, op) ->
        val at = "site op $name"
        if (!NAME.matches(name)) problems += "$at: not a name"
        if (listOfNotNull(op.select, op.insert, op.function).size != 1) problems += "$at: exactly one of select, insert, function"
        listOfNotNull(op.select, op.insert).filterNot(NAME::matches).forEach { problems += "$at: table $it is not a name" }
        op.function?.takeUnless(FUNCTION::matches)?.let { problems += "$at: function $it is not a name" }
        (op.params.entries + op.returns.entries).forEach { (field, type) ->
            if (!NAME.matches(field)) problems += "$at: $field is not a name"
            runCatching { parseType(type) }.onFailure { problems += "$at: $field: ${it.message}" }
        }
        if (op.function == null && op.returns.isEmpty()) problems += "$at: returns names the fields to read"
        if (op.select == null && (op.where.isNotEmpty() || op.order != null)) problems += "$at: where and order are for select"
        op.where.forEach { (column, value) ->
            if (!NAME.matches(column)) problems += "$at: where column $column is not a name"
            val param = PARAM.matchEntire(value)?.groupValues?.get(1)
            if (param == null && '{' in value) problems += "$at: a where value is a literal or one {param}"
            if (param != null && param !in op.params) problems += "$at: where uses {$param}, which is not in params"
        }
        op.order?.takeUnless(ORDER::matches)?.let { problems += "$at: order is column.asc or column.desc" }
    }
}

private fun all(steps: List<Step>): List<Step> = steps.flatMap { listOf(it) + all(it.then.orEmpty()) + all(it.body.orEmpty()) }

private fun bound(steps: List<Step>): Long = steps.sumOf { step ->
    when {
        step.forEach != null -> (step.max ?: 0).coerceAtLeast(0).toLong() * bound(step.body.orEmpty())
        step.cond != null -> bound(step.then.orEmpty())
        step.action != null -> 1L
        else -> 0L
    }.coerceAtMost(MAX_STEPS + 1)
}

private fun checkFinder(spec: JsonObject, registry: Registry, needs: List<String>, at: String, problems: MutableList<String>) {
    val name = spec.keys.firstOrNull()
    val finder = registry.finders[name]
    if (name == null || finder == null) {
        problems += "$at: unknown finder $name"
        return
    }
    // Without the capability the run has no recognizer and the finder would never hit.
    (finder.needs - needs.toSet()).forEach { problems += "$at: $name needs \"$it\" in the pack's needs" }
    (spec["in"] as? JsonObject)?.let { checkFinder(it, registry, needs, at, problems) }
    runCatching { registry.find(EMPTY_FRAME, spec) }
        .onFailure { problems += "$at: bad argument for $name: ${it.message}" }
}
