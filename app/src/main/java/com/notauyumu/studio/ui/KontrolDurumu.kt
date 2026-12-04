package com.notauyumu.studio.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewModelScope
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.hata.HataBilgisi
import com.notauyumu.core.ice.Amac
import com.notauyumu.core.ice.IceSonuc
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolSonucu
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.R
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.KayitServisi
import com.notauyumu.studio.arkaplan.KontrolTuru
import com.notauyumu.studio.audio.AudioDecoder
import com.notauyumu.studio.audio.KontrolDinleyici
import com.notauyumu.studio.audio.KontrolKaydedici
import com.notauyumu.studio.data.IceGirisi
import com.notauyumu.studio.data.IceRetHatasi
import com.notauyumu.studio.data.KontrolDeposu
import com.notauyumu.studio.data.PieceEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * v5 F3: Kontrol akışının durumu (sekme, "Paylaş" ile gelen ses, eser ve parti seçimi, yer sorusu, geçmiş, sonuç, A/B
 * dinleme, kayıt). Analiz sahte motorla, ağır iş altyapısında ([KontrolTuru], K-044) koşar. Ağ çağrısı yok (R-1).
 */
class KontrolDurumu internal constructor(private val vm: AppViewModel) {
    private val app get() = vm.getApplication<Application>()
    internal val depo = KontrolDeposu(app)
    private val sp get() = app.getSharedPreferences("kontrol", Context.MODE_PRIVATE)
    private val scope get() = vm.viewModelScope

    enum class Asama { YOK, ONAY, ESER, PARTI }

    /** Ölçü ölçü listenin açık sonucu: kayıt, parti notaları (varsa) ve hazır metinler. */
    internal class Acik(val kayit: KontrolDeposu.Kayit, val partiAdi: String, val hatNotalari: List<Note>?, val satirlar: List<HataSatiri>, val ozet: KontrolOzeti)

    /** "Başlangıç ölçüsünü seç" sorusu: [ses] yanıt gelene kadar saklanır. */
    class Soru(val eserId: String, val eserBasligi: String, val parti: String, val kaynak: KaynakTuru, val ses: File, val olcuSayisi: Int)

    enum class AbFaz { HAZIRLANIYOR, DOGRUSU, SENIN, BITTI, OLMADI }
    internal class Ab(val satir: HataSatiri, val faz: AbFaz, val kayitVar: Boolean)

    var gecmis by mutableStateOf<List<KontrolDeposu.Kayit>>(emptyList()); private set
    var asama by mutableStateOf(Asama.YOK); private set
    var gelen by mutableStateOf<File?>(null); private set
    var kaynak by mutableStateOf(KaynakTuru.NOTA); private set
    /** PDF/fotoğraf ya da referans ses işi sürüyor; biten eser Kontrol akışını sürdürür. */
    var eserBekleniyor by mutableStateOf(false)
    var secilenEser by mutableStateOf<PieceEntry?>(null); private set
    var partiler by mutableStateOf<List<VoiceLine>>(emptyList()); private set
    var oneriParti by mutableStateOf<String?>(null); private set
    var soru by mutableStateOf<Soru?>(null); private set
    internal var acik by mutableStateOf<Acik?>(null); private set
    internal var ab by mutableStateOf<Ab?>(null); private set
    var kaydediyor by mutableStateOf(false); private set
    var kayitSuresiSn by mutableIntStateOf(0); private set

    val onayVar: Boolean get() = sp.getBoolean(ONAY, false)

    init {
        scope.launch(Dispatchers.IO) {
            runCatching { depo.copuBosalt(); depo.gelenTemizle() }
            val l = runCatching { depo.liste() }.getOrDefault(emptyList())
            withContext(Dispatchers.Main) { gecmis = l }
        }
    }

    fun gecmisiYenile() {
        scope.launch {
            val l = withContext(Dispatchers.IO) { runCatching { depo.liste() }.getOrDefault(emptyList()) }
            gecmis = l
        }
    }

    // ------------------------------------------------------------ giriş: dosya, Paylaş, kayıt

