package com.notauyumu.core.align

import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.transcribe.BasicPitch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Bir çalışma kaydının notaya göre otomatik özeti (Ek görev 3 §1.3): kayıt türü, hangi partiler, ton farkı,
 * eserin hangi bölümü, tempo. Uygulama kayıt seçilince bu özeti gösterir; kullanıcı yanlışsa düzeltir.
 *
 * Yöntem: kayıt önce bütün partilerle (kroma) eşlenir; her parti için "notalarının kayıtta duyulan payı" (uyum)
 * ölçülür. Uyumu [VAR] ve üstünde olan partiler kayıtta var sayılır; sonra eşleme yalnız bu partilerle
 * yinelenir (tek partili kayıtta bütün partilerin kroması gürültü olur) ve uyum yeniden ölçülür.
 */
object KayitAnalizi {
    /** Bu uyum ve üstündeki parti kayıtta söyleniyor/çalınıyor sayılır. */
    var VAR = 0.5

    /** Öne çıkarılmış parti: ortalama gücü öbür partilerin medyanının en az bu katı. */
    var VURGU = 1.5

    enum class Tur(val ad: String) {
        TEK_PARTI("tek parti"), BIRKAC_PARTI("birkaç parti"), TUTTI("tutti"), TUTTI_PIYANO("tutti + piyano"),
        /** Çalışma kaydı: bütün partiler var, bir parti öne çıkarılmış. */
        TUTTI_VURGULU("tutti, bir parti öne çıkarılmış"),
        PARTI_PIYANO("parti + piyano"), YALNIZ_PIYANO("yalnız piyano"),
    }

    /** Eşleşme: notanın hangi parti alt kümesiyle (tümü, yalnız sesler ya da tek parti) en iyi eşlendiği. */
    /** [donusteTekrar]: kayıt formun "D.S./D.C. sonrası tekrarlar alınır" yorumuyla eşlendi (Görev 3 A). */
    class Eslesme(val maliyet: Double, val altKume: List<String>, val match: ScoreAligner.Match, val donusteTekrar: Boolean = false)

    /**
     * Kaydı notayla eşler. Tek partili bir kayıt bütün partilerin kromasıyla zayıf eşleşir; bu yüzden bütün partiler,
     * yalnız ses partileri, her ses partisi tek başına ve (3–4 ses partisinde) her parti çifti denenir; en düşük
     * maliyetli olan seçilir.
     */
    fun eslesme(
        score: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime,
        /** Kullanıcı düzeltmesi: kayıtta yalnız bu partiler var. */
        zorlaPartiler: List<String>? = null,
        /** Kullanıcı düzeltmesi: kayıt notadan bu kadar yarım ses yüksek. */
        zorlaYarimSes: Int? = null,
    ): Eslesme? {
        // Görev 3 A: form biliniyorsa kayıt formuna göre açılmış esere eşlenir; sıçramalar yalnız bölüm sınırlarında.
        // D.S./D.C. varsa iki yorum (dönüşte tekrarlı/tekrarsız) denenir, maliyeti düşük olan seçilir; kullanıcı form
        // düzenleyicide birini seçtiyse yalnız o.
        val f = score.form
        if (f != null && !f.bos && (f.dsOlcu != null || f.dcOlcu != null) && f.donusteTekrar != null) {
            return eslesmeTek(score.formaGoreAc(f.donusteTekrar), act, time, zorlaPartiler, zorlaYarimSes, true, f.donusteTekrar)
        }
        if (f != null && !f.bos && (f.dsOlcu != null || f.dcOlcu != null)) {
            val a = eslesmeTek(score.formaGoreAc(false), act, time, zorlaPartiler, zorlaYarimSes, true, false)
            val b = eslesmeTek(score.formaGoreAc(true), act, time, zorlaPartiler, zorlaYarimSes, true, true)
            return listOfNotNull(a, b).minByOrNull { it.maliyet }
        }
        return eslesmeTek(score.formaGoreAc(), act, time, zorlaPartiler, zorlaYarimSes, f?.bos == false, false)
    }

