package com.notauyumu.core

import com.notauyumu.core.hoparlor.HedefliPerde
import kotlin.math.abs

/** YIN'in hedefe (ya da oktavına) bu kadar (cent) yakın ölçümü doğrudan kabul edilir. */
const val YIN_KABUL_CENT = 150.0

/**
 * EK3 X2.1 (teşhis): [HedefliAkis.karar]'ın hangi daldan çıktığı. Davranışı değiştirmez; ölçüm testleri bir karenin
 * puana hangi yoldan girdiğini göstermek için okur.
 */
enum class HedefliYol {
    /** O anda söylenecek nota yok (sus); YIN olduğu gibi. */
    HEDEF_YOK,
    /** YIN hedefe ya da oktavına [YIN_KABUL_CENT] yakın; YIN kabul edildi. */
    YIN_KABUL,
    /** Pencere henüz dolmadı; YIN olduğu gibi. */
    ISINMA,
    /** YIN uzak ya da yok; hedefli kanıt hedefte ses buldu (hedefin perdesi yazılır). */
    HEDEFLI_BULDU,
    /** Hedefli kanıt karar veremedi (maskeleme): değerlendirilemedi. */
    HEDEFLI_BELIRSIZ,
    /** YIN de hedefli kanıt da ses bulmadı. */
    SES_YOK,
    /** Hedefte ses yok ama YIN uzak bir perde ölçtü: koristin yanlış perdesi sayıldı. */
    YIN_UZAK,
    /** EK3 X2 (K-040 madde 2, K-043): kare kapısı bu anki sesi koristin değil dedi; ölçüm değerlendirilemedi (R-3). */
    KAPI,
}

/**
 * EK3 X2 (K-040 madde 2, K-043): hedef notaya bakmayan kare kapısı. [yabanci] kaydın [tKayitSn] anındaki sesin koriste ait
 * olmadığına (konuşma, TV, başka şarkıcı) karar verirse o anda ölçülen perde puana girmez, "değerlendirilemedi" olur; kırmızı
 * olmaz (R-3). Sessizlik kapıdan etkilenmez: ölçüm zaten ses yok diyorsa olduğu gibi kalır (koristin susması gerçek hatadır,
 * R-2). Y-1'den farkı: Y-1 hedefte ses yoksa ölçmüyordu (hedefe bakan kural); kapı yalnız sesin türüne bakar.
 */
fun interface KareKapisi {
    fun yabanci(tKayitSn: Double): Boolean
}

/**
 * Görev 5 T1: hedef bilgili, çok perdeli perde kararı (kulaklıklı ve eşliksiz söyleme; Android, web ve ölçüm aynı kod).
 *
 * Kör YIN tek bir "en baskın" perde bulur; mikrofonda ya da kayıtta başka sesler de varsa (alıştırma kayıtlarında öbür
 * partiler) ona kayabilir. Birleşik karar:
 * - YIN'in bulduğu perde hedefe ya da hedefin bir oktav altına/üstüne [YIN_KABUL_CENT] yakınsa YIN kullanılır (temiz
 *   seste daha hassastır; oktav farkı K-018'e göre hata sayılır, hedefli kanıt alttan oktavı göremez).
 * - Değilse (ses yok, başka bir sese kaymış ya da gerçekten yanlış) hedefli kanıt kullanılır ([HedefliPerde]): o an
 *   söylenmesi gereken notanın harmonik bantlarında (±130 cent arama, ±12 oktav adayı) kanıt aranır, notadan bilinen
 *   öbür partilerin o anki perdelerinin harmonikleriyle çakışan bantlar hesaba katılmaz. Hedef parti başka bir partiyle
 *   aynı perdede ya da oktavda olduğu için yeterli serbest bant kalmazsa ölçüm "değerlendirilemedi"
 *   ([PitchSample.guvenilir] = false) olur ve puana katılmaz.
 *
 * Akış hâlinde: [ekle] mikrofon bloklarını alır (giriş hızı; 32 kHz ve üstü YIN'deki gibi ikiye seyreltilir, son
 * [pencere] örnek tutulur), [karar] o anın YIN ölçümüne kuralı uygular. [parti]: söylenen parti; [obur]: öbür
 * partilerin notaları (eser zamanında).
 */
