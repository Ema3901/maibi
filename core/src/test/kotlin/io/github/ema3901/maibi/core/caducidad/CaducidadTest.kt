package io.github.ema3901.maibi.core.caducidad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class CaducidadTest {

    private fun d(texto: String) = LocalDate.parse(texto)

    @Test
    fun `sin datos no hay fecha`() {
        val info = Caducidad.info(DatosCaducidad(), d("2026-12-18"))
        assertEquals(EstadoCaducidad.SIN_FECHA, info.estado)
        assertNull(info.fechaLimite)
        assertNull(info.diasRestantes)
    }

    @Test
    fun `apertura sin duracion no da fecha`() {
        assertNull(Caducidad.fechaLimite(DatosCaducidad(apertura = d("2026-12-01"))))
    }

    @Test
    fun `apertura mas 12 meses`() {
        assertEquals(d("2027-12-01"), Caducidad.fechaLimite(DatosCaducidad(d("2026-12-01"), 12)))
    }

    @Test
    fun `abierto un 31 de enero mas 1 mes cae a fin de febrero`() {
        assertEquals(d("2027-02-28"), Caducidad.fechaLimite(DatosCaducidad(d("2027-01-31"), 1)))
    }

    @Test
    fun `gana la fecha mas cercana`() {
        val porApertura = DatosCaducidad(d("2026-06-01"), 12, impresa = d("2027-03-01"))
        assertEquals(d("2027-03-01"), Caducidad.fechaLimite(porApertura))
        val porImpresa = DatosCaducidad(d("2026-06-01"), 6, impresa = d("2027-03-01"))
        assertEquals(d("2026-12-01"), Caducidad.fechaLimite(porImpresa))
    }

    @Test
    fun `solo impresa`() {
        assertEquals(d("2027-05-10"), Caducidad.fechaLimite(DatosCaducidad(impresa = d("2027-05-10"))))
    }

    @Test
    fun `estados segun los dias que faltan`() {
        val datos = DatosCaducidad(impresa = d("2027-01-15"))
        // 15 ene 2027 - 18 dic 2026 = 28 días.
        assertEquals(EstadoCaducidad.VIGENTE, Caducidad.info(datos, d("2026-12-18")).estado)
        assertEquals(28L, Caducidad.info(datos, d("2026-12-18")).diasRestantes)
        // 14 días antes ya está por caducar.
        assertEquals(EstadoCaducidad.POR_CADUCAR, Caducidad.info(datos, d("2027-01-01")).estado)
        assertEquals(EstadoCaducidad.VIGENTE, Caducidad.info(datos, d("2026-12-31")).estado)
        // El mismo día todavía se puede usar.
        assertEquals(EstadoCaducidad.POR_CADUCAR, Caducidad.info(datos, d("2027-01-15")).estado)
        assertEquals(0L, Caducidad.info(datos, d("2027-01-15")).diasRestantes)
        // Al día siguiente, caducado.
        val caducado = Caducidad.info(datos, d("2027-01-16"))
        assertEquals(EstadoCaducidad.CADUCADO, caducado.estado)
        assertEquals(-1L, caducado.diasRestantes)
    }

    @Test
    fun `dias de aviso configurables`() {
        val datos = DatosCaducidad(impresa = d("2027-01-15"))
        assertEquals(EstadoCaducidad.POR_CADUCAR, Caducidad.info(datos, d("2026-12-18"), diasAviso = 30).estado)
    }

    @Test
    fun `fechas de aviso`() {
        val datos = DatosCaducidad(impresa = d("2027-01-15"))
        assertEquals(listOf(d("2027-01-01"), d("2027-01-15")), Caducidad.fechasDeAviso(datos))
        assertEquals(listOf(d("2027-01-15")), Caducidad.fechasDeAviso(datos, diasAviso = 0))
        assertEquals(emptyList<LocalDate>(), Caducidad.fechasDeAviso(DatosCaducidad()))
    }

    @Test
    fun `meses invalidos`() {
        assertThrows(IllegalArgumentException::class.java) { DatosCaducidad(mesesTrasAbrir = 0) }
    }
}
