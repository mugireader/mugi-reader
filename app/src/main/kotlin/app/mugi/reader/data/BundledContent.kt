package app.mugi.reader.data

import android.content.Context
import android.net.Uri
import android.util.Log
import app.mugi.reader.core.Profile
import app.mugi.reader.dict.DictionaryManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Installs what the personal build ships with (tools/bundle/): Jitendex and CC-CEDICT, and sample clips with
 * their subtitles. Runs once per bundle version, in the background, on first launch. A build without
 * app/bundled/ ships nothing and this does nothing.
 */
class BundledContent(private val context: Context, private val dictionaries: DictionaryManager, private val library: LibraryStore) {
    data class Progress(val running: Boolean = false, val step: String = "", val done: Int = 0, val total: Int = 0, val error: String? = null)

    private val _progress = MutableStateFlow(Progress())
    val progress: StateFlow<Progress> = _progress.asStateFlow()

    private val marker get() = File(context.filesDir, "bundled.v$VERSION")
    val samplesDir: File get() = File(context.filesDir, "Samples")

    fun dictionaryAssets(): List<Pair<Profile, String>> = Profile.entries.flatMap { p ->
        (context.assets.list("dicts/${p.id}") ?: emptyArray()).filter { it.endsWith(".zip") }.sorted().map { p to "dicts/${p.id}/$it" }
    }

    fun sampleAssets(): List<String> = (context.assets.list("samples") ?: emptyArray()).sorted()

    /** Blocking; call off the main thread. */
    fun installIfNeeded() {
        if (marker.exists()) return
        val dicts = dictionaryAssets()
        val samples = sampleAssets()
        if (dicts.isEmpty() && samples.isEmpty()) { marker.writeText("empty"); return }
        val total = dicts.size + if (samples.isNotEmpty()) 1 else 0
        var done = 0
        try {
            if (samples.isNotEmpty()) {
                _progress.value = Progress(true, "Copying sample videos", done, total)
                samplesDir.mkdirs()
                for (name in samples) {
                    val out = File(samplesDir, name)
                    if (out.exists()) continue
                    val tmp = File(samplesDir, ".$name.part")
                    context.assets.open("samples/$name").use { i -> tmp.outputStream().use { i.copyTo(it, 1 shl 16) } }
                    tmp.renameTo(out)
                }
                library.addFolder(Uri.fromFile(samplesDir).toString())
                done++
            }
            for ((profile, path) in dicts) {
                val label = titlePrefix(path.substringAfterLast('/').removeSuffix(".zip"))
                _progress.value = Progress(true, "Installing $label for ${profile.label}", done, total)
                val existing = dictionaries.list(profile)
                if (existing.none { it.title.startsWith(titlePrefix(label)) }) {
                    context.assets.open(path).use { dictionaries.import(profile, it) }
                }
                done++
            }
            marker.writeText("ok")
            _progress.value = Progress(false, "", done, total)
        } catch (e: Throwable) {
            Log.e("MugiBundled", "install failed", e)
            _progress.value = Progress(false, "", done, total, e.message ?: e.toString())
        }
    }

    /** Asset file name to the start of the dictionary title, so a re-run does not import twice. */
    private fun titlePrefix(file: String) = when {
        file.startsWith("jitendex", ignoreCase = true) -> "Jitendex"
        file.startsWith("CC-CEDICT", ignoreCase = true) -> "CC-CEDICT"
        else -> file
    }

    companion object { const val VERSION = 1 }
}
