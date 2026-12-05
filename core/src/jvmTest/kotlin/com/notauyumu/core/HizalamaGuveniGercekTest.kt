package com.notauyumu.core

import com.notauyumu.core.align.HizalamaGuveni
import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.paket.Json
import org.junit.After
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * GOREV-3-EK §2.1 (DoD 8): hizalama güveninin eşiği ölçümle seçilir. Yerel; GERCEK_SES=1 ve GercekSesTest önbellekleri
 * gerekir (SKOR_DIZIN ile skor önbelleği seçilir).
 *
 * Etiket ölçütü puanlamaya etkidir: ekranda gösterilen (puanlanacak) notaların süre ağırlıklı en az %25'i, kayıtta o anda
 * gerçekten söylenen nota göre haksız değerlendirilecekse ölçü "yanlış hizalanmış"tır; en çok %10'uysa zararsızdır; arası
 * belirsizdir ve sayılmaz ([uyusmazlik]).
 *  - Gerçek: doğru ölçü yolu (testdata-ozel/dogru/yol/<kayıt>.txt) olan her kayıt uygulamanın hattıyla (KayitAnalizi)
 *    eşlenir. Eşlemenin ölçü dizisi doğru yolla en uzun ortak alt diziyle (LCS, DoD 2 ile aynı) hizalanır: LCS'e giren
 *    ölçüler doğru hizalanmıştır. Arada kalan ölçünün kayıttaki asıl karşılığı iki yanındaki eşleşmeden ara değerle bulunur
 *    ve yukarıdaki ölçütle yanlış ya da zararsız (ör. aynı ezgili ikinci kıta) sayılır. Yolun iki ucunun dışında kalanlar
 *    (kaydın notada olmayan giriş/bitişi) belirsizdir.
 *  - Yapay (gerçek yanlış hizalanmış ölçü az olduğu için): doğru hizalanmış 4 ölçülük bölümler bilerek bozulur.
 *    a) içerik kayması: bölümün yerine k = ±1, ±2, ±4 ölçü ötedeki ölçüler konur (hizalama kaydı başka ölçüye oturtmuş gibi);
 *    b) zaman kayması: bölümün içi ±0,35 ve ±0,6 ölçü kaydırılır (ilk ve son ölçü gerilir/sıkışır).
 *
 * Model: on iki özellikli lojistik regresyon (sınıflar eşit ağırlıklı, [HizalamaGuveni.Ozellik]). Eşik: yanlış hizalanmış
 * ölçülerin ≤ %1'inin "güvenilir" sayıldığı en düşük eşik (kapsama en yüksek). Uygulamadaki ağırlık ve eşikle
 * ([HizalamaGuveni.AGIRLIK], [OlcuGuveni.ESIK]) ölçülen değerler DoD 8'in sonucudur; ayrıca kayıt dışarıda bırakılarak (bir
 * kayıt test, öbürleri eğitim; model ve eşik eğitimde seçilir) çapraz doğrulama raporlanır.
 *
 * Çıktı: testdata-ozel/cikti/guven.json (ROC noktaları, seçilen nokta, kayıt başına sayılar) ve docs/olcumler/guven.json
 * (yalnız sayılar ve dosya adları).
 */
class HizalamaGuveniGercekTest {
    @After fun yerelHizalamaSifirla() { com.notauyumu.core.align.ScoreAligner.yerelHizalama = true }
    /** Notaların (süre ağırlıklı) bu payı ve fazlası haksız değerlendirilecekse ölçü yanlış hizalanmıştır; bu ve altıysa zararsızdır. */
    private val YANLIS = 0.25
    private val ZARARSIZ = 0.1

    class Ornek(val x: DoubleArray, val dogru: Boolean, val kayit: String, val kaynak: String)

