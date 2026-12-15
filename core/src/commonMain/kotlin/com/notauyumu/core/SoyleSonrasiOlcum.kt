package com.notauyumu.core

import com.notauyumu.core.siniflandirici.DiziKapisi
import com.notauyumu.core.siniflandirici.KapiKurali
import com.notauyumu.core.siniflandirici.LojistikKapi
import com.notauyumu.core.siniflandirici.PencerePuanlari
import com.notauyumu.core.siniflandirici.SesTuruSiniflandirici

/**
 * EK3 X2 (K-045): Söyle sonrası ölçümün ayarları. Ürün değeri [X2Ayar.URUN]; testler başka değerle kurar.
 * [lojistik] null ise [LojistikKapi.VARSAYILAN].
 */
data class X2Ayarlari(
    val perdeKaynagi: PerdeKaynagi,
    val kapiAcik: Boolean,
    val kapiKurali: KapiKurali,
    val kapiEsik: Double,
    val lojistik: LojistikKapi? = null,
    /** SwiftF0 sesli sayılma güveni (X2 zinciri; perde ve kapı). Varsayılan [SwiftF0.SESLI_ESIK]. */
    val sesliEsik: Double = SwiftF0.SESLI_ESIK,
    /** K-124: kapının kapattığı kare, çevresindeki yazılı notaları söyleyiş izliyorsa geri gelir ([KapiPartiUyumu]). */
    val partiUyumu: Boolean = false,
    /** K-130: kapıya (yalnız ses türü sınıflandırıcısına) giden ses tepe zarfıyla yükseltilir ([DuzeyDengeleme]). */
    val duzeyDengele: Boolean = false,
) {
    /**
     * Kaydedilen sesten yeniden ölçmek gerekir mi? Varsayılan ayarda (YIN, kapı kapalı) gerekmez: canlı ölçümler aynen
     * kullanılır, davranış X2 öncesiyle aynıdır.
     */
    val yenidenOlcer: Boolean get() = kapiAcik || perdeKaynagi != PerdeKaynagi.YIN
}

/**
 * EK3 X2 (K-045): Söyle sonrası ölçümün TEK ayar yeri (Android ve web aynı değeri okur). Ana oturum ölçüm sonucuna göre
 * değiştirir: kapı ölçütleri tutarsa [KAPI_ACIK] = true, SwiftF0 tutarsa [PERDE_KAYNAGI] = SWIFTF0. Canlı gösterge bu
 * ayardan etkilenmez.
 */
object X2Ayar {
    // K-047 yöntem 4 (04.12.2026): dışarıda tutulan dev tek yarıda bütün X2 ölçütleri tuttu (kuyruk #39/#40;
    // PROGRESS "EK3 X2 yöntem 4"). Kapı ağırlığı kapi-y4-cift.json (korist + bağırma üst üste "yabancı"), kural ve
    // eşikler yalnız çift yarıda seçildi.
    val PERDE_KAYNAGI: PerdeKaynagi = PerdeKaynagi.SWIFTF0
    const val KAPI_ACIK: Boolean = true
    val KAPI_KURALI: KapiKurali = KapiKurali.DIZI
    const val KAPI_ESIK: Double = 2.237
    const val SESLI_ESIK: Double = 0.2

    /** K-124 (14.12.2026): sözlü söyleyişte kapının yanılması parti uyumuyla geri alınır ([KapiPartiUyumu]). */
    const val PARTI_UYUMU: Boolean = true

    /** K-130 (15.12.2026): baştan sona kısık kayıtta kapıya giden ses bütün kayda tek kazançla yükseltilir ([DuzeyDengeleme]). */
    const val DUZEY_DENGELE: Boolean = true

    val URUN: X2Ayarlari = X2Ayarlari(PERDE_KAYNAGI, KAPI_ACIK, KAPI_KURALI, KAPI_ESIK, sesliEsik = SESLI_ESIK, partiUyumu = PARTI_UYUMU,
        duzeyDengele = DUZEY_DENGELE)
}

/**
 * EK3 X2 (K-045): Söyle sonrası analiz zinciri, külliyat ölçümüyle (KulliyatX2Test / KulliyatPuanTest) aynı:
 * [HedefliOlcer] (perde kaynağı [X2Ayarlari.perdeKaynagi], kapı açıksa [DiziKapisi]) → [OktavKarari] → [Scorer].
 * Platformlar yalnız sesi, (kapı açıksa) sınıflandırıcıyı ve (varsa) oktav kanıtını verir: Android ağır işte
 * (`SoyleTuru`, adımlar "x2" = [olc], "oktav" = [oktavla]; K-044 kontrol noktası), web `WebCore.Calisma.soyleSonrasiOlc`.
 * Hedef notaya bakmaz (Y-1): kapının yabancı dediği ölçülmüş kare "değerlendirilemedi" olur (R-3).
 */
