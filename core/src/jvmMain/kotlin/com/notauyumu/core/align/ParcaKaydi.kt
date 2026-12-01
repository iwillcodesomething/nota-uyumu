package com.notauyumu.core.align

import com.notauyumu.core.Score
import com.notauyumu.core.TimeStretch
import com.notauyumu.core.transcribe.BasicPitch

/**
 * Ek görev 3 §4: ayrı parti kayıtları. Her kayıt kendi partisine ayrı ayrı eşlenir ve ölçü ölçü, perde bozulmadan
 * (WSOLA) eserin ortak zaman eksenine (eserin zamanlandığı ana kayıt) gerilir. Sonuç, eşlik gibi eş zamanlı çalınabilen
 * bir ses: paket biçimi değişmez (`sesler[]`, `parti`, `kayma`), oynatıcılar ek bir şey bilmek zorunda değildir.
 */
object ParcaKaydi {
    /** Ana zaman ekseninde ölçü geçişleri (sn) ve parti kaydında karşılıkları. */
    class Esleme(val ana: List<Pair<Double, Double>>, val kayit: List<Pair<Double, Double>>, val etiketler: List<String>, val ozet: KayitAnalizi.Ozet)

    /**
     * [anaEser]: ortak eksende zamanlanmış eser (ölçü sırası tekrarlar dâhil açılmış). [score]: notanın kendisi (OMR).
     * [act]: parti kaydının etkinlikleri. [parti]: kaydın partisi (null: otomatik bulunur).
     */
    fun esle(anaEser: Score, score: Score, act: BasicPitch.Activations, parti: String?, time: (Int) -> Double = BasicPitch::frameToTime): Esleme? {
        val o = KayitAnalizi.analiz(score, act, time, zorlaPartiler = parti?.let { listOf(it) }) ?: return null
        // Aynı etiketin k'inci geçişi ↔ k'inci geçişi (tekrarlar sırayla eşleşir)
        val kayitGecis = HashMap<String, ArrayList<Pair<Double, Double>>>()
        for (m in o.eser.measures) kayitGecis.getOrPut(m.label) { ArrayList() } += m.startSec to m.endSec
        val sayac = HashMap<String, Int>()
        val ana = ArrayList<Pair<Double, Double>>(); val kay = ArrayList<Pair<Double, Double>>(); val et = ArrayList<String>()
        for (m in anaEser.measures) {
            val k = sayac.getOrDefault(m.label, 0); sayac[m.label] = k + 1
            val g = kayitGecis[m.label]?.getOrNull(k) ?: continue
            ana += m.startSec to m.endSec; kay += g; et += m.label
        }
        return Esleme(ana, kay, et, o)
    }

    /**
     * Parti kaydını ([ses], [sr]) ana eksene gerer. Dönen ses ana eksende 0'dan başlar; eşleşmeyen ölçüler sessiz.
     * Ölçü sınırlarında 10 ms geçiş yapılır.
     */
    fun ger(ses: FloatArray, sr: Int, e: Esleme): FloatArray {
        val son = e.ana.maxOfOrNull { it.second } ?: return FloatArray(0)
        val out = FloatArray((son * sr).toInt() + sr)
        val gecis = (0.01 * sr).toInt()
        for (i in e.ana.indices) {
            val (a0, a1) = e.ana[i]; val (k0, k1) = e.kayit[i]
            if (a1 - a0 < 0.05 || k1 - k0 < 0.05) continue
            val s0 = (k0 * sr).toInt().coerceIn(0, ses.size); val s1 = (k1 * sr).toInt().coerceIn(s0, ses.size)
            if (s1 - s0 < sr / 20) continue
            // Geçiş için iki yanda kısa pay
            val p0 = maxOf(0, s0 - gecis); val p1 = minOf(ses.size, s1 + gecis)
            val hiz = (k1 - k0) / (a1 - a0)
            val gerilmis = if (kotlin.math.abs(hiz - 1) < 0.01) ses.copyOfRange(p0, p1) else TimeStretch.stretch(ses.copyOfRange(p0, p1), sr, hiz)
            val hedef0 = (a0 * sr).toInt() - ((s0 - p0) / hiz).toInt()
            for (j in gerilmis.indices) {
                val t = hedef0 + j
                if (t !in out.indices) continue
                val kenar = minOf(1.0, j.toDouble() / gecis, (gerilmis.size - 1 - j).toDouble() / gecis).toFloat()
                out[t] += gerilmis[j] * kenar
            }
        }
        return out
    }
}
