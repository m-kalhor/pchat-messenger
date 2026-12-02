package com.pchat.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 1.30: the raised round cards of the chat list, springy presses, and the short entrance motions.
 * Everything here moves only size, position and transparency on the GPU layer (no recomposition per frame),
 * and snaps when the phone's animations are off.
 */
object Polish {
    val cardShape = RoundedCornerShape(18.dp)

    /** the soft ground the cards sit on (chat list, settings) */
    @Composable
    fun ground(): Color = when {
        !Look.dark() -> Color(0xFFEEF2F7)
        Look.black() -> Color.Black
        else -> Color(0xFF0E1621)
    }

    /** a card's colour from top to bottom: a touch lighter at the top, so it looks lit from above */
    @Composable
    fun cardBrush(tinted: Boolean = false): Brush {
        val p = MaterialTheme.colorScheme.primary
        val (top, bottom) = when {
            !Look.dark() -> Color.White to Color(0xFFF8FAFD)
            Look.black() -> Color(0xFF161616) to Color(0xFF101010)
            else -> Color(0xFF1F2C39) to Color(0xFF1A2632)
        }
        if (!tinted) return Brush.verticalGradient(listOf(top, bottom))
        val a = if (Look.dark()) 0.10f else 0.05f
        return Brush.verticalGradient(listOf(p.copy(alpha = a).compositeOver(top), p.copy(alpha = a + 0.03f).compositeOver(bottom)))
    }

    /** the 1-px lit edge along a card's top */
    @Composable
    fun edge(): Color = if (Look.dark()) Color.White.copy(alpha = if (Look.black()) 0.07f else 0.06f) else Color.White

    @Composable
    fun shadowColor(): Color = if (Look.dark()) Color.Black else Color(0xFF1E3C64)

    /** the first open of the chat list in this app run plays the entrance; later returns don't */
    var introPlayed = false

    /** my messages that already flew in (keyed by chat + time, so a message that gets its server id doesn't fly twice) */
    val flown = HashSet<String>()
}

/** 1.30: a message I just sent glides up from the typing box into its place. */
fun Modifier.flyIn(m: Msg): Modifier = composed {
    val ctx = LocalContext.current
    val go = remember {
        m.mine && m.type != "call" && kotlin.math.abs(System.currentTimeMillis() - m.ts) < 1500 && !Ui.reduceMotion(ctx) &&
            synchronized(Polish.flown) { Polish.flown.add(m.convo + "|" + m.ts) }
    }
    if (!go) return@composed this
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(300, easing = FastOutSlowInEasing)) }
    val dy = with(LocalDensity.current) { 64.dp.toPx() }
    graphicsLayer {
        val v = a.value
        translationY = (1f - v) * dy
        alpha = 0.35f + 0.65f * v
        val sc = 0.88f + 0.12f * v
        scaleX = sc; scaleY = sc
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f)
    }
}

/**
 * A raised card: rounded, a soft two-step shadow, lit top edge. While pressed it sinks to 97% and its
 * shadow lies down; on release it springs back. [pressed] comes from the clickable's interaction source.
 */
fun Modifier.raisedCard(src: InteractionSource, tinted: Boolean = false, radius: Dp = 18.dp): Modifier = composed {
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "cardScale")
    val elev by animateDpAsState(if (pressed) 0.5.dp else 3.dp, tween(140), label = "cardElev")
    val shape = RoundedCornerShape(radius)
    val brush = Polish.cardBrush(tinted)
    val edge = Polish.edge()
    val sc = Polish.shadowColor()
    val dark = Look.dark()
    val px = with(LocalDensity.current) { 1.dp.toPx() }
    val r = with(LocalDensity.current) { radius.toPx() }
    val ctx = LocalContext.current
    val noMotion = remember { Ui.reduceMotion(ctx) }
    this.graphicsLayer {
        val s = if (noMotion) 1f else scale
        scaleX = s; scaleY = s
        shadowElevation = elev.toPx()
        this.shape = shape
        clip = true
        ambientShadowColor = sc.copy(alpha = if (dark) 0.6f else 0.18f)
        spotShadowColor = sc.copy(alpha = if (dark) 0.7f else 0.30f)
    }.drawBehind {
        drawRoundRect(brush, cornerRadius = CornerRadius(r))
        drawRect(edge, topLeft = Offset(r * 0.6f, 0f), size = androidx.compose.ui.geometry.Size(size.width - r * 1.2f, px))
        if (!dark) drawRoundRect(Color(0xFF1E3C64).copy(alpha = 0.05f), cornerRadius = CornerRadius(r), style = androidx.compose.ui.graphics.drawscope.Stroke(px))
    }
}

