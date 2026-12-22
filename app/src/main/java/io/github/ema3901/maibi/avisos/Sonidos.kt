package io.github.ema3901.maibi.avisos

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File

/**
 * Guarda qué sonido eligió el usuario y prepara los audios propios.
 *
 * Los audios propios se **copian** dentro de la app: así siguen funcionando aunque el usuario borre o mueva
 * el original, y entran en el respaldo. Se entregan al sistema con un FileProvider.
 */
class Sonidos(private val context: Context) {

    private val prefs = context.getSharedPreferences("sonidos", Context.MODE_PRIVATE)
    private val carpeta get() = File(context.filesDir, "sonidos").apply { mkdirs() }

    var actual: Sonido
        get() = when (prefs.getString(TIPO, SISTEMA)) {
            VIBRAR -> Sonido.SoloVibrar
            PERSONALIZADO -> prefs.getString(URI, null)?.let { Sonido.Personalizado(it.toUri()) } ?: Sonido.DelSistema
            else -> Sonido.DelSistema
        }
        set(valor) {
            prefs.edit().apply {
                when (valor) {
                    Sonido.DelSistema -> putString(TIPO, SISTEMA).remove(URI)
                    Sonido.SoloVibrar -> putString(TIPO, VIBRAR).remove(URI)
                    is Sonido.Personalizado -> putString(TIPO, PERSONALIZADO).putString(URI, valor.uri.toString())
                }
            }.apply()
            Notificaciones.crearCanales(context, valor)
            borrarAudiosSinUso(valor)
        }

    /** Nombre para mostrar en Ajustes ("Del teléfono", "Solo vibrar", o el nombre del audio). */
    var nombre: String
        get() = prefs.getString(NOMBRE, null) ?: when (actual) {
            Sonido.DelSistema -> "Sonido del teléfono"
            Sonido.SoloVibrar -> "Solo vibrar"
            is Sonido.Personalizado -> "Personalizado"
        }
        set(valor) = prefs.edit().putString(NOMBRE, valor).apply()

    /**
     * Copia un audio elegido por el usuario (de su almacenamiento) y devuelve un Uri que el sistema puede leer.
     * Devuelve null si no se pudo leer.
     */
    fun importarAudio(origen: Uri): Pair<Uri, String>? = runCatching {
        val nombreOriginal = nombreDe(origen) ?: "audio"
        val extension = nombreOriginal.substringAfterLast('.', "mp3").take(5)
        val destino = File(carpeta, "aviso_${System.currentTimeMillis()}.$extension")
        context.contentResolver.openInputStream(origen)!!.use { entrada ->
            destino.outputStream().use { salida -> entrada.copyTo(salida) }
        }
        uriDe(destino) to nombreOriginal.substringBeforeLast('.')
    }.getOrNull()

    fun uriDe(archivo: File): Uri = FileProvider.getUriForFile(context, autoridad(context), archivo)

    private fun nombreDe(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private fun borrarAudiosSinUso(enUso: Sonido) {
        val nombreEnUso = (enUso as? Sonido.Personalizado)?.uri?.lastPathSegment
        carpeta.listFiles()?.filter { it.name != nombreEnUso }?.forEach { it.delete() }
    }

    companion object {
        private const val TIPO = "tipo"
        private const val URI = "uri"
        private const val NOMBRE = "nombre"
        private const val SISTEMA = "sistema"
        private const val VIBRAR = "vibrar"
        private const val PERSONALIZADO = "personalizado"

        fun autoridad(context: Context) = "${context.packageName}.archivos"

        /**
         * El sistema (SystemUI) es quien reproduce el sonido de la notificación, así que necesita permiso para leer
         * nuestros audios. El permiso dura hasta que se reinicia el teléfono, por eso se vuelve a dar al crear canales.
         */
        fun darPermisoAlSistema(context: Context, sonido: Sonido) {
            val uri = (sonido as? Sonido.Personalizado)?.uri ?: return
            if (uri.authority != autoridad(context)) return
            for (paquete in listOf("com.android.systemui", "android")) {
                runCatching { context.grantUriPermission(paquete, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
        }
    }
}
