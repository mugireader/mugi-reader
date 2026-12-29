package app.mugi.reader.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.mugi.reader.container
import app.mugi.reader.core.GestureInterpreter
import app.mugi.reader.core.LanguageResolver
import app.mugi.reader.core.LookupText
import app.mugi.reader.core.PlayerIntent
import app.mugi.reader.core.PopupHtml
import app.mugi.reader.core.PopupOptions
import app.mugi.reader.core.Profile
import app.mugi.reader.core.SubOffset
import app.mugi.reader.core.TimeFormat
import app.mugi.reader.data.LookupStyle
import app.mugi.reader.data.SubFont
import app.mugi.reader.player.Flash
import app.mugi.reader.player.Interruptions
import app.mugi.reader.player.MpvSurface
import app.mugi.reader.player.PlayerController
import app.mugi.reader.player.PlayerUiState
import app.mugi.reader.player.Popup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

private enum class Sheet { None, Tracks, Timing }

private object PlayerWindow {
    var active = 0
    var before = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
}

/** Holds where the cue text is drawn, so the gesture layer can tell a tap on a character from a zone tap. */
private class CueHit {
    var layout: TextLayoutResult? = null
    var coords: LayoutCoordinates? = null
    var text: String = ""

    /** Character offset under [root] (a root-relative point), only if it is inside that character's box. */
    fun charAt(root: Offset): Int? {
        val l = layout ?: return null
        val c = coords ?: return null
        if (!c.isAttached) return null
        val local = c.windowToLocal(root)
        if (local.y < 0 || local.y > l.size.height) return null
        val i = l.getOffsetForPosition(local)
        for (candidate in listOf(i, i - 1)) {
            if (candidate < 0 || candidate >= text.length) continue
            val box = l.getBoundingBox(candidate)
            val pad = 4f
            if (local.x >= box.left - pad && local.x <= box.right + pad && local.y >= box.top - pad && local.y <= box.bottom + pad) return candidate
        }
        return null
    }

    /**
     * Where the popup should sit for character [i], in root pixels: horizontally on the character, vertically
     * clear of the whole subtitle block so no line of the cue is covered.
     */
    fun boxInRoot(i: Int): androidx.compose.ui.geometry.Rect? {
        val l = layout ?: return null
        val c = coords ?: return null
        if (!c.isAttached || i !in text.indices) return null
        val origin = c.localToRoot(Offset.Zero)
        val b = l.getBoundingBox(i).translate(origin)
        return androidx.compose.ui.geometry.Rect(b.left, origin.y, b.right, origin.y + l.size.height)
    }
}

