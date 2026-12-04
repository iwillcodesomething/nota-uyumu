package com.notauyumu.core.align

import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.transcribe.BasicPitch
import kotlin.math.sqrt

/**
 * EK2 E2: bir partinin kayıtta gerçekten söylenip söylenmediğinin nota bilgili ölçüsü.
 *
 * Sorun: alçak ve zengin tınılı bir sesin (bas) üst harmonikleri (×2 oktav, ×3 oktav+beşli, ×4 iki oktav, ×5 iki oktav+
 * büyük üçlü) tenor, alto ve soprano aralığına düşer; çok sesli algılayıcı (Basic Pitch) bunları ayrı nota sanabilir.
 * Eski kural ("notalarının ≥ %50'si duyuluyorsa parti var") bu yüzden yalnız bas söyleyen kayıtta tenoru da "var"
 * sayabiliyordu.
 *
 * Yöntem (kayda göre zamanlanmış eser üstünde):
 * 1. Partiye özgü notalar: o anda (±[PAY_SN]) başka hiçbir partinin aynı perdede ya da bir notasının harmoniğinde
 *    ([HARMONIK]: ×2..×6, ×8; yarım ses çözünürlüğünde ±30 cent tam denk) olmayan, en az [EN_KISA_SN] süren notalar.
 *    Bunlar başka bir partinin harmoniği olamaz.
 * 2. Harmonik farkındalığı (kayıttan): özgü notanın perdesindeki etkinlik, aynı anda kayıtta duyulan daha alçak bir
 *    sesin tam katına denk geliyorsa ve kendi başlangıcı (onset) yoksa, enerji zarfı alçak sesi izliyorsa (ilinti ≥
 *    [ZARF_ILINTI]) o nota harmoniktir; varlığa katkı vermez. (Perde konturu: Basic Pitch yarım ses çözünürlüğünde, kontur
 *    çıkmaz; zarf ilintisi vibratonun genlik izini de taşır.)
 * 3. Parti başına: bağımsız bulunma oranı (özgü notaların kayıtta bağımsız duyulan payı), bağımsız onset oranı ve
 *    enerji payı (özgü notalardaki bağımsız etkinliğin partiler arasındaki payı).
 * 4. EK3 X4 (C): nota bilgili ayırmadan ([NmfAyirma.ayir]) parti enerjisi. Basic Pitch çok partili karışımda sesleri
 *    sık kaçırır (sentetik tuttide seslendirilen karede ortalama ~2 ses görür); bir partinin özgü notalarından yalnız
 *    birkaçı bulunduysa (bağımsız kanıt eşiğin altında, ama ≥ [NMF_EN_AZ_BULUNAN]) ayırmanın o partiye verdiği enerji
 *    payı ([NMF_ESIK] ve üstü) partiyi "var" yapar. Kayıtta hiç bulunmayan parti (bulunan 0) bu yolla var sayılmaz:
 *    ayırma komşu perdeye ve harmoniklere sızar (dev: tek parti kayıtlarında olmayan partinin payı 0,40'a dek çıkıyor).
 *    Ayırma yalnız kararı değiştirebilecekse ([nmfGerekli]) koşar; tek parti kayıtlarının çoğunda hiç koşmaz.
 * 5. EK3 X4 (C) tur 2: tepe belirginliği ([TepeBelirginligi]). Basic Pitch bir partinin hiçbir notasını bulmasa da
 *    (sentetik tuttide ve S+B, T+B ikililerinde sık), partinin notalarının öbür partilerden uzak ("temiz") harmoniklerinde
 *    tayfta tepe varsa ([TEPE_ESIK] dB ve üstü, en az [TEPE_EN_AZ_NOTA] notada ölçülmüş) parti "var" sayılır. Ölçü
 *    Basic Pitch'ten ve ayırmadan bağımsızdır; sızıntıya dayanıklılığı temiz harmonik seçiminden gelir (dev çift yarı:
 *    en az 2 notada ölçülen, kayıtta olmayan partinin değeri en çok 7,7 dB, olanınki en az 9,3 dB). Tur 3: tepe göreli
 *    ([TEPE_BAGIL_DB]); gerçek kayıtlarda söylenmeyen partilerde de 8–19 dB tepe çıkıyordu (tek parti kayıtları çok partili).
 * Eşikler dev kümesinde (scripts/e2_parti_uret.py, E2PartiTest) ayarlandı; test kümesinde doğrulanır.
 */