    private fun eslesmeTek(
        score: Score, act: BasicPitch.Activations, time: (Int) -> Double, zorlaPartiler: List<String>?, zorlaYarimSes: Int?,
        formaGore: Boolean, donusteTekrar: Boolean,
    ): Eslesme? {
        val sesler = score.lines.filter { !it.accompaniment && it.notes.isNotEmpty() }
        val adaylar = LinkedHashSet<List<String>>()
        adaylar += score.lines.map { it.id }
        if (sesler.size < score.lines.size) adaylar += sesler.map { it.id }
        if (sesler.size > 1) sesler.forEach { adaylar += listOf(it.id) }
        // İki partili kayıtlar (ör. "soprano-tenor"): ses partisi azsa çiftler de denenir
        if (sesler.size in 3..4) for (i in sesler.indices) for (j in i + 1 until sesler.size) adaylar += listOf(sesler[i].id, sesler[j].id)
        if (zorlaPartiler != null) { adaylar.clear(); adaylar += zorlaPartiler }
        var en: Eslesme? = null
        for (a in adaylar) {
            val alt = score.copy(lines = score.lines.filter { it.id in a })
            val m = (if (zorlaYarimSes != null) ScoreAligner.alignKey(alt, act, zorlaYarimSes, time, formaGore) else ScoreAligner.alignAnyKey(alt, act, time, formaGore)) ?: continue
            if (en == null || m.alignment.cost < en.maliyet) en = Eslesme(m.alignment.cost, a, m, donusteTekrar)
        }
        return en
    }

    data class TempoDegisimi(val olcuBas: String, val olcuBit: String, val tur: String, val oran: Double)

    data class Ozet(
        val tur: Tur,
        /** Kayıtta var sayılan partilerin id'leri (ses + eşlik). */
        val partiler: List<String>,
        /** Her partinin kayıtla uyumu (0..1). */
        val uyum: Map<String, Double>,
        /** Her partinin kayıttaki ortalama duyulma gücü (0..1). */
        val guc: Map<String, Double>,
        /** Kayıt notadan kaç yarım ses yüksek (+) ya da pes (−). */
        val yarimSes: Int,
        /** Eşleme maliyeti (0 iyi; uygulama 0,28 üstünü reddeder). */
        val maliyet: Double,
        /** Kayıtta duyulan en küçük ve en büyük ölçü (notadaki sıraya göre). */
        val ilkOlcu: String,
        val sonOlcu: String,
        /** Kayıt eserin bütün ölçülerini kapsıyor mu. */
        val tamami: Boolean,
        /** Kayıtta geri dönüş (tekrar, dolap) sayısı. */
        val tekrar: Int,
        /** Ortalama (medyan) tempo, çeyrek nota / dakika. */
        val tempo: Double,
        val tempoDegisimleri: List<TempoDegisimi>,
        /**
         * Kayıtta duyulup notadaki hiçbir partinin (oktav farkı affedilerek) açıklamadığı seslerin payı (0..1).
         * Yüksekse kayıt başka bir düzenleme olabilir (ör. notada olmayan tenor/bas partisi).
         */
        val aciklanmayan: Double,
        /** Kayıt zamanına taşınmış eser (uygulama bunu kullanır). */
        val eser: Score,
        /**
         * EK §2.3: aynı partiyi bir oktav aşağıda (ya da yukarıda) ayrıca söyleyenler, ör. soprano partisini tenorlar.
         * Kroma oktavı attığı için eşleme bunu göremez; oktavı koruyan Basic Pitch etkinliğinden bulunur ([oktavIkizleri]).
         */
        val ikizler: List<OktavIkizi> = emptyList(),
        /** EK §2.2: akla yatkın olmayan tempo sıçramaları ([tempoSicramalari]); hizalama hatası belirtisidir. */
        val sicramalar: List<TempoDegisimi> = emptyList(),
        /** Görev 4 B: kayıt formun "D.S./D.C. sonrası tekrarlar alınır" yorumuyla eşlendi ([Eslesme.donusteTekrar]). */
        val donusteTekrar: Boolean = false,
        /** G5 T7: kaydın notada olmayan bölümleri (sn; [ScoreAligner.Alignment.notadaYok]); hiçbir ölçüye bağlı değil. */
        val notadaYok: List<ClosedFloatingPointRange<Double>> = emptyList(),
        /** EK2 E2: nota bilgili parti varlığı (harmonik farkındalıklı; [PartiVarligi]). Elle seçimde null. */
        val varlik: PartiVarligi.Sonuc? = null,
        /**
         * Kayıtta var sayılan bütün partiler (ses + eşlik). [partiler]'den farkı: öne çıkarılmış partili çalışma kaydında
         * [partiler] yalnız öne çıkan partidir, bu ise hepsi. Kayıt özeti iletişim kutusunun varsayılan seçimi budur.
         */
        val duyulan: List<String> = partiler,
    ) {
        /**
         * EK2 E2 §4: kayıt büyük olasılıkla tek parti ama kesin değil (öbür partilerin zayıf izi var ya da baskın partinin
         * kanıtı zayıf). Uygulama reddetmez, sorar ("Bu kayıt büyük ölçüde bas (%97) ... kullanılsın mı?").
         */
        val sorulacak: Boolean get() = varlik?.karar == PartiVarligi.Karar.SOR && partiler.size == 1

        /** Kesin tek parti (harmonik farkındalıklı karar ya da kullanıcının elle seçimi). */
        val kesinTekParti: Boolean get() = tur == Tur.TEK_PARTI && partiler.size == 1 && !sorulacak

        /** Baskın partinin enerji payı (yüzde; varlık ölçüsü yoksa null). */
        val baskinYuzde: Int? get() = varlik?.takeIf { it.baskin != null }?.let { (it.baskinPay * 100).roundToInt() }

        /** Kullanıcıya gösterilecek tek satır, ör. "Bas partisi, ölçü 1–64, notadan 1 yarım ses yüksek". */
        fun metin(adlar: Map<String, String>): String {
            val p = when (tur) {
                Tur.YALNIZ_PIYANO -> "Yalnız piyano"
                Tur.TUTTI -> "Bütün partiler (tutti)"
                Tur.TUTTI_PIYANO -> "Bütün partiler ve piyano"
                Tur.TUTTI_VURGULU -> "Bütün partiler, ${partiler.mapNotNull { adlar[it] }.joinToString()} öne çıkarılmış"
                // EK2 E2 §5: emin olunmayan tek parti güven düzeyiyle söylenir
                else -> if (sorulacak) "Büyük olasılıkla ${partiler.mapNotNull { adlar[it] }.joinToString()} partisi" +
                    (baskinYuzde?.let { " (%$it)" } ?: "")
                else partiler.mapNotNull { adlar[it] }.joinToString(" + ") + if (tur == Tur.TEK_PARTI) " partisi" else ""
            }
            val bolum = if (tamami) "eserin tamamı" else "ölçü $ilkOlcu–$sonOlcu"
            val ton = when {
                yarimSes == 0 -> "notayla aynı tonda"
                else -> "notadan ${abs(yarimSes)} yarım ses ${if (yarimSes > 0) "yüksek" else "pes"}"
            }
            val tek = if (tekrar > 0) ", $tekrar tekrar" else ""
            val fark = (if (aciklanmayan >= FARKLI_DUZENLEME) ". Kayıtta notada olmayan sesler var (%${(aciklanmayan * 100).roundToInt()}): başka bir düzenleme olabilir" else "") +
                (if (sicramalar.isNotEmpty()) ". Ölçü ${sicramalar.joinToString { "${it.olcuBas}–${it.olcuBit}" }} arasında tempo ani değişiyor: kayıt burada notaya tam oturmamış olabilir" else "")
            if (ikizler.isNotEmpty()) {
                // EK §2.3: "Bu kayıtta Soprano ve Tenor birlikte (oktav aralıklı) söylüyor."
                val kim = ikizler.joinToString(", ") { i ->
                    if (i.ad != null && i.ikizAd != null) "${i.ad} ve ${i.ikizAd}" else "${adlar[i.parti] ?: i.parti} partisini iki ayrı grup"
                }
                val kalan = "$bolum$tek, $ton, tempo ≈ ${tempo.roundToInt()}$fark"
                return "Bu kayıtta $kim birlikte (oktav aralıklı) söylüyor. " + kalan.replaceFirstChar { it.uppercase() }
            }
            return "$p, $bolum$tek, $ton, tempo ≈ ${tempo.roundToInt()}$fark"
        }
    }

