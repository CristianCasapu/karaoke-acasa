package ro.cristiancasapu.karaoke.settings

/**
 * The server and key built into the APK (owner's decision, 2026-12-06). The address is the only one used: it is not
 * shown and an address saved by an older version is ignored (owner, 2026-12-09). The key can be replaced from
 * Settings (a premium key, owner 2026-12-09); without one, the built-in key.
 */
class ServerDefaults(defaultUrl: String, private val defaultToken: String) {
    val url: String = defaultUrl.trim().trimEnd('/')
    fun token(saved: String?): String? = saved?.takeIf { it.isNotBlank() } ?: defaultToken.takeIf { it.isNotBlank() }
}
