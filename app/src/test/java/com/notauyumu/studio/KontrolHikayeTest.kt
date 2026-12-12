package com.notauyumu.studio

import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.MusicXmlParser
import com.notauyumu.core.Note
import com.notauyumu.core.kontrol.HataTuru
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolGirdisi
import com.notauyumu.core.kontrol.KontrolMotoru
import com.notauyumu.core.kontrol.NotaDurumu
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.Bildirimler
import com.notauyumu.studio.arkaplan.IsKancalari
import com.notauyumu.studio.arkaplan.KontrolMotorlari
import com.notauyumu.studio.arkaplan.KontrolTuru
import com.notauyumu.studio.arkaplan.OnPlan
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
import kotlin.math.abs

/**
 * v5 K10: GOREV-v5-KONTROL §B'deki kullanıcı hikâyelerinin Android kabul testleri (Robolectric), hikâye başına bir test.
 * Ürün yolu uçtan uca: gelen ses → (PDF / referans ses / kitaplık) → parti → ağır iş (K-044) → geçmiş + sonuç. Perde
 * izi ve hizalama ÜRÜN motorundan (gerçek çekirdek) geçer; yalnız ses çözme (Robolectric'te MediaCodec yok), nota okuma
 * modeli ve Basic Pitch (ONNX yok) test kancasıyla verilir. Sesler sentetiktir (6 harmonik, vibrato; gerçek kayıt yok).
 * Motorun doğruluğu (K1–K8) bu testlerin konusu değildir; her hikâyenin akışının ürün kodunda var olduğunu sınar.
 *
 * Hikâye 6 (hataya dokun → A/B) satır listesine ([com.notauyumu.studio.ui.KontrolMetni], `KontrolDurumu.abDinle`)
 * bağlıdır; o dosyalarda süren çökme düzeltmesi (dal kontrol-cokme-duzelt) birleşince eklenecek (docs/olcumler/v5-dod-envanter.md).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class KontrolHikayeTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val eklenen = ArrayList<String>()
    private val HIZ = 22050

    @Before fun hazirla() {
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively(); File(app.filesDir, "kontrol-cop").deleteRecursively()
        app.getSharedPreferences("kontrol", 0).edit().clear().apply()
        KontrolMotorlari.motor = null // ürün motoru
        KontrolMotorlari.coz = { _, _ -> soylenmis(3, 6) to HIZ }
        OnPlan.onde = true
    }

    @After fun temizle() {
        KontrolMotorlari.coz = null; KontrolMotorlari.motor = null
        IsKancalari.coz = null; IsKancalari.omrOku = null
        OnPlan.onde = false
        val lib = Library(app)
        eklenen.forEach { runCatching { lib.delete(it) } }
        lib.entries().filter { !it.isDemo }.forEach { runCatching { lib.delete(it.id) } }
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively(); File(app.filesDir, "kontrol-cop").deleteRecursively()
    }

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(1200) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    // ------------------------------------------------------------ sentetik eser ve ses

    /** Sekiz ölçülük, tek partili (Alto) ezgi; ölçü başına dört dörtlük (♩ = 0,5 sn). Komşu ölçüler birbirinin aynı değil. */
    private val MELODI = listOf(
        listOf(60, 62, 64, 65), listOf(67, 65, 64, 62), listOf(64, 67, 69, 67), listOf(65, 64, 62, 60),
        listOf(62, 65, 69, 72), listOf(71, 69, 67, 65), listOf(64, 62, 60, 64), listOf(67, 64, 62, 60),
    )

    private fun musicXml(olcuNotalari: List<List<Int>> = MELODI, baslik: String = "Kontrol denemesi"): String {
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
        return """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>$baslik</work-title></work>
            <part-list><score-part id="P1"><part-name>Alto</part-name></score-part></part-list><part id="P1">$olculer</part></score-partwise>"""
    }

    private fun eserAc(vm: AppViewModel): String {
        val f = File(app.cacheDir, "kontrol-hikaye.musicxml").apply { writeText(musicXml()) }
        vm.import(Uri.fromFile(f))
        bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
        return vm.piece!!.entry.id.also { eklenen += it }
    }

    /**
     * [bas]..[son] ölçülerini söyleyen sentetik ses (0,8 sn sessizlikten sonra, ♩ = 0,5 sn; 6 harmonik, 30 ms atak, 40 ms
     * bırakma, gecikmeli ±30 c vibrato, −55 dB taban gürültüsü). [kaymaCent]: bütün notalar bu kadar kayık (eşliksiz pesleşme).
     * [degistir] (sıra, midi) → söylenen midi.
     */
    private fun soylenmis(bas: Int, son: Int, kaymaCent: Double = 0.0, degistir: (Int, Int) -> Int = { _, m -> m }): FloatArray {
        val notalar = MELODI.subList(bas - 1, son).flatten()
        val x = FloatArray(((0.8 + notalar.size * 0.5 + 0.8) * HIZ).toInt())
        notalar.forEachIndexed { k, m0 ->
            val m = degistir(k, m0)
            val i0 = ((0.8 + k * 0.5) * HIZ).toInt()
            val uzun = 0.47
            var faz = 0.0
            for (i in i0 until minOf(x.size, i0 + (uzun * HIZ).toInt())) {
                val t = (i - i0).toDouble() / HIZ
                val vib = 30.0 * minOf(1.0, maxOf(0.0, (t - 0.15) / 0.15)) * Math.sin(2 * Math.PI * 5.5 * t)
                faz += 2 * Math.PI * 440.0 * Math.pow(2.0, (m - 69 + (vib + kaymaCent) / 100.0) / 12.0) / HIZ
                val z = minOf(1.0, t / 0.03) * minOf(1.0, maxOf(0.0, (uzun - t) / 0.04))
                var v = 0.0
                for (h in 1..6) v += Math.sin(h * faz) / h
                x[i] += (0.25 * z * v).toFloat()
            }
        }
        val genlik = Math.pow(10.0, -55.0 / 20.0)
        var d = 5L
        for (i in x.indices) {
            d = (1664525L * d + 1013904223L) and 0xFFFFFFFFL
            x[i] += (genlik * (d.toDouble() / 4294967296.0 - 0.5)).toFloat()
        }
        return x
    }

    /** Uygulama alanındaki gelen ses (içeriği çözme kancası verir; dosya yalnız taşıyıcı). */
    private fun gelenSes(vm: AppViewModel): File = vm.kontrol.depo.gelenDosya("wav").apply { writeBytes(ByteArray(2048) { (it % 7).toByte() }) }

    /** Geçerli başlıklı WAV (ağır işin ön denetimi içeriğe bakar). */
    private fun wav(ad: String, sn: Double = 2.0): File {
        val n = (sn * BasicPitch.SAMPLE_RATE).toInt()
        val b = java.nio.ByteBuffer.allocate(44 + n * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVE".toByteArray()).put("fmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(1).putInt(BasicPitch.SAMPLE_RATE).putInt(BasicPitch.SAMPLE_RATE * 2).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(n * 2)
        repeat(n) { b.putShort((3000 * Math.sin(2 * Math.PI * 220.0 * it / BasicPitch.SAMPLE_RATE)).toInt().toShort()) }
        return File(app.cacheDir, ad).apply { writeBytes(b.array()) }
    }

    /** Notalardan belirlenimci Basic Pitch etkinliği (nota süresince 0,9; başta onset): referans kaydın "çöz" adımı yerine. */
    private fun etkinlik(notalar: List<Note>, sure: Double): BasicPitch.Activations {
        val sr = BasicPitch.SAMPLE_RATE
        val n = (sure * sr / BasicPitch.FFT_HOP).toInt() + 20
        val note = Array(n) { FloatArray(BasicPitch.N_PITCH) }
        val onset = Array(n) { FloatArray(BasicPitch.N_PITCH) }
        for (x in notalar) {
            val p = x.midi - BasicPitch.MIDI_OFFSET
            if (p !in 0 until BasicPitch.N_PITCH) continue
            var ilk = true
            for (f in 0 until n) {
                val t = BasicPitch.frameToTime(f)
                if (t >= x.startSec && t < x.endSec - 0.03) { note[f][p] = 0.9f; if (ilk) { onset[f][p] = 0.9f; ilk = false } }
            }
        }
        return BasicPitch.Activations(n, note, onset)
    }

    private fun ezgiNotalari(kaydir: Int = 0): List<Note> =
        MELODI.flatten().mapIndexed { i, m -> Note(m + kaydir, 0.5 + i * 0.5, 0.45, i / 4 + 1, null, i) }

    /** Gelen ses + ilk kez onay: eser sorusuna gelinir. */
    private fun gelenVeOnay(vm: AppViewModel) {
        vm.kontrol.gelenHazir(gelenSes(vm))
        if (vm.kontrol.asama == KontrolDurumu.Asama.ONAY) vm.kontrol.onayla()
        assertEquals(KontrolDurumu.Asama.ESER, vm.kontrol.asama)
    }

    private fun sonucBekle(vm: AppViewModel, adet: Int = 1) =
        bekle("sonuç ekranı ($adet)") { vm.screen == Screen.KontrolSonuc && vm.kontrol.depo.liste().size == adet && vm.kontrol.acik?.kayit?.id == vm.kontrol.depo.liste().first().id }

    // ------------------------------------------------------------ hikâyeler

    /** 1. "Prova sonrası telefonla aldığım kaydı açıp hocanın PDF'ine göre hatalarımı görmek istiyorum." */
    @Test fun hikaye1_provaKaydiHocaninPdfineGoreHatalar() {
        // ölçü 4'ün ikinci notası iki yarım ses tiz söylendi
        KontrolMotorlari.coz = { _, _ -> soylenmis(3, 6) { k, m -> if (k == 5) m + 2 else m } to HIZ }
        var okunan = 0
        IsKancalari.omrOku = { b, _ ->
            okunan++
            val s = MusicXmlParser.parse(musicXml().toByteArray()).copy(title = b.bilgi.getString("baslik"))
            Library.OkumaSonucu(Library(app).taranmisEserYaz(s, b.id), 1, 1)
        }
        val vm = AppViewModel(app)
        gelenVeOnay(vm)
        val pdf = File(app.cacheDir, "Hocanın notası.pdf").apply { writeBytes("%PDF-1.4\n%sentetik\n".toByteArray() + ByteArray(512)) }
        vm.kontrol.notaEkle(listOf(Uri.fromFile(pdf)), pdf = true)
        bekle("nota okunur, parti sorulur (eser sayfası açılmaz)") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        eklenen += vm.kontrol.secilenEser!!.id
        assertEquals(1, okunan)
        assertEquals("Hocanın notası", vm.kontrol.secilenEser!!.title)
        assertEquals(Screen.Kontrol, vm.screen)
        vm.kontrol.partiSecildi(vm.kontrol.partiler.single())
        sonucBekle(vm)
        val s = vm.kontrol.acik!!.kayit.sonuc
        assertEquals(KaynakTuru.NOTA, s.kaynak)
        val y = s.yer as YerSonucu.Bulundu
        assertEquals(3..6, y.olcuBas..y.olcuSon)
        val h = s.hatalar.single()
        assertEquals(HataTuru.PERDE, h.tur); assertEquals(4, h.olcuBas); assertEquals(1, h.yon)
    }

    /** 2. "Hocanın gruba attığı Bas kaydına göre, WhatsApp'tan attığım kendi sesli mesajımı kontrol etmek istiyorum." */
    @Test fun hikaye2_whatsappSesliMesajiHocaninKaydinaGore() {
        // WhatsApp sesli mesajı: Ogg/Opus, "Paylaş" ile audio/ogg türünde gelir
        assertTrue(MainActivity.sesPaylasimi(Intent(Intent.ACTION_SEND).apply { type = "audio/ogg" }))
        val girdiler = ArrayList<KontrolGirdisi>()
        // akışı sınar: motor sahte (referanstan çıkan nota dizisinin motora gidişi ayrıca denetlenir)
        KontrolMotorlari.motor = KontrolMotoru { g, il -> girdiler += g; KontrolMotorlari.sahte.kontrolEt(g, il) }
        // hocanın Bas kaydı (tek parti): Basic Pitch yerine ezginin kendisi bir oktav aşağıda
        val ref = ezgiNotalari(kaydir = -12)
        val refSes = soylenmis(1, 8)
        IsKancalari.coz = { _, _, ilerle -> ilerle(0.5f, "çözülüyor"); refSes.copyOf() to etkinlik(ref, ref.last().endSec + 1.0) }
        val opus = vm0Opus()
        val vm = AppViewModel(app)
        vm.kontrol.sesGeldi(Uri.fromFile(opus))
        bekle("Ogg/Opus kabul edilir, onay sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.ONAY }
        assertNotNull("ses uygulama alanına kopyalandı", vm.kontrol.gelen)
        vm.kontrol.onayla()
        vm.kontrol.referansEkle(Uri.fromFile(wav("Hoca bas.wav")))
        bekle("referanstan eser çıkar, parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        eklenen += vm.kontrol.secilenEser!!.id
        assertEquals(KaynakTuru.REFERANS, vm.kontrol.kaynak)
        vm.kontrol.partiSecildi(vm.kontrol.partiler.single())
        sonucBekle(vm)
        val g = girdiler.single()
        assertEquals(KaynakTuru.REFERANS, g.kaynak)
        assertEquals("motor referanstan çıkan notalara göre kontrol eder",
            ref.map { it.midi }, g.eser.lines.single { it.id == g.parti }.notes.map { it.midi })
        assertEquals(KaynakTuru.REFERANS, vm.kontrol.acik!!.kayit.sonuc.kaynak)
        assertEquals("gelen klasörü boş (ses geçmişe taşındı)", 0, vm.kontrol.depo.gelenKlasoru().listFiles()!!.size)
    }

    /** Ogg sihirli baytlı (WhatsApp .opus) dosya; içerik çözme kancasından gelir. */
    private fun vm0Opus(): File = File(app.cacheDir, "PTT-20261206-WA0001.opus").apply {
        writeBytes("OggS".toByteArray() + ByteArray(24) + "OpusHead".toByteArray() + ByteArray(2048) { (it % 11).toByte() })
    }

    /** 3. "Hocanın kaydı piyanolu/tutti; yalnız benim partime göre kontrol istiyorum." */
    @Test fun hikaye3_tuttiReferanstaYalnizKendiPartim() {
        val girdiler = ArrayList<KontrolGirdisi>()
        KontrolMotorlari.motor = KontrolMotoru { g, il -> girdiler += g; KontrolMotorlari.sahte.kontrolEt(g, il) }
        // iki partili tutti: üst ses ezginin bir oktav üstü, alt ses bir oktav altı
        val ust = ezgiNotalari(kaydir = 12); val alt = ezgiNotalari(kaydir = -12)
        IsKancalari.coz = { _, _, ilerle -> ilerle(0.5f, "çözülüyor"); soylenmis(1, 8) to etkinlik(ust + alt, ust.last().endSec + 1.0) }
        val vm = AppViewModel(app)
        vm.importRecording(Uri.fromFile(wav("Prova tutti.wav")), Library.RecordingKind.TUTTI, 2)
        bekle("tutti kayıttan eser") { vm.entries.any { it.id.startsWith("kayit-") } && vm.importProgress == null }
        val e = vm.entries.first { it.id.startsWith("kayit-") }.also { eklenen += it.id }
        gelenVeOnay(vm)
        vm.kontrol.eserSecildi(e, KaynakTuru.REFERANS)
        bekle("partiler sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        assertEquals("tutti'den iki parti", 2, vm.kontrol.partiler.size)
        val benim = vm.kontrol.partiler.minByOrNull { h -> h.notes.map { it.midi }.average() }!!
        vm.kontrol.partiSecildi(benim)
        sonucBekle(vm)
        val g = girdiler.single()
        assertEquals("motor yalnız seçilen partiye göre", benim.id, g.parti)
        val secilen = g.eser.lines.single { it.id == g.parti }.notes.map { it.midi }
        assertTrue("seçilen parti alt ses: $secilen", secilen.average() < 60)
        assertEquals(benim.id, vm.kontrol.acik!!.kayit.sonuc.parti)
    }

    /** 4. "Eserin yalnız ortasını kaydettim; uygulama yerini kendisi bulsun." */
    @Test fun hikaye4_ortasiKaydedilenKayittaYerKendiligindenBulunur() {
        KontrolMotorlari.coz = { _, _ -> soylenmis(4, 7) to HIZ }
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        gelenVeOnay(vm)
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.single())
        sonucBekle(vm)
        assertNull("başlangıç ölçüsü sorulmadı", vm.kontrol.soru)
        val s = vm.kontrol.acik!!.kayit.sonuc
        val y = s.yer as YerSonucu.Bulundu
        assertEquals(4..7, y.olcuBas..y.olcuSon)
        assertTrue("doğru söylenen bölümde hata yok: ${s.hatalar}", s.hatalar.none { it.tur == HataTuru.PERDE || it.tur == HataTuru.OKTAV })
    }

    /** 5. "Eşliksiz söyledim ve hepsi biraz pes; her nota kırmızı olmasın, genel pesliği ayrıca söylesin." */
    @Test fun hikaye5_hepsiBirazPesTopluKirmiziYokGenelTonSoylenir() {
        KontrolMotorlari.coz = { _, _ -> soylenmis(3, 6, kaymaCent = -40.0) to HIZ }
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        gelenVeOnay(vm)
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.single())
        sonucBekle(vm)
        val s = vm.kontrol.acik!!.kayit.sonuc
        assertFalse(s.eslikNedeniyleGuvenilmez)
        assertNotNull("genel ton bildirilir", s.ton)
        val ton = s.ton!!
        assertTrue("kayma ±10 c içinde: ${ton.kaymaCent}", abs(ton.kaymaCent - -40.0) <= 10.0)
        val hatali = s.notalar.count { it.durum == NotaDurumu.HATALI }
        assertEquals("notalar topluca kırmızı değil: ${s.hatalar}", 0, hatali)
        assertTrue("doğru oranı: ${s.dogruOrani}", (s.dogruOrani ?: 0.0) >= 0.9)
    }

    /**
     * 7. "Hatalı bölümü yavaşlatıp döngüde çalışıp, yalnız o bölümü yeniden kaydedip ilerlememi görmek istiyorum."
     * Seçili bölüm Dinle'de o ölçülerle açılır, hız %60'a indirilir; "Bu bölümü yeniden kontrol et" eser ve parti
     * sorulmadan yeni kaydı o bölümden başlatır; sonuçta önce/sonra yan yana ve ilerleme görünür.
     */
    @Test fun hikaye7_bolumuYavasCalisYenidenKaydetIlerlemeGor() {
        KontrolMotorlari.coz = { _, _ -> soylenmis(3, 6) { k, m -> if (k == 5 || k == 6) m - 2 else m } to HIZ }
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        gelenVeOnay(vm)
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.single())
        sonucBekle(vm)
        val ilk = vm.kontrol.acik!!
        assertTrue("ölçü 4'te hata: ${ilk.kayit.sonuc.hatalar}", ilk.kayit.sonuc.hatalar.any { it.olcuBas == 4 })
        val bolum = 3..6
        vm.kontrol.bolumuCalis(ilk, bolum)
        bekle("eser sayfası o bölümle") { vm.screen == Screen.Piece && vm.range == bolum && vm.kontrol.calisilan != null }
        assertEquals(ilk.kayit.sonuc.parti, vm.lineId)
        vm.updatePrefs(vm.prefs.copy(tempoPercent = 60))
        assertEquals("yavaşlatıldı", 60, vm.prefs.tempoPercent)
        vm.kontrol.calisilaniYenidenKontrol()
        assertEquals(Screen.Kontrol, vm.screen)
        assertEquals(bolum, vm.kontrol.hedef!!.bolum)
        assertFalse("mikrofon kendiliğinden açılmaz (R-4)", vm.kontrol.kaydediyor)
        // yeni kayıt: bölüm doğru söylendi
        KontrolMotorlari.coz = { _, _ -> soylenmis(3, 6) to HIZ }
        Thread.sleep(5)
        vm.kontrol.gelenHazir(gelenSes(vm))
        assertEquals("eser ve parti sorulmaz", KontrolDurumu.Asama.YOK, vm.kontrol.asama)
        sonucBekle(vm, adet = 2)
        val son = vm.kontrol.acik!!
        assertNotNull("önce/sonra yan yana", son.onceki)
        val o = son.onceki!!
        assertEquals(2, son.zaman.size)
        assertTrue("ilerleme: ${o.once.dogruOrani} → ${o.simdi.dogruOrani}", (o.simdi.dogruOrani ?: 0.0) > (o.once.dogruOrani ?: 1.0))
        vm.updatePrefs(vm.prefs.copy(tempoPercent = 100))
    }

    /**
     * 8. "Uzun kaydın analizi ekran kapalıyken bitsin, bildirim gelsin." Analiz ağır iştir (K-044): süreç ölse de kaldığı
     * adımdan sürer (kayıt yeniden çözülmez); uygulama arkadayken bitince bildirim gelir; bildirime dokununca (uygulama
     * yeniden açılırken) sonuç ekranı TEK kayıtla açılır.
     */
    @Test fun hikaye8_uzunKayitArkadaBiterBildirimleSonucAcilir() {
        var cozulen = 0
        val uzun = FloatArray(HIZ * 180).also { soylenmis(3, 6).copyInto(it) } // 3 dakikalık kayıt
        KontrolMotorlari.coz = { _, _ -> cozulen++; uzun to HIZ }
        KontrolMotorlari.motor = KontrolMotorlari.sahte // 3 dk ürün analizi Robolectric'te yavaş; süre K9'da cihazda ölçülür
        val vm0 = AppViewModel(app)
        val id = eserAc(vm0)
        val parti = Library(app).calinacak(id).first.let { s -> s.voices.ifEmpty { s.lines } }.single().id
        val ses = gelenSes(vm0)
        val is_ = KontrolTuru.hazirla(app, ses, id, parti, KaynakTuru.NOTA, "Kontrol denemesi", gelen = ses)
        // süreç "coz" adımından sonra öldü
        val e = runCatching { AgirIsler.calistir(app, is_, durdu = { AgirIsler.adimTamam(app, is_, "coz") }) }.exceptionOrNull()
        assertTrue("iş kesildi: $e", e is AgirIsler.Kesildi)
        assertEquals(1, cozulen)
        // uygulama arkada (ekran kapalı): iş sürer ve biter, kayıt yeniden çözülmez
        OnPlan.onde = false
        val son = AgirIsler.calistir(app, is_) as AgirIsler.Son.Tamam
        assertEquals("kaldığı adımdan sürdü", 1, cozulen)
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        Bildirimler.kanallariKur(app)
        assertEquals(app.getString(R.string.is_kontrol_bitti, "Kontrol denemesi"), AgirIsler.bittiMetni(app, is_, son, onde = false))
        AgirIsler.bittiBildirimi(app, is_, son)
        val n = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
        val niyet = shadowOf(n.contentIntent).savedIntent
        assertEquals(is_, niyet.getStringExtra(Bildirimler.EK_AGIR_IS))
        // bildirime dokunuldu: uygulama açılır (MainActivity: yeni görünüm modeli, sonra işin sonucuna git)
        OnPlan.onde = true
        val vm = AppViewModel(app)
        vm.agirIsSonucunaGit(niyet.getStringExtra(Bildirimler.EK_AGIR_IS)!!)
        // (düzeltme öncesi: açılış denetimi işi "açmadan" işliyor, bildirimin isteği yok sayılıyordu; ekran Kitaplık'ta kalıyordu)
        bekle("sonuç ekranı") { vm.screen == Screen.KontrolSonuc && vm.kontrol.acik != null }
        repeat(20) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }
        assertEquals("sonuç geçmişe bir kez yazılır", 1, vm.kontrol.depo.liste().size)
        assertTrue(vm.kontrol.acik!!.kayit.sonuc.yer is YerSonucu.Bulundu)
        assertNull("iş klasörü temizlendi", AgirIsler.isler(app).firstOrNull { it.first == is_ })
    }

    /** K-109 (Bitti C): mikrofon kapalıyken alınmış sessiz kayıt analize girmez; ne yapılacağını söyleyen ileti görünür. */
    @Test fun hikaye9_sessizKayittaAnlasilirIleti() {
        KontrolMotorlari.coz = { _, _ -> FloatArray(HIZ * 6) to HIZ }
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        gelenVeOnay(vm)
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.single())
        val ileti = app.getString(R.string.kontrol_kayit_sessiz)
        bekle("sessiz kayıt iletisi") { vm.message == ileti }
        assertEquals("Kayıtta ses duyulmadı. Mikrofonun önü açık olsun, telefonu yakına koyup yeniden kaydet ya da başka bir kayıt seç.", ileti)
        assertNull("başlangıç ölçüsü sorulmadı", vm.kontrol.soru)
        assertTrue("geçmişe sonuç yazılmadı", vm.kontrol.depo.liste().isEmpty())
    }
}
