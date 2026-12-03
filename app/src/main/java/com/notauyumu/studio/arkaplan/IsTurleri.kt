package com.notauyumu.studio.arkaplan

import android.content.Context
import android.net.Uri
import com.notauyumu.core.Note
import com.notauyumu.core.PitchSample
import com.notauyumu.core.ScoreFormatException
import com.notauyumu.core.SoyleSonrasiOlcum
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.X2Ayar
import com.notauyumu.core.X2Ayarlari
import com.notauyumu.core.ZamanliSes
import com.notauyumu.core.omr.OmrPipeline
import com.notauyumu.core.paket.KoroPaketi
import com.notauyumu.core.paket.PaketManifest
import com.notauyumu.core.siniflandirici.SesTuruSiniflandirici
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.studio.R
import com.notauyumu.studio.audio.PracticeEngine
import com.notauyumu.studio.data.BellekIzci
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.PageLoader
import com.notauyumu.studio.data.SiniflandiriciVarligi
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream

/**
 * EK2 E4: ağır iş türleri (K-044). Her tür bir adım listesi ve adım işlevidir; kuyruk, kontrol noktası, ön plan ve
 * bitiş bildirimi [AgirIsler]'den gelir. Ara çıktılar kayıpsız ikili biçimde ([IsKodlari]) yazılır: kesilip yeniden
 * koşan iş, kesintisiz koşuyla bayt bayt aynı sonucu verir.
 */

/** Kayıpsız ikili ara çıktılar (ses, Basic Pitch etkinliği, ölçümler, notalar). */
internal object IsKodlari {
    private fun girdi(f: File) = DataInputStream(BufferedInputStream(FileInputStream(f), 1 shl 16))

    fun sesYaz(o: DataOutputStream, a: FloatArray) { o.writeInt(a.size); for (v in a) o.writeFloat(v) }
    fun sesOku(f: File): FloatArray = girdi(f).use { i -> FloatArray(i.readInt()) { i.readFloat() } }

    private fun satirlarYaz(o: DataOutputStream, a: Array<FloatArray>) { o.writeInt(a.size); for (r in a) { o.writeInt(r.size); for (v in r) o.writeFloat(v) } }
    private fun satirlarOku(i: DataInputStream): Array<FloatArray> = Array(i.readInt()) { FloatArray(i.readInt()) { i.readFloat() } }

    fun actYaz(o: DataOutputStream, a: BasicPitch.Activations) { o.writeInt(a.nFrames); satirlarYaz(o, a.note); satirlarYaz(o, a.onset) }
    fun actOku(f: File): BasicPitch.Activations = girdi(f).use { i -> val n = i.readInt(); BasicPitch.Activations(n, satirlarOku(i), satirlarOku(i)) }

    /**
     * Kare durumu bir baytta: 1 güvenilir, 0 güvenilmez, 2 kapı kapattı (EK3 X2; güvenilmez). Kapısız ölçümlerde baytlar
     * eskisiyle (writeBoolean) aynı; eski sürümün yazdığı dosya aynen okunur.
     */
    fun karelerYaz(o: DataOutputStream, k: List<PitchSample>) {
        o.writeInt(k.size)
        for (p in k) {
            o.writeDouble(p.timeSec); o.writeBoolean(p.midi != null); o.writeDouble(p.midi ?: 0.0)
            o.writeByte(if (p.guvenilir) 1 else if (p.kapandi) 2 else 0)
        }
    }
    fun karelerOku(f: File): List<PitchSample> = girdi(f).use { i ->
        List(i.readInt()) {
            val t = i.readDouble(); val var_ = i.readBoolean(); val m = i.readDouble(); val d = i.readByte().toInt()
            PitchSample(t, if (var_) m else null, guvenilir = d == 1, kapandi = d == 2)
        }
    }

    fun zsesYaz(o: DataOutputStream, z: ZamanliSes) {
        val s = z.tumu(); val (ci, ct) = z.capalar()
        o.writeInt(z.sr); o.writeInt(s.size); for (v in s) o.writeShort(v.toInt())
        o.writeInt(ci.size); for (k in ci.indices) { o.writeInt(ci[k]); o.writeDouble(ct[k]) }
    }
    fun zsesOku(f: File): ZamanliSes = girdi(f).use { i ->
        val sr = i.readInt(); val s = ShortArray(i.readInt()) { i.readShort() }
        val n = i.readInt(); val ci = IntArray(n); val ct = DoubleArray(n)
        for (k in 0 until n) { ci[k] = i.readInt(); ct[k] = i.readDouble() }
        ZamanliSes.geriKur(sr, s, ci, ct)
    }

