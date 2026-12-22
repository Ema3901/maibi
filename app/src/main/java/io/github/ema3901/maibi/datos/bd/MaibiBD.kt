package io.github.ema3901.maibi.datos.bd

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        HabitoEntidad::class,
        VersionReglaEntidad::class,
        HorarioEntidad::class,
        MovimientoEntidad::class,
        PausaEntidad::class,
        RegistroEntidad::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Convertidores::class)
abstract class MaibiBD : RoomDatabase() {

    abstract fun habitos(): HabitoDao

    companion object {
        private const val NOMBRE = "maibi.db"

        @Volatile
        private var instancia: MaibiBD? = null

        fun obtener(context: Context): MaibiBD =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(context.applicationContext, MaibiBD::class.java, NOMBRE)
                    .build()
                    .also { instancia = it }
            }
    }
}
