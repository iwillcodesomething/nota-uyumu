package com.notauyumu.core.paket

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.ice.IceHataKodu

/** Paket ya da nota okuma hatası. [kod]: güvenli içe aktarma katmanının ret kodu (EK2 E1); null ise bağlama göre seçilir. */
class PaketException(message: String, val kod: com.notauyumu.core.ice.IceHataKodu? = null) : Exception(message)

/**
 * Uygulamanın nota JSON biçimi ("nota.json", sürüm 1). Ayrıntı: docs/PAKET-BICIMI.md.
 *
 * Bir [Score]'u kayıpsız taşır: ölçüler (etiket, zaman, vuruşlar), partiler (id, ad, parti adı) ve notalar
 * (midi, başlangıç, süre, ölçü sırası, akor grubu, şarkı sözü). Zamanlar %100 tempoya göre saniyedir.
 */
object ScoreCodec {
    const val FORMAT = "nota-uyumu-nota"
    /** Okunabilen en yüksek sürüm. 2 (EK3 X3): partiler alt parti olabilir ([VoiceLine.altParti]). */
    const val VERSION = 2
    /** Alt partisiz eser bu sürümle yazılır (önceki sürümle bayt bayt aynı; eski uygulamalar açar). */
    const val ALT_PARTISIZ = 1

    /** Eserin yazılacağı sürüm: alt parti varsa 2, yoksa 1. */
    fun surum(s: Score): Int = if (s.lines.any { it.altParti != null }) VERSION else ALT_PARTISIZ

    fun encode(s: Score): String = Json.write(toMap(s))

    fun toMap(s: Score): Map<String, Any?> = linkedMapOf(
        "bicim" to FORMAT,
        "surum" to surum(s),
        "baslik" to s.title,
        "besteci" to s.composer,
        "tempo" to s.tempoBpm,
        "kayittan" to s.fromRecording,
        // Görev 3 A: isteğe bağlı; eski okuyucular yok sayar
        "form" to s.form?.toMap(),
        "olculer" to s.measures.map { m ->
            // GOREV-3-EK §2.1: isteğe bağlı hizalama güveni; eski okuyucular yok sayar
            linkedMapOf<String, Any?>("etiket" to m.label, "bas" to m.startSec, "son" to m.endSec, "vuruslar" to m.beats, "ceyrek" to m.quarters)
                .also { o -> m.guven?.let { o["guven"] = it } }
        },
        "partiler" to s.lines.map { l ->
            linkedMapOf<String, Any?>(
                "id" to l.id, "ad" to l.name, "parti" to l.partName,
                // [midi, başlangıç sn, süre sn, ölçü sırası, akor grubu, (söz), (legato: 1)]
                "notalar" to l.notes.map { n ->
                    val a = arrayListOf<Any?>(n.midi, n.startSec, n.durationSec, n.measureIndex, n.chordGroup)
                    if (n.lyric != null || n.legato) a += n.lyric
                    // G5 T10: isteğe bağlı 7. alan; eski okuyucular yok sayar
                    if (n.legato) a += 1
                    a
                },
            ).also { o ->
                // EK3 X3 (sürüm 2): alt parti bilgisi
                l.altParti?.let { b -> o["altParti"] = linkedMapOf("grup" to b.grup, "no" to b.no, "yol" to b.yol.kod, "eskiId" to b.eskiId, "eskiAd" to b.eskiAd) }
            }
        },
    )

    /** Bozuk girdide yalnız [PaketException] (kod NOTA_BOZUK) fırlatır; tür dönüşümü ve JSON hataları sızmaz (EK2 E1). */
    fun decode(text: String): Score = try {
        @Suppress("UNCHECKED_CAST")
        val o = Json.parse(text) as? Map<String, Any?> ?: throw PaketException("Nota dosyası okunamadı.", IceHataKodu.NOTA_BOZUK)
        fromMap(o)
    } catch (e: PaketException) {
        if (e.kod != null) throw e else throw PaketException(e.message ?: "Nota dosyası okunamadı.", IceHataKodu.NOTA_BOZUK)
    } catch (e: Exception) {
        throw PaketException("Nota dosyası okunamadı (${e::class.simpleName}).", IceHataKodu.NOTA_BOZUK)
    }

    @Suppress("UNCHECKED_CAST")
    // Boş form yalnız kullanıcı onayladıysa ("tekrar yok") saklanır
    private fun formOku(x: Any?): com.notauyumu.core.Form? = com.notauyumu.core.Form.fromMap(x as? Map<String, Any?>)?.takeIf { !it.bos || it.kaynak == com.notauyumu.core.Form.KAYNAK_KULLANICI }

    /** EK3 X3: geçersiz ya da eksik alt parti bilgisi yok sayılır (hat sıradan parti olarak açılır). */
    private fun altPartiOku(x: Any?): com.notauyumu.core.AltPartiBilgisi? {
        @Suppress("UNCHECKED_CAST") val m = x as? Map<String, Any?> ?: return null
        val no = m.num("no")?.toInt()?.takeIf { it == 1 || it == 2 } ?: return null
        val yol = com.notauyumu.core.AltPartiYolu.of(m.str("yol")) ?: return null
        val grup = m.str("grup") ?: return null
        return com.notauyumu.core.AltPartiBilgisi(grup, no, yol, m.str("eskiId") ?: grup, m.str("eskiAd") ?: "")
    }

    fun fromMap(o: Map<String, Any?>): Score {
        if (o.str("bicim") != FORMAT) throw PaketException("Bu bir Nota Uyumu nota dosyası değil.")
        val v = o.num("surum")?.toInt() ?: 0
        if (v < 1 || v > VERSION) throw PaketException("Nota dosyası daha yeni bir sürümle hazırlanmış (sürüm $v). Uygulamayı güncelle.")
        val measures = o.list("olculer").mapIndexed { i, x ->
            @Suppress("UNCHECKED_CAST") val m = x as Map<String, Any?>
            Measure(
                index = i + 1,
                label = m.str("etiket") ?: "${i + 1}",
                startSec = m.num("bas") ?: 0.0,
                endSec = m.num("son") ?: 0.0,
                beats = m.list("vuruslar").map { (it as Number).toDouble() },
                quarters = m.num("ceyrek") ?: 0.0,
                guven = m.num("guven"),
            )
        }
        val lines = com.notauyumu.core.AltParti.dogrula(o.list("partiler").map { x ->
            @Suppress("UNCHECKED_CAST") val l = x as Map<String, Any?>
            VoiceLine(
                id = l.req("id"),
                name = l.str("ad") ?: l.req("id"),
                partName = l.str("parti") ?: l.str("ad") ?: "",
                notes = l.list("notalar").map { y ->
                    val a = y as List<*>
                    if (a.size < 5) throw PaketException("Nota kaydı eksik.")
                    Note(
                        midi = (a[0] as Number).toInt(),
                        startSec = (a[1] as Number).toDouble(),
                        durationSec = (a[2] as Number).toDouble(),
                        measureIndex = (a[3] as Number).toInt(),
                        lyric = a.getOrNull(5) as? String,
                        chordGroup = (a[4] as Number).toInt(),
                        legato = (a.getOrNull(6) as? Number)?.toInt() == 1,
                    )
                },
                altParti = altPartiOku(l["altParti"]),
            )
        })
        return Score(
            title = o.str("baslik") ?: "Adsız eser",
            composer = o.str("besteci"),
            lines = lines,
            measures = measures,
            tempoBpm = o.num("tempo") ?: 0.0,
            fromRecording = o.bool("kayittan") ?: false,
            form = formOku(o["form"]),
        )
    }
}
