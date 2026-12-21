package io.github.ema3901.maibi.core.regla

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Cómo va un hábito de "X veces por semana" en la semana actual. */
data class EstadoSemana(
    val hechas: Int,
    val meta: Int,
    /** Días que quedan en la semana, contando hoy. */
    val diasRestantes: Int,
) {
    val cumplida: Boolean get() = hechas >= meta
    val faltan: Int get() = (meta - hechas).coerceAtLeast(0)

    /** Solo hay que recordar cuando ya no quedan días de sobra para llegar a la meta. */
    val urgente: Boolean get() = !cumplida && faltan >= diasRestantes
}

/** En qué punto está un hábito de "cada X a Y días". */
enum class EstadoIntervalo {
    /** Todavía no: no han pasado los días mínimos de descanso. */
    AUN_NO,

    /** Ya se puede, pero todavía no hace falta recordar. */
    DISPONIBLE,

    /** Ya pasaron los días máximos: hay que recordar. */
    YA_TOCA,
}

data class Intervalo(
    val estado: EstadoIntervalo,
    /** Desde cuándo se puede (null si nunca se ha hecho). */
    val disponibleDesde: LocalDate?,
    /** Cuándo se recuerda (null si nunca se ha hecho). */
    val tocaEl: LocalDate?,
)

/** Cálculos para las reglas flexibles. */
object Flexible {

    /** Primer día de la semana que contiene a [fecha]. */
    fun inicioDeSemana(fecha: LocalDate, primerDia: DayOfWeek): LocalDate =
        fecha.with(TemporalAdjusters.previousOrSame(primerDia))

    fun estadoSemana(
        regla: VecesPorSemana,
        fecha: LocalDate,
        hechasEstaSemana: Int,
        primerDia: DayOfWeek,
    ): EstadoSemana {
        val fin = inicioDeSemana(fecha, primerDia).plusDays(6)
        val diasRestantes = ChronoUnit.DAYS.between(fecha, fin).toInt() + 1
        return EstadoSemana(hechasEstaSemana, regla.veces, diasRestantes)
    }

    /**
     * Si nunca se ha hecho, ya toca (para que la app lo sugiera desde el primer día).
     */
    fun estadoIntervalo(regla: IntervaloFlexible, fecha: LocalDate, ultimaVez: LocalDate?): Intervalo {
        if (ultimaVez == null) return Intervalo(EstadoIntervalo.YA_TOCA, null, null)
        val disponible = ultimaVez.plusDays(regla.minimoDias.toLong())
        val toca = ultimaVez.plusDays(regla.maximoDias.toLong())
        val estado = when {
            fecha.isBefore(disponible) -> EstadoIntervalo.AUN_NO
            fecha.isBefore(toca) -> EstadoIntervalo.DISPONIBLE
            else -> EstadoIntervalo.YA_TOCA
        }
        return Intervalo(estado, disponible, toca)
    }
}
