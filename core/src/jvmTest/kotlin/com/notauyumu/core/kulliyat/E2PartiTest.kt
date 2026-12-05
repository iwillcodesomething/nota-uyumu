package com.notauyumu.core.kulliyat

import com.notauyumu.core.GercekSesTest
import com.notauyumu.core.Score
import com.notauyumu.core.align.ActivationStore
import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Test
import java.io.File

/**
 * EK2 E2: parti varlığı algısının sentetik (scripts/e2_parti_uret.py → testdata-ozel/e2) ve gerçek kayıtlarla
 * tablolanması. Her kayıt uygulamanın hattından geçer (Basic Pitch → [KayitAnalizi.analiz]); sonuç:
 *  - eski: EK2 E2 öncesi kural ([KayitAnalizi.varolanPartiler]); "iletişim" = eski kayıt özeti iletişim kutusunun
 *    "kayıtta duyulan" diye varsayılan seçtiği partiler (uyum ≥ VAR);
 *  - özet: uygulamanın kullandığı sonuç (tür, [KayitAnalizi.Ozet.duyulan]); yeni_*: parti varlığı kararı
 *    ([KayitAnalizi.Ozet.varlik]; kesin tek parti / sor / çok partili) ve parti başına kanıt.
 *
 * Ölçütler (docs/METRIKLER.md): M-E2.1 tek parti kayıtlarının kesin "tek parti" sınıflanması (parti başına ayrı),
 * M-E2.2 doğru parti, M-E2.3 tutti/ikili kayıtların "çok partili" sınıflanması, M-E2.4 ikililerde iki partinin de
 * bulunması, M-E2.5 kayıtta olmayan partinin "var" sayılması (kayıt × olmayan parti başına).
 *
 * Çalıştırma: E2=1 E2_KUME=dev|test|hepsi (varsayılan dev) [E2_GERCEK=1: testdata-ozel gerçek kayıtları da, önbellekli
 * etkinliklerle]. Çıktı: testdata-ozel/e2/sonuc-<küme>.json. Birkaç dakikalık hafif ölçüm (etkinlikler wav'ın yanında önbellekte).
 */
