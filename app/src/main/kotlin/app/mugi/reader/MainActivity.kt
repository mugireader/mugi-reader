package app.mugi.reader

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import app.mugi.reader.ui.DictionariesScreen
import app.mugi.reader.ui.FolderScreen
import app.mugi.reader.ui.HomeScreen
import app.mugi.reader.ui.Mugi
import app.mugi.reader.ui.MugiTheme
import app.mugi.reader.ui.PlayerScreen
import app.mugi.reader.ui.Screen
import app.mugi.reader.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    private val stack = mutableStateListOf<Screen>(Screen.Home)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        // First-launch install of bundled dictionaries and samples. Instrumented tests skip it to keep timing deterministic.
        if (!intent.getBooleanExtra(EXTRA_SKIP_SETUP, false)) {
            container.appScope.launch(kotlinx.coroutines.Dispatchers.IO) { container.bundled.installIfNeeded() }
        }
        handleIntent(intent)
        setContent {
            MugiTheme {
                val top = stack.last()
                BackHandler(enabled = stack.size > 1) { stack.removeAt(stack.lastIndex) }
                val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) else finish() }
                val navigate: (Screen) -> Unit = { stack.add(it) }
                Box(Modifier.fillMaxSize().background(Mugi.Bg)) {
                    AnimatedContent(top, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "nav") { s ->
                        when (s) {
                            Screen.Home -> HomeScreen(navigate)
                            is Screen.Folder -> FolderScreen(s.uri, s.title, s.uri, back, navigate)
                            is Screen.Player -> PlayerScreen(s.video, s.folder, back, s.startAt, s.startPaused)
                            Screen.Dictionaries -> DictionariesScreen(back)
                            Screen.Settings -> SettingsScreen(back)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** "Open with" from a file manager plays the video directly (FR-01). */
    private fun handleIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri: Uri = intent.data ?: return
        val folder = intent.getStringExtra(EXTRA_FOLDER)?.let(Uri::parse)
        stack.removeAll { it is Screen.Player }
        // Start time and paused start exist for deterministic instrumented tests and "open at" links.
        val startAt = intent.getDoubleExtra(EXTRA_START_AT, -1.0).takeIf { it >= 0 }
        stack.add(Screen.Player(uri, folder, startAt, intent.getBooleanExtra(EXTRA_START_PAUSED, false)))
    }

    companion object {
        const val EXTRA_FOLDER = "app.mugi.reader.FOLDER"
        const val EXTRA_START_AT = "app.mugi.reader.START_AT"
        const val EXTRA_START_PAUSED = "app.mugi.reader.START_PAUSED"
        const val EXTRA_SKIP_SETUP = "app.mugi.reader.SKIP_SETUP"
    }
}
