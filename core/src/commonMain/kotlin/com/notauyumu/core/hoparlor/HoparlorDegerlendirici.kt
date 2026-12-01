package com.notauyumu.core.hoparlor

import com.notauyumu.core.PitchSample
import com.notauyumu.core.SoundKind
import com.notauyumu.core.SynthEvent
import com.notauyumu.core.VoiceLine

/**
 * Hoparlörlü söylemede mikrofon akışını perde örneklerine çevirir (2.5 + isteğe bağlı 2.4). Akış hâlindedir:
 * mikrofon ve hoparlöre giden referans blok blok verilir; her [adim] örnekte bir ölçüm üretilir.
 *
 * Zaman ekseni: referans örneği j hoparlörden çıkan eser zamanı j/sr + [baslangicSn] anıdır; kalibrasyonun ölçtüğü
 * gecikme d (çalma ve kayıt akışlarının başlangıç farkı dâhil) sonra mikrofona ulaşır. Korist duyduğu müzikle senkron
 * söyler: sesi de mikrofona yankıyla aynı anda ulaşır. Bu yüzden mikrofon örneği i, eser zamanı (i/sr − d) +
 * [baslangicSn] anına aittir; üretilen ölçümler bu zamanla yazılır (ayrıca gecikme telafisi gerekmez).
 *
 * [calan]: hoparlörden çalan perdeli olaylar (eser zamanında). [parti]: söylenen parti (hedefler).
 */
/** Vibrato ortalaması için kare sayısı (adım 512 / 22,05 kHz: 7 kare ≈ 160 ms ≈ bir vibrato periyodu). */
private const val ORTALAMA = 7
private const val MIN_ORAN_KARE = 20
/**
 * K-023: puan kapısı eşiği (dB). Ölçüm: sessiz oda +1,1…+5,3 (sentez, 4 parti) ve +4,7 (gerçek ses); orta ses
 * −1,0…−2,9 ve −1,8…−2,2; yüksek ses −3,3…−4,8. 0 dB bütün koşulları ayırıyor.
 */
const val ORAN_ESIK_DB: Double = 0.0

