package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Görev 6 T1/T2: oktav kararını ikinci, bağımsız bir tahminciye (Basic Pitch nota olasılıkları) verir.
 *
 * YIN arka planlı kayıtta bazen şarkıcının bir ya da iki oktav altını/üstünü ölçer; gerçek oktav hatasını yakalamak
 * için tutulan "oktav kabulü" ([YIN_KABUL_CENT], [HedefliAkis]) bu yanlış ölçümü geçirir. Burada yalnız oktav şüphesi
 * olan notalarda (ölçümlerin en az [supheOrani] kadarı hedefin bir/iki oktavında) Basic Pitch'e bakılır:
 * - Basic Pitch hedef perdede güçlü kanıt veriyorsa (≥ [esik] ve YIN'in gösterdiği oktavdakinden güçlü) YIN'in oktav
 *   kaymış ölçümleri hedef oktava düzeltilir.
 * - Aksi hâlde ölçüm olduğu gibi kalır: YIN ve Basic Pitch ikisi de alt oktavı gösteriyorsa ya da hedefte kanıt yoksa
 *   oktav hatası puanlamada hata sayılır (K-018).
 * Notadan bilinen öbür partilerin o andaki perdeleri kanıttan çıkarılır (o perdenin o karesi sayılmaz).
 *
 * [kanit]: [t0, t1) aralığındaki sesin Basic Pitch nota olasılıkları (null: hesaplanamadı). Sonuç hesabında çağrılır,
 * canlı göstergede değil.
 */
class OktavKarari(
    private val parti: VoiceLine,
    obur: List<Note>,
    private val kanit: (t0: Double, t1: Double) -> NotaKaniti?,
    val esik: Double = 0.3,
    val supheOrani: Double = 0.25,
    /** Tanı: şüpheli nota, YIN'in oktavı, hedef ve o oktavdaki Basic Pitch kanıtı. */
    private val tani: ((Note, Int, Double, Double) -> Unit)? = null,
    val sinirDenetimi: Boolean = true,
    /** Tanı: sınır denetimindeki nota, merkez sapması (cent), hedef ve komşu yarım sesteki Basic Pitch kanıtı. */
    private val sinirTani: ((Note, Double, Double, Double) -> Unit)? = null,
    /**
     * Görev 7 A2 (tur 2): kör oktav kararı ([korDuzelt]). Hedef notaya bakmaz: notanın penceresindeki
     * ölçümler iki oktava bölünmüşse (ortanca kümesi ve en az [korEnAzKare] kare bir/iki oktav ötede) hangisinin
     * gerçek olduğunu Basic Pitch'in bu iki perdedeki kanıtı söyler; öbür oktav [korOran] kat güçlüyse bütün kareler o
     * oktava taşınır. [korEnAzKare] = 0: bölünme aranmaz, her notada ortancanın bir oktav altı ve üstü de sorulur.
     * Varsayılan ürün ayarı (K-069): [URUN_KOR_OKTAV], [URUN_KOR_EN_AZ_KARE] (#65'te ölçülen yapılandırma).
     */
    val korOktav: Boolean = URUN_KOR_OKTAV,
    val korOran: Double = 2.0,
    val korEnAzKare: Int = URUN_KOR_EN_AZ_KARE,
    /**
     * Bas üç yöntem, yöntem 3 (ön-kayıt bas-uc-yontem-onkayit.md; varsayılan kapalı): kör oktav adımı bas aralığındaki
     * notada ([BasAraligi.kapsamda]; ortanca ölçüm < Sol3, yazılı < Sol3 ya da bas partisi) oktav değiştirmediyse ±1902 c
     * ([BasAyar.KorSinif.BESLI]) ve ayrıca ±1 yarım ses ([BasAyar.KorSinif.HEPSI]) adaylarını da Basic Pitch'e sorar.
     */
    val korSinif: BasAyar.KorSinif = BasAyar.KorSinif.KAPALI,
    /** K-082 O ([OktavAyar]; ön-kayıt k082-O-onkayit.md). Düzenek varsayılanı kapalı; ürün yolu [SoyleSonrasiOlcum.oktavla] [OktavAyar.URUN] geçer (K-087: URUN = KAPALI). */
    val oktavAyar: OktavAyar = OktavAyar.KAPALI,
    /** K-082 O2: eser zamanındaki karenin kestirici (SwiftF0) güveni ([OktavAyar.guvenIslevi]); null: O2 çalışmaz. */
    private val guven: ((Double) -> Double?)? = null,
) {
    private val partiBas = BasAraligi.basPartisi(parti)
    /** [zaman] her karenin eser zamanı (sn); [olasilik] kare × 88 perde (MIDI 21–108). */
    class NotaKaniti(val zaman: DoubleArray, val olasilik: Array<FloatArray>)

    private val oburSirali = obur.sortedBy { it.startSec }

    /** Son [duzelt] çağrısının sayıları: şüpheli nota, Basic Pitch'e bakılan, düzeltilen. */
    var supheli = 0; private set
    var bakilan = 0; private set
    var duzeltilen = 0; private set

    /** K-082 O: O2'de perdesi silinen kare ve nota sayısı; O3'te çelişki nedeniyle gri olan nota sayısı (son [duzelt]). */
    var cogunlukKare = 0; private set
    var cogunlukNota = 0; private set
    var korCeliski = 0; private set

    /**
     * K-082 O2 (nota içi güven ağırlıklı çoğunluk; [OktavAyar.cogunluk]). Yazılı perde kullanılmaz: notanın yazılı ZAMAN
     * aralığındaki sesli, güvenilir karelerin güven ağırlıklı ortancası çoğunluk kümesinin merkezidir; ondan
     * ≥ [OktavAyar.cogunlukCent] uzak kareler azınlıktır. Azınlığın toplam güveni çoğunluğunkinin [OktavAyar.cogunluk] katını
     * aşmıyorsa (ve varsa ortalama güveni ≤ [OktavAyar.cogunlukGuven]) azınlık karelerinin perdesi silinir ("ses yok").
     * Notanın tamamı başka oktavdaysa tek küme vardır, hiçbir şey silinmez (R-2).
     */
    private fun cogunluk(ornekler: List<PitchSample>): List<PitchSample> {
        cogunlukKare = 0; cogunlukNota = 0
        val oran = oktavAyar.cogunluk ?: return ornekler
        val g = guven ?: return ornekler
        val out = ornekler.toMutableList()
        val sirali = ornekler.indices.sortedBy { ornekler[it].timeSec }
        for (n in parti.notes) {
            val ic = sirali.filter { val s = ornekler[it]; s.timeSec >= n.startSec && s.timeSec < n.endSec && s.midi != null && s.guvenilir }
            if (ic.size < 3) continue
            val w = DoubleArray(ic.size) { g(ornekler[ic[it]].timeSec) ?: Double.NaN }
            if (w.any { it.isNaN() }) continue
            // güven ağırlıklı ortanca
            val sira = ic.indices.sortedBy { ornekler[ic[it]].midi!! }
            val yari = w.sum() / 2
            var top = 0.0; var merkez = ornekler[ic[sira.last()]].midi!!
            for (j in sira) { top += w[j]; if (top >= yari) { merkez = ornekler[ic[j]].midi!!; break } }
            var wUzak = 0.0; var wYakin = 0.0; var nUzak = 0
            for (j in ic.indices) if (abs(ornekler[ic[j]].midi!! - merkez) * 100 >= oktavAyar.cogunlukCent) { wUzak += w[j]; nUzak++ } else wYakin += w[j]
            if (nUzak == 0 || wUzak > oran * wYakin) continue
            if (oktavAyar.cogunlukGuven != null && wUzak / nUzak > oktavAyar.cogunlukGuven) continue
            cogunlukNota++
            for (j in ic.indices) if (abs(ornekler[ic[j]].midi!! - merkez) * 100 >= oktavAyar.cogunlukCent) { out[ic[j]] = ornekler[ic[j]].copy(midi = null); cogunlukKare++ }
        }
        return out
    }

    fun duzelt(olcumler: List<PitchSample>): List<PitchSample> {
        supheli = 0; bakilan = 0; duzeltilen = 0
        val ornekler = if (oktavAyar.cogunluk != null) cogunluk(olcumler) else olcumler
        val out = ornekler.toMutableList()
        val sirali = ornekler.indices.sortedBy { ornekler[it].timeSec }
        for (n in parti.notes) {
            val bas = n.startSec + minOf(0.2 * n.durationSec, 0.12); val son = n.endSec - 0.04
            if (son <= bas) continue
            val ic = sirali.filter { val s = ornekler[it]; s.timeSec >= bas && s.timeSec < son && s.midi != null }
            if (ic.size < 3) continue
            var enO = 0; var enSay = 0
            for (o in OKTAVLAR) {
                val say = ic.count { abs((ornekler[it].midi!! - n.midi - o) * 100) <= YIN_KABUL_CENT }
                if (say > enSay) { enSay = say; enO = o }
            }
            if (enO == 0 || enSay < supheOrani * ic.size) continue
            supheli++
            val k = kanit(n.startSec, n.endSec) ?: continue
            bakilan++
            val hedefK = yakin(k, n.midi, bas, son) ?: continue
            val oktavK = yakin(k, n.midi + enO, bas, son) ?: 0.0
            if (tani != null) tani.invoke(n, enO, hedefK, oktavK)
            // Düzeltme yalnız Basic Pitch hedef oktavı hem güçlü hem YIN'in gösterdiği oktavdan güçlü görüyorsa
            if (hedefK < esik || hedefK <= oktavK) continue
            duzeltilen++
            // Hedef oktav doğrulandı: hangi oktava kaymış olursa olsun (bir ya da iki) ölçümler hedef oktava taşınır
            for (i in ic) {
                val s = ornekler[i]
                val o = OKTAVLAR.firstOrNull { abs((s.midi!! - n.midi - it) * 100) <= YIN_KABUL_CENT } ?: continue
                out[i] = s.copy(midi = s.midi!! - o)
            }
        }
        if (korOktav && !oktavAyar.korKapali) kor(out, sirali)
        if (sinirDenetimi) sinir(out, sirali)
        return out
    }

    /** Kör oktav kararında Basic Pitch'e bakılan ve kareleri taşınan nota sayısı (son [duzelt] ya da [korDuzelt]). */
    var korBakilan = 0; private set
    var korDuzeltilen = 0; private set

    /** Yalnız kör oktav adımı (hedefli oktav düzeltmesi ve sınır denetimi olmadan); teşhis ve testler için. */
    fun korDuzelt(ornekler: List<PitchSample>): List<PitchSample> {
        val out = ornekler.toMutableList()
        kor(out, ornekler.indices.sortedBy { ornekler[it].timeSec })
        return out
    }

    /**
     * Görev 7 A2 tur 2: kör oktav kararı. Ölçer (YIN alt harmoniği ya da hedefli kanıtın eksik temel frekansı) oktav
     * kaymış sesi kısmen hedef perdede ölçebilir; puanlamanın ortancası o zaman hedefe düşer ve oktav hatası kaçar. Burada
     * yazılı perde kullanılmaz: ikili küme ölçümlerin kendisinden (ortanca ve ondan bir/iki oktav ötedeki kareler), karar
     * Basic Pitch'in o iki perdedeki (±1 yarım ses) ortalama olasılığından. Yalnız öbür küme hem ≥ [esik] hem ortanca
     * kümesinin [korOran] katıysa kareler oraya taşınır; Basic Pitch ortanca kümesini doğruluyor ya da kararsızsa hiçbir
     * şey değişmez (eski davranış: aykırı kareleri puanlama atar).
     */
    private fun kor(out: MutableList<PitchSample>, sirali: List<Int>) {
        korBakilan = 0; korDuzeltilen = 0; korSinifTasinan = 0; korCeliski = 0
        // K-082 O1/O3 ([OktavAyar]); ikisi de kapalıyken kareEsik = korEnAzKare ve celiskiGri = false: eski davranış
        val celiskiGri = oktavAyar.korCeliskiGri
        val kareEsik = oktavAyar.korBolunme ?: if (celiskiGri) KOR_EN_AZ_KARE else korEnAzKare
        for (n in parti.notes) {
            val bas = n.startSec + minOf(0.2 * n.durationSec, 0.12); val son = n.endSec - 0.04
            if (son <= bas) continue
            val ic = sirali.filter { val s = out[it]; s.timeSec >= bas && s.timeSec < son && s.midi != null }
            if (ic.size < 3) continue
            val ortanca = ic.map { out[it].midi!! }.sorted()[ic.size / 2]
            var enO = 0; var enSay = 0
            for (o in OKTAVLAR) {
                val say = ic.count { abs((out[it].midi!! - ortanca - o) * 100) <= YIN_KABUL_CENT }
                if (say > enSay) { enSay = say; enO = o }
            }
            // Aday oktav: ölçümlerin kendisinin gösterdiği öbür küme; korEnAzKare = 0 ise küme yoksa bir oktav altı ve üstü
            val bolunmus = enO != 0 && enSay >= maxOf(1, kareEsik)
            val adaylar = when {
                bolunmus -> intArrayOf(enO)
                kareEsik == 0 || celiskiGri -> intArrayOf(-12, 12)
                else -> continue
            }
            val k = kanit(n.startSec, n.endSec) ?: continue
            korBakilan++
            val a = ortanca.roundToInt()
            val kA = yakin(k, a, bas, son) ?: 0.0
            var secilen = 0; var kB = -1.0
            for (o in adaylar) { val v = yakin(k, a + o, bas, son) ?: continue; if (v > kB) { kB = v; secilen = o } }
            if (secilen == 0 || kB < esik || kB < korOran * kA) {
                if (korSinif != BasAyar.KorSinif.KAPALI && BasAraligi.kapsamda(ortanca, n, partiBas)) korSinifUygula(out, ic, k, ortanca, bas, son)
                continue
            }
            if (celiskiGri && !bolunmus) {
                // O3: ölçümler tek oktavda, Basic Pitch öbür oktavı gösteriyor: iki kanıt çelişiyor, nota değerlendirilemedi
                korCeliski++
                for (i in ic) out[i] = out[i].copy(guvenilir = false)
                continue
            }
            korDuzeltilen++
            val merkez = ortanca + secilen
            for (i in ic) {
                val s = out[i]
                val o = KATLAMA.firstOrNull { abs((s.midi!! - merkez - it) * 100) <= YIN_KABUL_CENT } ?: continue
                if (o != 0) out[i] = s.copy(midi = s.midi!! - o)
            }
        }
    }

    /** Yöntem 3'te kareleri taşınan nota sayısı (son [duzelt]). */
    var korSinifTasinan = 0; private set

    /**
     * Yöntem 3: kör oktav kararıyla aynı ölçüt (aday ≥ [esik] ve ortanca kümesinin [korOran] katı), adaylar ±19 yarım ses
     * (1902 c; ölçer 3. harmoniğe ya da 1/3 alt harmoniğe kaymış) ve HEPSI'nde ±1 yarım ses. ±19 adayı oktav adımı gibi
     * komşu ±1 yarım sesin en güçlüsüyle ([yakin]) sorulur; ±1 adayı kesin perdeyle ([ortalama]) ve ortanca da kesin
     * perdeyle karşılaştırılır (yoksa iki aday aynı perdeleri paylaşır). Taşınan kareler: ±19'da ortancaya ±150 c,
     * ±1'de ±50 c yakın olanlar.
     */
    private fun korSinifUygula(out: MutableList<PitchSample>, ic: List<Int>, k: NotaKaniti, ortanca: Double, t0: Double, t1: Double) {
        val a = ortanca.roundToInt()
        var secilen = 0; var enIyi = -1.0
        val kYakin = yakin(k, a, t0, t1) ?: 0.0
        for (o in intArrayOf(-19, 19)) {
            val v = yakin(k, a + o, t0, t1) ?: continue
            if (v >= esik && v >= korOran * kYakin && v > enIyi) { enIyi = v; secilen = o }
        }
        if (korSinif == BasAyar.KorSinif.HEPSI) {
            val kKesin = ortalama(k, a, t0, t1) ?: 0.0
            for (o in intArrayOf(-1, 1)) {
                val v = ortalama(k, a + o, t0, t1) ?: continue
                if (v >= esik && v >= korOran * kKesin && v > enIyi) { enIyi = v; secilen = o }
            }
        }
        if (secilen == 0) return
        korSinifTasinan++
        val pay = if (abs(secilen) == 1) 0.5 else YIN_KABUL_CENT / 100
        for (i in ic) {
            val s = out[i]
            if (abs(s.midi!! - ortanca) <= pay) out[i] = s.copy(midi = s.midi + secilen)
        }
    }

    /** Sınır denetiminde güvenilmez sayılan nota sayısı. */
    var sinirdaGuvenilmez = 0; private set

    /**
     * Görev 6 T1, sınır denetimi: merkez perdesi hedefe 50–100 cent uzak ölçülen notada Basic Pitch hedef yarım sesi
     * sapma yönündeki komşu yarım sesten açıkça güçlü görüyorsa (≥ [esik] ve 2 katı), YIN'in ölçümü arka plandaki
     * komşu bir sesle karışmış sayılır: o notanın ölçümleri "değerlendirilemedi" olur (ceza da puan da yok).
     */
    private fun sinir(out: MutableList<PitchSample>, sirali: List<Int>) {
        sinirdaGuvenilmez = 0
        for (n in parti.notes) {
            val bas = n.startSec + minOf(0.2 * n.durationSec, 0.12); val son = n.endSec - 0.04
            if (son <= bas) continue
            val ic = sirali.filter { val s = out[it]; s.timeSec >= bas && s.timeSec < son && s.midi != null && s.guvenilir }
            if (ic.size < 3) continue
            val sapma = ic.map { (out[it].midi!! - n.midi) * 100 }.sorted()[ic.size / 2]
            if (abs(sapma) < 50 || abs(sapma) >= 100) continue
            val k = kanit(n.startSec, n.endSec) ?: continue
            val hedefK = ortalama(k, n.midi, bas, son) ?: continue
            val komsuK = ortalama(k, n.midi + if (sapma > 0) 1 else -1, bas, son) ?: 0.0
            sinirTani?.invoke(n, sapma, hedefK, komsuK)
            if (hedefK < esik || hedefK < 2 * komsuK) continue
            sinirdaGuvenilmez++
            for (i in ic) out[i] = out[i].copy(guvenilir = false)
        }
    }

    /**
     * [midi] çevresindeki (±1 yarım ses) en güçlü perdenin kanıtı: oktav kararı için perdenin oktavı sorulur, birkaç
     * cent kaymış ses (yanlış söyleyiş ya da vibrato) komşu yarım sese düşebilir.
     */
    private fun yakin(k: NotaKaniti, midi: Int, t0: Double, t1: Double): Double? =
        (-1..1).mapNotNull { ortalama(k, midi + it, t0, t1) }.maxOrNull()

    /** [midi] perdesinin [t0, t1) karelerindeki ortalama olasılığı; öbür partilerin aynı perdeyi söylediği kareler hariç. */
    private fun ortalama(k: NotaKaniti, midi: Int, t0: Double, t1: Double): Double? {
        val p = midi - 21
        if (p !in 0 until 88) return null
        var top = 0.0; var n = 0
        for (f in k.zaman.indices) {
            val t = k.zaman[f]
            if (t < t0 || t >= t1) continue
            if (oburSirali.any { it.startSec <= t && it.endSec > t && it.midi == midi }) continue
            top += k.olasilik[f][p]; n++
        }
        return if (n == 0) null else top / n
    }

    companion object {
        private val OKTAVLAR = intArrayOf(-12, 12, -24, 24)
        private val KATLAMA = intArrayOf(0, -12, 12, -24, 24, -36, 36)

        /**
         * Kör oktav kararı için ortancadan bir/iki oktav ötede en az bu kadar kare olmalı (tek kare ölçer sıçramasıdır).
         * Teşhis ve X5 (t) varyantının değeri; ürün [URUN_KOR_EN_AZ_KARE] kullanır.
         */
        const val KOR_EN_AZ_KARE = 2

        /**
         * K-069: ürünün kör oktav ayarı = kuyruk #65'te ölçülen yapılandırma (GercekPuanTest `A2_KOR_OKTAV=1 A2_KOR_KARE=0`;
         * hata yakalama %98,72 → %99,1, oktav %96,85 → %100). Kurucunun varsayılanı; ölçüm testleri `A2_KOR_OKTAV=0` ile eski
         * davranışa döner. Parametreler gerçek kayıt teşhisinden (örneklem içi): K2 test kümesinde bir kez doğrulanır.
         */
        const val URUN_KOR_OKTAV = true
        const val URUN_KOR_EN_AZ_KARE = 0
    }
}
