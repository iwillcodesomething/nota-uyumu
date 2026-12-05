package com.notauyumu.core

/**
 * Söyle sonrası zincirin ([SoyleSonrasiOlcum]) SwiftF0 perde kestirimi: ses ([sr] Hz) → SwiftF0 kareleri.
 *
 * Bir enjeksiyon noktasıdır, global değişken değil: zincirin işlevleri bunu varsayılan parametre olarak alır, verilmezse
 * [SWIFTF0] (= `SwiftF0.detect(ses, sr)`, öntanımlı fmin/fmax) kullanılır ve ürün davranışı bit bit aynıdır. Ölçüm
 * testleri (jvmTest) aynı sonucu ham bitleriyle diskten veren önbellekli sarmalayıcıyı verir (OlcumOnbellek.perdeKestirici;
 * UrunKestiriciDenklikTest ve OlcumOnbellekTest kilitler).
 */
fun interface PerdeKestirici {
    fun kestir(ses: FloatArray, sr: Int): SwiftF0Sonuc

    companion object {
        /** Ürünün kestiricisi. */
        val SWIFTF0: PerdeKestirici = PerdeKestirici { ses, sr -> SwiftF0.detect(ses, sr) }
    }
}
