package io.github.ema3901.maibi.ui.habitos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.ema3901.maibi.contenedor
import io.github.ema3901.maibi.datos.DetalleHabito
import io.github.ema3901.maibi.ui.Textos
import io.github.ema3901.maibi.ui.rememberDatos

/** Lista de hábitos: activos, pausados y archivados. */
@Composable
fun PantallaHabitos(abrirHabito: (Long) -> Unit, nuevoHabito: () -> Unit) {
    val repo = LocalContext.current.contenedor.repositorio
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    val activos by rememberDatos { repo.lista(archivados = false) }
    val archivados by rememberDatos { repo.lista(archivados = true) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Text("Hábitos", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(16.dp))
            TabRow(selectedTabIndex = pestana) {
                listOf("Activos", "Pausados", "Archivados").forEachIndexed { i, titulo ->
                    Tab(selected = pestana == i, onClick = { pestana = i }, text = { Text(titulo) })
                }
            }

            val lista = when (pestana) {
                0 -> activos?.filter { !it.pausado }
                1 -> activos?.filter { it.pausado }
                else -> archivados
            }

            when {
                lista == null -> Box(Modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
                lista.isEmpty() -> Text(
                    when (pestana) {
                        0 -> "Todavía no tienes hábitos. Toca \"Nuevo hábito\"."
                        1 -> "No hay hábitos pausados."
                        else -> "No hay hábitos archivados."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(lista, key = { it.habito.id }) { detalle ->
                        FilaHabito(detalle, alAbrir = { abrirHabito(detalle.habito.id) })
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = nuevoHabito,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Text("+ Nuevo hábito") }
    }
}

@Composable
private fun FilaHabito(detalle: DetalleHabito, alAbrir: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = alAbrir)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    listOfNotNull(detalle.habito.icono, detalle.habito.nombre).joinToString(" "),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    resumen(detalle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (detalle.racha.actual > 0) {
                Text("🔥 ${detalle.racha.actual}", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** "Cada 2 días · 9:00 y 21:00". */
fun resumen(detalle: DetalleHabito): String =
    (listOf(Textos.regla(detalle.regla)) + listOfNotNull(
        detalle.horas.takeIf { it.isNotEmpty() }?.let { horas -> Textos.lista(horas.map(Textos::hora)) },
    )).joinToString(" · ")
