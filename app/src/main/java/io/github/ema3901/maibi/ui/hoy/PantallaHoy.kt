package io.github.ema3901.maibi.ui.hoy

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.ema3901.maibi.contenedor
import io.github.ema3901.maibi.core.regla.EstadoIntervalo
import io.github.ema3901.maibi.datos.EstadoToma
import io.github.ema3901.maibi.datos.ItemHoy
import io.github.ema3901.maibi.datos.Toma
import io.github.ema3901.maibi.datos.bd.EstadoRegistro
import io.github.ema3901.maibi.ui.Textos
import io.github.ema3901.maibi.ui.rememberDatos
import kotlinx.coroutines.launch
import java.time.LocalTime

/** La pantalla principal: lo que toca hoy, para ir tachando. */
@Composable
fun PantallaHoy(abrirHabito: (Long) -> Unit, nuevoHabito: () -> Unit) {
    val repo = LocalContext.current.contenedor.repositorio
    val scope = rememberCoroutineScope()
    val hoy = remember { repo.hoy() }
    val items by rememberDatos { repo.itemsDe(repo.hoy()) }
    var omitiendo by remember { mutableStateOf<Toma?>(null) }

    Box(Modifier.fillMaxSize()) {
        val lista = items
        if (lista == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        } else {
            val calendario = lista.filterIsInstance<ItemHoy.DeCalendario>()
            val tomas = calendario.flatMap { it.tomas }
            val pendientes = tomas.count { it.estado == EstadoToma.PENDIENTE }
            val ciclos = calendario.filter { it.diaDelCiclo != null }
            val semana = lista.filterIsInstance<ItemHoy.DeSemana>()
            val intervalos = lista.filterIsInstance<ItemHoy.DeIntervalo>()

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Encabezado(
                        fecha = Textos.fechaLarga(hoy),
                        resumen = when {
                            lista.isEmpty() -> "Hoy no te toca nada."
                            pendientes == 0 && tomas.isNotEmpty() -> "¡Ya hiciste todo lo de hoy!"
                            pendientes == 1 -> "Te falta 1."
                            else -> "Te faltan $pendientes."
                        },
                    )
                }

                if (tomas.isNotEmpty()) {
                    item { Seccion("Tomas de hoy") }
                    items(tomas.sortedWith(compareBy<Toma> { it.hora ?: LocalTime.MAX }.thenBy { it.nombre }),
                        key = { "${it.habitoId}-${it.horarioId}-${it.programada}" }) { toma ->
                        FilaToma(
                            toma = toma,
                            alMarcar = { scope.launch { repo.marcar(toma, EstadoRegistro.HECHO) } },
                            alDeshacer = { scope.launch { repo.deshacer(toma) } },
                            alOmitir = { omitiendo = toma },
                            alAbrir = { abrirHabito(toma.habitoId) },
                        )
                    }
                }

                if (ciclos.isNotEmpty()) {
                    item { Seccion("Ciclos") }
                    items(ciclos, key = { "ciclo-${it.habito.id}" }) { item ->
                        TarjetaSimple(
                            titulo = listOfNotNull(item.habito.icono, item.habito.nombre).joinToString(" "),
                            detalle = "Día ${item.diaDelCiclo} de ${item.longitudCiclo}",
                            alAbrir = { abrirHabito(item.habito.id) },
                        )
                    }
                }

                if (semana.isNotEmpty()) {
                    item { Seccion("Esta semana") }
                    items(semana, key = { "semana-${it.habito.id}" }) { item ->
                        FilaFlexible(
                            titulo = listOfNotNull(item.habito.icono, item.habito.nombre).joinToString(" "),
                            detalle = "${item.estado.hechas} de ${item.estado.meta}" +
                                when {
                                    item.estado.cumplida -> " · ¡cumplida!"
                                    item.estado.urgente -> " · quedan ${item.estado.diasRestantes} días"
                                    else -> ""
                                },
                            hecha = item.hechaHoy,
                            alCambiar = { marcar ->
                                scope.launch {
                                    if (marcar) repo.marcarFlexible(item.habito.id) else repo.deshacerFlexible(item.habito.id)
                                }
                            },
                            alAbrir = { abrirHabito(item.habito.id) },
                        )
                    }
                }

                if (intervalos.isNotEmpty()) {
                    item { Seccion("De vez en cuando") }
                    items(intervalos, key = { "intervalo-${it.habito.id}" }) { item ->
                        val info = item.info
                        val detalle = when {
                            item.hechaHoy -> "Hecho hoy"
                            info.estado == EstadoIntervalo.AUN_NO -> "Aún no · desde ${Textos.relativa(info.disponibleDesde!!, hoy)}"
                            info.estado == EstadoIntervalo.DISPONIBLE -> "Disponible · ya toca el ${Textos.fechaCorta(info.tocaEl!!)}"
                            else -> "Ya toca"
                        }
                        FilaFlexible(
                            titulo = listOfNotNull(item.habito.icono, item.habito.nombre).joinToString(" "),
                            detalle = detalle,
                            hecha = item.hechaHoy,
                            habilitada = item.hechaHoy || info.estado != EstadoIntervalo.AUN_NO,
                            alCambiar = { marcar ->
                                scope.launch {
                                    if (marcar) repo.marcarFlexible(item.habito.id) else repo.deshacerFlexible(item.habito.id)
                                }
                            },
                            alAbrir = { abrirHabito(item.habito.id) },
                        )
                    }
                }

                if (lista.isEmpty()) {
                    item {
                        Text(
                            "Toca \"Nuevo hábito\" para empezar.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = nuevoHabito,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Text("+ Nuevo hábito") }
    }

    omitiendo?.let { toma ->
        DialogoOmitir(
            toma = toma,
            alCerrar = { omitiendo = null },
            alOmitir = { mover ->
                omitiendo = null
                scope.launch {
                    if (mover) repo.moverParaManana(toma) else repo.marcar(toma, EstadoRegistro.OMITIDO)
                }
            },
        )
    }
}

@Composable
private fun Encabezado(fecha: String, resumen: String) {
    Column(Modifier.padding(bottom = 8.dp)) {
        Text(fecha, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "${Textos.saludo(LocalTime.now())}. $resumen",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Seccion(titulo: String) {
    Text(
        titulo.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
    )
}

@Composable
private fun FilaToma(
    toma: Toma,
    alMarcar: () -> Unit,
    alDeshacer: () -> Unit,
    alOmitir: () -> Unit,
    alAbrir: () -> Unit,
) {
    val hecha = toma.estado == EstadoToma.HECHA
    val pendiente = toma.estado == EstadoToma.PENDIENTE
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = alAbrir),
        colors = CardDefaults.cardColors(
            containerColor = if (hecha) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = hecha,
                onCheckedChange = { if (it) alMarcar() else alDeshacer() },
            )
            Column(Modifier.weight(1f)) {
                Text(
                    listOfNotNull(toma.icono, toma.nombre).joinToString(" "),
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (hecha) TextDecoration.LineThrough else null,
                )
                val detalle = listOfNotNull(
                    toma.hora?.let(Textos::hora),
                    "movida de ayer".takeIf { toma.movida },
                    when (toma.estado) {
                        EstadoToma.OMITIDA -> "omitida"
                        EstadoToma.NO_HECHA -> "no hecha"
                        else -> null
                    },
                ).joinToString(" · ")
                if (detalle.isNotEmpty()) {
                    Text(detalle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            when {
                pendiente -> TextButton(onClick = alOmitir) { Text("Omitir") }
                !hecha -> TextButton(onClick = alDeshacer) { Text("Deshacer") }
            }
        }
    }
}

@Composable
private fun FilaFlexible(
    titulo: String,
    detalle: String,
    hecha: Boolean,
    alCambiar: (Boolean) -> Unit,
    alAbrir: () -> Unit,
    habilitada: Boolean = true,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = alAbrir),
        colors = CardDefaults.cardColors(
            containerColor = if (hecha) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = hecha, onCheckedChange = alCambiar, enabled = habilitada)
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                Text(detalle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TarjetaSimple(titulo: String, detalle: String, alAbrir: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = alAbrir),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                Text(detalle, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.width(8.dp))
            Text("›", style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** Omitir desde la app: pregunta si se mueve para mañana (solo si tiene sentido). */
@Composable
private fun DialogoOmitir(toma: Toma, alCerrar: () -> Unit, alOmitir: (mover: Boolean) -> Unit) {
    val repo = LocalContext.current.contenedor.repositorio
    val puedeMover by rememberDatos(toma) { repo.puedeMover(toma) }

    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Omitir ${toma.nombre}") },
        text = {
            Text(
                if (puedeMover == true) "¿Lo mueves para mañana? Solo esta vez; lo demás sigue igual."
                else "Quedará como omitido hoy.",
            )
        },
        confirmButton = {
            if (puedeMover == true) {
                TextButton(onClick = { alOmitir(true) }) { Text("Mover a mañana") }
            } else {
                TextButton(onClick = { alOmitir(false) }) { Text("Omitir") }
            }
        },
        dismissButton = {
            Row {
                if (puedeMover == true) TextButton(onClick = { alOmitir(false) }) { Text("Solo omitir") }
                TextButton(onClick = alCerrar) { Text("Cancelar") }
            }
        },
    )
}
