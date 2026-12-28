package com.notauyumu.core

import kotlin.math.abs

/**
 * V3 "Giriş zamanlaması" (20.12.2026): susmadan sonra gelen notalarda (cümle girişleri) koristin sesi yazılı başlangıca göre
 * ne kadar erken ya da geç başladı. Yalnız bilgi: puanı ve nota rengini değiştirmez. Ölçemediği girişte bir şey söylemez.
 *
 * Söyle sonrası ölçümlerden ([PitchSample], eser zamanında, gecikme telafisi uygulanmış) çalışır. Giriş anı: beklenen
 * başlangıç çevresindeki pencerede ([Ayar.oncePencereSn], [Ayar.sonraPencereSn]) sesin hedef notaya ±[Ayar.yakinCent]
 * yakın ve güvenilir olduğu, en az [Ayar.tutmaSn] süren ilk bölümün başı. Ölçerin kendi gecikmesi [Ayar.yanlilikSn]
 * kadar düşülür (geliştirme tohumlarında ölçülüp sabitlenir; ön-kayıt docs/olcumler/v3-giris-onkayit.md).
 *
 * Bütün girişler aynı yöne kaymışsa (ör. kulaklık gecikmesi yanlış ölçülmüş ya da korist hep geride) bu tek bir genel
 * kayma olarak söylenir ve tek tek girişler bu kaymaya göre değerlendirilir; böylece tek bir ayar hatası her girişi
 * "geç" göstermez.
 */
object GirisZamanlamasi {
    enum class Karar { ZAMANINDA, GEC, ERKEN, OLCULEMEDI }

    /** [sapmaSn]: + geç, − erken (genel kayma düşülmeden); ölçülemediyse null. */
    data class Giris(val nota: Note, val sapmaSn: Double?, val karar: Karar)

    /**
     * [genelKaymaSn]: girişlerin çoğu aynı yöne [Ayar.esikSn]'den fazla kaymışsa ortanca kayma (+ geç); yoksa null.
     */
    data class Ozet(val girisler: List<Giris>, val genelKaymaSn: Double?) {
        val uyarilar: List<Giris> get() = girisler.filter { it.karar == Karar.GEC || it.karar == Karar.ERKEN }
        val olculen: Int get() = girisler.count { it.sapmaSn != null }
    }

    data class Ayar(
        /** Notadan önce en az bu kadar sus varsa (ya da aralığın ilk notasıysa) nota bir giriştir. */
        val enAzSusSn: Double = 0.6,
        /** Bundan kısa notanın girişi ölçülmez. */
        val enAzNotaSn: Double = 0.25,
        val oncePencereSn: Double = 0.6,
        val sonraPencereSn: Double = 0.9,
        val yakinCent: Double = 100.0,
        val tutmaSn: Double = 0.1,
        /** Bu kadar ve üstü sapma uyarı olur (geliştirme tohumlarında seçildi; ön-kayıtta sabit). */
        val esikSn: Double = 0.17,
        /** Ölçer zincirinin giriş anını geç bulma payı (sn); sapmadan düşülür. */
        val yanlilikSn: Double = 0.0,
        /** Genel kayma için en az ölçülen giriş sayısı. */
        val genelEnAz: Int = 3,
        /** Genel kayma için ölçülen girişlerin en az bu oranı aynı yönde [esikSn]/2'den fazla kaymış olmalı. */
        val genelOran: Double = 0.7,
        /**
         * En az [goreliEnAz] giriş ölçüldüyse her giriş kaydın ortanca kaymasına göre değerlendirilir (gecikme telafisinin
         * hatası ile koristin hep biraz geride söylemesi birbirinden ayrılamaz). Geliştirme ölçümünde kötüleştirdi (kayıt
         * başına 6–10 girişte ortanca gürültülü: yakalama %74 → %59, haksız %0 → %3); kapalı.
         */
        val goreli: Boolean = false,
        val goreliEnAz: Int = 4,
        /** Giriş anı aramada kapının güvenilmez saydığı (ama sesli ve hedefe yakın) kareler de kabul edilir. */
        val guvensizKabul: Boolean = false,
        /**
         * Erken giriş: susta kapı sesi kapatır (bu karede perde yok). Bulunan giriş anından geriye, kapının kapattığı ve
         * kapı öncesi ölçümü ([PitchSample.kapiOncesi]) hedefe yakın, aralıksız kareler girişe katılır.
         */
        val kapiOncesiGeri: Boolean = true,
    )

    /** Ürün ayarı (ön-kayıtta sabitlenen değerler). */
    val URUN = Ayar()

    /** [bas, bit) aralığındaki giriş notaları: aralığın ilk notası ve en az [Ayar.enAzSusSn] sustan sonra gelenler. */
    fun girisNotalari(notes: List<Note>, bas: Double, bit: Double, ayar: Ayar = URUN): List<Note> {
        val s = notes.filter { it.startSec >= bas - 1e-6 && it.startSec < bit }.sortedBy { it.startSec }
        val out = ArrayList<Note>()
        var oncekiSon = Double.NEGATIVE_INFINITY
        // Akor notaları aynı anda başlar: önceki bitiş, aynı başlangıçtaki notalardan en geç biteni
        for ((i, n) in s.withIndex()) {
            val ayniAnda = i > 0 && abs(s[i - 1].startSec - n.startSec) < 1e-6
            if (!ayniAnda) {
                val sus = n.startSec - oncekiSon
                if ((i == 0 || sus >= ayar.enAzSusSn) && n.durationSec >= ayar.enAzNotaSn) out += n
            }
            oncekiSon = maxOf(oncekiSon, n.startSec + n.durationSec)
        }
        return out
    }