class HedefliAkis(
    girisHizi: Int,
    private val parti: VoiceLine,
    obur: List<Note>,
    /** Öbür partilerin kaç harmoniği "dolu" sayılır (insan sesi; hoparlör sentezinden az). */
    calanHarmonik: Int = 6,
) {
    private val seyrelt = if (girisHizi >= 32000) 2 else 1
    val sr = girisHizi / seyrelt
    private val bulucu = HedefliPerde(sr, null, calanHarmonik = calanHarmonik)
    val pencere = bulucu.pencere
    private val notalar = parti.notes.sortedBy { it.startSec }
    private val oburSirali = obur.sortedBy { it.startSec }
    private val halka = FloatArray(pencere)
    private var yazilan = 0L
    private var bekleyen = Float.NaN
    private val buf = FloatArray(pencere)
    private var sonKareT = Double.NEGATIVE_INFINITY

    /** Son [karar]'ın dalı (EK3 X2.1 teşhisi; davranışı etkilemez). */
    var sonYol: HedefliYol = HedefliYol.HEDEF_YOK
        private set

    /** Mikrofon bloğu (giriş hızında). */
    fun ekle(blok: FloatArray) {
        for (x in blok) {
            if (seyrelt == 2) {
                if (bekleyen.isNaN()) { bekleyen = x; continue }
                yaz((bekleyen + x) / 2f); bekleyen = Float.NaN
            } else yaz(x)
        }
    }

    private fun yaz(x: Float) { halka[(yazilan % pencere).toInt()] = x; yazilan++ }

    private fun hedefler(t: Double): IntArray = notalar.filter { it.startSec <= t && it.endSec > t }.map { it.midi }.toIntArray()

    private fun oburAt(t: Double): IntArray {
        val yarim = pencere / 2.0 / sr
        return oburSirali.filter { it.startSec < t + yarim && it.endSec > t - yarim }.map { it.midi }.distinct().toIntArray()
    }

    /** [t] eser zamanında YIN [yin] (null: ses yok) ölçtü; son [pencere] örneğe bakarak birleşik karar. */
    fun karar(t: Double, yin: Double?): PitchSample {
        val h = hedefler(t)
        if (h.isEmpty()) { sonYol = HedefliYol.HEDEF_YOK; return PitchSample(t, yin, true) }
        if (yin != null && h.any { m -> intArrayOf(0, -12, 12).any { o -> abs((yin - m - o) * 100) <= YIN_KABUL_CENT } }) { sonYol = HedefliYol.YIN_KABUL; return PitchSample(t, yin, true) }
        if (yazilan < pencere) { sonYol = HedefliYol.ISINMA; return PitchSample(t, yin, true) }
        val bas = (yazilan % pencere).toInt()
        for (k in 0 until pencere) buf[k] = halka[(bas + k) % pencere]
        val adim = if (sonKareT.isInfinite()) 0.023 else (t - sonKareT).coerceIn(0.005, 0.1)
        sonKareT = t
        val k = bulucu.kare(buf, null, h, oburAt(t), adim)
        // Hedefte ses bulundu (YIN arka plana kaymış) ya da karar verilemedi (maskeleme): hedefli sonuç.
        // Hedefte güvenle ses yok ama YIN bir perde ölçtü: şarkıcı başka bir perdede söylüyor; YIN'in ölçümü (hata ve
        // canlı gösterge için gerekli).
        if (k.midi != null || !k.guvenilir || yin == null) {
            sonYol = when { !k.guvenilir -> HedefliYol.HEDEFLI_BELIRSIZ; k.midi != null -> HedefliYol.HEDEFLI_BULDU; else -> HedefliYol.SES_YOK }
            return PitchSample(t, k.midi, k.guvenilir)
        }
        sonYol = HedefliYol.YIN_UZAK
        return PitchSample(t, yin, true)
    }
}

