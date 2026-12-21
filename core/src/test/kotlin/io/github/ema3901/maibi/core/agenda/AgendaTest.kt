package io.github.ema3901.maibi.core.agenda

import io.github.ema3901.maibi.core.regla.CadaNDias
import io.github.ema3901.maibi.core.regla.DiasDeLaSemana
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.LocalDate

class AgendaTest {

    private fun d(texto: String) = LocalDate.parse(texto)

    private val vitaminas = PlanCalendario(CadaNDias(2), inicio = d("2026-12-01"))

    @Test
    fun `sin movimientos la ocurrencia es la del dia`() {
        assertEquals(listOf(Ocurrencia(d("2026-12-15"), d("2026-12-15"))), Agenda.ocurrenciasEn(vitaminas, d("2026-12-15")))
        assertTrue(Agenda.ocurrenciasEn(vitaminas, d("2026-12-16")).isEmpty())
    }

    @Test
    fun `mover para manana mueve solo esa vez`() {
        val plan = Agenda.moverParaManana(vitaminas, d("2026-12-15"))

        // El 15 ya no toca; el 16 toca la del 15 (movida).
        assertTrue(Agenda.ocurrenciasEn(plan, d("2026-12-15")).isEmpty())
        val del16 = Agenda.ocurrenciasEn(plan, d("2026-12-16")).single()
        assertEquals(d("2026-12-15"), del16.programada)
        assertTrue(del16.movida)

        // El resto del calendario NO se recorre: el 17 toca normal.
        assertEquals(listOf(Ocurrencia(d("2026-12-17"), d("2026-12-17"))), Agenda.ocurrenciasEn(plan, d("2026-12-17")))
    }

    @Test
    fun `mover dos veces la misma ocurrencia`() {
        val plan = Agenda.moverParaManana(Agenda.moverParaManana(vitaminas, d("2026-12-15")), d("2026-12-15"))
        assertTrue(Agenda.ocurrenciasEn(plan, d("2026-12-16")).isEmpty())
        // El 17 toca la suya y la del 15 movida dos veces.
        assertEquals(
            listOf(Ocurrencia(d("2026-12-17"), d("2026-12-17")), Ocurrencia(d("2026-12-15"), d("2026-12-17"))),
            Agenda.ocurrenciasEn(plan, d("2026-12-17")),
        )
    }

    @Test
    fun `ocurrencias en rango incluye las movidas en su fecha efectiva`() {
        val plan = Agenda.moverParaManana(vitaminas, d("2026-12-15"))
        val lista = Agenda.ocurrencias(plan, d("2026-12-13"), d("2026-12-17"))
        assertEquals(
            listOf(
                Ocurrencia(d("2026-12-13"), d("2026-12-13")),
                Ocurrencia(d("2026-12-15"), d("2026-12-16")),
                Ocurrencia(d("2026-12-17"), d("2026-12-17")),
            ),
            lista,
        )
    }

    @Test
    fun `mover tiene sentido solo si manana no toca ya`() {
        assertTrue(Agenda.moverTieneSentido(vitaminas, d("2026-12-15"))) // cada 2 días: el 16 no toca
        val diario = PlanCalendario(CadaNDias.DIARIO, inicio = d("2026-12-01"))
        assertFalse(Agenda.moverTieneSentido(diario, d("2026-12-15")))
        // Fin de semana: mover el sábado al domingo no tiene sentido; el domingo al lunes sí.
        val ejercicio = PlanCalendario(DiasDeLaSemana(setOf(SATURDAY, SUNDAY)), inicio = d("2026-12-01"))
        assertFalse(Agenda.moverTieneSentido(ejercicio, d("2026-12-19")))
        assertTrue(Agenda.moverTieneSentido(ejercicio, d("2026-12-20")))
    }

    @Test
    fun `siguiente fecha`() {
        assertEquals(d("2026-12-17"), Agenda.siguienteFecha(vitaminas, d("2026-12-16")))
        val plan = Agenda.moverParaManana(vitaminas, d("2026-12-15"))
        assertEquals(d("2026-12-16"), Agenda.siguienteFecha(plan, d("2026-12-16")))
    }

    // ───────────── Pausas ─────────────

    @Test
    fun `en pausa no toca nada`() {
        val plan = vitaminas.copy(pausas = listOf(Pausa(d("2026-12-20"), d("2026-12-27"))))
        assertTrue(Agenda.ocurrenciasEn(plan, d("2026-12-21")).isEmpty())
        assertTrue(Agenda.ocurrenciasEn(plan, d("2026-12-27")).isEmpty())
        assertEquals(1, Agenda.ocurrenciasEn(plan, d("2026-12-19")).size)
        // Al terminar la pausa sigue el calendario original (cada 2 días desde el 1): el 29.
        assertEquals(d("2026-12-29"), Agenda.siguienteFecha(plan, d("2026-12-20")))
    }

    @Test
    fun `pausa sin fin`() {
        val plan = vitaminas.copy(pausas = listOf(Pausa(d("2026-12-20"), null)))
        assertNull(Agenda.siguienteFecha(plan, d("2026-12-20")))
    }

    @Test
    fun `pausa invalida`() {
        assertThrows(IllegalArgumentException::class.java) { Pausa(d("2026-12-20"), d("2026-12-19")) }
    }
}
