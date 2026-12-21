package io.github.ema3901.maibi.core.regla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.TUESDAY
import java.time.LocalDate
import java.time.Month
import java.time.MonthDay

/** Fechas de referencia: 1 ene 2026 es jueves; 14 dic 2026 es lunes; 18 dic 2026 es viernes. */
class CalendarioTest {

    private fun d(texto: String) = LocalDate.parse(texto)

    // ───────────── Cada N días ─────────────

    @Test
    fun `cada 2 dias toca en dias alternos desde el inicio`() {
        val regla = CadaNDias(2)
        val inicio = d("2026-12-01")
        assertTrue(Calendario.ocurre(regla, d("2026-12-01"), inicio))
        assertFalse(Calendario.ocurre(regla, d("2026-12-02"), inicio))
        assertTrue(Calendario.ocurre(regla, d("2026-12-03"), inicio))
        assertTrue(Calendario.ocurre(regla, d("2026-12-31"), inicio))
    }

    @Test
    fun `nunca toca antes del inicio`() {
        assertFalse(Calendario.ocurre(CadaNDias.DIARIO, d("2026-11-30"), d("2026-12-01")))
        assertEquals(d("2026-12-01"), Calendario.siguiente(CadaNDias.DIARIO, d("2026-01-01"), d("2026-12-01")))
    }

    @Test
    fun `cada N dias respeta el calendario original aunque se haga tarde`() {
        // Tocaba el martes 15; se hizo el miércoles 16. La siguiente sigue siendo el jueves 17.
        val regla = CadaNDias(2)
        val inicio = d("2026-12-01") // martes
        assertTrue(Calendario.ocurre(regla, d("2026-12-15"), inicio))
        assertEquals(d("2026-12-17"), Calendario.siguienteDespuesDe(regla, d("2026-12-16"), inicio))
    }

    @Test
    fun `cada 3 dias cruza de anio`() {
        val regla = CadaNDias(3)
        val inicio = d("2026-12-30")
        assertEquals(d("2027-01-02"), Calendario.siguienteDespuesDe(regla, d("2026-12-30"), inicio))
    }

    @Test
    fun `cada 30 dias`() {
        val regla = CadaNDias(30)
        val inicio = d("2026-01-01")
        assertEquals(d("2026-01-31"), Calendario.siguienteDespuesDe(regla, inicio, inicio))
        assertEquals(d("2026-03-02"), Calendario.siguienteDespuesDe(regla, d("2026-01-31"), inicio))
    }

    @Test
    fun `cada N dias rechaza valores invalidos`() {
        assertThrows(IllegalArgumentException::class.java) { CadaNDias(0) }
        assertThrows(IllegalArgumentException::class.java) { CadaNDias(-2) }
    }

    // ───────────── Días de la semana ─────────────

    @Test
    fun `fin de semana`() {
        val regla = DiasDeLaSemana(setOf(SATURDAY, SUNDAY))
        val inicio = d("2026-12-01")
        assertTrue(Calendario.ocurre(regla, d("2026-12-19"), inicio)) // sábado
        assertTrue(Calendario.ocurre(regla, d("2026-12-20"), inicio)) // domingo
        assertFalse(Calendario.ocurre(regla, d("2026-12-18"), inicio)) // viernes
        assertEquals(d("2026-12-19"), Calendario.siguiente(regla, d("2026-12-14"), inicio))
    }

    @Test
    fun `ocurrencias de fin de semana en un mes`() {
        val regla = DiasDeLaSemana(setOf(SATURDAY, SUNDAY))
        val lista = Calendario.ocurrencias(regla, d("2026-12-01"), d("2026-12-31"), d("2026-01-01"))
        assertEquals(
            listOf("2026-12-05", "2026-12-06", "2026-12-12", "2026-12-13",
                "2026-12-19", "2026-12-20", "2026-12-26", "2026-12-27").map(::d),
            lista,
        )
    }

    // ───────────── Días del mes ─────────────

    @Test
    fun `el 1 y el 15 de cada mes`() {
        val regla = DiasDelMes(setOf(1, 15))
        val lista = Calendario.ocurrencias(regla, d("2026-01-01"), d("2026-02-28"), d("2026-01-01"))
        assertEquals(listOf("2026-01-01", "2026-01-15", "2026-02-01", "2026-02-15").map(::d), lista)
    }

    @Test
    fun `el 31 cae el ultimo dia en meses cortos`() {
        val regla = DiasDelMes(setOf(31))
        val inicio = d("2026-01-01")
        assertTrue(Calendario.ocurre(regla, d("2026-04-30"), inicio))
        assertTrue(Calendario.ocurre(regla, d("2026-02-28"), inicio))
        assertTrue(Calendario.ocurre(regla, d("2028-02-29"), inicio)) // bisiesto
        assertFalse(Calendario.ocurre(regla, d("2028-02-28"), inicio))
    }

    @Test
    fun `el 30 y el 31 en febrero caen el mismo dia sin repetirse`() {
        val regla = DiasDelMes(setOf(30, 31))
        val lista = Calendario.ocurrencias(regla, d("2026-02-01"), d("2026-02-28"), d("2026-01-01"))
        assertEquals(listOf(d("2026-02-28")), lista)
    }

    @Test
    fun `primer dia del mes`() {
        assertEquals(d("2027-01-01"), Calendario.siguiente(DiasDelMes.PRIMER_DIA, d("2026-12-18"), d("2026-01-01")))
    }

