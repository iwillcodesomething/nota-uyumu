package com.notauyumu.studio.ui

import android.content.Context
import com.notauyumu.core.Note
import com.notauyumu.core.kontrol.BolumOlcusu
import com.notauyumu.core.kontrol.BolumRitim
import com.notauyumu.core.kontrol.GecmisNoktasi
import com.notauyumu.core.kontrol.GenelTon
import com.notauyumu.core.kontrol.GriNeden
import com.notauyumu.core.kontrol.HataTuru
import com.notauyumu.core.kontrol.KontrolHatasi
import com.notauyumu.core.kontrol.KontrolNotasi
import com.notauyumu.core.kontrol.KontrolSonucu
import com.notauyumu.core.kontrol.NotaDurumu
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.R
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Ölçü ölçü listesinin bir satırı. [hata] yalnız hata/uyarı satırında; gri satırda [nota] vardır. [uyari]: K-072 bölüm
 * ritim uyarısı (ERKEN/GEC; birkaç notalık bölüm, nota kırmızısı değil): turuncu gösterilir (R-3).
 */
internal data class HataSatiri(
    val olcu: Int,
    val notaIndeksi: Int,
    val metin: String,
    val gri: Boolean,
    val hata: KontrolHatasi?,
    val nota: KontrolNotasi?,
    val uyari: Boolean = false,
    /** Listede benzersiz satır kimliği (K-079): LazyColumn anahtarı, seçim, işaret, A/B ve porte dokunuşu bununla. */
    val kimlik: String = "$notaIndeksi:$olcu",
    /** Satırdaki bütün hata türleri (birincil önce, sonra [KontrolHatasi.ekler]); gri satırda boş. */
    val turler: List<HataTuru> = listOfNotNull(hata?.tur) + hata?.ekTurler.orEmpty(),
) {
    /** A/B dinlemede kayıttan alınacak dilim (sn; birleşik satırda bütün hataları kapsar); yoksa null. */
    val kayitAraligi: Pair<Double, Double>?
        get() = hata?.let { listOf(it) + it.ekler }?.filter { it.tur != HataTuru.EKSIK_NOTA }?.takeIf { it.isNotEmpty() }
            ?.let { l -> l.minOf { it.kayitBasSn } to l.maxOf { it.kayitSonSn } }
            ?: nota?.let { n -> if (n.kayitBasSn != null && n.kayitSonSn != null) n.kayitBasSn!! to n.kayitSonSn!! else null }
}

/** Sonuç ekranının üst özeti. [dogruYuzde] null: puan yok (değerlendirilen nota yok ya da eşlik nedeniyle güvenilmez). */
internal data class KontrolOzeti(
    val dogruYuzde: Int?,
    val degerlendirilemeyenYuzde: Int,
    val tonCumlesi: String?,
    val eslikGuvenilmez: Boolean,
    val olcuBas: Int?,
    val olcuSon: Int?,
    val hataSayisi: Int,
    val dogru: Int,
    val hatali: Int,
    val gri: Int,
)

/**
 * v5 F3: sonuç modelinden kullanıcıya gösterilen Türkçe metinler. Teknik terim yok: cent yerine "yarım ses", "biraz pes";
 * metinler strings_kontrol.xml'den. Birim testi: KontrolMetniTest.
 */
internal object KontrolMetni {
    private val TR: Locale = Locale.forLanguageTag("tr-TR")

    /** 35 centten azı "biraz"; öbürü ses sayısı (100 cent = yarım ses). */
    fun miktar(ctx: Context, cent: Double): String {
        val c = abs(cent)
        if (c < 35.0) return ctx.getString(R.string.kontrol_miktar_biraz)
        val yarimler = (c / 100.0).roundToInt().coerceAtLeast(1)
        return when {
            yarimler == 1 -> ctx.getString(R.string.kontrol_miktar_yarim)
            yarimler % 2 == 0 -> ctx.getString(R.string.kontrol_miktar_tam, yarimler / 2)
            else -> ctx.getString(R.string.kontrol_miktar_bucuk, yarimler / 2)
        }
    }

