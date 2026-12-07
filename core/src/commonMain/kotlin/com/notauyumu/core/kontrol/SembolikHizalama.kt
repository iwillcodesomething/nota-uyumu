package com.notauyumu.core.kontrol

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * v5 F2 — kısmi kayıtta yer bulma, H3 (docs/arastirma/v5-F0-KONTROL.md): kayıttan çıkarılan nota dizisi ile partinin
 * yazılı nota dizisi arasında ARALIK tabanlı yerel hizalama (Smith–Waterman). Aralık kullanıldığı için genel ton ve sabit
 * kaymadan bağımsızdır (ton ayrıca [GenelTonKestirimi] ile). Karar: en iyi puanın, aynı kaydın karıştırılmış
 * dizileriyle elde edilen null dağılımına göre z değeri; eşik altında [YerSonucu.Bulunamadi] — DoD: yanlış yer yok.
 */
object SembolikHizalama {
    /** Kayıttan çıkarılan nota: ölçülen perde (MIDI, kesirli), başlangıç ve süre saniye. */
    data class KayitNotasi(val midi: Double, val basSn: Double, val sureSn: Double)

    /** Yazılı nota: indeks (parti içinde), ölçü, MIDI, süre (vuruş). */
    data class YaziliNota(val indeks: Int, val olcu: Int, val midi: Int, val sureVurus: Double)

    data class Eslesme(val kayit: Int, val yazili: Int)

    data class Sonuc(
        val yer: YerSonucu,
        val eslesmeler: List<Eslesme>,
        val puan: Double,
        val z: Double,
        /** Kayıt aralıklarının hizalamaya giren oranı (ilgisiz kayıtta yerel eşleşme kısa kalır). */
        val kapsama: Double,
        /** İkinci en iyi, birinciyle örtüşmeyen yerel eşleşmenin puanı (özdeş kıta/tekrar ayrımı). */
        val ikinciPuan: Double,
        /** İkinci en iyi eşleşmenin yolu (tur 2: özdeş bölüm kararı; tur 4: mutlak yolda da). */
        val ikinciYol: List<Eslesme> = emptyList(),
        /** Yer mutlak perde yolundan bulundu (aralık yolu bulamadı). */
        val mutlakYol: Boolean = false,
    )

    // Puanlama (aralık yarım ses farkı; süre oranı log farkı). Değerler F2 ön-kaydında; seçim külliyat dev yarısında.
    var ESLESME = 2.0
    var YAKIN = 0.5        // aralık farkı 1 yarım ses
    var UYUSMAZ = -1.5
    var BOSLUK = -1.2
    var SURE_AGIRLIK = 0.5
    var Z_ESIK = 4.0
    var NULL_SAYISI = 30
    /** z tek başına yetmedi: ilgisiz ama aynı üsluptaki melodide z eşiğe dayanıyordu (JS'te geçti, JVM'de geçmedi). */
    var KAPSAMA_ESIK = 0.6
    /** Aralık yolu bulamazsa mutlak perde yolu (ön-kayıt ek 1); eşiği dev'de, ilgisiz kayıtta yanlış yer 0 şartıyla. */
    var MUTLAK = true
    var Z_ESIK_MUTLAK = 2.0

    private fun aralik(a: Double, b: Double) = b - a

    private fun benzerlik(ka: Double, ya: Int, kSure: Double, ySure: Double): Double {
        val f = abs(round(ka) - ya)
        val p = when {
            f < 0.5 -> ESLESME
            f < 1.5 -> YAKIN
            else -> UYUSMAZ
        }
        val s = if (kSure > 0 && ySure > 0) -SURE_AGIRLIK * min(1.0, abs(ln(kSure / ySure)) / ln(2.0)) else 0.0
        return p + s
    }

    private class Tablo(val puan: Double, val iBit: Int, val jBit: Int, val yol: List<Eslesme>)

