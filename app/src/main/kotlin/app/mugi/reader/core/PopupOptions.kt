package app.mugi.reader.core

/** How each entry is drawn (spec 002 FR-01). Independent of where results appear (lookup style). */
enum class DictStyle(val label: String) { Compact("Compact"), Card("Card") }

/** Rendering options for the dictionary popup and panel (spec 002). */
data class PopupOptions(
    val style: DictStyle = DictStyle.Compact,
    val palette: TonePalette = TonePalette.Standard,
    val oled: Boolean = false,
    val hanziTones: Boolean = false,
) {
    val background: String get() = if (oled) "#000000" else "#141414"
}