@Composable
fun PlayerScreen(video: Uri, folder: Uri?, back: () -> Unit, startAt: Double? = null, startPaused: Boolean = false) {
    val context = LocalContext.current
    val app = context.container
    val settings by app.settings.collectAsState()
    val controller = remember(video) {
        PlayerController(app.files, app.library, app.dictionaries, { app.settings.value.lastProfile }, app::rememberProfile)
    }
    controller.pauseOnScan = settings.pauseOnScan
    val state by controller.state.collectAsState()
    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteraction by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var sheet by remember { mutableStateOf(Sheet.None) }
    val cueHit = remember { CueHit() }
    val topHit = remember { CueHit() }
    val activity = context as? Activity

    // Spec 005 FR-01: leaving the app, unplugging headphones or losing audio focus pauses.
    val interruptions = remember(controller) { Interruptions(context.applicationContext, controller::interrupt, controller::resumeAfterInterruption) }
    DisposableEffect(interruptions) { interruptions.start(); onDispose { interruptions.stop() } }
    LaunchedEffect(interruptions, state.paused) { interruptions.onPlaying(!state.paused) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { interruptions.cancelResume(); controller.interrupt() }

    // Immersive, screen on, landscape by default while playing (design §6).
    DisposableEffect(Unit) {
        val window = activity?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets?.hide(WindowInsetsCompat.Type.systemBars())
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (PlayerWindow.active++ == 0) PlayerWindow.before = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            // Only the last player on screen restores the window (players can overlap during navigation).
            if (--PlayerWindow.active == 0) {
                insets?.show(WindowInsetsCompat.Type.systemBars())
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                activity?.requestedOrientation = PlayerWindow.before
            }
        }
    }

    val pickSub = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) controller.addSubtitleFile(uri) }

    LaunchedEffect(controlsVisible, lastInteraction, state.paused, sheet, state.popup == null) {
        if (controlsVisible && !state.paused && sheet == Sheet.None && state.popup == null) { delay(3500); controlsVisible = false }
    }

    BackHandler {
        when {
            state.popup != null -> controller.dismissPopup()
            sheet != Sheet.None -> sheet = Sheet.None
            else -> back()
        }
    }

    val viewConfig = LocalViewConfiguration.current
    val density = LocalDensity.current
    val currentState by rememberUpdatedState(state)
    val currentZones by rememberUpdatedState(settings.zones)

    Box(Modifier.fillMaxSize().background(Color.Black).testTag("player")
        .semantics { stateDescription = "paused=${state.paused}" }) {
        AndroidView(
            factory = { ctx ->
                MpvSurface(ctx).apply {
                    hwdec = if (app.settings.value.hwdec) "mediacodec,mediacodec-copy,no" else "no"
                    val cfg = File(ctx.filesDir, "mpv").apply { mkdirs() }
                    onEvicted = { controller.release() }
                    start(cfg.path, ctx.cacheDir.path)
                    controller.attach()
                    controller.prepare(video, folder, startAt, startPaused)?.let { playFile(it) }
                }
            },
            modifier = Modifier.fillMaxSize(),
            onRelease = { view ->
                controller.release()
                view.stop()
            },
        )

        // Gesture layer (FR-05, FR-06, FR-07): one tap or one horizontal swipe per gesture.
        Box(
            Modifier.fillMaxSize().testTag("gesture-layer").pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var total = Offset.Zero
                    var up = down
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        total += ch.positionChange()
                        up = ch
                        if (!ch.pressed) break
                    }
                    val s = currentState
                    val dxDp = with(density) { total.x.toDp().value }
                    val dyDp = with(density) { total.y.toDp().value }
                    if (abs(total.x) < viewConfig.touchSlop && abs(total.y) < viewConfig.touchSlop) {
                        if (s.popup != null) { controller.dismissPopup(); return@awaitEachGesture }
                        if (sheet != Sheet.None) { sheet = Sheet.None; return@awaitEachGesture }
                        // The scanned line wins; the second line is scannable when it has a dictionary (FR-10).
                        val idx = cueHit.charAt(down.position)
                        val topIdx = if (idx == null && controller.secondaryProfile() != null) topHit.charAt(down.position) else null
                        val hit = if (idx != null) cueHit else topHit
                        val at = idx ?: topIdx
                        val lookupText = at?.let { LookupText.from(hit.text, it) }
                        when (val i = GestureInterpreter.tap(down.position.x, size.width.toFloat(), currentZones, lookupText)) {
                            is PlayerIntent.Scan -> controller.scan(i.text, hit.text, at!!, secondary = idx == null, anchor = hit.boxInRoot(at))
                            PlayerIntent.ToggleControls -> { controlsVisible = !controlsVisible; lastInteraction = System.currentTimeMillis() }
                            PlayerIntent.None -> Unit
                            else -> controller.onIntent(i)
                        }
                    } else if (s.popup == null) {
                        val intent = GestureInterpreter.swipe(dxDp, dyDp)
                        if (intent != PlayerIntent.None) controller.onIntent(intent)
                    }
                }
            },
        )

        // Cue overlay (FR-04, FR-10).
        val panelStyle = settings.lookupStyle == LookupStyle.Panel
        CueOverlay(state, settings.subSize, settings.subFont, settings.subBottom, settings.subBackdrop, controlsVisible, cueHit, topHit, settings.secondaryOnTop, panelStyle)

        FlashFeedback(state.flash)

        if (state.indexing) {
            Row(Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)
                .clip(RoundedCornerShape(999.dp)).background(Mugi.Scrim).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(12.dp), color = Mugi.Accent, strokeWidth = 1.5.dp)
                Spacer(Modifier.width(8.dp))
                Text("Indexing subtitles", style = Type.small, color = Mugi.Muted)
            }
        }

        AnimatedVisibility(controlsVisible && (state.popup == null || !panelStyle), enter = fadeIn(tween(180)), exit = fadeOut(tween(220))) {
            Controls(
                state, back = back,
                onPlayPause = { controller.togglePause(); lastInteraction = System.currentTimeMillis() },
                onPrev = { controller.onIntent(PlayerIntent.CueBack); lastInteraction = System.currentTimeMillis() },
                onNext = { controller.onIntent(PlayerIntent.NextCue); lastInteraction = System.currentTimeMillis() },
                onSeek = { controller.seekTo(it); lastInteraction = System.currentTimeMillis() },
                onTracks = { sheet = Sheet.Tracks },
                onTiming = { sheet = Sheet.Timing },
                onSpeed = {
                    val speeds = listOf(0.75, 0.9, 1.0, 1.25, 1.5)
                    val next = speeds.firstOrNull { it > state.speed + 0.01 } ?: speeds.first()
                    controller.setSpeed(next); lastInteraction = System.currentTimeMillis()
                },
                onProfile = {
                    val next = if (state.profile == Profile.Japanese) Profile.Chinese else Profile.Japanese
                    controller.chooseProfile(next)
                },
                onRotate = {
                    activity?.requestedOrientation = if (activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT)
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                },
            )
        }

        state.resumeOffer?.let { at ->
            ResumePill(at, onResume = controller::acceptResume, onDismiss = controller::dismissResume,
                modifier = Modifier.align(Alignment.TopCenter))
            LaunchedEffect(at) { delay(8000); controller.dismissResume() }
        }

        SidePanel(sheet == Sheet.Tracks, onClose = { sheet = Sheet.None }) {
            TracksPanel(state, controller, onAddFile = { pickSub.launch(arrayOf("*/*")) })
        }
        SidePanel(sheet == Sheet.Timing, onClose = { sheet = Sheet.None }) { TimingPanel(state, controller) }

        if (panelStyle || state.popup?.anchor == null) LookupPanel(state.popup, settings.subFont, onClose = controller::dismissPopup)
        else WordPopup(state.popup)

        state.error?.let { e ->
            Box(Modifier.fillMaxSize().background(Mugi.Scrim), contentAlignment = Alignment.Center) {
                EmptyState("Can't play this file", e, Modifier.widthIn(max = 420.dp).padding(24.dp)) { SecondaryButton("Go back", onClick = back) }
            }
        }
    }
}

