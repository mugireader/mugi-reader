package app.mugi.reader.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mugi.reader.container
import app.mugi.reader.data.Settings
import app.mugi.reader.core.DictStyle
import app.mugi.reader.core.TonePalette
import app.mugi.reader.data.LookupStyle
import app.mugi.reader.data.SubFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SettingsScreen(back: () -> Unit) {
    val context = LocalContext.current
    val app = context.container
    val s by app.settings.collectAsState()
    val scope = rememberCoroutineScope()
    fun set(f: (Settings) -> Settings) { scope.launch { app.settingsStore.update(f) } }
    val fontFile = File(context.filesDir, "fonts/subtitle.ttf")
    var fontVersion by remember { mutableIntStateOf(0) }
    val pickFont = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                fontFile.parentFile?.mkdirs()
                context.contentResolver.openInputStream(uri)?.use { i -> fontFile.outputStream().use { i.copyTo(it) } }
            }
            fontVersion++
        }
    }

    Column(Modifier.fillMaxSize().background(Mugi.Bg).windowInsetsPadding(WindowInsets.safeDrawing).testTag("settings")) {
        TopBar("Settings", back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                    SectionLabel("Scanning")
                    Card(padding = PaddingValues(0.dp)) {
                        Box(Modifier.padding(12.dp)) {
                            Segmented(LookupStyle.entries.map { it.label }, s.lookupStyle.ordinal) { i ->
                                set { it.copy(lookupStyle = LookupStyle.entries[i]) }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Card(padding = PaddingValues(0.dp)) {
                        SettingRow("Pause when I tap a word", "Off: the video keeps playing while the dictionary is open.", onClick = { set { it.copy(pauseOnScan = !it.pauseOnScan) } }) {
                            MugiSwitch(s.pauseOnScan) { v -> set { it.copy(pauseOnScan = v) } }
                        }
                    }

                    SectionLabel("Dictionary")
                    Card(padding = PaddingValues(0.dp)) {
                        Column {
                            Box(Modifier.padding(12.dp)) {
                                Segmented(DictStyle.entries.map { it.label }, s.dictStyle.ordinal) { i -> set { it.copy(dictStyle = DictStyle.entries[i]) } }
                            }
                            Divider()
                            Box(Modifier.padding(12.dp)) {
                                Segmented(TonePalette.entries.map { it.label }, s.tonePalette.ordinal) { i -> set { it.copy(tonePalette = TonePalette.entries[i]) } }
                            }
                            Divider()
                            SettingRow("OLED black", "Pure black popup background. Off: the app's near-black.", Modifier.testTag("row-oled"), onClick = { set { it.copy(oled = !it.oled) } }) {
                                MugiSwitch(s.oled) { v -> set { it.copy(oled = v) } }
                            }
                            Divider()
                            SettingRow("Color hanzi by tone", "Chinese only. Off: one color, tone colors on the pinyin.", Modifier.testTag("row-hanzi-tones"), onClick = { set { it.copy(hanziTones = !it.hanziTones) } }) {
                                MugiSwitch(s.hanziTones) { v -> set { it.copy(hanziTones = v) } }
                            }
                        }
                    }
                    Text("Compact shows each entry on one line of glosses, like Zhongwen. Card shows the full dictionary entry. The tone palette colors Chinese pinyin: Standard or Pleco.",
                        style = Type.small, color = Mugi.Muted, modifier = Modifier.padding(top = 10.dp))

                    SectionLabel("Subtitles")
                    SubtitlePreview(s, fontFile.takeIf { it.exists() }, fontVersion)
                    Spacer(Modifier.height(10.dp))
                    Card(padding = PaddingValues(0.dp)) {
                        Column {
                            Box(Modifier.padding(12.dp)) {
                                Segmented(SubFont.entries.map { it.label }, if (fontFile.exists()) -1 else s.subFont.ordinal) { i ->
                                    fontFile.delete(); fontVersion++
                                    set { it.copy(subFont = SubFont.entries[i]) }
                                }
                            }
                            Divider()
                            SettingRow("Custom font", if (fontFile.exists()) "Using your font file" else "Import a .ttf or .otf, for example Yu Mincho or Noto Serif CJK",
                                onClick = { pickFont.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream")) }) {
                                if (fontFile.exists()) Chip("Remove", onClick = { fontFile.delete(); fontVersion++ })
                            }
                            Divider()
                            SliderRow("Size", "${s.subSize.toInt()} sp", s.subSize, 16f..48f) { v -> set { it.copy(subSize = v) } }
                            Divider()
                            SliderRow("Distance from bottom", "${(s.subBottom * 100).toInt()} %", s.subBottom, 0f..0.4f) { v -> set { it.copy(subBottom = v) } }
                            Divider()
                            SettingRow("Dark backdrop", "A soft box behind the text, for bright scenes") {
                                MugiSwitch(s.subBackdrop) { v -> set { it.copy(subBackdrop = v) } }
                            }
                        }
                    }

                    SectionLabel("Second line")
                    Card(padding = PaddingValues(0.dp)) {
                        SettingRow("Show at the top of the screen", if (s.secondaryOnTop) "Like mpv dual subs: second line on top, scanned line at the bottom." else "Second line sits just above the scanned line.") {
                            MugiSwitch(s.secondaryOnTop) { v -> set { it.copy(secondaryOnTop = v) } }
                        }
                    }
                    Text("Pick the second line in the player's Tracks panel. English is chosen automatically when there is one. A Japanese or Chinese second line can be scanned too.",
                        style = Type.small, color = Mugi.Muted, modifier = Modifier.padding(top = 10.dp))

                    SectionLabel("Tap zones")
                    ZonePreview(s.zoneLeft, s.zoneRight)
                    Spacer(Modifier.height(10.dp))
                    Card(padding = PaddingValues(0.dp)) {
                        Column {
                            SliderRow("Left · previous line", "${(s.zoneLeft * 100).toInt()} %", s.zoneLeft, 0.15f..0.45f) { v -> set { it.copy(zoneLeft = v) } }
                            Divider()
                            SliderRow("Right · next line", "${(s.zoneRight * 100).toInt()} %", s.zoneRight, 0.15f..0.45f) { v -> set { it.copy(zoneRight = v) } }
                        }
                    }
                    Text("Tap the middle to show controls. Swipe left or right anywhere to move one line, like Ctrl + arrow in mpv. A tap on subtitle text always looks it up.",
                        style = Type.small, color = Mugi.Muted, modifier = Modifier.padding(top = 10.dp))

                    SectionLabel("Playback")
                    Card(padding = PaddingValues(0.dp)) {
                        SettingRow("Hardware decoding", "Uses the phone's video decoder. Turn off if a file shows artifacts.") {
                            MugiSwitch(s.hwdec) { v -> set { it.copy(hwdec = v) } }
                        }
                    }
                    SectionLabel("About")
                    Text("Mugi Reader 0.1 · GPL-3.0-or-later. Playback by mpv (libmpv, mpv-android). Dictionary engine hoshidicts from Hoshi Reader. Fonts: Space Grotesk, JetBrains Mono (OFL). Dictionaries: Jitendex © Stephen Kraus, CC-CEDICT © MDBG, both CC BY-SA 4.0.",
                        style = Type.small, color = Mugi.Faint)
                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }
}

@Composable
private fun SliderRow(title: String, value: String, v: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = Type.bodyMedium, color = Mugi.Fg, modifier = Modifier.weight(1f))
            Text(value, style = Type.mono, color = Mugi.Muted)
        }
        ThinSlider(
            fraction = (v - range.start) / (range.endInclusive - range.start),
            onDrag = { f -> onChange(range.start + f * (range.endInclusive - range.start)) },
            onRelease = {},
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
}

@Composable
private fun SubtitlePreview(s: Settings, custom: File?, version: Int) {
    val family = remember(s.subFont, custom, version) {
        if (custom != null) runCatching { FontFamily(androidx.compose.ui.text.font.Font(custom)) }.getOrDefault(FontFamily.Serif)
        else if (s.subFont == SubFont.Serif) FontFamily.Serif else FontFamily.SansSerif
    }
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 7f).clip(CardShape).border(1.dp, Mugi.Border, CardShape)
        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF243B4A), Color(0xFF3B2F2A), Color(0xFF1B1B1B)))),
        contentAlignment = Alignment.BottomCenter) {
        val style = TextStyle(fontFamily = family, fontSize = (s.subSize * 0.75f).sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        Box(Modifier.padding(bottom = 14.dp + (s.subBottom * 80).dp)) {
            val m = if (s.subBackdrop) Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)).background(Color(0x99000000)).padding(horizontal = 10.dp, vertical = 2.dp) else Modifier
            Box(m) {
                Text("今日は学校に行く", style = style.copy(color = Color.Black, drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(5f)))
                Text("今日は学校に行く", style = style.copy(color = Color.White))
            }
        }
    }
}