object PartiVarligi {
    /** Harmonik aralıkları (yarım ses): ×2, ×3, ×4, ×5, ×6, ×8. ×7 (33,7) ±30 cent içinde tam yarım sese düşmez. */
    val HARMONIK = intArrayOf(12, 19, 24, 28, 31, 36)

    /** Notalar arası çakışma payı (sn): hizalamanın küçük kaymaları. */
    var PAY_SN = 0.10
    var EN_KISA_SN = 0.15
    /** Etkinlik bu ve üstündeyse karede ses var (Basic Pitch kare eşiği). */
    var KARE_ESIK = 0.3f
    /** Notanın iç karelerinin en az bu payında ses varsa nota kayıtta duyulmuş sayılır. */
    var NOTA_PAYI = 0.5
    /** Alçak sesin zarfı ile notanın zarfı arasındaki ilinti bu ve üstündeyse (ve kendi onset'i yoksa) harmonik. */
    var ZARF_ILINTI = 0.6
    var ZARF_PAY_SN = 0.25
    var ONSET_ESIK = 0.5f
    var ONSET_PENCERE_SN = 0.08
    var ONSET_ORAN = 0.6f
    // Eşikler: dev kümesinde (testdata-ozel/e2/dev, 12 parça × 15 kayıt) ızgara aramasıyla seçildi; test kümesine
    // bakılmadı. Ayrıntı: docs/GERCEK-TEST-SONUCLARI.md (EK2 E2).
    /** Kendi başlangıcı olmayan bulunmuş notanın enerji payına katkı ağırlığı (harmonik ve sızıntı onset taşımaz). */
    var ONSETSIZ_AGIRLIK = 0.15
    /** Var sayılmak için en küçük bağımsız onset oranı (özgü notalar içinde; dev'de 0 en iyisiydi, onset payda etkili). */
    var ONSET_ORAN_ESIK = 0.0

    /** Var sayılmak için en küçük bağımsız bulunma oranı ve enerji payı. */
    var BULUNMA_ESIK = 0.20
    var PAY_ESIK = 0.08
    /** Tek parti için baskın partinin en küçük enerji payı (EK2 E2 §4). */
    var BASKIN_PAY = 0.90
    /**
     * "Zayıf iz": var sayılmayan partinin bulunma oranı ≥ [ZAYIF_ESIK] ve bağımsız onset oranı ≥ [ZAYIF_ONSET]. Böyle bir
     * parti varsa tek parti kesinleşmez, sorulur.
     */
    var ZAYIF_ESIK = 0.15
    var ZAYIF_ONSET = 0.05
    /** Partinin özgü nota sayısı bundan azsa kanıt yetersiz. */
    var EN_AZ_OZGU = 2
    /** EK3 X4 (C): ayırma enerji payı bu ve üstündeyse (ve ≥ [NMF_EN_AZ_BULUNAN] özgü nota bulunduysa) parti var. */
    var NMF_ESIK = 0.12
    var NMF_EN_AZ_BULUNAN = 1
    /**
     * Ayırma yalnız eşleme maliyeti bu ve altındaysa kullanılır (uygulamanın "notaya benzemiyor" sınırı, Library.denetle).
     * Dev: 0,37 ve 0,41 maliyetli (ton ya da zaman yanlış oturmuş) iki kayıtta ayırma olmayan partilere pay verdi.
     */
    var NMF_EN_FAZLA_MALIYET = 0.28
    /** EK3 X4 (C) tur 2: tepe belirginliği (dB, [TepeBelirginligi.Olcu.db]) bu ve üstündeyse ve ölçülen nota ≥ [TEPE_EN_AZ_NOTA] ise parti var. */
    var TEPE_ESIK = 9.0
    var TEPE_EN_AZ_NOTA = 2
    /**
     * EK3 X4 (C) tur 3: tepe kanıtı göreli. Başvuru: Basic Pitch'le var sayılan partilerin (en az [TEPE_EN_AZ_NOTA] notada
     * ölçülmüş) en büyük tepesi; parti ancak tepesi başvurudan en çok bu kadar (dB) aşağıdaysa var. Başvuru yoksa tepe kanıtı
     * kullanılmaz. Gerçek kayıtlarda (yankısız ortam, düşük gürültü tabanı; piyano ya da arka plan sesleri) söylenmeyen
     * partilerin temiz harmoniklerinde de 8–19 dB tepe çıkıyor; söylenen partininki 26–48 dB. Dev çift yarıda 6–30 dB
     * arası aynı sonucu verdi; gerçek tek parti kayıtları 16 dB'nin altını istiyor (Kızılcıklar Bas: alto 26,3 − 10,3).
     */
    var TEPE_BAGIL_DB = 11.0

