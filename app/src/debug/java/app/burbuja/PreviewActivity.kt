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

/** adb shell am start --display 1 -n app.burbuja/.PreviewActivity --es a FFE85D04 --es b FF3A0CA3 */
class PreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.insetsController?.hide(WindowInsets.Type.systemBars())
        val a = intent.getStringExtra("a")
        val b = intent.getStringExtra("b") ?: a
        val art = a?.let { cover(it.toLong(16).toInt(), b!!.toLong(16).toInt()) }
        val playing = !intent.getBooleanExtra("paused", false)
        Player.previewing = true
        Player.previewUnlocked = false
        if (intent.getBooleanExtra("unlocked", false)) {
            window.decorView.postDelayed({ Player.previewUnlocked = true }, 2500)
        }
        Player.controller = null
        Player.title = intent.getStringExtra("title") ?: "Canción de prueba"
        Player.artist = intent.getStringExtra("artist") ?: "Artista de prueba"
        Player.art = art?.asImageBitmap()
        Player.colors = art?.let(SkyColors::from) ?: SkyColors()
        Player.durationMs = 214_000
        Player.playing = playing
        Player.playback = PlaybackState.Builder().setActions(PlaybackState.ACTION_SEEK_TO).setState(
            if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
            96_000, 1f, SystemClock.elapsedRealtime(),
        ).build()
        Player.coverOn = true
        setContent { PlayerScreen(onSwipeUp = ::finish) }
        window.decorView.postDelayed(::finish, 60_000)
    }

    override fun onDestroy() {
        Player.previewing = false
        Player.previewUnlocked = false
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
