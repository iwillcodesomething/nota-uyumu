package com.notauyumu.studio

import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.notauyumu.core.OrnekSoyleyis
import com.notauyumu.core.ice.DosyaTuru
import com.notauyumu.core.paket.PaketZip
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.EsleTuru
import com.notauyumu.studio.arkaplan.KayitTuru
import com.notauyumu.studio.arkaplan.PaketTuru
import com.notauyumu.studio.arkaplan.PartiTuru
import com.notauyumu.studio.arkaplan.SoyleTuru
import com.notauyumu.studio.arkaplan.YarimOturum
import com.notauyumu.studio.data.GelenDosya
import com.notauyumu.studio.arkaplan.CalmaKoprusu
import com.notauyumu.studio.arkaplan.KayitServisi
import com.notauyumu.studio.arkaplan.ParcaliKayit
import com.notauyumu.studio.audio.MikrofonKaynagi
import com.notauyumu.studio.audio.PracticeEngine
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Mode
import com.notauyumu.studio.ui.Screen
import com.notauyumu.studio.ui.SoyleYolu
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/**
 * EK2 E4 emülatör senaryoları (CI: .github/workflows/cihaz-testi.yml). Sonuçlar NU_TEST satırlarında "E4" önekiyle.
 * - Dinle sırasında ekran kapatılır (`input keyevent 26`), 2 dk beklenir: çalma kesintisiz sürer (M-E4.1).
 * - Söyle sırasında ekran kilitlenip açılır: diske yazılan kayıtta boşluk yok (M-E4.2).
 * - Doze zorlaması (`dumpsys deviceidle force-idle`) Dinle'yi kesmez.
 * - Nota okuma işi ortada kesilir (süreç ölümü benzetimi), yeniden koşunca okunmuş porteler modelden geçmez ve sonuç
 *   kesintisiz okumayla aynıdır (M-E4.3, M-E4.4). Gerçek `am kill` / `am force-stop`: [ArkaPlanSenaryoTest].
 * - K-043/K-044: öbür ağır işler de aynı senaryoyla (gerçek Basic Pitch, ses çözücü, AAC): kayıttan eser, referans
 *   kaydı eşleme, parti kaydı, Söyle sonrası analiz, Koro Paketi. Her biri bir adımdan sonra kesilir; yeniden koşunca
 *   tamamlanan adım yapılmaz, sonuç kesintisiz koşuyla aynıdır. Ağ trafiği (uygulama uid'i) 0 (M-E4.5); bellek
 *   (VmRSS/VmHWM) NU_TEST satırına yazılır (Bölüm D).
 */
