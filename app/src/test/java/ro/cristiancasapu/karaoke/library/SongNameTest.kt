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
        ok("Emil Bratu - La izvor e o poveste [ Oficial Video ] 2019 (Backing Track)", "Emil Bratu", "La izvor e o poveste")
        ok("Emilia Dobrescu - Eu te astept stii bine - clip NOU 2018 !!! (Backing Track)", "Emilia Dobrescu", "Eu te astept stii bine")
        ok("Steliana Sava - Ma intreaba fratele meu  Official video (Backing Track)", "Steliana Sava", "Ma intreaba fratele meu")
        ok("[OFICIAL] Costel Padureanu - Bătrână pădure deasă (Backing Track)", "Costel Padureanu", "Bătrână pădure deasă")
        ok("Aurel Toma - Cocosul canta tare - .wmv [Qx7Lm2Rt9Vw] (Backing Track)", "Aurel Toma", "Cocosul canta tare")
        ok("AudioTranscriberAI_Rodica Matei - Daca n-ar ploua mereu (Acompaniament)", "Rodica Matei", "Daca n-ar ploua mereu")
        ok("Gabriel Dinu - Unde ți-a fost gândul azi 🤔 (Acompaniament)", "Gabriel Dinu", "Unde ți-a fost gândul azi")
        ok("Mirela Antal & Gheorghe Zamora - Sufletul te face bun #mirelaantal", "Mirela Antal & Gheorghe Zamora", "Sufletul te face bun")
        ok("Valentin Sandor - Spune satul ca-i vand caru  @canalfolclor (Backing Track)", "Valentin Sandor", "Spune satul ca-i vand caru")
        ok("Cosmin Barbu - Am avut mandro gradina (1) (Acompaniament) (transposed)", "Cosmin Barbu", "Am avut mandro gradina")
    }

    @Test
    fun otherSeparators() {
        ok("Florin Zarnea-Un an vine altul pleaca (Backing Track)", "Florin Zarnea", "Un an vine altul pleaca")
        ok("Oana Bercea-Hai cu mama,hai la hora(personal archive) (Acompaniament)", "Oana Bercea", "Hai cu mama,hai la hora")
        ok("Costel Vlăsceanu   Dor strain de unde vii (Backing Track)", "Costel Vlăsceanu", "Dor strain de unde vii")
        ok("Solomon Maxim- Mă bate zefirul mai frate (Backing Track)", "Solomon Maxim", "Mă bate zefirul mai frate")
        ok("Septimiu Olaru -Jos la vale la Sebes( Paltinis Sibiu) (Backing Track)", "Septimiu Olaru", "Jos la vale la Sebes")
        ok("Viorica Dragan  -   De- ar fi iubire-  n lume  -   Dorna TV ,Rucar TV (Backing Track)", "Viorica Dragan", "De- ar fi iubire- n lume")
        ok("@SanduFilimon - Pentru bani omul munceste  Cover  Live 2025 (Backing Track)", "Sandu Filimon", "Pentru bani omul munceste")
        ok("Loredana  Vadana -  O  sora  iti spune  de  toate (Backing Track)", "Loredana Vadana", "O sora iti spune de toate")
        ok("07 Alexandra Blaga - Spune puiule de lup", "Alexandra Blaga", "Spune puiule de lup")
    }

    @Test
    fun titleOnlyKeepsTheTitle() {
        ok("Ce n-as face sa vin acasa (Backing Track) (MDX v2 Voc FT)", null, "Ce n-as face sa vin acasa")
        ok("128--OMULE IN LUME NU MAI FI RAU (Acompaniament) (1) (1)", null, "OMULE IN LUME NU MAI FI RAU")
        ok("Te sărut surioară dulce - KARAOKE", null, "Te sărut surioară dulce")
        ok("Ard-o focul de poveste", null, "Ard-o focul de poveste")
        // the singer glued after the title stays: the AI on the server splits it
        ok("Mi a trecut vara toata.✨️Sorin Nastase.(Cover) Tel-068306948 (1) (Backing Track)", null, "Mi a trecut vara toata. Sorin Nastase")
        ok("Mi-aș dori un nor să plutesc!_[cut_480sec] (Backing Track)", null, "Mi-aș dori un nor să plutesc")
        ok("Asa-i viata cît rabdamLive (Backing Track)", null, "Asa-i viata cît rabdam")
    }

    @Test
    fun namesThatSayNothing() {
        for (n in listOf("AUD-20250101-WA0000", "VID-20250101-WA0001", "YouTube [8hTzP4kWn3B] (Backing Track)",
            "download (Backing Track) (MDX v2 Voc FT)", "0123456789abcdef0123456789abcdef (Backing Track)",
            "snaptik_1234567890123456789_v3_000000 (1) (Backing Track)")) {
            assertFalse(n, SongName.parse(n).known)
        }
        assertEquals("YouTube", SongName.parse("YouTube [8hTzP4kWn3B] (Backing Track)").title)
    }

    /** Library test 2026-12-07: two channels before the dash gave the artist "și". */
    @Test
    fun twoChannelsAreTheArtists() {
        ok("@LucianVarzaru și @MarinCiocan - Dorul meu de la izvor (Backing Track) (MDX v2 Voc FT)", "Lucian Varzaru și Marin Ciocan", "Dorul meu de la izvor")
        ok("@LucianVarzaru & @MarinCiocan - Dorul meu de la izvor", "Lucian Varzaru & Marin Ciocan", "Dorul meu de la izvor")
    }

    /** Library test 2026-12-07: "Titlu - Artist oficial" is the channel's own upload: the artist comes second. */
    @Test
    fun officialChannelAfterTheTitleIsTheArtist() {
        ok("Ce frumos e la izvor - Matei Corban oficial (Backing Track) (MDX v2 Voc FT) (transposed)", "Matei Corban", "Ce frumos e la izvor")
        ok("Ce frumos e la izvor - Matei Corban Official", "Matei Corban", "Ce frumos e la izvor")
    }

    /** Library test 2026-12-07: TV channels and studios after the title were searched as part of it. */
    @Test
    fun tvAndStudioAfterTheTitleAreDropped() {
        ok("Radu Ilisoi - Cum am plecat de-acasă Nunta TV (Backing Track)", "Radu Ilisoi", "Cum am plecat de-acasă")
        ok("Vasile Cerna - Ma uit la tine ca la soare Studioul Arcada&Mia Brasov (Backing Track)", "Vasile Cerna", "Ma uit la tine ca la soare")
    }

    /** Owner, 2026-12-08: a number that belongs to the title or to the artist is never taken out. */
    @Test
    fun numbersOfTheTitleStay() {
        ok("20 de zile", null, "20 de zile")
        ok("7 sate au aflat (Backing Track) (MDX v2 Voc FT)", null, "7 sate au aflat")
        ok("100 De Zile", null, "100 De Zile")
        ok("Orizont - 20 de zile", "Orizont", "20 de zile")
        ok("Orizont - 100 de zile (Backing Track)", "Orizont", "100 de zile")
        ok("Orizont - Ora 5 (Videoclip Oficial)", "Orizont", "Ora 5")
        ok("3 Brazi Est - Amintirea", "3 Brazi Est", "Amintirea")
        ok("7 sate au aflat - Orizont", "7 sate au aflat", "Orizont")
    }

    @Test
    fun aYearInTheTitleStays() {
        ok("Orizont - Anul 2000", "Orizont", "Anul 2000")
        ok("Orizont - Decembrie 1989 (Backing Track)", "Orizont", "Decembrie 1989")
        ok("Orizont - 1989", "Orizont", "1989")
        ok("Orizont - Norii tai 2019", "Orizont", "Norii tai 2019")
        ok("Orizont - Decembrie 1989 in oras", "Orizont", "Decembrie 1989 in oras")
    }

    /**
     * Owner, 2026-12-08 (interactive): in a file name a year standing alone after a title of three words or more,
     * or after the artist, is filler and goes; short titles keep theirs (above).
     */
    @Test
    fun aYearAfterALongTitleOrAfterTheArtistGoes() {
        ok("Orizont - Cum trece timpul meu 2023 (Acompaniament)", "Orizont", "Cum trece timpul meu")
        ok("Orizont Band 2023 - Norii tai (colaj)", "Orizont Band", "Norii tai")
        ok("Orizont   Stau acasa si astept 2025 (Backing Track)", "Orizont", "Stau acasa si astept")
        ok("Orizont - Buna seara, tata bun, original 2015", "Orizont", "Buna seara, tata bun, original")
        ok("Cum trece timpul meu 2023", null, "Cum trece timpul meu")
    }

    /** Seen in the organising run on the test library (2026-12-08). */
    @Test
    fun aMediaExtensionInsideTheNameIsNotTheTitle() {
        ok("Orizont - Norii tai.mp4 (Backing Track) (MDX v2 Voc FT)", "Orizont", "Norii tai")
        ok("Orizont - Norii tai.MP3", "Orizont", "Norii tai")
    }

    @Test
    fun anApostropheThatEndsAWordStays() {
        ok("Orizont - Tineretea si doru' (Backing Track)", "Orizont", "Tineretea si doru'")
        ok("Orizont - Sta voinicu' cu fricosu' - New Hitt 2023", "Orizont", "Sta voinicu' cu fricosu'")
        ok("Orizont - 'Norii tai'", "Orizont", "Norii tai")
    }

    /** A year goes only where it stands next to words that are not the title: "NOU 2018", "Live 2025". */
    @Test
    fun aYearNextToNoiseStillGoes() {
        ok("Orizont - Norii tai NOU 2019", "Orizont", "Norii tai")
        ok("Orizont - Norii tai 2019 Live", "Orizont", "Norii tai")
        ok("Orizont - Norii tai hit 2020 (Backing Track)", "Orizont", "Norii tai")
        ok("Orizont - Anul 2000 NOU 2019", "Orizont", "Anul 2000")
    }

    /** Track numbers are the ones written as such: with a zero in front, or with a dot, a bracket or a dash after. */
    @Test
    fun trackNumbersStillGo() {
        ok("01. Orizont - Norii tai", "Orizont", "Norii tai")
        ok("3) Orizont - Norii tai", "Orizont", "Norii tai")
        ok("12 - Orizont - Norii tai", "Orizont", "Norii tai")
        ok("007 Orizont - Norii tai", "Orizont", "Norii tai")
        ok("05 Norii tai", null, "Norii tai")
    }
}
