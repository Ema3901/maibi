package io.github.ema3901.maibi.ui.editar

import io.github.ema3901.maibi.core.regla.CadaNDias
import io.github.ema3901.maibi.core.regla.Ciclo
import io.github.ema3901.maibi.core.regla.DiaDeLaSemanaDelMes
import io.github.ema3901.maibi.core.regla.DiasDeLaSemana
import io.github.ema3901.maibi.core.regla.DiasDelMes
import io.github.ema3901.maibi.core.regla.FechasCadaAnio
import io.github.ema3901.maibi.core.regla.IntervaloFlexible
import io.github.ema3901.maibi.core.regla.Regla
import io.github.ema3901.maibi.core.regla.SegunNecesidad
import io.github.ema3901.maibi.core.regla.UltimoDiaDelMes
import io.github.ema3901.maibi.core.regla.VecesPorSemana
import java.time.DayOfWeek
import java.time.MonthDay

/** Los tipos de repetición que se ofrecen en el formulario. */
enum class TipoRegla(val etiqueta: String) {
    DIARIO("Todos los días"),
    CADA_N("Cada N días"),
    SEMANA("Días de la semana"),
    MES("Días del mes"),
    ULTIMO("Último día del mes"),
    NESIMO("Primer lunes, último viernes…"),
    ANIO("Fechas cada año"),
    CICLO("Ciclo de N días"),
    VECES("X veces por semana"),
    INTERVALO("Cada X a Y días"),
    NECESIDAD("Según necesidad"),
    ;

    /** Los flexibles no usan horas (no suenan). */
    val usaHoras: Boolean get() = this !in setOf(VECES, INTERVALO, NECESIDAD)
}

/** Todo lo que se puede elegir en el formulario. Los valores que no usa el tipo actual se conservan por si regresa. */
data class FormularioRegla(
    val tipo: TipoRegla = TipoRegla.DIARIO,
    val cadaN: String = "2",
    val diasSemana: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
    val diasMes: Set<Int> = setOf(1),
    val nesimoSemana: Int = 1,
    val nesimoDia: DayOfWeek = DayOfWeek.MONDAY,
    val fechas: Set<MonthDay> = emptySet(),
    val ciclo: String = "6",
    val veces: String = "3",
    val minimo: String = "7",
    val maximo: String = "10",
) {
    /** La regla, o el motivo por el que no es válida. */
    fun construir(): Result<Regla> = runCatching {
        when (tipo) {
            TipoRegla.DIARIO -> CadaNDias.DIARIO
            TipoRegla.CADA_N -> CadaNDias(numero(cadaN, "Escribe cada cuántos días"))
            TipoRegla.SEMANA -> {
                require(diasSemana.isNotEmpty()) { "Elige al menos un día de la semana" }
                DiasDeLaSemana(diasSemana)
            }
            TipoRegla.MES -> {
                require(diasMes.isNotEmpty()) { "Elige al menos un día del mes" }
                DiasDelMes(diasMes)
            }
            TipoRegla.ULTIMO -> UltimoDiaDelMes
            TipoRegla.NESIMO -> DiaDeLaSemanaDelMes(nesimoSemana, nesimoDia)
            TipoRegla.ANIO -> {
                require(fechas.isNotEmpty()) { "Agrega al menos una fecha" }
                FechasCadaAnio(fechas)
            }
            TipoRegla.CICLO -> {
                val n = numero(ciclo, "Escribe cuántos días dura el ciclo")
                require(n >= 2) { "El ciclo debe durar al menos 2 días" }
                Ciclo(n)
            }
            TipoRegla.VECES -> {
                val n = numero(veces, "Escribe cuántas veces por semana")
                require(n in 1..7) { "Entre 1 y 7 veces por semana" }
                VecesPorSemana(n)
            }
            TipoRegla.INTERVALO -> {
                val min = numero(minimo, "Escribe el mínimo de días")
                val max = numero(maximo, "Escribe el máximo de días")
                require(max >= min) { "El máximo no puede ser menor que el mínimo" }
                IntervaloFlexible(min, max)
            }
            TipoRegla.NECESIDAD -> SegunNecesidad
        }
    }

    private fun numero(texto: String, mensaje: String): Int {
        val n = texto.trim().toIntOrNull()
        require(n != null && n >= 1) { mensaje }
        return n
    }

    companion object {
        /** El formulario lleno con una regla que ya existe (para editar). */
        fun de(regla: Regla): FormularioRegla = when (regla) {
            is CadaNDias -> if (regla.n == 1) FormularioRegla(TipoRegla.DIARIO) else FormularioRegla(TipoRegla.CADA_N, cadaN = "${regla.n}")
            is DiasDeLaSemana -> FormularioRegla(TipoRegla.SEMANA, diasSemana = regla.dias)
            is DiasDelMes -> FormularioRegla(TipoRegla.MES, diasMes = regla.dias)
            UltimoDiaDelMes -> FormularioRegla(TipoRegla.ULTIMO)
            is DiaDeLaSemanaDelMes -> FormularioRegla(TipoRegla.NESIMO, nesimoSemana = regla.semana, nesimoDia = regla.dia)
            is FechasCadaAnio -> FormularioRegla(TipoRegla.ANIO, fechas = regla.fechas)
            is Ciclo -> FormularioRegla(TipoRegla.CICLO, ciclo = "${regla.longitud}")
            is VecesPorSemana -> FormularioRegla(TipoRegla.VECES, veces = "${regla.veces}")
            is IntervaloFlexible -> FormularioRegla(TipoRegla.INTERVALO, minimo = "${regla.minimoDias}", maximo = "${regla.maximoDias}")
            SegunNecesidad -> FormularioRegla(TipoRegla.NECESIDAD)
        }
    }
}
