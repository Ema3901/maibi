package io.github.ema3901.maibi.ui.editar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.ema3901.maibi.core.regla.DiaDeLaSemanaDelMes
import io.github.ema3901.maibi.ui.Textos
import java.time.DayOfWeek
import java.time.Month
import java.time.MonthDay

/** Elige el tipo de repetición y sus datos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectorRegla(formulario: FormularioRegla, alCambiar: (FormularioRegla) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Menu(
            etiqueta = "Se repite",
            opciones = TipoRegla.entries,
            elegida = formulario.tipo,
            texto = { it.etiqueta },
            alElegir = { alCambiar(formulario.copy(tipo = it)) },
        )

        when (formulario.tipo) {
            TipoRegla.CADA_N -> Numero("Cada cuántos días", formulario.cadaN) { alCambiar(formulario.copy(cadaN = it)) }

            TipoRegla.SEMANA -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { dia ->
                    val elegido = dia in formulario.diasSemana
                    FilterChip(
                        selected = elegido,
                        onClick = {
                            alCambiar(formulario.copy(diasSemana = if (elegido) formulario.diasSemana - dia else formulario.diasSemana + dia))
                        },
                        label = { Text(Textos.dia(dia, corto = true).replaceFirstChar(Char::uppercase)) },
                    )
                }
            }

            TipoRegla.MES -> {
                Text(
                    "Si el mes no tiene ese día (por ejemplo, el 31), se usa el último.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..31).forEach { d ->
                        val elegido = d in formulario.diasMes
                        FilterChip(
                            selected = elegido,
                            onClick = { alCambiar(formulario.copy(diasMes = if (elegido) formulario.diasMes - d else formulario.diasMes + d)) },
                            label = { Text("$d") },
                        )
                    }
                }
            }

            TipoRegla.NESIMO -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Menu(
                    etiqueta = "Cuál",
                    opciones = listOf(1, 2, 3, 4, DiaDeLaSemanaDelMes.ULTIMA),
                    elegida = formulario.nesimoSemana,
                    texto = { Textos.ordinal(it).replaceFirstChar(Char::uppercase) },
                    alElegir = { alCambiar(formulario.copy(nesimoSemana = it)) },
                    modifier = Modifier.weight(1f),
                )
                Menu(
                    etiqueta = "Día",
                    opciones = DayOfWeek.entries,
                    elegida = formulario.nesimoDia,
                    texto = { Textos.dia(it).replaceFirstChar(Char::uppercase) },
                    alElegir = { alCambiar(formulario.copy(nesimoDia = it)) },
                    modifier = Modifier.weight(1f),
                )
            }

            TipoRegla.ANIO -> FechasAnio(formulario.fechas) { alCambiar(formulario.copy(fechas = it)) }

            TipoRegla.CICLO -> {
                Numero("Días del ciclo", formulario.ciclo) { alCambiar(formulario.copy(ciclo = it)) }
                Text(
                    "Toca todos los días y la app te dice en qué día del ciclo vas (por ejemplo, el ciclo de cabello). " +
                        "Hoy es el día 1.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            TipoRegla.VECES -> Numero("Veces por semana", formulario.veces) { alCambiar(formulario.copy(veces = it)) }

            TipoRegla.INTERVALO -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Numero("No antes de (días)", formulario.minimo, Modifier.weight(1f)) { alCambiar(formulario.copy(minimo = it)) }
                    Numero("Recordar a los (días)", formulario.maximo, Modifier.weight(1f)) { alCambiar(formulario.copy(maximo = it)) }
                }
                Text(
                    "Se cuenta desde la última vez que lo hiciste.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            TipoRegla.NECESIDAD -> Text(
                "No te recuerda ni tiene racha. Sirve para registrar cuando lo usas.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            TipoRegla.DIARIO, TipoRegla.ULTIMO -> Unit
        }
    }
}

@Composable
private fun Numero(etiqueta: String, valor: String, modifier: Modifier = Modifier, alCambiar: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = { nuevo -> alCambiar(nuevo.filter(Char::isDigit).take(4)) },
        label = { Text(etiqueta) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Lista de fechas (día y mes) con un botón para agregar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FechasAnio(fechas: Set<MonthDay>, alCambiar: (Set<MonthDay>) -> Unit) {
    var mes by remember { mutableStateOf(Month.JANUARY) }
    var dia by remember { mutableStateOf(1) }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        fechas.sorted().forEach { f ->
            InputChip(
                selected = false,
                onClick = { alCambiar(fechas - f) },
                label = { Text("${f.dayOfMonth} ${Textos.mes(f.monthValue)} ✕") },
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Menu("Día", (1..mes.maxLength()).toList(), dia.coerceAtMost(mes.maxLength()), { "$it" }, { dia = it }, Modifier.width(96.dp))
        Menu("Mes", Month.entries, mes, { Textos.mes(it.value, corto = false).replaceFirstChar(Char::uppercase) }, { mes = it }, Modifier.weight(1f))
        OutlinedButton(onClick = { alCambiar(fechas + MonthDay.of(mes, dia.coerceAtMost(mes.maxLength()))) }) { Text("Agregar") }
    }
}

/** Menú desplegable genérico. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> Menu(
    etiqueta: String,
    opciones: List<T>,
    elegida: T,
    texto: (T) -> String,
    alElegir: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var abierto by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = abierto, onExpandedChange = { abierto = it }, modifier = modifier) {
        OutlinedTextField(
            value = texto(elegida),
            onValueChange = {},
            readOnly = true,
            label = { Text(etiqueta) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = abierto) },
            singleLine = true,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEach { opcion ->
                DropdownMenuItem(
                    text = { Text(texto(opcion)) },
                    onClick = {
                        alElegir(opcion)
                        abierto = false
                    },
                )
            }
        }
    }
}
