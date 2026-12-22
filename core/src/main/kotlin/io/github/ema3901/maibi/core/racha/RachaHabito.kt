package io.github.ema3901.maibi.core.racha

import io.github.ema3901.maibi.core.agenda.Ocurrencia
import io.github.ema3901.maibi.core.regla.Flexible
import io.github.ema3901.maibi.core.regla.IntervaloFlexible
import io.github.ema3901.maibi.core.regla.VecesPorSemana
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Lo que el usuario marcó en una toma. */
enum class Marca { HECHA, FALLADA }

/** Calcula la racha de un hábito completo según su tipo de regla. */
object RachaHabito {

    /**
     * Resultado de una ocurrencia de calendario.
     *
     * - Si alguna toma se omitió o no se hizo → [Resultado.FALLADA].
     * - Días pasados: con al menos una toma hecha (y ninguna fallada) → [Resultado.CUMPLIDA]; sin nada → [Resultado.FALLADA].
     *   (Se juzga por lo registrado, porque las horas del hábito pudieron cambiar.)
     * - Hoy: [Resultado.CUMPLIDA] cuando ya se hicieron todas las [tomasEsperadas]; si no, [Resultado.PENDIENTE].
     */
    fun resultado(ocurrencia: Ocurrencia, marcas: List<Marca>, tomasEsperadas: Int, hoy: LocalDate): Resultado = when {
        Marca.FALLADA in marcas -> Resultado.FALLADA
        ocurrencia.efectiva.isBefore(hoy) -> if (marcas.isEmpty()) Resultado.FALLADA else Resultado.CUMPLIDA
        marcas.size >= tomasEsperadas -> Resultado.CUMPLIDA
        else -> Resultado.PENDIENTE
    }

    /** Racha de un hábito de calendario. [marcasPorProgramada] va de fecha programada a lo que se marcó. */
    fun calendario(
        ocurrencias: List<Ocurrencia>,
        marcasPorProgramada: Map<LocalDate, List<Marca>>,
        tomasEsperadas: Int,
        hoy: LocalDate,
    ): Racha = Rachas.calcular(
        ocurrencias
            .filter { !it.efectiva.isAfter(hoy) }
            .sortedBy { it.efectiva }
            .map { resultado(it, marcasPorProgramada[it.programada].orEmpty(), tomasEsperadas, hoy) },
    )

    /** Racha en **semanas** cumplidas de un hábito de "X veces por semana". La semana actual no la rompe. */
    fun vecesPorSemana(
        regla: VecesPorSemana,
        inicio: LocalDate,
        hoy: LocalDate,
        hechos: List<LocalDate>,
        primerDia: DayOfWeek,
    ): Racha {
        if (hoy.isBefore(inicio)) return Racha(0, 0)
        val porSemana = hechos.groupingBy { Flexible.inicioDeSemana(it, primerDia) }.eachCount()
        val resultados = mutableListOf<Resultado>()
        var semana = Flexible.inicioDeSemana(inicio, primerDia)
        while (!semana.isAfter(hoy)) {
            val terminada = semana.plusDays(6).isBefore(hoy)
            resultados += Rachas.porMeta(porSemana[semana] ?: 0, regla.veces, terminada)
            semana = semana.plusWeeks(1)
        }
        return Rachas.calcular(resultados)
    }

    /**
     * Racha de un hábito de "cada X a Y días": cuántas veces seguidas se hizo sin pasar de [IntervaloFlexible.maximoDias]
     * entre una y otra. Si ya pasaron más de esos días desde la última, la racha actual es 0.
     */
    fun intervalo(regla: IntervaloFlexible, hechos: List<LocalDate>, hoy: LocalDate): Racha {
        val fechas = hechos.filter { !it.isAfter(hoy) }.distinct().sorted()
        if (fechas.isEmpty()) return Racha(0, 0)
        var actual = 0
        var mejor = 0
        var anterior: LocalDate? = null
        for (fecha in fechas) {
            val seguida = anterior != null && ChronoUnit.DAYS.between(anterior, fecha) <= regla.maximoDias
            actual = if (seguida) actual + 1 else 1
            mejor = maxOf(mejor, actual)
            anterior = fecha
        }
        if (ChronoUnit.DAYS.between(fechas.last(), hoy) > regla.maximoDias) actual = 0
        return Racha(actual, mejor)
    }
}
