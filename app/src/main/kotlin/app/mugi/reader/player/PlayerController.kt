package app.mugi.reader.player

import android.net.Uri
import android.util.Log
import app.mugi.reader.core.Cue
import app.mugi.reader.core.CueBackPolicy
import app.mugi.reader.core.CueIndex
import app.mugi.reader.core.CueText
import app.mugi.reader.core.DictEntry
import app.mugi.reader.core.EntryGrouping
import app.mugi.reader.core.LanguageResolver
import app.mugi.reader.core.LookupEngine
import app.mugi.reader.core.MatroskaSubtitleReader
import app.mugi.reader.core.ChannelSource
import app.mugi.reader.core.PlayerIntent
import app.mugi.reader.core.Profile
import app.mugi.reader.core.ResumePolicy
import app.mugi.reader.core.ScanPauseTracker
import app.mugi.reader.core.SubOffset
import app.mugi.reader.core.SubtitleParser
import app.mugi.reader.data.LibraryStore
import app.mugi.reader.data.MediaFiles
import `is`.xyz.mpv.MPVLib
import `is`.xyz.mpv.MPVNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class Popup(
    val query: String,
    /** True when the scan came from the second subtitle line. */
    val secondary: Boolean = false,
    val profile: Profile,
    val entries: List<DictEntry>?,
    val cueText: String,
    val tapIndex: Int,
    /** Box of the tapped character in root pixels, for the popup style. */
    val anchor: androidx.compose.ui.geometry.Rect? = null,
)

data class PlayerUiState(
    val title: String = "",
    val position: Double = 0.0,
    val duration: Double = 0.0,
    val paused: Boolean = true,
    val buffering: Boolean = false,
    val cue: String = "",
    val secondaryCue: String = "",
    val tracks: List<Track> = emptyList(),
    val sid: Int = -1,
    val secondarySid: Int = -1,
    val aid: Int = -1,
    val offset: SubOffset = SubOffset.Zero,
    val speed: Double = 1.0,
    val profile: Profile = Profile.Japanese,
    val profileOverride: Profile? = null,
    val indexing: Boolean = false,
    val cueCount: Int = 0,
    val popup: Popup? = null,
    val resumeOffer: Double? = null,
    val error: String? = null,
    val flash: Flash? = null,
    val hwdec: String = "",
)

/** A short on-screen confirmation of a tap-zone action. */
data class Flash(val kind: Kind, val serial: Long) { enum class Kind { Back, Next, Restart, Offset, NoCue, BadSubtitle } }

/**
 * Owns one playback session (FR-01 to FR-10, BR-01). mpv is a process-wide singleton (MPVLib),
 * so only one controller is active at a time.
 */