@RunWith(AndroidJUnit4::class)
class ArkaPlanCihazTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val ctx = ins.targetContext
    private fun log(m: String) { Log.i("NU_TEST", m); println("NU_TEST $m") }
    private fun <T> ana(f: () -> T): T { var r: T? = null; ins.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }
    private fun kabuk(k: String): String = ins.uiAutomation.executeShellCommand(k).use { fd ->
        android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().readText()
    }
    private fun bekle(sn: Int, kosul: () -> Boolean): Boolean {
        val son = System.currentTimeMillis() + sn * 1000L
        while (System.currentTimeMillis() < son) { if (kosul()) return true; Thread.sleep(100) }
        return kosul()
    }
    private fun ekraniAc() { kabuk("input keyevent 224"); kabuk("wm dismiss-keyguard") }

    @After fun sonra() { ekraniAc(); kabuk("dumpsys deviceidle unforce") }

    private fun dinleBaslat(senaryo: ActivityScenario<MainActivity>, tempo: Int): AppViewModel {
        lateinit var vm: AppViewModel
        senaryo.onActivity { vm = ViewModelProvider(it)[AppViewModel::class.java] }
        ana { vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID }) }
        assertTrue(bekle(20) { ana { vm.screen == Screen.Piece && vm.piece != null } })
        ana { vm.updatePrefs(vm.prefs.copy(tempoPercent = tempo)) }
        Thread.sleep(1500) // hazırlık
        ana { vm.startSession(Mode.LISTEN) }
        assertTrue(bekle(20) { ana { vm.screen == Screen.Practice && vm.motor != null } })
        return vm
    }

    /** Ekran kapalıyken çalma saatini izler: [sn] boyunca ya da eser bitene kadar en büyük duraksama (sn). */
    private fun kesintiOlc(vm: AppViewModel, sn: Int): Pair<Double, Double> {
        var enBuyuk = 0.0; var onceki = ana { vm.motor?.scoreTimeSec() } ?: return 0.0 to 0.0
        var oncekiDuvar = System.nanoTime(); val bas = onceki
        val son = System.currentTimeMillis() + sn * 1000L
        while (System.currentTimeMillis() < son) {
            Thread.sleep(250)
            val e = ana { vm.motor } ?: break
            if (e.finished) break
            val t = e.scoreTimeSec(); val duvar = System.nanoTime()
            // Duvar saati ilerledi ama çalma saati durdu: kesinti
            val dur = (duvar - oncekiDuvar) / 1e9 - (t - onceki)
            enBuyuk = maxOf(enBuyuk, dur)
            onceki = t; oncekiDuvar = duvar
        }
        return enBuyuk to (onceki - bas)
    }

    @Test fun dinleEkranKapaliykenSurer() {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            val vm = dinleBaslat(s, tempo = 50) // yavaş: örnek eser 2 dk'ya yakın sürsün
            assertTrue(bekle(10) { CalmaKoprusu.durum.value?.caliyor == true })
            kabuk("input keyevent 26") // ekran kapanır
            val (kesinti, ilerleme) = kesintiOlc(vm, 120)
            log("E4 dinle_ekran_kapali en_buyuk_kesinti_sn=%.2f ilerleme_sn=%.1f hata=%s".format(kesinti, ilerleme, ana { vm.motor?.failure }))
            ekraniAc()
            assertTrue("çalma ilerlemedi", ilerleme > 10)
            assertTrue("kesinti $kesinti sn", kesinti < 0.5)
            ana { vm.back() }
        }
    }

    @Test fun dozeZorlamasindaDinleSurer() {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            val vm = dinleBaslat(s, tempo = 50)
            kabuk("input keyevent 26")
            Thread.sleep(1000)
            log("E4 doze " + kabuk("dumpsys deviceidle force-idle").trim())
            val (kesinti, ilerleme) = kesintiOlc(vm, 30)
            log("E4 dinle_doze en_buyuk_kesinti_sn=%.2f ilerleme_sn=%.1f".format(kesinti, ilerleme))
            kabuk("dumpsys deviceidle unforce"); ekraniAc()
            assertTrue(ilerleme > 10)
            assertTrue("kesinti $kesinti sn", kesinti < 0.5)
            ana { vm.back() }
        }
    }

    @Test fun soyleKilitliykenKayitKesintisiz() {
        ins.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.RECORD_AUDIO)
        ParcaliKayit.kok(ctx.filesDir).deleteRecursively()
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            lateinit var vm: AppViewModel
            s.onActivity { vm = ViewModelProvider(it)[AppViewModel::class.java] }
            ana { vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID }) }
            assertTrue(bekle(20) { ana { vm.screen == Screen.Piece } })
            ana { vm.updatePrefs(vm.prefs.copy(tempoPercent = 50)) }
            // Enjekte ses: gerçek zamanda 440 Hz (emülatörde mikrofon yok). Gerçek mikrofon gibi örnek sayacına göre akar:
            // n0'ıncı örnek, ilk okumadan n0 / IN_RATE sn sonra hazır olur (birikimli; tek tek uyumalar kaymaz, okuyan iş
            // parçacığı geride kalırsa bekletmeden yetişir, AudioRecord tamponu gibi).
            var n0 = 0L
            var bas0 = 0L
            ana { vm.testMikrofonu = MikrofonKaynagi { buf, off, n, _ ->
                if (n0 == 0L) bas0 = System.nanoTime()
                for (i in 0 until n) buf[off + i] = (8000 * sin(2 * PI * 440 * (n0 + i) / PracticeEngine.IN_RATE)).toInt().toShort()
                n0 += n
                val bekle = bas0 + n0 * 1_000_000_000L / PracticeEngine.IN_RATE - System.nanoTime()
                if (bekle > 0) Thread.sleep(bekle / 1_000_000, (bekle % 1_000_000).toInt())
                n } }
            ana { vm.startSession(Mode.SING, SoyleYolu.ESLIKSIZ) }
            assertTrue(bekle(20) { ana { vm.screen == Screen.Practice } })
            assertTrue("mikrofon servisi", bekle(10) { KayitServisi.calisiyor })
            Thread.sleep(3000)
            val kilitAni = ana { vm.motor?.scoreTimeSec() }
            kabuk("input keyevent 26") // kilitle
            Thread.sleep(20_000)
            val serviskilitli = KayitServisi.calisiyor
            ekraniAc()
            Thread.sleep(3000)
            val k = ParcaliKayit.yarimKalanlar(ctx.filesDir).first()
            // Vazgeçince parçalar kapanır ve klasör silinir (ürün davranışı, son denetim): kayıt ondan önce okunur.
            // Okunan, o ana dek tamamlanmış parçalar (en çok son, yazılmakta olan ≤ 5 sn'lik parça eksik).
            val o = ParcaliKayit.oku(k)
            ana { vm.stopSession(abandon = true) }
            val farklar = o?.bloklar?.zipWithNext { a, b -> b.second - a.second }.orEmpty()
            val bosluk = farklar.maxOrNull() ?: 0.0
            val blokSn = PracticeEngine.HOP.toDouble() / PracticeEngine.ANALYSIS_RATE
            // Teşhis: en büyük aralığın yeri (kilit anına göre), eşiği aşan aralık sayısı, en küçük aralık ve damga
            // aralığı ile blok sayısının süresi (eşitse örnek kaybı yok, aralık damga oynaması; damga aralığı büyükse kayıp)
            val enBuyukI = farklar.indices.maxByOrNull { farklar[it] } ?: -1
            val enBuyukT = o?.bloklar?.getOrNull(enBuyukI + 1)?.second
            val damgaSn = (o?.bloklar?.lastOrNull()?.second ?: 0.0) - (o?.bloklar?.firstOrNull()?.second ?: 0.0)
            log("E4 soyle_kilitli_teshis kilit_ani=%s en_buyuk_blok=%d/%d en_buyuk_t=%s asan=%d en_kucuk_ms=%.1f damga_sn=%.2f blok_sn=%.2f".format(
                kilitAni?.let { "%.2f".format(it) }, enBuyukI + 1, o?.bloklar?.size ?: 0, enBuyukT?.let { "%.2f".format(it) },
                farklar.count { it >= 2.5 * blokSn }, (farklar.minOrNull() ?: 0.0) * 1000, damgaSn, (farklar.size) * blokSn))
            log("E4 soyle_kilitli parca_sn=%.1f en_buyuk_aralik_ms=%.1f blok_ms=%.1f servis_kilitliyken=%s".format(
                o?.sureSn ?: 0.0, bosluk * 1000, blokSn * 1000, serviskilitli))
            assertTrue(serviskilitli)
            assertTrue("kayıt ${o?.sureSn} sn", (o?.sureSn ?: 0.0) > 20)
            // Kayıp örnek yok: blok damgası okuma anındaki oynatma kafasıdır (okuma oynaması tek aralığı büyütüp sonrakini
            // sıfırlar), bu yüzden kayıp, damga aralığı ile okunan blok sayısının süresi karşılaştırılarak ölçülür.
            // Kilitliyken örnek düşseydi damga aralığı blok süresini aşardı. Sınır aynı: 2,5 blok.
            val kayipSn = damgaSn - farklar.size * blokSn
            // Kayıp yalnız artı yönde anlamlıdır (damga aralığı > ses). Eksi fark (ses > damga aralığı) oynatma kafasının
            // başlangıçta durup sonra yürümesidir, eksik örnek değildir; sesin sahte kaynağın verdiğinden fazla olmadığı
            // ayrıca denetlenir (yinelenen örnek yok).
            val verilenSn = n0.toDouble() / PracticeEngine.IN_RATE
            log("E4 soyle_kilitli_kayip kayip_ms=%.1f verilen_sn=%.2f".format(kayipSn * 1000, verilenSn))
            assertTrue("kayıp ${kayipSn * 1000} ms (en büyük blok arası ${bosluk * 1000} ms)", kayipSn < 2.5 * blokSn)
            assertTrue("kayıttaki ses ${farklar.size * blokSn} sn > verilen $verilenSn sn", farklar.size * blokSn <= verilenSn + blokSn)
            assertTrue("oturum bitince parçalar silinir", bekle(3) { !k.exists() })
        }
    }

    private fun pdf(sayfa: Int, ad: String): File {
        val testCtx = ins.context
        val png = File(ctx.cacheDir, "tabi.png").apply { testCtx.assets.open("tabi.png").use { i -> outputStream().use { i.copyTo(it) } } }
        val bmp = BitmapFactory.decodeFile(png.path)
        val h = (595L * bmp.height / bmp.width).toInt()
        val f = File(ctx.cacheDir, ad)
        PdfDocument().apply {
            repeat(sayfa) { i ->
                val p = startPage(PdfDocument.PageInfo.Builder(595, h + 40, i + 1).create())
                // Sayfalar birbirinden biraz farklı (kayık): her sayfanın portesi ayrı okunur
                p.canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 8 * i, 595, h + 8 * i), null)
                finishPage(p)
            }
            f.outputStream().use { writeTo(it) }; close()
        }
        bmp.recycle()
        return f
    }

    @Test fun omrIsiKesilinceKaldigiYerdenSurer() {
        val girdi = Uri.fromFile(pdf(3, "e4-omr.pdf"))
        val kesik = AgirIsler.omrHazirla(ctx, listOf(girdi), pdf = true, baslik = "E4 kesik", id = "omr-e4-kesik")
        val tam = AgirIsler.omrHazirla(ctx, listOf(girdi), pdf = true, baslik = "E4 tam", id = "omr-e4-tam")
        // 2. sayfa okunurken iş durdurulur (süreç ölümü benzetimi: kullanıcı iptali değil)
        var etiket = ""
        val kesildi = runCatching { AgirIsler.calistir(ctx, kesik, durdu = { etiket.startsWith("Sayfa 2 /") }) { _, l -> etiket = l } }
            .exceptionOrNull() is AgirIsler.Kesildi
        assertTrue("iş kesilmedi", kesildi)
        val log = File(AgirIsler.klasor(ctx, kesik), "okumalar.log")
        val ilk = log.readLines().size
        val son = AgirIsler.calistir(ctx, kesik)
        val yeniden = log.readLines().count { it.startsWith("2 ") }
        val tamSon = AgirIsler.calistir(ctx, tam)
        val tamOkuma = File(AgirIsler.klasor(ctx, tam), "okumalar.log").readLines().size
        log("E4 omr_kesinti ilk_calisma_porte=$ilk ikinci_calisma_porte=$yeniden tam_okuma_porte=$tamOkuma sonuc=$son")
        assertTrue(son is AgirIsler.Son.Tamam && tamSon is AgirIsler.Son.Tamam)
        son as AgirIsler.Son.Tamam; tamSon as AgirIsler.Son.Tamam
        assertEquals(3, son.okunan)
        // İş ikiye bölündü ama toplam model okuması kesintisiz okumayla aynı: hiçbir porte iki kez okunmadı (M-E4.4)
        assertEquals(tamOkuma, ilk + yeniden)
        // Sonuç kesintisiz okumayla aynı (idempotent, kontrol noktası sonucu değiştirmez)
        val lib = Library(ctx)
        assertEquals(com.notauyumu.core.paket.ScoreCodec.encode(lib.load(tamSon.eserId!!).copy(title = "")), com.notauyumu.core.paket.ScoreCodec.encode(lib.load(son.eserId!!).copy(title = "")))
        // İkinci kez koşsa da yeni eser çıkmaz
        assertEquals(son, AgirIsler.calistir(ctx, kesik))
        listOfNotNull(son.eserId, tamSon.eserId).forEach { lib.delete(it) }
        AgirIsler.temizle(ctx, kesik); AgirIsler.temizle(ctx, tam)
    }

    // ------------------------------------------------------------------ K-043: öbür ağır işler

    private val sr = 22050

    /** Uygulama uid'inin ağ trafiği (bayt); cihaz desteklemiyorsa null. */
    private fun agBayt(): Long? {
        val u = android.os.Process.myUid()
        val tx = android.net.TrafficStats.getUidTxBytes(u); val rx = android.net.TrafficStats.getUidRxBytes(u)
        return if (tx < 0 || rx < 0) null else tx + rx
    }

    private fun agDenetle(ad: String, once: Long?) {
        val sonra = agBayt()
        log("E4 ag $ad bayt=${if (once == null || sonra == null) "desteklenmiyor" else (sonra - once).toString()}")
        if (once != null && sonra != null) assertEquals("ağ trafiği ($ad)", 0L, sonra - once)
    }

    private fun wav(ad: String, x: FloatArray): Uri {
        val veri = java.nio.ByteBuffer.allocate(x.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        x.forEach { veri.putShort((it.coerceIn(-1f, 1f) * 32767).toInt().toShort()) }
        val b = java.nio.ByteBuffer.allocate(44 + x.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + x.size * 2).put("WAVE".toByteArray()).put("fmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(1).putInt(sr).putInt(sr * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(x.size * 2).put(veri.array())
        return Uri.fromFile(File(ctx.cacheDir, ad).apply { writeBytes(b.array()) })
    }

    /** Örnek koralin MusicXML'i yeni bir eser olarak (parti kaydı eklenebilsin). */
    private fun iceAl(): com.notauyumu.studio.data.PieceEntry {
        val f = File(ctx.cacheDir, "e4-${System.nanoTime()}.musicxml")
        ctx.assets.open("isinma-korali.musicxml").use { i -> f.outputStream().use { i.copyTo(it) } }
        return Library(ctx).importGelen(GelenDosya(f, DosyaTuru.MUSICXML, "E4.musicxml"))
    }

    /** Partilerin örnek söyleyişlerinin karışımı. */
    private fun karisim(lines: List<com.notauyumu.core.VoiceLine>, sure: Double): FloatArray {
        val x = FloatArray((sure * sr).toInt())
        lines.forEach { l -> OrnekSoyleyis.ses(l, sure, sr).forEachIndexed { i, v -> if (i < x.size) x[i] += v / lines.size } }
        return x
    }

    /** Süreç ölümü benzetimi: [adim] tamamlanınca çalıştırma kesilir. */
    private fun kes(id: String, adim: String) {
        val e = runCatching { AgirIsler.calistir(ctx, id, durdu = { AgirIsler.adimTamam(ctx, id, adim) }) }.exceptionOrNull()
        assertTrue("iş kesilmedi: $e", e is AgirIsler.Kesildi)
    }

    private fun adimlar(id: String) = File(AgirIsler.klasor(ctx, id), "adimlar.log").readLines()
    private fun bellek(id: String) = File(AgirIsler.klasor(ctx, id), "bellek.log").takeIf { it.isFile }?.readLines()?.joinToString(" | ").orEmpty()

    /** Kesilip yeniden koşan işte tamamlanmış adım bir daha yapılmadı (M-E4.4). */
    private fun birKez(id: String, ilk: List<String>, sonra: List<String>) = assertEquals(ilk.map { "1 $it" } + sonra.map { "2 $it" }, adimlar(id))

    @Test fun kayittanEserIsiKesilinceKaldigiYerdenSurer() {
        val ag = agBayt()
        val lib = Library(ctx)
        val line = lib.load(Library.DEMO_ID).voices.first()
        val girdi = wav("e4-kayit.wav", OrnekSoyleyis.ses(line, 12.0, sr))
        val kesik = KayitTuru.hazirla(ctx, girdi, "E4 kayıt", Library.RecordingKind.SINGLE, 1)
        val tam = KayitTuru.hazirla(ctx, girdi, "E4 kayıt", Library.RecordingKind.SINGLE, 1)
        kes(kesik, "coz")
        val son = AgirIsler.calistir(ctx, kesik)
        val tamSon = AgirIsler.calistir(ctx, tam)
        log("E4 kayit_kesinti adimlar=${adimlar(kesik)} sonuc=$son bellek=${bellek(kesik)}")
        birKez(kesik, listOf("coz"), listOf("ayir"))
        assertTrue("$son", son is AgirIsler.Son.Tamam)
        assertEquals((tamSon as AgirIsler.Son.Tamam).copy(eserId = kesik), son)
        assertEquals(com.notauyumu.core.paket.ScoreCodec.encode(lib.load(tam)), com.notauyumu.core.paket.ScoreCodec.encode(lib.load(kesik)))
        val d = File(ctx.filesDir, "scores")
        assertTrue(File(d, "$tam.pcm").readBytes().contentEquals(File(d, "$kesik.pcm").readBytes()))
        assertEquals(son, AgirIsler.calistir(ctx, kesik))
        assertEquals(1, lib.entries().count { it.id == kesik })
        agDenetle("kayit", ag)
        listOf(kesik, tam).forEach { lib.delete(it); AgirIsler.temizle(ctx, it) }
    }

    @Test fun referansEslemeIsiKesilinceKaldigiYerdenSurer() {
        val ag = agBayt()
        val lib = Library(ctx)
        val e = iceAl()
        val score = lib.loadTempolu(e.id)
        val girdi = wav("e4-esle.wav", karisim(score.voices, minOf(score.durationSec, 30.0)))
        val kesik = EsleTuru.hazirla(ctx, girdi, e.id, "E4 eşleme")
        val tam = EsleTuru.hazirla(ctx, girdi, e.id, "E4 eşleme")
        kes(kesik, "coz")
        val son = AgirIsler.calistir(ctx, kesik)
        val tamSon = AgirIsler.calistir(ctx, tam)
        log("E4 esle_kesinti adimlar=${adimlar(kesik)} sonuc=$son bellek=${bellek(kesik)}")
        birKez(kesik, listOf("coz"), listOf("esle"))
        assertEquals(tamSon, son)
        if (son is AgirIsler.Son.Tamam) {
            val t1 = EsleTuru.taslak(ctx, kesik)!!; val t2 = EsleTuru.taslak(ctx, tam)!!
            assertEquals(com.notauyumu.core.paket.ScoreCodec.encode(t2.ozet.eser), com.notauyumu.core.paket.ScoreCodec.encode(t1.ozet.eser))
        }
        agDenetle("esle", ag)
        lib.delete(e.id); AgirIsler.temizle(ctx, kesik); AgirIsler.temizle(ctx, tam)
    }

    @Test fun partiKaydiIsiKesilinceKaldigiYerdenSurer() {
        val ag = agBayt()
        val lib = Library(ctx)
        val e = iceAl()
        val score = lib.loadTempolu(e.id)
        val line = score.voices.first()
        val girdi = wav("e4-parti.wav", OrnekSoyleyis.ses(line, minOf(score.durationSec, 30.0), sr))
        val ilk = lib.ilkPartiKaydi(e.id)
        val kesik = PartiTuru.hazirla(ctx, girdi, e.id, "E4 parti", line.id, false, ilk)
        val tam = PartiTuru.hazirla(ctx, girdi, e.id, "E4 parti", line.id, false, ilk)
        val d = File(ctx.filesDir, "scores")
        fun dosyalar() = d.listFiles { f -> f.name.startsWith("${e.id}.parti-") || f.name == "${e.id}.eksen.json" }.orEmpty().sortedBy { it.name }
            .associate { it.name to it.readBytes() }
        kes(kesik, "coz")
        val son = AgirIsler.calistir(ctx, kesik)
        val kesikDosya = dosyalar()
        lib.deletePartRecordings(e.id)
        val tamSon = AgirIsler.calistir(ctx, tam)
        val tamDosya = dosyalar()
        log("E4 parti_kesinti adimlar=${adimlar(kesik)} sonuc=$son dosya=${kesikDosya.keys} bellek=${bellek(kesik)}")
        birKez(kesik, listOf("coz"), listOf("esle"))
        assertEquals(tamSon, son)
        assertEquals(tamDosya.keys, kesikDosya.keys)
        tamDosya.forEach { (ad, b) -> assertTrue(ad, b.contentEquals(kesikDosya[ad])) }
        agDenetle("parti", ag)
        lib.delete(e.id); AgirIsler.temizle(ctx, kesik); AgirIsler.temizle(ctx, tam)
    }

    private fun soyleIsi(): String {
        val lib = Library(ctx)
        val score = lib.calinacak(Library.DEMO_ID).first
        val line = score.voices.first()
        val o = YarimOturum(Library.DEMO_ID, score.title, line.id, line.name, 100, 1, score.measures.size, 0.0, score.measures.last().endSec, 25, false, false, 1L)
        val k = File(ParcaliKayit.kok(ctx.filesDir), "k-e4-${System.nanoTime()}")
        val kayit = ParcaliKayit(k, o, PracticeEngine.ANALYSIS_RATE, PracticeEngine.HOP)
        val ses = OrnekSoyleyis.ses(line, minOf(score.durationSec, 20.0), PracticeEngine.ANALYSIS_RATE)
        val hop = PracticeEngine.HOP
        for (b in 0 until ses.size / hop) kayit.ekle(ses.copyOfRange(b * hop, (b + 1) * hop), (b + 1).toDouble() * hop / PracticeEngine.ANALYSIS_RATE)
        kayit.kapat()
        val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
        return SoyleTuru.hazirlaParcali(ctx, k, o, line.notes, com.notauyumu.core.AltParti.arkaPlanNotalari(score, line), obur)
    }

    private fun sureSiz(s: AgirIsler.Son?): AgirIsler.Son? =
        if (s is AgirIsler.Son.Tamam) s.copy(ek = s.ek.mapValues { (_, v) -> v.replace(Regex("_ms=\\d+"), "_ms=*") }) else s

    @Test fun soyleAnaliziIsiKesilinceKaldigiYerdenSurer() {
        val ag = agBayt()
        val kesik = soyleIsi(); val tam = soyleIsi()
        kes(kesik, "olcum")
        val son = AgirIsler.calistir(ctx, kesik)
        val tamSon = AgirIsler.calistir(ctx, tam)
        log("E4 soyle_kesinti adimlar=${adimlar(kesik)} sonuc=$son bellek=${bellek(kesik)}")
        // EK3 X2 (K-045, 31f6ac1): ses tutulan Söyle işinde "olcum" ile "oktav" arasında "x2" adımı var
        birKez(kesik, listOf("olcum"), listOf("x2", "oktav"))
        // Sonuçtaki özet ölçülen süreleri (basic_pitch_ms, toplam_ms, x2_ms) de taşır; süre her koşuda değişir, gerisi aynı olmalı
        assertEquals(sureSiz(tamSon), sureSiz(son))
        assertTrue(File(AgirIsler.klasor(ctx, tam), "oktavli.bin").readBytes().contentEquals(File(AgirIsler.klasor(ctx, kesik), "oktavli.bin").readBytes()))
        agDenetle("soyle", ag)
        AgirIsler.temizle(ctx, kesik); AgirIsler.temizle(ctx, tam)
    }

    @Test fun paketIsiKesilinceKaldigiYerdenSurer() {
        val ag = agBayt()
        val lib = Library(ctx)
        val e = iceAl()
        val score = lib.loadTempolu(e.id)
        val line = score.voices.first()
        // Parti kaydı: pakette AAC'ye sıkıştırılan ses (ağır kısım)
        lib.addPartRecording(e.id, wav("e4-paket.wav", OrnekSoyleyis.ses(line, minOf(score.durationSec, 30.0), sr)), line.id) { _, _ -> }
        val ids = listOf(Library.DEMO_ID, e.id)
        val kesik = PaketTuru.hazirla(ctx, ids, "E4 paket", withAudio = true, olusturma = "2026-12-03T10:00:00Z")
        val tam = PaketTuru.hazirla(ctx, ids, "E4 paket", withAudio = true, olusturma = "2026-12-03T10:00:00Z")
        kes(kesik, "eser-0")
        val son = AgirIsler.calistir(ctx, kesik) as AgirIsler.Son.Tamam
        val tamSon = AgirIsler.calistir(ctx, tam) as AgirIsler.Son.Tamam
        birKez(kesik, listOf("eser-0"), listOf("eser-1", "zip"))
        val a = PaketTuru.dosya(ctx, kesik, son)!!.readBytes(); val b = PaketTuru.dosya(ctx, tam, tamSon)!!.readBytes()
        val pa = PaketZip.read(a); val pb = PaketZip.read(b)
        assertEquals(pb.manifest, pa.manifest)
        // Nota dosyaları bayt bayt aynı; AAC kodlayıcının belirlenimciliği cihaza bağlı, ayrıca yazılır
        val nota = pa.manifest.pieces.flatMap { listOfNotNull(it.scorePath, it.musicXmlPath) }
        nota.forEach { y -> assertTrue(y, pa.files[y]!!.contentEquals(pb.files[y]!!)) }
        log("E4 paket_kesinti adimlar=${adimlar(kesik)} zip_ayni=${a.contentEquals(b)} ses=${pa.manifest.pieces.sumOf { it.audio.size }} bellek=${bellek(kesik)}")
        assertTrue(pa.manifest.pieces[1].audio.isNotEmpty())
        agDenetle("paket", ag)
        lib.delete(e.id); AgirIsler.temizle(ctx, kesik); AgirIsler.temizle(ctx, tam)
    }
}
