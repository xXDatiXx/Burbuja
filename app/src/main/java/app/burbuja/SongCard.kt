package app.burbuja

import android.view.HapticFeedbackConstants
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Canción actual: se desliza para cambiarla; en la portada, un toque abre la app y dos pausan; mantener ajusta el volumen. */
@Composable
fun SongCard(moving: Boolean, style: Style, time: State<Float>, onOpenQueue: () -> Unit, onOpenApp: () -> Unit) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var width by remember { mutableIntStateOf(1) }
    val offset = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(Player.song) }
    var volume by remember { mutableStateOf<Float?>(null) }
    var volumeHeld by remember { mutableStateOf(false) }
    val openQueue by rememberUpdatedState(onOpenQueue)
    val openApp by rememberUpdatedState(onOpenApp)
    val animate by rememberUpdatedState(moving)
    val full = style == Style.COVER // la portada ya está en el fondo
    val hasArt by rememberUpdatedState(!full)

    LaunchedEffect(Player.song) {
        val next = Player.song
        if (next.sameTrack(shown) || !animate) {
            shown = next // misma canción con la portada ya cargada, o sin animaciones
            offset.snapTo(0f)
            return@LaunchedEffect
        }
        val direction = Player.direction()
        if (abs(offset.value) < width * 0.9f) offset.animateTo(-direction * width.toFloat(), tween(170, easing = FastOutLinearInEasing))
        shown = next
        offset.snapTo(direction * width * 0.55f)
        offset.animateTo(0f, spring(0.86f, 240f))
    }
    LaunchedEffect(volume, volumeHeld) {
        if (volume != null && !volumeHeld) {
            delay(1600)
            volume = null
        }
    }

    fun throwAway(direction: Int) = scope.launch {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        Player.skip(direction)
        offset.animateTo(-direction * width.toFloat(), tween(150, easing = FastOutLinearInEasing))
        // "Anterior" a menudo solo reinicia la canción: entonces vuelve a entrar la misma.
        delay(900)
        offset.snapTo(direction * width * 0.55f)
        offset.animateTo(0f, spring(0.86f, 240f))
    }

    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .height(if (full) 52.dp else 128.dp)
                .onSizeChanged { width = it.width.coerceAtLeast(1) }
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction("Ver la cola") { openQueue(); true },
                        CustomAccessibilityAction("Abrir la app de música") { openApp(); true },
                        CustomAccessibilityAction("Subir volumen") { Player.setVolume((Player.volume() + 0.1f).coerceAtMost(1f)); true },
                        CustomAccessibilityAction("Bajar volumen") { Player.setVolume((Player.volume() - 0.1f).coerceAtLeast(0f)); true },
                    )
                }
                .pointerInput(Unit) {
                    var waiting: Job? = null // un toque abre la app, salvo que llegue el segundo
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Lo que pase primero: arrastrar de lado, soltar o cumplirse el tiempo de mantener.
                        var side: PointerInputChange? = null
                        val decided = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            side = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                            true
                        }
                        val start = side
                        when {
                            decided == null -> {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                var level = Player.volume()
                                volume = level
                                volumeHeld = true
                                drag(down.id) {
                                    level = (level + it.positionChange().x / (width * 0.8f)).coerceIn(0f, 1f)
                                    volume = level
                                    if (Player.setVolume(level)) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    it.consume()
                                }
                                volumeHeld = false
                                log("volumen ajustado")
                            }
                            start != null -> {
                                var moved = 0f
                                val finished = horizontalDrag(start.id) {
                                    moved += it.positionChange().x
                                    scope.launch { offset.snapTo(moved) }
                                    it.consume()
                                }
                                if (finished && abs(moved) > width * 0.22f) throwAway(if (moved < 0) 1 else -1)
                                else scope.launch { offset.animateTo(0f, spring(0.8f, 300f)) }
                            }
                            else -> {
                                val up = currentEvent.changes.firstOrNull { it.id == down.id }
                                if (up != null && !up.pressed && !up.isConsumed) {
                                    if (!hasArt || up.position.x > 128.dp.toPx()) openQueue()
                                    else if (waiting?.isActive == true) {
                                        waiting?.cancel()
                                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                        Player.togglePlay()
                                    } else waiting = scope.launch {
                                        delay(320)
                                        openApp()
                                    }
                                }
                            }
                        }
                    }
                }
                .clipToBounds(),
        ) {
            Row(
                Modifier.fillMaxSize().graphicsLayer {
                    translationX = offset.value
                    alpha = 1f - (abs(offset.value) / size.width).coerceIn(0f, 1f)
                },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                when (style) {
                    Style.CLASSIC -> Artwork(shown.art)
                    Style.VINYL -> Vinyl(shown.art, time)
                    Style.COVER -> {}
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (full) 2.dp else 4.dp)) {
                    val paper = LocalPaper.current
                    Text(
                        shown.title.ifEmpty { "Sin título" }, maxLines = if (full) 1 else 3, overflow = TextOverflow.Ellipsis,
                        style = Body.copy(color = paper, fontSize = if (full) 21.sp else 23.sp, lineHeight = 27.sp, fontWeight = FontWeight(600), letterSpacing = (-0.2).sp),
                    )
                    Text(shown.artist, style = Body.copy(color = paper.copy(alpha = 0.88f)), maxLines = if (full) 1 else 2, overflow = TextOverflow.Ellipsis)
                }
                if (full) Box(
                    Modifier.size(44.dp).semantics { contentDescription = "Abrir la app de música" }
                        .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { openApp() },
                    contentAlignment = Alignment.CenterEnd,
                ) { OpenBadge(Modifier) }
            }
        }
        Crossfade(volume != null, animationSpec = tween(200), label = "volumen") { showVolume ->
            if (showVolume) VolumeBar(volume ?: 0f) else Column { Progress(time) }
        }
    }
}

