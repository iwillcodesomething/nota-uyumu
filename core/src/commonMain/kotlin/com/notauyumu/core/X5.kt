package com.notauyumu.core

import com.notauyumu.core.cikarma.NotaBasi
import com.notauyumu.core.cikarma.NotaBasiAgirlik
import com.notauyumu.core.dsp.PoliFazOrnekleme
import kotlin.math.abs
import kotlin.math.min

/**
 * X5.2 (K-050) hızlı nota geçişleri yöntemleri; her biri ayrı bayrak, hepsi VARSAYILAN KAPALI (ürün davranışı aynı).
 * Hiçbir yöntem notanın beklenen (hedef) perdesine bakarak ölçülen perdeyi değiştirmez (Y-1): sınırlar ve pencereler
 * yalnız zaman bilgisinden (kaydın nota başı olasılığı, notanın yazılı zamanı) gelir.
 *
 * - [a] Söyle sonrası ölçüm SwiftF0'ın 16 ms karelerinde ([HedefliOlcer] `swiftIzgara`; perde SwiftF0) ve nota sınırları
 *   X4 (A) nota başı modelinden: kayıttaki güçlü nota başları (çapalar) notaların yazılı başlarına eşlenir, ölçümlerin eser
 *   zamanı çapalar arasında parça parça doğrusal bükülür ([X5Sinir]). Böylece her notanın penceresi söylenen başından
 *   sonrakinin başına kadardır; aradaki eşleşmeyen notalar çapalar arasında yerel hizalanır.
 * - [b] Geçiş bölgesi dışlama: her notanın başından min([GECIS_EN_COK_SN], sürenin [GECIS_ORANI]'ı) değerlendirme dışı;
 *   kararlı çekirdekte (birimin penceresinde kalan) < [CEKIRDEK_EN_AZ] güvenilir kare varsa birim gri
 *   ([NedenKodu.DEG_YOK_KISA]).
 * - [c] Zincirleme kesme: her nota kendi biriminde (yalnız aynı perdeli bitişik notalar birleşir; kısa nota ve melizma
 *   kuralı kapalı); kısa birim kuralı (komşu birime katma) yalnız gerçekten ölçülemeyen (< 3 güvenilir sesli ölçüm) notaya
 *   uygulanır ([b] açıksa o nota katılmaz, gri olur); rubato payının alt sınırı (50 ms) kalkar: pay sürenin %25'i, en çok
 *   ayardaki değer (komşunun perdesi kısa notanın tamamını yutamaz).
 * - [d] F-c (kontur denetimi) kısa birimde kapalı: kısa birim de merkez perdeyle puanlanır. Kontur eşikleri ([konturDogru],
 *   [konturHata]) [d] kapalıyken F-c'nin eşikleridir (ortam: `X5_KONTUR=dogru,hata`).
 * - [e] Canlı göstergede kısa notada (< [Scorer.KISA_NOTA_SN]) kırmızı yok ([Scorer.canliDerece]): o an yargısız
 *   ([Grade.SILENT]); kesin sonuç Söyle sonrası analizden. Android ve web aynı fonksiyon.
 * - [f] X2 kapısı ifade düzeyinde ([com.notauyumu.core.siniflandirici.DiziKapisi] `ifade`): kesintisiz sesli hızlı pasaj
 *   (adımlar < 700 c) tek kapı kararı alır; hızlı nota değişimi diziyi bölmez. Kapı hedefe bakmaz (Y-1, K-045); eşik ve
 *   mn04 aynı. Söyle sonrası ölçümde ([SoyleSonrasiOlcum.kapi]).
 * - [g] Kapı karesi yalnız kendisi dışlanır: kapının yabancı dediği kareler ([PitchSample.kapandi]) birimin paydasından
 *   çıkar; kalan güvenilir kareler ≥ [CEKIRDEK_EN_AZ] ve kalanın en az `minEvaluated`'ı güvenilirse birim o karelerle
 *   puanlanır (puanlanan her kare yine kapıdan geçmiş kare, R-5); değilse eskisi gibi değerlendirilemedi.
 * - [h] Aynı perdeli tekrar birleşmez: yazılı aynı perdeli bitişik notalar ([Scorer.birimler] `ayniPerde`) tek birime
 *   katılmaz; her nota kendi yazılı penceresinde puanlanır. Bağ (tie) içe aktarmada zaten tek notadır; aynı perdeli
 *   bitişik iki nota yeniden ataktır (hızlı tekrar, ünsüzle). X5.1 ikinci tur teşhisi: (c) açıkken kaçan hızlı hataların
 *   hepsi bu birleşmeden (hatalı tekrar notası 2–9 notalık birimde; birim merkezi aykırı atma ve platoyla hatayı siliyor).
 *   Birim sınırı yalnız yazılı zamandan; ölçülen perde hedefle karşılaştırılarak hiçbir kare atılmaz ya da taşınmaz (Y-1).
 *   Hızlı notada etkisi için [c] gerekir ([c] kapalıyken kısa nota kuralı birleştirir).
 * - [i] Önceki notanın perde kalıntısı dışarıda: notanın yazılı başından [KALINTI_SN] içinde, önceki birimin perdesinde
 *   (± tolerans; birimin kendi üyelerinin hiçbirinde değil) ölçülen kareler rubato payındaki gibi değerlendirme dışı
 *   (paydadan da çıkar). Yalnız notada başka sesli ölçüm kalıyorsa uygulanır: bütün nota önceki perdedeyse kareler sayılır
 *   (şarkıcı gerçekten önceki perdede kalmış olabilir; hata yakalanır). X5.2 tur 2 teşhisi (dev çift yarı, a,b,c,d,f,h):
 *   doğru söylenen hızlı notalardaki kırmızıların en büyük sınıfı önceki notanın perdesi (SwiftF0 + oda yankısı; nota
 *   başından ~90 ms sonra %1'in altına iner). Ölçülen perde değişmez, hiçbir kare hedefe çekilmez (Y-1); karar yalnız
 *   yazılı zamandan ve komşu notanın yazılı perdesinden (mevcut rubato payı kuralı gibi). Etkisi için [c] gerekir
 *   ([c] kapalıyken rubato payı zaten ≥ 50 ms ve hızlı notalar birleşik).
 * - [p] X5 aile 1, NOTA DÜZEYİ ([X5NotaDuzeyi]; ön-kayıt `docs/olcumler/x5-aile-1-onkayit.md`): ölçümde X4 (A) nota
 *   başları ölçümlere işlenir ([PitchSample.notaBasiSn]); puanlamada yazılı süresi < [pSure] olan nota kendi nota başından
 *   sonrakinin başına kadarki parçanın kararlı kısmından (geçiş min([pGecis], %25) dışlanır; ≥ [pKare] güvenilir sesli kare,
 *   medyana çoğunluk uyumu) tek merkezle puanlanır ve komşuya katılmaz; karar yoksa eski davranış.
 * - [q] X5 aile 2, öğrenilmiş karar ([X5Ogrenilmis]): hızlı notanın (< 250 ms) doğru / hatalı / değerlendirilemez kararı
 *   notanın tamamının kare özellikleri ve hedefsiz komşu bağlamıyla küçük bir sınıflandırıcıdan; yavaş notalar aynı.
 * - [s] X5 aile 4, ÖLÇÜM KATMANI ([X5Spektral]; ön-kayıt `docs/olcumler/x5-aile-4-onkayit.md`): hızlı notanın güvenilir
 *   sesli karelerinin perdesi, notanın kararlı penceresindeki bütün sesten tek hedefsiz spektral kestirimle değişir.
 * - [t] X5 aile 5 ([X5SinifOktav]; ön-kayıt `docs/olcumler/x5-aile-5-onkayit.md`): hızlı notada perde sınıfı (oktav içi
 *   cent) aynı spektral kestirimden, oktav ürünün oktav kararı sonrası karelerinden; oktav adımından sonra.
 */
