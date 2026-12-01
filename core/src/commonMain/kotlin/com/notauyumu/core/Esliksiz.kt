package com.notauyumu.core

/**
 * Eşliksiz söyle (K-024): kulaklık yokken söyleme. Ön sayımda yalnız kendi partinin ilk notası (istenirse öbür
 * partilerin o andaki notalarıyla akor) çalar, sonra uygulama tamamen susar. Tempo ekranda görsel vuruşla verilir.
 * Mikrofon yalnız koristi duyar; puanlama kulaklıklı yolla aynıdır.
 */
object Esliksiz {
    /** Eşliksiz oturumun karışımı: metronom, eşlik, kayıt ve kendi partin kapalı; ön sayımda başlangıç notası. */
    val MIX = MixSettings(
        ownGain = 0f, othersGain = 0.5f, metronome = false, countIn = true, startingPitch = true,
        backingGain = 0f, accompanimentGain = 0f,
    )

    /** Sentezleyicinin nota bırakma süresi (SynthRenderer: 0,08 sn) ve güvenlik payı. */
    private const val BIRAKMA_SN = 0.1

    /**
     * Eşliksiz oturumun çalma planı. Yalnız CUE (kendi partinin ilk notası) ve [akor] istenirse öbür söylenen
     * partilerin aynı andaki notaları (OTHER, CUE ile aynı süre) vardır; tık, eşlik ve parti notası yoktur.
     * Uzunluk ve ön sayım ArrangementBuilder ile aynıdır: motor eserin sonuna kadar sessizce çalar (saat kaynağı).
     */
    fun duzen(score: Score, lineId: String, fromSec: Double, untilSec: Double, akor: Boolean): Arrangement {
        val temel = ArrangementBuilder.build(score, lineId, MIX.copy(othersGain = 0f), fromSec, untilSec)
        val ipucu = temel.events.filter { it.kind == SoundKind.CUE }
        val ilk = score.lines.firstOrNull { it.id == lineId }?.notes?.firstOrNull { it.endSec > fromSec + 1e-6 && it.startSec < untilSec }
        val akorOlaylari = if (!akor || ilk == null || ipucu.isEmpty()) emptyList() else {
            val t = maxOf(fromSec, ilk.startSec) + 1e-6
            score.lines.filter { it.id != lineId && !it.accompaniment }
                .mapNotNull { l -> l.notes.firstOrNull { it.startSec <= t && it.endSec > t } }
                .map { SynthEvent(ipucu[0].startSec, ipucu[0].durSec, it.midi, SoundKind.OTHER) }
        }
        return temel.copy(events = (ipucu + akorOlaylari).sortedBy { it.startSec })
    }

    /** Planın son sesinin bittiği oynatma anı (sn); bundan sonra çıkış tamamen sessizdir. */
    fun sessizlikBaslangici(arr: Arrangement): Double =
        arr.events.maxOfOrNull { it.startSec + it.durSec + BIRAKMA_SN } ?: 0.0

    /** Görsel vuruş: eser zamanı [t], ölçüdeki sırası [sira] (1 tabanlı), ölçüdeki vuruş sayısı [sayi]. */
    data class Vurus(val t: Double, val sira: Int, val sayi: Int, val onSayim: Boolean) {
        val guclu: Boolean get() = sira == 1
    }

    /**
     * Ön sayım ve çalışılan aralıktaki bütün vuruşlar (eser zamanı, artan). Ön sayım vuruşları ArrangementBuilder'ın
     * tıklarıyla aynı anlardadır; aralıktaki vuruşlar ölçülerin vuruşlarıdır (tempo haritası dâhil).
     */
    fun vuruslar(score: Score, fromSec: Double, untilSec: Double, countInSec: Double): List<Vurus> {
        val out = ArrayList<Vurus>()
        val ilkOlcu = score.measureAt(fromSec)
        val n = ilkOlcu?.beats?.size?.coerceIn(2, 6) ?: 4
        if (countInSec > 0) {
            val vurusSn = countInSec / n
            for (i in 0 until n) out += Vurus(fromSec - countInSec + i * vurusSn, i + 1, n, onSayim = true)
        }
        for (m in score.measures) {
            if (m.endSec <= fromSec + 1e-6 || m.startSec >= untilSec - 1e-6) continue
            m.beats.forEachIndexed { i, b ->
                if (b >= fromSec - 1e-6 && b < untilSec - 1e-6) out += Vurus(b, i + 1, m.beats.size, onSayim = false)
            }
        }
        return out
    }

    /** [vuruslar] içinde [t] anına kadar gelmiş son vuruşun sırası; henüz vuruş yoksa -1. */
    fun simdikiVurus(vuruslar: List<Vurus>, t: Double): Int {
        var lo = 0; var hi = vuruslar.size - 1; var r = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (vuruslar[mid].t <= t + 1e-9) { r = mid; lo = mid + 1 } else hi = mid - 1
        }
        return r
    }
}

/** Ses çıkışının türü (platformdan bağımsız); kulaklık algılama için. */
enum class CikisAygiti { DAHILI, KABLOLU_KULAKLIK, USB_KULAKLIK, BLUETOOTH_KULAKLIK, ISITME_CIHAZI, DIS_HOPARLOR, DIGER }

enum class KulaklikDurumu { TAKILI, YOK, BELIRSIZ }

/**
 * Kulaklık takılı mı (K-024). Hoparlör kalibrasyonu kalktığı için çıkış aygıtlarından karar verilir. Kulaklık türü
 * bir aygıt varsa takılı; yalnız telefonun kendi hoparlörü (ya da dış hoparlör) varsa yok; türü belli olmayan bir
 * çıkış (USB ses kartı, hat çıkışı, Bluetooth arama kulaklığı, HDMI) varsa ya da liste boşsa belirsiz: kullanıcıya sorulur.
 */
object KulaklikAlgilama {
    fun durum(cikislar: Collection<CikisAygiti>): KulaklikDurumu = when {
        cikislar.any { it == CikisAygiti.KABLOLU_KULAKLIK || it == CikisAygiti.USB_KULAKLIK || it == CikisAygiti.BLUETOOTH_KULAKLIK || it == CikisAygiti.ISITME_CIHAZI } -> KulaklikDurumu.TAKILI
        cikislar.isEmpty() || cikislar.any { it == CikisAygiti.DIGER } -> KulaklikDurumu.BELIRSIZ
        else -> KulaklikDurumu.YOK
    }
}
