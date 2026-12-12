package com.notauyumu.core

import com.notauyumu.core.edit.ScoreEditor
import com.notauyumu.core.edit.ScoreEditor.Ref
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.KoroPaketi
import com.notauyumu.core.paket.MusicXmlWriter
import com.notauyumu.core.paket.PaketEser
import com.notauyumu.core.paket.PaketException
import com.notauyumu.core.paket.PaketManifest
import com.notauyumu.core.paket.PaketSes
import com.notauyumu.core.paket.ScoreCodec
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Platformdan bağımsız çekirdek testleri: JVM'de ve JavaScript'te (Node.js) aynen çalışır. */
class CommonCoreTest {

    private fun score(): Score {
        val ms = (0 until 3).map { i -> Measure(i + 1, "${i + 1}", i * 2.0, (i + 1) * 2.0, (0 until 4).map { i * 2.0 + it * 0.5 }, 4.0) }
        val bass = listOf(Note(48, 0.0, 1.0, 1, "Ey", 1), Note(50, 1.0, 1.0, 1, "va-", 2), Note(52, 2.0, 2.0, 2, "-tan", 3))
        val sop = listOf(Note(72, 0.0, 2.0, 1, null, 4), Note(74, 2.0, 2.0, 2, null, 5), Note(76, 4.0, 2.0, 3, null, 6))
        return Score("Deneme Şarkısı", "Anonim", listOf(VoiceLine("s", "Soprano", "Soprano", sop), VoiceLine("b", "Bas", "Bas", bass)), ms, 120.0)
    }

    @Test
    fun pitchNames() {
        assertEquals("Do4", Pitch.name(60))
        assertEquals("La4", Pitch.name(69))
        assertEquals("Si♭2", Pitch.name(46))
        assertEquals("Si-2", Pitch.name(-1)) // taban bölme: MIDI -1, Si-2
        assertEquals(440.0, Pitch.midiToFreq(69.0), 1e-9)
        assertEquals(0.0, Pitch.centsOff(72.0, 60, forgiveOctave = true), 1e-9)
    }

    @Test
    fun jsonRoundTrip() {
        val v = linkedMapOf("ad" to "Kızılcıklar \"oldu\" mu?\nşğüöçİ", "n" to listOf(1, -2.5, 0.125), "b" to false, "z" to null)
        val back = Json.parse(Json.write(v)) as Map<*, *>
        assertEquals(v["ad"], back["ad"])
        assertEquals(listOf(1.0, -2.5, 0.125), (back["n"] as List<*>).map { (it as Number).toDouble() })
        assertEquals(false, back["b"])
        assertFailsWith<IllegalArgumentException> { Json.parse("{\"a\":") }
    }

    @Test
    fun scoreCodecRoundTripIsLosslessAndStable() {
        val s = score()
        val text = ScoreCodec.encode(s)
        assertEquals(s, ScoreCodec.decode(text))
        assertEquals(text, ScoreCodec.encode(ScoreCodec.decode(text)))
    }

    @Test
    fun manifestRoundTripAndSafety() {
        val m = PaketManifest(
            "Bahar",
            listOf(PaketEser("e1", "Deneme", null, 120.0, listOf("Soprano", "Bas"), KoroPaketi.scorePathFor(0),
                audio = listOf(PaketSes(KoroPaketi.audioPathFor(0, 0, "m4a"), "audio/mp4", "Bas", "b")))),
            "Nota Uyumu", "2026-11-30T12:00:00Z",
        )
        assertEquals(m, KoroPaketi.decodeManifest(KoroPaketi.encodeManifest(m)))
        assertFailsWith<PaketException> { KoroPaketi.safePath("../x") }
        assertFailsWith<PaketException> { KoroPaketi.safePath("/etc/x") }
        assertFailsWith<PaketException> { KoroPaketi.safePath("a\\b") }
        assertFailsWith<PaketException> { KoroPaketi.decodeManifest(KoroPaketi.encodeManifest(m).replace("\"surum\":1", "\"surum\":3")) }
        assertFailsWith<PaketException> { KoroPaketi.decodeManifest("{\"bicim\":\"baska\"}") }
    }

