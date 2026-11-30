package com.notauyumu.core

import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.util.Random

/**
 * İki telefonlu hoparlör testi (docs/GOREV-2-EK.md §2.7e) için "test koristi" dosyası ve beklenen sonuç tablosu.
 * Telefon B bu WAV'ı çalar; telefon A Nota Uyumu'nda Isınma Korali / Soprano'yu hoparlör modunda söyletir.
 * Hataların yeri sabittir (tohum sabit); beklenen tablo docs/cihaz-testi/beklenen.md'ye yazılır.
 * Üretim: CIHAZ_TESTI_URET=1 ./gradlew :core:jvmTest --tests '*CihazTestiDosyasi*'
 */
class CihazTestiDosyasiTest {
    @Test fun uret() {
        if (System.getenv("CIHAZ_TESTI_URET") != "1") return
        val eser = HoparlorDeneyi.eser()
        val parti = eser.lines.first { it.name.startsWith("Soprano") }
        // Sabit hata planı: her türden en az bir nota; ilk iki nota doğru (başlangıç için)
        val plan = listOf(
            HoparlorDeneyi.Hata.YOK, HoparlorDeneyi.Hata.YOK, HoparlorDeneyi.Hata.YARIM_SES, HoparlorDeneyi.Hata.ART20,
            HoparlorDeneyi.Hata.YOK, HoparlorDeneyi.Hata.YANLIS_NOTA, HoparlorDeneyi.Hata.EKSI20, HoparlorDeneyi.Hata.YOK,
            HoparlorDeneyi.Hata.EKSI_YARIM, HoparlorDeneyi.Hata.YOK, HoparlorDeneyi.Hata.GEC_GIRIS, HoparlorDeneyi.Hata.YOK,
            HoparlorDeneyi.Hata.ART50, HoparlorDeneyi.Hata.YOK, HoparlorDeneyi.Hata.YOK,
        )
        val hatalar = parti.notes.indices.map { plan.getOrElse(it) { HoparlorDeneyi.Hata.YOK } }
        // Başta ön sayım kadar sessizlik (4 vuruş): B'de oynat, A'daki ön sayımın İLK vuruşunda basılır
        val bas = 4 * 60.0 / eser.tempoBpm
        val ses = HoparlorDeneyi.korist(parti, eser.durationSec + 1, hatalar, Random(42))
        val n = (bas * HoparlorDeneyi.SR).toInt()
        val out = FloatArray(n + ses.size)
        ses.copyInto(out, n)
        val dir = File("../docs/cihaz-testi").apply { mkdirs() }
        wav(File(dir, "test-koristi-soprano.wav"), out, HoparlorDeneyi.SR)
        val sb = StringBuilder("""# İki telefonlu hoparlör testi: beklenen sonuç

Dosya: `test-koristi-soprano.wav` (Isınma Korali, Soprano; telifsiz örnek eser). Başta ön sayım kadar (4 vuruş) sessizlik var.
Doğru sayılması gereken notalar ✓, yanlış sayılması gerekenler ✗; ±50 cent sınırdadır (iki sonuç da kabul).

| # | Ölçü | Nota | Söylenen | Beklenen |
|---|---|---|---|---|
""")
        parti.notes.forEachIndexed { i, nt ->
            val h = hatalar[i]
            val soylenen = when (h) {
                HoparlorDeneyi.Hata.YOK -> "doğru"
                HoparlorDeneyi.Hata.GEC_GIRIS -> "doğru perde, 120 ms geç"
                HoparlorDeneyi.Hata.YANLIS_NOTA -> "küçük üçlü tiz (yanlış nota)"
                HoparlorDeneyi.Hata.OKTAV -> if (nt.midi >= 60) "bir oktav pes (oktav affedilir)" else "bir oktav tiz (oktav affedilir)"
                else -> "%+.0f cent".format(h.cent)
            }
            val bek = when (h.dogru) { true -> "✓"; false -> "✗"; null -> "sınır" }
            sb.appendLine("| ${i + 1} | ${nt.measureIndex} | ${Pitch.name(nt.midi)} | $soylenen | $bek |")
        }
        val dogru = hatalar.count { it.dogru == true }; val yanlis = hatalar.count { it.dogru == false }
        sb.appendLine("\nToplam: $dogru doğru, $yanlis yanlış, ${hatalar.size - dogru - yanlis} sınır. Beklenen genel puan yaklaşık %${100 * dogru / hatalar.size}.")
        File(dir, "beklenen.md").writeText(sb.toString())
        println("CIHAZ_TESTI ${out.size / HoparlorDeneyi.SR} sn, $dogru doğru / $yanlis yanlış")
    }

    private fun wav(f: File, x: FloatArray, rate: Int) {
        val peak = x.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-6f)
        RandomAccessFile(f, "rw").use { r ->
            r.setLength(0)
            fun le32(v: Int) = r.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte()))
            fun le16(v: Int) = r.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
            r.writeBytes("RIFF"); le32(36 + x.size * 2); r.writeBytes("WAVEfmt "); le32(16); le16(1); le16(1)
            le32(rate); le32(rate * 2); le16(2); le16(16); r.writeBytes("data"); le32(x.size * 2)
            val b = ByteArray(x.size * 2)
            for (i in x.indices) { val s = (x[i] / peak * 0.8f * 32767).toInt(); b[2 * i] = s.toByte(); b[2 * i + 1] = (s shr 8).toByte() }
            r.write(b)
        }
    }
}
