package io.github.ema3901.maibi.avisos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.ema3901.maibi.contenedor
import io.github.ema3901.maibi.core.recordatorio.Posponer
import io.github.ema3901.maibi.datos.ClaveToma
import io.github.ema3901.maibi.datos.bd.EstadoRegistro
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

/** Recibe los botones de las notificaciones: Hecho, En la noche / En 1 hora, Omitir y la pregunta de mover. */
class AccionesReceptor : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val clave = leerClave(intent) ?: return
        val titulo = intent.getStringExtra(EXTRA_TITULO).orEmpty()
        val pendiente = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val contenedor = context.contenedor
                val repo = contenedor.repositorio
                val sonido = contenedor.sonidos.actual
                when (intent.action) {
                    HECHO -> {
                        repo.marcar(clave, EstadoRegistro.HECHO)
                        Programador.cancelarPospuesto(context, clave)
                        Notificaciones.quitar(context, clave)
                    }
                    POSPONER -> {
                        val ajustes = repo.ajustes
                        val momento = Posponer.nuevoMomento(LocalDateTime.now(), ajustes.horaNoche, ajustes.diaLogico)
                        Programador.posponer(context, clave, titulo, momento)
                        Notificaciones.quitar(context, clave)
                    }
                    OMITIR -> {
                        repo.marcar(clave, EstadoRegistro.OMITIDO)
                        Programador.cancelarPospuesto(context, clave)
                        if (repo.puedeMover(clave)) {
                            Notificaciones.preguntarMover(context, sonido, clave, titulo)
                        } else {
                            Notificaciones.quitar(context, clave)
                        }
                    }
                    MOVER -> {
                        repo.moverParaManana(clave)
                        Notificaciones.quitar(context, clave)
                    }
                    NO_MOVER -> Notificaciones.quitar(context, clave)
                }
                Programador.reprogramar(context)
            } catch (e: Exception) {
                // Por ejemplo, si el hábito ya se borró. No debe tumbar la app.
                Log.w("Maibi", "No se pudo aplicar ${intent.action}", e)
                Notificaciones.quitar(context, clave)
            } finally {
                pendiente.finish()
            }
        }
    }

    companion object {
        const val HECHO = "io.github.ema3901.maibi.HECHO"
        const val POSPONER = "io.github.ema3901.maibi.POSPONER"
        const val OMITIR = "io.github.ema3901.maibi.OMITIR"
        const val MOVER = "io.github.ema3901.maibi.MOVER"
        const val NO_MOVER = "io.github.ema3901.maibi.NO_MOVER"

        private const val EXTRA_HABITO = "habito"
        private const val EXTRA_HORARIO = "horario"
        private const val EXTRA_PROGRAMADA = "programada"
        private const val EXTRA_EFECTIVA = "efectiva"
        const val EXTRA_TITULO = "titulo"

        fun intent(context: Context, accion: String, clave: ClaveToma, titulo: String = ""): Intent =
            Intent(context, AccionesReceptor::class.java).setAction(accion).also { escribirClave(it, clave, titulo) }

        fun escribirClave(intent: Intent, clave: ClaveToma, titulo: String) {
            intent.putExtra(EXTRA_HABITO, clave.habitoId)
                .putExtra(EXTRA_HORARIO, clave.horarioId)
                .putExtra(EXTRA_PROGRAMADA, clave.programada.toString())
                .putExtra(EXTRA_EFECTIVA, clave.efectiva.toString())
                .putExtra(EXTRA_TITULO, titulo)
        }

        fun leerClave(intent: Intent): ClaveToma? = runCatching {
            ClaveToma(
                habitoId = intent.getLongExtra(EXTRA_HABITO, -1).also { require(it >= 0) },
                horarioId = intent.getLongExtra(EXTRA_HORARIO, 0),
                programada = LocalDate.parse(intent.getStringExtra(EXTRA_PROGRAMADA)),
                efectiva = LocalDate.parse(intent.getStringExtra(EXTRA_EFECTIVA)),
            )
        }.getOrNull()
    }
}
