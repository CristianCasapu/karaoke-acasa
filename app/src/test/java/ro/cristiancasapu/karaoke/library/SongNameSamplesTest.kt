package ro.cristiancasapu.karaoke.library

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Opt-in: prints how the owner's sample names parse (app/build/sample-names.txt, never committed). */
class SongNameSamplesTest {
    @Test
    fun printSamples() {
        val f = File("build/sample-names.txt")
        assumeTrue(f.isFile)
        val out = f.readLines().filter { it.isNotBlank() }.joinToString("\n") { n ->
            val p = SongName.parse(n)
            "${if (p.split) "S" else "-"} | ${p.artist ?: ""} | ${p.title} || $n"
        }
        File("build/sample-parsed.txt").writeText(out + "\n")
    }
}
