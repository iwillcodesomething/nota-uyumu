package com.notauyumu.core.kontrol

import org.junit.Test

class SizintiGidericiDeneyTest {
    private fun sat(ad: String, k: SizintiSentez.Kosul, a: SizintiGiderici.Ayar = SizintiGiderici.Ayar()) {
        val o = SizintiSentez.uret(k)
        val t0 = System.nanoTime()
        val s = SizintiGiderici(a).isle(o.mik, o.referans, o.sr)
        val sn = (System.nanoTime() - t0) / 1e9
        val sus = SizintiSentez.uret(SizintiSentez.Kosul(k.sr, k.sureSn, k.rt60, k.tohum, k.duzeyDb, k.ayniParti, true, 0, k.hp, k.lp, k.doyma, k.kayma, k.snrDb))
        val ss = SizintiGiderici(a).isle(sus.mik, sus.referans, sus.sr)
        val erle = SizintiSentez.erle(sus.sizinti, ss.temiz)
        val sdrG = SizintiSentez.sdr(o.korist, o.mik); val sdrC = SizintiSentez.sdr(o.korist, s.temiz)
        val kor = o.notalar.filter { it.korist }.map { s.kalinti.ortanca(it.bas + 0.1, it.son - 0.05) }
        val yok = o.notalar.filter { !it.korist }.map { s.kalinti.ortanca(it.bas + 0.1, it.son - 0.05) }
        val susOran = sus.notalar.map { ss.kalinti.ortanca(it.bas + 0.1, it.son - 0.05) }
        println("DENEY %-28s ERLE %5.1f  SDR %5.1f→%5.1f  kor min/med %5.1f/%5.1f  sus max/med %5.1f/%5.1f  tümsus max %5.1f  ρ %.2f η %.3f/%.3f %.2fs  ≥eşik söyleyen %3.0f%% susan %3.0f%%".format(
            ad, erle, sdrG, sdrC, kor.minOrNull() ?: Double.NaN, kor.sorted().getOrNull(kor.size / 2) ?: Double.NaN,
            yok.maxOrNull() ?: Double.NaN, yok.sorted().getOrNull(yok.size / 2) ?: Double.NaN, susOran.maxOrNull() ?: Double.NaN, s.sonum, s.etaOrt, ss.etaOrt, sn,
            100.0 * kor.count { it >= a.notaEsikDb } / maxOf(1, kor.size), 100.0 * (yok + susOran).count { it >= a.notaEsikDb } / maxOf(1, yok.size + susOran.size)))
    }

    @Test
    fun deney() {
        if (System.getenv("SIZINTI_DENEY") != "1") return
        if (System.getenv("SIZINTI_DOYMA") == "1") {
            for (dy in listOf(0.0, 0.7, 1.5, 3.0)) sat("doyma $dy", SizintiSentez.Kosul(sureSn = 30.0, rt60 = 0.5, doyma = dy, susmaAraligi = 3, tohum = 3))
            sat("muMax0.1", SizintiSentez.Kosul(sureSn = 30.0, rt60 = 0.5, susmaAraligi = 3, tohum = 3), SizintiGiderici.Ayar(muMax = 0.1, muMin = 0.01))
            sat("muMax0.6", SizintiSentez.Kosul(sureSn = 30.0, rt60 = 0.5, susmaAraligi = 3, tohum = 3), SizintiGiderici.Ayar(muMax = 0.6, muMin = 0.05))
            return
        }
        if (System.getenv("SIZINTI_YUZDELIK") == "1") {
            for (q in listOf(0.0, 0.1, 0.25)) for (tv in listOf(1.0, 0.1)) for (pm in listOf(64.0, 128.0)) for (d in listOf(-6.0, 0.0, 6.0))
                sat("q$q tv$tv p$pm d$d", SizintiSentez.Kosul(sureSn = 30.0, rt60 = 0.6, duzeyDb = d, susmaAraligi = 3, tohum = 7), SizintiGiderici.Ayar(etaYuzdelik = q, etaTavan = tv, pencereMs = pm))
            return
        }
        if (System.getenv("SIZINTI_PENCERE") == "1") {
            for (pm in listOf(32.0, 64.0, 128.0)) sat("pencere $pm", SizintiSentez.Kosul(sureSn = 30.0, rt60 = 0.5, susmaAraligi = 3, tohum = 3), SizintiGiderici.Ayar(pencereMs = pm))
        }
        if (System.getenv("SIZINTI_ETA") == "1") {
            for (et in listOf(1.0, 0.1, 0.03)) for (d in listOf(-6.0, 0.0)) for (ap in listOf(true, false))
                sat("tavan $et d$d ayni=$ap", SizintiSentez.Kosul(sureSn = 30.0, rt60 = 0.5, duzeyDb = d, ayniParti = ap, susmaAraligi = 3, tohum = 3), SizintiGiderici.Ayar(etaTavan = et))
            return
        }
        if (System.getenv("SIZINTI_AYRINTI") == "1") {
            val sus = SizintiSentez.uret(SizintiSentez.Kosul(sureSn = 30.0, rt60 = 0.5, koristSusar = true, tohum = 3))
            val ss = SizintiGiderici().isle(sus.mik, sus.referans, sus.sr)
            for (n in sus.notalar) {
                val a = (n.bas * sus.sr).toInt(); val b = (n.son * sus.sr).toInt()
                println("AYR %5.2f-%5.2f oran %6.1f  erle %5.1f  sizinti %6.1f dB".format(n.bas, n.son, ss.kalinti.ortanca(n.bas + 0.1, n.son - 0.05),
                    SizintiSentez.erle(sus.sizinti, ss.temiz, a, b), 10 * Math.log10(SizintiSentez.guc(sus.sizinti, a, b))))
            }
            return
        }
        for (rt in listOf(0.2, 0.5, 0.9)) for (d in listOf(-6.0, 0.0, 6.0))
            sat("rt$rt d$d", SizintiSentez.Kosul(sureSn = 30.0, rt60 = rt, duzeyDb = d, susmaAraligi = 3, tohum = 3))
        for (kay in listOf(1e-5, 1e-4, 1e-3)) sat("kayma $kay", SizintiSentez.Kosul(sureSn = 30.0, rt60 = 0.5, kayma = kay, susmaAraligi = 3, tohum = 4))
        sat("rt0.9 500ms", SizintiSentez.Kosul(sureSn = 30.0, rt60 = 0.9, susmaAraligi = 3, tohum = 3), SizintiGiderici.Ayar(suzgecMs = 500.0))
        sat("wiener yok", SizintiSentez.Kosul(sureSn = 30.0, rt60 = 0.5, susmaAraligi = 3, tohum = 3), SizintiGiderici.Ayar(wiener = false))
    }
}
