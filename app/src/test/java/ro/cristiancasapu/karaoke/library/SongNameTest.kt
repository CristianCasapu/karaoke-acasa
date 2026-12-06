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
        ok("Zocatibu Rotubipi - Fibadece-ma pocidi (Backing Track) (MDX v2 Voc FT) (transposed)", "Zocatibu Rotubipi", "Fibadece-ma pocidi")
        ok("Novodeco Bucaza - Mutodu de cirafodu (Videoclip Oficial) (Backing Track) (MDX v2 Voc FT)", "Novodeco Bucaza", "Mutodu de cirafodu")
        ok("Vofelize Zozotatu - Valu cegi mizenu se moposo  (VIDEO 4K) (Backing Track)", "Vofelize Zozotatu", "Valu cegi mizenu se moposo")
        ok("Robi Selezi - La dezemi mugu o gutu [ Oficial Video ] 2019 (Backing Track)", "Robi Selezi", "La dezemi mugu o gutu")
        ok("Nataco Bogazoli - Eu te vadape dugo cuzi - clip NOU 2018 !!! (Backing Track)", "Nataco Bogazoli", "Eu te vadape dugo cuzi")
        ok("Nabivalu Vife - Ma veriresi gabe micu  Official video (Backing Track)", "Nabivalu Vife", "Ma veriresi gabe micu")
        ok("[OFICIAL] Tucozune Fesufute - Fofaba decibo rurazuvu (Backing Track)", "Tucozune Fesufute", "Fofaba decibo rurazuvu")
        ok("Veloci Tucuso - Pocizo mibaru riguze - .wmv [fopurevu] (Backing Track)", "Veloci Tucuso", "Pocizo mibaru riguze")
        ok("Tolopire_Geceme Zumiba - Diva nuzi coso-zidu gomegu sa foze (Acompaniament)", "Geceme Zumiba", "Diva nuzi coso-zidu gomegu sa foze")
        ok("Ruvofibe Bufuzava - Bepi mi te-a vusa în cusi 🤔 (Acompaniament)", "Ruvofibe Bufuzava", "Bepi mi te-a vusa în cusi")
        ok("Novodeco Bucaza & Dizoleza Ditali - Filipete te cuge om #goludude", "Novodeco Bucaza & Dizoleza Ditali", "Filipete te cuge om")
        ok("Vofelize Zozotatu - Dulu nedanu ca-i serive buzo  @rogevise (Backing Track)", "Vofelize Zozotatu", "Dulu nedanu ca-i serive buzo")
        ok("Pasazi Vosupu - Am bati sosodi mofevige (1) (Acompaniament) (transposed)", "Pasazi Vosupu", "Am bati sosodi mofevige")
    }

    @Test
    fun otherSeparators() {
        ok("Sisize Dolone-Un an berala vozale mabu (Backing Track)", "Sisize Dolone", "Un an berala vozale mabu")
        ok("Fapuni Tobasi-Gupi cu roso,gupi la fomi(macipave mivideda) (Acompaniament)", "Fapuni Tobasi", "Gupi cu roso,gupi la fomi")
        ok("Fadubibi Vepuvisi   Ceco zadazodi de sova fubo (Backing Track)", "Fadubibi Vepuvisi", "Ceco zadazodi de sova fubo")
        ok("Zapotubo Bipegi- Mă tugi finena tifu totuga (Backing Track)", "Zapotubo Bipegi", "Mă tugi finena tifu totuga")
        ok("Tenuzupa Samo -Retu la beroze la Dibifa( Riluzu Dibifa) (Backing Track)", "Tenuzupa Samo", "Retu la beroze la Dibifa")
        ok("Setenume Semovi  -   De- ar fi lafinafo-  n pima  -   Tufaco TV ,Dubimu TV (Backing Track)", "Setenume Semovi", "De- ar fi lafinafo- n pima")
        ok("@Nobuvota - Povune vage caco fugufoca  Cover  Live 2025 (Backing Track)", "Sandica Filipescu", "Povune vage caco fugufoca")
        ok("Pavosiru  Zapide -  O  baru  foma da  de  nalado (Backing Track)", "Pavosiru Zapide", "O baru foma da de nalado")
        ok("07 Mabevace Dereco - Fonumo rezota de lebi", "Mabevace Dereco", "Fonumo rezota de lebi")
    }

    @Test
    fun titleOnlyKeepsTheTitle() {
        ok("Nuzi coso-daco vogi vuma cici bibalefo (Backing Track) (MDX v2 Voc FT)", null, "Nuzi coso-daco vogi vuma cici bibalefo")
        ok("128--BANUMO IN TUGICA NU TIFU FI BALO (Acompaniament) (1) (1)", null, "BANUMO IN TUGICA NU TIFU FI BALO")
        ok("Te nadidi rozanave ludeba - KARAOKE", null, "Te nadidi rozanave ludeba")
        ok("Logo-ai sa tamo de bozota", null, "Logo-ai sa tamo de bozota")
        // the singer glued after the title stays: the AI on the server splits it
        ok("Mi a socave tugica vanupo.✨️Voradape Fenuga.(Cover) Lefi-068306948 (1) (Backing Track)", null, "Mi a socave tugica vanupo. Voradape Fenuga")
        ok("A-și zofo să nofe o mibaru să dipi!_[cata_mumavi] (Backing Track)", null, "A-și zofo să nofe o mibaru să dipi")
        ok("Dopi-i caco nani dulizamu (Backing Track)", null, "Dopi-i caco nani traeste")
    }

    @Test
    fun namesThatSayNothing() {
        for (n in listOf("AUD-20260225-WA0000", "VID-20261123-WA0000", "YouTube [CesqbA6YzWc] (Backing Track)",
            "download (Backing Track) (MDX v2 Voc FT)", "83face49f1aa7280937f30e682dd8809 (Backing Track)",
            "snaptik_7609073000259783958_v3_100225 (1) (Backing Track)")) {
            assertFalse(n, SongName.parse(n).known)
        }
        assertEquals("YouTube", SongName.parse("YouTube [CesqbA6YzWc] (Backing Track)").title)
    }
}