/** A springy press for any button: sinks to [to] while held, bounces back on release. */
fun Modifier.springPress(src: InteractionSource, to: Float = 0.9f): Modifier = composed {
    val pressed by src.collectIsPressedAsState()
    val ctx = LocalContext.current
    val noMotion = remember { Ui.reduceMotion(ctx) }
    val s by animateFloatAsState(if (pressed && !noMotion) to else 1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow), label = "press")
    graphicsLayer { scaleX = s; scaleY = s }
}

/**
 * The chat list's entrance on the first open of the app: the cards rise into place one after another
 * (index 0..9, 35 ms apart). Later rows, scrolling, and returning from a chat show the list at once.
 */
fun Modifier.riseIn(index: Int, play: Boolean): Modifier = composed {
    val ctx = LocalContext.current
    val go = remember { play && index < 10 && !Ui.reduceMotion(ctx) }
    if (!go) return@composed this
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(index * 35L); a.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
    val dy = with(LocalDensity.current) { 22.dp.toPx() }
    graphicsLayer { alpha = a.value; translationY = (1f - a.value) * dy }
}

/** A short pulse (1 → 1.25 → 1) each time [count] goes up: the unread badge when a new message lands. */
fun Modifier.pulseOnIncrease(count: Int): Modifier = composed {
    val last = remember { mutableIntStateOf(count) }
    val s = remember { Animatable(1f) }
    val ctx = LocalContext.current
    LaunchedEffect(count) {
        if (count > last.intValue && !Ui.reduceMotion(ctx)) {
            s.animateTo(1f, keyframes { durationMillis = 360; 1.28f at 120; 0.94f at 240; 1f at 360 })
        }
        last.intValue = count
    }
    graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/** A little hop when a bottom-bar item becomes the selected one. */
fun Modifier.hopWhen(selected: Boolean): Modifier = composed {
    val s = remember { Animatable(1f) }
    val dy = remember { Animatable(0f) }
    val ctx = LocalContext.current
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(selected) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        if (selected && !Ui.reduceMotion(ctx)) {
            kotlinx.coroutines.coroutineScope {
                launch { s.animateTo(1f, keyframes { durationMillis = 380; 1.22f at 140; 0.96f at 260; 1f at 380 }) }
                launch { dy.animateTo(0f, keyframes { durationMillis = 380; -5f at 140; 1f at 260; 0f at 380 }) }
            }
        }
    }
    val d = LocalDensity.current.density
    graphicsLayer { scaleX = s.value; scaleY = s.value; translationY = dy.value * d }
}

/** A message preview line with a small icon instead of an emoji (🖼 🎤 📍 📎 ▶): «[icon] پیام صوتی (۰:۲۴)». */
@Composable
fun PreviewLine(prefix: String, m: Msg?, fallback: String, color: Color, fontSize: TextUnit, modifier: Modifier = Modifier) {
    val icon = m?.let { U.previewIcon(it) }
    val text = prefix + (m?.let { U.previewPlain(it) } ?: fallback)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            if (prefix.isNotEmpty()) Text(prefix, fontSize = fontSize, color = color, maxLines = 1)
            Icon(icon, null, tint = color, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(U.previewPlain(m!!), fontSize = fontSize, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Text(text, fontSize = fontSize, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
