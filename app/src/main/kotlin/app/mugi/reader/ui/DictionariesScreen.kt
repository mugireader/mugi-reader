package app.mugi.reader.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.mugi.reader.container
import app.mugi.reader.core.EntryGrouping
import app.mugi.reader.core.PopupHtml
import app.mugi.reader.core.Profile
import app.mugi.reader.dict.InstalledDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DictionariesScreen(back: () -> Unit) {
    val context = LocalContext.current
    val app = context.container
    val settings by app.settings.collectAsState()
    var profile by remember { mutableStateOf(settings.lastProfile) }
    var version by remember { mutableIntStateOf(0) }
    val setup by app.bundled.progress.collectAsState()
    val items = remember(profile, version, setup.done, setup.running) { app.dictionaries.list(profile) }
    var busy by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var query by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val target = profile // the tab can change while the files import
        scope.launch {
            val done = mutableListOf<String>()
            val failed = mutableListOf<String>()
            message = null
            for (u in uris) {
                busy = app.files.displayName(u)
                val r = withContext(Dispatchers.IO) {
                    runCatching { app.dictionaries.import(target, context.contentResolver.openInputStream(u)!!) }
                }
                r.onSuccess { done.add(it.title) }.onFailure { failed.add("${app.files.displayName(u)}: ${it.message}") }
            }
            busy = null
            val imported = if (done.isEmpty()) emptyList() else listOf("Imported ${done.joinToString(", ")}")
            message = failed.isEmpty() to (imported + failed).joinToString("\n")
            version++
        }
    }

    Column(Modifier.fillMaxSize().background(Mugi.Bg).windowInsetsPadding(WindowInsets.safeDrawing).testTag("dictionaries")) {
        TopBar("Dictionaries", back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                    Segmented(Profile.entries.map { it.label }, Profile.entries.indexOf(profile)) { profile = Profile.entries[it]; preview = null }
                    Spacer(Modifier.height(14.dp))
                    Text(if (profile == Profile.Japanese) "Used for Japanese subtitles. Lookups deinflect verbs and adjectives, like Yomitan."
                        else "Used for Chinese subtitles. CC-CEDICT style Yomitan dictionaries work best.", style = Type.small, color = Mugi.Muted)
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton("Import Yomitan .zip", Icons.Outlined.Add, Modifier.fillMaxWidth().testTag("import")) {
                        pick.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                    }
                    busy?.let {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(14.dp), color = Mugi.Accent, strokeWidth = 1.5.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Importing $it", style = Type.small, color = Mugi.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    message?.let { (ok, text) ->
                        Spacer(Modifier.height(12.dp))
                        Text(text, style = Type.small, color = if (ok) Mugi.Green else Mugi.Danger, modifier = Modifier.testTag("import-message"))
                    }
                    SectionLabel("Installed")
                    if (items.isEmpty()) EmptyState("No ${profile.label} dictionaries", "Import term dictionaries (JMdict, CC-CEDICT), frequency lists (JPDB, BCC) and pitch accent (NHK). Each one can be turned off.")
                }
            }
            items(items, key = { it.dir }) { d ->
                Box(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(bottom = 8.dp)) {
                    DictRow(d, first = d == items.first(), last = d == items.last(),
                        onToggle = { app.dictionaries.setEnabled(profile, d.dir, it); version++ },
                        onUp = { app.dictionaries.move(profile, d.dir, -1); version++ },
                        onDown = { app.dictionaries.move(profile, d.dir, 1); version++ },
                        onDelete = { app.dictionaries.delete(profile, d.dir); version++ })
                }
            }
            if (items.isNotEmpty()) item {
                Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                    SectionLabel("Try a lookup")
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Mugi.Surface).border(1.dp, Mugi.Input, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Search, null, tint = Mugi.Faint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        BasicTextField(query, { q ->
                            query = q
                            scope.launch {
                                val p = profile
                                val html = withContext(Dispatchers.Default) {
                                    if (q.isBlank()) null else runCatching { PopupHtml.document(EntryGrouping.group(app.dictionaries.lookup(p, q)), app.dictionaries.styles(p), p, options = app.settings.value.popupOptions) }.getOrNull()
                                }
                                if (query == q) preview = html
                            }
                        }, textStyle = Type.body.copy(color = Mugi.Fg), cursorBrush = SolidColor(Mugi.Accent), singleLine = true,
                            modifier = Modifier.weight(1f).testTag("search"),
                            decorationBox = { inner -> if (query.isEmpty()) Text(if (profile == Profile.Japanese) "食べた" else "我们", style = Type.body, color = Mugi.Faint); inner() })
                    }
                    preview?.let { html ->
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth().height(360.dp).clip(CardShape).border(1.dp, Mugi.Border, CardShape)) {
                            AndroidView(factory = { ctx -> android.webkit.WebView(ctx).apply {
                                setBackgroundColor(android.graphics.Color.parseColor("#141414")); this.settings.javaScriptEnabled = false; this.settings.blockNetworkLoads = true } },
                                update = { it.loadDataWithBaseURL(null, html, "text/html", "utf-8", null) }, modifier = Modifier.fillMaxSize())
                        }
                    }
                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }
}

