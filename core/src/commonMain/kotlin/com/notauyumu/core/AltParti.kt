package com.notauyumu.core

import kotlin.math.abs

/**
 * EK3 X3: alt partinin notalarının nereden geldiği. Arayüz metni burada yok (strings.xml, metinler.ts).
 */
enum class AltPartiYolu(val kod: String) {
    /** (a) Aynı portede akor: o anda üstteki nota 1. alt partinin, alttaki 2.'nin; tek nota ikisinin ortak notası. */
    AKOR("akor"),
    /** (a) MusicXML ses (voice) ayrımı: notadaki üst ses 1., alt ses 2. alt parti. */
    SES("ses"),
    /** (b) Notada tek ses: iki alt parti aynı notaları paylaşır. */
    ORTAK("ortak"),
    /**
     * (c) Notada olmayan bölünme: en az bir alt partinin notaları kayıttan çıkarıldı ve portenin ritmine hizalandı
     * ([KayittanAltParti]); hazırlayan farkları görüp kabul etti. Bölme bu yolla yapılmaz: önce ortak yol (b), sonra
     * alt parti kaydından "Kayıttan çıkar".
     */
    KAYIT("kayit");

    companion object {
        fun of(kod: String?): AltPartiYolu? = entries.firstOrNull { it.kod == kod }
    }
}

/**
 * Bir hattın alt parti bilgisi. [grup]: aynı partiden bölünen alt partilerin ortak kimliği; [no]: 1 (üst) ya da 2 (alt);
 * [eskiId]/[eskiAd]: bölünmeden önceki hattın kimliği ve adı (bölmeyi kaldırmak için).
 */
data class AltPartiBilgisi(val grup: String, val no: Int, val yol: AltPartiYolu, val eskiId: String, val eskiAd: String)

/**
 * EK3 X3: alt partiler (Soprano 1/2, Alto 1/2, Tenor 1/2, Bas 1/2; dört parti aynı kodla).
 *
 * Model: alt parti eserde ayrı bir hattır ([VoiceLine]); adı "<parti> 1" / "<parti> 2", parti adı ([VoiceLine.partName])
 * değişmez, [VoiceLine.altParti] nereden geldiğini taşır. Böylece Dinle karışımında her alt parti ayrı kanaldır, puanlama
 * seçilen alt partinin notalarıyla yapılır, koristin "Partin ne?" cevabı (T1, T2) adla eşlenir ([PartiTercihi]).
 * Hazırlayan bölmeyi elle ister ("Tenoru ikiye böl"); yol kendiliğinden seçilir ([Aday.oneri]), hazırlayan değiştirebilir.
 * Android ve web aynı kodu kullanır.
 */
object AltParti {
    private const val EPS = 1e-6

    /**
     * İkiye bölünebilecek bir parti: aynı parti adını taşıyan 1 hat (akorlu ya da tek sesli) ya da 2 hat (MusicXML ses
     * ayrımı). [yollar]: seçilebilecek yollar; [oneri]: kendiliğinden seçilen.
     */
    data class Aday(val partName: String, val hatlar: List<String>, val yollar: List<AltPartiYolu>, val oneri: AltPartiYolu)

    /** Alt partisi olan bir parti: [hatlar] 1. ve 2. alt partinin kimlikleri; [farkli]: iki alt partinin notaları farklı mı. */
    data class Grup(val grup: String, val partName: String, val yol: AltPartiYolu, val hatlar: List<String>, val farkli: Boolean)

    /** Alt parti adı: "Tenor" → "Tenor 1". */
    fun ad(partName: String, no: Int): String = "$partName $no"

