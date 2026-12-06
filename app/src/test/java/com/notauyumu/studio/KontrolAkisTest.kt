package com.notauyumu.studio

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.kontrol.HataTuru
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.R
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.KontrolMotorlari
import com.notauyumu.studio.arkaplan.KontrolTuru
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.KontrolDurumu
import com.notauyumu.studio.ui.Screen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

/**
 * v5 F3: Kontrol akışı, sahte motorla ve ağır iş altyapısıyla uçtan uca (Robolectric): gelen ses → onay → eser →
 * parti → analiz → geçmiş + sonuç ekranı; yer bulunamazsa soru ve yeniden çalıştırma; silme ve Geri al; hata paketi.
 * Ses çözücü Robolectric'te yok: çözme kancası ([KontrolMotorlari.coz]) belirlenimci bir ses verir.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class KontrolAkisTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val eklenen = ArrayList<String>()

    @Before fun hazirla() {
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively(); File(app.filesDir, "kontrol-cop").deleteRecursively()
        app.getSharedPreferences("kontrol", 0).edit().clear().apply()
        sureSn = 6
        KontrolMotorlari.coz = { _, _ -> FloatArray(22050 * sureSn) { 0.1f } to 22050 }
        // ürün motoru gerçek analiz; bu akış testleri sabit sesle arayüzü sınar, belirlenimci sahte motoru kullanır
        KontrolMotorlari.motor = KontrolMotorlari.sahte
    }

    @After fun temizle() {
        KontrolMotorlari.coz = null; KontrolMotorlari.motor = null
        val lib = Library(app)
        eklenen.forEach { runCatching { lib.delete(it) } }
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively(); File(app.filesDir, "kontrol-cop").deleteRecursively()
    }

    private var sureSn = 6

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(800) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    /** Yirmi ölçülük, tek partili eser (ölçü başına dört nota). */
    private fun eser(): File = eser((1..20).map { listOf(60, 62, 64, 65) })

    /** Tek partili (Alto) eser; [olcuNotalari] ölçü başına dörtlük notaların MIDI'si. */
    private fun eser(olcuNotalari: List<List<Int>>): File {
        val adlar = listOf("C" to 0, "C" to 1, "D" to 0, "D" to 1, "E" to 0, "F" to 0, "F" to 1, "G" to 0, "G" to 1, "A" to 0, "A" to 1, "B" to 0)
        fun nota(midi: Int): String {
            val (adim, alter) = adlar[midi % 12]
            val a = if (alter != 0) "<alter>$alter</alter>" else ""
            return "<note><pitch><step>$adim</step>$a<octave>${midi / 12 - 1}</octave></pitch><duration>1</duration><type>quarter</type></note>"
        }
        val bas = "<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>"
        val olculer = olcuNotalari.withIndex().joinToString("") { (k, ns) ->
            "<measure number=\"${k + 1}\">${if (k == 0) bas else ""}${ns.joinToString("") { nota(it) }}</measure>"
        }
        val xml = """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>Kontrol denemesi</work-title></work>
            <part-list><score-part id="P1"><part-name>Alto</part-name></score-part></part-list><part id="P1">$olculer</part></score-partwise>"""
        return File(app.cacheDir, "kontrol-deneme.musicxml").apply { writeText(xml) }
    }

    private fun eserAc(vm: AppViewModel, dosya: File = eser()): String {
        vm.import(Uri.fromFile(dosya))
        bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
        return vm.piece!!.entry.id.also { eklenen += it }
    }

    private fun sesDosyasi(vm: AppViewModel): File = vm.kontrol.depo.gelenDosya("wav").apply { writeBytes(ByteArray(2048) { (it % 7).toByte() }) }

    /**
     * Gelen ses → onay → eser → parti: analiz başlar. [deneysel] (K-076 anahtarı açık): ardından "Kaydı alırken hangi kaydı
     * çaldın?" sorulur, "hiçbir şey" seçilir. Kapalıyken (varsayılan) soru yok, analiz parti seçilince başlar (K-076 öncesi).
     */
    private fun akisBaslat(vm: AppViewModel, eserId: String, deneysel: Boolean = false) {
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        assertEquals("ilk kez: önce onay", KontrolDurumu.Asama.ONAY, vm.kontrol.asama)
        vm.kontrol.onayla()
        assertEquals(KontrolDurumu.Asama.ESER, vm.kontrol.asama)
        vm.kontrol.eserSecildi(vm.entries.first { it.id == eserId })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        assertEquals(listOf("Alto"), vm.kontrol.partiler.map { it.name })
        vm.kontrol.partiSecildi(vm.kontrol.partiler.first())
        if (deneysel) calinanSor(vm, KontrolTuru.CALINAN_YOK) else assertEquals(KontrolDurumu.Asama.YOK, vm.kontrol.asama)
    }

    /** K-076: "Kaydı alırken hangi kaydı çaldın?" sorulur (eserin kaydı yok: o seçenek gösterilmez); yanıtla analiz başlar. */
    private fun calinanSor(vm: AppViewModel, secim: String?, dosya: File? = null) {
        bekle("çalınan kayıt sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.CALINAN }
        assertFalse("eserin kitaplıkta kaydı yok", vm.kontrol.bekleyen!!.eserKaydiVar)
        if (dosya != null) vm.kontrol.calinanDosyaHazir(dosya) else vm.kontrol.calinanSecildi(secim!!)
        assertEquals(KontrolDurumu.Asama.YOK, vm.kontrol.asama)
        assertNull(vm.kontrol.bekleyen)
    }

    /** K-076: başka bir ses dosyası seçilince motor onu çalınan kayıt olarak alır; kayıtta duyulmazsa kullanıcıya söylenir. */
    @Test fun calinanDosyaMotoraGiderDuyulmazsaSoylenir() {
        var yakalanan: com.notauyumu.core.kontrol.KontrolGirdisi? = null
        KontrolMotorlari.motor = com.notauyumu.core.kontrol.KontrolMotoru { g, il -> yakalanan = g; KontrolMotorlari.sahte.kontrolEt(g, il) }
        val vm = AppViewModel(app)
        vm.kontrol.deneyselRefustuAyarla(true)
        val id = eserAc(vm)
        vm.kontrol.gelenHazir(sesDosyasi(vm)); vm.kontrol.onayla()
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.first())
        Thread.sleep(5)
        calinanSor(vm, null, dosya = sesDosyasi(vm))
        bekle("sonuç ekranı") { vm.kontrol.acik != null }
        val g = yakalanan!!
        assertNotNull("çalınan kayıt motora verildi", g.calinanReferans)
        assertEquals(22050, g.calinanReferansOrnekleme)
        assertFalse("dosya nota zamanında sayılmaz", g.calinanReferansNotaZamaninda)
        assertTrue("duyulmadı iletisi: ${vm.message}", vm.message.orEmpty().contains(app.getString(R.string.kontrol_calinan_bulunamadi)))
        assertEquals("gelen klasörü boş (kayıt ve çalınan dosya silindi)", 0, vm.kontrol.depo.gelenKlasoru().listFiles()!!.size)
    }

    /**
     * K-076 anahtarı (Kontrol ayarı "Deneysel: referans üstüne kayıt"): varsayılan KAPALI ve kalıcı. Kapalıyken soru sorulmaz,
     * motora çalınan kayıt gitmez, sonuç deneysel işaretli değildir; açıkken sonuç kaydı (geçmişten yeniden okununca da) deneysel.
     */
    @Test fun deneyselAnahtarVarsayilanKapaliKaliciSonucIsaretli() {
        val girdiler = ArrayList<com.notauyumu.core.kontrol.KontrolGirdisi>()
        KontrolMotorlari.motor = com.notauyumu.core.kontrol.KontrolMotoru { g, il -> girdiler += g; KontrolMotorlari.sahte.kontrolEt(g, il) }
        val vm = AppViewModel(app)
        assertFalse("varsayılan kapalı", vm.kontrol.deneyselRefustu)
        val id = eserAc(vm)
        akisBaslat(vm, id)
        bekle("sonuç ekranı") { vm.kontrol.acik != null }
        assertNull(girdiler.single().calinanReferans)
        assertFalse("kapalıyken sonuç deneysel değil", vm.kontrol.acik!!.kayit.deneysel)
        vm.kontrol.deneyselRefustuAyarla(true)
        assertTrue("tercih kalıcı", AppViewModel(app).kontrol.deneyselRefustu)
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.first())
        Thread.sleep(5)
        calinanSor(vm, KontrolTuru.CALINAN_YOK)
        bekle("ikinci sonuç") { vm.kontrol.depo.liste().size == 2 && vm.kontrol.acik?.kayit?.id == vm.kontrol.depo.liste().first().id }
        assertTrue("açıkken sonuç deneysel", vm.kontrol.acik!!.kayit.deneysel)
        assertTrue("geçmişten okununca da deneysel", vm.kontrol.depo.liste().first().deneysel)
        assertFalse(vm.kontrol.depo.liste().last().deneysel)
    }

    /** "Hiçbir şey çalmadım": motora çalınan kayıt gitmez (eski yol). Vazgeçince bekleyen analiz atılır. */
    @Test fun calinanYokEskiYolVazgecAtar() {
        var yakalanan: com.notauyumu.core.kontrol.KontrolGirdisi? = null
        KontrolMotorlari.motor = com.notauyumu.core.kontrol.KontrolMotoru { g, il -> yakalanan = g; KontrolMotorlari.sahte.kontrolEt(g, il) }
        val vm = AppViewModel(app)
        vm.kontrol.deneyselRefustuAyarla(true)
        val id = eserAc(vm)
        akisBaslat(vm, id, deneysel = true)
        bekle("sonuç ekranı") { vm.kontrol.acik != null }
        assertNull(yakalanan!!.calinanReferans)
        // ikinci kayıt: soru açıkken vazgeç
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.first())
        bekle("çalınan kayıt sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.CALINAN }
        vm.kontrol.akisiIptal()
        assertNull(vm.kontrol.bekleyen); assertNull(vm.kontrol.gelen)
        assertEquals(KontrolDurumu.Asama.YOK, vm.kontrol.asama)
    }

    @Test fun gelenSesSonucEkraninaKadarGider() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        akisBaslat(vm, id)
        bekle("sonuç ekranı") { vm.screen == Screen.KontrolSonuc && vm.kontrol.acik != null }
        val a = vm.kontrol.acik!!
        assertTrue(a.kayit.sonuc.yer is YerSonucu.Bulundu)
        assertEquals("Kontrol denemesi", a.kayit.baslik)
        assertTrue("özet doğru oranı var", a.ozet.dogruYuzde != null)
        assertTrue("hata satırları Türkçe", a.satirlar.all { it.metin.startsWith("Ölçü ") })
        assertEquals(1, vm.kontrol.depo.liste().size)
        assertNotNull("ses geçmişe kopyalandı", a.kayit.ses)
        assertEquals("gelen klasörü boş", 0, vm.kontrol.depo.gelenKlasoru().listFiles()!!.size)
        assertNull("iş klasörü temizlendi", AgirIsler.isler(app).firstOrNull { it.first.startsWith("kontrol-") }?.first)
        // geri dönüşte geçmiş sekmesi
        vm.back()
        assertEquals(Screen.Kontrol, vm.screen)
    }

    @Test fun yerBulunamazsaBaslangicOlcusuSorulurVeYenidenCalisir() {
        sureSn = 2 // 4 saniyeden kısa kayıt: sahte motor eserde yer bulamaz
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        akisBaslat(vm, id)
        bekle("soru açılır") { vm.kontrol.soru != null }
        assertEquals(Screen.Kontrol, vm.screen)
        assertEquals(20, vm.kontrol.soru!!.olcuSayisi)
        assertEquals("henüz sonuç yok", 0, vm.kontrol.depo.liste().size)
        vm.kontrol.soruYanit(99) // geçersiz ölçü: yok sayılır
        assertNotNull(vm.kontrol.soru)
        // aynı kısa kayıt, bu kez başlangıç ölçüsüyle (motor sahte; ölçü verilince yer bulur)
        KontrolMotorlari.motor = com.notauyumu.core.kontrol.KontrolMotoru { g, ilerleme ->
            com.notauyumu.core.kontrol.OrnekKontrol(mod = com.notauyumu.core.kontrol.OrnekKontrol.Mod.BULUNAMADI).kontrolEt(g, ilerleme)
        }
        vm.kontrol.soruYanit(2)
        assertNull(vm.kontrol.soru)
        bekle("yeniden çalışıp sonuç") { vm.kontrol.acik != null }
        assertEquals(2, (vm.kontrol.acik!!.kayit.sonuc.yer as YerSonucu.Bulundu).olcuBas)
    }

    @Test fun silmeOnaySonrasiGeriAlinabilir() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        akisBaslat(vm, id)
        bekle("sonuç") { vm.kontrol.acik != null }
        val k = vm.kontrol.acik!!.kayit
        vm.kontrol.sil(k)
        assertEquals(Screen.Kontrol, vm.screen)
        assertTrue("silinen geçmişte yok", vm.kontrol.gecmis.none { it.id == k.id })
        assertEquals(0, vm.kontrol.depo.liste().size)
        assertNotNull("10 sn Geri al", vm.geriAlma)
        vm.silmeyiGeriAl()
        assertEquals("geri geldi", 1, vm.kontrol.depo.liste().size)
        assertNull(vm.geriAlma)
        // yeniden silip süre dolunca kalıcı silinir
        val geri = vm.kontrol.depo.liste().first()
        vm.kontrol.sil(geri)
        vm.silmeyiKesinlestir()
        assertEquals(0, vm.kontrol.depo.liste().size)
        assertFalse(File(app.filesDir, "kontrol-cop/${geri.id}").exists())
    }

    @Test fun hataPaketiSesiYalnizOnayliysaIcerir() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        akisBaslat(vm, id)
        bekle("sonuç") { vm.kontrol.acik != null }
        val a = vm.kontrol.acik!!
        fun adlar(f: File) = ZipFile(f).use { z -> z.entries().asSequence().map { it.name }.toList() }
        val sessiz = vm.kontrol.hataPaketiKur(a, "yanlış görünüyor", kayitEkle = false)
        assertEquals(listOf("hata.json", "kontrol-sonuc.json"), adlar(sessiz))
        assertTrue(ZipFile(sessiz).use { z -> z.getInputStream(z.getEntry("hata.json")).readBytes().decodeToString().contains("yanlış görünüyor") })
        val sesli = vm.kontrol.hataPaketiKur(a, "", kayitEkle = true) // eski paket silinir (ses içerebilir), yenisi kurulur
        assertTrue(adlar(sesli).any { it.startsWith("kayit.") })
    }

    @Test fun paylasimSesTurundenTanir() {
        fun send(tur: String?) = Intent(Intent.ACTION_SEND).apply { type = tur }
        assertTrue(MainActivity.sesPaylasimi(send("audio/ogg")))
        assertTrue(MainActivity.sesPaylasimi(send("audio/mp4")))
        assertTrue(MainActivity.sesPaylasimi(send("application/ogg")))
        assertFalse(MainActivity.sesPaylasimi(send("application/pdf")))
        assertFalse(MainActivity.sesPaylasimi(send("application/octet-stream")))
        assertFalse(MainActivity.sesPaylasimi(send(null)))
        assertFalse(MainActivity.sesPaylasimi(Intent(Intent.ACTION_VIEW).apply { type = "audio/ogg" }))
        assertFalse(MainActivity.sesPaylasimi(null))
    }

    @Test fun onayBirKezSorulurVazgecinceSesAtilir() {
        val vm = AppViewModel(app)
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        assertEquals(KontrolDurumu.Asama.ONAY, vm.kontrol.asama)
        val dosya = vm.kontrol.gelen!!
        vm.kontrol.akisiIptal()
        assertFalse("gelen ses silindi", dosya.exists())
        assertEquals(KontrolDurumu.Asama.YOK, vm.kontrol.asama)
        vm.kontrol.gelenHazir(sesDosyasi(vm)); vm.kontrol.onayla()
        vm.kontrol.akisiIptal()
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        assertEquals("onay kalıcı: ikinci seferde sorulmaz", KontrolDurumu.Asama.ESER, vm.kontrol.asama)
    }

    // ------------------------------------------------------------ ürün motoru (gerçek analiz)

    private val MELODI = listOf(
        listOf(60, 62, 64, 65), listOf(67, 65, 64, 62), listOf(64, 67, 69, 67), listOf(65, 64, 62, 60),
        listOf(62, 65, 69, 72), listOf(71, 69, 67, 65), listOf(64, 62, 60, 64), listOf(67, 64, 62, 60),
    )

    /** Ölçü 3–6'yı söyleyen sentetik ses (6 harmonik, 30 ms atak, 40 ms bırakma, ♩ = 0,5 sn); [degistir] (sıra, midi) → söylenen. */
    private fun soylenmis(hiz: Int, degistir: (Int, Int) -> Int = { _, m -> m }): FloatArray {
        val notalar = MELODI.subList(2, 6).flatten()
        val x = FloatArray(((0.8 + notalar.size * 0.5 + 0.8) * hiz).toInt())
        notalar.forEachIndexed { k, m0 ->
            val m = degistir(k, m0)
            val i0 = ((0.8 + k * 0.5) * hiz).toInt()
            val uzun = 0.47
            var faz = 0.0
            for (i in i0 until minOf(x.size, i0 + (uzun * hiz).toInt())) {
                val t = (i - i0).toDouble() / hiz
                // gecikmeli vibrato (±30 c, 5,5 Hz; insan sesi gibi, core X4Sentez ile aynı)
                val vib = 30.0 * minOf(1.0, maxOf(0.0, (t - 0.15) / 0.15)) * Math.sin(2 * Math.PI * 5.5 * t)
                faz += 2 * Math.PI * 440.0 * Math.pow(2.0, (m - 69 + vib / 100.0) / 12.0) / hiz
                val z = minOf(1.0, t / 0.03) * minOf(1.0, maxOf(0.0, (uzun - t) / 0.04))
                var v = 0.0
                for (h in 1..6) v += Math.sin(h * faz) / h
                x[i] += (0.25 * z * v).toFloat()
            }
        }
        // mikrofon tabanı gibi zayıf gürültü (−55 dB, belirlenimci LCG; core X4Sentez ile aynı). Vibratosuz ve gürültüsüz
        // kusursuz sentezde eşlik puanı eşiğin hemen üstünde (≈ 0,09 > 0,08) çıktı; gerçek seste ikisi de hep vardır.
        val genlik = Math.pow(10.0, -55.0 / 20.0)
        var d = 5L
        for (i in x.indices) {
            d = (1664525L * d + 1013904223L) and 0xFFFFFFFFL
            x[i] += (genlik * (d.toDouble() / 4294967296.0 - 0.5)).toFloat()
        }
        return x
    }

    /** Ürün yolu gerçek çekirdektir (sahte motor değil): sentetik söylenmiş ses (ölçü 3–6, bir nota tiz) → yer + tek hata. */
    @Test fun urunMotoruGercekAnalizYapar() {
        KontrolMotorlari.motor = null
        KontrolMotorlari.coz = { _, _ -> soylenmis(22050) { k, m -> if (k == 5) m + 2 else m } to 22050 }
        val vm = AppViewModel(app)
        val id = eserAc(vm, eser(MELODI))
        akisBaslat(vm, id)
        bekle("sonuç ekranı") { vm.screen == Screen.KontrolSonuc && vm.kontrol.acik != null }
        val s = vm.kontrol.acik!!.kayit.sonuc
        val y = s.yer as YerSonucu.Bulundu
        assertEquals(3, y.olcuBas); assertEquals(6, y.olcuSon)
        assertFalse("tek sesli kayıt eşlikli sayılmaz", s.eslikNedeniyleGuvenilmez)
        // ölçü 4'ün ikinci notası (sıra 5) iki yarım ses tiz söylendi: tek hata, PERDE, yukarı
        val h = s.hatalar.single()
        assertEquals(HataTuru.PERDE, h.tur); assertEquals(1, h.yon); assertEquals(4, h.olcuBas)
        assertTrue("öbür notalar doğru: ${s.dogruOrani}", (s.dogruOrani ?: 0.0) >= 0.9)
    }

    /** Ürün motoru notasız seste uydurmaz: yer bulunamaz, başlangıç ölçüsü sorulur (sahte motor süreye bakardı). */
    @Test fun urunMotoruNotasizSesteYerSorar() {
        KontrolMotorlari.motor = null
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        akisBaslat(vm, id)
        bekle("soru açılır") { vm.kontrol.soru != null }
        assertEquals("sonuç yazılmaz", 0, vm.kontrol.depo.liste().size)
    }
}
