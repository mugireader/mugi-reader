package app.mugi.reader.dict

import app.mugi.reader.core.DictEntry
import app.mugi.reader.core.FrequencyBlock
import app.mugi.reader.core.GlossaryBlock
import app.mugi.reader.core.LookupEngine
import app.mugi.reader.core.PitchBlock
import app.mugi.reader.core.Profile
import de.manhhao.hoshi.HoshiDicts
import de.manhhao.hoshi.LookupOptions
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.util.UUID

@Serializable
data class InstalledDictionary(
    val dir: String,
    val title: String,
    val terms: Long,
    val freqs: Long,
    val pitches: Long,
    val kanji: Long,
    val enabled: Boolean = true,
    val order: Int = 0,
) {
    val kinds: List<String> get() = buildList {
        if (terms > 0) add("Terms")
        if (freqs > 0) add("Frequency")
        if (pitches > 0) add("Pitch")
        if (kanji > 0) add("Kanji")
    }
}

/** The list after an import: an update keeps its place, because the order is the user's priority (FR-08). */
internal fun withImported(existing: List<InstalledDictionary>, entry: InstalledDictionary): List<InstalledDictionary> =
    if (existing.any { it.title == entry.title }) existing.map { if (it.title == entry.title) entry else it }
    else existing + entry

class DictionaryImportException(message: String) : Exception(message)

/**
 * Imports Yomitan dictionaries per profile and answers lookups through hoshidicts (FR-05, FR-08, ADR-0004).
 * Layout: `<root>/<profile>/<dir>/` holds what the native importer wrote; `<root>/<profile>/dictionaries.json`
 * holds titles, counts, order and the enabled flag.
 *
 * Locking: [lock] guards metadata and lookup sessions and is only held briefly, so the UI can list
 * dictionaries while a long import runs. [importLock] serializes imports; the native import (tens of seconds
 * for Jitendex) runs under it alone. Holding one lock across the import caused an ANR on first launch.
 */
class DictionaryManager(private val root: File) : LookupEngine {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val lock = Any()
    private val importLock = Any()
    private val sessions = HashMap<Profile, Long>()
    private val dirty = HashSet<Profile>(Profile.entries)

    private fun profileDir(p: Profile) = File(root, p.id).apply { mkdirs() }
    private fun metaFile(p: Profile) = File(profileDir(p), "dictionaries.json")

    fun list(p: Profile): List<InstalledDictionary> = synchronized(lock) {
        val f = metaFile(p)
        if (!f.exists()) emptyList()
        else runCatching { json.decodeFromString<List<InstalledDictionary>>(f.readText()) }.getOrDefault(emptyList())
            .sortedBy { it.order }
    }

    private fun save(p: Profile, items: List<InstalledDictionary>) {
        val f = metaFile(p)
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(json.encodeToString(items.mapIndexed { i, d -> d.copy(order = i) }))
        tmp.renameTo(f)
        dirty.add(p)
    }

    /** Imports one Yomitan zip. Re-importing a dictionary with the same title replaces it. */
    fun import(p: Profile, input: InputStream): InstalledDictionary = synchronized(importLock) {
        val dir = profileDir(p)
        val id = UUID.randomUUID().toString()
        val zip = File(dir, ".import-$id.zip")
        val staging = File(dir, ".import-$id").apply { mkdirs() }
        try {
            input.use { src -> zip.outputStream().use { src.copyTo(it) } }
            val r = HoshiDicts.importDictionary(zip.absolutePath, staging.absolutePath, false)
            if (!r.success) throw DictionaryImportException(r.error.ifBlank { "This file is not a Yomitan dictionary." })
            val produced = staging.listFiles()?.firstOrNull { it.isDirectory }
                ?: throw DictionaryImportException("The dictionary had no supported contents.")
            if (r.termCount + r.freqCount + r.pitchCount + r.kanjiCount == 0L) {
                throw DictionaryImportException("The dictionary had no terms, frequencies, pitch or kanji.")
            }
            synchronized(lock) {
                val existing = list(p)
                val replaced = existing.firstOrNull { it.title == r.title }
                val target = File(dir, replaced?.dir ?: safeName(r.title, existing.map { it.dir }.toSet()))
                target.deleteRecursively()
                if (!produced.renameTo(target)) {
                    produced.copyRecursively(target, overwrite = true)
                }
                val entry = InstalledDictionary(target.name, r.title, r.termCount, r.freqCount, r.pitchCount, r.kanjiCount,
                    enabled = replaced?.enabled ?: true, order = replaced?.order ?: existing.size)
                save(p, withImported(existing, entry))
                entry
            }
        } finally {
            zip.delete()
            staging.deleteRecursively()
        }
    }

