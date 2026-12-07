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
        val owner = SongIdentity.resolve(t, SongInfo(title = "Ploaia", artist = "Cargo", origin = Origin.OWNER), "Tag Artist", "Tag Title")!!
        assertEquals(Identity("Cargo", "Ploaia", Source.APP), owner)
        val provider = SongIdentity.resolve(t, SongInfo(title = "Ploaia", artist = "Cargo", origin = Origin.PROVIDER), "Tag Artist", "Tag Title")!!
        assertEquals(Source.APP, provider.source)
    }

    @Test
    fun aiReadingDoesNotBeatTags() {
        val t = track("x", "Holograf", tagged = true)
        val id = SongIdentity.resolve(t, SongInfo(title = "Alt", artist = "Altul", origin = Origin.AI), "Holograf", "Ochii tăi")!!
        assertEquals(Identity("Holograf", "Ochii tăi", Source.TAGS), id)
    }

    @Test
    fun channelArtistIsDropped() {
        assertNull(TagClean.artist("CargoVEVO"))
        assertNull(TagClean.artist("Nasul TV"))
        assertEquals("Cargo", TagClean.artist("Cargo"))
        assertEquals("Cargo" to "Ploaia", TagClean.title("Cargo - Ploaia (Official Video)"))
        val id = SongIdentity.resolve(track("y"), null, "CargoVEVO", "Cargo - Ploaia (Official Video)")!!
        assertEquals(Identity("Cargo", "Ploaia", Source.TAGS), id)
    }

    @Test
    fun strictTargetNameIsRead() {
        val id = SongIdentity.resolve(track("Cargo - Ploaia - negativ"), null, null, null)!!
        assertEquals(Identity("Cargo", "Ploaia", Source.FILE_NAME), id)
        assertEquals(Identity("Holograf", "Ochii tăi", Source.FILE_NAME),
            SongIdentity.resolve(track("Holograf - Ochii tăi - melodie"), null, null, null))
    }

    @Test
    fun rulesComeLast() {
        val id = SongIdentity.resolve(track("07 Cargo - Ploaia (Backing Track) (MDX v2 Voc FT)"), null, null, null)!!
        assertEquals(Identity("Cargo", "Ploaia", Source.RULES), id)
        assertNull(SongIdentity.resolve(track("Sazi ca la Volorafi Constantin Enceanu"), null, null, null))
    }
}
