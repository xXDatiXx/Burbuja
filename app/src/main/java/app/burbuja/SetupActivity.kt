package app.burbuja

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri

private class MusicApp(val id: String, val name: String, val icon: ImageBitmap)

class SetupActivity : ComponentActivity() {
    private var musicAccess by mutableStateOf(false)
    private var overlayAccess by mutableStateOf(false)
    private var apps by mutableStateOf(emptyList<MusicApp>())
    private val listener by lazy { ComponentName(this, MusicService::class.java) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Prefs.load(this)
        apps = musicApps()
        setContent {
            val dark = isSystemInDarkTheme()
            val scheme = if (dark) darkColorScheme(
                primary = Color(0xFF9CD3EA), onPrimary = Color(0xFF06263A), secondaryContainer = Color(0xFF1D4A63),
                onSecondaryContainer = Color(0xFFD5EEF9), background = Color(0xFF081A2A), surface = Color(0xFF081A2A),
                onSurface = Color(0xFFEAF3F8), onSurfaceVariant = Color(0xFFB2C6D2),
            ) else lightColorScheme(
                primary = Color(0xFF1B5F83), secondaryContainer = Color(0xFFCDE8F5), onSecondaryContainer = Color(0xFF06263A),
                background = Color(0xFFF4F9FB), surface = Color(0xFFF4F9FB), onSurface = Color(0xFF0B2036), onSurfaceVariant = Color(0xFF43596A),
            )
            MaterialTheme(scheme) { Surface(Modifier.fillMaxSize()) { Content() } }
        }
    }

    override fun onResume() {
        super.onResume()
        musicAccess = getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(listener)
        overlayAccess = Settings.canDrawOverlays(this)
    }

    @Composable
    private fun Content() = Column(
        Modifier.verticalScroll(rememberScrollState()).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Text("Burbuja", style = text(32, 600))
        if (!musicAccess) Permission(
            "Acceso a notificaciones", "Permite saber qué música suena y controlarla. Tus notificaciones no se leen ni se guardan.",
        ) {
            startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString()),
            )
        }
        if (!overlayAccess) Permission(
            "Aparecer encima", "Permite abrir el reproductor al encender la pantalla externa.",
        ) { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri())) }
        if (musicAccess && overlayAccess) {
            Text("Todo listo. Pon música, cierra el teléfono y enciende la pantalla externa.", style = text(16, 400), color = muted())
        }

        Choice("Estilo", Style.entries.map { it to it.label }, Prefs.style, Prefs::saveStyle)
        Choice("Seguir visible en pausa", listOf(1 to "1 min", 5 to "5 min", 15 to "15 min", 30 to "30 min"), Prefs.pauseMinutes, Prefs::savePause)
        Choice("Color de la portada", listOf(0.5f to "Suave", 1f to "Normal", 1.35f to "Intenso"), Prefs.colorStrength, Prefs::saveColor)
        Choice("Burbujas", listOf(0 to "Ninguna", 3 to "Pocas", MAX_BUBBLES to "Todas"), Prefs.bubbles, Prefs::saveBubbles)
        Toggle(
            "Ver la cola sin desbloquear", "Cualquiera con tu teléfono podría ver las próximas canciones.",
            Prefs.queueWhileLocked, null, Prefs::saveQueueWhileLocked,
        )
        Toggle(
            "Controles de pódcast", "En audios largos, los botones de los lados saltan 15 y 30 segundos.",
            Prefs.speechControls, null, Prefs::saveSpeechControls,
        )
        if (apps.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Apps que abren el reproductor", style = text(18, 600))
            apps.forEach { app ->
                Toggle(app.name, null, app.id !in Prefs.ignoredApps, app.icon) { Prefs.saveIgnored(app.id, !it) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Gestos", style = text(18, 600))
            listOf(
                "Desliza la canción a los lados para cambiarla.",
                "Toca la portada para abrir la app de música. Dos toques: pausar.",
                "Toca la bocina para elegir dónde suena.",
                "Si hay dos apps de música abiertas, las flechas cambian entre ellas.",
                "Mantén pulsada la canción y mueve el dedo para el volumen.",
                "Toca el botón de lista o el título para ver la cola.",
                "Desliza hacia arriba para desbloquear.",
            ).forEach { Text(it, style = text(16, 400), color = muted()) }
        }
        Text("El modo noche sigue el modo oscuro del teléfono.", style = text(16, 400), color = muted())
    }

    @Composable
    private fun muted() = MaterialTheme.colorScheme.onSurfaceVariant

    private fun text(size: Int, weight: Int) =
        TextStyle(fontFamily = Hanken, fontSize = size.sp, lineHeight = (size * 1.35f).sp, fontWeight = FontWeight(weight))

    @Composable
    private fun Permission(title: String, reason: String, onClick: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = text(18, 600))
        Text(reason, style = text(16, 400), color = muted())
        Button(onClick) { Text("Activar permiso", style = text(16, 500)) }
    }

    @Composable
    private fun <T> Choice(title: String, options: List<Pair<T, String>>, current: T, onPick: (T) -> Unit) =
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = text(18, 600))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, (value, label) ->
                    SegmentedButton(
                        value == current, { onPick(value) }, SegmentedButtonDefaults.itemShape(index, options.size), icon = {},
                    ) { Text(label, style = text(15, 500), maxLines = 1) }
                }
            }
        }

    @Composable
    private fun Toggle(title: String, detail: String?, on: Boolean, icon: ImageBitmap?, onChange: (Boolean) -> Unit) = Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (icon != null) Image(icon, null, Modifier.size(32.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = if (icon == null) text(18, 600) else text(16, 500))
            if (detail != null) Text(detail, style = text(15, 400), color = muted())
        }
        Switch(on, null)
    }

    private fun musicApps(): List<MusicApp> =
        listOf("android.media.browse.MediaBrowserService", "androidx.media3.session.MediaSessionService")
            .flatMap { packageManager.queryIntentServices(Intent(it), 0) }
            .map { it.serviceInfo.applicationInfo }
            .distinctBy { it.packageName }
            // Solo apps con icono en el cajón: evita servicios internos del sistema.
            .filter { packageManager.getLaunchIntentForPackage(it.packageName) != null }
            .map { MusicApp(it.packageName, it.loadLabel(packageManager).toString(), it.loadIcon(packageManager).toBitmap(96, 96).asImageBitmap()) }
            .sortedBy { it.name.lowercase() }
}