    fun notalarYaz(o: DataOutputStream, n: List<Note>) {
        o.writeInt(n.size)
        for (x in n) {
            o.writeInt(x.midi); o.writeDouble(x.startSec); o.writeDouble(x.durationSec); o.writeInt(x.measureIndex)
            o.writeBoolean(x.lyric != null); o.writeUTF(x.lyric ?: ""); o.writeInt(x.chordGroup); o.writeBoolean(x.legato)
        }
    }
    fun notalarOku(f: File): List<Note> = girdi(f).use { i ->
        List(i.readInt()) {
            val midi = i.readInt(); val bas = i.readDouble(); val sure = i.readDouble(); val olcu = i.readInt()
            val sozVar = i.readBoolean(); val soz = i.readUTF()
            Note(midi, bas, sure, olcu, if (sozVar) soz else null, i.readInt(), i.readBoolean())
        }
    }
}

/** "Çöz" adımı (kayıt → ses + Basic Pitch etkinliği): kayıttan eser, referans eşleme ve parti kaydı ortak kullanır. */
private const val COZ = "coz"
private const val COZ_PAYI = 0.92f

/**
 * Yalnız testler: modelli hesapların (Basic Pitch, nota okuma modeli) yerine geçen işlevler. Robolectric'te ONNX ve
 * ses çözücü yok; testler altyapıyı (adım, kontrol noktası, yeniden koşma) bu kancalarla gerçek sonraki adımlarla dener.
 * Uygulamada null.
 */
object IsKancalari {
    @Volatile var coz: ((Context, Uri, (Float, String) -> Unit) -> Pair<FloatArray, BasicPitch.Activations>)? = null
    @Volatile var omrOku: ((AgirIsler.Baglam, PorteOnbellegi) -> Library.OkumaSonucu)? = null
    /** Yalnız test: Söyle sonrası ölçümün ayarı (null: ürün değeri [X2Ayar.URUN]). */
    @Volatile var x2Ayar: X2Ayarlari? = null
}

private fun cozAdimi(b: AgirIsler.Baglam) {
    val ilerle: (Float, String) -> Unit = { f, l -> b.ilerle(f / COZ_PAYI, l) }
    val uri = Uri.fromFile(b.girdi())
    val (audio, act) = IsKancalari.coz?.invoke(b.ctx, uri, ilerle) ?: Library(b.ctx).kayitCoz(uri, ilerle)
    b.yazAkis("ses.f32") { IsKodlari.sesYaz(it, audio) }
    b.yazAkis("act.bin") { IsKodlari.actYaz(it, act) }
}

private fun cozCiktisi(b: AgirIsler.Baglam): Pair<FloatArray, BasicPitch.Activations> =
    IsKodlari.sesOku(b.dosya("ses.f32")) to IsKodlari.actOku(b.dosya("act.bin"))

/** Çözümlemeden sonraki adımın ilerlemesi (kitaplık 0,92..1 aralığında bildirir). */
private fun sonrakiPay(b: AgirIsler.Baglam): (Float, String) -> Unit = { f, l -> b.ilerle((f - COZ_PAYI) / (1f - COZ_PAYI), l) }

/** Nota okuma (PDF ya da fotoğraflar). Adımlar: "oku" (sayfa sayfa, porte başına kontrol noktası), "tempo". */
object OmrTuru : AgirIsler.Tur {
    override val ad = AgirIsler.ETIKET_OMR
    override val suruyorMetni = R.string.agir_is_suruyor
    override val bittiMetni = R.string.agir_is_bitti
    override val olmadiMetni = R.string.agir_is_olmadi
    override fun adimlar(b: AgirIsler.Baglam) = listOf("oku", "tempo")
    override fun agirlik(adim: String) = if (adim == "oku") 1f else 0f

    override fun adim(b: AgirIsler.Baglam, adim: String) {
        val ctx = b.ctx
        val pdf = b.bilgi.optBoolean("pdf")
        when (adim) {
            "oku" -> {
                val girdiler = (0 until b.bilgi.optInt("girdi")).map { Uri.fromFile(b.girdi(it)) }
                val onbellek = PorteOnbellegi(b.dosya("porte"), b.calisma)
                IsKancalari.omrOku?.let { k ->
                    val r = k(b, onbellek)
                    b.yaz("oku.json", JSONObject().put("eser", r.entry.id).put("okunan", r.okunanSayfa).put("toplam", r.toplamSayfa).toString())
                    return
                }
                b.ilerle(0f, ctx.getString(if (pdf) R.string.asama_pdf_sayfalari else R.string.asama_fotograf_aciliyor, 1))
                val kaynak = if (pdf) PageLoader.pdfKaynagi(ctx, girdiler.first()) else PageLoader.fotografKaynagi(ctx, girdiler)
                val r = kaynak.use { k ->
                    BellekIzci(ctx).baslat().use { izci ->
                        Library(ctx).importScanned(b.bilgi.getString("baslik"), k.sayi, k::sayfa, izci::durmali,
                            sabitId = b.id, porteOkuyucu = onbellek::oku, progress = b::ilerle)
                    }
                }
                b.yaz("oku.json", JSONObject().put("eser", r.entry.id).put("okunan", r.okunanSayfa).put("toplam", r.toplamSayfa).toString())
            }
            "tempo" -> {
                val eser = JSONObject(b.oku("oku.json")).getString("eser")
                val tempo = if (pdf) pdfTempo(b.girdi(0))?.also { Library(ctx).setBaseTempo(eser, it) } else null
                b.yaz("tempo.json", JSONObject().apply { tempo?.let { put("tempo", it) } }.toString())
            }
        }
    }

