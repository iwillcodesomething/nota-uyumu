@file:OptIn(ExperimentalJsExport::class)

package com.notauyumu.core.web

import com.notauyumu.core.ArrangementBuilder
import com.notauyumu.core.CanliNotaSayaci
import com.notauyumu.core.Grade
import com.notauyumu.core.MixSettings
import com.notauyumu.core.Pitch
import com.notauyumu.core.PitchSample
import com.notauyumu.core.PitchTracker
import com.notauyumu.core.Score
import com.notauyumu.core.Scorer
import com.notauyumu.core.ScoringSettings
import com.notauyumu.core.SynthRenderer
import com.notauyumu.core.TuningTracker
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.KoroPaketi
import com.notauyumu.core.paket.ScoreCodec
import kotlin.math.abs

/**
 * Web oynatıcının Kotlin çekirdeğine açılan kapısı. Android ile aynı nota modeli, sentezleyici, perde bulucu
 * ve puanlama kullanılır; JavaScript tarafına yalnızca metin (JSON), sayı ve Float32Array geçer.
 */
/** Çekirdek arayüz sürümü: web tarafı uyumsuz bir çekirdekle çalışmasın. */
@JsExport
fun cekirdekSurumu(): String = "1"

/** paket.json'u doğrular; normalleştirilmiş JSON döner. Geçersizse Türkçe mesajlı hata fırlatır. */
@JsExport
fun paketBilgisi(manifestJson: String): String = KoroPaketi.encodeManifest(KoroPaketi.decodeManifest(manifestJson))

/**
 * nota.json'un kısa özeti: başlık, besteci, tempo, ölçüler, partiler (id, ad, aralık, nota sayısı), süre. `olculer`
 * ve `sure` çalınma sırasındadır (form açılmış, Görev 3 A); `olcuSayisi` notada yazılı ölçü sayısıdır.
 */
@JsExport
fun notaOzeti(notaJson: String): String {
    val yazili = ScoreCodec.decode(notaJson)
    val s = yazili.formaGoreAc()
    return Json.write(linkedMapOf(
        "baslik" to s.title, "besteci" to s.composer, "tempo" to s.tempoBpm, "kayittan" to s.fromRecording,
        "sure" to s.durationSec,
        "olcuSayisi" to yazili.measures.size,
        "olculer" to s.measures.map { it.label },
        "partiler" to s.lines.map { l ->
            linkedMapOf("id" to l.id, "ad" to l.name, "aralik" to l.rangeLabel, "notaSayisi" to l.notes.size, "eslik" to l.accompaniment,
                // EK3 X3: alt parti (grup, 1/2) ve "Partin ne?" kodu (S1…B2; adı numaralı tek aileli partilerde)
                "altParti" to l.altParti?.let { b -> linkedMapOf("grup" to b.grup, "no" to b.no, "yol" to b.yol.kod) },
                "kod" to com.notauyumu.core.AltParti.kod(l.name))
        },
        // EK3 X3: alt parti grupları; "farkli": iki alt partinin notaları farklı (korist bir kez seçime yönlendirilir)
        "altPartiler" to com.notauyumu.core.AltParti.gruplar(s).map { g -> linkedMapOf("grup" to g.grup, "ad" to g.partName, "yol" to g.yol.kod, "hatlar" to g.hatlar, "farkli" to g.farkli) },
    ))
}

/**
 * Eserin formu (Görev 3 A): sade metin ve çalınma sırası. [sablonJson]: web metin kaynağındaki kalıplar
 * ({tekrarYok, kez, dolap, ds, dc, alCoda, alFine, donusteTekrarli, ayirici}). Dönen: {var, metin, yol, kullanici};
 * `var` false ise eserde tekrar ya da dönüş işareti yoktur (ya da eser kayda göre zamanlanmıştır, ölçüler zaten açık).
 */
@JsExport
fun formOzeti(notaJson: String, sablonJson: String): String {
    val s = ScoreCodec.decode(notaJson)
    val f = s.form
    @Suppress("UNCHECKED_CAST")
    val k = (Json.parse(sablonJson) as? Map<String, Any?>).orEmpty()
    val v = com.notauyumu.core.FormMetinleri()
    fun t(ad: String, varsayilan: String) = k[ad] as? String ?: varsayilan
    val sablon = com.notauyumu.core.FormMetinleri(
        t("tekrarYok", v.tekrarYok), t("kez", v.kez), t("dolap", v.dolap), t("ds", v.ds), t("dc", v.dc),
        t("alCoda", v.alCoda), t("alFine", v.alFine), t("donusteTekrarli", v.donusteTekrarli), t("ayirici", v.ayirici),
    )
    val et = s.measures.map { it.label }
    val sira = if (f == null) (1..s.measures.size).toList() else com.notauyumu.core.FormDuzenleyici.calmaSirasi(f, s.measures.size)
    return Json.write(linkedMapOf(
        "var" to (f != null && !f.bos),
        "metin" to (f ?: com.notauyumu.core.Form()).metin(et, sablon),
        "yol" to com.notauyumu.core.FormDuzenleyici.yolMetni(sira, et),
        "kullanici" to (f?.kaynak == com.notauyumu.core.Form.KAYNAK_KULLANICI),
    ))
}

/**
 * EK3 X3 (korist): kayıtlı partinin eşlendiği [lineId] bir alt partiyse ve iki alt parti farklıysa seçilecek alt partiler
 * (JSON: [{id, ad, kod}], 1 ve 2 sırasıyla); değilse boş dizi. Android ile aynı karar ([com.notauyumu.core.AltParti.secimGerekli]).
 */
@JsExport
fun altPartiSecimi(notaJson: String, lineId: String): String {
    val s = ScoreCodec.decode(notaJson)
    val ls = com.notauyumu.core.AltParti.secimGerekli(s.voices, lineId).orEmpty()
    return Json.write(ls.map { linkedMapOf("id" to it.id, "ad" to it.name, "kod" to com.notauyumu.core.AltParti.kod(it.name)) })
}

@JsExport
fun perdeAdi(midi: Int): String = Pitch.name(midi)

/** V13: yerleşik ses ısınması (V8) nota metni; [baslik] arayüzün dilinde. */
@JsExport
fun sesIsinmasiNotasi(baslik: String): String = ScoreCodec.encode(com.notauyumu.core.SesIsinmasi.eser(baslik))

/** V16: "İlk notanı bul" (V2) hedefi: [ilkOlcu] ölçüsünden itibaren partinin ilk notası (MIDI); yoksa -1. */
@JsExport
fun ilkNotaHedefi(notaJson: String, lineId: String, ilkOlcu: Int): Int {
    val l = ScoreCodec.decode(notaJson).lines.firstOrNull { it.id == lineId } ?: return -1
    return com.notauyumu.core.IlkNotaBulucu.hedefNota(l, ilkOlcu)?.midi ?: -1
}

/**
 * V16: partinin zor aralıkları (V9), aralık geçmişine (V12, [gecmis] metni) göre en çok kaçırılan önce.
 * Dönüş JSON: [[ilk MIDI, ikinci MIDI, ilk notanın ölçü sırası (Android başlığıyla aynı)], ...].
 */
