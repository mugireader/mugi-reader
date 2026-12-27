package app.mugi.reader.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput

val CardShape = RoundedCornerShape(14.dp)
val ChipShape = RoundedCornerShape(999.dp)

/** Pressed feedback that every tappable surface shares: a slight scale-down. */
@Composable
fun Modifier.pressable(onClick: () -> Unit, role: Role = Role.Button, enabled: Boolean = true): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    return this.scale(s).clickable(source, indication = androidx.compose.material3.ripple(color = Mugi.Fg), enabled = enabled, role = role, onClick = onClick)
}

@Composable
fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(16.dp), content: @Composable () -> Unit) {
    val base = modifier.clip(CardShape).background(Mugi.Surface).border(1.dp, Mugi.Border, CardShape)
    Box((if (onClick != null) base.pressable(onClick) else base).padding(padding)) { content() }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 28.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = Type.label, color = Mugi.Faint, modifier = Modifier.weight(1f))
        trailing?.invoke(this)
    }
}

@Composable
fun PrimaryButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(Mugi.Fg).pressable(onClick).padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = Mugi.Bg, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = Type.bodyMedium, color = Mugi.Bg)
    }
}

@Composable
fun SecondaryButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(Mugi.Surface2).border(1.dp, Mugi.Input, RoundedCornerShape(12.dp))
            .pressable(onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = Mugi.Fg, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = Type.bodyMedium, color = Mugi.Fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun IconAction(icon: ImageVector, description: String, modifier: Modifier = Modifier, size: Dp = 44.dp, tint: Color = Mugi.Fg, background: Color = Color.Transparent, onClick: () -> Unit) {
    Box(modifier.size(size).clip(CircleShape).background(background).pressable(onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun Chip(text: String, color: Color = Mugi.Muted, background: Color = Mugi.Surface2, border: Color = Mugi.Border, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val m = modifier.clip(ChipShape).background(background).border(1.dp, border, ChipShape)
    Box((if (onClick != null) m.pressable(onClick) else m).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, style = Type.small, color = color, maxLines = 1)
    }
}

@Composable
fun SettingRow(title: String, subtitle: String? = null, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    val m = if (onClick != null) modifier.pressable(onClick) else modifier
    Row(m.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyMedium, color = Mugi.Fg)
            if (subtitle != null) Text(subtitle, style = Type.small, color = Mugi.Muted, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

@Composable
fun MugiSwitch(checked: Boolean, onChange: (Boolean) -> Unit) = Switch(
    modifier = Modifier.scale(0.82f),
    checked = checked, onCheckedChange = onChange,
    colors = SwitchDefaults.colors(
        checkedThumbColor = Mugi.Bg, checkedTrackColor = Mugi.Accent, checkedBorderColor = Mugi.Accent,
        uncheckedThumbColor = Mugi.Muted, uncheckedTrackColor = Mugi.Surface2, uncheckedBorderColor = Mugi.Input,
    ),
)

@Composable
fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Mugi.Border))

/** Thin progress line used for resume positions. */
@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier, color: Color = Mugi.Accent) {
    Canvas(modifier.fillMaxWidth().height(3.dp)) {
        val y = size.height / 2
        drawLine(Mugi.Input, Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
        if (fraction > 0f) drawLine(color, Offset(0f, y), Offset(size.width * fraction.coerceIn(0f, 1f), y), size.height, StrokeCap.Round)
    }
}

/** The app mark: a grain of wheat (mugi, 麦) drawn as two leaning strokes and a stem. */
@Composable
fun MugiMark(modifier: Modifier = Modifier, color: Color = Mugi.Accent) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val st = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.5f, h * 0.95f), Offset(w * 0.5f, h * 0.12f), st.width, StrokeCap.Round)
        for (i in 0..2) {
            val y = h * (0.28f + i * 0.2f)
            drawLine(color, Offset(w * 0.5f, y + h * 0.1f), Offset(w * 0.2f, y - h * 0.04f), st.width, StrokeCap.Round)
            drawLine(color, Offset(w * 0.5f, y + h * 0.1f), Offset(w * 0.8f, y - h * 0.04f), st.width, StrokeCap.Round)
        }
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().clip(CardShape).border(BorderStroke(1.dp, Mugi.Border), CardShape).background(Mugi.Surface).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        MugiMark(Modifier.size(28.dp), color = Mugi.Faint)
        Spacer(Modifier.height(14.dp))
        Text(title, style = Type.heading, color = Mugi.Fg)
        Spacer(Modifier.height(6.dp))
        Text(body, style = Type.small, color = Mugi.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(18.dp)); action() }
    }
}

/** A thin seek bar in the GTM Lab style: 4 dp track, accent fill, a small thumb that grows while dragging. */
@Composable
fun ThinSlider(fraction: Float, onDrag: (Float) -> Unit, onRelease: () -> Unit, modifier: Modifier) {
    var active by remember { mutableStateOf(false) }
    val thumb by androidx.compose.animation.core.animateDpAsState(if (active) 16.dp else 12.dp, label = "thumb")
    androidx.compose.foundation.Canvas(
        modifier.height(32.dp).pointerInput(Unit) {
            awaitEachGesture {
                // Taps and horizontal drags set the value; a vertical drag is left to the scrolling parent.
                val down = awaitFirstDown(requireUnconsumed = false)
                val slop = viewConfiguration.touchSlop
                var dragging = false
                var total = Offset.Zero
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) {
                        if (!dragging && total.getDistance() < slop) { onDrag((ch.position.x / size.width).coerceIn(0f, 1f)); onRelease() }
                        break
                    }
                    total += ch.position - ch.previousPosition
                    if (!dragging) {
                        if (kotlin.math.abs(total.y) > slop && kotlin.math.abs(total.y) > kotlin.math.abs(total.x)) return@awaitEachGesture
                        if (kotlin.math.abs(total.x) > slop) { dragging = true; active = true }
                    }
                    if (dragging) {
                        onDrag((ch.position.x / size.width).coerceIn(0f, 1f))
                        ch.consume()
                    }
                }
                if (dragging) { active = false; onRelease() }
            }
        },
    ) {
        val y = size.height / 2
        val h = 4.dp.toPx()
        val f = fraction.coerceIn(0f, 1f)
        drawLine(Color(0x40FFFFFF), Offset(0f, y), Offset(size.width, y), h, androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(Mugi.Accent, Offset(0f, y), Offset(size.width * f, y), h, androidx.compose.ui.graphics.StrokeCap.Round)
        drawCircle(Mugi.Fg, thumb.toPx() / 2, Offset(size.width * f, y))
    }
}
