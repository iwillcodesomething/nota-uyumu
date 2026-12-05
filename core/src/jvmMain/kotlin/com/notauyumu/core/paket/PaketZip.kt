package com.notauyumu.core.paket

import com.notauyumu.core.Score
import com.notauyumu.core.ice.Amac
import com.notauyumu.core.ice.DosyaTuru
import com.notauyumu.core.ice.GuvenliIce
import com.notauyumu.core.ice.IceHata
import com.notauyumu.core.ice.IceHataKodu
import com.notauyumu.core.ice.IceRet
import com.notauyumu.core.ice.IceSinirlar
import com.notauyumu.core.ice.IceSonuc
import com.notauyumu.core.ice.Sihirli
import com.notauyumu.core.ice.ZipDenetci
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Açılmış bir Koro Paketi: manifest + zip içindeki dosyalar. */
class PaketIcerik(val manifest: PaketManifest, val files: Map<String, ByteArray>) {
    /** Eserin notası; bozuksa yalnız [PaketException] (NOTA_BOZUK). */
    fun score(e: PaketEser): Score =
        ScoreCodec.decode(files[e.scorePath]?.decodeToString() ?: throw PaketException("Pakette '${e.title}' notası eksik.", IceHataKodu.NOTA_BOZUK))
}

/** Koro Paketi zip okuma/yazma (JVM ve Android). Web tarafı aynı biçimi JavaScript ile okur. */
object PaketZip {
    /** Bellekte açılan paketin toplam açılmış boyut sınırı (dosyadan açma [com.notauyumu.core.ice.PaketAcici] ile). */
    const val MAX_TOTAL = 300L * 1024 * 1024
    const val MAX_FILES = IceSinirlar.ZIP_DOSYA

    /** Paket yazar. Manifest ilk dosyadır. Ses ve görüntüler zaten sıkıştırılmış olduğu için STORED yazılır. */
    fun write(out: OutputStream, manifest: PaketManifest, files: Map<String, ByteArray>) {
        for (e in manifest.pieces) {
            require(e.scorePath in files) { "Eksik nota dosyası: ${e.scorePath}" }
            e.audio.forEach { require(it.path in files) { "Eksik ses dosyası: ${it.path}" } }
            e.pages.forEach { require(it in files) { "Eksik sayfa: $it" } }
        }
        ZipOutputStream(out).use { z ->
            fun put(name: String, data: ByteArray) {
                KoroPaketi.safePath(name)
                val entry = ZipEntry(name)
                val compressed = name.endsWith(".json") || name.endsWith(".musicxml") || name.endsWith(".xml")
                if (!compressed) {
                    entry.method = ZipEntry.STORED
                    entry.size = data.size.toLong(); entry.compressedSize = data.size.toLong()
                    entry.crc = CRC32().also { it.update(data) }.value
                }
                entry.time = 0L // tekrarlanabilir çıktı
                z.putNextEntry(entry); z.write(data); z.closeEntry()
            }
            put(KoroPaketi.MANIFEST, KoroPaketi.encodeManifest(manifest).encodeToByteArray())
            for ((name, data) in files.toSortedMap()) if (name != KoroPaketi.MANIFEST) put(name, data)
        }
    }

    fun toBytes(manifest: PaketManifest, files: Map<String, ByteArray>): ByteArray =
        ByteArrayOutputStream().also { write(it, manifest, files) }.toByteArray()

    /** Bellekteki paketi okur; bozuk girdide yalnız [PaketException] (kodlu) fırlatır. */
    fun read(bytes: ByteArray): PaketIcerik = when (val s = oku(bytes)) {
        is IceSonuc.Tamam -> s.deger
        is IceSonuc.Ret -> throw PaketException(s.hata.ayrinti.ifEmpty { "Paket açılamadı." }, s.hata.kod)
    }

    fun read(input: InputStream): PaketIcerik = read(input.readBytes())

