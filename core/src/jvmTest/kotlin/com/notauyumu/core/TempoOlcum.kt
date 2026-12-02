package com.notauyumu.core

import java.util.Random
import kotlin.math.abs

/**
 * Görev 3 EK §1.2: tempo ölçümünün saf (ses dosyası gerektirmeyen) parçaları. Birim testleri: TempoOlcumTest.
 */
object TempoOlcum {
    /** Bir notanın doğru başlangıç adayı: zaman (sn) ve güç (yükselişin büyüklüğü). */
    data class Aday(val t: Double, val guc: Double)

    /**
     * Her notaya en çok bir aday seçer; seçilen zamanlar nota sırasıyla kesin artan olur (aynı başlangıçlı akor
     * notaları ayrı partilerde ayrı çağrılır). Toplam güç en büyük yapılır; aday seçilmeyen nota "belirsiz"dir (null).
     * [adaylar]`[i]` i. notanın adayları.
     */
    fun eslestir(adaylar: List<List<Aday>>): List<Double?> {
        data class Kayit(val t: Double, val deger: Double, val nota: Int, val aday: Int, val onceki: Kayit?)
        val tum = ArrayList<Kayit>()
        val secilen = arrayOfNulls<Kayit>(adaylar.size)
        var enIyi: Kayit? = null
        for ((i, c) in adaylar.withIndex()) {
            val yeni = ArrayList<Kayit>()
            for ((j, a) in c.withIndex()) {
                var once: Kayit? = null
                for (k in tum) if (k.t < a.t - 1e-6 && (once == null || k.deger > once.deger)) once = k
                yeni += Kayit(a.t, a.guc + (once?.deger ?: 0.0), i, j, once)
            }
            tum += yeni
            for (k in yeni) if (enIyi == null || k.deger > enIyi.deger) enIyi = k
        }
        val out = arrayOfNulls<Double>(adaylar.size)
        var k = enIyi
        while (k != null) { out[k.nota] = k.t; k = k.onceki }
        return out.toList()
    }

    /**
     * G5 T9, yöntem C (f0 değişimi): [fark]`[f]` = log(notanın perdesinin gücü) − log(önceki perdenin gücü), kare başına
     * ([fps] kare/sn, [t0] ilk karenin zamanı). Fark eksiden artıya geçip en az [sure] sn artıda kalan her geçiş bir aday;
     * zaman doğrusal ara değerle, güç geçişten sonraki ortalama fark − önceki ortalama fark. Legato perde geçişinde enerji
     * tepkisi olmadığı için A ve B'nin kaçırdığı başlangıçları verir.
     */
    fun perdeGecisleri(fark: DoubleArray, fps: Double, t0: Double, sure: Double = 0.06): List<Aday> {
        val k = maxOf(1, (sure * fps).toInt())
        val out = ArrayList<Aday>()
        for (f in 1 until fark.size - k) {
            if (!(fark[f - 1] < 0 && fark[f] >= 0)) continue
            if ((f until f + k).any { fark[it] < 0 }) continue
            val once = (maxOf(0, f - k) until f).map { fark[it] }.average()
            val sonra = (f until f + k).map { fark[it] }.average()
            val x = (f - 1) + (-fark[f - 1]) / (fark[f] - fark[f - 1])
            out += Aday(t0 + x / fps, sonra - once)
        }
        return out
    }

    /**
     * G5 T9: üç yöntemin uzlaşması. [a]: spektral akı tepeleri, [b]: perdeye özgü enerji yükselişi, [c]: perde geçişi. İki
     * yöntemin [tol] sn içinde uyuştuğu her an bir uzlaşma adayıdır (zamanı: varsa A'nınki, akı en keskini; yoksa C'ninki);
     * gücü uyuşan B ve C adaylarının güçlerinin toplamı. Birbirine [tol]'dan yakın uzlaşmalar birleştirilir.
     */
    fun uzlas(a: List<Double>, b: List<Aday>, c: List<Aday>, tol: Double = 0.03): List<Aday> {
        val out = ArrayList<Aday>()
        fun ekle(t: Double, g: Double) {
            val i = out.indexOfFirst { abs(it.t - t) <= tol }
            if (i >= 0) { if (g > out[i].guc) out[i] = Aday(out[i].t, g) } else out += Aday(t, g)
        }
        for (x in a) {
            val bb = b.filter { abs(it.t - x) <= tol }.maxByOrNull { it.guc }
            val cc = c.filter { abs(it.t - x) <= tol }.maxByOrNull { it.guc }
            if (bb != null || cc != null) ekle(x, (bb?.guc ?: 0.0) + (cc?.guc ?: 0.0))
        }
        for (y in c) {
            val bb = b.filter { abs(it.t - y.t) <= tol }.maxByOrNull { it.guc } ?: continue
            if (a.none { abs(it - y.t) <= tol }) ekle(y.t, bb.guc + y.guc)
        }
        return out.sortedBy { it.t }
    }

