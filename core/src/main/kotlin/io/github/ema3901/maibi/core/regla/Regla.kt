package io.github.ema3901.maibi.core.regla

import java.time.DayOfWeek
import java.time.MonthDay

/**
 * Cómo se repite un hábito.
 *
 * Hay dos familias:
 * - [ReglaCalendario]: tiene fechas fijas; se puede saber de antemano qué días toca.
 * - [ReglaFlexible]: depende de lo que el usuario ya hizo (no hay fechas fijas).
 *
 * Las reglas no guardan su fecha de inicio: se pasa aparte (ver [Calendario]).
 * Así, editar la regla de un hábito es solo empezar una regla nueva "a partir de hoy",
 * sin tocar el historial.
 */
sealed interface Regla

/** Regla con fechas fijas en el calendario. */
sealed interface ReglaCalendario : Regla

/** Regla sin fechas fijas: depende de lo que se hizo antes. */
sealed interface ReglaFlexible : Regla

// ─────────────────────────── Reglas de calendario ───────────────────────────

/**
 * Cada [n] días, contando desde la fecha de inicio.
 *
 * Respeta el calendario original: si tocaba el martes y se hizo el miércoles,
 * la siguiente sigue siendo el jueves (con n = 2).
 */
data class CadaNDias(val n: Int) : ReglaCalendario {
    init {
        require(n in 1..MAX_DIAS) { "n debe estar entre 1 y $MAX_DIAS (llegó $n)" }
    }

    companion object {
        const val MAX_DIAS = 3650
        val DIARIO = CadaNDias(1)
    }
}

/** Ciertos días de la semana (por ejemplo, sábado y domingo). */
data class DiasDeLaSemana(val dias: Set<DayOfWeek>) : ReglaCalendario {
    init {
        require(dias.isNotEmpty()) { "Elige al menos un día de la semana" }
    }
}

/**
 * Ciertos días de cada mes (por ejemplo, el 1 y el 15).
 *
 * Si el mes no tiene ese día (el 31 en abril, el 30 en febrero), se usa el último día del mes.
 */
data class DiasDelMes(val dias: Set<Int>) : ReglaCalendario {
    init {
        require(dias.isNotEmpty()) { "Elige al menos un día del mes" }
        require(dias.all { it in 1..31 }) { "Los días del mes van del 1 al 31 (llegó $dias)" }
    }

    companion object {
        val PRIMER_DIA = DiasDelMes(setOf(1))
    }
}

/** El último día de cada mes (31 ene, 28/29 feb, 31 mar...). */
data object UltimoDiaDelMes : ReglaCalendario

/**
 * El N-ésimo día de la semana de cada mes: "primer lunes", "tercer sábado", "último viernes".
 *
 * [semana] va de 1 a 4, o [ULTIMA].
 */
data class DiaDeLaSemanaDelMes(val semana: Int, val dia: DayOfWeek) : ReglaCalendario {
    init {
        require(semana in 1..4 || semana == ULTIMA) { "semana debe ser 1..4 o ULTIMA (llegó $semana)" }
    }

    companion object {
        const val ULTIMA = -1
    }
}

/**
 * Fechas específicas que se repiten cada año (10 de marzo, 15 de mayo...).
 *
 * El 29 de febrero, en años que no son bisiestos, cae el 28.
 */
data class FechasCadaAnio(val fechas: Set<MonthDay>) : ReglaCalendario {
    init {
        require(fechas.isNotEmpty()) { "Elige al menos una fecha" }
    }
}

/**
 * Ciclo rotativo de [longitud] días que se repite (por ejemplo, el ciclo de cabello de 6 días).
 *
 * Toca todos los días; lo que cambia es qué pasos tocan según el día del ciclo
 * (ver [Calendario.diaDelCiclo]). Igual que [CadaNDias], respeta el calendario:
 * si un día no se hace, el ciclo no se detiene.
 */
data class Ciclo(val longitud: Int) : ReglaCalendario {
    init {
        require(longitud in 2..MAX_DIAS) { "El ciclo debe durar entre 2 y $MAX_DIAS días (llegó $longitud)" }
    }

    companion object {
        const val MAX_DIAS = 365
    }
}

// ─────────────────────────── Reglas flexibles ───────────────────────────

/** Una meta de [veces] en la semana, sin días fijos (por ejemplo, "2 o 3 noches por semana"). */
data class VecesPorSemana(val veces: Int) : ReglaFlexible {
    init {
        require(veces in 1..7) { "veces debe estar entre 1 y 7 (llegó $veces)" }
    }
}

/**
 * "No antes de [minimoDias], recordar a los [maximoDias]" (por ejemplo, peel-off cada 7 a 10 días).
 *
 * Es la única regla que se cuenta desde la última vez que se hizo, porque lo que importa
 * es el descanso entre usos.
 */
data class IntervaloFlexible(val minimoDias: Int, val maximoDias: Int) : ReglaFlexible {
    init {
        require(minimoDias >= 1) { "minimoDias debe ser al menos 1 (llegó $minimoDias)" }
        require(maximoDias >= minimoDias) { "maximoDias ($maximoDias) no puede ser menor que minimoDias ($minimoDias)" }
    }
}

/** Uso puntual, sin frecuencia (pomada, aloe, quitaesmalte). No recuerda ni tiene racha. */
data object SegunNecesidad : ReglaFlexible
