package io.github.ema3901.maibi.core.suave

import java.time.Duration
import java.time.LocalTime
import kotlin.random.Random

/** Un recordatorio suave ("de vez en cuando") que está activo hoy. */
data class ConfigSuave(
    val id: Long,
    /** Inicio de la ventana del día (por ejemplo 9:00). */
    val inicio: LocalTime,
    /** Fin de la ventana (por ejemplo 21:00). */
    val fin: LocalTime,
    /** Avisos al día que pidió el usuario. */
    val avisos: Int,
    /** Los que tienen meta tienen prioridad cuando hay que recortar. */
    val conMeta: Boolean = false,
) {
    init {
        require(inicio.isBefore(fin)) { "La ventana debe empezar ($inicio) antes de terminar ($fin)" }
        require(avisos in 1..MAX_AVISOS) { "avisos debe estar entre 1 y $MAX_AVISOS (llegó $avisos)" }
    }

    companion object {
        const val MAX_AVISOS = 12
    }
}

data class OpcionesSuaves(
    /** Máximo de notificaciones suaves al día, sumando todos los recordatorios. */
    val topeDiario: Int = 8,
    /** Si dos avisos caen a menos de esto, se juntan en una sola notificación. */
    val separacionMinima: Duration = Duration.ofMinutes(45),
) {
    init {
        require(topeDiario >= 1) { "topeDiario debe ser al menos 1" }
        require(!separacionMinima.isNegative) { "separacionMinima no puede ser negativa" }
    }
}

/** Una notificación suave: a qué hora y de qué recordatorios ("Bálsamo y perfume"). */
data class Aviso(val hora: LocalTime, val ids: List<Long>)

/**
 * Reparte los recordatorios suaves del día sin saturar al usuario.
 *
 * Quien llama solo debe pasar los recordatorios activos hoy: sin los silenciados ni los que ya cumplieron su meta.
 */
object Suaves {

    /**
     * Cuántos avisos le tocan a cada recordatorio.
     *
     * - Si la suma cabe en el tope, cada uno recibe lo que pidió.
     * - Si no, se reduce de forma proporcional, con mínimo 1 cada uno; los de meta tienen prioridad.
     * - Si hay más recordatorios que el tope, todos reciben 1 y [planear] los agrupa.
     */
    fun repartir(configs: List<ConfigSuave>, tope: Int): Map<Long, Int> {
        val total = configs.sumOf { it.avisos }
        if (total <= tope) return configs.associate { it.id to it.avisos }
        if (configs.size >= tope) return configs.associate { it.id to 1 }

        val exactos = configs.map { it.avisos.toDouble() * tope / total }
        val asignados = exactos.map { maxOf(1, it.toInt()) }.toMutableList()

        // Si sobran lugares: para los de meta primero, luego para el que más perdió al redondear.
        val ordenParaSumar = configs.indices.sortedWith(
            compareByDescending<Int> { configs[it].conMeta }
                .thenByDescending { exactos[it] - asignados[it] }
                .thenBy { it },
        )
        while (asignados.sum() < tope) {
            val i = ordenParaSumar.firstOrNull { asignados[it] < configs[it].avisos } ?: break
            asignados[i]++
        }
        // Si faltan lugares (por los mínimos de 1): se quita primero a los que no tienen meta y tienen más.
        while (asignados.sum() > tope) {
            val i = configs.indices
                .filter { asignados[it] > 1 }
                .sortedWith(compareBy<Int> { configs[it].conMeta }.thenByDescending { asignados[it] }.thenBy { it })
                .firstOrNull() ?: break
            asignados[i]--
        }
        return configs.indices.associate { configs[it].id to asignados[it] }
    }

    /**
     * Planea los avisos del día a partir de [desde] (por ejemplo, la hora actual si se planea a media tarde).
     *
     * Las horas se reparten al azar pero espaciadas dentro de la ventana de cada recordatorio.
     * Los avisos cercanos se agrupan y, si aun así hay más que el tope, se juntan los más cercanos.
     */
    fun planear(
        configs: List<ConfigSuave>,
        opciones: OpcionesSuaves = OpcionesSuaves(),
        desde: LocalTime = LocalTime.MIDNIGHT,
        random: Random = Random.Default,
    ): List<Aviso> {
        val vigentes = configs.mapNotNull { c ->
            val inicio = maxOf(c.inicio, desde)
            if (minutosEntre(inicio, c.fin) < 1) null else c.copy(inicio = inicio)
        }
        val cantidades = repartir(vigentes, opciones.topeDiario)
        val separacion = opciones.separacionMinima.toMinutes()

        // Cada recordatorio se divide en tramos iguales y cae al azar dentro de cada uno,
        // dejando al final de cada tramo un margen de [separacion] para que sus propios avisos
        // nunca queden demasiado juntos.
        val candidatos = vigentes.flatMap { c ->
            val ventana = minutosEntre(c.inicio, c.fin)
            val k = minOf(cantidades.getValue(c.id).toLong(), ventana).toInt()
            val tramo = ventana / k
            val holgura = maxOf(1L, tramo - separacion)
            (0 until k).map { i ->
                val minuto = tramo * i + random.nextLong(holgura)
                Candidato(c.inicio.plusMinutes(minuto), c.id, c.inicio, c.fin)
            }
        }.sortedWith(compareBy<Candidato> { it.hora }.thenBy { it.id })

        val grupos = mutableListOf<Grupo>()
        for (candidato in candidatos) {
            val ultimo = grupos.lastOrNull()
            val cerca = ultimo != null && minutosEntre(ultimo.primeraHora, candidato.hora) < separacion
            if (ultimo != null && cerca && ultimo.puedeAceptar(listOf(candidato))) {
                ultimo.miembros += candidato
            } else {
                grupos += Grupo(mutableListOf(candidato))
            }
        }

        while (grupos.size > opciones.topeDiario) {
            val i = (0 until grupos.size - 1)
                .filter { grupos[it].puedeAceptar(grupos[it + 1].miembros) }
                .minByOrNull { minutosEntre(grupos[it].hora, grupos[it + 1].hora) }
                ?: break
            grupos[i].miembros += grupos[i + 1].miembros
            grupos.removeAt(i + 1)
        }

        return grupos
            .map { Aviso(it.hora, it.miembros.map { m -> m.id }.sorted()) }
            .sortedBy { it.hora }
    }

    private data class Candidato(val hora: LocalTime, val id: Long, val inicio: LocalTime, val fin: LocalTime)

    private class Grupo(val miembros: MutableList<Candidato>) {
        val primeraHora: LocalTime get() = miembros.minOf { it.hora }

        /** Hora del grupo: la del primer aviso, ajustada para caer dentro de la ventana de todos. */
        val hora: LocalTime
            get() {
                val inicio = miembros.maxOf { it.inicio }
                val fin = miembros.minOf { it.fin }
                return primeraHora.coerceIn(inicio, fin)
            }

        /** Se puede juntar si no repite recordatorio y las ventanas de todos se cruzan. */
        fun puedeAceptar(otros: List<Candidato>): Boolean {
            val ids = miembros.map { it.id }.toSet()
            if (otros.any { it.id in ids }) return false
            val todos = miembros + otros
            return !todos.maxOf { it.inicio }.isAfter(todos.minOf { it.fin })
        }
    }

    private fun minutosEntre(a: LocalTime, b: LocalTime): Long = Duration.between(a, b).toMinutes()
}