@Composable
private fun Artwork(art: ImageBitmap?) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(128.dp).clip(shape).background(Color(0xFF1B3A55)).drawWithContent {
            drawContent()
            // Filo de luz muy fino, como el canto de un cristal
            drawRoundRect(
                Brush.linearGradient(listOf(Color(0x99FFFFFF), Color(0x1AFFFFFF), Color(0x40FFFFFF))),
                cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(1.5.dp.toPx()),
            )
        },
    ) {
        Crossfade(art, animationSpec = tween(350), label = "portada") { image ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (image != null) Image(image, "Portada", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Canvas(Modifier.size(44.dp)) { playPauseIcon(0f, Color(0xB3FFFFFF)) }
            }
        }
        OpenBadge(Modifier.align(Alignment.BottomEnd).padding(7.dp))
    }
}

/** Señal de que la portada abre la app de música. */
@Composable
private fun OpenBadge(modifier: Modifier) = Box(
    modifier.size(24.dp).background(Color(0x8C06121F), CircleShape), contentAlignment = Alignment.Center,
) { Canvas(Modifier.size(8.dp)) { openIcon(Color.White) } }

/**
 * Disco con la portada en el centro. Gira con el mismo reloj que el fondo: arranca y frena con la música,
 * y se detiene al apagar la pantalla. El brillo queda quieto, como la luz de una habitación.
 */
@Composable
private fun Vinyl(art: ImageBitmap?, time: State<Float>) = Box(Modifier.size(128.dp)) {
    Box(
        Modifier.fillMaxSize().graphicsLayer { rotationZ = time.value * 30f % 360f }.drawBehind {
            drawCircle(Color(0xFF0D0F13))
            val r = size.minDimension / 2
            for (i in 0 until 9) drawCircle(Color.White.copy(alpha = if (i % 3 == 0) 0.10f else 0.05f), r * (0.68f + i * 0.034f), style = Stroke(0.7f.dp.toPx()))
        },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(art, Modifier.size(80.dp).clip(CircleShape).background(Color(0xFF1B3A55)), tween(350), label = "portada") { image ->
            if (image != null) Image(image, "Portada", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val r = size.minDimension / 2
        val shine = Color.White.copy(alpha = 0.17f)
        val none = Color.White.copy(alpha = 0f)
        // Dos reflejos opuestos, solo sobre el vinilo y no sobre la portada
        drawCircle(
            Brush.sweepGradient(0f to none, 0.07f to none, 0.14f to shine, 0.21f to none, 0.57f to none, 0.64f to shine, 0.71f to none, 1f to none),
            r * 0.81f, style = Stroke(r * 0.35f),
        )
        drawCircle(Color.White.copy(alpha = 0.28f), r - 0.5f.dp.toPx(), style = Stroke(1.dp.toPx()))
        drawCircle(Color(0xFF0D0F13), 4.dp.toPx())
        drawCircle(Color.White.copy(alpha = 0.35f), 4.dp.toPx(), style = Stroke(0.8f.dp.toPx()))
    }
    OpenBadge(Modifier.align(Alignment.BottomEnd))
}

/** Zona libre sobre la portada de fondo: mismos gestos que la portada pequeña. */
@Composable
fun CoverArea(onOpenApp: () -> Unit, modifier: Modifier) {
    val view = LocalView.current
    val openApp by rememberUpdatedState(onOpenApp)
    Box(
        modifier
            .semantics { contentDescription = "Portada" }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { view.performHapticFeedback(HapticFeedbackConstants.CONFIRM); Player.togglePlay() },
                    onTap = { openApp() },
                )
            }
            .pointerInput(Unit) {
                var moved = 0f
                detectHorizontalDragGestures(
                    onDragStart = { moved = 0f },
                    onDragEnd = {
                        if (abs(moved) > 70.dp.toPx()) {
                            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            Player.skip(if (moved < 0) 1 else -1)
                        }
                    },
                ) { change, amount -> moved += amount; change.consume() }
            },
    )
}

