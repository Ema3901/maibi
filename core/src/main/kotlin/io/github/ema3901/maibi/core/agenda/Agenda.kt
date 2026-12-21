package io.github.ema3901.maibi.core.agenda

import io.github.ema3901.maibi.core.regla.Calendario
import io.github.ema3901.maibi.core.regla.ReglaCalendario
import java.time.LocalDate

/**
 * Una ocurrencia de un hábito: el día en que tocaba según la regla ([programada])
 * y el día en que realmente se debe hacer ([efectiva]).
 *
 * Normalmente son iguales. Son distintas cuando el usuario eligió "Mover para mañana".
 */
data class Ocurrencia(val programada: LocalDate, val efectiva: LocalDate) {
    val movida: Boolean get() = programada != efectiva
}

/** Un periodo en que el hábito estuvo pausado (ambas fechas incluidas; [hasta] null = sigue pausado). */
data class Pausa(val desde: LocalDate, val hasta: LocalDate?) {
    init {
        require(hasta == null || !hasta.isBefore(desde)) { "La pausa termina ($hasta) antes de empezar ($desde)" }
    }

    fun contiene(fecha: LocalDate): Boolean =
        !fecha.isBefore(desde) && (hasta == null || !fecha.isAfter(hasta))
}

/**
 * Un hábito de calendario, con su regla, su fecha de inicio, las ocurrencias que se movieron
 * y sus pausas.
 *
 * [movimientos] va de fecha programada a fecha efectiva. Mover **solo afecta a esa ocurrencia**:
 * el resto del calendario no se recorre.
 */
data class PlanCalendario(
    val regla: ReglaCalendario,
    val inicio: LocalDate,
    val movimientos: Map<LocalDate, LocalDate> = emptyMap(),
    val pausas: List<Pausa> = emptyList(),
) {
    fun pausadoEn(fecha: LocalDate): Boolean = pausas.any { it.contiene(fecha) }
}

object Agenda {

    /**
     * Las ocurrencias que hay que hacer en [fecha]: la de hoy (si no se movió) y las que se
     * movieron para hoy. Las que caen en una pausa no cuentan.
     */
    fun ocurrenciasEn(plan: PlanCalendario, fecha: LocalDate): List<Ocurrencia> {
        val resultado = mutableListOf<Ocurrencia>()
        if (Calendario.ocurre(plan.regla, fecha, plan.inicio) && fecha !in plan.movimientos) {
            resultado += Ocurrencia(fecha, fecha)
        }
        plan.movimientos
            .filter { (_, efectiva) -> efectiva == fecha }
            .keys
            .sorted()
            .forEach { programada -> resultado += Ocurrencia(programada, fecha) }
        return if (plan.pausadoEn(fecha)) emptyList() else resultado
    }

    fun tocaEn(plan: PlanCalendario, fecha: LocalDate): Boolean = ocurrenciasEn(plan, fecha).isNotEmpty()

    /** Todas las ocurrencias con fecha efectiva entre [desde] y [hasta] (para historial y rachas). */
    fun ocurrencias(plan: PlanCalendario, desde: LocalDate, hasta: LocalDate): List<Ocurrencia> {
        val resultado = mutableListOf<Ocurrencia>()
        var fecha = desde
        while (!fecha.isAfter(hasta)) {
            resultado += ocurrenciasEn(plan, fecha)
            fecha = fecha.plusDays(1)
        }
        return resultado
    }

    /** Siguiente fecha (igual o posterior a [desde]) en la que hay algo que hacer. */
    fun siguienteFecha(plan: PlanCalendario, desde: LocalDate): LocalDate? {
        var fecha = desde
        repeat(MAX_BUSQUEDA_DIAS) {
            if (tocaEn(plan, fecha)) return fecha
            fecha = fecha.plusDays(1)
        }
        return null
    }

    /**
     * Mueve la ocurrencia de [programada] al día siguiente de su fecha efectiva actual.
     * Devuelve el plan con el movimiento agregado.
     */
    fun moverParaManana(plan: PlanCalendario, programada: LocalDate): PlanCalendario {
        val actual = plan.movimientos[programada] ?: programada
        return plan.copy(movimientos = plan.movimientos + (programada to actual.plusDays(1)))
    }

    /**
     * "Mover para mañana" solo tiene sentido si mañana no toca ya por la regla
     * (por ejemplo, en un hábito diario no se ofrece, para no hacerlo dos veces).
     */
    fun moverTieneSentido(plan: PlanCalendario, desde: LocalDate): Boolean {
        val manana = desde.plusDays(1)
        return !Calendario.ocurre(plan.regla, manana, plan.inicio) || manana in plan.movimientos
    }

    /** Cuatro años: suficiente para fechas que se repiten cada año, aunque haya pausas largas. */
    private const val MAX_BUSQUEDA_DIAS = 366 * 4
}
