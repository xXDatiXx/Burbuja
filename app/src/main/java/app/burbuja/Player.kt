package app.burbuja

import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.roundToInt

const val TAG = "Burbuja"

data class Song(val title: String = "", val artist: String = "", val art: ImageBitmap? = null) {
    fun sameTrack(other: Song) = title == other.title && artist == other.artist
}

/** Botón que ofrece la propia app de música: aleatorio, me gusta... */
class AppAction(val source: PlaybackState.CustomAction?, val label: String, val icon: ImageBitmap)

data class QueueSong(val id: Long, val title: String, val artist: String)

/** Estado compartido en memoria; nunca se guarda en disco. */
object Player {
    var song by mutableStateOf(Song())
    var playing by mutableStateOf(false)
    var colors by mutableStateOf(SkyColors())
    var coverOn by mutableStateOf(false)
    var durationMs by mutableStateOf(0L)
    var playback by mutableStateOf<PlaybackState?>(null)
    var leftAction by mutableStateOf<AppAction?>(null)
    var rightAction by mutableStateOf<AppAction?>(null)
    /** Si la app de música comparte su cola. */
    var hasQueue by mutableStateOf(false)
    /** Pódcast o audio largo: se ofrecen saltos y velocidad. */
    var speech by mutableStateOf(false)
    var speedAction by mutableStateOf<PlaybackState.CustomAction?>(null)
    /** Si hay más de una app de música abierta. */
    var canSwitch by mutableStateOf(false)
    /** Pasa a la siguiente app y devuelve su nombre. Lo pone MusicService. */
    var switchApp: () -> String? = { null }
    var controller: MediaController? = null
    var activity: PlayerActivity? = null

    /** Solo la usa la vista de prueba de la versión debug, que no toca la música real. */
    var preview: Preview? = null

    class Preview(val skip: (Int) -> Unit, val queue: List<QueueSong>) {
        var unlocked by mutableStateOf(false)
        var volume = 0.5f
    }

    // --- Sentido del cambio: 1 = siguiente, -1 = anterior ---

    private var lastSkip = 1
    private var lastSkipAt = 0L

    /** Si nadie pulsó "anterior" hace un momento, la canción avanzó sola. */
    fun direction() = if (SystemClock.elapsedRealtime() - lastSkipAt < 3000) lastSkip else 1

    fun skip(direction: Int) {
        lastSkip = direction
        lastSkipAt = SystemClock.elapsedRealtime()
        preview?.let { return it.skip(direction) }
        controller?.transportControls?.run { if (direction > 0) skipToNext() else skipToPrevious() }
    }

    fun togglePlay() {
        if (preview != null) { playing = !playing; return }
        controller?.transportControls?.run { if (playing) pause() else play() }
    }

    fun run(action: AppAction) {
        if (preview != null) return
        action.source?.let { controller?.transportControls?.sendCustomAction(it, it.extras) }
    }

    // --- Posición ---

    /** La app de música solo avisa de los cambios; entre avisos la posición se calcula. */
    fun positionMs(): Long {
        val state = playback ?: return 0
        val moving = state.state == PlaybackState.STATE_PLAYING
        val extra = if (moving) (SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed else 0f
        val position = (state.position + extra.toLong()).coerceAtLeast(0)
        return if (durationMs > 0) position.coerceAtMost(durationMs) else position
    }

    private fun supports(action: Long) = ((playback?.actions ?: 0L) and action) != 0L

    /** Algunas apps, o la radio en directo, no permiten mover la canción. */
    fun canSeek() = durationMs > 0 && supports(PlaybackState.ACTION_SEEK_TO)

    fun seekTo(ms: Long) {
        val state = playback ?: return
        if (preview == null) controller?.transportControls?.seekTo(ms)
        // Se refleja al instante; la app de música lo confirma o corrige enseguida.
        playback = PlaybackState.Builder(state)
            .setState(state.state, ms, state.playbackSpeed, SystemClock.elapsedRealtime()).build()
    }

    fun jump(seconds: Int) = seekTo((positionMs() + seconds * 1000L).coerceIn(0, durationMs.coerceAtLeast(0)))

    fun speed() = playback?.playbackSpeed?.takeIf { it > 0f } ?: 1f
    fun canSetSpeed() = supports(PlaybackState.ACTION_SET_PLAYBACK_SPEED) || speedAction != null

    fun changeSpeed() {
        val next = nextSpeed(speed())
        if (preview != null) {
            val state = playback ?: return
            playback = PlaybackState.Builder(state).setState(state.state, positionMs(), next, SystemClock.elapsedRealtime()).build()
            return
        }
        val controls = controller?.transportControls ?: return
        if (supports(PlaybackState.ACTION_SET_PLAYBACK_SPEED)) controls.setPlaybackSpeed(next)
        else speedAction?.let { controls.sendCustomAction(it, it.extras) }
    }

    // --- Cola y volumen: se leen solo cuando se piden ---

    fun upcoming(): List<QueueSong> {
        preview?.let { return it.queue }
        val queue = controller?.queue ?: return emptyList()
        val current = queue.indexOfFirst { it.queueId == playback?.activeQueueItemId }
        return queue.drop(current + 1).take(20).map {
            QueueSong(it.queueId, it.description.title?.toString().orEmpty(), it.description.subtitle?.toString().orEmpty())
        }
    }

    fun canJump() = supports(PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM)
    fun jumpTo(id: Long) { if (preview == null) controller?.transportControls?.skipToQueueItem(id) }

    fun volume(): Float {
        preview?.let { return it.volume }
        val info = controller?.playbackInfo ?: return 0f
        return if (info.maxVolume > 0) info.currentVolume.toFloat() / info.maxVolume else 0f
    }

    /** Devuelve true cuando cambió de nivel. */
    fun setVolume(fraction: Float): Boolean {
        preview?.let { it.volume = fraction; return false }
        val target = controller ?: return false
        val info = target.playbackInfo
        val level = (fraction * info.maxVolume).roundToInt()
        if (level == info.currentVolume) return false
        target.setVolumeTo(level, 0)
        return true
    }

    fun close(reason: String) {
        activity?.let { log("cerrar: $reason"); it.finishAndRemoveTask() }
    }
}

/** Registro para diagnosticar; nunca incluye títulos ni notificaciones. */
fun log(message: String) { Log.i(TAG, message) }
