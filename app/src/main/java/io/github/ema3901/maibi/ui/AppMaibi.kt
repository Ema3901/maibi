package io.github.ema3901.maibi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.github.ema3901.maibi.ui.ajustes.PantallaAjustes
import io.github.ema3901.maibi.ui.cierre.PantallaCierre
import io.github.ema3901.maibi.ui.editar.PantallaEditar
import io.github.ema3901.maibi.ui.habitos.PantallaDetalle
import io.github.ema3901.maibi.ui.habitos.PantallaHabitos
import io.github.ema3901.maibi.ui.hoy.PantallaHoy

/** Las pantallas de la app. */
sealed interface Destino {
    data object Hoy : Destino
    data object Habitos : Destino
    data object Ajustes : Destino
    data class Detalle(val id: Long) : Destino

    /** id null = hábito nuevo. */
    data class Editar(val id: Long?) : Destino
    data object Cierre : Destino
}

private data class Pestana(val destino: Destino, val etiqueta: String, val icono: String)

private val PESTANAS = listOf(
    Pestana(Destino.Hoy, "Hoy", "☀"),
    Pestana(Destino.Habitos, "Hábitos", "✦"),
    Pestana(Destino.Ajustes, "Ajustes", "⚙"),
)

/**
 * La app completa: barra inferior y navegación simple con una pila de pantallas
 * (sin librería de navegación, para tener menos dependencias).
 *
 * [pedido]: una pantalla que se debe abrir (por ejemplo, desde la notificación de cierre del día).
 */
@Composable
fun AppMaibi(pedido: Destino?, alAtender: () -> Unit) {
    val pila = remember { mutableStateListOf<Destino>(Destino.Hoy) }

    LaunchedEffect(pedido) {
        if (pedido != null) {
            if (pila.last() != pedido) pila.add(pedido)
            alAtender()
        }
    }

    fun ir(destino: Destino) = pila.add(destino)
    fun atras() {
        if (pila.size > 1) pila.removeAt(pila.lastIndex)
    }
    fun pestana(destino: Destino) {
        pila.clear()
        pila.add(Destino.Hoy)
        if (destino != Destino.Hoy) pila.add(destino)
    }

    BackHandler(enabled = pila.size > 1) { atras() }

    val actual = pila.last()
    val esPestana = PESTANAS.any { it.destino == actual }

    Scaffold(
        bottomBar = {
            if (esPestana) {
                NavigationBar {
                    PESTANAS.forEach { p ->
                        NavigationBarItem(
                            selected = actual == p.destino,
                            onClick = { pestana(p.destino) },
                            icon = { Text(p.icono) },
                            label = { Text(p.etiqueta) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (actual) {
                Destino.Hoy -> PantallaHoy(
                    abrirHabito = { ir(Destino.Detalle(it)) },
                    nuevoHabito = { ir(Destino.Editar(null)) },
                )
                Destino.Habitos -> PantallaHabitos(
                    abrirHabito = { ir(Destino.Detalle(it)) },
                    nuevoHabito = { ir(Destino.Editar(null)) },
                )
                Destino.Ajustes -> PantallaAjustes()
                is Destino.Detalle -> PantallaDetalle(
                    id = actual.id,
                    alAtras = ::atras,
                    alEditar = { ir(Destino.Editar(actual.id)) },
                )
                is Destino.Editar -> PantallaEditar(
                    id = actual.id,
                    alTerminar = { guardado ->
                        atras()
                        // Al crear uno nuevo, abrir su detalle.
                        if (actual.id == null && guardado != null) ir(Destino.Detalle(guardado))
                    },
                )
                Destino.Cierre -> PantallaCierre(alTerminar = ::atras)
            }
        }
    }
}
