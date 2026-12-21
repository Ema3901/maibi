package io.github.ema3901.maibi.core.suave

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalTime
import kotlin.random.Random

class SuavesTest {

    private fun t(texto: String) = LocalTime.parse(texto)
    private fun suave(id: Long, avisos: Int, conMeta: Boolean = false, inicio: String = "09:00", fin: String = "21:00") =
        ConfigSuave(id, t(inicio), t(fin), avisos, conMeta)

    // ───────────── Repartir ─────────────

    @Test
    fun `si cabe cada uno recibe lo que pidio`() {
        assertEquals(mapOf(1L to 2, 2L to 2), Suaves.repartir(listOf(suave(1, 2), suave(2, 2)), tope = 8))
    }

    @Test
    fun `se recorta de forma proporcional`() {
        val r = Suaves.repartir(listOf(suave(1, 3), suave(2, 3), suave(3, 3)), tope = 8)
        assertEquals(mapOf(1L to 3, 2L to 3, 3L to 2), r)
    }

    @Test
    fun `los de meta tienen prioridad`() {
        val r = Suaves.repartir(listOf(suave(1, 3), suave(2, 3), suave(3, 3, conMeta = true)), tope = 8)
        assertEquals(mapOf(1L to 3, 2L to 2, 3L to 3), r)
    }

    @Test
    fun `minimo uno cada uno`() {
        assertEquals(mapOf(1L to 2, 2L to 1, 3L to 1), Suaves.repartir(listOf(suave(1, 6), suave(2, 1), suave(3, 1)), tope = 4))
    }

    @Test
    fun `mas recordatorios que el tope reciben uno cada uno`() {
        val configs = (1L..10L).map { suave(it, 3) }
        assertTrue(Suaves.repartir(configs, tope = 8).values.all { it == 1 })
    }

    // ───────────── Planear ─────────────

    @Test
    fun `diez recordatorios de 3 se quedan en 8 notificaciones`() {
        val configs = (1L..10L).map { suave(it, 3) }
        repeat(50) { semilla ->
            val avisos = Suaves.planear(configs, OpcionesSuaves(topeDiario = 8), random = Random(semilla))
            assertTrue("semilla $semilla: ${avisos.size} avisos", avisos.size <= 8)
            // Todos los recordatorios aparecen al menos una vez.
            assertEquals((1L..10L).toSet(), avisos.flatMap { it.ids }.toSet())
        }
    }

    @Test
    fun `los avisos caen dentro de la ventana`() {
        val configs = listOf(suave(1, 3, inicio = "09:00", fin = "12:00"), suave(2, 2, inicio = "15:00", fin = "21:00"))
        repeat(50) { semilla ->
            for (aviso in Suaves.planear(configs, random = Random(semilla))) {
                for (id in aviso.ids) {
                    val c = configs.first { it.id == id }
                    assertTrue("$aviso fuera de $c", !aviso.hora.isBefore(c.inicio) && !aviso.hora.isAfter(c.fin))
                }
            }
        }
    }

    @Test
    fun `un recordatorio no se repite en la misma notificacion`() {
        val configs = listOf(suave(1, 3), suave(2, 3))
        repeat(50) { semilla ->
            for (aviso in Suaves.planear(configs, random = Random(semilla))) {
                assertEquals(aviso.ids.size, aviso.ids.toSet().size)
            }
        }
    }

    @Test
    fun `avisos del mismo recordatorio quedan separados`() {
        val configs = listOf(suave(1, 3))
        repeat(50) { semilla ->
            val horas = Suaves.planear(configs, random = Random(semilla)).map { it.hora }
            assertEquals(3, horas.size)
            horas.zipWithNext().forEach { (a, b) ->
                assertTrue("$a y $b muy juntos", Duration.between(a, b).toMinutes() >= 45)
            }
        }
    }

    @Test
    fun `planear a media tarde solo usa lo que queda de la ventana`() {
        val configs = listOf(suave(1, 3, inicio = "09:00", fin = "21:00"), suave(2, 2, inicio = "09:00", fin = "12:00"))
        val avisos = Suaves.planear(configs, desde = t("15:00"), random = Random(1))
        assertTrue(avisos.all { !it.hora.isBefore(t("15:00")) })
        // El de la mañana ya no aplica.
        assertTrue(avisos.none { 2L in it.ids })
    }

    @Test
    fun `sin recordatorios no hay avisos`() {
        assertTrue(Suaves.planear(emptyList()).isEmpty())
    }

    @Test
    fun `config invalida`() {
        assertThrows(IllegalArgumentException::class.java) { suave(1, 2, inicio = "21:00", fin = "09:00") }
        assertThrows(IllegalArgumentException::class.java) { suave(1, 0) }
    }
}
