package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.roundToInt

/** Sonuç ekranında önerilen çalışma döngüsü: [ilk]..[son] ölçü sırası (1 tabanlı; en fazla 2 ölçü, ikisi komşu), [puan] döngünün en düşük ölçü puanı. */
data class ZorYer(val ilk: Int, val son: Int, val ilkEtiket: String, val sonEtiket: String, val puan: Double)

/**
 * Zor yerin türü (K-093, v7 P3): [PES]/[TIZ] notaların çoğu aynı yöne tolerans dışında ([cent] ortanca sapma),
 * [SESSIZ] notaların çoğunda ses duyulmadı (giriş, nefes ya da düşük ses), [ATLAMA] (K-104) tolerans dışı notaların
 * çoğu geniş bir atlamanın vardığı nota ([yarimSes] o atlamaların en genişi). Metin platformda.
 */
enum class IpucuTuru { PES, TIZ, SESSIZ, ATLAMA }

data class ZorYerIpucu(val tur: IpucuTuru, val cent: Int, val yarimSes: Int = 0)

/** Perde eğilimi kararı (GOREV-5 T6). Metin platformda (strings.xml, metinler.ts). */
enum class EgilimYonu { PES, TIZ, DENGEDE }

data class EgilimKarari(val yon: EgilimYonu, val cent: Int) {
    /** Sapma küçük ("biraz tiz"); [Sonuc.BIRAZ_CENT] ve üstünde metin "biraz" demez. */
    val biraz: Boolean get() = cent < Sonuc.BIRAZ_CENT
}

/**
 * Sonuç ekranının kararları (GOREV-5 T5, T6): Android ve web aynı fonksiyonları kullanır. Çekirdek metin üretmez,
 * yalnız karar ve değer döndürür.
 */
object Sonuc {
    /** Bu puanın altındaki ölçü "zor yer" sayılır. */
    const val ZOR_ESIK = 0.85
    /** En fazla öneri. */
    const val EN_FAZLA_ONERI = 3
    /** Tavsiye için en az eğilim (cent). */
    const val EGILIM_CENT = 15.0
    /** Tavsiye için en az sarı ya da kırmızı nota oranı. */
    const val SAPAN_ORAN = 0.30
    /** Bu eğilimden (cent) itibaren metin "biraz" demez. */
    const val BIRAZ_CENT = 50

    /**
     * Zor yerler: eşiğin altındaki ölçüler en düşük puanlıdan başlanarak en fazla 2 ölçülük döngülere toplanır. Bir
     * ölçünün komşusu da eşiğin altındaysa ve henüz bir döngüde değilse ona katılır (iki komşudan puanı düşük olan).
     * Eşiği geçen ölçü hiçbir döngüye girmez. En fazla [enFazla] döngü, öncelik sırasıyla (en düşük puanlı önce).
     */
    fun zorYerler(olculer: List<MeasureResult>, esik: Double = ZOR_ESIK, enFazla: Int = EN_FAZLA_ONERI): List<ZorYer> {
        val zayif = olculer.filter { it.accuracy < esik }.associateBy { it.measureIndex }
        val kullanilan = HashSet<Int>()
        val out = ArrayList<ZorYer>()
        for (m in zayif.values.sortedWith(compareBy<MeasureResult> { it.accuracy }.thenBy { it.measureIndex })) {
            if (out.size >= enFazla) break
            if (m.measureIndex in kullanilan) continue
            val komsu = listOfNotNull(zayif[m.measureIndex - 1], zayif[m.measureIndex + 1])
                .filter { it.measureIndex !in kullanilan }
                .minWithOrNull(compareBy<MeasureResult> { it.accuracy }.thenBy { it.measureIndex })
            val ilk = if (komsu != null && komsu.measureIndex < m.measureIndex) komsu else m
            val son = if (komsu != null && komsu.measureIndex > m.measureIndex) komsu else m
            kullanilan += ilk.measureIndex; kullanilan += son.measureIndex
            out += ZorYer(ilk.measureIndex, son.measureIndex, ilk.label, son.label, minOf(ilk.accuracy, son.accuracy))
        }
        return out
    }

    /** Eşiğin altındaki en zayıf [count] ölçü, ölçü sırasıyla (paylaşım kartı ve metni için). */
    fun enZayifOlculer(olculer: List<MeasureResult>, count: Int = 3, esik: Double = ZOR_ESIK): List<MeasureResult> =
        olculer.filter { it.accuracy < esik }.sortedBy { it.accuracy }.take(count).sortedBy { it.measureIndex }

    /**
     * Perde eğilimi kararı. Tavsiye (PES ya da TIZ) yalnız eğilim en az [EGILIM_CENT] cent ve değerlendirilen notaların
     * en az [SAPAN_ORAN] kadarı tolerans dışında (sarı ya da kırmızı) olduğunda verilir. Eğilim [EGILIM_CENT]'ten küçükse
     * DENGEDE; eğilim büyük ama notalar tolerans içindeyse null (söylenecek bir şey yok).
     */
    fun egilim(r: PerformanceReport, toleransCent: Double): EgilimKarari? {
        val c = r.tendencyCents ?: return null
        if (abs(c) < EGILIM_CENT) return EgilimKarari(EgilimYonu.DENGEDE, abs(c).roundToInt())
        if (sapanOran(r, toleransCent) < SAPAN_ORAN) return null
        return EgilimKarari(if (c > 0) EgilimYonu.TIZ else EgilimYonu.PES, abs(c).roundToInt())
    }

