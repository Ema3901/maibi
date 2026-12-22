package io.github.ema3901.maibi.datos

import io.github.ema3901.maibi.core.racha.Racha
import io.github.ema3901.maibi.core.regla.EstadoSemana
import io.github.ema3901.maibi.core.regla.Intervalo
import io.github.ema3901.maibi.core.regla.IntervaloFlexible
import io.github.ema3901.maibi.core.regla.Regla
import io.github.ema3901.maibi.core.regla.ReglaCalendario
import io.github.ema3901.maibi.core.regla.VecesPorSemana
import io.github.ema3901.maibi.core.tiempo.DiaLogico
import io.github.ema3901.maibi.datos.bd.HabitoEntidad
import io.github.ema3901.maibi.datos.bd.RegistroEntidad
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Objects

/** Ajustes del usuario. Por ahora con valores fijos; después se guardan en DataStore. */
data class Ajustes(
    /** "Mi día termina a las…": lo marcado antes cuenta para el día anterior. */
    val finDelDia: LocalTime = LocalTime.of(3, 0),
    /** Hora de "Recordar en la noche". */
    val horaNoche: LocalTime = LocalTime.of(20, 0),
    /** Hora del cierre del día. */
    val horaCierre: LocalTime = LocalTime.of(22, 0),
    val primerDiaSemana: DayOfWeek = DayOfWeek.MONDAY,
) {
    val diaLogico: DiaLogico get() = DiaLogico(finDelDia)
}

enum class EstadoToma { PENDIENTE, HECHA, OMITIDA, NO_HECHA }

/** Lo mínimo para identificar una toma (lo que viaja en los botones de la notificación). */
data class ClaveToma(
    val habitoId: Long,
    val horarioId: Long,
    val programada: LocalDate,
    val efectiva: LocalDate,
) {
    /** Id de su notificación: el mismo para la misma toma, así se puede actualizar o quitar. */
    val idNotificacion: Int get() = Objects.hash(habitoId, horarioId, programada)
}

/**
 * Una toma de hoy: un hábito, una hora (o ninguna) y la ocurrencia a la que pertenece.
 * [horarioId] es [RegistroEntidad.SIN_HORA] si el hábito no tiene hora.
 */
data class Toma(
    val habitoId: Long,
    val nombre: String,
    val icono: String?,
    val horarioId: Long,
    val hora: LocalTime?,
    val programada: LocalDate,
    val efectiva: LocalDate,
    val estado: EstadoToma,
) {
    val movida: Boolean get() = programada != efectiva
    val clave: ClaveToma get() = ClaveToma(habitoId, horarioId, programada, efectiva)
}

/** Lo que aparece en la pantalla Hoy. */
sealed interface ItemHoy {
    val habito: HabitoEntidad

    /** Hábito de calendario: una o varias tomas con hora. */
    data class DeCalendario(
        override val habito: HabitoEntidad,
        val regla: ReglaCalendario,
        val tomas: List<Toma>,
        /** Para ciclos: "día 3 de 6". */
        val diaDelCiclo: Int? = null,
        val longitudCiclo: Int? = null,
    ) : ItemHoy

    /** "X veces por semana": "1 de 3 esta semana". */
    data class DeSemana(
        override val habito: HabitoEntidad,
        val regla: VecesPorSemana,
        val estado: EstadoSemana,
        val hechaHoy: Boolean,
    ) : ItemHoy

    /** "Cada X a Y días": aún no, disponible o ya toca. */
    data class DeIntervalo(
        override val habito: HabitoEntidad,
        val regla: IntervaloFlexible,
        val info: Intervalo,
        val hechaHoy: Boolean,
    ) : ItemHoy
}

data class DetalleHabito(
    val habito: HabitoEntidad,
    val regla: Regla,
    /** Desde cuándo aplica la regla actual. */
    val reglaDesde: LocalDate,
    val horas: List<LocalTime>,
    val pausado: Boolean,
    val racha: Racha,
    /** Siguiente fecha en que toca (solo reglas de calendario). */
    val proxima: LocalDate?,
    /** Registros de los últimos 90 días, del más nuevo al más viejo. */
    val historial: List<RegistroEntidad>,
)
