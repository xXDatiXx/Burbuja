package app.burbuja

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs

/** Azul profundo con luz verde en el horizonte, teñidos con los colores de la portada. */
data class SkyColors(
    val top: Color = Color(0xFF0B2A4A),
    val horizon: Color = Color(0xFF5E9CC4),
    val leaf: Color = Color(0xFF4F9E7C),
    val glow: Color = Color(0xFFA9DCEB),
    val deep: Color = Color(0xFF06182B),
) {
    /** Aplica la intensidad elegida y, de noche, colores más oscuros y cálidos. */
    fun tuned(strength: Float, night: Boolean): SkyColors {
        val plain = SkyColors()
        fun tune(color: Color, base: Color, light: Float, warmth: Float): Color {
            val tinted = if (strength <= 1f) lerp(base, color, strength) else saturate(color, strength)
            if (!night) return tinted
            val warm = lerp(tinted, Color(0xFFB5713A), warmth)
            return Color(warm.red * light, warm.green * light, warm.blue * light)
        }
        return SkyColors(
            tune(top, plain.top, 0.42f, 0.08f),
            tune(horizon, plain.horizon, 0.36f, 0.22f),
            tune(leaf, plain.leaf, 0.36f, 0.18f),
            tune(glow, plain.glow, 0.62f, 0.25f),
            tune(deep, plain.deep, 0.55f, 0f),
        )
    }

    private fun saturate(color: Color, amount: Float): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        return Color.hsv(hsv[0], (hsv[1] * amount).coerceAtMost(1f), hsv[2])
    }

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
            val night = nightHue(hue)
            return SkyColors(
                top = Color.hsv(night, 0.74f, 0.31f),
                horizon = lerp(Color(0xFF5E9CC4), Color.hsv(hue, 0.62f, 0.82f), 0.82f),
                leaf = secondLight(if (hue2 != hue) hue2 else if (hue < 75f) (hue + 344f) % 360f else hue),
                glow = Color.hsv(hue2, 0.42f, 0.97f),
                deep = Color.hsv(night, 0.74f, 0.15f),
            )
        }

        /** Luz de la zona donde va el panel, de 0 a 1: cuenta lo más claro, que es lo que estorba al texto. */
        fun panelLight(art: Bitmap): Float {
            val side = 12
            val pixels = IntArray(side * side)
            Bitmap.createScaledBitmap(art, side, side, true).copy(Bitmap.Config.ARGB_8888, false)
                .getPixels(pixels, 0, side, 0, 0, side, side)
            val light = pixels.drop(side * 3).take(side * 5).map { Color(it).luminance() }.sorted()
            return light[light.size * 4 / 5]
        }

        private const val BINS = 18

        private fun binDistance(a: Int, b: Int) = abs(a - b).let { minOf(it, BINS - it) }

        /** El ojo ve los verdes mucho más brillantes, así que llevan menos luz. */
        private fun secondLight(hue: Float) =
            if (hue in 75f..190f) Color.hsv(hue, 0.55f, 0.56f) else Color.hsv(hue, 0.60f, 0.74f)

        /**
         * Tono de la parte alta: azul noche que se inclina hacia la portada. Los colores cálidos
         * se acercan por el violeta, como un atardecer; por el verde darían un oliva apagado.
         */
        private fun nightHue(hue: Float): Float {
            val delta = if (hue < 75f) hue + 360f - 210f else hue - 210f
            return 210f + (delta * 0.45f).coerceIn(-45f, 55f)
        }
    }
}