data class X5Yontem(
    val a: Boolean = false,
    val b: Boolean = false,
    val c: Boolean = false,
    val d: Boolean = false,
    val e: Boolean = false,
    val f: Boolean = false,
    val g: Boolean = false,
    val h: Boolean = false,
    val i: Boolean = false,
    val p: Boolean = false,
    /** X5 aile 3: hızlı pasajda kanıt birleşimi (SwiftF0 + YIN + Basic Pitch nota düzeyi oylama; çelişkide gri), [X5Kanit]. */
    val r: Boolean = false,
    val konturDogru: Double = Scorer.KONTUR_DOGRU_CENT,
    val konturHata: Double = Scorer.KONTUR_HATA_CENT,
    /** (p): nota düzeyi karar verilen yazılı süre üst sınırı (sn), geçiş üst sınırı (sn), en az kare (çift yarıda seçilir). */
    val pSure: Double = P_SURE,
    val pGecis: Double = P_GECIS,
    val pKare: Int = P_KARE,
    /** (p): true karar verilen nota birimden ayrılır (ön-kayıt A); false eski birimler korunur, yalnız notanın sonucu değişir (ek B). */
    val pAyir: Boolean = P_AYIR,
    /** X5 aile 2: hızlı notada öğrenilmiş karar ([X5Ogrenilmis]); her zaman adıyla verilir. */
    val q: Boolean = false,
    /** X5 aile 4: hızlı notada ölçüm katmanı, notanın kararlı penceresinden tek spektral kestirim ([X5Spektral]). */
    val s: Boolean = false,
    /** (s) kestirici ve geçiş dışlama ([X5Spektral.Ayar]; dev çift yarıda seçilen [X5Spektral.VARSAYILAN]). */
    val sAyar: X5Spektral.Ayar = X5Spektral.VARSAYILAN,
    /**
     * X5 aile 5: hızlı notada perde sınıfı spektral kestirimden, oktav ürünün oktav kararından ([X5SinifOktav]; oktav
     * adımından sonra, [SoyleSonrasiOlcum.oktavla]). Her zaman adıyla verilir.
     */
    val t: Boolean = false,
) {
    /** Açık bayraklar ("a,b,c"; hiçbiri yoksa "yok") ve varsayılandan farklıysa kontur eşikleri ve (p) parametreleri. */
    val ad: String get() = listOfNotNull("a".takeIf { a }, "b".takeIf { b }, "c".takeIf { c }, "d".takeIf { d }, "e".takeIf { e }, "f".takeIf { f }, "g".takeIf { g }, "h".takeIf { h }, "i".takeIf { i }, "p".takeIf { p }, "r".takeIf { r }, "q".takeIf { q }, "s".takeIf { s }, "t".takeIf { t })
        .joinToString(",").ifEmpty { "yok" } +
        (if (konturDogru != Scorer.KONTUR_DOGRU_CENT || konturHata != Scorer.KONTUR_HATA_CENT) " kontur=${konturDogru.toInt()},${konturHata.toInt()}" else "") +
        (if (pSure != P_SURE || pGecis != P_GECIS || pKare != P_KARE || pAyir != P_AYIR) " p=$pAd" else "") +
        (if (s && sAyar != X5Spektral.VARSAYILAN) " s=${sAyar.ad}" else "")

    /** (p) parametreleri kısa adla ("s250g40k3"). */
    val pAd: String get() = "s${kotlin.math.round(pSure * 1000).toInt()}g${kotlin.math.round(pGecis * 1000).toInt()}k$pKare" + (if (pAyir) "" else "u")

    companion object {
        const val GECIS_EN_COK_SN = 0.06
        const val GECIS_ORANI = 0.25
        const val CEKIRDEK_EN_AZ = 3
        /** (i): önceki notanın perde kalıntısının arandığı süre, notanın yazılı başından (sn; çift yarı ölçümü). */
        const val KALINTI_SN = 0.09
        /** (p) parametreleri: dev çift yarıda seçilen (ön-kayıt seçim kuralı 2; `docs/olcumler/x5-aile-1-onkayit.md`). */
        const val P_SURE = 0.15
        const val P_GECIS = 0.04
        const val P_KARE = 3
        const val P_AYIR = false

        /** Notanın başındaki geçiş bölgesi (sn): min(60 ms, sürenin %25'i). */
        fun gecis(sureSn: Double): Double = min(GECIS_EN_COK_SN, GECIS_ORANI * sureSn)

        /**
         * `X5_YONTEM=a,b,c` ve `X5_KONTUR=dogru,hata` (cent) biçimindeki metinden. Bilinmeyen harf hata verir (ölçüm yanlış
         * bayrakla koşmasın).
         */
        fun ayristir(yontem: String?, kontur: String? = null): X5Yontem {
            val h = (yontem ?: "").split(',', ' ', '+').map { it.trim().lowercase() }.filter { it.isNotEmpty() && it != "yok" }.toSet()
            val bilinmeyen = h - setOf("a", "b", "c", "d", "e", "f", "g", "h", "i", "p", "r", "q", "s", "t")
            require(bilinmeyen.isEmpty()) { "X5_YONTEM bilinmiyor: $bilinmeyen (a, b, c, d, e, f, g, h, i, p, r, q, s, t)" }
            val k = kontur?.split(',')?.mapNotNull { it.trim().toDoubleOrNull() }
            if (kontur != null && !kontur.isBlank()) require(k != null && k.size == 2 && k[0] < k[1]) { "X5_KONTUR=dogru,hata (dogru < hata): $kontur" }
            return X5Yontem("a" in h, "b" in h, "c" in h, "d" in h, "e" in h, "f" in h, "g" in h, "h" in h, "i" in h, "p" in h,
                r = "r" in h, q = "q" in h, s = "s" in h,
                konturDogru = k?.getOrNull(0) ?: Scorer.KONTUR_DOGRU_CENT, konturHata = k?.getOrNull(1) ?: Scorer.KONTUR_HATA_CENT, t = "t" in h)
        }

        /**
         * (p) parametre ızgarası: `X5_P_IZGARA="sure1,sure2;gecis1,...;kare1,...[;ayir,ustune]"` (sn; sn; kare; birim
         * yapısı). Boş ya da null: yalnız [temel]. Dönen her öğe [temel]'in (p) parametreleri değişmiş kopyası.
         */
        fun pIzgara(temel: X5Yontem, metin: String?): List<X5Yontem> {
            if (metin.isNullOrBlank()) return listOf(temel)
            val p = metin.split(';').map { b -> b.split(',').map { it.trim() }.filter { it.isNotEmpty() } }
            require((p.size == 3 || p.size == 4) && p.all { it.isNotEmpty() }) { "X5_P_IZGARA=sure,..;gecis,..;kare,..[;ayir,ustune]: $metin" }
            val sure = p[0].map { it.toDouble() }; val gecis = p[1].map { it.toDouble() }; val kare = p[2].map { it.toInt() }
            val ayir = p.getOrNull(3)?.map { require(it == "ayir" || it == "ustune") { "birim yapısı ayir|ustune: $it" }; it == "ayir" } ?: listOf(temel.pAyir)
            return ayir.flatMap { ay -> sure.flatMap { su -> gecis.flatMap { ge -> kare.map { ka -> temel.copy(pSure = su, pGecis = ge, pKare = ka, pAyir = ay) } } } }
        }
    }
}