class HoparlorDegerlendirici(
    val sr: Int,
    private val kal: Kalibrasyon.Sonuc?,
    private val parti: VoiceLine,
    calan: List<SynthEvent>,
    private val baslangicSn: Double = 0.0,
    private val adim: Int = 512,
    private val aec: YankiSiler? = null,
    kanitDb: Double = HedefliPerdeSebep.kanitDb ?: 10.0,
    /** Çalınan sentez hoparlör tınısında mı (temel + 2. harmonik). */
    hoparlorTinisi: Boolean = true,
) {
    // Dolu sayılacak harmonik sayısı: tını + bozulma (kalibrasyonda ölçülen 2. harmonik düzeyi)
    private val calanHarmonik = when {
        !hoparlorTinisi -> 8
        (kal?.bozulmaDb ?: -60.0) > -30 -> 5
        (kal?.bozulmaDb ?: -60.0) > -45 -> 4
        else -> 3
    }
    private val bulucu = HedefliPerde(sr, kal, kanitDb = kanitDb, calanHarmonik = calanHarmonik)
    private val pencere = bulucu.pencere
    private val calanlar = calan.filter { it.kind == SoundKind.OTHER || it.kind == SoundKind.ACCOMPANIMENT || it.kind == SoundKind.OWN || it.kind == SoundKind.CUE }
        .sortedBy { it.startSec }
    private val gecikme = ((kal?.gecikmeSn ?: 0.0) * sr).toInt()
    private val mikHalka = FloatArray(pencere); private val refHalka = FloatArray(pencere)
    private val mikBuf = FloatArray(pencere); private val refBuf = FloatArray(pencere)
    private val refGecmis = FloatArray(pencere + gecikme + adim) // gecikmeli referans için halka
    private var refYaz = 0L
    private var sayac = 0
    private var okunan = 0L
    /** Nota bittikten sonra sönüm (sentezin bırakma süresi) boyunca da "çalıyor" sayılır; oda yankısının kuyruğunu
     *  ise bant bazında beklenen yankı gücü (HedefliPerde) karşılar. */
    private val kuyruk = 0.12

    private class Kayit(val t: Double, val midi: Double?, val guv: Boolean, val hedef: Int)
    private val sonKareler = ArrayDeque<Kayit>()

    private val oranlar = ArrayList<Double>()

    /**
     * Oturum boyunca, söylenmesi gereken bir nota varken koristin sesinin beklenen yankıya oranı (dB, medyan).
     * Kalibrasyon yoksa ya da henüz ölçüm yoksa null.
     */
    val koristYankiDb: Double? get() = if (oranlar.size < MIN_ORAN_KARE) null else oranlar.sorted()[oranlar.size / 2]

    /**
     * Puan güvenilir mi (UYUM #196, K-023): koristin sesi yankıdan [ORAN_ESIK_DB] daha güçlü değilse doğru notalar
     * yankının altında kalıp "yok" sayılabiliyor (gerçek sesle deney: orta seste haksız ceza %11–39). O zaman puan
     * gösterilmez. Ölçüm yoksa (kulaklık ya da kalibrasyonsuz) kapı açıktır.
     */
    val puanGuvenilir: Boolean get() = koristYankiDb.let { it == null || it >= ORAN_ESIK_DB }

    /** Hata ayıklama: kare kararlarının dökümü (yalnız [AYRINTI] açıkken). */
    val ayrinti = ArrayList<Triple<Double, HedefliPerde.Kare, String>>()

    /** Hedef notalar (parti) ve çalan perdeler: [t] eser zamanında. */
    private fun hedefler(t: Double): IntArray = parti.notes.filter { it.startSec <= t && it.endSec > t }.map { it.midi }.toIntArray()
    private fun calanlarAt(t: Double): IntArray {
        // [t] eser zamanı: mikrofona şimdi ulaşan yankı, hoparlörden eser zamanı t'de çıkan sestir (kuyruk ve pencere payı)
        val yarim = pencere / 2.0 / sr
        val a = t - kuyruk - yarim; val b = t + yarim
        return calanlar.filter { it.startSec < b && it.startSec + it.durSec > a }.map { it.midi }.distinct().toIntArray()
    }

    /** Bir blok işler; üretilen ölçümleri döner. [ref] aynı uzunlukta, hoparlöre aynı anda giden sinyal (yoksa null). */
    fun isle(mik: FloatArray, ref: FloatArray?): List<PitchSample> {
        val out = ArrayList<PitchSample>()
        if (aec != null) aec.hedefleriAyarla(hedefler(baslangicSn + okunan.toDouble() / sr - gecikme.toDouble() / sr))
        val temiz = if (aec != null && ref != null) aec.isle(mik, ref) else mik
        for (i in mik.indices) {
            refGecmis[(refYaz % refGecmis.size).toInt()] = ref?.get(i) ?: 0f
            refYaz++
            // Mikrofona şimdi ulaşan yankının kaynağı: gecikme kadar önceki referans
            val j = refYaz - 1 - gecikme
            val p = (okunan % pencere).toInt()
            mikHalka[p] = temiz[i]
            refHalka[p] = if (j >= 0) refGecmis[(j % refGecmis.size).toInt()] else 0f
            okunan++
            if (++sayac >= adim && okunan >= pencere) {
                sayac = 0
                val bas = (okunan % pencere).toInt() // en eski örnek
                for (k in 0 until pencere) { val q = (bas + k) % pencere; mikBuf[k] = mikHalka[q]; refBuf[k] = refHalka[q] }
                val t = baslangicSn + (okunan - pencere / 2 - gecikme).toDouble() / sr
                val kr = bulucu.kare(mikBuf, if (kal != null && ref != null) refBuf else null, hedefler(t), calanlarAt(t), adim.toDouble() / sr)
                bulucu.sonOranDb?.let { oranlar += it }
                // Vibrato ortalaması: kulak vibratolu sesi orta perdesinde duyar. Son [ORTALAMA] karenin ortalaması,
                // ortadaki karenin zamanına yazılır. Karelerin yarıdan fazlası güvenilmezse sonuç da güvenilmez.
                val hd = hedefler(t).maxOrNull() ?: -1
                sonKareler.addLast(Kayit(t, kr.midi, kr.guvenilir, hd)); if (sonKareler.size > ORTALAMA) sonKareler.removeFirst()
                if (sonKareler.size == ORTALAMA) {
                    val orta = sonKareler[ORTALAMA / 2]
                    // Yalnız aynı notaya (aynı hedefe) ait, güvenilir ve sesli kareler ortalanır; nota sınırı aşılmaz
                    val ayni = sonKareler.filter { it.hedef == orta.hedef && it.guv && it.midi != null }
                    val midi = if (orta.midi != null && orta.guv && ayni.isNotEmpty()) ayni.map { it.midi!! }.sorted().let { it[it.size / 2] } else orta.midi
                    out += PitchSample(orta.t, midi, orta.guv)
                }
                if (AYRINTI) ayrinti += Triple(t, kr, "hedef=${hedefler(t).toList()} calan=${calanlarAt(t).toList()}")
            }
        }
        return out
    }
}
