package com.notauyumu.core

/**
 * K-090: canlı göstergede (Söyle) oturum içi zaman kayması. Son puan [ZamanKaymasi] ile kaydın genel gecikmesini kendisi
 * bulur (K-089); canlı rulo ve renk ise ölçümü ayardaki sabit gecikmeyle eser zamanına koyar. Kulaklığın gerçek gecikmesi
 * farklıysa ya da korist eşliğin arkasından geliyorsa her nota geçişinde komşu notanın perdesi bu notanın penceresine düşer
 * ve doğru söyleyiş kırmızı yanıp söner.
 *
 * Bu sınıf son [pencereSn] saniyenin güvenilir sesli karelerinden, her [adimSn] saniyede bir, [ZamanKaymasi.kestir]'in
 * genel kaymasını (aynı aday aralığı, akorttan bağımsız eşleşme, kazanç eşiği) bulur; son üç kestirimin ortancası
 * kullanılır. Kare dışlanmaz, perdesi değişmez; yalnız göstergede hangi yazılı notayla karşılaştırılacağı değişir.
 * Tek yanlış nota zamanı kaydırarak düzeltilemez (kayma bütün pencereyi birlikte taşır; [ZamanKaymasi] güvenceleri).
 */
class CanliKayma(
    private val notes: List<Note>,
    private val ayar: ZamanKaymasi.Ayar = ZamanKaymasi.URUN,
    /** Kestirim penceresi (sn). [ZamanKaymasi.Ayar.yerelYariSn]'in iki katından kısa: yalnız genel kayma aranır. */
    private val pencereSn: Double = 7.5,
    private val adimSn: Double = 1.0,
) {
    /** Şu anki kayma (sn; + = ölçüm eser zamanından geç). Ölçüm zamanından düşülür. */
    var kayma: Double = 0.0
        private set

    private val kareT = ArrayDeque<Double>()
    private val kareler = ArrayDeque<PitchSample>()
    private var sonKestirim = Double.NEGATIVE_INFINITY
    private val gecmis = ArrayDeque<Double>()

    /** Yeni ölçüm (ham eser zamanıyla, zaman sırasıyla). Dönen: göstergede kullanılacak eser zamanı. */
    fun ekle(p: PitchSample): Double {
        if (p.midi != null && p.guvenilir) { kareler.addLast(p); kareT.addLast(p.timeSec) }
        while (kareT.isNotEmpty() && kareT.first() < p.timeSec - pencereSn) { kareT.removeFirst(); kareler.removeFirst() }
        if (p.timeSec - sonKestirim >= adimSn && kareler.size >= 20) {
            sonKestirim = p.timeSec
            val k = ZamanKaymasi.kestir(notes, kareler.toList(), ayar).genelSn
            gecmis.addLast(k)
            if (gecmis.size > 3) gecmis.removeFirst()
            kayma = gecmis.sorted()[gecmis.size / 2]
        }
        return p.timeSec - kayma
    }
}
