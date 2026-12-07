package com.notauyumu.core.paket

import com.notauyumu.core.ice.IceHataKodu

/**
 * Koro Paketi (.notauyumu; eski adı .nuk) içeriği. Tek bir zip dosyası; kökünde `paket.json` (bu manifest) bulunur.
 * Biçim tanımı ve sürüm kuralları: docs/PAKET-BICIMI.md.
 */
data class PaketManifest(
    val title: String,
    val pieces: List<PaketEser>,
    val app: String = "Nota Uyumu",
    /** ISO-8601 (UTC) oluşturma zamanı. */
    val createdAt: String = "",
    /** Yazılan sürüm: alt partili eser varsa 2 ([KoroPaketi.surumFor]); yoksa 1 (eski uygulamalar açar). */
    val version: Int = KoroPaketi.ALT_PARTISIZ,
)

data class PaketEser(
    val id: String,
    val title: String,
    val composer: String?,
    val tempoBpm: Double,
    /** Ses grupları (parti adları), görüntüleme sırasıyla. */
    val voices: List<String>,
    /** Zip içindeki nota.json yolu. */
    val scorePath: String,
    /** Zip içindeki MusicXML yolu (isteğe bağlı). */
    val musicXmlPath: String? = null,
    val audio: List<PaketSes> = emptyList(),
    /** Zip içindeki PDF sayfa görüntüleri (isteğe bağlı). */
    val pages: List<String> = emptyList(),
)

data class PaketSes(
    val path: String,
    /** MIME türü: "audio/mp4" (AAC) ya da "audio/ogg" (Opus). */
    val mime: String,
    val name: String,
    /** Bu ses bir partiye özelse o partinin id'si; tutti/eşlikse null. */
    val lineId: String? = null,
    /**
     * "eslik": nota bu kayda göre zamanlanmıştır; oynatıcı notayla eş zamanlı çalabilir.
     * "referans": yalnızca dinlemek için, nota ile eş zamanlı olması gerekmez.
     */
    val role: String = ROLE_BACKING,
    /** Kayıt, nota zamanında bu saniyede başlar (eşlik için). */
    val offsetSec: Double = 0.0,
    /**
     * Görev 7 §6.2: parti kaydının arka plan oranı ([com.notauyumu.core.ArkaPlanOrani]); hesaplanmadıysa null. Yalnız
     * değer varken yazılır ("arkaPlan"); eski okuyucular bilinmeyen alanı yok sayar, paket sürümü değişmez.
     */
    val arkaPlanOrani: Double? = null,
) {
    companion object {
        const val ROLE_BACKING = "eslik"
        const val ROLE_REFERENCE = "referans"
    }
}

object KoroPaketi {
    const val FORMAT = "nota-uyumu-koro-paketi"
    /** Okunabilen en yüksek sürüm. 2 (EK3 X3): eserlerde alt parti olabilir (nota.json sürüm 2). */
    const val VERSION = 2
    /** Alt partisiz paket bu sürümle yazılır (önceki sürümle bayt bayt aynı). */
    const val ALT_PARTISIZ = 1

    /** Paketin yazılacağı sürüm: eserlerinden en yüksek nota sürümü. */
    fun surumFor(notalar: List<com.notauyumu.core.Score>): Int = notalar.maxOfOrNull { ScoreCodec.surum(it) } ?: ALT_PARTISIZ
    const val MANIFEST = "paket.json"
    /**
     * Dosya uzantısı. WhatsApp belge balonunda uzantıyı tür etiketi olarak gösterir; "NOTAUYUMU" koriste dosyanın
     * neyle açılacağını söyler ("NUK" söylemiyordu). İçerik aynı; eski `.nuk` dosyaları açılmaya devam eder.
     */
    const val EXTENSION = "notauyumu"
    /** Önceki sürümlerin ürettiği uzantılar; açılır, üretilmez. */
    val ESKI_UZANTILAR = listOf("nuk")
    const val MIME = "application/x-nota-uyumu-paket"

    fun encodeManifest(m: PaketManifest): String = Json.write(linkedMapOf(
        "bicim" to FORMAT,
        "surum" to m.version,
        "uygulama" to m.app,
        "olusturma" to m.createdAt,
        "baslik" to m.title,
        "eserler" to m.pieces.map { e ->
            linkedMapOf(
                "id" to e.id, "baslik" to e.title, "besteci" to e.composer, "tempo" to e.tempoBpm,
                "sesGruplari" to e.voices, "nota" to e.scorePath, "musicxml" to e.musicXmlPath,
                "sesler" to e.audio.map { a ->
                    linkedMapOf<String, Any?>("dosya" to a.path, "tur" to a.mime, "ad" to a.name, "parti" to a.lineId, "rol" to a.role, "kayma" to a.offsetSec)
                        .also { m -> a.arkaPlanOrani?.takeIf { it.isFinite() }?.let { m["arkaPlan"] = kotlin.math.round(it * 1000) / 1000 } }
                },
                "sayfalar" to e.pages,
            )
        },
    ))

