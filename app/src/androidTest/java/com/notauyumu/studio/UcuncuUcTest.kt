package com.notauyumu.studio

import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.notauyumu.core.ArrangementBuilder
import com.notauyumu.core.MixSettings
import com.notauyumu.core.Score
import com.notauyumu.core.SynthRenderer
import com.notauyumu.studio.audio.PracticeEngine
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.PageLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.RandomAccessFile

/**
 * Uçtan uca cihaz testleri: uygulamanın gerçek veri yolları (ONNX Runtime, PdfRenderer, MediaCodec,
 * AudioTrack) emülatörde çalıştırılır. Süreler "NU_TEST" etiketiyle loglanır.
 */
@RunWith(AndroidJUnit4::class)
class UcuncuUcTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val testCtx = InstrumentationRegistry.getInstrumentation().context
    private val lib = Library(ctx)

    private fun log(msg: String) { Log.i("NU_TEST", msg); println("NU_TEST $msg") }

    private inline fun <T> timed(label: String, block: () -> T): T {
        val t0 = System.currentTimeMillis()
        val r = block()
        log("$label: ${System.currentTimeMillis() - t0} ms")
        return r
    }

    private fun asset(name: String): File {
        val f = File(ctx.cacheDir, name)
        testCtx.assets.open(name).use { i -> f.outputStream().use { i.copyTo(it) } }
        return f
    }

    private fun demo(): Score = lib.load(Library.DEMO_ID)

    private fun wav(name: String, x: FloatArray, rate: Int = 22050): File {
        val f = File(ctx.cacheDir, name)
        RandomAccessFile(f, "rw").use { r ->
            r.setLength(0)
            fun le32(v: Int) = r.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte()))
            fun le16(v: Int) = r.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
            r.writeBytes("RIFF"); le32(36 + x.size * 2); r.writeBytes("WAVEfmt "); le32(16); le16(1); le16(1)
            le32(rate); le32(rate * 2); le16(2); le16(16); r.writeBytes("data"); le32(x.size * 2)
            val b = ByteArray(x.size * 2)
            for (i in x.indices) { val s = (x[i].coerceIn(-1f, 1f) * 32767).toInt(); b[2 * i] = s.toByte(); b[2 * i + 1] = (s shr 8).toByte() }
            r.write(b)
        }
        return f
    }

    private fun render(score: Score, rate: Int = 22050): FloatArray {
        val mix = MixSettings(ownGain = 0.9f, othersGain = 0.9f, metronome = false, countIn = false, startingPitch = false)
        val arr = ArrangementBuilder.build(score, score.lines[0].id, mix, 0.0, score.durationSec)
        val r = SynthRenderer(rate, arr, mix)
        val out = ArrayList<Float>(); val buf = FloatArray(2048)
        while (r.render(buf)) buf.forEach { out += it }
        return out.toFloatArray()
    }

    @Test fun t01_uygulamaAcilir() {
        ActivityScenario.launch(MainActivity::class.java).use { s -> Thread.sleep(3000); s.onActivity { } }
        log("açılış tamam")
    }

    @Test fun t02_demoYuklenir() {
        val s = timed("demo yükleme") { demo() }
        assertTrue(s.lines.size >= 4)
    }

    @Test fun t03_calismaSesiCalar() {
        val s = demo()
        val mix = MixSettings(countIn = false)
        val arr = ArrangementBuilder.build(s, s.lines[0].id, mix, 0.0, minOf(8.0, s.durationSec))
        val e = PracticeEngine(arr, mix, listenToMic = false, latencySec = 0.0)
        e.start(); Thread.sleep(3000)
        val t = e.scoreTimeSec()
        e.stop()
        log("çalma: 3 sn sonra eser zamanı $t, hata=${e.failure}")
        assertEquals(null, e.failure)
        assertTrue("çalma ilerlemedi ($t)", t > 1.5)
    }

    @Test fun t04_fotograftanOkur() {
        // Gerçek fotoğraf depodan çıkarıldı (kaynağı belgelenmemiş, UYUM denetimi); yerelde assets'e konursa çalışır.
        if (runCatching { testCtx.assets.open("fotograf.jpg").close() }.isFailure) return
        val f = asset("fotograf.jpg")
        val page = timed("fotoğraf açma") { PageLoader.image(ctx, Uri.fromFile(f)) }
        val e = timed("fotoğraf OMR") { lib.importScanned("Foto", listOf(page)) { _, _ -> } }
        val s = lib.load(e.id)
        log("fotoğraf: ${s.lines.size} parti, ${s.lines.sumOf { it.notes.size }} nota, ${s.measures.size} ölçü")
        assertTrue(s.lines.isNotEmpty() && s.lines.sumOf { it.notes.size } > 10)
    }

    @Test fun t05_pdfdenOkur() {
        val png = asset("tabi.png")
        val bmp = BitmapFactory.decodeFile(png.path)
        val pdf = File(ctx.cacheDir, "tabi.pdf")
        PdfDocument().apply {
            val p = startPage(PdfDocument.PageInfo.Builder(595, (595L * bmp.height / bmp.width).toInt(), 1).create())
            p.canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 0, 595, (595L * bmp.height / bmp.width).toInt()), null)
            finishPage(p); pdf.outputStream().use { writeTo(it) }; close()
        }
        val uri = Uri.fromFile(pdf)
        assertEquals(PageLoader.Kind.PDF, PageLoader.kindOf(ctx, uri))
        val pages = timed("PDF sayfaları") { PageLoader.pdfPages(ctx, uri) }
        val e = timed("PDF OMR") { lib.importScanned("PDF", pages) { _, _ -> } }
        val s = lib.load(e.id)
        log("PDF: ${s.lines.size} parti, ${s.lines.sumOf { it.notes.size }} nota, ${s.measures.size} ölçü")
        assertTrue(s.lines.sumOf { it.notes.size } > 10)
    }

    @Test fun t06_tuttiKayittanPartiler() {
        val s = demo()
        val f = wav("tutti.wav", render(s))
        val e = timed("tutti kayıt (otomatik ses sayısı)") { lib.importRecording(Uri.fromFile(f), Library.RecordingKind.TUTTI, 0) { _, _ -> } }
        val r = lib.load(e.id)
        log("tutti: ${r.lines.size} parti: " + r.lines.joinToString { "${it.name}=${it.notes.size}" })
        assertEquals("otomatik ses sayısı", 4, r.lines.size)
    }

    @Test fun t07_tekPartiKayit() {
        val s = demo()
        val solo = s.copy(lines = listOf(s.lines[0]))
        val f = wav("solo.wav", render(solo))
        val e = timed("tek parti kayıt") { lib.importRecording(Uri.fromFile(f), Library.RecordingKind.SINGLE, 1) { _, _ -> } }
        val r = lib.load(e.id)
        log("tek parti: ${r.lines[0].notes.size} nota (notada ${solo.lines[0].notes.size})")
        assertTrue(r.lines[0].notes.size >= solo.lines[0].notes.size / 2)
    }

    @Test fun t08_notaArtiKayit() {
        val s = demo()
        val fast = s.scaled(1.25)
        val full = render(fast)
        val from = (fast.measures[1].startSec * 22050).toInt()
        val f = wav("ref.wav", FloatArray(22050) + full.copyOfRange(from, full.size))
        val t = timed("nota + kayıt eşleştirme") { lib.analyzeRecording(Library.DEMO_ID, Uri.fromFile(f)) { _, _ -> } }
        log("özet: ${t.metin}")
        val e = lib.commitAligned(t)
        val r = lib.load(e.id)
        log("eşleştirme: ${e.composer}; " + r.lines.joinToString { it.name })
        assertTrue(r.measures.size >= 2)
    }

    // ---------------- Görev 2 senaryoları

    /** Ek görev 3 §1.5: tek partili, 2 yarım ses tiz kayıt → özet partiyi ve ton farkını bulur; düzeltme uygulanır. */
    @Test fun t15_kayitOzetiVeDuzeltme() {
        val s = demo()
        val parti = s.lines[1]
        val tek = com.notauyumu.core.align.ScoreAligner.transpose(s.copy(lines = listOf(parti)), 2)
        val f = wav("tek-parti-tiz.wav", render(tek))
        val t = timed("kayıt özeti") { lib.analyzeRecording(Library.DEMO_ID, Uri.fromFile(f)) { _, _ -> } }
        log("özet: ${t.metin}")
        assertEquals(listOf(parti.id), t.ozet.partiler)
        assertEquals(2, t.ozet.yarimSes)
        // Kullanıcı "aynı tonda, bütün partiler" diye düzeltirse eşleşme bu seçimle yapılır
        val d = lib.reanalyze(t, s.lines.map { it.id }, 0)
        log("düzeltilmiş: ${d.metin}")
        assertEquals(0, d.ozet.yarimSes)
        assertTrue(d.duzeltildi)
    }

    /** Ek görev 3 §4: parti kaydı (farklı tempoda) partisine eşlenir, eserin zamanına oturur, pakette taşınır. */
    @Test fun t16_partiKaydiOrtakZamandaVePakette() {
        val s = demo()
        val parti = s.lines[2]
        val f = wav("parti-hizli.wav", render(s.copy(lines = listOf(parti)).scaled(1.2)))
        val (bulunan, metin) = timed("parti kaydı ekleme") { lib.addPartRecording(Library.DEMO_ID, Uri.fromFile(f), null) { _, _ -> } }
        log("parti kaydı: $metin")
        assertEquals(parti.id, bulunan)
        val k = lib.partRecordings(Library.DEMO_ID).single()
        assertEquals(parti.id, k.lineId)
        // Görev 4 B: ilk parti kaydı ekseni kurar; kayıt gerilmez, eser kaydın zamanını izler
        val calinan = lib.calinacak(Library.DEMO_ID).first
        val kayitSn = k.samples.size / 22050.0
        assertTrue("süre ${calinan.durationSec} / $kayitSn", kotlin.math.abs(calinan.durationSec - kayitSn) < 0.01 * kayitSn + 0.05)
        val pkt = lib.exportPackage(listOf(Library.DEMO_ID), "Parti", withAudio = true)
        val e = lib.import(Uri.fromFile(pkt))
        assertEquals(listOf(parti.id), lib.partRecordings(e.id).map { it.lineId })
        lib.delete(e.id); lib.deletePartRecordings(Library.DEMO_ID)
    }

    /**
     * Görev 4 B (DoD 5): Ekrem'in akışı, notanın temposu kayıttan farklıyken (Kızılcıklar: nota 90, kayıt ~146). Bas
     * kaydı 1,6 kat hızlı eklenir, "Dinle" (kayıt + sentez, %100) gerçek zamanla çalınır: eser zamanı duvar saatiyle aynı
     * hızda ilerlemeli (±%1), çalma süresi kayıt süresine eşit olmalı (±%1, ses çıkışı gecikmesi payıyla).
     */
    @Test fun t18_dinleKayitHizindaCalar() {
        lib.deletePartRecordings(Library.DEMO_ID)
        val s = demo()
        val parti = s.lines[3]
        val f = wav("bas-hizli.wav", render(s.copy(lines = listOf(parti)).scaled(1.6)))
        timed("bas kaydı ekleme") { lib.addPartRecording(Library.DEMO_ID, Uri.fromFile(f), parti.id) { _, _ -> } }
        try {
            val (score, _) = lib.calinacak(Library.DEMO_ID)
            val kayitlar = lib.partRecordings(Library.DEMO_ID)
            val kayitSn = kayitlar.single().samples.size / 22050.0
            val from = score.measures.first().startSec; val until = score.measures.last().endSec
            val mix = MixSettings(ownGain = 0.9f, backingGain = 0.7f, metronome = false, countIn = true)
            // Dinle: kaydı olan bas partisinin sentezi susar (AppViewModel.beginSession gibi)
            val arr = ArrangementBuilder.build(score.copy(lines = score.lines.map { if (it.id == parti.id) it.copy(notes = emptyList()) else it }), s.lines[0].id, mix, from, until)
            val e = PracticeEngine(arr, mix, listenToMic = false, latencySec = 0.0, backingFrom = from, backingUntil = until, partiKayitlari = kayitlar)
            val t0 = System.nanoTime()
            e.start()
            Thread.sleep((arr.countInSec * 1000).toLong() + 2000)
            val a0 = e.scoreTimeSec(); val w0 = System.nanoTime()
            Thread.sleep(((until - from) * 1000).toLong() - 4000)
            val a1 = e.scoreTimeSec(); val w1 = System.nanoTime()
            while (!e.finished && System.nanoTime() - t0 < ((arr.lengthSec + 5) * 1e9).toLong()) Thread.sleep(20)
            val toplam = (System.nanoTime() - t0) / 1e9
            e.stop()
            val hiz = (a1 - a0) / ((w1 - w0) / 1e9)
            val calma = toplam - arr.countInSec - 0.3
            log("dinle: eser ${score.tempoBpm.toInt()} vuruş/dk, kayıt %.2f sn, eser %.2f sn, çalma %.2f sn (oran %.4f), eser zamanı hızı ×%.4f, hata=${e.failure}"
                .format(kayitSn, until - from, calma, calma / kayitSn, hiz))
            assertEquals(null, e.failure)
            assertEquals(1.0, (until - from) / kayitSn, 0.01)
            assertEquals(1.0, hiz, 0.01)
            assertEquals(kayitSn, calma, 0.01 * kayitSn + 0.4)
        } finally { lib.deletePartRecordings(Library.DEMO_ID) }
    }

    @Test fun t09_koroPaketiGidisDonus() {
        val pkt = timed("Koro Paketi oluşturma") { lib.exportPackage(listOf(Library.DEMO_ID), "Deneme", withAudio = false) }
        val e = timed("Koro Paketi açma") { lib.import(Uri.fromFile(pkt)) }
        val a = demo(); val b = lib.load(e.id)
        log("paket: ${pkt.length()} bayt, partiler ${b.lines.map { it.name }}")
        assertEquals(a.lines.map { it.notes.size }, b.lines.map { it.notes.size })
        lib.delete(e.id)
    }

    /**
     * UYUM #132: çok eserli Koro Paketi ve uygulamanın kapatılıp yeniden açılması. Paket iki eserle açılır; parti ve
     * tempo seçimi yapılır; uygulama kapatılır, yeni bir süreç gibi kitaplık baştan okunur ve ekran yeniden açılır.
     */
    @Test fun t17_cokEserliPaketVeYenidenAcilis() {
        val kopya = lib.import(Uri.fromFile(lib.exportPackage(listOf(Library.DEMO_ID), "Kopya", withAudio = false)))
        val pkt = lib.exportPackage(listOf(Library.DEMO_ID, kopya.id), "Bahar Konseri", withAudio = false)
        val acilan = timed("çok eserli paket açma") { lib.importPackage(pkt.readBytes()) }
        log("çok eserli paket: ${acilan.size} eser, ${pkt.length()} bayt")
        assertEquals(2, acilan.size)
        val ikinci = acilan[1]
        val parti = lib.load(ikinci.id).lines.last().id
        lib.setLastLine(ikinci.id, parti)
        lib.setBaseTempo(ikinci.id, 77.0)
        // Uygulama açılıp kapatılır (ekran gerçekten çizilir), sonra kitaplık yeni bir örnekle baştan okunur
        ActivityScenario.launch(MainActivity::class.java).use { s -> Thread.sleep(1500); s.onActivity { } }
        val yeni = Library(ctx)
        val idler = yeni.entries().map { it.id }
        assertTrue("eserler kalıcı: $idler", acilan.all { it.id in idler })
        assertEquals(parti, yeni.lastLine(ikinci.id))
        assertEquals(77.0, yeni.baseTempo(ikinci.id)!!, 0.01)
        ActivityScenario.launch(MainActivity::class.java).use { s -> Thread.sleep(1500); s.onActivity { } }
        (acilan + kopya).forEach { yeni.delete(it.id) }
    }

    @Test fun t10_perdeBozulmadanYavaslatma() {
        val ses = render(demo())
        val uzun = FloatArray(ses.size * 8) { ses[it % ses.size] } // ~3,5 dk
        val out = timed("yavaşlatma %50 (${uzun.size / 22050} sn ses)") { com.notauyumu.core.TimeStretch.stretch(uzun, 22050, 0.5) }
        assertTrue(out.size in (uzun.size * 1.95).toInt()..(uzun.size * 2.05).toInt())
    }

    @Test fun t11_gecikmeOlcumZinciriCalisir() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.RECORD_AUDIO)
        val s = com.notauyumu.core.GecikmeOlcumu.bipEseri()
        val mix = MixSettings(ownGain = 1f, othersGain = 0f, metronome = false, countIn = false, startingPitch = false)
        val e = PracticeEngine(ArrangementBuilder.build(s, s.lines[0].id, mix, 0.0, s.durationSec), mix, listenToMic = true, latencySec = 0.0)
        e.start()
        val t0 = System.currentTimeMillis()
        while (!e.finished && e.failure == null && System.currentTimeMillis() - t0 < 15_000) Thread.sleep(50)
        e.stop()
        val r = com.notauyumu.core.GecikmeOlcumu.hesapla(e.samples.toList())
        // Emülatörün mikrofonu hoparlörü duymaz: sonuç beklenmez, ama zincir hatasız çalışmalı ve örnek üretmeli
        log("gecikme ölçümü: ${e.samples.size} örnek, sonuç ${r?.gecikmeMs ?: "yok"} ms, hata=${e.failure}")
        assertEquals(null, e.failure)
        assertTrue(e.samples.size > 100)
    }

    @Test fun t12_duzeltmeTaslagiVePiyanoRolu() {
        val pkt = lib.exportPackage(listOf(Library.DEMO_ID), "Taslak", withAudio = false)
        val e = lib.import(Uri.fromFile(pkt))
        val s = lib.load(e.id)
        val bas = s.lines.last()
        // Bas partisini eşlik (piyano) say: söylenecek partilerden çıkmalı, kaydedip açınca da öyle kalmalı
        val d = com.notauyumu.core.edit.ScoreEditor.setAccompaniment(s, bas.id, true)
        lib.saveDraft(e.id, d)
        val geri = lib.loadDraft(e.id)!!
        assertTrue(geri.hasAccompaniment)
        assertEquals(s.lines.size - 1, geri.voices.size)
        lib.saveEdited(e.id, geri); lib.deleteDraft(e.id)
        assertEquals(null, lib.loadDraft(e.id))
        assertEquals(s.lines.size - 1, lib.load(e.id).voices.size)
        log("taslak + piyano rolü tamam: ${lib.load(e.id).voices.map { it.name }}")
        lib.delete(e.id)
    }

    /** WhatsApp'ın yaptığı gibi: paket bir content:// adresiyle, tür bilgisi octet-stream olarak gelir. */
    @Test fun t13_whatsappPaketiAcilir() {
        val pkt = lib.exportPackage(listOf(Library.DEMO_ID), "WhatsApp Deneme", withAudio = false)
        assertTrue("uzantı ${pkt.name}", pkt.name.endsWith(".notauyumu"))
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", pkt)
        val pm = ctx.packageManager
        fun bizimMi(i: android.content.Intent) = pm.queryIntentActivities(i, 0).any { it.activityInfo.packageName == ctx.packageName }
        val view = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, "application/octet-stream").addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/octet-stream").putExtra(android.content.Intent.EXTRA_STREAM, uri)
        val zip = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, "application/zip")
        assertTrue("VIEW octet-stream bize gelmiyor", bizimMi(view))
        assertTrue("SEND octet-stream bize gelmiyor", bizimMi(send))
        assertTrue("VIEW zip bize gelmiyor", bizimMi(zip))
        val once = lib.entries().size
        view.setClassName(ctx, MainActivity::class.java.name).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(view).use {
            val t0 = System.currentTimeMillis()
            while (lib.entries().size == once && System.currentTimeMillis() - t0 < 10_000) Thread.sleep(200)
        }
        val yeni = lib.entries().filter { it.title == "Isınma Korali" && !it.isDemo }
        log("WhatsApp benzeri açılış: kitaplık $once → ${lib.entries().size}")
        assertTrue("paket kitaplığa eklenmedi", yeni.isNotEmpty())
        yeni.forEach { lib.delete(it.id) }
    }

    /** 2.8: hoparlör modu değerlendiricisinin cihazdaki işlemci yükü. */
    @Test fun t14_hoparlorDegerlendiricisiCihazda() {
        val s = demo(); val parti = s.lines[0]
        val sr = 22050
        val ses = render(s, sr).let { x -> FloatArray(30 * sr) { x[it % x.size] } }
        val kal = com.notauyumu.core.hoparlor.Kalibrasyon.coz(com.notauyumu.core.hoparlor.Kalibrasyon.sinyal(sr).let { x -> FloatArray(x.size + sr / 4) { if (it >= 2600 && it - 2600 < x.size) x[it - 2600] * 0.3f else 0f } }, sr)
        val mix = MixSettings(ownGain = 0f, othersGain = 0.2f, metronome = false, countIn = false, startingPitch = false, hoparlorTinisi = true)
        val d = com.notauyumu.core.hoparlor.HoparlorDegerlendirici(sr, kal, parti, ArrangementBuilder.build(s, parti.id, mix, 0.0, s.durationSec).events, 0.0)
        val t0 = System.currentTimeMillis()
        var i = 0
        while (i < ses.size) { val e = minOf(ses.size, i + 512); d.isle(ses.copyOfRange(i, e), ses.copyOfRange(i, e)); i = e }
        val ms = System.currentTimeMillis() - t0
        log("hoparlör değerlendirici: 30 sn ses $ms ms (gerçek zaman oranı %.3f), kalibrasyon gecikmesi %.3f sn".format(ms / 30000.0, kal.gecikmeSn))
        assertTrue("gerçek zaman oranı ${ms / 30000.0}", ms < 30000 * 0.5)
    }

    /**
     * K-024: Eşliksiz söyle uçtan uca, enjekte sesle. Kulaklık takılı değilken Söyle soru gösterir; "Eşliksiz söyle"
     * seçilince yalnız başlangıç notası çalar, sonra motor sessiz çalışır. Mikrofon yerine bas partisini doğru söyleyen
     * enjekte ses verilir; oturum normal puanlanır (sonuç ekranı, yüksek puan).
     */
    @Test fun t18_esliksizSoyleUctanUca() {
        val ins = InstrumentationRegistry.getInstrumentation()
        ins.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.RECORD_AUDIO)
        val app = ctx.applicationContext as android.app.Application
        lateinit var vm: com.notauyumu.studio.ui.AppViewModel
        fun <T> ana(f: () -> T): T { var r: T? = null; ins.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }
        fun bekle(sn: Int, kosul: () -> Boolean): Boolean {
            val t0 = System.currentTimeMillis()
            while (System.currentTimeMillis() - t0 < sn * 1000L) { if (ana(kosul)) return true; Thread.sleep(50) }
            return false
        }
        ana { vm = com.notauyumu.studio.ui.AppViewModel(app) }
        ana { vm.openPiece(lib.entries().first { it.id == Library.DEMO_ID }) }
        assertTrue("eser açılmadı", bekle(15) { vm.screen == com.notauyumu.studio.ui.Screen.Piece })
        val parti = ana { vm.piece!!.score.voices.last() }
        ana { vm.selectLine(parti.id); vm.selectRange(1..4); vm.updatePrefs(vm.prefs.copy(tempoPercent = 100, latencyMs = 0)) }
        var faz = 0.0
        // Sentetik insan sesi (web sahte mikrofonuyla aynı kaynak-süzgeç modeli, web/tests/yardimci.ts `unlu`): 20 harmonik,
        // genlik 1/k × ünlü biçimleyicileri (≈500, 1100, 2500 Hz). Söyle sonrası kapı (EK3 X2, K-047) yalın sinüsü insan
        // sesi saymaz ve kapatır; bu test kapının değil uçtan uca akışın sınamasıdır, girdi gerçek söyleyişe benzemeli.
        val unlu = HashMap<Int, Pair<DoubleArray, Double>>()
        fun unluAgirlik(midi: Int) = unlu.getOrPut(midi) {
            val f = com.notauyumu.core.Pitch.midiToFreq(midi.toDouble())
            fun tepe(x: Double, m: Double, s: Double) = Math.exp(-(x - m) * (x - m) / (2 * s * s))
            val a = DoubleArray(20) { i -> val h = i + 1; val fh = f * h
                if (fh >= 20_000) 0.0 else (tepe(fh, 500.0, 200.0) + 0.7 * tepe(fh, 1100.0, 250.0) + 0.3 * tepe(fh, 2500.0, 400.0) + 0.05) / h }
            // Tepe değere göre düzgele (PeriodicWave gibi)
            val tepeDeger = (0 until 1024).maxOf { j -> val p = 2 * Math.PI * j / 1024; Math.abs(a.indices.sumOf { i -> a[i] * Math.sin((i + 1) * p) }) }
            a to tepeDeger
        }
        ana {
            vm.testMikrofonu = com.notauyumu.studio.audio.MikrofonKaynagi { buf, off, n, t ->
                for (k in 0 until n) {
                    val te = t + k / 44100.0
                    val nota = parti.notes.firstOrNull { te >= it.startSec + 0.02 && te < it.endSec - 0.03 }
                    val v = if (nota == null) 0.0 else {
                        // Şarkı vibratosu ±25 cent, 5,5 Hz (web sahte mikrofonuyla aynı); ortalama perde değişmez
                        val vib = Math.pow(2.0, 25.0 / 1200 * Math.sin(2 * Math.PI * 5.5 * te))
                        faz += 2 * Math.PI * com.notauyumu.core.Pitch.midiToFreq(nota.midi.toDouble()) * vib / 44100
                        val (a, tepeDeger) = unluAgirlik(nota.midi)
                        var x = 0.0
                        for (i in a.indices) if (a[i] != 0.0) x += a[i] * Math.sin((i + 1) * faz)
                        0.3 * x / tepeDeger
                    }
                    buf[off + k] = (v * 32767).toInt().toShort()
                }
                Thread.sleep(maxOf(1L, n * 1000L / 44100))
                n
            }
        }
        val durum = ana { vm.kulaklikDurumu() }
        log("eşliksiz: kulaklık durumu $durum")
        if (durum == com.notauyumu.core.KulaklikDurumu.TAKILI) ana { vm.startSession(com.notauyumu.studio.ui.Mode.SING, com.notauyumu.studio.ui.SoyleYolu.ESLIKSIZ) }
        else {
            ana { vm.startSession(com.notauyumu.studio.ui.Mode.SING) }
            assertTrue("kulaklık yokken soru gösterilmedi", ana { vm.soyleSorusu != null && vm.screen == com.notauyumu.studio.ui.Screen.Piece })
            ana { vm.soyleSecildi(com.notauyumu.studio.ui.SoyleYolu.ESLIKSIZ) }
        }
        assertTrue("eşliksiz oturum başlamadı", ana { vm.session?.esliksiz == true && vm.screen == com.notauyumu.studio.ui.Screen.Practice })
        assertTrue("görsel vuruş yok", ana { vm.session!!.vuruslar.isNotEmpty() })
        // Ekranın kare döngüsünün yerine: tick, oturum bitip sonuç gelene kadar
        val bitti = bekle(60) { vm.tick(); vm.screen == com.notauyumu.studio.ui.Screen.Result && vm.report != null }
        val r = ana { vm.report }
        log("eşliksiz uçtan uca: bitti=$bitti puan=${r?.overall} ileti=${ana { vm.message }}")
        assertTrue("sonuç ekranı gelmedi", bitti)
        assertTrue("puan düşük: ${r!!.overall}", r.overall > 0.8)
    }
}
