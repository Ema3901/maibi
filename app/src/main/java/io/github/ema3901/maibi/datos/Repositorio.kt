package io.github.ema3901.maibi.datos

import io.github.ema3901.maibi.core.agenda.Agenda
import io.github.ema3901.maibi.core.agenda.Ocurrencia
import io.github.ema3901.maibi.core.agenda.Pausa
import io.github.ema3901.maibi.core.agenda.PlanCalendario
import io.github.ema3901.maibi.core.racha.Marca
import io.github.ema3901.maibi.core.racha.Racha
import io.github.ema3901.maibi.core.racha.RachaHabito
import io.github.ema3901.maibi.core.regla.Calendario
import io.github.ema3901.maibi.core.regla.Ciclo
import io.github.ema3901.maibi.core.regla.Flexible
import io.github.ema3901.maibi.core.regla.IntervaloFlexible
import io.github.ema3901.maibi.core.regla.Regla
import io.github.ema3901.maibi.core.regla.ReglaCalendario
import io.github.ema3901.maibi.core.regla.ReglaTexto
import io.github.ema3901.maibi.core.regla.SegunNecesidad
import io.github.ema3901.maibi.core.regla.VecesPorSemana
import io.github.ema3901.maibi.datos.bd.EstadoRegistro
import io.github.ema3901.maibi.datos.bd.HabitoDao
import io.github.ema3901.maibi.datos.bd.HabitoEntidad
import io.github.ema3901.maibi.datos.bd.HorarioEntidad
import io.github.ema3901.maibi.datos.bd.MovimientoEntidad
import io.github.ema3901.maibi.datos.bd.PausaEntidad
import io.github.ema3901.maibi.datos.bd.RegistroEntidad
import io.github.ema3901.maibi.datos.bd.RegistroEntidad.Companion.SIN_HORA
import io.github.ema3901.maibi.datos.bd.VersionReglaEntidad
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Une la base de datos con el motor (`core`): qué toca hoy, marcar, mover, pausar, rachas.
 *
 * Las pantallas escuchan [cambios] para volver a cargar después de cualquier modificación.
 */
