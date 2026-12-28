package app.mugi.reader.core

/**
 * Builds the dictionary popup document (FR-05). Colors follow the app theme (design §6).
 * No scripts, no network: the WebView runs with JavaScript off.
 */
object PopupHtml {
    /**
     * [tight] trims the Card style's spacing for the word popup. [options] picks Compact or Card, the tone palette,
     * OLED black and hanzi tone colors (spec 002).
     */
    fun document(
        entries: List<DictEntry>, dictCss: String, profile: Profile, fontSizePx: Int = 16,
        tight: Boolean = false, options: PopupOptions = PopupOptions(),
    ): String {
        val compact = options.style == DictStyle.Compact
        val body = when {
            entries.isEmpty() -> empty()
            compact -> entries.joinToString("") { compactCard(it, profile, options) }
            else -> entries.joinToString("") { card(it, profile) }
        }
        val css = if (compact) compactCss(options) else if (tight) TIGHT_CSS else ""
        return """<!doctype html><html lang="${profile.id}"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<style>${baseCss(fontSizePx, options.background)}$css</style><style>${if (compact) "" else sanitizeCss(dictCss)}</style></head>
<body>$body</body></html>"""
    }

    private fun empty() = """<div class="empty">No results</div>"""

    fun card(e: DictEntry, profile: Profile): String {
        val sb = StringBuilder("<section class=\"entry\">")
        sb.append("<header class=\"head\">")
        sb.append(headword(e, profile))
        sb.append(chips(e, profile))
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

    private fun chips(e: DictEntry, profile: Profile): String {
        val sb = StringBuilder()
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

    private const val MAX_GLOSSES = 6

    /** Compact style (spec 002 FR-01): headword line, glosses on one line joined by " ◆ ", chips. */
    fun compactCard(e: DictEntry, profile: Profile, options: PopupOptions): String {
        val sb = StringBuilder("<section class=\"entry c\"><div class=\"hw\">")
        if (profile == Profile.Chinese) {
            val pieces = Pinyin.parse(e.reading)
            sb.append(hanzi(e.expression, pieces, options, trad = false))
            traditional(e)?.let { sb.append(' ').append(hanzi(it, pieces, options, trad = true)) }
            if (pieces.isNotEmpty()) {
                sb.append(" <span class=\"py\">")
                pieces.forEach { p ->
                    if (p.tone > 0) sb.append("<span class=\"t").append(p.tone).append("\">").append(Glossary.escape(p.text)).append("</span>")
                    else sb.append(Glossary.escape(p.text))
                }
                sb.append("</span>")
            }
        } else {
            val term = Glossary.escape(e.expression)
            val reading = e.reading.takeIf { it.isNotEmpty() && it != e.expression }?.let(Glossary::escape)
            sb.append("<span class=\"hz\">").append(if (reading != null) "<ruby>$term<rt>$reading</rt></ruby>" else term).append("</span>")
        }
        sb.append("</div>")
        val byDict = e.glossaries.groupBy { it.dictName }
        for ((dict, blocks) in byDict) {
            val glosses = blocks.flatMap { Glossary.flatten(it.glossary) }.distinct()
            if (glosses.isEmpty()) continue
            sb.append("<div class=\"gl\">")
            if (byDict.size > 1) sb.append("<span class=\"dn\">").append(Glossary.escape(dict)).append("</span>")
            sb.append(glosses.take(MAX_GLOSSES).joinToString(" ◆ ") { Glossary.escape(it) })
            if (glosses.size > MAX_GLOSSES) sb.append(" ◆ …")
            sb.append("</div>")
        }
        sb.append(chips(e, profile)).append("</section>")
        return sb.toString()
    }

    private fun hanzi(text: String, pieces: List<PinyinPiece>, options: PopupOptions, trad: Boolean): String {
        val cls = if (trad) "hz trad" else "hz"
        val tones = if (options.hanziTones) Pinyin.charTones(text, pieces) else null
        val inner = if (tones == null) Glossary.escape(text) else
            text.codePoints().toArray().mapIndexed { i, cp -> "<span class=\"t${tones[i]}\">${Glossary.escape(String(Character.toChars(cp)))}</span>" }.joinToString("")
        return "<span class=\"$cls\">$inner</span>"
    }

    /**
     * The traditional headword (FR-04), from the CC-CEDICT glossary. Shown only when every headword record of the
     * entry agrees on a form that differs from the simplified one: 吃 has a second record for the variant 喫, so it shows none.
     */
    private fun traditional(e: DictEntry): String? {
        val marked = e.glossaries.filter { Glossary.hasHeadword(it.glossary) }
        if (marked.isEmpty()) return null
        val forms = marked.map { Glossary.traditionalForm(it.glossary) ?: e.expression }.distinct()
        return forms.singleOrNull()?.takeIf { it != e.expression }
    }

    private fun compactCss(o: PopupOptions): String {
        val tones = (1..5).joinToString("") { ".t$it{color:${o.palette.color(it)}}" }
        return """
body{padding:6px 12px 8px;line-height:1.35}
.entry.c{padding:5px 0 6px;border-bottom:1px solid #222}
.entry.c:last-child{border-bottom:0}
.entry.c~.entry.c .hz{font-size:1.15em}
.hw{display:flex;flex-wrap:wrap;align-items:baseline;gap:2px 8px}
.hz{color:#7070e0;font-size:1.3em;font-weight:500}
.hz.trad{opacity:.95}
.hz ruby{ruby-align:center}
.hz rt{font-size:.45em;color:var(--muted);font-weight:500}
.py{font-size:1.05em;font-weight:500}
.py span+span{margin-left:.15em}
$tones
.gl{margin-top:2px;font-size:.84em;font-weight:600;color:#f0f0f0;line-height:1.4}
.dn{font-size:.7em;font-weight:600;letter-spacing:.05em;text-transform:uppercase;color:var(--accent);margin-right:6px}
.entry.c .chips{margin-top:4px;gap:4px}
.entry.c .chip{font-size:.72em;padding:0 7px}
"""
    }

    /** Dictionary CSS is kept but cannot load anything. */
    fun sanitizeCss(css: String): String =
        css.replace(Regex("""(?i)@import[^;]*;?"""), "").replace(Regex("""(?i)url\s*\([^)]*\)"""), "none")
            .replace("</", "<\\/")

    /** Tighter spacing for the Card style in the popup by the word. */
    private const val TIGHT_CSS = "body{padding:2px 14px 10px}.entry{padding:10px 0 10px}.term{font-size:1.45em}.dict{margin-top:6px}.chips{margin-top:5px}.head{margin-bottom:4px}"

    private fun baseCss(px: Int, bg: String) = """
:root{color-scheme:dark;--bg:$bg;--surface:#1A1A1A;--border:#262626;--fg:#F5F5F5;--muted:#9A9A9A;--faint:#6B6B6B;--accent:#E8C46A;--violet:#A78BFA;--sky:#38BDF8;--pink:#F472B6}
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
