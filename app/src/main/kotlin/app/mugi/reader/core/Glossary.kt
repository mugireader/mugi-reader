package app.mugi.reader.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Renders a Yomitan glossary (JSON array of strings or structured-content nodes) to safe HTML (FR-05).
 * The node rules follow Hoshi Reader's `renderStructuredContent` (popup.js, GPL-3.0,
 * github.com/HuangAntimony/Hoshi-Reader-Android), which follows Yomitan's structured-content generator.
 * Only whitelisted tags, attributes and style properties are emitted, and all text is escaped.
 */
object Glossary {
    private val json = Json { ignoreUnknownKeys = true }

    private val allowedTags = setOf(
        "br", "ruby", "rt", "rp", "table", "thead", "tbody", "tfoot", "tr", "td", "th",
        "span", "div", "ol", "ul", "li", "details", "summary", "a", "b", "i", "em", "strong", "sub", "sup",
    )
    private val styleMap = mapOf(
        "fontStyle" to "font-style", "fontWeight" to "font-weight", "fontSize" to "font-size",
        "color" to "color", "background" to "background", "backgroundColor" to "background-color",
        "textDecorationLine" to "text-decoration-line", "textDecorationStyle" to "text-decoration-style",
        "textDecorationColor" to "text-decoration-color", "borderColor" to "border-color",
        "borderStyle" to "border-style", "borderRadius" to "border-radius", "borderWidth" to "border-width",
        "verticalAlign" to "vertical-align", "textAlign" to "text-align", "textEmphasis" to "text-emphasis",
        "textShadow" to "text-shadow", "margin" to "margin", "marginTop" to "margin-top",
        "marginLeft" to "margin-left", "marginRight" to "margin-right", "marginBottom" to "margin-bottom",
        "padding" to "padding", "paddingTop" to "padding-top", "paddingLeft" to "padding-left",
        "paddingRight" to "padding-right", "paddingBottom" to "padding-bottom", "wordBreak" to "word-break",
        "whiteSpace" to "white-space", "cursor" to "cursor", "listStyleType" to "list-style-type",
    )
    private val unsafeStyle = Regex("""(?i)url\s*\(|expression\s*\(|javascript:|[<>"]""")

    fun escape(s: String): String = buildString(s.length) {
        for (c in s) when (c) {
            '&' -> append("&amp;"); '<' -> append("&lt;"); '>' -> append("&gt;")
            '"' -> append("&quot;"); '\'' -> append("&#39;"); else -> append(c)
        }
    }

    /** [raw] is the glossary string from the dictionary engine. Malformed JSON is shown as text. */
    fun toHtml(raw: String): String {
        val trimmed = raw.trim()
        val looksLikeJson = trimmed.firstOrNull() in setOf('[', '{', '"')
        val element = (if (looksLikeJson) runCatching { json.parseToJsonElement(trimmed) }.getOrNull() else null)
            ?: return "<span>${escape(trimmed)}</span>"
        val items = if (element is JsonArray) element else JsonArray(listOf(element))
        if (items.isEmpty()) return ""
        val sb = StringBuilder()
        if (items.size > 1) {
            sb.append("<ol class=\"gloss-list\">")
            items.forEach { sb.append("<li>"); render(sb, it, insideSpan = false); sb.append("</li>") }
            sb.append("</ol>")
        } else {
            render(sb, items[0], insideSpan = false)
        }
        return sb.toString()
    }

    private fun render(sb: StringBuilder, node: JsonElement, insideSpan: Boolean) {
        when (node) {
            is JsonNull -> Unit
            is JsonPrimitive -> {
                val text = node.contentOrNull ?: return
                text.split(Regex("\r?\n")).forEachIndexed { i, line ->
                    if (i > 0) sb.append("<br>")
                    sb.append(escape(line))
                }
            }
            is JsonArray -> {
                val allStrings = node.all { it is JsonPrimitive && it.isString }
                if (allStrings && node.size > 1 && !insideSpan) {
                    sb.append("<ul class=\"gloss-list\">")
                    node.forEach { sb.append("<li>").append(escape(it.jsonPrimitive.content)).append("</li>") }
                    sb.append("</ul>")
                } else {
                    node.forEach { render(sb, it, insideSpan) }
                }
            }
            is JsonObject -> renderObject(sb, node, insideSpan)
        }
    }

