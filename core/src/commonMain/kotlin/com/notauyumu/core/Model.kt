package com.notauyumu.core

/**
 * Bir eserin oynatılabilir, zamanlanmış hâli.
 *
 * Bütün zamanlar saniye cinsindendir ve %100 tempoya göredir.
 * Tempo değişikliği oynatma anında [Score.scaled] ile uygulanır.
 */
data class Score(
    val title: String,
    val composer: String?,
    val lines: List<VoiceLine>,
    val measures: List<Measure>,
    /** 0 ise bilinmiyor (ses kaydından çıkarılmış eser). */
    val tempoBpm: Double,
    /** Notadan değil ses kaydından çıkarıldıysa tempo/ölçü yoktur; ölçüler yaklaşık "bölüm"lerdir. */
    val fromRecording: Boolean = false,
    /** Eserin formu (tekrar, dolap, D.S./D.C.); bilinmiyorsa null (Görev 3 A). */
    val form: Form? = null,
) {
    val durationSec: Double get() = measures.lastOrNull()?.endSec ?: 0.0

    /** Ölçü numarasına (1 tabanlı sıra) göre başlangıç saniyesi. */
    fun measureAt(timeSec: Double): Measure? =
        measures.lastOrNull { it.startSec <= timeSec + 1e-6 } ?: measures.firstOrNull()

    /** Tempo çarpanını (ör. 0.75 = %75) uygular. */
    /** Söylenebilecek partiler (eşlik hariç). */
    val voices: List<VoiceLine> get() = lines.filter { !it.accompaniment }
    val hasAccompaniment: Boolean get() = lines.any { it.accompaniment }

    fun scaled(factor: Double): Score {
        require(factor > 0)
        val k = 1.0 / factor
        return copy(
            lines = lines.map { l -> l.copy(notes = l.notes.map { it.copy(startSec = it.startSec * k, durationSec = it.durationSec * k) }) },
            measures = measures.map { it.copy(startSec = it.startSec * k, endSec = it.endSec * k, beats = it.beats.map { b -> b * k }) },
            tempoBpm = tempoBpm * factor,
        )
    }
}

/** Söylenebilecek tek bir ses hattı: bir partinin bir sesi (ör. "Alto" ya da "Kadınlar · alt ses"). */
data class VoiceLine(
    val id: String,
    val name: String,
    val partName: String,
    val notes: List<Note>,
    /** EK3 X3: bu hat bir partinin alt partisiyse (Tenor 1, Tenor 2) nereden geldiği; değilse null ([AltParti]). */
    val altParti: AltPartiBilgisi? = null,
) {
    val lowestMidi: Int get() = notes.minOfOrNull { it.midi } ?: 60
    val highestMidi: Int get() = notes.maxOfOrNull { it.midi } ?: 72
    val rangeLabel: String get() = "${Pitch.name(lowestMidi)} – ${Pitch.name(highestMidi)}"
    /** Eşlik partisi (ör. okunan piyano): söylenmez, puanlanmaz; isteğe bağlı eşlik olarak çalınır. */
    val accompaniment: Boolean get() = partName == ACCOMPANIMENT

    companion object {
        /** Eşlik partilerinin parti adı (nota.json'da "parti" alanı). */
        const val ACCOMPANIMENT = "Piyano"
    }
}

data class Note(
    val midi: Int,
    val startSec: Double,
    val durationSec: Double,
    /** 1 tabanlı ölçü sırası (eserdeki görünen numara değil, sıra). */
    val measureIndex: Int,
    val lyric: String? = null,
    /** Aynı anda başlayan akor notaları aynı grupta toplanır. */
    val chordGroup: Int,
    /**
     * Bu nota aynı hattaki bir sonraki notaya bağ eğrisiyle (legato) bağlı: ikisi tek nefeste, yeni atak olmadan
     * söylenir (G5 T10). Aynı perdeli bağ (tie) burada görünmez; o notalar zaten tek uzun notadır. Kaynaklar: MusicXML
     * `<slur>`, OMR (homr `slurStart`/`slurStop`). false: bilgi yok ya da bağ yok.
     */
    val legato: Boolean = false,
) {
    val endSec: Double get() = startSec + durationSec
}

data class Measure(
    /** 1 tabanlı sıra. */
    val index: Int,
    /** Notada yazan ölçü numarası (ör. anakruz için "0"). */
    val label: String,
    val startSec: Double,
    val endSec: Double,
    /** Ölçüdeki vuruşların başlangıç saniyeleri (metronom için). */
    val beats: List<Double>,
    /** Ölçünün çeyrek nota cinsinden uzunluğu (4/4 → 4, 6/8 → 3). 0: bilinmiyor (ses kaydından çıkarılmış). */
    val quarters: Double = 0.0,
    /**
     * Kayda göre zamanlanmış eserde bu ölçünün kayda doğru oturduğunun olasılığı (0..1, GOREV-3-EK §2.1). null: bilinmiyor
     * (notadan gelen eser ya da eski paket); öyle ölçüler güvenilir sayılır. Eşik: [OlcuGuveni.ESIK].
     */
    val guven: Double? = null,
)