    override fun sonuc(b: AgirIsler.Baglam): AgirIsler.Son.Tamam {
        val o = JSONObject(b.oku("oku.json"))
        val t = JSONObject(b.oku("tempo.json")).optDouble("tempo").takeIf { !it.isNaN() }
        return AgirIsler.Son.Tamam(o.getString("eser"), o.getInt("okunan"), o.getInt("toplam"), t)
    }

    override fun hata(b: AgirIsler.Baglam, e: Throwable): AgirIsler.Son.Hata? =
        if (e is OmrPipeline.Durduruldu) AgirIsler.Son.Hata("bellek_baslayamadi", null) else null

    override fun hataIletisi(ctx: Context, e: Throwable): String = ctx.getString(R.string.nota_okunamadi, e.message ?: e.javaClass.simpleName)

    /** PDF'in metin katmanındaki tempo işareti (taranmış PDF'te yok). En çok 64 MB okunur. */
    private fun pdfTempo(dosya: File): Double? = runCatching {
        if (dosya.length() > 64L shl 20) return null
        com.notauyumu.core.PdfTempo.oku(dosya.readBytes())?.bpm
    }.getOrNull()
}

/** Kayıttan eser (tek parti ya da tutti). Adımlar: "coz", "ayir" (partilere ayırma ve eseri yazma). */
object KayitTuru : AgirIsler.Tur {
    override val ad = "kayit"
    override val suruyorMetni = R.string.is_kayit_suruyor
    override val bittiMetni = R.string.is_kayit_bitti
    override val olmadiMetni = R.string.is_kayit_olmadi
    override fun adimlar(b: AgirIsler.Baglam) = listOf(COZ, "ayir")
    override fun agirlik(adim: String) = if (adim == COZ) COZ_PAYI else 1f - COZ_PAYI

    fun hazirla(ctx: Context, uri: Uri, baslik: String, kind: Library.RecordingKind, voices: Int): String =
        AgirIsler.hazirla(ctx, ad, baslik, listOf(uri), JSONObject().put("kind", kind.name).put("voices", voices))

    override fun adim(b: AgirIsler.Baglam, adim: String) {
        when (adim) {
            COZ -> cozAdimi(b)
            "ayir" -> {
                val (audio, act) = cozCiktisi(b)
                val e = Library(b.ctx).importRecordingKur(audio, act, Library.RecordingKind.valueOf(b.bilgi.getString("kind")), b.bilgi.optInt("voices"),
                    b.bilgi.getString("baslik"), sabitId = b.id, progress = sonrakiPay(b))
                b.yaz("ayir.json", JSONObject().put("eser", e.id).toString())
            }
        }
    }

    override fun sonuc(b: AgirIsler.Baglam) = AgirIsler.Son.Tamam(JSONObject(b.oku("ayir.json")).getString("eser"))
    override fun hataIletisi(ctx: Context, e: Throwable): String = ctx.getString(R.string.kayit_cozumlenemedi, e.message ?: e.javaClass.simpleName)
}

/**
 * Açık nota için referans kaydı eşleme (kayıt özeti). Adımlar: "coz", "esle". Eşlemenin özeti (nota kaydın zamanına
 * taşınmış) büyük bir nesnedir; bu süreçte [AgirIsler.bellekSonuclari]'nda durur. Süreç özet gösterilmeden ölürse özet
 * diskteki çözümlemeden bir kez yeniden kurulur ([taslak]; `adimlar.log`a "esle-yeniden" yazılır).
 */
object EsleTuru : AgirIsler.Tur {
    override val ad = "esle"
    override val suruyorMetni = R.string.is_esle_suruyor
    override val bittiMetni = R.string.is_esle_bitti
    override val olmadiMetni = R.string.is_esle_olmadi
    override fun adimlar(b: AgirIsler.Baglam) = listOf(COZ, "esle")
    override fun agirlik(adim: String) = if (adim == COZ) COZ_PAYI else 1f - COZ_PAYI

    fun hazirla(ctx: Context, uri: Uri, eserId: String, baslik: String, oncekiIs: String? = null): String =
        AgirIsler.hazirla(ctx, ad, baslik, listOf(uri), JSONObject().put("eser", eserId), oncekiIs = oncekiIs, ortakAdimlar = listOf(COZ))

    override fun adim(b: AgirIsler.Baglam, adim: String) {
        when (adim) {
            COZ -> cozAdimi(b)
            "esle" -> {
                val (audio, act) = cozCiktisi(b)
                val t = Library(b.ctx).analyzeRecordingKur(b.bilgi.getString("eser"), audio, act, sonrakiPay(b))
                AgirIsler.bellekSonuclari[b.id] = t
                b.yaz("esle.json", JSONObject().put("metin", t.metin).toString())
            }
        }
    }

