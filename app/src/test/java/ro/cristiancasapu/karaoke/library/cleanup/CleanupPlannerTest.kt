package ro.cristiancasapu.karaoke.library.cleanup

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ro.cristiancasapu.karaoke.library.Identity
import ro.cristiancasapu.karaoke.library.Source
import ro.cristiancasapu.karaoke.library.Track
import ro.cristiancasapu.karaoke.library.tags.Tags
import ro.cristiancasapu.karaoke.lyrics.ApiBatchItem
import ro.cristiancasapu.karaoke.lyrics.BatchResult
import ro.cristiancasapu.karaoke.meta.ApiMeta
import ro.cristiancasapu.karaoke.meta.MetaFetcher
import ro.cristiancasapu.karaoke.meta.MetaResult
import java.io.File

class CleanupPlannerTest {
    private val metaCalls = mutableListOf<Triple<String?, String, Double?>>()
    private val known = mutableMapOf<Pair<String?, String>, ApiMeta>()
    private val meta = MetaFetcher { a, t, d ->
        synchronized(metaCalls) { metaCalls += Triple(a, t, d) }
        known[a to t]?.let { MetaResult.Found(it) } ?: MetaResult.NotFound
    }
    private val aiCalls = mutableListOf<List<String>>()
    private var answer: (String) -> ApiBatchItem = { ApiBatchItem(it, "unreadable") }
    private var unavailable = false
    private val ai: suspend (List<String>) -> BatchResult = { names ->
        aiCalls += names
        if (unavailable) BatchResult.Unavailable else BatchResult.Items(names.map(answer))
    }
    private val tagMap = mutableMapOf<String, Tags>()
    private val planner get() = CleanupPlanner(meta, ai, tags = { f -> tagMap[f.name] })

    private fun track(name: String, ms: Long = 200_000) = Track(File("/m/$name"), File(name).nameWithoutExtension, null, ms, 0)

    private suspend fun plan(vararg names: String) = planner.plan(names.map { track(it) }, emptyMap(), emptyMap()) { _, _, _ -> }

    @Test
    fun cleanTagsSkipAi() = runTest {
        tagMap["track01.mp3"] = Tags("Orizont", "Norii tăi", null, null, null)
        val item = plan("track01.mp3").single()
        assertEquals(Identity("Orizont", "Norii tăi", Source.TAGS), item.identity)
        assertTrue(aiCalls.isEmpty())
    }

    @Test
    fun alreadyTargetIsUntouched() = runTest {
        assertTrue(plan("Lumenar - Zefirul - negativ.mp3", "Orizont - Norii tăi - melodie.mp3").isEmpty())
        assertTrue(aiCalls.isEmpty() && metaCalls.isEmpty())
    }

    @Test
    fun rulesConfirmedByProviderUseProviderSpelling() = runTest {
        known["Orizont" to "Norii tai"] = ApiMeta("Norii tăi", "Orizont", "Album", 1996, null, "itunes")
        val item = plan("Orizont - Norii tai.mp3").single()
        assertEquals(Identity("Orizont", "Norii tăi", Source.PROVIDER), item.identity)
        assertFalse(item.unsure)
        assertEquals("Album", item.meta!!.album)
        assertTrue(aiCalls.isEmpty())
    }

    @Test
    fun rulesUnconfirmedAiSameKeepsRules() = runTest {
        answer = { ApiBatchItem(it, "ok", "Zdob", "Alt cantec") }
        val item = plan("Zdob - Alt cantec.mp3").single()
        assertEquals(Identity("Zdob", "Alt cantec", Source.RULES), item.identity)
        assertFalse(item.unsure)
        assertEquals(1, aiCalls.size)
    }

    @Test
    fun rulesUnconfirmedAiSwappedTakesAiOrder() = runTest {
        known["Lumenar" to "Zefirul"] = ApiMeta("Zefirul", "Lumenar", null, null, null, "itunes")
        answer = { ApiBatchItem(it, "ok", "Lumenar", "Zefirul") }
        val item = plan("Zefirul - Lumenar.mp3").single()
        assertEquals(Identity("Lumenar", "Zefirul", Source.PROVIDER), item.identity)
        assertFalse(item.unsure)
    }

    @Test
    fun rulesUnconfirmedAiDifferentKeepsRulesUnsure() = runTest {
        answer = { ApiBatchItem(it, "ok", "Altcineva", "Altceva") }
        val item = plan("Zdob - Alt cantec.mp3").single()
        assertEquals(Identity("Zdob", "Alt cantec", Source.RULES), item.identity)
        assertTrue(item.unsure)
    }

    @Test
    fun unsplitGoesToAiInBatchesOf50() = runTest {
        answer = { ApiBatchItem(it, "ok", "Artist", it) }
        val names = (1..120).map { "melodie frumoasa numarul ${'a' + it % 26}${'a' + it / 26}.mp3" }.toTypedArray()
        val items = plan(*names)
        assertEquals(listOf(50, 50, 20), aiCalls.map { it.size })
        assertEquals(120, items.count { it.identity?.source == Source.AI })
        assertTrue(items.all { it.unsure })
    }

    @Test
    fun aiUnavailableDefersFile() = runTest {
        unavailable = true
        val item = plan("melodie frumoasa.mp3").single()
        assertNull(item.identity)
        assertEquals(CleanupPlanner.DEFERRED, item.skipReason)
    }

    @Test
    fun negativeLookupHasNoDuration() = runTest {
        answer = { ApiBatchItem(it, "unreadable") }
        plan("Lumenar - Zefirul (Backing Track).mp3", "Orizont - Norii tai.mp3")
        val byTitle = metaCalls.associate { it.second to it.third }
        assertNull(byTitle["Zefirul"])
        assertEquals(200.0, byTitle["Norii tai"])
    }