@Composable
private fun VolumeBar(level: Float) {
    val paper = LocalPaper.current
    Row(
        Modifier.fillMaxWidth().height(54.dp).semantics { contentDescription = "Volumen" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Canvas(Modifier.size(20.dp)) { speakerIcon(level, paper) }
        val smooth by animateFloatAsState(level, spring(0.9f, 700f), label = "nivel")
        Canvas(Modifier.weight(1f).height(16.dp)) {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(paper.copy(alpha = 0.22f), cornerRadius = round)
            clipRect(right = size.width * smooth) { drawRoundRect(paper, cornerRadius = round) }
        }
    }
}

/** Próximas canciones. Solo se tocan si la app de música permite saltar a ellas. */
@Composable
fun QueueList(songs: List<QueueSong>, onClose: () -> Unit) {
    val paper = LocalPaper.current
    val jump = remember(songs) { Player.canJump() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "A continuación", Modifier.weight(1f),
                style = Body.copy(color = paper, fontSize = 17.sp, fontWeight = FontWeight(600)),
            )
            Box(
                Modifier.size(44.dp, 36.dp).clip(RoundedCornerShape(18.dp))
                    .semantics { contentDescription = "Cerrar la cola" }.clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Canvas(Modifier.size(13.dp)) { closeIcon(paper) } }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(songs) { song ->
                Column(
                    Modifier.fillMaxWidth()
                        .then(if (jump) Modifier.clickable { Player.jumpTo(song.id); onClose() } else Modifier)
                        .padding(vertical = 5.dp),
                ) {
                    Text(song.title, style = Body.copy(color = paper, fontWeight = FontWeight(500)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, style = Body.copy(color = paper.copy(alpha = 0.82f), fontSize = 14.sp, lineHeight = 18.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun Progress(time: State<Float>) {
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

    // La parte ya sonada ondula con la música; en pausa o bajo el dedo queda recta.
    val swell by animateFloatAsState(if (Player.playing && dragged == null) 1f else 0f, tween(600), label = "ola")
    val wavy = remember { Path() }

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
    val paper = LocalPaper.current
    Canvas(Modifier.padding(top = 2.dp).fillMaxWidth().height(34.dp).then(touch)) {
        val h = lerp(4f, 6f, grip).dp.toPx()
        val y = (size.height - h) / 2
        val round = CornerRadius(h / 2)
        val edge = 7.dp.toPx()
        val x = if (duration > 0) lerp(edge, size.width - edge, fraction) else 0f
        // Solo lo que falta: así la ola no lleva una línea recta detrás
        drawRoundRect(paper.copy(alpha = 0.28f), Offset(x, y), Size(size.width - x, h), round)
        if (duration > 0) {
            if (swell == 0f) drawRoundRect(paper, Offset(0f, y), Size(x, h), round)
            else drawPath(
                wavy.apply { setWave(x, size.height / 2, h / 2, swell * 3.2f.dp.toPx(), 30.dp.toPx(), 14.dp.toPx(), time.value * 3.6f) },
                paper, style = Stroke(h, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // El indicador es una burbuja que crece bajo el dedo
            val center = Offset(x, size.height / 2)
            drawCircle(Color(0x33000A1A), lerp(6f, 13f, grip).dp.toPx(), center + Offset(0f, 1.dp.toPx()))
            drawCircle(paper, lerp(5f, 11f, grip).dp.toPx(), center)
        }
    }
    Row(Modifier.fillMaxWidth().height(18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        val style = Body.copy(color = LocalPaper.current, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight(500), fontFeatureSettings = "tnum")
        Text(clock(shown), style = style)
        if (Player.speech && Player.canSetSpeed()) SpeedButton(style)
        Text(if (duration > 0) clock(duration) else "", style = style)
    }
}

@Composable
private fun SpeedButton(style: TextStyle) {
    val view = LocalView.current
    val paper = LocalPaper.current
    val speed = speedLabel(Player.speed())
    Box(
        Modifier.requiredHeight(36.dp)
            .semantics { contentDescription = "Velocidad $speed" }
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                Player.changeSpeed()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(64.dp, 22.dp).background(paper.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(speed, Modifier.clearAndSetSemantics {}, style = style) }
    }
}

/** Ola que avanza hacia la derecha y se calma en los extremos, para nacer y morir en el centro de la barra. */
private fun Path.setWave(end: Float, middle: Float, start: Float, height: Float, length: Float, calm: Float, phase: Float) {
    rewind()
    moveTo(start, middle)
    var x = start
    while (x < end) {
        x = (x + length / 12).coerceAtMost(end)
        val edge = (minOf(x - start, end - x) / calm).coerceIn(0f, 1f)
        lineTo(x, middle + height * edge * edge * (3 - 2 * edge) * sin(x / length * 2 * PI.toFloat() - phase))
    }
}

private fun clock(ms: Long): String {
    val seconds = ms / 1000
    val tail = (seconds % 60).toString().padStart(2, '0')
    return if (seconds >= 3600) "${seconds / 3600}:${(seconds / 60 % 60).toString().padStart(2, '0')}:$tail"
    else "${seconds / 60}:$tail"
}
