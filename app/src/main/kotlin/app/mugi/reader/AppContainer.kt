package app.mugi.reader

import android.app.Application
import android.content.Context
import app.mugi.reader.core.Profile
import app.mugi.reader.data.LibraryStore
import app.mugi.reader.data.MediaFiles
import app.mugi.reader.data.Settings
import app.mugi.reader.data.SettingsStore
import app.mugi.reader.dict.DictionaryManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

/** Hand-wired dependencies (design §1, C-02). */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settingsStore = SettingsStore(context)
    val settings: StateFlow<Settings> = settingsStore.flow.stateIn(appScope, SharingStarted.Eagerly, Settings())
    val library = LibraryStore(File(context.filesDir, "library.json"))
    val files = MediaFiles(context)
    val dictionaries = DictionaryManager(File(context.filesDir, "dicts"))
    val bundled = app.mugi.reader.data.BundledContent(context, dictionaries, library)

    fun rememberProfile(p: Profile) {
        if (settings.value.lastProfile != p) appScope.launch { settingsStore.update { it.copy(lastProfile = p) } }
    }
}

class MugiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Context.container: AppContainer get() = (applicationContext as MugiApp).container