object SoyleSonrasiOlcum {
    /** Öbür partilerin "dolu" sayılan harmonik sayısı (insan sesi; canlı akış ve külliyat ölçümüyle aynı). */
    const val CALAN_HARMONIK = 6

    class Sonuc(
        /** Oktav kararından önceki ölçümler. */
        val olcumler: List<PitchSample>,
        /** Puanlanacak ölçümler (oktav kararı uygulanmış; kanıt yoksa [olcumler]). */
        val kareler: List<PitchSample>,
        val oktavSupheli: Int,
        val oktavDuzeltilen: Int,
    )

    class OktavSonucu(val kareler: List<PitchSample>, val supheli: Int, val duzeltilen: Int)

    /**
     * Kaydın ([ses], [sr] Hz) kare kapısı; kapı kapalıysa ya da sınıflandırıcı yoksa (ağırlık yüklenemedi) null.
     * [sw]: kayıt için önceden hesaplanmış SwiftF0 (verilmezse burada hesaplanır).
     */
    fun kapi(ses: FloatArray, sr: Int, siniflandirici: SesTuruSiniflandirici?, ayar: X2Ayarlari = X2Ayar.URUN, sw: SwiftF0Sonuc? = null,
             x5: X5Yontem = X5Ayar.URUN, swiftF0: PerdeKestirici = PerdeKestirici.SWIFTF0): KareKapisi? {
        if (!ayar.kapiAcik || siniflandirici == null) return null
        return kapi(ses, sr, { x, r -> siniflandirici.pencerePuanlari(x, r, ayar.lojistik ?: LojistikKapi.VARSAYILAN) }, ayar, sw, x5, swiftF0)
    }

    /** [puanlayici]: pencere puanları (ürün: mn04 + lojistik; testte sahte puanlayıcı). [swiftF0]: [sw] yoksa kestirici. */
    fun kapi(ses: FloatArray, sr: Int, puanlayici: (FloatArray, Int) -> PencerePuanlari, ayar: X2Ayarlari, sw: SwiftF0Sonuc? = null,
             x5: X5Yontem = X5Ayar.URUN, swiftF0: PerdeKestirici = PerdeKestirici.SWIFTF0): KareKapisi =
        DiziKapisi.olustur(puanlayici(if (ayar.duzeyDengele) DuzeyDengeleme.uygula(ses, sr) else ses, sr),
            (sw ?: swiftF0.kestir(ses, sr)).sesliEsikle(ayar.sesliEsik), ayar.kapiKurali, ayar.kapiEsik, ifade = x5.f)

