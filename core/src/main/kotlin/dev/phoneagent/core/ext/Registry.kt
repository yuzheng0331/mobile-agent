package dev.phoneagent.core.ext

import dev.phoneagent.core.pack.Step
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Target
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Resolves a find spec such as `{"text": "复制"}` against one frame. */
fun interface Finder {
    fun find(frame: Frame, spec: JsonObject, registry: Registry): Target?

    /** Capabilities a pack must declare in `needs` to use this finder (e.g. "ocr"). */
    val needs: Set<String> get() = emptySet()
}

/** Checks an expectation such as `{"anyText": ["复制"]}` against one frame. */
fun interface Expectation {
    fun holds(frame: Frame, arg: JsonElement): Boolean

    /** Capabilities a pack must declare in `needs` to use this expectation (e.g. "ocr"). */
    val needs: Set<String> get() = emptySet()
}

/** Actions are added in app code only, after a safety review; packs can only name them. */
class Action(val needsTarget: Boolean, val perform: (Device, Step, Target?) -> Boolean)

/**
 * The extension points. Everything a pack may reference is registered here by name;
 * an unknown name is rejected when the pack is loaded (see [validate]).
 */
class Registry(
    val finders: Map<String, Finder>,
    val expectations: Map<String, Expectation>,
    val actions: Map<String, Action>,
    val capabilities: Set<String> = emptySet(),
) {
    /**
     * 该 find 的 `unless` 词是否已经出现在画面上（「已关注」「互相关注」等 = 这一步已经做过了）。
     * 多个词用 | 分隔，命中任一就算；文字和描述都要查——抖音的按钮状态常常只在 desc 上。
     */
    fun unlessHit(frame: Frame, spec: JsonObject): Boolean {
        val value = spec["unless"] ?: return false
        require(value is JsonPrimitive && value.isString && value.content.isNotBlank()) { "unless needs non-blank text" }
        val blocked = value.content.split("|").map(String::trim).filter(String::isNotEmpty)
        if (frame.nodes().any { n -> blocked.any { w -> n.text?.contains(w) == true || n.desc?.contains(w) == true } }) return true
        return frame.ocr(null).any { hit ->
            val clean = hit.text.filterNot(Char::isWhitespace)
            blocked.any { w -> w.filterNot(Char::isWhitespace) in clean }
        }
    }

    fun find(frame: Frame, spec: JsonObject): Target? {
        if (unlessHit(frame, spec)) return null
        return finders[spec.keys.first()]?.find(frame, spec, this)
    }

    fun holds(frame: Frame, expect: JsonObject): Boolean =
        expect.all { (name, arg) -> expectations.getValue(name).holds(frame, arg) }
}
