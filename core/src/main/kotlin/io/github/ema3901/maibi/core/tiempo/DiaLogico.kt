package io.github.ema3901.maibi.core.tiempo

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * El "día lógico" del usuario: para quien se duerme tarde, lo que marca a la 1:00 a. m.
 * cuenta para el día anterior.
 *
 * [finDelDia] es la hora en que empieza el día siguiente (por defecto, 3:00 a. m.).
 * Si es medianoche, el día lógico es el día del calendario.
 */
class DiaLogico(val finDelDia: LocalTime = LocalTime.of(3, 0)) {

    init {
        require(finDelDia.isBefore(LocalTime.NOON)) {
            "El día debe terminar entre las 00:00 y las 11:59 (llegó $finDelDia)"
        }
    }

    /** A qué día lógico pertenece [momento]. */
    fun fechaDe(momento: LocalDateTime): LocalDate =
        if (momento.toLocalTime().isBefore(finDelDia)) momento.toLocalDate().minusDays(1)
        else momento.toLocalDate()

    /**
     * Momento real en el que suena una hora del día lógico [fecha].
     *
     * Por ejemplo, con fin del día a las 3:00, una toma a las 0:30 del día lógico
     * 18 de diciembre suena el 19 de diciembre a las 0:30.
     */
    fun momentoDe(fecha: LocalDate, hora: LocalTime): LocalDateTime =
        if (hora.isBefore(finDelDia)) fecha.plusDays(1).atTime(hora)
        else fecha.atTime(hora)

    /** Momento real en que termina el día lógico [fecha] (para el cierre del día). */
    fun finDe(fecha: LocalDate): LocalDateTime = fecha.plusDays(1).atTime(finDelDia)
}
