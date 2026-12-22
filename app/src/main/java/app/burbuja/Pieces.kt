package app.burbuja

import android.app.KeyguardManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalTextApi::class)
private fun hanken(weight: Int) =
    Font(R.font.hanken, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Hanken = FontFamily(hanken(400), hanken(500), hanken(600))
val Body = TextStyle(
    color = Color.White, fontFamily = Hanken, fontSize = 16.sp, lineHeight = 21.sp,
    shadow = Shadow(Color(0x4D000A1A), Offset(0f, 1f), 5f),
)
val Ink = Color(0xFF0B2036)

/** Color de textos e iconos: blanco de día, crema de noche. */
val LocalPaper = compositionLocalOf { Color.White }

/** Solo informa: quien bloquea y desbloquea es siempre Android. */
@Composable
fun LockStatus(backdrop: Backdrop, colors: () -> SkyColors, notice: Notice?, onLockChange: (Boolean) -> Unit) {
    val keyguard = LocalContext.current.getSystemService(KeyguardManager::class.java)
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    var locked by remember { mutableStateOf(keyguard.isDeviceLocked && Player.preview?.unlocked != true) }
    // Se consulta solo con el reproductor visible, y se detiene al desbloquear.
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            locked = keyguard.isDeviceLocked && Player.preview?.unlocked != true
            log("candado: bloqueado=$locked")
            while (locked) {
                delay(250)
                locked = keyguard.isDeviceLocked && Player.preview?.unlocked != true
                if (!locked) {
                    log("candado: se desbloqueó")
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                }
            }
        }
    }
    // Al desbloquear: el candado se abre, sale un halo y la palabra aparece un momento.
    var words by remember { mutableStateOf<String?>(null) }
    var lastWords by remember { mutableStateOf("") }
    LaunchedEffect(words) { words?.let { lastWords = it } }
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        words = notice.text
        delay(2400)
        words = null
    }
    val halo = remember { Animatable(1f) }
    LaunchedEffect(locked) {
        onLockChange(locked)
        if (locked) {
            words = null
            return@LaunchedEffect
        }
        launch {
            halo.snapTo(0f)
            halo.animateTo(1f, tween(1100, easing = LinearOutSlowInEasing))
        }
        delay(180)
        words = "Desbloqueado"
        delay(2600)
        words = null
    }
    val open by animateFloatAsState(if (locked) 0f else 1f, spring(0.7f, 260f), label = "candado")
    val lit by animateFloatAsState(if (locked) 0f else 1f, tween(420), label = "luz")
    val ink = lerp(LocalPaper.current, Ink, lit)
    Row(
        Modifier
            .drawBehind {
                if (halo.value >= 1f) return@drawBehind
                val grow = 26.dp.toPx() * halo.value
                drawRoundRect(
                    colors().glow.copy(alpha = 0.55f * (1f - halo.value)),
                    Offset(-grow, -grow), Size(size.width + 2 * grow, size.height + 2 * grow),
                    CornerRadius(size.height / 2 + grow), style = Stroke(lerp(2.5f, 0.5f, halo.value).dp.toPx()),
                )
            }
            .glass(
                backdrop, 16.dp,
                {
                    val c = colors()
                    lerp(c.deep.copy(alpha = 0.34f), lerp(Color.White, c.glow, 0.22f).copy(alpha = 0.86f), lit)
                },
                colors, gloss = 0.08f,
            )
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = if (locked) "Bloqueado" else "Desbloqueado"
            }
            .height(32.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(12.dp, 15.dp)) { padlock(open, ink) }
        AnimatedVisibility(
            words != null,
            enter = expandHorizontally(spring(0.9f, 220f)) + fadeIn(tween(320, 120)),
            exit = shrinkHorizontally(spring(1f, 200f)) + fadeOut(tween(200)),
        ) {
            Text(
                words ?: lastWords, Modifier.padding(start = 8.dp, end = 4.dp).clearAndSetSemantics {}, maxLines = 1, softWrap = false,
                style = Body.copy(color = ink, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight(500), shadow = null),
            )
        }
    }
}

/** Abre y cierra la cola. Hermano del candado: mismo vidrio, encendido cuando está abierta. */
@Composable
fun QueueButton(open: Boolean, backdrop: Backdrop, colors: () -> SkyColors, onClick: () -> Unit) {
    val view = LocalView.current
    val lit by animateFloatAsState(if (open) 1f else 0f, tween(300), label = "cola")
    val ink = lerp(LocalPaper.current, Ink, lit)
    Box(
        Modifier
            .requiredHeight(48.dp) // zona táctil más alta que el vidrio, sin empujar el resto
            .semantics { contentDescription = if (open) "Cerrar la cola" else "Ver la cola" }
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(44.dp, 32.dp).glass(
                backdrop, 16.dp,
                {
                    val c = colors()
                    lerp(c.deep.copy(alpha = 0.34f), lerp(Color.White, c.glow, 0.22f).copy(alpha = 0.86f), lit)
                },
                colors, gloss = 0.08f,
            ),
            contentAlignment = Alignment.Center,
        ) { Canvas(Modifier.size(17.dp, 13.dp)) { queueIcon(ink) } }
    }
}

/** Botón que ofrece la app de música; si no lo ofrece, queda el hueco para que nada se mueva. */
@Composable
fun AppActionButton(action: AppAction?, colors: () -> SkyColors) {
    val view = LocalView.current
    val paper = LocalPaper.current
    if (action == null) {
        Box(Modifier.size(44.dp))
        return
    }
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.84f else 1f, spring(0.5f, 500f), label = "accion")
    Box(
        Modifier.size(44.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .drawBehind { drawCircle(colors().deep.copy(alpha = 0.40f), 20.dp.toPx()) }
            .semantics { contentDescription = action.label }
            .clickable(touch, indication = null, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                Player.run(action)
            },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(action.icon, animationSpec = tween(200), label = "icono") {
            Image(it, null, Modifier.size(22.dp), colorFilter = ColorFilter.tint(paper))
        }
    }
}

