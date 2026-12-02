package com.notauyumu.core

import kotlin.math.abs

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
) {
    /** [zaman] her karenin eser zamanı (sn); [olasilik] kare × 88 perde (MIDI 21–108). */
    class NotaKaniti(val zaman: DoubleArray, val olasilik: Array<FloatArray>)

    private val oburSirali = obur.sortedBy { it.startSec }

    /** Son [duzelt] çağrısının sayıları: şüpheli nota, Basic Pitch'e bakılan, düzeltilen. */
    var supheli = 0; private set
    var bakilan = 0; private set
    var duzeltilen = 0; private set

    fun duzelt(ornekler: List<PitchSample>): List<PitchSample> {
        supheli = 0; bakilan = 0; duzeltilen = 0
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
        if (sinirDenetimi) sinir(out, sirali)
        return out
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

    private companion object { val OKTAVLAR = intArrayOf(-12, 12, -24, 24) }
}
