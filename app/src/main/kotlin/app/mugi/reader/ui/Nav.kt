package app.mugi.reader.ui

import android.net.Uri

sealed interface Screen {
    data object Home : Screen
    data class Folder(val uri: Uri, val title: String) : Screen
    data class Player(val video: Uri, val folder: Uri?, val startAt: Double? = null, val startPaused: Boolean = false) : Screen
    data object Dictionaries : Screen
    data object Settings : Screen
}
