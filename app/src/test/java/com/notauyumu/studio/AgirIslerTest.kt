package com.notauyumu.studio

import android.app.Application
import android.app.NotificationManager
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.NetworkType
import com.notauyumu.core.Note
import com.notauyumu.core.OrnekSoyleyis
import com.notauyumu.core.ice.DosyaTuru
import com.notauyumu.core.omr.GrayImage
import com.notauyumu.core.omr.OmrSymbol
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.Bildirimler
import com.notauyumu.studio.arkaplan.EsleTuru
import com.notauyumu.studio.arkaplan.IsKancalari
import com.notauyumu.studio.arkaplan.KayitTuru
import com.notauyumu.studio.arkaplan.OnPlan
import com.notauyumu.studio.arkaplan.PaketTuru
import com.notauyumu.studio.arkaplan.ParcaliKayit
import com.notauyumu.studio.arkaplan.PartiTuru
import com.notauyumu.studio.arkaplan.SoyleTuru
import com.notauyumu.studio.arkaplan.YarimOturum
import com.notauyumu.studio.audio.PracticeEngine
import com.notauyumu.studio.data.GelenDosya
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.PieceEntry
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Screen
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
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
import kotlin.math.PI
import kotlin.math.sin

/**
 * EK2 E4 (K-043, K-044): ağır işlerin genel altyapısı. Her iş türü için "süreç öldürüldü (bir kontrol noktasından sonra
 * çalıştırma kesildi) → yeniden çalıştı → tamamlanan adım yeniden yapılmadı → sonuç kesintisiz koşuyla bayt bayt aynı"
 * (M-E4.3, M-E4.4). Robolectric'te ONNX ve ses çözücü yok: modelli hesaplar ([IsKancalari]) belirlenimci yapay
 * çıktılarla yer değiştirir, sonraki adımlar (parti ayırma, eşleme, ortak zaman, puan girdisi, paket) gerçek koddur.
 * Gerçek modelle aynı senaryolar: ArkaPlanCihazTest (emülatör).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AgirIslerTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val sr = BasicPitch.SAMPLE_RATE
    private val eklenen = ArrayList<String>()
    /** Yapay "çöz" adımının kaç kez koştuğu (yeniden yapılan model işi). */
    private var cozSayisi = 0

    @Before fun hazirla() { OnPlan.onde = false; AgirIsler.kok(app).deleteRecursively(); cozSayisi = 0 }
    @After fun temizle() {
        IsKancalari.coz = null; IsKancalari.omrOku = null; IsKancalari.x2Ayar = null
        val lib = Library(app)
        eklenen.forEach { runCatching { lib.delete(it) } }
        AgirIsler.kok(app).deleteRecursively()
    }

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(800) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    // ------------------------------------------------------------------ yardımcılar

    /** Örnek koralin MusicXML'i yeni bir eser olarak (kayıt eklenebilsin diye örnek eser değil). */
    private fun iceAl(): PieceEntry {
        val f = File(app.cacheDir, "e4-${eklenen.size}.musicxml")
        app.assets.open("isinma-korali.musicxml").use { i -> f.outputStream().use { i.copyTo(it) } }
        return Library(app).importGelen(GelenDosya(f, DosyaTuru.MUSICXML, "Deneme.musicxml")).also { eklenen += it.id }
    }

    /** Notalardan belirlenimci yapay Basic Pitch etkinliği (nota süresince 0,9; başta onset). */
    private fun etkinlik(notalar: List<Note>, sure: Double): BasicPitch.Activations {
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

    private fun sesDizisi(sure: Double) = FloatArray((sure * sr).toInt()) { (0.2 * sin(2 * PI * 220.0 * it / sr)).toFloat() }

    /** "Çöz" adımının yerine: sabit ses ve etkinlik, sayaçla. */
    private fun yapayCoz(notalar: List<Note>, sure: Double) {
        val a = sesDizisi(sure); val e = etkinlik(notalar, sure)
        IsKancalari.coz = { _, _, ilerle -> cozSayisi++; ilerle(0.5f, "çözülüyor"); a.copyOf() to BasicPitch.Activations(e.nFrames, e.note, e.onset) }
    }

    private fun girdiDosyasi(ad: String) = Uri.fromFile(File(app.cacheDir, ad).apply { writeBytes(ByteArray(64) { it.toByte() }) })

    /** Süreç ölümü benzetimi: [adim] tamamlanınca çalıştırma kesilir (kullanıcı iptali değil). */
    private fun kesAdimdan(id: String, adim: String) {
        val e = runCatching { AgirIsler.calistir(app, id, durdu = { AgirIsler.adimTamam(app, id, adim) }) }.exceptionOrNull()
        assertTrue("iş kesilmedi: $e", e is AgirIsler.Kesildi)
        assertNull("kesilen işin sonucu yok", AgirIsler.sonuc(app, id))
    }

    private fun adimlar(id: String) = File(AgirIsler.klasor(app, id), "adimlar.log").readLines()

    /** Kesilip yeniden koşan işte her adım bir kez yapıldı: [ilk] adımlar 1. çalışmada, gerisi 2.'de. */
    private fun birKezYapildi(id: String, ilk: List<String>, sonra: List<String>) {
        assertEquals(ilk.map { "1 $it" } + sonra.map { "2 $it" }, adimlar(id))
    }

    // ------------------------------------------------------------------ genel altyapı (X4 ve sonraki türler)

    /** Deneme türü: üç adım; her adım öncekinin çıktısından türetir. Yeni tür (X4) bu kadarını verir. */
    private class DenemeTuru(val sayac: MutableMap<String, Int>) : AgirIsler.Tur {
        override val ad = "deneme"
        override val suruyorMetni = R.string.agir_is_suruyor
        override val bittiMetni = R.string.agir_is_bitti
        override val olmadiMetni = R.string.agir_is_olmadi
        override fun adimlar(b: AgirIsler.Baglam) = listOf("a", "b", "c")
        override fun adim(b: AgirIsler.Baglam, adim: String) {
            sayac[adim] = (sayac[adim] ?: 0) + 1
            b.ilerle(0f, "$adim-bas")
            val once = when (adim) { "a" -> b.bilgi.getString("tohum"); "b" -> b.oku("a.txt"); else -> b.oku("b.txt") }
            b.ilerle(0.5f, "$adim-orta")
            b.yaz("$adim.txt", (once + adim).reversed())
        }
        override fun sonuc(b: AgirIsler.Baglam) = AgirIsler.Son.Tamam(null, ek = mapOf("cikti" to b.oku("c.txt")))
    }

    @Test fun genelTurAdimOrtasindaKesilinceYalnizYarimAdimYenidenYapilir() {
        val sayac = HashMap<String, Int>()
        AgirIsler.kaydet(DenemeTuru(sayac))
        val kesik = AgirIsler.hazirla(app, "deneme", "D", emptyList(), JSONObject().put("tohum", "x4"))
        val tam = AgirIsler.hazirla(app, "deneme", "D", emptyList(), JSONObject().put("tohum", "x4"))
        assertTrue(kesik.startsWith("deneme-"))
        var etiket = ""
        // b adımının ortasında kesilir: a tamam, b yarım
        val e = runCatching { AgirIsler.calistir(app, kesik, durdu = { etiket == "b-bas" }) { _, l -> etiket = l } }.exceptionOrNull()
        assertTrue(e is AgirIsler.Kesildi)
        assertTrue(AgirIsler.adimTamam(app, kesik, "a"))
        assertFalse(AgirIsler.adimTamam(app, kesik, "b"))
        val son = AgirIsler.calistir(app, kesik)
        assertEquals(mapOf("a" to 1, "b" to 2, "c" to 1), sayac)
        birKezYapildi(kesik, listOf("a"), listOf("b", "c"))
        val tamSon = AgirIsler.calistir(app, tam)
        assertEquals(tamSon, son)
        assertArrayEquals(File(AgirIsler.klasor(app, tam), "c.txt").readBytes(), File(AgirIsler.klasor(app, kesik), "c.txt").readBytes())
        // Bitmiş iş bir daha koşmaz (idempotent): adım sayısı değişmez
        assertEquals(son, AgirIsler.calistir(app, kesik))
        assertEquals(mapOf("a" to 2, "b" to 3, "c" to 2), sayac)
        // Kullanıcı iptali: klasör silinir, sonuç "iptal"
        val iptal = AgirIsler.hazirla(app, "deneme", "D", emptyList(), JSONObject().put("tohum", "y"))
        val s = AgirIsler.calistir(app, iptal, durdu = { false }) { _, l -> if (l == "a-bas") AgirIsler.iptal(app, iptal) }
        assertEquals(AgirIsler.Son.Hata("iptal", null), s)
        assertFalse(AgirIsler.klasor(app, iptal).exists())
    }

    /** K-047 (c): Söyle puanı kendi zincirinde; öbür işler adım aralarında öncelikli iş bitene dek bekler. */
    @Test fun soylePuaniKuyrugunOnundeOburIslerAdimArasindaBekler() {
        assertTrue(AgirIsler.oncelikli("soyle-1"))
        assertFalse(AgirIsler.oncelikli("omr-1"))
        assertEquals(AgirIsler.ZINCIR_ONCELIKLI, AgirIsler.zincir("soyle-1"))
        assertEquals(AgirIsler.ZINCIR, AgirIsler.zincir("omr-1"))
        assertEquals(AgirIsler.ZINCIR, AgirIsler.zincir("parti-1"))
        val sayac = HashMap<String, Int>()
        AgirIsler.kaydet(DenemeTuru(sayac))
        val eski = AgirIsler.oncelikliBekliyor
        try {
            // Öncelikli iş 3 sorgu boyunca sürüyor: deneme işi ilk adımdan önce bekler, sonra üç adımı yapar.
            var sorgu = 0
            AgirIsler.oncelikliBekliyor = { sorgu++ < 3 }
            val id = AgirIsler.hazirla(app, "deneme", "D", emptyList(), JSONObject().put("tohum", "k"))
            assertTrue(AgirIsler.calistir(app, id) is AgirIsler.Son.Tamam)
            assertTrue("sorgu: $sorgu", sorgu >= 6) // 3 bekleme + her adımdan önce birer kez (+ adım içi, saniyede en çok bir)
            assertEquals(listOf("1 a", "1 b", "1 c"), adimlar(id))
            // Beklerken kesilme (süreç durdu) iş kaybettirmez: iş sonra kaldığı adımdan sürer.
            AgirIsler.oncelikliBekliyor = { true }
            val kesik = AgirIsler.hazirla(app, "deneme", "D", emptyList(), JSONObject().put("tohum", "k"))
            var n = 0
            val e = runCatching { AgirIsler.calistir(app, kesik, durdu = { n++ > 2 }) }.exceptionOrNull()
            assertTrue("iş kesilmedi: $e", e is AgirIsler.Kesildi)
            AgirIsler.oncelikliBekliyor = { false }
            assertTrue(AgirIsler.calistir(app, kesik) is AgirIsler.Son.Tamam)
            // Adımın ortasında öncelikli iş gelir: iş kesilir (yol verir), sonra yalnız yarım adım yeniden yapılır.
            var cagri = 0
            AgirIsler.oncelikliBekliyor = { ++cagri == 2 } // 1: a'dan önce (yok), 2: a içindeki ilk ilerleme (var)
            val orta = AgirIsler.hazirla(app, "deneme", "D", emptyList(), JSONObject().put("tohum", "m"))
            val e2 = runCatching { AgirIsler.calistir(app, orta) }.exceptionOrNull()
            assertTrue("iş yol vermedi: $e2", e2 is AgirIsler.Kesildi)
            assertFalse(AgirIsler.adimTamam(app, orta, "a"))
            AgirIsler.oncelikliBekliyor = { false }
            assertTrue(AgirIsler.calistir(app, orta) is AgirIsler.Son.Tamam)
            assertEquals(listOf("2 a", "2 b", "2 c"), adimlar(orta))
            // Söyle işi kendisi hiç beklemez ve yol vermez
            AgirIsler.oncelikliBekliyor = { true }
            assertFalse(AgirIsler.oncelikli(orta))
        } finally {
            AgirIsler.oncelikliBekliyor = eski
        }
    }

    // ------------------------------------------------------------------ nota okuma (sayfa başı kontrol noktası)

    @Test fun omrSayfaOrtasindaKesilinceOkunanPorteYenidenOkunmaz() {
        var model = 0
        val sembol = listOf(OmrSymbol("note_4", "C4", "_", "upper"), OmrSymbol("barline", ".", ".", "."))
        IsKancalari.omrOku = { b, onbellek ->
            for (k in 0 until 3) {
                b.ilerle(k / 3f, "Sayfa ${k + 1} / 3")
                onbellek.oku(GrayImage(4, 2, ByteArray(8) { (it + 10 * k).toByte() })) { model++; sembol }
                b.ilerle((k + 1) / 3f, "Sayfa ${k + 1} okundu")
            }
            val s = Library(app).load(Library.DEMO_ID).copy(title = b.bilgi.getString("baslik"))
            Library.OkumaSonucu(Library(app).taranmisEserYaz(s, b.id), 3, 3)
        }
        val girdi = girdiDosyasi("e4.png")
        val kesik = AgirIsler.omrHazirla(app, listOf(girdi), pdf = false, baslik = "E4")
        val tam = AgirIsler.omrHazirla(app, listOf(girdi), pdf = false, baslik = "E4")
        eklenen += listOf(kesik, tam)
        var etiket = ""
        val e = runCatching { AgirIsler.calistir(app, kesik, durdu = { etiket == "Sayfa 2 okundu" }) { _, l -> etiket = l } }.exceptionOrNull()
        assertTrue(e is AgirIsler.Kesildi)
        assertEquals(2, model)
        val son = AgirIsler.calistir(app, kesik) as AgirIsler.Son.Tamam
        assertEquals("yalnız 3. sayfanın portesi yeniden okundu", 3, model)
        birKezYapildi(kesik, emptyList(), listOf("oku", "tempo"))
        val tamSon = AgirIsler.calistir(app, tam) as AgirIsler.Son.Tamam
        assertEquals(6, model)
        assertEquals(tamSon.copy(eserId = kesik), son)
        val lib = Library(app)
        assertEquals(ScoreCodec.encode(lib.load(tam)), ScoreCodec.encode(lib.load(kesik)))
        assertEquals(1, lib.entries().count { it.id == kesik })
    }

    // ------------------------------------------------------------------ kayıttan eser

    @Test fun kayittanEserCozAdimindanSonraKesilinceCozulmezVeSonucAyni() {
        val demo = Library(app).load(Library.DEMO_ID)
        val line = demo.voices.first()
        yapayCoz(line.notes, demo.durationSec + 1)
        val girdi = girdiDosyasi("e4-kayit.wav")
        val kesik = KayitTuru.hazirla(app, girdi, "Kayıt", Library.RecordingKind.SINGLE, 1)
        val tam = KayitTuru.hazirla(app, girdi, "Kayıt", Library.RecordingKind.SINGLE, 1)
        eklenen += listOf(kesik, tam)
        kesAdimdan(kesik, "coz")
        val son = AgirIsler.calistir(app, kesik)
        assertEquals("çözümleme yeniden yapılmadı", 1, cozSayisi)
        birKezYapildi(kesik, listOf("coz"), listOf("ayir"))
        val tamSon = AgirIsler.calistir(app, tam)
        assertEquals(2, cozSayisi)
        println("NU_TEST E4 kayit sonuc=$son")
        assertTrue("$son", son is AgirIsler.Son.Tamam)
        assertEquals((tamSon as AgirIsler.Son.Tamam).copy(eserId = kesik), son)
        val lib = Library(app)
        assertEquals(ScoreCodec.encode(lib.load(tam)), ScoreCodec.encode(lib.load(kesik)))
        val d = File(app.filesDir, "scores")
        assertArrayEquals(File(d, "$tam.pcm").readBytes(), File(d, "$kesik.pcm").readBytes())
        // Yeniden koşsa da tek eser
        AgirIsler.calistir(app, kesik)
        assertEquals(1, lib.entries().count { it.id == kesik })
    }

    // ------------------------------------------------------------------ referans kaydı eşleme

    @Test fun referansEslemeCozAdimindanSonraKesilinceSonucAyni() {
        val e = iceAl()
        val score = Library(app).loadTempolu(e.id)
        yapayCoz(score.voices.flatMap { it.notes }, score.durationSec + 1)
        val girdi = girdiDosyasi("e4-esle.wav")
        val kesik = EsleTuru.hazirla(app, girdi, e.id, "Esle")
        val tam = EsleTuru.hazirla(app, girdi, e.id, "Esle")
        kesAdimdan(kesik, "coz")
        val son = AgirIsler.calistir(app, kesik)
        assertEquals(1, cozSayisi)
        birKezYapildi(kesik, listOf("coz"), listOf("esle"))
        val tamSon = AgirIsler.calistir(app, tam)
        println("NU_TEST E4 esle sonuc=$son")
        assertEquals(tamSon, son)
        if (son is AgirIsler.Son.Tamam) {
            val t1 = EsleTuru.taslak(app, kesik)!!; val t2 = EsleTuru.taslak(app, tam)!!
            assertEquals(ScoreCodec.encode(t2.ozet.eser), ScoreCodec.encode(t1.ozet.eser))
            // Süreç özet gösterilmeden öldü: özet diskteki çözümlemeden kurulur, aynı çıkar
            AgirIsler.bellekSonuclari.clear()
            val t3 = EsleTuru.taslak(app, kesik)!!
            assertEquals(t1.metin, t3.metin)
            assertEquals(ScoreCodec.encode(t1.ozet.eser), ScoreCodec.encode(t3.ozet.eser))
            assertEquals("özet kurulurken çözümleme yok", 2, cozSayisi)
            assertTrue(adimlar(kesik).last().endsWith("esle-yeniden"))
        }
    }

    // ------------------------------------------------------------------ parti kaydı

    @Test fun partiKaydiCozAdimindanSonraKesilinceSonucVeKayitDosyasiAyni() {
        val e = iceAl()
        val lib = Library(app)
        val score = lib.loadTempolu(e.id)
        val line = score.voices.first()
        yapayCoz(line.notes, score.durationSec + 1)
        val girdi = girdiDosyasi("e4-parti.wav")
        val ilk = lib.ilkPartiKaydi(e.id)
        // İki iş de aynı durumda kurulur (ilk kayıt mı, iş kurulurken bir kez belirlenir)
        val kesik = PartiTuru.hazirla(app, girdi, e.id, "Parti", line.id, false, ilk)
        val tam = PartiTuru.hazirla(app, girdi, e.id, "Parti", line.id, false, ilk)
        val d = File(app.filesDir, "scores")
        fun kayitDosyalari() = d.listFiles { f -> f.name.startsWith("${e.id}.parti-") || f.name == "${e.id}.eksen.json" }.orEmpty().sortedBy { it.name }
            .associate { it.name to it.readBytes() }
        kesAdimdan(kesik, "coz")
        val son = AgirIsler.calistir(app, kesik)
        assertEquals(1, cozSayisi)
        birKezYapildi(kesik, listOf("coz"), listOf("esle"))
        val kesikDosyalar = kayitDosyalari()
        lib.deletePartRecordings(e.id)
        val tamSon = AgirIsler.calistir(app, tam)
        println("NU_TEST E4 parti sonuc=$son dosya=${kesikDosyalar.keys}")
        assertEquals(tamSon, son)
        val tamDosyalar = kayitDosyalari()
        assertEquals(tamDosyalar.keys, kesikDosyalar.keys)
        tamDosyalar.forEach { (ad, b) -> assertArrayEquals(ad, b, kesikDosyalar[ad]) }
    }

    @Test fun partiKaydiSorusuCozumlemeyiYenidenYapmadanCevaplanir() {
        val e = iceAl()
        val lib = Library(app)
        val score = lib.loadTempolu(e.id)
        val line = score.voices.first()
        // Büyük olasılıkla tek parti, öbür partilerin izi zayıf (notalarının ~%17'si; PartiVarligi ZAYIF_ESIK 0,15 ile
        // BULUNMA_ESIK 0,20 arası): tek parti kesinleşmez, soru sorulur; seçilen partiyle eşleme maliyeti eşiğin altında kalır.
        // Eskiden tüm partiler tam güçteydi (tutti): A3/A4 hizalamasından sonra seçilen partiyle uyumsuzluk %47 > %32 oldu ve
        // cevap işi doğru olarak "partiye benzemiyor" hatası verdi; testin konusu (çözümleme yeniden yapılmaz) bu değil.
        yapayCoz(line.notes + score.voices.filter { it.id != line.id }.flatMap { v -> v.notes.filterIndexed { i, _ -> i % 6 == 0 } }, score.durationSec + 1)
        val girdi = girdiDosyasi("e4-soru.wav")
        val id = PartiTuru.hazirla(app, girdi, e.id, "Parti", null, false, lib.ilkPartiKaydi(e.id))
        val son = AgirIsler.calistir(app, id) as AgirIsler.Son.Tamam
        val soru = PartiTuru.soru(app, id, son)
        println("NU_TEST E4 parti_soru sonuc=$son")
        assertNotNull("tek parti kesinleşmemeli, soru sorulmalı: $son", soru)
        if (soru != null) {
            val uri = (soru as? Library.PartiKaydiSorusu)?.uri ?: (soru as Library.AltPartiSorusu).uri
            assertEquals(id, PartiTuru.isKimligi(app, uri))
            // Cevap: elle seçilen parti; çözümleme devralınır
            val cevap = PartiTuru.hazirla(app, uri, e.id, "Parti", line.id, true, lib.ilkPartiKaydi(e.id), oncekiIs = id)
            assertTrue(AgirIsler.adimTamam(app, cevap, "coz"))
            val son2 = AgirIsler.calistir(app, cevap)
            val hata = File(AgirIsler.klasor(app, cevap), "hata.json").takeIf { it.isFile }?.readText()
            assertTrue("cevap işi tamamlanmalı: $son2 $hata", son2 is AgirIsler.Son.Tamam)
            assertEquals("çözümleme bir kez", 1, cozSayisi)
            assertEquals(listOf("1 esle"), adimlar(cevap))
        }
    }

    // ------------------------------------------------------------------ Söyle sonrası hizalama ve puan girdisi

    private fun soyleIsi(eserId: String): String {
        val lib = Library(app)
        val score = lib.calinacak(eserId).first
        val line = score.voices.first()
        val sure = minOf(score.durationSec, 10.0)
        val o = YarimOturum(eserId, score.title, line.id, line.name, 100, 1, score.measures.size, 0.0, score.measures.last().endSec, 25, false, false, 1L)
        val k = File(ParcaliKayit.kok(app.filesDir), "k-e4-${System.nanoTime()}")
        val kayit = ParcaliKayit(k, o, PracticeEngine.ANALYSIS_RATE, PracticeEngine.HOP)
        val ses = OrnekSoyleyis.ses(line, sure, PracticeEngine.ANALYSIS_RATE)
        val hop = PracticeEngine.HOP
        for (b in 0 until ses.size / hop) kayit.ekle(ses.copyOfRange(b * hop, (b + 1) * hop), (b + 1).toDouble() * hop / PracticeEngine.ANALYSIS_RATE)
        kayit.kapat()
        val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
        return SoyleTuru.hazirlaParcali(app, k, o, line.notes, com.notauyumu.core.AltParti.arkaPlanNotalari(score, line), obur)
    }

    /** X2 öncesi davranış (YIN, kapı kapalı): yeniden ölçüm adımı yok. Ürün varsayılanı K-047 ile yöntem 4'e geçti. */
    private val x2Kapali = com.notauyumu.core.X2Ayarlari(com.notauyumu.core.PerdeKaynagi.YIN, false,
        com.notauyumu.core.X2Ayar.KAPI_KURALI, com.notauyumu.core.X2Ayar.KAPI_ESIK)

    @Test fun soyleAnaliziOlcumdenSonraKesilinceSonucAyni() {
        // K-044 ölçüm adımı kontrol noktası; X2 adımı ayrı testte (aşağıda)
        IsKancalari.x2Ayar = x2Kapali
        val kesik = soyleIsi(Library.DEMO_ID)
        val tam = soyleIsi(Library.DEMO_ID)
        kesAdimdan(kesik, "olcum")
        val son = AgirIsler.calistir(app, kesik)
        birKezYapildi(kesik, listOf("olcum"), listOf("oktav"))
        val tamSon = AgirIsler.calistir(app, tam)
        assertEquals(tamSon, son)
        val a = File(AgirIsler.klasor(app, kesik), "oktavli.bin").readBytes()
        assertArrayEquals(File(AgirIsler.klasor(app, tam), "oktavli.bin").readBytes(), a)
        val (o, kareler) = SoyleTuru.ciktilar(app, kesik)!!
        assertEquals(Library.DEMO_ID, o.eserId)
        assertTrue(kareler.count { it.midi != null } > 50)
    }

    @Test fun soyleYenidenOlcumIstemeyenAyardaX2AdimiYok() {
        // EK3 X2: ayar yeniden ölçüm istemiyorsa (YIN, kapı kapalı) iş X2 öncesiyle aynı adımları koşar
        IsKancalari.x2Ayar = x2Kapali
        val id = soyleIsi(Library.DEMO_ID)
        AgirIsler.calistir(app, id)
        assertEquals(listOf("1 olcum", "1 oktav"), adimlar(id))
        assertFalse(File(AgirIsler.klasor(app, id), "kareler-x2.bin").exists())
    }

    @Test fun soyleUrunAyarindaX2AdimiSwiftF0VeKapiylaKosar() {
        // K-047 yöntem 4: ürün varsayılanı SwiftF0 + kapı (DIZI); X2 adımı koşar, kaynak SWIFTF0
        assertTrue(com.notauyumu.core.X2Ayar.URUN.yenidenOlcer)
        val id = soyleIsi(Library.DEMO_ID)
        val son = AgirIsler.calistir(app, id)
        assertTrue("iş tamamlanmalı: $son", son is AgirIsler.Son.Tamam)
        assertEquals(listOf("1 olcum", "1 x2", "1 oktav"), adimlar(id))
        val ozet = JSONObject(File(AgirIsler.klasor(app, id), "x2.json").readText()).getString("ozet")
        println("NU_TEST X2 soyle_urun $ozet")
        assertTrue(ozet, ozet.contains("x2_kaynak=SWIFTF0") && ozet.contains("x2_kapi=dizi"))
    }

    @Test fun soyleX2AdimiKayittanOlcerKesilinceSonucAyni() {
        // EK3 X2 (K-045): kapı açıkken (gerçek mn04 varlığı + lojistik) kayıttan ortak zincirle ölçüm; K-044 kontrol noktası
        IsKancalari.x2Ayar = com.notauyumu.core.X2Ayarlari(com.notauyumu.core.PerdeKaynagi.YIN, true,
            com.notauyumu.core.X2Ayar.KAPI_KURALI, com.notauyumu.core.X2Ayar.KAPI_ESIK)
        val kesik = soyleIsi(Library.DEMO_ID)
        val tam = soyleIsi(Library.DEMO_ID)
        kesAdimdan(kesik, "x2")
        val son = AgirIsler.calistir(app, kesik)
        assertTrue("iş tamamlanmalı: $son", son is AgirIsler.Son.Tamam)
        birKezYapildi(kesik, listOf("olcum", "x2"), listOf("oktav"))
        AgirIsler.calistir(app, tam)
        for (ad in listOf("kareler-x2.bin", "oktavli.bin"))
            assertArrayEquals(ad, File(AgirIsler.klasor(app, tam), ad).readBytes(), File(AgirIsler.klasor(app, kesik), ad).readBytes())
        val ozet = JSONObject(File(AgirIsler.klasor(app, kesik), "x2.json").readText()).getString("ozet")
        println("NU_TEST X2 soyle_x2 $ozet")
        assertTrue(ozet, ozet.contains("x2_kapi=" + com.notauyumu.core.X2Ayar.KAPI_KURALI.name.lowercase()))
        assertTrue((son as AgirIsler.Son.Tamam).ek["oktav"].orEmpty().contains("x2_kaynak=YIN"))
        // Puan girdisi var (kalan korist karesi sayısı yalnız yazılır: eşik ana oturumun ölçümüyle değişecek)
        val (_, kareler) = SoyleTuru.ciktilar(app, kesik)!!
        assertTrue(kareler.size > 50)
        println("NU_TEST X2 soyle_x2_kalan ${kareler.count { it.midi != null }} / ${kareler.size}")
    }

    // ------------------------------------------------------------------ paket

    @Test fun paketBirEserdenSonraKesilinceSonucBaytBaytAyni() {
        val e = iceAl()
        val ids = listOf(Library.DEMO_ID, e.id)
        val kesik = PaketTuru.hazirla(app, ids, "Deneme", withAudio = false, olusturma = "2026-12-03T10:00:00Z")
        val tam = PaketTuru.hazirla(app, ids, "Deneme", withAudio = false, olusturma = "2026-12-03T10:00:00Z")
        kesAdimdan(kesik, "eser-0")
        val son = AgirIsler.calistir(app, kesik) as AgirIsler.Son.Tamam
        birKezYapildi(kesik, listOf("eser-0"), listOf("eser-1", "zip"))
        val tamSon = AgirIsler.calistir(app, tam) as AgirIsler.Son.Tamam
        val f1 = PaketTuru.dosya(app, kesik, son)!!; val f2 = PaketTuru.dosya(app, tam, tamSon)!!
        assertEquals(f2.name, f1.name)
        assertArrayEquals(f2.readBytes(), f1.readBytes())
        // Paket, eski yoldan (tek seferde) hazırlananla aynı içeriği taşır
        val eski = Library(app).exportPackage(ids, "Deneme", withAudio = false)
        val a = com.notauyumu.core.paket.PaketZip.read(f1.readBytes()); val b = com.notauyumu.core.paket.PaketZip.read(eski.readBytes())
        assertEquals(b.manifest.copy(createdAt = ""), a.manifest.copy(createdAt = ""))
    }

    // ------------------------------------------------------------------ ağ yok (M-E4.5), bildirim

    @Test fun butunIsTurlerindeAgYok() {
        for (t in listOf("omr", "kayit", "esle", "parti", "soyle", "paket")) {
            val istek = AgirIsler.istek("$t-deneme")
            assertEquals(t, NetworkType.NOT_REQUIRED, istek.workSpec.constraints.requiredNetworkType)
            assertTrue(istek.tags.contains(t))
            assertNotNull(AgirIsler.tur(t))
        }
        // Arka plan kodunda ağ API'si yok (uygulama İnternet izni de istemez: ArkaPlanTest.agirIsTanimindaAgYok)
        val kok = listOf(File("src/main/java/com/notauyumu/studio/arkaplan"), File("app/src/main/java/com/notauyumu/studio/arkaplan")).firstOrNull { it.isDirectory }
        if (kok != null) {
            val yasak = listOf("java.net.", "HttpURLConnection", "okhttp", "Socket(", "URL(", "ktor")
            kok.walk().filter { it.isFile && it.name.endsWith(".kt") }.forEach { f ->
                val m = f.readText()
                yasak.forEach { y -> assertFalse("${f.name}: $y", m.contains(y)) }
            }
        }
    }

    @Test fun isBittiBildirimiTureGoreVeSonucaGider() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        Bildirimler.kanallariKur(app)
        val id = AgirIsler.hazirla(app, "paket", "Koro", emptyList(), JSONObject().put("ids", org.json.JSONArray()).put("olusturma", "x"))
        val tamam = AgirIsler.Son.Tamam(null)
        assertEquals(app.getString(R.string.is_paket_bitti, "Koro"), AgirIsler.bittiMetni(app, id, tamam, onde = false))
        assertNull("uygulama öndeyken bildirim yok", AgirIsler.bittiMetni(app, id, tamam, onde = true))
        assertNull("iptalde bildirim yok", AgirIsler.bittiMetni(app, id, AgirIsler.Son.Hata("iptal", null), onde = false))
        assertEquals(app.getString(R.string.is_paket_olmadi, "Koro"), AgirIsler.bittiMetni(app, id, AgirIsler.Son.Hata("diger", null), onde = false))
        OnPlan.onde = false
        AgirIsler.bittiBildirimi(app, id, tamam)
        val n = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertEquals(id, shadowOf(n.contentIntent).savedIntent.getStringExtra(Bildirimler.EK_AGIR_IS))
    }

    /** Uygulama kapalıyken biten nota okuma: açılışta söylenir; bildirime dokununca eser açılır. */
    @Test fun bildirimdenSonucaGidilir() {
        val id = "omr-bildirim"
        val d = AgirIsler.klasor(app, id).apply { mkdirs() }
        File(d, "is.json").writeText("""{"tur":"omr","baslik":"X","pdf":false,"girdi":0}""")
        File(d, "sonuc.json").writeText("""{"eser":"${Library.DEMO_ID}","okunan":1,"toplam":1}""")
        val vm = AppViewModel(app)
        assertEquals(app.getString(R.string.agir_is_bitti, "X"), vm.message)
        assertFalse(d.exists())
        vm.agirIsSonucunaGit(id)
        bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.id == Library.DEMO_ID }
    }

    // ------------------------------------------------------------------ uygulama öndeyken akış aynı

    @Test fun paketPaylasimiOndeykenAyniAkis() {
        val vm = AppViewModel(app)
        vm.sharePackage(listOf(Library.DEMO_ID), "Deneme", withAudio = false)
        bekle("paylaşım") { vm.share != null || (vm.message != null && vm.importProgress == null) }
        assertNull(vm.message, vm.message)
        val s = vm.share!!
        assertEquals("application/octet-stream", s.mime)
        assertTrue(s.file.isFile && s.file.parentFile!!.name == "paylas")
        assertNull(vm.importProgress)
        assertTrue("iş klasörü silindi", AgirIsler.isler(app).isEmpty())
    }

    @Test fun kayittanEserOndeykenEserAcilir() {
        val demo = Library(app).load(Library.DEMO_ID)
        yapayCoz(demo.voices.first().notes, demo.durationSec + 1)
        val vm = AppViewModel(app)
        val f = File(app.cacheDir, "Ezgi.wav")
        // Ön denetim: geçerli WAV başlığı (çözücü yerine yapay "çöz" adımı koşar)
        f.writeBytes(wav(sesDizisi(2.0)))
        vm.importRecording(Uri.fromFile(f), Library.RecordingKind.SINGLE, 1)
        bekle("eser") { (vm.screen == Screen.Piece && vm.piece != null) || (vm.message != null && vm.importProgress == null) }
        println("NU_TEST E4 kayit_vm ileti=${vm.message}")
        if (vm.piece != null) { eklenen += vm.piece!!.entry.id; assertTrue(vm.piece!!.entry.id.startsWith("kayit-")) }
        assertEquals(1, cozSayisi)
        assertNull(vm.importProgress)
    }

    private fun wav(x: FloatArray): ByteArray {
        val veri = java.nio.ByteBuffer.allocate(x.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        x.forEach { veri.putShort((it * 32767).toInt().toShort()) }
        val b = java.nio.ByteBuffer.allocate(44 + x.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + x.size * 2).put("WAVE".toByteArray()).put("fmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(1).putInt(sr).putInt(sr * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(x.size * 2).put(veri.array())
        return b.array()
    }
}
