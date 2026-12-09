package ro.cristiancasapu.karaoke.settings

import ro.cristiancasapu.karaoke.lyrics.ConnCheck

/**
 * A premium API key typed in Settings (owner, 2026-12-09): the server checks it first and only a good one is saved.
 * The built-in key stays in the app; a saved premium key is used instead of it.
 */
object PremiumKey {
    /** What happened, for the message; [store] runs only for a key the server accepted. Empty: nothing is asked. */
    suspend fun save(typed: String, check: suspend (String) -> ConnCheck, store: suspend (String) -> Unit): ConnCheck? {
        val key = typed.trim()
        if (key.isEmpty()) return null
        val r = check(key)
        if (r is ConnCheck.Ok) store(key)
        return r
    }
}
