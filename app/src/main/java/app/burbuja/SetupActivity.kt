package app.burbuja

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class SetupActivity : ComponentActivity() {
    private var musicAccess by mutableStateOf(false)
    private var overlayAccess by mutableStateOf(false)
    private val listener by lazy { ComponentName(this, MusicService::class.java) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.safeDrawingPadding().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Burbuja: prototipo", style = MaterialTheme.typography.headlineSmall)
                        Text("${mark(musicAccess)} Acceso a notificaciones: para saber qué música suena. No se leen ni se guardan.")
                        Button(onClick = {
                            startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString()),
                            )
                        }) { Text("Abrir permiso 1") }
                        Text("${mark(overlayAccess)} Aparecer encima: para abrir el reproductor al encender la pantalla.")
                        Button(onClick = {
                            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                        }) { Text("Abrir permiso 2") }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        musicAccess = getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(listener)
        overlayAccess = Settings.canDrawOverlays(this)
    }

    private fun mark(ok: Boolean) = if (ok) "✅" else "❌"
}
