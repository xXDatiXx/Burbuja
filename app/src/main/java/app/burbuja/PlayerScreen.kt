package app.burbuja

import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.os.PowerManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

private val Istok = FontFamily(Font(R.font.istok_regular), Font(R.font.istok_bold, FontWeight.Bold))
private val Body = TextStyle(
    color = Color.White, fontFamily = Istok, fontSize = 16.sp, lineHeight = 21.sp,
    shadow = Shadow(Color(0x73001A33), Offset(0f, 2f), 6f),
)
private val Unlocked = Color(0xFFB4F05A)
private val UnlockedInk = Color(0xFF12340A)

@Composable
fun PlayerScreen(onSwipeUp: () -> Unit) {
    val moving = rememberMotionAllowed()
    val backdrop = rememberBackdrop(rememberSkyTime(moving))
    val colors = animatedColors(Player.colors)
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Player.coverOn) {
        if (!Player.coverOn || !moving) return@LaunchedEffect enter.snapTo(1f)
        enter.snapTo(0f)
        enter.animateTo(1f, spring(0.62f, 170f))
    }

    Box(
        Modifier
            .fillMaxSize()
            .sky(backdrop, colors)
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -80.dp.toPx()) onSwipeUp() },
                ) { _, amount -> total += amount }
            },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding() // deja libre la zona de las cámaras
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LockStatus(backdrop, colors)
            Column(
                Modifier
                    .graphicsLayer {
                        translationY = (1f - enter.value) * 22.dp.toPx()
                        scaleX = lerp(0.96f, 1f, enter.value)
                        scaleY = lerp(0.96f, 1f, enter.value)
                    }
                    .fillMaxWidth()
                    .glass(backdrop, 30.dp, { colors().deep.copy(alpha = 0.70f) }, colors, blur = 7.dp, gloss = 0.10f)
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Artwork()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            Player.title.ifEmpty { "Sin título" }, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            style = Body.copy(fontSize = 23.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold),
                        )
                        Text(Player.artist, style = Body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Progress(colors)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val clear = { colors().deep.copy(alpha = 0.72f) }
                GelButton("Anterior", 62.dp, backdrop, colors, clear, Player::previous) { skipIcon(forward = false) }
                val playing by animateFloatAsState(if (Player.playing) 1f else 0f, spring(0.7f, 420f), label = "icono")
                GelButton(
                    if (Player.playing) "Pausar" else "Reproducir", 82.dp, backdrop, colors,
                    { colors().accent.copy(alpha = 0.92f) }, Player::togglePlay,
                ) { playPauseIcon(playing.coerceIn(0f, 1f)) }
                GelButton("Siguiente", 62.dp, backdrop, colors, clear, Player::next) { skipIcon(forward = true) }
            }
        }
    }
}

// --- Movimiento ---

/** Respeta el ahorro de batería y el ajuste de quitar animaciones. */
@Composable
private fun rememberMotionAllowed(): Boolean {
    val power = LocalContext.current.getSystemService(PowerManager::class.java)
    return remember(Player.coverOn) { ValueAnimator.areAnimatorsEnabled() && !power.isPowerSaveMode }
}

/** Avanza a unos 30 cuadros por segundo, solo con la pantalla encendida y música sonando. */
@Composable
private fun rememberSkyTime(moving: Boolean): State<Float> {
    val time = remember { mutableFloatStateOf(40f) }
    val owner = LocalLifecycleOwner.current
    val running = moving && Player.coverOn && Player.playing
    val speed = remember { Animatable(0f) }
    LaunchedEffect(running) { speed.animateTo(if (running) 1f else 0f, tween(1200)) }
    LaunchedEffect(moving && Player.coverOn, Player.playing, owner) {
        if (!moving || !Player.coverOn) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = withFrameNanos { it }
            while (Player.playing || speed.value > 0f) {
                delay(26)
                val now = withFrameNanos { it }
                time.floatValue += ((now - last) / 1e9f).coerceAtMost(0.1f) * speed.value
                last = now
            }
        }
    }
    return time
}