    /** Aralık dizileri üzerinde Smith–Waterman; en iyi yerel hizalama ve iz. */
    private fun sw(k: List<KayitNotasi>, y: List<YaziliNota>, tempoOrani: Double, yasak: Set<Int> = emptySet()): Tablo {
        val n = k.size - 1; val m = y.size - 1
        if (n < 1 || m < 1) return Tablo(0.0, 0, 0, emptyList())
        val h = Array(n + 1) { DoubleArray(m + 1) }
        val iz = Array(n + 1) { ByteArray(m + 1) } // 1 çapraz, 2 yukarı, 3 sol
        var en = 0.0; var ei = 0; var ej = 0
        for (i in 1..n) for (j in 1..m) {
            val ka = aralik(k[i - 1].midi, k[i].midi)
            val ya = y[j].midi - y[j - 1].midi
            val kS = k[i - 1].sureSn; val yS = y[j - 1].sureVurus * tempoOrani
            val c = if (j in yasak) Double.NEGATIVE_INFINITY else h[i - 1][j - 1] + benzerlik(ka, ya, kS, yS)
            val u = h[i - 1][j] + BOSLUK
            val l = h[i][j - 1] + BOSLUK
            val v = max(0.0, max(c, max(u, l)))
            h[i][j] = v
            iz[i][j] = when (v) { 0.0 -> 0; c -> 1; u -> 2; else -> 3 }
            if (v > en) { en = v; ei = i; ej = j }
        }
        val yol = ArrayList<Eslesme>()
        var i = ei; var j = ej
        while (i > 0 && j > 0 && h[i][j] > 0) {
            when (iz[i][j].toInt()) {
                1 -> { yol.add(Eslesme(i, j)); i--; j-- }
                2 -> i--
                3 -> j--
                else -> break
            }
        }
        if (yol.isNotEmpty()) yol.add(Eslesme(yol.last().kayit - 1, yol.last().yazili - 1))
        return Tablo(en, ei, ej, yol.reversed())
    }

    /**
     * v5 F2 (ön-kayıt ek 1): aralık yolu bulamadığında MUTLAK perde yolu. Korist yazılı tonda söyler (genel ton ±100 c);
     * kısa kayıtta (6–15 nota) aralık dizisi az bilgi taşır, mutlak perde iki katı kanıt verir. Kaydırma T ∈ {−1, 0, +1}
     * yarım ses (genel ton yarım sese yakınsa); null: kaydın perdeleri ve süreleri ayrı ayrı karıştırılır, null da aynı T
     * taramasıyla (adil). Karar: z ≥ [Z_ESIK_MUTLAK] ve kapsama ≥ [KAPSAMA_ESIK].
     */
    private fun mutlak(kayit: List<KayitNotasi>, yazili: List<YaziliNota>, t: Double, r: Random): Sonuc? {
        fun enIyi(k: List<KayitNotasi>) = (-1..1).map { T -> T to swMutlak(k, yazili, t, T) }.maxByOrNull { it.second.puan }!!
        val (enT, en) = enIyi(kayit)
        val perdeler = kayit.map { it.midi }; val sureler = kayit.map { it.sureSn }
        val nul = DoubleArray(NULL_SAYISI) {
            val p = perdeler.shuffled(r); val d = sureler.shuffled(r)
            enIyi(List(kayit.size) { i -> KayitNotasi(p[i], 0.0, d[i]) }).second.puan
        }
        val ort = nul.average()
        val ss = sqrt(nul.sumOf { (it - ort) * (it - ort) } / max(1, nul.size - 1)).coerceAtLeast(1e-6)
        val z = (en.puan - ort) / ss
        val kapsama = if (en.yol.size < 2) 0.0 else (en.yol.last().kayit - en.yol.first().kayit).toDouble() / (kayit.size - 1)
        if (z < Z_ESIK_MUTLAK || kapsama < KAPSAMA_ESIK || en.yol.size < 4) return null
        // tur 4 (docs/olcumler/v5-f2-tur4-onkayit.md): aralık yolundaki gibi ikinci aday — birincinin yazılı notaları yasak,
        // aynı kaydırma T (genel ton tek). Özdeş bölüm kararı motorda ([SembolikKontrolMotoru.Ayar.ozdesOran]).
        val ikinci = swMutlak(kayit, yazili, t, enT, en.yol.map { it.yazili }.toSet())
        val ilk = en.yol.first(); val son = en.yol.last()
        return Sonuc(YerSonucu.Bulundu(yazili[ilk.yazili].olcu, yazili[son.yazili].olcu, kayit[ilk.kayit].basSn), en.yol, en.puan, z,
            kapsama = kapsama, ikinciPuan = ikinci.puan, ikinciYol = ikinci.yol, mutlakYol = true)
    }

    /** Nota düzeyinde (aralık değil) Smith–Waterman; benzerlik |round(kayıt) − T − yazılı| ve süre oranı. */
    private fun swMutlak(k: List<KayitNotasi>, y: List<YaziliNota>, tempoOrani: Double, T: Int, yasak: Set<Int> = emptySet()): Tablo {
        val n = k.size; val m = y.size
        val h = Array(n + 1) { DoubleArray(m + 1) }
        val iz = Array(n + 1) { ByteArray(m + 1) }
        var en = 0.0; var ei = 0; var ej = 0
        for (i in 1..n) for (j in 1..m) {
            val f = abs(round(k[i - 1].midi) - T - y[j - 1].midi)
            val p = when { f < 0.5 -> ESLESME; f < 1.5 -> YAKIN; else -> UYUSMAZ }
            val kS = k[i - 1].sureSn; val yS = y[j - 1].sureVurus * tempoOrani
            val sp = if (kS > 0 && yS > 0) -SURE_AGIRLIK * min(1.0, abs(ln(kS / yS)) / ln(2.0)) else 0.0
            val c = if ((j - 1) in yasak) Double.NEGATIVE_INFINITY else h[i - 1][j - 1] + p + sp
            val u = h[i - 1][j] + BOSLUK
            val l = h[i][j - 1] + BOSLUK
            val v = max(0.0, max(c, max(u, l)))
            h[i][j] = v
            iz[i][j] = when (v) { 0.0 -> 0; c -> 1; u -> 2; else -> 3 }
            if (v > en) { en = v; ei = i; ej = j }
        }
        val yol = ArrayList<Eslesme>()
        var i = ei; var j = ej
        while (i > 0 && j > 0 && h[i][j] > 0) {
            when (iz[i][j].toInt()) {
                1 -> { yol.add(Eslesme(i - 1, j - 1)); i--; j-- }
                2 -> i--
                3 -> j--
                else -> break
            }
        }
        return Tablo(en, ei, ej, yol.reversed())
    }

