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
}
