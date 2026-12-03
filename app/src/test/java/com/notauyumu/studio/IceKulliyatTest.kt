package com.notauyumu.studio

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.ice.BozukKulliyat
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.SorunRaporu
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Screen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.RandomAccessFile

/**
 * EK2 E1: "Dosya aç" / "Birlikte aç" girişine (AppViewModel.import) bozuk girdi külliyatının her öğesi verilir.
 * Her girdide: yakalanmamış istisna yok, kullanıcı bir ileti görür, ekran kitaplıkta kalır, kitaplık ve eser klasörü
 * değişmez (yarım veri yok), ardından aynı görünüm modeliyle geçerli paket açılır.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class IceKulliyatTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val yakalanmamis = ArrayList<Throwable>()
    private var oncekiIsleyici: Thread.UncaughtExceptionHandler? = null

    @Before fun hazirla() {
        app.getSharedPreferences("library", Context.MODE_PRIVATE).edit().clear().commit()
        File(app.filesDir, "scores").deleteRecursively()
        SorunRaporu.cokmeSoruldu(app)
        oncekiIsleyici = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> synchronized(yakalanmamis) { yakalanmamis += e } }
    }

    private val vmDeposu = androidx.lifecycle.ViewModelStore()

    /**
     * Test bitince viewModelScope iptal edilir: açılan eserin arka plan işi sonraki test sınıfına (Compose bekleme) taşmasın.
     * Fabrika her testte yeni: AndroidViewModelFactory.getInstance ilk testin Application nesnesini saklar (başka klasöre yazardı).
     */
    private fun yeniVm(): AppViewModel =
        androidx.lifecycle.ViewModelProvider(vmDeposu, androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(app))[AppViewModel::class.java]

    @After fun geriAl() {
        vmDeposu.clear()
        Thread.setDefaultUncaughtExceptionHandler(oncekiIsleyici)
    }

    private fun dosya(ad: String, b: ByteArray): Uri = Uri.fromFile(File(app.cacheDir, ad).apply { writeBytes(b) })

    private fun klasorOzeti(): List<String> =
        File(app.filesDir, "scores").walkTopDown().filter { it.isFile }.map { it.relativeTo(app.filesDir).path + ":" + it.length() }.sorted().toList()

    /** Girdinin sonucu: "ileti: …" ya da "ÇÖKME: …" / "ASILI". */
    private fun dene(vm: AppViewModel, uri: Uri): String {
        vm.message = null
        val once = yakalanmamis.size
        try { vm.import(uri) } catch (e: Throwable) { return "ÇÖKME (eşzamanlı): ${e.javaClass.simpleName}" }
        val bas = System.nanoTime()
        while (System.nanoTime() - bas < 60_000_000_000L) {
            try { shadowOf(Looper.getMainLooper()).idle() } catch (e: Throwable) { return "ÇÖKME: ${e.javaClass.simpleName}" }
            if (yakalanmamis.size > once) return "ÇÖKME: ${yakalanmamis.last().javaClass.simpleName}"
            if (vm.message != null && !vm.busy && vm.importProgress == null) return "ileti: ${vm.message}"
            if (vm.screen != Screen.Library) return "EKRAN DEĞİŞTİ: ${vm.screen}"
            Thread.sleep(10)
        }
        return "ASILI"
    }

    /** Ret kodlarının bütün ileti biçimleri (her kod × tür × amaç) ve korist modunun PDF uyarısı. */
    private val katalog: Set<String> by lazy {
        val k = HashSet<String>()
        for (kod in com.notauyumu.core.ice.IceHataKodu.entries) for (amac in com.notauyumu.core.ice.Amac.entries)
            for (t in com.notauyumu.core.ice.DosyaTuru.entries + listOf(null))
                k += com.notauyumu.studio.data.IceMesajlari.metin(app, com.notauyumu.core.ice.IceHata(kod, t), amac)
        k += app.getString(R.string.korist_pdf_uyari)
        k
    }

    @Test fun kulliyatDosyaAc() {
        val vm = yeniVm()
        val satirlar = ArrayList<String>()
        var kotu = 0
        val girdiler = BozukKulliyat.girdiler().map { it.ad to { dosya("girdi.${it.uzanti}", it.uret()) } } +
            ("1 GB boş dosya" to {
                val f = File(app.cacheDir, "bos-1gb.notauyumu")
                RandomAccessFile(f, "rw").use { it.setLength(1L shl 30) } // seyrek dosya: diskte yer kaplamaz
                Uri.fromFile(f)
            }) + ("3 GB boş dosya (video boyutu)" to {
                val f = File(app.cacheDir, "bos-1gb.notauyumu")
                RandomAccessFile(f, "rw").use { it.setLength(3L shl 30) }
                Uri.fromFile(f)
            })
        for ((ad, uret) in girdiler) {
            val eserler = vm.entries.size
            val klasor = klasorOzeti()
            val s = dene(vm, uret())
            val gecici = File(app.filesDir, "ice-gecici").walkTopDown().count { it.isFile }
            val yarim = klasorOzeti() != klasor || vm.entries.size != eserler || gecici > 0
            // M-E1.4: ileti katalogdan (kod → Türkçe, eylem öneren metin); ham istisna metni yok
            val katalogda = s.removePrefix("ileti: ") in katalog
            if (!s.startsWith("ileti") || yarim || !katalogda) kotu++
            satirlar += "| $ad | $s | ${if (yarim) "YARIM VERİ" else "temiz"} | ${if (katalogda) "katalog" else "KATALOG DIŞI"} |"
            File(app.cacheDir, "bos-1gb.notauyumu").delete()
        }
        println("| Girdi | Dosya aç sonucu | Klasör | İleti |\n|---|---|---|---|\n" + satirlar.joinToString("\n"))
        assertEquals("kötü sonuç", 0, kotu)
        // Uygulama ayakta: geçerli paket açılır
        vm.message = null
        vm.import(dosya("gecerli.notauyumu", BozukKulliyat.gecerliPaket()))
        val bas = System.nanoTime()
        while (vm.screen != Screen.Piece && System.nanoTime() - bas < 30_000_000_000L) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }
        assertEquals(Screen.Piece, vm.screen)
        assertTrue("yakalanmamış: $yakalanmamis", yakalanmamis.isEmpty())
        val adlar = Library(app).entries().map { it.title }
        assertTrue("kitaplık: $adlar, ekran: ${vm.screen}, ileti: ${vm.message}", adlar.contains("Deneme Eseri 1"))
    }

    /**
     * "Kayıttan eser" (ses seçici) girişi: aynı külliyat. Ses başlığı taşıyan girdiler ön denetimi geçip telefonun
     * çözücüsüne gider; Robolectric'te çözücü yok, o girdiler enstrümantasyon testinde (CI) denenir. Öbürleri ağır işe
     * başlamadan katalogdaki iletiyle reddedilir.
     */
    @Test fun kulliyatKayittanEser() {
        val vm = yeniVm()
        val satirlar = ArrayList<String>()
        var kotu = 0
        for (g in BozukKulliyat.girdiler()) {
            val uri = dosya("ses.${g.uzanti}", g.uret())
            val gecer = runCatching { com.notauyumu.studio.data.IceGirisi.onDenetle(app, uri, com.notauyumu.core.ice.Amac.SES_KAYDI) }.isSuccess
            if (gecer) { satirlar += "| ${g.ad} | çözücüye gider (CI) |"; continue }
            vm.message = null
            val once = yakalanmamis.size
            vm.importRecording(uri, Library.RecordingKind.SINGLE, 1)
            var s = "ASILI"
            val bas = System.nanoTime()
            while (System.nanoTime() - bas < 20_000_000_000L) {
                try { shadowOf(Looper.getMainLooper()).idle() } catch (e: Throwable) { s = "ÇÖKME: ${e.javaClass.simpleName}"; break }
                if (yakalanmamis.size > once) { s = "ÇÖKME: ${yakalanmamis.last().javaClass.simpleName}"; break }
                if (vm.message != null && vm.importProgress == null) { s = "ileti: ${vm.message}"; break }
                Thread.sleep(10)
            }
            if (!s.startsWith("ileti") || s.removePrefix("ileti: ") !in katalog) kotu++
            satirlar += "| ${g.ad} | $s |"
        }
        println("| Girdi | Kayıttan eser sonucu |\n|---|---|\n" + satirlar.joinToString("\n"))
        assertEquals("kötü sonuç", 0, kotu)
    }

    /**
     * "Birlikte aç" / "Paylaş" Intent'leri: adressiz, yanlış türde ek, okunamayan adres. Etkinliğin Intent okuması
     * ([MainActivity.gelenAdres]) ve ardından içe aktarma çökmez. Etkinlik burada kurulmaz: Robolectric'te kurulan
     * Compose etkinliği aynı JVM'de sonraki Compose testlerini (LisanslarEkraniTest) "boşta değil" bırakıyordu; etkinliğin
     * kendisiyle deneme IceIntentTest'te (emülatör, CI).
     */
    @Test fun tuhafIntentler() {
        val vm = yeniVm()
        val intentler = listOf(
            android.content.Intent(android.content.Intent.ACTION_SEND),
            android.content.Intent(android.content.Intent.ACTION_SEND).putExtra(android.content.Intent.EXTRA_STREAM, "metin, adres değil"),
            android.content.Intent(android.content.Intent.ACTION_VIEW),
            android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("content://yok.saglayici/dosya.notauyumu")),
            android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.fromFile(File(app.cacheDir, "olmayan.notauyumu"))),
            android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE),
        )
        val satirlar = ArrayList<String>()
        var kotu = 0
        for (it in intentler) {
            it.setClass(app, MainActivity::class.java)
            val s = try {
                val adres = MainActivity.gelenAdres(it)
                if (adres == null) "adres yok, yok sayıldı" else dene(vm, adres)
            } catch (e: Throwable) { "ÇÖKME: ${e.javaClass.simpleName}: ${e.message}" }
            val iyi = s == "adres yok, yok sayıldı" || (s.startsWith("ileti: ") && s.removePrefix("ileti: ") in katalog)
            if (!iyi || yakalanmamis.isNotEmpty()) kotu++
            satirlar += "| ${it.action} ${it.data ?: ""} ${it.extras?.keySet() ?: ""} | $s |"
        }
        println("| Intent | Sonuç |\n|---|---|\n" + satirlar.joinToString("\n"))
        assertEquals("kötü sonuç", 0, kotu)
    }
}