    private fun yon(ctx: Context, y: Int) = ctx.getString(if (y < 0) R.string.kontrol_yon_pes else R.string.kontrol_yon_tiz)

    fun saniye(ms: Double): String = String.format(TR, "%.1f", abs(ms) / 1000.0)

    fun griNeden(ctx: Context, n: GriNeden?): String = ctx.getString(when (n) {
        GriNeden.GURULTU -> R.string.kontrol_gri_gurultu
        GriNeden.ESLIK -> R.string.kontrol_gri_eslik
        GriNeden.SESSIZ -> R.string.kontrol_gri_sessiz
        GriNeden.KISA_NOTA -> R.string.kontrol_gri_kisa
        GriNeden.KAYNAK_BELIRSIZ -> R.string.kontrol_gri_belirsiz
        GriNeden.OLCULEMEDI, null -> R.string.kontrol_gri_olculemedi
    })

    /** Notanın ölçüdeki sırası (1 tabanlı). Parti notaları yoksa 1. */
    fun siraOlcude(hatNotalari: List<Note>?, notaIndeksi: Int, olcu: Int): Int {
        val n = hatNotalari ?: return 1
        if (notaIndeksi !in n.indices) return 1
        val hedefOlcu = n[notaIndeksi].measureIndex.takeIf { it > 0 } ?: olcu
        return (0..notaIndeksi).count { n[it].measureIndex == hedefOlcu }.coerceAtLeast(1)
    }

    /** "12" ya da "12–14". */
    fun olcuMetni(bas: Int, son: Int): String = if (son > bas) "$bas–$son" else "$bas"

    /**
     * ERKEN/GEC K-072'den beri bölüm ritim uyarısıdır; [tur] sonuçtan [BolumRitim.tur] ile (verilmezse yönden: acele /
     * sürükleme).
     */
    fun hataMetni(ctx: Context, h: KontrolHatasi, sira: Int, tur: BolumRitim.Tur? = null): String = when (h.tur) {
        HataTuru.PERDE -> ctx.getString(R.string.kontrol_h_perde, h.olcuBas, sira, miktar(ctx, h.miktarCent ?: 0.0), yon(ctx, h.yon))
        HataTuru.OKTAV -> ctx.getString(R.string.kontrol_h_oktav, h.olcuBas, sira, yon(ctx, h.yon))
        HataTuru.ERKEN, HataTuru.GEC -> {
            val t = tur ?: if (h.tur == HataTuru.ERKEN) BolumRitim.Tur.ACELE else BolumRitim.Tur.SURUKLEME
            ctx.getString(when (t) {
                BolumRitim.Tur.ACELE -> R.string.kontrol_h_acele
                BolumRitim.Tur.SURUKLEME -> R.string.kontrol_h_surukleme
                BolumRitim.Tur.ERKEN_GIRIS -> R.string.kontrol_h_erken
                BolumRitim.Tur.GEC_GIRIS -> R.string.kontrol_h_gec
            }, olcuMetni(h.olcuBas, h.olcuSon), saniye(h.miktarMs ?: 0.0))
        }
        HataTuru.EKSIK_NOTA -> ctx.getString(R.string.kontrol_h_eksik, h.olcuBas, sira)
        HataTuru.FAZLA_NOTA -> ctx.getString(R.string.kontrol_h_fazla, h.olcuBas)
    }

