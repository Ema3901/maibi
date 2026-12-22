package io.github.ema3901.maibi

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.ema3901.maibi.ui.AppMaibi
import io.github.ema3901.maibi.ui.Destino
import io.github.ema3901.maibi.ui.theme.MaibiTheme

class MainActivity : ComponentActivity() {

    /** Pantalla que pidió una notificación (por ejemplo, el cierre del día). */
    private var pedido by mutableStateOf<Destino?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        leer(intent)
        setContent {
            MaibiTheme {
                AppMaibi(pedido = pedido, alAtender = { pedido = null })
            }
        }
    }

    /** Si la app ya estaba abierta y se toca una notificación. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        leer(intent)
    }

    private fun leer(intent: Intent?) {
        if (intent?.getStringExtra(EXTRA_DESTINO) == DESTINO_CIERRE) pedido = Destino.Cierre
    }

    companion object {
        const val EXTRA_DESTINO = "destino"
        const val DESTINO_CIERRE = "cierre"
    }
}
