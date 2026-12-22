package io.github.ema3901.maibi.core.regla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.Month
import java.time.MonthDay

class ReglaTextoTest {

    private val ejemplos: List<Pair<Regla, String>> = listOf(
        CadaNDias(2) to "cada:2",
        DiasDeLaSemana(setOf(SUNDAY, SATURDAY)) to "semana:6,7",
        DiasDelMes(setOf(15, 1)) to "mes:1,15",
        UltimoDiaDelMes to "ultimo_dia",
        DiaDeLaSemanaDelMes(1, MONDAY) to "nesimo:1:1",
        DiaDeLaSemanaDelMes(DiaDeLaSemanaDelMes.ULTIMA, FRIDAY) to "nesimo:-1:5",
        FechasCadaAnio(setOf(MonthDay.of(Month.MAY, 15), MonthDay.of(Month.MARCH, 10))) to "anio:--03-10,--05-15",
        Ciclo(6) to "ciclo:6",
        VecesPorSemana(3) to "veces_semana:3",
        IntervaloFlexible(7, 10) to "intervalo:7:10",
        SegunNecesidad to "segun_necesidad",
    )

    @Test
    fun `codifica cada regla en orden`() {
        for ((regla, texto) in ejemplos) {
            assertEquals(texto, ReglaTexto.codificar(regla))
        }
    }

    @Test
    fun `decodifica de regreso a la misma regla`() {
        for ((regla, texto) in ejemplos) {
            assertEquals(regla, ReglaTexto.decodificar(texto))
        }
    }

    @Test
    fun `ida y vuelta`() {
        for ((regla, _) in ejemplos) {
            assertEquals(regla, ReglaTexto.decodificar(ReglaTexto.codificar(regla)))
        }
    }

    @Test
    fun `tolera espacios`() {
        assertEquals(DiasDelMes(setOf(1, 15)), ReglaTexto.decodificar(" mes: 1 , 15 "))
    }

    @Test
    fun `textos invalidos`() {
        for (malo in listOf("", "cada", "cada:x", "cada:0", "semana:8", "mes:32", "nesimo:1", "anio:03-10", "otra:1")) {
            assertThrows("debió fallar: '$malo'", IllegalArgumentException::class.java) {
                ReglaTexto.decodificar(malo)
            }
        }
    }
}
