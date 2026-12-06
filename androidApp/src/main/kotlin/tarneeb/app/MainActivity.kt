package tarneeb.app

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import tarneeb.presentation.GameViewModel
import tarneeb.presentation.SaveStore
import tarneeb.presentation.ui.App
import java.io.File

/** Saves to a small text file in the app's private storage. Writes to a temp file first so a power cut never leaves half a save. */
class FileSaveStore(private val file: File) : SaveStore {
    override fun load(): String? = try { if (file.exists()) file.readText() else null } catch (e: Exception) { null }
    override fun save(text: String) {
        val tmp = File(file.path + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) { file.writeText(text); tmp.delete() }
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var vm: GameViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vm = GameViewModel(store = FileSaveStore(File(filesDir, "tarneeb_save.txt")))
        // Edge to edge, drawing under the display cutout, with the status and navigation bars hidden.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT >= 29) window.decorView.isForceDarkAllowed = false
        hideSystemBars()
        setContent { App(viewModel = vm) }
    }

    private fun hideSystemBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onPause() { vm.pause(); super.onPause() }
    override fun onResume() { super.onResume(); vm.unpause() }
}
