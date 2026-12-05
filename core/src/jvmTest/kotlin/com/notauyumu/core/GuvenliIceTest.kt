package com.notauyumu.core

import com.notauyumu.core.ice.Amac
import com.notauyumu.core.ice.BozukKulliyat
import com.notauyumu.core.ice.DosyaTuru
import com.notauyumu.core.ice.GuvenliIce
import com.notauyumu.core.ice.IceHataKodu
import com.notauyumu.core.ice.IceSinirlar
import com.notauyumu.core.ice.IceSonuc
import com.notauyumu.core.ice.PaketAcici
import com.notauyumu.core.ice.Sihirli
import com.notauyumu.core.paket.PaketException
import com.notauyumu.core.paket.PaketZip
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** EK2 E1: tek güvenli içe aktarma katmanı. Külliyatın her girdisi beklenen kodla reddedilir, istisna sızmaz, yarım veri kalmaz. */
class GuvenliIceTest {
    private val gecici: File = Files.createTempDirectory("ice-test").toFile()

    private fun dosya(ad: String, b: ByteArray) = File(gecici, ad).apply { writeBytes(b) }

    @Test fun sihirliBaytIcerikleKararVerir() {
        assertEquals(DosyaTuru.BOS, Sihirli.tani(ByteArray(0)))
        assertEquals(DosyaTuru.PDF, Sihirli.tani(BozukKulliyat.PDF))
        assertEquals(DosyaTuru.JPEG, Sihirli.tani(BozukKulliyat.JPEG))
        assertEquals(DosyaTuru.PNG, Sihirli.tani(BozukKulliyat.PNG))
        assertEquals(DosyaTuru.MP3, Sihirli.tani("ID3".encodeToByteArray() + ByteArray(20)))
        assertEquals(DosyaTuru.MP3, Sihirli.tani(byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64) + ByteArray(20)))
        assertEquals(DosyaTuru.WAV, Sihirli.tani("RIFF\u0000\u0000\u0000\u0000WAVEfmt ".encodeToByteArray()))
        assertEquals(DosyaTuru.M4A, Sihirli.tani(byteArrayOf(0, 0, 0, 0x20) + "ftypM4A ".encodeToByteArray()))
        assertEquals(DosyaTuru.MP4_VIDEO, Sihirli.tani(byteArrayOf(0, 0, 0, 0x20) + "ftypisom".encodeToByteArray()))
        assertEquals(DosyaTuru.HEIC, Sihirli.tani(byteArrayOf(0, 0, 0, 0x18) + "ftypheic".encodeToByteArray()))
        assertEquals(DosyaTuru.OGG, Sihirli.tani("OggS".encodeToByteArray() + ByteArray(20)))
        assertEquals(DosyaTuru.FLAC, Sihirli.tani("fLaC".encodeToByteArray() + ByteArray(20)))
        // UTF-16 BOM (FF FE) MP3 katman I eşzamanına benzer; BOM'lu çöp ses sanılıp çözücüye gitmemeli
        assertEquals(DosyaTuru.BILINMIYOR, Sihirli.tani(BozukKulliyat.girdiler().first { it.ad.startsWith("UTF-16") }.uret()))
        assertEquals(DosyaTuru.METIN, Sihirli.tani(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "merhaba".encodeToByteArray().flatMap { listOf(it, 0.toByte()) }.toByteArray()))
        assertEquals(DosyaTuru.MUSICXML, Sihirli.tani(BozukKulliyat.GECERLI_MUSICXML))
        assertEquals(DosyaTuru.XML, Sihirli.tani("<html><body/></html>".encodeToByteArray()))
        assertEquals(DosyaTuru.JSON, Sihirli.tani("{\"a\":1}".encodeToByteArray()))
        assertEquals(DosyaTuru.ZIP, Sihirli.tani(byteArrayOf(0x50, 0x4b, 3, 4) + ByteArray(30)))
        assertEquals(DosyaTuru.BILINMIYOR, Sihirli.tani(kotlin.random.Random(1).nextBytes(4096)))
        // ZIP alt türü dosya adlarından
        assertEquals(DosyaTuru.KORO_PAKETI, Sihirli.zipTuru(listOf("paket.json", "eserler/1/nota.json")))
        assertEquals(DosyaTuru.APK, Sihirli.zipTuru(listOf("AndroidManifest.xml", "classes.dex")))
        assertEquals(DosyaTuru.BELGE, Sihirli.zipTuru(listOf("[Content_Types].xml", "word/document.xml")))
        assertEquals(DosyaTuru.MXL, Sihirli.zipTuru(listOf("META-INF/container.xml", "eser.xml")))
        assertEquals(DosyaTuru.ZIP, Sihirli.zipTuru(listOf("okubeni.txt")))
    }

    @Test fun boyutSinirlariOkumadanOnce() {
        val bas = BozukKulliyat.gecerliPaket().copyOf(64)
        assertIs<IceSonuc.Tamam<*>>(GuvenliIce.onDenetim(Amac.KORO_PAKETI, IceSinirlar.PAKET, bas))
        assertEquals(IceHataKodu.COK_BUYUK, GuvenliIce.onDenetim(Amac.KORO_PAKETI, IceSinirlar.PAKET + 1, bas).hataYaDaNull()?.kod)
        val ses = "OggS".encodeToByteArray() + ByteArray(60)
        assertIs<IceSonuc.Tamam<*>>(GuvenliIce.onDenetim(Amac.SES_KAYDI, IceSinirlar.SES, ses))
        assertEquals(IceHataKodu.COK_BUYUK, GuvenliIce.onDenetim(Amac.SES_KAYDI, IceSinirlar.SES + 1, ses).hataYaDaNull()?.kod)
        assertEquals(IceHataKodu.BOS_DOSYA, GuvenliIce.onDenetim(Amac.SES_KAYDI, 0, ByteArray(0)).hataYaDaNull()?.kod)
        // Yanlış tür: ne bulunduğu söylenir
        val h = GuvenliIce.onDenetim(Amac.KORO_PAKETI, BozukKulliyat.PDF.size.toLong(), BozukKulliyat.PDF).hataYaDaNull()!!
        assertEquals(IceHataKodu.YANLIS_TUR, h.kod); assertEquals(DosyaTuru.PDF, h.bulunan)
        assertEquals(IceHataKodu.YANLIS_TUR, GuvenliIce.onDenetim(Amac.SES_KAYDI, 100, BozukKulliyat.PDF).hataYaDaNull()?.kod)
        assertEquals(IceHataKodu.YANLIS_TUR, GuvenliIce.onDenetim(Amac.ESER_SAYFASI, 100, "OggS".encodeToByteArray()).hataYaDaNull()?.kod)
    }

    @Test fun kulliyatinHerGirdisiBeklenenKodlaReddedilir() {
        val yanlis = ArrayList<String>()
        for (g in BozukKulliyat.girdiler()) {
            val f = dosya("girdi.${g.uzanti}", g.uret())
            val hedef = File(gecici, "acilan")
            val bas = System.nanoTime()
            val s = PaketAcici.ac(f, hedef)
            val ms = (System.nanoTime() - bas) / 1_000_000
            val kod = s.hataYaDaNull()?.kod
            if (kod != g.beklenen) yanlis += "${g.ad}: beklenen ${g.beklenen}, gelen ${kod ?: "kabul"}"
            assertFalse(hedef.exists(), "${g.ad}: ret sonrası hedef klasör kalmamalı")
            assertTrue(gecici.listFiles()!!.none { it.name.startsWith("acilan") }, "${g.ad}: geçici klasör kalmamalı")
            assertTrue(ms < 5_000, "${g.ad}: $ms ms")
        }
        assertTrue(yanlis.isEmpty(), yanlis.joinToString("\n"))
    }

    @Test fun birGBBosDosyaOkunmadanReddedilir() {
        // Seyrek dosya: diskte yer kaplamaz, depoya girmez
        val f = File(gecici, "bos.notauyumu")
        RandomAccessFile(f, "rw").use { it.setLength(1L shl 30) }
        val bas = System.nanoTime()
        assertEquals(IceHataKodu.COK_BUYUK, PaketAcici.ac(f, File(gecici, "acilan")).hataYaDaNull()?.kod)
        assertTrue((System.nanoTime() - bas) / 1_000_000 < 2_000)
        // Sınırın altındaki büyük boş dosya: yalnız baş kısmı okunur, tür yanlış
        RandomAccessFile(f, "rw").use { it.setLength(IceSinirlar.PAKET - 1) }
        val h = PaketAcici.ac(f, File(gecici, "acilan")).hataYaDaNull()!!
        assertEquals(IceHataKodu.YANLIS_TUR, h.kod)
        assertTrue((System.nanoTime() - bas) / 1_000_000 < 4_000)
    }

    @Test fun gecerliPaketAcilir() {
        val f = dosya("gecerli.notauyumu", BozukKulliyat.gecerliPaket(eserSayisi = 3))
        val hedef = File(gecici, "acilan")
        val p = (PaketAcici.ac(f, hedef) as IceSonuc.Tamam).deger
        assertEquals(3, p.manifest.pieces.size)
        assertEquals(3, p.notalar.size)
        assertEquals("Deneme Eseri 2", p.notalar.getValue("deneme-2").title)
        assertTrue(File(hedef, "eserler/1/nota.json").isFile)
    }

    @Test fun eskiOkuyucuDaAyniKodlarlaRedder() {
        // PaketZip.read (web ile ortak davranış, mevcut testler) yalnız PaketException fırlatır; kodu taşır
        for (g in BozukKulliyat.girdiler()) {
            val b = g.uret()
            try { PaketZip.read(b) } catch (e: PaketException) { continue } catch (e: Throwable) { error("${g.ad}: ${e.javaClass.simpleName} sızdı") }
            // Okunduysa (yalnız zip katmanı geçerli olanlar) eser notaları da sızdırmadan çözülür ya da PaketException verir
        }
        assertEquals(IceHataKodu.SURUM_YENI, PaketZip.oku(BozukKulliyat.girdiler().first { it.ad == "gelecek sürüm manifesti" }.uret()).hataYaDaNull()?.kod)
    }

    /** audit-security: varlık denetimi yalnız ilk 64 KB'a bakıyordu; uzun yorumla doldurulmuş önsöz onu atlatırdı. */
    @Test fun varlikTanimiOnsozunSonundaDaYakalanir() {
        val milyar = String(BozukKulliyat.girdiler().first { it.ad == "milyar gülüş XML" }.uret())
        val dolgulu = milyar.replaceFirst("<!DOCTYPE", "<!--" + "x".repeat(100_000) + "-->\n<!DOCTYPE")
        for (girdi in listOf(dolgulu.encodeToByteArray(), byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + dolgulu.toByteArray(Charsets.UTF_16LE))) {
            // Bizim denetimimiz yakalamalı; JDK'nin genişleme sınırına kalmamalı: Android'in ayrıştırıcısı farklı
            assertTrue(MusicXmlParser.varlikTanimiVar(girdi), "varlık tanımı görülmedi (${girdi.size} bayt)")
            assertIs<ScoreFormatException>(runCatching { MusicXmlParser.parse(girdi, "x") }.exceptionOrNull())
        }
        assertFalse(MusicXmlParser.varlikTanimiVar(BozukKulliyat.GECERLI_MUSICXML))
    }
}