class E2PartiTest {
    private val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory }

    class Satir(val kume: String, val parca: String, val senaryo: String, val tur: String, val dogru: List<String>, val adlar: Map<String, String>, val o: KayitAnalizi.Ozet?) {
        /** E2_TEPE_DOKUM=1: tepe belirginliğinin nota başına ölçüsü (kural denemeleri için, ses verildiyse ve eşleme ≤ maliyet sınırı). */
        var tepe: Map<String, com.notauyumu.core.align.TepeBelirginligi.Olcu>? = null
        /** Denetim: aynı ölçü notalar ±600 cent kaydırılmış (kimsenin söylemediği perdeler). */
        var tepeUst: Map<String, com.notauyumu.core.align.TepeBelirginligi.Olcu>? = null
        var tepeAlt: Map<String, com.notauyumu.core.align.TepeBelirginligi.Olcu>? = null
    }

    private fun tepeDokum(s: Satir, ses: FloatArray?): Satir {
        val o = s.o
        if (System.getenv("E2_TEPE_DOKUM") == "1" && ses != null && o != null && o.maliyet <= com.notauyumu.core.align.PartiVarligi.NMF_EN_FAZLA_MALIYET) {
            s.tepe = com.notauyumu.core.align.TepeBelirginligi.olc(ses, 22050, o.eser)
            s.tepeUst = com.notauyumu.core.align.TepeBelirginligi.olc(ses, 22050, o.eser, 600.0)
            s.tepeAlt = com.notauyumu.core.align.TepeBelirginligi.olc(ses, 22050, o.eser, -600.0)
        }
        return s
    }

    @Test
    fun e2PartiTablosu() {
        if (System.getenv("E2") != "1") return
        val oz = ozel ?: return
        val kume = System.getenv("E2_KUME") ?: "dev"
        val satirlar = ArrayList<Satir>()
        // E2_DIZIN: taze üretilmiş külliyat (CI kıyası, scripts/ci_yerel_kiyas.py); verilmezse testdata-ozel/e2
        val kok = System.getenv("E2_DIZIN")?.let(::File) ?: File(oz, "e2")
        val model by lazy { OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes()) }
        val kumeler = if (kume == "hepsi") listOf("dev", "test") else listOf(kume)
        // EK3 X4 (C) tur 2: E2_YARI=cift|tek: adına göre sıralı parçaların 0'dan sayılan çift / tek sıralıları (seçim / rapor)
        val yari = System.getenv("E2_YARI")
        // E2_TEPE="ESIK_C=220,..." tepe belirginliği ayarı; E2_TEPE_ESIK=dB (çok büyük: tepe kanıtı kapalı, tur 1 kararı)
        System.getenv("E2_TEPE")?.let { com.notauyumu.core.align.TepeBelirginligi.ayarla(it) }
        // K-054: tepe kanıtı ürün varsayılanında kapalı; E2_TEPE_ACIK=1 ile açılır (tur 2/3 ölçümleri)
        com.notauyumu.core.align.PartiVarligi.TEPE_ACIK = System.getenv("E2_TEPE_ACIK") == "1"
        System.getenv("E2_TEPE_ESIK")?.let { com.notauyumu.core.align.PartiVarligi.TEPE_ESIK = it.toDouble() }
        // EK3 X4 (C) tur 3: E2_TEPE_BAGIL=dB (göreli tepe eşiği; başvurusuz kayıtta tepe kanıtı yine kullanılmaz)
        System.getenv("E2_TEPE_BAGIL")?.let { com.notauyumu.core.align.PartiVarligi.TEPE_BAGIL_DB = it.toDouble() }
        // E2_PARALEL=n: kayıtlar n iş parçacığında (sıra korunur)
        val gorevler = ArrayList<() -> Satir>()
        for (k in kumeler) for ((i, p) in (File(kok, k).listFiles { f -> f.isDirectory }?.sortedBy { it.name } ?: emptyList()).withIndex()) {
            if (yari != null && (i % 2 == 0) != (yari == "cift")) continue
            @Suppress("UNCHECKED_CAST") val et = Json.parse(File(p, "etiket.json").readText()) as Map<String, Any?>
            @Suppress("UNCHECKED_CAST")
            for (e in et["kayitlar"] as List<Map<String, Any?>>) {
                val sen = e["senaryo"] as String
                if (System.getenv("E2_SENARYO")?.let { sen.startsWith(it) } == false) continue
                gorevler += {
                    val score = ScoreCodec.decode(File(p, e["nota"] as String).readText())
                    val act = etkinlik({ model }, File(p, "ses/$sen.wav"))
                    // EK3 X4 (C): ses verilir (ayırma enerjisi); E2_NMF=0 ile EK2 E2 kararı (yalnız Basic Pitch)
                    val ses = if (System.getenv("E2_NMF") == "0") null else KulliyatVeri.wav(File(p, "ses/$sen.wav"))
                    @Suppress("UNCHECKED_CAST")
                    Satir(k, p.name, sen, e["tur"] as String, e["partiler"] as List<String>, score.lines.associate { it.id to it.name }, KayitAnalizi.analiz(score, act, ses = ses, sr = 22050)).let { tepeDokum(it, ses) }.also { yaz(it) }
                }
            }
        }
        val havuz = java.util.concurrent.Executors.newFixedThreadPool(System.getenv("E2_PARALEL")?.toIntOrNull() ?: 1)
        try { satirlar += gorevler.map { g -> havuz.submit(java.util.concurrent.Callable { g() }) }.map { it.get() } } finally { havuz.shutdown() }
        if (System.getenv("E2_GERCEK") == "1") for ((kayit, eser, tur, dogru) in GERCEK) {
            val f = File(oz, "ses/$kayit"); if (!f.exists()) continue
            val score = ScoreCodec.decode(File(oz, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eser.json").readText())
            val act = GercekSesTest.etkinlikler(oz, f)
            val d = dogru.map { ad -> score.lines.first { it.name.startsWith(ad) }.id }
            val ses = if (System.getenv("E2_NMF") == "0") null else GercekSesTest.coz(f, 22050)
            val s = Satir("gercek", eser, kayit, tur, d, score.lines.associate { it.id to it.name }, KayitAnalizi.analiz(score, act, ses = ses, sr = 22050)).let { tepeDokum(it, ses) }
            if (System.getenv("E2_TANI") == kayit) s.o?.let { o -> com.notauyumu.core.align.PartiVarligi.olc(o.eser, act, tani = { println("E2TANI $it") }) }
            satirlar += s; yaz(s)
        }
        val ol = olcutler(satirlar.filter { it.kume != "gercek" })
        println("E2 ÖLÇÜTLER ($kume, ${satirlar.size} kayıt): " + ol.entries.joinToString { (a, v) -> "$a=$v" })
        val g = satirlar.filter { it.kume == "gercek" }
        if (g.isNotEmpty()) println("E2 GERÇEK: " + olcutler(g).entries.joinToString { (a, v) -> "$a=$v" })
        File(kok, "sonuc-$kume${yari?.let { "-$it" } ?: ""}.json").writeText(Json.write(mapOf("kume" to kume, "olcutler" to ol, "kayitlar" to satirlar.map { s ->
            mapOf("kume" to s.kume, "parca" to s.parca, "senaryo" to s.senaryo, "tur" to s.tur, "dogru" to s.dogru) + sonuc(s)
        })))
    }

    /** Kayıt, eser, tür, doğru partiler (ad başı). Belirsiz olanlar (J'entends ikilileri) yalnız tabloya yazılır. */
    data class Gercek(val kayit: String, val eser: String, val tur: String, val dogru: List<String>)

    private val GERCEK = listOf(
        Gercek("Bisiklet_Bass_yeni.wav", "Bisiklet_SSATB", "tek", listOf("Bas")),
        Gercek("K_z_lc_klar_Bass_F_rat.mp3", "k_z_lc_klar_oldu_mu_1", "tek", listOf("Bas")),
        Gercek("K_z_lc_k_-_Alto.m4a", "k_z_lc_klar_oldu_mu_1", "tek", listOf("Alto")),
        Gercek("K_z_lc_k_-_Soprano.m4a", "k_z_lc_klar_oldu_mu_1", "tek", listOf("Soprano")),
        Gercek("Bisiklet_Alto_C_al_s_ma.wav", "Bisiklet_SSATB", "tutti", listOf("Soprano", "Mezzosoprano", "Alto", "Tenor", "Bas")),
        Gercek("Bisiklet_Mezzo_C_al_s_ma.wav", "Bisiklet_SSATB", "tutti", listOf("Soprano", "Mezzosoprano", "Alto", "Tenor", "Bas")),
        Gercek("Bisiklet_Soprano_C_al_s_ma.wav", "Bisiklet_SSATB", "tutti", listOf("Soprano", "Mezzosoprano", "Alto", "Tenor", "Bas")),
        Gercek("jentends_le_moulin.mp3", "jentends_le_moulin", "tutti", listOf("Solo", "2. porte", "3. porte", "Piyano")),
        Gercek("J_etends_le_moulin_-_Alto_Bas.m4a", "jentends_le_moulin", "belirsiz", emptyList()),
        Gercek("Jentends_le_moulin_soprano-tenor.m4a", "jentends_le_moulin", "belirsiz", emptyList()),
    )

    private fun sesPartileri(s: Satir): List<String> = s.adlar.keys.filter { id -> s.adlar[id]?.startsWith("Piyano") != true }

    /** Eski algı: özetin partileri; iletişim kutusunun varsayılanı (uyum ≥ VAR). */
    private fun sonuc(s: Satir): Map<String, Any?> {
        val o = s.o ?: return mapOf("eslesmedi" to true)
        return mapOf(
            "maliyet" to "%.2f".format(o.maliyet), "yarimSes" to o.yarimSes,
            "tur_ozet" to o.tur.ad, "partiler_ozet" to o.duyulan,
            "eski_partiler" to KayitAnalizi.varolanPartiler(o.eser, o.uyum, o.guc).map { it.id },
            "iletisim" to s.adlar.keys.filter { (o.uyum[it] ?: 0.0) >= KayitAnalizi.VAR },
            "uyum" to o.uyum.mapValues { (it.value * 100).toInt() },
        ) + yeni(s)
    }

    /** Yeni karar (varsa). */
    private fun yeni(s: Satir): Map<String, Any?> {
        val v = s.o?.varlik ?: return emptyMap()
        fun dok(t: Map<String, com.notauyumu.core.align.TepeBelirginligi.Olcu>?) = t?.mapValues { (_, m) -> m.notalar.map { listOf(Math.round(it.sn * 100) / 100.0, it.midi, Math.round(it.db * 100) / 100.0) } }
        val td = if (s.tepe == null) emptyMap() else mapOf("tepe_notalar" to dok(s.tepe), "tepe_ust" to dok(s.tepeUst), "tepe_alt" to dok(s.tepeAlt))
        return td + mapOf("kanit" to v.kanitlar.values.map { k -> listOf(k.parti, k.ozgu, k.bulunan, k.onset, k.harmonik, k.gucOnsetli, k.gucOnsetsiz, k.nmf, k.tepe, k.tepeNota) },
            "yeni_karar" to v.karar.name, "yeni_partiler" to v.partiler, "yeni_pay" to "%.2f".format(v.baskinPay),
            "yeni_kanit" to v.kanitlar.values.joinToString(",") { k -> "${(s.adlar[k.parti] ?: k.parti).take(3)}:${k.bulunan}/${k.ozgu}h${k.harmonik}o${k.onset}p%.2f".format(k.pay) + (k.nmf?.let { "n%.2f".format(it) } ?: "") + (k.tepe?.let { "t%.1f/${k.tepeNota}".format(it) } ?: "") + (k.tepeBasvuru?.let { "r%.1f".format(it) } ?: "") })
    }

    /**
     * Tahmin: karar ("tek" kesin tek parti, "sor", "cok") ve kayıtta var sayılan ses partileri.
     * Varsayılan: uygulamanın kullandığı özet ([KayitAnalizi.Ozet.kesinTekParti], [KayitAnalizi.Ozet.sorulacak],
     * [KayitAnalizi.Ozet.duyulan]). E2_ESKI=1: EK2 E2 öncesi kural (uyum ≥ VAR ve güç oranı; [KayitAnalizi.varolanPartiler]):
     * tek ses partisi ve eşlik yoksa tek parti.
     */
    private fun tahmin(s: Satir): Pair<String, Set<String>>? {
        val o = s.o ?: return null
        val sesler = sesPartileri(s).toSet()
        if (System.getenv("E2_ESKI") == "1") {
            val v = KayitAnalizi.varolanPartiler(o.eser, o.uyum, o.guc).map { it.id }
            val ses = v.filter { it in sesler }
            return (if (ses.size == 1 && v.size == 1) "tek" else "cok") to ses.toSet()
        }
        val k = when { o.kesinTekParti -> "tek"; o.sorulacak -> "sor"; else -> "cok" }
        return k to o.duyulan.filter { it in sesler }.toSet()
    }

    private fun olcutler(ss: List<Satir>): Map<String, String> {
        fun pct(a: Int, b: Int) = if (b == 0) "-" else "%.1f (%d/%d)".format(100.0 * a / b, a, b)
        val out = LinkedHashMap<String, String>()
        val tek = ss.filter { it.tur == "tek" }
        out["M-E2.1"] = pct(tek.count { tahmin(it)?.first == "tek" }, tek.size)
        for (ad in listOf("Soprano", "Alto", "Tenor", "Bas")) {
            val t = tek.filter { s -> s.adlar[s.dogru.single()]?.startsWith(ad) == true }
            if (t.isNotEmpty()) out["M-E2.1 $ad"] = pct(t.count { tahmin(it)?.first == "tek" }, t.size)
        }
        val alcak = tek.filter { "alcak" in it.senaryo }
        if (alcak.isNotEmpty()) out["M-E2.1 Bas alçak"] = pct(alcak.count { tahmin(it)?.first == "tek" }, alcak.size)
        out["M-E2.2"] = pct(tek.count { tahmin(it)?.second == it.dogru.toSet() }, tek.size)
        val cok = ss.filter { it.tur == "tutti" || it.tur == "ikili" }
        out["sor (tek)"] = pct(tek.count { tahmin(it)?.first == "sor" }, tek.size)
        out["sor (çok)"] = pct(ss.count { (it.tur == "tutti" || it.tur == "ikili") && tahmin(it)?.first == "sor" }, ss.count { it.tur == "tutti" || it.tur == "ikili" })
        out["M-E2.3"] = pct(cok.count { tahmin(it)?.first == "cok" }, cok.size)
        val iki = ss.filter { it.tur == "ikili" }
        out["M-E2.4"] = pct(iki.count { s -> tahmin(s)?.second?.containsAll(s.dogru) == true }, iki.size)
        var sahte = 0; var toplam = 0
        for (s in ss.filter { it.tur != "belirsiz" }) {
            val t = tahmin(s)?.second ?: continue
            val yok = sesPartileri(s).filter { it !in s.dogru }
            toplam += yok.size; sahte += yok.count { it in t }
        }
        out["M-E2.5"] = pct(sahte, toplam)
        // Eski kayıt özeti iletişim kutusunun "kayıtta duyulan" diye varsayılan seçtiği olmayan partiler (uyum ≥ VAR)
        var sI = 0; var tI = 0
        for (s in ss.filter { it.tur != "belirsiz" }) {
            val o = s.o ?: continue
            val yok = sesPartileri(s).filter { it !in s.dogru }
            tI += yok.size; sI += yok.count { (o.uyum[it] ?: 0.0) >= KayitAnalizi.VAR }
        }
        out["M-E2.5 eski iletişim"] = pct(sI, tI)
        return out
    }

    private fun yaz(s: Satir) {
        val r = sonuc(s)
        fun ad(l: Any?) = (l as? List<*>)?.joinToString("+") { (s.adlar[it] ?: it.toString()).substringBefore(",") } ?: "-"
        println("E2 ${s.kume} ${s.parca} ${s.senaryo} doğru=${ad(s.dogru)} eski=${ad(r["eski_partiler"])} özet=${r["tur_ozet"]}:${ad(r["partiler_ozet"])} iletişim=${ad(r["iletisim"])} " +
            "maliyet=${r["maliyet"]} ton=${r["yarimSes"]} uyum=${(r["uyum"] as? Map<*, *>)?.entries?.joinToString(",") { (k, v) -> "${(s.adlar[k] ?: k.toString()).take(3)}$v" }}" +
            r.filterKeys { it.startsWith("yeni") && it != "kanit" }.entries.joinToString("") { (k, v) -> " $k=${if (v is List<*>) ad(v) else v}" })
    }

    private fun etkinlik(model: () -> BasicPitch.Model, wav: File): BasicPitch.Activations {
        val f = File(wav.parentFile, wav.nameWithoutExtension + ".act"); val fo = File(wav.parentFile, wav.nameWithoutExtension + ".onset")
        if (f.exists() && fo.exists() && f.lastModified() >= wav.lastModified()) {
            val a = ActivationStore.decode(f.readBytes()); val o = ActivationStore.decode(fo.readBytes())
            return BasicPitch.Activations(a.nFrames, a.note, o.note)
        }
        val act = BasicPitch.run(model(), KulliyatVeri.wav(wav))
        f.writeBytes(ActivationStore.encode(act))
        fo.writeBytes(ActivationStore.encode(BasicPitch.Activations(act.nFrames, act.onset, act.onset)))
        return act
    }
}