private fun subFamily(font: SubFont, custom: File?): FontFamily =
    if (custom != null && custom.exists()) FontFamily(androidx.compose.ui.text.font.Font(custom))
    else if (font == SubFont.Serif) FontFamily.Serif else FontFamily.SansSerif

@Composable
private fun CueOverlay(s: PlayerUiState, size: Float, font: SubFont, bottom: Float, backdrop: Boolean, controlsVisible: Boolean, hit: CueHit, topHit: CueHit, secondaryOnTop: Boolean, panelStyle: Boolean) {
    val context = LocalContext.current
    val family = remember(font) { subFamily(font, File(context.filesDir, "fonts/subtitle.ttf").takeIf { it.exists() }) }
    val text = s.cue
    hit.text = text
    topHit.text = s.secondaryCue
    fun matchedIn(line: String, secondary: Boolean) = s.popup?.takeIf { it.cueText == line && it.secondary == secondary }?.let { p ->
        val len = p.entries?.firstOrNull()?.matched?.length ?: 1
        p.tapIndex until (p.tapIndex + len).coerceAtMost(line.length)
    }
    val matched = matchedIn(text, false)
    val secondaryFamily = if (LanguageResolver.profileFor(s.tracks.firstOrNull { it.id == s.secondarySid && it.type == "sub" }?.lang) != null) family else FontFamily.SansSerif
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The line never moves while a word is looked up (popup style keeps the controls as they were).
        val lift = if (controlsVisible && (s.popup == null || !panelStyle)) 116.dp else 0.dp
        // In landscape the lookup panel takes the right 46 %: keep the line readable to its left.
        // Only the side panel pushes the line aside; the popup style never moves the subtitles.
        val panelInset = if (panelStyle && s.popup != null && maxWidth > maxHeight) minOf(maxWidth * 0.46f, 520.dp) else 0.dp
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(end = panelInset).padding(bottom = maxHeight * bottom + lift).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (s.secondaryCue.isNotBlank() && !secondaryOnTop) {
                OutlinedText(s.secondaryCue, (size * 0.62f).sp, secondaryFamily,
                    Modifier.padding(bottom = 6.dp).alpha(0.9f).testTag("secondary-cue").semantics { contentDescription = "secondary:${s.secondaryCue}" }, backdrop, matchedIn(s.secondaryCue, true), topHit)
            }
            if (text.isNotBlank()) {
                OutlinedText(text, size.sp, family, Modifier.testTag("cue").semantics { contentDescription = "cue:$text" }, backdrop, matched, hit)
            } else {
                hit.layout = null
            }
        }
        // Second line at the top (FR-10), below the top bar while the controls show.
        if (secondaryOnTop) {
            if (s.secondaryCue.isNotBlank()) {
                val topLift = if (controlsVisible && (s.popup == null || !panelStyle)) 72.dp else 0.dp
                val panelInset = if (panelStyle && s.popup != null && maxWidth > maxHeight) minOf(maxWidth * 0.46f, 520.dp) else 0.dp
                Box(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(end = panelInset)
                    .windowInsetsPadding(WindowInsets.safeDrawing).padding(top = maxHeight * 0.04f + topLift).padding(horizontal = 24.dp),
                    contentAlignment = Alignment.TopCenter) {
                    OutlinedText(s.secondaryCue, (size * 0.72f).sp, secondaryFamily,
                        Modifier.alpha(0.92f).testTag("secondary-cue").semantics { contentDescription = "secondary:${s.secondaryCue}" }, backdrop, matchedIn(s.secondaryCue, true), topHit)
                }
            } else topHit.layout = null
        }
    }
}

