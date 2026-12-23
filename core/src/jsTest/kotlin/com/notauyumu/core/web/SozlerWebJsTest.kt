package com.notauyumu.core.web

import com.notauyumu.core.paket.ScoreCodec
import kotlin.test.Test
import kotlin.test.assertEquals

/** V19: web çalışma ekranında notaların sözleri ([Calisma.notalar] ile aynı sırada). */
class SozlerWebJsTest {
    @Test
    fun sozlerNotalarlaAyniSirada() {
        val s = ScoreCodec.decode(sesIsinmasiNotasi("Isinma"))
        val sozlu = s.copy(lines = s.lines.map { l -> l.copy(notes = l.notes.mapIndexed { i, n -> n.copy(lyric = if (i % 2 == 0) "la$i" else null) }) })
        val c = Calisma(ScoreCodec.encode(sozlu), "bas", 100, 1, s.measures.size, 25.0, false)
        val sozler = c.sozler()
        assertEquals(c.notalar().size / 4, sozler.size)
        assertEquals("la0", sozler[0]); assertEquals("", sozler[1]); assertEquals("la2", sozler[2])
        assertEquals("", Calisma(sesIsinmasiNotasi("Isinma"), "bas", 100, 1, s.measures.size, 25.0, false).sozler()[0])
    }
}