    /**
     * Bir partinin kayıtta bir oktav aşağıda ([kayma] = −12) ya da yukarıda (+12) ayrıca söylenmesi. [ad]/[ikizAd]:
     * notadaki partinin ve onu oktav aralıkla söyleyenlerin ses türü (ör. Soprano / Tenor); bilinmiyorsa null.
     * [uyum]: kaydırılmış notaların kayıtta duyulan payı; [oran]: kaydırılmış perdenin ortalama gücünün yazılı perdeninkine oranı.
     */
    data class OktavIkizi(val parti: String, val kayma: Int, val uyum: Double, val oran: Double, val ad: String?, val ikizAd: String?) {
        /** Puanlama için ikizin kendi partisi: notalar onun oktavında (koristin seçtiği parti kendi oktavında puanlanır). */
        fun hat(eser: Score): com.notauyumu.core.VoiceLine? = eser.lines.firstOrNull { it.id == parti }?.let { l ->
            l.copy(id = "${l.id}@${kayma}", name = ikizAd ?: "${l.name} (${if (kayma < 0) "bir oktav aşağı" else "bir oktav yukarı"})",
                notes = l.notes.map { it.copy(midi = it.midi + kayma) })
        }
    }

    /** İkiz kabul eşikleri (ölçümle seçilir: docs/GERCEK-TEST-SONUCLARI.md, EK §2.3). */
    var IKIZ_UYUM = 0.5
    /** Yukarıdaki oktav ikizi için: 2. harmonik sızıntısını ayırmak üzere güç oranı alt sınırı. */
    var IKIZ_ORAN_UST = 0.6
    /** Aşağıdaki oktav ikizi için güç oranı alt sınırı. */
    var IKIZ_ORAN_ALT = 0.4

