package io.github.ema3901.maibi.core.rutina

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RutinasTest {

    private val manana = listOf(
        Paso(1, "Lavar cara"),
        Paso(2, "Bloqueador"),
        Paso(3, "Crema corporal"),
        Paso(4, "Uniq One"),
        Paso(5, "Spray fijador", obligatorio = false, instruccion = "Solo si hace falta"),
    )

    @Test
    fun `avance inicial`() {
        val avance = Rutinas.avance(manana, emptySet())
        assertEquals(0, avance.obligatoriosHechos)
        assertEquals(4, avance.obligatoriosTotal)
        assertEquals(1, avance.opcionalesTotal)
        assertFalse(avance.completa)
        assertEquals("0 de 5", avance.resumen)
    }

    @Test
    fun `completa sin los opcionales`() {
        val avance = Rutinas.avance(manana, setOf(1, 2, 3, 4))
        assertTrue(avance.completa)
        assertEquals("4 de 5", avance.resumen)
    }

    @Test
    fun `hecho desde la notificacion marca solo obligatorios`() {
        val hechos = Rutinas.marcarTodo(manana, setOf(5))
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L), hechos)
        assertEquals(setOf(1L, 2L, 3L, 4L), Rutinas.marcarTodo(manana, emptySet()))
    }

    @Test
    fun `siguiente paso en orden`() {
        assertEquals(1L, Rutinas.siguientePaso(manana, emptySet())?.id)
        assertEquals(3L, Rutinas.siguientePaso(manana, setOf(1, 2))?.id)
        assertNull(Rutinas.siguientePaso(manana, setOf(1, 2, 3, 4, 5)))
    }

    @Test
    fun `rutina sin obligatorios esta completa`() {
        assertTrue(Rutinas.avance(listOf(Paso(1, "Perfume", obligatorio = false)), emptySet()).completa)
    }

    @Test
    fun `paso invalido`() {
        assertThrows(IllegalArgumentException::class.java) { Paso(1, " ") }
        assertThrows(IllegalArgumentException::class.java) { Paso(1, "Mascarilla", minutos = 0) }
    }
}
