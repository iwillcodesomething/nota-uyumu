package com.notauyumu.studio.arkaplan

import com.notauyumu.core.HedefliAkis
import com.notauyumu.core.MedianSmoother
import com.notauyumu.core.Pitch
import com.notauyumu.core.PitchSample
import com.notauyumu.core.YinDetector
import com.notauyumu.core.ZamanliSes

/**
 * EK2 E4: diske parça parça yazılmış Söyle kaydını canlı zincirle aynı adımlarla ölçer
 * ([com.notauyumu.studio.audio.PracticeEngine] micLoop: 1024 örnek pencere, 512 kaydırma, YIN güveni > 0,75, 5'li
 * ortanca, hedefli karar). Saklanan blok zamanı canlıdaki `scoreTimeSec() - gecikme`dir; ölçüm zamanı pencerenin ortası.
 */
object KayitYenidenOlcer {
    class Sonuc(val olcumler: List<PitchSample>, val ses: ZamanliSes)

    fun olc(kayit: ParcaliKayit.Okunan, hedefli: HedefliAkis?, pencere: Int = 1024): Sonuc {
        val sr = kayit.sr
        val yin = YinDetector(sr, pencere)
        val yumusat = MedianSmoother(5)
        val p = FloatArray(pencere)
        val pencereSn = pencere.toDouble() / sr
        val ses = ZamanliSes(sr)
        val out = ArrayList<PitchSample>()
        for ((blok, tSon) in kayit.bloklar) {
            val n = blok.size
            if (n >= pencere) System.arraycopy(blok, n - pencere, p, 0, pencere)
            else { System.arraycopy(p, n, p, 0, pencere - n); System.arraycopy(blok, 0, p, pencere - n, n) }
            hedefli?.ekle(blok)
            ses.ekle(blok, tSon)
            val r = yin.detect(p)
            val midi = if (r.freq > 0 && r.confidence > 0.75) Pitch.freqToMidi(r.freq) else null
            val y = yumusat.push(midi)
            val t = tSon - pencereSn / 2
            out += hedefli?.karar(t, y) ?: PitchSample(t, y)
        }
        return Sonuc(out, ses)
    }
}
