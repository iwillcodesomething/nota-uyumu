package com.notauyumu.studio

import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AKORDA_NOTA_DUGMESI
import com.notauyumu.studio.ui.App
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.ILK_NOTA_DUGMESI
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.Screen
import com.notauyumu.studio.ui.ZOR_ARALIK_DUGMESI
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * V28: yerleşik ses ısınması (V8) eser ekranında açılınca V2 "İlk notanı bul", V9 "Zor aralıkları çalış" ve V11
 * "Akorda notanı duy" düğmeleri görünür (ısınmada büyük sıçramalar ve dört partinin birlikte söylediği ölçüler var).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class EserEkraniV9V11Test {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun bekle(kosul: () -> Boolean) {
        repeat(200) {
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeBy(50)
            if (kosul()) return
            Thread.sleep(50)
        }
        error("ekran açılmadı")
    }

    @Test
    fun isinmadaUcDugmeGorunur() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val surum = app.packageManager.getPackageInfo(app.packageName, 0).versionName
        app.getSharedPreferences("surum", android.content.Context.MODE_PRIVATE).edit().putString("gorulen", surum).commit()
        val vm = AppViewModel(app)
        rule.mainClock.autoAdvance = false
        rule.setContent { NotaUyumuTheme { App(vm) } }
        rule.runOnUiThread { vm.partiSecildi("B1") }
        bekle { !vm.korist.partiSorulmadi }
        rule.runOnUiThread { vm.openPiece(vm.entries.first { it.id == Library.ISINMA_ID }) }
        bekle { vm.screen == Screen.Piece && vm.piece?.entry?.id == Library.ISINMA_ID }
        rule.mainClock.advanceTimeBy(600)
        val satir = vm.piece!!.score.lines.first { it.id == vm.lineId }
        assertTrue("ısınmada zor aralık var", vm.zorAraliklar(satir).isNotEmpty())
        rule.onNodeWithTag(ILK_NOTA_DUGMESI).assertExists()
        rule.onNodeWithTag(ZOR_ARALIK_DUGMESI).assertExists()
        rule.onNodeWithTag(AKORDA_NOTA_DUGMESI).assertExists()
    }
}
