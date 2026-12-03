package com.notauyumu.core.align

import com.notauyumu.core.AltParti
import com.notauyumu.core.Score
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.transcribe.BasicPitch
import kotlin.math.abs

/**
 * EK3 X3 madde 4: tek parti algılama (EK2 E2) alt partilerle. Parti kaydı önce alt partileri birleşmiş eserde
 * ([AltParti.anaGorunum]) değerlendirilir; bulunan parti bölünmüşse "Tenor 1 mi, Tenor 2 mi?" için bir öneri üretilir.
 * Son kararı hazırlayan verir (uygulama her zaman sorar).
 *
 * Öneri (notayla benzerlik): kayıt, birleşik eserle bulunan eşlemeyle (aynı DTW yolu) alt partilerin zamanına taşınır.
 * İki alt partinin aynı anda farklı perde söylediği her yerde (ayırt eden nota çifti) kayıttaki etkinlik karşılaştırılır:
 * üst notanın etkinliği alt notanınkinden yüksekse o an 1. alt parti, düşükse 2. alt parti lehinedir (alt sesin üst
 * harmoniği temel perdesinden zayıf duyulur). Çiftler örtüşme süresiyle ağırlıklanır. Ayırt eden çift yoksa (alt partiler
 * aynı notaları söylüyor, yol (b)) öneri yoktur: kayıt iki alt partiye de uyar.
 */
object AltPartiOnerisi {
    /** Ayırt eden çiftin en kısa örtüşmesi (sn). */
    var EN_KISA_SN = 0.12
    /** Kenar payı (sn): hizalama kaymaları örtüşmenin başında ve sonunda yok sayılır. */
    var KENAR_SN = 0.03
    /** Benzerlik için "duyulan nota" eşiği (Basic Pitch kare etkinliği). */
    var DUYULAN = 0.3f

    /**
     * [grup]: alt partileri bölünmüş parti; [hatlar]: 1. ve 2. alt parti; [oneri]: önerilen alt partinin hattı (null:
     * ayırt eden nota yok ya da kanıt dengede). [lehte]: −1..1 (pozitif: 1. alt parti). [benzerlik]: her alt partinin
     * ayırt eden notalarının kayıtta duyulan payı (0..1). [ayirtEden]: ayırt eden çift sayısı.
     */
    data class Oneri(val grup: String, val hatlar: List<String>, val oneri: String?, val lehte: Double, val benzerlik: List<Double>, val ayirtEden: Int) {
        /** Alt partiler bu kayıtta ayırt edilemiyor (aynı notalar). */
        val ayni: Boolean get() = ayirtEden == 0
        /** Önerilen alt partinin numarası (1/2) ya da null. */
        val no: Int? get() = oneri?.let { hatlar.indexOf(it) + 1 }
    }

    /** Parti kaydı analizi: birleşik eserdeki özet ve (bulunan parti bölünmüşse) alt parti önerisi. */
    data class Sonuc(val ozet: KayitAnalizi.Ozet?, val oneri: Oneri?)

    /**
     * [score]: alt partili eser. Alt parti yoksa yalnız olağan analiz ([KayitAnalizi.analiz]) yapılır. Özet birleşik
     * eserin hat kimlikleriyle döner (grup kimliği = birleşik hattın kimliği).
     */
    fun analiz(score: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime): Sonuc {
        val ana = AltParti.anaGorunum(score)
        if (ana === score) return Sonuc(KayitAnalizi.analiz(score, act, time), null)
        val e = KayitAnalizi.eslesme(ana, act, time) ?: return Sonuc(null, null)
        val o = KayitAnalizi.analiz(ana, act, time, es = e) ?: return Sonuc(null, null)
        val g = o.partiler.singleOrNull { id -> ana.lines.firstOrNull { it.id == id }?.accompaniment == false }
        val grup = AltParti.gruplar(score).firstOrNull { it.grup == g } ?: return Sonuc(o, null)
        return Sonuc(o, oner(score, grup, e, act, time))
    }

    /** [e]: birleşik eserle bulunan eşleme; alt partiler aynı yolla kaydın zamanına taşınır. */
    fun oner(score: Score, grup: AltParti.Grup, e: KayitAnalizi.Eslesme, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime): Oneri {
        val acik = ScoreAligner.retime(ScoreAligner.transpose(score.formaGoreAc(e.donusteTekrar), e.match.semitones), e.match.alignment)
        val h1 = acik.lines.first { it.id == grup.hatlar[0] }.notes
        val h2 = acik.lines.first { it.id == grup.hatlar[1] }.notes
        val zaman = DoubleArray(act.nFrames) { time(it) }
        fun kare(t: Double): Int { var lo = 0; var hi = zaman.size; while (lo < hi) { val m = (lo + hi) ushr 1; if (zaman[m] < t) lo = m + 1 else hi = m }; return lo }
        fun etkinlik(midi: Int, a: Double, b: Double): Double? {
            val p = midi - BasicPitch.MIDI_OFFSET
            if (p !in 0 until BasicPitch.N_PITCH) return null
            val f0 = kare(a + KENAR_SN); val f1 = minOf(act.nFrames, kare(b - KENAR_SN))
            if (f1 - f0 < 2) return null
            var s = 0.0
            for (f in f0 until f1) s += act.note[f][p]
            return s / (f1 - f0)
        }
        var v = 0.0; var w = 0.0; var n = 0
        val duy = DoubleArray(2); val top = DoubleArray(2)
        for (a in h1) for (b in h2) {
            if (a.midi == b.midi) continue
            val bas = maxOf(a.startSec, b.startSec); val son = minOf(a.endSec, b.endSec)
            if (son - bas < EN_KISA_SN) continue
            val s1 = etkinlik(a.midi, bas, son) ?: continue
            val s2 = etkinlik(b.midi, bas, son) ?: continue
            // 1. alt partinin notası 2.'ninkinden belirgin duyuluyorsa 1. lehine (ses geçişinde de aynı: kimin notası duyuluyor)
            val d = s1 - s2
            val sure = son - bas
            v += d * sure; w += sure; n++
            top[0] += sure; top[1] += sure
            if (s1 >= DUYULAN) duy[0] += sure
            if (s2 >= DUYULAN) duy[1] += sure
        }
        val lehte = if (w > 0) (v / w).coerceIn(-1.0, 1.0) else 0.0
        val oneri = when {
            n == 0 || abs(lehte) < 1e-6 -> null
            lehte > 0 -> grup.hatlar[0]
            else -> grup.hatlar[1]
        }
        return Oneri(grup.grup, grup.hatlar, oneri, lehte, listOf(if (top[0] > 0) duy[0] / top[0] else 0.0, if (top[1] > 0) duy[1] / top[1] else 0.0), n)
    }
}
