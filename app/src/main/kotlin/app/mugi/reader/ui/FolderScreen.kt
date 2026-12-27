package app.mugi.reader.ui

import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mugi.reader.container
import app.mugi.reader.core.SubtitleFileMatcher
import app.mugi.reader.core.TimeFormat
import app.mugi.reader.data.FolderEntry
import app.mugi.reader.data.MediaFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun FolderScreen(uri: Uri, title: String, root: Uri, back: () -> Unit, navigate: (Screen) -> Unit) {
    val c = LocalContext.current.container
    var entries by remember(uri) { mutableStateOf<List<FolderEntry>?>(null) }
    val lib by c.library.state.collectAsState()
    LaunchedEffect(uri) { entries = withContext(Dispatchers.IO) { runCatching { c.files.listFolder(uri) }.getOrDefault(emptyList()) } }
    val list = entries
    val dirs = list?.filter { it.isDir }.orEmpty()
    val videos = list?.filter { !it.isDir && MediaFiles.isVideo(it.name) }.orEmpty()
    val names = list?.map { it.name }.orEmpty()

    Column(Modifier.fillMaxSize().background(Mugi.Bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
        TopBar(title, back)
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Mugi.Accent, strokeWidth = 2.dp) }
            dirs.isEmpty() && videos.isEmpty() -> Box(Modifier.padding(20.dp)) {
                EmptyState("Nothing to play here", "This folder has no videos or subfolders.")
            }
            else -> LazyColumn(Modifier.fillMaxSize().testTag("folder-list"), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                items(dirs, key = { it.uri.toString() }) { d ->
                    Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .pressable({ navigate(Screen.Folder(d.uri, d.name)) }).padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Folder, null, tint = Mugi.Sky, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(d.name, style = Type.bodyMedium, color = Mugi.Fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("›", style = Type.title, color = Mugi.Faint)
                    }
                }
                if (dirs.isNotEmpty() && videos.isNotEmpty()) item { Box(Modifier.widthIn(max = 720.dp).padding(vertical = 8.dp)) { Divider() } }
                items(videos, key = { it.uri.toString() }) { v ->
                    val subs = SubtitleFileMatcher.match(v.name, names)
                    val rec = lib.videos.firstOrNull { it.uri == v.uri.toString() }
                    Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .pressable({ navigate(Screen.Player(v.uri, uri)) }).padding(horizontal = 8.dp, vertical = 12.dp).testTag("video-${v.name}"),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Mugi.Surface2), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Mugi.Fg, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(v.name.substringBeforeLast('.'), style = Type.bodyMedium, color = Mugi.Fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(v.name.substringAfterLast('.').uppercase(), style = Type.mono, color = Mugi.Faint)
                                if (v.size > 0) Text("  ·  ${humanSize(v.size)}", style = Type.mono, color = Mugi.Faint)
                                subs.mapNotNull { it.language }.distinct().forEach { l ->
                                    Spacer(Modifier.width(6.dp))
                                    Chip(l.uppercase(), color = Mugi.Accent, background = Mugi.AccentSoft, border = Mugi.AccentSoft)
                                }
                            }
                            if (rec != null && rec.durationSec > 0 && rec.positionSec > 0) {
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ProgressLine((rec.positionSec / rec.durationSec).toFloat(), Modifier.weight(1f))
                                    Spacer(Modifier.width(10.dp))
                                    Text(TimeFormat.clock(rec.positionSec), style = Type.mono, color = Mugi.Muted)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

@Composable
fun TopBar(title: String, back: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconAction(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = back)
        Spacer(Modifier.width(4.dp))
        Text(title, style = Type.heading, color = Mugi.Fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        trailing()
    }
}

fun humanSize(b: Long): String = when {
    b >= 1L shl 30 -> "%.1f GB".format(b / (1L shl 30).toDouble())
    b >= 1L shl 20 -> "%.0f MB".format(b / (1L shl 20).toDouble())
    else -> "%.0f KB".format(b / 1024.0)
}
