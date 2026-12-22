package io.github.ema3901.maibi.avisos

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.ema3901.maibi.MainActivity
import io.github.ema3901.maibi.R
import io.github.ema3901.maibi.core.recordatorio.OpcionPosponer
import io.github.ema3901.maibi.datos.ClaveToma

/** Cómo suena un recordatorio. */
sealed interface Sonido {
    /** El sonido de notificación del teléfono. */
    data object DelSistema : Sonido

    /** Un tono elegido: de los del teléfono o un audio propio. */
    data class Personalizado(val uri: Uri) : Sonido

    /** Sin sonido, solo vibra. */
    data object SoloVibrar : Sonido
}

/**
 * Crea y muestra las notificaciones de Maibi.
 *
 * Desde Android 8, el sonido de una notificación lo decide su **canal**, y un canal ya creado no se puede cambiar.
 * Por eso cada configuración de sonido tiene su propio canal: al cambiar el sonido se crea uno nuevo
 * y se borra el viejo.
 */
object Notificaciones {

    private const val GRUPO = "maibi_recordatorios"
    private const val CANAL_CIERRE = "cierre_dia"
    private const val ID_CIERRE = 1
    private val VIBRACION = longArrayOf(0, 250, 150, 250)

    // ─────────────────────────── Canales ───────────────────────────

    /** Id del canal para [sonido]. Cambia si cambia el sonido. */
    fun idCanal(sonido: Sonido): String = when (sonido) {
        Sonido.DelSistema -> "recordatorios_sistema"
        Sonido.SoloVibrar -> "recordatorios_vibrar"
        is Sonido.Personalizado -> "recordatorios_" + sonido.uri.toString().hashCode().toUInt().toString(16)
    }

    /**
     * Crea (o recrea) los canales. Llamar al abrir la app y al cambiar el sonido en Ajustes.
     * Los canales de recordatorios que ya no se usan se borran.
     */
    fun crearCanales(context: Context, sonido: Sonido) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        Sonidos.darPermisoAlSistema(context, sonido)
        val manager = context.getSystemService(NotificationManager::class.java)
        val actual = idCanal(sonido)

        manager.notificationChannels
            .filter { it.id.startsWith("recordatorios_") && it.id != actual }
            .forEach { manager.deleteNotificationChannel(it.id) }

