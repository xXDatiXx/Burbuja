package app.burbuja

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** Preferencias del usuario. Es lo único que la app guarda en disco. */
object Prefs {
    private var store: SharedPreferences? = null

    var pauseMinutes by mutableIntStateOf(5)
        private set
    /** 0,5 = suave, 1 = normal, 1,35 = intenso */
    var colorStrength by mutableFloatStateOf(1f)
        private set
    var bubbles by mutableIntStateOf(MAX_BUBBLES)
        private set
    var queueWhileLocked by mutableStateOf(false)
        private set
    var ignoredApps by mutableStateOf(emptySet<String>())
        private set

    fun load(context: Context) {
        if (store != null) return
        val prefs = context.applicationContext.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
        store = prefs
        pauseMinutes = prefs.getInt("pausa", pauseMinutes)
        colorStrength = prefs.getFloat("color", colorStrength)
        bubbles = prefs.getInt("burbujas", bubbles)
        queueWhileLocked = prefs.getBoolean("cola_bloqueado", queueWhileLocked)
        ignoredApps = prefs.getStringSet("apps_ignoradas", null)?.toSet() ?: ignoredApps
    }

    fun savePause(minutes: Int) { pauseMinutes = minutes; store?.edit { putInt("pausa", minutes) } }
    fun saveColor(strength: Float) { colorStrength = strength; store?.edit { putFloat("color", strength) } }
    fun saveBubbles(count: Int) { bubbles = count; store?.edit { putInt("burbujas", count) } }
    fun saveQueueWhileLocked(on: Boolean) { queueWhileLocked = on; store?.edit { putBoolean("cola_bloqueado", on) } }
    fun saveIgnored(app: String, ignored: Boolean) {
        ignoredApps = if (ignored) ignoredApps + app else ignoredApps - app
        store?.edit { putStringSet("apps_ignoradas", ignoredApps) }
    }
}

const val MAX_BUBBLES = 7
