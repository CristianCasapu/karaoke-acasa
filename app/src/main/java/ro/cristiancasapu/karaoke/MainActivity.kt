package ro.cristiancasapu.karaoke

import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import android.view.WindowManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import ro.cristiancasapu.karaoke.library.cleanup.Cleanup
import ro.cristiancasapu.karaoke.negative.Links
import ro.cristiancasapu.karaoke.player.NotificationTap
import ro.cristiancasapu.karaoke.ui.App
import ro.cristiancasapu.karaoke.ui.Screen
import ro.cristiancasapu.karaoke.ui.ShareButton
import ro.cristiancasapu.karaoke.ui.UpdateSection
import ro.cristiancasapu.karaoke.ui.AppViewModel
import ro.cristiancasapu.karaoke.ui.theme.KaraokeTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase)
        applyOverrideConfiguration(ro.cristiancasapu.karaoke.ui.RoLocale.override())
    }

    /** Android's own question for its trash (#45, D-0005); the answer reaches the view model. */
    private val trashLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()) { r ->
        vm.trashAnswered(r.resultCode == RESULT_OK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                vm.trashRequest.collect { sender ->
                    if (sender != null) {
                        vm.trashShown()
                        trashLauncher.launch(androidx.activity.result.IntentSenderRequest.Builder(sender).build())
                    }
                }
            }
        }
        enableEdgeToEdge()
        // While the app is on screen the screen stays lit (the owner: reading lyrics must not be cut by the screen
        // going dark); it goes back to the phone's own timeout as soon as the app leaves the screen.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
        // After the system recreates the activity the intent is the same one: do not play or share it again.
        if (savedInstanceState == null) {
            handleShare(intent)
            handleOpen(intent)
        }
        if (NotificationTap.opensPlayer(intent)) vm.screen.value = Screen.Player
        fullScreen()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) fullScreen()
    }

    /** Full screen: system bars hidden; a swipe from the edge shows them for a moment. */
    private fun fullScreen() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShare(intent)
        handleOpen(intent)
        if (NotificationTap.opensPlayer(intent)) vm.screen.value = Screen.Player
        fullScreen()
    }

    override fun onStart() {
        super.onStart()
        Cleanup.visible = true
    }

    override fun onStop() {
        Cleanup.visible = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        // Coming back to the app counts as opening it: look for a new version (at most every 10 minutes).
        vm.checkUpdates(manual = false)
        fullScreen()
    }

    /** "Distribuie" from YouTube / YouTube Music lands on "Creează negativ" with the link filled in. */
    private fun handleOpen(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        intent.data?.let { vm.openExternal(it) }
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        vm.sharedLink.value = Links.youtube(text) ?: text
        vm.screen.value = Screen.Negative
    }
}