    /**
     * Ölçüm adımı: kayıttan [HedefliOlcer] (ayardaki perde kaynağı ve kapıyla). [arkaPlan]: hedefli kararda arka plan
     * sayılan notalar (canlı akıştaki gibi `AltParti.arkaPlanNotalari`). [baslangicSn]: ilk örneğin eser zamanı;
     * [eserZamani] verilirse örnek sırası → eser zamanı ondan (çalma hızı %100 değilse).
     * [puanlayici] verilirse [siniflandirici] yerine o kullanılır (test).
     */
    fun olc(
        ses: FloatArray, sr: Int, parti: VoiceLine, arkaPlan: List<Note>, baslangicSn: Double = 0.0,
        siniflandirici: SesTuruSiniflandirici? = null, ayar: X2Ayarlari = X2Ayar.URUN,
        eserZamani: ((Double) -> Double)? = null,
        puanlayici: ((FloatArray, Int) -> PencerePuanlari)? = null,
        /** X5.2 yöntemleri ([X5Ayar.URUN]); burada (a) SwiftF0 16 ms ızgarası + nota başı bükümü ([X5Sinir]) ve (f) ifade düzeyinde kapı. */
        x5: X5Yontem = X5Ayar.URUN,
        /** K-065 bas aralığı çapraz doğrulaması ([HedefliOlcer.basCaprazKare]; null: kapalı, ürün varsayılanı). */
        basCapraz: Double? = null,
        /** Bas üç yöntem 1–2 ([BasAyar]; varsayılan kapalı, ürün değişmez). Yalnız eski ızgara yolunda. */
        bas: BasAyar = BasAyar.KAPALI,
        /** SwiftF0 kestiricisi (ürün [PerdeKestirici.SWIFTF0]; ölçüm testleri önbellekli sarmalayıcı verir, çıktı bit bit aynı). */
        swiftF0: PerdeKestirici = PerdeKestirici.SWIFTF0,
        /**
         * K-082 M (varsayılan kapalı: null, bit bit eski): kör perde SwiftF0'ın kare başına adaylarından, hedefe bakmadan
         * süreklilikle seçilir ([CokAday]). [adaylar]: önceden hesaplanmış adaylar (ölçüm önbelleği; null: burada hesaplanır).
         * [ekAday]: SwiftF0 kare indisi → ek adaylar (MIDI, puan), ör. Basic Pitch ([CokAdayAyar.basicPitch]).
         */
        cokAday: CokAdayAyar? = null,
        adaylar: SwiftF0Adaylar? = null,
        ekAday: ((Int) -> List<Pair<Double, Double>>)? = null,
        iz: ((PitchSample, HedefliYol) -> Unit)? = null,
    ): List<PitchSample> {
        val kapiGerek = ayar.kapiAcik && (puanlayici != null || siniflandirici != null)
        val sw = if (ayar.perdeKaynagi == PerdeKaynagi.SWIFTF0 || kapiGerek || x5.a || x5.p) swiftF0.kestir(ses, sr).sesliEsikle(ayar.sesliEsik) else null
        val kapi = when {
            !kapiGerek -> null
            puanlayici != null -> kapi(ses, sr, puanlayici, ayar, sw, x5, swiftF0)
            else -> kapi(ses, sr, siniflandirici, ayar, sw, x5, swiftF0)
        }
        if (x5.p && sw != null) {
            // X5 aile 1 (p): X4 (A) nota başları ölçümlerle aynı eser zamanına çevrilip ölçümlere işlenir (perde aynen)
            val tepe = X5Sinir.tepeler(ses, sr, sw)
            val ez: (Double) -> Double = if (x5.a) X5Sinir.eserZamani(ses, sr, parti, sw, baslangicSn, eserZamani, tepe)
                else eserZamani ?: { o -> o / sr + baslangicSn }
            val o = if (x5.a) HedefliOlcer(sr, parti, arkaPlan, baslangicSn, CALAN_HARMONIK, PerdeKaynagi.SWIFTF0, kapi, ez, sw, swiftIzgara = true).olc(ses, iz)
                else HedefliOlcer(sr, parti, arkaPlan, baslangicSn, CALAN_HARMONIK, ayar.perdeKaynagi, kapi, eserZamani, sw).olc(ses, iz)
            return X5NotaDuzeyi.isaretle(o, DoubleArray(tepe.first.size) { ez(tepe.first[it] * sr) }.also { it.sort() })
        }
        if (x5.a && sw != null) {
            // X5.2 (a): zaman yalnız sesten (nota başı) bükülür; perde SwiftF0 karelerinde, hedefe bakılmadan
            val ez = X5Sinir.eserZamani(ses, sr, parti, sw, baslangicSn, eserZamani)
            val o = HedefliOlcer(sr, parti, arkaPlan, baslangicSn, CALAN_HARMONIK, PerdeKaynagi.SWIFTF0, kapi, ez, sw, swiftIzgara = true).olc(ses, iz)
            return if (x5.s) X5Spektral.uygula(o, ses, sr, parti.notes, ez, x5.sAyar) else o
        }
        val korIz = if (cokAday != null && sw != null && ayar.perdeKaynagi == PerdeKaynagi.SWIFTF0)
            CokAday.sec(sw, adaylar ?: SwiftF0.detectAdayli(ses, sr, CokAday.K).second, cokAday, ekAday) else null
        val o = HedefliOlcer(sr, parti, arkaPlan, baslangicSn, CALAN_HARMONIK, ayar.perdeKaynagi, kapi, eserZamani,
            sw ?: if (basCapraz != null) swiftF0.kestir(ses, sr).sesliEsikle(ayar.sesliEsik) else null, basCapraz = basCapraz, bas = bas,
            korIz = korIz).olc(ses, iz).let { if (ayar.partiUyumu && kapi != null) KapiPartiUyumu.uygula(it, parti.notes) else it }
        // X5 aile 4 (s): hızlı notada tek spektral kestirim (hedefsiz; [X5Spektral])
        return if (x5.s) X5Spektral.uygula(o, ses, sr, parti.notes, eserZamani ?: { s -> s / sr + baslangicSn }, x5.sAyar) else o
    }

