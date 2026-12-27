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
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.mugi.reader.container
import app.mugi.reader.core.Profile
import app.mugi.reader.core.TimeFormat
import app.mugi.reader.data.VideoRecord

@Composable
fun HomeScreen(navigate: (Screen) -> Unit) {
    val c = LocalContext.current.container
    val lib by c.library.state.collectAsState()
    val settings by c.settings.collectAsState()
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) { c.files.persist(uri, tree = false); navigate(Screen.Player(uri, null)) }
    }
    val openFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            c.files.persist(uri, tree = true)
            c.library.addFolder(uri.toString())
            navigate(Screen.Folder(uri, c.files.folderName(uri)))
        }
    }
    val recent = lib.videos.sortedByDescending { it.lastOpened }.take(8)
    val resume = recent.firstOrNull { it.positionSec > 5 && it.durationSec > 0 }
    val setup by c.bundled.progress.collectAsState()
    val dictCount = remember(setup.running, setup.done) { Profile.entries.sumOf { c.dictionaries.list(it).size } }

    LazyColumn(
        Modifier.fillMaxSize().background(Mugi.Bg).windowInsetsPadding(WindowInsets.safeDrawing).testTag("home"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MugiMark(Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("mugi", style = Type.title, color = Mugi.Fg, modifier = Modifier.weight(1f))
                    IconAction(Icons.Outlined.MenuBook, "Dictionaries") { navigate(Screen.Dictionaries) }
                    IconAction(Icons.Outlined.Settings, "Settings") { navigate(Screen.Settings) }
                }
                Spacer(Modifier.height(18.dp))
                Text("Watch. Tap a word.\nKeep watching.", style = Type.display, color = Mugi.Fg)
                Spacer(Modifier.height(8.dp))
                Text("Subtitles you can scan, an mpv player underneath, and your Yomitan dictionaries.",
                    style = Type.body, color = Mugi.Muted)
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton("Open video", Icons.Rounded.PlayArrow, Modifier.testTag("open-video")) { openFile.launch(arrayOf("video/*", "application/x-matroska", "application/octet-stream")) }
                    SecondaryButton("Add folder", Icons.Outlined.FolderOpen, Modifier.testTag("add-folder")) { openFolder.launch(null) }
                }
                if (setup.running) {
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Mugi.Surface).border(1.dp, Mugi.Border, RoundedCornerShape(12.dp))
                        .padding(14.dp).testTag("setup"), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), color = Mugi.Accent, strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(setup.step, style = Type.bodyMedium, color = Mugi.Fg)
                            Text("First launch only · ${setup.done + 1} of ${setup.total}. Scanning works when this finishes.", style = Type.small, color = Mugi.Muted)
                        }
                    }
                } else if (setup.error != null) {
                    Spacer(Modifier.height(16.dp))
                    Text("Setup stopped: ${setup.error}", style = Type.small, color = Mugi.Danger)
                }
                if (dictCount == 0 && !setup.running) {
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Mugi.AccentSoft)
                        .pressable({ navigate(Screen.Dictionaries) }).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.MenuBook, null, tint = Mugi.Accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Add a dictionary to start scanning", style = Type.bodyMedium, color = Mugi.Fg)
                            Text("Import Yomitan .zip files for ${Profile.Japanese.label} and ${Profile.Chinese.label}.", style = Type.small, color = Mugi.Muted)
                        }
                    }
                }
                if (resume != null) {
                    SectionLabel("Continue watching")
                    ContinueCard(resume) { navigate(Screen.Player(resume.uri.toUri(), resume.folderUri?.toUri())) }
                }
                SectionLabel("Folders")
                if (lib.folders.isEmpty()) {
                    EmptyState("No folders yet", "Add the folder with your episodes. Subtitles next to a video (Name.ja.srt, Name.zh.ass) load on their own.")
                }
            }
        }
        items(lib.folders, key = { "f$it" }) { f ->
            val uri = f.toUri()
            Box(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(bottom = 8.dp)) {
                Card(Modifier.fillMaxWidth(), onClick = { navigate(Screen.Folder(uri, c.files.folderName(uri))) }, padding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Mugi.Surface2), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Folder, null, tint = Mugi.Sky, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(c.files.folderName(uri), style = Type.bodyMedium, color = Mugi.Fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("›", style = Type.title, color = Mugi.Faint)
                    }
                }
            }
        }
        if (recent.isNotEmpty()) {
            item { Box(Modifier.widthIn(max = 720.dp).fillMaxWidth()) { SectionLabel("Recent") } }
            items(recent, key = { "r" + it.uri }) { v ->
                Box(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                    RecentRow(v) { navigate(Screen.Player(v.uri.toUri(), v.folderUri?.toUri())) }
                }
            }
        }
        item { Spacer(Modifier.height(40.dp)) }
    }
}

@Composable
private fun ContinueCard(v: VideoRecord, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().testTag("continue"), onClick = onClick, padding = PaddingValues(0.dp)) {
        Column {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Mugi.Fg), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, "Resume", tint = Mugi.Bg, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(v.name.substringBeforeLast('.'), style = Type.bodyMedium, color = Mugi.Fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text("${TimeFormat.clock(v.positionSec)} of ${TimeFormat.clock(v.durationSec)}", style = Type.mono, color = Mugi.Muted)
                }
            }
            ProgressLine((v.positionSec / v.durationSec).toFloat(), Modifier.padding(horizontal = 16.dp).padding(bottom = 14.dp))
        }
    }
}

@Composable
private fun RecentRow(v: VideoRecord, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).pressable(onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.VideoFile, null, tint = Mugi.Faint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(v.name.substringBeforeLast('.'), style = Type.body, color = Mugi.Fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (v.durationSec > 0) {
                Spacer(Modifier.height(6.dp))
                ProgressLine((v.positionSec / v.durationSec).toFloat(), Modifier.widthIn(max = 160.dp), color = Mugi.Muted)
            }
        }
        if (v.durationSec > 0) Text(TimeFormat.clock(v.durationSec), style = Type.mono, color = Mugi.Faint)
    }
}