    /**
     * K-054 (HIZ TALİMATI 3, K-052): tepe kanıtı ürün varsayılanında KAPALI (tur 1 kararı). Tur 3 dışarıda tutulan dev tek
     * yarıda çok partili %97,8 (< %98) ve tek parti %100 → %99,4; ölçütü tutmayan değişiklik ürüne varsayılan girmez.
     * Ölçümler `E2_TEPE_ACIK=1` ile açar.
     */
    var TEPE_ACIK = false

    enum class Karar { TEK_PARTI, SOR, COK_PARTILI }

    /** Bir partinin kanıtı. [pay]: enerji payı (0..1, ses partileri arasında). */
    data class Kanit(
        val parti: String, val ozgu: Int, val bulunan: Int, val onset: Int, val harmonik: Int,
        /** Özgü nota başına ortalama etkinlik: kendi başlangıcı olan ve olmayan bulunmuş notalardan. */
        val gucOnsetli: Double, val gucOnsetsiz: Double, val pay: Double = 0.0,
        /** EK3 X4 (C): nota bilgili ayırmanın partiye verdiği enerji payı ([nmfPaylari]); null: ölçülmedi. */
        val nmf: Double? = null,
        /** EK3 X4 (C) tur 2: tepe belirginliği (dB) ve ölçüldüğü nota sayısı ([TepeBelirginligi]); null: ölçülmedi. */
        val tepe: Double? = null, val tepeNota: Int = 0,
        /** EK3 X4 (C) tur 3: kayıttaki tepe başvurusu ([TEPE_BAGIL_DB]); null: başvuru yok, tepe kanıtı kullanılmaz. */
        val tepeBasvuru: Double? = null,
    ) {
        /** Bağımsız enerji: onset'siz notalar [ONSETSIZ_AGIRLIK] ağırlıkla. */
        val guc: Double get() = gucOnsetli + ONSETSIZ_AGIRLIK * gucOnsetsiz
        val bulunma: Double get() = if (ozgu == 0) 0.0 else bulunan.toDouble() / ozgu
        val onsetOrani: Double get() = if (ozgu == 0) 0.0 else onset.toDouble() / ozgu
        /** Basic Pitch'in bağımsız kanıtı eşiği aşıyor mu. */
        val bpVar: Boolean get() = ozgu >= EN_AZ_OZGU && bulunma >= BULUNMA_ESIK && pay >= PAY_ESIK && onsetOrani >= ONSET_ORAN_ESIK
        /** EK3 X4 (C) ayırma kanıtı: kayıtta az da olsa bulunmuş ve ayırmada belirgin enerji payı var. */
        val nmfVar: Boolean get() = nmf != null && ozgu >= EN_AZ_OZGU && bulunan >= NMF_EN_AZ_BULUNAN && nmf >= NMF_ESIK
        /** EK3 X4 (C) tur 2 tepe kanıtı: partinin temiz harmoniklerinde tayf tepesi belirgin. */
        val tepeVar: Boolean get() = tepe != null && tepeNota >= TEPE_EN_AZ_NOTA && tepe >= TEPE_ESIK &&
            tepeBasvuru != null && tepe >= tepeBasvuru - TEPE_BAGIL_DB
        /** Bağımsız kanıt eşiği aşıyor mu. */
        val var_: Boolean get() = bpVar || nmfVar || tepeVar
        /** Güven düzeyi (arayüz dili için): 3 güçlü, 2 var, 1 zayıf iz, 0 yok. */
        val duzey: Int get() = when {
            var_ && bulunma >= 0.7 -> 3
            var_ -> 2
            ozgu >= EN_AZ_OZGU && bulunma >= ZAYIF_ESIK && onsetOrani >= ZAYIF_ONSET -> 1
            else -> 0
        }
    }

