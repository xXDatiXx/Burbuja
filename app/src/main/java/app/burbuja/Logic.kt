package app.burbuja

/** Decisiones sin nada de Android, para poder probarlas: app/src/test. */

private const val LONG_AUDIO_MS = 20 * 60_000L
private val SPEECH_ACTION = Regex(
    "(rewind|forward|back|seek|jump|skip|atr[aá]s|adelant|retroced).{0,14}(10|15|30)|speed|velocidad", RegexOption.IGNORE_CASE,
)
val SPEED_ACTION = Regex("speed|velocidad", RegexOption.IGNORE_CASE)
private val SPEEDS = listOf(1f, 1.25f, 1.5f, 2f)

/** Android no dice si algo es un pódcast: se deduce por la duración o por los botones que ofrece la app. */
fun looksLikeSpeech(durationMs: Long, canSeek: Boolean, actions: List<String>) =
    canSeek && (durationMs >= LONG_AUDIO_MS || actions.any(SPEECH_ACTION::containsMatchIn))

fun nextSpeed(current: Float) = SPEEDS.firstOrNull { it > current + 0.01f } ?: SPEEDS.first()

fun speedLabel(speed: Float): String {
    val hundredths = Math.round(speed * 100)
    val decimals = (hundredths % 100).toString().padStart(2, '0').trimEnd('0')
    return "${hundredths / 100}${if (decimals.isEmpty()) "" else ",$decimals"}×"
}

/** Manda la app elegida a mano; si no, la que suena; si no, la que ya se veía; si no, la que esté en pausa. */
fun <T> pickPlayer(all: List<T>, chosen: T?, current: T?, playing: (T) -> Boolean, paused: (T) -> Boolean): T? =
    chosen?.takeIf { it in all }
        ?: all.firstOrNull(playing)
        ?: current?.takeIf { it in all }
        ?: all.firstOrNull(paused)

/** La elección manual termina cuando otra app empieza a sonar. */
fun <T> keepsChoice(chosen: T, before: Set<T>, now: Set<T>) = (now - before - setOf(chosen)).isEmpty()

fun <T> nextPlayer(options: List<T>, current: T?): T? =
    if (options.size < 2) null else options[(options.indexOf(current) + 1) % options.size]
