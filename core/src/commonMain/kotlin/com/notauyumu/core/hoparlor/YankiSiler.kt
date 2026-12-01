package com.notauyumu.core.hoparlor

/** Doğrusal yankı silici (2.4): mikrofon bloğundan, hoparlöre giden referansın yankı tahminini çıkarır. */
interface YankiSiler {
    fun isle(mik: FloatArray, ref: FloatArray): FloatArray
    /** O anki hedef notalar (söylenen parti); bu notaların harmonik bantlarında uyarlama yapılmaz. */
    fun hedefleriAyarla(hedefler: IntArray) {}
}
