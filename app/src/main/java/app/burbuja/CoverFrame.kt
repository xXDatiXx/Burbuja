package app.burbuja

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/** Alto que ocupan las cámaras en la parte baja de la ventana. */
val LocalCameraSpace = compositionLocalOf { 0.dp }

/**
 * Da siempre el mismo lienzo de 399 dp de ancho y deja libres las cámaras.
 *
 * Con el teléfono desbloqueado, Samsung puede mostrar la app en un modo de compatibilidad que cambia
 * la escala y no informa de las cámaras. Por eso se calculan aquí, a partir de la forma de la ventana:
 * en el Flip7 la pantalla mide 948 x 1048 y las cámaras empiezan en 839.
 */
@Composable
fun CoverFrame(content: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val width = constraints.maxWidth.toFloat()
    val height = constraints.maxHeight.toFloat()
    val density = Density(width / CANVAS_DP, LocalDensity.current.fontScale.coerceAtMost(1.1f))
    val cameras = (height - width * CLEAR_HEIGHT).coerceAtLeast(0f)
    CompositionLocalProvider(
        LocalDensity provides density,
        LocalCameraSpace provides with(density) { cameras.toDp() },
        content = content,
    )
}

private const val CANVAS_DP = 399f
/** Alto libre de cámaras, en proporción al ancho. */
const val CLEAR_HEIGHT = 839f / 948f