        val audio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val recordatorios = NotificationChannel(actual, "Recordatorios", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Avisos de tus hábitos a su hora"
            enableVibration(true)
            vibrationPattern = VIBRACION
            when (sonido) {
                Sonido.DelSistema -> setSound(Settings.System.DEFAULT_NOTIFICATION_URI, audio)
                is Sonido.Personalizado -> setSound(sonido.uri, audio)
                Sonido.SoloVibrar -> setSound(null, null)
            }
        }
        val cierre = NotificationChannel(CANAL_CIERRE, "Cierre del día", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Resumen de lo que quedó pendiente"
        }
        manager.createNotificationChannels(listOf(recordatorios, cierre))
    }

    // ─────────────────────────── Permiso ───────────────────────────

    /** En Android 13+ hay que pedir permiso para notificar. */
    fun tienePermiso(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    // ─────────────────────────── Recordatorio de una toma ───────────────────────────

    /**
     * Notificación de una toma con tres botones: **Hecho**, **En la noche** (o **En 1 hora**) y **Omitir**.
     *
     * [mismaHora] es la cantidad de tomas que suenan juntas: si es más de 1, se agrupan.
     */
    @SuppressLint("MissingPermission")
    fun mostrarToma(
        context: Context,
        sonido: Sonido,
        clave: ClaveToma,
        titulo: String,
        texto: String,
        posponer: OpcionPosponer,
        mismaHora: Int = 1,
    ) {
        if (!tienePermiso(context)) return
        val id = clave.idNotificacion
        val etiquetaPosponer = when (posponer) {
            OpcionPosponer.EN_LA_NOCHE -> "En la noche"
            OpcionPosponer.EN_UNA_HORA -> "En 1 hora"
        }

        val notificacion = NotificationCompat.Builder(context, idCanal(sonido))
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(abrirApp(context, id))
            .addAction(0, "Hecho", accion(context, AccionesReceptor.HECHO, clave, titulo))
            .addAction(0, etiquetaPosponer, accion(context, AccionesReceptor.POSPONER, clave, titulo))
            .addAction(0, "Omitir", accion(context, AccionesReceptor.OMITIR, clave, titulo))
            .apply {
                if (mismaHora > 1) setGroup(GRUPO)
                aplicarSonidoAntiguo(this, sonido)
            }
            .build()

        NotificationManagerCompat.from(context).notify(id, notificacion)
        if (mismaHora > 1) mostrarResumenGrupo(context, sonido, mismaHora)
    }

    /**
     * Después de "Omitir": pregunta si se mueve para mañana (solo esa vez).
     * Reemplaza a la notificación de la toma y no vuelve a sonar.
     */
    @SuppressLint("MissingPermission")
    fun preguntarMover(context: Context, sonido: Sonido, clave: ClaveToma, titulo: String) {
        if (!tienePermiso(context)) return
        val id = clave.idNotificacion
        val notificacion = NotificationCompat.Builder(context, idCanal(sonido))
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle("$titulo: omitido")
            .setContentText("¿Lo mueves para mañana? Solo esta vez; lo demás sigue igual.")
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(abrirApp(context, id))
            .addAction(0, "Sí, mañana", accion(context, AccionesReceptor.MOVER, clave, titulo))
            .addAction(0, "No", accion(context, AccionesReceptor.NO_MOVER, clave, titulo))
            .build()
        NotificationManagerCompat.from(context).notify(id, notificacion)
    }

    fun quitar(context: Context, clave: ClaveToma) {
        NotificationManagerCompat.from(context).cancel(clave.idNotificacion)
    }

    // ─────────────────────────── Cierre del día ───────────────────────────

    @SuppressLint("MissingPermission")
    fun mostrarCierre(context: Context, pendientes: List<String>) {
        if (!tienePermiso(context) || pendientes.isEmpty()) return
        val texto = "Te quedaron: " + pendientes.joinToString(", ")
        val notificacion = NotificationCompat.Builder(context, CANAL_CIERRE)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle("Cierre del día")
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$texto. ¿Los hiciste?"))
            .setAutoCancel(true)
            .setContentIntent(abrirApp(context, ID_CIERRE, MainActivity.DESTINO_CIERRE))
            .build()
        NotificationManagerCompat.from(context).notify(ID_CIERRE, notificacion)
    }

    // ─────────────────────────── Auxiliares ───────────────────────────

    @SuppressLint("MissingPermission")
    private fun mostrarResumenGrupo(context: Context, sonido: Sonido, cantidad: Int) {
        val resumen = NotificationCompat.Builder(context, idCanal(sonido))
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle("$cantidad recordatorios")
            .setGroup(GRUPO)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(GRUPO.hashCode(), resumen)
    }

    /** En Android 7 (sin canales) el sonido se pone en cada notificación. Maibi pide Android 8+, pero no estorba. */
    private fun aplicarSonidoAntiguo(builder: NotificationCompat.Builder, sonido: Sonido) {
        when (sonido) {
            Sonido.DelSistema -> builder.setDefaults(NotificationCompat.DEFAULT_ALL)
            is Sonido.Personalizado -> builder.setSound(sonido.uri).setVibrate(VIBRACION)
            Sonido.SoloVibrar -> builder.setSound(null).setVibrate(VIBRACION)
        }
    }

    private fun abrirApp(context: Context, codigo: Int, destino: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            destino?.let { putExtra(MainActivity.EXTRA_DESTINO, it) }
        }
        return PendingIntent.getActivity(
            context, codigo, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun accion(context: Context, accion: String, clave: ClaveToma, titulo: String): PendingIntent {
        val intent = AccionesReceptor.intent(context, accion, clave, titulo)
        // El código debe ser distinto por acción y por toma, o Android reutiliza el mismo PendingIntent.
        val codigo = 31 * clave.idNotificacion + accion.hashCode()
        return PendingIntent.getBroadcast(
            context, codigo, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
