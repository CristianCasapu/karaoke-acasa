package ro.cristiancasapu.karaoke

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import ro.cristiancasapu.karaoke.negative.Links
import ro.cristiancasapu.karaoke.ui.App
import ro.cristiancasapu.karaoke.ui.Screen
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
        handleShare(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /** "Distribuie" from YouTube / YouTube Music lands on "Creează negativ" with the link filled in. */
    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        vm.sharedLink.value = Links.youtube(text) ?: text
        vm.screen.value = Screen.Negative
    }
}
