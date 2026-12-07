package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Names shaped like the owner's negatives (2026-12-06). */
class SongNameTest {
    private fun p(n: String) = SongName.parse(n).let { Triple(it.artist, it.title, it.split) }
    private fun ok(n: String, artist: String?, title: String) =
        assertEquals(n, Triple(artist, title, artist != null), p(n))

    @Test
    fun artistDashTitleWithToolTagsAndNoise() {
        ok("Niculina Stanciu - Iubeste-ma dragut (Backing Track) (MDX v2 Voc FT) (transposed)", "Niculina Stanciu", "Iubeste-ma dragut")
        ok("Mirela Antal - Dorul de tinerete (Videoclip Oficial) (Backing Track) (MDX v2 Voc FT)", "Mirela Antal", "Dorul de tinerete")
        ok("Valentin Sandor - Când doua drumuri se unesc  (VIDEO 4K) (Backing Track)", "Valentin Sandor", "Când doua drumuri se unesc")
        ok("Emil Bratu - La dezemi mugu o vorba [ Oficial Video ] 2019 (Backing Track)", "Emil Bratu", "La dezemi mugu o vorba")
        ok("Emilia Dobrescu - Eu te astept stii bine - clip NOU 2018 !!! (Backing Track)", "Emilia Dobrescu", "Eu te astept stii bine")
        ok("Steliana Sava - Ma intreaba fratele meu  Official video (Backing Track)", "Steliana Sava", "Ma intreaba fratele meu")
        ok("[OFICIAL] Tucozune Fesufute - Fofaba decibo rurazuvu (Backing Track)", "Tucozune Fesufute", "Fofaba decibo rurazuvu")
        ok("Aurel Toma - Cucule pasare draga - .wmv [5jDKMRB8XvM] (Backing Track)", "Aurel Toma", "Cucule pasare draga")
        ok("AudioTranscriberAI_Rodica Matei - Diva nuzi coso-zidu trebui sa fie (Acompaniament)", "Rodica Matei", "Diva nuzi coso-zidu trebui sa fie")
        ok("Gabriel Dinu - Bepi mi te-a adus în drum 🤔 (Acompaniament)", "Gabriel Dinu", "Bepi mi te-a adus în drum")
        ok("Mirela Antal & Gheorghe Zamora - Sufletul te face bun #mirelaantal", "Mirela Antal & Gheorghe Zamora", "Sufletul te face bun")
        ok("Valentin Sandor - Dulu nedanu ca-i fur calul  @canalfolclor (Backing Track)", "Valentin Sandor", "Dulu nedanu ca-i fur calul")
        ok("Cosmin Barbu - Am avut mandro gradina (1) (Acompaniament) (transposed)", "Cosmin Barbu", "Am avut mandro gradina")
    }

    @Test
    fun otherSeparators() {
        ok("Florin Zarnea-Un an vine altul pleaca (Backing Track)", "Florin Zarnea", "Un an vine altul pleaca")
        ok("Oana Bercea-Hai cu mama,hai la hora(personal archive) (Acompaniament)", "Oana Bercea", "Hai cu mama,hai la hora")
        ok("Constantin Enache   Dor strain de unde vii (Backing Track)", "Constantin Enache", "Dor strain de unde vii")
        ok("Solomon Maxim- Mă bate ploaia mai frate (Backing Track)", "Solomon Maxim", "Mă bate ploaia mai frate")
        ok("Septimiu Olaru -Retu la beroze la Brasov( Jiana Sibiu) (Backing Track)", "Septimiu Olaru", "Retu la beroze la Brasov")
        ok("Viorica Dragan  -   De- ar fi iubire-  n pima  -   Tufaco TV ,Dubimu TV (Backing Track)", "Viorica Dragan", "De- ar fi iubire- n lume")
        ok("@SanduFilimon - Pentru bani omul munceste  Cover  Live 2025 (Backing Track)", "Sandu Filimon", "Pentru bani omul munceste")
        ok("Loredana  Vadana -  O  baru  foma da  de  nalado (Backing Track)", "Loredana Vadana", "O baru foma da de nalado")
        ok("07 Alexandra Blaga - Spune puiule de lup", "Alexandra Blaga", "Spune puiule de lup")
    }

    @Test
    fun titleOnlyKeepsTheTitle() {
        ok("Nuzi coso-daco vogi vuma plec deseara (Backing Track) (MDX v2 Voc FT)", null, "Nuzi coso-daco vogi vuma plec deseara")
        ok("128--OMULE IN LUME NU MAI FI RAU (Acompaniament) (1) (1)", null, "OMULE IN LUME NU MAI FI RAU")
        ok("Te sărut surioară dulce - KARAOKE", null, "Te sărut surioară dulce")
        ok("Logo-ai sa tamo de bozota", null, "Logo-ai sa tamo de bozota")
        // the singer glued after the title stays: the AI on the server splits it
        ok("Mi a trecut vara toata.✨️Sorin Nastase.(Cover) Tel-068306948 (1) (Backing Track)", null, "Mi a trecut vara toata. Sorin Nastase")
        ok("A-și zofo să nofe o stea să cad!_[cut_480sec] (Backing Track)", null, "A-și zofo să nofe o stea să cad")
        ok("Dopi-i caco nani lucreazaLive (Backing Track)", null, "Dopi-i caco nani lucreaza")
    }

    @Test
    fun namesThatSayNothing() {
        for (n in listOf("AUD-20250101-WA0000", "VID-20250101-WA0001", "YouTube [CesqbA6YzWc] (Backing Track)",
            "download (Backing Track) (MDX v2 Voc FT)", "0123456789abcdef0123456789abcdef (Backing Track)",
            "snaptik_1234567890123456789_v3_000000 (1) (Backing Track)")) {
            assertFalse(n, SongName.parse(n).known)
        }
        assertEquals("YouTube", SongName.parse("YouTube [CesqbA6YzWc] (Backing Track)").title)
    }
}
