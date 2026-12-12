package com.notauyumu.studio

import android.os.Debug
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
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
import com.notauyumu.studio.audio.MikrofonKaynagi
import com.notauyumu.studio.audio.PracticeEngine
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Mode
import com.notauyumu.studio.ui.Screen
import com.notauyumu.studio.ui.SoyleYolu
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * K-110 (Bitti tanımı C): 30 dakikalık Söyle oturumu emülatörde çökmeden biter, bellek oturum boyunca sınırsız büyümez,
 * söyleme sonrası analiz 30 dakikalık kayıtta da tamamlanır. Ses enjekte edilir (emülatörde mikrofon yok): her an
 * eserdeki notanın perdesinde, 6 harmonikli, 5,5 Hz vibratolu sentetik ses; gerçek mikrofon gibi gerçek zamanda akar.
 *
 * Sonuçlar "NU_TEST K110" günlük satırlarıdır (dakika dakika PSS ve Java yığını). Ölçüt: 5. dakikadan sona PSS artışı
 * ≤ [ARTIS_SINIRI_MB] (sızıntı denetimi; mutlak değer cihaza göre değişir, raporlanır). Pil emülatörde ölçülemez;
 * S25+ için docs/S25-DENEME.md.
 *
 * Uzun sürdüğü için ana emülatör işinde koşmaz; cihaz-testi.yml'de ayrı iş (`emulator-uzun-oturum`).
 */
