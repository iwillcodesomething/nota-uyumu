package com.notauyumu.core

/**
 * V8: ses ısınması. Kitaplıkta yerleşik bir "eser" olarak üretilir; korist partisini seçip Söyle ile her eser gibi söyler
 * (canlı renk, puan, tempo basamağı aynen). Dört parti aynı alıştırmaları kendi rahat bölgelerinde söyler; ağ, kayıt ya
 * da dosya gerekmez.
 *
 * Alıştırmalar (4/4, her biri sonunda bir vuruşluk nefes):
 * 1. Beşli merdiven 1-2-3-4-5-4-3-2-1 (çeyrek notalar), dört kez, her seferinde yarım ses yukarı.
 * 2. Arpej 1-3-5-8-5-3-1 (çeyrek notalar), üç kez, yarım ses yukarı.
 * 3. Uzun ses: 1 ve 5, dörder vuruş (entonasyon), iki kez.
 *
 * Başlangıç perdeleri partinin rahat alt bölgesinden: en tiz nota başlangıçtan 14 yarım ses yukarıda kalır
 * (Soprano C4 → D5, Alto G3 → A4, Tenor C3 → D4, Bas G2 → A3).
 */
object SesIsinmasi {
    /** Parti adı → başlangıç perdesi (MIDI). Adlar MusicXML partileriyle aynı ([VoiceLine.partName]). */
    val PARTILER: List<Pair<String, Int>> = listOf("Soprano" to 60, "Alto" to 55, "Tenor" to 48, "Bas" to 43)

    const val VARSAYILAN_TEMPO = 84.0

    private val MERDIVEN = intArrayOf(0, 2, 4, 5, 7, 5, 4, 2, 0)
    private val ARPEJ = intArrayOf(0, 4, 7, 12, 7, 4, 0)

    /** Alıştırma dizisi (yarım ses kaydırması, vuruş cinsinden nota süreleriyle aralıklar). Her öğe bir cümle. */
    private fun cumleler(): List<List<Pair<Int, Double>>> {
        val out = ArrayList<List<Pair<Int, Double>>>()
        for (k in 0 until 4) out += MERDIVEN.map { (it + k) to 1.0 }
        for (k in 0 until 3) out += ARPEJ.map { (it + k) to 1.0 }
        for (k in 0 until 2) out += listOf((0 + k) to 4.0, (7 + k) to 4.0)
        return out
    }

    /** Eser: [baslik] uygulamanın dilinde verilir (çekirdekte arayüz metni yok). */
    fun eser(baslik: String, tempoBpm: Double = VARSAYILAN_TEMPO): Score {
        require(tempoBpm > 0)
        val vurus = 60.0 / tempoBpm
        // Notalar vuruş cinsinden; her cümleden sonra bir vuruş nefes, ölçüler 4 vuruş
        val zaman = ArrayList<Triple<Int, Double, Double>>() // (kaydırma, başlangıç vuruşu, süre vuruşu)
        var b = 0.0
        for (c in cumleler()) {
            for ((d, s) in c) { zaman += Triple(d, b, s); b += s }
            b += 1.0
            b = kotlin.math.ceil(b / 4.0 - 1e-9) * 4.0 // her cümle yeni ölçüden başlar
        }
        val olcuSayisi = (b / 4.0).toInt()
        val measures = (0 until olcuSayisi).map { m ->
            val bas = m * 4 * vurus
            Measure(m + 1, "${m + 1}", bas, bas + 4 * vurus, (0 until 4).map { bas + it * vurus }, 4.0)
        }
        var grup = 0
        val lines = PARTILER.map { (ad, taban) ->
            val notes = zaman.map { (d, bv, sv) ->
                Note(taban + d, bv * vurus, sv * vurus, (bv / 4.0).toInt() + 1, chordGroup = grup++)
            }
            VoiceLine(ad.lowercase(), ad, ad, notes)
        }
        return Score(baslik, null, lines, measures, tempoBpm)
    }
}
