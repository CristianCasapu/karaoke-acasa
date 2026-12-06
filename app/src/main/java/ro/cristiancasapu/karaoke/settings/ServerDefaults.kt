package ro.cristiancasapu.karaoke.settings

/** The server and key built into release APKs (owner's decision, 2026-12-06); saved settings override them. */
class ServerDefaults(private val defaultUrl: String, private val defaultToken: String) {
    fun url(saved: String): String = saved.ifBlank { defaultUrl.trim().trimEnd('/') }
    fun token(saved: String?): String? = saved?.takeIf { it.isNotBlank() } ?: defaultToken.takeIf { it.isNotBlank() }
}
