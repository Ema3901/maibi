package io.github.ema3901.maibi.core.racha

import io.github.ema3901.maibi.core.racha.Resultado.CUMPLIDA
import io.github.ema3901.maibi.core.racha.Resultado.FALLADA
import io.github.ema3901.maibi.core.racha.Resultado.NEUTRA
import io.github.ema3901.maibi.core.racha.Resultado.PENDIENTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RachasTest {

    @Test
    fun `sin historial no hay racha`() {
        assertEquals(Racha(0, 0), Rachas.calcular(emptyList()))
    }

    @Test
    fun `cuenta ocurrencias seguidas`() {
        assertEquals(Racha(5, 5), Rachas.calcular(List(5) { CUMPLIDA }))
    }

    @Test
    fun `fallar reinicia la actual pero conserva la mejor`() {
        val r = Rachas.calcular(listOf(CUMPLIDA, CUMPLIDA, CUMPLIDA, FALLADA, CUMPLIDA, CUMPLIDA))
        assertEquals(Racha(2, 3), r)
    }

    @Test
    fun `la de hoy pendiente no rompe la racha`() {
        assertEquals(Racha(3, 3), Rachas.calcular(listOf(CUMPLIDA, CUMPLIDA, CUMPLIDA, PENDIENTE)))
    }

    @Test
    fun `pausa o archivo no rompe la racha y al volver continua`() {
        assertEquals(Racha(4, 4), Rachas.calcular(listOf(CUMPLIDA, CUMPLIDA, NEUTRA, NEUTRA, CUMPLIDA, CUMPLIDA)))
    }

    @Test
    fun `fallar al final deja la actual en cero`() {
        assertEquals(Racha(0, 2), Rachas.calcular(listOf(CUMPLIDA, CUMPLIDA, FALLADA)))
    }

    // ───────────── Combinar tomas del día ─────────────

    @Test
    fun `combinar tomas`() {
        assertEquals(CUMPLIDA, Rachas.combinar(listOf(CUMPLIDA, CUMPLIDA)))
        assertEquals(FALLADA, Rachas.combinar(listOf(CUMPLIDA, FALLADA)))
        assertEquals(PENDIENTE, Rachas.combinar(listOf(CUMPLIDA, PENDIENTE)))
        assertEquals(FALLADA, Rachas.combinar(listOf(FALLADA, PENDIENTE)))
        assertEquals(NEUTRA, Rachas.combinar(listOf(NEUTRA)))
        assertEquals(NEUTRA, Rachas.combinar(emptyList()))
        assertEquals(CUMPLIDA, Rachas.combinar(listOf(CUMPLIDA, NEUTRA)))
    }

    // ───────────── Por meta ─────────────

    @Test
    fun `por meta`() {
        assertEquals(CUMPLIDA, Rachas.porMeta(hechas = 3, meta = 3, periodoTerminado = false))
        assertEquals(CUMPLIDA, Rachas.porMeta(hechas = 4, meta = 3, periodoTerminado = true))
        assertEquals(PENDIENTE, Rachas.porMeta(hechas = 1, meta = 3, periodoTerminado = false))
        assertEquals(FALLADA, Rachas.porMeta(hechas = 1, meta = 3, periodoTerminado = true))
    }

    // ───────────── Porcentaje ─────────────

    @Test
    fun `porcentaje ignora pendientes y neutras`() {
        assertEquals(75, Rachas.porcentaje(listOf(CUMPLIDA, CUMPLIDA, CUMPLIDA, FALLADA, PENDIENTE, NEUTRA)))
        assertEquals(67, Rachas.porcentaje(listOf(CUMPLIDA, CUMPLIDA, FALLADA)))
        assertEquals(100, Rachas.porcentaje(listOf(CUMPLIDA)))
        assertNull(Rachas.porcentaje(listOf(PENDIENTE, NEUTRA)))
    }
}