/** X5.2: TEK ayar yeri (Android, web ve ölçüm aynı değeri okur). Yöntem dışarıda tutulan yarıda tutarsa burada açılır. */
object X5Ayar {
    val URUN: X5Yontem = X5Yontem()
}

/**
 * X5.2 (a): kaydın nota başlarından eser zamanı bükümü. Nota başı olasılığı ([NotaBasi], X4 (A)) yalnız sesten (16 kHz ses +
 * SwiftF0 izi) hesaplanır; hedef perdeye bakılmaz. Tepeler (≥ [ESIK]) eser zamanına çevrilir ve her notanın yazılı başına,
 * [notaPenceresi] içinde en iyi (p − [CEZA]·|Δt|) tepe eşlenir; her tepe bir kez, sıra korunur. Eşleşen çiftler çapadır;
 * büküm çapalar arasında doğrusal, ilk çapadan önce ve sondan sonra sabit kaymadır. Pencere notanın ve önceki notanın
 * süresinin yarısını aşmaz: bir notanın çapası komşu notanın başını alamaz.
 */
object X5Sinir {
    val ESIK = NotaBasiAgirlik.YASLA_ESIK
    val CEZA = NotaBasiAgirlik.YASLA_CEZA
    /** Yazılı başa en çok bu kadar uzak tepe eşlenir (sn; X4 (A) yaslama sonrası penceresi). */
    val EN_COK_SN = NotaBasiAgirlik.YASLA_SONRA_SN
    /** Ardışık çapalar arası en az (sn). */
    const val EN_AZ_ARALIK_SN = 0.02

