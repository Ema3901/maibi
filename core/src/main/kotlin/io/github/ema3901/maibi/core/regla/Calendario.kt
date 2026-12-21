package io.github.ema3901.maibi.core.regla

import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Cálculos de fechas para las reglas de calendario.
 *
 * Todas las funciones reciben la fecha de [inicio] de la regla: antes de esa fecha nunca toca,
 * y [CadaNDias] y [Ciclo] cuentan a partir de ella.
 */
object Calendario {

    /**
     * Cualquier regla de calendario (salvo [CadaNDias], que se calcula directo) ocurre
     * al menos una vez cada 366 días, así que buscar 400 días siempre alcanza.
     */
    private const val BUSQUEDA_MAXIMA_DIAS = 400

    /** ¿Toca en [fecha]? */
    fun ocurre(regla: ReglaCalendario, fecha: LocalDate, inicio: LocalDate): Boolean {
        if (fecha.isBefore(inicio)) return false
        return when (regla) {
            is CadaNDias -> ChronoUnit.DAYS.between(inicio, fecha) % regla.n == 0L
            is Ciclo -> true
            is DiasDeLaSemana -> fecha.dayOfWeek in regla.dias
            is DiasDelMes -> regla.dias.any { minOf(it, fecha.lengthOfMonth()) == fecha.dayOfMonth }
            UltimoDiaDelMes -> fecha.dayOfMonth == fecha.lengthOfMonth()
            is DiaDeLaSemanaDelMes -> fecha == nesimoDiaDelMes(fecha, regla)
            is FechasCadaAnio -> regla.fechas.any { enAnio(it, fecha.year) == fecha }
        }
    }

    /** Primera fecha igual o posterior a [desde] en la que toca. */
    fun siguiente(regla: ReglaCalendario, desde: LocalDate, inicio: LocalDate): LocalDate {
        val base = if (desde.isBefore(inicio)) inicio else desde
        if (regla is CadaNDias) {
            val resto = ChronoUnit.DAYS.between(inicio, base) % regla.n
            return if (resto == 0L) base else base.plusDays(regla.n - resto)
        }
        var fecha = base
        repeat(BUSQUEDA_MAXIMA_DIAS) {
            if (ocurre(regla, fecha, inicio)) return fecha
            fecha = fecha.plusDays(1)
        }
        error("La regla $regla no ocurre en $BUSQUEDA_MAXIMA_DIAS días desde $base")
    }

    /** Primera fecha estrictamente posterior a [fecha] en la que toca. */
    fun siguienteDespuesDe(regla: ReglaCalendario, fecha: LocalDate, inicio: LocalDate): LocalDate =
        siguiente(regla, fecha.plusDays(1), inicio)

    /** Todas las fechas en las que toca entre [desde] y [hasta] (ambas incluidas). */
    fun ocurrencias(
        regla: ReglaCalendario,
        desde: LocalDate,
        hasta: LocalDate,
        inicio: LocalDate,
    ): List<LocalDate> {
        val resultado = mutableListOf<LocalDate>()
        var fecha = siguiente(regla, desde, inicio)
        while (!fecha.isAfter(hasta)) {
            resultado += fecha
            fecha = siguienteDespuesDe(regla, fecha, inicio)
        }
        return resultado
    }

    /** Día del ciclo (de 1 a [Ciclo.longitud]) en [fecha], o null si es antes del inicio. */
    fun diaDelCiclo(ciclo: Ciclo, fecha: LocalDate, inicio: LocalDate): Int? {
        if (fecha.isBefore(inicio)) return null
        return (ChronoUnit.DAYS.between(inicio, fecha) % ciclo.longitud).toInt() + 1
    }

    /** La fecha de [dia] en [anio]. El 29 de febrero cae el 28 en años no bisiestos. */
    fun enAnio(dia: MonthDay, anio: Int): LocalDate = dia.atYear(anio)

    private fun nesimoDiaDelMes(fecha: LocalDate, regla: DiaDeLaSemanaDelMes): LocalDate {
        val primero = fecha.withDayOfMonth(1)
        return if (regla.semana == DiaDeLaSemanaDelMes.ULTIMA) {
            primero.with(TemporalAdjusters.lastInMonth(regla.dia))
        } else {
            primero.with(TemporalAdjusters.dayOfWeekInMonth(regla.semana, regla.dia))
        }
    }
}