    override fun sonuc(b: AgirIsler.Baglam) =
        AgirIsler.Son.Tamam(b.bilgi.getString("eser"), ek = mapOf("metin" to JSONObject(b.oku("esle.json")).getString("metin")))

    /** Bitmiş işin kayıt taslağı (özet penceresi için). */
    fun taslak(ctx: Context, id: String): Library.KayitTaslagi? {
        (AgirIsler.bellekSonuclari[id] as? Library.KayitTaslagi)?.let { return it }
        val d = AgirIsler.klasor(ctx, id)
        val eser = AgirIsler.bilgi(ctx, id)?.optString("eser") ?: return null
        return runCatching {
            Library(ctx).analyzeRecordingKur(eser, IsKodlari.sesOku(File(d, "ses.f32")), IsKodlari.actOku(File(d, "act.bin"))) { _, _ -> }
        }.getOrNull()?.also { runCatching { File(d, "adimlar.log").appendText("0 esle-yeniden\n") } }
    }

    override fun hataIletisi(ctx: Context, e: Throwable): String = ctx.getString(R.string.eslestirme_yapilamadi, e.message ?: e.javaClass.simpleName)
}

/**
 * Parti kaydı ekleme. Adımlar: "coz", "esle" (parti bulma, ortak zamana oturtma, kayıt dosyasının yazılması). Parti
 * kesinleşmezse sonuç bir sorudur ([soru]); cevap, çözümlemeyi yeniden yapmayan yeni bir iştir ([hazirla] `oncekiIs`).
 */
object PartiTuru : AgirIsler.Tur {
    override val ad = "parti"
    override val suruyorMetni = R.string.is_parti_suruyor
    override val bittiMetni = R.string.is_parti_bitti
    override val olmadiMetni = R.string.is_parti_olmadi
    override fun adimlar(b: AgirIsler.Baglam) = listOf(COZ, "esle")
    override fun agirlik(adim: String) = if (adim == COZ) COZ_PAYI else 1f - COZ_PAYI

    /** [ilkKayit] burada bir kez belirlenir (adım yeniden koşsa da aynı yol). */
    fun hazirla(ctx: Context, uri: Uri, eserId: String, baslik: String, lineId: String?, kaliteUyarisi: Boolean, ilkKayit: Boolean, oncekiIs: String? = null): String =
        AgirIsler.hazirla(ctx, ad, baslik, listOf(uri), JSONObject().put("eser", eserId).put("parti", lineId ?: "").put("kalite", kaliteUyarisi).put("ilk", ilkKayit),
            oncekiIs = oncekiIs, ortakAdimlar = listOf(COZ))

    override fun adim(b: AgirIsler.Baglam, adim: String) {
        when (adim) {
            COZ -> cozAdimi(b)
            "esle" -> {
                val (audio, act) = cozCiktisi(b)
                val o = JSONObject()
                try {
                    val (parti, metin) = Library(b.ctx).addPartRecordingKur(b.bilgi.getString("eser"), Uri.fromFile(b.girdi()), audio, act,
                        b.bilgi.optString("parti").ifEmpty { null }, b.bilgi.optBoolean("kalite"), b.bilgi.optBoolean("ilk"), sonrakiPay(b))
                    o.put("parti", parti).put("metin", metin)
                } catch (s: Library.PartiKaydiSorusu) {
                    o.put("soru", JSONObject().put("tur", "parti").put("parti", s.parti ?: "").put("partiAdi", s.partiAdi ?: "").put("yuzde", s.yuzde ?: -1)
                        .put("adaylar", ciftler(s.adaylar)).put("diger", JSONArray(s.diger)).put("zayif", s.kanitZayif).toString())
                } catch (s: Library.AltPartiSorusu) {
                    o.put("soru", JSONObject().put("tur", "alt").put("grup", s.grupAdi).put("hatlar", ciftler(s.hatlar)).put("oneri", s.oneri ?: "")
                        .put("benzerlik", s.benzerlik ?: -1).toString())
                }
                b.yaz("esle.json", o.toString())
            }
        }
    }

    private fun ciftler(l: List<Pair<String, String>>) = JSONArray(l.map { JSONArray(listOf(it.first, it.second)) })
    private fun ciftler(a: JSONArray) = (0 until a.length()).map { a.getJSONArray(it).let { p -> p.getString(0) to p.getString(1) } }

    override fun sonuc(b: AgirIsler.Baglam): AgirIsler.Son.Tamam {
        val o = JSONObject(b.oku("esle.json"))
        val ek = o.keys().asSequence().associateWith { o.getString(it) }
        return AgirIsler.Son.Tamam(b.bilgi.getString("eser"), ek = ek)
    }