/** Subtitle text with an outline, like mpv's default border style. Characters stay hit-testable. */
@Composable
private fun OutlinedText(text: String, fontSize: androidx.compose.ui.unit.TextUnit, family: FontFamily, modifier: Modifier, backdrop: Boolean, highlight: IntRange?, hit: CueHit?) {
    val base = TextStyle(fontFamily = family, fontSize = fontSize, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
        lineHeight = fontSize * 1.3f, color = Color.White)
    val annotated = buildAnnotatedString {
        append(text)
        if (highlight != null && !highlight.isEmpty() && highlight.last < text.length) {
            addStyle(SpanStyle(color = Mugi.Accent, background = Color(0x33E8C46A)), highlight.first, highlight.last + 1)
        }
    }
    val bg = if (backdrop) Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x99000000)).padding(horizontal = 12.dp, vertical = 4.dp) else Modifier
    Box(modifier.then(bg)) {
        Text(text, style = base.copy(color = Color.Black, drawStyle = Stroke(width = with(LocalDensity.current) { 3.5.dp.toPx() }),
            shadow = Shadow(Color(0x99000000), Offset(0f, 2f), 6f)))
        Text(annotated, style = base, onTextLayout = { hit?.layout = it },
            modifier = Modifier.onGloballyPositioned { hit?.coords = it })
    }
}

