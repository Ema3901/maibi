package io.github.ema3901.maibi

import android.app.Application
import android.content.Context
import io.github.ema3901.maibi.avisos.Notificaciones
import io.github.ema3901.maibi.avisos.Programador
import io.github.ema3901.maibi.avisos.Sonidos
import io.github.ema3901.maibi.datos.Repositorio
import io.github.ema3901.maibi.datos.bd.MaibiBD
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * Crea las piezas de la app una sola vez (en lugar de Hilt).
 * Desde cualquier lugar: `context.contenedor.repositorio`.
 */
class Contenedor(context: Context) {
    val bd: MaibiBD by lazy { MaibiBD.obtener(context) }
    val repositorio: Repositorio by lazy { Repositorio(bd.habitos()) }
    val sonidos: Sonidos by lazy { Sonidos(context) }

    /** Para tareas de fondo que deben seguir aunque se cierre una pantalla. */
    val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

class MaibiApp : Application() {
    lateinit var contenedor: Contenedor
        private set

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        contenedor = Contenedor(this)
        Notificaciones.crearCanales(this, contenedor.sonidos.actual)

        // Cada vez que cambia algo (crear, editar, marcar...), se reprograman las alarmas.
        // El debounce junta varios cambios seguidos en una sola reprogramación.
        contenedor.repositorio.cambios
            .debounce(500)
            .onEach { Programador.reprogramar(this) }
            .launchIn(contenedor.alcance)
    }
}

val Context.contenedor: Contenedor
    get() = (applicationContext as MaibiApp).contenedor