    /**
     * [obur]: eşlik ve öbür partilerin notaları. Kapının kapattığı karelerle geri uzatma, hedefe yakın perdede çalan bir
     * öbür notanın üstüne çıkmaz (piyanonun ya da başka partinin girişten önce verdiği ses "erken" sayılmasın).
     */
    fun analiz(
        notes: List<Note>, kareler: List<PitchSample>, bas: Double, bit: Double, oktavAffet: Boolean, ayar: Ayar = URUN,
        obur: List<Note> = emptyList(),
    ): Ozet {
        val siralikareler = kareler.sortedBy { it.timeSec }
        val tumu = notes.sortedBy { it.startSec }
        val girisler = girisNotalari(notes, bas, bit, ayar).map { n ->
            // Pencere önceki notanın kuyruğuna girmesin
            val oncekiSon = tumu.filter { it.startSec < n.startSec - 1e-6 }.maxOfOrNull { it.startSec + it.durationSec }
            val once = if (oncekiSon == null) ayar.oncePencereSn else minOf(ayar.oncePencereSn, (n.startSec - oncekiSon - 0.15).coerceAtLeast(0.05))
            val engel = obur.filter { o -> abs(Pitch.centsOff(o.midi.toDouble(), n.midi, true)) <= ayar.yakinCent }
            val t0 = girisAni(n, siralikareler, n.startSec - once, n.startSec + ayar.sonraPencereSn, oktavAffet, ayar, engel)
            val sapma = t0?.let { it - n.startSec - ayar.yanlilikSn }
            Giris(n, sapma, Karar.ZAMANINDA)
        }
        val olculen = girisler.mapNotNull { it.sapmaSn }
        val ortanca = ortanca(olculen)
        val genel = if (ortanca != null && olculen.size >= ayar.genelEnAz && abs(ortanca) >= ayar.esikSn &&
            olculen.count { it * ortanca > 0 && abs(it) >= ayar.esikSn / 2 } >= ayar.genelOran * olculen.size) ortanca else null
        val referans = genel ?: if (ayar.goreli && ortanca != null && olculen.size >= ayar.goreliEnAz) ortanca else 0.0
        return Ozet(girisler.map { g ->
            val s = g.sapmaSn
            val k = when {
                s == null -> Karar.OLCULEMEDI
                s - referans >= ayar.esikSn -> Karar.GEC
                s - referans <= -ayar.esikSn -> Karar.ERKEN
                else -> Karar.ZAMANINDA
            }
            g.copy(karar = k)
        }, genel)
    }

    /**
     * Pencerede sesin hedefe yakın başladığı ilk an; bulunamazsa ya da ses pencere başında zaten hedefteyse (önceki
     * sesten süren, giriş anı belirsiz) null.
     */
    private fun girisAni(n: Note, kareler: List<PitchSample>, bas: Double, bit: Double, oktavAffet: Boolean, ayar: Ayar, engel: List<Note>): Double? {
        val p = kareler.filter { it.timeSec >= bas && it.timeSec <= bit + ayar.tutmaSn }
        if (p.isEmpty()) return null
        fun yakin(k: PitchSample): Boolean {
            val m = k.midi ?: return false
            if (!k.guvenilir && !(ayar.guvensizKabul && !k.kapandi)) return false
            return abs(Pitch.centsOff(m, n.midi, oktavAffet)) <= ayar.yakinCent
        }
        for (i in p.indices) {
            if (p[i].timeSec > bit) break
            if (!yakin(p[i])) continue
            val son = p[i].timeSec + ayar.tutmaSn
            val blok = p.subList(i, p.size).takeWhile { it.timeSec <= son }
            if (blok.size < 3) continue
            if (blok.count(::yakin) < 0.8 * blok.size) continue
            // Kapının kapattığı ama kapı öncesi ölçümü hedefe yakın, aralıksız önceki kareler (erken giriş)
            var j = i
            if (ayar.kapiOncesiGeri) while (j > 0) {
                val k = p[j - 1]
                val once = k.kapiOncesi?.midi
                val yakinOnce = k.kapandi && once != null && abs(Pitch.centsOff(once, n.midi, oktavAffet)) <= ayar.yakinCent
                if (!(yakin(k) || yakinOnce) || p[j].timeSec - k.timeSec > 0.04) break
                if (!yakin(k) && engel.any { k.timeSec >= it.startSec - 0.05 && k.timeSec <= it.startSec + it.durationSec + 0.1 }) break
                j--
            }
            // Pencerenin ilk karesinde zaten hedefteyse giriş anı belirsiz
            if (j == 0 || p[j].timeSec - bas < 0.03) return null
            return p[j].timeSec
        }
        return null
    }

    private fun ortanca(x: List<Double>): Double? {
        if (x.isEmpty()) return null
        val s = x.sorted(); val n = s.size
        return if (n % 2 == 1) s[n / 2] else (s[n / 2 - 1] + s[n / 2]) / 2
    }
}