@Composable
private fun animatedColors(target: SkyColors): () -> SkyColors {
    @Composable
    fun fade(color: Color) = animateColorAsState(color, tween(900), label = "color")
    val top = fade(target.top)
    val horizon = fade(target.horizon)
    val leaf = fade(target.leaf)
    val glow = fade(target.glow)
    val accent = fade(target.accent)
    val deep = fade(target.deep)
    return remember {
        { SkyColors(top.value, horizon.value, leaf.value, glow.value, accent.value, deep.value) }
    }
}

// --- Piezas ---

/** Solo informa: quien bloquea y desbloquea es siempre Android. */
@Composable
private fun LockStatus(backdrop: Backdrop, colors: () -> SkyColors) {
    val keyguard = LocalContext.current.getSystemService(KeyguardManager::class.java)
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    var locked by remember { mutableStateOf(keyguard.isDeviceLocked) }
    // Se consulta solo con el reproductor visible, y se detiene al desbloquear.
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            locked = keyguard.isDeviceLocked
            log("candado: bloqueado=$locked")
            while (locked) {
                delay(250)
                locked = keyguard.isDeviceLocked
                if (!locked) {
                    log("candado: se desbloqueó")
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                }
            }
        }
    }
    val open by animateFloatAsState(
        if (locked) 0f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "candado",
    )
    Row(
        Modifier
            .graphicsLayer {
                val stretch = 1f + 0.10f * open * (1f - open) * 4f
                scaleX = stretch
                scaleY = 2f - stretch
            }
            .glass(
                backdrop, 16.dp,
                { if (locked) colors().deep.copy(alpha = 0.60f) else Unlocked.copy(alpha = 0.88f) }, colors, gloss = 0.14f,
            )
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val ink = if (locked) Color.White else UnlockedInk
        Canvas(Modifier.size(13.dp, 16.dp)) { padlock(open, ink) }
        Text(
            if (locked) "Bloqueado" else "Desbloqueado · desliza hacia arriba",
            style = Body.copy(
                color = ink, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold,
                shadow = if (locked) Body.shadow else null,
            ),
        )
    }
}

@Composable
private fun Artwork() {
    val shape = RoundedCornerShape(20.dp)
    val art = Player.art
    Box(
        Modifier.size(132.dp).clip(shape).background(Color(0x40FFFFFF)).drawWithContent {
            drawContent()
            // Reflejo curvo de plástico brillante y filo de luz
            val gloss = Path().apply {
                lineTo(size.width, 0f)
                lineTo(size.width, size.height * 0.26f)
                quadraticTo(size.width * 0.45f, size.height * 0.36f, 0f, size.height * 0.58f)
                close()
            }
            drawPath(gloss, Brush.verticalGradient(listOf(Color(0x61FFFFFF), Color(0x0FFFFFFF)), endY = size.height * 0.58f))
            drawRoundRect(
                Brush.linearGradient(listOf(Color(0xE6FFFFFF), Color(0x33FFFFFF), Color(0x80FFFFFF))),
                cornerRadius = CornerRadius(20.dp.toPx()), style = Stroke(2.5.dp.toPx()),
            )
        },
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) Image(art, "Portada", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Canvas(Modifier.size(52.dp)) { playPauseIcon(0f) }
    }
}