    @Test
    fun musicXmlWriterProducesPartsLyricsAndClefs() {
        val xml = MusicXmlWriter.write(score())
        assertTrue(xml.contains("<part-name>Soprano</part-name>"))
        assertTrue(xml.contains("<part-name>Bas</part-name>"))
        assertTrue(xml.contains("<syllabic>begin</syllabic><text>va</text>"))
        assertTrue(xml.contains("<sound tempo=\"120\"/>"))
        assertTrue(xml.contains("<clef><sign>F</sign><line>4</line></clef>"))
        assertEquals(3 * 2, Regex("<measure ").findAll(xml).count())
    }

    @Test
    fun editorOperations() {
        val s = score()
        assertEquals(listOf(48, 51, 52), ScoreEditor.shift(s, Ref("b", 1), +1).lines[1].notes.map { it.midi })
        assertEquals(36, ScoreEditor.shift(s, Ref("b", 0), -12).lines[1].notes[0].midi)
        assertEquals(ScoreEditor.MIN_MIDI, ScoreEditor.shift(s, Ref("b", 0), -40).lines[1].notes[0].midi)
        assertEquals(1.0, ScoreEditor.scaleDuration(s, Ref("b", 0), 2.0).lines[1].notes[0].durationSec, 1e-9)
        assertEquals(0.5, ScoreEditor.scaleDuration(s, Ref("b", 0), 0.5).lines[1].notes[0].durationSec, 1e-9)
        assertEquals(4.0, ScoreEditor.scaleDuration(s, Ref("b", 2), 2.0).lines[1].notes[2].durationSec, 1e-9)
        val d = ScoreEditor.delete(s, Ref("b", 1))
        assertEquals(listOf(48, 52), d.lines[1].notes.map { it.midi })
        val (ins, r) = ScoreEditor.insertAfter(d, Ref("b", 0))
        val n = ScoreEditor.note(ins, r)!!
        assertEquals(1.0, n.startSec, 1e-9); assertEquals(48, n.midi)
        val (split, r2) = ScoreEditor.insertAfter(s, Ref("s", 0))
        assertEquals(listOf(0.0, 1.0, 2.0, 4.0), split.lines[0].notes.map { it.startSec })
        assertEquals(1, r2.index)
        val (m3, r3) = ScoreEditor.insertInMeasure(s, "b", 3)
        val n3 = ScoreEditor.note(m3, r3)!!
        assertEquals(4.0, n3.startSec, 1e-9); assertEquals(0.5, n3.durationSec, 1e-9); assertEquals(3, n3.measureIndex)
        assertNull(ScoreEditor.note(s, Ref("b", 9)))
    }

    @Test
    fun accompanimentRoleIsNotSungAndPlaysAtItsOwnLevel() {
        val s0 = score()
        val s = ScoreEditor.setAccompaniment(s0, "s", true)
        assertTrue(s.lines[0].accompaniment)
        assertEquals(listOf("b"), s.voices.map { it.id })
        assertTrue(s.hasAccompaniment)
        // Paket biçiminde rol korunur
        assertTrue(ScoreCodec.decode(ScoreCodec.encode(s)).lines[0].accompaniment)
        val on = ArrangementBuilder.build(s, "b", MixSettings(accompanimentGain = 0.5f), 0.0, s.durationSec)
        assertEquals(3, on.events.count { it.kind == SoundKind.ACCOMPANIMENT })
        val off = ArrangementBuilder.build(s, "b", MixSettings(accompanimentGain = 0f), 0.0, s.durationSec)
        assertEquals(0, off.events.count { it.kind == SoundKind.ACCOMPANIMENT })
        // Geri ses partisi yapılabilir
        val back = ScoreEditor.setAccompaniment(s, "s", false, "Soprano")
        assertEquals("Soprano", back.lines[0].name); assertTrue(!back.lines[0].accompaniment)
    }

