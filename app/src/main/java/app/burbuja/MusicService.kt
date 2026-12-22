package app.burbuja

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.Display
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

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
    /** App elegida a mano cuando hay varias. */
    private var chosen: MediaSession.Token? = null
    private var justChosen = false
    private var soundingBefore = emptySet<MediaSession.Token>()
    private var artSource: android.graphics.Bitmap? = null
    private var actionsKey = ""
    private val pauseLimitMs get() = Prefs.pauseMinutes * 60_000L
    private var coverWasOn = false
    private var connected = false

    private val expire = Runnable {
        dropPausedChoice()
        if (!eligible()) Player.close("límite de pausa")
    }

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
        Prefs.load(this)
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
        Player.switchApp = ::switchApp
        coverWasOn = coverDisplay()?.state == Display.STATE_ON
        Player.coverOn = coverWasOn
    }

    override fun onListenerDisconnected() {
        stopWatching()
        requestRebind(ComponentName(this, MusicService::class.java))
    }

    override fun onDestroy() {
        stopWatching()
        super.onDestroy()
    }

    private fun stopWatching() {
        if (!connected) return
        connected = false
        log("servicio desconectado")
        Player.switchApp = { null }
        unregisterReceiver(screenReceiver)
        displays.unregisterDisplayListener(displayListener)
        sessions.removeOnActiveSessionsChangedListener(sessionsListener)
        controllers.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        controllers = emptyMap()
        handler.removeCallbacksAndMessages(null)
        // Android a veces reconecta enseguida: solo se cierra si no vuelve.
        handler.postDelayed({ if (!connected) Player.close("servicio desconectado") }, 3000)
    }

    // --- Música ---

    private fun watch(active: List<MediaController>) {
        controllers.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        controllers = active.associateWith {
            object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
                override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
                override fun onQueueChanged(queue: MutableList<MediaSession.QueueItem>?) = refresh()
            }.also { callback -> it.registerCallback(callback, handler) }
        }
        refresh()
    }

    private fun refresh() {
        if (Player.preview != null) return
        val list = controllers.keys.filter { it.packageName !in Prefs.ignoredApps && it.packageName != TELECOM }
        val sounding = list.filter { it.isPlaying() }.map { it.sessionToken }.toSet()
        if (chosen?.let { keepsChoice(it, soundingBefore, sounding) } == false) chosen = null
        soundingBefore = sounding
        val byToken = list.associateBy { it.sessionToken }
        val next = pickPlayer(
            byToken.keys.toList(), chosen, current?.sessionToken,
            playing = { it in sounding }, paused = { byToken[it]?.isPaused() == true },
        )?.let(byToken::get)
        Player.canSwitch = switchable().size > 1
        val playing = next?.isPlaying() == true
        val sameSession = next != null && next.sessionToken == current?.sessionToken

        handler.removeCallbacks(expire)
        if (playing || next == null) {
            pausedSince = null
        } else {
            if (!sameSession || pausedSince == null) {
                // Si la pausa la vimos ocurrir, cuenta desde ahora; si no, desde lo que diga la app.
                pausedSince = if (justChosen || (sameSession && Player.playing)) SystemClock.elapsedRealtime()
                else next.playbackState?.lastPositionUpdateTime ?: 0L
            }
            val left = pausedSince!! + pauseLimitMs - SystemClock.elapsedRealtime()
            handler.postDelayed(expire, left.coerceAtLeast(0) + 50)
        }
        justChosen = false
        if (Player.playing != playing || !sameSession) {
            log("música: app=${next?.packageName} sonando=$playing")
        }
        current = next
        Player.playing = playing
        Player.controller = next
        Player.hasQueue = !next?.queue.isNullOrEmpty()
        Player.playback = next?.playbackState
        Player.durationMs = next?.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val bitmap = next?.metadata?.run {
            getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        }
        if (bitmap !== artSource) {
            artSource = bitmap
            Player.colors = bitmap?.let(SkyColors::from) ?: SkyColors()
        }
        Player.song = Song(
            next?.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            next?.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            if (bitmap === shownArt?.first) shownArt?.second else bitmap?.asImageBitmap().also { shownArt = bitmap to it },
        )
        refreshActions(next)
        Player.speech = Prefs.speechControls && looksLikeSpeech(
            Player.durationMs, Player.canSeek(), next?.playbackState?.customActions.orEmpty().map { "${it.action} ${it.name}" },
        )
        if (next == null) Player.close("ya no hay música")
    }

    // --- Varias apps de música a la vez ---

    private fun switchable() = controllers.keys.filter {
        it.packageName !in Prefs.ignoredApps && it.packageName != TELECOM && (it.isPlaying() || it.isPaused()) &&
            !it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrEmpty()
    }

    private fun switchApp(): String? {
        val options = switchable()
        val token = nextPlayer(options.map { it.sessionToken }, current?.sessionToken) ?: return null
        val app = options.first { it.sessionToken == token }.packageName
        chosen = token
        justChosen = true
        refresh()
        return runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(app, 0)).toString() }.getOrDefault("Otra app")
    }

    /** Si la app elegida se quedó en pausa, vuelve a mandar la que suena. */
    private fun dropPausedChoice() {
        if (chosen == null || current?.isPlaying() == true) return
        chosen = null
        refresh()
    }

    private var shownArt: Pair<android.graphics.Bitmap?, androidx.compose.ui.graphics.ImageBitmap?>? = null

    /** Coloca a la izquierda el orden de reproducción y a la derecha "me gusta", si la app los ofrece. */
    private fun refreshActions(from: MediaController?) {
        val offered = from?.playbackState?.customActions.orEmpty()
        val key = offered.joinToString(prefix = from?.packageName.orEmpty()) { "${it.action}/${it.icon}" }
        if (key == actionsKey) return
        actionsKey = key
        fun find(words: Regex) = offered.firstOrNull { words.containsMatchIn("${it.action} ${it.name}") }
        val like = find(Regex("like|collection|favou?rite|heart|thumb|save|love", RegexOption.IGNORE_CASE))
        val order = find(Regex("shuffle|aleatori", RegexOption.IGNORE_CASE)) ?: find(Regex("repeat|repetir", RegexOption.IGNORE_CASE))
        fun load(action: PlaybackState.CustomAction?): AppAction? {
            val icon = action?.let {
                runCatching { Icon.createWithResource(from!!.packageName, it.icon).loadDrawable(this)?.toBitmap(96, 96) }.getOrNull()
            } ?: return null
            return AppAction(action, action.name.toString(), icon.asImageBitmap())
        }
        Player.speedAction = find(SPEED_ACTION)
        Player.leftAction = load(order)
        Player.rightAction = load(like)
        log("acciones de la app: ofrecidas=${offered.size} aleatorio=${Player.leftAction != null} gusta=${Player.rightAction != null}")
    }

    private fun MediaController.isPlaying() = when (playbackState?.state) {
        PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING,
        PlaybackState.STATE_SKIPPING_TO_NEXT, PlaybackState.STATE_SKIPPING_TO_PREVIOUS -> true
        else -> false
    }

    private fun MediaController.isPaused() = playbackState?.state == PlaybackState.STATE_PAUSED

    private fun eligible(): Boolean {
        if (current == null) return false
        val since = pausedSince ?: return true
        return SystemClock.elapsedRealtime() - since < pauseLimitMs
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
        dropPausedChoice()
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

    private companion object { const val TELECOM = "com.android.server.telecom" }
}