    /** [partiler]: var sayılan ses partileri; [baskin]: en büyük enerji paylı parti. */
    data class Sonuc(val kanitlar: Map<String, Kanit>, val karar: Karar, val partiler: List<String>, val baskin: String?) {
        val baskinPay: Double get() = baskin?.let { kanitlar[it]?.pay } ?: 0.0
    }

    private fun aralikta(a: Note, b: Note, pay: Double) = a.startSec < b.endSec + pay && b.startSec < a.endSec + pay

    /**
     * [tani]: tanı satırları (ölçüm testleri için; parti, nota ve kararı). Partiler alçaktan tize işlenir: notadan
     * harmonik dışlaması yalnız kayıtta izi bulunan (ya da henüz değerlendirilmemiş, daha tiz olmayan) alçak partilere
     * göre yapılır; kayıtta olmayan bir parti harmonik üretemez (ikili kayıtlarda özgü nota sayısını artırır).
     */
    fun olc(
        eser: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime, tani: ((String) -> Unit)? = null,
        /**
         * EK3 X4 (C): kaydın sesi (mono, [sr] Hz). Verilirse tepe belirginliği ve, gerekirse ([nmfGerekli]), ayırma
         * enerjisi kanıta katılır.
         */
        ses: FloatArray? = null, sr: Int = 22050,
    ): Sonuc {
        val bp = olcBp(eser, act, time, tani)
        if (ses == null) return bp
        val tepe = if (TEPE_ACIK && bp.kanitlar.values.any { !it.var_ }) TepeBelirginligi.olc(ses, sr, eser) else emptyMap()
        val nmf = if (nmfGerekli(bp)) nmfPaylari(ses, sr, eser) else emptyMap()
        // Tepe başvurusu: Basic Pitch'le var sayılan partilerin (yeterli notada ölçülmüş) en büyük tepesi
        val basvuru = bp.kanitlar.values.filter { it.bpVar }.mapNotNull { k -> tepe[k.parti]?.takeIf { it.nota >= TEPE_EN_AZ_NOTA }?.db }.maxOrNull()
        return karar(bp.kanitlar.mapValues { (id, k) -> k.copy(nmf = nmf[id], tepe = tepe[id]?.db, tepeNota = tepe[id]?.nota ?: 0, tepeBasvuru = basvuru) })
    }

    /** Ayırma kararı değiştirebilir mi: Basic Pitch'le var sayılmayan ama en az [NMF_EN_AZ_BULUNAN] özgü notası bulunmuş parti var. */
    fun nmfGerekli(s: Sonuc): Boolean = s.kanitlar.values.any { !it.bpVar && it.ozgu >= EN_AZ_OZGU && it.bulunan >= NMF_EN_AZ_BULUNAN }

    /**
     * EK3 X4 (C): ses partileri başına nota bilgili ayırmanın ([NmfAyirma.ayir], X4 (B) varsayılanları) enerji payı:
     * partinin en az [EN_KISA_SN] süren ve o anda (±[PAY_SN]) başka partide aynı perdesi olmayan notalarında ayrılmış
     * sesin enerjisi / kaydın enerjisi (notaların enerjisiyle ağırlıklı). [eser] kayıt zamanında.
     */
    fun nmfPaylari(ses: FloatArray, sr: Int, eser: Score): Map<String, Double> {
        val ay = NmfAyirma.ayir(ses, sr, eser)
        val out = LinkedHashMap<String, Double>()
        for (l in eser.lines) {
            if (l.accompaniment || l.notes.isEmpty()) continue
            val y = ay[l.id]?.ses ?: continue
            val ayni = eser.lines.filter { it.id != l.id }.flatMap { it.notes }
            var ex = 0.0; var ey = 0.0
            for (n in l.notes) {
                if (n.durationSec < EN_KISA_SN || ayni.any { it.midi == n.midi && aralikta(n, it, PAY_SN) }) continue
                val a0 = (n.startSec * sr).toInt().coerceIn(0, ses.size); val a1 = (n.endSec * sr).toInt().coerceIn(a0, ses.size)
                for (i in a0 until a1) { ex += ses[i].toDouble() * ses[i]; ey += y[i].toDouble() * y[i] }
            }
            if (ex > 0) out[l.id] = ey / ex
        }
        return out
    }