    /** Sonuç bir soruysa onu kurar (kayıt adresi iş klasöründeki kopyadır; soru kapanana kadar klasör durur). */
    fun soru(ctx: Context, id: String, son: AgirIsler.Son.Tamam): Exception? {
        val s = son.ek["soru"]?.let(::JSONObject) ?: return null
        val uri = Uri.fromFile(File(AgirIsler.klasor(ctx, id), "girdi-0"))
        return if (s.getString("tur") == "alt") Library.AltPartiSorusu(uri, s.getString("grup"), ciftler(s.getJSONArray("hatlar")),
            s.optString("oneri").ifEmpty { null }, s.optInt("benzerlik", -1).takeIf { it >= 0 })
        else Library.PartiKaydiSorusu(uri, s.optString("parti").ifEmpty { null }, s.optString("partiAdi").ifEmpty { null }, s.optInt("yuzde", -1).takeIf { it >= 0 },
            ciftler(s.getJSONArray("adaylar")), s.getJSONArray("diger").let { a -> (0 until a.length()).map { a.getString(it) } }, s.optBoolean("zayif"))
    }

    /** [uri] bir parti kaydı işinin girdisiyse o işin kimliği (soru cevabında çözümleme yeniden yapılmaz). */
    fun isKimligi(ctx: Context, uri: Uri): String? = uri.takeIf { it.scheme == "file" }?.path?.let(::File)?.parentFile
        ?.takeIf { it.parentFile == AgirIsler.kok(ctx) }?.name

    override fun hataIletisi(ctx: Context, e: Throwable): String = ctx.getString(R.string.parti_kaydi_eklenemedi, e.message ?: e.javaClass.simpleName)
}

/**
 * Söyle bittikten sonraki analiz: kayıt–nota hizalama (ölçüm, yalnız diske yazılmış kayıttan) ve oktav kararı (Basic
 * Pitch). Adımlar: kaynak diskteki parça parça kayıtsa "olcum" ve "oktav"; canlı ölçümler verildiyse yalnız "oktav".
 * Puan (Scorer) bu kontrol noktasından görünüm modelinde hesaplanır (milisaniyeler; model yok).
 * Girdiler (hedef partinin, arka plan ve öbür partilerin notaları) iş hazırlanırken kayıpsız yazılır: sonuç kitaplıktaki
 * sonraki değişikliklerden etkilenmez.
 */
object SoyleTuru : AgirIsler.Tur {
    override val ad = "soyle"
    override val suruyorMetni = R.string.is_soyle_suruyor
    override val bittiMetni = R.string.is_soyle_bitti
    override val olmadiMetni = R.string.is_soyle_olmadi

    /**
     * "olcum" (yalnız parçalı kayıt: diskteki kayıttan canlı zincirle), "x2" (EK3 X2, K-045: yalnız [X2Ayar] yeniden ölçüm
     * istiyorsa ve ses tutulduysa; kayıttan külliyat zinciriyle ölçüm: perde kaynağı ve kapı, [SoyleSonrasiOlcum.olc]),
     * "oktav" ([SoyleSonrasiOlcum.oktavla], Basic Pitch kanıtı). Ses yoksa (hoparlör yolu) "x2" yok: eski akış.
     */
    private fun x2Ayar(): X2Ayarlari = IsKancalari.x2Ayar ?: X2Ayar.URUN

    override fun adimlar(b: AgirIsler.Baglam): List<String> {
        val parcali = b.dosya("parcali").isDirectory || b.bilgi.optString("kaynak") == "parcali"
        val x2 = x2Ayar().yenidenOlcer && (parcali || b.dosya("ses.bin").isFile)
        return listOfNotNull("olcum".takeIf { parcali }, "x2".takeIf { x2 }, "oktav")
    }

    private fun girdiler(o: YarimOturum, hedef: List<Note>, arka: List<Note>, obur: List<Note>): (File) -> Unit = { d ->
        AgirIsler.yazAtomikAkis(File(d, "hedef.bin")) { IsKodlari.notalarYaz(it, hedef) }
        AgirIsler.yazAtomikAkis(File(d, "arka.bin")) { IsKodlari.notalarYaz(it, arka) }
        AgirIsler.yazAtomikAkis(File(d, "obur.bin")) { IsKodlari.notalarYaz(it, obur) }
        AgirIsler.yazAtomik(File(d, "oturum.json"), o.json())
    }

    /** Canlı oturum bitti: ölçümler ve (hedefli söylemede) mikrofon sesi işe yazılır. */
    fun hazirlaCanli(ctx: Context, o: YarimOturum, hedef: List<Note>, arka: List<Note>, obur: List<Note>, kareler: List<PitchSample>, ses: ZamanliSes?): String =
        AgirIsler.hazirla(ctx, ad, "${o.eserAdi}, ${o.partiAdi}", emptyList(), JSONObject().put("kaynak", "canli")) { d ->
            girdiler(o, hedef, arka, obur)(d)
            AgirIsler.yazAtomikAkis(File(d, "kareler.bin")) { IsKodlari.karelerYaz(it, kareler) }
            ses?.let { z -> AgirIsler.yazAtomikAkis(File(d, "ses.bin")) { IsKodlari.zsesYaz(it, z) } }
        }