    /** Birleşik satırda ek hatanın kısa metni ("fazladan nota", "yarım ses pes" …). Web: kontrol-tur.ts ekMetni. */
    fun ekMetni(ctx: Context, s: KontrolSonucu, h: KontrolHatasi): String = when (h.tur) {
        HataTuru.PERDE -> ctx.getString(R.string.kontrol_ek_perde, miktar(ctx, h.miktarCent ?: 0.0), yon(ctx, h.yon))
        HataTuru.OKTAV -> ctx.getString(R.string.kontrol_ek_oktav, yon(ctx, h.yon))
        HataTuru.EKSIK_NOTA -> ctx.getString(R.string.kontrol_ek_eksik)
        HataTuru.ERKEN, HataTuru.GEC -> ctx.getString(when (BolumRitim.tur(s, h)) {
            BolumRitim.Tur.ACELE -> R.string.kontrol_ek_acele
            BolumRitim.Tur.SURUKLEME -> R.string.kontrol_ek_surukleme
            BolumRitim.Tur.ERKEN_GIRIS -> R.string.kontrol_ek_erken
            BolumRitim.Tur.GEC_GIRIS -> R.string.kontrol_ek_gec
        })
        HataTuru.FAZLA_NOTA -> ctx.getString(R.string.kontrol_ek_fazla)
    }

    /**
     * Ölçü sırasına dizili hata ve gri satırlar. K-079: bir nota konumu (nota + ölçü) listede EN FAZLA bir satır; aynı
     * notaya düşen hatalar ([KontrolSonucu.tekillestir]) ve gri tek satırda birleşir (hata birincil, ek türler metne " + "
     * ile; hiçbir tür kaybolmaz). Her satırın [HataSatiri.kimlik]'i benzersizdir. Eşlik nedeniyle güvenilmezse liste yoktur.
     */
    fun satirlar(ctx: Context, s0: KontrolSonucu, hatNotalari: List<Note>?): List<HataSatiri> {
        if (s0.eslikNedeniyleGuvenilmez) return emptyList()
        val s = s0.tekillestir()
        val notaBilgi = s.notalar.associateBy { it.notaIndeksi to it.olcu }
        val out = LinkedHashMap<String, HataSatiri>()
        fun yeniKimlik(k: String): String { var x = k; while (x in out) x += "'"; return x }
        for (h in s.hatalar) {
            val ilk = h.notaIndeksleri.firstOrNull() ?: -1
            val ritim = h.tur == HataTuru.ERKEN || h.tur == HataTuru.GEC
            var metin = hataMetni(ctx, h, siraOlcude(hatNotalari, ilk, h.olcuBas), if (ritim) BolumRitim.tur(s, h) else null)
            val fazla = h.ekler.count { it.tur == HataTuru.FAZLA_NOTA }
            val fazlaMetni = ctx.getString(R.string.kontrol_ek_fazla)
            for (m in h.ekler.map { ekMetni(ctx, s, it) }.distinct())
                metin = ctx.getString(R.string.kontrol_h_birlesik, metin, if (m == fazlaMetni && fazla > 1) ctx.getString(R.string.kontrol_ek_fazla_cok, fazla) else m)
            val kimlik = yeniKimlik("$ilk:${h.olcuBas}")
            out[kimlik] = HataSatiri(h.olcuBas, ilk, metin, false, h, notaBilgi[ilk to h.olcuBas], uyari = ritim, kimlik = kimlik)
        }
        for (n in s.notalar.filter { it.durum == NotaDurumu.DEGERLENDIRILEMEDI }) {
            val k = "${n.notaIndeksi}:${n.olcu}"
            val var0 = out[k]
            if (var0 != null) {
                out[k] = var0.copy(metin = ctx.getString(R.string.kontrol_h_birlesik, var0.metin, ctx.getString(R.string.kontrol_ek_gri, griNeden(ctx, n.griNeden))), nota = n)
                continue
            }
            val kimlik = yeniKimlik(k)
            out[kimlik] = HataSatiri(n.olcu, n.notaIndeksi, ctx.getString(R.string.kontrol_h_gri, n.olcu, siraOlcude(hatNotalari, n.notaIndeksi, n.olcu), griNeden(ctx, n.griNeden)),
                true, null, n, kimlik = kimlik)
        }
        return out.values.sortedWith(compareBy({ it.olcu }, { it.notaIndeksi }))
    }