    private fun olcBp(eser: Score, act: BasicPitch.Activations, time: (Int) -> Double, tani: ((String) -> Unit)?): Sonuc {
        val zaman = DoubleArray(act.nFrames) { time(it) }
        fun kare(t: Double): Int { var lo = 0; var hi = zaman.size; while (lo < hi) { val m = (lo + hi) ushr 1; if (zaman[m] < t) lo = m + 1 else hi = m }; return lo }
        fun medyan(l: com.notauyumu.core.VoiceLine) = l.notes.map { it.midi }.sorted()[l.notes.size / 2]
        val sesler = eser.lines.filter { !it.accompaniment && it.notes.isNotEmpty() }.sortedBy(::medyan)
        val ham = LinkedHashMap<String, Kanit>()
        val izYok = HashSet<String>()
        for (l in sesler) {
            // Aynı perde: her partiyle (o perdedeki kanıt kimin olduğu bilinemez). Harmonik: izi olan öbür partilerle.
            val ayni = eser.lines.filter { it.id != l.id }.flatMap { it.notes }
            val harmKaynak = eser.lines.filter { it.id != l.id && it.id !in izYok }.flatMap { it.notes }
            var ozgu = 0; var bulunan = 0; var onset = 0; var harmonik = 0; var gO = 0.0; var gS = 0.0
            for (n in l.notes) {
                val p = n.midi - BasicPitch.MIDI_OFFSET
                if (p !in 0 until BasicPitch.N_PITCH || n.durationSec < EN_KISA_SN) continue
                if (ayni.any { it.midi == n.midi && aralikta(n, it, PAY_SN) }) continue
                if (harmKaynak.any { (n.midi - it.midi) in HARMONIK && aralikta(n, it, PAY_SN) }) continue
                val f0 = kare(n.startSec + 0.05); val f1 = minOf(act.nFrames, kare(n.endSec - 0.05))
                if (f1 - f0 < 3) continue
                ozgu++
                val e = DoubleArray(f1 - f0) { act.note[f0 + it][p].toDouble() }
                val sesli = e.count { it >= KARE_ESIK }
                val o0 = kare(n.startSec - ONSET_PENCERE_SN); val o1 = minOf(act.nFrames, kare(n.startSec + ONSET_PENCERE_SN) + 1)
                val kendiOnset = (o0 until o1).maxOfOrNull { act.onset[it][p] } ?: 0f
                // Harmonik farkındalığı (kayıttan): aynı anda duyulan alçak bir sesin tam katı, kendi başlangıcı yok ya
                // da alçak sesinkinden zayıf, zarfı alçak sesi izliyor
                // Zarf ilintisi notanın çevresiyle (±[ZARF_PAY_SN]) birlikte: sürekli seste düz zarfın ilintisi anlamsızdır;
                // harmonik, alçak sesin başlangıç ve bitişini de izler.
                val g0 = maxOf(0, kare(n.startSec - ZARF_PAY_SN)); val g1 = minOf(act.nFrames, kare(n.endSec + ZARF_PAY_SN))
                val eg = DoubleArray(g1 - g0) { act.note[g0 + it][p].toDouble() }
                var harm: Int? = null
                val adaylar = StringBuilder()
                if (sesli >= NOTA_PAYI * e.size) for (h in HARMONIK) {
                    val q = p - h
                    if (q < 0) continue
                    val aktif = (f0 until f1).count { act.note[it][q] >= KARE_ESIK }
                    if (aktif < (f1 - f0) / 2) continue
                    val altOnset = (o0 until o1).maxOfOrNull { act.onset[it][q] } ?: 0f
                    val r = ilinti(eg, DoubleArray(g1 - g0) { act.note[g0 + it][q].toDouble() })
                    if (tani != null) adaylar.append(" [$h: aktif=%.2f r=%.2f alt=%.2f]".format(aktif.toDouble() / (f1 - f0), r, altOnset))
                    // Kendi onset'i yok ya da alçak sesinkinin [ONSET_ORAN] katından zayıf
                    val onsetYok = kendiOnset < ONSET_ESIK || kendiOnset < ONSET_ORAN * altOnset
                    if (onsetYok && r >= ZARF_ILINTI) { harm = h; break }
                }
                val bulundu = harm == null && sesli >= NOTA_PAYI * e.size
                if (tani != null) { val fm = (f0 + f1) / 2; adaylar.append(" etkin=" + (0 until BasicPitch.N_PITCH).filter { act.note[fm][it] >= KARE_ESIK }.joinToString(",") { "${it + BasicPitch.MIDI_OFFSET}" } +
                    " nota=" + ayni.filter { it.startSec <= n.startSec + 0.1 && it.endSec >= n.startSec + 0.1 }.joinToString(",") { "${it.midi}" }) }
                tani?.invoke("${l.id} t=%.2f midi=${n.midi} sesli=%.2f onset=%.2f harm=$harm bulundu=$bulundu$adaylar".format(n.startSec, sesli.toDouble() / e.size, kendiOnset))
                if (harm != null) { harmonik++; continue }
                if (bulundu) {
                    bulunan++
                    val onsetli = kendiOnset >= ONSET_ESIK
                    if (onsetli) onset++
                    if (onsetli) gO += e.average() else gS += e.average()
                }
            }
            val k = Kanit(l.id, ozgu, bulunan, onset, harmonik, if (ozgu == 0) 0.0 else gO / ozgu, if (ozgu == 0) 0.0 else gS / ozgu)
            ham[l.id] = k
            if (ozgu >= EN_AZ_OZGU && k.bulunma < ZAYIF_ESIK) izYok += l.id
        }
        return karar(sesler.sortedBy { s -> eser.lines.indexOf(s) }.associate { it.id to ham.getValue(it.id) })
    }

