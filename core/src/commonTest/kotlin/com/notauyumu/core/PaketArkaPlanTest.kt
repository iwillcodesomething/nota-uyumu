package com.notauyumu.core

import com.notauyumu.core.paket.KoroPaketi
import com.notauyumu.core.paket.PaketEser
import com.notauyumu.core.paket.PaketManifest
import com.notauyumu.core.paket.PaketSes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Görev 7 §6.2: arka plan oranı pakete yazılır ve okunur; değer yoksa manifest eskisiyle aynı. */
class PaketArkaPlanTest {
    private fun manifest(oran: Double?) = PaketManifest("P", listOf(PaketEser("e", "E", null, 90.0, listOf("Bas"), "e/nota.json", null,
        listOf(PaketSes("e/ses-1.m4a", "audio/mp4", "Bas kaydı", "b", PaketSes.ROLE_BACKING, 0.0, oran)))))

    @Test
    fun gidisDonus() {
        val metin = KoroPaketi.encodeManifest(manifest(0.4321))
        assertTrue("\"arkaPlan\":0.432" in metin)
        assertEquals(0.432, KoroPaketi.decodeManifest(metin).pieces[0].audio[0].arkaPlanOrani)
    }

    @Test
    fun degerYoksaAlanYazilmaz() {
        val metin = KoroPaketi.encodeManifest(manifest(null))
        assertFalse("arkaPlan" in metin)
        assertNull(KoroPaketi.decodeManifest(metin).pieces[0].audio[0].arkaPlanOrani)
        // Eski okuyucunun gördüğü alanlar değişmedi
        assertTrue(metin.endsWith("\"kayma\":0}],\"sayfalar\":[]}]}"), metin)
    }
}
