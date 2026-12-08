package ro.cristiancasapu.karaoke.lyrics

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StanzasTest {
    private fun json(s: String) = Json.parseToJsonElement(s)
    private fun stanza(kind: String, lines: List<String>, ids: List<Int> = emptyList()) =
        """{"kind":"$kind","label":"x","lines":[${lines.joinToString(",") { "\"$it\"" }}],"line_ids":[${ids.joinToString(",")}]}"""

    private val V = StanzaKind.VERSE
    private val C = StanzaKind.CHORUS

    // ---- the server's answer ----

    @Test
    fun fromApiTakesAValidUnsyncedStructure() {
        val raw = json("[" + stanza("verse", listOf("a", "b")) + "," + stanza("chorus", listOf("c")) + "," + stanza("pre_chorus", listOf("d")) + "]")
        assertEquals(
            listOf(Stanza(V, 0, 2), Stanza(C, 2, 1), Stanza(StanzaKind.PRE_CHORUS, 3, 1)),
            Stanzas.fromApi(raw, synced = false, verses = listOf("a", "b", "c", "d")),
        )
    }

    @Test
    fun fromApiTakesAValidSyncedStructure() {
        val raw = json("[" + stanza("verse", listOf("a", "b"), listOf(0, 1)) + "," + stanza("chorus", listOf("c"), listOf(2)) + "]")
        assertEquals(listOf(Stanza(V, 0, 2), Stanza(C, 2, 1)), Stanzas.fromApi(raw, synced = true, verses = listOf("a", "b", "c")))
    }

    @Test
    fun anUnknownKindIsOther() {
        val raw = json("[" + stanza("solo", listOf("a")) + "]")
        assertEquals(listOf(Stanza(StanzaKind.OTHER, 0, 1)), Stanzas.fromApi(raw, false, listOf("a")))
    }

    @Test
    fun fromApiRefusesLinesThatDoNotMatchTheText() {
        val raw = json("[" + stanza("verse", listOf("a", "altceva")) + "]")
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(raw, false, listOf("a", "b")))
        // a line missing at the end
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(json("[" + stanza("verse", listOf("a")) + "]"), false, listOf("a", "b")))
    }

    @Test
    fun fromApiRefusesLineIdsWithAHole() {
        val hole = json("[" + stanza("verse", listOf("a"), listOf(0)) + "," + stanza("chorus", listOf("c"), listOf(2)) + "]")
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(hole, true, listOf("a", "b", "c")))
        val backwards = json("[" + stanza("verse", listOf("b", "a"), listOf(1, 0)) + "]")
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(backwards, true, listOf("a", "b")))
        val outside = json("[" + stanza("verse", listOf("a", "b"), listOf(0, 7)) + "]")
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(outside, true, listOf("a", "b")))
    }

    @Test
    fun fromApiRefusesAWrongShape() {
        val verses = listOf("a")
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(null, false, verses))
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(json("\"x\""), false, verses))
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(json("{\"kind\":\"verse\"}"), false, verses))
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(json("[1,2]"), false, verses))
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(json("[{\"kind\":5,\"lines\":\"a\"}]"), false, verses))
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(json("[]"), false, verses))
        // an empty stanza
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(json("[" + stanza("verse", listOf("a")) + "," + stanza("chorus", emptyList()) + "]"), false, verses))
    }

    @Test
    fun fromApiRefusesMoreThanTheCaps() {
        val many = (0 until 101).map { "v$it" }
        val raw = json("[" + many.joinToString(",") { stanza("verse", listOf(it)) } + "]")
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(raw, false, many))
        val long = (0 until 101).map { "r$it" }
        assertEquals(emptyList<Stanza>(), Stanzas.fromApi(json("[" + stanza("verse", long) + "]"), false, long))
    }

    // ---- .txt ----

    @Test
    fun txtRoundTripKeepsTheChorus() {
        val text = "a\nb\n\nc\nd\n\ne\n\nc\nd"
        val stanzas = listOf(Stanza(V, 0, 2), Stanza(C, 2, 2), Stanza(StanzaKind.BRIDGE, 4, 1), Stanza(C, 5, 2))
        val disk = Stanzas.encodeTxt(text, stanzas)
        assertEquals("a\nb\n\n[Refren]\nc\nd\n\n[Punte]\ne\n\n[Refren]\nc\nd", disk)
        assertEquals(text to stanzas, Stanzas.decodeTxt(disk))
    }

    @Test
    fun everyKindHasItsLabelExceptVerseAndOther() {
        val text = "a\n\nb\n\nc\n\nd\n\ne\n\nf\n\ng"
        val kinds = listOf(StanzaKind.INTRO, V, StanzaKind.PRE_CHORUS, C, StanzaKind.BRIDGE, StanzaKind.OUTRO, StanzaKind.OTHER)
        val disk = Stanzas.encodeTxt(text, kinds.mapIndexed { i, k -> Stanza(k, i, 1) })
        assertEquals("[Intro]\na\n\nb\n\n[Pre-refren]\nc\n\n[Refren]\nd\n\n[Punte]\ne\n\n[Final]\nf\n\ng", disk)
    }

    @Test
    fun withoutStructureTheTextIsWrittenAsItIs() {
        assertEquals("a\n\n\nb", Stanzas.encodeTxt("a\n\n\nb", emptyList()))
        // a structure that does not fit the text is not trusted
        assertEquals("a\nb", Stanzas.encodeTxt("a\nb", listOf(Stanza(C, 0, 5))))
    }

    @Test
    fun aTextWithoutLabelsIsLeftExactlyAsItWas() {
        val raw = "a\r\nb\n\n\nc  \n"
        assertEquals(raw to emptyList<Stanza>(), Stanzas.decodeTxt(raw))
    }

    @Test
    fun anUnknownBracketLineStaysAVerse() {
        for (raw in listOf("[x2]\nla la", "[Solo chitară]\nla", "a\n\n[Refrenul meu e mare]\nb", "a\n[Refren]\nb")) {
            assertEquals(raw, raw to emptyList<Stanza>(), Stanzas.decodeTxt(raw))
        }
    }

    @Test
    fun aLabelAloneInItsBlockStaysAVerse() {
        val raw = "a\n\n[Refren]\n\nb"
        assertEquals(raw to emptyList<Stanza>(), Stanzas.decodeTxt(raw))
    }

    @Test
    fun oldMarkersFromTheServerAreRead() {
        val (text, stanzas) = Stanzas.decodeTxt("[Verse 1]\na\n\n[Chorus]\nb\n\n[Strofa 2]\nc\n\n[REFREN]\nb\n\n[Pre-Chorus]\nd\n\n[Bridge]\ne\n\n[Outro]\nf")
        assertEquals("a\n\nb\n\nc\n\nb\n\nd\n\ne\n\nf", text)
        assertEquals(listOf(V, C, V, C, StanzaKind.PRE_CHORUS, StanzaKind.BRIDGE, StanzaKind.OUTRO), stanzas.map { it.kind })
        assertEquals((0..6).toList(), stanzas.map { it.first })
    }

    @Test
    fun aTextWithOneLabelGetsItsOtherBlocksAsVerses() {
        val (text, stanzas) = Stanzas.decodeTxt("a\nb\r\n\n\n[Refren]\nc\n\nd\n")
        assertEquals("a\nb\n\nc\n\nd", text)
        assertEquals(listOf(Stanza(V, 0, 2), Stanza(C, 2, 1), Stanza(V, 3, 1)), stanzas)
    }

    // ---- .lrc ----

    @Test
    fun lrcTagRoundTrip() {
        val stanzas = listOf(Stanza(StanzaKind.INTRO, 0, 1), Stanza(V, 1, 3), Stanza(StanzaKind.PRE_CHORUS, 4, 1), Stanza(C, 5, 2),
            Stanza(StanzaKind.BRIDGE, 7, 1), Stanza(StanzaKind.OUTRO, 8, 1), Stanza(StanzaKind.OTHER, 9, 1))
        assertEquals("i0,v1,p4,c5,b7,o8,x9", Stanzas.encodeLrcTag(stanzas))
        assertEquals(stanzas, Stanzas.decodeLrcTag("i0,v1,p4,c5,b7,o8,x9", 10))
    }

    @Test
    fun aStaleLrcTagIsIgnored() {
        assertEquals(emptyList<Stanza>(), Stanzas.decodeLrcTag("v0,c4", 3))      // the file lost lines
        assertEquals(emptyList<Stanza>(), Stanzas.decodeLrcTag("v1,c4", 9))      // does not start at 0
        assertEquals(emptyList<Stanza>(), Stanzas.decodeLrcTag("v0,c4,v4", 9))   // not ascending
        assertEquals(emptyList<Stanza>(), Stanzas.decodeLrcTag("v0,q4", 9))      // unknown kind
        assertEquals(emptyList<Stanza>(), Stanzas.decodeLrcTag("v0,c", 9))
        assertEquals(emptyList<Stanza>(), Stanzas.decodeLrcTag("", 9))
        assertEquals(emptyList<Stanza>(), Stanzas.decodeLrcTag(null, 9))
        assertEquals(emptyList<Stanza>(), Stanzas.decodeLrcTag("v0,c99999999999999999999", 9))
        assertEquals(emptyList<Stanza>(), Stanzas.decodeLrcTag((0..100).joinToString(",") { "v$it" }, 500))
    }

    // ---- what the screen shows ----

    private fun plain(text: String, stanzas: List<Stanza> = emptyList()) = Lyrics(false, emptyList(), text, stanzas = stanzas)

    @Test
    fun rowsWithoutStructureAreTodaysRows() {
        assertEquals(
            listOf(LyricRow.Verse(0, "a", false), LyricRow.Gap, LyricRow.Verse(2, "b", false)),
            Stanzas.rows(plain("a\n\nb")),
        )
        val synced = Lyrics(true, listOf(LrcLine(0, "a"), LrcLine(10, "b")), "a\nb")
        assertEquals(listOf(LyricRow.Verse(0, "a", false), LyricRow.Verse(1, "b", false)), Stanzas.rows(synced))
    }

    @Test
    fun rowsLabelOnlyTheChorus() {
        val rows = Stanzas.rows(plain("a\n\nb\nc\n\nd", listOf(Stanza(V, 0, 1), Stanza(C, 1, 2), Stanza(StanzaKind.BRIDGE, 3, 1))))
        assertEquals(
            listOf(
                LyricRow.Verse(0, "a", false), LyricRow.Gap,
                LyricRow.Label(C), LyricRow.Verse(1, "b", true), LyricRow.Verse(2, "c", true), LyricRow.Gap,
                LyricRow.Verse(3, "d", false),
            ),
            rows,
        )
    }

    @Test
    fun aStructureThatDoesNotFitFallsBackToPlainRows() {
        val rows = Stanzas.rows(plain("a\nb", listOf(Stanza(C, 0, 5))))
        assertEquals(listOf(LyricRow.Verse(0, "a", false), LyricRow.Verse(1, "b", false)), rows)
    }

    @Test
    fun rowOfFindsTheKaraokeLine() {
        val synced = Lyrics(true, (0..3).map { LrcLine(it * 1000L, "r$it") }, "", stanzas = listOf(Stanza(V, 0, 2), Stanza(C, 2, 2)))
        val rows = Stanzas.rows(synced)
        assertEquals(LyricRow.Label(C), rows[3])
        assertEquals(4, Stanzas.rowOf(rows, 2))
        assertEquals(0, Stanzas.rowOf(rows, 0))
        assertEquals(-1, Stanzas.rowOf(rows, 9))
        assertTrue((rows[4] as LyricRow.Verse).chorus)
    }
}
