package presentacio

import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

fun main() = application {
    val ctx = remember { carregarContext() }
    val tecles = remember { mutableSetOf<Int>() }   // codis de les tecles premudes ara mateix

    Window(
        onCloseRequest = ::exitApplication,
        title = "Super Smash DAM",
        state = rememberWindowState(width = 1280.dp, height = 780.dp),
        onPreviewKeyEvent = { ev ->
            val codi = ev.key.nativeKeyCode
            when (ev.type) {
                KeyEventType.KeyDown -> tecles.add(codi)
                KeyEventType.KeyUp -> tecles.remove(codi)
            }
            false // no consumim l'esdeveniment
        }
    ) {
        App(ctx, tecles)
    }
}
