package app.burbuja

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.Display
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Android mantiene vivo este servicio mientras tenga acceso a notificaciones.
 * No implementa onNotificationPosted: las notificaciones no se leen.
 */
class MusicService : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private val displays by lazy { getSystemService(DisplayManager::class.java) }
    private val sessions by lazy { getSystemService(MediaSessionManager::class.java) }
    private var controllers = emptyMap<MediaController, MediaController.Callback>()
    private var current: MediaController? = null
    private var pausedSince: Long? = null
    private var artSource: android.graphics.Bitmap? = null
    private var coverWasOn = false
    private var connected = false

    private val expire = Runnable { if (!eligible()) Player.close("5 minutos en pausa") }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { watch(it.orEmpty()) }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            log("evento ${intent.action?.substringAfterLast('.')} | ${describeDisplays()}")
            checkDisplays()
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) = checkDisplays()
        override fun onDisplayRemoved(id: Int) = checkDisplays()
        override fun onDisplayChanged(id: Int) = checkDisplays()
    }

    override fun onListenerConnected() {
        if (connected) return
        connected = true
        log("servicio conectado | ${describeDisplays()}")
        val me = ComponentName(this, MusicService::class.java)
        sessions.addOnActiveSessionsChangedListener(sessionsListener, me, handler)
        watch(sessions.getActiveSessions(me))
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }, RECEIVER_NOT_EXPORTED)
        displays.registerDisplayListener(displayListener, handler)
        coverWasOn = coverDisplay()?.state == Display.STATE_ON
        Player.coverOn = coverWasOn
    }

    override fun onListenerDisconnected() = stopWatching()

    override fun onDestroy() {
        stopWatching()
        super.onDestroy()
    }

    private fun stopWatching() {
        if (!connected) return
        connected = false
        log("servicio desconectado")
        unregisterReceiver(screenReceiver)
        displays.unregisterDisplayListener(displayListener)
        sessions.removeOnActiveSessionsChangedListener(sessionsListener)
        controllers.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        controllers = emptyMap()
        handler.removeCallbacksAndMessages(null)
        Player.close("servicio desconectado")
    }

    // --- Música ---

    private fun watch(active: List<MediaController>) {
        controllers.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        controllers = active.associateWith {
            object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
                override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
            }.also { callback -> it.registerCallback(callback, handler) }
        }
        refresh()
    }

    private fun refresh() {
        if (Player.previewing) return
        val list = controllers.keys
        val next = list.firstOrNull { it.isPlaying() }
            ?: list.firstOrNull { it.sessionToken == current?.sessionToken }
            ?: list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
        val playing = next?.isPlaying() == true
        val sameSession = next != null && next.sessionToken == current?.sessionToken

        handler.removeCallbacks(expire)
        if (playing || next == null) {
            pausedSince = null
        } else {
            if (!sameSession || pausedSince == null) {
                // Si la pausa la vimos ocurrir, cuenta desde ahora; si no, desde lo que diga la app.
                pausedSince = if (sameSession && Player.playing) SystemClock.elapsedRealtime()
                else next.playbackState?.lastPositionUpdateTime ?: 0L
            }
            val left = pausedSince!! + PAUSE_LIMIT_MS - SystemClock.elapsedRealtime()
            handler.postDelayed(expire, left.coerceAtLeast(0) + 50)
        }
        if (Player.playing != playing || !sameSession) {
            log("música: app=${next?.packageName} sonando=$playing")
        }
        current = next
        Player.playing = playing
        Player.title = next?.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        Player.artist = next?.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        Player.controller = next
        Player.playback = next?.playbackState
        Player.durationMs = next?.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val bitmap = next?.metadata?.run {
            getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        }
        if (bitmap !== artSource) {
            artSource = bitmap
            Player.art = bitmap?.asImageBitmap()
            Player.colors = bitmap?.let(SkyColors::from) ?: SkyColors()
        }
        if (next == null) Player.close("ya no hay música")
    }

    private fun MediaController.isPlaying() = when (playbackState?.state) {
        PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING,
        PlaybackState.STATE_SKIPPING_TO_NEXT, PlaybackState.STATE_SKIPPING_TO_PREVIOUS -> true
        else -> false
    }

    private fun eligible(): Boolean {
        if (current == null) return false
        val since = pausedSince ?: return true
        return SystemClock.elapsedRealtime() - since < PAUSE_LIMIT_MS
    }

    // --- Pantallas ---

    /** En los Flip la pantalla externa es otra pantalla integrada, con ID 1. */
    private fun coverDisplay(): Display? = displays.getDisplay(1)

    private fun innerIsOn() = displays.getDisplay(Display.DEFAULT_DISPLAY)?.state == Display.STATE_ON

    private fun checkDisplays() {
        val cover = coverDisplay()
        val coverOn = cover?.state == Display.STATE_ON
        // Al abrir el teléfono, Android retira la pantalla externa de la lista.
        if (cover == null || innerIsOn()) Player.close("teléfono abierto")
        if (coverOn != coverWasOn) {
            coverWasOn = coverOn
            Player.coverOn = coverOn
            log("pantalla externa ${if (coverOn) "encendida" else "apagada"} | ${describeDisplays()}")
            if (coverOn && !innerIsOn()) show()
        }
    }

    private fun show() {
        refresh()
        if (!eligible()) {
            Player.close("sin música reciente")
            return log("no se abre: sin música reciente")
        }
        val cover = coverDisplay() ?: return
        log("intento abrir en pantalla ${cover.displayId} | superposición=${Settings.canDrawOverlays(this)}")
        try {
            startActivity(
                Intent(this, PlayerActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
                ActivityOptions.makeBasic().setLaunchDisplayId(cover.displayId).toBundle(),
            )
        } catch (e: RuntimeException) {
            log("RECHAZADO: ${e.javaClass.simpleName}: ${e.message}")
        }
        handler.postDelayed({
            val shown = Player.activity
            log(if (shown?.visible == true) "OK: visible en pantalla ${shown.display?.displayId}"
                else "NO VISIBLE después de 1,5 s")
        }, 1500)
    }

    private fun describeDisplays() = displays.displays.joinToString { "id${it.displayId}=${stateName(it.state)}" }

    private fun stateName(state: Int) = when (state) {
        Display.STATE_ON -> "ON"
        Display.STATE_OFF -> "OFF"
        Display.STATE_DOZE, Display.STATE_DOZE_SUSPEND -> "DOZE"
        else -> "$state"
    }
}
