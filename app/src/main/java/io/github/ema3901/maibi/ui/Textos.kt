package io.github.ema3901.maibi.ui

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
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Textos en español para fechas, horas y reglas. */
object Textos {
    val es: Locale = Locale.forLanguageTag("es-MX")

    private val hora = DateTimeFormatter.ofPattern("H:mm", es)
    private val diaMes = DateTimeFormatter.ofPattern("d 'de' MMMM", es)
    private val diaCorto = DateTimeFormatter.ofPattern("EEE d MMM", es)

    fun hora(h: LocalTime): String = h.format(hora)

    /** "Viernes 18 de diciembre". */
    fun fechaLarga(f: LocalDate): String =
        f.dayOfWeek.getDisplayName(TextStyle.FULL, es).replaceFirstChar { it.uppercase() } + " " + f.format(diaMes)

    /** "vie 18 dic". */
    fun fechaCorta(f: LocalDate): String = f.format(diaCorto).replace(".", "")

    /** "Hoy", "Mañana", o la fecha corta. */
    fun relativa(f: LocalDate, hoy: LocalDate): String = when (f) {
        hoy -> "Hoy"
        hoy.plusDays(1) -> "Mañana"
        hoy.minusDays(1) -> "Ayer"
        else -> fechaCorta(f)
    }

    fun dia(d: DayOfWeek, corto: Boolean = false): String =
        d.getDisplayName(if (corto) TextStyle.SHORT else TextStyle.FULL, es).replace(".", "")

    private val ordinales = mapOf(1 to "primer", 2 to "segundo", 3 to "tercer", 4 to "cuarto", DiaDeLaSemanaDelMes.ULTIMA to "último")
    fun ordinal(semana: Int): String = ordinales[semana] ?: "$semana."

    /** La regla en una frase: "Cada 2 días", "Sáb y dom", "El 1 y 15 de cada mes"... */
    fun regla(r: Regla): String = when (r) {
        is CadaNDias -> when (r.n) {
            1 -> "Todos los días"
            else -> "Cada ${r.n} días"
        }
        is DiasDeLaSemana -> when (r.dias) {
            DayOfWeek.entries.toSet() -> "Todos los días"
            setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) -> "Fines de semana"
            DayOfWeek.entries.filter { it.value <= 5 }.toSet() -> "Entre semana"
            else -> lista(r.dias.sorted().map { dia(it, corto = true).replaceFirstChar(Char::uppercase) })
        }
        is DiasDelMes -> "El " + lista(r.dias.sorted().map { it.toString() }) + " de cada mes"
        UltimoDiaDelMes -> "Último día de cada mes"
        is DiaDeLaSemanaDelMes -> "El ${ordinal(r.semana)} ${dia(r.dia)} de cada mes"
        is FechasCadaAnio -> "Cada año: " + lista(r.fechas.sorted().map { "${it.dayOfMonth} ${mes(it.monthValue)}" })
        is Ciclo -> "Ciclo de ${r.longitud} días"
        is VecesPorSemana -> if (r.veces == 1) "1 vez por semana" else "${r.veces} veces por semana"
        is IntervaloFlexible -> "Cada ${r.minimoDias} a ${r.maximoDias} días"
        SegunNecesidad -> "Según necesidad"
    }

    fun mes(m: Int, corto: Boolean = true): String =
        java.time.Month.of(m).getDisplayName(if (corto) TextStyle.SHORT else TextStyle.FULL, es).replace(".", "")

    /** "a, b y c". */
    fun lista(elementos: List<String>): String = when (elementos.size) {
        0 -> ""
        1 -> elementos[0]
        else -> elementos.dropLast(1).joinToString(", ") + " y " + elementos.last()
    }

    /** Saludo según la hora. */
    fun saludo(ahora: LocalTime): String = when (ahora.hour) {
        in 5..11 -> "Buenos días"
        in 12..18 -> "Buenas tardes"
        else -> "Buenas noches"
    }
}
