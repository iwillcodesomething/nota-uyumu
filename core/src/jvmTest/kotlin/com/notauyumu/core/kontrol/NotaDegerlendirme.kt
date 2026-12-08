package com.notauyumu.core.kontrol

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Çıkarım önbelleği (yalnız hız; ANA-TALIMAT-v5 §5 a): kayıt başına SwiftF0 kareleri + X4 A notaları. Anahtar = küme + örnek +
 * wav boyutu + değişme zamanı + [SURUM] (çıkarım kodu değişirse artırılır). Dizin KONTROL_ONBELLEK ya da `build/kontrol-onbellek`
 * (git dışı). KONTROL_ONBELLEK=yok önbelleği kapatır.
 */
object CikarimOnbellek {
    const val SURUM = 1

    fun al(wav: File, kume: String, ornek: String, hesapla: () -> Cikarim): Cikarim {
        val yol = System.getenv("KONTROL_ONBELLEK") ?: "build/kontrol-onbellek"
        if (yol == "yok") return hesapla()
        val f = File(yol, "$kume-$ornek-${wav.length()}-${wav.lastModified()}-v$SURUM.bin")
        if (f.isFile) runCatching { return oku(f) }
        val c = hesapla()
        f.parentFile.mkdirs()
        val gecici = File(f.path + ".tmp${Thread.currentThread().id}")
        DataOutputStream(gecici.outputStream().buffered()).use { o ->
            o.writeInt(c.kareSn.size)
            for (i in c.kareSn.indices) { o.writeDouble(c.kareSn[i]); o.writeDouble(c.kareMidi[i]) }
            o.writeInt(c.notalar.size)
            for (n in c.notalar) { o.writeDouble(n.basSn); o.writeDouble(n.sonSn); o.writeInt(n.midi); o.writeDouble(n.guven) }
        }
        gecici.renameTo(f)
        return c
    }

    private fun oku(f: File): Cikarim = DataInputStream(f.inputStream().buffered()).use { i ->
        val n = i.readInt(); val t = DoubleArray(n); val m = DoubleArray(n)
        for (k in 0 until n) { t[k] = i.readDouble(); m[k] = i.readDouble() }
        val k = i.readInt()
        Cikarim(t, m, List(k) { com.notauyumu.core.cikarma.CikanNota(i.readDouble(), i.readDouble(), i.readInt(), i.readDouble()) })
    }
}

/**
 * Külliyat doğruluğu ↔ motor sonucu (ön-kayıt docs/olcumler/v5-f2-onkayit.md §2). Külliyat notası motor notasına aynı
 * nota_indeksi ve en yakın kayıt zamanıyla (≤ 1,5 sn) eşlenir (tekrarlı formda aynı müziğin başka geçişinde bulunan yer de
 * doğru yerdir; çalınma ölçüsü farklı olur); motorun vermediği not "değerlendirilemedi" sayılır. Ölçü yazılı ölçüyle karşılaştırılır.
 */
class NotaDegerlendirme(private val ornekler: List<Pair<Map<String, Any?>, KontrolSonucu>>, private val ayar: SembolikKontrolMotoru.Ayar) {
    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.l(k: String) = (this[k] as List<Any?>?).orEmpty().map { it as Map<String, Any?> }
    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.m(k: String) = this[k] as Map<String, Any?>?
    private fun Any?.d() = (this as Number?)?.toDouble()
    private fun Any?.i() = (this as Number).toInt()

    class Satir {
        var n = 0; var yakalanan = 0; var olcuDogru = 0; var turDogru = 0; var gri = 0
        val karisiklik = HashMap<String, Int>()
        fun json(): Map<String, Any?> {
            fun o(a: Int, b: Int) = if (b == 0) null else a.toDouble() / b
            return mapOf("n" to n, "yakalama_orani" to o(yakalanan, n), "olcu_dogrulugu" to o(olcuDogru, yakalanan),
                "tur_dogrulugu" to o(turDogru, yakalanan), "degerlendirilemedi_orani" to o(gri, n), "karisiklik" to karisiklik.toSortedMap())
        }
    }

    class Haksiz {
        var n = 0; var degerlendirilen = 0; var kirmizi = 0; var gri = 0
        val tur = HashMap<String, Int>()
        fun json(): Map<String, Any?> {
            fun o(a: Int, b: Int) = if (b == 0) null else a.toDouble() / b
            return mapOf("n_nota" to n, "haksiz_ceza_orani" to o(kirmizi, degerlendirilen), "degerlendirilemedi_orani" to o(gri, n),
                "kirmizi_turleri" to tur.toSortedMap())
        }
    }

