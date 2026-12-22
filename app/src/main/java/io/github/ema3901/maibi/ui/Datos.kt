package io.github.ema3901.maibi.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import io.github.ema3901.maibi.contenedor

/**
 * Carga datos del repositorio y los vuelve a cargar cada vez que algo cambia (marcar, crear, editar...).
 * Mientras carga la primera vez es null; después conserva el último valor para que la pantalla no parpadee.
 *
 * [claves]: si cambian, también se recarga (por ejemplo, el id del hábito en su detalle).
 */
@Composable
fun <T> rememberDatos(vararg claves: Any?, cargar: suspend () -> T): State<T?> {
    val repo = LocalContext.current.contenedor.repositorio
    val cambios by repo.cambios.collectAsState()
    val cargarActual by rememberUpdatedState(cargar)
    val estado = remember { mutableStateOf<T?>(null) }
    LaunchedEffect(cambios, *claves) {
        estado.value = cargarActual()
    }
    return estado
}
