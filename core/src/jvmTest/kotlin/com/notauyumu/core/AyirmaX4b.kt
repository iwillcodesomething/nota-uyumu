package com.notauyumu.core

import com.notauyumu.core.align.NmfAyirma
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.transcribe.BasicPitch

/**
 * K-066 (A3/A4 tutti turu, bayrak `AYIRMA_X4B=1`, yalnız [TempoGercekTest]; ürün değişmez): tutti / piyanolu kayıtta
 * duyulan her parti X4 (B) ayırmasıyla ([NmfAyirma.ayirHedef], ürün varsayılanları: baskın yolda α = [NmfAyirma.BASKIN_KARISIM])
 * ayrılır; o partinin ayrılmış sesinde Basic Pitch etkinlikleri hesaplanır ve partinin notaları yalnız kendi notalarıyla
 * yeniden inceltilir ([ScoreAligner.refineOnsets]). Hizalama karışımdan gelen [eser]'den (o0) başlar; ölçü ve vuruş zamanları
 * değişmez, yalnız parti içi nota zamanları. Serbest parametre yok.
 */
object AyirmaX4b {
    /** [eser]: duyulan partileri yeniden inceltilmiş eser. [ayrilmis]: parti id → ayrılmış ses (ayirHedef çıktısı). */
    class Sonuc(val eser: Score, val ayrilmis: Map<String, NmfAyirma.HedefSesi>)

    /**
     * [eser] kayıt zamanında (hizalanmış, KayitAnalizi.analiz çıktısı). [duyulan]: ayrılacak ve yeniden inceltilecek partiler
     * (ayırmaya yalnız onların notaları girer). [etkinlik]: ayrılmış ses → Basic Pitch etkinlikleri.
     */
    fun incelt(
        ses: FloatArray, sr: Int, eser: Score, duyulan: Set<String>, serbestEtiket: Set<String>,
        etkinlik: (FloatArray) -> BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime,
    ): Sonuc {
        val ayirmaEseri = eser.copy(lines = eser.lines.filter { it.id in duyulan })
        val yeni = HashMap<String, List<Note>>()
        val ayrilmis = LinkedHashMap<String, NmfAyirma.HedefSesi>()
        for (l in ayirmaEseri.lines) {
            if (l.notes.isEmpty()) continue
            val h = NmfAyirma.ayirHedef(ses, sr, ayirmaEseri, l.id)
            val act = etkinlik(h.ses)
            val r = ScoreAligner.refineOnsets(eser.copy(lines = listOf(l)), act, time, capaPartileri = setOf(l.id), serbestEtiket = serbestEtiket)
            yeni[l.id] = r.lines.single().notes
            ayrilmis[l.id] = h
        }
        return Sonuc(eser.copy(lines = eser.lines.map { l -> yeni[l.id]?.let { l.copy(notes = it) } ?: l }), ayrilmis)
    }
}
