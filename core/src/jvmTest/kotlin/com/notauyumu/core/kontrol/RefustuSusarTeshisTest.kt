package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * K-076 tur 8a teşhisi (yalnız SUSAR_TESHIS=1; seçim değil, ön-kayıt v5-refustu-tur8a §1): susar kayıtta (ör. rd-0178,
 * partili_hoca) T (tutuşsuz) ve C3 (tutuş 0,2 + yer kuralı 1, pay 1,0) yollarında nota başına dökümü: referans → nota
 * eşlemesinin öngördüğü kayıt zamanı ↔ gerçek çalınış (dogruluk.json plan_bas), kalıntı oranı (yazılı perdede), motor
 * durumu, yeşil notalarda Σ|E|², Σβρ|Ŷ|², gürültü. Külliyat [KontrolRefustuTest] ile aynı (KONTROL_REFUSTU_DIZIN/KUME),
 * çıkarım önbelleği de aynı anahtarla. SUSAR_TESHIS_ORNEK=rd-0178[,..]; SUSAR_TESHIS_CIKTI=<dosya>;
 * SUSAR_TESHIS_EK="ad:ENV=DEĞER;..." ek yapılandırma yok (yalnız T ve C3; varyantlar KONTROL_REFUSTU_* ile ölçülür).
 */
class RefustuSusarTeshisTest {
    @Test
    fun susarTeshisi() {
        assumeTrue("SUSAR_TESHIS=1 değil", System.getenv("SUSAR_TESHIS") == "1")
        val kok = File(System.getenv("KONTROL_REFUSTU_DIZIN") ?: "../testdata-ozel/kontrol-refustu")
        val kume = System.getenv("KONTROL_REFUSTU_KUME") ?: "dev"
        val adlar = (System.getenv("SUSAR_TESHIS_ORNEK") ?: "rd-0178").split(",").map { it.trim() }
        val ka = KalintiTemizleyici.Ayar(oranEsikDb = 3.0, sizintiSinamaDb = 0.5, sinamaEslikKosulu = true,
            yesilQuantil = (System.getenv("SUSAR_TESHIS_YQ") ?: "0.9").toDouble())
        val yap = linkedMapOf(
            "T" to SembolikKontrolMotoru.Ayar(kalinti = ka),
            "C3" to SembolikKontrolMotoru.Ayar(kalinti = ka, refNotaTutusCezasi = 0.2, refYerKurali = 1, refYerPay = 1.0),
            "C3+Y" to SembolikKontrolMotoru.Ayar(kalinti = ka, refNotaTutusCezasi = 0.2, refYerKurali = 1, refYerPay = 1.0),
        )
        val sb = StringBuilder()
        for (ad in adlar) {
            val dir = File(kok, "$kume/$ad")
            @Suppress("UNCHECKED_CAST") val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            val sr = (d["sr"] as Number).toInt()
            val kayitF = File(dir, d["kayit_dosyasi"] as String)
            val ses = KontrolRefustuTest.sesOku(kayitF, sr)
            val ref = KontrolRefustuTest.sesOku(File(dir, d["referans_dosyasi"] as String), sr)
            val e: Score = ScoreCodec.decode(File(kok, "eserler/${d["eser"]}/nota.json").readText())
            val parti = d["parti"] as String
            @Suppress("UNCHECKED_CAST") val gercek = (d["notalar"] as List<Map<String, Any?>>)
            val g = KontrolGirdisi(ses, sr, e, d["eser"] as String, parti, calinanReferans = ref, calinanReferansOrnekleme = sr)
            val yazili = SembolikKontrolMotoru.yaziliNotalar(e, parti)
            sb.append("=== $ad ${d["kosul"]} ${(d["refustu"] as Map<*, *>?)?.get("tur")} parti=$parti\n")
            for ((yad, a) in yap) {
                val m = SembolikKontrolMotoru(a)
                val on = m.referansOnHizala(g)
                val h = on?.kalintiHizasi
                sb.append("--- $yad: parça=${on?.hizalama?.parcalar?.count { !it.kromaYedek }} eslem=${on?.eslem != null} benzerlik=${on?.eslem?.benzerlik?.let { "%.3f".format(it) }}\n")
                if (h == null) { sb.append("    hiza yok\n"); continue }
                for (p in h.parcalar) sb.append("    parça kayıt %.3f-%.3f ref %.3f hiz %.6f\n".format(p.kayitBas, p.kayitSon, p.referansBas, p.hiz))
                val t = KalintiTemizleyici.temizle(ses, sr, ref, sr, h, e, parti, ka)
                val temizEtiket = "kalinti-r2-q${ka.quantil}-b${ka.beta}-g${ka.gecikmeSonra}-d1" + (a.refNotaTutusCezasi?.let { "-tu$it" } ?: "")
                val c = CikarimOnbellek.al(kayitF, "refustu-$kume-$temizEtiket", ad) { Cikarim.sesten(t.ses, sr) }
                    .let { Cikarim(it.kareSn, it.kareMidi, it.notalar, EslikAlgisi.puan(t.ses, sr, it.kareSn, it.kareMidi)) }
                val tani = HashMap<String, Double>()
                val s = m.degerlendir(g, c, { _, _ -> }, tani, if (yad.endsWith("+Y")) t else t.kararAyari(ka.copy(yesilQuantil = null)), on)
                sb.append("    sizintiYok=${t.sizintiYok} disErleGuclu=%.2f yer=${s.yer} guvenilmez=${s.eslikNedeniyleGuvenilmez} yesil=${s.notalar.count { it.durum == NotaDurumu.DOGRU }} puanlanan=${s.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }}/${s.notalar.size} tani=${tani.filterKeys { it.contains("bayrak") || it.contains("kalinti") }}\n".format(t.disErleGucluDb))
                sb.append("    yazılı(idx,ölçü,midi)  gerçek_kayıt  öngörülen_kayıt  fark  oranDb(yazılı)  | motor: durum gri sapma kayıt  oranDb(ölçülen) E K G\n")
                for (y in yazili) {
                    val gk = gercek.filter { (it["nota_indeksi"] as Number).toInt() == y.indeks && (it["olcu"] as Number).toInt() == y.olcu }
                        .mapNotNull { (it["plan_bas"] as Number?)?.toDouble() }
                    val on2 = h.kayitSn(y.basSn)
                    val fark = if (gk.isNotEmpty() && on2.isNotEmpty()) on2.minOf { o -> gk.minOf { abs(it - o) } } else Double.NaN
                    val nos = t.notalar.filter { it.notaIndeksi == y.indeks && it.olcu == y.olcu }
                    val mn = s.notalar.filter { it.notaIndeksi == y.indeks && it.olcu == y.olcu }
                    val satir = StringBuilder("    (%2d,%2d,%2d) %s %s %6.3f %s".format(y.indeks, y.olcu, y.midi,
                        gk.joinToString("/") { "%.3f".format(it) }, on2.joinToString("/") { "%.3f".format(it) }, fark,
                        nos.joinToString("/") { "%.1f".format(it.yaziliOranDb) }))
                    for (n in mn) {
                        satir.append(" | ${n.durum} ${n.griNeden ?: "-"} ${n.sapmaCent?.let { "%.0f".format(it) } ?: "-"} ${n.kayitBasSn?.let { "%.3f".format(it) }}-${n.kayitSonSn?.let { "%.3f".format(it) }}")
                        if (n.kayitBasSn != null && n.kayitSonSn != null) {
                            val midi = y.midi + (n.sapmaCent ?: 0.0) / 100
                            val b = t.bilesenler(n.kayitBasSn, n.kayitSonSn, midi)
                            satir.append(" oran=%.2f E=%.3g K=%.3g G=%.3g".format(t.oranDb(n.kayitBasSn, n.kayitSonSn, midi), b[0], b[1], b[2]))
                            satir.append(" yOran=%.2f E/Y=%.1fdB %s".format(t.yesilOranDb(n.kayitBasSn, n.kayitSonSn, midi),
                                10 * kotlin.math.log10(b[0] / t.sizintiGucu(n.kayitBasSn, n.kayitSonSn, midi)), rhoMetni(t, midi)))
                            if (n.durum == NotaDurumu.DOGRU) satir.append("  <== YEŞİL")
                        }
                    }
                    sb.append(satir).append('\n')
                }
            }
        }
        val metin = sb.toString()
        println(metin)
        System.getenv("SUSAR_TESHIS_CIKTI")?.let { File(it).writeText(metin) }
    }