    /** Çapa: kayıttaki nota başının eser zamanı [kaynak] → notanın yazılı başı [hedef]. */
    data class Capa(val kaynak: Double, val hedef: Double)

    /** Notanın yazılı başı çevresindeki arama penceresi (önce, sonra; sn). */
    fun notaPenceresi(oncekiSure: Double?, sure: Double): Pair<Double, Double> =
        min(EN_COK_SN, 0.5 * (oncekiSure ?: sure)) to min(EN_COK_SN, 0.5 * sure)

    /**
     * [tepeZaman] eser zamanında tepeler, [tepeP] olasılıkları; [notalar] partinin notaları. Dönen çapalar sıralı
     * (kaynak ve hedef birlikte artan).
     */
    fun capalar(tepeZaman: DoubleArray, tepeP: DoubleArray, notalar: List<Note>): List<Capa> {
        val baslar = notalar.groupBy { it.chordGroup }.values.map { g -> g.first().startSec to g.maxOf { it.durationSec } }.sortedBy { it.first }
        val out = ArrayList<Capa>()
        var kullanilan = -1
        for ((k, ns) in baslar.withIndex()) {
            val (s, d) = ns
            val (once, sonra) = notaPenceresi(baslar.getOrNull(k - 1)?.second, d)
            var sec = -1; var enIyi = Double.NEGATIVE_INFINITY
            for (i in kullanilan + 1 until tepeZaman.size) {
                val t = tepeZaman[i]
                if (t > s + sonra) break
                if (t < s - once || tepeP[i] < ESIK) continue
                if (out.isNotEmpty() && (t - out.last().kaynak < EN_AZ_ARALIK_SN || s - out.last().hedef < EN_AZ_ARALIK_SN)) continue
                val puan = tepeP[i] - CEZA * abs(t - s)
                if (puan > enIyi) { enIyi = puan; sec = i }
            }
            if (sec >= 0) { out += Capa(tepeZaman[sec], s); kullanilan = sec }
        }
        return out
    }