    private fun safeName(title: String, taken: Set<String>): String {
        val base = title.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").trim('_').ifEmpty { "dictionary" }.take(60)
        var name = base
        var i = 2
        while (name in taken) name = "${base}_${i++}"
        return name
    }

    fun delete(p: Profile, dir: String) = synchronized(lock) {
        File(profileDir(p), dir).deleteRecursively()
        save(p, list(p).filterNot { it.dir == dir })
    }

    fun setEnabled(p: Profile, dir: String, enabled: Boolean) = synchronized(lock) {
        save(p, list(p).map { if (it.dir == dir) it.copy(enabled = enabled) else it })
    }

    fun move(p: Profile, dir: String, delta: Int) = synchronized(lock) {
        val items = list(p).toMutableList()
        val i = items.indexOfFirst { it.dir == dir }
        val j = (i + delta).coerceIn(0, items.size - 1)
        if (i < 0 || i == j) return@synchronized
        items.add(j, items.removeAt(i))
        save(p, items)
    }

    private fun session(p: Profile): Long {
        var s = sessions[p]
        if (s == null) {
            s = HoshiDicts.createLookupObject(p.id)
            sessions[p] = s
            dirty.add(p)
        }
        if (p in dirty) {
            val enabled = list(p).filter { it.enabled }
            val dir = profileDir(p)
            fun paths(sel: (InstalledDictionary) -> Boolean) = enabled.filter(sel).map { File(dir, it.dir).absolutePath }.toTypedArray()
            HoshiDicts.rebuildQuery(s, paths { it.terms > 0 }, paths { it.freqs > 0 }, paths { it.pitches > 0 }, paths { it.kanji > 0 })
            dirty.remove(p)
        }
        return s
    }

    fun styles(p: Profile): String = synchronized(lock) {
        HoshiDicts.getStyles(session(p)).joinToString("\n") { st ->
            // Scope each dictionary's CSS to its own glossary blocks, as Yomitan does.
            val name = st.dictName.replace("\"", "\\\"")
            st.styles.replace(Regex("""([^{}]+)\{""")) { m ->
                val sel = m.groupValues[1].trim()
                if (sel.startsWith("@")) m.value
                else sel.split(',').joinToString(",") { "[data-dictionary=\"$name\"] ${it.trim()}" } + "{"
            }
        }
    }

    override fun lookup(profile: Profile, text: String): List<DictEntry> = synchronized(lock) {
        if (text.isBlank()) return@synchronized emptyList()
        val results = HoshiDicts.lookup(session(profile), text, 16, 16, LookupOptions())
        results.map { r ->
            DictEntry(
                matched = r.matched,
                expression = r.term.expression,
                reading = r.term.reading,
                glossaries = r.term.glossaries.map { GlossaryBlock(it.dictName, it.glossary, it.definitionTags, it.termTags) },
                frequencies = r.term.frequencies.map { f -> FrequencyBlock(f.dictName, f.frequencies.map { it.displayValue.ifBlank { it.value.toString() } }) },
                pitches = r.term.pitches.map { p -> PitchBlock(p.dictName, p.pitches.map { it.position }) },
                deinflection = r.traceCandidates.firstOrNull()?.trace?.map { it.name }?.filter { it.isNotBlank() }.orEmpty(),
            )
        }
    }

    fun close() = synchronized(lock) {
        sessions.values.forEach { HoshiDicts.destroyLookupObject(it) }
        sessions.clear()
    }
}
