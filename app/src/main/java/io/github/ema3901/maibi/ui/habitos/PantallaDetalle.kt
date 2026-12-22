package io.github.ema3901.maibi.ui.habitos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ema3901.maibi.contenedor
import io.github.ema3901.maibi.datos.bd.EstadoRegistro
import io.github.ema3901.maibi.datos.bd.RegistroEntidad
import io.github.ema3901.maibi.ui.Textos
import io.github.ema3901.maibi.ui.rememberDatos
import kotlinx.coroutines.launch
import java.time.ZoneId

/** Detalle de un hábito: racha, próxima vez, historial y acciones (editar, pausar, archivar, borrar). */
@Composable
fun PantallaDetalle(id: Long, alAtras: () -> Unit, alEditar: () -> Unit) {
    val contenedor = LocalContext.current.contenedor
    val repo = contenedor.repositorio
    val alcanceApp = contenedor.alcance
    val scope = rememberCoroutineScope()
    val hoy = remember { repo.hoy() }
    val cargado by rememberDatos(id) { repo.detalle(id) to true }
    var confirmarBorrar by remember { mutableStateOf(false) }

    val (detalle, listo) = cargado ?: (null to false)
    if (!listo) {
        Box(Modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
        return
    }
    if (detalle == null) {
        // Se borró: regresar (fuera de la composición).
        LaunchedEffect(Unit) { alAtras() }
        return
    }
    val habito = detalle.habito

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = alAtras) { Text("← Atrás") }
            Box(Modifier.weight(1f))
            TextButton(onClick = alEditar) { Text("Editar") }
        }
        Text(
            listOfNotNull(habito.icono, habito.nombre).joinToString(" "),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(resumen(detalle), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        habito.nota?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }

        when {
            habito.archivado -> Aviso("Archivado: no aparece en Hoy ni suena.")
            detalle.pausado -> Aviso("En pausa: no aparece en Hoy ni suena. La racha no se rompe.")
        }

        // Racha
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Cifra("🔥 ${detalle.racha.actual}", "Racha", Modifier.weight(1f))
            Cifra("🏆 ${detalle.racha.mejor}", "Mejor", Modifier.weight(1f))
            Cifra(detalle.proxima?.let { Textos.relativa(it, hoy) } ?: "—", "Próxima", Modifier.weight(1f))
        }

        // Historial
        HorizontalDivider()
        Text("Historial (90 días)", style = MaterialTheme.typography.titleMedium)
        if (detalle.historial.isEmpty()) {
            Text("Todavía no hay nada registrado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            detalle.historial.take(60).forEach { FilaHistorial(it, hoy) }
        }

        // Acciones
        HorizontalDivider()
        if (!habito.archivado) {
            OutlinedButton(
                onClick = { scope.launch { if (detalle.pausado) repo.reanudar(id) else repo.pausar(id) } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (detalle.pausado) "Reanudar" else "Pausar (por ejemplo, de vacaciones)") }
        }
        OutlinedButton(
            onClick = { scope.launch { repo.archivar(id, !habito.archivado) } },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (habito.archivado) "Desarchivar" else "Archivar (conserva la racha)") }
        TextButton(onClick = { confirmarBorrar = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Borrar hábito", color = MaterialTheme.colorScheme.error)
        }
    }

    if (confirmarBorrar) {
        AlertDialog(
            onDismissRequest = { confirmarBorrar = false },
            title = { Text("¿Borrar ${habito.nombre}?") },
            text = { Text("Se borra también todo su historial y su racha. Si solo quieres dejar de verlo, mejor archívalo.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarBorrar = false
                    // Se usa el alcance de la app: el de la pantalla se cancela al regresar.
                    alcanceApp.launch { repo.borrar(id) }
                    alAtras()
                }) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmarBorrar = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Cifra(valor: String, etiqueta: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(valor, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(etiqueta, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun Aviso(texto: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Text(texto, modifier = Modifier.padding(12.dp))
    }
}

@Composable
private fun FilaHistorial(registro: RegistroEntidad, hoy: java.time.LocalDate) {
    val estado = when (registro.estado) {
        EstadoRegistro.HECHO -> "✓ Hecho"
        EstadoRegistro.OMITIDO -> "✕ Omitido"
        EstadoRegistro.NO_HECHO -> "○ No hecho"
    }
    val hora = if (registro.estado == EstadoRegistro.HECHO) {
        " a las " + Textos.hora(registro.marcadoEn.atZone(ZoneId.systemDefault()).toLocalTime())
    } else ""
    val movida = if (registro.programada != registro.efectiva) " (movida del ${Textos.fechaCorta(registro.programada)})" else ""
    Row(Modifier.fillMaxWidth()) {
        Text(Textos.relativa(registro.efectiva, hoy), modifier = Modifier.weight(0.35f), style = MaterialTheme.typography.bodyMedium)
        Text("$estado$hora$movida", modifier = Modifier.weight(0.65f), style = MaterialTheme.typography.bodyMedium)
    }
}