    /** Enerji paylarını ([Kanit.guc] / toplam) hesaplar ve kararı verir. */
    fun karar(kanitlar0: Map<String, Kanit>): Sonuc {
        val top = kanitlar0.values.sumOf { it.guc }
        val kanitlar = kanitlar0.mapValues { it.value.copy(pay = if (top > 0) it.value.guc / top else 0.0) }
        val baskin = kanitlar.values.maxByOrNull { it.pay }?.takeIf { it.pay > 0 }
        val varlar = kanitlar.values.filter { it.var_ }.map { it.parti }
        val karar = when {
            baskin == null -> Karar.SOR
            varlar.size >= 2 -> Karar.COK_PARTILI
            // Tek parti: baskın pay ≥ %90 ve öbürlerinin her birinin bağımsız kanıtı eşiğin altında
            baskin.var_ && baskin.pay >= BASKIN_PAY && kanitlar.values.none { it.parti != baskin.parti && it.duzey >= 1 } -> Karar.TEK_PARTI
            else -> Karar.SOR
        }
        val partiler = when (karar) {
            Karar.COK_PARTILI -> varlar
            else -> listOfNotNull(baskin?.parti)
        }
        return Sonuc(kanitlar, karar, partiler, baskin?.parti)
    }

    private fun ilinti(a: DoubleArray, b: DoubleArray): Double {
        val ma = a.average(); val mb = b.average()
        var s = 0.0; var sa = 0.0; var sb = 0.0
        for (i in a.indices) { val x = a[i] - ma; val y = b[i] - mb; s += x * y; sa += x * x; sb += y * y }
        return if (sa < 1e-9 || sb < 1e-9) 0.0 else s / sqrt(sa * sb)
    }
}
