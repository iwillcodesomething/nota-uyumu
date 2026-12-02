package com.notauyumu.core

import com.notauyumu.core.paket.ScoreCodec
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * G5 T10 gerileme denetimi (yerel, salt okuma). BAG_BIRIM=<eski skor dizini>,<yeni skor dizini> (testdata-ozel/cikti altında,
 * ör. skor-g3j,skor-g5c) verilirse aynı eserin iki OMR okumasında puanlama birimlerini (Scorer.birimler: bağ, aynı perdeli
 * legato, kısa nota) karşılaştırır. Bağlar birleşince birim sınırları değişmiyorsa puan da değişmez; değişen birimler sayılır.
 */
class BagBirimTest {
    @Test
    fun birimlerKarsilastir() {
        val (eski, yeni) = System.getenv("BAG_BIRIM")?.split(',')?.takeIf { it.size == 2 } ?: return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).first { it.exists() }
        for (eser in listOf("Bisiklet_SSATB", "k_z_lc_klar_oldu_mu_1", "jentends_le_moulin")) {
            val a = ScoreCodec.decode(File(ozel, "cikti/$eski/$eser.json").readText())
            val b = ScoreCodec.decode(File(ozel, "cikti/$yeni/$eser.json").readText())
            for ((la, lb) in a.lines.zip(b.lines)) {
                if (la.partName == "Piyano") continue
                fun birim(l: VoiceLine) = Scorer.birimler(l.notes.groupBy { it.chordGroup }.values.map { g -> g.sortedByDescending { it.midi } }, false)
                    .map { u -> Triple(u.first().first().startSec, u.last().first().endSec, u.flatten().map { it.midi }.toSet()) }
                val ua = birim(la); val ub = birim(lb)
                fun ayni(x: Triple<Double, Double, Set<Int>>, y: Triple<Double, Double, Set<Int>>) = abs(x.first - y.first) < 1e-3 && abs(x.second - y.second) < 1e-3 && x.third == y.third
                val ortak = ua.count { x -> ub.any { ayni(x, it) } }
                val sureA = ua.filter { x -> ub.none { ayni(x, it) } }.sumOf { it.second - it.first }
                println("BIRIM $eser ${la.name}: nota ${la.notes.size} → ${lb.notes.size}, birim ${ua.size} → ${ub.size}, aynı birim $ortak, değişen birimlerin süresi %.1f sn / %.1f sn".format(sureA, ua.sumOf { it.second - it.first }))
            }
        }
    }
}
