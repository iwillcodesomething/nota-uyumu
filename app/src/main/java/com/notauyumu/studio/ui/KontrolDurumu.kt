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
import com.notauyumu.core.kontrol.BolumOlcusu
import com.notauyumu.core.kontrol.GecmisKaydi
import com.notauyumu.core.kontrol.GecmisNoktasi
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolGecmisi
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

    enum class Asama { YOK, ONAY, ESER, PARTI, CALINAN }

    /** K-076: "Kaydı alırken hangi kaydı çaldın?" sorusu yanıtlanınca başlayacak analiz. */
    class Bekleyen(val eser: PieceEntry, val parti: String, val kaynak: KaynakTuru, val ses: File, val baslangic: Int?, val eserKaydiVar: Boolean)

    /** Ölçü ölçü listenin açık sonucu: kayıt, parti notaları (varsa) ve hazır metinler. */
    internal class Acik(
        val kayit: KontrolDeposu.Kayit, val partiAdi: String, val hatNotalari: List<Note>?, val satirlar: List<HataSatiri>, val ozet: KontrolOzeti,
        /** v5 F5: aynı eser ve parti için bir önceki kontrole göre bu kontrolün kapsadığı bölüm (önceki bu bölümü kapsadıysa). */
        val onceki: Onceki? = null,
        /** v5 F5: aynı eser ve parti için kontrol geçmişi, eskiden yeniye (bu kontrol dahil). */
        val zaman: List<GecmisNoktasi> = emptyList(),
    ) {
        /** K-079: satır kimlikleri tekil mi (KontrolMetni.satirlar garanti eder; değilse liste anahtarına sıra eklenir). */
        val kimlikTekil: Boolean = satirlar.map { it.kimlik }.toSet().size == satirlar.size
    }

    /** "Önce / sonra": aynı bölümde önceki kontrol ile bu kontrol. Doğru oranı null: puan yok (gri ya da eşlik). */
    internal class Onceki(val tarih: Long, val aralik: IntRange, val once: BolumOlcusu, val simdi: BolumOlcusu)

    /** "Bu bölümü çalış" ile Kontrol'e giden ya da Kontrol'den eser sayfasına giden eser, parti ve (varsa) bölüm. */
    class Hedef(val eser: PieceEntry, val parti: String, val partiAdi: String, val bolum: IntRange?)

    /** "Başlangıç ölçüsünü seç" sorusu: [ses] yanıt gelene kadar saklanır. */
    class Soru(val eserId: String, val eserBasligi: String, val parti: String, val kaynak: KaynakTuru, val ses: File, val olcuSayisi: Int, val calinan: String = KontrolTuru.CALINAN_YOK,
        /** K-076: analiz deneysel referans üstü motorla mı başlatılmıştı (yeniden çalıştırma aynı motorla). */
        val deneysel: Boolean = false)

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
    var bekleyen by mutableStateOf<Bekleyen?>(null); private set
    internal var acik by mutableStateOf<Acik?>(null); private set
    internal var ab by mutableStateOf<Ab?>(null); private set
    /** v5 F5: eser sayfasından ya da "Bu bölümü yeniden kontrol et"ten gelindi: eser ve parti seçili, gelen ses doğrudan analiz edilir. */
    var hedef by mutableStateOf<Hedef?>(null); private set
    /** v5 F5: "Bu bölümü çalış" ile eser sayfasında çalışılan bölüm (yeniden kontrol önerisi gösterilir). */
    var calisilan by mutableStateOf<Hedef?>(null); private set
    /** v5 F5: sonuç ekranında işaretlenen hatalı satırlar (satır kimlikleri, [HataSatiri.kimlik]; K-079). */
    var secim by mutableStateOf<Set<String>>(emptySet()); private set
    var kaydediyor by mutableStateOf(false); private set
    var kayitSuresiSn by mutableIntStateOf(0); private set

    val onayVar: Boolean get() = sp.getBoolean(ONAY, false)

    /**
     * K-076 Kontrol ayarı "Deneysel: referans üstüne kayıt" (kalıcı; varsayılan KAPALI). Kapalıyken akış ve motor K-076 öncesiyle
     * aynı ("Kaydı alırken hangi kaydı çaldın?" sorulmaz, çalınan kayıt motora gitmez). Açıkken soru sorulur, motor
     * [com.notauyumu.core.kontrol.KontrolAyari.deneyselRefustu] ile kurulur, sonuç "Deneysel – doğrulama sürüyor" diye işaretlenir.
     */
    var deneyselRefustu by mutableStateOf(sp.getBoolean(DENEYSEL_REFUSTU, false)); private set

    fun deneyselRefustuAyarla(acik: Boolean) { sp.edit().putBoolean(DENEYSEL_REFUSTU, acik).apply(); deneyselRefustu = acik }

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
        if (asama == Asama.ESER) hedefVarsaBaslat()
    }

    fun onayla() { sp.edit().putBoolean(ONAY, true).apply(); asama = Asama.ESER; hedefVarsaBaslat() }

    /** v5 F5: eser ve parti zaten belli (eser sayfası / bölüm çalışması): sorulmadan analiz başlar. */
    private fun hedefVarsaBaslat() {
        val h = hedef ?: return
        val ses = gelen ?: return
        secilenEser = h.eser; kaynak = KaynakTuru.NOTA
        calinanSor(h.eser, h.parti, KaynakTuru.NOTA, ses, h.bolum?.first)
    }

    /**
     * v5 F5: eser sayfasındaki "Kaydımı kontrol et" ve "Bu bölümü yeniden kontrol et": Kontrol sekmesi açılır, eser ve parti
     * seçili gelir; kullanıcı dosya seçer ya da kaydeder (mikrofon kendiliğinden açılmaz, R-4).
     */
    fun hedefeGit(e: PieceEntry, parti: String, partiAdi: String, bolum: IntRange? = null) {
        hedef = Hedef(e, parti, partiAdi, bolum)
        vm.ekranaGit(Screen.Kontrol)
    }

    fun hedefiBirak() { hedef = null }

    /** Kitaplıktaki "son kontrol" rozeti için: eser başına en yeni kayıt. */
    internal fun sonKontroller(): Map<String, KontrolDeposu.Kayit> = gecmis.groupBy { it.eserId }.mapValues { (_, l) -> l.maxByOrNull { it.tarih }!! }

    /** Onay ya da eser seçimi kapatıldı: gelen ses atılır (uygulama alanında kalmaz). */
    fun akisiIptal() {
        gelen?.delete(); gelen = null
        asama = Asama.YOK; secilenEser = null; eserBekleniyor = false; bekleyen = null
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
        calinanSor(e, hat.id, kaynak, ses, null)
    }

    /** K-076: analizden önce "Kaydı alırken hangi kaydı çaldın?" sorulur; eserin kendi kaydı varsa o önerilir. */
    private fun calinanSor(e: PieceEntry, parti: String, k: KaynakTuru, ses: File, baslangic: Int?) {
        asama = Asama.YOK
        // anahtar kapalı: K-076 öncesi akış (soru yok, doğrudan analiz)
        if (!deneyselRefustu) { calistir(e, parti, k, ses, baslangic, KontrolTuru.CALINAN_YOK, deneysel = false); return }
        scope.launch {
            val kayitVar = withContext(Dispatchers.IO) { runCatching { vm.library.calinabilirKayitVar(e.id) }.getOrDefault(false) }
            bekleyen = Bekleyen(e, parti, k, ses, baslangic, kayitVar)
            asama = Asama.CALINAN
        }
    }

    /** "Eserin kendi kaydı" ([KontrolTuru.CALINAN_ESER]) ya da "Hiçbir şey çalmadım" ([KontrolTuru.CALINAN_YOK]). */
    fun calinanSecildi(secim: String) {
        val b = bekleyen ?: return
        bekleyen = null; asama = Asama.YOK
        calistir(b.eser, b.parti, b.kaynak, b.ses, b.baslangic, secim, deneysel = true)
    }

    /** "Başka bir ses dosyası" (WhatsApp'tan, dosyalardan): uygulama alanına kopyalanır, yolu işe verilir. */
    fun calinanDosya(uri: Uri) {
        if (bekleyen == null) return
        scope.launch {
            val f = try {
                withContext(Dispatchers.IO) {
                    when (val s = IceGirisi.al(app, uri, Amac.SES_KAYDI)) {
                        is IceSonuc.Ret -> throw IceRetHatasi(s.hata, Amac.SES_KAYDI)
                        is IceSonuc.Tamam -> s.deger.let { g -> try { depo.gelenDosya(g.dosya.extension).also { g.dosya.copyTo(it, overwrite = true) } } finally { g.sil() } }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) {
                vm.iceReddet(e, Amac.SES_KAYDI); return@launch
            }
            calinanDosyaHazir(f)
        }
    }

    internal fun calinanDosyaHazir(f: File) {
        val b = bekleyen ?: run { f.delete(); return }
        bekleyen = null; asama = Asama.YOK
        calistir(b.eser, b.parti, b.kaynak, b.ses, b.baslangic, f.absolutePath, deneysel = true)
    }

    private fun calistir(e: PieceEntry, parti: String, k: KaynakTuru, ses: File, baslangic: Int?, calinan: String, deneysel: Boolean) {
        vm.kontrolIsiBaslat { ctx -> KontrolTuru.hazirla(ctx, ses, e.id, parti, k, e.title, baslangic, gelen = ses, calinan = calinan, deneysel = deneysel) }
    }

    // ------------------------------------------------------------ sonuç ve yer sorusu

    /** Ağır iş bitti ([AppViewModel.agirIsSonucu]): sonuç geçmişe yazılır; yer bulunamadıysa soru açılır. */
    internal suspend fun isSonucu(id: String, ac: Boolean) {
        val s = withContext(Dispatchers.IO) { KontrolTuru.sonucOku(app, id) }
        val bilgi = AgirIsler.bilgi(app, id)
        val baslik = bilgi?.optString("baslik").orEmpty()
        val gelenYol = bilgi?.optString("gelen")?.takeIf { it.isNotEmpty() }?.let(::File)
        val calinan = bilgi?.optString("calinan")?.takeIf { it.isNotEmpty() } ?: KontrolTuru.CALINAN_YOK
        val calinanIleti = withContext(Dispatchers.IO) { KontrolTuru.calinanIletisi(app, id) }
        val deneysel = bilgi?.optBoolean(KontrolTuru.DENEYSEL, false) == true
        if (s == null) {
            vm.message = app.getString(R.string.kontrol_sonuc_acilamadi)
            withContext(Dispatchers.IO) { AgirIsler.temizle(app, id) }
            return
        }
        when (val y = s.yer) {
            is YerSonucu.Bulundu -> {
                val k = withContext(Dispatchers.IO) {
                    val ses = File(AgirIsler.klasor(app, id), "girdi-0")
                    depo.kaydet(s.eserId, baslik, s, ses, deneysel = deneysel).also {
                        gelenYol?.delete(); AgirIsler.temizle(app, id)
                        if (calinan != KontrolTuru.CALINAN_ESER && calinan != KontrolTuru.CALINAN_YOK) File(calinan).takeIf { f -> f.parentFile == depo.gelenKlasoru() }?.delete()
                    }
                }
                gecmisiYenile()
                gecmis = listOf(k) + gecmis.filter { it.id != k.id }
                hedef = null
                if (ac) ac(k) else vm.message = app.getString(R.string.kontrol_bitti_ileti, y.olcuBas, y.olcuSon, s.hatalar.size)
                calinanIleti?.let { vm.message = if (ac) it else vm.message + "\n" + it }
            }
            is YerSonucu.Bulunamadi -> {
                val ses = withContext(Dispatchers.IO) {
                    val f = gelenYol?.takeIf { it.isFile } ?: File(AgirIsler.klasor(app, id), "girdi-0").copyTo(depo.gelenDosya(), overwrite = true)
                    val olcuSayisi = runCatching { vm.library.calinacak(s.eserId).first.measures.size }.getOrDefault(0)
                    AgirIsler.temizle(app, id)
                    f to olcuSayisi
                }
                soru = Soru(s.eserId, baslik, s.parti, s.kaynak, ses.first, ses.second, calinan.takeIf { it == KontrolTuru.CALINAN_ESER || it == KontrolTuru.CALINAN_YOK || File(it).isFile } ?: KontrolTuru.CALINAN_YOK, deneysel)
                calinanIleti?.let { vm.message = it }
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
        calistir(e, q.parti, q.kaynak, q.ses, olcu, q.calinan, q.deneysel)
    }

    fun soruVazgec() { soru?.ses?.delete(); soru = null }

    fun ac(k: KontrolDeposu.Kayit) {
        scope.launch {
            val score: Score? = withContext(Dispatchers.IO) { runCatching { vm.library.calinacak(k.eserId).first }.getOrNull() }
            val hat = score?.lines?.firstOrNull { it.id == k.sonuc.parti } ?: score?.lines?.firstOrNull { it.name == k.sonuc.parti }
            val satirlar = KontrolMetni.satirlar(app, k.sonuc, hat?.notes)
            val kayitlar = gecmis.let { g -> if (g.any { it.id == k.id }) g else g + k }.map { GecmisKaydi(it.id, it.tarih, it.sonuc) }
            acik = Acik(k, hat?.name ?: k.sonuc.parti, hat?.notes, satirlar, KontrolMetni.ozet(app, k.sonuc),
                onceki = oncekiyleKarsilastir(kayitlar, k), zaman = KontrolGecmisi.noktalar(kayitlar, k.eserId, k.sonuc.parti))
            ab = null; secim = emptySet()
            vm.ekranaGit(Screen.KontrolSonuc)
        }
    }

    /** Aynı eser ve parti için bu kontrolden hemen önceki kontrol; o bölümü kapsıyorsa önce/sonra çifti. */
    internal fun oncekiyleKarsilastir(kayitlar: List<GecmisKaydi>, k: KontrolDeposu.Kayit): Onceki? {
        val aralik = KontrolGecmisi.kapsam(k.sonuc) ?: return null
        val simdi = KontrolGecmisi.bolum(k.sonuc, aralik) ?: return null
        val once = KontrolGecmisi.ayniEser(kayitlar, k.eserId, k.sonuc.parti).lastOrNull { it.id != k.id && it.tarih < k.tarih } ?: return null
        val o = KontrolGecmisi.bolum(once.sonuc, aralik) ?: return null
        return Onceki(once.tarih, aralik, o, simdi)
    }

    // ------------------------------------------------------------ "Bu bölümü çalış"

    /** Satırın seçimi (yalnız hatalı satır); ikinci dokunuş kaldırır. */
    internal fun secimDegistir(s: HataSatiri) {
        if (s.hata == null) return
        secim = if (s.kimlik in secim) secim - s.kimlik else secim + s.kimlik
    }

    /** Seçili satırların ölçü aralığı; seçim yoksa en çok hata olan bölüm; hata yoksa null. */
    internal fun calisAraligi(a: Acik): IntRange? {
        val secili = a.satirlar.filter { it.hata != null && it.kimlik in secim }
        if (secili.isNotEmpty()) return KontrolGecmisi.secimAraligi(secili.flatMap { s -> (listOf(s.hata!!) + s.hata.ekler).flatMap { it.olcuBas..it.olcuSon.coerceAtLeast(it.olcuBas) } })
        return KontrolGecmisi.enHataliAralik(a.kayit.sonuc)
    }

    /** Eser sayfası açılır, parti ve ölçü aralığı seçilir; mevcut Dinle/Söyle ekranı o bölümle çalışır. */
    internal fun bolumuCalis(a: Acik, aralik: IntRange) {
        val e = vm.entries.firstOrNull { it.id == a.kayit.eserId } ?: run { vm.message = app.getString(R.string.eser_acilamadi); return }
        sesiDurdur()
        scope.launch {
            vm.eseriAc(e)
            val p = vm.piece ?: return@launch
            if (p.entry.id != e.id) return@launch
            val hat = p.score.lines.firstOrNull { it.id == a.kayit.sonuc.parti } ?: p.score.lines.firstOrNull { it.name == a.kayit.sonuc.parti }
            if (hat != null) vm.selectLine(hat.id)
            vm.selectRange(aralik)
            calisilan = Hedef(e, hat?.id ?: a.kayit.sonuc.parti, hat?.name ?: a.partiAdi, aralik)
        }
    }

    /** Eser sayfasında "Bu bölümü yeniden kontrol et" ya da başlığın kapatılması. */
    fun calisilaniKapat() { calisilan = null }

    fun calisilaniYenidenKontrol() {
        val c = calisilan ?: return
        calisilan = null
        hedefeGit(c.eser, c.parti, c.partiAdi, c.bolum)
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
        return idx.mapNotNull { i -> a.kayit.sonuc.notalar.firstOrNull { it.notaIndeksi == i && it.olcu >= s.olcu } ?: a.kayit.sonuc.notalar.firstOrNull { it.notaIndeksi == i } }.map { n ->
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
            ayarlar = linkedMapOf<String, Any?>("ekran" to "kontrol", "kaynak" to s.kaynak.name, "sonucSurumu" to s.surum)
                .apply { if (a.kayit.deneysel) put("deneyselRefustu", true) },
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

    companion object { private const val ONAY = "ses_onayi"; private const val DENEYSEL_REFUSTU = "deneysel_refustu" }
}
