package io.github.ema3901.maibi.datos.bd

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Cómo se guardan las fechas en SQLite.
 *
 * - LocalDate → texto ISO ("2026-12-18"): se lee fácil y ordena bien.
 * - LocalTime → minutos desde medianoche (9:30 → 570).
 * - Instant → milisegundos.
 */
class Convertidores {
    @TypeConverter fun fechaATexto(fecha: LocalDate?): String? = fecha?.toString()
    @TypeConverter fun textoAFecha(texto: String?): LocalDate? = texto?.let(LocalDate::parse)

    @TypeConverter fun horaAMinutos(hora: LocalTime?): Int? = hora?.let { it.hour * 60 + it.minute }
    @TypeConverter fun minutosAHora(minutos: Int?): LocalTime? = minutos?.let { LocalTime.of(it / 60, it % 60) }

    @TypeConverter fun instanteAMilis(instante: Instant?): Long? = instante?.toEpochMilli()
    @TypeConverter fun milisAInstante(milis: Long?): Instant? = milis?.let(Instant::ofEpochMilli)
}