    @Test
    fun esigiOlcumleSec() {
        if (System.getenv("GERCEK_SES") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        GercekSesTest.ortamAyarlari()
        val eserler = GercekSesTest().eserleriOku(ozel)
        @Suppress("UNCHECKED_CAST")
        val analiz = (Json.parse(File(GercekSesTest.cikti(ozel), "ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        val eserAdi = analiz.associate { it["kayit"] as String to it["eser"] as String }
        val ornekler = ArrayList<Ornek>()
        val kayitOzet = ArrayList<Map<String, Any?>>()
        val etiketsiz = LinkedHashMap<String, Double>()
        for (kf in File(ozel, "ses").listFiles()!!.filter { it.extension.lowercase() in setOf("wav", "m4a", "mp3") }.sorted()) {
            val ad = kf.name
            val score = eserler[eserAdi[ad] ?: continue] ?: continue
            val act = GercekSesTest.etkinlikler(ozel, kf)
            val o = KayitAnalizi.analiz(score, act) ?: continue
            val asil = HizalamaGuveni.asilEser(score, o)
            val duyulan = HizalamaGuveni.duyulanPartiler(score, o) ?: score.lines.map { it.id }.toSet()
            val yolDosyasi = File(ozel, "dogru/yol/$ad.txt")
            if (!yolDosyasi.exists()) {
                // Doğru yolu olmayan kayıt (J'entends): yalnız güvenilir pay raporlanır
                etiketsiz[ad] = HizalamaGuveni.guvenilirPay(HizalamaGuveni.isaretle(o.eser, act, duyulan, asil, notadaYok = o.notadaYok))
                continue
            }
            val dogruYol = yolDosyasi.readLines().filter { !it.startsWith("#") && it.isNotBlank() }.joinToString(",").split(',').map { it.trim() }
            val oz = HizalamaGuveni.ozellikler(o.eser, act, duyulan, asil, notadaYok = o.notadaYok)
            val sesler = score.lines.filter { it.id in duyulan && !it.accompaniment }.map { it.id }.toSet()
            // Gerçek etiketler (GercekSesTest yol örtüşmesiyle aynı: kayıtta söylenen partinin notası olan ölçüler)
            val soyleyen = o.partiler.toSet()
            val sesli = o.eser.lines.filter { it.id in soyleyen }.flatMap { l -> l.notes.map { it.measureIndex } }.toSet()
            val asilSesli = score.lines.filter { it.id in soyleyen }.flatMap { l -> l.notes.map { n -> score.measures[n.measureIndex - 1].label } }.toSet()
            val bulunan = o.eser.measures.filter { it.index in sesli }
            val hedef = dogruYol.filter { it in asilSesli }
            val ciftler = lcsCiftler(bulunan.map { it.label }, hedef)
            val eslesen = ciftler.keys
            var gDogru = 0; var gYanlis = 0; var belirsiz = 0; var esdeger = 0
            // Notadaki (açılmamış) ölçünün içeriği: etiket → kayıttaki partilerin notaları
            val etiketSira = score.measures.associate { it.label to it.index }
            if (eslesen.isNotEmpty()) {
                val ilk = eslesen.min(); val son = eslesen.max()
                bulunan.forEachIndexed { k, m ->
                    val x = oz[m.index - 1] ?: return@forEachIndexed
                    when {
                        k in eslesen -> { ornekler += Ornek(x.vektor(), true, ad, "gercek"); gDogru++ }
                        k < ilk || k > son -> belirsiz++
                        else -> {
                            // Kayıtta o anda söylenen ölçü (iki yanındaki eşleşmeden ara değer): içeriği aynıysa (ör. aynı ezginin
                            // ikinci kıtası) etiket yanlış ama puanlama doğru notalarla yapılır; yanlış sayılmaz.
                            val k1 = eslesen.filter { it < k }.max(); val j = ciftler.getValue(k1) + (k - k1)
                            val j2 = ciftler.getValue(eslesen.filter { it > k }.min())
                            val asilEtiket = hedef.getOrNull(j)?.takeIf { j < j2 }
                            val a = etiketSira[asilEtiket]; val b = etiketSira[m.label]
                            val u = if (a != null && b != null) uyusmazlik(score, score.measures[a - 1].let { it.startSec to it.endSec }, score, score.measures[b - 1].let { it.startSec to it.endSec }, sesler) else 1.0
                            when {
                                u >= YANLIS -> { ornekler += Ornek(x.vektor(), false, ad, "gercek"); gYanlis++
                                    if (System.getenv("GUVEN_AYRINTI") == "1") println("GÜVEN-AYRINTI $ad sıra ${m.index} bulunan ${m.label} asıl $asilEtiket uyuşmazlık %.2f ".format(u) +
                                        sesler.joinToString { id -> "$id=%.2f".format(uyusmazlik(score, score.measures[a!! - 1].let { it.startSec to it.endSec }, score, score.measures[b!! - 1].let { it.startSec to it.endSec }, setOf(id))) } +
                                        " özellik " + x.vektor().joinToString(" ") { "%.2f".format(it) }) }
                                u <= ZARARSIZ -> esdeger++
                                else -> belirsiz++
                            }
                        }
                    }
                }
            }
            // Yapay yanlış hizalama: yalnız doğru hizalanmış ölçülerden oluşan bölümler bozulur
            val dogruSira = bulunan.withIndex().filter { it.index in eslesen }.map { it.value.index }.toSet()
            var yIcerik = 0; var yZaman = 0
            val n = o.eser.measures.size
            for (bas in 1..n - 3 step 6) {
                val bolum = bas until bas + 4
                if (!bolum.all { it in dogruSira }) continue
                for (k in intArrayOf(1, -1, 2, -2, 4, -4)) {
                    if (bolum.first + k < 1 || bolum.last + k > n) continue
                    val bozuk = icerikKaydir(o.eser, bolum, k)
                    val bo = HizalamaGuveni.ozellikler(bozuk, act, duyulan, asil, notadaYok = o.notadaYok)
                    for (i in bolum) {
                        val mi = o.eser.measures[i - 1]; val mk = o.eser.measures[i + k - 1]
                        if (uyusmazlik(o.eser, mi.startSec to mi.endSec, o.eser, mk.startSec to mk.endSec, sesler) < YANLIS) continue
                        val x = bo[i - 1] ?: continue
                        ornekler += Ornek(x.vektor(), false, ad, "yapay-icerik"); yIcerik++
                    }
                }
                for (yon in doubleArrayOf(0.6, -0.6, 0.35, -0.35)) {
                    val bozuk = zamanKaydir(o.eser, bolum, yon)
                    val bo = HizalamaGuveni.ozellikler(bozuk, act, duyulan, asil, notadaYok = o.notadaYok)
                    for (i in bolum) {
                        // Kayıtta bu anda söylenen ile bozuk eserin o anki hedefi: zaman aralığı aynı, eser farklı
                        val m = o.eser.measures[i - 1]; val mb = bozuk.measures[i - 1]
                        if (uyusmazlik(o.eser, mb.startSec to mb.endSec, bozuk, mb.startSec to mb.endSec, sesler) < YANLIS) continue
                        if (m.endSec - m.startSec <= 0) continue
                        val x = bo[i - 1] ?: continue
                        ornekler += Ornek(x.vektor(), false, ad, "yapay-zaman"); yZaman++
                    }
                }
            }
            println("GÜVEN $ad: doğru $gDogru, yanlış $gYanlis (gerçek), belirsiz $belirsiz, içeriği aynı $esdeger, yapay içerik $yIcerik, yapay zaman $yZaman")
            kayitOzet += linkedMapOf("kayit" to ad, "dogru" to gDogru, "yanlisGercek" to gYanlis, "belirsiz" to belirsiz, "icerigiAyni" to esdeger,
                "yanlisYapayIcerik" to yIcerik, "yanlisYapayZaman" to yZaman)
        }
        if (ornekler.isEmpty()) return
        // İnceleme için ham örnekler (yerel, git dışı)
        System.getenv("GUVEN_CSV")?.let { yol -> File(yol).writeText("kayit,kaynak,dogru," + HizalamaGuveni.OZELLIK_ADLARI.joinToString(",") + "\n" +
            ornekler.joinToString("") { o -> "${o.kayit},${o.kaynak},${if (o.dogru) 1 else 0}," + o.x.joinToString(",") + "\n" }) }

        // 1) Modeli bütün veriyle uydur (yeni ağırlık önerisi)
        // G5 T8: modelde kullanılan özellikler (öbürlerinin ağırlığı 0) ve eşik hedefi iç çapraz doğrulamayla seçilir
        val secim = System.getenv("GUVEN_OZELLIK")?.split(',')?.map { HizalamaGuveni.OZELLIK_ADLARI.indexOf(it.trim()) }?.filter { it >= 0 }?.toSet() ?: KULLANILAN
        val maske = { o: List<Ornek> -> o.map { Ornek(DoubleArray(it.x.size) { i -> if (i in secim) it.x[i] else 0.0 }, it.dogru, it.kayit, it.kaynak) } }
        val tumMaskeli = maske(ornekler)
        val (w, b) = uydur(tumMaskeli)
        val hedef = hedefSec(tumMaskeli)
        println("GÜVEN uydurulan model: sabit %.3f, ağırlıklar %s".format(b, HizalamaGuveni.OZELLIK_ADLARI.zip(w.toList()).joinToString { "${it.first}=%.3f".format(it.second) }))
        val uydurulanEsik = esikSec(tumMaskeli.map { p(it.x, w, b) to it.dogru }, hedef)
        println("GÜVEN uydurulan modelin eşiği: %.3f (eğitimde yanlışların en çok %%%.1f'i; hedef iç çapraz doğrulamayla)".format(uydurulanEsik, hedef * 100))
        // 2) Kayıt dışarıda çapraz doğrulama (uydur + eşik seç, dışarıdaki kayıtta ölç)
        val kayitlar = ornekler.map { it.kayit }.distinct()
        var cvYG = 0; var cvY = 0; var cvDG = 0; var cvD = 0
        val cvKayit = LinkedHashMap<String, Map<String, Any?>>()
        for (kd in kayitlar) {
            val egitim = tumMaskeli.filter { it.kayit != kd }; val test = tumMaskeli.filter { it.kayit == kd }
            val (cw, cb) = uydur(egitim)
            val ce = esikSec(egitim.map { p(it.x, cw, cb) to it.dogru }, hedefSec(egitim))
            val yg = test.count { !it.dogru && p(it.x, cw, cb) >= ce }; val y = test.count { !it.dogru }
            val dg = test.count { it.dogru && p(it.x, cw, cb) >= ce }; val d = test.count { it.dogru }
            cvYG += yg; cvY += y; cvDG += dg; cvD += d
            cvKayit[kd] = linkedMapOf("yanlisGuvenilir" to yg, "yanlis" to y, "dogruGuvenilir" to dg, "dogru" to d)
        }
        // 3) Uygulamadaki model ve eşik (DoD 8 sonucu)
        val uyg = ornekler.map { HizalamaGuveni.olasilik(HizalamaGuveni.Ozellik.vektorden(it.x)) to it }
        val esik = OlcuGuveni.ESIK
        val yanlis = uyg.filter { !it.second.dogru }; val dogru = uyg.filter { it.second.dogru }
        val yanlisGuvenilir = yanlis.count { it.first >= esik }
        val kapsama = dogru.count { it.first >= esik }
        val kaynaklar = uyg.groupBy { it.second.kaynak + if (it.second.dogru) "-dogru" else "-yanlis" }.mapValues { (_, s) ->
            linkedMapOf("n" to s.size, "guvenilir" to s.count { it.first >= esik })
        }.toSortedMap()
        val kayitlarSonuc = kayitOzet.map { k ->
            val s = uyg.filter { it.second.kayit == k["kayit"] }
            k + linkedMapOf("dogruGuvenilir" to s.count { it.second.dogru && it.first >= esik }, "yanlisGuvenilir" to s.count { !it.second.dogru && it.first >= esik },
                "kapsama" to oran(s.count { it.second.dogru && it.first >= esik }, s.count { it.second.dogru }))
        }
        val roc = rocNoktalari(uyg.map { it.first to it.second.dogru })
        val secilen = linkedMapOf("esik" to esik, "yanlisGuvenilirOrani" to oran(yanlisGuvenilir, yanlis.size), "kapsama" to oran(kapsama, dogru.size))
        println("GÜVEN uygulama (eşik %.3f): yanlış hizalanmışın güvenilir sayılan payı %d/%d = %%%.2f; kapsama %d/%d = %%%.1f".format(
            esik, yanlisGuvenilir, yanlis.size, 100.0 * yanlisGuvenilir / maxOf(1, yanlis.size), kapsama, dogru.size, 100.0 * kapsama / maxOf(1, dogru.size)))
        println("GÜVEN çapraz doğrulama (kayıt dışarıda): yanlış güvenilir %d/%d = %%%.2f; kapsama %d/%d = %%%.1f".format(
            cvYG, cvY, 100.0 * cvYG / maxOf(1, cvY), cvDG, cvD, 100.0 * cvDG / maxOf(1, cvD)))
        println("GÜVEN kaynaklar: $kaynaklar; doğru yolu olmayan kayıtlarda güvenilir pay: $etiketsiz")
        val ozet = linkedMapOf<String, Any?>(
            "ozellikler" to HizalamaGuveni.OZELLIK_ADLARI,
            "model" to linkedMapOf("sabit" to HizalamaGuveni.SABIT, "agirlik" to HizalamaGuveni.AGIRLIK.toList(), "esik" to esik),
            "n" to linkedMapOf("dogru" to dogru.size, "yanlis" to yanlis.size, "yanlisGercek" to ornekler.count { !it.dogru && it.kaynak == "gercek" },
                "yanlisYapayIcerik" to ornekler.count { it.kaynak == "yapay-icerik" }, "yanlisYapayZaman" to ornekler.count { it.kaynak == "yapay-zaman" }),
            "secilen" to secilen,
            "yanlisGuvenilir" to yanlisGuvenilir, "kapsamaSayisi" to kapsama,
            "kaynaklar" to kaynaklar,
            "caprazDogrulama" to linkedMapOf("yontem" to "kayıt dışarıda (uydur + eşik seç eğitimde, ölç dışarıdaki kayıtta)",
                "yanlisGuvenilirOrani" to oran(cvYG, cvY), "kapsama" to oran(cvDG, cvD), "yanlisGuvenilir" to cvYG, "yanlis" to cvY, "kayitlar" to cvKayit),
            "uydurulan" to linkedMapOf("sabit" to b, "agirlik" to w.toList(), "esik" to uydurulanEsik, "esikHedefi" to hedef,
                "kullanilanOzellikler" to secim.sorted().map { HizalamaGuveni.OZELLIK_ADLARI[it] }),
            "kayitlar" to kayitlarSonuc,
            "dogruYoluOlmayanKayitlardaGuvenilirPay" to etiketsiz,
        )
        File(GercekSesTest.cikti(ozel), "guven.json").writeText(Json.write(ozet + mapOf("roc" to roc)))
        val docs = if (System.getenv("SES_CIKTI") != null) GercekSesTest.cikti(ozel) else listOf(File("../docs/olcumler"), File("docs/olcumler")).first { it.isDirectory }
        File(docs, if (System.getenv("SES_CIKTI") != null) "guven-docs.json" else "guven.json").writeText(Json.write(ozet + mapOf("roc" to roc.filterIndexed { i, _ -> i % 5 == 0 })))
    }

    private fun oran(a: Int, b: Int) = if (b == 0) 0.0 else (a.toDouble() / b * 10000).roundToInt() / 10000.0

    private fun p(x: DoubleArray, w: DoubleArray, b: Double): Double {
        var z = b
        for (i in x.indices) z += w[i] * x[i]
        return 1 / (1 + exp(-z))
    }

    /** Lojistik regresyon (Newton yöntemi, sınıflar eşit ağırlıklı, küçük L2). */
    private fun uydur(o: List<Ornek>): Pair<DoubleArray, Double> {
        val d = o.first().x.size + 1
        val nD = o.count { it.dogru }.coerceAtLeast(1); val nY = o.count { !it.dogru }.coerceAtLeast(1)
        val beta = DoubleArray(d)
        repeat(50) {
            val g = DoubleArray(d); val h = Array(d) { DoubleArray(d) }
            for (s in o) {
                val v = doubleArrayOf(1.0) + s.x
                var z = 0.0; for (i in 0 until d) z += beta[i] * v[i]
                val q = 1 / (1 + exp(-z))
                val a = if (s.dogru) 0.5 / nD else 0.5 / nY
                val y = if (s.dogru) 1.0 else 0.0
                for (i in 0 until d) { g[i] += a * (q - y) * v[i]; for (j in 0 until d) h[i][j] += a * q * (1 - q) * v[i] * v[j] }
            }
            val l2 = 1e-3
            for (i in 1 until d) { g[i] += l2 * beta[i]; h[i][i] += l2 }
            val adim = coz(h, g)
            for (i in 0 until d) beta[i] -= adim[i]
        }
        return beta.copyOfRange(1, d) to beta[0]
    }

    /** Doğrusal sistem (Gauss eleme, kısmi pivot). */
    private fun coz(a0: Array<DoubleArray>, b0: DoubleArray): DoubleArray {
        val n = b0.size; val a = Array(n) { a0[it].copyOf() }; val b = b0.copyOf()
        for (c in 0 until n) {
            val piv = (c until n).maxBy { abs(a[it][c]) }
            a[c] = a[piv].also { a[piv] = a[c] }; b[c] = b[piv].also { b[piv] = b[c] }
            if (abs(a[c][c]) < 1e-12) continue
            for (r in c + 1 until n) { val f = a[r][c] / a[c][c]; for (k in c until n) a[r][k] -= f * a[c][k]; b[r] -= f * b[c] }
        }
        val x = DoubleArray(n)
        for (r in n - 1 downTo 0) { var s = b[r]; for (k in r + 1 until n) s -= a[r][k] * x[k]; x[r] = if (abs(a[r][r]) < 1e-12) 0.0 else s / a[r][r] }
        return x
    }

    /**
     * G5 T8: eşik hedefi (eğitimdeki yanlışların en çok bu payı geçer) iç çapraz doğrulamayla: [o] içinde kayıt dışarıda
     * bırakılarak %1, %0,9, … %0,3 denenir; dışarıdaki kayıtlarda yanlış güvenilir payı ≤ %1 olan en büyük hedef. Hedef %1
     * doğrudan seçilince örneklem dışında %1'i aşıyordu (%1,07 → %1,19).
     */
    private fun hedefSec(o: List<Ornek>): Double {
        val kayitlar = o.map { it.kayit }.distinct()
        for (h in doubleArrayOf(0.01, 0.009, 0.008, 0.007, 0.006, 0.005, 0.004, 0.003)) {
            var yg = 0; var n = 0
            for (k in kayitlar) {
                val e = o.filter { it.kayit != k }; val t = o.filter { it.kayit == k }
                val (cw, cb) = uydur(e)
                val es = esikSec(e.map { p(it.x, cw, cb) to it.dogru }, h)
                yg += t.count { !it.dogru && p(it.x, cw, cb) >= es }; n += t.count { !it.dogru }
            }
            if (yg <= 0.01 * n) return h
        }
        return 0.003
    }

    /** G5 T8: modelde kullanılan özellikler ([HizalamaGuveni.OZELLIK_ADLARI] sırası); ölçümle seçildi (GERCEK-TEST-SONUCLARI). */
    private val KULLANILAN = setOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 11)

    /** Yanlışların ≤ [hedef] payının geçtiği en düşük eşik (kapsama en yüksek). */
    private fun esikSec(p: List<Pair<Double, Boolean>>, hedef: Double = 0.01): Double {
        val y = p.filter { !it.second }.map { it.first }.sortedDescending()
        val izin = (y.size * hedef).toInt() // en çok bu kadar yanlış eşiği geçebilir
        // izin kadar yanlış eşiği geçer: eşik, (izin+1). en yüksek yanlış puanın hemen üstü
        return if (y.size <= izin) 0.0 else Math.nextUp(y[izin])
    }

    private fun rocNoktalari(p: List<Pair<Double, Boolean>>): List<Map<String, Double>> {
        val nD = p.count { it.second }.coerceAtLeast(1); val nY = p.count { !it.second }.coerceAtLeast(1)
        return (0..100).map { i ->
            val t = i / 100.0
            linkedMapOf("esik" to t, "yanlisGuvenilir" to oran(p.count { !it.second && it.first >= t }, nY), "kapsama" to oran(p.count { it.second && it.first >= t }, nD))
        }
    }

    /** LCS çiftleri: a'daki sıra → b'deki sıra. */
    private fun lcsCiftler(a: List<String>, b: List<String>): Map<Int, Int> {
        val t = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices.reversed()) for (j in b.indices.reversed()) t[i][j] = if (a[i] == b[j]) t[i + 1][j + 1] + 1 else maxOf(t[i + 1][j], t[i][j + 1])
        val out = LinkedHashMap<Int, Int>(); var i = 0; var j = 0
        while (i < a.size && j < b.size) when {
            a[i] == b[j] -> { out[i] = j; i++; j++ }
            t[i + 1][j] >= t[i][j + 1] -> i++
            else -> j++
        }
        return out
    }

    /** [bolum] ölçülerinin yerine k ölçü ötedekilerin notalarını (ve etiketini) koyar; kayıt zamanı aynı kalır. */
    private fun icerikKaydir(s: Score, bolum: IntRange, k: Int): Score {
        val ms = s.measures
        val lines = s.lines.map { l ->
            val disarida = l.notes.filter { it.measureIndex !in bolum }
            val yeni = bolum.flatMap { i ->
                val hedef = ms[i - 1]; val kaynak = ms[i + k - 1]
                val olcek = (hedef.endSec - hedef.startSec) / (kaynak.endSec - kaynak.startSec).coerceAtLeast(1e-6)
                l.notes.filter { it.measureIndex == i + k }.map { it.copy(startSec = hedef.startSec + (it.startSec - kaynak.startSec) * olcek, durationSec = it.durationSec * olcek, measureIndex = i) }
            }
            l.copy(notes = (disarida + yeni).sortedBy { it.startSec })
        }
        return s.copy(lines = lines, measures = ms.map { m -> if (m.index in bolum) m.copy(label = ms[m.index + k - 1].label) else m })
    }

    /**
     * [bolum]'ün içini [oran] × ortanca ölçü süresi kaydırır: ilk ölçünün başı ve son ölçünün sonu yerinde kalır, aradaki her
     * şey kayar (ilk ölçü uzar, son ölçü kısalır ya da tersi). 
     */
    private fun zamanKaydir(s: Score, bolum: IntRange, oran: Double): Score {
        val ms = s.measures
        val sure = ms.map { it.endSec - it.startSec }.sorted()[ms.size / 2]
        val delta = oran * sure
        val a = ms[bolum.first - 1]; val z = ms[bolum.last - 1]
        // Parçalı doğrusal: (a.bas → a.bas), (a.son → a.son+δ), (z.bas → z.bas+δ), (z.son → z.son)
        val x = doubleArrayOf(a.startSec, a.endSec, z.startSec, z.endSec)
        val y = doubleArrayOf(a.startSec, a.endSec + delta, z.startSec + delta, z.endSec)
        if (y[1] <= y[0] + 0.05 || y[3] <= y[2] + 0.05) return s
        fun f(t: Double): Double {
            if (t <= x[0] || t >= x[3]) return t
            val k = if (t < x[1]) 0 else if (t < x[2]) 1 else 2
            return y[k] + (t - x[k]) / (x[k + 1] - x[k]).coerceAtLeast(1e-9) * (y[k + 1] - y[k])
        }
        val lines = s.lines.map { l -> l.copy(notes = l.notes.map { n -> val b = f(n.startSec); n.copy(startSec = b, durationSec = maxOf(0.05, f(n.endSec) - b)) }) }
        val yeni = ms.map { m -> m.copy(startSec = f(m.startSec), endSec = f(m.endSec), beats = m.beats.map(::f)) }
        return s.copy(lines = lines, measures = yeni)
    }

    /**
     * Puanlamaya etkisi: [sb]'nin [b] aralığındaki (ekranda gösterilen, puanlanacak) notalarından kaçı, kayıtta o anda
     * gerçekten söylenene ([sa]'nın [a] aralığı, göreli konumda) göre haksız değerlendirilir (süre ağırlıklı pay, 0..1).
     * Nota, puanlamada olduğu gibi ortası (%20–%90) ve medyanla değerlendirilir: o kısmın yarısından çoğunda aynı partinin
     * aynı perdesi söylenmiyorsa haksızdır. Korist hangi partiyi seçerse o partinin notalarıyla puanlanır.
     */
    private fun uyusmazlik(sa: Score, a: Pair<Double, Double>, sb: Score, b: Pair<Double, Double>, partiler: Set<String>): Double {
        val la = (a.second - a.first).coerceAtLeast(1e-6); val lb = (b.second - b.first).coerceAtLeast(1e-6)
        var haksiz = 0.0; var toplam = 0.0
        for (id in partiler) {
            val gercek = sa.lines.first { it.id == id }.notes
            for (n in sb.lines.first { it.id == id }.notes) {
                if (n.startSec < b.first - 1e-6 || n.startSec >= b.second - 1e-6) continue
                val uyan = (0 until 10).count { k ->
                    val t = n.startSec + n.durationSec * (0.2 + 0.7 * (k + 0.5) / 10)
                    val ta = a.first + (t - b.first) / lb * la
                    gercek.any { it.midi == n.midi && ta >= it.startSec && ta < it.endSec }
                }
                toplam += n.durationSec
                if (uyan < 5) haksiz += n.durationSec
            }
        }
        return if (toplam <= 0) 0.0 else haksiz / toplam
    }

}
