package ro.cristiancasapu.karaoke.library

import java.io.File

/** A folder the scan proposes as a library, with the songs found under it. */
data class FoundFolder(val dir: File, val songs: Int)

/**
 * The folders proposed as libraries (owner, 2026-12-09): on each storage, its `Music` folder whole (the internal one
 * always, made if missing; a card's only with songs) and the user's own folders lying right in the storage, with songs
 * anywhere below. Not the common and system folders, hidden ones or other apps' folders; never a subfolder of a
 * proposed one. Anything may still be added by hand from Settings.
 */
object LibraryFolders {
    const val MUSIC = "Music"

    /** Top folders never proposed (compared without case). */
    val EXCLUDED: Set<String> = setOf(
        "download", "downloads", "documents", "dcim", "pictures", "movies", "ringtones", "notifications", "alarms",
        "recordings", "podcasts", "audiobooks", "android", "whatsapp", "telegram", "viber", "signal", "messenger",
        "snapchat", "bluetooth", "xender", "shareit", "zapya", "tiktok", "instagram", "facebook",
    )

    /** "Am găsit muzică în:" only when a proposed folder really has songs (review 2026-12-09). */
    fun anyMusic(found: List<FoundFolder>): Boolean = found.any { it.songs > 0 }

    fun found(tracks: List<Track>, volumes: List<File>, internal: File?): List<FoundFolder> {
        val counts = LinkedHashMap<File, Int>()
        for (t in tracks) {
            val vol = volumes.firstOrNull { Roots.inside(t.file, it) } ?: continue
            val rest = t.file.path.removePrefix(vol.path.trimEnd('/') + "/")
            val top = rest.substringBefore('/', missingDelimiterValue = "")
            // A song right in the storage's root has no folder to propose.
            if (top.isEmpty() || top.startsWith(".") || top.lowercase() in EXCLUDED) continue
            // The folder keeps its case on disk ("MUSIC" on a card): the library matches the songs by their paths.
            val dir = File(vol, top)
            counts[dir] = (counts[dir] ?: 0) + 1
        }
        val music = internal?.let { i -> counts.keys.firstOrNull { it.parentFile == i && it.name.equals(MUSIC, ignoreCase = true) } ?: File(i, MUSIC) }
        if (music != null && music !in counts) counts[music] = 0
        return counts.map { (d, n) -> FoundFolder(d, n) }
            .sortedWith(compareBy<FoundFolder> { it.dir != music }.thenByDescending { it.songs }.thenBy { it.dir.path })
    }
}
