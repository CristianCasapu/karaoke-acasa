package ro.cristiancasapu.karaoke

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import ro.cristiancasapu.karaoke.ui.App
import ro.cristiancasapu.karaoke.ui.ShareButton
import ro.cristiancasapu.karaoke.ui.UpdateSection
import ro.cristiancasapu.karaoke.ui.AppViewModel
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KaraokeTheme {
                val prefs = vm.prefs.collectAsState().value
                App(
                    vm,
                    extraSettings = { UpdateSection(vm, prefs?.autoUpdate ?: true) },
                    extraAbout = { ShareButton(vm) },
                )
            }
        }
        vm.checkUpdates(manual = false)
    }
}
