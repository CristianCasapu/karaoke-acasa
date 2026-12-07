package ro.cristiancasapu.karaoke.ui

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * The app is only in Romanian, so its texts count with the Romanian rules (o piesă, 3 piese, 20 de piese)
 * even on a tablet set to another language: Android picks the plural form by the configuration's locale.
 */
object RoLocale {
    val RO: Locale = Locale.forLanguageTag("ro")

    fun wrap(base: Context): Context {
        if (base.resources.configuration.locales[0]?.language == RO.language) return base
        return base.createConfigurationContext(config(base.resources.configuration))
    }

    /** The tablet's configuration with Romanian as the only language; everything else (size, dark mode, font scale) is kept. */
    fun config(of: Configuration): Configuration = Configuration(of).apply { setLocales(LocaleList(RO)) }
}