@Composable
private fun Progress(colors: () -> SkyColors) {
    var position by remember { mutableLongStateOf(Player.positionMs()) }
    val owner = LocalLifecycleOwner.current
    val playback = Player.playback
    val duration = Player.durationMs
    // Con la pantalla apagada o la música en pausa no queda ningún temporizador activo.
    LaunchedEffect(playback, duration, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            position = Player.positionMs()
            while (Player.playing) {
                delay(500)
                position = Player.positionMs()
            }
        }
    }
    val fraction by animateFloatAsState(
        if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f, spring(0.8f, 120f), label = "progreso",
    )
    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
        val h = 10.dp.toPx()
        val y = (size.height - h) / 2
        val round = CornerRadius(h / 2)
        drawRoundRect(Color(0x59000A1E), Offset(0f, y), Size(size.width, h), round)
        drawRoundRect(Color(0x59FFFFFF), Offset(0f, y), Size(size.width, h), round, style = Stroke(1.dp.toPx()))
        if (duration > 0) {
            val r = size.height / 2
            val x = lerp(r, size.width - r, fraction)
            val fill = colors().glow
            drawRoundRect(
                Brush.verticalGradient(listOf(Color.White, fill, fill), y, y + h), Offset(0f, y), Size(x, h), round,
            )
            // El indicador es una burbuja
            val center = Offset(x, size.height / 2)
            drawCircle(
                Brush.radialGradient(listOf(Color.White, fill), center - Offset(r * 0.3f, r * 0.4f), r * 1.5f), r, center,
            )
            drawCircle(Color.White, r - 0.75.dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
        }
    }
    Spacer(Modifier.height(3.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val style = Body.copy(fontSize = 14.sp, lineHeight = 18.sp, fontFeatureSettings = "tnum")
        Text(clock(position), style = style)
        Text(if (duration > 0) clock(duration) else "", style = style)
    }
}

private fun clock(ms: Long): String {
    val seconds = ms / 1000
    val tail = (seconds % 60).toString().padStart(2, '0')
    return if (seconds >= 3600) "${seconds / 3600}:${(seconds / 60 % 60).toString().padStart(2, '0')}:$tail"
    else "${seconds / 60}:$tail"
}

/** Botón de gel: al tocarlo se aplasta y al soltarlo rebota. */
@Composable
private fun GelButton(
    label: String,
    size: Dp,
    backdrop: Backdrop,
    colors: () -> SkyColors,
    tint: () -> Color,
    onClick: () -> Unit,
    icon: DrawScope.() -> Unit,
) {
    val view = LocalView.current
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val squash by animateFloatAsState(
        if (pressed) 1f else 0f, if (pressed) spring(0.6f, 900f) else spring(0.28f, 380f), label = "gel",
    )
    Box(
        Modifier
            .graphicsLayer {
                scaleX = 1f + 0.10f * squash
                scaleY = 1f - 0.13f * squash
                translationY = 3.dp.toPx() * squash
            }
            .size(size)
            .glass(backdrop, size / 2, tint, colors, blur = 3.dp, gloss = 0.28f)
            .semantics { contentDescription = label }
            .clickable(touch, indication = null, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) { Canvas(Modifier.size(size * 0.36f)) { icon() } }
}

// --- Iconos propios, con esquinas redondeadas ---

private fun DrawScope.solid(color: Color = Color.White, build: Path.() -> Unit) {
    val path = Path().apply(build)
    drawPath(path, color)
    drawPath(path, color, style = Stroke(size.width * 0.10f, join = StrokeJoin.Round))
}

/** 0 = triángulo de reproducir, 1 = dos barras de pausa; en medio, se transforma. */
private fun DrawScope.playPauseIcon(pause: Float) {
    val w = size.width
    val h = size.height
    fun quad(x0: Float, x1: Float, topLeft: Float, topRight: Float) = solid {
        moveTo(x0 * w, topLeft * h)
        lineTo(x1 * w, topRight * h)
        lineTo(x1 * w, (1 - topRight) * h)
        lineTo(x0 * w, (1 - topLeft) * h)
        close()
    }
    quad(lerp(0.14f, 0.16f, pause), lerp(0.56f, 0.32f, pause), lerp(0.04f, 0.06f, pause), lerp(0.27f, 0.06f, pause))
    quad(lerp(0.54f, 0.68f, pause), lerp(0.98f, 0.84f, pause), lerp(0.26f, 0.06f, pause), lerp(0.50f, 0.06f, pause))
}

private fun DrawScope.skipIcon(forward: Boolean) {
    val w = size.width
    val h = size.height
    fun x(value: Float) = (if (forward) value else 1f - value) * w
    solid { moveTo(x(0.08f), 0.12f * h); lineTo(x(0.68f), 0.5f * h); lineTo(x(0.08f), 0.88f * h); close() }
    solid { moveTo(x(0.90f), 0.12f * h); lineTo(x(0.94f), 0.12f * h); lineTo(x(0.94f), 0.88f * h); lineTo(x(0.90f), 0.88f * h); close() }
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