@Composable
private fun DictRow(d: InstalledDictionary, first: Boolean, last: Boolean, onToggle: (Boolean) -> Unit, onUp: () -> Unit, onDown: () -> Unit, onDelete: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().testTag("dict-${d.title}"), padding = PaddingValues(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(d.title, style = Type.bodyMedium, color = if (d.enabled) Mugi.Fg else Mugi.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (d.terms > 0) Chip("%,d terms".format(d.terms), color = Mugi.Violet)
                    if (d.freqs > 0) Chip("Frequency", color = Mugi.Sky)
                    if (d.pitches > 0) Chip("Pitch", color = Mugi.Orange)
                    if (d.kanji > 0) Chip("Kanji", color = Mugi.Pink)
                }
            }
            Column {
                IconAction(Icons.Outlined.KeyboardArrowUp, "Move up", size = 32.dp, tint = if (first) Mugi.Input else Mugi.Muted, onClick = onUp)
                IconAction(Icons.Outlined.KeyboardArrowDown, "Move down", size = 32.dp, tint = if (last) Mugi.Input else Mugi.Muted, onClick = onDown)
            }
            MugiSwitch(d.enabled, onToggle)
            IconAction(Icons.Outlined.DeleteOutline, "Delete", size = 40.dp, tint = Mugi.Faint) { confirm = true }
        }
    }
    if (confirm) ConfirmDialog("Delete ${d.title}?", "You can import it again later.", "Delete", onConfirm = { confirm = false; onDelete() }, onDismiss = { confirm = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmDialog(title: String, body: String, action: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(CardShape).background(Mugi.Surface).border(1.dp, Mugi.Input, CardShape).padding(22.dp)) {
            Text(title, style = Type.heading, color = Mugi.Fg)
            Spacer(Modifier.height(8.dp))
            Text(body, style = Type.small, color = Mugi.Muted)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.align(Alignment.End)) {
                SecondaryButton("Cancel", onClick = onDismiss)
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Mugi.Danger).pressable(onConfirm).padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(action, style = Type.bodyMedium, color = Mugi.Bg)
                }
            }
        }
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Mugi.Surface).border(1.dp, Mugi.Border, RoundedCornerShape(12.dp)).padding(4.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            Box(Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if (on) Mugi.Surface2 else Color.Transparent)
                .border(1.dp, if (on) Mugi.Input else Color.Transparent, RoundedCornerShape(9.dp))
                .pressable({ onSelect(i) }).padding(vertical = 10.dp).testTag("segment-$o"), contentAlignment = Alignment.Center) {
                Text(o, style = Type.bodyMedium, color = if (on) Mugi.Fg else Mugi.Muted)
            }
        }
    }
}