    private fun sine(freq: Double, rate: Int, seconds: Double): FloatArray =
        FloatArray((rate * seconds).toInt()) { (0.3 * sin(2 * PI * freq * it / rate)).toFloat() }

    @Test
    fun pitchTrackerFindsSungNote() {
        val t = PitchTracker(48000)
        val out = t.push(sine(Pitch.midiToFreq(57.0), 48000, 0.5)) // La3
        val midis = (1 until out.size step 2).map { out[it] }.drop(2).filter { !it.isNaN() } // ilk pencereler yarı boş
        assertTrue(midis.size >= 10, "ölçüm sayısı ${midis.size}")
        assertTrue(midis.all { abs(it - 57.0) < 0.2 }, "ölçülen: $midis")
        val silent = t.push(FloatArray(24000))
        assertTrue((1 until silent.size step 2).map { silent[it] }.takeLast(3).all { it.isNaN() })
    }

    @Test
    fun timeStretchKeepsPitchAndScalesDuration() {
        val rate = 22050
        // 1 sn La3 (57), 1 sn Do4 (60); hafif harmonikli, ses gibi
        fun tone(m: Double, sec: Double) = FloatArray((rate * sec).toInt()) { i ->
            val f = Pitch.midiToFreq(m); val t = i.toDouble() / rate
            (0.3 * sin(2 * PI * f * t) + 0.1 * sin(4 * PI * f * t)).toFloat()
        }
        val input = tone(57.0, 1.0) + tone(60.0, 1.0)
        for (speed in listOf(0.5, 0.75)) {
            val out = TimeStretch.stretch(input, rate, speed)
            assertEquals(input.size / speed, out.size.toDouble(), 2.0)
            val tr = PitchTracker(rate)
            val m = tr.push(out)
            fun midiAt(sec: Double): Double {
                val idx = (sec * rate).toInt()
                return (0 until m.size step 2).map { m[it].toInt() to m[it + 1] }.filter { !it.second.isNaN() }.minBy { kotlin.math.abs(it.first - idx) }.second
            }
            val first = 0.5 / speed; val second = 1.5 / speed
            assertEquals(57.0, midiAt(first), 0.15, "hız $speed, ilk nota")
            assertEquals(60.0, midiAt(second), 0.15, "hız $speed, ikinci nota")
        }
        // Hız 1: aynı ses
        assertEquals(input.size, TimeStretch.stretch(input, rate, 1.0).size)
    }

    @Test
    fun hoparlordeNotalarinCogunluguDegerlendirilemezsePuanGosterilmez() {
        val s = score()
        val bass = s.lines[1]
        // Önce yarısından fazlası güvenilmez (hoparlör), sonra tamamı güvenilir
        fun perform(guvenilmezKadar: Double) = (0 until 400).map { i ->
            val t = i * 0.01
            val target = bass.notes.firstOrNull { t >= it.startSec && t < it.endSec }
            PitchSample(t, target?.midi?.toDouble(), guvenilir = t >= s.durationSec * guvenilmezKadar)
        }
        val az = Scorer.evaluate(bass, s.measures, perform(0.8), ScoringSettings())
        assertTrue(az.evaluatedRatio < 0.5, "oran ${az.evaluatedRatio}")
        assertTrue(!az.puanGosterilir)
        val tam = Scorer.evaluate(bass, s.measures, perform(0.0), ScoringSettings())
        assertTrue(tam.puanGosterilir)
    }