    /** Temel ve 2. harmonik STFT kutusunda ρ (dB), ρ_y (dB), doldurulmuş mu, bant hücre sayısı. */
    private fun rhoMetni(t: KalintiTemizleyici.Sonuc, midi: Double): String {
        val rt = t.rhoTani ?: return "-"
        return listOf(1, 2).joinToString(" ") { h ->
            val k = (440.0 * Math.pow(2.0, (midi - 69) / 12.0) * h / t.kutuHzTani).let { kotlin.math.round(it).toInt() }
            rt.getOrNull(k)?.let { "h$h[ρ=%.1f ρy=%.1f d=%.0f n=%.0f]".format(10 * kotlin.math.log10(it[0]), 10 * kotlin.math.log10(it[1]), it[2], it[3]) } ?: "h$h[-]"
        }
    }

    /**
     * SUSAR_TESHIS_DAGILIM=1: eğitim yarısında (KONTROL_REFUSTU_BOLME) C3 yolunda her DOGRU notanın ölçülen perdedeki kalıntı oranı
     * (dB) ve külliyattaki gerçeği (satır: örnek koşul partili oran hata), SUSAR_TESHIS_DAGILIM_CIKTI'ya. Yeşil eşiği adayı için.
     */
    @Test
    fun yesilOranDagilimi() {
        assumeTrue("SUSAR_TESHIS_DAGILIM=1 değil", System.getenv("SUSAR_TESHIS_DAGILIM") == "1")
        val kok = File(System.getenv("KONTROL_REFUSTU_DIZIN") ?: "../testdata-ozel/kontrol-refustu")
        val kume = System.getenv("KONTROL_REFUSTU_KUME") ?: "dev"
        val bolme = System.getenv("KONTROL_REFUSTU_BOLME") ?: "egitim"
        @Suppress("UNCHECKED_CAST") val b = Json.parse(File(kok, "$kume/bolme.json").readText()) as Map<String, Any?>
        val dizinler = File(kok, kume).listFiles { f -> f.isDirectory && b[f.name] == bolme }!!.sortedBy { it.name }
        val ka = KalintiTemizleyici.Ayar(oranEsikDb = 3.0, sizintiSinamaDb = 0.5, sinamaEslikKosulu = true,
            yesilQuantil = (System.getenv("SUSAR_TESHIS_YQ") ?: "0.9").toDouble())
        val a = SembolikKontrolMotoru.Ayar(kalinti = ka, refNotaTutusCezasi = 0.2, refYerKurali = 1, refYerPay = 1.0)
        val m = SembolikKontrolMotoru(a)
        val eserler = HashMap<String, Score>()
        val satirlar = java.util.Collections.synchronizedList(ArrayList<String>())
        com.notauyumu.core.kulliyat.KulliyatVeri.paralelSirali(dizinler, { dir ->
            @Suppress("UNCHECKED_CAST") val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            val ref0 = d["referans_dosyasi"] as String? ?: return@paralelSirali Unit
            val sr = (d["sr"] as Number).toInt()
            val kayitF = File(dir, d["kayit_dosyasi"] as String)
            val ses = KontrolRefustuTest.sesOku(kayitF, sr)
            val ref = KontrolRefustuTest.sesOku(File(dir, ref0), sr)
            val e = synchronized(eserler) { eserler.getOrPut(d["eser"] as String) { ScoreCodec.decode(File(kok, "eserler/${d["eser"]}/nota.json").readText()) } }
            val parti = d["parti"] as String
            val g = KontrolGirdisi(ses, sr, e, d["eser"] as String, parti, calinanReferans = ref, calinanReferansOrnekleme = sr)
            val on = m.referansOnHizala(g); val h = on?.kalintiHizasi ?: return@paralelSirali Unit
            val t = KalintiTemizleyici.temizle(ses, sr, ref, sr, h, e, parti, ka)
            if (t.sizintiYok) return@paralelSirali Unit
            val temizEtiket = "kalinti-r2-q${ka.quantil}-b${ka.beta}-g${ka.gecikmeSonra}-d1-tu0.2"
            val c = CikarimOnbellek.al(kayitF, "refustu-$kume-$temizEtiket", dir.name) { Cikarim.sesten(t.ses, sr) }
                .let { Cikarim(it.kareSn, it.kareMidi, it.notalar, EslikAlgisi.puan(t.ses, sr, it.kareSn, it.kareMidi)) }
            val s = m.degerlendir(g, c, { _, _ -> }, null, t.kararAyari(ka.copy(yesilQuantil = null)), on)
            @Suppress("UNCHECKED_CAST") val gercek = d["notalar"] as List<Map<String, Any?>>
            @Suppress("UNCHECKED_CAST") val r = d["refustu"] as Map<String, Any?>?
            for (n in s.notalar) {
                if (n.durum != NotaDurumu.DOGRU || n.kayitBasSn == null || n.kayitSonSn == null) continue
                val midi = n.yaziliMidi + (n.sapmaCent ?: 0.0) / 100
                val gk = gercek.filter { (it["nota_indeksi"] as Number).toInt() == n.notaIndeksi && (it["olcu"] as Number).toInt() == n.olcu }
                    .minByOrNull { abs(((it["kayit_bas"] ?: it["plan_bas"]) as Number? ?: 0.0).toDouble() - n.kayitBasSn) }
                val bl = t.bilesenler(n.kayitBasSn, n.kayitSonSn, midi); val yg = t.sizintiGucu(n.kayitBasSn, n.kayitSonSn, midi)
                satirlar += ("${dir.name} ${d["kosul"]} ${r?.get("koristin_partisi_var")} ${s.eslikNedeniyleGuvenilmez} %.2f ${gk?.get("hata")?.let { (it as? Map<*, *>)?.get("tur") ?: it } ?: "-"} ${gk?.get("kayit_bas") != null}" +
                    " %.2f %.1f %.1f ${n.notaIndeksi}:${n.olcu}:${n.yaziliMidi} %s").format(t.oranDb(n.kayitBasSn, n.kayitSonSn, midi), t.yesilOranDb(n.kayitBasSn, n.kayitSonSn, midi),
                    10 * kotlin.math.log10(bl[0] / yg), 10 * kotlin.math.log10(maxOf(bl[0] - bl[2], 1e-30) / (3 * yg)), rhoMetni(t, midi).replace(" ", "_"))
            }
            Unit
        }) { _, _ -> }
        val metin = satirlar.sorted().joinToString("\n")
        System.getenv("SUSAR_TESHIS_DAGILIM_CIKTI")?.let { File(it).writeText(metin + "\n") }
        println("dağılım: ${satirlar.size} yeşil")
    }
}