    /** Ses partileri arasında ikiye bölünebilecek olanlar (eşlik, zaten bölünmüş ve adında numara olan partiler hariç). */
    fun adaylar(score: Score): List<Aday> =
        score.lines.filter { !it.accompaniment }.groupBy { it.partName }.mapNotNull { (ad, ls) ->
            if (ls.any { it.altParti != null } || ls.any { it.notes.isEmpty() }) return@mapNotNull null
            val c = PartiTercihi.cozumle(ad)
            if (c.aileler.size > 1 || c.no != null) return@mapNotNull null
            when (ls.size) {
                1 -> if (akorVar(ls[0].notes)) Aday(ad, listOf(ls[0].id), listOf(AltPartiYolu.AKOR, AltPartiYolu.ORTAK), AltPartiYolu.AKOR)
                else Aday(ad, listOf(ls[0].id), listOf(AltPartiYolu.ORTAK), AltPartiYolu.ORTAK)
                2 -> Aday(ad, sesSirasi(ls).map { it.id }, listOf(AltPartiYolu.SES), AltPartiYolu.SES)
                else -> null
            }
        }

    /** Eserdeki alt parti grupları, eserdeki sırayla. */
    fun gruplar(score: Score): List<Grup> =
        score.lines.filter { it.altParti != null }.groupBy { it.altParti!!.grup }.map { (g, ls) ->
            val s = ls.sortedBy { it.altParti!!.no }
            Grup(g, s[0].partName, s[0].altParti!!.yol, s.map { it.id }, s.size == 2 && !ayniNotalar(s[0].notes, s[1].notes))
        }

    /** Okunan alt parti bilgisi tutarlı mı: her grupta 1. ve 2. alt parti, aynı yol. Tutarsız grubun hatları sıradan partidir. */
    fun dogrula(lines: List<VoiceLine>): List<VoiceLine> {
        val bozuk = lines.filter { it.altParti != null }.groupBy { it.altParti!!.grup }
            .filterValues { ls -> ls.map { it.altParti!!.no }.sorted() != listOf(1, 2) || ls.map { it.altParti!!.yol }.distinct().size != 1 }.keys
        return if (bozuk.isEmpty()) lines else lines.map { if (it.altParti?.grup in bozuk) it.copy(altParti = null) else it }
    }

    /** Aynı anda iki ya da daha çok nota başlıyor mu (akor). */
    fun akorVar(notes: List<Note>): Boolean {
        val s = notes.sortedBy { it.startSec }
        return s.zipWithNext().any { (a, b) -> abs(a.startSec - b.startSec) < EPS }
    }

    /**
     * [partName] partisini ikiye böler; [yol] null ya da partiye uymuyorsa önerilen yol. Yeni hatlar eski hattın (hatların)
     * yerine girer. Bölünemiyorsa eser değişmeden döner.
     */
    fun bol(score: Score, partName: String, yol: AltPartiYolu? = null): Score {
        val aday = adaylar(score).firstOrNull { it.partName == partName } ?: return score
        val y = yol?.takeIf { it in aday.yollar } ?: aday.oneri
        val hatlar = aday.hatlar.map { id -> score.lines.first { it.id == id } }
        val yeni: List<VoiceLine> = when (y) {
            AltPartiYolu.SES -> {
                val (u, a) = hatlar
                listOf(
                    u.copy(name = ad(partName, 1), notes = akorAyir(u.notes).first, altParti = AltPartiBilgisi(u.id, 1, y, u.id, u.name)),
                    a.copy(name = ad(partName, 2), notes = akorAyir(a.notes).second, altParti = AltPartiBilgisi(u.id, 2, y, a.id, a.name)),
                )
            }
            AltPartiYolu.AKOR, AltPartiYolu.ORTAK, AltPartiYolu.KAYIT -> {
                val h = hatlar.single()
                val (n1, n2) = if (y == AltPartiYolu.AKOR) akorAyir(h.notes) else h.notes to h.notes
                (1..2).map { no ->
                    h.copy(id = "${h.id}-a$no", name = ad(partName, no), notes = if (no == 1) n1 else n2,
                        altParti = AltPartiBilgisi(h.id, no, y, h.id, h.name))
                }
            }
        }
        return score.copy(lines = yerineKoy(score.lines, hatlar.map { it.id }.toSet(), yeni))
    }

