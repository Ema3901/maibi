package io.github.ema3901.maibi.core.caducidad

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Datos de caducidad de un producto. Todos son opcionales: el usuario puede no saberlos. */
data class DatosCaducidad(
    /** Cuándo se abrió. */
    val apertura: LocalDate? = null,
    /** Cuánto dura después de abierto (el símbolo del botecito con "12M"). */
    val mesesTrasAbrir: Int? = null,
    /** Fecha de caducidad impresa en el empaque. */
    val impresa: LocalDate? = null,
) {
    init {
        require(mesesTrasAbrir == null || mesesTrasAbrir in 1..120) {
            "mesesTrasAbrir debe estar entre 1 y 120 (llegó $mesesTrasAbrir)"
        }
    }
}

enum class EstadoCaducidad { SIN_FECHA, VIGENTE, POR_CADUCAR, CADUCADO }

data class InfoCaducidad(
    val estado: EstadoCaducidad,
    val fechaLimite: LocalDate?,
    /** Días que faltan (negativo si ya caducó). Null si no hay fecha. */
    val diasRestantes: Long?,
)

object Caducidad {

    const val DIAS_AVISO_POR_DEFECTO = 14

    /**
     * La fecha límite es la más cercana entre *apertura + meses* y la *caducidad impresa*.
     * Si falta la apertura o la duración, solo cuenta la impresa. Si no hay nada, no hay fecha.
     */
    fun fechaLimite(datos: DatosCaducidad): LocalDate? {
        val porApertura = if (datos.apertura != null && datos.mesesTrasAbrir != null) {
            datos.apertura.plusMonths(datos.mesesTrasAbrir.toLong())
        } else {
            null
        }
        return listOfNotNull(porApertura, datos.impresa).minOrNull()
    }

    /**
     * Estado en [hoy]. Es [EstadoCaducidad.POR_CADUCAR] desde [diasAviso] días antes de la fecha límite;
     * el día de la fecha límite todavía se puede usar y desde el día siguiente es [EstadoCaducidad.CADUCADO].
     */
    fun info(datos: DatosCaducidad, hoy: LocalDate, diasAviso: Int = DIAS_AVISO_POR_DEFECTO): InfoCaducidad {
        require(diasAviso >= 0) { "diasAviso no puede ser negativo (llegó $diasAviso)" }
        val limite = fechaLimite(datos) ?: return InfoCaducidad(EstadoCaducidad.SIN_FECHA, null, null)
        val dias = ChronoUnit.DAYS.between(hoy, limite)
        val estado = when {
            dias < 0 -> EstadoCaducidad.CADUCADO
            dias <= diasAviso -> EstadoCaducidad.POR_CADUCAR
            else -> EstadoCaducidad.VIGENTE
        }
        return InfoCaducidad(estado, limite, dias)
    }

    /** Días en los que hay que notificar: [diasAviso] días antes y el mismo día de la fecha límite. */
    fun fechasDeAviso(datos: DatosCaducidad, diasAviso: Int = DIAS_AVISO_POR_DEFECTO): List<LocalDate> {
        val limite = fechaLimite(datos) ?: return emptyList()
        return listOf(limite.minusDays(diasAviso.toLong()), limite).distinct()
    }
}
