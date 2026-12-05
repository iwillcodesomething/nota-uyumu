package com.notauyumu.studio

import com.notauyumu.core.OrnekSoyleyis
import com.notauyumu.core.PitchSample
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Mode

/**
 * G7 §4.1: testlerin ve belge ekran görüntülerinin örnek verisi (uygulama kodunda yok). Isınma Korali'nin bilinen sapmalı
 * sentetik söyleyişi (bazı birimler +40 / +90 cent, bazıları eksik) uygulamanın gerçek ölçüm zincirinden geçer
 * (PitchTracker + HedefliAkis; core OrnekSoyleyis → HedefliOlcer). Puanı uygulama verir (AppViewModel.stopSession).
 */
object OrnekVeri {
    fun ornekOlcumler(score: Score, line: VoiceLine): List<PitchSample> = OrnekSoyleyis.olcumler(score, line)

    /** Açık eserin seçili partisiyle, söyleyişin tamamı: sonuç ekranı (gerçek puanlama yolu). */
    fun sonucGoster(vm: AppViewModel) {
        val p = vm.piece!!
        val line = p.score.voices.first { it.id == vm.lineId }
        vm.olcumlerleOturumAc(Mode.SING, ornekOlcumler(p.score, line), p.score.measures.last().endSec)
        vm.stopSession(abandon = false)
    }

    /** Söyleme ekranı: 3. ölçünün ortasına kadar söylenmiş. */
    fun calismaGoster(vm: AppViewModel, m: Mode = Mode.SING) {
        val p = vm.piece!!
        val line = p.score.voices.first { it.id == vm.lineId }
        val simdi = p.score.measures.getOrNull(2)?.startSec?.plus(1.2) ?: 4.0
        vm.olcumlerleOturumAc(m, ornekOlcumler(p.score, line), simdi)
    }
}