    private val hata = sortedMapOf<String, Satir>()
    private val haksiz = sortedMapOf<String, Haksiz>()
    private val tonHata = HashMap<String, MutableList<Double>>()
    private val sahteFazla = HashMap<String, IntArray>() // koşul → [sahte, örnek]

    /** Eşik taraması için ham: (koşul, hatasız mı, hata türü, sapmaCent, zamanSapmaMs, gri mi, eksik mi, oktav mı). */
    private class Ham(val kosul: String, val tur: String?, val cent: Double?, val ms: Double?, val gri: Boolean, val motorTur: HataTuru?, val hatasiz: Boolean)
    private val ham = ArrayList<Ham>()

    /** K-072: ERKEN/GEC hatası bölüm uyarısıdır (nota düzeyi satırlara girmez); eski motorda tek nota kırmızısı. */
    private val bolumModu = !ayar.notaRitim

    // ---- K-072 bölüm ritim (ön-kayıt docs/olcumler/v5-bolum-ritim-onkayit.md §4)
    class BolumHaksiz {
        var kayit = 0; var kayitUyarili = 0; var kayitDegYok = 0; var blok = 0; var blokUyarili = 0; var blokDegYok = 0
        fun json(): Map<String, Any?> {
            fun o(a: Int, b: Int) = if (b == 0) null else a.toDouble() / b
            return mapOf("kayit_n" to kayit, "kayit_uyarili" to kayitUyarili, "haksiz_kayit_orani" to o(kayitUyarili, kayit - kayitDegYok),
                "kayit_degerlendirilemedi_orani" to o(kayitDegYok, kayit), "blok_n" to blok, "blok_uyarili" to blokUyarili,
                "haksiz_blok_orani" to o(blokUyarili, blok - blokDegYok), "blok_degerlendirilemedi_orani" to o(blokDegYok, blok))
        }
    }
    class BolumYakalama {
        var n = 0; var yakalanan = 0; var gri = 0; var turDogru = 0
        val karisiklik = HashMap<String, Int>()
        fun json(): Map<String, Any?> {
            fun o(a: Int, b: Int) = if (b == 0) null else a.toDouble() / b
            return mapOf("n" to n, "yakalama_orani" to o(yakalanan, n), "degerlendirilemedi_orani" to o(gri, n),
                "tur_dogrulugu" to o(turDogru, yakalanan), "karisiklik" to karisiklik.toSortedMap())
        }
    }
    private val bolumHaksiz = sortedMapOf<String, BolumHaksiz>()
    private val bolumYak = sortedMapOf<String, BolumYakalama>()

    init {
        for ((d, s) in ornekler) topla(d, s)
    }

