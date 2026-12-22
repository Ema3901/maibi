package io.github.ema3901.maibi.core.regla

import java.time.DayOfWeek
import java.time.MonthDay

/**
 * Convierte una [Regla] a texto y de regreso, para guardarla en la base de datos.
 *
 * Formatos (siempre ordenados, para que la misma regla dé el mismo texto):
 *
 * | Regla | Texto |
 * |---|---|
 * | Cada 2 días | `cada:2` |
 * | Sábado y domingo | `semana:6,7` (1 = lunes ... 7 = domingo) |
 * | El 1 y el 15 | `mes:1,15` |
 * | Último día del mes | `ultimo_dia` |
 * | Primer lunes / último viernes | `nesimo:1:1` / `nesimo:-1:5` |
 * | 10 de marzo y 15 de mayo | `anio:--03-10,--05-15` |
 * | Ciclo de 6 días | `ciclo:6` |
 * | 3 veces por semana | `veces_semana:3` |
 * | Cada 7 a 10 días | `intervalo:7:10` |
 * | Según necesidad | `segun_necesidad` |
 */
object ReglaTexto {

    fun codificar(regla: Regla): String = when (regla) {
        is CadaNDias -> "cada:${regla.n}"
        is DiasDeLaSemana -> "semana:" + regla.dias.map { it.value }.sorted().joinToString(",")
        is DiasDelMes -> "mes:" + regla.dias.sorted().joinToString(",")
        UltimoDiaDelMes -> "ultimo_dia"
        is DiaDeLaSemanaDelMes -> "nesimo:${regla.semana}:${regla.dia.value}"
        is FechasCadaAnio -> "anio:" + regla.fechas.sorted().joinToString(",")
        is Ciclo -> "ciclo:${regla.longitud}"
        is VecesPorSemana -> "veces_semana:${regla.veces}"
        is IntervaloFlexible -> "intervalo:${regla.minimoDias}:${regla.maximoDias}"
        SegunNecesidad -> "segun_necesidad"
    }

    /** @throws IllegalArgumentException si el texto no es una regla válida. */
    fun decodificar(texto: String): Regla {
        val partes = texto.trim().split(":", limit = 2)
        val tipo = partes[0]
        val datos = partes.getOrNull(1).orEmpty()
        return try {
            when (tipo) {
                "cada" -> CadaNDias(datos.toInt())
                "semana" -> DiasDeLaSemana(enteros(datos).map { DayOfWeek.of(it) }.toSet())
                "mes" -> DiasDelMes(enteros(datos).toSet())
                "ultimo_dia" -> UltimoDiaDelMes
                "nesimo" -> {
                    val (semana, dia) = datos.split(":").map { it.trim().toInt() }
                    DiaDeLaSemanaDelMes(semana, DayOfWeek.of(dia))
                }
                "anio" -> FechasCadaAnio(datos.split(",").map { MonthDay.parse(it.trim()) }.toSet())
                "ciclo" -> Ciclo(datos.toInt())
                "veces_semana" -> VecesPorSemana(datos.toInt())
                "intervalo" -> {
                    val (minimo, maximo) = datos.split(":").map { it.trim().toInt() }
                    IntervaloFlexible(minimo, maximo)
                }
                "segun_necesidad" -> SegunNecesidad
                else -> throw IllegalArgumentException("Tipo de regla desconocido: '$tipo'")
            }
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("Regla inválida: '$texto'", e)
        }
    }

    private fun enteros(datos: String): List<Int> = datos.split(",").map { it.trim().toInt() }
}