    /**
     * Notadaki ses türü adları: parti adında varsa o (Soprano, Mezzosoprano, Alto, Tenor, Bas); yoksa yalnız kadın
     * (ortanca perde ≥ C4) ya da yalnız erkek partilerinden oluşan 2–3 partili notada perde sırasına göre.
     */
    fun sesTurleri(score: Score): Map<String, String> {
        val turler = listOf("Mezzosoprano", "Soprano", "Alto", "Tenor", "Bas")
        val sesler = score.lines.filter { !it.accompaniment && !it.partName.startsWith("Solo") && !it.name.startsWith("Solo") && it.notes.isNotEmpty() }
        val adli = sesler.mapNotNull { l -> turler.firstOrNull { l.name.contains(it, true) || l.partName.contains(it, true) }?.let { l.id to it } }.toMap()
        if (adli.size == sesler.size) return adli
        fun med(l: com.notauyumu.core.VoiceLine) = l.notes.map { it.midi }.sorted()[l.notes.size / 2]
        val sirali = sesler.sortedByDescending(::med)
        val kadin = sirali.all { med(it) >= 60 }; val erkek = sirali.all { med(it) < 60 }
        val adlar = when {
            kadin && sirali.size == 2 -> listOf("Soprano", "Alto")
            kadin && sirali.size == 3 -> listOf("Soprano", "Mezzosoprano", "Alto")
            erkek && sirali.size == 2 -> listOf("Tenor", "Bas")
            else -> return adli
        }
        return sirali.mapIndexed { i, l -> l.id to adlar[i] }.toMap()
    }

    /** Oktav aralıkla aynı partiyi söyleyen ses türü: kadın partisinin bir oktav aşağısı erkek, erkek partisinin yukarısı kadın. */
    fun ikizTuru(tur: String?, kayma: Int): String? = when {
        tur == null -> null
        kayma < 0 && (tur == "Soprano" || tur == "Mezzosoprano") -> "Tenor"
        kayma < 0 && tur == "Alto" -> "Bas"
        kayma > 0 && tur == "Tenor" -> "Soprano"
        kayma > 0 && tur == "Bas" -> "Alto"
        else -> null
    }

    /**
     * EK §2.3: kayıtta var sayılan her ses partisi için, notaları bir oktav aşağıda ve yukarıda da duyuluyor mu.
     * Kroma oktavı attığı için Basic Pitch'in oktavı koruyan perde etkinliği kullanılır; her aday ayrı değerlendirilir,
     * birden çok ikiz kabul edilebilir. Yalnız, o anda notada başka hiçbir partinin o (kaydırılmış) perdeyi söylemediği
     * notalar sayılır (koro yazımında partiler zaman zaman oktav katlar). Harmonik sızıntısı: bir oktav aşağıda söyleyenin
     * 2. harmoniği yazılı perdede, yazılı perdeyi söyleyenin 2. harmoniği bir oktav yukarıda görünür; bu yüzden
     * kaydırılmış perdenin ortalama gücü yazılı perdeninkinin [IKIZ_ORAN_UST]/[IKIZ_ORAN_ALT] katından az değilse kabul.
     */
    fun oktavIkizleri(eser: Score, act: BasicPitch.Activations, varolan: List<String>, time: (Int) -> Double = BasicPitch::frameToTime): List<OktavIkizi> {
        val turler = sesTurleri(eser)
        val out = ArrayList<OktavIkizi>()
        for (l in eser.lines.filter { it.id in varolan && !it.accompaniment }) {
            val digerleri = eser.lines.filter { it.id != l.id }
            for (d in intArrayOf(-12, 12)) {
                val temiz = l.notes.filter { n -> digerleri.none { o -> o.notes.any { it.midi == n.midi + d && it.startSec < n.endSec && it.endSec > n.startSec } } }
                if (temiz.size < 8 || temiz.size < l.notes.size / 3) continue
                fun tek(k: Int) = eser.copy(lines = listOf(l.copy(notes = temiz.map { it.copy(midi = it.midi + k) })))
                val uyum = ScoreAligner.agreement(tek(d), act, time).values.single()
                val gKay = ScoreAligner.meanSupport(tek(d), act, time).values.single()
                val gYaz = ScoreAligner.meanSupport(tek(0), act, time).values.single()
                val oran = if (gYaz > 1e-9) gKay / gYaz else 0.0
                if (uyum >= IKIZ_UYUM && oran >= (if (d > 0) IKIZ_ORAN_UST else IKIZ_ORAN_ALT))
                    out += OktavIkizi(l.id, d, uyum, oran, turler[l.id]?.takeIf { ikizTuru(it, d) != null }, ikizTuru(turler[l.id], d))
            }
        }
        return out
    }

