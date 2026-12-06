package tarneeb.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import tarneeb.presentation.SaveStore
import tarneeb.presentation.ui.App
import java.io.File

class FileSaveStore(private val file: File) : SaveStore {
    override fun load(): String? = try { if (file.exists()) file.readText() else null } catch (e: Exception) { null }
    override fun save(text: String) {
        val tmp = File(file.path + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) { file.writeText(text); tmp.delete() }
    }
}

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "طرنيب مصري") {
        App(store = FileSaveStore(File(System.getProperty("user.home"), ".tarneeb_save.txt")))
    }
}
