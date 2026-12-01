package com.notauyumu.core

/**
 * Form düzenleyici (Görev 3 A.3): kullanıcı okunan formu ölçü ölçü düzeltir. Her işlem yeni bir [Form] döner ve
 * kaynağı [Form.KAYNAK_KULLANICI] olur. [denetle] kaydetmeden önce tutarsızlıkları bulur; metinleri arayüz kendi
 * kaynağından ([SorunTuru] → metin) kurar.
 */
object FormDuzenleyici {
    /** Bir ölçüye konabilen işaretler (dolap ayrıca, numarasıyla: [dolap]). */
    enum class Isaret { TEKRAR_BAS, TEKRAR_SON, SEGNO, CODA, CODAYA_GIT, DS, DC, FINE }

    enum class SorunTuru {
        /** İşaret eserde olmayan bir ölçüde. */
        OLCU_DISI,
        /** Tekrar başından sonra (bir sonraki tekrar başından önce) tekrar sonu yok. */
        TEKRAR_SONU_YOK,
        /** Dolabın bulunduğu ya da hemen önündeki ölçüde tekrar sonu yok. */
        DOLAP_TEKRARSIZ,
        DS_SEGNOSUZ,
        DS_VE_DC,
        CODAYA_GIT_CODASIZ,
        /** Coda, "Coda'ya git" ölçüsünden önce ya da aynı ölçüde. */
        CODA_ONCE,
        /** "Coda'ya git" ya da Fine var ama D.S./D.C. yok: bu işaretler yalnız geri dönüşte geçerli. */
        DONUS_YOK,
        /** Segno, D.S.'den sonra. */
        SEGNO_SONRA,
    }

    /** [olcu]: sorunun gösterileceği ölçü (1 tabanlı sıra). */
    data class Sorun(val tur: SorunTuru, val olcu: Int)

    fun var_(f: Form, isaret: Isaret, olcu: Int): Boolean = when (isaret) {
        Isaret.TEKRAR_BAS -> olcu in f.tekrarBas
        Isaret.TEKRAR_SON -> olcu in f.tekrarSon
        Isaret.SEGNO -> f.segno == olcu
        Isaret.CODA -> f.coda == olcu
        Isaret.CODAYA_GIT -> f.codayaGit == olcu
        Isaret.DS -> f.dsOlcu == olcu
        Isaret.DC -> f.dcOlcu == olcu
        Isaret.FINE -> f.fine == olcu
    }

    /**
     * İşareti [olcu]'ya koyar ([acik]) ya da kaldırır. Segno, Coda, "Coda'ya git", D.S., D.C. ve Fine eserde bir kez
     * bulunur: başka ölçüye konunca eskisi kalkar.
     */
    fun ayarla(f: Form, isaret: Isaret, olcu: Int, acik: Boolean): Form {
        fun tek(eski: Int?): Int? = if (acik) olcu else if (eski == olcu) null else eski
        val g = when (isaret) {
            Isaret.TEKRAR_BAS -> f.copy(tekrarBas = if (acik) f.tekrarBas + olcu else f.tekrarBas - olcu)
            Isaret.TEKRAR_SON -> f.copy(tekrarSon = if (acik) f.tekrarSon + olcu else f.tekrarSon - olcu)
            Isaret.SEGNO -> f.copy(segno = tek(f.segno))
            Isaret.CODA -> f.copy(coda = tek(f.coda))
            Isaret.CODAYA_GIT -> f.copy(codayaGit = tek(f.codayaGit))
            Isaret.DS -> f.copy(dsOlcu = tek(f.dsOlcu))
            Isaret.DC -> f.copy(dcOlcu = tek(f.dcOlcu))
            Isaret.FINE -> f.copy(fine = tek(f.fine))
        }
        return g.copy(kaynak = Form.KAYNAK_KULLANICI)
    }