@Composable
private fun FlashFeedback(flash: Flash?) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(flash?.serial) {
        if (flash == null) return@LaunchedEffect
        alpha.snapTo(1f); delay(if (flash.kind == Flash.Kind.BadSubtitle) 2500 else 450); alpha.animateTo(0f, tween(350))
    }
    if (flash == null || alpha.value == 0f) return
    val (label, align) = when (flash.kind) {
        Flash.Kind.Back -> "Previous line" to Alignment.CenterStart
        Flash.Kind.Restart -> "Line again" to Alignment.CenterStart
        Flash.Kind.Next -> "Next line" to Alignment.CenterEnd
        Flash.Kind.Offset -> return
        Flash.Kind.NoCue -> "No more lines" to Alignment.Center
        Flash.Kind.BadSubtitle -> "Could not read that subtitle file" to Alignment.Center
    }
    Box(Modifier.fillMaxSize().padding(horizontal = 40.dp).alpha(alpha.value), contentAlignment = align) {
        Row(Modifier.clip(RoundedCornerShape(999.dp)).background(Mugi.Scrim).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (align == Alignment.CenterStart) Icon(Icons.Rounded.SkipPrevious, null, tint = Mugi.Fg, modifier = Modifier.size(18.dp))
            Text(label, style = Type.small, color = Mugi.Fg, modifier = Modifier.padding(horizontal = 6.dp).testTag("flash"))
            if (align == Alignment.CenterEnd) Icon(Icons.Rounded.SkipNext, null, tint = Mugi.Fg, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun Controls(
    s: PlayerUiState, back: () -> Unit, onPlayPause: () -> Unit, onPrev: () -> Unit, onNext: () -> Unit, onSeek: (Double) -> Unit,
    onTracks: () -> Unit, onTiming: () -> Unit, onSpeed: () -> Unit, onProfile: () -> Unit, onRotate: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(140.dp).background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent))))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(200.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000)))))
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = back)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, style = Type.heading, color = Mugi.Fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val subLabel = s.tracks.firstOrNull { it.id == s.sid && it.type == "sub" }?.label ?: "No subtitles"
                Text(subLabel + if (s.cueCount > 0) "  ·  ${s.cueCount} lines" else "", style = Type.small, color = Mugi.Muted, maxLines = 1)
            }
            Chip(s.profile.label, color = Mugi.Accent, background = Mugi.AccentSoft, border = Color(0x33E8C46A), onClick = onProfile, modifier = Modifier.testTag("profile-chip"))
            Spacer(Modifier.width(4.dp))
            IconAction(Icons.Outlined.Timer, "Subtitle timing", onClick = onTiming)
            IconAction(Icons.Outlined.Subtitles, "Tracks", onClick = onTracks, modifier = Modifier.testTag("tracks-button"))
            IconAction(Icons.Outlined.ScreenRotation, "Rotate", onClick = onRotate)
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 8.dp)) {
            var dragging by remember { mutableStateOf<Float?>(null) }
            val dur = s.duration.coerceAtLeast(0.001)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(TimeFormat.clock(dragging?.toDouble() ?: s.position), style = Type.mono, color = Mugi.Fg, modifier = Modifier.width(64.dp))
                ThinSlider(
                    fraction = ((dragging?.toDouble() ?: s.position) / dur).toFloat(),
                    onDrag = { f -> dragging = (f * dur).toFloat() },
                    onRelease = { dragging?.let { onSeek(it.toDouble()) }; dragging = null },
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp).testTag("seek"),
                )
                Text(TimeFormat.clock(s.duration), style = Type.mono, color = Mugi.Muted, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Box(Modifier.width(64.dp), contentAlignment = Alignment.CenterStart) {
                    Chip("${"%.2f".format(s.speed).trimEnd('0').trimEnd('.')}×", color = Mugi.Fg, onClick = onSpeed)
                }
                Spacer(Modifier.weight(1f))
                IconAction(Icons.Rounded.SkipPrevious, "Previous line", size = 52.dp, onClick = onPrev, modifier = Modifier.testTag("prev-line"))
                Spacer(Modifier.width(18.dp))
                Box(Modifier.size(60.dp).clip(CircleShape).background(Mugi.Fg).pressable(onPlayPause).testTag("play-pause"), contentAlignment = Alignment.Center) {
                    Icon(if (s.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, if (s.paused) "Play" else "Pause", tint = Mugi.Bg, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.width(18.dp))
                IconAction(Icons.Rounded.SkipNext, "Next line", size = 52.dp, onClick = onNext, modifier = Modifier.testTag("next-line"))
                Spacer(Modifier.weight(1f))
                Text(if (s.offset.ms != 0L) s.offset.label() else "", style = Type.mono, color = Mugi.Accent, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
            }
        }
    }
}

@Composable
private fun ResumePill(at: Double, onResume: () -> Unit, onDismiss: () -> Unit, modifier: Modifier) {
    Row(modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 64.dp).clip(RoundedCornerShape(999.dp))
        .background(Mugi.Surface).border(1.dp, Mugi.Input, RoundedCornerShape(999.dp)).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
        .testTag("resume"), verticalAlignment = Alignment.CenterVertically) {
        Text("Resume from ", style = Type.small, color = Mugi.Muted)
        Text(TimeFormat.clock(at), style = Type.mono, color = Mugi.Fg)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.clip(RoundedCornerShape(999.dp)).background(Mugi.Fg).pressable(onResume).padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text("Resume", style = Type.small.copy(fontWeight = FontWeight.SemiBold), color = Mugi.Bg)
        }
        IconAction(Icons.Outlined.Close, "Dismiss", size = 32.dp, tint = Mugi.Muted, onClick = onDismiss)
    }
}

