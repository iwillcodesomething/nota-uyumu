package com.notauyumu.studio

import android.content.Intent
import android.util.Log
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Görev 6 D3 ölçütü: paketle açılan yeni kurulumda ilk sese ≤ 3 dokunuş (emülatör).
 *
 * Dokunuş sayımı: uygulamayı paketle açan dokunuş (WhatsApp'ta dosyaya dokunup "Nota Uyumu ile aç") uygulamanın
 * dışındadır ve sayılmaz; burada ACTION_VIEW niyetiyle benzetilir. Uygulamadaki her dokunuş sayılır. Android'de
 * KVKK onay penceresi yok (web'e özgü; GitHub barındırması). Beklenen: "Partin ne?" sorusunda parti (1), Dinle (2).
 */
@RunWith(AndroidJUnit4::class)
class IlkSesTest {
    @get:Rule val rule = createEmptyComposeRule()

    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun paketleAcilanYeniKurulumdaIlkSeseEnFazlaUcDokunus() {
        // Yeni kurulum: kitaplık, korist ayarları ve görülen sürüm boş
        for (ad in listOf("library", "korist", "surum", "esliksiz")) ctx.getSharedPreferences(ad, 0).edit().clear().commit()
        File(ctx.filesDir, "scores").deleteRecursively()
        // Gruptan gelen paket: kendi örnek eserimiz (Isınma Korali), telifsiz
        val paket = Library(ctx).exportPackage(listOf(Library.DEMO_ID), "Isınma Korali", withAudio = false)
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", paket)
        val niyet = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/octet-stream")
            .setClass(ctx, MainActivity::class.java).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        ActivityScenario.launch<MainActivity>(niyet).use { senaryo ->
            lateinit var vm: AppViewModel
            senaryo.onActivity { vm = ViewModelProvider(it)[AppViewModel::class.java] }
            var dokunus = 0
            // Uygulama doğrudan esere gider; yalnız parti sorulur
            rule.waitUntil(20_000) { vm.screen == Screen.Piece && vm.piece != null }
            rule.waitUntil(5_000) { rule.onAllNodes(hasText("Bas 1") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            rule.onNode(hasText("Bas 1") and hasClickAction()).performClick(); dokunus++
            rule.waitForIdle()
            assertEquals("Bas", vm.piece!!.score.lines.first { it.id == vm.lineId }.name)
            rule.onNodeWithText("Dinle").performClick(); dokunus++
            rule.waitUntil(20_000) { vm.screen == Screen.Practice }
            assertNotNull(vm.session)
            // Ses başladı: çalma zamanı ilerliyor
            val t0 = vm.session!!.now
            rule.waitUntil(10_000) { vm.session?.let { it.now > t0 + 0.2 } == true }
            Log.i("NU_TEST", "D3 Android: paketle açılan yeni kurulumda ilk sese $dokunus dokunuş")
            assertTrue("ilk sese $dokunus dokunuş (ölçüt ≤ 3)", dokunus <= 3)
            vm.back()
        }
    }
}
