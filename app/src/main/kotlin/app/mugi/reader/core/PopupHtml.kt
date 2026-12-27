package app.mugi.reader.core

/**
 * Builds the dictionary popup document (FR-05). Colors follow the app theme (design §6).
 * No scripts, no network: the WebView runs with JavaScript off.
 */
object PopupHtml {
    fun document(entries: List<DictEntry>, dictCss: String, profile: Profile, fontSizePx: Int = 16, compact: Boolean = false): String {
        val body = if (entries.isEmpty()) empty() else entries.joinToString("") { card(it, profile) }
        return """<!doctype html><html lang="${profile.id}"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<style>${baseCss(fontSizePx)}${if (compact) COMPACT_CSS else ""}</style><style>${sanitizeCss(dictCss)}</style></head>
<body>$body</body></html>"""
    }

    private fun empty() = """<div class="empty">No results</div>"""

    fun card(e: DictEntry, profile: Profile): String {
        val sb = StringBuilder("<section class=\"entry\">")
        sb.append("<header class=\"head\">")
        sb.append(headword(e, profile))
        if (e.deinflection.isNotEmpty()) {
            sb.append("<div class=\"chips\">")
            e.deinflection.forEach { sb.append("<span class=\"chip infl\">").append(Glossary.escape(it)).append("</span>") }
            sb.append("</div>")
        }
        if (e.frequencies.isNotEmpty() || e.pitches.isNotEmpty()) {
            sb.append("<div class=\"chips\">")
            e.frequencies.forEach { f ->
                sb.append("<span class=\"chip freq\"><b>").append(Glossary.escape(f.dictName)).append("</b>")
                    .append(Glossary.escape(f.values.joinToString(", "))).append("</span>")
            }
            if (profile == Profile.Japanese) e.pitches.forEach { p -> sb.append(pitch(e.reading.ifEmpty { e.expression }, p)) }
            sb.append("</div>")
        }
        sb.append("</header>")
        e.glossaries.groupBy { it.dictName }.forEach { (dict, blocks) ->
            sb.append("<div class=\"dict\"><div class=\"dict-name\">").append(Glossary.escape(dict)).append("</div>")
            blocks.forEach { g ->
                val tags = (g.definitionTags.split(' ') + g.termTags.split(' ')).filter { it.isNotBlank() }.distinct()
                sb.append("<div class=\"gloss\" data-dictionary=\"").append(Glossary.escape(dict)).append("\">")
                if (tags.isNotEmpty()) {
                    sb.append("<div class=\"tags\">")
                    tags.forEach { sb.append("<span class=\"tag\">").append(Glossary.escape(it)).append("</span>") }
                    sb.append("</div>")
                }
                sb.append(Glossary.toHtml(g.glossary)).append("</div>")
            }
            sb.append("</div>")
        }
        sb.append("</section>")
        return sb.toString()
    }

    private fun headword(e: DictEntry, profile: Profile): String {
        val term = Glossary.escape(e.expression)
        val reading = e.reading.takeIf { it.isNotEmpty() && it != e.expression }?.let(Glossary::escape)
        return if (profile == Profile.Japanese && reading != null) {
            "<h1 class=\"term\"><ruby>$term<rt>$reading</rt></ruby></h1>"
        } else {
            "<h1 class=\"term\">$term</h1>" + (reading?.let { "<div class=\"reading\">$it</div>" } ?: "")
        }
    }

    private fun pitch(reading: String, p: PitchBlock): String {
        val morae = Pitch.morae(reading)
        val sb = StringBuilder()
        for (pos in p.positions) {
            val hl = Pitch.pattern(morae.size, pos)
            sb.append("<span class=\"chip pitch\" title=\"").append(Pitch.name(pos, morae.size)).append("\">")
            morae.forEachIndexed { i, m ->
                val high = hl[i]
                val drop = high && !hl[i + 1]
                sb.append("<span class=\"m").append(if (high) " h" else "").append(if (drop) " d" else "").append("\">")
                    .append(Glossary.escape(m)).append("</span>")
            }
            sb.append("<span class=\"n\">[").append(pos).append("]</span></span>")
        }
        return sb.toString()
    }

    /** Dictionary CSS is kept but cannot load anything. */
    fun sanitizeCss(css: String): String =
        css.replace(Regex("""(?i)@import[^;]*;?"""), "").replace(Regex("""(?i)url\s*\([^)]*\)"""), "none")
            .replace("</", "<\\/")

    /** Tighter spacing for the popup by the word. */
    private const val COMPACT_CSS = "body{padding:2px 14px 10px}.entry{padding:10px 0 10px}.term{font-size:1.45em}.dict{margin-top:6px}.chips{margin-top:5px}.head{margin-bottom:4px}"

    private fun baseCss(px: Int) = """
:root{color-scheme:dark;--bg:#141414;--surface:#1A1A1A;--border:#262626;--fg:#F5F5F5;--muted:#9A9A9A;--faint:#6B6B6B;--accent:#E8C46A;--violet:#A78BFA;--sky:#38BDF8;--pink:#F472B6}
*{box-sizing:border-box}
html,body{margin:0;background:var(--bg);color:var(--fg);font:${px}px/1.55 "Noto Sans CJK JP","Noto Sans CJK SC",sans-serif;-webkit-text-size-adjust:100%}
body{padding:4px 18px 28px}
.entry{padding:16px 0 18px;border-bottom:1px solid var(--border)}
.entry:last-child{border-bottom:0}
.head{margin-bottom:10px}
.term{font-size:1.9em;font-weight:600;margin:0;letter-spacing:.01em;line-height:1.35}
.term ruby{ruby-align:center}
.term rt{font-size:.42em;color:var(--muted);font-weight:500;letter-spacing:0;ruby-align:center}
.reading{color:var(--muted);font-size:1.05em;margin-top:2px}
.chips{display:flex;flex-wrap:wrap;gap:6px;margin-top:8px}
.chip{display:inline-flex;align-items:center;gap:6px;border:1px solid var(--border);background:var(--surface);border-radius:999px;padding:2px 10px;font-size:.78em;color:var(--muted)}
.chip b{color:var(--fg);font-weight:600}
.chip.freq b{color:var(--sky)}
.chip.infl{color:var(--violet);border-color:rgba(167,139,250,.35)}
.chip.pitch{color:var(--fg);letter-spacing:.02em}
.chip.pitch .m{padding:0 1px;border-top:1.5px solid transparent}
.chip.pitch .m.h{border-top-color:var(--accent)}
.chip.pitch .m.d{border-right:1.5px solid var(--accent)}
.chip.pitch .n{color:var(--faint)}
.dict{margin-top:12px}
.dict-name{display:inline-block;font-size:.72em;font-weight:600;letter-spacing:.06em;text-transform:uppercase;color:var(--accent);margin-bottom:4px}
.gloss{margin:2px 0 8px;color:#E6E6E6}
.tags{display:flex;flex-wrap:wrap;gap:4px;margin-bottom:4px}
.tag{font-size:.7em;padding:1px 7px;border-radius:6px;background:rgba(244,114,182,.12);color:var(--pink)}
.gloss-list{margin:0;padding-left:1.3em}
.gloss-list li{margin:2px 0}
.gloss-sc-table-container{overflow-x:auto}
table{border-collapse:collapse}td,th{border:1px solid var(--border);padding:2px 6px}
a{color:var(--sky)}
.gloss-image{color:var(--faint);font-size:.8em}
.empty{color:var(--muted);text-align:center;padding:36px 0;font-size:.95em}
"""
}
