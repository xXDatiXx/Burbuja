package app.burbuja

import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap

const val TAG = "Burbuja"
const val PAUSE_LIMIT_MS = 5 * 60_000L

/** Estado compartido en memoria; nunca se guarda en disco. */
object Player {
    var title by mutableStateOf("")
    var artist by mutableStateOf("")
    var playing by mutableStateOf(false)
    var art by mutableStateOf<ImageBitmap?>(null)
    var colors by mutableStateOf(SkyColors())
    var coverOn by mutableStateOf(false)
    var durationMs by mutableStateOf(0L)
    var playback by mutableStateOf<PlaybackState?>(null)
    var controller: MediaController? = null
    /** Solo lo activa la vista de prueba de la versión debug. */
    var previewing = false
    var previewUnlocked = false
    var activity: PlayerActivity? = null

    /** La app de música solo avisa de los cambios; entre avisos la posición se calcula. */
    fun positionMs(): Long {
        val state = playback ?: return 0
        val moving = state.state == PlaybackState.STATE_PLAYING
        val extra = if (moving) (SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed else 0f
        val position = (state.position + extra.toLong()).coerceAtLeast(0)
        return if (durationMs > 0) position.coerceAtMost(durationMs) else position
    }

    fun togglePlay() { controller?.transportControls?.run { if (playing) pause() else play() } }
    /** Algunas apps, o la radio en directo, no permiten mover la canción. */
    fun canSeek(): Boolean =
        durationMs > 0 && (previewing || ((playback?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO) != 0L)

    fun seekTo(ms: Long) {
        val state = playback ?: return
        controller?.transportControls?.seekTo(ms)
        // Se refleja al instante; la app de música lo confirma o corrige enseguida.
        playback = PlaybackState.Builder(state)
            .setState(state.state, ms, state.playbackSpeed, SystemClock.elapsedRealtime()).build()
    }

    fun next() { controller?.transportControls?.skipToNext() }
    fun previous() { controller?.transportControls?.skipToPrevious() }

    fun close(reason: String) {
        activity?.let { log("cerrar: $reason"); it.finishAndRemoveTask() }
    }
}

/** Registro para diagnosticar; nunca incluye títulos ni notificaciones. */
fun log(message: String) { Log.i(TAG, message) }