    /** Dosya seçici ya da "Paylaş → Nota Uyumu": ses denetlenir, uygulama alanına kopyalanır, eser sorulur. */
    fun sesGeldi(uri: Uri) {
        vm.ekranaGit(Screen.Kontrol)
        scope.launch {
            try {
                val g = withContext(Dispatchers.IO) {
                    when (val s = IceGirisi.al(app, uri, Amac.SES_KAYDI)) {
                        is IceSonuc.Ret -> throw IceRetHatasi(s.hata, Amac.SES_KAYDI)
                        is IceSonuc.Tamam -> s.deger
                    }
                }
                val hedef = withContext(Dispatchers.IO) {
                    try { depo.gelenDosya(g.dosya.extension).also { g.dosya.copyTo(it, overwrite = true) } } finally { g.sil() }
                }
                gelenHazir(hedef)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                vm.iceReddet(e, Amac.SES_KAYDI)
            }
        }
    }

    internal fun gelenHazir(f: File) {
        gelen?.takeIf { it != f }?.delete()
        gelen = f
        kaynak = KaynakTuru.NOTA
        eserBekleniyor = false
        secilenEser = null
        vm.ekranaGit(Screen.Kontrol)
        asama = if (onayVar) Asama.ESER else Asama.ONAY
    }

    fun onayla() { sp.edit().putBoolean(ONAY, true).apply(); asama = Asama.ESER }

    /** Onay ya da eser seçimi kapatıldı: gelen ses atılır (uygulama alanında kalmaz). */
    fun akisiIptal() {
        gelen?.delete(); gelen = null
        asama = Asama.YOK; secilenEser = null; eserBekleniyor = false
    }

    // ------------------------------------------------------------ eser ve parti

    fun kitaplikEserleri(): List<PieceEntry> = vm.korist.sirala(vm.entries)

