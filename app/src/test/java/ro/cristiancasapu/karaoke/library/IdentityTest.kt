package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ro.cristiancasapu.karaoke.meta.Origin
import ro.cristiancasapu.karaoke.meta.SongInfo
import java.io.File

class IdentityTest {
    private fun track(name: String, artist: String? = null, tagged: Boolean = false) =
        Track(File("/m/$name.mp3"), name, artist, 1, 0, tagged)

    @Test
    fun ownerAndProviderBeatTags() {
        val t = track("x", "Tag Artist", tagged = true)
        val owner = SongIdentity.resolve(t, SongInfo(title = "Zefirul", artist = "Lumenar", origin = Origin.OWNER), "Tag Artist", "Tag Title")!!
        assertEquals(Identity("Lumenar", "Zefirul", Source.APP), owner)
        val provider = SongIdentity.resolve(t, SongInfo(title = "Zefirul", artist = "Lumenar", origin = Origin.PROVIDER), "Tag Artist", "Tag Title")!!
        assertEquals(Source.APP, provider.source)
    }

    @Test
    fun aiReadingDoesNotBeatTags() {
        val t = track("x", "Orizont", tagged = true)
        val id = SongIdentity.resolve(t, SongInfo(title = "Alt", artist = "Altul", origin = Origin.AI), "Orizont", "Norii tăi")!!
        assertEquals(Identity("Orizont", "Norii tăi", Source.TAGS), id)
    }

    @Test
    fun channelArtistIsDropped() {
        assertNull(TagClean.artist("LumenarVEVO"))
        assertNull(TagClean.artist("Nasul TV"))
        assertEquals("Lumenar", TagClean.artist("Lumenar"))
        assertEquals("Lumenar" to "Zefirul", TagClean.title("Lumenar - Zefirul (Official Video)"))
        val id = SongIdentity.resolve(track("y"), null, "LumenarVEVO", "Lumenar - Zefirul (Official Video)")!!
        assertEquals(Identity("Lumenar", "Zefirul", Source.TAGS), id)
    }

    @Test
    fun strictTargetNameIsRead() {
        val id = SongIdentity.resolve(track("Lumenar - Zefirul - negativ"), null, null, null)!!
        assertEquals(Identity("Lumenar", "Zefirul", Source.FILE_NAME), id)
        assertEquals(Identity("Orizont", "Norii tăi", Source.FILE_NAME),
            SongIdentity.resolve(track("Orizont - Norii tăi - melodie"), null, null, null))
    }

    @Test
    fun rulesComeLast() {
        val id = SongIdentity.resolve(track("07 Lumenar - Zefirul (Backing Track) (MDX v2 Voc FT)"), null, null, null)!!
        assertEquals(Identity("Lumenar", "Zefirul", Source.RULES), id)
        assertNull(SongIdentity.resolve(track("Hora din Vale Costel Vlăsceanu"), null, null, null))
    }

    /** Owner, 2026-12-08: the cleanup never takes the number out of a title read from the tags. */
    @Test
    fun aTagTitleKeepsItsNumbers() {
        val t = track("track01", tagged = true)
        assertEquals(Identity("Orizont", "20 de zile", Source.TAGS), SongIdentity.resolve(t, null, "Orizont", "20 de zile"))
        assertEquals(Identity("Orizont", "Anul 2000", Source.TAGS), SongIdentity.resolve(t, null, "Orizont", "Anul 2000"))
        // a title written in the tags keeps its year whatever its length
        assertEquals(Identity("Orizont", "Cum trece timpul meu 2023", Source.TAGS), SongIdentity.resolve(t, null, "Orizont", "Cum trece timpul meu 2023"))
        assertEquals(Identity("Orizont", "1989", Source.TAGS), SongIdentity.resolve(t, null, "Orizont", "1989"))
        assertEquals(Identity("Orizont", "7", Source.TAGS), SongIdentity.resolve(t, null, "Orizont", "7"))
        // a tag that is only a track number says nothing
        assertEquals(null, SongIdentity.resolve(t, null, "Orizont", "01"))
    }

    /**
     * Seen in the organising run (2026-12-08): what an older version stored with the server's capitals ("20 De Zile")
     * renamed the file that way. The names the app knows are written as the song writes them.
     */
    @Test
    fun whatTheAppKnowsIsWrittenAsTheSongWritesIt() {
        val stored = SongInfo(title = "20 De Zile", artist = "ORIZONT", origin = Origin.PROVIDER)
        assertEquals(Identity("Orizont", "20 de zile", Source.APP), SongIdentity.resolve(track("Orizont - 20 de zile"), stored, null, null))
        assertEquals(Identity("Orizont", "20 de zile", Source.APP), SongIdentity.resolve(track("track01", tagged = true), stored, "Orizont", "20 de zile"))
        // the server's diacritics are taken
        val dia = SongInfo(title = "Norii Tăi", artist = "Orizont", origin = Origin.PROVIDER)
        assertEquals(Identity("Orizont", "Norii tăi", Source.APP), SongIdentity.resolve(track("Orizont - Norii tai"), dia, null, null))
        // a file that says nothing about the song: what the app knows stays as it is
        assertEquals(Identity("ORIZONT", "20 De Zile", Source.APP), SongIdentity.resolve(track("a1b2c3d4e5f6a7b8"), stored, null, null))
        // the owner's own names are never rewritten
        val owner = SongInfo(title = "20 De Zile", artist = "ORIZONT", origin = Origin.OWNER)
        assertEquals(Identity("ORIZONT", "20 De Zile", Source.APP), SongIdentity.resolve(track("Orizont - 20 de zile"), owner, null, null))
    }
}
