package com.notauyumu.studio

import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.studio.ui.LisanslarIcerik
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.lisansVerisiOku
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * GOREV-7 B1: Lisanslar ekranı. Bütün bileşenler (assets/lisans/bilesenler.json), lisans metinleri ve NOTICE açılır;
 * kaynak kodu bağlantısı bu sürümün etiketine gider ve yalnız dış tarayıcıya verilir (uygulama ağ çağrısı yapmaz).
 * Dokunma hedefleri en az 48 dp (android-ux, audit-accessibility).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LisanslarEkraniTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val acilan = mutableListOf<String>()

    // Saat elle ilerletilir (EkranGoruntuleriTest gibi): aynı JVM'de önceki testlerden kalan kare istekleri otomatik
    // ilerleyen saatte Compose'u hiç "boşta" saydırmıyordu (AppNotIdleException, yalnız bütün birim testleri birlikte
    // koşunca). Kaydırma kare beklediği için elle ilerleyen saatte takılır; bu yüzden liste uzun bir pencerede bütünüyle
    // çizilir ve öğelere kaydırmadan, semantik tıklama eylemiyle dokunulur.
    private fun ilerlet() {
        // Durum değişikliğini Compose'a bildir: tam koşuda süreç genelindeki bildirim döngüsü önceki testin ana iş parçacığına
        // bağlı kalıyor, tıklamadan sonra yeniden çizim kendiliğinden gelmiyor
        repeat(5) { Snapshot.sendApplyNotifications(); shadowOf(Looper.getMainLooper()).idle(); rule.mainClock.advanceTimeBy(100) }
    }

    private fun goster(uzun: Boolean = true) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val tarayici = object : UriHandler { override fun openUri(uri: String) { acilan += uri } }
            CompositionLocalProvider(LocalUriHandler provides tarayici) {
                NotaUyumuTheme(dark = false) {
                    Box(if (uzun) Modifier.requiredHeight(30000.dp) else Modifier) { LisanslarIcerik("3.1.0", {}, {}, {}) }
                }
            }
        }
        ilerlet()
    }

    private fun tikla(metin: String) {
        rule.onAllNodesWithText(metin)[0].performSemanticsAction(SemanticsActions.OnClick)
        ilerlet()
    }

    private fun varMi(metin: String) {
        rule.onAllNodesWithText(metin, substring = true)[0].assertExists()
    }

    @Test fun veriGorevinIstedigiBilesenleriIcerir() {
        val v = lisansVerisiOku(app)
        val adlar = v.gruplar.flatMap { it.second }.map { it.ad }.toSet()
        for (ad in listOf("homr", "Basic Pitch", "ONNX Runtime", "Material Icons", "Jetpack Compose", "AndroidX", "AndroidX ExifInterface",
            "kotlinx-coroutines", "Kotlin standart kitaplığı", "Atkinson Hyperlegible Next", "Verovio", "Tesseract OCR", "fflate")) {
            assertTrue("eksik: $ad", ad in adlar)
        }
        // APK'daki her bileşenin lisans metni uygulamanın kendi varlıklarında
        for (b in v.gruplar.first { it.first == "uygulama" }.second) {
            val yol = requireNotNull(b.metin) { "lisans metni yok: ${b.ad}" }
            assertTrue(yol, app.assets.open(yol).use { it.read() } >= 0)
        }
    }

    @Test fun bilesenlerListelenirMetinlerAcilirKaynakEtiketeGider() {
        goster()
        varMi(app.getString(R.string.lisanslar_baslik))
        // Kaynak kodu: bu sürümün etiketi (yerel derlemede "main"), dış tarayıcıda
        val etiket = app.getString(R.string.kaynak_etiketi)
        tikla(app.getString(R.string.lisanslar_kaynak_bag, etiket))
        assertEquals(listOf("https://github.com/iwillcodesomething/nota-uyumu/tree/$etiket"), acilan)
        // Her bileşen adı ve lisansıyla listelenir; geliştirme araçları ayrı grupta
        for ((_, bilesenler) in lisansVerisiOku(app).gruplar) for (b in bilesenler) varMi("${b.ad}, ${b.lisans}")
        varMi(app.getString(R.string.lisanslar_grup_gelistirme))
        // OFL metni (Atkinson), Basic Pitch NOTICE'ı ve Apache metni, ONNX Runtime MIT metni
        tikla("Atkinson Hyperlegible Next, OFL-1.1")
        varMi("SIL OPEN FONT LICENSE")
        tikla("Basic Pitch, Apache-2.0")
        varMi("This product includes software developed at")
        varMi("Apache License")
        tikla("ONNX Runtime, MIT")
        varMi("Copyright (c) Microsoft Corporation")
    }

    @Test fun agplMetniAcilir() {
        goster()
        tikla(app.getString(R.string.lisanslar_agpl_metni))
        varMi("GNU AFFERO GENERAL PUBLIC LICENSE")
    }

    @Test fun dokunmaHedefleriEnAz48dp() {
        goster(uzun = false)
        val tiklanir = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes()
        assertTrue(tiklanir.size >= 5)
        val yogunluk = app.resources.displayMetrics.density
        // Dokunma alanı (minimumInteractiveComponentSize dahil) ve öğenin kendi boyutundan büyüğü; EkranGoruntuleriTest ile aynı ölçü
        val kucuk = tiklanir.filter { maxOf(it.touchBoundsInRoot.height, it.size.height.toFloat()) / yogunluk < 47.5f || maxOf(it.touchBoundsInRoot.width, it.size.width.toFloat()) / yogunluk < 47.5f }
            .map { "${it.size} ${it.config}".take(200) }
        assertEquals(emptyList<String>(), kucuk)
    }
}