@Composable
private fun ZonePreview(left: Float, right: Float) {
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 5f)) {
        ZoneCanvas(left, right)
        androidx.compose.foundation.layout.Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(left), contentAlignment = Alignment.Center) { Text("‹ Previous", style = Type.small, color = Mugi.Accent) }
            Box(Modifier.weight(1f - left - right), contentAlignment = Alignment.Center) { Text("Controls", style = Type.small, color = Mugi.Sky) }
            Box(Modifier.weight(right), contentAlignment = Alignment.Center) { Text("Next ›", style = Type.small, color = Mugi.Accent) }
        }
    }
}

@Composable
private fun ZoneCanvas(left: Float, right: Float) {
    Canvas(Modifier.fillMaxSize().clip(CardShape).background(Mugi.Surface).border(1.dp, Mugi.Border, CardShape)) {
        val w = size.width
        val h = size.height
        drawRect(Color(0x26E8C46A), Offset.Zero, Size(w * left, h))
        drawRect(Color(0x1438BDF8), Offset(w * left, 0f), Size(w * (1 - left - right), h))
        drawRect(Color(0x26E8C46A), Offset(w * (1 - right), 0f), Size(w * right, h))
        for (x in listOf(w * left, w * (1 - right))) drawRect(Color(0x33000000), Offset(x - w * 0.03f, 0f), Size(w * 0.06f, h))
    }
}