    fun analiz(
        score: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime, es: Eslesme? = null,
        zorlaPartiler: List<String>? = null, zorlaYarimSes: Int? = null,
        /** EK3 X4 (C): kaydın sesi (mono, [sr] Hz); verilirse parti varlığına nota bilgili ayırma enerjisi katılır. */
        ses: FloatArray? = null, sr: Int = 22050,
    ): Ozet? {
        val e = es ?: eslesme(score, act, time, zorlaPartiler, zorlaYarimSes) ?: return null
        val match = e.match
        // Eşleme formuna göre açılmış esere yapıldı; zamanlama da onun üstüne kurulur
        val acik = score.formaGoreAc(e.donusteTekrar)
        val eser = ScoreAligner.refineOnsets(ScoreAligner.retime(ScoreAligner.transpose(acik, match.semitones), match.alignment), act, time,
            capaPartileri = e.altKume.toSet(), serbestEtiket = ScoreAligner.tempoSerbest(acik).let { f -> acik.measures.filterIndexed { i, _ -> f[i] }.map { it.label }.toSet() })
        val uyum = ScoreAligner.agreement(eser, act, time)
        val guc = ScoreAligner.meanSupport(eser, act, time)
        val varlik = if (zorlaPartiler == null) PartiVarligi.olc(eser, act, time,
            // Ayırma notadaki zamana dayanır: eşleme güvenilmezse (uygulamanın reddettiği maliyet) kullanılmaz
            ses = ses?.takeIf { match.alignment.cost <= PartiVarligi.NMF_EN_FAZLA_MALIYET }, sr = sr) else null
        val eskiVar = if (zorlaPartiler != null) score.lines.filter { it.id in zorlaPartiler } else varolanPartiler(score, uyum, guc)
        // EK2 E2: ses partileri harmonik farkındalıklı varlık kararıyla. Tek parti (kesin ya da sorulacak): yalnız baskın
        // parti (öbür partilerin "uyumu" alçak sesin harmoniklerinden gelebilir). Çok partili: eski kural (öne çıkarılmış
        // parti ve tutti ayrımı onunla ölçüldü); eski kural tek ses partisi bulduysa yeni kararın partileri eklenir.
        // Eşlik (piyano) eski kuralla.
        val varolan = when {
            varlik == null -> eskiVar
            varlik.karar != PartiVarligi.Karar.COK_PARTILI && varlik.baskin != null ->
                eskiVar.filter { it.accompaniment } + score.lines.filter { it.id == varlik.baskin }
            varlik.karar == PartiVarligi.Karar.COK_PARTILI && eskiVar.count { !it.accompaniment } < 2 ->
                score.lines.filter { l -> l in eskiVar || l.id in varlik.partiler }
            else -> eskiVar
        }
        val sesler = score.lines.filter { !it.accompaniment }
        val sesVar = varolan.filter { !it.accompaniment }
        val piyanoVar = varolan.any { it.accompaniment }
        // Öne çıkarılmış parti: bütün partiler varken birinin ortalama gücü öbürlerinin medyanından belirgin yüksek
        val sesGuc = sesVar.map { (guc[it.id] ?: 0.0) to it }.sortedByDescending { it.first }
        val vurgu = if (zorlaPartiler == null && sesVar.size >= 2) {
            val digerleri = sesGuc.drop(1).map { it.first }.sorted()
            val med = digerleri[digerleri.size / 2]
            sesGuc[0].second.takeIf { sesGuc[0].first >= VURGU * med }
        } else null
        val tur = when {
            sesVar.isEmpty() && piyanoVar -> Tur.YALNIZ_PIYANO
            vurgu != null && sesVar.size == sesler.size -> Tur.TUTTI_VURGULU
            sesVar.size == sesler.size && sesler.size > 1 -> if (piyanoVar) Tur.TUTTI_PIYANO else Tur.TUTTI
            piyanoVar -> Tur.PARTI_PIYANO
            sesVar.size <= 1 -> Tur.TEK_PARTI
            else -> Tur.BIRKAC_PARTI
        }
        val olculer = eser.measures
        val etiketler = olculer.map { it.label.toIntOrNull() }
        val tekrar = etiketler.zipWithNext().count { (a, b) -> a != null && b != null && b <= a }
        val tamami = score.measures.map { it.label }.toSet().all { l -> olculer.any { it.label == l } }
        // Kapsanan ölçüler: notadaki sıraya göre en küçük ve en büyük (tekrarlı kayıtta ilk/son ziyaret yanıltır)
        val sira = score.measures.withIndex().associate { it.value.label to it.index }
        val ziyaret = olculer.mapNotNull { m -> sira[m.label]?.let { it to m.label } }
        val kapsam = if (ziyaret.isEmpty()) ("" to "") else ziyaret.minBy { it.first }.second to ziyaret.maxBy { it.first }.second
        val (tempo, degisim) = tempoAnalizi(eser)
        val aciklanmayan = aciklanmayanPay(eser, act, time)
        val partiler = if (tur == Tur.TUTTI_VURGULU) listOf(vurgu!!.id) else varolan.map { it.id }
        val ikizler = if (tur == Tur.YALNIZ_PIYANO) emptyList() else oktavIkizleri(eser, act, sesVar.map { it.id }, time)
        return Ozet(tur, partiler, uyum, guc, match.semitones, match.alignment.cost,
            kapsam.first, kapsam.second, tamami, tekrar, tempo, degisim, aciklanmayan, eser, ikizler,
            tempoSicramalari(eser, acik), e.donusteTekrar, match.alignment.notadaYok, varlik, varolan.map { it.id })
    }

