package com.notauyumu.core.ice

import com.notauyumu.core.Score
import com.notauyumu.core.paket.KoroPaketi
import com.notauyumu.core.paket.PaketManifest
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import java.util.zip.ZipException
import java.util.zip.ZipFile

/** Diske açılmış, doğrulanmış Koro Paketi. [klasor] altındaki yollar manifestteki yollardır; [notalar] eser id'sine göre. */
class AcilmisPaket(val manifest: PaketManifest, val klasor: File, val notalar: Map<String, Score>) {
    fun dosya(yol: String): File? = File(klasor, yol).takeIf { it.isFile }
}

/**
 * EK2 E1: dosyadan güvenli Koro Paketi açma (JVM ve Android). Sıra: boyut (okumadan önce) → sihirli bayt → ZIP sonu
 * (yarım inmiş mi) → merkez dizin (dosya sayısı, yollar, ZIP alt türü) → geçici klasöre sınırlı açma (toplam boyut,
 * oran) → manifest → her eserin notası. Hepsi geçerse geçici klasör tek adımda [hedef]e taşınır; herhangi bir adımda ret
 * olursa geçici klasör silinir, [hedef] oluşmaz. İstisna fırlatmaz.
 */
object PaketAcici {
    /** Dosyanın baş kısmı (sihirli bayt için). */
    fun bas(f: File, n: Int = Sihirli.BAS): ByteArray = f.inputStream().use { s ->
        val b = ByteArray(minOf(n.toLong(), f.length()).toInt())
        var o = 0
        while (o < b.size) { val r = s.read(b, o, b.size - o); if (r < 0) break; o += r }
        if (o < b.size) b.copyOf(o) else b
    }

    /** ZIP sonu dosyanın son 64 KB'ında mı (yarım inmiş paket bu imzayı taşımaz). */
    fun zipSonuVar(f: File): Boolean = RandomAccessFile(f, "r").use { r ->
        val n = minOf(r.length(), Sihirli.KUYRUK.toLong()).toInt()
        val b = ByteArray(n)
        r.seek(r.length() - n); r.readFully(b)
        Sihirli.zipSonuVar(b)
    }

    /** Dosyanın içerikten türü; ZIP ise içindeki adlara göre alt tür. Okunamazsa BILINMIYOR. */
    fun tur(f: File): DosyaTuru = runCatching {
        val t = Sihirli.tani(bas(f))
        if (t != DosyaTuru.ZIP) t else ZipFile(f).use { z -> Sihirli.zipTuru(z.entries().asSequence().take(IceSinirlar.ZIP_DOSYA + 1).map { it.name }.toList()) }
    }.getOrDefault(DosyaTuru.BILINMIYOR)

    fun ac(paket: File, hedef: File, amac: Amac = Amac.KORO_PAKETI): IceSonuc<AcilmisPaket> {
        val gecici = File(hedef.parentFile, ".${hedef.name}.yarim-${UUID.randomUUID()}")
        val s = GuvenliIce.sinirla(IceHataKodu.ZIP_BOZUK) { acIc(paket, gecici, amac) }
        if (s is IceSonuc.Ret) { gecici.deleteRecursively(); return s }
        return GuvenliIce.sinirla(IceHataKodu.BEKLENMEYEN) {
            hedef.deleteRecursively()
            if (!gecici.renameTo(hedef)) { gecici.deleteRecursively(); throw IceRet(IceHata(IceHataKodu.DEPOLAMA_DOLU, null, "taşınamadı: ${hedef.name}")) }
            val p = (s as IceSonuc.Tamam).deger
            AcilmisPaket(p.manifest, hedef, p.notalar)
        }
    }

    private fun acIc(paket: File, klasor: File, amac: Amac): AcilmisPaket {
        val on = GuvenliIce.onDenetim(amac, paket.length(), bas(paket))
        if (on is IceSonuc.Ret) throw IceRet(on.hata)
        val tur = (on as IceSonuc.Tamam).deger
        if (!tur.zipMi) throw IceRet(IceHata(IceHataKodu.YANLIS_TUR, tur, "içerik: $tur"))
        if (!zipSonuVar(paket)) throw IceRet(IceHata(IceHataKodu.ZIP_KESIK, DosyaTuru.ZIP, "ZIP sonu yok (${paket.length()} bayt)"))
        val zip = try { ZipFile(paket) } catch (e: ZipException) {
            // Android 14+ ZipFile "../" içeren adları kendisi reddeder
            val kod = if (e.message.orEmpty().contains("path", ignoreCase = true)) IceHataKodu.ZIP_YOL_ASIMI else IceHataKodu.ZIP_BOZUK
            throw IceRet(IceHata(kod, DosyaTuru.ZIP, "ZipFile: ${e.message}"))
        }
        zip.use { z ->
            val d = ZipDenetci()
            d.sayiDenetle(z.size())
            val girdiler = z.entries().asSequence().toList()
            d.sayiDenetle(girdiler.size)
            val altTur = Sihirli.zipTuru(girdiler.map { it.name })
            GuvenliIce.zipTuruHatasi(amac, altTur)?.let { throw IceRet(it) }
            girdiler.forEach { d.yolDenetle(it.name) }
            klasor.mkdirs()
            val tampon = ByteArray(64 * 1024)
            for (e in girdiler) {
                if (e.isDirectory) continue
                d.girdi(e.name, e.compressedSize)
                val sinir = when {
                    e.name == KoroPaketi.MANIFEST -> IceSinirlar.MANIFEST
                    e.name.endsWith(".json") -> IceSinirlar.NOTA_JSON
                    else -> IceSinirlar.SES
                }
                val cikti = File(klasor, e.name)
                // Yol denetiminden sonra bile: hedef klasörün dışına çıkamaz (savunma derinliği)
                if (!cikti.canonicalPath.startsWith(klasor.canonicalPath + File.separator)) throw IceRet(IceHata(IceHataKodu.ZIP_YOL_ASIMI, DosyaTuru.ZIP, e.name))
                cikti.parentFile.mkdirs()
                z.getInputStream(e).use { i ->
                    cikti.outputStream().use { o ->
                        while (true) {
                            val n = i.read(tampon)
                            if (n < 0) break
                            d.okundu(n, sinir)
                            o.write(tampon, 0, n)
                        }
                    }
                }
            }
        }
        val mf = File(klasor, KoroPaketi.MANIFEST)
        val manifest = when (val m = GuvenliIce.manifest(mf.readText())) {
            is IceSonuc.Ret -> throw IceRet(m.hata)
            is IceSonuc.Tamam -> m.deger
        }
        val notalar = LinkedHashMap<String, Score>()
        for (e in manifest.pieces) {
            val f = File(klasor, e.scorePath)
            if (!f.isFile) throw IceRet(IceHata(IceHataKodu.NOTA_BOZUK, null, "'${e.title}' notası yok: ${e.scorePath}"))
            when (val n = GuvenliIce.nota(f.readText())) {
                is IceSonuc.Ret -> throw IceRet(n.hata.copy(ayrinti = "'${e.title}': ${n.hata.ayrinti}"))
                is IceSonuc.Tamam -> notalar[e.id] = n.deger
            }
        }
        return AcilmisPaket(manifest, klasor, notalar)
    }
}