    /** Kaydın yaklaşık tempo oranı (sn / vuruş): kayıt nota sürelerinin ortancası / yazılı süre ortancası. */
    private fun tempo(k: List<KayitNotasi>, y: List<YaziliNota>): Double {
        val a = k.map { it.sureSn }.sorted(); val b = y.map { it.sureVurus }.filter { it > 0 }.sorted()
        if (a.isEmpty() || b.isEmpty()) return 0.5
        return a[a.size / 2] / b[b.size / 2]
    }

    fun bul(kayit: List<KayitNotasi>, yazili: List<YaziliNota>, tohum: Int = 1): Sonuc {
        if (kayit.size < 4 || yazili.size < 4) return Sonuc(YerSonucu.Bulunamadi("kayıtta yeterli nota yok"), emptyList(), 0.0, 0.0, 0.0, 0.0)
        val t = tempo(kayit, yazili)
        val en = sw(kayit, yazili, t)
        val r = Random(tohum)
        // Null: kaydın ARALIKLARI ve süreleri ayrı ayrı karıştırılır (aralık dağılımı korunur; perde karıştırmak büyük
        // sıçramalar üretip null'u zayıflatıyor, ilgisiz ama aynı üslupta melodide z şişiyordu — test ilgisizKayittaBulamadim).
        val araliklar = (1 until kayit.size).map { kayit[it].midi - kayit[it - 1].midi }
        val sureler = kayit.map { it.sureSn }
        val nul = DoubleArray(NULL_SAYISI) {
            val a = araliklar.shuffled(r); val d = sureler.shuffled(r)
            var p = kayit[0].midi
            sw(List(kayit.size) { i -> if (i > 0) p += a[i - 1]; KayitNotasi(p, 0.0, d[i]) }, yazili, t).puan
        }
        val ort = nul.average()
        val ss = sqrt(nul.sumOf { (it - ort) * (it - ort) } / max(1, nul.size - 1)).coerceAtLeast(1e-6)
        val z = (en.puan - ort) / ss
        val kullanilan = en.yol.map { it.yazili }.toSet()
        val ikinciT = sw(kayit, yazili, t, kullanilan)
        val ikinci = ikinciT.puan
        val kapsama = if (en.yol.size < 2) 0.0 else (en.yol.last().kayit - en.yol.first().kayit).toDouble() / (kayit.size - 1)
        if (z < Z_ESIK || kapsama < KAPSAMA_ESIK || en.yol.size < 4) {
            if (MUTLAK) mutlak(kayit, yazili, t, Random(tohum + 1))?.let { return it }
            return Sonuc(YerSonucu.Bulunamadi("kayıt esere güvenle oturmadı"), emptyList(), en.puan, z, kapsama = kapsama, ikinciPuan = ikinci)
        }
        val ilk = en.yol.first(); val son = en.yol.last()
        val yer = YerSonucu.Bulundu(yazili[ilk.yazili].olcu, yazili[son.yazili].olcu, kayit[ilk.kayit].basSn)
        return Sonuc(yer, en.yol, en.puan, z, kapsama = kapsama, ikinciPuan = ikinci, ikinciYol = ikinciT.yol)
    }
}

/** Genel ton (DoD: notalar topluca kırmızı olmaz): eşleşen notalarda (ölçülen − yazılı) cent, Huber ortası. */
object GenelTonKestirimi {
    fun sabit(farkCent: List<Double>, k: Double = 50.0): Double? {
        if (farkCent.isEmpty()) return null
        var m = farkCent.sorted()[farkCent.size / 2]
        repeat(20) {
            var pay = 0.0; var payda = 0.0
            for (f in farkCent) { val r = f - m; val w = if (abs(r) <= k) 1.0 else k / abs(r); pay += w * f; payda += w }
            m = pay / payda
        }
        return m
    }
}
