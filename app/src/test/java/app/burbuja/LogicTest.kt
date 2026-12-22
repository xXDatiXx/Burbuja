package app.burbuja

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private val minute = 60_000L

    @Test fun `una cancion normal no es un podcast`() {
        assertFalse(looksLikeSpeech(4 * minute, true, listOf("Toggle shuffle", "Add to collection", "Start radio")))
        assertFalse(looksLikeSpeech(4 * minute, true, listOf("skip_next", "back", "like")))
    }

    @Test fun `un audio largo o con saltos es un podcast`() {
        assertTrue(looksLikeSpeech(45 * minute, true, emptyList()))
        assertTrue(looksLikeSpeech(8 * minute, true, listOf("Seek back 15 seconds")))
        assertTrue(looksLikeSpeech(8 * minute, true, listOf("Change playback speed")))
    }

    @Test fun `una radio en directo no permite saltar`() = assertFalse(looksLikeSpeech(0, false, listOf("speed")))

    @Test fun `la velocidad avanza y vuelve al principio`() {
        assertEquals(1.25f, nextSpeed(1f))
        assertEquals(1.5f, nextSpeed(1.3f))
        assertEquals(1f, nextSpeed(2f))
        assertEquals(1f, nextSpeed(3f))
    }

    @Test fun `la velocidad se escribe con coma`() =
        assertEquals(listOf("1×", "1,25×", "1,5×", "2×", "0,8×", "1,05×"), listOf(1f, 1.25f, 1.5f, 2f, 0.8f, 1.05f).map(::speedLabel))

    private fun pick(chosen: String?, current: String?, playing: String = "", all: String = "abc") =
        pickPlayer(all.map { "$it" }, chosen, current, { it in playing }, { it !in playing })

    @Test fun `se elige la app correcta`() {
        assertEquals("b", pick(null, "a", playing = "b"))
        assertEquals("c", pick("c", "a", playing = "b"))
        assertEquals("a", pick(null, "a"))
        assertEquals("a", pick(null, null))
        assertEquals("b", pick("z", "a", playing = "b"))
        assertNull(pick("a", "a", all = ""))
    }

    @Test fun `la eleccion dura hasta que otra app empieza a sonar`() {
        assertTrue(keepsChoice("a", setOf("b"), setOf("b")))
        assertTrue(keepsChoice("a", setOf("b"), setOf("a")))
        assertFalse(keepsChoice("a", emptySet(), setOf("b")))
    }

    @Test fun `cambiar de app da la vuelta`() {
        assertEquals("b", nextPlayer(listOf("a", "b"), "a"))
        assertEquals("a", nextPlayer(listOf("a", "b"), "b"))
        assertNull(nextPlayer(listOf("a"), "a"))
    }
}
