package app.burbuja

import android.animation.ValueAnimator
import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

private const val CARD_HEIGHT = 182
private const val COVER_CARD_HEIGHT = 108

/** Mensaje breve que se muestra en la cápsula del candado. */
class Notice(val text: String)

/** Lo que la pantalla pide a la actividad. */
class PlayerActions(
    val leave: () -> Unit,
    val openApp: () -> Unit,
    val openOutput: (onFailed: () -> Unit) -> Unit,
    val whenUnlocked: (() -> Unit) -> Unit,
)

private val canChooseOutput = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

@Composable
fun PlayerScreen(actions: PlayerActions, night: Boolean = isSystemInDarkTheme(), style: Style = Prefs.style) {
    val moving = rememberMotionAllowed()
    val palette = Player.colors.tuned(Prefs.colorStrength, night)
    val wave = remember { Wave(palette) }
    LaunchedEffect(palette) { wave.paint(palette, Player.direction(), moving) }
    val full = style == Style.COVER
    val cover = remember(full, night) { if (full) CoverFade(night) else null }
    LaunchedEffect(cover, Player.song.art) {
        // Entre canciones la portada puede tardar un momento: se conserva la anterior.
        if (Player.song.art == null) delay(1500)
        cover?.show(Player.song.art, moving)
    }
    // Sobre portadas claras el vidrio se oscurece, para que el texto se lea siempre.
    val art = Player.song.art
    val panelLight = remember(art, full) { if (full && art != null) SkyColors.panelLight(art.asAndroidBitmap()) else 0f }
    val panelTint by animateFloatAsState(if (full) lerp(0.36f, 0.66f, (panelLight * 1.4f).coerceAtMost(1f)) else 0.42f, tween(700), label = "vidrio")
    val time = rememberSkyTime(moving, if (night) 0.3f else 1f, if (night) 60L else 26L)
    // Con la portada de fondo solo se mueve la barra: los vidrios no se vuelven a dibujar.
    val still = remember { mutableFloatStateOf(40f) }
    val backdrop = rememberBackdrop(if (full) still else time, wave, cover)
    val colors = animatedColors(palette)
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Player.coverOn) {
        if (!Player.coverOn || !moving) return@LaunchedEffect enter.snapTo(1f)
        enter.snapTo(0f)
        enter.animateTo(1f, spring(0.85f, 130f))
    }
    var notice by remember { mutableStateOf<Notice?>(null) }
    var locked by remember { mutableStateOf(true) }
    var queue by remember { mutableStateOf<List<QueueSong>?>(null) }
    // Al apagar la pantalla o cambiar de canción, la cola no se queda abierta con datos viejos.
    LaunchedEffect(Player.coverOn) { queue = null }
    LaunchedEffect(Player.song) { if (queue != null) queue = Player.upcoming().ifEmpty { null } }

    CompositionLocalProvider(
        LocalPaper provides if (night) Color(0xFFEADFD0) else Color.White,
        LocalClearTint provides if (full) 0.58f else 0.34f,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .sky(backdrop)
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (total < -80.dp.toPx()) actions.leave() },
                    ) { _, amount -> total += amount }
                },
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = LocalCameraSpace.current)
                    .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 4.dp),
                verticalArrangement = if (full) Arrangement.Top else Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val toggleQueue = {
                    val open = {
                        val songs = Player.upcoming()
                        if (songs.isEmpty()) notice = Notice("Cola vacía") else queue = songs
                    }
                    when {
                        queue != null -> queue = null
                        locked && !Prefs.queueWhileLocked -> actions.whenUnlocked(open)
                        else -> open()
                    }
                }
                Box(Modifier.fillMaxWidth().height(32.dp)) {
                    Box(Modifier.align(Alignment.Center)) {
                        LockStatus(backdrop, colors, notice) { locked = it; if (it && !Prefs.queueWhileLocked) queue = null }
                    }
                    Row(Modifier.align(Alignment.CenterStart), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canChooseOutput) TopButton(
                            "Elegir dónde suena", false, backdrop, colors,
                            { actions.openOutput { notice = Notice("No disponible") } },
                        ) { outputIcon(it) }
                        if (Player.canSwitch) TopButton(
                            "Cambiar de app de música", false, backdrop, colors,
                            { Player.switchApp()?.let { queue = null; notice = Notice(it) } },
                        ) { switchIcon(it) }
                    }
                    if (Player.hasQueue) Box(Modifier.align(Alignment.CenterEnd)) {
                        val open = queue != null
                        TopButton(if (open) "Cerrar la cola" else "Ver la cola", open, backdrop, colors, toggleQueue) { queueIcon(it) }
                    }
                }
                if (full) CoverArea(actions.openApp, Modifier.weight(1f).fillMaxWidth())
                Box(
                    Modifier
                        .graphicsLayer {
                            translationY = (1f - enter.value) * 14.dp.toPx()
                            scaleX = lerp(0.98f, 1f, enter.value)
                            scaleY = lerp(0.98f, 1f, enter.value)
                        }
                        .fillMaxWidth(),
                ) {
                    // En el estilo Portada el vidrio solo aparece detrás de la cola.
                    androidx.compose.animation.AnimatedVisibility(!full || queue != null, Modifier.matchParentSize(), enter = fadeIn(tween(220)), exit = fadeOut(tween(220))) {
                        Box(
                            Modifier.fillMaxSize().glass(
                                backdrop, 28.dp, { colors().deep.copy(alpha = panelTint) }, colors, blur = 12.dp, gloss = if (night) 0.03f else 0.08f,
                            ),
                        )
                    }
                    val side by animateDpAsState(if (full && queue == null) 6.dp else 16.dp, spring(0.9f, 300f), label = "margen")
                    val height by animateDpAsState(
                        if (full && queue == null) COVER_CARD_HEIGHT.dp else CARD_HEIGHT.dp, spring(0.9f, 300f), label = "alto",
                    )
                    AnimatedContent(
                        queue != null,
                        Modifier.padding(start = side, end = side, top = if (full) 4.dp else 16.dp, bottom = if (full) 4.dp else 12.dp).height(height),
                        transitionSpec = { fadeIn(tween(260, 90)) togetherWith fadeOut(tween(120)) }, label = "cola",
                    ) { showQueue ->
                        if (showQueue) QueueList(queue.orEmpty()) { queue = null }
                        else SongCard(moving, style, time, toggleQueue, actions.openApp)
                    }
                }
                if (full) Spacer(Modifier.height(4.dp))
                Controls(backdrop, colors, night)
            }
        }
    }
}