/** EK3 X2.3: kör perde kaynağı ([HedefliAkis.karar]'a giden "yin" değeri). Ölçümle karar verilene kadar varsayılan YIN. */
enum class PerdeKaynagi { YIN, SWIFTF0 }

/**
 * Bütün bir kaydı [HedefliAkis] ile ölçer (gerçek kayıt ölçümleri; uygulamanın akışıyla aynı sıra ve zaman eşlemesi:
 * YIN ölçümü pencerenin ortasına yazılır, hedefli pencere o ana kadar gelen son örneklerdir).
 */
class HedefliOlcer(
    val sr: Int,
    private val parti: VoiceLine,
    private val obur: List<Note>,
    private val baslangicSn: Double = 0.0,
    private val calanHarmonik: Int = 6,
    /** YIN: PitchTracker (medyan 5). SWIFTF0: aynı zaman ızgarasında, en yakın SwiftF0 karesi (güven ≥ 0,5; değilse ses yok). */
    private val kaynak: PerdeKaynagi = PerdeKaynagi.YIN,
    /** Hedefe bakmayan kare kapısı (null: kapı yok, eski davranış). */
    private val kapi: KareKapisi? = null,
    /**
     * EK3 X2 (Söyle sonrası ölçüm): giriş örnek sırası → eser zamanı (ör. [ZamanliSes.zaman]; çalma hızı %100 değilse ya
     * da oturumda atlama varsa doğrusal değildir). null: eser zamanı = örnek / sr + [baslangicSn] (eski davranış). Kapı ve
     * SwiftF0 her durumda kayıt zamanını (örnek / sr) kullanır.
     */
    private val eserZamani: ((Double) -> Double)? = null,
    /** Önceden hesaplanmış SwiftF0 çıktısı (kapı da kullanıyorsa iki kez hesaplanmasın); null: gerekirse burada hesaplanır. */
    private val swiftF0: SwiftF0Sonuc? = null,
    /**
     * X5.2 (a): ölçüm ızgarası SwiftF0'ın kendi kareleri (16 ms; YIN'in 23 ms'si yerine). Perde SwiftF0'dan (kaynak ne olursa
     * olsun); hedefli pencere karenin merkezine ortalanır. false: eski ızgara (bit bit aynı).
     */
    private val swiftIzgara: Boolean = false,
    /**
     * K-065 bas aralığı (BAS_CAPRAZ, varsayılan kapalı: null): ölçülen perdesi bas aralığında ([BAS_UST_MIDI] altı) olan
     * karede YIN ve SwiftF0 (oktav katlanarak) bu kadar centten fazla ayrışırsa kare değerlendirilemedi olur. Yazılı hedefe
     * bakılmaz. Yalnız eski ızgarada ([swiftIzgara] = false).
     */
    private val basCapraz: Double? = null,
    /**
     * Bas üç yöntem (ön-kayıt bas-uc-yontem-onkayit.md; varsayılan kapalı: [BasAyar.KAPALI] bit bit eski davranış): bas
     * aralığındaki karede [HedefliAkis.karar]'a giden kör kestirim uzun pencereden (yöntem 2) ve/veya spektrumun harmonik
     * yapısıyla doğrulanmış temelden (yöntem 1). Yalnız eski ızgarada ([swiftIzgara] = false).
     */
    private val bas: BasAyar = BasAyar.KAPALI,
    /**
     * K-082 M (varsayılan kapalı: null, bit bit eski davranış): SwiftF0 perde kaynağında kör perde, karenin tek SwiftF0 perdesi
     * yerine çok adaylı izden ([CokAday.sec]; hedefe bakmaz). Aynı SwiftF0 kare indisi; yalnız eski ızgarada.
     */
    private val korIz: CokAday.Iz? = null,
) {
    private val partiBas = BasAraligi.basPartisi(parti)
    private val partiSirali = parti.notes.sortedBy { it.startSec }

    /**
     * Bas üç yöntem: [kor0] kör kestirim, [ornek] karenin merkez örneği (kayıt), [t] eser zamanı, [tk] kayıt zamanı.
     * Yazılı nota yalnız kapsam ve pencerenin nota sınırı için; değeri karara girmez.
     */
    private fun basKor(ses: FloatArray, kor0: Double?, ornek: Double, t: Double, tk: Double, sw: SwiftF0Sonuc?): Double? {
        if (kor0 == null) return null
        val yazili = partiSirali.firstOrNull { it.startSec <= t && it.endSec > t }
        if (!BasAraligi.kapsamda(kor0, yazili, partiBas)) return kor0
        val d = t - tk // eser − kayıt (yerel olarak doğrusal)
        val na = yazili?.let { (it.startSec - d) * sr } ?: Double.NEGATIVE_INFINITY
        val nb = yazili?.let { (it.endSec - d) * sr } ?: Double.POSITIVE_INFINITY
        var k: Double = kor0
        bas.uzunPencere?.let { ms ->
            k = (if (kaynak == PerdeKaynagi.SWIFTF0 && sw != null) BasAraligi.uzunSwift(sw, tk, ms / 1000, na / sr, nb / sr)
                else BasAraligi.uzunYin(ses, sr, ornek, ms, na, nb)) ?: k
        }
        bas.temelOran?.let { oran ->
            val yarim = TEMEL_PENCERE_SN * sr / 2
            val a = maxOf(0.0, ornek - yarim, na).toInt(); val b = minOf(ses.size.toDouble(), ornek + yarim, nb).toInt()
            k = BasAraligi.temelDogrula(ses, a, b, sr, k, oran)
        }
        return k
    }

    /** [iz]: her kare için (ölçüm, karar dalı) — EK3 X2.1 teşhisi; null ise yalnız ölçüm. */
    fun olc(ses: FloatArray, iz: ((PitchSample, HedefliYol) -> Unit)? = null): List<PitchSample> {
        if (swiftIzgara) return olcSwift(ses, iz)
        val pt = PitchTracker(sr)
        val akis = HedefliAkis(sr, parti, obur, calanHarmonik)
        val sw = if (kaynak == PerdeKaynagi.SWIFTF0 || basCapraz != null) swiftF0 ?: SwiftF0.detect(ses, sr) else null
        val out = ArrayList<PitchSample>()
        val blok = 512
        var i = 0
        while (i < ses.size) {
            val b = ses.copyOfRange(i, minOf(ses.size, i + blok))
            akis.ekle(b)
            val y = pt.push(b)
            for (j in 0 until y.size / 2) {
                val ornek = y[2 * j] - pt.windowSec * sr / 2
                // eserZamani yokken hesap eskisiyle bit bit aynı (kayıt zamanı t − baslangicSn)
                val t = eserZamani?.invoke(ornek) ?: (ornek / sr + baslangicSn)
                val tk = if (eserZamani == null) t - baslangicSn else ornek / sr
                val yinM = y[2 * j + 1].takeIf { !it.isNaN() }
                val swM = if (sw != null) swiftPerde(sw, tk) else null
                val kor0 = if (kaynak == PerdeKaynagi.SWIFTF0) (if (korIz != null && sw != null) izPerde(sw, korIz, tk) else swM) else yinM
                val kor = if (bas.olcumAcik) basKor(ses, kor0, ornek, t, tk, sw) else kor0
                val karar = akis.karar(t, kor)
                val k0 = if (basCapraz == null) karar else basCaprazKare(karar, yinM, swM, basCapraz)
                val kapandi = kapi != null && k0.midi != null && kapi.yabanci(tk)
                val k = if (kapandi) PitchSample(t, null, false, kapandi = true, kapiOncesi = k0) else k0
                iz?.invoke(k, if (kapandi) HedefliYol.KAPI else akis.sonYol)
                out += k
            }
            i += blok
        }
        return out
    }

    /** X5.2 (a): SwiftF0 karelerinde ölçüm. Hedefli pencere ([HedefliAkis.pencere]) karenin merkezine ortalanır. */
    private fun olcSwift(ses: FloatArray, iz: ((PitchSample, HedefliYol) -> Unit)?): List<PitchSample> {
        val akis = HedefliAkis(sr, parti, obur, calanHarmonik)
        val sw = swiftF0 ?: SwiftF0.detect(ses, sr)
        val yarim = akis.pencere * (sr / akis.sr) / 2
        val out = ArrayList<PitchSample>(sw.size)
        var beslenen = 0
        for (i in 0 until sw.size) {
            val tk = sw.zamanSn[i]
            val ornek = tk * sr
            val hedef = minOf(ses.size, (ornek + yarim).toInt())
            if (hedef > beslenen) { akis.ekle(ses.copyOfRange(beslenen, hedef)); beslenen = hedef }
            val t = eserZamani?.invoke(ornek) ?: (tk + baslangicSn)
            val kor = if (sw.sesli(i) && sw.hz[i] > 0) Pitch.freqToMidi(sw.hz[i]) else null
            val k0 = akis.karar(t, kor)
            val kapandi = kapi != null && k0.midi != null && kapi.yabanci(tk)
            val k = if (kapandi) PitchSample(t, null, false, kapandi = true, kapiOncesi = k0) else k0
            iz?.invoke(k, if (kapandi) HedefliYol.KAPI else akis.sonYol)
            out += k
        }
        return out
    }

    companion object {
        /** Bas aralığının üst sınırı (MIDI, ölçülen perde): Sol3. */
        const val BAS_UST_MIDI = 55.0

        /** Bas yöntem 1: harmonik yapısına bakılan pencere (sn; nota sınırına kırpılır). */
        const val TEMEL_PENCERE_SN = 0.186

        /**
         * K-065 BAS_CAPRAZ: [k] karesinin YIN ([yin]) ve SwiftF0 ([swift]) ölçümlerinden biri bas aralığındaysa ve ikisi
         * oktav katlandıktan sonra [esikCent]'ten fazla ayrışıyorsa kare güvenilmez. İkisinden biri sessizse dokunulmaz.
         */
        fun basCaprazKare(k: PitchSample, yin: Double?, swift: Double?, esikCent: Double): PitchSample {
            if (k.midi == null || !k.guvenilir || yin == null || swift == null) return k
            if (yin >= BAS_UST_MIDI && swift >= BAS_UST_MIDI) return k
            val d = (yin - swift) * 100
            val katli = d - 1200 * kotlin.math.round(d / 1200)
            return if (abs(katli) > esikCent) k.copy(guvenilir = false) else k
        }
    }

    private fun izPerde(r: SwiftF0Sonuc, iz: CokAday.Iz, t: Double): Double? {
        if (r.size == 0) return null
        val i = kotlin.math.round(t / SwiftF0.KARE_SN).toInt().coerceIn(0, r.size - 1)
        return if (r.sesli(i) && r.hz[i] > 0) iz.midi.getOrNull(i) else null
    }

    private fun swiftPerde(r: SwiftF0Sonuc, t: Double): Double? {
        if (r.size == 0) return null
        val i = kotlin.math.round(t / SwiftF0.KARE_SN).toInt().coerceIn(0, r.size - 1)
        return if (r.sesli(i) && r.hz[i] > 0) Pitch.freqToMidi(r.hz[i]) else null
    }
}