@Composable
private fun SidePanel(visible: Boolean, onClose: () -> Unit, content: @Composable () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(160)), exit = fadeOut(tween(160))) {
        Box(Modifier.fillMaxSize().background(Color(0x66000000)).pointerInput(Unit) { awaitEachGesture { awaitFirstDown(); onClose() } })
    }
    AnimatedVisibility(visible, enter = slideInHorizontally(tween(220)) { it } + fadeIn(), exit = slideOutHorizontally(tween(200)) { it } + fadeOut()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            Column(Modifier.fillMaxHeight().widthIn(max = 380.dp).fillMaxWidth(0.92f).background(Mugi.Surface)
                .border(1.dp, Mugi.Border).windowInsetsPadding(WindowInsets.safeDrawing).pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false) } }) {
                content()
            }
        }
    }
}

@Composable
private fun TracksPanel(s: PlayerUiState, c: PlayerController, onAddFile: () -> Unit) {
    val subs = s.tracks.filter { it.type == "sub" }
    val audio = s.tracks.filter { it.type == "audio" }
    LazyColumn(Modifier.fillMaxSize().testTag("tracks-panel"), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        item { Text("Tracks", style = Type.title, color = Mugi.Fg, modifier = Modifier.padding(vertical = 8.dp)) }
        item { SectionLabel("Subtitles · scanned") }
        item { TrackRow("Off", "", s.sid <= 0) { c.selectSub(-1) } }
        items(subs, key = { "p${it.id}" }) { t -> TrackRow(t.label, t.detail, t.id == s.sid, enabled = !t.isImage, tag = "track-p-${t.label}") { c.selectSub(t.id) } }
        item { SecondaryButton("Load subtitle file", Icons.Outlined.NoteAdd, Modifier.fillMaxWidth().padding(top = 8.dp), onClick = onAddFile) }
        item { SectionLabel("Second line · not scanned") }
        item { TrackRow("Off", "", s.secondarySid <= 0, tag = "track-s-off") { c.selectSecondary(-1) } }
        items(subs.filter { !it.isImage }, key = { "s${it.id}" }) { t -> TrackRow(t.label, t.detail, t.id == s.secondarySid, tag = "track-s-${t.label}") { c.selectSecondary(t.id) } }
        if (audio.size > 1) {
            item { SectionLabel("Audio") }
            items(audio, key = { "a${it.id}" }) { t -> TrackRow(t.label, t.codec?.uppercase() ?: "", t.id == s.aid, icon = true) { c.selectAudio(t.id) } }
        }
        item { SectionLabel("Dictionary") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Profile.entries.forEach { p ->
                    val on = s.profile == p
                    Chip(p.label, color = if (on) Mugi.Bg else Mugi.Fg, background = if (on) Mugi.Accent else Mugi.Surface2,
                        border = if (on) Mugi.Accent else Mugi.Input, onClick = { c.chooseProfile(p) })
                }
            }
        }
        if (s.hwdec.isNotBlank()) item { Text("Decoder: ${s.hwdec}", style = Type.mono, color = Mugi.Faint, modifier = Modifier.padding(top = 20.dp)) }
    }
}

