package com.notauyumu.core.kontrol

/*
 * v5 F5: Kontrol geçmişi hesapları (Android ve web aynı kuralı kullanır; bu dosya `KontrolSonucu` sözleşmesini DEĞİŞTİRMEZ,
 * yalnız okur). R-3: gri (değerlendirilemedi) hiçbir zaman hatalı sayılmaz; doğru oranı yanında değerlendirilemeyen oranı
 * her zaman ayrı verilir. Eşlik nedeniyle güvenilmeyen kayıtta puan yoktur (K-051).
 */

/** Geçmişte saklanan bir kontrol: kimlik, tarih (ms) ve sonucu. */
class GecmisKaydi(val id: String, val tarih: Long, val sonuc: KontrolSonucu)

/** Bir ölçü aralığındaki ölçümün sayıları. [dogruOrani] değerlendirilenler içindedir; yoksa null (puan yok). */
class BolumOlcusu(val dogru: Int, val hatali: Int, val gri: Int, val hataSayisi: Int, val puanYok: Boolean = false) {
    val toplam get() = dogru + hatali + gri
    val dogruOrani: Double? get() = if (puanYok || dogru + hatali == 0) null else dogru.toDouble() / (dogru + hatali)
    val degerlendirilemeyenOrani: Double get() = if (toplam == 0) 0.0 else gri.toDouble() / toplam
}

/** Zaman çizgisindeki bir kontrol. */
class GecmisNoktasi(val id: String, val tarih: Long, val olcuBas: Int, val olcuSon: Int, val olcu: BolumOlcusu)

/** Bölüm ilerlemesinde bir kontrolün o bölümdeki ölçümü. */
class BolumNoktasi(val id: String, val tarih: Long, val olcu: BolumOlcusu)

object KontrolGecmisi {
    /** Aynı eser (ve verilirse aynı parti) kontrolleri, eskiden yeniye. */
    fun ayniEser(liste: List<GecmisKaydi>, eserId: String, parti: String? = null): List<GecmisKaydi> =
        liste.filter { it.sonuc.eserId == eserId && (parti == null || it.sonuc.parti == parti) }.sortedBy { it.tarih }

    /** [aralik] içindeki notaların sayıları. Aralığa hiç nota düşmüyorsa null (o kayıt bu bölümü kapsamıyor). */
    fun bolum(s: KontrolSonucu, aralik: IntRange): BolumOlcusu? {
        val n = s.notalar.filter { it.olcu in aralik }
        if (n.isEmpty()) return null
        val hata = s.hatalar.count { it.olcuBas <= aralik.last && it.olcuSon >= aralik.first }
        if (s.eslikNedeniyleGuvenilmez) return BolumOlcusu(0, 0, n.size, hata, puanYok = true)
        return BolumOlcusu(
            dogru = n.count { it.durum == NotaDurumu.DOGRU }, hatali = n.count { it.durum == NotaDurumu.HATALI },
            gri = n.count { it.durum == NotaDurumu.DEGERLENDIRILEMEDI }, hataSayisi = hata,
        )
    }

    /** Kaydın kapsadığı ölçü aralığı (yer bulunduysa). */
    fun kapsam(s: KontrolSonucu): IntRange? = (s.yer as? YerSonucu.Bulundu)?.let { it.olcuBas..it.olcuSon }

    /** Eserin zaman çizgisi: her kontrolün kendi kapsadığı bölümdeki ölçümü. Yer bulunamayan kayıt çizgiye girmez. */
    fun noktalar(liste: List<GecmisKaydi>, eserId: String, parti: String? = null): List<GecmisNoktasi> =
        ayniEser(liste, eserId, parti).mapNotNull { k ->
            val a = kapsam(k.sonuc) ?: return@mapNotNull null
            val o = bolum(k.sonuc, a) ?: return@mapNotNull null
            GecmisNoktasi(k.id, k.tarih, a.first, a.last, o)
        }

    /** Verilen bölümü kapsayan (en az bir notası o bölümde olan) kontroller, eskiden yeniye: bölüm bazında ilerleme. */
    fun bolumIlerlemesi(liste: List<GecmisKaydi>, eserId: String, parti: String, aralik: IntRange): List<BolumNoktasi> =
        ayniEser(liste, eserId, parti).mapNotNull { k -> bolum(k.sonuc, aralik)?.let { BolumNoktasi(k.id, k.tarih, it) } }

    /**
     * Hatalı ölçülerin bitişik öbekleri (örn. 3, 4, 5 ve 9 → 3..5, 9..9), ölçü sırasıyla. Gri notalar hatalı sayılmaz.
     * Eşlik nedeniyle güvenilmeyen sonuçta öbek yoktur.
     */
    fun hataliAraliklar(s: KontrolSonucu): List<IntRange> {
        if (s.eslikNedeniyleGuvenilmez) return emptyList()
        val olcular = mutableSetOf<Int>()
        s.hatalarAcik().forEach { h -> for (o in h.olcuBas..h.olcuSon.coerceAtLeast(h.olcuBas)) olcular += o }
        s.notalar.filter { it.durum == NotaDurumu.HATALI }.forEach { olcular += it.olcu }
        val sonuc = ArrayList<IntRange>()
        var bas = -1; var onceki = -1
        for (o in olcular.sorted()) {
            if (bas < 0) bas = o else if (o != onceki + 1) { sonuc += bas..onceki; bas = o }
            onceki = o
        }
        if (bas >= 0) sonuc += bas..onceki
        return sonuc
    }

    /** "Bu bölümü çalış" öntanımı: içinde en çok hata olan öbek (eşitlikte erken olan); hata yoksa null. */
    fun enHataliAralik(s: KontrolSonucu): IntRange? = hataliAraliklar(s).maxByOrNull { r ->
        s.hatalar.count { it.olcuBas <= r.last && it.olcuSon >= r.first } + s.notalar.count { it.durum == NotaDurumu.HATALI && it.olcu in r }
    }

    /** Seçilen ölçülerin (çoklu seçim) kapsadığı tek aralık; boş seçimde null. */
    fun secimAraligi(olcular: Collection<Int>): IntRange? = if (olcular.isEmpty()) null else olcular.min()..olcular.max()
}
