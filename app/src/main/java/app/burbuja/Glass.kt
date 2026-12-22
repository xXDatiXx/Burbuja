package app.burbuja

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/** Cielo profundo, velos de luz, resplandor verde y burbujas. Todo es procedural y original. */
private const val SKY = """
uniform float2 res;
uniform float t;
uniform float2 wave; // avance de la ola y sentido
layout(color) uniform half4 topA;
layout(color) uniform half4 horizonA;
layout(color) uniform half4 leafA;
layout(color) uniform half4 glowA;
layout(color) uniform half4 topB;
layout(color) uniform half4 horizonB;
layout(color) uniform half4 leafB;
layout(color) uniform half4 glowB;
uniform float4 bubbles[7]; // centro, radio y desenfoque
uniform float3 sparks[6];  // centro e intensidad

float grain(float2 p) { return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453); }

half4 main(float2 xy) {
    float2 p = xy / res.y;
    float w = res.x / res.y;
    float x = p.x / w;
    float y = p.y;

    // Los colores nuevos entran como una ola desde el lado de la canción nueva
    float side = wave.y > 0.0 ? 1.0 - x : x;
    float m = smoothstep(-0.18, 0.18, wave.x * 1.7 - 0.3 - side - 0.06 * sin(y * 5.0 + side * 3.0));
    float3 top = mix(topA.rgb, topB.rgb, m);
    float3 horizon = mix(horizonA.rgb, horizonB.rgb, m);
    float3 leaf = mix(leafA.rgb, leafB.rgb, m);
    float3 glow = mix(glowA.rgb, glowB.rgb, m);

    // Cielo profundo que se aclara hacia abajo, con luz lateral
    float3 col = mix(top, horizon, smoothstep(0.10, 1.05, y) * 0.80);
    col += glow * 0.26 * exp(-length((p - float2(w * 0.95, 0.02)) * float2(0.8, 1.2)) * 2.6);

    // Resplandor verde en el horizonte
    float2 g = (p - float2(w * 0.18, 1.06)) * float2(0.85, 1.5);
    col = mix(col, leaf * 1.25, 0.85 * exp(-dot(g, g) * 3.4));

    // Velos de luz: un filo fino y una caída sedosa por debajo
    for (int i = 0; i < 4; i++) {
        float k = float(i);
        float curve = 0.50 + k * 0.095
            + (0.150 - k * 0.022) * sin(x * (2.1 + k * 0.35) + k * 0.85 + t * (0.050 + k * 0.012))
            + 0.030 * sin(x * 5.2 - k * 1.3 - t * 0.07);
        float f = y - curve;
        float along = 0.35 + 0.65 * smoothstep(0.0, 1.0, 0.5 + 0.5 * sin(x * 3.1 + k * 1.7 + t * 0.06));
        float3 tone = mix(glow, k < 2.0 ? float3(1.0) : leaf * 1.5, 0.35);
        col += tone * along * (0.24 * exp(-abs(f) * 260.0) + 0.15 * exp(-max(f, 0.0) * 9.0) * smoothstep(-0.004, 0.004, f));
    }

    // Cresta de la ola
    col += glow * 0.16 * exp(-(m - 0.5) * (m - 0.5) * 22.0) * step(0.001, wave.x) * step(wave.x, 0.999);

    // Burbujas finas, unas nítidas y otras fuera de foco
    for (int i = 0; i < 7; i++) {
        float4 bubble = bubbles[i];
        float2 b = (p - bubble.xy) / bubble.z;
        float d = length(b);
        if (d < 1.35) {
            float soft = bubble.w;
            float inside = smoothstep(1.0 + soft, 1.0 - soft, d);
            float rim = pow(min(d, 1.0), 7.0);
            float light = 0.5 - 0.5 * dot(b, float2(0.5, 0.86));
            float spot = smoothstep(0.17 + soft, 0.02, length((b - float2(-0.40, -0.50)) * float2(1.0, 1.4)));
            col += inside * mix(float3(1.0), glow, 0.4)
                * (rim * (0.12 + 0.30 * light) + 0.025 + spot * 0.55 * (1.0 - soft * 2.0));
        }
    }

    // Destellos: puntos de luz muy tenues
    for (int i = 0; i < 6; i++) {
        float2 s = p - sparks[i].xy;
        col += float3(1.0) * sparks[i].z * (0.55 * exp(-dot(s, s) * 90000.0) + 0.10 * exp(-dot(s, s) * 5000.0));
    }

    // Grano imperceptible para que los degradados no muestren franjas
    col += (grain(xy) - 0.5) / 160.0;
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""

private fun fract(value: Float) = value - floor(value)
private fun hash(n: Float) = fract(sin(n * 127.1f) * 437.585f)

/**
 * Posiciones calculadas aquí, una vez por cuadro. Dentro del shader se repetirían en cada píxel,
 * y además el controlador gráfico del Flip7 se cae al compilarlo.
 */
private fun RuntimeShader.setParticles(width: Float, t: Float, count: Int, bubbles: FloatArray, sparks: FloatArray) {
    for (i in 0 until BUBBLES) {
        val k = i + 1f
        val rise = fract(k * 0.570f + 0.13f + t * (0.006f + 0.008f * hash(k * 9.1f)))
        val radius = 0.012f + 0.062f * fract(k * 0.382f).pow(1.7f)
        bubbles[i * 4] = width * fract(k * 0.755f + 0.07f) + 0.012f * sin(t * 0.3f + k * 2f)
        bubbles[i * 4 + 1] = if (i < count) 1.12f - rise * 1.28f else -9f
        bubbles[i * 4 + 2] = radius
        // Las grandes parecen estar más cerca y fuera de foco
        bubbles[i * 4 + 3] = if (radius > 0.04f) 0.22f else 0.05f
    }
    for (i in 0 until SPARKS) {
        val k = i + 20f
        sparks[i * 3] = width * hash(k * 2.3f)
        sparks[i * 3 + 1] = 0.05f + 0.72f * hash(k * 4.9f)
        sparks[i * 3 + 2] = (0.5f + 0.5f * sin(t * (0.3f + 0.4f * hash(k)) + k * 2.4f)).pow(4)
    }
    setFloatUniform("bubbles", bubbles)
    setFloatUniform("sparks", sparks)
}

private fun RuntimeShader.setPalette(suffix: String, c: SkyColors) {
    setColorUniform("top$suffix", c.top.toArgb())
    setColorUniform("horizon$suffix", c.horizon.toArgb())
    setColorUniform("leaf$suffix", c.leaf.toArgb())
    setColorUniform("glow$suffix", c.glow.toArgb())
}

private const val BUBBLES = MAX_BUBBLES
private const val SPARKS = 6

/** El cielo se dibuja a menor resolución: es suave y así gasta bastante menos. */
private const val SKY_SCALE = 0.67f

/** Recibe el fondo ya desenfocado y lo convierte en una lente de vidrio fino. */
private const val GLASS = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float dp;
uniform float gloss;
layout(color) uniform half4 tint;

float box(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half4 main(float2 xy) {
    float2 c = size * 0.5;
    float2 p = xy - c;
    float r = min(radius, min(c.x, c.y));
    float d = box(p, c, r);
    float2 n = float2(box(p + float2(1, 0), c, r) - box(p - float2(1, 0), c, r),
                      box(p + float2(0, 1), c, r) - box(p - float2(0, 1), c, r));
    n = n / max(length(n), 0.001);

    // Refracción: el borde curva el fondo hacia dentro y separa un poco los colores
    float k = clamp(1.0 + d / (18.0 * dp), 0.0, 1.0);
    float lens = 1.0 - sqrt(1.0 - k * k);
    float2 shift = n * lens * 30.0 * dp;
    float3 col = float3(content.eval(xy - shift * 0.88).r,
                        content.eval(xy - shift).g,
                        content.eval(xy - shift * 1.12).b);
    col = mix(col, tint.rgb, tint.a);

    // Luz difusa que entra por arriba
    float y = xy.y / size.y;
    col += gloss * (0.55 * smoothstep(0.75, 0.0, y) + 0.20 * smoothstep(0.6, 1.0, y));

    // Filo fino: luz arriba a la izquierda, rebote abajo a la derecha
    float light = dot(n, float2(-0.51, -0.86));
    float line = smoothstep(-1.1 * dp, -0.3 * dp, d);
    col += line * (0.10 + 0.50 * max(light, 0.0) + 0.24 * max(-light, 0.0));
    col += k * k * 0.05;

    float alpha = clamp(0.5 - d, 0.0, 1.0);
    return half4(half3(clamp(col, 0.0, 1.0)) * alpha, alpha);
}
"""

