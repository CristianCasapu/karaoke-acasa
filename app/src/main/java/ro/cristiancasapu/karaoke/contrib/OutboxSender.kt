package ro.cristiancasapu.karaoke.contrib

import ro.cristiancasapu.karaoke.log.AppLog
import ro.cristiancasapu.karaoke.lyrics.LyricsOrigins

/** How a run ended: whether something still waits, and how long the server asked to be left alone. */
data class Outcome(val retry: Boolean, val afterSec: Long?, val blocked: Boolean = false)

/**
 * Empties the queue (#57). Hand-written lyrics leave as they are on disk now, and only while they are still the
 * user's own; a report leaves with what was on screen at the tap. Nothing here touches the lyrics on the device.
 */
object OutboxSender {
    const val MAX_AGE_MS = 14L * 24 * 3600 * 1000
    const val MAX_TRIES = 5

    suspend fun run(outbox: Outbox, origins: LyricsOrigins, api: ContribSender, readText: (String) -> String?, now: Long): Outcome {
        var waiting = false
        for (e in outbox.all()) {
            if (now - e.at > MAX_AGE_MS) { outbox.remove(e); log(e, "expirat"); continue }
            val sent = if (e.kind == Entry.CONTRIBUTION) {
                val text = readText(e.path)?.takeIf { origins.get(e.path)?.owns(it) == true && ContribRules.sendable(it) }
                if (text == null) { outbox.remove(e); log(e, "renunțat"); continue }
                api.contribute(e.artist, e.title, e.durationSec, e.rawTitle, text)
            } else {
                val reason = e.reason
                if (reason == null) { outbox.remove(e); continue }
                api.report(e.artist, e.title, e.source, e.ref, reason)
            }
            when (sent) {
                is Sent.Ok -> {
                    // The song may have got other lyrics while the request was on its way: then the ref is not theirs.
                    if (e.kind == Entry.CONTRIBUTION && origins.get(e.path)?.written == true) origins.sent(e.path, sent.ref)
                    outbox.remove(e); log(e, "trimis")
                }
                Sent.Drop -> { outbox.remove(e); log(e, "refuzat") }
                Sent.Blocked -> { outbox.remove(e); log(e, "blocat"); return Outcome(false, null, blocked = true) }
                is Sent.Later -> { log(e, "amânat"); return Outcome(true, sent.afterSec) }
                Sent.Garbled -> {
                    if (e.tries + 1 >= MAX_TRIES) outbox.remove(e) else { outbox.bump(e); waiting = true }
                    log(e, "răspuns neclar")
                }
            }
        }
        return Outcome(waiting, null)
    }

    /** Gives up what has waited too long; for when the sending itself cannot run. */
    fun expire(outbox: Outbox, now: Long) {
        for (e in outbox.all()) if (now - e.at > MAX_AGE_MS) { outbox.remove(e); log(e, "expirat") }
    }

    /** Never the title, the artist, the text or the install: only what kind of thing it was and how it went. */
    private fun log(e: Entry, how: String) =
        AppLog.i("contrib", how, mapOf("fel" to if (e.kind == Entry.CONTRIBUTION) "versuri" else "raportare"))
}
