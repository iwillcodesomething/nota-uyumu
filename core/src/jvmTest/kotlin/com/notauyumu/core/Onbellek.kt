package com.notauyumu.core

import java.io.File
import java.security.MessageDigest

/**
 * Ölçüm önbelleği (GOREV-7 EK1 §5.3). OMR çıktıları, hizalama yolları, perde eğrileri ve Basic Pitch olasılıkları girdi
 * özeti (SHA-256) + kod sürümü (+ ayar) anahtarıyla saklanır; faktöriyel deneyde yalnız değişen aşama yeniden hesaplanır.
 *
 * Sözleşme scripts/onbellek.py ile aynıdır (OnbellekTest ve scripts/test_onbellek.py aynı örneği denetler):
 *  - düzen: `<kök>/<aşama>/<kod sürümü>/<anahtar[:2]>/<anahtar>.<uzantı>`, kök ONBELLEK_DIZIN ya da testdata-ozel/onbellek;
 *  - kod sürümü: aşamanın dosyaları için sha256(göreli yol \0 içerik sha256 \n), eksik dosya "yol \0 yok \n", ilk 16 hane;
 *  - anahtar: sha256("<girdi sha>\n<kod sürümü>\n<ayar>").
 *
 * Bağlama örneği (GercekSesTest.etkinlikler; dosya ana oturumun, burada yalnız yardımcı var):
 * ```
 * val o = Onbellek.varsayilan("basicpitch")
 * val g = Onbellek.sha256(kayit)
 * val act = ActivationStore.decode(o.al(g, uzanti = "act") { ActivationStore.encode(hesapla()) })
 * ```
 * Faktöriyel deneyde ayar, aşamayı etkileyen ortam değişkenlerinin metnidir (ör. "plato=1;asim=0"); bir aşamanın
 * girdisi önceki aşamanın çıktısına bağlıysa girdi `birlesik(kayitSha, oncekiAnahtar)` olur.
 */
class Onbellek(val kok: File, val asama: String, val kodSurumu: String) {
    fun anahtar(girdiSha: String, ayar: String = ""): String = anahtar(girdiSha, kodSurumu, ayar)

    fun dosya(girdiSha: String, ayar: String = "", uzanti: String = "bin"): File {
        val a = anahtar(girdiSha, ayar)
        return File(kok, "$asama/$kodSurumu/${a.take(2)}/$a.$uzanti")
    }

    /** Önbellekte varsa okur; yoksa hesaplar ve yazar (geçici ad + yeniden adlandırma: yarım dosya kalmaz). */
    fun al(girdiSha: String, ayar: String = "", uzanti: String = "bin", hesapla: () -> ByteArray): ByteArray {
        val f = dosya(girdiSha, ayar, uzanti)
        if (f.exists()) return f.readBytes()
        val v = hesapla()
        f.parentFile.mkdirs()
        val gecici = File(f.path + "." + ProcessHandle.current().pid() + ".yeni")
        gecici.writeBytes(v)
        if (!gecici.renameTo(f)) { f.writeBytes(v); gecici.delete() }
        return v
    }

    companion object {
        private const val C = "core/src/commonMain/kotlin/com/notauyumu/core"
        private const val J = "core/src/jvmMain/kotlin/com/notauyumu/core"
        private const val ENC = "app/src/main/assets/homr/encoder.onnx"
        private const val DEC = "app/src/main/assets/homr/decoder.onnx"

        /** Aşama → kod sürümünü belirleyen dosya ve klasörler (scripts/onbellek.py ASAMA_YOLLARI ile aynı). */
        val ASAMA_YOLLARI: Map<String, List<String>> = mapOf(
            "homr" to listOf("$J/omr/HomrModel.kt", ENC, DEC),
            "omr" to listOf("$J/omr", "$C/Model.kt", "$C/Form.kt", ENC, DEC),
            "basicpitch" to listOf("$J/transcribe/BasicPitch.kt", "$J/transcribe/OrtBasicPitchModel.kt", "app/src/main/assets/basic-pitch/nmp.onnx"),
            "perde" to listOf("$C/Yin.kt", "$C/PitchTracker.kt", "$C/Pitch.kt", "$C/HedefliOlcer.kt", "$C/dsp"),
            "hizalama" to listOf("$J/align", "$C/Model.kt"),
            // SwiftF0 (ses → perde/güven/düzey kareleri): yalnız bu dosyalar ve yeniden örnekleyici
            "swiftf0" to listOf("$C/SwiftF0.kt", "$C/SwiftF0Agirliklar.kt", "$C/dsp"),
            // Oktav kanıtlayıcının Basic Pitch'i (ses dilimi → etkinlikler; ürün zincirinin içi, OlcumOnbellek.basicPitchCalistirici)
            "oktavkanit" to listOf("$J/transcribe/OktavKanitlayici.kt", "$J/transcribe/BasicPitch.kt", "$J/transcribe/OrtBasicPitchModel.kt", "app/src/main/assets/basic-pitch/nmp.onnx"),
            // Bütün çekirdek: ürün zincirini bütünüyle koşan ara sonuçlar (perde izi) için; çekirdekte her değişiklik geçersiz kılar
            "cekirdek" to listOf(C, J, "app/src/main/assets/basic-pitch/nmp.onnx", "app/src/main/assets/siniflandirici"),
        )

        fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
        fun sha256(b: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(b))
        fun sha256(f: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { s -> val buf = ByteArray(1 shl 20); while (true) { val n = s.read(buf); if (n < 0) break; md.update(buf, 0, n) } }
            return hex(md.digest())
        }

        fun birlesik(vararg parcalar: String): String = sha256(parcalar.joinToString("\n").toByteArray())

        fun anahtar(girdiSha: String, kod: String, ayar: String = ""): String = sha256("$girdiSha\n$kod\n$ayar".toByteArray())

        fun kodSurumu(kok: File, yollar: List<String>): String {
            val dosyalar = sortedSetOf<String>(); val eksik = sortedSetOf<String>()
            for (y in yollar) {
                val f = File(kok, y)
                when {
                    f.isFile -> dosyalar += y
                    f.isDirectory -> f.walkTopDown().filter { it.isFile }.forEach { dosyalar += it.relativeTo(kok).invariantSeparatorsPath }
                    else -> eksik += y
                }
            }
            val md = MessageDigest.getInstance("SHA-256")
            for (d in dosyalar) md.update("$d\u0000${sha256(File(kok, d))}\n".toByteArray())
            for (y in eksik) md.update("$y\u0000yok\n".toByteArray())
            return hex(md.digest()).take(16)
        }

        /** Depo kökü: Gradle testleri core/ içinden çalışır. */
        fun depoKoku(): File = listOf(File(".."), File(".")).map { it.canonicalFile }.first { File(it, "scripts/onbellek.py").exists() }

        fun varsayilan(asama: String, depo: File = depoKoku()): Onbellek {
            val kok = System.getenv("ONBELLEK_DIZIN")?.let(::File) ?: File(File(depo, "testdata-ozel").canonicalFile, "onbellek")
            return Onbellek(kok, asama, kodSurumu(depo, ASAMA_YOLLARI.getValue(asama)))
        }
    }
}
