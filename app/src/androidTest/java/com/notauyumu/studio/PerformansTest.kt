package com.notauyumu.studio

import android.os.Debug
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.paket.PaketEser
import com.notauyumu.core.paket.PaketManifest
import com.notauyumu.core.paket.PaketZip
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Mode
import com.notauyumu.studio.ui.Screen
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * GOREV-6 D6: performans tabanı (emülatör ya da gerçek cihaz). Paket açma, Dinle'ye basınca ses başlama gecikmesi ve
 * uzun eserde (24 sayfaya denk, telifsiz sentetik eser) bellek. Sonuçlar "NU_TEST" günlük satırlarıdır; CI günlükten
 * okur. Soğuk açılış ayrı ölçülür (scripts/android_olcum.sh, `am start -W`): aynı süreçten ölçülemez.
 *
 * Hedef: Dinle → ses ≤ 300 ms (ses çıkışının ilerlemeye başladığı an). Çökme yok.
 */
@RunWith(AndroidJUnit4::class)
class PerformansTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val ctx = ins.targetContext
    private fun log(m: String) { Log.i("NU_TEST", m); println("NU_TEST $m") }
    private fun <T> ana(f: () -> T): T { var r: T? = null; ins.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }
    private fun bekle(ms: Long, kosul: () -> Boolean): Boolean {
        val t0 = System.currentTimeMillis()
        while (System.currentTimeMillis() - t0 < ms) { if (ana(kosul)) return true; Thread.sleep(20) }
        return false
    }

    /** 24 sayfa: 672 ölçü (sayfa başı 28), SATB, 4/4, 100 vuruş/dk, her ölçüde dört dörtlük (yaklaşık 27 dk). */
    private fun uzunEser(olcu: Int = 672): Score {
        val sn = 0.6
        val gam = intArrayOf(0, 2, 4, 5, 7, 9, 11, 12, 11, 9, 7, 5, 4, 2)
        val olculer = (0 until olcu).map { i -> Measure(i + 1, "${i + 1}", i * 4 * sn, (i + 1) * 4 * sn, (0 until 4).map { (i * 4 + it) * sn }, 4.0) }
        fun parti(id: String, ad: String, kok: Int, kayma: Int) = VoiceLine(id, ad, ad,
            (0 until olcu * 4).map { k -> Note(kok + gam[(k + kayma) % gam.size], k * sn, sn, k / 4 + 1, chordGroup = k + 1) })
        return Score("Uzun Deneme", null, listOf(parti("s", "Soprano", 67, 0), parti("a", "Alto", 60, 3), parti("t", "Tenor", 55, 5), parti("b", "Bas", 43, 7)), olculer, 100.0)
    }

    private fun paket(s: Score): ByteArray = PaketZip.toBytes(
        PaketManifest("Uzun Deneme", listOf(PaketEser("uzun", s.title, null, s.tempoBpm, s.lines.map { it.name }, "eserler/1/nota.json"))),
        mapOf("eserler/1/nota.json" to ScoreCodec.encode(s).encodeToByteArray()),
    )

    private fun bellekMB(): Pair<Int, Int> {
        val mi = Debug.MemoryInfo(); Debug.getMemoryInfo(mi)
        val rt = Runtime.getRuntime()
        return mi.totalPss / 1024 to ((rt.totalMemory() - rt.freeMemory()) / 1_048_576).toInt()
    }

    /**
     * Dinle'ye basıştan ses çıkışının ilerlemeye başladığı ana (ms). Hazırlık sürüyorsa "Hazırlanıyor" beklemesi de
     * dahil (oturum hazırlık bitince kendiliğinden başlar). Ses aygıtı yoksa null.
     */
    private fun dinleGecikmesi(vm: AppViewModel): Long? {
        val t0 = System.nanoTime()
        ana { vm.startSession(Mode.LISTEN) }
        var ilk: Double? = null
        var t1 = -1L
        while (System.nanoTime() - t0 < 8_000_000_000L) {
            val m = vm.motor
            if (m != null) {
                val t = m.scoreTimeSec()
                if (ilk == null) ilk = t else if (t != ilk) { t1 = System.nanoTime(); break }
            }
            Thread.sleep(1)
        }
        return if (t1 < 0) null else (t1 - t0) / 1_000_000
    }

    /** Eseri açar; eser ekranı görününce döner. */
    private fun ac(vm: AppViewModel, giris: com.notauyumu.studio.data.PieceEntry) {
        ana { vm.openPiece(giris) }
        assertTrue("eser açılmadı", bekle(30_000) { vm.screen == Screen.Piece && vm.piece?.entry?.id == giris.id })
    }

    /**
     * Görev 6 D6 (Ekrem'in tanımı): iki ölçüt ayrı raporlanır.
     *  - Soğuk ilk basış: eser ekranı görünür görünmez Dinle (hazırlık bitmeden); hedef ≤ 1000 ms.
     *  - Eser ekranı açıldıktan 2 sn sonra ilk basış (hazırlık arka planda bitmiş); hedef ≤ 300 ms.
     * Her biri yeni bir görünüm modeliyle eseri yeniden açarak 3 kez; ortanca. İlk soğuk ölçüm süreçteki ilk basıştır.
     */
    @Test fun uzunEserPaketDinleBellek() {
        val app = ctx.applicationContext as android.app.Application
        val lib = Library(ctx)
        val bayt = paket(uzunEser())
        val (pss0, yigin0) = bellekMB()
        val t = System.currentTimeMillis()
        val giris = lib.importPackage(bayt).first()
        log("D6 paket açma (24 sayfa, ${bayt.size / 1024} KB): ${System.currentTimeMillis() - t} ms")

        val soguk = ArrayList<Long>(); val sicak = ArrayList<Long>()
        repeat(3) { tur ->
            lateinit var vm: AppViewModel
            ana { vm = AppViewModel(app) }
            val t2 = System.currentTimeMillis()
            ac(vm, giris)
            if (tur == 0) log("D6 eser açma (24 sayfa): ${System.currentTimeMillis() - t2} ms")
            dinleGecikmesi(vm)?.let { soguk += it }
            log("D6 hazırlık adımları (soğuk tur ${tur + 1}): ${ana { vm.sonHazirlik }}")
            Thread.sleep(if (tur == 0) 3000 else 500)
            assertTrue("çalma sırasında oturum düştü: ${ana { vm.message }}", ana { vm.screen == Screen.Practice })
            if (tur == 0) {
                val (pss, yigin) = bellekMB()
                log("D6 bellek, uzun eser çalarken: PSS $pss MB (önce $pss0), Java yığını $yigin MB (önce $yigin0)")
            }
            ana { vm.stopSession(abandon = true) }

            lateinit var vm2: AppViewModel
            ana { vm2 = AppViewModel(app) }
            ac(vm2, giris)
            Thread.sleep(2000)
            dinleGecikmesi(vm2)?.let { sicak += it }
            Thread.sleep(500)
            ana { vm2.stopSession(abandon = true) }
        }
        assumeTrue("ses çıkışı ilerlemedi (ses aygıtı yok)", soguk.size == 3 && sicak.size == 3)
        val sogukO = soguk.sorted()[1]; val sicakO = sicak.sorted()[1]
        log("D6 Dinle → ses (uzun eser), soğuk ilk basış: ${soguk.joinToString()} ms, ortanca $sogukO ms (hedef ≤ 1000)")
        log("D6 Dinle → ses (uzun eser), eser ekranından 2 sn sonra ilk basış: ${sicak.joinToString()} ms, ortanca $sicakO ms (hedef ≤ 300)")
        assertTrue("soğuk ilk basış $sogukO ms (hedef ≤ 1000)", sogukO <= 1000)
        assertTrue("2 sn sonra ilk basış $sicakO ms (hedef ≤ 300)", sicakO <= 300)
        lib.delete(giris.id)
    }

    @Test fun ornekEserDinleGecikmesi() {
        val app = ctx.applicationContext as android.app.Application
        lateinit var vm: AppViewModel
        ana { vm = AppViewModel(app) }
        ana { vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID }) }
        assertTrue(bekle(15_000) { vm.screen == Screen.Piece })
        Thread.sleep(2000) // eser ekranı açıldıktan 2 sn sonra
        val sureler = (0 until 3).mapNotNull { dinleGecikmesi(vm).also { Thread.sleep(400); ana { vm.stopSession(abandon = true) } } }
        assumeTrue("ses çıkışı ilerlemedi (ses aygıtı yok)", sureler.size == 3)
        val ortanca = sureler.sorted()[1]
        log("D6 Dinle → ses (örnek eser): ${sureler.joinToString()} ms, ortanca $ortanca ms")
        assertTrue("Dinle → ses $ortanca ms (hedef ≤ 300)", ortanca <= 300)
    }
}
