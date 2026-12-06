package ro.cristiancasapu.karaoke.lyrics

import java.io.File

/** Lyrics files live next to the song, with the same base name: "Song.mp3" -> "Song.lrc" / "Song.txt". */
object Sidecar {
    private val EXT = Regex("""\.[A-Za-z0-9]{1,5}$""")

    fun base(audio: File): String = audio.name.replace(EXT, "")
    fun lrc(audio: File) = File(audio.parentFile, base(audio) + ".lrc")
    fun txt(audio: File) = File(audio.parentFile, base(audio) + ".txt")
    fun all(audio: File) = listOf(lrc(audio), txt(audio))
}