    fun eserSecildi(e: PieceEntry, k: KaynakTuru = KaynakTuru.NOTA) {
        scope.launch {
            val score = try { withContext(Dispatchers.IO) { vm.library.calinacak(e.id).first } } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                vm.message = app.getString(R.string.eser_acilamadi); return@launch
            }
            val hatlar = score.voices.ifEmpty { score.lines }
            if (hatlar.isEmpty()) { vm.message = app.getString(R.string.kontrol_parti_yok); return@launch }
            secilenEser = e; kaynak = k; partiler = hatlar
            oneriParti = vm.korist.acilis(score.voices, vm.library.lastLine(e.id)).lineId
                ?: vm.library.lastLine(e.id)?.takeIf { id -> hatlar.any { it.id == id } }
            asama = Asama.PARTI
        }
    }

    /** "PDF ya da fotoğraf ekle": nota okuma işi biter bitmez parti sorulur (eser açılmaz). */
    fun notaEkle(uris: List<Uri>, pdf: Boolean) {
        if (uris.isEmpty()) return
        asama = Asama.YOK; eserBekleniyor = true; kaynak = KaynakTuru.NOTA
        vm.importScanned(uris, if (pdf) com.notauyumu.studio.data.PageLoader.Kind.PDF else com.notauyumu.studio.data.PageLoader.Kind.IMAGE)
    }

    /** "Referans ses ekle": kayıttan eser çıkarılır (tek parti), sonra parti sorulur. */
    fun referansEkle(uri: Uri) {
        asama = Asama.YOK; eserBekleniyor = true; kaynak = KaynakTuru.REFERANS
        vm.importRecording(uri, com.notauyumu.studio.data.Library.RecordingKind.SINGLE, 1)
    }

    internal fun eserHazir(e: PieceEntry) {
        eserBekleniyor = false
        if (gelen == null) return
        vm.ekranaGit(Screen.Kontrol)
        eserSecildi(e, kaynak)
    }

    fun partiSecildi(hat: VoiceLine) {
        val e = secilenEser ?: return
        val ses = gelen ?: return
        vm.library.setLastLine(e.id, hat.id)
        asama = Asama.YOK
        calistir(e, hat.id, kaynak, ses, null)
    }

    private fun calistir(e: PieceEntry, parti: String, k: KaynakTuru, ses: File, baslangic: Int?) {
        vm.kontrolIsiBaslat { ctx -> KontrolTuru.hazirla(ctx, ses, e.id, parti, k, e.title, baslangic, gelen = ses) }
    }

    // ------------------------------------------------------------ sonuç ve yer sorusu

    /** Ağır iş bitti ([AppViewModel.agirIsSonucu]): sonuç geçmişe yazılır; yer bulunamadıysa soru açılır. */
    internal suspend fun isSonucu(id: String, ac: Boolean) {
        val s = withContext(Dispatchers.IO) { KontrolTuru.sonucOku(app, id) }
        val bilgi = AgirIsler.bilgi(app, id)
        val baslik = bilgi?.optString("baslik").orEmpty()
        val gelenYol = bilgi?.optString("gelen")?.takeIf { it.isNotEmpty() }?.let(::File)
        if (s == null) {
            vm.message = app.getString(R.string.kontrol_sonuc_acilamadi)
            withContext(Dispatchers.IO) { AgirIsler.temizle(app, id) }
            return
        }
        when (val y = s.yer) {
            is YerSonucu.Bulundu -> {
                val k = withContext(Dispatchers.IO) {
                    val ses = File(AgirIsler.klasor(app, id), "girdi-0")
                    depo.kaydet(s.eserId, baslik, s, ses).also { gelenYol?.delete(); AgirIsler.temizle(app, id) }
                }
                gecmisiYenile()
                gecmis = listOf(k) + gecmis.filter { it.id != k.id }
                if (ac) ac(k) else vm.message = app.getString(R.string.kontrol_bitti_ileti, y.olcuBas, y.olcuSon, s.hatalar.size)
            }
            is YerSonucu.Bulunamadi -> {
                val ses = withContext(Dispatchers.IO) {
                    val f = gelenYol?.takeIf { it.isFile } ?: File(AgirIsler.klasor(app, id), "girdi-0").copyTo(depo.gelenDosya(), overwrite = true)
                    val olcuSayisi = runCatching { vm.library.calinacak(s.eserId).first.measures.size }.getOrDefault(0)
                    AgirIsler.temizle(app, id)
                    f to olcuSayisi
                }
                soru = Soru(s.eserId, baslik, s.parti, s.kaynak, ses.first, ses.second)
                vm.ekranaGit(Screen.Kontrol)
            }
        }
    }

    /** "Başlangıç ölçüsünü seç" yanıtı: aynı kayıt, bu ölçüden başlayarak yeniden çalışır. */
    fun soruYanit(olcu: Int) {
        val q = soru ?: return
        if (olcu !in 1..q.olcuSayisi.coerceAtLeast(1)) return
        soru = null
        val e = vm.entries.firstOrNull { it.id == q.eserId } ?: vm.library.entries().firstOrNull { it.id == q.eserId } ?: run { q.ses.delete(); return }
        calistir(e, q.parti, q.kaynak, q.ses, olcu)
    }

    fun soruVazgec() { soru?.ses?.delete(); soru = null }

    fun ac(k: KontrolDeposu.Kayit) {
        scope.launch {
            val score: Score? = withContext(Dispatchers.IO) { runCatching { vm.library.calinacak(k.eserId).first }.getOrNull() }
            val hat = score?.lines?.firstOrNull { it.id == k.sonuc.parti } ?: score?.lines?.firstOrNull { it.name == k.sonuc.parti }
            val satirlar = KontrolMetni.satirlar(app, k.sonuc, hat?.notes)
            acik = Acik(k, hat?.name ?: k.sonuc.parti, hat?.notes, satirlar, KontrolMetni.ozet(app, k.sonuc))
            ab = null
            vm.ekranaGit(Screen.KontrolSonuc)
        }
    }

    // ------------------------------------------------------------ silme (X1: onay + Geri al)

    fun sil(k: KontrolDeposu.Kayit) {
        sesiDurdur()
        val islem = depo.copeTasi(k) ?: return
        gecmis = gecmis.filter { it.id != k.id }
        if (acik?.kayit?.id == k.id) { acik = null; vm.ekranaGit(Screen.Kontrol) }
        vm.kontrolSilindi(islem)
    }

    internal fun silmeyiGeriAl(i: KontrolDeposu.CopIslemi) { depo.geriAl(i); gecmisiYenile() }

    // ------------------------------------------------------------ A/B dinleme

    private var oturum: KontrolDinleyici.Oturum? = null
    private var sesOnbellek: Pair<String, FloatArray>? = null

    /** Doğrusu (sentez), 300 ms ara, sonra kayıttan o dilim. */
    internal fun abDinle(satir: HataSatiri) {
        val a = acik ?: return
        oturum?.durdur()
        ab = Ab(satir, AbFaz.HAZIRLANIYOR, true)
        scope.launch {
            val parca = try {
                withContext(Dispatchers.Default) {
                    val notalar = dogruNotalar(a, satir)
                    val aralik = satir.kayitAraligi
                    val kayit = if (aralik != null) kayitSesi(a.kayit) else null
                    KontrolDinleyici.hazirla(notalar, kayit, AudioDecoder.TARGET_RATE, aralik)
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                ab = Ab(satir, AbFaz.OLMADI, false); vm.message = app.getString(R.string.kontrol_ab_olmadi); return@launch
            }
            val kayitVar = parca.kayitBasi >= 0
            if (!kayitVar) vm.message = app.getString(R.string.kontrol_ab_kayit_yok)
            oturum = KontrolDinleyici.cal(parca) { faz ->
                ab = Ab(satir, when (faz) { 1 -> AbFaz.DOGRUSU; 2 -> AbFaz.SENIN; else -> AbFaz.BITTI }, kayitVar)
            }
        }
    }

    /** Doğru notalar: parti notaları varsa onlardan, yoksa sonuçtaki yazılı perdelerden (süre kayıttan). */
    private fun dogruNotalar(a: Acik, s: HataSatiri): List<Note> {
        val idx = s.hata?.notaIndeksleri?.takeIf { it.isNotEmpty() } ?: listOf(s.notaIndeksi)
        a.hatNotalari?.let { n -> return idx.mapNotNull { n.getOrNull(it) }.ifEmpty { listOfNotNull(n.firstOrNull()) } }
        var t = 0.0
        return idx.mapNotNull { i -> a.kayit.sonuc.notalar.firstOrNull { it.notaIndeksi == i } }.map { n ->
            val d = if (n.kayitBasSn != null && n.kayitSonSn != null) (n.kayitSonSn!! - n.kayitBasSn!!).coerceAtLeast(0.45) else 0.6
            Note(n.yaziliMidi, t, d, n.olcu, null, n.notaIndeksi).also { t += d }
        }
    }

    private fun kayitSesi(k: KontrolDeposu.Kayit): FloatArray? {
        sesOnbellek?.takeIf { it.first == k.id }?.let { return it.second }
        val f = k.ses ?: return null
        return runCatching { AudioDecoder.decode(app, Uri.fromFile(f)) }.getOrNull()?.also { sesOnbellek = k.id to it }
    }

    fun sesiDurdur() { oturum?.durdur(); oturum = null; ab = null }

    // ------------------------------------------------------------ "Şimdi kaydet"

    private var kaydedici: KontrolKaydedici? = null
    private var kayitDosyasi: File? = null

    fun mikrofonIzniVar(): Boolean = ContextCompat.checkSelfPermission(app, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** Kullanıcı başlatır (R-4). Önde olmayan uygulamada bildirim servisi kurulamaz; kayıt yine uygulama açıkken sürer. */
    fun kayitBaslat() {
        if (kaydediyor) return
        if (!mikrofonIzniVar()) { vm.message = app.getString(R.string.mikrofon_izni_ayarlar); return }
        val f = depo.gelenDosya("wav")
        val k = KontrolKaydedici(f)
        if (!k.baslat()) { vm.message = app.getString(R.string.kontrol_kayit_acilamadi); f.delete(); return }
        kaydedici = k; kayitDosyasi = f; kaydediyor = true; kayitSuresiSn = 0
        KayitServisi.baslat(app, app.getString(R.string.kontrol_kayit_bildirim))
        KayitServisi.durdurIstegi = { kayitBitir() }
        KayitServisi.gorevKaldirildi = { kayitBitir() }
        scope.launch { while (kaydediyor) { kayitSuresiSn = kaydedici?.sureSn?.toInt() ?: 0; delay(500) } }
    }

    fun kayitBitir() {
        val k = kaydedici ?: return
        val f = kayitDosyasi
        kaydedici = null; kayitDosyasi = null; kaydediyor = false
        KayitServisi.durdurIstegi = null; KayitServisi.gorevKaldirildi = null
        KayitServisi.bitir(app)
        val sn = k.bitir()
        if (f == null) return
        if (sn < 2.0) { f.delete(); vm.message = app.getString(R.string.kontrol_kayit_kisa); return }
        gelenHazir(f)
    }

    // ------------------------------------------------------------ "Bu sonuç yanlış" (X0 hata paketi)

    /** Kontrol sonucu, uygulama ve cihaz bilgisiyle bir zip olur; ses yalnız "ham kaydı ekle" işaretliyse girer. Paylaşım sayfası açılır. */
    internal fun hataPaketiPaylas(not: String, kayitEkle: Boolean) {
        val a = acik ?: return
        scope.launch {
            try {
                val f = withContext(Dispatchers.Default) { hataPaketiKur(a, not, kayitEkle) }
                vm.share = ShareRequest(f, "application/zip", app.getString(R.string.hata_paylasim_metni, a.kayit.baslik.ifEmpty { a.partiAdi }))
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                vm.message = app.getString(R.string.paylasma_acilamadi)
            }
        }
    }

    internal fun hataPaketiKur(a: Acik, not: String, kayitEkle: Boolean, simdi: Date = Date()): File {
        val (surumAdi, surumKodu) = com.notauyumu.studio.data.SorunRaporu.surum(app)
        val tarih = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).format(simdi)
        val s = a.kayit.sonuc
        val y = s.yer as? YerSonucu.Bulundu
        val ses = a.kayit.ses?.takeIf { kayitEkle && it.isFile }
        val bilgi = HataBilgisi(
            uygulamaSurumu = surumAdi, uygulamaKodu = surumKodu, platform = "android",
            cihaz = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})",
            tarih = tarih, eserBaslik = a.kayit.baslik, eserId = s.eserId, lineId = s.parti, partiAdi = a.partiAdi,
            ilkOlcu = y?.olcuBas ?: 0, sonOlcu = y?.olcuSon ?: 0, ilkOlcuEtiketi = null, sonOlcuEtiketi = null,
            ayarlar = linkedMapOf("ekran" to "kontrol", "kaynak" to s.kaynak.name, "sonucSurumu" to s.surum),
            not = not.takeIf { it.isNotBlank() }, onay = kayitEkle, hamKayitVar = ses != null,
        )
        val klasor = File(app.cacheDir, "paylas").apply { mkdirs() }
        klasor.listFiles { x -> x.name.startsWith("nota-uyumu-hata-") }?.forEach { it.delete() }
        val hedef = File(klasor, com.notauyumu.core.hata.HataPaketi.dosyaAdi(tarih))
        ZipOutputStream(hedef.outputStream().buffered()).use { z ->
            fun yaz(ad: String, b: ByteArray) { z.putNextEntry(ZipEntry(ad)); z.write(b); z.closeEntry() }
            yaz("hata.json", bilgi.json().toByteArray())
            yaz("kontrol-sonuc.json", s.json().toByteArray())
            ses?.let { yaz("kayit." + it.extension.ifEmpty { "ses" }, it.readBytes()) }
        }
        return hedef
    }

    companion object { private const val ONAY = "ses_onayi" }
}