@Composable
private fun TrackRow(title: String, detail: String, selected: Boolean, enabled: Boolean = true, icon: Boolean = false, tag: String = "", onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().testTag(tag).clip(RoundedCornerShape(10.dp)).background(if (selected) Mugi.Surface2 else Color.Transparent)
        .pressable(onClick, enabled = enabled).padding(horizontal = 12.dp, vertical = 10.dp).alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(16.dp).clip(CircleShape).border(1.5.dp, if (selected) Mugi.Accent else Mugi.Input, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(8.dp).clip(CircleShape).background(Mugi.Accent))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyMedium, color = Mugi.Fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotBlank()) Text(detail, style = Type.small, color = Mugi.Muted, maxLines = 1)
        }
        if (icon) Icon(Icons.Outlined.Audiotrack, null, tint = Mugi.Faint, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun TimingPanel(s: PlayerUiState, c: PlayerController) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp).testTag("timing-panel")) {
        Text("Subtitle timing", style = Type.title, color = Mugi.Fg, modifier = Modifier.padding(vertical = 8.dp))
        Text("Wait for a line to start, then align it. Fine-tune in 100 ms steps.", style = Type.small, color = Mugi.Muted)
        Spacer(Modifier.height(24.dp))
        Box(Modifier.fillMaxWidth().clip(CardShape).background(Mugi.Bg).border(1.dp, Mugi.Border, CardShape).padding(vertical = 22.dp), contentAlignment = Alignment.Center) {
            Text(s.offset.label(), style = Type.mono.copy(fontSize = 30.sp), color = if (s.offset.ms == 0L) Mugi.Fg else Mugi.Accent, modifier = Modifier.testTag("offset-label"))
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("Previous line starts now", modifier = Modifier.weight(1f)) { c.alignOffset(toNext = false) }
            SecondaryButton("Next line starts now", modifier = Modifier.weight(1f).testTag("align-next")) { c.alignOffset(toNext = true) }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("−100 ms", modifier = Modifier.weight(1f).testTag("nudge-minus")) { c.nudgeOffset(-100) }
            SecondaryButton("+100 ms", modifier = Modifier.weight(1f).testTag("nudge-plus")) { c.nudgeOffset(100) }
        }
        Spacer(Modifier.height(8.dp))
        SecondaryButton("Reset", modifier = Modifier.fillMaxWidth()) { c.setOffset(SubOffset.Zero) }
    }
}