    @Test
    fun noArtistAfterAllStepsIsUnchanged() = runTest {
        answer = { ApiBatchItem(it, "ok", null, "Doar titlu") }
        val item = plan("melodie frumoasa.mp3").single()
        assertNull(item.identity)
        assertNotNull(item.skipReason)
        assertTrue(item.skipReason != CleanupPlanner.DEFERRED)
    }

    @Test
    fun unsureItemsCarryEveryReadingToChooseFrom() = runTest {
        answer = { ApiBatchItem(it, "ok", "Altcineva", "Altceva") }
        val item = plan("Zdob - Alt cantec.mp3").single()
        assertEquals(
            listOf(Identity("Zdob", "Alt cantec", Source.RULES), Identity("Altcineva", "Altceva", Source.AI)),
            item.choices,
        )
    }

    @Test
    fun sureItemsHaveNothingToChoose() = runTest {
        known["Orizont" to "Norii tai"] = ApiMeta("Norii tăi", "Orizont", "Album", 1996, null, "itunes")
        assertTrue(plan("Orizont - Norii tai.mp3").single().choices.isEmpty())
    }

    /** Owner, 2026-12-08: an answer about another title confirms nothing and brings nothing for the file. */
    @Test
    fun anAnswerAboutAnotherTitleIsNotUsed() = runTest {
        known["Orizont" to "Zile de vara"] = ApiMeta("Nopți de vară", "Altcineva", "Alt album", 2019, "http://x/c.jpg", "itunes")
        tagMap["track01.mp3"] = Tags("Orizont", "Zile de vara", null, null, null)
        val tagged = plan("track01.mp3").single()
        assertEquals(Identity("Orizont", "Zile de vara", Source.TAGS), tagged.identity)
        assertNull(tagged.meta)
        answer = { ApiBatchItem(it, "ok", "Orizont", "Zile de vara") }
        val named = plan("Orizont - Zile de vara.mp3").single()
        assertEquals(Identity("Orizont", "Zile de vara", Source.RULES), named.identity)
        assertNull(named.meta)
    }

    /** Owner, 2026-12-08: the provider confirms the name and gives its diacritics, not its capitals or its brackets. */
    @Test
    fun aConfirmedNameKeepsTheSongsWriting() = runTest {
        known["Orizont" to "20 de zile"] = ApiMeta("20 De Zile (Live)", "Orizont", "Zile", 2001, null, "itunes")
        val item = plan("Orizont - 20 de zile.mp3").single()
        assertEquals(Identity("Orizont", "20 de zile", Source.PROVIDER), item.identity)
        assertEquals("Zile", item.meta!!.album)
    }

    /** Seen in the organising run (2026-12-08): the provider's artist replaced the song's ("Bitan" became "Bitin"). */
    @Test
    fun aConfirmedNameKeepsTheSongsArtist() = runTest {
        known["Nelu Bitan" to "Norii tai"] = ApiMeta("Norii tăi", "Nelu Bitin", "Album", 1996, null, "itunes")
        known["ORIZONT" to "Zefirul"] = ApiMeta("Zefirul", "Orizont", null, null, null, "itunes")
        val items = plan("Nelu Bitan - Norii tai.mp3", "ORIZONT - Zefirul.mp3")
        assertEquals(Identity("Nelu Bitan", "Norii tăi", Source.PROVIDER), items[0].identity)
        assertEquals(Identity("ORIZONT", "Zefirul", Source.PROVIDER), items[1].identity)
    }

    /**
     * Seen in the organising run (2026-12-08): eight names were left for the owner to listen to only because the AI
     * put a comma or a hyphen elsewhere. The same words are the same name; the song keeps its own writing.
     */
    @Test
    fun aSignPlacedElsewhereDoesNotMakeANameUnsure() = runTest {
        answer = {
            when {
                it.startsWith("Zdob") -> ApiBatchItem(it, "ok", "Zdob", "Omule, ce-n asta zi")
                it.startsWith("Lumenar") -> ApiBatchItem(it, "ok", "Lumenar & T.A.H.", "Dă-mi ochii tăi")
                else -> ApiBatchItem(it, "ok", "Orizont", "Norii tai de vara")
            }
        }
        val items = plan("Zdob - Omule , ce-n asta zi.mp3", "Lumenar & T.A.H - Da mi ochii tai.mp3", "Orizont - Norii tai.mp3")
        assertEquals(Identity("Zdob", "Omule , ce-n asta zi", Source.RULES), items[0].identity)
        assertFalse(items[0].unsure)
        assertEquals(Identity("Lumenar & T.A.H", "Da mi ochii tai", Source.RULES), items[1].identity)
        assertFalse(items[1].unsure)
        // other words are another reading: the owner listens and chooses
        assertTrue(items[2].unsure)
    }

    @Test
    fun aSwappedNameWithOtherSignsIsStillTheSwappedName() = runTest {
        answer = { ApiBatchItem(it, "ok", "Zdob Marin", "Omule, ce-n asta zi") }
        known["Zdob Marin" to "Omule, ce-n asta zi"] = ApiMeta("Omule, ce-n asta zi", "Zdob Marin", null, null, null, "itunes")
        val item = plan("Omule , ce-n asta zi - Zdob Marin.mp3").single()
        assertEquals(Identity("Zdob Marin", "Omule, ce-n asta zi", Source.PROVIDER), item.identity)
        assertFalse(item.unsure)
    }
}
