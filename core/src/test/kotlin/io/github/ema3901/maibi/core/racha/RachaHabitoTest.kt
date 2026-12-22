package io.github.ema3901.maibi.core.racha

import io.github.ema3901.maibi.core.agenda.Ocurrencia
import io.github.ema3901.maibi.core.racha.Marca.FALLADA
import io.github.ema3901.maibi.core.racha.Marca.HECHA
import io.github.ema3901.maibi.core.regla.IntervaloFlexible
import io.github.ema3901.maibi.core.regla.VecesPorSemana
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek.MONDAY
import java.time.LocalDate

/** 30 nov 2026 y 7 y 14 dic 2026 son lunes. */
class RachaHabitoTest {

    private fun d(texto: String) = LocalDate.parse(texto)
    private fun oc(texto: String) = Ocurrencia(d(texto), d(texto))

    // ───────────── Calendario ─────────────

    private val cadaDos = listOf("2026-12-01", "2026-12-03", "2026-12-05", "2026-12-07").map(::oc)

    @Test
    fun `sin registro en un dia pasado rompe la racha y hoy pendiente no`() {
        val marcas = mapOf(d("2026-12-01") to listOf(HECHA), d("2026-12-05") to listOf(HECHA))
        assertEquals(Racha(1, 1), RachaHabito.calendario(cadaDos, marcas, 1, hoy = d("2026-12-07")))
    }

    @Test
    fun `hoy con varias tomas solo cuenta al completarlas`() {
        val base = mapOf(
            d("2026-12-01") to listOf(HECHA),
            d("2026-12-03") to listOf(HECHA),
            d("2026-12-05") to listOf(HECHA),
        )
        val hoy = d("2026-12-07")
        assertEquals(Racha(3, 3), RachaHabito.calendario(cadaDos, base + (hoy to listOf(HECHA)), 2, hoy))
        assertEquals(Racha(4, 4), RachaHabito.calendario(cadaDos, base + (hoy to listOf(HECHA, HECHA)), 2, hoy))
        assertEquals(Racha(0, 3), RachaHabito.calendario(cadaDos, base + (hoy to listOf(FALLADA)), 2, hoy))
    }

    @Test
    fun `ocurrencia movida y cumplida no rompe`() {
        val ocurrencias = listOf(oc("2026-12-01"), Ocurrencia(d("2026-12-03"), d("2026-12-04")), oc("2026-12-05"))
        val marcas = mapOf(
            d("2026-12-01") to listOf(HECHA),
            d("2026-12-03") to listOf(HECHA),
            d("2026-12-05") to listOf(HECHA),
        )
        assertEquals(Racha(3, 3), RachaHabito.calendario(ocurrencias, marcas, 1, hoy = d("2026-12-06")))
    }

    @Test
    fun `ocurrencias futuras no cuentan`() {
        val marcas = mapOf(d("2026-12-01") to listOf(HECHA))
        assertEquals(Racha(1, 1), RachaHabito.calendario(cadaDos, marcas, 1, hoy = d("2026-12-02")))
    }

    // ───────────── Veces por semana ─────────────

    private val dosPorSemana = VecesPorSemana(2)

    @Test
    fun `semanas cumplidas y una fallada`() {
        val hechos = listOf("2026-12-01", "2026-12-03", "2026-12-08", "2026-12-14", "2026-12-15").map(::d)
        val r = RachaHabito.vecesPorSemana(dosPorSemana, d("2026-11-30"), d("2026-12-18"), hechos, MONDAY)
        assertEquals(Racha(1, 1), r)
    }

    @Test
    fun `la semana actual incompleta no rompe`() {
        val hechos = listOf("2026-12-01", "2026-12-03", "2026-12-08", "2026-12-10", "2026-12-14").map(::d)
        val r = RachaHabito.vecesPorSemana(dosPorSemana, d("2026-11-30"), d("2026-12-18"), hechos, MONDAY)
        assertEquals(Racha(2, 2), r)
    }

    @Test
    fun `todas las semanas cumplidas`() {
        val hechos = listOf("2026-12-01", "2026-12-03", "2026-12-08", "2026-12-10", "2026-12-14", "2026-12-16").map(::d)
        val r = RachaHabito.vecesPorSemana(dosPorSemana, d("2026-11-30"), d("2026-12-18"), hechos, MONDAY)
        assertEquals(Racha(3, 3), r)
    }

    // ───────────── Intervalo ─────────────

    private val peelOff = IntervaloFlexible(7, 10)

    @Test
    fun `intervalo dentro del maximo suma`() {
        val hechos = listOf("2026-12-01", "2026-12-09", "2026-12-18").map(::d)
        assertEquals(Racha(3, 3), RachaHabito.intervalo(peelOff, hechos, d("2026-12-20")))
    }

    @Test
    fun `si ya paso el maximo la actual es cero`() {
        val hechos = listOf("2026-12-01", "2026-12-09", "2026-12-18").map(::d)
        assertEquals(Racha(0, 3), RachaHabito.intervalo(peelOff, hechos, d("2026-12-30")))
    }

    @Test
    fun `un hueco largo reinicia`() {
        val hechos = listOf("2026-12-01", "2026-12-15", "2026-12-20").map(::d)
        assertEquals(Racha(2, 2), RachaHabito.intervalo(peelOff, hechos, d("2026-12-21")))
    }

    @Test
    fun `sin hechos no hay racha`() {
        assertEquals(Racha(0, 0), RachaHabito.intervalo(peelOff, emptyList(), d("2026-12-21")))
    }
}