    /**
     * EK2 E1: bellekteki paketi güvenli okur (sihirli bayt, ZIP sonu, yol, dosya sayısı, açılmış boyut ve oran,
     * manifest). Eser notaları [PaketIcerik.score] ile tembel çözülür. İstisna fırlatmaz.
     */
    fun oku(bytes: ByteArray): IceSonuc<PaketIcerik> = GuvenliIce.sinirla(IceHataKodu.ZIP_BOZUK) {
        val tur = Sihirli.tani(bytes.copyOf(minOf(bytes.size, Sihirli.BAS)))
        if (tur == DosyaTuru.BOS) throw IceRet(IceHata(IceHataKodu.BOS_DOSYA, tur, "0 bayt"))
        if (tur != DosyaTuru.ZIP) throw IceRet(IceHata(IceHataKodu.YANLIS_TUR, tur, "içerik: $tur"))
        if (!Sihirli.zipSonuVar(bytes.copyOfRange(maxOf(0, bytes.size - Sihirli.KUYRUK), bytes.size)))
            throw IceRet(IceHata(IceHataKodu.ZIP_KESIK, tur, "ZIP sonu yok (${bytes.size} bayt)"))
        val files = LinkedHashMap<String, ByteArray>()
        val d = ZipDenetci(toplamSinir = MAX_TOTAL)
        val sayac = SayanAkis(ByteArrayInputStream(bytes))
        try {
            ZipInputStream(sayac).use { z ->
                val chunk = ByteArray(64 * 1024)
                while (true) {
                    val e = z.nextEntry ?: break
                    d.yolDenetle(e.name)
                    if (e.isDirectory) continue
                    val bas = sayac.okunan
                    d.girdi(e.name, -1)
                    val sinir = if (e.name == KoroPaketi.MANIFEST) IceSinirlar.MANIFEST else if (e.name.endsWith(".json")) IceSinirlar.NOTA_JSON else IceSinirlar.SES
                    val buf = ByteArrayOutputStream()
                    while (true) {
                        val n = z.read(chunk)
                        if (n < 0) break
                        d.okundu(n, sinir)
                        // Akışta sıkışık boyut baştan bilinmeyebilir: oran, alttan okunan sıkışık bayta göre
                        val acik = buf.size().toLong() + n
                        val sikisik = maxOf(sayac.okunan - bas, 1L)
                        if (acik > IceSinirlar.ZIP_ORAN_ESIK && acik > IceSinirlar.ZIP_ORAN * sikisik)
                            throw IceRet(IceHata(IceHataKodu.ZIP_BOMBASI, DosyaTuru.ZIP, "${e.name}: sıkıştırma oranı ${acik / sikisik}:1"))
                        buf.write(chunk, 0, n)
                    }
                    files[e.name] = buf.toByteArray()
                }
            }
        } catch (e: java.io.IOException) {
            throw IceRet(IceHata(IceHataKodu.ZIP_BOZUK, DosyaTuru.ZIP, "${e::class.simpleName}: ${e.message}"))
        }
        GuvenliIce.zipTuruHatasi(Amac.KORO_PAKETI, Sihirli.zipTuru(files.keys))?.let { throw IceRet(it) }
        val manifest = when (val m = GuvenliIce.manifest(files.getValue(KoroPaketi.MANIFEST).decodeToString())) {
            is IceSonuc.Ret -> throw IceRet(m.hata)
            is IceSonuc.Tamam -> m.deger
        }
        for (e in manifest.pieces) if (e.scorePath !in files) throw IceRet(IceHata(IceHataKodu.NOTA_BOZUK, null, "Pakette '${e.title}' notası eksik."))
        PaketIcerik(manifest, files)
    }

    /** Alttaki akıştan okunan bayt sayısı (sıkışık veri). */
    private class SayanAkis(i: InputStream) : java.io.FilterInputStream(i) {
        var okunan = 0L
        override fun read(): Int = super.read().also { if (it >= 0) okunan++ }
        override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) okunan += it }
        override fun skip(n: Long): Long = super.skip(n).also { okunan += it }
    }
}