    /** Ton cümlesi; [mutlak] değerlendirmede notalar düzeltilmediği için başka cümle (web tonCumlesiAyarli ile aynı). */
    fun tonCumlesi(ctx: Context, ton: GenelTon?, mutlak: Boolean = false): String? {
        ton ?: return null
        return when {
            abs(ton.kaymaCent) < 10.0 -> ctx.getString(R.string.kontrol_ton_dogru)
            ton.kaymaCent < 0 -> ctx.getString(if (mutlak) R.string.kontrol_ton_pes_mutlak else R.string.kontrol_ton_pes, miktar(ctx, ton.kaymaCent))
            else -> ctx.getString(if (mutlak) R.string.kontrol_ton_tiz_mutlak else R.string.kontrol_ton_tiz, miktar(ctx, ton.kaymaCent))
        }
    }

    // ---------------------------------------------------------------- v5 hikâye 5: yavaş kayma (web kontrol-tur kayma ile aynı)

    /** Çekirdek TonKestirimi: ton(t) = kaymaCent + egimCentDk / 60 · t (t kayıt saniyesi, cent). */
    fun tonDegeri(ton: GenelTon, t: Double): Double = ton.kaymaCent + ton.egimCentDk / 60.0 * t

    /** Grafikte bir nota: kayıt ortası (sn) ve yazılı perdeden sapması (cent; ton düzeltmesi geri eklenmiş). */
    data class KaymaNoktasi(val t: Double, val cent: Double, val durum: NotaDurumu)
    data class Kayma(val noktalar: List<KaymaNoktasi>, val bas: Double, val son: Double, val tonBas: Double, val tonSon: Double)

    /** Kaba hata (yanlış nota, oktav) grafiği ezmesin: çekirdek TonKestirimi.KABA_CENT ile aynı sınır. */
    const val KAYMA_KABA_CENT = 150.0

    /**
     * Yavaş kayma grafiğinin verisi. Sonuçtaki nota sapmaları ton düzeltmesinden SONRADIR (göreli); grafik ham sapmayı
     * gösterir: sapma + ton(t). [mutlak] değerlendirmede düzeltme yapılmadığından sapma olduğu gibidir. Ton yoksa, eşlik
     * nedeniyle güvenilmezse ya da 3'ten az ölçülmüş nota varsa null.
     */
    fun kayma(s: KontrolSonucu, mutlak: Boolean = false): Kayma? {
        val ton = s.ton ?: return null
        if (s.eslikNedeniyleGuvenilmez) return null
        val noktalar = s.notalar.mapNotNull { n ->
            val c = n.sapmaCent; val b = n.kayitBasSn; val e = n.kayitSonSn
            if (n.durum == NotaDurumu.DEGERLENDIRILEMEDI || c == null || b == null || e == null) return@mapNotNull null
            val t = (b + e) / 2
            KaymaNoktasi(t, c + if (mutlak) 0.0 else tonDegeri(ton, t), n.durum)
        }.filter { abs(it.cent) <= KAYMA_KABA_CENT }.sortedBy { it.t }
        if (noktalar.size < 3) return null
        val bas = noktalar.first().t; val son = noktalar.last().t
        return Kayma(noktalar, bas, son, tonDegeri(ton, bas), tonDegeri(ton, son))
    }

    /** "perden doğru" ya da "yarım ses pes" gibi (10 centten az sapma doğru sayılır, [tonCumlesi] ile aynı). */
    fun tonDurumu(ctx: Context, cent: Double): String =
        if (abs(cent) < 10.0) ctx.getString(R.string.kontrol_kayma_dogru)
        else ctx.getString(if (cent < 0) R.string.kontrol_kayma_pes else R.string.kontrol_kayma_tiz, miktar(ctx, cent))