/** El fondo se dibuja una vez por cuadro en una textura que comparten todos los vidrios. */
class Backdrop(val layer: GraphicsLayer, val time: State<Float>, val wave: Wave, val cover: CoverFade?) {
    /** La portada tiene detalle y se dibuja a tamaño real. */
    val scale = if (cover == null) SKY_SCALE else 1f
}

/** Portada a pantalla completa: pasa de una a otra con un fundido. Sin portada se ve el cielo. */
class CoverFade(val night: Boolean) {
    var from: ImageBitmap? = null
    var to: ImageBitmap? = null
    val progress = Animatable(1f)

    suspend fun show(next: ImageBitmap?, animate: Boolean) {
        if (next === to) return
        from = to
        to = next
        progress.snapTo(if (animate) 0f else 1f)
        progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        from = null
    }
}

/** Paso de una paleta a otra. */
class Wave(first: SkyColors) {
    var from = first
    var to = first
    var direction = 1
    val progress = Animatable(1f)

    suspend fun paint(next: SkyColors, direction: Int, animate: Boolean) {
        if (next == to) return
        from = to
        to = next
        this.direction = direction
        progress.snapTo(if (animate) 0f else 1f)
        progress.animateTo(1f, tween(WAVE_MS, easing = FastOutSlowInEasing))
    }
}

