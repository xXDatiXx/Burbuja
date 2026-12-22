package app.burbuja

import android.app.ActivityOptions
import android.app.KeyguardManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class PlayerActivity : ComponentActivity() {
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private var outputOpened = false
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
        setContent { CoverFrame { PlayerScreen(PlayerActions(::leave, ::openApp, ::openOutput, ::whenUnlocked)) } }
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
    override fun onStop() { visible = false; log("reproductor oculto"); closeOutput(); super.onStop() }

    override fun onDestroy() {
        if (Player.activity === this) Player.activity = null
        super.onDestroy()
    }

    // --- Desbloqueo: lo hace siempre Android; aquí solo se le pide que lo muestre ---

    private fun leave() = askUnlock(keyguard.isKeyguardLocked) { finishAndRemoveTask() }

    /** Para lo que enseña algo más que la canción: con el teléfono bloqueado, primero se desbloquea. */
    private fun whenUnlocked(action: () -> Unit) = askUnlock(keyguard.isDeviceLocked, action)

    private fun askUnlock(needed: Boolean, action: () -> Unit) {
        log("pide desbloquear: $needed")
        if (!needed) return action()
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() { log("desbloqueado por Android"); action() }
            override fun onDismissCancelled() = log("desbloqueo cancelado")
            override fun onDismissError() = log("desbloqueo no disponible aquí")
        })
    }

    // --- Abrir la app de música ---

    private fun openApp() = askUnlock(keyguard.isKeyguardLocked) {
        val controller = Player.controller ?: return@askUnlock
        val options = ActivityOptions.makeBasic().setLaunchDisplayId(display?.displayId ?: Display.DEFAULT_DISPLAY)
        if (Build.VERSION.SDK_INT >= 36) {
            options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE)
        } else if (Build.VERSION.SDK_INT >= 34) {
            @Suppress("DEPRECATION")
            options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
        }
        val opened = runCatching { controller.sessionActivity!!.send(this, 0, null, null, null, null, options.toBundle()) }
            .recoverCatching { startActivity(packageManager.getLaunchIntentForPackage(controller.packageName)!!, options.toBundle()) }
        log("abrir app de música: ${opened.isSuccess}")
        if (opened.isSuccess) finishAndRemoveTask()
    }

    // --- Dónde suena ---

    /**
     * Android solo deja abrir su panel de salida para la música propia, y lo pone en la pantalla interna.
     * El de Samsung sí admite otra app y la pantalla externa, aunque no está documentado: puede dejar de
     * funcionar con una actualización. Si no se abre, se avisa.
     */
    private fun openOutput(onFailed: () -> Unit) = whenUnlocked {
        sendBroadcast(
            Intent("com.android.systemui.action.OPEN_MEDIA_OUTPUT").setPackage(SYSTEM_UI)
                .putExtra("extra_cp_package", Player.controller?.packageName)
                .putExtra("extra_display_id", display?.displayId ?: 1)
                .putExtra("extra_isOccluded", keyguard.isKeyguardLocked),
        )
        outputOpened = true
        window.decorView.postDelayed({
            log("panel de salida abierto: ${!hasWindowFocus()}")
            if (visible && hasWindowFocus()) onFailed()
        }, 1500)
    }

    private fun closeOutput() {
        if (outputOpened) sendBroadcast(Intent("com.android.systemui.action.CLOSE_MEDIA_OUTPUT").setPackage(SYSTEM_UI))
        outputOpened = false
    }

    private companion object { const val SYSTEM_UI = "com.android.systemui" }
}
