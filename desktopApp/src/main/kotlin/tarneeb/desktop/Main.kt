package tarneeb.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import tarneeb.presentation.ui.App

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "طرنيب مصري") {
        App()
    }
}
