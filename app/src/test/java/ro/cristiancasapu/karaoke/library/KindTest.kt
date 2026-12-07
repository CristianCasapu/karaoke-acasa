package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class KindTest {
    private fun t(path: String, title: String? = null) = Track(File("/m/$path"), title, null, 1000, 0)

    @Test
    fun negativesAreFoundByNameOrFolder() {
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Pop/Lumenar - Zefirul (negativ).mp3")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Pop/Orizont - Norii tai [Instrumental].mp3")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Pop/Karaoke - Abba.mp3")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Pop/Minus - Zefirul.mp3")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Pop/Zefirul.mp3", title = "Zefirul NEGATIV")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Negative/Lumenar - Zefirul.mp3")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("negative/Vechi/Lumenar.mp3")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Pop/Lumenar_Zefirul_negativ.mp3", title = "Zefirul")))
        // Names as the owner's negatives really look (vocal removal tools add these).
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Muzica/Niculina Stanciu - Iubeste-ma dragut (Backing Track) (MDX v2 Voc FT) (transposed).mp3")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Muzica/Nicolae Cojocaru - Viata, draga viata (Acompaniament) (Mel-RoFormer by Gabox Fv7).mp3")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Muzica/Andrei Herescu - Nu-ti dau (Backing Track) (Mel-RoFormer by unwa).mp3")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Muzica/Te sarut surioara dulce - KARAOKE.mp3")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Muzica/Zefirul (playback).mp3")))
    }

    @Test
    fun ordinarySongsAreSongs() {
        assertEquals(Kind.SONG, Kinds.guess(t("Pop/Lumenar - Zefirul.mp3")))
        // whole words only: "Negativity", "Minuscul" are not negatives
        assertEquals(Kind.SONG, Kinds.guess(t("Pop/Negativity.mp3")))
        assertEquals(Kind.SONG, Kinds.guess(t("Pop/Minuscul.mp3")))
        assertEquals(Kind.SONG, Kinds.guess(t("Negativele mele/Lumenar.mp3")))
    }

    @Test
    fun theOwnersChoiceWins() {
        val neg = t("Negative/Lumenar - Zefirul.mp3")
        val song = t("Pop/Lumenar.mp3")
        val marks = mapOf(neg.file.path to Kind.SONG, song.file.path to Kind.NEGATIVE)
        assertEquals(Kind.SONG, Kinds.of(neg, marks))
        assertEquals(Kind.NEGATIVE, Kinds.of(song, marks))
    }

    @Test
    fun filterKeepsOnlyTheChosenKind() {
        val all = listOf(t("Pop/a.mp3"), t("Negative/b.mp3"), t("Pop/c (negativ).mp3"))
        assertEquals(3, KindFilter.ALL.apply(all, emptyMap()).size)
        assertEquals(listOf("a.mp3"), KindFilter.SONGS.apply(all, emptyMap()).map { it.file.name })
        assertEquals(listOf("b.mp3", "c (negativ).mp3"), KindFilter.NEGATIVES.apply(all, emptyMap()).map { it.file.name })
    }

    @Test
    fun marksAreSavedAndFollowMovedSongs() {
        val marks = mapOf("/m/Pop/a.mp3" to Kind.NEGATIVE, "/m/Pop/b.mp3" to Kind.SONG)
        val stored = KindMarks.encode(marks)
        assertEquals(marks, KindMarks.decode(stored))
        assertEquals(emptyMap<String, Kind>(), KindMarks.decode(setOf("fara-tab", "/x\tNECUNOSCUT")))
        val moved = KindMarks.remap(stored, mapOf("/m/Pop/a.mp3" to "/m/Negative/a.mp3"))
        assertEquals(mapOf("/m/Negative/a.mp3" to Kind.NEGATIVE, "/m/Pop/b.mp3" to Kind.SONG), KindMarks.decode(moved))
    }

    @Test
    fun melodieSuffixIsSong() {
        assertEquals(Kind.SONG, Kinds.guess(t("Negative/Lumenar - Zefirul - melodie.mp3")))
        assertEquals(Kind.NEGATIVE, Kinds.guess(t("Pop/Lumenar - Zefirul - negativ.mp3")))
    }
}
