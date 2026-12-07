package com.notauyumu.studio

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.kontrol.GenelTon
import com.notauyumu.core.kontrol.GriNeden
import com.notauyumu.core.kontrol.HataTuru
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolHatasi
import com.notauyumu.core.kontrol.KontrolMotoru
import com.notauyumu.core.kontrol.KontrolNotasi
import com.notauyumu.core.kontrol.KontrolSonucu
import com.notauyumu.core.kontrol.NotaDurumu
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.KontrolMotorlari
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.KONTROL_SATIR
import com.notauyumu.studio.ui.KONTROL_SEC
import com.notauyumu.studio.ui.KontrolDurumu
import com.notauyumu.studio.ui.KontrolSonucScreen
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.Screen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * K-079 çökme düzeltmesi (Tab S10+, önizleme 440: "Key ... was already used" LazyColumn): motor aynı notaya birden çok hata
 * (PERDE + FAZLA, iki FAZLA, gri nota + FAZLA) koyduğunda sonuç ekranı ve kaydedilmiş sonucun yeniden açılışı çökmez; nota
 * başına tek satır, bütün hata türleri metinde; seçim/işaret ve A/B satır kimliğiyle.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class KontrolYinelenenSatirTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val eklenen = ArrayList<String>()

    @Before fun hazirla() {
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively(); File(app.filesDir, "kontrol-cop").deleteRecursively()
        app.getSharedPreferences("kontrol", 0).edit().clear().apply()
        KontrolMotorlari.coz = { _, _ -> FloatArray(22050 * 6) { 0.1f } to 22050 }
    }

    @After fun temizle() {
        KontrolMotorlari.coz = null; KontrolMotorlari.motor = null
        val lib = Library(app)
        eklenen.forEach { runCatching { lib.delete(it) } }
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively(); File(app.filesDir, "kontrol-cop").deleteRecursively()
    }

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(800) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    /** 20 ölçü × 4 nota (C D E F); nota i ölçü i / 4 + 1'de. */
    private fun eserAc(vm: AppViewModel): String {
        fun nota(adim: String) = "<note><pitch><step>$adim</step><octave>4</octave></pitch><duration>1</duration><type>quarter</type></note>"
        val bas = "<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>"
        val olculer = (1..20).joinToString("") { i -> "<measure number=\"$i\">${if (i == 1) bas else ""}${listOf("C", "D", "E", "F").joinToString("") { nota(it) }}</measure>" }
        val xml = """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>Yinelenen satır</work-title></work>
            <part-list><score-part id="P1"><part-name>Alto</part-name></score-part></part-list><part id="P1">$olculer</part></score-partwise>"""
        vm.import(Uri.fromFile(File(app.cacheDir, "kontrol-yinelenen.musicxml").apply { writeText(xml) }))
        bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
        return vm.piece!!.entry.id.also { eklenen += it }
    }

    /**
     * K-079 öncesi motorun ürettiği türden HAM sonuç (tekilleştirilmemiş): nota 5'te PERDE + iki FAZLA, gri nota 6'da FAZLA,
     * nota 9'da OKTAV. Eski kod bunu üç yerine beş satır yapar; ikisi "5-false-2" anahtarıyla çakışıp LazyColumn'u çökertirdi.
     */
    private fun hamSonuc(eserId: String, parti: String) = KontrolSonucu(
        eserId, parti, KaynakTuru.REFERANS, YerSonucu.Bulundu(2, 3, 1.0),
        notalar = (4..11).map { i ->
            val bas = 1.0 + (i - 4) * 0.5
            when (i) {
                5 -> KontrolNotasi(i, 2, 62, bas, bas + 0.2, NotaDurumu.HATALI, sapmaCent = 100.0)
                6 -> KontrolNotasi(i, 2, 64, null, null, NotaDurumu.DEGERLENDIRILEMEDI, griNeden = GriNeden.SESSIZ)
                9 -> KontrolNotasi(i, 3, 62, bas, bas + 0.45, NotaDurumu.HATALI, sapmaCent = 1200.0)
                else -> KontrolNotasi(i, i / 4 + 1, 60, bas, bas + 0.45, NotaDurumu.DOGRU, sapmaCent = 3.0)
            }
        },
        hatalar = listOf(
            KontrolHatasi(HataTuru.PERDE, 2, 2, listOf(5), 1, miktarCent = 100.0, kayitBasSn = 1.5, kayitSonSn = 1.7),
            KontrolHatasi(HataTuru.FAZLA_NOTA, 2, 2, listOf(5), 0, kayitBasSn = 1.72, kayitSonSn = 1.85),
            KontrolHatasi(HataTuru.FAZLA_NOTA, 2, 2, listOf(5), 0, kayitBasSn = 1.86, kayitSonSn = 1.98),
            KontrolHatasi(HataTuru.FAZLA_NOTA, 2, 2, listOf(6), 0, kayitBasSn = 2.1, kayitSonSn = 2.3),
            KontrolHatasi(HataTuru.OKTAV, 3, 3, listOf(9), 1, miktarCent = 1200.0, kayitBasSn = 3.5, kayitSonSn = 3.95),
        ),
        ton = GenelTon(0.0, 0.0),
    )

    private val beklenenMetinler = listOf(
        "Ölçü 2: 2. nota yarım ses tiz + 2 fazladan nota",
        "Ölçü 2: fazladan bir nota söylenmiş + değerlendirilemedi (ses duyulmadı)",
        "Ölçü 3: 2. nota bir oktav tiz",
    )

    private fun satirlariDenetle(a: KontrolDurumu.Acik) {
        assertEquals(beklenenMetinler, a.satirlar.map { it.metin })
        assertEquals(a.satirlar.size, a.satirlar.map { it.kimlik }.toSet().size)
        assertEquals(a.satirlar.size, a.satirlar.map { it.notaIndeksi to it.olcu }.toSet().size)
        // hiçbir hata türü kaybolmaz: satırlardaki türler hamdaki türlerle aynı (çoklu küme)
        assertEquals(listOf(HataTuru.PERDE, HataTuru.FAZLA_NOTA, HataTuru.FAZLA_NOTA, HataTuru.FAZLA_NOTA, HataTuru.OKTAV).sorted(), a.satirlar.flatMap { it.turler }.sorted())
    }

    private fun ekraniDenetle(vm: AppViewModel) {
        rule.setContent { NotaUyumuTheme { KontrolSonucScreen(vm) } }
        rule.waitForIdle()
        for (m in beklenenMetinler) {
            rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(m))
            rule.onNodeWithText(m).assertIsDisplayed()
        }
        rule.onAllNodesWithTag(KONTROL_SATIR).assertCountEquals(3)
        // satıra dokunma (A/B) ve işaretleme satır kimliğiyle
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(beklenenMetinler[0]))
        rule.onNodeWithText(beklenenMetinler[0]).performClick()
        rule.waitForIdle()
        assertEquals("5:2", vm.kontrol.ab?.satir?.kimlik)
        vm.kontrol.sesiDurdur()
        rule.onAllNodesWithTag(KONTROL_SEC)[0].performClick()
        rule.waitForIdle()
        assertEquals(setOf("5:2"), vm.kontrol.secim)
        assertEquals(2..2, vm.kontrol.calisAraligi(vm.kontrol.acik!!))
    }

    /** Analiz biter bitmez sonuç ekranı (Ekrem'in ilk çökmesi): ham, yinelenen hatalı motor çıktısı ekranda tek satıra iner. */
    @Test fun analizSonucuYinelenenHatayla_cokmezNotaBasinaTekSatir() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        KontrolMotorlari.motor = KontrolMotoru { g, _ -> hamSonuc(g.eserId, g.parti) }
        vm.kontrol.gelenHazir(vm.kontrol.depo.gelenDosya("wav").apply { writeBytes(ByteArray(2048) { (it % 7).toByte() }) })
        if (vm.kontrol.asama == KontrolDurumu.Asama.ONAY) vm.kontrol.onayla()
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.first())
        bekle("sonuç") { vm.kontrol.acik != null }
        satirlariDenetle(vm.kontrol.acik!!)
        ekraniDenetle(vm)
    }

    /**
     * Kaydedilmiş bozuk sonuç (Ekrem'in ikinci çökmesi): K-079 öncesi biçimde (ekler alanı yok, aynı notaya beş hata satırı)
     * diske yazılmış kayıt listelenir, açılır, birleşmiş görünür; kayıt kaybolmaz, dosyası değişmez.
     */
    @Test fun eskiBicimKayit_yenidenAcilincaCokmezBirlesikGorunur() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        val parti = vm.piece!!.score.lines.first().id
        val ham = hamSonuc(id, parti)
        val k = vm.kontrol.depo.kaydet(id, "Yinelenen satır", ham, null, deneysel = true)
        val dosya = File(k.dizin, "sonuc.json")
        val eskiMetin = dosya.readText()
        assertTrue("eski biçim: ekler alanı yok", "ekler" !in eskiMetin)
        val yuklenen = vm.kontrol.depo.liste().single()
        assertEquals("hiçbir hata kaybolmaz", ham.hatalar, yuklenen.sonuc.hatalarAcik())
        assertEquals(3, yuklenen.sonuc.hatalar.size)
        vm.kontrol.ac(yuklenen)
        bekle("açılır") { vm.kontrol.acik != null && vm.screen == Screen.KontrolSonuc }
        satirlariDenetle(vm.kontrol.acik!!)
        ekraniDenetle(vm)
        assertEquals("kayıt dosyası olduğu gibi", eskiMetin, dosya.readText())
    }
}