    /**
     * Kayıtta var sayılan partiler: uyumu [VAR] ve üstünde olanlar; G5 T7: ayrıca ortalama duyulma gücü en güçlü partininkinin
     * en az [GUC_ORANI] katı. Kök neden: ölçü sınırları kayda daha iyi oturunca Bisiklet Bas kaydında (yalnız bas) tenor
     * notalarının uyumu 0,43 → 0,57 çıkıp tenor "var" sayılıyordu; gücü ise basınkinin 0,37'si (gerçek çok partili
     * kayıtlarda en zayıf parti en güçlünün ≥ 0,51'i: Bisiklet çalışma kayıtları, J'entends).
     */
    fun varolanPartiler(score: Score, uyum: Map<String, Double>, guc: Map<String, Double>): List<com.notauyumu.core.VoiceLine> {
        val aday = score.lines.filter { (uyum[it.id] ?: 0.0) >= VAR }
        val enGuclu = aday.maxOfOrNull { guc[it.id] ?: 0.0 } ?: 0.0
        return aday.filter { (guc[it.id] ?: 0.0) >= GUC_ORANI * enGuclu }
    }

    /**
     * EK2 E2 §6: kayıtta parti [parti] söylenirken arka planda duyulan öbür ses partilerinin notaları (hedefli perde
     * ölçümünün bastırdığı harmonik bantları için). Tek parti kaydında boştur: orada öbür partilerin yazılı perdelerinde
     * duyulan ses, söyleyenin kendi harmoniğidir; onu "öbür partinin sesi" saymak söyleyenin kanıtını atar.
     */
    fun arkaPlanNotalari(ozet: Ozet, eser: Score, parti: String): List<Note> =
        if (ozet.tur == Tur.TEK_PARTI || ozet.tur == Tur.PARTI_PIYANO && ozet.duyulan.count { id -> eser.lines.any { it.id == id && !it.accompaniment } } <= 1) emptyList()
        else eser.lines.filter { it.id != parti && !it.accompaniment && it.id in ozet.duyulan }.flatMap { it.notes }

    /** [varolanPartiler]: var sayılan partinin gücünün en güçlü partininkine en küçük oranı. */
    var GUC_ORANI = 0.45

    /** Kayıtta notada olmayan ses payı bu ve üstündeyse özette uyarı verilir. */
    var FARKLI_DUZENLEME = 0.12

