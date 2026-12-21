package io.github.ema3901.maibi.core.recordatorio

import io.github.ema3901.maibi.core.tiempo.DiaLogico
import java.time.LocalDateTime
import java.time.LocalTime

/** Qué ofrece el botón de posponer en la notificación. */
enum class OpcionPosponer {
    /** "Recordar en la noche": todavía no es de noche. */
    EN_LA_NOCHE,

    /** "Recordar en 1 hora": ya es de noche (o de madrugada, antes de que termine el día lógico). */
    EN_UNA_HORA,
}

object Posponer {

    /** Qué botón mostrar si la notificación sale en [ahora]. */
    fun opcion(ahora: LocalDateTime, horaNoche: LocalTime, dia: DiaLogico): OpcionPosponer {
        val hora = ahora.toLocalTime()
        val esDeDia = !hora.isBefore(dia.finDelDia) && hora.isBefore(horaNoche)
        return if (esDeDia) OpcionPosponer.EN_LA_NOCHE else OpcionPosponer.EN_UNA_HORA
    }

    /** Cuándo vuelve a sonar si el usuario pospone en [ahora]. */
    fun nuevoMomento(ahora: LocalDateTime, horaNoche: LocalTime, dia: DiaLogico): LocalDateTime =
        when (opcion(ahora, horaNoche, dia)) {
            OpcionPosponer.EN_LA_NOCHE -> ahora.toLocalDate().atTime(horaNoche)
            OpcionPosponer.EN_UNA_HORA -> ahora.plusHours(1)
        }
}