    /** [ZamanliSes] (canlı oturumun sesi, 16 bit, eser zamanı çapalı) için [olc]. */
    fun olc(ses: ZamanliSes, parti: VoiceLine, arkaPlan: List<Note>, siniflandirici: SesTuruSiniflandirici? = null, ayar: X2Ayarlari = X2Ayar.URUN,
            puanlayici: ((FloatArray, Int) -> PencerePuanlari)? = null, swiftF0: PerdeKestirici = PerdeKestirici.SWIFTF0): List<PitchSample> {
        val s = ses.tumu()
        val x = FloatArray(s.size) { s[it] / 32767f }
        return olc(x, ses.sr, parti, arkaPlan, ses.baslangicSn, siniflandirici, ayar, eserZamani = ses::zaman, puanlayici = puanlayici, swiftF0 = swiftF0)
    }

    /**
     * Oktav adımı: [OktavKarari] ([kanit] yoksa ölçümler olduğu gibi). [obur]: hedef partinin dışındaki ses partileri.
     * Kör oktav adımı ürün ayarıyla ([OktavKarari.URUN_KOR_OKTAV], [OktavKarari.URUN_KOR_EN_AZ_KARE]; K-069, #65).
     * X5 aile 5 ([X5Yontem.t]; [ses] verilirse): oktav kararından sonra hızlı notada perde sınıfı spektral kestirimden
     * ([X5SinifOktav]); [ez] örnek sırası → eser zamanı (ölçümle aynı eşleme).
     */
    fun oktavla(olcumler: List<PitchSample>, parti: VoiceLine, obur: List<Note>, kanit: ((Double, Double) -> OktavKarari.NotaKaniti?)?,
                x5: X5Yontem = X5Ayar.URUN, ses: FloatArray? = null, sr: Int = 0, ez: ((Double) -> Double)? = null,
                tAyar: X5SinifOktav.Ayar = X5SinifOktav.VARSAYILAN,
                /** Bas üç yöntem 3 ([OktavKarari.korSinif]; varsayılan kapalı, ürün değişmez). */
                korSinif: BasAyar.KorSinif = BasAyar.KorSinif.KAPALI,
                /** K-082 O ([OktavAyar]; varsayılan kapalı, ürün değişmez). */
                oktavAyar: OktavAyar = OktavAyar.URUN,
                /** K-082 O2: eser zamanındaki karenin kestirici güveni ([OktavAyar.guvenIslevi]); null: O2 çalışmaz. */
                guven: ((Double) -> Double?)? = null): OktavSonucu {
        if (kanit == null) return OktavSonucu(olcumler, 0, 0)
        val k = OktavKarari(parti, obur, kanit, korSinif = korSinif, oktavAyar = oktavAyar, guven = guven)
        val d = k.duzelt(olcumler)
        if (x5.t && ses != null && ez != null) {
            // X5 aile 5 (t): oktav ürünün kararından (ya da kör oktavdan), perde sınıfı spektral kestirimden
            val sirali = d.indices.sortedBy { d[it].timeSec }
            val ds = sirali.map { d[it] }
            val bv = if (tAyar.kor) OktavKarari(parti, obur, kanit, korOktav = true, korEnAzKare = X5SinifOktav.KOR_EN_AZ_KARE).duzelt(olcumler).let { b -> sirali.map { b[it] } } else ds
            return OktavSonucu(X5SinifOktav.uygula(ds, ses, sr, parti.notes, ez, tAyar, bv), k.supheli, k.duzeltilen)
        }
        return OktavSonucu(d, k.supheli, k.duzeltilen)
    }

    /** Bütün zincir (ölçüm + oktav); puan [puanla] ile. */
    fun zincir(
        ses: FloatArray, sr: Int, parti: VoiceLine, arkaPlan: List<Note>, obur: List<Note>, baslangicSn: Double = 0.0,
        siniflandirici: SesTuruSiniflandirici? = null, ayar: X2Ayarlari = X2Ayar.URUN,
        kanit: ((Double, Double) -> OktavKarari.NotaKaniti?)? = null,
        eserZamani: ((Double) -> Double)? = null,
        puanlayici: ((FloatArray, Int) -> PencerePuanlari)? = null,
        swiftF0: PerdeKestirici = PerdeKestirici.SWIFTF0,
    ): Sonuc {
        val o = olc(ses, sr, parti, arkaPlan, baslangicSn, siniflandirici, ayar, eserZamani, puanlayici, swiftF0 = swiftF0)
        val k = oktavla(o, parti, obur, kanit)
        return Sonuc(o, k.kareler, k.supheli, k.duzeltilen)
    }

    /** Puan: ölçümler zamana göre sıralanıp [Scorer.evaluate]. */
    fun puanla(parti: VoiceLine, olculer: List<Measure>, kareler: List<PitchSample>, ayarlar: ScoringSettings, bas: Double, bit: Double): PerformanceReport =
        Scorer.evaluate(parti, olculer, kareler.sortedBy { it.timeSec }, ayarlar, bas, bit)
}