    /** Çapalardan büküm: kaynak eser zamanı → hizalanmış eser zamanı (artan). Çapa yoksa özdeşlik. */
    fun bukum(c: List<Capa>): (Double) -> Double {
        if (c.isEmpty()) return { it }
        val ka = DoubleArray(c.size) { c[it].kaynak }; val he = DoubleArray(c.size) { c[it].hedef }
        return { t ->
            when {
                t <= ka[0] -> t + (he[0] - ka[0])
                t >= ka[ka.size - 1] -> t + (he[he.size - 1] - ka[ka.size - 1])
                else -> {
                    var lo = 0; var hi = ka.size - 1
                    while (hi - lo > 1) { val m = (lo + hi) ushr 1; if (ka[m] <= t) lo = m else hi = m }
                    he[lo] + (t - ka[lo]) * (he[hi] - he[lo]) / (ka[hi] - ka[lo])
                }
            }
        }
    }

    /**
     * Kayıttan ([ses], [sr]; SwiftF0 izi [sw]) nota başı tepeleri; zamanlar kayıt zamanı (sn). (zaman, olasılık).
     */
    fun tepeler(ses: FloatArray, sr: Int, sw: SwiftF0Sonuc): Pair<DoubleArray, DoubleArray> {
        if (ses.isEmpty() || sw.size == 0) return DoubleArray(0) to DoubleArray(0)
        val x16 = if (sr == SwiftF0.ORNEKLEME) ses else PoliFazOrnekleme.donustur(ses, sr, SwiftF0.ORNEKLEME)
        val p = NotaBasi.olasilik(NotaBasi.ozellikler(x16, sw.zamanSn, sw.hz, sw.guven))
        // ±3 kare (30 ms): 60 ms'lik ardışık notaların başları birbirini bastırmasın
        val t = NotaBasi.tepeler(p, ESIK, yaricap = 3)
        return DoubleArray(t.size) { t[it] * NotaBasi.HOP_SN } to DoubleArray(t.size) { p[t[it]] }
    }

    /**
     * Ölçümlerin eser zamanına uygulanacak büküm. [eserZamani]: örnek sırası → eser zamanı (null: örnek / sr + [baslangicSn]).
     * Dönen fonksiyon [HedefliOlcer]'in `eserZamani`'nın yerine geçer (örnek sırası → hizalanmış eser zamanı).
     */
    fun eserZamani(ses: FloatArray, sr: Int, parti: VoiceLine, sw: SwiftF0Sonuc, baslangicSn: Double, eserZamani: ((Double) -> Double)?,
                   /** Önceden hesaplanmış [tepeler] (X5 (p) de kullanıyorsa iki kez hesaplanmasın). */
                   tepe: Pair<DoubleArray, DoubleArray>? = null): (Double) -> Double {
        val ilk: (Double) -> Double = eserZamani ?: { o -> o / sr + baslangicSn }
        val (tz, tp) = tepe ?: tepeler(ses, sr, sw)
        val eser = DoubleArray(tz.size) { ilk(tz[it] * sr) }
        val b = bukum(capalar(eser, tp, parti.notes))
        return { o -> b(ilk(o)) }
    }
}