class Repositorio(
    private val dao: HabitoDao,
    private val leerAjustes: () -> Ajustes = { Ajustes() },
    private val reloj: Clock = Clock.systemDefaultZone(),
) {
    /** Los ajustes actuales (se leen cada vez, por si cambiaron). */
    val ajustes: Ajustes get() = leerAjustes()

    private val _cambios = MutableStateFlow(0L)

    /** Cambia cada vez que se modifica algo. */
    val cambios: StateFlow<Long> = _cambios.asStateFlow()

    private fun avisar() {
        _cambios.value = _cambios.value + 1
    }

    /** El día lógico de hoy (de madrugada sigue siendo "ayer"). */
    fun hoy(): LocalDate = ajustes.diaLogico.fechaDe(LocalDateTime.now(reloj))

    // ─────────────────────────── Crear y editar ───────────────────────────

    suspend fun crearHabito(
        nombre: String,
        regla: Regla,
        horas: List<LocalTime>,
        nota: String? = null,
        icono: String? = null,
        desde: LocalDate = hoy(),
    ): Long {
        val id = dao.crearHabito(
            habito = HabitoEntidad(nombre = nombre.trim(), nota = nota?.trim()?.ifBlank { null }, icono = icono),
            regla = ReglaTexto.codificar(regla),
            desde = desde,
            horas = horas.distinct().sorted().map { HorarioEntidad(habitoId = 0, hora = it) },
        )
        avisar()
        return id
    }

    /**
     * Edita un hábito. Si la regla cambió, se agrega una versión nueva **desde hoy**: el historial se conserva.
     * Las horas que se quitan se desactivan (conservan sus registros); las que se quedan mantienen su id.
     */
    suspend fun editarHabito(
        id: Long,
        nombre: String,
        regla: Regla,
        horas: List<LocalTime>,
        nota: String? = null,
        icono: String? = null,
    ) {
        val habito = dao.habito(id) ?: return
        dao.actualizarHabito(habito.copy(nombre = nombre.trim(), nota = nota?.trim()?.ifBlank { null }, icono = icono))

        val texto = ReglaTexto.codificar(regla)
        if (dao.versiones(id).lastOrNull()?.regla != texto) {
            dao.insertarVersion(VersionReglaEntidad(habitoId = id, regla = texto, desde = hoy()))
        }

        val actuales = dao.horarios(id)
        val nuevas = horas.distinct()
        actuales.filter { it.hora !in nuevas }.forEach { dao.desactivarHorario(it.id) }
        val agregar = nuevas.filter { h -> actuales.none { it.hora == h } }
        if (agregar.isNotEmpty()) dao.insertarHorarios(agregar.map { HorarioEntidad(habitoId = id, hora = it) })
        avisar()
    }

    suspend fun archivar(id: Long, archivado: Boolean = true) {
        val habito = dao.habito(id) ?: return
        dao.actualizarHabito(habito.copy(archivado = archivado))
        avisar()
    }

    /** Borra el hábito y todo su historial. */
    suspend fun borrar(id: Long) {
        val habito = dao.habito(id) ?: return
        dao.borrarHabito(habito)
        avisar()
    }

    /** Pausa desde hoy (hoy ya no toca). */
    suspend fun pausar(id: Long) {
        if (estaPausado(id, hoy())) return
        dao.insertarPausa(PausaEntidad(habitoId = id, desde = hoy()))
        avisar()
    }

    /** Reanuda: vuelve a tocar desde hoy. */
    suspend fun reanudar(id: Long) {
        val hoy = hoy()
        dao.borrarPausasAbiertasDesde(id, hoy)
        dao.terminarPausa(id, hoy.minusDays(1))
        avisar()
    }

    private suspend fun estaPausado(id: Long, fecha: LocalDate): Boolean =
        dao.pausas(id).map(::aPausa).any { it.contiene(fecha) }

    // ─────────────────────────── Hoy ───────────────────────────

    /** Todo lo que aparece en la pantalla Hoy, ordenado por la primera hora. Los de "según necesidad" no aparecen. */
    suspend fun itemsDe(fecha: LocalDate = hoy()): List<ItemHoy> {
        val registrosDelDia = dao.registrosDe(fecha)
        val items = dao.habitosActivos().mapNotNull { habito -> itemDe(habito, fecha, registrosDelDia) }
        return items.sortedWith(compareBy<ItemHoy> { primeraHora(it) ?: LocalTime.MAX }.thenBy { it.habito.orden })
    }

    private fun primeraHora(item: ItemHoy): LocalTime? =
        (item as? ItemHoy.DeCalendario)?.tomas?.mapNotNull { it.hora }?.minOrNull()

    private suspend fun itemDe(habito: HabitoEntidad, fecha: LocalDate, registrosDelDia: List<RegistroEntidad>): ItemHoy? {
        val version = versionEn(dao.versiones(habito.id), fecha) ?: return null
        val pausas = dao.pausas(habito.id).map(::aPausa)
        return when (val regla = ReglaTexto.decodificar(version.regla)) {
            is ReglaCalendario -> {
                val plan = PlanCalendario(regla, version.desde, movimientosDe(habito.id), pausas)
                val ocurrencias = Agenda.ocurrenciasEn(plan, fecha)
                if (ocurrencias.isEmpty()) return null
                val horarios = dao.horarios(habito.id)
                val propios = registrosDelDia.filter { it.habitoId == habito.id }
                val tomas = ocurrencias.flatMap { oc -> tomasDe(habito, oc, horarios, propios) }
                val ciclo = regla as? Ciclo
                ItemHoy.DeCalendario(
                    habito = habito,
                    regla = regla,
                    tomas = tomas,
                    diaDelCiclo = ciclo?.let { Calendario.diaDelCiclo(it, fecha, version.desde) },
                    longitudCiclo = ciclo?.longitud,
                )
            }
            is VecesPorSemana -> {
                if (pausas.any { it.contiene(fecha) }) return null
                val inicioSemana = Flexible.inicioDeSemana(fecha, ajustes.primerDiaSemana)
                val hechos = hechosEntre(habito.id, inicioSemana, fecha)
                ItemHoy.DeSemana(
                    habito = habito,
                    regla = regla,
                    estado = Flexible.estadoSemana(regla, fecha, hechos.size, ajustes.primerDiaSemana),
                    hechaHoy = fecha in hechos,
                )
            }
            is IntervaloFlexible -> {
                if (pausas.any { it.contiene(fecha) }) return null
                val hechos = hechosEntre(habito.id, version.desde.minusYears(1), fecha)
                val hechaHoy = fecha in hechos
                val ultimaAntes = hechos.filter { it.isBefore(fecha) }.maxOrNull()
                ItemHoy.DeIntervalo(
                    habito = habito,
                    regla = regla,
                    info = Flexible.estadoIntervalo(regla, fecha, if (hechaHoy) fecha else ultimaAntes),
                    hechaHoy = hechaHoy,
                )
            }
            SegunNecesidad -> null
        }
    }

    private fun tomasDe(
        habito: HabitoEntidad,
        ocurrencia: Ocurrencia,
        horarios: List<HorarioEntidad>,
        registros: List<RegistroEntidad>,
    ): List<Toma> {
        val horas: List<Pair<Long, LocalTime?>> =
            if (horarios.isEmpty()) listOf(SIN_HORA to null) else horarios.map { it.id to it.hora }
        return horas.map { (horarioId, hora) ->
            val registro = registros.firstOrNull { it.horarioId == horarioId && it.programada == ocurrencia.programada }
            Toma(
                habitoId = habito.id,
                nombre = habito.nombre,
                icono = habito.icono,
                horarioId = horarioId,
                hora = hora,
                programada = ocurrencia.programada,
                efectiva = ocurrencia.efectiva,
                estado = when (registro?.estado) {
                    null -> EstadoToma.PENDIENTE
                    EstadoRegistro.HECHO -> EstadoToma.HECHA
                    EstadoRegistro.OMITIDO -> EstadoToma.OMITIDA
                    EstadoRegistro.NO_HECHO -> EstadoToma.NO_HECHA
                },
            )
        }
    }

    /** Las tomas pendientes de [fecha] (para el cierre del día). */
    suspend fun pendientesDe(fecha: LocalDate = hoy()): List<Toma> =
        itemsDe(fecha).filterIsInstance<ItemHoy.DeCalendario>()
            .flatMap { it.tomas }
            .filter { it.estado == EstadoToma.PENDIENTE }

    // ─────────────────────────── Marcar ───────────────────────────

    suspend fun marcar(toma: Toma, estado: EstadoRegistro) = marcar(toma.clave, estado)

    suspend fun marcar(clave: ClaveToma, estado: EstadoRegistro) {
        dao.guardarRegistro(
            RegistroEntidad(
                habitoId = clave.habitoId,
                horarioId = clave.horarioId,
                programada = clave.programada,
                efectiva = clave.efectiva,
                estado = estado,
            ),
        )
        avisar()
    }

    /** Deshacer: la toma vuelve a quedar pendiente. */
    suspend fun deshacer(toma: Toma) = deshacer(toma.clave)

    suspend fun deshacer(clave: ClaveToma) {
        dao.borrarRegistro(clave.habitoId, clave.horarioId, clave.programada)
        avisar()
    }

    /** Marca como hecho un hábito sin hora fija ("X por semana", "cada X a Y días", "según necesidad"). */
    suspend fun marcarFlexible(habitoId: Long, fecha: LocalDate = hoy()) {
        dao.guardarRegistro(
            RegistroEntidad(habitoId = habitoId, programada = fecha, efectiva = fecha, estado = EstadoRegistro.HECHO),
        )
        avisar()
    }

    suspend fun deshacerFlexible(habitoId: Long, fecha: LocalDate = hoy()) {
        dao.borrarRegistro(habitoId, SIN_HORA, fecha)
        avisar()
    }

    /** Lo pendiente de [fecha] queda como "no hecho". Lo llama el cierre del día al terminar el día lógico. */
    suspend fun cerrarDia(fecha: LocalDate) {
        pendientesDe(fecha).forEach { toma ->
            dao.guardarRegistro(
                RegistroEntidad(
                    habitoId = toma.habitoId,
                    horarioId = toma.horarioId,
                    programada = toma.programada,
                    efectiva = toma.efectiva,
                    estado = EstadoRegistro.NO_HECHO,
                ),
            )
        }
        avisar()
    }

    // ─────────────────────────── Mover para mañana ───────────────────────────

    /** "Mover para mañana" solo se ofrece si mañana no toca ya por la regla. */
    suspend fun puedeMover(toma: Toma): Boolean = puedeMover(toma.clave)

    suspend fun puedeMover(clave: ClaveToma): Boolean {
        val version = versionEn(dao.versiones(clave.habitoId), clave.efectiva) ?: return false
        val regla = ReglaTexto.decodificar(version.regla) as? ReglaCalendario ?: return false
        val plan = PlanCalendario(regla, version.desde, movimientosDe(clave.habitoId))
        return Agenda.moverTieneSentido(plan, clave.efectiva)
    }

    /**
     * Mueve **solo esa ocurrencia** al día siguiente. Lo hecho se mueve con ella; lo omitido vuelve a quedar pendiente.
     * El resto del calendario no cambia.
     */
    suspend fun moverParaManana(toma: Toma) = moverParaManana(toma.clave)

    suspend fun moverParaManana(clave: ClaveToma) {
        val nueva = clave.efectiva.plusDays(1)
        dao.guardarMovimiento(MovimientoEntidad(clave.habitoId, clave.programada, nueva))
        dao.borrarFallidos(clave.habitoId, clave.programada)
        dao.moverRegistros(clave.habitoId, clave.programada, nueva)
        avisar()
    }

    // ─────────────────────────── Detalle y rachas ───────────────────────────

    /** Todos los hábitos activos (o archivados) con su detalle, para la lista. */
    suspend fun lista(archivados: Boolean = false, fecha: LocalDate = hoy()): List<DetalleHabito> =
        dao.habitos(archivados).mapNotNull { detalle(it.id, fecha) }

    suspend fun detalle(id: Long, fecha: LocalDate = hoy()): DetalleHabito? {
        val habito = dao.habito(id) ?: return null
        val versiones = dao.versiones(id)
        val actual = versiones.lastOrNull() ?: return null
        val regla = ReglaTexto.decodificar(actual.regla)
        val pausas = dao.pausas(id).map(::aPausa)

        val proxima = (regla as? ReglaCalendario)?.let {
            Agenda.siguienteFecha(PlanCalendario(it, actual.desde, movimientosDe(id), pausas), fecha)
        }

        return DetalleHabito(
            habito = habito,
            regla = regla,
            reglaDesde = actual.desde,
            horas = dao.horarios(id).map { it.hora },
            pausado = pausas.any { it.contiene(fecha) },
            racha = racha(id, regla, versiones, pausas, fecha),
            proxima = proxima,
            historial = dao.registrosEntre(id, fecha.minusDays(90), fecha.plusDays(1)),
        )
    }

    private suspend fun racha(
        id: Long,
        regla: Regla,
        versiones: List<VersionReglaEntidad>,
        pausas: List<Pausa>,
        fecha: LocalDate,
    ): Racha {
        val registros = dao.registros(id)
        val hechos = registros.filter { it.estado == EstadoRegistro.HECHO }.map { it.efectiva }
        val desde = versiones.last().desde
        return when (regla) {
            is ReglaCalendario -> {
                val ocurrencias = ocurrenciasCalendario(versiones, movimientosDe(id), pausas, versiones.first().desde, fecha)
                val marcas = registros.groupBy({ it.programada }) {
                    if (it.estado == EstadoRegistro.HECHO) Marca.HECHA else Marca.FALLADA
                }
                val tomas = dao.horarios(id).size.coerceAtLeast(1)
                RachaHabito.calendario(ocurrencias, marcas, tomas, fecha)
            }
            is VecesPorSemana -> RachaHabito.vecesPorSemana(regla, desde, fecha, hechos, ajustes.primerDiaSemana)
            is IntervaloFlexible -> RachaHabito.intervalo(regla, hechos, fecha)
            SegunNecesidad -> Racha(0, 0)
        }
    }

    /**
     * Ocurrencias de calendario entre [desde] y [hasta], respetando cada versión de la regla:
     * cada versión aplica desde su fecha hasta el día antes de la siguiente.
     */
    private fun ocurrenciasCalendario(
        versiones: List<VersionReglaEntidad>,
        movimientos: Map<LocalDate, LocalDate>,
        pausas: List<Pausa>,
        desde: LocalDate,
        hasta: LocalDate,
    ): List<Ocurrencia> {
        val resultado = mutableListOf<Ocurrencia>()
        versiones.forEachIndexed { i, version ->
            val regla = ReglaTexto.decodificar(version.regla) as? ReglaCalendario ?: return@forEachIndexed
            val finVersion = versiones.getOrNull(i + 1)?.desde?.minusDays(1) ?: hasta
            val inicio = maxOf(desde, version.desde)
            if (inicio.isAfter(finVersion) || inicio.isAfter(hasta)) return@forEachIndexed
            // Se buscan unos días de más para incluir ocurrencias del final que se movieron más allá.
            val fin = minOf(hasta, finVersion.plusDays(7))
            val plan = PlanCalendario(regla, version.desde, movimientos, pausas)
            resultado += Agenda.ocurrencias(plan, inicio, fin)
                .filter { !it.programada.isAfter(finVersion) && !it.programada.isBefore(version.desde) }
        }
        return resultado.sortedBy { it.efectiva }
    }

    // ─────────────────────────── Auxiliares ───────────────────────────

    /** La versión de la regla vigente en [fecha]: la última que empezó ese día o antes. */
    private fun versionEn(versiones: List<VersionReglaEntidad>, fecha: LocalDate): VersionReglaEntidad? =
        versiones.lastOrNull { !it.desde.isAfter(fecha) }

    private suspend fun movimientosDe(id: Long): Map<LocalDate, LocalDate> =
        dao.movimientos(id).associate { it.programada to it.efectiva }

    private suspend fun hechosEntre(id: Long, desde: LocalDate, hasta: LocalDate): List<LocalDate> =
        dao.registrosEntre(id, desde, hasta).filter { it.estado == EstadoRegistro.HECHO }.map { it.efectiva }

    private fun aPausa(p: PausaEntidad) = Pausa(p.desde, p.hasta)
}