    private fun topla(d: Map<String, Any?>, s: KontrolSonucu) {
        val yer = d.m("yer")!!
        if (yer["var"] != true) return
        val kosul = d["kosul"] as String
        val benim = s.notalar.groupBy { it.notaIndeksi }
        val esl = (yer["olcu_eslemesi"] as List<*>).map { (it as Number).toInt() }
        // hata ölçü aralığı (çalınma) yazılı ölçüye çevrilir: tekrarlı formda aynı müziğin başka geçişi de doğru ölçüdür
        fun olcuIcinde(h: KontrolHatasi, yaziliOlcu: Int) = (h.olcuBas..h.olcuSon).any { esl.getOrNull(it - 1) == yaziliOlcu }
        val fazlalar = d.l("fazla_notalar")
        // motor notası → onu kapsayan hata
        fun hataOf(n: KontrolNotasi): KontrolHatasi? = s.hatalarAcik().firstOrNull { h ->
            h.tur != HataTuru.FAZLA_NOTA && !(bolumModu && (h.tur == HataTuru.ERKEN || h.tur == HataTuru.GEC)) &&
                n.notaIndeksi in h.notaIndeksleri && n.olcu in h.olcuBas..h.olcuSon
        }
        bolumTopla(d, s, kosul)
        val gercekFazla = ArrayList<Pair<Double, Double>>()
        for (n in d.l("notalar")) {
            val tRef = n["kayit_bas"].d() ?: n["plan_bas"].d() ?: 0.0
            val bn = benim[n["nota_indeksi"].i()]?.filter { it.kayitBasSn != null && abs(it.kayitBasSn - tRef) <= 1.5 }
                ?.minByOrNull { abs(it.kayitBasSn!! - tRef) }
            val gri = bn == null || bn.durum == NotaDurumu.DEGERLENDIRILEMEDI
            val h = n.m("hata")
            val olcu = n["yazili_olcu"].i()
            if (h != null) {
                val tur = h["tur"] as String
                val satirlar = mutableListOf(tur)
                h["cent"].d()?.let { if (tur == "PERDE") satirlar += "PERDE_${abs(it).roundToInt()}" }
                h["ms"].d()?.let { satirlar += "${tur}_${abs(it).roundToInt()}" }
                satirlar += "HEPSI"
                satirlar += "HEPSI_$kosul"
                if (tur == "FAZLA_NOTA") {
                    val f = fazlalar.firstOrNull { it["ardindan_nota"].i() == n["nota_indeksi"].i() &&
                        it["kayit_bas"].d()!! >= (n["kayit_bas"].d() ?: 0.0) - 0.05 && it["kayit_bas"].d()!! <= (n["kayit_son"].d() ?: 0.0) + 0.3 }
                    val fb = f?.get("kayit_bas").d(); val fs = f?.get("kayit_son").d()
                    if (fb != null && fs != null) gercekFazla += fb to fs
                    val yakalayan = if (fb == null || fs == null) null else s.hatalarAcik().filter { it.kayitSonSn > fb && it.kayitBasSn < fs }
                        .maxByOrNull { if (it.tur == HataTuru.FAZLA_NOTA) 1 else 0 }
                    for (k in satirlar) hata.getOrPut(k) { Satir() }.apply {
                        this.n++
                        if (yakalayan != null) {
                            yakalanan++
                            if (olcuIcinde(yakalayan, olcu)) olcuDogru++
                            if (yakalayan.tur.name == tur) turDogru++
                            karisiklik.merge(yakalayan.tur.name, 1, Int::plus)
                        }
                    }
                    continue
                }
                val hk = bn?.let { hataOf(it) }
                for (k in satirlar) hata.getOrPut(k) { Satir() }.apply {
                    this.n++
                    if (gri) this.gri++
                    if (hk != null) {
                        yakalanan++
                        if (olcuIcinde(hk, olcu)) olcuDogru++
                        if (hk.tur.name == tur) turDogru++
                        karisiklik.merge(hk.tur.name, 1, Int::plus)
                    }
                }
                ham += Ham(kosul, tur, bn?.sapmaCent, bn?.zamanSapmaMs, gri, hk?.tur, false)
            } else if (n["etkilenen"] != true) {
                for (k in listOf(kosul, "HEPSI")) haksiz.getOrPut(k) { Haksiz() }.apply {
                    this.n++
                    if (gri) this.gri++ else {
                        degerlendirilen++
                        if (bn!!.durum == NotaDurumu.HATALI) { kirmizi++; hataOf(bn)?.let { tur.merge(it.tur.name, 1, Int::plus) } }
                    }
                }
                ham += Ham(kosul, null, bn?.sapmaCent, bn?.zamanSapmaMs, gri, bn?.let { hataOf(it) }?.tur, true)
            }
        }
        // sahte fazladan nota: gerçek fazla aralığına değmeyen FAZLA_NOTA hatası
        val sahte = s.hatalarAcik().count { h -> h.tur == HataTuru.FAZLA_NOTA && gercekFazla.none { (a, b) -> h.kayitSonSn > a && h.kayitBasSn < b } }
        sahteFazla.getOrPut(kosul) { IntArray(2) }.let { it[0] += sahte; it[1]++ }
        // ton: kayıt boyunca ortalama |ô(t) − o(t)|
        val gt = d.m("ton") ?: return
        val ton = s.ton ?: run { tonHata.getOrPut(kosul) { ArrayList() } += Double.NaN; return }
        val L = d["sure_sn"].d()!!
        val e = (0..50).map { k -> val t = L * k / 50
            abs((ton.kaymaCent + ton.egimCentDk * t / 60) - (gt["kayma_cent"].d()!! + gt["egim_cent_dk"].d()!! * t / 60)) }.average()
        tonHata.getOrPut(kosul) { ArrayList() } += e
    }