@Composable
private fun LookupPanel(popup: Popup?, font: SubFont, onClose: () -> Unit) {
    val context = LocalContext.current
    val app = context.container
    val opts: PopupOptions = app.settings.collectAsState().value.popupOptions
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        AnimatedVisibility(
            popup != null,
            enter = if (landscape) slideInHorizontally(tween(220)) { it } + fadeIn() else slideInVertically(tween(220)) { it } + fadeIn(),
            exit = if (landscape) slideOutHorizontally(tween(180)) { it } + fadeOut() else slideOutVertically(tween(180)) { it } + fadeOut(),
        ) {
            val p = popup ?: return@AnimatedVisibility
            Box(Modifier.fillMaxSize(), contentAlignment = if (landscape) Alignment.CenterEnd else Alignment.BottomCenter) {
                val shape = if (landscape) RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp) else RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                Column(
                    (if (landscape) Modifier.fillMaxHeight().fillMaxWidth(0.46f).widthIn(max = 520.dp) else Modifier.fillMaxWidth().fillMaxHeight(0.55f))
                        .clip(shape).background(if (opts.oled) Color.Black else Mugi.Surface).border(1.dp, Mugi.Border, shape)
                        .windowInsetsPadding(WindowInsets.navigationBars).testTag("lookup-panel")
                        .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false) } },
                ) {
                    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.query, style = Type.small, color = Mugi.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Chip(p.profile.label, color = Mugi.Accent, background = Mugi.AccentSoft, border = Color(0x33E8C46A))
                        IconAction(Icons.Outlined.Close, "Close", size = 40.dp, tint = Mugi.Muted, onClick = onClose)
                    }
                    Divider()
                    val entries = p.entries
                    when {
                        entries == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Mugi.Accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp)) }
                        entries.isEmpty() -> {
                            val none = Profile.entries.none { app.dictionaries.list(it).isNotEmpty() }
                            Box(Modifier.fillMaxSize().padding(20.dp).testTag("lookup-empty"), contentAlignment = Alignment.Center) {
                                EmptyState(if (none) "No dictionaries yet" else "No results",
                                    if (none) "Import Yomitan dictionaries from Home → Dictionaries." else "Nothing in your ${p.profile.label} dictionaries starts with “${p.query.take(6)}”.")
                            }
                        }
                        else -> {
                            var css by remember(p.profile) { mutableStateOf<String?>(null) }
                            LaunchedEffect(p.profile) { css = withContext(Dispatchers.Default) { runCatching { app.dictionaries.styles(p.profile) }.getOrDefault("") } }
                            val html = remember(entries, css, opts) { PopupHtml.document(entries, css ?: "", p.profile, options = opts) }
                            Box(Modifier.semantics { contentDescription = "headword:" + entries.first().expression }.testTag("lookup-result")) {
                                GlossaryWebView(html, Modifier.fillMaxSize(), background = opts.background)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlossaryWebView(html: String, modifier: Modifier, wrapHeight: Boolean = false, background: String = "#141414") {
    AndroidView(
        factory = { ctx ->
            android.webkit.WebView(ctx).apply {
                if (wrapHeight) layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
                setBackgroundColor(android.graphics.Color.parseColor(background))
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = true
                isVerticalScrollBarEnabled = false
            }
        },
        update = { it.setBackgroundColor(android.graphics.Color.parseColor(background)); it.loadDataWithBaseURL(null, html, "text/html", "utf-8", null) },
        modifier = modifier,
    )
}


/**
 * Default lookup style (FR-05): a compact card right above or below the tapped word, like Yomitan's popup.
 * It sizes to its content up to a cap. The subtitles stay where they are; a tap anywhere else closes it.
 */
@Composable
private fun WordPopup(popup: Popup?) {
    val p = popup ?: return
    val anchor = p.anchor ?: return
    val app = LocalContext.current.container
    val opts: PopupOptions = app.settings.collectAsState().value.popupOptions
    val density = LocalDensity.current
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val w = constraints.maxWidth.toFloat()
                    val h = constraints.maxHeight.toFloat()
                    val margin = 12.dp.toPx()
                    val gap = 8.dp.toPx()
                    val cardW = minOf(340.dp.toPx(), w - 2 * margin)
                    val above = anchor.top - gap - margin
                    val below = h - anchor.bottom - gap - margin
                    val room = maxOf(above, below)
                    val maxH = minOf(260.dp.toPx(), room).coerceAtLeast(80.dp.toPx())
                    val placeable = measurable.measure(androidx.compose.ui.unit.Constraints(
                        minWidth = cardW.toInt(), maxWidth = cardW.toInt(), minHeight = 0, maxHeight = maxH.toInt()))
                    val placeAbove = above >= placeable.height || above >= below
                    val x = (anchor.center.x - cardW / 2).coerceIn(margin, w - cardW - margin)
                    val y = if (placeAbove) anchor.top - gap - placeable.height else anchor.bottom + gap
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(x.toInt(), y.toInt()) }
                }
                .androidxShadow(shape)
                .clip(shape).background(if (opts.oled) Color.Black else Mugi.Surface).border(1.dp, Mugi.Input, shape)
                .testTag("word-popup")
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false) } },
        ) {
            val entries = p.entries
            when {
                entries == null -> Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Mugi.Accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                }
                entries.isEmpty() -> Box(Modifier.fillMaxWidth().padding(16.dp).testTag("lookup-empty"), contentAlignment = Alignment.Center) {
                    val none = Profile.entries.none { app.dictionaries.list(it).isNotEmpty() }
                    Text(if (none) "No dictionaries yet. Import them from Home → Dictionaries." else "No results for “${p.query.take(6)}”",
                        style = Type.small, color = Mugi.Muted, textAlign = TextAlign.Center)
                }
                else -> {
                    var css by remember(p.profile) { mutableStateOf<String?>(null) }
                    LaunchedEffect(p.profile) { css = withContext(Dispatchers.Default) { runCatching { app.dictionaries.styles(p.profile) }.getOrDefault("") } }
                    val html = remember(entries, css, opts) { PopupHtml.document(entries, css ?: "", p.profile, fontSizePx = 14, tight = true, options = opts) }
                    Box(Modifier.fillMaxWidth().semantics { contentDescription = "headword:" + entries.first().expression }.testTag("lookup-result")) {
                        GlossaryWebView(html, Modifier.fillMaxWidth().heightIn(min = 56.dp), wrapHeight = true, background = opts.background)
                    }
                }
            }
        }
    }
}

private fun Modifier.androidxShadow(shape: androidx.compose.ui.graphics.Shape) =
    this.then(Modifier.shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black))
