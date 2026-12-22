package app.burbuja

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs

/** Cielo azul y pradera verde de base, teñidos con los colores de la portada. */
data class SkyColors(
    val top: Color = Color(0xFF0A62C4),
    val horizon: Color = Color(0xFFBDEFFF),
    val leaf: Color = Color(0xFF5CC21A),
    val glow: Color = Color(0xFF8DF0FF),
    val accent: Color = Color(0xFF0A5AA6),
    val deep: Color = Color(0xFF04284F),
) {
    companion object {
        fun from(art: Bitmap): SkyColors {
            val side = 24
            val pixels = IntArray(side * side)
            Bitmap.createScaledBitmap(art, side, side, true).copy(Bitmap.Config.ARGB_8888, false)
                .getPixels(pixels, 0, side, 0, 0, side, side)
            val weights = FloatArray(BINS)
            val hsv = FloatArray(3)
            for (pixel in pixels) {
                android.graphics.Color.colorToHSV(pixel, hsv)
                weights[(hsv[0] / 360f * BINS).toInt() % BINS] += hsv[1] * hsv[2]
            }
            // Una portada gris o en blanco y negro conserva el cielo original.
            if (weights.sum() / pixels.size < 0.06f) return SkyColors()
            val main = weights.indices.maxBy { weights[it] }
            val second = weights.indices.filter { binDistance(it, main) >= 3 }.maxBy { weights[it] }
            val hue = (main + 0.5f) * 360f / BINS
            val hue2 = if (weights[second] > weights[main] * 0.15f) (second + 0.5f) * 360f / BINS else hue
            return SkyColors(
                top = Color.hsv(toward(208f, hue, 12f), 0.90f, 0.80f),
                horizon = lerp(Color(0xFFCDF1FF), Color.hsv(hue, 0.55f, 1f), 0.5f),
                leaf = Color.hsv(toward(98f, hue2, 20f), 0.80f, 0.66f),
                glow = Color.hsv(hue2, 0.4f, 1f),
                accent = readable(hue),
                deep = Color.hsv(toward(210f, hue, 14f), 0.94f, 0.21f),
            )
        }

        private const val BINS = 18

        private fun binDistance(a: Int, b: Int) = abs(a - b).let { minOf(it, BINS - it) }

        /** Acerca un tono a otro sin pasar de [limit] grados: el cielo sigue azul y la pradera, verde. */
        private fun toward(from: Float, to: Float, limit: Float): Float {
            val delta = ((to - from + 540f) % 360f) - 180f
            return from + delta.coerceIn(-limit, limit)
        }

        /** Oscurece el color hasta que un icono blanco contraste al menos 6:1, antes de sumar el brillo. */
        private fun readable(hue: Float): Color {
            var value = 0.92f
            var color = Color.hsv(hue, 0.88f, value)
            while (1.05f / (color.luminance() + 0.05f) < 6f) {
                value -= 0.03f
                color = Color.hsv(hue, 0.88f, value)
            }
            return color
        }
    }
}