    private fun renderObject(sb: StringBuilder, node: JsonObject, insideSpan: Boolean) {
        val type = (node["type"] as? JsonPrimitive)?.contentOrNull
        when (type) {
            "structured-content" -> {
                sb.append("<span class=\"structured-content\">")
                node["content"]?.let { render(sb, it, insideSpan = true) }
                sb.append("</span>")
                return
            }
            "text" -> { (node["text"] as? JsonPrimitive)?.contentOrNull?.let { sb.append(escape(it)) }; return }
            "image" -> { sb.append("<span class=\"gloss-image\">[image]</span>"); return }
        }
        val rawTag = (node["tag"] as? JsonPrimitive)?.contentOrNull ?: "span"
        if (rawTag == "img") { sb.append("<span class=\"gloss-image\">[image]</span>"); return }
        val tag = if (rawTag in allowedTags) rawTag else "span"
        if (tag == "br") { sb.append("<br>"); return }
        val htmlTag = if (tag == "a") "span" else tag
        if (tag == "table") sb.append("<div class=\"gloss-sc-table-container\">")
        sb.append('<').append(htmlTag).append(" class=\"gloss-sc-").append(tag).append('"')
        (node["lang"] as? JsonPrimitive)?.contentOrNull?.let { sb.append(" lang=\"").append(escape(it)).append('"') }
        (node["title"] as? JsonPrimitive)?.contentOrNull?.let { sb.append(" title=\"").append(escape(it)).append('"') }
        (node["colSpan"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()?.let { sb.append(" colspan=\"").append(it).append('"') }
        (node["rowSpan"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()?.let { sb.append(" rowspan=\"").append(it).append('"') }
        (node["data"] as? JsonObject)?.forEach { (k, v) ->
            val value = (v as? JsonPrimitive)?.contentOrNull ?: return@forEach
            val key = k.replace(Regex("([a-z])([A-Z])"), "$1-$2").lowercase().filter { it.isLetterOrDigit() || it == '-' }
            if (key.isNotEmpty()) sb.append(" data-sc-").append(key).append("=\"").append(escape(value)).append('"')
        }
        (node["style"] as? JsonObject)?.let { style ->
            val css = style.mapNotNull { (k, v) ->
                val prop = styleMap[k] ?: return@mapNotNull null
                val value = (v as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                if (unsafeStyle.containsMatchIn(value)) null else "$prop:$value"
            }
            if (css.isNotEmpty()) sb.append(" style=\"").append(escape(css.joinToString(";"))).append('"')
        }
        sb.append('>')
        node["content"]?.let { render(sb, it, insideSpan = insideSpan || htmlTag == "span") }
        sb.append("</").append(htmlTag).append('>')
        if (tag == "table") sb.append("</div>")
    }

    // ---- Compact style (spec 002) ----

    private fun isGlossList(node: JsonObject): Boolean {
        val data = node["data"] as? JsonObject ?: return false
        return (data["content"] as? JsonPrimitive)?.contentOrNull == "glossary" ||
            (data["cccedict"] as? JsonPrimitive)?.contentOrNull == "definition"
    }

    private fun children(node: JsonElement?): List<JsonElement> = when (node) {
        null, is JsonNull -> emptyList()
        is JsonArray -> node
        else -> listOf(node)
    }

    /** Plain text of a node. Ruby readings (`rt`, `rp`) and images are left out. */
    private fun text(node: JsonElement?, sb: StringBuilder) {
        when (node) {
            null, is JsonNull -> Unit
            is JsonPrimitive -> node.contentOrNull?.let { sb.append(it) }
            is JsonArray -> node.forEach { text(it, sb) }
            is JsonObject -> {
                when ((node["tag"] as? JsonPrimitive)?.contentOrNull) {
                    "rt", "rp", "img" -> return
                    "br" -> { sb.append(' '); return }
                }
                if ((node["type"] as? JsonPrimitive)?.contentOrNull == "text") { (node["text"] as? JsonPrimitive)?.contentOrNull?.let { sb.append(it) }; return }
                text(node["content"], sb)
            }
        }
    }

    private fun textOf(node: JsonElement?): String = StringBuilder().also { text(node, it) }.toString().replace(Regex("\\s+"), " ").trim()

    private fun collectGlosses(node: JsonElement?, out: MutableList<String>) {
        when (node) {
            null, is JsonNull, is JsonPrimitive -> Unit
            is JsonArray -> node.forEach { collectGlosses(it, out) }
            is JsonObject -> {
                if (isGlossList(node)) {
                    children(node["content"]).forEach { li ->
                        val t = textOf(if (li is JsonObject && (li["tag"] as? JsonPrimitive)?.contentOrNull == "li") li["content"] else li)
                        if (t.isNotEmpty()) out.add(t)
                    }
                } else collectGlosses(node["content"], out)
            }
        }
    }

    /**
     * The gloss texts of a glossary, for the Compact style (FR-07). Structured content gives the items of its
     * gloss lists (Jitendex `data.content=glossary`, CC-CEDICT `data.cccedict=definition`) and drops tags,
     * examples and notes. A glossary without such lists gives one gloss per string, or its whole text.
     */
    fun flatten(raw: String): List<String> {
        val trimmed = raw.trim()
        val looksLikeJson = trimmed.firstOrNull() in setOf('[', '{', '"')
        val element = (if (looksLikeJson) runCatching { json.parseToJsonElement(trimmed) }.getOrNull() else null)
            ?: return if (trimmed.isEmpty()) emptyList() else listOf(trimmed.replace(Regex("\\s+"), " "))
        val out = ArrayList<String>()
        for (item in children(element)) {
            if (item is JsonPrimitive) { textOf(item).takeIf { it.isNotEmpty() }?.let(out::add); continue }
            val found = ArrayList<String>()
            collectGlosses(item, found)
            if (found.isEmpty()) textOf(item).takeIf { it.isNotEmpty() }?.let(out::add) else out.addAll(found)
        }
        return out
    }

    /** True when the glossary carries a CC-CEDICT headword record (`headword-simp` or `headword-trad`). */
    fun hasHeadword(raw: String): Boolean = raw.contains("headword-simp") || raw.contains("headword-trad")

    /** CC-CEDICT: the traditional headword from `data.cccedict=headword-trad` (FR-04), or null. */
    fun traditionalForm(raw: String): String? {
        val element = runCatching { json.parseToJsonElement(raw.trim()) }.getOrNull() ?: return null
        fun find(n: JsonElement?): String? = when (n) {
            is JsonArray -> n.firstNotNullOfOrNull { find(it) }
            is JsonObject -> if (((n["data"] as? JsonObject)?.get("cccedict") as? JsonPrimitive)?.contentOrNull == "headword-trad") textOf(n["content"]).ifEmpty { null } else find(n["content"])
            else -> null
        }
        return find(element)
    }
}