@Composable
private fun Controls(backdrop: Backdrop, colors: () -> SkyColors, night: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        val clear = { colors().deep.copy(alpha = 0.46f) }
        if (Player.speech) JumpButton(-15, colors) else AppActionButton(Player.leftAction, colors)
        GlassButton("Anterior", 58.dp, backdrop, colors, clear, { Player.skip(-1) }) { skipIcon(forward = false, it) }
        val playing by animateFloatAsState(if (Player.playing) 1f else 0f, spring(0.7f, 420f), label = "icono")
        val light = {
            if (night) lerp(Color(0xFFD8C4AA), colors().glow, 0.15f).copy(alpha = 0.72f)
            else lerp(Color.White, colors().glow, 0.22f).copy(alpha = 0.86f)
        }
        GlassButton(if (Player.playing) "Pausar" else "Reproducir", 76.dp, backdrop, colors, light, Player::togglePlay) {
            playPauseIcon(playing.coerceIn(0f, 1f), Ink)
        }
        GlassButton("Siguiente", 58.dp, backdrop, colors, clear, { Player.skip(1) }) { skipIcon(forward = true, it) }
        if (Player.speech) JumpButton(30, colors) else AppActionButton(Player.rightAction, colors)
    }
}

// --- Movimiento ---

/** Respeta el ahorro de batería y el ajuste de quitar animaciones. */
@Composable
private fun rememberMotionAllowed(): Boolean {
    val power = LocalContext.current.getSystemService(PowerManager::class.java)
    return remember(Player.coverOn) { ValueAnimator.areAnimatorsEnabled() && !power.isPowerSaveMode }
}

/** Avanza a unos 30 cuadros por segundo (menos de noche), solo con la pantalla encendida y música sonando. */
@Composable
private fun rememberSkyTime(moving: Boolean, pace: Float, pauseMs: Long): State<Float> {
    val time = remember { mutableFloatStateOf(40f) }
    val owner = LocalLifecycleOwner.current
    val running = moving && Player.coverOn && Player.playing
    val speed = remember { Animatable(0f) }
    LaunchedEffect(running, pace) { speed.animateTo(if (running) pace else 0f, tween(1200)) }
    LaunchedEffect(moving && Player.coverOn, Player.playing, pauseMs, owner) {
        if (!moving || !Player.coverOn) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = withFrameNanos { it }
            while (Player.playing || speed.value > 0f) {
                delay(pauseMs)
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
    fun fade(color: Color) = animateColorAsState(color, tween(WAVE_MS), label = "color")
    val top = fade(target.top)
    val horizon = fade(target.horizon)
    val leaf = fade(target.leaf)
    val glow = fade(target.glow)
    val deep = fade(target.deep)
    return remember {
        { SkyColors(top.value, horizon.value, leaf.value, glow.value, deep.value) }
    }
}