const val WAVE_MS = 1300

@Composable
fun rememberBackdrop(time: State<Float>, wave: Wave, cover: CoverFade?): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer, time, wave, cover) {
        layer.compositingStrategy = CompositingStrategy.Offscreen
        Backdrop(layer, time, wave, cover)
    }
}

@Composable
fun Modifier.sky(backdrop: Backdrop): Modifier {
    val shader = remember { RuntimeShader(SKY) }
    val brush = remember { ShaderBrush(shader) }
    val bubbles = remember { FloatArray(BUBBLES * 4) }
    val sparks = remember { FloatArray(SPARKS * 3) }
    return drawBehind {
        val wave = backdrop.wave
        shader.setFloatUniform("wave", wave.progress.value, wave.direction.toFloat())
        val scale = backdrop.scale
        shader.setFloatUniform("res", size.width * scale, size.height * scale)
        shader.setFloatUniform("t", backdrop.time.value)
        shader.setParticles(size.width / size.height, backdrop.time.value, Prefs.bubbles, bubbles, sparks)
        shader.setPalette("A", wave.from)
        shader.setPalette("B", wave.to)
        val small = IntSize((size.width * scale).toInt(), (size.height * scale).toInt())
        backdrop.layer.record(size = small) {
            val cover = backdrop.cover
            if (cover == null) return@record drawRect(brush)
            val progress = cover.progress.value
            drawRect(wave.to.deep)
            if (cover.to == null || progress < 1f) cover.from?.let { drawCover(it, 1f) } ?: drawRect(brush)
            cover.to?.let { drawCover(it, progress) } ?: drawRect(brush, alpha = progress)
            drawShade(lerp(wave.from.deep, wave.to.deep, wave.progress.value), cover.night)
        }
        drawSky(backdrop)
    }
}

/** A todo lo ancho y desde arriba: la portada se ve completa y por abajo se funde con su color. */
private fun DrawScope.drawCover(art: ImageBitmap, alpha: Float) {
    val fit = minOf(art.width / size.width, art.height / size.width) // si no es cuadrada, se recorta lo que sobre
    val side = (size.width * fit).toInt()
    drawImage(
        art, IntOffset((art.width - side) / 2, (art.height - side) / 2), IntSize(side, side),
        dstSize = IntSize(size.width.toInt(), size.width.toInt()), alpha = alpha, filterQuality = FilterQuality.High,
    )
}

/** Funde la portada con su color bajo el título y los botones, para que se lean incluso sobre blanco. */
private fun DrawScope.drawShade(color: Color, night: Boolean) {
    if (night) drawRect(Color.Black, alpha = 0.40f)
    drawRect(
        Brush.verticalGradient(
            0f to color.copy(alpha = 0.30f), 0.16f to color.copy(alpha = 0.04f), 0.26f to color.copy(alpha = 0f),
            0.38f to color.copy(alpha = 0.34f), 0.48f to color.copy(alpha = 0.74f), 0.62f to color.copy(alpha = 0.90f),
            0.90f to color, endY = size.width * CLEAR_HEIGHT,
        ),
    )
}

private fun DrawScope.drawSky(backdrop: Backdrop) =
    scale(1f / backdrop.scale, Offset.Zero) { drawLayer(backdrop.layer) }

@Composable
fun Modifier.glass(
    backdrop: Backdrop,
    radius: Dp,
    tint: () -> Color,
    colors: () -> SkyColors,
    blur: Dp = 6.dp,
    gloss: Float = 0.22f,
): Modifier {
    val layer = rememberGraphicsLayer()
    val shader = remember { RuntimeShader(GLASS) }
    var position by remember { mutableStateOf(Offset.Zero) }
    val applied = remember { arrayOfNulls<Any>(2) }
    return onGloballyPositioned { position = it.positionInRoot() }.drawBehind {
        // Leer el tiempo y los colores hace que el vidrio se actualice junto con el fondo.
        backdrop.time.value
        backdrop.wave.progress.value
        backdrop.cover?.progress?.value
        colors()
        val color = tint()
        if (applied[0] != size || applied[1] != color) {
            applied[0] = size
            applied[1] = color
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("radius", radius.toPx())
            shader.setFloatUniform("dp", density)
            shader.setFloatUniform("gloss", gloss)
            shader.setColorUniform("tint", color.toArgb())
            layer.renderEffect = RenderEffect.createChainEffect(
                RenderEffect.createRuntimeShaderEffect(shader, "content"),
                RenderEffect.createBlurEffect(blur.toPx(), blur.toPx(), Shader.TileMode.CLAMP),
            ).asComposeRenderEffect()
            layer.clip = true
        }
        layer.record { translate(-position.x, -position.y) { drawSky(backdrop) } }
        drawLayer(layer)
    }
}
