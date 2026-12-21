package io.github.ema3901.maibi.core.rutina

/** Un paso de una rutina ("Lavar cara", "Bloqueador"...). */
data class Paso(
    val id: Long,
    val nombre: String,
    val obligatorio: Boolean = true,
    /** Instrucción corta: "1 o 2 gotas solo en puntas", "deja actuar 3 min". */
    val instruccion: String? = null,
    /** Temporizador opcional, en minutos. */
    val minutos: Int? = null,
) {
    init {
        require(nombre.isNotBlank()) { "El paso necesita un nombre" }
        require(minutos == null || minutos in 1..240) { "El temporizador va de 1 a 240 minutos (llegó $minutos)" }
    }
}

data class AvanceRutina(
    val obligatoriosHechos: Int,
    val obligatoriosTotal: Int,
    val opcionalesHechos: Int,
    val opcionalesTotal: Int,
) {
    /** La rutina cuenta como hecha cuando se completan todos los pasos obligatorios. */
    val completa: Boolean get() = obligatoriosHechos == obligatoriosTotal

    /** Texto corto para la notificación o la lista: "3 de 5". */
    val resumen: String get() = "${obligatoriosHechos + opcionalesHechos} de ${obligatoriosTotal + opcionalesTotal}"
}

object Rutinas {

    fun avance(pasos: List<Paso>, hechos: Set<Long>): AvanceRutina {
        val (obligatorios, opcionales) = pasos.partition { it.obligatorio }
        return AvanceRutina(
            obligatoriosHechos = obligatorios.count { it.id in hechos },
            obligatoriosTotal = obligatorios.size,
            opcionalesHechos = opcionales.count { it.id in hechos },
            opcionalesTotal = opcionales.size,
        )
    }

    /** "Hecho" desde la notificación: marca todos los pasos obligatorios (y conserva los que ya estaban). */
    fun marcarTodo(pasos: List<Paso>, hechos: Set<Long>): Set<Long> =
        hechos + pasos.filter { it.obligatorio }.map { it.id }

    /** Siguiente paso por hacer, en orden. */
    fun siguientePaso(pasos: List<Paso>, hechos: Set<Long>): Paso? = pasos.firstOrNull { it.id !in hechos }
}
