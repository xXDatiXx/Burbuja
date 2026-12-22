package app.burbuja

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/** Cielo, nubes, cintas de luz, pradera y burbujas. Todo es procedural y original. */
private const val SKY = """
uniform float2 res;
uniform float t;
layout(color) uniform half4 top;
layout(color) uniform half4 horizon;
layout(color) uniform half4 leaf;
layout(color) uniform half4 glow;

uniform float4 bubbles[14]; // centro, radio y fase
uniform float3 sparks[6];   // centro e intensidad

float hash2(float2 p) { return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453); }
float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash2(i), hash2(i + float2(1, 0)), f.x),
               mix(hash2(i + float2(0, 1)), hash2(i + float2(1, 1)), f.x), f.y);
}

half4 main(float2 xy) {
    float2 p = xy / res.y;
    float w = res.x / res.y;
    float x = p.x / w;
    float y = p.y;

    // Cielo con horizonte luminoso
    float3 col = mix(top.rgb, horizon.rgb, smoothstep(0.02, 0.80, y));
    float2 sun = p - float2(w * 0.84, 0.06);
    float ds = length(sun);
    col += float3(1.0, 0.98, 0.9) * (0.55 * exp(-ds * 7.0) + 0.16 * exp(-ds * 2.2));

    // Nubes suaves
    float2 q = float2(p.x * 2.6 - t * 0.012, y * 6.0);
    float cloud = noise(q) * 0.55 + noise(q * 2.1 + 7.0) * 0.28 + noise(q * 4.3 + 3.0) * 0.17;
    cloud = smoothstep(0.42, 0.74, cloud) * smoothstep(0.90, 0.40, y);
    col = mix(col, float3(1.0), cloud * 0.72);

    // Cintas de luz
    for (int i = 0; i < 3; i++) {
        float k = float(i);
        float f = y - (0.40 + k * 0.10 + (0.10 - k * 0.02) * sin(x * (3.0 + k) + k * 1.9 + t * (0.10 + k * 0.03)));
        col += mix(float3(1.0), glow.rgb, 0.45) * (0.30 * exp(-abs(f) * 170.0) + 0.15 * exp(-max(f, 0.0) * 13.0) * step(0.0, f));
    }

    // Dos colinas brillantes
    float far = 0.81 + 0.035 * sin(x * 4.2 + 2.6);
    float near = 0.89 - 0.050 * sin(x * 3.4 + 0.3);
    float aa = 1.5 / res.y;
    float3 farGrass = mix(leaf.rgb * 1.10 + 0.14, leaf.rgb * 0.80, smoothstep(0.0, 0.15, y - far));
    col = mix(col, farGrass, smoothstep(-aa, aa, y - far));
    col += float3(0.35) * exp(-abs(y - far) * 190.0);
    float3 nearGrass = mix(leaf.rgb * 1.18 + 0.10, leaf.rgb * 0.55, smoothstep(0.0, 0.19, y - near));
    col = mix(col, nearGrass, smoothstep(-aa, aa, y - near));
    col += float3(0.42) * exp(-abs(y - near) * 210.0);

    // Burbujas: borde irisado, brillo superior y reflejo inferior
    for (int i = 0; i < 14; i++) {
        float4 bubble = bubbles[i];
        float2 b = (p - bubble.xy) / bubble.z;
        float d = length(b);
        if (d < 1.03) {
            float inside = smoothstep(1.03, 0.97, d);
            float rim = pow(min(d, 1.0), 5.0);
            float3 iris = 0.5 + 0.5 * cos(float3(0.0, 2.1, 4.2) + atan(b.y, b.x) * 2.0 + bubble.w);
            float spot = smoothstep(0.30, 0.08, length((b - float2(-0.38, -0.46)) * float2(1.0, 1.5)));
            float low = smoothstep(0.62, 0.92, d) * smoothstep(0.3, 1.0, dot(b, float2(0.55, 0.83)));
            // La película tiñe el borde, para que la burbuja también se note sobre fondos claros
            col = mix(col, mix(top.rgb, iris, 0.55), inside * rim * 0.50);
            col += inside * (rim * 0.30 + 0.05 + spot * 0.95 + low * 0.45);
        }
    }

    // Destellos en cruz
    for (int i = 0; i < 6; i++) {
        float2 s = abs(p - sparks[i].xy);
        col += sparks[i].z * 0.0011 / (s.x * s.y * 900.0 + (s.x + s.y) * 0.9 + 0.0012) * smoothstep(0.06, 0.0, s.x + s.y);
    }
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""

private fun fract(value: Float) = value - floor(value)
private fun hash(n: Float) = fract(sin(n * 127.1f) * 437.585f)

/**
 * Posiciones calculadas aquí, una vez por cuadro. Dentro del shader se repetirían en cada píxel,
 * y además el controlador gráfico del Flip7 se cae al compilarlo.
 */
private fun RuntimeShader.setParticles(width: Float, t: Float, bubbles: FloatArray, sparks: FloatArray) {
    for (i in 0 until BUBBLES) {
        val k = i + 1f
        val rise = fract(k * 0.570f + 0.13f + t * (0.012f + 0.018f * hash(k * 9.1f)))
        bubbles[i * 4] = width * fract(k * 0.755f + 0.07f) + 0.022f * sin(t * 0.5f + k * 2f)
        bubbles[i * 4 + 1] = 1.10f - rise * 1.25f
        bubbles[i * 4 + 2] = 0.016f + 0.058f * fract(k * 0.382f).pow(1.7f)
        bubbles[i * 4 + 3] = k
    }
    for (i in 0 until SPARKS) {
        val k = i + 20f
        sparks[i * 3] = width * hash(k * 2.3f)
        sparks[i * 3 + 1] = 0.05f + 0.72f * hash(k * 4.9f)
        sparks[i * 3 + 2] = (0.5f + 0.5f * sin(t * (0.6f + hash(k)) + k * 2.4f)).pow(4)
    }
    setFloatUniform("bubbles", bubbles)
    setFloatUniform("sparks", sparks)
}

private const val BUBBLES = 14
private const val SPARKS = 6

/** El cielo se dibuja a menor resolución: es suave y así gasta bastante menos. */
private const val SKY_SCALE = 0.67f

/** Recibe el fondo ya desenfocado y lo convierte en una lente con bordes y brillo de gel. */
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

    // Brillo de gel en la mitad superior
    float y = xy.y / size.y;
    float curve = 0.47 - 0.07 * (p.x / c.x) * (p.x / c.x);
    col += gloss * mix(0.60, 0.16, clamp(y / curve, 0.0, 1.0)) * smoothstep(curve + 0.02, curve - 0.02, y) * (1.0 - k * 0.4);
    col += gloss * 0.38 * smoothstep(0.62, 1.05, y);

    // Reflejos del borde: luz arriba a la izquierda, rebote abajo a la derecha
    float light = dot(n, float2(-0.51, -0.86));
    float line = smoothstep(-1.8 * dp, -0.5 * dp, d);
    col += line * (0.16 + 0.68 * max(light, 0.0) + 0.36 * max(-light, 0.0));
    col += k * k * 0.10;

    float alpha = clamp(0.5 - d, 0.0, 1.0);
    return half4(half3(clamp(col, 0.0, 1.0)) * alpha, alpha);
}
"""

