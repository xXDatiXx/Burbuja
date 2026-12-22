package app.burbuja

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.asImageBitmap

/** Datos falsos para revisar el diseño: adb shell am start --display 1 -n app.burbuja/.PreviewActivity --ez night true */
class PreviewActivity : ComponentActivity() {
    private val songs = listOf(
        Triple("Tarde naranja", 0xFFE85D04, 0xFFFFB703), Triple("Azul y coral", 0xFF0077B6, 0xFFEF476F),
        Triple("Un título larguísimo para comprobar que nada se desborda", 0xFF2D6A4F, 0xFF95D5B2),
        Triple("Portada blanca", 0xFFFFFFFF, 0xFFFFFFFF),
    )
    private var index = 0
    private var mine: Player.Preview? = null
    private var restore = {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Prefs.load(this)
        window.insetsController?.hide(WindowInsets.Type.systemBars())
        mine = Player.Preview(::skip, List(12) { QueueSong(it.toLong(), "Canción ${it + 1}", "Artista de prueba") })
        Player.preview = mine
        if (intent.getBooleanExtra("unlocked", false)) window.decorView.postDelayed({ mine?.unlocked = true }, 1200)
        index = intent.getIntExtra("song", 0)
        Player.playing = !intent.getBooleanExtra("paused", false)
        Player.durationMs = 214_000
        Player.coverOn = true
        Player.hasQueue = true
        show()
        Player.speech = intent.getBooleanExtra("podcast", false)
        if (Player.speech) Player.durationMs = 3_480_000
        Player.canSwitch = intent.getBooleanExtra("varias", false)
        val realSwitch = Player.switchApp
        restore = { Player.switchApp = realSwitch }
        Player.switchApp = { skip(1); "Otra app" }
        val actions = PlayerActions(
            leave = ::finish, openApp = { log("prueba: abrir app") }, openOutput = { log("prueba: salida"); it() },
            whenUnlocked = { mine?.unlocked = true; it() },
        )
        val style = Style.entries[intent.getIntExtra("estilo", 0)]
        val night = intent.getBooleanExtra("night", false)
        setContent { CoverFrame { PlayerScreen(actions, night, style) } }
        window.decorView.postDelayed(::finish, 60_000)
    }

    private fun skip(direction: Int) {
        log("prueba: cambio $direction")
        index = (index + direction + songs.size) % songs.size
        window.decorView.postDelayed(::show, 120)
    }

    private fun show() {
        val (title, a, b) = songs[index]
        val art = cover(a.toInt(), b.toInt())
        Player.colors = SkyColors.from(art)
        Player.song = Song(title, "Artista de prueba", art.asImageBitmap())
        Player.playback = PlaybackState.Builder().setActions(PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_SET_PLAYBACK_SPEED)
            .setState(PlaybackState.STATE_PLAYING, 96_000, 1f, SystemClock.elapsedRealtime()).build()
    }

    override fun onDestroy() {
        if (Player.preview === mine) Player.preview = null
        restore()
        super.onDestroy()
    }

    private fun cover(a: Int, b: Int) = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888).also {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 300f, 300f, a, b, Shader.TileMode.CLAMP)
        Canvas(it).run {
            drawPaint(paint)
            paint.shader = null
            paint.color = 0x55FFFFFF
            drawCircle(190f, 180f, 80f, paint)
        }
    }
}