@JsExport
fun zorAraliklarJson(notaJson: String, lineId: String, gecmis: String): String {
    val l = ScoreCodec.decode(notaJson).lines.firstOrNull { it.id == lineId } ?: return "[]"
    val a = com.notauyumu.core.AralikGecmisi.oku(gecmis).sirala(com.notauyumu.core.ZorAraliklar.bul(l))
    return Json.write(a.map { listOf(it.ilk.midi, it.ikinci.midi, it.ilk.measureIndex) })
}

/** V16: aralık geçmişine (V12) bir deneme ekler; yeni metni döner. */
@JsExport
fun aralikGecmisiEkle(gecmis: String, ilk: Int, ikinci: Int, buldun: Boolean): String =
    com.notauyumu.core.AralikGecmisi.oku(gecmis).also { it.ekle(ilk, ikinci, buldun) }.yaz()

/** V16: "İlk notanı bul" tonu ([sn] saniye, [hiz] örnek/sn). */
@JsExport
fun notaTonu(midi: Int, hiz: Int, sn: Double): FloatArray = com.notauyumu.core.IlkNotaBulucu.ton(midi, hiz, sn)

/** V16: "İlk notanı bul" dinleyicisi (Android ile aynı karar: [com.notauyumu.core.IlkNotaBulucu]). */
@JsExport
class IlkNotaDinleyici(hedefMidi: Int, toleransCent: Double, oktavAffet: Boolean) {
    private val b = com.notauyumu.core.IlkNotaBulucu(hedefMidi, toleransCent, oktavAffet)
    val buldun: Boolean get() = b.buldun
    fun sifirla() = b.sifirla()
    /**
     * [midi] NaN: sessiz kare. Dönüş: [cent (NaN: sessiz), yön (0 sessiz, 1 pes, 2 tiz, 3 içinde), oktav (−1, 0, +1),
     * ilerleme 0..1, buldun (0/1)].
     */
    fun ekle(t: Double, midi: Double): DoubleArray {
        val d = b.ekle(t, midi.takeUnless { it.isNaN() })
        val yon = when (d.yon) {
            com.notauyumu.core.IlkNotaBulucu.Yon.SESSIZ -> 0.0
            com.notauyumu.core.IlkNotaBulucu.Yon.PES -> 1.0
            com.notauyumu.core.IlkNotaBulucu.Yon.TIZ -> 2.0
            com.notauyumu.core.IlkNotaBulucu.Yon.ICINDE -> 3.0
        }
        return doubleArrayOf(d.cent ?: Double.NaN, yon, d.oktav.toDouble(), d.ilerleme, if (d.buldun) 1.0 else 0.0)
    }
}

