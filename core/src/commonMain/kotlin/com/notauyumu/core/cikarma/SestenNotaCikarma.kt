package com.notauyumu.core.cikarma

import com.notauyumu.core.SwiftF0
import com.notauyumu.core.SwiftF0Sonuc
import com.notauyumu.core.dsp.PoliFazOrnekleme

/** Sesten çıkarılan nota: [basSn, sonSn) (sn, kaydın başından), MIDI perdesi, notanın karelerindeki ortalama perde güveni. */
data class CikanNota(val basSn: Double, val sonSn: Double, val midi: Int, val guven: Double)

/**
 * Tek parti kaydından nota çıkarma, EK3 X4 yol (A): SwiftF0 perde izi → perde izinden bölütleyici ([PerdeBolutleyici],
 * yalın) → öğrenilmiş nota başı ([NotaBasi]) → nota listesi. `scripts/x4_nota_olc.py`'nin "swiftf0_yalin_nb" satırının
 * saf Kotlin aktarımı; Android ve web aynı kod, ağ ve dış kütüphane yok. Altın test `SestenNotaCikarmaAltinTest`
 * (jvmTest; Python'la özellik, olasılık, nota karşılaştırması), duman `SestenNotaCikarmaTest` (commonTest, JVM + JS).
 *
 * 16 kHz dışındaki giriş Python'daki gibi `resample_poly` hesabıyla ([PoliFazOrnekleme]) 16 kHz'e çevrilir; akışlı
 * [com.notauyumu.core.dsp.YenidenOrnekleyici] ile duman kümesinde 511 notanın 2'si farklı eşleşiyordu (F1 %98,93 → %98,73;
 * fark yeniden örnekleyiciden, kalite farkı değil). Zarf ([PerdeBolutleyici.zarfDb]) özgün örnekleme hızında hesaplanır.
 * Uygulamaya henüz bağlı değil (E4 iş türü sonra).
 */
object SestenNotaCikarma {
    /** Ara çıktılar (test ve tanı için). */
    class Ayrinti(
        val x16: FloatArray,
        val perde: SwiftF0Sonuc,
        val yalin: List<CikanNota>,
        val ozellikler: NotaBasi.Ozellikler,
        val olasilik: DoubleArray,
        val notalar: List<CikanNota>,
    )

    /** [ses] mono, [sr] Hz → notalar (başa göre sıralı, örtüşmesiz). Boş seste boş liste. */
    fun cikar(ses: FloatArray, sr: Int): List<CikanNota> = if (ses.isEmpty()) emptyList() else ayrintili(ses, sr).notalar

    /**
     * [ilerleme] (0..1, artan) yeniden örnekleme, SwiftF0 pencereleri ve bölütleme adımlarında çağrılır; çıktı geri çağrı
     * olsa da olmasa da bit bit aynıdır. Geri çağrı iptal noktasıdır (Android işinde iptalde fırlatır).
     */
    fun ayrintili(ses: FloatArray, sr: Int, ilerleme: ((Double) -> Unit)? = null): Ayrinti {
        require(sr > 0) { "örnekleme hızı pozitif olmalı" }
        require(ses.isNotEmpty()) { "ses boş" }
        val x16 = if (sr == SwiftF0.ORNEKLEME) ses else PoliFazOrnekleme.donustur(ses, sr, SwiftF0.ORNEKLEME)
        ilerleme?.invoke(PAY_ORNEKLEME)
        val perde = SwiftF0.detect(x16, SwiftF0.ORNEKLEME, ilerleme = ilerleme?.let { f -> { o: Double -> f(PAY_ORNEKLEME + (PAY_PERDE - PAY_ORNEKLEME) * o) } })
        return perdeden(ses, sr, x16, perde, ilerleme)
    }

    // ilerleme payları (yaklaşık süre payı; yalnız gösterim)
    private const val PAY_ORNEKLEME = 0.05
    private const val PAY_PERDE = 0.8

    /** Perde izi elde iken zincirin kalanı (altın testte Python'un perde iziyle de koşturulur). */
    fun perdeden(ses: FloatArray, sr: Int, x16: FloatArray, perde: SwiftF0Sonuc, ilerleme: ((Double) -> Unit)? = null): Ayrinti {
        val zarf = PerdeBolutleyici.zarfDb(ses, sr)
        val yalin = PerdeBolutleyici.notalar(perde.zamanSn, perde.hz, perde.guven, zarf)
        ilerleme?.invoke(0.85)
        val oz = NotaBasi.ozellikler(x16, perde.zamanSn, perde.hz, perde.guven)
        ilerleme?.invoke(0.95)
        val p = NotaBasi.olasilik(oz)
        val sonuc = Ayrinti(x16, perde, yalin, oz, p, NotaBasi.uygula(yalin, p, perde = perde))
        ilerleme?.invoke(1.0)
        return sonuc
    }
}
