package io.github.ema3901.maibi.datos

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ema3901.maibi.core.regla.CadaNDias
import io.github.ema3901.maibi.core.regla.DiasDeLaSemana
import io.github.ema3901.maibi.datos.bd.EstadoRegistro
import io.github.ema3901.maibi.datos.bd.MaibiBD
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Pruebas del repositorio con una base de datos en memoria.
 * Corren en el emulador o el teléfono: `.\gradlew :app:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class RepositorioTest {

    private lateinit var bd: MaibiBD
    private val zona = ZoneId.of("America/Matamoros")

    private fun d(texto: String) = LocalDate.parse(texto)

    /** Un repositorio con el reloj fijo en [fechaHora]. */
    private fun repo(fechaHora: String) = Repositorio(
        bd.habitos(),
        reloj = Clock.fixed(LocalDateTime.parse(fechaHora).atZone(zona).toInstant(), zona),
    )

    @Before
    fun abrir() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        bd = Room.inMemoryDatabaseBuilder(context, MaibiBD::class.java).allowMainThreadQueries().build()
    }

    @After
    fun cerrar() = bd.close()

    @Test
    fun crear_y_ver_en_hoy() = runBlocking {
        val r = repo("2026-12-15T10:00")
        r.crearHabito("Vitaminas", CadaNDias(2), listOf(LocalTime.of(9, 0)), desde = d("2026-12-01"))

        val hoy = r.itemsDe(d("2026-12-15"))
        assertEquals(1, hoy.size)
        assertTrue(r.itemsDe(d("2026-12-16")).isEmpty())
    }

    @Test
    fun de_madrugada_sigue_siendo_ayer() {
        assertEquals(d("2026-12-15"), repo("2026-12-16T01:30").hoy())
        assertEquals(d("2026-12-16"), repo("2026-12-16T03:00").hoy())
    }

    @Test
    fun varias_horas_y_marcar() = runBlocking {
        val r = repo("2026-12-15T10:00")
        r.crearHabito("Crema", CadaNDias.DIARIO, listOf(LocalTime.of(21, 0), LocalTime.of(8, 0)), desde = d("2026-12-01"))

        val tomas = r.pendientesDe(d("2026-12-15"))
        assertEquals(listOf(LocalTime.of(8, 0), LocalTime.of(21, 0)), tomas.map { it.hora })

        r.marcar(tomas.first(), EstadoRegistro.HECHO)
        assertEquals(1, r.pendientesDe(d("2026-12-15")).size)

        r.deshacer(tomas.first())
        assertEquals(2, r.pendientesDe(d("2026-12-15")).size)
    }

    @Test
    fun mover_para_manana_solo_esa_vez() = runBlocking {
        val r = repo("2026-12-15T10:00")
        val id = r.crearHabito("Vitaminas", CadaNDias(2), listOf(LocalTime.of(9, 0)), desde = d("2026-12-01"))

        val toma = r.pendientesDe(d("2026-12-15")).single()
        assertTrue(r.puedeMover(toma))
        r.moverParaManana(toma)

        assertTrue(r.pendientesDe(d("2026-12-15")).isEmpty())
        assertEquals(d("2026-12-15"), r.pendientesDe(d("2026-12-16")).single().programada)
        // El calendario no se recorre: el 17 toca normal.
        assertEquals(d("2026-12-17"), r.pendientesDe(d("2026-12-17")).single().programada)
        assertEquals(id, r.pendientesDe(d("2026-12-17")).single().habitoId)
    }

    @Test
    fun no_se_puede_mover_un_diario() = runBlocking {
        val r = repo("2026-12-15T10:00")
        r.crearHabito("Bloqueador", CadaNDias.DIARIO, listOf(LocalTime.of(9, 0)), desde = d("2026-12-01"))
        assertFalse(r.puedeMover(r.pendientesDe(d("2026-12-15")).single()))
    }

    @Test
    fun racha_cuenta_ocurrencias() = runBlocking {
        val r = repo("2026-12-07T10:00")
        val id = r.crearHabito("Vitaminas", CadaNDias(2), listOf(LocalTime.of(9, 0)), desde = d("2026-12-01"))
        for (fecha in listOf("2026-12-01", "2026-12-03", "2026-12-05")) {
            r.marcar(r.pendientesDe(d(fecha)).single(), EstadoRegistro.HECHO)
        }
        val detalle = r.detalle(id, d("2026-12-07"))!!
        assertEquals(3, detalle.racha.actual)
        assertEquals(d("2026-12-07"), detalle.proxima)
    }

    @Test
    fun editar_la_regla_conserva_el_historial() = runBlocking {
        val r = repo("2026-12-10T10:00")
        val id = r.crearHabito("Ejercicio", CadaNDias.DIARIO, emptyList(), desde = d("2026-12-01"))
        r.marcar(r.pendientesDe(d("2026-12-09")).single(), EstadoRegistro.HECHO)

        r.editarHabito(id, "Ejercicio", DiasDeLaSemana(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)), emptyList())

        // 12 dic 2026 es sábado; el 11 (viernes) ya no toca.
        assertTrue(r.itemsDe(d("2026-12-11")).isEmpty())
        assertEquals(1, r.itemsDe(d("2026-12-12")).size)
        // Lo de antes se conserva.
        assertEquals(1, r.detalle(id, d("2026-12-10"))!!.historial.size)
    }

    @Test
    fun pausar_y_reanudar() = runBlocking {
        val r = repo("2026-12-15T10:00")
        val id = r.crearHabito("Vitaminas", CadaNDias.DIARIO, listOf(LocalTime.of(9, 0)), desde = d("2026-12-01"))
        r.pausar(id)
        assertTrue(r.itemsDe(d("2026-12-15")).isEmpty())
        assertTrue(r.detalle(id, d("2026-12-15"))!!.pausado)
        r.reanudar(id)
        assertEquals(1, r.itemsDe(d("2026-12-15")).size)
    }

    @Test
    fun cerrar_dia_marca_no_hecho() = runBlocking {
        val r = repo("2026-12-15T23:00")
        r.crearHabito("Crema", CadaNDias.DIARIO, listOf(LocalTime.of(21, 0)), desde = d("2026-12-01"))
        r.cerrarDia(d("2026-12-15"))
        assertTrue(r.pendientesDe(d("2026-12-15")).isEmpty())
    }
}
