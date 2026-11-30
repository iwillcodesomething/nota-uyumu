package com.notauyumu.core.paket

import com.notauyumu.core.Score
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
    fun score(e: PaketEser): Score =
        ScoreCodec.decode(files[e.scorePath]?.decodeToString() ?: throw PaketException("Pakette '${e.title}' notası eksik."))
}

/** Koro Paketi zip okuma/yazma (JVM ve Android). Web tarafı aynı biçimi JavaScript ile okur. */
object PaketZip {
    /** Toplam açılmış boyut sınırı: bozuk ya da kötü niyetli dosyaya karşı. */
    const val MAX_TOTAL = 300L * 1024 * 1024
    const val MAX_FILES = 2000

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

    fun read(bytes: ByteArray): PaketIcerik = read(ByteArrayInputStream(bytes))

    fun read(input: InputStream): PaketIcerik {
        val files = LinkedHashMap<String, ByteArray>()
        var total = 0L
        try {
            ZipInputStream(input).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    if (e.isDirectory) continue
                    val name = KoroPaketi.safePath(e.name)
                    if (files.size >= MAX_FILES) throw PaketException("Pakette çok fazla dosya var.")
                    val buf = ByteArrayOutputStream()
                    val chunk = ByteArray(64 * 1024)
                    while (true) {
                        val n = z.read(chunk)
                        if (n < 0) break
                        total += n
                        if (total > MAX_TOTAL) throw PaketException("Paket çok büyük (300 MB üstü).")
                        buf.write(chunk, 0, n)
                    }
                    files[name] = buf.toByteArray()
                }
            }
        } catch (e: PaketException) {
            throw e
        } catch (e: Exception) {
            throw PaketException("Paket açılamadı; dosya bozuk ya da eksik inmiş olabilir.")
        }
        val manifestBytes = files[KoroPaketi.MANIFEST] ?: throw PaketException("Bu dosya bir Koro Paketi değil (paket.json yok).")
        val manifest = KoroPaketi.decodeManifest(manifestBytes.decodeToString())
        for (e in manifest.pieces) if (e.scorePath !in files) throw PaketException("Pakette '${e.title}' notası eksik.")
        return PaketIcerik(manifest, files)
    }
}