    /** Diske parça parça yazılmış kayıt (yarım kalan çalışma): klasör işe taşınır. */
    fun hazirlaParcali(ctx: Context, kayit: File, o: YarimOturum, hedef: List<Note>, arka: List<Note>, obur: List<Note>): String =
        AgirIsler.hazirla(ctx, ad, "${o.eserAdi}, ${o.partiAdi}", emptyList(), JSONObject().put("kaynak", "parcali")) { d ->
            girdiler(o, hedef, arka, obur)(d)
            val hedefK = File(d, "parcali")
            if (!kayit.renameTo(hedefK)) { kayit.copyRecursively(hedefK, overwrite = true); kayit.deleteRecursively() }
        }

    private fun hedefParti(b: AgirIsler.Baglam, o: YarimOturum) = VoiceLine(o.lineId, o.partiAdi, o.partiAdi, IsKodlari.notalarOku(b.dosya("hedef.bin")))

    override fun adim(b: AgirIsler.Baglam, adim: String) {
        val o = YarimOturum.coz(b.oku("oturum.json")) ?: throw ScoreFormatException("")
        when (adim) {
            "olcum" -> {
                val k = ParcaliKayit.oku(b.dosya("parcali")) ?: throw ScoreFormatException("")
                b.ilerle(0f, b.ctx.getString(R.string.asama_basliyor))
                val hedefli = com.notauyumu.core.HedefliAkis(PracticeEngine.ANALYSIS_RATE, hedefParti(b, o), IsKodlari.notalarOku(b.dosya("arka.bin")))
                val olc = KayitYenidenOlcer.olc(k, hedefli)
                b.yazAkis("kareler.bin") { IsKodlari.karelerYaz(it, olc.olcumler) }
                b.yazAkis("ses.bin") { IsKodlari.zsesYaz(it, olc.ses) }
            }
            "x2" -> {
                // EK3 X2 (K-045): kayıttan, külliyat ölçümüyle aynı zincir (Android ve web aynı ortak kod). Girdi (ses.bin,
                // hedef/arka notalar) iş kurulurken sabit; çıktı atomik yazılır: yarım kalırsa adım aynı baytlarla yeniden yapılır.
                val ses = IsKodlari.zsesOku(b.dosya("ses.bin"))
                b.ilerle(0f, b.ctx.getString(R.string.asama_basliyor))
                val bas = System.nanoTime()
                val ayar = x2Ayar()
                // Sınıflandırıcı ağırlığı (≈3,9 MB) yalnız kapı açıkken ve yalnız bu adımın süresince bellekte
                val sinif = if (ayar.kapiAcik) runCatching { SesTuruSiniflandirici(SiniflandiriciVarligi.agirlik(b.ctx)) }.getOrNull() else null
                val k = SoyleSonrasiOlcum.olc(ses, hedefParti(b, o), IsKodlari.notalarOku(b.dosya("arka.bin")), sinif, ayar)
                b.yazAkis("kareler-x2.bin") { IsKodlari.karelerYaz(it, k) }
                b.yaz("x2.json", JSONObject().put("ozet", "x2_kaynak=%s x2_kapi=%s x2_ms=%d".format(java.util.Locale.ROOT, ayar.perdeKaynagi.name,
                    if (!ayar.kapiAcik) "kapali" else if (sinif == null) "yuklenemedi" else ayar.kapiKurali.name.lowercase(),
                    (System.nanoTime() - bas) / 1_000_000)).toString())
            }
            "oktav" -> {
                // "x2" adımı koştuysa onun ölçümleri, yoksa canlı (ya da "olcum") ölçümleri
                val kareler = IsKodlari.karelerOku(b.dosya(if (b.dosya("kareler-x2.bin").isFile) "kareler-x2.bin" else "kareler.bin"))
                val ses = b.dosya("ses.bin").takeIf { it.isFile }?.let(IsKodlari::zsesOku)
                b.ilerle(0f, b.ctx.getString(R.string.asama_basliyor))
                val (duz, ozet) = SoyleAnalizi.oktavKarari(b.ctx, hedefParti(b, o), IsKodlari.notalarOku(b.dosya("obur.bin")), ses, kareler)
                b.yazAkis("oktavli.bin") { IsKodlari.karelerYaz(it, duz) }
                b.yaz("oktav.json", JSONObject().put("ozet", ozet ?: "").toString())
            }
        }
    }

    override fun sonuc(b: AgirIsler.Baglam): AgirIsler.Son.Tamam {
        val o = YarimOturum.coz(b.oku("oturum.json")) ?: throw ScoreFormatException("")
        val x2 = b.dosya("x2.json").takeIf { it.isFile }?.let { JSONObject(it.readText()).optString("ozet") }
        val oktav = JSONObject(b.oku("oktav.json")).optString("ozet")
        // Sorun raporundaki özet: oktav kararı ve (koştuysa) X2 ölçümü
        return AgirIsler.Son.Tamam(o.eserId, ek = mapOf("oktav" to listOfNotNull(oktav.ifEmpty { null }, x2).joinToString(" ")))
    }