    /** [olcu]'yu [no]. dolap yapar; [no] null ise ölçü dolap olmaktan çıkar. */
    fun dolap(f: Form, olcu: Int, no: Int?): Form =
        f.copy(dolaplar = if (no == null) f.dolaplar - olcu else f.dolaplar + (olcu to no), kaynak = Form.KAYNAK_KULLANICI)

    /** D.S./D.C. sonrası tekrarlar alınsın mı; null: seçim yok (baskı kuralı). */
    fun donusteTekrar(f: Form, deger: Boolean?): Form = f.copy(donusteTekrar = deger, kaynak = Form.KAYNAK_KULLANICI)

    /** Formun çalınma sırası (ölçü sıraları); kullanıcının dönüş seçimi uygulanır. */
    fun calmaSirasi(f: Form, olcuSayisi: Int): List<Int> = f.ac(olcuSayisi, f.donusteTekrar ?: false)

    /** Ölçü yolunu aralıklar hâlinde yazar: [1,2,3,1,2,4,5] → "1–3, 1–2, 4–5" (etiketlerle). */
    fun yolMetni(sira: List<Int>, etiketler: List<String>): String {
        fun e(i: Int) = etiketler.getOrNull(i - 1) ?: "$i"
        val parcalar = ArrayList<String>()
        var i = 0
        while (i < sira.size) {
            var j = i
            while (j + 1 < sira.size && sira[j + 1] == sira[j] + 1) j++
            parcalar += if (i == j) e(sira[i]) else "${e(sira[i])}–${e(sira[j])}"
            i = j + 1
        }
        return parcalar.joinToString(", ")
    }

    /** Formdaki tutarsızlıklar; boş liste: form kaydedilebilir. */
    fun denetle(f: Form, olcuSayisi: Int): List<Sorun> {
        val out = ArrayList<Sorun>()
        val hepsi = f.tekrarBas + f.tekrarSon + f.dolaplar.keys + listOfNotNull(f.segno, f.coda, f.codayaGit, f.dsOlcu, f.dcOlcu, f.fine)
        hepsi.filter { it !in 1..olcuSayisi }.sorted().distinct().forEach { out += Sorun(SorunTuru.OLCU_DISI, it) }
        for (b in f.tekrarBas.sorted()) {
            val son = f.tekrarSon.filter { it >= b }.minOrNull()
            if (son == null || f.tekrarBas.any { it in (b + 1)..son }) out += Sorun(SorunTuru.TEKRAR_SONU_YOK, b)
        }
        // Dolap grupları: ardışık dolap ölçüleri; grubun içinde ya da hemen önünde tekrar sonu olmalı
        val dolapOlculeri = f.dolaplar.keys.sorted()
        var k = 0
        while (k < dolapOlculeri.size) {
            var son = k
            while (son + 1 < dolapOlculeri.size && dolapOlculeri[son + 1] == dolapOlculeri[son] + 1) son++
            val a = dolapOlculeri[k]; val b = dolapOlculeri[son]
            if (f.tekrarSon.none { it in (a - 1)..b }) out += Sorun(SorunTuru.DOLAP_TEKRARSIZ, a)
            k = son + 1
        }
        val ds = f.dsOlcu
        if (ds != null && f.segno == null) out += Sorun(SorunTuru.DS_SEGNOSUZ, ds)
        if (ds != null && f.dcOlcu != null) out += Sorun(SorunTuru.DS_VE_DC, f.dcOlcu)
        val segno = f.segno
        if (ds != null && segno != null && segno > ds) out += Sorun(SorunTuru.SEGNO_SONRA, segno)
        val git = f.codayaGit
        if (git != null && f.coda == null) out += Sorun(SorunTuru.CODAYA_GIT_CODASIZ, git)
        if (git != null && f.coda != null && f.coda <= git) out += Sorun(SorunTuru.CODA_ONCE, f.coda)
        if (ds == null && f.dcOlcu == null) listOfNotNull(git, f.fine).sorted().distinct().forEach { out += Sorun(SorunTuru.DONUS_YOK, it) }
        return out
    }
}
