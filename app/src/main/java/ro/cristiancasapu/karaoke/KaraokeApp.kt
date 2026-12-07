package ro.cristiancasapu.karaoke

import android.app.Application
import android.content.Context
import ro.cristiancasapu.karaoke.ui.RoLocale

/** The application context (view model, background work) speaks Romanian too, whatever the tablet's language. */
class KaraokeApp : Application() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(RoLocale.wrap(base))
}
