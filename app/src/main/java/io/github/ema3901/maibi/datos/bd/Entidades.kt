package io.github.ema3901.maibi.datos.bd

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Un hábito. Su regla de repetición vive en [VersionReglaEntidad], para poder editarla sin perder historial. */
@Entity(tableName = "habitos")
data class HabitoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val nota: String? = null,
    /** Nombre del ícono del catálogo (por ahora un emoji). */
    val icono: String? = null,
    val creado: Instant = Instant.now(),
    val archivado: Boolean = false,
    /** Orden en la lista (menor = más arriba). */
    val orden: Int = 0,
)

/**
 * Una versión de la regla de un hábito, válida desde [desde].
 *
 * Al editar la regla se agrega una versión nueva con `desde = hoy`; las viejas se quedan para el historial.
 * [regla] es el texto de `ReglaTexto` (por ejemplo `cada:2`).
 */
@Entity(
    tableName = "versiones_regla",
    foreignKeys = [ForeignKey(
        entity = HabitoEntidad::class, parentColumns = ["id"], childColumns = ["habitoId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index(value = ["habitoId", "desde"], unique = true)],
)
data class VersionReglaEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitoId: Long,
    val regla: String,
    val desde: LocalDate,
)

/** Una hora de recordatorio de un hábito. Un hábito puede tener varias (crema a las 8:00 y a las 21:00). */
@Entity(
    tableName = "horarios",
    foreignKeys = [ForeignKey(
        entity = HabitoEntidad::class, parentColumns = ["id"], childColumns = ["habitoId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("habitoId")],
)
data class HorarioEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitoId: Long,
    val hora: LocalTime,
    /** Si se borra una hora, se desactiva (para no perder sus registros). */
    val activo: Boolean = true,
)

/** "Mover para mañana": la ocurrencia de [programada] se hace en [efectiva]. Solo esa vez. */
@Entity(
    tableName = "movimientos",
    primaryKeys = ["habitoId", "programada"],
    foreignKeys = [ForeignKey(
        entity = HabitoEntidad::class, parentColumns = ["id"], childColumns = ["habitoId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class MovimientoEntidad(
    val habitoId: Long,
    val programada: LocalDate,
    val efectiva: LocalDate,
)

/** Un periodo de pausa (por ejemplo, vacaciones). [hasta] null = sigue pausado. */
@Entity(
    tableName = "pausas",
    foreignKeys = [ForeignKey(
        entity = HabitoEntidad::class, parentColumns = ["id"], childColumns = ["habitoId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("habitoId")],
)
data class PausaEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitoId: Long,
    val desde: LocalDate,
    val hasta: LocalDate? = null,
)

enum class EstadoRegistro {
    /** Se hizo. */
    HECHO,

    /** El usuario eligió omitir. */
    OMITIDO,

    /** Terminó el día sin marcarse. */
    NO_HECHO,
}

/**
 * Lo que pasó con una toma: un hábito, una hora y la fecha en que tocaba.
 *
 * Si no hay registro, la toma está pendiente. [horarioId] es [SIN_HORA] (0) en hábitos sin hora
 * (no se usa null porque SQLite permite repetir nulls en un índice único).
 */
@Entity(
    tableName = "registros",
    foreignKeys = [ForeignKey(
        entity = HabitoEntidad::class, parentColumns = ["id"], childColumns = ["habitoId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [
        Index(value = ["habitoId", "horarioId", "programada"], unique = true),
        Index("efectiva"),
    ],
)
data class RegistroEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitoId: Long,
    val horarioId: Long = SIN_HORA,
    /** Día en que tocaba según la regla. */
    val programada: LocalDate,
    /** Día en que se hizo (distinto si se movió). */
    val efectiva: LocalDate,
    val estado: EstadoRegistro,
    val marcadoEn: Instant = Instant.now(),
    val nota: String? = null,
) {
    companion object {
        const val SIN_HORA = 0L
    }
}
