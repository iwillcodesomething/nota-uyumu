package com.notauyumu.core.kulliyat

import com.notauyumu.core.KareKapisi
import com.notauyumu.core.paket.Json
import com.notauyumu.core.siniflandirici.LojistikKapi
import com.notauyumu.core.siniflandirici.SesTuruSiniflandirici
import java.io.File
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * EK3 X2 (K-043 b–c) külliyat ölçümünün kare kapısı: ürün kodu [SesTuruSiniflandirici] (saf Kotlin mn04_as, commonMain) +
 * lojistik kapı. Ölçüm prototipi önce ONNX Runtime ile koşuyordu; artık ürünle aynı kod (ORT yalnız altın testte,
 * `SesTuruSiniflandiriciAltinTest`). Karar: [yabanci] (t) merkezi t'ye en yakın pencerenin kararını verir (adım 0,25 sn:
 * merkez en çok 0,125 sn uzakta). Hedef notaya bakmaz (Y-1). Aynı girdide aynı sonuç.
 *
 * Lojistik ağırlık: ürün sabiti ([LojistikKapi.VARSAYILAN], kapi-lojistik.json'dan üretilir); X2_KAPI_AGIRLIK ortam
 * değişkeni başka bir JSON dosyası verir (ör. dev'in yarısıyla eğitilmiş; dışarıda bırakma ölçümü).
 */
class SiniflandiriciKapi(
    /** Pencere başına doğrusal puan. */
    val puan: DoubleArray,
    val esik: Double,
) : KareKapisi {
    override fun yabanci(tKayitSn: Double): Boolean {
        if (puan.isEmpty()) return false
        val j = ((tKayitSn - PENCERE_SN / 2) / ADIM_SN).roundToInt().coerceIn(0, puan.size - 1)
        return puan[j] < esik
    }

    companion object {
        const val PENCERE_SN = SesTuruSiniflandirici.PENCERE_SN
        const val ADIM_SN = SesTuruSiniflandirici.ADIM_SN

        /** Ürün ağırlık dosyası (app/src/main/assets/siniflandirici/mn04.bin); çalışma dizininden yukarı aranır. */
        fun agirlikDosyasi(): File {
            var d: File? = File("").absoluteFile
            while (d != null) {
                val f = File(d, "app/src/main/assets/siniflandirici/mn04.bin")
                if (f.isFile) return f
                d = d.parentFile
            }
            error("mn04.bin bulunamadı (python3 -I scripts/mn04_disa_aktar.py)")
        }

        val siniflandirici: SesTuruSiniflandirici by lazy { SesTuruSiniflandirici(agirlikDosyasi().readBytes()) }

        /** Lojistik katman: ürün sabiti ya da X2_KAPI_AGIRLIK dosyası. */
        val lojistik: LojistikKapi by lazy {
            val yol = System.getenv("X2_KAPI_AGIRLIK") ?: return@lazy LojistikKapi.VARSAYILAN
            @Suppress("UNCHECKED_CAST") val j = Json.parse(File(yol).readText()) as Map<String, Any?>
            @Suppress("UNCHECKED_CAST") val w = (j["agirlik"] as List<Number>).map { it.toDouble() }.toDoubleArray()
            LojistikKapi(w, (j["sabit"] as Number).toDouble(), (j["esik"] as Number).toDouble())
        }

        /** Kayıt ([ses], [sr] Hz) için kapı: bütün pencerelerin puanı önceden hesaplanır. */
        fun olustur(ses: FloatArray, sr: Int): SiniflandiriciKapi {
            val p = siniflandirici.pencerePuanlari(ses, sr, lojistik)
            return SiniflandiriciKapi(p.puan, p.esik)
        }

        /** scripts/x2_kapi_egit.py `sentetik` ile bit bit aynı sinyal (altın test ve uçtan uca örnek; telif yok). */
        fun sentetik(n: Int, sr: Int): FloatArray {
            var s = 12345UL
            return FloatArray(n) { i ->
                val t = i.toDouble() / sr
                var v = 0.3 * sin(2 * PI * 220.0 * t + 2.0 * sin(2 * PI * 5.0 * t)) + 0.15 * sin(2 * PI * 440.7 * t) +
                    0.08 * sin(2 * PI * 1323.0 * t) + 0.05 * sin(2 * PI * (300.0 + 2000.0 * t) * t)
                s = s * 6364136223846793005UL + 1442695040888963407UL
                v += 0.05 * ((s shr 40).toDouble() / 16777216.0 - 0.5)
                if (t >= 1.2 && t < 1.4) v = 0.0
                (Math.rint(v * 32767.0) / 32768.0).toFloat()
            }
        }
    }
}
