package app.burbuja

import android.app.KeyguardManager
import android.content.res.Configuration
import android.os.Bundle
import android.view.Display
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class PlayerActivity : ComponentActivity() {
    var visible = false
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Player.activity = this
        log("reproductor creado en pantalla ${display?.displayId}")
        enableEdgeToEdge()
        window.insetsController?.run {
            hide(WindowInsets.Type.systemBars())
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent { CoverFrame { PlayerScreen(onSwipeUp = ::unlock) } }
    }

    /** Al abrir el teléfono, Android intenta pasar el reproductor a la pantalla interna. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        closeIfInner()
    }

    private fun closeIfInner() {
        if (display?.displayId != Display.DEFAULT_DISPLAY || isFinishing) return
        window.decorView.alpha = 0f
        log("cerrar: movido a la pantalla interna")
        finishAndRemoveTask()
    }

    override fun onStart() { super.onStart(); visible = true; log("reproductor visible"); closeIfInner() }
    override fun onStop() { visible = false; log("reproductor oculto"); super.onStop() }

    override fun onDestroy() {
        if (Player.activity === this) Player.activity = null
        super.onDestroy()
    }

    /** El desbloqueo lo hace siempre Android; aquí solo se le pide que lo muestre. */
    private fun unlock() {
        val keyguard = getSystemService(KeyguardManager::class.java)
        log("deslizar: bloqueado=${keyguard.isKeyguardLocked}")
        if (!keyguard.isKeyguardLocked) return finishAndRemoveTask()
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() { log("desbloqueado por Android"); finishAndRemoveTask() }
            override fun onDismissCancelled() = log("desbloqueo cancelado")
            override fun onDismissError() = log("desbloqueo no disponible aquí")
        })
    }
}