    @Test
    fun perfectSingingScoresHigh_wrongSingingScoresLow() {
        val s = score()
        val bass = s.lines[1]
        fun perform(offset: Double) = (0 until 400).map { i ->
            val t = i * 0.01
            val target = bass.notes.firstOrNull { t >= it.startSec && t < it.endSec }
            PitchSample(t, target?.let { it.midi + offset })
        }
        val good = Scorer.evaluate(bass, s.measures, perform(0.05), ScoringSettings())
        assertTrue(good.overall > 0.95, "iyi: ${good.overall}")
        val bad = Scorer.evaluate(bass, s.measures, perform(1.0), ScoringSettings(adaptTuning = false))
        assertTrue(bad.overall < 0.1, "kötü: ${bad.overall}")
        assertEquals(listOf(1, 2), bad.weakestMeasures().map { it.measureIndex })
    }

    @Test
    fun lateEntryWithinRubatoToleranceIsNotAPitchError() {
        val s = score()
        val bass = s.lines[1]
        // Şarkıcı her notaya 140 ms geç geçiyor (önceki notada kalıyor): perde hatası sayılmamalı
        fun perform(lag: Double) = (0 until 400).map { i ->
            val t = i * 0.01
            val target = bass.notes.firstOrNull { t - lag >= it.startSec && t - lag < it.endSec } ?: bass.notes.first()
            PitchSample(t, target.midi.toDouble())
        }
        val late = Scorer.evaluate(bass, s.measures, perform(0.14), ScoringSettings(adaptTuning = false))
        assertTrue(late.overall > 0.95, "geç giriş: ${late.overall}")
        // Kare oranı yönteminde rubato toleransının etkisi görünür; nota düzeyinde medyan karar zaten dayanıklıdır.
        // K-089: genel zaman kayması bu sabit geç girişi baştan düzelttiği için toleransın kendi etkisi kayma kapalıyken ölçülür.
        val lateKare = Scorer.evaluate(bass, s.measures, perform(0.14), ScoringSettings(adaptTuning = false, notaDuzeyinde = false, zamanKaymasi = null))
        val strict = Scorer.evaluate(bass, s.measures, perform(0.14), ScoringSettings(adaptTuning = false, timingToleranceSec = 0.0, notaDuzeyinde = false, zamanKaymasi = null))
        // K-089: kayma açıkken toleranssız da geç giriş hata sayılmaz
        val strictKayma = Scorer.evaluate(bass, s.measures, perform(0.14), ScoringSettings(adaptTuning = false, timingToleranceSec = 0.0, notaDuzeyinde = false))
        assertTrue(strictKayma.overall >= lateKare.overall, "kayma açık: ${strictKayma.overall}")
        assertTrue(strict.overall < lateKare.overall, "toleranssız daha düşük olmalı: ${strict.overall}")
        // Tolerans yanlış perdeyi affetmez
        val wrong = (0 until 400).map { i -> PitchSample(i * 0.01, 41.0) }
        assertTrue(Scorer.evaluate(bass, s.measures, wrong, ScoringSettings(adaptTuning = false)).overall < 0.1)
    }

    @Test
    fun tapTempoUsesMedianIntervalAndResetsAfterPause() {
        val t = TapTempo()
        assertNull(t.tap(0.0)); assertNull(t.tap(0.5))
        assertEquals(120.0, t.tap(1.0)!!, 1e-9)
        assertEquals(120.0, t.tap(1.62)!!, 1e-9) // tek sapma medyanı bozmaz
        assertNull(t.tap(10.0)) // uzun ara: yeniden başlar
        assertEquals(1, t.count)
    }

    @Test
    fun synthRendersCountInAndNotes() {
        val s = score()
        val mix = MixSettings()
        val arr = ArrangementBuilder.build(s, "b", mix, 0.0, s.durationSec)
        assertEquals(2.0, arr.countInSec, 1e-9)
        val r = SynthRenderer(22050, arr, mix)
        val buf = FloatArray(22050 * 3)
        r.render(buf)
        assertTrue(buf.maxOf { abs(it) } > 0.05f)
        assertTrue(buf.all { abs(it) <= 1f })
    }
}
