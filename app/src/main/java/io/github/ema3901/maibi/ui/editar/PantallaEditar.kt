package io.github.ema3901.maibi.ui.editar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.ema3901.maibi.contenedor
import io.github.ema3901.maibi.core.regla.Calendario
import io.github.ema3901.maibi.core.regla.ReglaCalendario
import io.github.ema3901.maibi.ui.Textos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime

/** Íconos rápidos (temporales, hasta que estén los de pixel art). */
private val ICONOS = listOf("💊", "🧴", "🧼", "💇", "🧖", "💋", "🌸", "🏋", "🚶", "💧", "🦷", "🪒", "💅", "☀", "🌙", "✦")

/** Crear (id null) o editar un hábito. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaEditar(id: Long?, alTerminar: (idGuardado: Long?) -> Unit) {
    val contenedor = LocalContext.current.contenedor
    val repo = contenedor.repositorio
    val hoy = remember { repo.hoy() }

    var cargando by remember { mutableStateOf(id != null) }
    var nombre by remember { mutableStateOf("") }
    var nota by remember { mutableStateOf("") }
    var icono by remember { mutableStateOf<String?>(null) }
    var formulario by remember { mutableStateOf(FormularioRegla()) }
    var horas by remember { mutableStateOf(listOf(LocalTime.of(9, 0))) }
    var reglaOriginal by remember { mutableStateOf<String?>(null) }
    var eligiendoHora by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var guardando by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id == null) return@LaunchedEffect
        val detalle = repo.detalle(id)
        if (detalle == null) {
            alTerminar(null)
            return@LaunchedEffect
        }
        nombre = detalle.habito.nombre
        nota = detalle.habito.nota.orEmpty()
        icono = detalle.habito.icono
        formulario = FormularioRegla.de(detalle.regla)
        horas = detalle.horas
        reglaOriginal = Textos.regla(detalle.regla)
        cargando = false
    }

    if (cargando) {
        Box(Modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
        return
    }

    val regla = formulario.construir()
    val usaHoras = formulario.tipo.usaHoras

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { alTerminar(null) }) { Text("← Cancelar") }
        }
        Text(if (id == null) "Nuevo hábito" else "Editar hábito", style = MaterialTheme.typography.headlineSmall)

        // Nombre e ícono
        OutlinedTextField(
            value = nombre,
            onValueChange = { nombre = it.take(60); error = null },
            label = { Text("Nombre (por ejemplo, Vitaminas)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Ícono", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ICONOS.forEach { i ->
                InputChip(selected = icono == i, onClick = { icono = if (icono == i) null else i }, label = { Text(i) })
            }
        }
        OutlinedTextField(
            value = nota,
            onValueChange = { nota = it.take(200) },
            label = { Text("Nota (opcional)") },
            modifier = Modifier.fillMaxWidth(),
        )

        // Repetición
        HorizontalDivider()
        SelectorRegla(formulario) { formulario = it; error = null }
        regla.getOrNull()?.let { r ->
            (r as? ReglaCalendario)?.let { cal ->
                val proximas = runCatching { Calendario.ocurrencias(cal, hoy, hoy.plusDays(60), hoy).take(4) }.getOrDefault(emptyList())
                if (proximas.isNotEmpty()) {
                    Text(
                        "Próximas: " + proximas.joinToString(" · ") { Textos.relativa(it, hoy) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (id != null && reglaOriginal != null && regla.getOrNull()?.let(Textos::regla) != reglaOriginal) {
            Text(
                "El cambio aplica desde hoy; tu historial y tu racha se conservan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }

        // Horas
        if (usaHoras) {
            HorizontalDivider()
            Text("Horas del recordatorio", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                horas.sorted().forEach { h ->
                    InputChip(selected = false, onClick = { horas = horas - h }, label = { Text("${Textos.hora(h)}  ✕") })
                }
            }
            OutlinedButton(onClick = { eligiendoHora = true }) {
                Text(if (horas.isEmpty()) "+ Agregar hora" else "+ Agregar otra hora")
            }
            if (horas.isEmpty()) {
                Text(
                    "Sin hora: aparece en Hoy pero no suena.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Button(
            enabled = !guardando,
            onClick = {
                val r = regla.getOrElse { e ->
                    error = e.message
                    return@Button
                }
                if (nombre.isBlank()) {
                    error = "Escribe un nombre"
                    return@Button
                }
                guardando = true
                val horasFinales = if (usaHoras) horas.distinct().sorted() else emptyList()
                // Se guarda en el alcance de la app para que termine aunque se cierre la pantalla.
                contenedor.alcance.launch {
                    val guardado = if (id == null) {
                        repo.crearHabito(nombre, r, horasFinales, nota = nota, icono = icono)
                    } else {
                        repo.editarHabito(id, nombre, r, horasFinales, nota = nota, icono = icono)
                        id
                    }
                    withContext(Dispatchers.Main) { alTerminar(guardado) }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Guardar") }
    }

    if (eligiendoHora) {
        DialogoHora(
            alCerrar = { eligiendoHora = false },
            alElegir = { h ->
                eligiendoHora = false
                if (h !in horas) horas = (horas + h).sorted()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogoHora(alCerrar: () -> Unit, alElegir: (LocalTime) -> Unit) {
    val estado = rememberTimePickerState(initialHour = 9, initialMinute = 0, is24Hour = true)
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Hora") },
        text = { TimePicker(state = estado) },
        confirmButton = { TextButton(onClick = { alElegir(LocalTime.of(estado.hour, estado.minute)) }) { Text("Agregar") } },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } },
        modifier = Modifier.width(360.dp),
    )
}
