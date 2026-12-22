package io.github.ema3901.maibi.avisos

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.ema3901.maibi.contenedor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Recibe las alarmas programadas por [Programador]. */
class AlarmaReceptor : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendiente = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    Programador.ACCION_RECORDATORIO -> Programador.avisarVencidas(context)
                    Programador.ACCION_POSPUESTO -> Programador.avisarPospuesto(context, intent)
                    Programador.ACCION_CIERRE -> Programador.avisarCierre(context)
                    // El fin del día solo necesita reprogramar: ahí se cierran los días que terminaron.
                    Programador.ACCION_FIN_DIA -> Unit
                }
                Programador.reprogramar(context)
            } catch (e: Exception) {
                Log.w("Maibi", "Falló la alarma ${intent.action}", e)
            } finally {
                pendiente.finish()
            }
        }
    }
}

/**
 * Android borra las alarmas al reiniciar el teléfono, y quedan mal si cambia la hora o la zona horaria.
 * Aquí se vuelven a programar.
 */
class ReinicioReceptor : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACCIONES) return
        val pendiente = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // El permiso para leer un audio propio se pierde al reiniciar: crear los canales lo vuelve a dar.
                Notificaciones.crearCanales(context, context.contenedor.sonidos.actual)
                Programador.reprogramar(context)
            } catch (e: Exception) {
                Log.w("Maibi", "No se pudo reprogramar tras ${intent.action}", e)
            } finally {
                pendiente.finish()
            }
        }
    }

    private companion object {
        val ACCIONES = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}