/** V15: oturum kaydından dinlenecek ses (V10 "Söyleyişini dinle": baş/son sessizlik atılır, kısık ses yükseltilir); yoksa boş. */
@JsExport
fun kendiSesiHazirla(veri: FloatArray, hiz: Int): FloatArray =
    com.notauyumu.core.KendiSesi.hazirla(ShortArray(veri.size) { (veri[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }, hiz)
        ?: FloatArray(0)

/** V14: seçili aralığın ilk akorlu ölçüsü (V11 "Akorda notanı duy"); yoksa 0. */
@JsExport
fun ilkAkorOlcusu(notaJson: String, lineId: String, enAz: Int): Int =
    com.notauyumu.core.AkordaNota.ilkAkorOlcusu(ScoreCodec.decode(notaJson), lineId, enAz) ?: 0

/** V14: [olcu] ölçüsünde akor, öne çıkmış nota ve tek nota sesi ([hiz] Hz); akor yoksa boş. */
@JsExport
fun akordaNotaSesi(notaJson: String, lineId: String, olcu: Int, hiz: Int): FloatArray =
    com.notauyumu.core.AkordaNota.bul(ScoreCodec.decode(notaJson), lineId, olcu)?.let { com.notauyumu.core.AkordaNota.ses(it, hiz) } ?: FloatArray(0)

/**
 * Görev 7 §6.1 (Android `Library.gecmiseEkle` ile aynı biçim): kv 'gecmis' metnine denemeyi ekler, yeni metni döner.
 * [olculerJson]: `[[sira, "etiket", dogruluk], ...]`.
 */
@JsExport
fun gecmiseEkle(gecmisJson: String?, anahtar: String, zamanMs: Double, genel: Double, olculerJson: String, tempoYuzde: Int): String {
    val G = com.notauyumu.core.IlerlemeGecmisi
    val olculer = (com.notauyumu.core.paket.Json.parse(olculerJson) as List<*>).mapNotNull { e ->
        val a = e as? List<*> ?: return@mapNotNull null
        val d = (a.getOrNull(2) as? Number)?.toDouble() ?: return@mapNotNull null
        if (!d.isFinite()) null else com.notauyumu.core.OlcuPuani((a[0] as Number).toInt(), a[1] as String, d)
    }
    val hepsi = G.oku(gecmisJson).toMutableMap()
    hepsi[anahtar] = G.ekle(hepsi[anahtar].orEmpty(), com.notauyumu.core.Deneme(zamanMs.toLong(), if (genel.isFinite()) genel else 0.0, olculer, tempoYuzde))
    return G.yaz(hepsi)
}

/** Görev 7 §6.2: parti kaydının arka plan oranı eşiği aşıyor mu (Android ile aynı [com.notauyumu.core.ArkaPlanOrani.ESIK]). */
@JsExport
fun arkaPlanAsildi(oran: Double): Boolean = com.notauyumu.core.ArkaPlanOrani.asildiMi(oran)

/** Görev 7 §6.1: sonuç ekranı için `{"genel": [0.6, ...], "gelisme": {"etiket", "once", "sonra"} | null}`. */
@JsExport
fun gecmisOzeti(gecmisJson: String?, anahtar: String, simdiMs: Double): String {
    val G = com.notauyumu.core.IlerlemeGecmisi
    val l = G.oku(gecmisJson)[anahtar].orEmpty()
    val g = G.enCokGelisen(l, simdiMs.toLong())
    return com.notauyumu.core.paket.Json.write(linkedMapOf(
        "genel" to l.map { it.genel },
        "gelisme" to g?.let { linkedMapOf("etiket" to it.etiket, "once" to it.once, "sonra" to it.sonra) },
    ))
}

/**
 * K-091 (v7 pedagoji): sonuç ekranının çalışma planı, Android ile aynı karar ([com.notauyumu.core.CalismaPlani]).
 * `{"yerler": [{"ilk", "son", "ilkEtiket", "sonEtiket", "ortalama", "zayif", "deneme"}], "tempo": Int | null,
 * "oturan": {"etiket", "once", "simdi"} | null, "hizlandir": Int | null, "hizlandirIlk", "hizlandirSon"}` ya da plan
 * yoksa `null` (K-092 tempo basamağı).
 */
@JsExport
fun calismaPlani(gecmisJson: String?, anahtar: String, tempoYuzde: Int): String {
    val p = com.notauyumu.core.CalismaPlani.oner(com.notauyumu.core.IlerlemeGecmisi.oku(gecmisJson)[anahtar].orEmpty(), tempoYuzde)
        ?: return "null"
    return com.notauyumu.core.paket.Json.write(linkedMapOf(
        "yerler" to p.yerler.map { linkedMapOf("ilk" to it.ilk, "son" to it.son, "ilkEtiket" to it.ilkEtiket, "sonEtiket" to it.sonEtiket,
            "ortalama" to it.ortalama, "zayif" to it.zayifDeneme, "deneme" to it.denemeSayisi, "onceDinle" to it.onceDinle) },
        "tempo" to p.tempoYuzde,
        "oturan" to p.oturan?.let { linkedMapOf("etiket" to it.etiket, "once" to it.once, "simdi" to it.simdi) },
        "hizlandir" to p.hizlandir,
        "hizlandirIlk" to p.hizlandirAralik?.first,
        "hizlandirSon" to p.hizlandirAralik?.last,
    ))
}

/**
 * K-106 (v7 P6): kitaplığın "Bugünün çalışması" önerisi ([com.notauyumu.core.GunlukCalisma]); [eserlerJson] kitaplıktaki
 * eser kimliklerinin JSON dizisi. Öneri yoksa "null".
 */
@JsExport
fun gunlukOneri(gecmisJson: String?, eserlerJson: String, simdiMs: Double): String {
    val eserler = (com.notauyumu.core.paket.Json.parse(eserlerJson) as? List<*>).orEmpty().filterIsInstance<String>().toSet()
    val o = com.notauyumu.core.GunlukCalisma.sec(com.notauyumu.core.IlerlemeGecmisi.oku(gecmisJson), eserler, simdiMs.toLong()) ?: return "null"
    return com.notauyumu.core.paket.Json.write(linkedMapOf(
        "eser" to o.eserId, "parti" to o.parti, "ilk" to o.yer.ilk, "son" to o.yer.son,
        "ilkEtiket" to o.yer.ilkEtiket, "sonEtiket" to o.yer.sonEtiket, "ortalama" to o.yer.ortalama, "tempo" to o.tempoYuzde,
    ))
}

/** Kaydı perdesi korunarak [oran] hızına esnetir (0.5 = yarı hız). Android ile aynı yöntem (TimeStretch). */
@JsExport
fun esnet(veri: FloatArray, ornekHizi: Int, oran: Double): FloatArray = com.notauyumu.core.TimeStretch.stretch(veri, ornekHizi, oran)

/** Notanın paket biçiminde yeniden yazılmış hâli (gidiş-dönüş testi için). */
@JsExport
fun notaYenidenYaz(notaJson: String): String = ScoreCodec.encode(ScoreCodec.decode(notaJson))

/**
 * Bir çalışma oturumu: seçilen parti, tempo ve ölçü aralığı. Eşliği üretir, canlı ölçümleri derecelendirir,
 * sonunda raporu üretir. Zamanlar eser zamanıdır (saniye, seçilen tempoya göre ölçeklenmiş).
 */
@JsExport
class Calisma(
    notaJson: String,
    private val lineId: String,
    tempoYuzde: Int,
    ilkOlcu: Int,
    sonOlcu: Int,
    toleransCent: Double,
    oktavAffet: Boolean,
) {
    // Görev 3 A: çalma ve puanlama formu açılmış sırayla (ölçü aralığı da bu sıradadır, bkz. notaOzeti)
    private val score: Score = calismaNotasi(notaJson, tempoYuzde)
    private val line = score.lines.firstOrNull { it.id == lineId } ?: throw IllegalArgumentException("Parti bulunamadı: $lineId")
    private val first = ilkOlcu.coerceIn(1, score.measures.size)
    private val last = sonOlcu.coerceIn(first, score.measures.size)
    val baslangic: Double = score.measures[first - 1].startSec
    val bitis: Double = score.measures[last - 1].endSec
    // K-087: D canlı gösterge varsayılan açık (web'de YIN girdisi; algısal pencere + histerezis)
    private var settings = ScoringSettings.toleransla(toleransCent).copy(forgiveOctave = oktavAffet, canliAlgisal = com.notauyumu.core.CanliAlgisalAyar.URUN_ADAYI)
    private val samples = ArrayList<PitchSample>()
    private val tuning = TuningTracker(maxCents = settings.maxTuningCents, kabulCent = settings.akortKabulCent)
    /** K-082 D: canlı derece (Android ile aynı sınıf; bayrak kapalıyken [Scorer.canliDerece]). Ayar değişirse yeniden kurulur. */
    private var gosterge = com.notauyumu.core.CanliGosterge(settings)
    private var gostergeAyar = settings

    private var sonDuzen: com.notauyumu.core.Arrangement? = null
    private var gercekKayit = false
    private var degerlendirici: com.notauyumu.core.hoparlor.HoparlorDegerlendirici? = null

    /**
     * Hoparlörle söyleme (docs/GOREV-2-EK.md §2): kalibrasyon kaydını çözer. [kayit]: [kalibrasyonSinyali] çalınırken
     * aynı eksende alınan mikrofon (örnek hızı [sr]). [baslangicSn]: eksenin sıfır anının eser zamanı.
     * Dönen JSON: {kulaklik, durum, puanYok, gecikmeSn}. Kulaklık değilse sonraki bloklar [hoparlorIsle] ile verilir.
     */
    fun hoparlorBaslat(sr: Int, kayit: FloatArray, baslangicSn: Double): String {
        val k = com.notauyumu.core.hoparlor.Kalibrasyon.coz(kayit, sr)
        val puanYok = k.puanYok
        val durum = k.ekranDurumu
        val arr = sonDuzen
        if (!k.kulaklik && arr != null) {
            val calan = arr.events.map { it.copy(startSec = it.startSec + arr.scoreOffsetSec) }
            degerlendirici = com.notauyumu.core.hoparlor.HoparlorDegerlendirici(sr, k, line, calan, baslangicSn, hoparlorTinisi = !gercekKayit)
            // K-022: hoparlörde sert sınır eğrisi (hedefi bilen ölçer büyük sapmaları küçük ölçer)
            settings = settings.copy(sertSinir = true, hataCent = 2 * settings.toleranceCents)
        }
        return Json.write(linkedMapOf("kulaklik" to k.kulaklik, "durum" to durum, "puanYok" to puanYok, "gecikmeSn" to k.gecikmeSn))
    }

    /** Hoparlör modunda bir blok: mikrofon ve aynı eksendeki referans. Dönen: [t, midi|NaN, güvenilir 1/0] üçlüleri. */
    fun hoparlorIsle(mik: FloatArray, ref: FloatArray): DoubleArray {
        val d = degerlendirici ?: return DoubleArray(0)
        val out = ArrayList<Double>()
        for (p in d.isle(mik, ref)) { out += p.timeSec; out += p.midi ?: Double.NaN; out += if (p.guvenilir) 1.0 else 0.0 }
        return out.toDoubleArray()
    }

    /**
     * Hoparlör oturumu sonunda puan güvenilir mi (K-023): koristin sesi yankıdan yeterince güçlü değilse false.
     * Kulaklıkta ve hoparlörsüz oturumda true.
     */
    fun hoparlorPuanGuvenilir(): Boolean = degerlendirici?.puanGuvenilir != false

    private var hedefli: com.notauyumu.core.HedefliAkis? = null

    /**
     * Görev 5 T1: hedef bilgili perde kararı (kulaklıklı ve eşliksiz söyleme; Android ve ölçümlerle aynı kod). Mikrofon
     * akışı başlarken [girisHizi] ile kurulur; her blok [hedefliBlok] ile verilir, her YIN ölçümü [hedefliKarar]'dan geçer.
     */
    fun hedefliBaslat(girisHizi: Int) {
        // EK3 X3: kardeş alt partinin ortak notaları arka plan değil (Android ile aynı: AltParti.arkaPlanNotalari)
        hedefli = com.notauyumu.core.HedefliAkis(girisHizi, line, com.notauyumu.core.AltParti.arkaPlanNotalari(score, line))
    }

    fun hedefliBlok(blok: FloatArray) { hedefli?.ekle(blok) }

    /** [t] eser zamanı, [midi] YIN ölçümü (NaN: sessiz). Dönen: [midi ya da NaN, güvenilir 1/0]. */
    fun hedefliKarar(t: Double, midi: Double): DoubleArray {
        val h = hedefli ?: return doubleArrayOf(midi, 1.0)
        val k = h.karar(t, midi.takeIf { !it.isNaN() })
        return doubleArrayOf(k.midi ?: Double.NaN, if (k.guvenilir) 1.0 else 0.0)
    }

    /**
     * EK3 X2 (K-045): Söyle sonrası ölçüm (Android'deki ağır işin "x2" adımıyla aynı ortak kod, [SoyleSonrasiOlcum]).
     * [kayit]: oturumun mikrofon sesi ([hiz] Hz; ilk örneğin eser zamanı [baslangicSn]); [agirlik]: sınıflandırıcı
     * ağırlığı (mn04.bin; yalnız kapı açıkken verilir, null: kapısız). Canlı ölçümlerin yerine kayıttan ölçülenler
     * geçer; puan sonra [degerlendir] ile. Ayar yeniden ölçüm istemiyorsa ([x2Ayari]) ya da hedefli söyleme
     * değilse hiçbir şey yapmaz. Dönen: yeniden ölçüldüyse kare sayısı, değilse -1. Web'de oktav kanıtı (Basic Pitch) yok:
     * oktav adımı ölçümleri değiştirmez (bugünkü web davranışı).
     */
    fun soyleSonrasiOlc(kayit: FloatArray, hiz: Int, baslangicSn: Double, agirlik: ByteArray?): Int {
        if (!com.notauyumu.core.X2Ayar.URUN.yenidenOlcer || hedefli == null || kayit.isEmpty()) return -1
        return soyleSonrasiKareleriKoy(soyleSonrasiZinciri(score, line, kayit, hiz, baslangicSn, agirlik, com.notauyumu.core.X2Ayar.URUN))
    }

    /**
     * EK3 X2: hedefli söyleme mi (Söyle sonrası ölçüm yalnız onda; ayar [x2Ayari] yeniden ölçüm isterse). Web ölçümü ana
     * iş parçacığını dondurmamak için Web Worker'da [soyleSonrasiKareler] ile yapar, sonucu [soyleSonrasiKareleriKoy] ile
     * verir; [soyleSonrasiOlc] aynı işin tek parça (worker'sız) hâlidir.
     */
    fun hedefliMi(): Boolean = hedefli != null

    /**
     * Canlı ölçümlerin yerine [soyleSonrasiKareler]'in çıktısı geçer (üçlüler: zaman, midi ya da NaN, durum 1 güvenilir /
     * 0 güvenilmez / 2 kapı kapattı). Dönen: kare sayısı.
     */
    fun soyleSonrasiKareleriKoy(kareler: DoubleArray): Int {
        samples.clear()
        canliKayma = null; sonZaman = Double.NaN
        samples += karelerCoz(kareler)
        return samples.size
    }

    /** Oynatma t=0 anının eser zamanı (ön sayım dâhil): eser zamanı = oynatma zamanı + bu değer. */
    var oynatmaKaymasi: Double = baslangic; private set
    var onSayimSn: Double = 0.0; private set
    var sonCent: Double = Double.NaN; private set
    /** K-090: son ölçümün göstergede kullanılan eser zamanı (gecikme kestirimi düşülmüş); çizim ve nota sayacı bununla. */
    var sonZaman: Double = Double.NaN; private set
    private var canliKayma: com.notauyumu.core.CanliKayma? = null
    var gosterilenMidi: Double = Double.NaN; private set
    /** Görev 7 §5.2: çizilecek perde (50 ms ortanca + üstel yumuşatma; Android ile aynı [com.notauyumu.core.PerdeCizgisi]); ses yoksa NaN. */
    var cizgiMidi: Double = Double.NaN; private set
    /** Görev 7 §5.2: bu nokta öncekine bağlanmaz (ses kesildi ya da hedef nota değişti). */
    var cizgiKopuk: Boolean = true; private set
    private val cizgi = com.notauyumu.core.PerdeCizgisi()

    /** Görev 7 §5.2: rulonun dikey aralığı [en pes, en tiz] (partinin aralığı ±2 yarım ses). */
    fun ruloAraligi(): Array<Int> = com.notauyumu.core.RuloGosterimi.aralik(line).let { arrayOf(it.first, it.last) }

    /**
     * Eşliği tek seferde üretir (mono, [sampleRate]). [kendi]/[diger] 0..1 ses düzeyleri. Kendi partin kapalıysa
     * ön sayımda yalnızca başlangıç notası verilir. Uzun eserde yavaş ve bellek ister; oynatma [karisimHazirla] ve
     * [karisimParca] ile akış hâlinde üretir (GOREV-6 D6). Bu biçim hoparlör modunun referansı için kalır.
     */
    fun karisim(sampleRate: Int, kendi: Double, diger: Double, metronom: Boolean, onSayim: Boolean, piyano: Double, hoparlor: Boolean = false, kayitliPartiler: Array<String> = emptyArray()): FloatArray =
        tumu(karisimHazirla(sampleRate, kendi, diger, metronom, onSayim, piyano, hoparlor, kayitliPartiler))

    /** [karisim] gibi kurar ama üretmez; toplam örnek sayısını döner. Örnekler [karisimParca] ile parça parça alınır. */
    fun karisimHazirla(sampleRate: Int, kendi: Double, diger: Double, metronom: Boolean, onSayim: Boolean, piyano: Double, hoparlor: Boolean = false, kayitliPartiler: Array<String> = emptyArray()): Int {
        val mix = MixSettings(ownGain = kendi.toFloat(), othersGain = diger.toFloat(), metronome = metronom, countIn = onSayim, accompanimentGain = piyano.toFloat(), hoparlorTinisi = hoparlor && kayitliPartiler.isEmpty())
        // Ek görev 3 §4: gerçek kaydı olan partilerin sentezi susar (kendi partin dâhil: kendi kaydın çalar);
        // hoparlör değerlendiricisi çalan perdeleri yine tam düzenlemeden bilir.
        val kayitli = kayitliPartiler.toSet()
        val calinan = if (kayitli.isEmpty()) score else score.copy(lines = score.lines.map { l -> if (l.id != lineId && l.id in kayitli) l.copy(notes = emptyList()) else l })
        val calMix = if (lineId in kayitli) mix.copy(ownGain = 0f) else mix
        val arr = ArrangementBuilder.build(calinan, lineId, calMix, baslangic, bitis)
        sonDuzen = if (kayitli.isEmpty()) arr else ArrangementBuilder.build(score, lineId, calMix.copy(ownGain = if (hoparlor) 0f else calMix.ownGain), baslangic, bitis)
        gercekKayit = kayitli.isNotEmpty()
        oynatmaKaymasi = arr.scoreOffsetSec
        onSayimSn = arr.countInSec
        return akisKur(sampleRate, arr, calMix)
    }

    private var akis: com.notauyumu.core.SynthRenderer? = null
    private var akisKalan = 0

    private fun akisKur(sampleRate: Int, arr: com.notauyumu.core.Arrangement, mix: MixSettings): Int {
        val total = (arr.lengthSec * sampleRate).toInt().coerceAtLeast(1)
        akis = com.notauyumu.core.SynthRenderer(sampleRate, arr, mix)
        akisKalan = total
        return total
    }

    /** Akıştaki sıradaki en çok [n] örnek; akış bitince boş dizi. Parçalar art arda eklenince [karisim] ile aynı ses. */
    fun karisimParca(n: Int): FloatArray {
        val r = akis ?: return FloatArray(0)
        val m = minOf(n, akisKalan)
        if (m <= 0) { akis = null; return FloatArray(0) }
        val out = FloatArray(m)
        r.render(out)
        akisKalan -= m
        if (akisKalan <= 0) akis = null
        return out
    }

    private fun tumu(total: Int): FloatArray {
        val out = FloatArray(total)
        var pos = 0
        while (pos < total) {
            val p = karisimParca(minOf(4096, total - pos))
            if (p.isEmpty()) break
            p.copyInto(out, pos)
            pos += p.size
        }
        return out
    }

    /**
     * Eşliksiz söyle (K-024): yalnız ön sayımda kendi partinin ilk notası ([akor]: öbür partilerin o andaki notalarıyla),
     * sonra eserin sonuna kadar sessizlik. Puanlama kulaklıklı yolla aynıdır.
     */
    fun esliksizKarisim(sampleRate: Int, akor: Boolean): FloatArray = tumu(esliksizHazirla(sampleRate, akor))

    /** [esliksizKarisim] gibi kurar; örnekler [karisimParca] ile alınır. */
    fun esliksizHazirla(sampleRate: Int, akor: Boolean): Int {
        val arr = com.notauyumu.core.Esliksiz.duzen(score, lineId, baslangic, bitis, akor)
        sonDuzen = null
        gercekKayit = false
        oynatmaKaymasi = arr.scoreOffsetSec
        onSayimSn = arr.countInSec
        esliksizSessizlik = arr.scoreOffsetSec + com.notauyumu.core.Esliksiz.sessizlikBaslangici(arr)
        return akisKur(sampleRate, arr, com.notauyumu.core.Esliksiz.MIX)
    }

    /** Eşliksiz oturumda çıkışın tamamen sustuğu eser saniyesi (karışım üretilmeden önce NaN). */
    var esliksizSessizlik: Double = Double.NaN; private set

    /**
     * Görsel vuruşlar (eşliksiz söyle): ön sayım ve aralıktaki vuruşlar, [t, ölçüdeki sırası, ölçüdeki vuruş sayısı,
     * ön sayım 1/0] dörtlüleri (eser zamanı). Karışım üretildikten sonra çağrılmalıdır (ön sayım süresi).
     */
    fun vuruslar(): DoubleArray {
        val out = ArrayList<Double>()
        for (v in com.notauyumu.core.Esliksiz.vuruslar(score, baslangic, bitis, onSayimSn)) {
            out += v.t; out += v.sira.toDouble(); out += v.sayi.toDouble(); out += if (v.onSayim) 1.0 else 0.0
        }
        return out.toDoubleArray()
    }

    /** Partinin çizim için notaları: [başlangıç, süre, midi, ölçü sırası] dörtlüleri (düz dizi). */
    fun notalar(): DoubleArray {
        val out = ArrayList<Double>()
        for (n in line.notes) { out += n.startSec; out += n.durationSec; out += n.midi.toDouble(); out += n.measureIndex.toDouble() }
        return out.toDoubleArray()
    }

    /** V19: [notalar] ile aynı sırada notaların sözleri (hece; sözü olmayan nota için boş). */
    fun sozler(): Array<String> = line.notes.map { it.lyric?.take(20) ?: "" }.toTypedArray()

    /** Legato bağları (G5 T10): [ilk notanın ortası, midi, sonraki notanın ortası, midi] dörtlüleri (düz dizi, eser zamanı). */
    fun baglar(): DoubleArray {
        val out = ArrayList<Double>()
        for ((i, n) in line.notes.withIndex()) {
            val m = line.notes.getOrNull(i + 1) ?: continue
            if (!n.legato) continue
            out += n.startSec + n.durationSec / 2; out += n.midi.toDouble(); out += m.startSec + m.durationSec / 2; out += m.midi.toDouble()
        }
        return out.toDoubleArray()
    }

    /**
     * Ölçü başlangıçları ve etiketleri: JSON [[bas, son, "etiket", güvenilir], …]. güvenilir false: kayıt bu ölçüde notaya
     * tam oturmadı (GOREV-3-EK §2.1); ölçü gri gösterilir ve puana katılmaz.
     */
    fun olculer(): String = Json.write(score.measures.map { listOf(it.startSec, it.endSec, it.label, com.notauyumu.core.OlcuGuveni.guvenilir(it)) })

    fun olcuEtiketi(t: Double): String = score.measureAt(t)?.label ?: ""

    /**
     * Mikrofon ölçümü ekler. [midi] NaN ise sessiz. Dönen değer: 0 doğru, 1 yakın, 2 uzak, 3 ses yok/hedef yok.
     * [sonCent] ve [gosterilenMidi] (oktav katlanmış perde) güncellenir.
     */
    fun ornekEkle(t: Double, midi: Double): Int = ornekEkleG(t, midi, true)

    /** [guvenilir] false: hoparlör yüzünden değerlendirilemeyen an (puana katılmaz). */
    fun ornekEkleG(t0: Double, midi: Double, guvenilir: Boolean): Int {
        val m = if (midi.isNaN() || !guvenilir) null else midi
        val ham = PitchSample(t0, if (midi.isNaN()) null else midi, guvenilir)
        samples += ham
        // K-090: gösterge ölçümü oturum içi kestirilen gecikmeyle eser zamanına taşır (puan ham ölçümle; Android ile aynı)
        val t = if (settings.canliAlgisal != null) (canliKayma ?: com.notauyumu.core.CanliKayma(line.notes).also { canliKayma = it }).ekle(ham) else t0
        sonZaman = t
        val targets = Scorer.targetsAt(line, t)
        if (m != null && targets.isNotEmpty()) {
            tuning.push(t, targets.map { Pitch.centsOff(m, it.midi, settings.forgiveOctave) }.minBy { abs(it) })
        }
        if (gostergeAyar !== settings) { gosterge = com.notauyumu.core.CanliGosterge(settings); gostergeAyar = settings }
        val g = gosterge.derece(t, m, targets, if (settings.adaptTuning) tuning.offset() else 0.0)
        if (m != null && targets.isNotEmpty()) {
            val nearest = targets.minBy { abs(Pitch.centsOff(m, it.midi, settings.forgiveOctave)) }
            val c = Pitch.centsOff(m, nearest.midi, settings.forgiveOctave)
            sonCent = c
            gosterilenMidi = if (settings.forgiveOctave) nearest.midi + c / 100.0 else m
            cizgiYaz(cizgi.ekle(t, gosterilenMidi, nearest.chordGroup))
        } else {
            sonCent = Double.NaN
            gosterilenMidi = m ?: Double.NaN
            cizgiYaz(cizgi.ekle(t, m, null))
        }
        return when (g) { Grade.HIT -> 0; Grade.NEAR -> 1; Grade.MISS -> 2; Grade.SILENT -> 3 }
    }

    private fun cizgiYaz(n: com.notauyumu.core.CizgiNoktasi) { cizgiMidi = n.midi ?: Double.NaN; cizgiKopuk = n.kopuk }

    /**
     * Canlı gösterge (GOREV-5 T4, Android ile aynı fonksiyon): son ölçümün hedefe göre sapması. JSON
     * {hedef: "Mi5", hedefden: "Mi5'ten", cent: 60 (işaretsiz), isaretli: 60.3, yon: "tiz" | "pes" | "dengede", yakina: "Fa5'e" | null};
     * ses ya da hedef yoksa "null".
     */
    fun canliSapma(): String {
        val p = samples.lastOrNull() ?: return "null"
        val te = if (sonZaman.isNaN()) p.timeSec else sonZaman
        val s = com.notauyumu.core.Gosterge.sapma(p.midi.takeIf { p.guvenilir }, Scorer.targetsAt(line, te).map { it.midi }, settings.forgiveOctave)
            ?: return "null"
        return Json.write(linkedMapOf("hedef" to Pitch.name(s.hedefMidi), "hedefden" to s.hedefden, "cent" to s.gosterilenCent, "isaretli" to s.cent, "yon" to s.yon.name.lowercase(), "yakina" to s.yakina))
    }

    // ---------------------------------------------------------------- porte görünümü (Görev 7 §5.1, K-083)

    /** Porte sürücüsünün kurulum verisi (çalınacak hâl, bkz. [com.notauyumu.core.porte.PorteDilimi.ayarJson]). */
    fun porteAyari(dilimBoyu: Int): String = com.notauyumu.core.porte.PorteDilimi.ayarJson(score, lineId, dilimBoyu)

    /** [ilk]–[son] ölçülerinin (1 tabanlı, çalınma sırası) porte dilimi, MusicXML. */
    fun porteDilimi(ilk: Int, son: Int): String = com.notauyumu.core.porte.PorteDilimi.xml(score, ilk..son)

    /** K-119/K-120: geçen notanın canlı rengi (Android SessionView ile aynı sınıf); yalnız sesli ve güvenilir ölçümler sayılır. */
    private val notaSayaci = CanliNotaSayaci(settings)

    /**
     * Porte nota başı rengi için sayaç (yalnız gösterim; puanlamaya ve [ornekEkleG]'nin derecesine dokunmaz). [ornekEkleG]'den
     * hemen sonra çağrılır (aynı akort kayması). [derece] artık kullanılmıyor (K-120: renk merkez perdeden); arayüz uyumu için
     * duruyor. Ses yokken ya da ölçüm güvenilmezken sayılmaz.
     */
    @Suppress("UNUSED_PARAMETER")
    fun notaIsabetiEkle(t: Double, midi: Double, guvenilir: Boolean, derece: Int) {
        val m = if (midi.isNaN()) null else midi
        notaSayaci.ekle(t, Scorer.targetsAt(line, t), m, guvenilir, if (settings.adaptTuning) tuning.offset() else 0.0)
    }

    /** Hattın her notası için canlı renk oranı (0..1); 3'ten az sesli ölçüm varsa NaN (gri; Android noteAccuracy ile aynı). */
    fun notaIsabetleri(): DoubleArray = DoubleArray(line.notes.size) { i -> notaSayaci.oran(line.notes[i]) ?: Double.NaN }

    /** O anki hedef notaların MIDI değerleri. */
    fun hedefler(t: Double): IntArray = Scorer.targetsAt(line, t).map { it.midi }.toIntArray()

    val ornekSayisi: Int get() = samples.size

    /**
     * EK3 X0: "Bu sonuç yanlış" hata paketi (ZIP baytları; Android ile aynı şema, docs/HATA-PAKETI.md). [bilgiJson]:
     * {uygulamaSurumu, platform, cihaz, tarih, eserBaslik, eserId, partiAdi, ayarlar: {..}, not, onay, ek: {..}}.
     * Parti, ölçü aralığı ve analiz bu oturumdan gelir. [kayit] (22,05 kHz gibi [kayitHizi]; ilk örneğin eser zamanı
     * [kayitBaslangicSn]) yalnız onay varsa pakete girer.
     */
    @Suppress("UNCHECKED_CAST")
    fun hataPaketi(bilgiJson: String, bitisAni: Double, kayit: FloatArray?, kayitHizi: Int, kayitBaslangicSn: Double): ByteArray {
        val b = Json.parse(bilgiJson) as? Map<String, Any?> ?: throw IllegalArgumentException("bilgi nesne değil")
        val until = minOf(bitis, bitisAni)
        val sorted = samples.sortedBy { it.timeSec }
        val r = Scorer.evaluate(line, score.measures, sorted, settings, baslangic, until)
        val bilgi = com.notauyumu.core.hata.HataBilgisi(
            uygulamaSurumu = b["uygulamaSurumu"] as? String ?: "", uygulamaKodu = null,
            platform = b["platform"] as? String ?: "web", cihaz = b["cihaz"] as? String ?: "", tarih = b["tarih"] as? String ?: "",
            eserBaslik = b["eserBaslik"] as? String ?: score.title, eserId = b["eserId"] as? String ?: "",
            lineId = lineId, partiAdi = b["partiAdi"] as? String ?: line.name,
            ilkOlcu = first, sonOlcu = last, ilkOlcuEtiketi = score.measures[first - 1].label, sonOlcuEtiketi = score.measures[last - 1].label,
            ayarlar = (b["ayarlar"] as? Map<String, Any?>).orEmpty() + linkedMapOf("toleransCent" to settings.toleranceCents, "oktavAffet" to settings.forgiveOctave),
            not = (b["not"] as? String)?.takeIf { it.isNotBlank() }, onay = b["onay"] == true,
        )
        val ek = (b["ek"] as? Map<String, Any?>).orEmpty() + linkedMapOf("bitisAni" to until)
        val ses = kayit?.let { com.notauyumu.core.hata.KayitSesi(com.notauyumu.core.hata.HataPaketi.pcm16(it), kayitHizi, kayitBaslangicSn) }
        return com.notauyumu.core.hata.HataPaketi.paketle(bilgi, com.notauyumu.core.hata.HataAnalizi.kur(sorted, r, ek), ses)
    }

    /**
     * Raporu JSON olarak üretir: genel (0..1), ölçüler [{sira, etiket, dogruluk}], en zor 3 ölçü, eğilim, sesli oran.
     * [bitisAni]: değerlendirilecek son eser saniyesi (erken bitirildiyse).
     */
    /**
     * V18 (Android V4): şef için sonuç dosyası (`nota-uyumu-sonuc` biçimi; ses ve kişi adı yok). [tarih] yerel saat
     * "yyyy-MM-ddTHH:mm:ss"; [girisUyarisi] giriş zamanlaması uyarı sayısı.
     */
    fun sonucDosyasi(bitisAni: Double, eserId: String, eserBaslik: String, tarih: String, tempoYuzde: Int, girisUyarisi: Int): String {
        val until = minOf(bitis, bitisAni)
        val r = Scorer.evaluate(line, score.measures, samples.sortedBy { it.timeSec }, settings, baslangic, until)
        return com.notauyumu.core.KoroSonucu.rapordan(r, eserId, eserBaslik, lineId, tarih, tempoYuzde, girisUyarisi).json()
    }

    /**
     * V17 (Android V3): giriş zamanlaması özeti; yalnız bilgi, puanı değiştirmez. Eşliksiz söylemede çağrılmaz (zaman
     * referansı yok). Dönüş JSON: {genelKaymaSn (null: yok), bolum (kayıttan eser), uyarilar: [{etiket, gec, farkSn}],
     * toplam (uyarı sayısı)}; uyarılar eserdeki sırayla, farkSn genel kaymadan arındırılmış ve mutlak.
     */
    fun girisOzeti(bitisAni: Double): String {
        val until = minOf(bitis, bitisAni)
        val obur = score.lines.filter { it.id != line.id }.flatMap { it.notes }
        val g = com.notauyumu.core.GirisZamanlamasi.analiz(line.notes, samples.sortedBy { it.timeSec }, baslangic, until, settings.forgiveOctave, obur = obur)
        val ref = g.genelKaymaSn ?: 0.0
        val u = g.uyarilar.sortedBy { it.nota.startSec }
        return Json.write(linkedMapOf(
            "genelKaymaSn" to g.genelKaymaSn,
            "bolum" to score.fromRecording,
            "uyarilar" to u.map {
                linkedMapOf(
                    "etiket" to (score.measures.getOrNull(it.nota.measureIndex - 1)?.label ?: "${it.nota.measureIndex}"),
                    "gec" to (it.karar == com.notauyumu.core.GirisZamanlamasi.Karar.GEC),
                    "farkSn" to kotlin.math.abs((it.sapmaSn ?: 0.0) - ref),
                )
            },
            "toplam" to u.size,
        ))
    }

    fun degerlendir(bitisAni: Double): String {
        val until = minOf(bitis, bitisAni)
        val sorted = samples.sortedBy { it.timeSec }
        val r = Scorer.evaluate(line, score.measures, sorted, settings, baslangic, until)
        return Json.write(linkedMapOf(
            "parti" to r.lineName,
            "genel" to r.overall,
            "olculer" to r.measures.map { linkedMapOf("sira" to it.measureIndex, "etiket" to it.label, "dogruluk" to it.accuracy) },
            "zor" to r.weakestMeasures(3).map { linkedMapOf("sira" to it.measureIndex, "etiket" to it.label, "dogruluk" to it.accuracy) },
            "egilimCent" to r.tendencyCents,
            // GOREV-5 T6: karar çekirdekte, metin web/src/metinler.ts'te. yon: "pes" | "tiz" | "dengede"; söylenecek yoksa null
            "egilim" to com.notauyumu.core.Sonuc.egilim(r, settings.toleranceCents)?.let { linkedMapOf("yon" to it.yon.name.lowercase(), "cent" to it.cent, "biraz" to it.biraz) },
            // GOREV-5 T5: en fazla 3 çalışma döngüsü (en fazla 2 ölçü), en düşük puanlı önce
            "zorYerler" to com.notauyumu.core.Sonuc.zorYerler(r.measures).map {
                val ip = com.notauyumu.core.Sonuc.zorYerIpucu(r, it.ilk, it.son, settings.toleranceCents) // K-093
                linkedMapOf("ilk" to it.ilk, "son" to it.son, "ilkEtiket" to it.ilkEtiket, "sonEtiket" to it.sonEtiket, "puan" to it.puan,
                    "ipucu" to ip?.let { i -> linkedMapOf("tur" to i.tur.name.lowercase(), "cent" to i.cent, "yarimSes" to i.yarimSes) })
            },
            "sesliOran" to r.voicedRatio,
            "notaSayisi" to r.notes.size,
            "degerlendirilenOran" to r.evaluatedRatio,
            // Görev 7 Ek 1 §1.4: değerlendirilemeyen notaların nedenleri (açıklama anahtarı, sayı)
            "nedenler" to com.notauyumu.core.NedenKodu.degerlendirilemeyenOzeti(r.notes).map { listOf(it.first, it.second) },
            "puanGosterilir" to r.puanGosterilir,
            // EK3 X2: puan yoksa nedeni ("hoparlor" | "kapi"); metin web/src/metinler.ts'te
            "puanYokNedeni" to r.puanYokNedeni?.anahtar,
            "degerlendirilenOlcuOrani" to r.degerlendirilenOlcuOrani,
            "kayitKontrolOnerilir" to r.kayitKontrolOnerilir,
        ))
    }
}

/** Çalışma notası: form açılmış, tempoya göre ölçeklenmiş ([Calisma] ve Söyle sonrası işçi aynı notayı kurar). */
private fun calismaNotasi(notaJson: String, tempoYuzde: Int): Score =
    ScoreCodec.decode(notaJson).formaGoreAc().let { if (tempoYuzde != 100) it.scaled(tempoYuzde / 100.0) else it }

/** Söyle sonrası zincir (ölçüm + oktav; web'de oktav kanıtı yok), üçlü dizi olarak. */
private fun soyleSonrasiZinciri(score: Score, line: com.notauyumu.core.VoiceLine, kayit: FloatArray, hiz: Int, baslangicSn: Double,
                                agirlik: ByteArray?, ayar: com.notauyumu.core.X2Ayarlari): DoubleArray {
    val sinif = if (ayar.kapiAcik && agirlik != null) com.notauyumu.core.siniflandirici.SesTuruSiniflandirici(agirlik) else null
    val z = com.notauyumu.core.SoyleSonrasiOlcum.zincir(kayit, hiz, line, com.notauyumu.core.AltParti.arkaPlanNotalari(score, line),
        emptyList(), baslangicSn, sinif, ayar)
    return karelerKodla(z.kareler)
}

private fun karelerKodla(k: List<PitchSample>): DoubleArray {
    val out = DoubleArray(k.size * 3)
    for ((i, p) in k.withIndex()) {
        out[3 * i] = p.timeSec; out[3 * i + 1] = p.midi ?: Double.NaN
        out[3 * i + 2] = if (p.guvenilir) 1.0 else if (p.kapandi) 2.0 else 0.0
    }
    return out
}

private fun karelerCoz(a: DoubleArray): List<PitchSample> = List(a.size / 3) { i ->
    val d = a[3 * i + 2]
    PitchSample(a[3 * i], a[3 * i + 1].takeIf { !it.isNaN() }, guvenilir = d == 1.0, kapandi = d == 2.0)
}

/** [ayarJson] boşsa ürün ayarı ([X2Ayar.URUN]); değilse {kapiAcik, perdeKaynagi} (yalnız test kancası). */
private fun x2AyariCoz(ayarJson: String): com.notauyumu.core.X2Ayarlari {
    if (ayarJson.isEmpty()) return com.notauyumu.core.X2Ayar.URUN
    @Suppress("UNCHECKED_CAST") val m = Json.parse(ayarJson) as Map<String, Any?>
    val urun = com.notauyumu.core.X2Ayar.URUN
    return urun.copy(
        kapiAcik = m["kapiAcik"] as? Boolean ?: urun.kapiAcik,
        perdeKaynagi = (m["perdeKaynagi"] as? String)?.let { com.notauyumu.core.PerdeKaynagi.valueOf(it) } ?: urun.perdeKaynagi,
    )
}

/**
 * EK3 X2 (K-045): Söyle sonrası ölçüm, durumsuz (Web Worker'da koşar; [Calisma.soyleSonrasiOlc] ile aynı zincir ve
 * aynı nota). [notaJson], [lineId], [tempoYuzde]: oturumun [Calisma] kurucusuna verilenler. [agirlik]: mn04.bin (yalnız kapı
 * açıkken; null: kapısız). [ayarJson]: boş = ürün ayarı. Dönen üçlüler [Calisma.soyleSonrasiKareleriKoy]'a verilir.
 */
@JsExport
fun soyleSonrasiKareler(notaJson: String, lineId: String, tempoYuzde: Int, kayit: FloatArray, hiz: Int, baslangicSn: Double,
                        agirlik: ByteArray?, ayarJson: String): DoubleArray {
    val score = calismaNotasi(notaJson, tempoYuzde)
    val line = score.lines.firstOrNull { it.id == lineId } ?: throw IllegalArgumentException("Parti bulunamadı: $lineId")
    if (kayit.isEmpty()) return DoubleArray(0)
    return soyleSonrasiZinciri(score, line, kayit, hiz, baslangicSn, agirlik, x2AyariCoz(ayarJson))
}

/** EK3 X0: hata paketinin dosya adı ("2026-12-03T14:05:09" → "nota-uyumu-hata-20261203-140509.zip"). */
/**
 * EK3 X2 (K-045): Söyle sonrası ölçüm ayarı (tek yer: çekirdekteki `X2Ayar`). JSON {yenidenOlcer, kapiAcik, perdeKaynagi}.
 * Web kaydı yalnız yenidenOlcer iken (ya da geliştirici kipinde) tutar, ağırlığı yalnız kapiAcik iken yükler.
 */
@JsExport
fun x2Ayari(): String = com.notauyumu.core.X2Ayar.URUN.let {
    Json.write(linkedMapOf("yenidenOlcer" to it.yenidenOlcer, "kapiAcik" to it.kapiAcik, "perdeKaynagi" to it.perdeKaynagi.name))
}

@JsExport
fun hataDosyaAdi(tarihIso: String): String = com.notauyumu.core.hata.HataPaketi.dosyaAdi(tarihIso)

/** G7 §4.2: puan rengi ("yesil" | "sari" | "kirmizi"), Android ile aynı kural (PuanRengi, PUANLAMA.md "Renk kuralı"). */
@JsExport
fun puanRengi(oran: Double): String = com.notauyumu.core.PuanRengi.of(oran).name.lowercase()

/** Otomatik gecikme ölçümünde biplerin başlangıçları (sn) ve perdesi (Android ile aynı: GecikmeOlcumu). */
@JsExport
fun gecikmeBipleri(): DoubleArray = (com.notauyumu.core.GecikmeOlcumu.beklenen() + com.notauyumu.core.GecikmeOlcumu.BIP_MIDI.toDouble()).toDoubleArray()

/** [zamanlar] telafisiz eser zamanları, [midiler] perdeler (NaN = sessiz). Gecikme (ms) ya da ölçülemediyse -1. */
@JsExport
fun gecikmeHesapla(zamanlar: DoubleArray, midiler: DoubleArray): Int =
    com.notauyumu.core.GecikmeOlcumu.hesapla(zamanlar.indices.map { com.notauyumu.core.PitchSample(zamanlar[it], midiler[it].takeIf { m -> !m.isNaN() }) })?.gecikmeMs ?: -1

/** Hoparlör kalibrasyonu için çalınacak sinyal (örnek hızı [sr]). */
@JsExport
fun kalibrasyonSinyali(sr: Int): FloatArray = com.notauyumu.core.hoparlor.Kalibrasyon.sinyal(sr)

/** Dokunarak tempo verme (♩/dk). */
@JsExport
class DokunTempo {
    private val t = com.notauyumu.core.TapTempo()
    /** [zamanSn] dokunuş anı; en az 3 dokunuştan sonra ♩/dk, öncesinde NaN. */
    fun dokun(zamanSn: Double): Double = t.tap(zamanSn) ?: Double.NaN
    val sayi: Int get() = t.count
}

/** Mikrofon bloklarından perde ölçümü (Android ile aynı ayarlar). */
@JsExport
class PerdeBulucu(girisHizi: Int) {
    private val t = PitchTracker(girisHizi)
    val pencereSn: Double get() = t.windowSec
    /** Ölçümler: [giriş örnek sırası (pencere sonu), midi ya da NaN] çiftleri. */
    fun isle(blok: FloatArray): DoubleArray = t.push(blok)
    fun sifirla() = t.reset()
}

/** Görev 7 §6.3: mikrofon seviyesi [gürültü tabanı, ses] (dBFS); Android ile aynı hesap. */
@JsExport
fun cihazSeviye(sessiz: FloatArray, sesli: FloatArray, ornekHizi: Int): Array<Double> =
    com.notauyumu.core.CihazKontrolu.seviye(sessiz, sesli, ornekHizi).let { arrayOf(it.gurultuTabaniDbfs, it.sesDbfs) }

/**
 * Görev 7 §6.3: web ölçümlerinden rapor. [girdi] JSON: platform, cihaz, sistem, uygulama, tarih; isteğe bağlı
 * mikrofon [taban, ses], hoparlorMikrofonMs, cikislar, kulaklikVar, dinleGecikmeMs, ekranHz, kareler (ms), atlanan.
 * Dönüş: [rapor JSON, okunur özet].
 */
@JsExport
fun cihazRaporu(girdi: String): Array<String> {
    val C = com.notauyumu.core.CihazKontrolu
    val o = Json.parse(girdi) as Map<*, *>
    fun s(k: String) = o[k] as? String ?: "?"
    fun d(k: String) = (o[k] as? Number)?.toDouble()
    val mik = (o["mikrofon"] as? List<*>)?.mapNotNull { (it as? Number)?.toDouble() }?.takeIf { it.size == 2 }
    val kareler = (o["kareler"] as? List<*>)?.mapNotNull { (it as? Number)?.toDouble() }.orEmpty()
    val r = com.notauyumu.core.CihazKontrolu.Rapor(
        s("platform"), s("cihaz"), s("sistem"), s("uygulama"), s("tarih"),
        mikrofon = mik?.let { com.notauyumu.core.CihazKontrolu.Seviye(it[0], it[1]) },
        hoparlorMikrofonMs = d("hoparlorMikrofonMs")?.let { kotlin.math.round(it).toInt() },
        cikislar = (o["cikislar"] as? List<*>)?.filterIsInstance<String>().orEmpty(),
        kulaklikVar = o["kulaklikVar"] as? Boolean,
        dinleGecikmeMs = d("dinleGecikmeMs"),
        ekranHz = d("ekranHz") ?: C.yenilemeHizi(kareler),
        akicilik = C.akicilik(kareler),
        atlanan = (o["atlanan"] as? List<*>)?.filterIsInstance<String>().orEmpty(),
    )
    return arrayOf(C.json(r), C.ozet(r))
}
