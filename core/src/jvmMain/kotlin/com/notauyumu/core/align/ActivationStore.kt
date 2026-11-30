package com.notauyumu.core.align

import com.notauyumu.core.transcribe.BasicPitch

/**
 * Basic Pitch nota olasılıklarını eser hazırlanırken telefonda saklamak için 8 bitlik kompakt biçim.
 * Düzeltme ekranı, kayıt yeniden çözümlenmeden notaların kayıtla uyumunu canlı hesaplayabilsin diye.
 * Yalnızca hazırlayan kişinin telefonunda kalır; pakete girmez. 4 dakikalık kayıt ≈ 1,8 MB.
 *
 * Biçim: "NUA1" + nFrames (4 bayt, big-endian) + nFrames × 88 bayt (olasılık × 255).
 */
object ActivationStore {
    private val MAGIC = byteArrayOf('N'.code.toByte(), 'U'.code.toByte(), 'A'.code.toByte(), '1'.code.toByte())

    fun encode(act: BasicPitch.Activations): ByteArray {
        val n = act.nFrames
        val out = ByteArray(8 + n * BasicPitch.N_PITCH)
        MAGIC.copyInto(out)
        out[4] = (n ushr 24).toByte(); out[5] = (n ushr 16).toByte(); out[6] = (n ushr 8).toByte(); out[7] = n.toByte()
        var k = 8
        for (f in 0 until n) for (p in 0 until BasicPitch.N_PITCH) {
            out[k++] = (act.note[f][p].coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
        }
        return out
    }

    fun decode(b: ByteArray): BasicPitch.Activations {
        require(b.size >= 8 && b.copyOfRange(0, 4).contentEquals(MAGIC)) { "Geçersiz kayıt verisi" }
        val n = ((b[4].toInt() and 0xFF) shl 24) or ((b[5].toInt() and 0xFF) shl 16) or ((b[6].toInt() and 0xFF) shl 8) or (b[7].toInt() and 0xFF)
        require(b.size == 8 + n * BasicPitch.N_PITCH) { "Kayıt verisi eksik" }
        var k = 8
        val note = Array(n) { FloatArray(BasicPitch.N_PITCH) { (b[k++].toInt() and 0xFF) / 255f } }
        return BasicPitch.Activations(n, note, Array(n) { FloatArray(0) })
    }
}