    /** Bölüm ritim: haksız uyarı (ritim hatası eklenmemiş kayıtlar, 4 ölçülük blok ve kayıt birimi) ve yakalama. */
    private fun bolumTopla(d: Map<String, Any?>, s: KontrolSonucu, kosul: String) {
        val uyarilar = s.hatalarAcik().filter { it.tur == HataTuru.ERKEN || it.tur == HataTuru.GEC }
        val notalarD = d.l("notalar")
        val bolumH = d.l("bolum_hatalari")
        val ritimHatasi = bolumH.isNotEmpty() || notalarD.any { (it.m("hata")?.get("tur") as String?) in setOf("ERKEN", "GEC") }
        val bulundu = s.yer is YerSonucu.Bulundu && !s.eslikNedeniyleGuvenilmez
        fun degerlendirilen(a: Double, b: Double) = s.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI && it.kayitBasSn != null && it.kayitBasSn in a..b }
        if (kosul != "eslik" && !ritimHatasi) {
            val bloklar = notalarD.map { (it["olcu"].i() - 1) / 4 }.toSortedSet()
            for (k in listOf(kosul, "HEPSI")) bolumHaksiz.getOrPut(k) { BolumHaksiz() }.apply {
                kayit++
                val kayitDeg = bulundu && s.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI } >= 8
                if (!kayitDeg) kayitDegYok++ else if (uyarilar.isNotEmpty()) kayitUyarili++
                for (bk in bloklar) {
                    blok++
                    val ara = (bk * 4 + 1)..(bk * 4 + 4)
                    val n = s.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI && it.olcu in ara }
                    if (!bulundu || n < 4) { blokDegYok++; continue }
                    if (uyarilar.any { it.olcuBas <= ara.last && it.olcuSon >= ara.first }) blokUyarili++
                }
            }
        }
        // yakalama: bölüm hataları (yön eşleşmeli uyarı hata aralığına [bas − 0,5, son + 2] değerse)
        for (h in bolumH) {
            val tur = h["tur"] as String; val deger = h["deger"].d()!!
            val yon = h["yon"].i(); val kb = h["kayit_bas"].d()!!; val ks = h["kayit_son"].d()!!
            val yakalayan = uyarilar.filter { it.yon == yon && it.kayitSonSn >= kb - 0.5 && it.kayitBasSn <= ks + 2.0 }.minByOrNull { abs(it.kayitBasSn - kb) }
            val gri = !bulundu || degerlendirilen(kb, ks) < 4
            val ad = if (tur.startsWith("ACELE") || tur.startsWith("SURUKLEME")) "${tur}_${(deger * 100).roundToInt()}" else "${tur}_${deger.roundToInt()}"
            val buyuk = deger >= 0.2 && deger < 1.0 || deger >= 250.0
            for (k in listOf(ad, "BOLUM_HEPSI", if (buyuk) "BOLUM_BUYUK" else "BOLUM_KUCUK")) bolumYak.getOrPut(k) { BolumYakalama() }.apply {
                n++
                if (gri) this.gri++
                if (yakalayan != null) {
                    yakalanan++
                    val t = BolumRitim.tur(s, yakalayan).name
                    karisiklik.merge(t, 1, Int::plus)
                    if (t == tur) turDogru++
                }
            }
        }
        // tek nota ERKEN/GEC (külliyat r2): aynı yönlü uyarı notaya değiyor mu (önce: tek nota kırmızısı)
        for (n in notalarD) {
            val hh = n.m("hata") ?: continue
            val tur = hh["tur"] as String
            if (tur != "ERKEN" && tur != "GEC") continue
            val kb = n["kayit_bas"].d() ?: continue; val ks = n["kayit_son"].d() ?: kb
            val yon = if (tur == "ERKEN") -1 else 1
            val yak = uyarilar.any { it.yon == yon && it.kayitSonSn >= kb - 0.3 && it.kayitBasSn <= ks + 0.3 }
            val gri = !bulundu || degerlendirilen(kb - 0.05, ks).let { it == 0 }
            for (k in listOf("TEK_${tur}_${abs(hh["ms"].d() ?: 0.0).roundToInt()}", "TEK_HEPSI")) bolumYak.getOrPut(k) { BolumYakalama() }.apply {
                this.n++; if (gri) this.gri++; if (yak) yakalanan++
            }
        }
    }

    fun bolumJson(): Map<String, Any?> = mapOf(
        "haksiz" to bolumHaksiz.mapValues { it.value.json() },
        "yakalama" to bolumYak.mapValues { it.value.json() },
        "hedef" to mapOf("haksiz_blok_en_cok" to 0.02, "bolum_buyuk_yakalama_en_az" to 0.80, "bolum_kucuk_yakalama_en_az" to 0.40),
    )

    fun hataJson(): Map<String, Any?> = hata.mapValues { it.value.json() } + mapOf("hedef" to mapOf("yakalama" to 0.99, "olcu" to 0.98, "tur" to 0.95))

    fun haksizJson(): Map<String, Any?> = haksiz.mapValues { it.value.json() } + mapOf("hedef" to mapOf("temiz" to 0.02, "gurultu" to 0.05, "eslik" to 0.05))

    fun tonJson(): Map<String, Any?> {
        val hepsi = tonHata.values.flatten()
        fun satir(x: List<Double>): Map<String, Any?> {
            val g = x.filter { !it.isNaN() }.sorted()
            return mapOf("n" to x.size, "on_cent_icinde_orani" to if (x.isEmpty()) null else x.count { !it.isNaN() && it <= 10.0 }.toDouble() / x.size,
                "ortanca_hata_cent" to g.getOrNull(g.size / 2), "en_kotu_cent" to g.lastOrNull(),
                "degerlendirilemedi_orani" to if (x.isEmpty()) null else x.count { it.isNaN() }.toDouble() / x.size)
        }
        return tonHata.toSortedMap().mapValues { satir(it.value) } + mapOf("HEPSI" to satir(hepsi))
    }

    fun sahteFazlaJson(): Map<String, Any?> = sahteFazla.toSortedMap().mapValues { mapOf("sahte" to it.value[0], "ornek" to it.value[1]) }

    /** Eşik taraması (ön-kayıt §3): ham sapmalardan, nota düzeyinde (gruplama yok). OKTAV/EKSIK motor kararından. */
    fun taramaJson(): List<Map<String, Any?>> {
        val out = ArrayList<Map<String, Any?>>()
        for (ep in listOf(30.0, 35.0, 40.0, 45.0, 50.0, 57.0)) for (er in listOf(50.0, 60.0, 70.0, 80.0, 100.0)) {
            fun tur(h: Ham): HataTuru? {
                if (h.gri) return null
                if (h.motorTur == HataTuru.OKTAV || h.motorTur == HataTuru.EKSIK_NOTA) return h.motorTur
                val c = h.cent ?: return null
                if (abs(c) >= ep) return HataTuru.PERDE
                val m = h.ms ?: return null
                return if (abs(m) >= er) (if (m < 0) HataTuru.ERKEN else HataTuru.GEC) else null
            }
            val satir = LinkedHashMap<String, Any?>(); satir["perde_esik"] = ep; satir["ritim_esik"] = er
            for (k in listOf("temiz", "gurultu", "eslik", "hatali", "ton_sabit", "ton_yavas")) {
                val x = ham.filter { it.hatasiz && it.kosul == k && !it.gri }
                satir["haksiz_$k"] = if (x.isEmpty()) null else x.count { tur(it) != null }.toDouble() / x.size
                // kaynağına göre (ön-kayıt ek 1): perde (PERDE/OKTAV) ve ritim (ERKEN/GEC) payı ayrı
                satir["haksiz_perde_$k"] = if (x.isEmpty()) null else x.count { tur(it) == HataTuru.PERDE || tur(it) == HataTuru.OKTAV }.toDouble() / x.size
                satir["haksiz_ritim_$k"] = if (x.isEmpty()) null else x.count { tur(it) == HataTuru.ERKEN || tur(it) == HataTuru.GEC }.toDouble() / x.size
            }
            for (t in listOf("PERDE", "OKTAV", "ERKEN", "GEC", "EKSIK_NOTA")) {
                val x = ham.filter { it.tur == t }
                satir["yakalama_$t"] = if (x.isEmpty()) null else x.count { tur(it) != null }.toDouble() / x.size
                satir["tur_$t"] = x.count { tur(it)?.name == t }.toDouble() / x.count { tur(it) != null }.coerceAtLeast(1)
            }
            out += satir
        }
        return out
    }

    fun yazdir() {
        println("HATA: " + hata.map { (k, v) -> val j = v.json(); "$k n=${j["n"]} yak=${j["yakalama_orani"]} olcu=${j["olcu_dogrulugu"]} tur=${j["tur_dogrulugu"]} gri=${j["degerlendirilemedi_orani"]} kar=${j["karisiklik"]}" }.joinToString("\n  "))
        println("HAKSIZ: " + haksiz.map { (k, v) -> val j = v.json(); "$k n=${j["n_nota"]} haksiz=${j["haksiz_ceza_orani"]} gri=${j["degerlendirilemedi_orani"]} ${j["kirmizi_turleri"]}" }.joinToString("\n  "))
        println("TON: ${tonJson()}")
        println("SAHTE_FAZLA: ${sahteFazlaJson()}")
        println("BOLUM_HAKSIZ: " + bolumHaksiz.map { (k, v) -> "$k ${v.json()}" }.joinToString("\n  "))
        println("BOLUM_YAKALAMA: " + bolumYak.map { (k, v) -> "$k ${v.json()}" }.joinToString("\n  "))
    }
}
