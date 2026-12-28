package com.notauyumu.core

import kotlin.math.abs

/**
 * V9: partideki zor aralıklar (büyük sıçramalar). "Zor aralıkları çalış" penceresi her aralık için önce ilk notayı
 * çalar, sonra koristin ikinci notayı bulmasını [IlkNotaBulucu] ile dinler. Notadan hesaplanır; kayıt gerekmez.
 *
 * Aralık: aynı partide art arda iki nota (arada en çok [enCokSusSn] sus; daha uzun susta korist yeni bir girişe hazırlanır,
 * o "İlk notanı bul"un işi), perde farkı en az [enAzYarimSes] yarım ses. Aynı (ilk, ikinci) perde çifti bir kez sayılır.
 * Sıra: büyük aralık önce, eşitse eserde önce gelen.
 */
object ZorAraliklar {
    data class Aralik(val ilk: Note, val ikinci: Note) {
        /** İşaretli yarım ses (+ yukarı). */
        val yarimSes: Int get() = ikinci.midi - ilk.midi
    }

    fun bul(parti: VoiceLine, enAzYarimSes: Int = 5, enFazla: Int = 8, enCokSusSn: Double = 0.6): List<Aralik> {
        require(enAzYarimSes >= 1 && enFazla >= 1)
        // Akorda (divizi) her an için tek nota: grubun en tiz notası (koristin çoğunlukla söylediği üst ses değil; tutarlı seçim)
        val notalar = parti.notes.groupBy { it.chordGroup }.values.map { g -> g.maxBy { it.midi } }.sortedBy { it.startSec }
        val bulunan = ArrayList<Aralik>()
        val goruldu = HashSet<Pair<Int, Int>>()
        for (i in 1 until notalar.size) {
            val a = notalar[i - 1]; val b = notalar[i]
            if (b.startSec - a.endSec > enCokSusSn) continue
            if (abs(b.midi - a.midi) < enAzYarimSes) continue
            if (!goruldu.add(a.midi to b.midi)) continue
            bulunan += Aralik(a, b)
        }
        return bulunan.sortedWith(compareByDescending<Aralik> { abs(it.yarimSes) }.thenBy { it.ilk.startSec }).take(enFazla)
    }
}
