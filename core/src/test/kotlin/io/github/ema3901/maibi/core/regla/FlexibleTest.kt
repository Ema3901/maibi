package io.github.ema3901.maibi.core.regla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.LocalDate

/** 14 dic 2026 es lunes; 18 es viernes; 20 es domingo. */
class FlexibleTest {

    private fun d(texto: String) = LocalDate.parse(texto)

    // ───────────── X veces por semana ─────────────

    @Test
    fun `inicio de semana segun el primer dia elegido`() {
        assertEquals(d("2026-12-14"), Flexible.inicioDeSemana(d("2026-12-18"), MONDAY))
        assertEquals(d("2026-12-13"), Flexible.inicioDeSemana(d("2026-12-18"), SUNDAY))
        assertEquals(d("2026-12-14"), Flexible.inicioDeSemana(d("2026-12-14"), MONDAY))
    }

    @Test
    fun `al inicio de la semana no es urgente`() {
        val estado = Flexible.estadoSemana(VecesPorSemana(3), d("2026-12-14"), 0, MONDAY)
        assertEquals(7, estado.diasRestantes)
        assertEquals(3, estado.faltan)
        assertFalse(estado.urgente)
        assertFalse(estado.cumplida)
    }

    @Test
    fun `se vuelve urgente cuando faltan tantas como dias quedan`() {
        // Viernes, con lunes como primer día: quedan viernes, sábado y domingo.
        val estado = Flexible.estadoSemana(VecesPorSemana(3), d("2026-12-18"), 0, MONDAY)
        assertEquals(3, estado.diasRestantes)
        assertTrue(estado.urgente)
    }

    @Test
    fun `no es urgente si todavia sobra tiempo`() {
        val estado = Flexible.estadoSemana(VecesPorSemana(3), d("2026-12-18"), 1, MONDAY)
        assertFalse(estado.urgente)
    }

    @Test
    fun `cumplida no es urgente aunque sea domingo`() {
        val estado = Flexible.estadoSemana(VecesPorSemana(2), d("2026-12-20"), 2, MONDAY)
        assertEquals(1, estado.diasRestantes)
        assertTrue(estado.cumplida)
        assertFalse(estado.urgente)
        assertEquals(0, estado.faltan)
    }

    @Test
    fun `veces por semana fuera de rango`() {
        assertThrows(IllegalArgumentException::class.java) { VecesPorSemana(0) }
        assertThrows(IllegalArgumentException::class.java) { VecesPorSemana(8) }
    }

    // ───────────── Intervalo flexible ─────────────

    private val peelOff = IntervaloFlexible(minimoDias = 7, maximoDias = 10)

    @Test
    fun `si nunca se ha hecho ya toca`() {
        val info = Flexible.estadoIntervalo(peelOff, d("2026-12-18"), null)
        assertEquals(EstadoIntervalo.YA_TOCA, info.estado)
        assertNull(info.disponibleDesde)
    }

    @Test
    fun `antes de 7 dias aun no`() {
        val info = Flexible.estadoIntervalo(peelOff, d("2026-12-07"), ultimaVez = d("2026-12-01"))
        assertEquals(EstadoIntervalo.AUN_NO, info.estado)
        assertEquals(d("2026-12-08"), info.disponibleDesde)
        assertEquals(d("2026-12-11"), info.tocaEl)
    }

    @Test
    fun `entre 7 y 10 dias disponible`() {
        assertEquals(EstadoIntervalo.DISPONIBLE, Flexible.estadoIntervalo(peelOff, d("2026-12-08"), d("2026-12-01")).estado)
        assertEquals(EstadoIntervalo.DISPONIBLE, Flexible.estadoIntervalo(peelOff, d("2026-12-10"), d("2026-12-01")).estado)
    }

    @Test
    fun `a los 10 dias o mas ya toca`() {
        assertEquals(EstadoIntervalo.YA_TOCA, Flexible.estadoIntervalo(peelOff, d("2026-12-11"), d("2026-12-01")).estado)
        assertEquals(EstadoIntervalo.YA_TOCA, Flexible.estadoIntervalo(peelOff, d("2026-12-25"), d("2026-12-01")).estado)
    }

    @Test
    fun `intervalo se cuenta desde la ultima vez`() {
        // Se hizo tarde (el 15 en lugar del 11): el siguiente se cuenta desde el 15.
        val info = Flexible.estadoIntervalo(peelOff, d("2026-12-18"), d("2026-12-15"))
        assertEquals(EstadoIntervalo.AUN_NO, info.estado)
        assertEquals(d("2026-12-22"), info.disponibleDesde)
        assertEquals(d("2026-12-25"), info.tocaEl)
    }

    @Test
    fun `intervalo invalido`() {
        assertThrows(IllegalArgumentException::class.java) { IntervaloFlexible(0, 3) }
        assertThrows(IllegalArgumentException::class.java) { IntervaloFlexible(10, 7) }
    }
}