    /** Zor yer ipucu için en az değerlendirilen nota. */
    const val IPUCU_EN_AZ_NOTA = 3
    /** İpucu için notaların en az bu kadarı aynı türde olmalı. */
    const val IPUCU_ORAN = 0.6
    /** Bu oranın altında ses duyulan nota "sessiz" sayılır. */
    const val SESSIZ_ORAN = 0.4

    /**
     * Zor yerin ([ilk]..[son] ölçü sırası) türü (K-093): değerlendirilen notalardan en az [IPUCU_ORAN] kadarında ses
     * [SESSIZ_ORAN]'ın altındaysa SESSIZ; değilse sesi olan notaların en az [IPUCU_ORAN] kadarı aynı yöne tolerans dışındaysa
     * ve ortanca sapma en az [EGILIM_CENT] ise PES ya da TIZ. En az [IPUCU_EN_AZ_NOTA] değerlendirilen nota yoksa ya da
     * karışık hatada null (söylenecek tek bir şey yok). Gri notalar (değerlendirilmeyen) sayılmaz (R-3).
     */
    fun zorYerIpucu(r: PerformanceReport, ilk: Int, son: Int, toleransCent: Double): ZorYerIpucu? {
        val n = r.notes.filter { it.evaluated && it.note.measureIndex in ilk..son }
        if (n.size < IPUCU_EN_AZ_NOTA) return null
        if (n.count { it.voicedRatio < SESSIZ_ORAN } >= IPUCU_ORAN * n.size) return ZorYerIpucu(IpucuTuru.SESSIZ, 0)
        val s = n.mapNotNull { it.medyanSapma }
        if (s.size < IPUCU_EN_AZ_NOTA) return null
        val sinir = toleransCent + Scorer.ESIK_PAYI
        val pes = s.count { it < -sinir }; val tiz = s.count { it > sinir }
        val ortanca = s.sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2 }
        return when {
            pes >= IPUCU_ORAN * s.size && ortanca <= -EGILIM_CENT -> ZorYerIpucu(IpucuTuru.PES, abs(ortanca).roundToInt())
            tiz >= IPUCU_ORAN * s.size && ortanca >= EGILIM_CENT -> ZorYerIpucu(IpucuTuru.TIZ, abs(ortanca).roundToInt())
            else -> atlamaIpucu(r, n, sinir)
        }
    }

    /** Atlama sayılan en dar aralık (yarım ses; 5 = tam dörtlü). */
    const val ATLAMA_YARIM = 5
    /** Önceki nota bundan (sn) daha uzun bir susmadan sonra bitiyorsa atlama değil, yeni giriş sayılır. */
    const val ATLAMA_SUSMA_SN = 0.5
    /** Atlama ipucu için en az tolerans dışı nota. */
    const val ATLAMA_EN_AZ = 2

    /**
     * K-104 (v7 P4): yön ya da ses türü yoksa, tolerans dışı (sarı/kırmızı) notaların en az [ATLAMA_EN_AZ] tanesi ve en az
     * [IPUCU_ORAN] kadarı eserde bir önceki notadan en az [ATLAMA_YARIM] yarım ses uzakta ve önceki nota [ATLAMA_SUSMA_SN]
     * içinde bitiyorsa ATLAMA. Önceki nota zor yerin dışında olabilir (ölçünün ilk notasına atlama). Yalnız notanın eserdeki
     * yerine ve puanlamanın verdiği sapmaya bakar; "atlama yüzünden" iddiası değil, çalışma önerisidir (GOREV-v7 Kurallar).
     */
    private fun atlamaIpucu(r: PerformanceReport, n: List<NoteResult>, sinir: Double): ZorYerIpucu? {
        val sapan = n.filter { it.medyanSapma != null && abs(it.medyanSapma!!) > sinir }
        if (sapan.size < ATLAMA_EN_AZ) return null
        val sirali = r.notes.map { it.note }.sortedBy { it.startSec }
        val onceki = HashMap<Note, Note?>()
        sirali.forEachIndexed { i, x -> onceki[x] = sirali.getOrNull(i - 1) }
        val araliklar = sapan.mapNotNull { nr ->
            val o = onceki[nr.note] ?: return@mapNotNull null
            val bosluk = nr.note.startSec - (o.startSec + o.durationSec)
            val a = abs(nr.note.midi - o.midi)
            a.takeIf { it >= ATLAMA_YARIM && bosluk <= ATLAMA_SUSMA_SN }
        }
        if (araliklar.size < ATLAMA_EN_AZ || araliklar.size < IPUCU_ORAN * sapan.size) return null
        return ZorYerIpucu(IpucuTuru.ATLAMA, 0, araliklar.max())
    }

    /** Değerlendirilen ve sesi olan notalardan merkez perdesi tolerans dışında kalanların oranı (sarı ya da kırmızı). */
    fun sapanOran(r: PerformanceReport, toleransCent: Double): Double {
        val n = r.notes.filter { it.evaluated && it.medyanSapma != null }
        if (n.isEmpty()) return 0.0
        return n.count { abs(it.medyanSapma!!) > toleransCent + Scorer.ESIK_PAYI }.toDouble() / n.size
    }
}