    @Test
    fun `dias del mes rechaza dias fuera de rango`() {
        assertThrows(IllegalArgumentException::class.java) { DiasDelMes(setOf(0)) }
        assertThrows(IllegalArgumentException::class.java) { DiasDelMes(setOf(32)) }
        assertThrows(IllegalArgumentException::class.java) { DiasDelMes(emptySet()) }
    }

    // ───────────── Último día del mes ─────────────

    @Test
    fun `ultimo dia del mes incluido febrero bisiesto`() {
        val lista = Calendario.ocurrencias(UltimoDiaDelMes, d("2028-01-01"), d("2028-04-30"), d("2028-01-01"))
        assertEquals(listOf("2028-01-31", "2028-02-29", "2028-03-31", "2028-04-30").map(::d), lista)
    }

    // ───────────── N-ésimo día de la semana del mes ─────────────

    @Test
    fun `primer lunes de cada mes`() {
        val regla = DiaDeLaSemanaDelMes(1, MONDAY)
        val lista = Calendario.ocurrencias(regla, d("2026-01-01"), d("2026-03-31"), d("2026-01-01"))
        assertEquals(listOf("2026-01-05", "2026-02-02", "2026-03-02").map(::d), lista)
    }

    @Test
    fun `primer lunes de diciembre 2026`() {
        assertEquals(
            d("2026-12-07"),
            Calendario.siguiente(DiaDeLaSemanaDelMes(1, MONDAY), d("2026-12-01"), d("2026-01-01")),
        )
    }

    @Test
    fun `tercer martes`() {
        val regla = DiaDeLaSemanaDelMes(3, TUESDAY)
        assertEquals(d("2026-12-15"), Calendario.siguiente(regla, d("2026-12-01"), d("2026-01-01")))
    }

    @Test
    fun `ultimo viernes de cada mes`() {
        val regla = DiaDeLaSemanaDelMes(DiaDeLaSemanaDelMes.ULTIMA, FRIDAY)
        val lista = Calendario.ocurrencias(regla, d("2026-01-01"), d("2026-04-30"), d("2026-01-01"))
        assertEquals(listOf("2026-01-30", "2026-02-27", "2026-03-27", "2026-04-24").map(::d), lista)
        assertEquals(d("2026-12-25"), Calendario.siguiente(regla, d("2026-12-01"), d("2026-01-01")))
    }

    @Test
    fun `semana invalida`() {
        assertThrows(IllegalArgumentException::class.java) { DiaDeLaSemanaDelMes(0, MONDAY) }
        assertThrows(IllegalArgumentException::class.java) { DiaDeLaSemanaDelMes(5, MONDAY) }
    }

    // ───────────── Fechas cada año ─────────────

    @Test
    fun `fechas especificas se repiten cada anio`() {
        val regla = FechasCadaAnio(
            setOf(MonthDay.of(Month.MARCH, 10), MonthDay.of(Month.MAY, 15), MonthDay.of(Month.JUNE, 21)),
        )
        val inicio = d("2026-01-01")
        assertEquals(d("2027-03-10"), Calendario.siguiente(regla, d("2026-12-18"), inicio))
        val lista = Calendario.ocurrencias(regla, d("2026-01-01"), d("2027-12-31"), inicio)
        assertEquals(
            listOf("2026-03-10", "2026-05-15", "2026-06-21", "2027-03-10", "2027-05-15", "2027-06-21").map(::d),
            lista,
        )
    }

    @Test
    fun `29 de febrero cae el 28 en anios no bisiestos`() {
        val regla = FechasCadaAnio(setOf(MonthDay.of(Month.FEBRUARY, 29)))
        val inicio = d("2026-01-01")
        assertTrue(Calendario.ocurre(regla, d("2027-02-28"), inicio))
        assertTrue(Calendario.ocurre(regla, d("2028-02-29"), inicio))
        assertFalse(Calendario.ocurre(regla, d("2028-02-28"), inicio))
    }

    // ───────────── Ciclos ─────────────

    @Test
    fun `ciclo de 6 dias toca diario y rota`() {
        val ciclo = Ciclo(6)
        val inicio = d("2026-12-01")
        assertTrue(Calendario.ocurre(ciclo, d("2026-12-02"), inicio))
        assertEquals(1, Calendario.diaDelCiclo(ciclo, d("2026-12-01"), inicio))
        assertEquals(3, Calendario.diaDelCiclo(ciclo, d("2026-12-03"), inicio))
        assertEquals(6, Calendario.diaDelCiclo(ciclo, d("2026-12-06"), inicio))
        assertEquals(1, Calendario.diaDelCiclo(ciclo, d("2026-12-07"), inicio))
        assertEquals(1, Calendario.diaDelCiclo(ciclo, d("2026-12-25"), inicio))
        assertEquals(6, Calendario.diaDelCiclo(ciclo, d("2026-12-30"), inicio))
        assertNull(Calendario.diaDelCiclo(ciclo, d("2026-11-30"), inicio))
    }

    @Test
    fun `reiniciar el ciclo es empezar con otra fecha de inicio`() {
        val ciclo = Ciclo(6)
        assertEquals(1, Calendario.diaDelCiclo(ciclo, d("2026-12-18"), d("2026-12-18")))
    }

    @Test
    fun `ciclo invalido`() {
        assertThrows(IllegalArgumentException::class.java) { Ciclo(1) }
    }
}
