package com.notauyumu.core

import kotlin.math.round

/**
 * K-082 yöntem D (ön-kayıt EK 1, "SW" girdisi): canlı göstergede sonuç zincirinin ölçüm adımının gerçek zamanlı karşılığı.
 * Kare perdesi YIN yerine SwiftF0 akışından ([SwiftF0Akis], sesli eşik [X2Ayar.SESLI_ESIK]); kare ızgarası ve [HedefliAkis]
 * kuralı aynen (YIN 1024/512 ızgarası: her [blok]'luk mikrofon bloğu bir kare, zamanı pencerenin ortası). Çıktı
 * `HedefliOlcer(kaynak = SWIFTF0)` ile aynı karelerdir (toplu SwiftF0 = akış SwiftF0; `CanliSwiftGirdiTest`).
 *
 * SwiftF0 bir kareyi [SwiftF0.GECIKME_MS] sonra kesinleştirir ve her beslemede ağı yeniden çalıştırır; bu yüzden bloklar
 * [toplaBlok] adet biriktirilip birlikte beslenir (işlem yükü ↔ gecikme). Bir kare, SwiftF0 karesi kesinleşince çıkar:
 * o zamana kadar bloğu ve eser zamanı kuyrukta bekler, [hedefli] da aynı gecikmeyle beslenir (pencere ölçümdeki gibi kareyle
 * eşzamanlı kalır). Tek iş parçacığından kullanılmalı.
 *
 * @param sr mikrofon bloklarının hızı (analiz hızı, 22 050 Hz)
 * @param hedefli hedef bilgili karar (kulaklıklı / eşliksiz söyleme); null ise kör SwiftF0 perdesi
 */
class CanliSwiftGirdi(
    private val sr: Int,
    private val hedefli: HedefliAkis?,
    private val blok: Int = 512,
    private val pencere: Int = 1024,
    val toplaBlok: Int = 4,
    private val sesliEsik: Double = X2Ayar.SESLI_ESIK,
) {
    private val akis = SwiftF0.akis()
    private val bekleyenBlok = ArrayDeque<FloatArray>()
    private val bekleyenT = ArrayDeque<Double>()
    private val bekleyenTk = ArrayDeque<Double>()
    private var toplanan = FloatArray(0)
    private var toplananN = 0
    private var blokSayisi = 0L
    // Kesinleşen SwiftF0 kareleri (yalnız henüz gerekebilecek kuyruk; [swTaban] ilk tutulan karenin indisi)
    private val swHz = ArrayList<Double>()
    private val swGuven = ArrayList<Double>()
    private var swTaban = 0
    private var onceki: FloatArray? = null

    /** Akışın sabit gecikmesi (sn): SwiftF0 ileri bakışı + toplama bekleyişi (en kötü). */
    val gecikmeSn: Double get() = SwiftF0.GECIKME_MS / 1000 + toplaBlok * blok.toDouble() / sr

    /**
     * Yeni mikrofon bloğu ([blok] örnek) ve o karenin eser zamanı [t] (pencerenin ortası; gecikme telafisi çağıranda).
     * Kesinleşen kareleri (zaman sırasıyla, 0 ya da daha çok) döndürür.
     */
    fun ekle(x: FloatArray, t: Double): List<PitchSample> {
        require(x.size == blok) { "blok $blok örnek olmalı" }
        blokSayisi++
        bekleyenBlok.addLast(x); bekleyenT.addLast(t)
        // HedefliOlcer ile aynı: karenin kayıt zamanı = pencerenin ortası
        bekleyenTk.addLast((blokSayisi * blok - pencere / 2.0) / sr)
        if (toplanan.size < toplaBlok * blok) toplanan = FloatArray(toplaBlok * blok)
        x.copyInto(toplanan, toplananN); toplananN += blok
        if (toplananN >= toplaBlok * blok) { isle(akis.besle(toplanan.copyOf(toplananN), sr)); toplananN = 0 }
        return bosalt(false)
    }

    /** Akış sonu: kalan kareler. */
    fun bitir(): List<PitchSample> {
        if (toplananN > 0) { isle(akis.besle(toplanan.copyOf(toplananN), sr)); toplananN = 0 }
        isle(akis.bitir())
        return bosalt(true)
    }

    private fun isle(r: SwiftF0Sonuc) { for (i in 0 until r.size) { swHz += r.hz[i]; swGuven += r.guven[i] } }

    private fun bosalt(son: Boolean): List<PitchSample> {
        val out = ArrayList<PitchSample>()
        val mevcut = swTaban + swHz.size
        while (bekleyenBlok.isNotEmpty()) {
            val tk = bekleyenTk.first()
            val i = round(tk / SwiftF0.KARE_SN).toInt().coerceAtLeast(0)
            if (i >= mevcut && !son) break
            val j = (if (i >= mevcut) mevcut - 1 else i) - swTaban
            val kor = if (j in swHz.indices && swGuven[j] >= sesliEsik && swHz[j] > 0) Pitch.freqToMidi(swHz[j]) else null
            val x = bekleyenBlok.removeFirst(); val t = bekleyenT.removeFirst(); bekleyenTk.removeFirst()
            hedefli?.ekle(x)
            // K-123: pencere (önceki blok + bu blok) düzeyi, canlı renk için
            var e = 0.0
            for (v in x) e += v.toDouble() * v
            onceki?.let { for (v in it) e += v.toDouble() * v }
            val duzey = kotlin.math.sqrt(e / (x.size + (onceki?.size ?: 0)))
            onceki = x
            out += (hedefli?.karar(t, kor) ?: PitchSample(t, kor)).copy(duzey = duzey)
            // Geride kalan SwiftF0 karelerini bırak (sonraki kare en erken bu indisten başlar)
            val at = (i - 1 - swTaban).coerceAtMost(swHz.size)
            if (at > 64) { swHz.subList(0, at).clear(); swGuven.subList(0, at).clear(); swTaban += at }
        }
        return out
    }
}