    /** Bölmeyi kaldırır: alt partiler bölünmeden önceki hat(lar)a döner. */
    fun birlestir(score: Score, grup: String): Score {
        val ls = score.lines.filter { it.altParti?.grup == grup }.sortedBy { it.altParti!!.no }
        if (ls.isEmpty()) return score
        val b = ls[0].altParti!!
        val eski = when (b.yol) {
            AltPartiYolu.SES -> ls.map { it.copy(name = it.altParti!!.eskiAd, altParti = null) }
            else -> listOf(ls[0].copy(id = b.eskiId, name = b.eskiAd, notes = birlesim(ls.flatMap { it.notes }), altParti = null))
        }
        return score.copy(lines = yerineKoy(score.lines, ls.map { it.id }.toSet(), eski))
    }

    /**
     * Alt partileri birleşmiş eser: her grup tek hat (kimliği grup kimliği, adı parti adı, notaları iki alt partinin
     * birleşimi). Parti algılama (E2) önce bu görünümde partiyi bulur, sonra alt partiyi önerir.
     */
    fun anaGorunum(score: Score): Score {
        if (score.lines.none { it.altParti != null }) return score
        var out = score.lines
        for (g in gruplar(score)) {
            val ls = out.filter { it.altParti?.grup == g.grup }
            val ana = ls[0].copy(id = g.grup, name = g.partName, notes = birlesim(ls.flatMap { it.notes }), altParti = null)
            out = yerineKoy(out, ls.map { it.id }.toSet(), listOf(ana))
        }
        return score.copy(lines = out)
    }

    /** Aynı gruptaki öbür alt partiler. */
    fun kardesler(score: Score, line: VoiceLine): List<VoiceLine> {
        val g = line.altParti?.grup ?: return emptyList()
        return score.lines.filter { it.id != line.id && it.altParti?.grup == g }
    }

    /**
     * Hedef bilgili perde kararının arka planı (söylenmeyen ses partilerinin notaları). Kardeş alt partinin, söylenen
     * partiyle aynı perdede aynı anda başlayan (ortak) notaları arka plan değildir: koristin kendi notasıdır.
     */
    fun arkaPlanNotalari(score: Score, line: VoiceLine): List<Note> = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { l ->
        if (l.altParti == null || l.altParti.grup != line.altParti?.grup) l.notes
        else l.notes.filter { n -> line.notes.none { it.midi == n.midi && abs(it.startSec - n.startSec) < EPS } }
    }

    /**
     * Korist (EK3 X3 madde 5): kayıtlı partisi [lineId] hattına eşlendi. Bu hat bir alt partiyse ve iki alt parti farklıysa
     * alt partiler (seçim için, 1 ve 2 sırasıyla) döner; korist bir kez yönlendirilir. Değilse null.
     */
    fun secimGerekli(sesler: List<VoiceLine>, lineId: String?): List<VoiceLine>? {
        val l = sesler.firstOrNull { it.id == lineId } ?: return null
        val g = l.altParti?.grup ?: return null
        val ls = sesler.filter { it.altParti?.grup == g }.sortedBy { it.altParti!!.no }
        return ls.takeIf { it.size == 2 && !ayniNotalar(it[0].notes, it[1].notes) }
    }

    /** Hattın "Partin ne?" kodu (S1…B2): tek aileli ve numaralı adlarda; yoksa null. */
    fun kod(ad: String): String? {
        val c = PartiTercihi.cozumle(ad)
        val k = "${c.aileler.singleOrNull() ?: return null}${c.no ?: return null}"
        return k.takeIf { PartiTercihi.gecerli(it) }
    }

