package io.github.ema3901.maibi.datos.bd

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
abstract class HabitoDao {

    // ───────────── Hábitos ─────────────

    @Insert
    abstract suspend fun insertarHabito(habito: HabitoEntidad): Long

    @Update
    abstract suspend fun actualizarHabito(habito: HabitoEntidad)

    @Delete
    abstract suspend fun borrarHabito(habito: HabitoEntidad)

    @Query("SELECT * FROM habitos WHERE id = :id")
    abstract suspend fun habito(id: Long): HabitoEntidad?

    @Query("SELECT * FROM habitos WHERE archivado = :archivados ORDER BY orden, nombre")
    abstract fun observarHabitos(archivados: Boolean = false): Flow<List<HabitoEntidad>>

    @Query("SELECT * FROM habitos WHERE archivado = 0 ORDER BY orden, nombre")
    abstract suspend fun habitosActivos(): List<HabitoEntidad>

    @Query("SELECT * FROM habitos WHERE archivado = :archivados ORDER BY orden, nombre")
    abstract suspend fun habitos(archivados: Boolean): List<HabitoEntidad>

    // ───────────── Versiones de regla ─────────────

    /** Si ya hay una versión que empieza ese mismo día, se reemplaza (editar dos veces en un día). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertarVersion(version: VersionReglaEntidad): Long

    @Query("SELECT * FROM versiones_regla WHERE habitoId = :habitoId ORDER BY desde")
    abstract suspend fun versiones(habitoId: Long): List<VersionReglaEntidad>

    // ───────────── Horarios ─────────────

    @Insert
    abstract suspend fun insertarHorarios(horarios: List<HorarioEntidad>): List<Long>

    /** Quitar una hora: se desactiva para no perder sus registros. */
    @Query("UPDATE horarios SET activo = 0 WHERE id = :id")
    abstract suspend fun desactivarHorario(id: Long)

    @Query("SELECT * FROM horarios WHERE habitoId = :habitoId AND activo = 1 ORDER BY hora")
    abstract suspend fun horarios(habitoId: Long): List<HorarioEntidad>

    @Query("SELECT * FROM horarios WHERE activo = 1 ORDER BY hora")
    abstract suspend fun todosLosHorarios(): List<HorarioEntidad>

    // ───────────── Movimientos y pausas ─────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun guardarMovimiento(movimiento: MovimientoEntidad)

    @Query("SELECT * FROM movimientos WHERE habitoId = :habitoId")
    abstract suspend fun movimientos(habitoId: Long): List<MovimientoEntidad>

    @Insert
    abstract suspend fun insertarPausa(pausa: PausaEntidad): Long

    /** Termina la pausa abierta (la que tiene hasta = null). */
    @Query("UPDATE pausas SET hasta = :hasta WHERE habitoId = :habitoId AND hasta IS NULL")
    abstract suspend fun terminarPausa(habitoId: Long, hasta: LocalDate)

    /** Borra la pausa abierta si empezó en [desde] o después (pausar y reanudar el mismo día). */
    @Query("DELETE FROM pausas WHERE habitoId = :habitoId AND hasta IS NULL AND desde >= :desde")
    abstract suspend fun borrarPausasAbiertasDesde(habitoId: Long, desde: LocalDate)

    @Query("SELECT * FROM pausas WHERE habitoId = :habitoId ORDER BY desde")
    abstract suspend fun pausas(habitoId: Long): List<PausaEntidad>

    // ───────────── Registros ─────────────

    /** Marcar una toma. Si ya tenía registro (por ejemplo, se cambia de omitido a hecho), se reemplaza. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun guardarRegistro(registro: RegistroEntidad): Long

    /** Deshacer: la toma vuelve a quedar pendiente. */
    @Query("DELETE FROM registros WHERE habitoId = :habitoId AND horarioId = :horarioId AND programada = :programada")
    abstract suspend fun borrarRegistro(habitoId: Long, horarioId: Long, programada: LocalDate)

    /** Al mover una ocurrencia, sus tomas ya marcadas se mueven con ella. */
    @Query("UPDATE registros SET efectiva = :efectiva WHERE habitoId = :habitoId AND programada = :programada")
    abstract suspend fun moverRegistros(habitoId: Long, programada: LocalDate, efectiva: LocalDate)

    /** Al mover una ocurrencia, lo omitido o no hecho se borra: vuelve a quedar pendiente. */
    @Query("DELETE FROM registros WHERE habitoId = :habitoId AND programada = :programada AND estado != 'HECHO'")
    abstract suspend fun borrarFallidos(habitoId: Long, programada: LocalDate)

    @Query("SELECT * FROM registros WHERE efectiva = :fecha")
    abstract suspend fun registrosDe(fecha: LocalDate): List<RegistroEntidad>

    @Query("SELECT * FROM registros WHERE habitoId = :habitoId ORDER BY efectiva")
    abstract suspend fun registros(habitoId: Long): List<RegistroEntidad>

    @Query("SELECT * FROM registros WHERE habitoId = :habitoId AND efectiva BETWEEN :desde AND :hasta ORDER BY efectiva DESC")
    abstract suspend fun registrosEntre(habitoId: Long, desde: LocalDate, hasta: LocalDate): List<RegistroEntidad>

    // ───────────── Operaciones completas ─────────────

    /** Crea un hábito con su primera regla y sus horas, todo o nada. */
    @Transaction
    open suspend fun crearHabito(habito: HabitoEntidad, regla: String, desde: LocalDate, horas: List<HorarioEntidad>): Long {
        val id = insertarHabito(habito)
        insertarVersion(VersionReglaEntidad(habitoId = id, regla = regla, desde = desde))
        insertarHorarios(horas.map { it.copy(id = 0, habitoId = id) })
        return id
    }
}
