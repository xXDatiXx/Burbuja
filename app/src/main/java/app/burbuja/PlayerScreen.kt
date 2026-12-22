package app.burbuja

import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.os.PowerManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.launch
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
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
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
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

@OptIn(ExperimentalTextApi::class)
private fun hanken(weight: Int) =
    Font(R.font.hanken, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
private val Hanken = FontFamily(hanken(400), hanken(500), hanken(600))
private val Body = TextStyle(
    color = Color.White, fontFamily = Hanken, fontSize = 16.sp, lineHeight = 21.sp,
    shadow = Shadow(Color(0x4D000A1A), Offset(0f, 1f), 5f),
)
private val Ink = Color(0xFF0B2036)

@Composable
fun PlayerScreen(onSwipeUp: () -> Unit) {
    val moving = rememberMotionAllowed()
    val backdrop = rememberBackdrop(rememberSkyTime(moving))
    val colors = animatedColors(Player.colors)
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Player.coverOn) {
        if (!Player.coverOn || !moving) return@LaunchedEffect enter.snapTo(1f)
        enter.snapTo(0f)
        enter.animateTo(1f, spring(0.85f, 130f))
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
                        translationY = (1f - enter.value) * 14.dp.toPx()
                        scaleX = lerp(0.98f, 1f, enter.value)
                        scaleY = lerp(0.98f, 1f, enter.value)
                    }
                    .fillMaxWidth()
                    .glass(backdrop, 28.dp, { colors().deep.copy(alpha = 0.42f) }, colors, blur = 12.dp, gloss = 0.08f)
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Artwork()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            Player.title.ifEmpty { "Sin título" }, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            style = Body.copy(fontSize = 23.sp, lineHeight = 27.sp, fontWeight = FontWeight(600), letterSpacing = (-0.2).sp),
                        )
                        Text(Player.artist, style = Body.copy(color = Color(0xE0FFFFFF)), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Progress(colors)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val clear = { colors().deep.copy(alpha = 0.46f) }
                GlassButton("Anterior", 58.dp, backdrop, colors, clear, Player::previous) { skipIcon(forward = false) }
                val playing by animateFloatAsState(if (Player.playing) 1f else 0f, spring(0.7f, 420f), label = "icono")
                GlassButton(
                    if (Player.playing) "Pausar" else "Reproducir", 76.dp, backdrop, colors,
                    { lerp(Color.White, colors().glow, 0.22f).copy(alpha = 0.86f) }, Player::togglePlay,
                ) { playPauseIcon(playing.coerceIn(0f, 1f), Ink) }
                GlassButton("Siguiente", 58.dp, backdrop, colors, clear, Player::next) { skipIcon(forward = true) }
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
    val deep = fade(target.deep)
    return remember {
        { SkyColors(top.value, horizon.value, leaf.value, glow.value, deep.value) }
    }
}

// --- Piezas ---

/** Solo informa: quien bloquea y desbloquea es siempre Android. */
@Composable
private fun LockStatus(backdrop: Backdrop, colors: () -> SkyColors) {
    val keyguard = LocalContext.current.getSystemService(KeyguardManager::class.java)
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    var locked by remember { mutableStateOf(keyguard.isDeviceLocked && !Player.previewUnlocked) }
    // Se consulta solo con el reproductor visible, y se detiene al desbloquear.
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            locked = keyguard.isDeviceLocked && !Player.previewUnlocked
            log("candado: bloqueado=$locked")
            while (locked) {
                delay(250)
                locked = keyguard.isDeviceLocked && !Player.previewUnlocked
                if (!locked) {
                    log("candado: se desbloqueó")
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                }
            }
        }
    }
    // Al desbloquear: el candado se abre, sale un halo y la palabra aparece un momento.
    var announce by remember { mutableStateOf(false) }
    val halo = remember { Animatable(1f) }
    LaunchedEffect(locked) {
        if (locked) {
            announce = false
            return@LaunchedEffect
        }
        launch {
            halo.snapTo(0f)
            halo.animateTo(1f, tween(1100, easing = LinearOutSlowInEasing))
        }
        delay(180)
        announce = true
        delay(2600)
        announce = false
    }
    val open by animateFloatAsState(if (locked) 0f else 1f, spring(0.7f, 260f), label = "candado")
    val lit by animateFloatAsState(if (locked) 0f else 1f, tween(420), label = "luz")
    val ink = lerp(Color.White, Ink, lit)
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
            announce,
            enter = expandHorizontally(spring(0.9f, 220f)) + fadeIn(tween(320, 120)),
            exit = shrinkHorizontally(spring(1f, 200f)) + fadeOut(tween(200)),
        ) {
            Text(
                "Desbloqueado", Modifier.padding(start = 8.dp, end = 4.dp).clearAndSetSemantics {}, maxLines = 1, softWrap = false,
                style = Body.copy(color = Ink, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight(500), shadow = null),
            )
        }
    }
}