    /** Bitmiş işin oturumu ve puanlanacak ölçümleri (oktav kararı uygulanmış). */
    fun ciktilar(ctx: Context, id: String): Pair<YarimOturum, List<PitchSample>>? = runCatching {
        val d = AgirIsler.klasor(ctx, id)
        (YarimOturum.coz(File(d, "oturum.json").readText()) ?: return null) to IsKodlari.karelerOku(File(d, "oktavli.bin"))
    }.getOrNull()
}

/** Söyle sonrası analizin canlı oturumla ortak hesabı (görünüm modeli ve ağır iş aynı kodu kullanır). */
object SoyleAnalizi {
    /**
     * Görev 6 T1/T2: hedefli söylemede oktav şüphesi olan notalar Basic Pitch'le sınanır (model yüklenemezse ölçümler olduğu
     * gibi kalır). Dönen: düzeltilmiş ölçümler ve özet (sorun raporu için; yoksa null).
     */
    fun oktavKarari(ctx: Context, parti: VoiceLine, obur: List<Note>, ses: ZamanliSes?, raw: List<PitchSample>): Pair<List<PitchSample>, String?> {
        if (ses == null || ses.uzunluk == 0) return raw to null
        return runCatching {
            val bas = System.nanoTime()
            val bytes = ctx.assets.open("basic-pitch/nmp.onnx").use { it.readBytes() }
            com.notauyumu.core.transcribe.OrtBasicPitchModel(bytes).use { model ->
                val kl = com.notauyumu.core.transcribe.OktavKanitlayici(model, ses)
                // Ortak zincirin oktav adımı (web ve külliyat ölçümüyle aynı kod)
                val k = SoyleSonrasiOlcum.oktavla(raw, parti, obur, kl::kanit)
                k.kareler to "oktav_supheli=%d duzeltilen=%d basic_pitch_ms=%d toplam_ms=%d".format(java.util.Locale.ROOT,
                    k.supheli, k.duzeltilen, kl.sureNs / 1_000_000, (System.nanoTime() - bas) / 1_000_000)
            }
        }.getOrElse { raw to null }
    }
}

/**
 * Koro Paketi hazırlama. Adımlar: her eser için "eser-i" (nota, MusicXML ve ses sıkıştırma; dosyalar iş klasörüne) ve
 * "zip". Oluşturma zamanı iş hazırlanırken sabitlenir: aynı girdi aynı baytları verir.
 */
object PaketTuru : AgirIsler.Tur {
    override val ad = "paket"
    override val suruyorMetni = R.string.is_paket_suruyor
    override val bittiMetni = R.string.is_paket_bitti
    override val olmadiMetni = R.string.is_paket_olmadi

    fun hazirla(ctx: Context, ids: List<String>, baslik: String, withAudio: Boolean,
                olusturma: String = java.time.Instant.now().toString().substringBefore('.') + "Z"): String =
        AgirIsler.hazirla(ctx, ad, baslik, emptyList(), JSONObject().put("ids", JSONArray(ids)).put("ses", withAudio).put("olusturma", olusturma))

    private fun idler(b: AgirIsler.Baglam) = b.bilgi.getJSONArray("ids").let { a -> (0 until a.length()).map { a.getString(it) } }

    override fun adimlar(b: AgirIsler.Baglam) = idler(b).indices.map { "eser-$it" } + "zip"
    override fun agirlik(adim: String) = if (adim == "zip") 0.1f else 1f

    override fun adim(b: AgirIsler.Baglam, adim: String) {
        val ids = idler(b)
        if (adim == "zip") {
            val parcalar = ids.indices.mapNotNull { i ->
                val o = JSONObject(b.oku("eser-$i.json"))
                if (o.optBoolean("yok")) return@mapNotNull null
                val eser = KoroPaketi.decodeManifest(o.getString("manifest")).pieces.single()
                val yollar = listOfNotNull(eser.scorePath, eser.musicXmlPath) + eser.audio.map { it.path }
                Library.PaketParcasi(eser, yollar.associateWith { b.dosya("paket/$it").readBytes() }, o.getInt("surum"))
            }
            b.ilerle(0f, b.ctx.getString(R.string.asama_hazir))
            val cikti = b.dosya("cikti").apply { deleteRecursively() }
            val f = Library(b.ctx).paketYaz(b.bilgi.getString("baslik"), parcalar, b.bilgi.getString("olusturma"), cikti)
            b.yaz("zip.json", JSONObject().put("dosya", f.relativeTo(b.klasor).path).toString())
            return
        }
        val i = adim.removePrefix("eser-").toInt()
        val n = ids.size
        val p = Library(b.ctx).paketEseri(i, n, ids[i], b.bilgi.optBoolean("ses")) { f, l -> b.ilerle(f * n - i, l) }
        if (p == null) { b.yaz("eser-$i.json", JSONObject().put("yok", true).toString()); return }
        for ((yol, veri) in p.dosyalar) b.yazAkis("paket/$yol") { it.write(veri) }
        b.yaz("eser-$i.json", JSONObject().put("surum", p.surum).put("manifest", KoroPaketi.encodeManifest(PaketManifest("", listOf(p.eser), version = p.surum))).toString())
    }

