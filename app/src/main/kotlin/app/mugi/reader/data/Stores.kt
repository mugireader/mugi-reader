package app.mugi.reader.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.mugi.reader.core.DictStyle
import app.mugi.reader.core.PopupOptions
import app.mugi.reader.core.Profile
import app.mugi.reader.core.TapZoneConfig
import app.mugi.reader.core.TonePalette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

private val Context.settingsStore by preferencesDataStore("settings")

enum class SubFont(val label: String) { Serif("Mincho / Song"), Sans("Gothic / Hei") }

/** How a scan shows its results (FR-05). */
enum class LookupStyle(val label: String) { Popup("Popup by the word"), Panel("Side panel") }

data class Settings(
    val pauseOnScan: Boolean = false,
    val subSize: Float = 26f,
    val subFont: SubFont = SubFont.Serif,
    val subBottom: Float = 0.08f,
    val subBackdrop: Boolean = false,
    val zoneLeft: Float = 0.35f,
    val zoneRight: Float = 0.35f,
    val lastProfile: Profile = Profile.Japanese,
    val hwdec: Boolean = true,
    /** Dual subtitles (FR-10): the second line at the top of the screen, like the owner's mpv dual-subs.lua. */
    val secondaryOnTop: Boolean = true,
    val lookupStyle: LookupStyle = LookupStyle.Popup,
    /** How an entry is drawn (spec 002 FR-01, D-01): Compact by default. */
    val dictStyle: DictStyle = DictStyle.Compact,
    val tonePalette: TonePalette = TonePalette.Standard,
    /** Pure black popup background (spec 002 FR-08). */
    val oled: Boolean = false,
    val hanziTones: Boolean = false,
) {
    val popupOptions: PopupOptions get() = PopupOptions(dictStyle, tonePalette, oled, hanziTones)
    val zones: TapZoneConfig get() = TapZoneConfig(zoneLeft, zoneRight)
}

/** User settings (FR-04, FR-05, FR-06, FR-08). DataStore-backed. */
class SettingsStore(private val context: Context) {
    private object K {
        val pause = booleanPreferencesKey("pause_on_scan")
        val size = floatPreferencesKey("sub_size")
        val font = stringPreferencesKey("sub_font")
        val bottom = floatPreferencesKey("sub_bottom")
        val backdrop = booleanPreferencesKey("sub_backdrop")
        val zl = floatPreferencesKey("zone_left")
        val zr = floatPreferencesKey("zone_right")
        val last = stringPreferencesKey("last_profile")
        val hw = booleanPreferencesKey("hwdec")
        val top = booleanPreferencesKey("secondary_top")
        val style = stringPreferencesKey("lookup_style")
        val dictStyle = stringPreferencesKey("dict_style")
        val palette = stringPreferencesKey("tone_palette")
        val oled = booleanPreferencesKey("oled")
        val hanziTones = booleanPreferencesKey("hanzi_tones")
    }

    val flow: Flow<Settings> = context.settingsStore.data.map { p -> p.toSettings() }

    private fun Preferences.toSettings() = Settings(
        pauseOnScan = this[K.pause] ?: false,
        subSize = this[K.size] ?: 26f,
        subFont = this[K.font]?.let { runCatching { SubFont.valueOf(it) }.getOrNull() } ?: SubFont.Serif,
        subBottom = this[K.bottom] ?: 0.08f,
        subBackdrop = this[K.backdrop] ?: false,
        zoneLeft = this[K.zl] ?: 0.35f,
        zoneRight = this[K.zr] ?: 0.35f,
        lastProfile = Profile.fromId(this[K.last]) ?: Profile.Japanese,
        hwdec = this[K.hw] ?: true,
        secondaryOnTop = this[K.top] ?: true,
        lookupStyle = this[K.style]?.let { runCatching { LookupStyle.valueOf(it) }.getOrNull() } ?: LookupStyle.Popup,
        dictStyle = this[K.dictStyle]?.let { runCatching { DictStyle.valueOf(it) }.getOrNull() } ?: DictStyle.Compact,
        tonePalette = this[K.palette]?.let { runCatching { TonePalette.valueOf(it) }.getOrNull() } ?: TonePalette.Standard,
        oled = this[K.oled] ?: false,
        hanziTones = this[K.hanziTones] ?: false,
    )

    suspend fun update(f: (Settings) -> Settings) {
        context.settingsStore.edit { p ->
            val n = f(p.toSettings())
            p[K.pause] = n.pauseOnScan
            p[K.size] = n.subSize
            p[K.font] = n.subFont.name
            p[K.bottom] = n.subBottom
            p[K.backdrop] = n.subBackdrop
            p[K.zl] = n.zoneLeft
            p[K.zr] = n.zoneRight
            p[K.last] = n.lastProfile.id
            p[K.hw] = n.hwdec
            p[K.top] = n.secondaryOnTop
            p[K.style] = n.lookupStyle.name
            p[K.dictStyle] = n.dictStyle.name
            p[K.palette] = n.tonePalette.name
            p[K.oled] = n.oled
            p[K.hanziTones] = n.hanziTones
        }
    }
}

@Serializable
data class VideoRecord(
    val uri: String,
    val name: String,
    val folderUri: String? = null,
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val offsetMs: Long = 0,
    val profileOverride: String? = null,
    val lastOpened: Long = 0,
    /** Track keys the user picked ("off" for none), restored on reopen (FR-03, FR-10). */
    val primaryTrack: String? = null,
    val secondaryTrack: String? = null,
    /** Subtitle offset per track key, in ms (FR-09). [offsetMs] mirrors the primary track's. */
    val trackOffsets: Map<String, Long> = emptyMap(),
)

@Serializable
data class LibraryData(val folders: List<String> = emptyList(), val videos: List<VideoRecord> = emptyList())

/** Library folders, recent videos, resume positions and per-video offsets (FR-01, FR-08, FR-09). */
class LibraryStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(load())
    val state: StateFlow<LibraryData> = _state.asStateFlow()

    private fun load(): LibraryData {
        if (!file.exists()) return LibraryData()
        return runCatching { json.decodeFromString<LibraryData>(file.readText()) }.getOrElse {
            // The next update writes a new file, so keep the unreadable one for recovery.
            file.renameTo(File(file.parentFile, file.name + ".damaged"))
            LibraryData()
        }
    }

    @Synchronized
    fun update(f: (LibraryData) -> LibraryData) {
        val n = f(_state.value)
        _state.value = n
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json.encodeToString(LibraryData.serializer(), n))
        tmp.renameTo(file)
    }

    fun record(uri: String): VideoRecord? = _state.value.videos.firstOrNull { it.uri == uri }

    fun upsert(uri: String, f: (VideoRecord) -> VideoRecord) = update { d ->
        val cur = d.videos.firstOrNull { it.uri == uri } ?: VideoRecord(uri, uri.substringAfterLast("%2F").substringAfterLast('/'))
        d.copy(videos = listOf(f(cur)) + d.videos.filterNot { it.uri == uri }.take(199))
    }

    fun addFolder(uri: String) = update { it.copy(folders = (listOf(uri) + it.folders.filterNot { f -> f == uri })) }
    fun removeFolder(uri: String) = update { it.copy(folders = it.folders.filterNot { f -> f == uri }) }
    fun forget(uri: String) = update { it.copy(videos = it.videos.filterNot { v -> v.uri == uri }) }
}
