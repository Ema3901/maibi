package io.github.ema3901.maibi.core.racha

/** Cómo terminó una ocurrencia, desde el punto de vista de la racha. */
enum class Resultado {
    /** Se hizo (aunque haya sido movida a otro día). Suma a la racha. */
    CUMPLIDA,

    /** Se omitió o no se hizo. Rompe la racha. */
    FALLADA,

    /** Todavía se puede hacer (por ejemplo, la de hoy). No suma ni rompe. */
    PENDIENTE,

    /** No cuenta: el hábito estaba pausado o archivado. No suma ni rompe. */
    NEUTRA,
}

data class Racha(val actual: Int, val mejor: Int)

object Rachas {

    /**
     * Calcula la racha a partir de los resultados **en orden cronológico** (del más viejo al más nuevo).
     *
     * Se cuentan ocurrencias, no días: si las vitaminas van cada 2 días, 5 tomas seguidas son una racha de 5.
     * [Resultado.PENDIENTE] y [Resultado.NEUTRA] se saltan sin romper la racha.
     */
    fun calcular(resultados: List<Resultado>): Racha {
        var actual = 0
        var mejor = 0
        for (resultado in resultados) {
            when (resultado) {
                Resultado.CUMPLIDA -> {
                    actual++
                    mejor = maxOf(mejor, actual)
                }
                Resultado.FALLADA -> actual = 0
                Resultado.PENDIENTE, Resultado.NEUTRA -> Unit
            }
        }
        return Racha(actual, mejor)
    }

    /**
     * Resultado de un día con varias tomas o pasos obligatorios (por ejemplo, crema a las 8:00 y a las 21:00).
     *
     * - Si alguna falló, el día falló.
     * - Si no falló ninguna pero alguna está pendiente, el día está pendiente.
     * - Si todas son neutras (o no hay), el día es neutro.
     * - Si no, se cumplió.
     */
    fun combinar(tomas: List<Resultado>): Resultado = when {
        tomas.any { it == Resultado.FALLADA } -> Resultado.FALLADA
        tomas.any { it == Resultado.PENDIENTE } -> Resultado.PENDIENTE
        tomas.all { it == Resultado.NEUTRA } -> Resultado.NEUTRA
        else -> Resultado.CUMPLIDA
    }

    /** Resultado de un periodo con meta (semana de "X veces por semana" o día de un recordatorio suave con meta). */
    fun porMeta(hechas: Int, meta: Int, periodoTerminado: Boolean): Resultado = when {
        hechas >= meta -> Resultado.CUMPLIDA
        periodoTerminado -> Resultado.FALLADA
        else -> Resultado.PENDIENTE
    }

    /** Porcentaje de cumplimiento (0 a 100) sin contar pendientes ni neutras. Null si no hay nada que contar. */
    fun porcentaje(resultados: List<Resultado>): Int? {
        val cumplidas = resultados.count { it == Resultado.CUMPLIDA }
        val falladas = resultados.count { it == Resultado.FALLADA }
        val total = cumplidas + falladas
        return if (total == 0) null else (cumplidas * 100 + total / 2) / total
    }
}
