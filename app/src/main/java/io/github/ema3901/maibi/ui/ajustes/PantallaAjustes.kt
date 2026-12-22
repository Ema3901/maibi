package io.github.ema3901.maibi.ui.ajustes

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.ema3901.maibi.avisos.Notificaciones
import io.github.ema3901.maibi.avisos.Programador
import io.github.ema3901.maibi.avisos.Sonido
import io.github.ema3901.maibi.contenedor
import io.github.ema3901.maibi.core.recordatorio.OpcionPosponer
import io.github.ema3901.maibi.core.regla.CadaNDias
import io.github.ema3901.maibi.datos.ClaveToma
import io.github.ema3901.maibi.ui.Textos
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/** Abre el selector de tonos del teléfono. Devuelve el Uri elegido, o null si cancela. */
private class ElegirTono : ActivityResultContract<Uri?, Uri?>() {
    override fun createIntent(context: Context, input: Uri?) =
        Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Sonido de los recordatorios")
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, input)

    @Suppress("DEPRECATION")
    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
}

private enum class TipoSonido(val etiqueta: String) {
    SISTEMA("Sonido del teléfono"),
    TONO("Un tono del teléfono"),
    AUDIO("Un audio mío"),
    VIBRAR("Solo vibrar"),
}

@Composable
fun PantallaAjustes() {
    val context = LocalContext.current
    val contenedor = context.contenedor
    val sonidos = contenedor.sonidos
    val repo = contenedor.repositorio
    val scope = rememberCoroutineScope()

    var nombreSonido by remember { mutableStateOf(sonidos.nombre) }
    var tipo by remember { mutableStateOf(tipoDe(sonidos.actual)) }
    var permiso by remember { mutableStateOf(Notificaciones.tienePermiso(context)) }
    var proxima by remember { mutableStateOf(Programador.proxima(context)) }

    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permiso = it }

    fun usar(sonido: Sonido, nombre: String, nuevoTipo: TipoSonido) {
        sonidos.actual = sonido
        sonidos.nombre = nombre
        nombreSonido = nombre
        tipo = nuevoTipo
    }

    val elegirTono = rememberLauncherForActivityResult(ElegirTono()) { uri ->
        if (uri != null) {
            usar(Sonido.Personalizado(uri), RingtoneManager.getRingtone(context, uri)?.getTitle(context) ?: "Tono del teléfono", TipoSonido.TONO)
        }
    }
    val elegirAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { sonidos.importarAudio(it) }?.let { (uriCopia, nombre) -> usar(Sonido.Personalizado(uriCopia), nombre, TipoSonido.AUDIO) }
    }

    LaunchedEffect(Unit) {
        Programador.reprogramar(context)
        proxima = Programador.proxima(context)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Ajustes", style = MaterialTheme.typography.headlineSmall)

        // ───────────── Sonido ─────────────
        Seccion("Sonido de los recordatorios")
        TipoSonido.entries.forEach { opcion ->
            Row(
                Modifier.fillMaxWidth().selectable(selected = tipo == opcion, onClick = {
                    when (opcion) {
                        TipoSonido.SISTEMA -> usar(Sonido.DelSistema, opcion.etiqueta, opcion)
                        TipoSonido.VIBRAR -> usar(Sonido.SoloVibrar, opcion.etiqueta, opcion)
                        TipoSonido.TONO -> elegirTono.launch((sonidos.actual as? Sonido.Personalizado)?.uri)
                        TipoSonido.AUDIO -> elegirAudio.launch(arrayOf("audio/*"))
                    }
                }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = tipo == opcion, onClick = null)
                Text(
                    if (tipo == opcion && (opcion == TipoSonido.TONO || opcion == TipoSonido.AUDIO)) "${opcion.etiqueta}: $nombreSonido"
                    else opcion.etiqueta,
                    modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 12.dp),
                )
            }
        }
        OutlinedButton(onClick = { probar(context, OpcionPosponer.EN_LA_NOCHE) }, Modifier.fillMaxWidth()) {
            Text("Escuchar cómo suena")
        }

        // ───────────── Horarios ─────────────
        Seccion("Horarios")
        val ajustes = repo.ajustes
        Text("Recordar en la noche: ${Textos.hora(ajustes.horaNoche)}")
        Text("Cierre del día: ${Textos.hora(ajustes.horaCierre)}")
        Text("Mi día termina a las: ${Textos.hora(ajustes.finDelDia)}")
        Text(
            "Por ahora fijos; se podrán cambiar en una próxima versión.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // ───────────── Permisos ─────────────
        Seccion("Permisos")
        Text("Notificaciones: " + if (permiso) "permitidas ✓" else "faltan")
        if (!permiso) {
            Button(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    abrirAjustesDeNotificaciones(context)
                }
            }, Modifier.fillMaxWidth()) { Text("Permitir notificaciones") }
        }
        Text("Alarmas exactas: " + if (Programador.puedeExactas(context)) "permitidas ✓" else "faltan (los avisos pueden llegar tarde)")
        Text(
            "Si los avisos no llegan con la pantalla apagada: Ajustes del teléfono > Apps > Maibi > Batería > Sin restricciones.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // ───────────── Pruebas ─────────────
        Seccion("Pruebas")
        Text("Siguiente recordatorio: " + (proxima?.let { "${Textos.relativa(it.toLocalDate(), repo.hoy())} ${Textos.hora(it.toLocalTime())}" } ?: "ninguno"))
        OutlinedButton(onClick = {
            scope.launch {
                val hora = LocalTime.now().plusMinutes(2).withSecond(0).withNano(0)
                repo.crearHabito("Prueba ${Textos.hora(hora)}", CadaNDias.DIARIO, listOf(hora), icono = "✦")
                delay(1500)
                proxima = Programador.proxima(context)
            }
        }, Modifier.fillMaxWidth()) { Text("Crear hábito de prueba en 2 minutos") }
        OutlinedButton(onClick = { probar(context, OpcionPosponer.EN_UNA_HORA) }, Modifier.fillMaxWidth()) {
            Text("Probar recordatorio de noche")
        }
        OutlinedButton(onClick = { Notificaciones.mostrarCierre(context, listOf("Vitaminas", "Crema de noche")) }, Modifier.fillMaxWidth()) {
            Text("Probar cierre del día")
        }
    }
}

@Composable
private fun Seccion(titulo: String) {
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Text(titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}

private fun tipoDe(sonido: Sonido): TipoSonido = when (sonido) {
    Sonido.DelSistema -> TipoSonido.SISTEMA
    Sonido.SoloVibrar -> TipoSonido.VIBRAR
    // Los audios propios se guardan dentro de la app (FileProvider); los tonos del teléfono no.
    is Sonido.Personalizado -> if (sonido.uri.authority?.endsWith(".archivos") == true) TipoSonido.AUDIO else TipoSonido.TONO
}

/** Notificación de muestra. Sus botones no guardan nada (el hábito 0 no existe). */
private fun probar(context: Context, posponer: OpcionPosponer) {
    val hoy = LocalDate.now()
    Notificaciones.mostrarToma(
        context = context,
        sonido = context.contenedor.sonidos.actual,
        clave = ClaveToma(habitoId = 0, horarioId = 0, programada = hoy, efectiva = hoy),
        titulo = "Vitaminas",
        texto = "Así se verán tus recordatorios",
        posponer = posponer,
    )
}

private fun abrirAjustesDeNotificaciones(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