/** Botón de vidrio: cede un poco al tocarlo y vuelve con suavidad. */
@Composable
fun GlassButton(
    label: String,
    size: Dp,
    backdrop: Backdrop,
    colors: () -> SkyColors,
    tint: () -> Color,
    onClick: () -> Unit,
    icon: DrawScope.(Color) -> Unit,
) {
    val view = LocalView.current
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val squash by animateFloatAsState(
        if (pressed) 1f else 0f, if (pressed) spring(0.8f, 900f) else spring(0.42f, 340f), label = "gel",
    )
    Box(
        Modifier
            .graphicsLayer {
                scaleX = 1f + 0.06f * squash
                scaleY = 1f - 0.08f * squash
                translationY = 1.5.dp.toPx() * squash
            }
            .size(size)
            .glass(backdrop, size / 2, tint, colors, blur = 5.dp, gloss = 0.10f)
            .semantics { contentDescription = label }
            .clickable(touch, indication = null, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        val paper = LocalPaper.current
        Canvas(Modifier.size(size * 0.33f)) { icon(paper) }
    }
}

// --- Iconos propios, con esquinas redondeadas ---

private fun DrawScope.solid(color: Color = Color.White, build: Path.() -> Unit) {
    val path = Path().apply(build)
    drawPath(path, color)
    drawPath(path, color, style = Stroke(size.width * 0.07f, join = StrokeJoin.Round))
}

/** 0 = triángulo de reproducir, 1 = dos barras de pausa; en medio, se transforma. */
fun DrawScope.playPauseIcon(pause: Float, color: Color = Color.White) {
    val w = size.width
    val h = size.height
    fun quad(x0: Float, x1: Float, topLeft: Float, topRight: Float) = solid(color) {
        moveTo(x0 * w, topLeft * h)
        lineTo(x1 * w, topRight * h)
        lineTo(x1 * w, (1 - topRight) * h)
        lineTo(x0 * w, (1 - topLeft) * h)
        close()
    }
    quad(lerp(0.14f, 0.16f, pause), lerp(0.56f, 0.34f, pause), lerp(0.04f, 0.06f, pause), lerp(0.27f, 0.06f, pause))
    quad(lerp(0.54f, 0.66f, pause), lerp(0.98f, 0.84f, pause), lerp(0.26f, 0.06f, pause), lerp(0.50f, 0.06f, pause))
}

fun DrawScope.skipIcon(forward: Boolean, color: Color) {
    val w = size.width
    val h = size.height
    fun x(value: Float) = (if (forward) value else 1f - value) * w
    solid(color) { moveTo(x(0.08f), 0.12f * h); lineTo(x(0.68f), 0.5f * h); lineTo(x(0.08f), 0.88f * h); close() }
    solid(color) { moveTo(x(0.90f), 0.12f * h); lineTo(x(0.94f), 0.12f * h); lineTo(x(0.94f), 0.88f * h); lineTo(x(0.90f), 0.88f * h); close() }
}

private fun DrawScope.padlock(open: Float, color: Color) {
    val bodyTop = size.height * 0.45f
    val left = size.width * 0.2f
    val right = size.width * 0.8f
    rotate(open * 28f, Offset(right, bodyTop)) {
        drawPath(
            Path().apply {
                moveTo(left, bodyTop)
                lineTo(left, size.height * 0.3f)
                cubicTo(left, 0f, right, 0f, right, size.height * 0.3f)
                lineTo(right, bodyTop)
            },
            color, style = Stroke(size.width * 0.15f),
        )
    }
    drawRoundRect(color, Offset(0f, bodyTop), Size(size.width, size.height - bodyTop), CornerRadius(size.width * 0.18f))
}

fun DrawScope.speakerIcon(level: Float, color: Color) {
    val w = size.width
    val h = size.height
    solid(color) {
        moveTo(0.06f * w, 0.36f * h); lineTo(0.22f * w, 0.36f * h); lineTo(0.44f * w, 0.16f * h)
        lineTo(0.44f * w, 0.84f * h); lineTo(0.22f * w, 0.64f * h); lineTo(0.06f * w, 0.64f * h); close()
    }
    listOf(0.02f to 0.18f, 0.5f to 0.34f).forEach { (from, radius) ->
        val shown = ((level - from) * 8f).coerceIn(0f, 1f)
        if (shown > 0f) drawArc(
            color.copy(alpha = color.alpha * shown), -48f, 96f, false,
            Offset((0.52f - radius) * w, (0.5f - radius) * h), Size(2 * radius * w, 2 * radius * h),
            style = Stroke(w * 0.09f, cap = StrokeCap.Round),
        )
    }
}

/** Una lista con la canción actual marcada arriba. */
fun DrawScope.queueIcon(color: Color) {
    val line = 1.8f.dp.toPx()
    drawPath(
        Path().apply { moveTo(0f, 0f); lineTo(size.width * 0.27f, size.height * 0.22f); lineTo(0f, size.height * 0.44f); close() }, color,
    )
    listOf(0.42f to 0.2f, 0f to 0.62f, 0f to 1f).forEach { (from, y) ->
        drawLine(color, Offset(from * size.width, y * size.height), Offset(size.width, y * size.height), line, StrokeCap.Round)
    }
}

fun DrawScope.closeIcon(color: Color) {
    drawLine(color, Offset.Zero, Offset(size.width, size.height), 2.dp.toPx(), StrokeCap.Round)
    drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), 2.dp.toPx(), StrokeCap.Round)
}