    /**
     * Kayıttaki belirgin seslerden (etkinlik ≥ 0,5) kaçının o anda notada (herhangi bir partide, ±1 yarım ses ve
     * oktav farkı affedilerek) karşılığı yok. Eserin kayıtla eşlenen zaman aralığında hesaplanır.
     */
    fun aciklanmayanPay(eser: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime): Double {
        val notalar = eser.lines.flatMap { it.notes }.sortedBy { it.startSec }
        if (notalar.isEmpty()) return 0.0
        val bas = eser.measures.first().startSec; val bit = eser.measures.last().endSec
        var tum = 0; var acik = 0
        var k = 0
        val calan = ArrayList<com.notauyumu.core.Note>()
        for (f in 0 until act.nFrames) {
            val t = time(f)
            if (t < bas || t > bit) continue
            while (k < notalar.size && notalar[k].startSec <= t) { calan += notalar[k]; k++ }
            calan.removeAll { it.endSec < t }
            val sinif = BooleanArray(12)
            for (n in calan) for (d in -1..1) sinif[(n.midi + d).mod(12)] = true
            for (p in 0 until BasicPitch.N_PITCH) if (act.note[f][p] >= 0.5f) {
                tum++
                if (sinif[(p + BasicPitch.MIDI_OFFSET).mod(12)]) acik++
            }
        }
        return if (tum == 0) 0.0 else 1.0 - acik.toDouble() / tum
    }

    /** Bu kattan büyük ölçüden ölçüye tempo değişimi, notada işareti yoksa akla yatkın sayılmaz (EK §2.1). */
    var SICRAMA = 1.4

    /**
     * EK §2.1/§2.2: kayıtta art arda gelen ve notada da ardışık iki ölçü arasında yerel tempo (çeyrek/dk) [SICRAMA] katından
     * fazla değişiyorsa sıçramadır. Notada tempo işareti olan (ScoreAligner.tempoSerbest) ölçülerde ve tekrar/sıçrama
     * sınırlarında sayılmaz. [nota]: formuna göre açılmış nota (işaretler için).
     */
    fun tempoSicramalari(eser: Score, nota: Score? = null): List<TempoDegisimi> {
        val m = eser.measures
        val serbestEtiket = nota?.let { n -> val f = ScoreAligner.tempoSerbest(n); n.measures.filterIndexed { i, _ -> f[i] }.map { it.label }.toSet() } ?: emptySet()
        fun tempo(o: com.notauyumu.core.Measure): Double? {
            val q = if (o.quarters > 0) o.quarters else return null
            val d = o.endSec - o.startSec
            return if (d > 0.05) q * 60 / d else null
        }
        val out = ArrayList<TempoDegisimi>()
        for (i in 1 until m.size) {
            val a = m[i - 1].label.toIntOrNull(); val b = m[i].label.toIntOrNull()
            if (a == null || b == null || b != a + 1) continue
            if (m[i].label in serbestEtiket || m[i - 1].label in serbestEtiket) continue
            // G5 T7: kaydın son ölçüsünün sonu gözlenmez (tutulan ses kaydın sonuna, sönümüne dek sürer; Bisiklet çalışma
            // kayıtları 77. ölçüde biter): temposu ölçülemez, sıçrama sayılmaz.
            if (i == m.size - 1) continue
            val t0 = tempo(m[i - 1]) ?: continue; val t1 = tempo(m[i]) ?: continue
            val r = t1 / t0
            if (r > SICRAMA || r < 1 / SICRAMA) out += TempoDegisimi(m[i - 1].label, m[i].label, if (r > 1) "hızlanma" else "yavaşlama", r)
        }
        return out
    }

    /** [aciklanmayanDokum] sonucu: pay, sayılan etkinlik, sınıf → etkinlik sayısı, ölçü başına notada olmayan payı. */
    class Dokum(val pay: Double, val toplam: Int, val siniflar: Map<String, Int>, val olcuPayi: DoubleArray)

