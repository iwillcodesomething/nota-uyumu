package com.notauyumu.core

import kotlin.math.roundToInt

/**
 * X5 aile 5 (bayrak [X5Yontem.t]; ön-kayıt `docs/olcumler/x5-aile-5-onkayit.md`): hızlı notada perde SINIFI (oktav içi
 * cent) notanın kararlı penceresinden hedefsiz spektral kestirimle ([X5Spektral.kestir]), OKTAV ise ürünün oktav
 * kararından sonraki karelerden (notanın kendi penceresindeki güvenilir sesli karelerin ortancası R) gelir:
 * m = m_s + 12·round((R − m_s) / 12). Oktav kararından SONRA uygulanır ([SoyleSonrasiOlcum.oktavla]).
 *
 * Y-42 (s) farkı: s oktavı da spektral kestirimden alıyordu (oktavda kararsız). Y-37 k farkı: katlama başvurusu komşu
 * notalar değil notanın kendi ürün ölçümü; perde sınıfı SwiftF0 karelerinden değil ham sesten. Yazılı perde hiçbir adımda
 * kullanılmaz (Y-1); sessiz, güvenilmez, kapının kapattığı kareler ve yavaş notalar aynen kalır.
 */
object X5SinifOktav {
    /** [kor]: R kör oktav kararından ([OktavKarari.korOktav], [KOR_EN_AZ_KARE]) alınır (ikinci varyant). */
    data class Ayar(val kestirici: X5Spektral.Kestirici = X5Spektral.Kestirici.SHS, val gecisOrani: Double = 0.25, val kor: Boolean = false) {
        val ad: String get() = "${kestirici.name}-G${(gecisOrani * 100).toInt()}-${if (kor) "kor" else "urun"}"
    }

    /** Ürün ayarı (ön-kayıt aşama 1'de seçilir; seçilmediyse bayrak kapalı kalır). */
    val VARSAYILAN = Ayar()

    /** Kör oktav varyantında [OktavKarari.korEnAzKare] (A2 #65'teki ayar: her notada bir oktav altı/üstü sorulur). */
    const val KOR_EN_AZ_KARE = 0

    /**
     * [kareler]: oktav kararından sonraki kareler (zamana göre sıralı, eser zamanı). [basvuru]: oktavın okunduğu kareler
     * (aynı zaman ızgarası; varsayılan [kareler]; kör varyantta kör oktav çıktısı). [ez]: örnek sırası → eser zamanı.
     */
    fun uygula(kareler: List<PitchSample>, ses: FloatArray, sr: Int, notes: List<Note>, ez: (Double) -> Double,
               ayar: Ayar = VARSAYILAN, basvuru: List<PitchSample> = kareler): List<PitchSample> {
        if (kareler.isEmpty() || ses.isEmpty()) return kareler
        require(basvuru.size == kareler.size) { "başvuru kareleri aynı ızgarada olmalı" }
        val out = kareler.toMutableList()
        val z = DoubleArray(kareler.size) { kareler[it].timeSec }
        for (i in notes.indices) {
            if (!X5Spektral.hizliMi(notes, i)) continue
            val n = notes[i]
            val a = altSinir(z, n.startSec); val b = altSinir(z, n.endSec)
            val r = (a until b).mapNotNull { j -> basvuru[j].takeIf { it.guvenilir }?.midi }.sorted()
            if (r.isEmpty()) continue
            val s0 = X5Spektral.ornek(ez, ses.size, n.startSec + ayar.gecisOrani * n.durationSec)
            val s1 = X5Spektral.ornek(ez, ses.size, n.endSec)
            if (s1 - s0 < X5Spektral.EN_AZ_SN * sr) continue
            val ms = X5Spektral.kestir(ses, sr, s0, s1, ayar.kestirici) ?: continue
            val m = katla(ms, r[r.size / 2])
            for (j in a until b) { val k = kareler[j]; if (k.guvenilir && k.midi != null) out[j] = k.copy(midi = m) }
        }
        return out
    }

    /** [ms]'nin [r]'ye en yakın oktav kopyası (MIDI). */
    fun katla(ms: Double, r: Double): Double = ms + 12 * ((r - ms) / 12).roundToInt()

    private fun altSinir(z: DoubleArray, t: Double): Int {
        var lo = 0; var hi = z.size
        while (lo < hi) { val m = (lo + hi) ushr 1; if (z[m] < t) lo = m + 1 else hi = m }
        return lo
    }
}