class PlayerController(
    private val files: MediaFiles,
    private val library: LibraryStore,
    private val lookup: LookupEngine,
    private val lastProfile: () -> Profile,
    private val onProfileUsed: (Profile) -> Unit,
) : MPVLib.EventObserver {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var videoUri: Uri? = null
    private var folderUri: Uri? = null
    private val indexes = HashMap<Int, CueIndex>()
    private var embeddedCues: Map<Long, List<Cue>>? = null
    private val externalCues = HashMap<String, List<Cue>>()
    private val scanPause = ScanPauseTracker()
    var pauseOnScan: Boolean = false
    private var flashSerial = 0L
    private var saveJob: Job? = null
    private var loaded = false
    private var pendingResume: Double? = null
    /** The saved position the user has not gone back to yet; kept until this session replaces it. */
    private var unresumed: Double? = null
    private var startAt: Double? = null
    private var startPaused = false

    fun attach() { MPVLib.addObserver(this) }

    /** Prepares the session and returns the path mpv should open once its surface exists, or null on error. */
    fun prepare(video: Uri, folder: Uri?, startAt: Double? = null, startPaused: Boolean = false): String? {
        this.startAt = startAt
        this.startPaused = startPaused
        videoUri = video
        folderUri = folder
        val name = files.displayName(video)
        val rec = library.record(video.toString())
        val override = Profile.fromId(rec?.profileOverride)
        _state.update { it.copy(title = name.substringBeforeLast('.'), offset = SubOffset(rec?.offsetMs ?: 0), profileOverride = override) }
        library.upsert(video.toString()) { it.copy(name = name, folderUri = folder?.toString() ?: it.folderUri, lastOpened = System.currentTimeMillis()) }
        if (rec != null && ResumePolicy.shouldOffer(rec.positionSec, rec.durationSec)) {
            pendingResume = rec.positionSec
            unresumed = rec.positionSec
        }
        MPVLib.setPropertyDouble("sub-delay", (rec?.offsetMs ?: 0) / 1000.0)
        // Hold playback until subtitle tracks are set up in onFileLoaded.
        MPVLib.setPropertyBoolean("pause", true)
        saveJob = scope.launch { while (isActive) { delay(5000); savePosition() } }
        return runCatching { files.mpvPath(video) }
            .onFailure { e -> _state.update { it.copy(error = "Could not open this video: ${e.message}") } }
            .getOrNull()
    }

    private fun onFileLoaded() {
        if (loaded) return
        loaded = true
        val uri = videoUri ?: return
        val name = files.displayName(uri)
        scope.launch {
            // External subtitles next to the video (FR-03).
            val siblings = withContext(Dispatchers.IO) { files.siblingSubtitles(name, folderUri) }
            for ((cand, subUri) in siblings) {
                val local = withContext(Dispatchers.IO) { runCatching { files.cacheSubtitle(subUri, cand.name) }.getOrNull() } ?: continue
                val cues = withContext(Dispatchers.IO) { runCatching { SubtitleParser.parse(SubtitleParser.decode(local.readBytes(), cand.language), cand.format) }.getOrDefault(emptyList()) }
                externalCues[local.absolutePath] = cues
                val title = cand.language?.let { "${it.uppercase()} · ${cand.format.uppercase()}" } ?: cand.name
                MPVLib.command("sub-add", local.absolutePath, "auto", title, cand.language ?: "")
            }
            refreshTracks()
            chooseDefaultTracks()
            val at = startAt
            if (at != null) {
                pendingResume = null
                unresumed = null
                MPVLib.command("seek", "%.3f".format(java.util.Locale.ROOT, at), "absolute+exact")
            }
            pendingResume?.let { _state.update { s -> s.copy(resumeOffer = it) } }
            MPVLib.setPropertyBoolean("pause", startPaused)
            indexEmbedded(uri)
        }
    }

    private fun indexEmbedded(uri: Uri) {
        val ext = files.displayName(uri).substringAfterLast('.', "").lowercase()
        if (ext !in setOf("mkv", "mka", "mks", "webm")) return
        if (_state.value.tracks.none { it.type == "sub" && !it.external && !it.isImage }) return
        _state.update { it.copy(indexing = true) }
        scope.launch {
            val cues = withContext(Dispatchers.IO) {
                runCatching {
                    val (ch, closer) = files.openChannel(uri)
                    closer.use { MatroskaSubtitleReader(ChannelSource(ch)).readCues() }
                }.onFailure { Log.w(TAG, "matroska index failed", it) }.getOrNull()
            }
            embeddedCues = cues
            indexes.clear()
            _state.update { it.copy(indexing = false, cueCount = currentIndex()?.size ?: 0) }
        }
    }

    /** Japanese or Chinese text track first (D-07), then the default, then the first scannable one. */
    /** Stable identity of a subtitle track across launches: file name for external ones, track number for embedded. */
    fun keyOf(t: Track): String =
        if (t.external) "ext:" + (t.externalFile?.substringAfterLast('/') ?: t.title.orEmpty())
        else "emb:${t.srcId}:${t.lang.orEmpty()}:${t.codec.orEmpty()}"

    private fun trackByKey(key: String?): Track? = key?.let { k -> _state.value.tracks.firstOrNull { it.type == "sub" && keyOf(it) == k } }

    private fun chooseDefaultTracks() {
        val rec = videoUri?.let { library.record(it.toString()) }
        // What the user picked last time wins (FR-03, FR-10).
        val savedPrimary = rec?.primaryTrack
        val savedSecondary = rec?.secondaryTrack
        if (savedPrimary != null && (savedPrimary == OFF || trackByKey(savedPrimary) != null)) {
            applySub(trackByKey(savedPrimary)?.id ?: -1)
            if (savedSecondary != null) applySecondary(trackByKey(savedSecondary)?.id ?: -1)
            else autoSecondary(trackByKey(savedPrimary))
            return
        }
        val subs = _state.value.tracks.filter { it.type == "sub" && !it.isImage }
        val last = lastProfile()
        val primary = subs.firstOrNull { LanguageResolver.profileFor(it.lang) == (_state.value.profileOverride ?: last) }
            ?: subs.firstOrNull { LanguageResolver.profileFor(it.lang) != null }
            ?: subs.firstOrNull { it.selected } ?: subs.firstOrNull()
        primary?.let { applySub(it.id) }
        autoSecondary(primary)
    }

    private fun autoSecondary(primary: Track?) {
        if (primary == null) return
        val english = _state.value.tracks.firstOrNull { it.type == "sub" && !it.isImage && it.id != primary.id && LanguageResolver.normalize(it.lang ?: "") in setOf("en", "eng") }
        if (english != null) applySecondary(english.id)
    }

    /** A user choice: applies and remembers it for this video. */
    fun selectSub(id: Int) {
        applySub(id)
        remember { it.copy(primaryTrack = trackKeyOrOff(id)) }
    }

    fun selectSecondary(id: Int) {
        applySecondary(id)
        remember { it.copy(secondaryTrack = trackKeyOrOff(id)) }
    }

    private fun trackKeyOrOff(id: Int) = _state.value.tracks.firstOrNull { it.id == id && it.type == "sub" }?.let(::keyOf) ?: OFF

    private fun remember(f: (app.mugi.reader.data.VideoRecord) -> app.mugi.reader.data.VideoRecord) {
        videoUri?.let { u -> library.upsert(u.toString(), f) }
    }

    /** The saved offset for a track, falling back to the video's older single offset. */
    private fun offsetFor(t: Track?): SubOffset {
        val rec = videoUri?.let { library.record(it.toString()) } ?: return SubOffset.Zero
        val key = t?.let(::keyOf)
        return SubOffset(key?.let { rec.trackOffsets[it] } ?: if (rec.trackOffsets.isEmpty()) rec.offsetMs else 0L)
    }

    private fun applySub(id: Int) {
        if (id <= 0) MPVLib.setPropertyString("sid", "no") else MPVLib.setPropertyInt("sid", id)
        // Embedded tracks only decode packets mpv reads after the switch; re-read the current spot so the line shows while paused.
        if (loaded) MPVLib.command("seek", "0", "relative+exact")
        val t = _state.value.tracks.firstOrNull { it.id == id && it.type == "sub" }
        val profile = LanguageResolver.resolve(_state.value.profileOverride, t?.lang, lastProfile())
        onProfileUsed(profile)
        val offset = offsetFor(t)
        MPVLib.setPropertyDouble("sub-delay", offset.seconds)
        _state.update { it.copy(sid = id, profile = profile, offset = offset, cueCount = currentIndex(id)?.size ?: 0) }
    }

    private fun applySecondary(id: Int) {
        if (id <= 0) MPVLib.setPropertyString("secondary-sid", "no") else MPVLib.setPropertyInt("secondary-sid", id)
        val t = _state.value.tracks.firstOrNull { it.id == id && it.type == "sub" }
        runCatching { MPVLib.setPropertyDouble("secondary-sub-delay", offsetFor(t).seconds) }
        if (loaded) MPVLib.command("seek", "0", "relative+exact")
    }

    fun selectAudio(id: Int) = MPVLib.setPropertyInt("aid", id)

    fun chooseProfile(p: Profile) {
        val uri = videoUri ?: return
        val t = _state.value.tracks.firstOrNull { it.id == _state.value.sid && it.type == "sub" }
        val override = LanguageResolver.overrideFor(p, t?.lang)
        library.upsert(uri.toString()) { it.copy(profileOverride = override?.id) }
        onProfileUsed(p)
        _state.update { it.copy(profileOverride = override, profile = p) }
    }

    private fun currentIndex(sid: Int = _state.value.sid): CueIndex? {
        indexes[sid]?.let { return it }
        val t = _state.value.tracks.firstOrNull { it.id == sid && it.type == "sub" } ?: return null
        val cues = if (t.external) t.externalFile?.let { externalCues[it] }
            else t.srcId?.let { embeddedCues?.get(it.toLong()) }
        return cues?.let { CueIndex(it) }?.also { indexes[sid] = it }
    }

    fun onIntent(i: PlayerIntent) {
        when (i) {
            PlayerIntent.CueBack -> cueJump(Flash.Kind.Back, mayRestart = true) { idx, t -> idx.back(t) }
            PlayerIntent.PreviousCue -> cueJump(Flash.Kind.Back) { idx, t -> idx.previous(t) }
            PlayerIntent.NextCue -> cueJump(Flash.Kind.Next) { idx, t -> idx.next(t) }
            PlayerIntent.ToggleControls, PlayerIntent.None -> Unit
            is PlayerIntent.Scan -> Unit
        }
    }

    private fun cueJump(kind: Flash.Kind, mayRestart: Boolean = false, pick: (CueIndex, Long) -> Cue?) {
        val idx = currentIndex()
        val delaySec = MPVLib.getPropertyDouble("sub-delay") ?: 0.0
        val pos = MPVLib.getPropertyDouble("time-pos") ?: _state.value.position
        if (idx == null || idx.size == 0) {
            // No index yet (embedded track still indexing): fall back to mpv (FR-06, FR-07).
            val arg = when {
                kind == Flash.Kind.Next -> 1
                // mpv reports cue times in file time, without sub-delay (measured 2026-12-28).
                mayRestart -> CueBackPolicy.subSeekArg(pos - delaySec, MPVLib.getPropertyDouble("sub-start"), MPVLib.getPropertyDouble("sub-end"))
                else -> -1
            }
            MPVLib.command("sub-seek", arg.toString())
            flash(if (arg == 0) Flash.Kind.Restart else kind)
            return
        }
        val t = Math.round((pos - delaySec) * 1000)
        val cue = pick(idx, t)
        if (cue == null) { flash(Flash.Kind.NoCue); return }
        val target = (cue.startMs + CueIndex.LAND_AFTER_START_MS) / 1000.0 + delaySec
        MPVLib.command("seek", "%.3f".format(java.util.Locale.ROOT, target), "absolute+exact")
        flash(if (kind == Flash.Kind.Back && idx.current(t)?.startMs == cue.startMs) Flash.Kind.Restart else kind)
    }

    private fun flash(kind: Flash.Kind) { _state.update { it.copy(flash = Flash(kind, ++flashSerial)) } }

    fun togglePause() {
        scanPause.onUserPlayToggle()
        MPVLib.setPropertyBoolean("pause", !_state.value.paused)
    }

    /** Spec 005 FR-01: the phone interrupts. Also holds a video that is still loading, and a popup must not resume it. */
    fun interrupt() {
        if (released) return
        startPaused = true
        scanPause.onUserPlayToggle()
        MPVLib.setPropertyBoolean("pause", true)
        savePosition()
    }

    fun resumeAfterInterruption() { if (!released) MPVLib.setPropertyBoolean("pause", false) }

    fun seekTo(sec: Double) = MPVLib.command("seek", "%.3f".format(java.util.Locale.ROOT, sec), "absolute")
    fun seekBy(sec: Double) = MPVLib.command("seek", sec.toString(), "relative")
    fun setSpeed(s: Double) = MPVLib.setPropertyDouble("speed", s)

    fun acceptResume() {
        val at = _state.value.resumeOffer
        if (at != null) seekTo(at)
        // Until mpv reports the new position, the old one must not be saved.
        _state.update { it.copy(resumeOffer = null, position = at ?: it.position) }
        pendingResume = null
        unresumed = null
    }
    fun dismissResume() { _state.update { it.copy(resumeOffer = null) }; pendingResume = null }

    /** FR-09: make the previous or next cue start now. */
    fun alignOffset(toNext: Boolean) {
        val idx = currentIndex() ?: return
        val pos = MPVLib.getPropertyDouble("time-pos") ?: return
        val cur = _state.value.offset
        val t = Math.round((pos - cur.seconds) * 1000)
        val cue = (if (toNext) idx.next(t) else idx.previous(t) ?: idx.restart(t)) ?: return
        setOffset(cur.alignTo(cue.startMs / 1000.0, pos))
    }

    fun nudgeOffset(ms: Long) = setOffset(_state.value.offset.nudge(ms))

    fun setOffset(o: SubOffset) {
        MPVLib.setPropertyDouble("sub-delay", o.seconds)
        val key = _state.value.tracks.firstOrNull { it.id == _state.value.sid && it.type == "sub" }?.let(::keyOf)
        remember { r -> r.copy(offsetMs = o.ms, trackOffsets = if (key == null) r.trackOffsets else r.trackOffsets + (key to o.ms)) }
        _state.update { it.copy(offset = o) }
        flash(Flash.Kind.Offset)
    }

    /** FR-05: scan from the tapped character. */
    /** Profile for the second line, or null when its language has no dictionary (English). */
    fun secondaryProfile(): Profile? = _state.value.let { s ->
        LanguageResolver.profileFor(s.tracks.firstOrNull { it.id == s.secondarySid && it.type == "sub" }?.lang)
    }

    fun scan(query: String, cueText: String, tapIndex: Int, secondary: Boolean = false, anchor: androidx.compose.ui.geometry.Rect? = null) {
        val profile = if (secondary) secondaryProfile() ?: return else _state.value.profile
        if (scanPause.onScan(pauseOnScan, _state.value.paused)) MPVLib.setPropertyBoolean("pause", true)
        _state.update { it.copy(popup = Popup(query, secondary, profile, null, cueText, tapIndex, anchor)) }
        scope.launch {
            val entries = withContext(Dispatchers.Default) {
                runCatching { EntryGrouping.group(lookup.lookup(profile, query)) }
                    .onFailure { Log.w(TAG, "lookup failed", it) }.getOrDefault(emptyList())
            }
            _state.update { s -> if (s.popup?.query == query) s.copy(popup = s.popup.copy(entries = entries)) else s }
        }
    }

    fun dismissPopup() {
        _state.update { it.copy(popup = null) }
        if (scanPause.onDismiss()) MPVLib.setPropertyBoolean("pause", false)
    }

    fun addSubtitleFile(uri: Uri) {
        scope.launch {
            val name = files.displayName(uri)
            val format = name.substringAfterLast('.', "srt").lowercase()
            val lang = app.mugi.reader.core.SubtitleFileMatcher.match("${name.substringBefore('.')}.mkv", listOf(name)).firstOrNull()?.language
            val local = withContext(Dispatchers.IO) {
                runCatching { files.cacheSubtitle(uri, name) }.onFailure { Log.w(TAG, "cannot read subtitle", it) }.getOrNull()
            }
            if (local == null) { flash(Flash.Kind.BadSubtitle); return@launch }
            externalCues[local.absolutePath] = withContext(Dispatchers.IO) { runCatching { SubtitleParser.parse(SubtitleParser.decode(local.readBytes(), lang), format) }.getOrDefault(emptyList()) }
            MPVLib.command("sub-add", local.absolutePath, "select", name, lang ?: "")
            refreshTracks()
            _state.value.tracks.lastOrNull { it.type == "sub" && it.externalFile == local.absolutePath }?.let { selectSub(it.id) }
        }
    }

    private fun refreshTracks() {
        val node = MPVLib.getPropertyNode("track-list")
        if (android.util.Log.isLoggable(TAG, Log.DEBUG) || app.mugi.reader.BuildConfig.DEBUG) Log.d(TAG, "track-list ${node?.toJson()}")
        val tracks = Track.parse(node)
        _state.update { it.copy(tracks = tracks) }
    }

    fun savePosition() {
        val uri = videoUri ?: return
        val s = _state.value
        if (s.duration <= 0) return
        val pos = ResumePolicy.positionToSave(s.position, s.duration, unresumed, offerOpen = pendingResume != null)
        if (pos != unresumed) unresumed = null
        library.upsert(uri.toString()) { it.copy(positionSec = pos, durationSec = s.duration) }
    }

    @Volatile private var released = false

    fun release() {
        if (released) return
        released = true
        savePosition()
        saveJob?.cancel()
        MPVLib.removeObserver(this)
        events.shutdown()
        scope.cancel()
    }

    /*
     * mpv calls these on its event thread while holding MPVLib's observer lock. Doing real work there
     * deadlocked against Compose disposal (found by PlayerFlowTest on 2026-12-27), so every callback
     * only queues its update on [events] and returns.
     */
    private val events = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "mugi-mpv-events") }
    private fun post(block: () -> Unit) { if (!released) runCatching { events.execute(block) } }

    override fun eventProperty(property: String) {
        if (property == "track-list") post { refreshTracksFromMpvThread() }
    }
    override fun eventProperty(property: String, value: Long) = Unit
    override fun eventProperty(property: String, value: Boolean) = post {
        when (property) {
            "pause" -> _state.update { it.copy(paused = value) }
            "paused-for-cache" -> _state.update { it.copy(buffering = value) }
        }
    }
    override fun eventProperty(property: String, value: String) = post {
        when (property) {
            "sub-text" -> _state.update { it.copy(cue = CueText.clean(value)) }
            "secondary-sub-text" -> _state.update { it.copy(secondaryCue = CueText.clean(value)) }
            "sid" -> _state.update { it.copy(sid = value.toIntOrNull() ?: -1) }
            "secondary-sid" -> _state.update { it.copy(secondarySid = value.toIntOrNull() ?: -1) }
            "aid" -> _state.update { it.copy(aid = value.toIntOrNull() ?: -1) }
            "hwdec-current" -> _state.update { it.copy(hwdec = value) }
        }
    }
    override fun eventProperty(property: String, value: Double) = post {
        when (property) {
            "time-pos" -> _state.update { it.copy(position = value) }
            "duration" -> _state.update { it.copy(duration = value) }
            "speed" -> _state.update { it.copy(speed = value) }
        }
    }
    override fun eventProperty(property: String, value: MPVNode) {
        if (property == "track-list") post { _state.update { it.copy(tracks = Track.parse(value)) } }
    }
    override fun event(eventId: Int, data: MPVNode) {
        when (eventId) {
            MPVLib.MpvEvent.MPV_EVENT_FILE_LOADED -> post { scope.launch { onFileLoaded() } }
            MPVLib.MpvEvent.MPV_EVENT_END_FILE -> {
                // Other reasons (stop, quit) are the app closing the video.
                if (data["reason"]?.asString() != "error") return
                val why = data["file_error"]?.asString() ?: "unknown error"
                post { _state.update { it.copy(error = "mpv could not play it: $why.") } }
            }
        }
    }

    private fun refreshTracksFromMpvThread() { scope.launch { refreshTracks() } }

    /** Test hook: the cue index of the selected track, or null while it is being built. */
    fun cueIndexForTest(): CueIndex? = currentIndex()

    companion object {
        private const val TAG = "MugiPlayer"
        const val OFF = "off"
    }
}