@RunWith(AndroidJUnit4::class)
class UzunOturumTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val ctx = ins.targetContext
    private fun log(m: String) { Log.i("NU_TEST", m); println("NU_TEST $m") }
    private fun <T> ana(f: () -> T): T { var r: T? = null; ins.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }
    private fun bekle(sn: Int, kosul: () -> Boolean): Boolean {
        val t0 = System.currentTimeMillis()
        while (System.currentTimeMillis() - t0 < sn * 1000L) { if (ana(kosul)) return true; Thread.sleep(200) }
        return false
    }

    private fun bellekMB(): Pair<Int, Int> {
        val mi = Debug.MemoryInfo(); Debug.getMemoryInfo(mi)
        val rt = Runtime.getRuntime()
        return mi.totalPss / 1024 to ((rt.totalMemory() - rt.freeMemory()) / 1_048_576).toInt()
    }

    /** Tek partili (Alto) eser: [olcu] ölçü 4/4, 100 vuruş/dk (ölçü 2,4 sn); 750 ölçü = 30 dk. */
    private fun eser(olcu: Int): Score {
        val sn = 0.6
        val gam = intArrayOf(0, 2, 4, 5, 7, 9, 7, 5, 4, 2)
        val olculer = (0 until olcu).map { i -> Measure(i + 1, "${i + 1}", i * 4 * sn, (i + 1) * 4 * sn, (0 until 4).map { (i * 4 + it) * sn }, 4.0) }
        val notalar = (0 until olcu * 4).map { k -> Note(57 + gam[k % gam.size], k * sn, sn, k / 4 + 1, chordGroup = k + 1) }
        return Score("Uzun Oturum", null, listOf(VoiceLine("a", "Alto", "Alto", notalar)), olculer, 100.0)
    }

    @Test fun otuzDakikaSoyleCokmezBellekBuyumez() {
        ins.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.RECORD_AUDIO)
        val dakika = InstrumentationRegistry.getArguments().getString("uzunOturumDk")?.toIntOrNull() ?: 30
        val s = eser(dakika * 25)
        val lib = Library(ctx)
        val giris = lib.importPackage(PaketZip.toBytes(
            PaketManifest("Uzun Oturum", listOf(PaketEser("uzun", s.title, null, s.tempoBpm, s.lines.map { it.name }, "eserler/1/nota.json"))),
            mapOf("eserler/1/nota.json" to ScoreCodec.encode(s).encodeToByteArray()),
        )).first()
        val notalar = s.lines.single().notes
        try {
            ActivityScenario.launch(MainActivity::class.java).use { sc ->
                lateinit var vm: AppViewModel
                sc.onActivity { vm = ViewModelProvider(it)[AppViewModel::class.java] }
                ana { vm.openPiece(giris) }
                assertTrue(bekle(30) { vm.screen == Screen.Piece && vm.piece?.entry?.id == giris.id })
                ana { vm.selectLine("a"); vm.updatePrefs(vm.prefs.copy(tempoPercent = 100)) }
                var n0 = 0L
                var bas0 = 0L
                var faz = 0.0
                ana { vm.testMikrofonu = MikrofonKaynagi { buf, off, n, eserZamani ->
                    if (n0 == 0L) bas0 = System.nanoTime()
                    val i = notalar.binarySearchBy(eserZamani) { it.startSec }.let { if (it < 0) -it - 2 else it }.coerceIn(0, notalar.size - 1)
                    val nota = notalar[i]
                    val ici = eserZamani - nota.startSec
                    val sesli = ici >= 0 && ici < nota.durationSec - 0.05
                    for (k in 0 until n) {
                        val t = (n0 + k).toDouble() / PracticeEngine.IN_RATE
                        val f = 440.0 * 2.0.pow((nota.midi - 69 + 0.3 * sin(2 * PI * 5.5 * t)) / 12)
                        faz += 2 * PI * f / PracticeEngine.IN_RATE
                        var v = 0.0
                        if (sesli) for (h in 1..6) v += sin(h * faz) / h
                        buf[off + k] = (3000 * v).toInt().toShort()
                    }
                    n0 += n
                    val bekle = bas0 + n0 * 1_000_000_000L / PracticeEngine.IN_RATE - System.nanoTime()
                    if (bekle > 0) Thread.sleep(bekle / 1_000_000, (bekle % 1_000_000).toInt())
                    n } }
                val (pss0, yigin0) = bellekMB()
                log("K110 basla pss_mb=$pss0 yigin_mb=$yigin0 dakika=$dakika")
                ana { vm.startSession(Mode.SING, SoyleYolu.ESLIKSIZ) }
                assertTrue(bekle(30) { vm.screen == Screen.Practice })
                val pss = ArrayList<Int>()
                for (dk in 1..dakika) {
                    Thread.sleep(60_000)
                    assertTrue("oturum $dk. dakikada düştü: ${ana { vm.message }}", ana { vm.screen == Screen.Practice })
                    val (p, y) = bellekMB()
                    pss += p
                    log("K110 dk=$dk pss_mb=$p yigin_mb=$y eser_sn=%.1f".format(ana { vm.motor?.scoreTimeSec() } ?: -1.0))
                }
                val t = System.currentTimeMillis()
                ana { vm.stopSession(abandon = false) }
                val bitti = bekle(20 * 60) { vm.screen == Screen.Result || (vm.screen == Screen.Piece && !vm.busy) }
                val (pss1, yigin1) = bellekMB()
                log("K110 analiz bitti=$bitti sure_sn=${(System.currentTimeMillis() - t) / 1000} ekran=${ana { vm.screen }} " +
                    "puan=${ana { vm.report?.overall }} ileti=${ana { vm.message }} pss_mb=$pss1 yigin_mb=$yigin1")
                assertTrue("söyleme sonrası analiz 20 dk içinde bitmedi", bitti)
                val artis = pss.last() - pss[minOf(4, pss.size - 1)]
                log("K110 ozet tepe_pss_mb=${pss.max()} artis_5dk_son_mb=$artis analiz_sonu_pss_mb=$pss1")
                assertTrue("5. dakikadan sona PSS $artis MB arttı (sınır $ARTIS_SINIRI_MB)", artis <= ARTIS_SINIRI_MB)
            }
        } finally {
            lib.delete(giris.id)
        }
    }

    companion object {
        /** Oturum boyunca (5. dakikadan sona) izin verilen PSS artışı: kayıt diske parça parça yazılır, bellekte yalnız ölçüm kareleri büyür. */
        const val ARTIS_SINIRI_MB = 120
    }
}
