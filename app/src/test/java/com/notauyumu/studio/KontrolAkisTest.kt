package com.notauyumu.studio

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.kontrol.HataTuru
import com.notauyumu.core.kontrol.YerSonucu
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
     * Gelen ses → onay → eser → parti: analiz başlar. K-081: "Kaydı alırken hangi kaydı çaldın?" hiç sorulmaz; parti
     * seçilince analiz doğrudan başlar.
     */
    private fun akisBaslat(vm: AppViewModel, eserId: String) {
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        assertEquals("ilk kez: önce onay", KontrolDurumu.Asama.ONAY, vm.kontrol.asama)
        vm.kontrol.onayla()
        assertEquals(KontrolDurumu.Asama.ESER, vm.kontrol.asama)
        vm.kontrol.eserSecildi(vm.entries.first { it.id == eserId })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        assertEquals(listOf("Alto"), vm.kontrol.partiler.map { it.name })
        vm.kontrol.partiSecildi(vm.kontrol.partiler.first())
        assertEquals("soru yok, analiz başladı", KontrolDurumu.Asama.YOK, vm.kontrol.asama)
    }

    /** K-076 anahtarının eski tercihi: SharedPreferences "kontrol" içinde açık bırakılmış değer (K-081'den önce). */
    private fun eskiDeneyselTercihiAc() {
        app.getSharedPreferences("kontrol", 0).edit().putBoolean("deneysel_refustu", true).commit()
    }

    /**
     * K-081 (eski calinanDosyaMotoraGiderDuyulmazsaSoylenir yerine): eski tercih açık olsa bile parti seçilince soru
     * sorulmaz, motora çalınan kayıt gitmez, "duyulmadı" ya da öneri iletisi yok; gelen klasörü boşalır.
     */
    @Test fun eskiTercihAcikkenBileCalinanKayitMotoraGitmez() {
        eskiDeneyselTercihiAc()
        val girdiler = ArrayList<com.notauyumu.core.kontrol.KontrolGirdisi>()
        KontrolMotorlari.motor = com.notauyumu.core.kontrol.KontrolMotoru { g, il -> girdiler += g; KontrolMotorlari.sahte.kontrolEt(g, il) }
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        akisBaslat(vm, id)
        bekle("sonuç ekranı") { vm.kontrol.acik != null }
        val g = girdiler.single()
        assertNull("çalınan kayıt motora verilmedi", g.calinanReferans)
        assertEquals(0, g.calinanReferansOrnekleme)
        assertFalse(g.calinanReferansNotaZamaninda)
        assertFalse("sonuç deneysel değil", vm.kontrol.acik!!.kayit.deneysel)
        assertEquals("gelen klasörü boş", 0, vm.kontrol.depo.gelenKlasoru().listFiles()!!.size)
    }

    /**
     * K-081 (eski deneyselAnahtarVarsayilanKapaliKaliciSonucIsaretli yerine): eski tercih açık olsa da okunmaz; ard arda
     * iki kontrolün ikisi de deneysel işaretsiz (geçmişten yeniden okununca da). Eski "deneysel" işaretli kayıtlı sonuç
     * işaretiyle okunmaya devam eder.
     */
    @Test fun eskiDeneyselTercihOkunmazYeniSonucIsaretsizEskiKayitIsaretli() {
        eskiDeneyselTercihiAc()
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        val eskiSonuc = com.notauyumu.core.kontrol.KontrolSonucu(id, vm.library.calinacak(id).first.lines.first().id,
            com.notauyumu.core.kontrol.KaynakTuru.NOTA, YerSonucu.Bulundu(1, 1, 0.0),
            listOf(com.notauyumu.core.kontrol.KontrolNotasi(0, 1, 60, 0.0, 1.0, com.notauyumu.core.kontrol.NotaDurumu.DOGRU)),
            emptyList(), com.notauyumu.core.kontrol.GenelTon(0.0, 0.0))
        val eski = vm.kontrol.depo.kaydet(id, "Eski deneysel", eskiSonuc, null, simdi = 1L, deneysel = true)
        akisBaslat(vm, id)
        bekle("ilk sonuç") { vm.kontrol.acik != null }
        Thread.sleep(5)
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.first())
        assertEquals("ikinci kontrolde de soru yok", KontrolDurumu.Asama.YOK, vm.kontrol.asama)
        bekle("ikinci sonuç") { vm.kontrol.depo.liste().size == 3 && vm.kontrol.acik?.kayit?.id == vm.kontrol.depo.liste().first().id }
        val liste = vm.kontrol.depo.liste()
        assertEquals("yeni sonuçlar deneysel değil", listOf(false, false), liste.filter { it.id != eski.id }.map { it.deneysel })
        assertTrue("eski deneysel kayıt işaretiyle okunur", liste.single { it.id == eski.id }.deneysel)
        assertTrue("tercih yerinde dursa da okunmadı", app.getSharedPreferences("kontrol", 0).getBoolean("deneysel_refustu", false))
    }

    /**
     * K-081 (eski calinanYokEskiYolVazgecAtar yerine): K-076 döneminden kalmış, iş bilgisinde "deneysel" ve "calinan"
     * alanları olan bir kontrol işi bile kapalı yolda koşar (çalınan kayıt hazırlanmaz), sonucu deneysel işaretsiz kaydedilir.
     * Parti sorusunda vazgeçince analiz başlamaz, gelen ses atılır.
     */
    @Test fun eskiDeneyselIsBileKapaliYoldaKosarVazgecAtar() {
        val girdiler = ArrayList<com.notauyumu.core.kontrol.KontrolGirdisi>()
        KontrolMotorlari.motor = com.notauyumu.core.kontrol.KontrolMotoru { g, il -> girdiler += g; KontrolMotorlari.sahte.kontrolEt(g, il) }
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        val parti = vm.library.calinacak(id).first.lines.first().id
        val ses = sesDosyasi(vm)
        vm.kontrolIsiBaslat { ctx ->
            AgirIsler.hazirla(ctx, KontrolTuru.ad, "Eski iş", listOf(Uri.fromFile(ses)),
                org.json.JSONObject().put("eser", id).put("parti", parti).put("kaynak", "NOTA").put("baslangic", -1)
                    .put("gelen", ses.absolutePath).put("calinan", "eser").put("deneysel", true))
        }
        bekle("sonuç ekranı") { vm.kontrol.acik != null }
        assertNull("çalınan kayıt hazırlanmadı", girdiler.single().calinanReferans)
        assertFalse("sonuç deneysel değil", vm.kontrol.acik!!.kayit.deneysel)
        assertFalse(vm.kontrol.depo.liste().single().deneysel)
        // ikinci kayıt: parti sorusu açıkken vazgeç
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        if (vm.kontrol.asama == KontrolDurumu.Asama.ONAY) vm.kontrol.onayla()
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.akisiIptal()
        assertNull(vm.kontrol.gelen)
        assertEquals(KontrolDurumu.Asama.YOK, vm.kontrol.asama)
        assertEquals("yeni analiz başlamadı", 1, girdiler.size)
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
    private fun soylenmis(hiz: Int, kaymaCent: Double = 0.0, degistir: (Int, Int) -> Int = { _, m -> m }): FloatArray {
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
                faz += 2 * Math.PI * 440.0 * Math.pow(2.0, (m - 69 + (vib + kaymaCent) / 100.0) / 12.0) / hiz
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

    /**
     * v5 hikâye 5: "Mutlak değerlendirme". Baştan sona 60 cent tiz söylenmiş aynı kayıt: anahtar kapalıyken ton kayması
     * düzeltilir (notalar doğru), açıkken düzeltilmez (perde eşiği 30 cent: notalar hatalı). Ayar kalıcı; iş bilgisi, geçmiş
     * kaydı, ton cümlesi ve hata paketi bunu taşır; kayma grafiğinin verisi her iki durumda da yaklaşık +60 cent gösterir.
     */
    @Test fun mutlakDegerlendirmeTonuDuzeltmez() {
        KontrolMotorlari.motor = null
        KontrolMotorlari.coz = { _, _ -> soylenmis(22050, kaymaCent = 60.0) to 22050 }
        val vm = AppViewModel(app)
        assertFalse("varsayılan kapalı", vm.kontrol.mutlak)
        val id = eserAc(vm, eser(MELODI))
        akisBaslat(vm, id)
        bekle("göreli sonuç") { vm.kontrol.acik != null }
        val goreli = vm.kontrol.acik!!
        assertFalse(goreli.kayit.mutlak)
        assertTrue("göreli: ${goreli.ozet.tonCumlesi}", goreli.ozet.tonCumlesi!!.endsWith("düzeltilerek değerlendirildi."))
        val goreliHata = goreli.kayit.sonuc.notalar.count { it.durum == com.notauyumu.core.kontrol.NotaDurumu.HATALI }
        assertTrue("göreli doğru oranı ${goreli.kayit.sonuc.dogruOrani}", (goreli.kayit.sonuc.dogruOrani ?: 0.0) >= 0.9)
        val gk = com.notauyumu.studio.ui.KontrolMetni.kayma(goreli.kayit.sonuc)!!
        assertEquals("ham sapma ton geri eklenerek ≈ +60", 60.0, gk.noktalar.map { it.cent }.average(), 15.0)

        vm.kontrol.mutlakAyarla(true)
        assertTrue("ayar kalıcı", AppViewModel(app).kontrol.mutlak)
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.first())
        bekle("mutlak sonuç") { vm.kontrol.acik?.kayit?.id?.let { it != goreli.kayit.id } == true }
        val m = vm.kontrol.acik!!
        assertTrue("kayıt mutlak işaretli", m.kayit.mutlak)
        assertTrue("geçmişten okununca da", vm.kontrol.depo.liste().single { it.id == m.kayit.id }.mutlak)
        assertFalse(vm.kontrol.depo.liste().single { it.id == goreli.kayit.id }.mutlak)
        assertTrue("mutlak: ${m.ozet.tonCumlesi}", m.ozet.tonCumlesi!!.contains("Mutlak değerlendirme açık: notalar bu kayma düzeltilmeden değerlendirildi."))
        val mutlakHata = m.kayit.sonuc.notalar.count { it.durum == com.notauyumu.core.kontrol.NotaDurumu.HATALI }
        assertTrue("göreli $goreliHata, mutlak $mutlakHata hatalı", mutlakHata > goreliHata + 4)
        val mk = com.notauyumu.studio.ui.KontrolMetni.kayma(m.kayit.sonuc, mutlak = true)!!
        assertEquals("mutlakta sapma olduğu gibi ≈ +60", 60.0, mk.noktalar.map { it.cent }.average(), 15.0)
        val paket = vm.kontrol.hataPaketiKur(m, "", kayitEkle = false)
        val hata = ZipFile(paket).use { z -> z.getInputStream(z.getEntry("hata.json")).readBytes().decodeToString() }
        assertTrue(hata, hata.contains("\"mutlak\""))
    }

    /** Yer sorusundan yeniden çalıştırma ilk analizin mutlak ayarını korur (anahtar arada değişse bile). */
    @Test fun yerSorusuMutlakAyariniKorur() {
        sureSn = 2
        val girdiler = ArrayList<String>()
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        vm.kontrol.mutlakAyarla(true)
        akisBaslat(vm, id)
        bekle("soru açılır") { vm.kontrol.soru != null }
        assertTrue(vm.kontrol.soru!!.mutlak)
        vm.kontrol.mutlakAyarla(false)
        KontrolMotorlari.motor = com.notauyumu.core.kontrol.KontrolMotoru { g, ilerleme ->
            girdiler += g.eserId
            com.notauyumu.core.kontrol.OrnekKontrol(mod = com.notauyumu.core.kontrol.OrnekKontrol.Mod.BULUNAMADI).kontrolEt(g, ilerleme)
        }
        vm.kontrol.soruYanit(2)
        bekle("sonuç") { vm.kontrol.acik != null }
        assertTrue("yeniden çalıştırma da mutlak", vm.kontrol.acik!!.kayit.mutlak)
        assertEquals(1, girdiler.size)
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
