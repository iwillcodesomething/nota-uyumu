package com.notauyumu.core.align

import com.notauyumu.core.Score
import com.notauyumu.core.TimeStretch
import com.notauyumu.core.formaGoreAc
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
     * Görev 4 B: notaya göre zamanlanmış eserin ilk parti kaydı ortak ekseni kurar; eksen kaydın kendi zamanıdır (tempo
     * haritası). [form]: eserin formu, D.S./D.C. sonrası tekrarları kullanıcı seçmediyse kaydın yorumu alınmış hâli
     * (kayıttaki tekrarlar düşmesin). [capalar]: eserin açılmış hâlinde (tempo ayarı uygulanmış) zaman → kayıtta zaman,
     * eşleşen ölçü sınırlarında; [zamanla] bunlarla eseri kaydın zamanına taşır. Kayıt gerilmez, %100'de kendi hızında
     * çalar; şerit kaydı izler. Eskiden eksen notanın temposuydu (işaret yoksa 90) ve kayıt ona göre yavaşlatılıyordu.
     */
    class Eksen(val form: com.notauyumu.core.Form?, val capalar: List<Pair<Double, Double>>, val esleme: Esleme)

    /**
     * İlk parti kaydı için eksen ([kayitSuresi]: kaydın süresi, sn). Eser kayda göre zamanlanmışsa (`fromRecording`; eksen ana kayıttır) ya da kayıt
     * eşleşmezse null.
     */
    fun eksenKur(score: Score, act: BasicPitch.Activations, parti: String?, kayitSuresi: Double, time: (Int) -> Double = BasicPitch::frameToTime): Eksen? {
        if (score.fromRecording) return null
        val o = KayitAnalizi.analiz(score, act, time, zorlaPartiler = parti?.let { listOf(it) }) ?: return null
        val f = score.form
        val form = if (f != null && !f.bos && (f.dsOlcu != null || f.dcOlcu != null) && f.donusteTekrar == null && o.donusteTekrar) f.copy(donusteTekrar = true) else f
        val e = eslestir(score.copy(form = form).formaGoreAc(), o)
        // Çapalar: eşleşen ölçülerin başı ve sonu; iki eksende de artan olanlar (kayıt başka sırayla gidiyorsa atlanır).
        // İlk ölçünün başı ve son ölçünün sonu tahmin olup kaydın dışına taşabilir (ör. son ölçü kaydın bitiminden 1,2 sn
        // sonra biter); kaydın içine çekilir.
        val ham = e.ana.indices.flatMap { listOf(e.ana[it].first to e.kayit[it].first, e.ana[it].second to e.kayit[it].second) }
            .map { it.first to it.second.coerceIn(0.0, kayitSuresi) }.sortedBy { it.first }
        val capalar = ArrayList<Pair<Double, Double>>()
        for (c in ham) if (capalar.isEmpty() || (c.first > capalar.last().first + 1e-6 && c.second > capalar.last().second + 1e-6)) capalar += c
        if (capalar.size < 2) return null
        return Eksen(form, capalar, e)
    }

    /**
     * Açılmış eseri ([acik], form uygulanmış) [capalar] ile kaydın zamanına taşır: ölçüler, vuruşlar ve notalar parça parça
     * doğrusal eşlenir; çapaların dışında ortalama hızla sürer. Tempo kaydın ortalama temposu olur.
     */
    fun zamanla(acik: Score, capalar: List<Pair<Double, Double>>): Score {
        require(capalar.size >= 2)
        val (x0, y0) = capalar.first(); val (x1, y1) = capalar.last()
        val ortalama = (y1 - y0) / (x1 - x0)
        fun t(x: Double): Double {
            if (x <= x0) return y0 + (x - x0) * ortalama
            if (x >= x1) return y1 + (x - x1) * ortalama
            var lo = 0; var hi = capalar.size - 1
            while (hi - lo > 1) { val m = (lo + hi) / 2; if (capalar[m].first <= x) lo = m else hi = m }
            val (a, b) = capalar[lo]; val (c, d) = capalar[hi]
            return b + (x - a) / (c - a) * (d - b)
        }
        return acik.copy(
            lines = acik.lines.map { l -> l.copy(notes = l.notes.map { n -> val s = t(n.startSec); n.copy(startSec = s, durationSec = t(n.endSec) - s) }) },
            measures = acik.measures.map { m -> m.copy(startSec = t(m.startSec), endSec = t(m.endSec), beats = m.beats.map(::t)) },
            tempoBpm = if (acik.tempoBpm > 0) acik.tempoBpm / ortalama else acik.tempoBpm,
        )
    }

    /**
     * [anaEser]: ortak eksende zamanlanmış eser (ölçü sırası tekrarlar dâhil açılmış). [score]: notanın kendisi (OMR).
     * [act]: parti kaydının etkinlikleri. [parti]: kaydın partisi (null: otomatik bulunur).
     */
    fun esle(anaEser: Score, score: Score, act: BasicPitch.Activations, parti: String?, time: (Int) -> Double = BasicPitch::frameToTime): Esleme? {
        val o = KayitAnalizi.analiz(score, act, time, zorlaPartiler = parti?.let { listOf(it) }) ?: return null
        return eslestir(anaEser, o)
    }

    private fun eslestir(anaEser: Score, o: KayitAnalizi.Ozet): Esleme {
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
