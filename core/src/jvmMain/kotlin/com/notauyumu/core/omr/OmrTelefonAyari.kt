package com.notauyumu.core.omr

/**
 * K-099 (v6): telefonda nota okumanın ölçülmüş ayarı. K-098'de yeni dış kümede tutan yol: porte bulma yedekleri P3
 * (K-097) ve Tesseract'sız tempo işareti okuma R3Y (K-095; yalnız kendi rakam ve sözcük tanıyıcısı, yazı okuyucu yok,
 * K-019 ile uyumlu). Ayarlar NotaOkumaKulliyatTest'in NOTA_PORTE=P3, NOTA_TEMPO=R3Y koşusuyla birebir aynıdır
 * (OmrTelefonAyariTest denetler). Çekirdekte bayraklar varsayılan kapalı kalır; yalnız uygulama [ac] çağırır.
 */
object OmrTelefonAyari {
    /** Tesseract'sız yol: yazı okuyucu hiçbir şey döndürmez, tempo işaretlerini yalnız [TempoRakamTanici] okur. */
    val BOS_METIN = FormIsaretBulucu.MetinOkuyucu { emptyList() }

    fun ac() {
        StaffFinder.yedekKoyulastirma = true
        StaffFinder.yedekEgim = true
        StaffFinder.yedekSistemEgim = true
        // K-100 (S2): tutarsız gruplamada düzeltilmiş sol baş + perspektif eğimi
        StaffFinder.sistemSolBas = true
        StaffFinder.sistemPerspektif = true
        TempoIsaretOkuyucu.bitisikSayi = false
        TempoIsaretOkuyucu.egimBant = true
        TempoIsaretOkuyucu.ikiBant = true
        TempoIsaretOkuyucu.rakamTanici = true
        TempoIsaretOkuyucu.sozcukSablon = true
        TempoIsaretOkuyucu.satirMetin = null
        TempoIsaretOkuyucu.genisBolge = false
        TempoIsaretOkuyucu.genisSayfaBasi = false
        TempoRakamTanici.notaBagimsizBas = false
        TempoRakamTanici.bulanikSigma = listOf(0.0, 1.0, 1.8)
        TempoRakamTanici.esikEsit = 0.65
        TempoRakamTanici.esikRakam = 0.65
        TempoRakamTanici.esikUcuncu = 0.7
        TempoRakamTanici.olcekler = listOf(1.0)
    }

    /** Çekirdeğin varsayılanlarına döner (bütün bayraklar kapalı; testler arasında durum sızmasın). */
    fun kapat() {
        StaffFinder.yedekKoyulastirma = false
        StaffFinder.yedekEgim = false
        StaffFinder.yedekSistemEgim = false
        StaffFinder.sistemSolBas = false
        StaffFinder.sistemPerspektif = false
        TempoIsaretOkuyucu.bitisikSayi = false
        TempoIsaretOkuyucu.egimBant = false
        TempoIsaretOkuyucu.ikiBant = false
        TempoIsaretOkuyucu.rakamTanici = false
        TempoIsaretOkuyucu.sozcukSablon = false
        TempoIsaretOkuyucu.satirMetin = null
        TempoIsaretOkuyucu.genisBolge = false
        TempoIsaretOkuyucu.genisSayfaBasi = false
        TempoRakamTanici.notaBagimsizBas = false
        TempoRakamTanici.bulanikSigma = listOf(0.0)
        TempoRakamTanici.esikEsit = 0.55
        TempoRakamTanici.esikRakam = 0.55
        TempoRakamTanici.esikUcuncu = 0.65
        TempoRakamTanici.olcekler = listOf(1.0)
    }
}