@Composable
private fun Artwork() {
    val shape = RoundedCornerShape(14.dp)
    val art = Player.art
    Box(
        Modifier.size(128.dp).shadow(10.dp, shape).clip(shape).background(Color(0xFF1B3A55)).drawWithContent {
            drawContent()
            // Filo de luz muy fino, como el canto de un cristal
            drawRoundRect(
                Brush.linearGradient(listOf(Color(0x99FFFFFF), Color(0x1AFFFFFF), Color(0x40FFFFFF))),
                cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(1.5.dp.toPx()),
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
    val view = LocalView.current
    val canSeek = Player.canSeek()
    // Mientras se arrastra manda el dedo; al soltar se mueve la canción.
    var dragged by remember(duration) { mutableStateOf<Float?>(null) }
    val shown = dragged?.let { (it * duration).toLong() } ?: position
    val target = if (duration > 0) (shown.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val fraction by animateFloatAsState(
        target, if (dragged != null) snap() else spring(0.8f, 120f), label = "progreso",
    )
    val grip by animateFloatAsState(if (dragged != null) 1f else 0f, spring(0.45f, 500f), label = "burbuja")

    fun seek(to: Float) {
        position = (to * duration).toLong()
        Player.seekTo(position)
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        log("mover canción")
    }
    val touch = if (!canSeek) Modifier else Modifier
        .systemGestureExclusion()
        .pointerInput(duration) {
            val r = 7.dp.toPx()
            fun at(x: Float) = ((x - r) / (size.width - 2 * r)).coerceIn(0f, 1f)
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                if (start != null) {
                    dragged = at(start.position.x)
                    val finished = horizontalDrag(start.id) {
                        dragged = at(it.position.x)
                        it.consume()
                    }
                    if (finished) dragged?.let(::seek)
                    dragged = null
                } else {
                    // Sin arrastre: es un toque, salvo que el gesto ya fuera deslizar para salir.
                    val up = currentEvent.changes.firstOrNull { it.id == down.id }
                    if (up != null && !up.pressed && !up.isConsumed) seek(at(up.position.x))
                }
            }
        }
        .semantics {
            contentDescription = "Posición de la canción"
            progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f)
            setProgress { seek(it.coerceIn(0f, 1f)); true }
        }
    Canvas(Modifier.padding(top = 2.dp).fillMaxWidth().height(34.dp).then(touch)) {
        val h = lerp(4f, 6f, grip).dp.toPx()
        val y = (size.height - h) / 2
        val round = CornerRadius(h / 2)
        drawRoundRect(Color(0x47FFFFFF), Offset(0f, y), Size(size.width, h), round)
        if (duration > 0) {
            val edge = 7.dp.toPx()
            val x = lerp(edge, size.width - edge, fraction)
            drawRoundRect(Color.White, Offset(0f, y), Size(x, h), round)
            // El indicador es una burbuja que crece bajo el dedo
            val center = Offset(x, size.height / 2)
            drawCircle(Color(0x33000A1A), lerp(6f, 13f, grip).dp.toPx(), center + Offset(0f, 1.dp.toPx()))
            drawCircle(Color.White, lerp(5f, 11f, grip).dp.toPx(), center)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val style = Body.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight(500), fontFeatureSettings = "tnum")
        Text(clock(shown), style = style)
        Text(if (duration > 0) clock(duration) else "", style = style)
    }
}

private fun clock(ms: Long): String {
    val seconds = ms / 1000
    val tail = (seconds % 60).toString().padStart(2, '0')
    return if (seconds >= 3600) "${seconds / 3600}:${(seconds / 60 % 60).toString().padStart(2, '0')}:$tail"
    else "${seconds / 60}:$tail"
}

/** Botón de vidrio: cede un poco al tocarlo y vuelve con suavidad. */
@Composable
private fun GlassButton(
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
    ) { Canvas(Modifier.size(size * 0.33f)) { icon() } }
}

// --- Iconos propios, con esquinas redondeadas ---

private fun DrawScope.solid(color: Color = Color.White, build: Path.() -> Unit) {
    val path = Path().apply(build)
    drawPath(path, color)
    drawPath(path, color, style = Stroke(size.width * 0.07f, join = StrokeJoin.Round))
}

/** 0 = triángulo de reproducir, 1 = dos barras de pausa; en medio, se transforma. */
private fun DrawScope.playPauseIcon(pause: Float, color: Color = Color.White) {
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
