package com.notauyumu.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * K-082 §4.3: eski sentetik söyleyiş ([OrnekSoyleyis]) insanlaştırılmış üreteç (scripts/insan_korist.py) eklenince
 * BAYT BAYT aynı kalır. Isınma Korali'nin her partisi için [OrnekSoyleyis.ses] çıktısının (float32, küçük sonlu) SHA-256'sı
 * sabittir; değişirse ekran görüntüleri ve OrnekSoyleyisTest'in dayandığı ses değişmiş demektir. Sabitler 4602743
 * (dokunulmamış OrnekSoyleyis.kt) ile üretildi.
 */
class OrnekSoyleyisBaytTest {
    private fun eser(): Score {
        val f = listOf("../app/src/main/assets/isinma-korali.musicxml", "app/src/main/assets/isinma-korali.musicxml").map(::File).first { it.exists() }
        return MusicXmlParser.parse(f.readBytes())
    }

    private fun ozet(x: FloatArray): String {
        val b = ByteBuffer.allocate(x.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (v in x) b.putFloat(v)
        return MessageDigest.getInstance("SHA-256").digest(b.array()).joinToString("") { "%02x".format(it) }
    }

    @Test
    fun eskiSentetikSoyleyisBaytBaytAyni() {
        val s = eser()
        val beklenen = BEKLENEN
        val bulunan = s.voices.map { it.name to ozet(OrnekSoyleyis.ses(it, s.durationSec)) }
        println("ORNEK_BAYT " + bulunan.joinToString("; ") { "${it.first}=${it.second}" })
        assertEquals(beklenen.size, bulunan.size)
        for ((ad, h) in bulunan) assertEquals("$ad: OrnekSoyleyis çıktısı değişti", beklenen[ad], h)
    }

    private companion object {
        val BEKLENEN = mapOf(
            "Soprano" to "ff4abade272b0604ecc590456722c22e49eb35a078626c50741471efe4f54a1e",
            "Alto" to "5411786efa96bb76828073a6d2af6a095b16ac0ce9b3544b81331389d9fa5ef2",
            "Tenor" to "ce542586769dbb180e734de5cb8979c4f656d49bbba94ad8f1eea9459b297c9e",
            "Bas" to "de03ea72e765b4544b7ff1f093f3cc52fab0562c4be5e0bffa2cf68dbd1aa8da",
        )
    }
}
