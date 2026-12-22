package app.burbuja

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

enum class Style(val label: String) { CLASSIC("Clásico"), COVER("Portada"), VINYL("Vinilo") }

/** Preferencias del usuario. Es lo único que la app guarda en disco. */
object Prefs {
    private var store: SharedPreferences? = null

    var style by mutableStateOf(Style.CLASSIC)
        private set
    var pauseMinutes by mutableIntStateOf(5)
        private set
    /** 0,5 = suave, 1 = normal, 1,35 = intenso */
    var colorStrength by mutableFloatStateOf(1f)
        private set
    var bubbles by mutableIntStateOf(MAX_BUBBLES)
        private set
    var queueWhileLocked by mutableStateOf(false)
        private set
    /** Saltos de 15 y 30 segundos en audios largos. */
    var speechControls by mutableStateOf(true)
        private set
    var ignoredApps by mutableStateOf(emptySet<String>())
        private set

    fun load(context: Context) {
        if (store != null) return
        val prefs = context.applicationContext.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
        store = prefs
        style = Style.entries.getOrElse(prefs.getInt("estilo", 0)) { Style.CLASSIC }
        pauseMinutes = prefs.getInt("pausa", pauseMinutes)
        colorStrength = prefs.getFloat("color", colorStrength)
        bubbles = prefs.getInt("burbujas", bubbles)
        queueWhileLocked = prefs.getBoolean("cola_bloqueado", queueWhileLocked)
        speechControls = prefs.getBoolean("podcast", speechControls)
        ignoredApps = prefs.getStringSet("apps_ignoradas", null)?.toSet() ?: ignoredApps
    }

    fun saveStyle(next: Style) { style = next; store?.edit { putInt("estilo", next.ordinal) } }
    fun savePause(minutes: Int) { pauseMinutes = minutes; store?.edit { putInt("pausa", minutes) } }
    fun saveColor(strength: Float) { colorStrength = strength; store?.edit { putFloat("color", strength) } }
    fun saveBubbles(count: Int) { bubbles = count; store?.edit { putInt("burbujas", count) } }
    fun saveQueueWhileLocked(on: Boolean) { queueWhileLocked = on; store?.edit { putBoolean("cola_bloqueado", on) } }
    fun saveSpeechControls(on: Boolean) { speechControls = on; store?.edit { putBoolean("podcast", on) } }
    fun saveIgnored(app: String, ignored: Boolean) {
        ignoredApps = if (ignored) ignoredApps + app else ignoredApps - app
        store?.edit { putStringSet("apps_ignoradas", ignoredApps) }
    }
}

const val MAX_BUBBLES = 7