    /**
     * (a) Akorlu tek sesten iki alt parti. Zamana göre: aynı anda başlayan notalardan üstteki 1., alttaki 2. alt partiye
     * (üçlü akorda ortadaki nota yakın olana); tek başlayan nota, o anda öbür alt partide süren nota yoksa iki alt partinin
     * ortak notasıdır, varsa (bağla tutulan ya da daha uzun nota) yalnız boştaki alt partiye gider. Bir alt partiye yeni
     * nota girince o alt partide süren nota orada biter (bağla birleşmiş ortak nota böyle ayrılır).
     */
    fun akorAyir(notes: List<Note>): Pair<List<Note>, List<Note>> {
        val bir = ArrayList<Note>(); val iki = ArrayList<Note>()
        fun suren(l: List<Note>, t: Double) = l.filter { it.startSec < t - EPS && it.endSec > t + EPS }
        fun ekle(l: ArrayList<Note>, n: Note) {
            for (i in l.indices) { val o = l[i]; if (o.startSec < n.startSec - EPS && o.endSec > n.startSec + EPS) l[i] = o.copy(durationSec = n.startSec - o.startSec) }
            if (l.none { it.midi == n.midi && abs(it.startSec - n.startSec) < EPS }) l += n
        }
        val sirali = notes.sortedWith(compareBy<Note>({ it.startSec }, { -it.midi }))
        var i = 0
        while (i < sirali.size) {
            var j = i + 1
            while (j < sirali.size && abs(sirali[j].startSec - sirali[i].startSec) < EPS) j++
            val g = sirali.subList(i, j) // perdeye göre azalan
            val t = g[0].startSec
            if (g.size >= 2) {
                ekle(bir, g.first()); ekle(iki, g.last())
                for (k in 1 until g.size - 1) { val n = g[k]; if (g.first().midi - n.midi <= n.midi - g.last().midi) bir += n else iki += n }
            } else {
                val n = g[0]
                val h1 = suren(bir, t); val h2 = suren(iki, t)
                when {
                    h1.isEmpty() && h2.isEmpty() -> { ekle(bir, n); ekle(iki, n) }
                    h2.isEmpty() -> ekle(iki, n)
                    h1.isEmpty() -> ekle(bir, n)
                    // İkisinde de süren nota var (ortak tutulan nota ya da üç ses): üstteyse 1., altta ise 2. alt parti
                    else -> if (n.midi >= (h1 + h2).maxOf { it.midi }) ekle(bir, n)
                    else if (n.midi <= (h1 + h2).minOf { it.midi }) ekle(iki, n)
                    else if (abs(n.midi - h1.maxOf { it.midi }) <= abs(n.midi - h2.minOf { it.midi })) ekle(bir, n) else ekle(iki, n)
                }
            }
            i = j
        }
        val sira = compareBy<Note>({ it.startSec }, { -it.midi })
        return bir.sortedWith(sira) to iki.sortedWith(sira)
    }

    /** İki nota listesi perde, başlangıç ve süreyle aynı mı. */
    fun ayniNotalar(a: List<Note>, b: List<Note>): Boolean =
        a.size == b.size && a.zip(b).all { (x, y) -> x.midi == y.midi && abs(x.startSec - y.startSec) < EPS && abs(x.durationSec - y.durationSec) < EPS }

    /** Birleşim: aynı perde ve aynı başlangıçlı notalardan uzun olan kalır. */
    private fun birlesim(notes: List<Note>): List<Note> {
        val out = ArrayList<Note>()
        for (n in notes.sortedWith(compareBy<Note>({ it.startSec }, { -it.midi }, { -it.durationSec }))) {
            if (out.none { it.midi == n.midi && abs(it.startSec - n.startSec) < EPS }) out += n
        }
        return out
    }

    /**
     * Ses ayrımında 1. alt parti: notadaki ses numarası biliniyorsa (MusicXML `<voice>`, hat kimliği "p0-v1"; OMR "-u"/"-l")
     * küçük numaralı ses, bilinmiyorsa ortalama perdesi yüksek olan.
     */
    private fun sesSirasi(ls: List<VoiceLine>): List<VoiceLine> {
        fun no(l: VoiceLine): Int? = Regex("-v(\\d+)$").find(l.id)?.groupValues?.get(1)?.toIntOrNull()
            ?: when { l.id.endsWith("-u") -> 1; l.id.endsWith("-l") -> 2; else -> null }
        val n = ls.map(::no)
        if (n.all { it != null } && n.distinct().size == n.size) return ls.sortedBy { no(it) }
        return ls.sortedByDescending { l -> l.notes.map { it.midi }.average() }
    }

    private fun yerineKoy(lines: List<VoiceLine>, eski: Set<String>, yeni: List<VoiceLine>): List<VoiceLine> {
        val i = lines.indexOfFirst { it.id in eski }
        if (i < 0) return lines
        val kalan = lines.filter { it.id !in eski }.toMutableList()
        kalan.addAll(lines.take(i).count { it.id !in eski }, yeni)
        return kalan
    }
}