/** El fondo se dibuja una vez por cuadro en una textura que comparten todos los vidrios. */
class Backdrop(val layer: GraphicsLayer, val time: State<Float>)

@Composable
fun rememberBackdrop(time: State<Float>): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer, time) {
        layer.compositingStrategy = CompositingStrategy.Offscreen
        Backdrop(layer, time)
    }
}

@Composable
fun Modifier.sky(backdrop: Backdrop, colors: () -> SkyColors): Modifier {
    val shader = remember { RuntimeShader(SKY) }
    val brush = remember { ShaderBrush(shader) }
    val bubbles = remember { FloatArray(BUBBLES * 4) }
    val sparks = remember { FloatArray(SPARKS * 3) }
    return drawBehind {
        val c = colors()
        shader.setFloatUniform("res", size.width * SKY_SCALE, size.height * SKY_SCALE)
        shader.setFloatUniform("t", backdrop.time.value)
        shader.setParticles(size.width / size.height, backdrop.time.value, bubbles, sparks)
        shader.setColorUniform("top", c.top.toArgb())
        shader.setColorUniform("horizon", c.horizon.toArgb())
        shader.setColorUniform("leaf", c.leaf.toArgb())
        shader.setColorUniform("glow", c.glow.toArgb())
        val small = IntSize((size.width * SKY_SCALE).toInt(), (size.height * SKY_SCALE).toInt())
        backdrop.layer.record(size = small) { drawRect(brush) }
        drawSky(backdrop)
    }
}

private fun DrawScope.drawSky(backdrop: Backdrop) =
    scale(1f / SKY_SCALE, Offset.Zero) { drawLayer(backdrop.layer) }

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