    /**
     * [n]'nin perdeye özgü yükselişini verebilecek en yakın başka notaya uzaklık (sn): aynı perdeli ya da bir oktav pes
     * (2. harmoniği [n]'nin perdesinde) notalar, [n] ile aynı anda başlayanlar (unison/oktav akor) hariç. Yoksa 99.
     */
    fun komsuUzaklik(n: Note, notalar: List<Note>): Double =
        notalar.filter { it !== n && (it.midi == n.midi || it.midi == n.midi - 12) && abs(it.startSec - n.startSec) > 0.03 }
            .minOfOrNull { abs(it.startSec - n.startSec) } ?: 99.0

    /**
     * Tempo ölçümü için ölçü aralıkları. Aralık yalnız notadaki numarası ardışık giden ölçüleri kapsar: form açılımında
     * (tekrar, D.S.) sıçrama noktasını aşan aralık "81–61" gibi ters etiket verir ve iki ayrı yeri karıştırır (EK B3).
     * Türler: düz (8 ölçü), değişim (yavaşlama/hızlanma), fermata (önce 1, sonra 2 ölçü).
     */
    fun bolumSec(e: Score): List<Pair<String, IntRange>> {
        val m = e.measures
        if (m.isEmpty()) return emptyList()
        val t = m.map { o -> val q = if (o.quarters > 0) o.quarters else o.beats.size.toDouble().coerceAtLeast(1.0); q * 60 / (o.endSec - o.startSec).coerceAtLeast(0.05) }
        val med = t.sorted()[t.size / 2]
        fun ardisik(r: IntRange) = r.first >= 0 && r.last < m.size && (r.first until r.last).all { i ->
            val a = m[i].label.toIntOrNull(); val b = m[i + 1].label.toIntOrNull()
            a != null && b != null && b == a + 1
        }
        val out = ArrayList<Pair<String, IntRange>>()
        val dn = minOf(8, m.size)
        (0..m.size - dn).filter { ardisik(it until it + dn) }.minByOrNull { i -> (i until i + dn).sumOf { abs(t[it] / med - 1) } }
            ?.let { out += "duz" to (it until it + dn) }
        val ts = t.indices.map { i -> val v = (maxOf(0, i - 1)..minOf(t.size - 1, i + 1)).map { t[it] }.sorted(); v[v.size / 2] / med }
        (1 until ts.size - 1).firstOrNull { i -> abs(ts[i] - 1) > 0.15 && abs(ts[i + 1] - 1) > 0.15 && (ts[i] < 1) == (ts[i + 1] < 1) && ardisik(maxOf(0, i - 1)..minOf(m.size - 1, i + 2)) }
            ?.let { out += "degisim" to (maxOf(0, it - 1)..minOf(m.size - 1, it + 2)) }
        (1 until t.size - 2).firstOrNull { i -> t[i] / med < 0.6 && t[i - 1] / med > 0.8 && t[i + 1] / med > 0.8 && ardisik(i - 1..minOf(m.size - 1, i + 2)) }
            ?.let { out += "fermata" to (it - 1..minOf(m.size - 1, it + 2)) }
        return out
    }

    /** Aralığın etiketi: ilk ve son ölçünün notadaki numarası. */
    fun etiket(e: Score, r: IntRange) = "${e.measures[r.first].label}–${e.measures[r.last].label}"

    fun yuzde(x: List<Double>, p: Double): Double = if (x.isEmpty()) Double.NaN else x.sorted()[((x.size - 1) * p).toInt()]

    /**
     * Hata istatistiği (mutlak hatalar, ms; kırpılmadan). Medyan ve %95 için bootstrap %95 güven aralığı (1000 yeniden
     * örnekleme, sabit tohum). Kaçırma: |hata| > 300 ms.
     */
    fun istatistik(hatalar: List<Double>, tohum: Long = 1): Map<String, Any?> {
        val n = hatalar.size
        if (n == 0) return linkedMapOf("n" to 0)
        val r = Random(tohum)
        val med = ArrayList<Double>(); val p95 = ArrayList<Double>()
        repeat(1000) {
            val o = List(n) { hatalar[r.nextInt(n)] }
            med += yuzde(o, 0.5); p95 += yuzde(o, 0.95)
        }
        return linkedMapOf(
            "n" to n,
            "medyan" to yuzde(hatalar, 0.5), "medyanGA" to listOf(yuzde(med, 0.025), yuzde(med, 0.975)),
            "p95" to yuzde(hatalar, 0.95), "p95GA" to listOf(yuzde(p95, 0.025), yuzde(p95, 0.975)),
            "ellimsIcinde" to hatalar.count { it <= 50 }.toDouble() / n,
            "kacirma" to hatalar.count { it > 300 }.toDouble() / n,
        )
    }

    /** Güven aralığına göre karar: aralığın tamamı hedefin altındaysa "tuttu", tamamı üstündeyse "tutmadı", yoksa "belirsiz". */
    fun karar(ga: List<Double>?, hedef: Double): String = when {
        ga == null || ga.size < 2 || ga.any { it.isNaN() } -> "belirsiz"
        ga[1] <= hedef -> "tuttu"
        ga[0] > hedef -> "tutmadı"
        else -> "belirsiz"
    }
}
