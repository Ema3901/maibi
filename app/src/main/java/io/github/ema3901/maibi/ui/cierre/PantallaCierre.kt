package io.github.ema3901.maibi.ui.cierre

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ema3901.maibi.contenedor
import io.github.ema3901.maibi.datos.Toma
import io.github.ema3901.maibi.datos.bd.EstadoRegistro
import io.github.ema3901.maibi.ui.Textos
import io.github.ema3901.maibi.ui.rememberDatos
import kotlinx.coroutines.launch

/** Cierre del día: cada pendiente con Hecho, Omitir o Mañana (si tiene sentido moverlo). */
@Composable
fun PantallaCierre(alTerminar: () -> Unit) {
    val repo = LocalContext.current.contenedor.repositorio
    val scope = rememberCoroutineScope()
    // Para cada pendiente, si se puede mover para mañana.
    val pendientes by rememberDatos { repo.pendientesDe(repo.hoy()).map { it to repo.puedeMover(it) } }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = alTerminar) { Text("← Atrás") }
        Text("Cerremos el día", style = MaterialTheme.typography.headlineSmall)

        val lista = pendientes
        when {
            lista == null -> Box(Modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }

            lista.isEmpty() -> {
                Text(
                    "¡No quedó nada pendiente! ✦",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                )
                Button(onClick = alTerminar, modifier = Modifier.fillMaxWidth()) { Text("Listo") }
            }

            else -> {
                Text(
                    "Te quedaron ${lista.size}. ¿Los hiciste?",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(lista, key = { (t, _) -> "${t.habitoId}-${t.horarioId}-${t.programada}" }) { (toma, puedeMover) ->
                        TarjetaPendiente(
                            toma = toma,
                            puedeMover = puedeMover,
                            alHecho = { scope.launch { repo.marcar(toma, EstadoRegistro.HECHO) } },
                            alOmitir = { scope.launch { repo.marcar(toma, EstadoRegistro.OMITIDO) } },
                            alMover = { scope.launch { repo.moverParaManana(toma) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaPendiente(
    toma: Toma,
    puedeMover: Boolean,
    alHecho: () -> Unit,
    alOmitir: () -> Unit,
    alMover: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(listOfNotNull(toma.icono, toma.nombre).joinToString(" "), style = MaterialTheme.typography.titleMedium)
            toma.hora?.let { Text(Textos.hora(it), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = alHecho) { Text("Hecho") }
                OutlinedButton(onClick = alOmitir) { Text("Omitir") }
                if (puedeMover) FilledTonalButton(onClick = alMover) { Text("→ Mañana") }
            }
        }
    }
}