    /** Grafiğin altındaki cümle: başta/sonda ton; kayıt boyunca ≥ 15 cent değiştiyse yön. */
    fun kaymaCumlesi(ctx: Context, k: Kayma): String {
        val fark = k.tonSon - k.tonBas
        val ek = ctx.getString(when {
            fark <= -15.0 -> R.string.kontrol_kayma_peslesti
            fark >= 15.0 -> R.string.kontrol_kayma_tizlesti
            else -> R.string.kontrol_kayma_sabit
        })
        return ctx.getString(R.string.kontrol_kayma_ozet, tonDurumu(ctx, k.tonBas), tonDurumu(ctx, k.tonSon), ek)
    }

    fun ozet(ctx: Context, s: KontrolSonucu, mutlak: Boolean = false): KontrolOzeti {
        val y = s.yer as? YerSonucu.Bulundu
        val puanVar = !s.eslikNedeniyleGuvenilmez
        return KontrolOzeti(
            dogruYuzde = if (puanVar) s.dogruOrani?.let { (it * 100).roundToInt() } else null,
            degerlendirilemeyenYuzde = (s.degerlendirilemeyenOrani * 100).roundToInt(),
            tonCumlesi = if (puanVar) tonCumlesi(ctx, s.ton, mutlak) else null,
            eslikGuvenilmez = s.eslikNedeniyleGuvenilmez,
            olcuBas = y?.olcuBas, olcuSon = y?.olcuSon,
            hataSayisi = s.hatalar.size,
            dogru = s.notalar.count { it.durum == NotaDurumu.DOGRU },
            hatali = s.notalar.count { it.durum == NotaDurumu.HATALI },
            gri = s.notalar.count { it.durum == NotaDurumu.DEGERLENDIRILEMEDI },
        )
    }

    // ---------------------------------------------------------------- v5 F5: geçmiş, önce/sonra, rozet

    fun tarih(ms: Long): String = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, TR).format(java.util.Date(ms))

    private fun yuzde(d: Double) = (d * 100).roundToInt()

    /** Önce/sonra sütununun satırları: doğru oranı (yoksa dürüst ileti), değerlendirilemeyen oranı ayrı, hata sayısı. */
    fun hucre(ctx: Context, o: BolumOlcusu): List<String> = listOfNotNull(
        o.dogruOrani?.let { ctx.getString(R.string.kontrol_hucre_dogru, yuzde(it)) } ?: ctx.getString(R.string.kontrol_hucre_dogru_yok),
        ctx.getString(R.string.kontrol_hucre_gri, yuzde(o.degerlendirilemeyenOrani)),
        ctx.getString(R.string.kontrol_hucre_hata, o.hataSayisi),
    )

    fun olcuAraligi(ctx: Context, r: IntRange): String =
        if (r.first == r.last) ctx.getString(R.string.kontrol_calis_tek, r.first) else ctx.getString(R.string.kontrol_calis_aralik, r.first, r.last)

    /** Geçmiş satırı: puan yoksa "hesaplanamadı" denir, gri oranı yine ayrı yazılır. */
    fun zamanSatiri(ctx: Context, n: GecmisNoktasi): String {
        val gri = yuzde(n.olcu.degerlendirilemeyenOrani)
        return n.olcu.dogruOrani?.let { ctx.getString(R.string.kontrol_zaman_satir, tarih(n.tarih), n.olcuBas, n.olcuSon, yuzde(it), gri) }
            ?: ctx.getString(R.string.kontrol_zaman_satir_yok, tarih(n.tarih), n.olcuBas, n.olcuSon, gri)
    }

    /** Kitaplıkta eserin altında: "Son kontrol: %80 doğru, 4 Ara 2026" (puan yoksa yalnız tarih). */
    fun rozet(ctx: Context, s: KontrolSonucu, tarihMs: Long): String {
        val d = if (s.eslikNedeniyleGuvenilmez) null else s.dogruOrani
        return if (d == null) ctx.getString(R.string.kontrol_rozet_yok, tarih(tarihMs)) else ctx.getString(R.string.kontrol_rozet, yuzde(d), tarih(tarihMs))
    }
}