    override fun sonuc(b: AgirIsler.Baglam) = AgirIsler.Son.Tamam(null, ek = mapOf("dosya" to JSONObject(b.oku("zip.json")).getString("dosya")))

    /** Bitmiş işin paket dosyası. */
    fun dosya(ctx: Context, id: String, son: AgirIsler.Son.Tamam): File? = son.ek["dosya"]?.let { File(AgirIsler.klasor(ctx, id), it) }?.takeIf { it.isFile }

    override fun hataIletisi(ctx: Context, e: Throwable): String = ctx.getString(R.string.paket_hazirlanamadi, e.message ?: e.javaClass.simpleName)
}

/**
 * EK3 X3 (c): notada olmayan bölünme. Alt partinin saklı kaydından notalar çıkarılır ve portenin ritmine hizalanır
 * ([com.notauyumu.core.align.KayittanAltPartiCikarma]). Adımlar: "coz" (Basic Pitch, saklı parti kaydından), "cikar"
 * (öneri). Eser değişmez: sonuç bir öneridir ([oneri]); hazırlayan porte görünümünde farkları görüp kabul eder.
 */
object AltKayitTuru : AgirIsler.Tur {
    override val ad = "altkayit"
    override val suruyorMetni = R.string.is_altkayit_suruyor
    override val bittiMetni = R.string.is_altkayit_bitti
    override val olmadiMetni = R.string.is_altkayit_olmadi
    override fun adimlar(b: AgirIsler.Baglam) = listOf(COZ, "cikar")
    override fun agirlik(adim: String) = if (adim == COZ) COZ_PAYI else 1f - COZ_PAYI

    fun hazirla(ctx: Context, eserId: String, lineId: String, baslik: String): String =
        AgirIsler.hazirla(ctx, ad, baslik, emptyList(), JSONObject().put("eser", eserId).put("parti", lineId))

    override fun adim(b: AgirIsler.Baglam, adim: String) {
        val eser = b.bilgi.getString("eser"); val parti = b.bilgi.getString("parti")
        val lib = Library(b.ctx)
        when (adim) {
            COZ -> {
                val ilerle: (Float, String) -> Unit = { f, l -> b.ilerle(f / COZ_PAYI, l) }
                val kanca = IsKancalari.coz
                val act = if (kanca != null) {
                    val f = lib.altKayitDosyasi(eser, parti) ?: throw ScoreFormatException(b.ctx.getString(R.string.alt_kayit_kayit_yok))
                    kanca(b.ctx, Uri.fromFile(f), ilerle).second
                } else lib.altKayitCoz(eser, parti, ilerle)
                b.yazAkis("act.bin") { IsKodlari.actYaz(it, act) }
            }
            "cikar" -> {
                b.ilerle(0f, b.ctx.getString(R.string.asama_alt_kayit_cikariliyor))
                val o = lib.altKayittanOneri(eser, parti, IsKodlari.actOku(b.dosya("act.bin")))
                    ?: throw ScoreFormatException(b.ctx.getString(R.string.alt_kayit_eslesmedi))
                b.yazAkis("oneri.bin") { IsKodlari.notalarYaz(it, o.yeniNotalar) }
                b.yazAkis("porte.bin") { IsKodlari.notalarYaz(it, o.porte) }
                b.yaz("oneri.json", JSONObject().put("guven", JSONArray(o.notalar.map { it.guven })).put("durum", JSONArray(o.notalar.map { it.durum.name })).toString())
            }
        }
    }

    override fun sonuc(b: AgirIsler.Baglam): AgirIsler.Son.Tamam =
        AgirIsler.Son.Tamam(b.bilgi.getString("eser"), ek = mapOf("parti" to b.bilgi.getString("parti")))

    /** Bitmiş işin önerisi (iş klasöründen; eser değişmedi). */
    fun oneri(ctx: Context, id: String): com.notauyumu.core.KayittanAltParti.Oneri? = runCatching {
        val d = AgirIsler.klasor(ctx, id)
        val notalar = IsKodlari.notalarOku(File(d, "oneri.bin"))
        val j = JSONObject(File(d, "oneri.json").readText())
        val g = j.getJSONArray("guven"); val du = j.getJSONArray("durum")
        com.notauyumu.core.KayittanAltParti.Oneri(
            notalar.mapIndexed { i, n -> com.notauyumu.core.KayittanAltParti.OneriNota(n, g.getDouble(i), com.notauyumu.core.KayittanAltParti.Durum.valueOf(du.getString(i))) },
            IsKodlari.notalarOku(File(d, "porte.bin")),
        )
    }.getOrNull()

    override fun hataIletisi(ctx: Context, e: Throwable): String = ctx.getString(R.string.alt_kayit_olmadi, e.message ?: e.javaClass.simpleName)
}