    /**
     * paket.json'u okur ve doğrular. Bozuk girdide yalnız [PaketException] fırlatır; kodu: MANIFEST_BOZUK, PAKET_DEGIL
     * (başka biçim), SURUM_YENI, PAKETTE_ESER_YOK ya da ZIP_YOL_ASIMI (EK2 E1).
     */
    fun decodeManifest(text: String): PaketManifest = try {
        manifestCoz(text)
    } catch (e: PaketException) {
        if (e.kod != null) throw e else throw PaketException(e.message ?: "Paket bilgisi okunamadı.", IceHataKodu.MANIFEST_BOZUK)
    } catch (e: Exception) {
        throw PaketException("Paket bilgisi okunamadı (${e::class.simpleName}).", IceHataKodu.MANIFEST_BOZUK)
    }

    private fun manifestCoz(text: String): PaketManifest {
        @Suppress("UNCHECKED_CAST")
        val o = runCatching { Json.parse(text) as Map<String, Any?> }.getOrNull()
            ?: throw PaketException("Paket bilgisi okunamadı; dosya bozuk olabilir.", IceHataKodu.MANIFEST_BOZUK)
        if (o.str("bicim") != FORMAT) throw PaketException("Bu dosya bir Koro Paketi değil.", IceHataKodu.PAKET_DEGIL)
        val v = o.num("surum")?.toInt() ?: 0
        if (v < 1) throw PaketException("Paket sürümü geçersiz.", IceHataKodu.MANIFEST_BOZUK)
        if (v > VERSION) throw PaketException("Bu paket uygulamanın daha yeni bir sürümüyle hazırlanmış (sürüm $v). Uygulamayı güncelle.", IceHataKodu.SURUM_YENI)
        val pieces = o.list("eserler").map { x ->
            @Suppress("UNCHECKED_CAST") val e = x as? Map<String, Any?> ?: throw PaketException("Eser kaydı nesne değil.", IceHataKodu.MANIFEST_BOZUK)
            PaketEser(
                id = e.req("id"),
                title = e.str("baslik") ?: "Adsız eser",
                composer = e.str("besteci"),
                tempoBpm = e.num("tempo") ?: 0.0,
                voices = e.list("sesGruplari").map { it.toString() },
                scorePath = safePath(e.req("nota")),
                musicXmlPath = e.str("musicxml")?.let(::safePath),
                audio = e.list("sesler").map { y ->
                    @Suppress("UNCHECKED_CAST") val a = y as? Map<String, Any?> ?: throw PaketException("Ses kaydı nesne değil.", IceHataKodu.MANIFEST_BOZUK)
                    PaketSes(safePath(a.req("dosya")), a.str("tur") ?: "audio/mp4", a.str("ad") ?: "Çalışma sesi",
                        a.str("parti"), a.str("rol") ?: PaketSes.ROLE_BACKING, a.num("kayma") ?: 0.0, a.num("arkaPlan")?.takeIf { it.isFinite() && it >= 0 })
                },
                pages = e.list("sayfalar").map { safePath(it.toString()) },
            )
        }
        if (pieces.isEmpty()) throw PaketException("Pakette eser yok.", IceHataKodu.PAKETTE_ESER_YOK)
        return PaketManifest(o.str("baslik") ?: pieces.first().title, pieces, o.str("uygulama") ?: "", o.str("olusturma") ?: "", v)
    }

    /** Zip içi yolu doğrular: göreli, "..", ters bölü ve sürücü harfi yok (zip-slip koruması). */
    fun safePath(p: String): String {
        val ok = p.isNotEmpty() && !p.startsWith("/") && !p.contains('\\') && !p.contains(':') &&
            p.split('/').none { it == ".." || it.isEmpty() }
        if (!ok) throw PaketException("Pakette geçersiz dosya yolu: $p", IceHataKodu.ZIP_YOL_ASIMI)
        return p
    }

    /** Eser için standart dosya yolları. */
    fun scorePathFor(index: Int) = "eserler/${index + 1}/nota.json"
    fun musicXmlPathFor(index: Int) = "eserler/${index + 1}/nota.musicxml"
    fun audioPathFor(index: Int, n: Int, ext: String) = "eserler/${index + 1}/ses-${n + 1}.$ext"
    fun pagePathFor(index: Int, n: Int, ext: String) = "eserler/${index + 1}/sayfa-${(n + 1).toString().padStart(2, '0')}.$ext"
}
