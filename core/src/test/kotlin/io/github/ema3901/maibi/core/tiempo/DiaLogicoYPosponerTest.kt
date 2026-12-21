package io.github.ema3901.maibi.core.tiempo

import io.github.ema3901.maibi.core.recordatorio.OpcionPosponer
import io.github.ema3901.maibi.core.recordatorio.Posponer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class DiaLogicoYPosponerTest {

    private fun dt(texto: String) = LocalDateTime.parse(texto)
    private fun d(texto: String) = LocalDate.parse(texto)
    private val dia = DiaLogico(LocalTime.of(3, 0))
    private val noche = LocalTime.of(20, 0)

    // ───────────── Día lógico ─────────────

    @Test
    fun `de madrugada cuenta para el dia anterior`() {
        assertEquals(d("2026-12-18"), dia.fechaDe(dt("2026-12-19T01:30")))
        assertEquals(d("2026-12-18"), dia.fechaDe(dt("2026-12-19T02:59")))
        assertEquals(d("2026-12-19"), dia.fechaDe(dt("2026-12-19T03:00")))
        assertEquals(d("2026-12-18"), dia.fechaDe(dt("2026-12-18T23:59")))
    }

    @Test
    fun `con fin a medianoche es el dia del calendario`() {
        val medianoche = DiaLogico(LocalTime.MIDNIGHT)
        assertEquals(d("2026-12-19"), medianoche.fechaDe(dt("2026-12-19T00:10")))
    }

    @Test
    fun `momento real de una hora del dia logico`() {
        assertEquals(dt("2026-12-18T21:00"), dia.momentoDe(d("2026-12-18"), LocalTime.of(21, 0)))
        assertEquals(dt("2026-12-19T00:30"), dia.momentoDe(d("2026-12-18"), LocalTime.of(0, 30)))
    }

    @Test
    fun `fin del dia logico`() {
        assertEquals(dt("2026-12-19T03:00"), dia.finDe(d("2026-12-18")))
    }

    @Test
    fun `fin del dia debe ser en la manana`() {
        assertThrows(IllegalArgumentException::class.java) { DiaLogico(LocalTime.of(13, 0)) }
    }

    // ───────────── Posponer ─────────────

    @Test
    fun `de dia se ofrece recordar en la noche`() {
        val ahora = dt("2026-12-18T16:00")
        assertEquals(OpcionPosponer.EN_LA_NOCHE, Posponer.opcion(ahora, noche, dia))
        assertEquals(dt("2026-12-18T20:00"), Posponer.nuevoMomento(ahora, noche, dia))
    }

    @Test
    fun `de noche se ofrece recordar en una hora`() {
        val ahora = dt("2026-12-18T20:00")
        assertEquals(OpcionPosponer.EN_UNA_HORA, Posponer.opcion(ahora, noche, dia))
        assertEquals(dt("2026-12-18T21:00"), Posponer.nuevoMomento(ahora, noche, dia))
    }

    @Test
    fun `de madrugada tambien es en una hora`() {
        val ahora = dt("2026-12-19T01:00")
        assertEquals(OpcionPosponer.EN_UNA_HORA, Posponer.opcion(ahora, noche, dia))
        assertEquals(dt("2026-12-19T02:00"), Posponer.nuevoMomento(ahora, noche, dia))
    }

    @Test
    fun `temprano en la manana es en la noche`() {
        assertEquals(OpcionPosponer.EN_LA_NOCHE, Posponer.opcion(dt("2026-12-18T07:00"), noche, dia))
    }
}