    /**
     * EK §2.4: [aciklanmayanPay]'ın saydığı notada olmayan etkinliklerin kaynağı (Hakem sınıflarıyla):
     * HESAPLAMA (çalan notanın 3., 5., 6., 7. harmoniği; oktav katlama bunları affetmez), OMR_HATASI ([dogru] notada var),
     * HIZALAMA_HATASI (aynı ses notada ±0,2 sn içinde), DUZENLEME_FARKI (kalanın ölçüde yoğunlaştığı, pay ≥ %30, ölçüler),
     * BELIRSIZ. [dogru]: gözle doğrulanmış notalar kayıt zamanında (yoksa OMR sınıfı sayılmaz).
     */
    fun aciklanmayanDokum(eser: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime, dogru: List<Note>? = null): Dokum {
        val notalar = eser.lines.flatMap { it.notes }.sortedBy { it.startSec }
        val m = eser.measures
        if (notalar.isEmpty() || m.isEmpty()) return Dokum(0.0, 0, emptyMap(), DoubleArray(m.size))
        val bas = m.first().startSec; val bit = m.last().endSec
        val say = LinkedHashMap<String, Int>()
        val olcuTum = IntArray(m.size); val olcuKalan = IntArray(m.size)
        val kalanOlcu = ArrayList<Int>()
        var tum = 0; var acik = 0
        fun sinifSet(ns: List<Note>): BooleanArray { val s = BooleanArray(12); for (n in ns) for (d in -1..1) s[(n.midi + d).mod(12)] = true; return s }
        for (f in 0 until act.nFrames) {
            val t = time(f)
            if (t < bas || t > bit) continue
            val calan = notalar.filter { it.startSec <= t && it.endSec >= t }
            val sinif = sinifSet(calan)
            val mi = m.indexOfLast { it.startSec <= t }.coerceAtLeast(0)
            var yakin: BooleanArray? = null; var dSinif: BooleanArray? = null
            for (p in 0 until BasicPitch.N_PITCH) if (act.note[f][p] >= 0.5f) {
                tum++; olcuTum[mi]++
                val midi = p + BasicPitch.MIDI_OFFSET
                if (sinif[midi.mod(12)]) { acik++; continue }
                val c = when {
                    calan.any { n -> intArrayOf(19, 28, 31, 34).any { h -> kotlin.math.abs(midi - n.midi - h) <= 1 } } -> "HESAPLAMA"
                    dogru != null && (dSinif ?: sinifSet(dogru.filter { it.startSec <= t && it.endSec >= t }).also { dSinif = it })[midi.mod(12)] -> "OMR_HATASI"
                    (yakin ?: sinifSet(notalar.filter { it.startSec - 0.2 <= t && it.endSec + 0.2 >= t }).also { yakin = it })[midi.mod(12)] -> "HIZALAMA_HATASI"
                    else -> null
                }
                if (c != null) say[c] = (say[c] ?: 0) + 1 else { olcuKalan[mi]++; kalanOlcu += mi }
            }
        }
        val olcuPayi = DoubleArray(m.size) { if (olcuTum[it] == 0) 0.0 else olcuKalan[it].toDouble() / olcuTum[it] }
        for (mi in kalanOlcu) { val c = if (olcuPayi[mi] >= 0.3) "DUZENLEME_FARKI" else "BELIRSIZ"; say[c] = (say[c] ?: 0) + 1 }
        return Dokum(if (tum == 0) 0.0 else 1.0 - acik.toDouble() / tum, tum, say, olcuPayi)
    }

    /**
     * Ölçü başına tempo (çeyrek/dk) ve belirgin değişimler. Ölçü süreleri hizalamadan geldiği için tek ölçüde
     * titrer; yavaşlama/hızlanma 3 ölçülük kayan medyanda en az 2 ölçü süren %15'ten büyük sapmadır. Fermata/
     * duraklama: tek bir ölçü medyanın %60'ından yavaş, komşuları olağan.
     */
    fun tempoAnalizi(eser: Score): Pair<Double, List<TempoDegisimi>> {
        val m = eser.measures
        val t = m.map { o ->
            val q = if (o.quarters > 0) o.quarters else o.beats.size.toDouble().coerceAtLeast(1.0)
            val d = o.endSec - o.startSec
            if (d > 0.05) q * 60 / d else Double.NaN
        }
        val gecerli = t.filter { !it.isNaN() }.sorted()
        if (gecerli.isEmpty()) return 0.0 to emptyList()
        val medyan = gecerli[gecerli.size / 2]
        fun med3(i: Int): Double {
            val v = (i - 1..i + 1).mapNotNull { t.getOrNull(it)?.takeIf { x -> !x.isNaN() } }.sorted()
            return if (v.isEmpty()) Double.NaN else v[v.size / 2]
        }
        val ts = t.indices.map(::med3)
        val out = ArrayList<TempoDegisimi>()
        // Fermata/duraklama
        for (i in t.indices) {
            val r = t[i] / medyan
            if (!t[i].isNaN() && r < 0.6 && (ts.getOrNull(i - 1) ?: medyan) / medyan > 0.8 && (ts.getOrNull(i + 1) ?: medyan) / medyan > 0.8)
                out += TempoDegisimi(m[i].label, m[i].label, "fermata/duraklama", r)
        }
        var i = 0
        while (i < ts.size) {
            val r = ts[i] / medyan
            if (ts[i].isNaN() || r in 0.85..1.15) { i++; continue }
            val yavas = r < 0.85
            var j = i
            while (j + 1 < ts.size && !ts[j + 1].isNaN() && (if (yavas) ts[j + 1] / medyan < 0.85 else ts[j + 1] / medyan > 1.15)) j++
            if (j > i) out += TempoDegisimi(m[i].label, m[j].label, if (yavas) "yavaşlama" else "hızlanma", (i..j).map { ts[it] / medyan }.average())
            i = j + 1
        }
        return medyan to out.sortedBy { d -> m.indexOfFirst { it.label == d.olcuBas } }
    }
}
