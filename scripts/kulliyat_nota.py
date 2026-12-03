#!/usr/bin/env python3
"""Görev 7 Ek 1 §2.2 (1): test külliyatının nota tarafı.

- MusicXML okuma (music21 corpus'undaki Bach koralleri ve bu modülün kendi yazdığı dosyalar),
- prosedürel SATB/SSA/TTBB parça üretimi (ses yürütme kurallarıyla; tekrar, dolap, D.S.; eşlikli/eşliksiz),
- projenin nota JSON biçimi (ScoreCodec, docs/PAKET-BICIMI.md) ve MusicXML yazımı,
- form açılımı (Kotlin Form.ac ile aynı kural) ve dev/test ayrımı.

Bütün zamanlar çeyrek nota cinsindendir; saniyeye yalnız skor_json'da (yazılı tempo) çevrilir. Rastgelelik yalnız
verilen tohumdan gelir (random.Random), aynı tohum aynı parçayı verir.
"""
import hashlib, io, random, re, zipfile
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field

STEP = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}
ESLIK = "Piyano"
# Ses aralıkları (MIDI, en alçak–en yüksek): ses yürütme kuralları ve üretim aynı tabloyu kullanır
ARALIK = {
    "Soprano": (60, 79), "Soprano 1": (62, 79), "Soprano 2": (58, 76), "Alto": (55, 74),
    "Tenor": (48, 67), "Tenor 1": (50, 69), "Tenor 2": (47, 65), "Bas": (40, 62), "Bas 1": (43, 62), "Bas 2": (38, 58),
}
DIZILIS = {"SATB": ["Soprano", "Alto", "Tenor", "Bas"], "SSA": ["Soprano 1", "Soprano 2", "Alto"],
           "TTBB": ["Tenor 1", "Tenor 2", "Bas 1", "Bas 2"]}
# Sözlü tempo terimleri: MusicXmlParser.TempoIsaretleri.TERIMLER ile aynı değerler
TERIMLER = [("Largo", 50), ("Adagio", 66), ("Andante", 80), ("Andantino", 92), ("Moderato", 108), ("Allegretto", 112),
            ("Allegro", 132), ("Ağır", 66), ("Orta", 100)]
HECELER = "la le li lo lu na ne ni no nu ma me mi mo mu sa se si ya ye ra re da de ta te ka ke gü dü yü".split()


@dataclass
class Nota:
    midi: int
    bas: float          # çeyrek
    sure: float         # çeyrek
    soz: str = None
    legato: bool = False  # bir sonraki notaya bağ eğrisiyle bağlı (melizma)


@dataclass
class Parti:
    id: str
    ad: str
    parti: str
    notalar: list
    eslik: bool = False


@dataclass
class Olcu:
    ceyrek: float
    zaman: tuple = (4, 4)
    etiket: str = ""


@dataclass
class Parca:
    kimlik: str
    baslik: str
    besteci: str
    kaynak: str
    partiler: list
    olculer: list
    tempolar: list = field(default_factory=list)   # (çeyrek, bpm, sözlü işaret ya da None)
    form: dict = None
    fermatalar: list = field(default_factory=list)  # fermatalı notaların başlangıç çeyreği
    yorum: list = field(default_factory=list)       # (çeyrek, "rit." | "a tempo") sayısız işaretler
    dizilis: str = ""
    eslikli: bool = False
    melizma_sayisi: int = 0
    ton: int = 0      # beşli çemberinde işaret sayısı (−4..4)
    yeden: int = None  # minör tonda yeden perde sınıfı (diyezle yazılır)
    tohum: int = None

    def olcu_baslari(self):
        out, q = [], 0.0
        for o in self.olculer:
            out.append(q)
            q += o.ceyrek
        return out


# ------------------------------------------------------------------ form

def form_normal(f):
    """Form sözlüğünü tek biçime getirir (Kotlin Form.toMap anahtarları); boşsa None."""
    if not f:
        return None
    o = {"tekrarBas": sorted(set(f.get("tekrarBas") or [])), "tekrarSon": sorted(set(f.get("tekrarSon") or [])),
         "dolaplar": sorted([list(x) for x in (f.get("dolaplar") or [])])}
    for k in ("segno", "coda", "codayaGit", "ds", "dc", "fine"):
        if f.get(k) is not None:
            o[k] = int(f[k])
    if not o["tekrarBas"] and not o["tekrarSon"] and not o["dolaplar"] and len(o) == 3:
        return None
    return o


def acilim(f, olcu_sayisi, donuste_tekrar=False):
    """Kotlin Form.ac'ın birebir aktarımı: çalınma sırasındaki ölçü sıraları (1 tabanlı)."""
    f = f or {}
    tekrar_bas, tekrar_son = set(f.get("tekrarBas") or []), set(f.get("tekrarSon") or [])
    dolaplar = {int(a): int(b) for a, b in (f.get("dolaplar") or [])}
    segno, coda, codaya, ds, dc, fine = (f.get(k) for k in ("segno", "coda", "codayaGit", "ds", "dc", "fine"))

    def dolap_sayisi(son):
        if son in dolaplar:
            b0 = son
        elif son + 1 in dolaplar:
            b0 = son + 1
        else:
            return 2
        a = b0
        while a - 1 in dolaplar:
            a -= 1
        b = b0
        while b + 1 in dolaplar:
            b += 1
        return max([dolaplar[i] for i in range(a, b + 1)] or [2])

    def son_dolap(olcu):
        a = olcu
        while a - 1 in dolaplar:
            a -= 1
        b = olcu
        while b + 1 in dolaplar:
            b += 1
        return max([dolaplar[i] for i in range(a, b + 1)] or [1])

    def son_gecis(olcu, bolum_bas, gecis):
        sonlar = [s for s in tekrar_son if s >= olcu]
        if not sonlar:
            return True
        son = min(sonlar)
        if any(olcu + 1 <= t <= son for t in tekrar_bas):
            return True
        return gecis >= max(2, dolap_sayisi(son))

    out, i, bolum_bas, gecis, donuldu = [], 1, 1, 1, False
    sayac = [0] * (olcu_sayisi + 2)
    son_d = max(dolaplar.values()) if dolaplar else 1
    while 1 <= i <= olcu_sayisi:
        sayac[i] += 1
        if sayac[i] > 6:
            break
        if i in tekrar_bas and not (gecis > 1 and i == bolum_bas):
            bolum_bas, gecis = i, 1
        d = dolaplar.get(i)
        if d is not None:
            istenen = son_dolap(i) if donuldu and not donuste_tekrar else gecis
            if d != istenen:
                i += 1
                continue
        out.append(i)
        if donuldu and fine == i:
            break
        if donuldu and codaya == i and coda is not None and (not donuste_tekrar or son_gecis(i, bolum_bas, gecis)):
            i = coda
            continue
        if i in tekrar_son and (not donuldu or donuste_tekrar):
            n = max(2, dolap_sayisi(i))
            if gecis < n and gecis < max(2, son_d):
                gecis += 1
                i = bolum_bas
                continue
            gecis, bolum_bas = 1, i + 1
        if not donuldu and ds == i and segno is not None:
            donuldu, i, bolum_bas, gecis = True, segno, segno, 1
            continue
        if not donuldu and dc == i:
            donuldu, i, bolum_bas, gecis = True, 1, 1, 1
            continue
        i += 1
    return out


# ------------------------------------------------------------------ dev/test ayrımı

def kume(kimlik, test_orani=0.40):
    """Parça kimliğinin SHA-1 özetiyle deterministik ayrım (tohumdan ve sıradan bağımsız)."""
    h = int(hashlib.sha1(kimlik.encode("utf-8")).hexdigest()[:8], 16) % 1000
    return "test" if h < test_orani * 1000 else "dev"


# ------------------------------------------------------------------ MusicXML okuma

def _kok(veri):
    if veri[:2] == b"PK":
        z = zipfile.ZipFile(io.BytesIO(veri))
        ad = None
        try:
            c = ET.fromstring(z.read("META-INF/container.xml"))
            ad = c.find(".//{*}rootfile").get("full-path")
        except Exception:
            ad = next(n for n in z.namelist() if n.endswith(".xml") and not n.startswith("META-INF"))
        veri = z.read(ad)
    veri = re.sub(rb"<!DOCTYPE[^>]*>", b"", veri)
    return ET.fromstring(veri)


def _parti_adi(ad):
    a = (ad or "").strip()
    a = re.sub(r"^Bass\b", "Bas", a)
    return a


def _vurus_birimi(unit, nokta):
    q = {"whole": 4.0, "half": 2.0, "quarter": 1.0, "eighth": 0.5, "16th": 0.25}.get(unit, 1.0)
    return q * (1.5 if nokta else 1.0)


def musicxml_oku(veri, kimlik):
    """MusicXML'i (sıkıştırılmış ya da düz) Parca'ya çevirir. Bağlı notalar birleşir; her parti (çok porteli partide
    her porte) bir hat olur. Form, tempo, fermata ve sayısız tempo işaretleri ilk partiden okunur."""
    kok = _kok(veri)
    baslik = (kok.findtext("work/work-title") or kok.findtext("movement-title") or kimlik).strip()
    besteci = None
    for c in kok.findall("identification/creator"):
        if c.get("type") == "composer":
            besteci = (c.text or "").strip() or None
    adlar = {sp.get("id"): _parti_adi(sp.findtext("part-name")) or sp.get("id") for sp in kok.findall("part-list/score-part")}
    partiler, olculer, tempolar, yorum, fermata = [], [], [], [], set()
    form = {"tekrarBas": [], "tekrarSon": [], "dolaplar": []}
    ton = 0
    for pi, part in enumerate(kok.findall("part")):
        ad = adlar.get(part.get("id"), f"Parti {pi + 1}")
        div, q, porteler = 1.0, 0.0, 1
        hatlar = {}        # porte → nota listesi
        acik_bag = {}      # (porte, midi) → Nota
        slur = {}          # porte → açık eğri sayısı
        son_nota = {}      # porte → son nota (akor için başlangıç)
        dolap_acik = None
        for mi, m in enumerate(part.findall("measure"), 1):
            m_bas, enbuyuk = q, q
            zaman = olculer[mi - 1].zaman if pi > 0 and mi <= len(olculer) else (olculer[-1].zaman if olculer else (4, 4))
            for el in m:
                if el.tag == "attributes":
                    if el.findtext("divisions"):
                        div = float(el.findtext("divisions"))
                    if el.findtext("staves"):
                        porteler = int(el.findtext("staves"))
                    t = el.find("time")
                    if t is not None and t.findtext("beats"):
                        zaman = (int(t.findtext("beats")), int(t.findtext("beat-type")))
                    if pi == 0 and el.findtext("key/fifths"):
                        ton = int(el.findtext("key/fifths"))
                elif el.tag == "backup":
                    q -= float(el.findtext("duration")) / div
                elif el.tag == "forward":
                    q += float(el.findtext("duration")) / div
                elif el.tag == "barline" and pi == 0:
                    r = el.find("repeat")
                    if r is not None:
                        (form["tekrarBas"] if r.get("direction") == "forward" else form["tekrarSon"]).append(mi)
                    e = el.find("ending")
                    if e is not None:
                        no = int(re.findall(r"\d+", e.get("number", "1"))[0])
                        if e.get("type") == "start":
                            dolap_acik = no
                            form["dolaplar"].append([mi, no])
                        elif e.get("type") in ("stop", "discontinue"):
                            if dolap_acik is not None and [mi, dolap_acik] not in form["dolaplar"]:
                                form["dolaplar"].append([mi, dolap_acik])
                            dolap_acik = None
                elif el.tag == "direction" and pi == 0:
                    off = float(el.findtext("offset") or 0) / div
                    s = el.find("sound")
                    sozler = " ".join((w.text or "").strip() for w in el.findall("direction-type/words")).strip()
                    met = el.find("direction-type/metronome")
                    bpm = None
                    if met is not None and met.findtext("per-minute"):
                        bpm = float(met.findtext("per-minute")) * _vurus_birimi(met.findtext("beat-unit"), met.find("beat-unit-dot") is not None)
                    if s is not None and s.get("tempo"):
                        bpm = float(s.get("tempo"))
                    if bpm:
                        tempolar.append((q + off, bpm, sozler or None))
                    elif re.search(r"(?i)\b(rit|rall|a tempo)", sozler):
                        yorum.append((q + off, sozler))
                    if el.find("direction-type/segno") is not None or (s is not None and s.get("segno")):
                        form["segno"] = mi
                    if el.find("direction-type/coda") is not None or (s is not None and s.get("coda")):
                        form["coda"] = mi
                    if s is not None and s.get("dalsegno"):
                        form["ds"] = mi
                    if s is not None and s.get("dacapo"):
                        form["dc"] = mi
                    if s is not None and s.get("fine"):
                        form["fine"] = mi
                    if s is not None and s.get("tocoda"):
                        form["codayaGit"] = mi
                elif el.tag == "note":
                    if el.find("grace") is not None:
                        continue
                    sure = float(el.findtext("duration") or 0) / div
                    porte = (int(el.findtext("staff") or 1), el.findtext("voice") or "1")
                    akor = el.find("chord") is not None
                    bas = son_nota[porte].bas if akor and porte in son_nota else q
                    if el.find("rest") is None and el.find("pitch") is not None:
                        p = el.find("pitch")
                        midi = 12 * (int(p.findtext("octave")) + 1) + STEP[p.findtext("step")] + int(round(float(p.findtext("alter") or 0)))
                        bag = [t.get("type") for t in el.findall("tie")]
                        egri = [s.get("type") for s in el.findall("notations/slur")]
                        if el.find("notations/fermata") is not None and pi == 0:
                            fermata.add(bas)
                        soz = el.findtext("lyric/text")
                        acik = acik_bag.get((porte, midi))
                        if "stop" in bag and acik is not None and abs(acik.bas + acik.sure - bas) < 1e-6:
                            acik.sure += sure
                            n = acik
                            if "start" not in bag:
                                del acik_bag[(porte, midi)]
                        else:
                            n = Nota(midi, bas, sure, soz)
                            hatlar.setdefault(porte, []).append(n)
                            if "start" in bag:
                                acik_bag[(porte, midi)] = n
                        slur[porte] = slur.get(porte, 0) + egri.count("start") - egri.count("stop")
                        n.legato = slur[porte] > 0
                        son_nota[porte] = n
                    elif not akor:
                        son_nota.pop(porte, None)
                    if not akor:
                        q = bas + sure
                enbuyuk = max(enbuyuk, q)
            if pi == 0:
                olculer.append(Olcu(round(enbuyuk - m_bas, 6), zaman, m.get("number", str(mi))))
            q = m_bas + olculer[mi - 1].ceyrek if mi <= len(olculer) else enbuyuk
        anahtarlar = sorted(hatlar)
        adlar_k = [a.strip() for a in ad.split(",")]  # kapalı porte: "Soprano, Alto"
        for k, (porte, ses) in enumerate(anahtarlar):
            notalar = sorted(hatlar[(porte, ses)], key=lambda n: (n.bas, -n.midi))
            if ad == ESLIK:
                hat_ad = f"{ad} {'sağ el' if porte == 1 else 'sol el'}" if porteler > 1 else ad
            elif len(adlar_k) == len(anahtarlar):
                hat_ad = adlar_k[k]
            elif len(anahtarlar) > 1:
                hat_ad = f"{ad} {k + 1}"
            else:
                hat_ad = ad
            partiler.append(Parti(f"p{pi}-s{porte}-v{ses}", hat_ad, ESLIK if ad == ESLIK else hat_ad, notalar, ad == ESLIK))
    fermatalar = sorted(fermata)
    p = Parca(kimlik, baslik, besteci, "musicxml", partiler, olculer, sorted(tempolar, key=lambda t: t[0]),
              form_normal(form), fermatalar, sorted(yorum), ton=ton)
    p.eslikli = any(x.eslik for x in partiler)
    return p


def bach_oku(veri, kimlik, tohum):
    """Bach korali: yalnız Soprano/Alto/Tenor/Bas partileri; her partide tek ses (akor yok) şartı. Uymazsa None.
    Corpus'ta tempo işareti yok; yazılı tempo tohumdan seçilir (♩ = 60–92)."""
    try:
        p = musicxml_oku(veri, kimlik)
    except Exception:
        return None
    sec = {}
    for x in p.partiler:
        a = x.ad.split()[0] if x.ad else ""
        if a in ("Soprano", "Alto", "Tenor", "Bas") and a not in sec:
            sec[a] = x
    if len(sec) != 4:
        return None
    partiler = []
    for a in ("Soprano", "Alto", "Tenor", "Bas"):
        x = sec[a]
        ns = x.notalar
        if any(b.bas < c.bas + c.sure - 1e-6 for c, b in zip(ns, ns[1:])) or not ns:
            return None
        partiler.append(Parti(a[0].lower(), a, a, ns))
    rnd = random.Random(tohum)
    p.partiler, p.kaynak, p.besteci, p.dizilis = partiler, "bach", "J. S. Bach", "SATB"
    if not p.tempolar:
        p.tempolar = [(0.0, float(rnd.randrange(60, 93, 2)), None)]
    p.tohum = tohum
    return p


# ------------------------------------------------------------------ nota JSON (ScoreCodec)

def tempo_haritasi(p):
    pts = sorted({round(q, 6): bpm for q, bpm, _ in p.tempolar}.items())
    if not pts:
        pts = [(0.0, 90.0)]
    if pts[0][0] > 1e-9:
        pts.insert(0, (0.0, pts[0][1]))

    def sn(q):
        s = 0.0
        for i, (q0, bpm) in enumerate(pts):
            q1 = pts[i + 1][0] if i + 1 < len(pts) else float("inf")
            if q <= q0:
                break
            s += (min(q, q1) - q0) * 60.0 / bpm
            if q <= q1:
                break
        return s
    return sn, pts[0][1]


def vurus_ceyrek(zaman):
    b, t = zaman
    return 1.5 if t == 8 and b % 3 == 0 and b > 3 else 4.0 / t


def skor_json(p):
    sn, ilk = tempo_haritasi(p)
    baslar = p.olcu_baslari()
    olculer = []
    for i, o in enumerate(p.olculer):
        q0, bq = baslar[i], vurus_ceyrek(o.zaman)
        vur, q = [], q0
        while q < q0 + o.ceyrek - 1e-6:
            vur.append(round(sn(q), 6))
            q += bq
        olculer.append({"etiket": o.etiket or str(i + 1), "bas": round(sn(q0), 6), "son": round(sn(q0 + o.ceyrek), 6),
                        "vuruslar": vur, "ceyrek": o.ceyrek})

    def olcu_no(q):
        k = 1
        for i, b in enumerate(baslar):
            if b <= q + 1e-6:
                k = i + 1
        return k
    partiler, grup = [], 0
    for l in p.partiler:
        ns, son = [], None
        for n in sorted(l.notalar, key=lambda n: (n.bas, -n.midi)):
            if n.bas != son:
                grup += 1
                son = n.bas
            s0 = sn(n.bas)
            a = [n.midi, round(s0, 6), round(sn(n.bas + n.sure) - s0, 6), olcu_no(n.bas), grup]
            if n.soz is not None or n.legato:
                a.append(n.soz)
            if n.legato:
                a.append(1)
            ns.append(a)
        partiler.append({"id": l.id, "ad": l.ad, "parti": l.parti, "notalar": ns})
    f = form_normal(p.form)
    fj = None
    if f:
        fj = {"tekrarBas": f["tekrarBas"], "tekrarSon": f["tekrarSon"], "dolaplar": f["dolaplar"]}
        for k in ("segno", "coda", "codayaGit", "ds", "dc", "fine"):
            fj[k] = f.get(k)
        fj["kaynak"] = "omr"
    return {"bicim": "nota-uyumu-nota", "surum": 1, "baslik": p.baslik, "besteci": p.besteci, "tempo": ilk,
            "kayittan": False, "form": fj, "olculer": olculer, "partiler": partiler}


# ------------------------------------------------------------------ MusicXML yazma

SURELER = [(4.0, "whole", 0), (3.0, "half", 1), (2.0, "half", 0), (1.5, "quarter", 1), (1.0, "quarter", 0),
           (0.75, "eighth", 1), (0.5, "eighth", 0), (0.25, "16th", 0)]
DIV = 4  # çeyrek başına bölüm: on altılık = 1
SHARP_SIRA = "FCGDAEB"


def _parcala(sure, konum):
    """Süreyi yazılabilir değerlere ayırır (büyükten küçüğe; vuruş sınırına dikkat etmeden, okunabilir sıra)."""
    out, kalan = [], round(sure * 4) / 4
    while kalan > 1e-9:
        for d, _, _ in SURELER:
            if d <= kalan + 1e-9 and (konum % 1.0 == 0 or d <= 1.0 - (konum % 1.0) + 1e-9 or d < 1):
                out.append(d)
                kalan -= d
                konum += d
                break
        else:
            out.append(0.25)
            kalan -= 0.25
            konum += 0.25
    return out


def _yazim(midi, ton, yeden=None):
    """MIDI → (adım, değiştirici, oktav); tonun diyatonik perdeleri, yoksa diyez (diyezli ton) ya da bemol."""
    anahtar = {}
    for i in range(abs(ton)):
        adim = SHARP_SIRA[i] if ton > 0 else SHARP_SIRA[::-1][i]
        anahtar[adim] = 1 if ton > 0 else -1
    pc, okt = midi % 12, midi // 12 - 1
    for adim, v in STEP.items():
        if (v + anahtar.get(adim, 0)) % 12 == pc:
            alter = anahtar.get(adim, 0)
            o = okt + (1 if v + alter < 0 else 0) - (1 if v + alter > 11 else 0)
            return adim, alter, o
    # Tonun değiştirdiği bir adımın doğal hâli (ör. 4 bemollü tonda D, A): natürel işaretiyle yazılır. Bu yol yokken
    # bemollü tonda bemolle ulaşılamayan perdelerde None dönüyordu (kuyruk #13, bach-bwv385).
    for adim, v in STEP.items():
        if adim in anahtar and v % 12 == pc:
            return adim, 0, okt
    diyez = ton >= 0 or pc == yeden
    for alter in ((1, -1) if diyez else (-1, 1)):
        for adim, v in STEP.items():
            if (v + alter) % 12 == pc:
                o = okt + (1 if v + alter < 0 else 0) - (1 if v + alter > 11 else 0)
                return adim, alter, o
    raise ValueError(f"perde yazılamadı: midi={midi}, ton={ton}")


def _esc(s):
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace('"', "&quot;")


def _anahtar(ad, porte=1):
    if ad.startswith(ESLIK):
        return ("G", 2, 0) if porte == 1 else ("F", 4, 0)
    if ad.startswith("Bas"):
        return ("F", 4, 0)
    if ad.startswith("Tenor"):
        return ("G", 2, -1)
    return ("G", 2, 0)


def musicxml(p, kapali=False):
    """Parca → MusicXML 3.1 (partwise). Koro partileri ayrı parti (açık porte) ya da ikişer ikişer tek portede iki
    ses (kapalı porte, [kapali]); eşlik (piyano) iki porteli tek parti."""
    baslar = p.olcu_baslari()
    yeden = p.yeden
    gruplar = []  # (parti adı, [(porte, ses no, Parti)])
    sesler = [l for l in p.partiler if not l.eslik]
    if kapali:
        ciftler = [sesler[i:i + 2] for i in range(0, len(sesler), 2)] if len(sesler) != 3 else [sesler[:2], sesler[2:]]
        for c in ciftler:
            gruplar.append((", ".join(l.ad for l in c), [(1, k + 1, l) for k, l in enumerate(c)]))
    else:
        gruplar += [(l.ad, [(1, 1, l)]) for l in sesler]
    eslik = [l for l in p.partiler if l.eslik]
    if eslik:
        gruplar.append((ESLIK, [(k + 1, k + 1, l) for k, l in enumerate(eslik)]))
    form = form_normal(p.form) or {}
    dolap = {a: b for a, b in form.get("dolaplar", [])}
    fermata = set(round(x, 6) for x in p.fermatalar)
    x = ['<?xml version="1.0" encoding="UTF-8"?>', '<score-partwise version="3.1">',
         f"<work><work-title>{_esc(p.baslik)}</work-title></work>"]
    x.append("<identification>" + (f'<creator type="composer">{_esc(p.besteci)}</creator>' if p.besteci else "") +
             "<encoding><software>Nota Uyumu kulliyat_nota.py</software></encoding></identification>")
    x.append("<part-list>")
    for gi, (ad, _) in enumerate(gruplar):
        x.append(f'<score-part id="P{gi + 1}"><part-name>{_esc(ad)}</part-name></score-part>')
    x.append("</part-list>")
    for gi, (ad, portes) in enumerate(gruplar):
        x.append(f'<part id="P{gi + 1}">')
        # Hat başına çeyrek → olaylar
        olaylar = {}
        for porte, sno, l in portes:
            ns = sorted(l.notalar, key=lambda n: (n.bas, -n.midi))
            akorlar = []
            for n in ns:
                if akorlar and abs(akorlar[-1][0].bas - n.bas) < 1e-9:
                    akorlar[-1].append(n)
                else:
                    akorlar.append([n])
            # legato koşuları → eğri başı/sonu
            bas_egri, son_egri = set(), set()
            for i, a in enumerate(akorlar):
                lg = a[0].legato
                onceki = akorlar[i - 1][0].legato if i > 0 else False
                if lg and not onceki:
                    bas_egri.add(i)
                if not lg and onceki:
                    son_egri.add(i)
            olaylar[(porte, sno)] = (akorlar, bas_egri, son_egri)
        onceki_zaman = None
        for mi, o in enumerate(p.olculer):
            q0, q1 = baslar[mi], baslar[mi] + o.ceyrek
            no = mi + 1
            x.append(f'<measure number="{_esc(o.etiket or str(no))}">')
            if no in form.get("tekrarBas", []):
                x.append('<barline location="left"><repeat direction="forward"/></barline>')
            if no in dolap and dolap.get(no - 1) != dolap[no]:
                x.append(f'<barline location="left"><ending number="{dolap[no]}" type="start"/></barline>')
            if mi == 0 or o.zaman != onceki_zaman:
                at = "<attributes>"
                if mi == 0:
                    at += f"<divisions>{DIV}</divisions><key><fifths>{p.ton}</fifths></key>"
                at += f"<time><beats>{o.zaman[0]}</beats><beat-type>{o.zaman[1]}</beat-type></time>"
                if mi == 0:
                    np_ = len({x[0] for x in portes})
                    if np_ > 1:
                        at += f"<staves>{np_}</staves>"
                    for porte in sorted({x[0] for x in portes}):
                        s, ln, oc = _anahtar(ad if ad == ESLIK else ad.split(", ")[-1] if not ad.startswith("Tenor, Bas") else "Bas", porte)
                        num = f' number="{porte}"' if np_ > 1 else ""
                        at += f"<clef{num}><sign>{s}</sign><line>{ln}</line>" + (f"<clef-octave-change>{oc}</clef-octave-change>" if oc else "") + "</clef>"
                at += "</attributes>"
                x.append(at)
                onceki_zaman = o.zaman
            if gi == 0:
                for tq, bpm, soz in p.tempolar:
                    if q0 - 1e-9 <= tq < q1 - 1e-9:
                        off = round((tq - q0) * DIV)
                        x.append('<direction placement="above">' + (f"<direction-type><words font-weight=\"bold\">{_esc(soz)}</words></direction-type>" if soz else "") +
                                 f"<direction-type><metronome><beat-unit>quarter</beat-unit><per-minute>{int(round(bpm))}</per-minute></metronome></direction-type>" +
                                 (f"<offset>{off}</offset>" if off else "") + f'<sound tempo="{int(round(bpm))}"/></direction>')
                for tq, soz in p.yorum:
                    if q0 - 1e-9 <= tq < q1 - 1e-9:
                        off = round((tq - q0) * DIV)
                        x.append(f'<direction placement="above"><direction-type><words font-style="italic">{_esc(soz)}</words></direction-type>' + (f"<offset>{off}</offset>" if off else "") + "</direction>")
                if form.get("segno") == no:
                    x.append('<direction placement="above"><direction-type><segno/></direction-type><sound segno="s"/></direction>')
                if form.get("coda") == no:
                    x.append('<direction placement="above"><direction-type><coda/></direction-type><sound coda="c"/></direction>')
            cok_porte = len({x_[0] for x_ in portes}) > 1
            cok_ses = len(portes) > 1
            for pi_, (porte, sno, l) in enumerate(portes):
                if pi_ > 0:
                    x.append(f"<backup><duration>{int(round(o.ceyrek * DIV))}</duration></backup>")
                akorlar, bas_egri, son_egri = olaylar[(porte, sno)]
                gecerli = {}  # (adım, oktav) → değiştirici (ölçü içi)
                anahtar = {}
                for i in range(abs(p.ton)):
                    anahtar[SHARP_SIRA[i] if p.ton > 0 else SHARP_SIRA[::-1][i]] = 1 if p.ton > 0 else -1
                q = q0
                for ai, a in enumerate(akorlar):
                    n0 = a[0]
                    b, e = max(n0.bas, q0), min(n0.bas + n0.sure, q1)
                    if e <= q0 + 1e-9 or b >= q1 - 1e-9:
                        continue
                    if b > q + 1e-9:
                        for d in _parcala(b - q, q - q0):
                            x.append(_dinlenme(d, porte, sno, cok_porte))
                        q = b
                    parcalar = _parcala(e - b, b - q0)
                    t = b
                    for k, d in enumerate(parcalar):
                        ilk_parca = abs(t - n0.bas) < 1e-9
                        son_parca = abs(t + d - (n0.bas + n0.sure)) < 1e-9
                        for ci, n in enumerate(a):
                            adim, alter, okt = _yazim(n.midi, p.ton, yeden)
                            g = gecerli.get((adim, okt), anahtar.get(adim, 0))
                            isaret = None
                            if alter != g:
                                isaret = {1: "sharp", -1: "flat", 0: "natural", 2: "double-sharp", -2: "flat-flat"}[alter]
                                gecerli[(adim, okt)] = alter
                            s = "<note>" + ("<chord/>" if ci else "") + f"<pitch><step>{adim}</step>" + (f"<alter>{alter}</alter>" if alter else "") + f"<octave>{okt}</octave></pitch>"
                            s += f"<duration>{int(round(d * DIV))}</duration>"
                            if not ilk_parca:
                                s += '<tie type="stop"/>'
                            if not son_parca:
                                s += '<tie type="start"/>'
                            s += f"<voice>{sno}</voice>" + _tur(d)
                            if isaret:
                                s += f"<accidental>{isaret}</accidental>"
                            if cok_ses and not cok_porte:
                                s += f"<stem>{'up' if sno == 1 else 'down'}</stem>"
                            if cok_porte:
                                s += f"<staff>{porte}</staff>"
                            nt = []
                            if not ilk_parca:
                                nt.append('<tied type="stop"/>')
                            if not son_parca:
                                nt.append('<tied type="start"/>')
                            if ci == 0 and ilk_parca and ai in bas_egri:
                                nt.append('<slur type="start" number="1"/>')
                            if ci == 0 and ilk_parca and ai in son_egri:
                                nt.append('<slur type="stop" number="1"/>')
                            if ilk_parca and round(n.bas, 6) in fermata and ci == 0:
                                nt.append("<fermata/>")
                            if nt:
                                s += "<notations>" + "".join(nt) + "</notations>"
                            if ci == 0 and ilk_parca and n.soz and sno == 1:  # kapalı portede söz yalnız üst seste
                                s += f"<lyric number=\"1\"><syllabic>single</syllabic><text>{_esc(n.soz)}</text></lyric>"
                            s += "</note>"
                            x.append(s)
                        t += d
                    q = e
                if q < q1 - 1e-9:
                    for d in _parcala(q1 - q, q - q0):
                        x.append(_dinlenme(d, porte, sno, cok_porte))
            if gi == 0:
                if form.get("fine") == no:
                    x.append('<direction placement="below"><direction-type><words font-style="italic">Fine</words></direction-type><sound fine="yes"/></direction>')
                if form.get("codayaGit") == no:
                    x.append('<direction placement="above"><direction-type><words>To Coda</words></direction-type><sound tocoda="c"/></direction>')
                if form.get("ds") == no:
                    metin = "D.S. al Coda" if form.get("coda") else ("D.S. al Fine" if form.get("fine") else "D.S.")
                    x.append(f'<direction placement="below"><direction-type><words font-style="italic">{metin}</words></direction-type><sound dalsegno="s"/></direction>')
            sag = []
            if no in dolap and dolap.get(no + 1) != dolap[no]:
                tur = "stop" if no in form.get("tekrarSon", []) else "discontinue"
                sag.append(f'<ending number="{dolap[no]}" type="{tur}"/>')
            if no in form.get("tekrarSon", []):
                sag.append('<repeat direction="backward"/>')
            if sag:
                x.append('<barline location="right">' + ("<bar-style>light-heavy</bar-style>" if no in form.get("tekrarSon", []) else "") + "".join(sag) + "</barline>")
            elif mi == len(p.olculer) - 1:
                x.append('<barline location="right"><bar-style>light-heavy</bar-style></barline>')
            x.append("</measure>")
        x.append("</part>")
    x.append("</score-partwise>")
    return "\n".join(x) + "\n"


def _tur(d):
    for v, ad, nokta in SURELER:
        if abs(v - d) < 1e-9:
            return f"<type>{ad}</type>" + ("<dot/>" if nokta else "")
    return ""


def _dinlenme(d, porte, sno, cok_porte):
    return f"<note><rest/><duration>{int(round(d * DIV))}</duration><voice>{sno}</voice>{_tur(d)}" + (f"<staff>{porte}</staff>" if cok_porte else "") + "</note>"


# ------------------------------------------------------------------ ses yürütme kuralları

def _calan(notalar, q):
    for n in notalar:
        if n.bas <= q + 1e-9 < n.bas + n.sure:
            return n
    return None


def ses_yurutme_ihlalleri(p):
    """Koro partilerinde: ses aralığı, oktavdan büyük sıçrama, komşu partilerin çaprazlanması (ya da aynı perdede
    buluşması) ve ardışık ortak atakta paralel tam beşli/oktav (iki parti de aynı yönde hareket ederken).
    Eşlik partisi denetlenmez."""
    hatalar = []
    ses = [l for l in p.partiler if not l.eslik]
    for l in ses:
        lo, hi = ARALIK.get(l.ad, (0, 127))
        for n in l.notalar:
            if not lo <= n.midi <= hi:
                hatalar.append(f"{l.ad}: aralık dışı {n.midi} (q {n.bas})")
        for a, b in zip(l.notalar, l.notalar[1:]):
            if abs(b.midi - a.midi) > 12:
                hatalar.append(f"{l.ad}: sıçrama {a.midi}→{b.midi} (q {b.bas})")
    for u, a in zip(ses, ses[1:]):
        anlar = sorted({n.bas for n in u.notalar} | {n.bas for n in a.notalar})
        for q in anlar:
            nu, na = _calan(u.notalar, q), _calan(a.notalar, q)
            if nu and na and nu.midi <= na.midi:
                hatalar.append(f"{u.ad}/{a.ad}: çaprazlama q {q}")
    for x in range(len(ses)):
        for y in range(x + 1, len(ses)):
            u, a = ses[x], ses[y]
            bu = {round(n.bas, 6): i for i, n in enumerate(u.notalar)}
            ba = {round(n.bas, 6): i for i, n in enumerate(a.notalar)}
            for q in sorted(set(bu) & set(ba)):
                i, j = bu[q], ba[q]
                if i == 0 or j == 0:
                    continue
                pu, pa = u.notalar[i - 1], a.notalar[j - 1]
                if abs(pu.bas - pa.bas) > 1e-6:
                    continue
                nu, na = u.notalar[i], a.notalar[j]
                ar0, ar1 = (pu.midi - pa.midi) % 12, (nu.midi - na.midi) % 12
                if ar0 == ar1 and ar0 in (0, 7) and nu.midi != pu.midi and na.midi != pa.midi and (nu.midi - pu.midi) * (na.midi - pa.midi) > 0:
                    hatalar.append(f"{u.ad}/{a.ad}: paralel {'oktav' if ar0 == 0 else 'beşli'} q {q}")
    return hatalar


# ------------------------------------------------------------------ prosedürel üretim

MAJOR = [0, 2, 4, 5, 7, 9, 11]
MINOR = [0, 2, 3, 5, 7, 8, 11]  # armonik minör (yeden)
GECIS = {0: [3, 4, 5, 1, 3, 4], 1: [4, 4, 6], 2: [5, 3], 3: [4, 0, 1, 4], 4: [0, 5, 0], 5: [3, 1, 4], 6: [0]}
TON_FIFTHS = {0: 0, 7: 1, 2: 2, 9: 3, 4: 4, 5: -1, 10: -2, 3: -3, 8: -4}


def _akor_pc(tonik, mod, derece, yedili=False):
    dizi = MAJOR if mod == "major" else MINOR
    return [(tonik + dizi[(derece + k) % 7]) % 12 for k in (0, 2, 4)] + ([(tonik + dizi[(derece + 6) % 7]) % 12] if yedili else [])


def _ilerleyis(rnd, n, kadans):
    """n akorluk ilerleyiş; son iki akor kadansa göre (tam: V–I, yarım: …–V)."""
    akor = [0]
    while len(akor) < n - 2:
        akor.append(rnd.choice(GECIS.get(akor[-1], [0])))
    akor += [4, 0] if kadans == "tam" else [rnd.choice([0, 3, 1]), 4]
    return akor[-n:] if n >= 2 else [0]


def _seslendir(rnd, adlar, onceki, pcs, kok_pc, kokte):
    """Bir akorun partilere dağılımı: her parti aralığında, öncekine yakın; çaprazlama, paralel 5/8, büyük sıçrama
    yok; [kokte] ise bas kökte. En düşük maliyetli aday (küçük rastgele katkıyla) seçilir."""
    adaylar = [[m for m in range(ARALIK[ad][0] + 1, ARALIK[ad][1]) if m % 12 in pcs] for ad in adlar]
    en = [None, 1e9]

    def ara(i, sec):
        if i == len(adlar):
            pc = {m % 12 for m in sec}
            if len(adlar) >= 4 and not set(pcs[:3]) <= pc:
                return
            if len(adlar) == 3 and not {pcs[0], pcs[1]} <= pc:
                return
            if kokte and sec[-1] % 12 != kok_pc:
                return
            m = 0.0
            if onceki:
                m += sum(abs(a - b) for a, b in zip(sec, onceki))
                for x in range(len(sec)):
                    for y in range(x + 1, len(sec)):
                        a0, a1 = (onceki[x] - onceki[y]) % 12, (sec[x] - sec[y]) % 12
                        if a0 == a1 and a0 in (0, 7) and sec[x] != onceki[x] and sec[y] != onceki[y] and (sec[x] - onceki[x]) * (sec[y] - onceki[y]) > 0:
                            return
            else:
                m += sum(abs(s - sum(ARALIK[a]) / 2) for s, a in zip(sec, adlar)) * 0.3
            m += rnd.random() * 3
            if m < en[1]:
                en[0], en[1] = list(sec), m
            return
        for c in adaylar[i]:
            if onceki is not None and abs(c - onceki[i]) > (7 if i < len(adlar) - 1 else 9):
                continue
            if i > 0:
                if c >= sec[-1]:
                    continue
                if i < len(adlar) - 1 and sec[-1] - c > 12:
                    continue
            ara(i + 1, sec + [c])
    ara(0, [])
    return en[0]


def prosedurel(tohum):
    """Tohumdan bir parça. Kurallara uymayan deneme (nadiren) türetilmiş tohumla yinelenir."""
    for k in range(50):
        p = _prosedurel1(tohum, random.Random(tohum * 1009 + k))
        if p is not None and not ses_yurutme_ihlalleri(p):
            return p
    raise RuntimeError(f"tohum {tohum}: kurallara uyan parça üretilemedi")


def _form_sec(rnd):
    tur = rnd.choices(["yok", "tekrar", "dolap", "ds_fine", "ds_coda"], [0.3, 0.15, 0.25, 0.15, 0.15])[0]
    form = {}
    if tur == "yok":
        cumleler = [(4, "yarim" if i % 2 == 0 else "tam") for i in range(rnd.randint(2, 4))]
        cumleler[-1] = (4, "tam")
    elif tur == "tekrar":
        cumleler = [(4, "yarim"), (4, "tam")]
        if rnd.random() < 0.5:
            cumleler = [(4, "tam")] + cumleler
            form = {"tekrarBas": [5], "tekrarSon": [12]}
        else:
            form = {"tekrarSon": [8]}
        cumleler += [(4, "tam")] * rnd.randint(0, 1)
    elif tur == "dolap":
        cumleler = [(4, "yarim"), (2, "yarim"), (2, "yarim"), (2, "tam")] + [(4, "tam")] * rnd.randint(0, 1)
        form = {"tekrarSon": [8], "dolaplar": [[7, 1], [8, 1], [9, 2], [10, 2]]}
    elif tur == "ds_fine":
        cumleler = [(4, "yarim"), (4, "tam"), (4, "yarim")]
        form = {"segno": 5, "fine": 8, "ds": 12}
    else:
        cumleler = [(4, "yarim"), (4, "yarim"), (4, "yarim"), (4, "tam")]
        form = {"segno": 5, "codayaGit": 8, "ds": 12, "coda": 13}
    return cumleler, form


def _prosedurel1(tohum, rnd):
    dizilis = rnd.choices(["SATB", "SSA", "TTBB"], [0.5, 0.25, 0.25])[0]
    adlar = DIZILIS[dizilis]
    eslikli = rnd.random() < 0.5
    mod = rnd.choice(["major", "major", "minor"])
    tonik = rnd.choice([0, 7, 2, 9, 5, 10, 3, 4, 8]) if mod == "major" else rnd.choice([9, 4, 2, 7, 0, 5])
    ton = TON_FIFTHS[tonik] if mod == "major" else TON_FIFTHS[(tonik + 3) % 12]
    zaman = rnd.choices([(4, 4), (3, 4), (6, 8), (2, 4)], [0.45, 0.25, 0.15, 0.15])[0]
    olcu_q = zaman[0] * 4.0 / zaman[1]
    slot_q = {(4, 4): 2.0, (3, 4): 3.0, (6, 8): 1.5, (2, 4): 2.0}[zaman]
    cumleler, form = _form_sec(rnd)
    n_olcu = sum(c[0] for c in cumleler)
    # Form sıçramasından önceki ölçüler: bunlardan sonraki ölçüye bağ (tie) ya da legato geçmez (formaGoreAc ölçü
    # ölçü kopyalar; ölçü çizgisini aşan nota sıçramada sarkardı)
    sinir = {form[k] for k in ("ds", "fine", "codayaGit") if form.get(k)} | {form[k] - 1 for k in ("segno", "coda") if form.get(k)}
    sinir |= set(form.get("tekrarSon", [])) | {b - 1 for b in form.get("tekrarBas", [])}
    sinir |= {a for a, _ in form.get("dolaplar", [])} | {a - 1 for a, _ in form.get("dolaplar", [])}
    iskelet = []  # (q başı, süre, [midi...], pcs)
    q, onceki = 0.0, None
    for uz, kadans in cumleler:
        slotlar = []
        for m in range(uz):
            if m == uz - 1:
                slotlar.append((q + m * olcu_q, olcu_q))
            else:
                for s in range(int(round(olcu_q / slot_q))):
                    slotlar.append((q + m * olcu_q + s * slot_q, slot_q))
        derece = _ilerleyis(rnd, len(slotlar), kadans)
        for si, ((sq, sd), d) in enumerate(zip(slotlar, derece)):
            yedili = d == 4 and si == len(slotlar) - 2 and rnd.random() < 0.4 and len(adlar) >= 4
            pcs = _akor_pc(tonik, mod, d, yedili)
            kokte = onceki is None or si >= len(slotlar) - 2
            ses = _seslendir(rnd, adlar, onceki, pcs, pcs[0], kokte)
            if ses is None:
                return None
            iskelet.append((sq, sd, ses, pcs))
            onceki = ses
        q += uz * olcu_q
    dizi_pc = {(tonik + d) % 12 for d in (MAJOR if mod == "major" else MINOR)}

    def basamak(m, yon):
        x = m + yon
        while x % 12 not in dizi_pc:
            x += yon
        return x

    def olcu_no(qq):
        return int(qq // olcu_q + 1e-9) + 1
    notalar = {ad: [] for ad in adlar}
    melizma = 0
    for si, (sq, sd, ses, pcs) in enumerate(iskelet):
        sonraki = iskelet[si + 1][2] if si + 1 < len(iskelet) else None
        sus_parti = rnd.randrange(len(adlar)) if sonraki is not None and rnd.random() < 0.6 else -1
        for vi, ad in enumerate(adlar):
            p0 = ses[vi]
            if vi == sus_parti and olcu_no(sq) not in sinir:
                hedef = sonraki[vi]
                yol = []
                if hedef != p0:
                    yon, x = (1 if hedef > p0 else -1), p0
                    while True:
                        x = basamak(x, yon)
                        if (yon > 0 and x >= hedef) or (yon < 0 and x <= hedef):
                            break
                        yol.append(x)
                else:
                    yol = [basamak(p0, rnd.choice([1, -1]))]
                ust = ses[vi - 1] if vi > 0 else 999
                alt = ses[vi + 1] if vi + 1 < len(adlar) else -1
                lo, hi = ARALIK[ad]
                birimler = [b for b in ((1.0, 0.5, 0.25) if sd >= 3 else (0.5, 0.25)) if sd - len(yol) * b >= b - 1e-9]
                if 1 <= len(yol) <= 3 and birimler and all(alt < y < ust and lo <= y <= hi for y in yol):
                    birim = rnd.choice(birimler)
                    ilk = sd - len(yol) * birim
                    seri = [Nota(p0, sq, ilk)] + [Nota(y, sq + ilk + k * birim, birim) for k, y in enumerate(yol)]
                    if rnd.random() < 0.45:  # melizma: tek hece, bağ eğrisi bir sonraki iskelet notasına kadar
                        melizma += 1
                        for n in seri:
                            n.legato = True
                    notalar[ad].extend(seri)
                    continue
            notalar[ad].append(Nota(p0, sq, sd))
    partiler = []
    for vi, ad in enumerate(adlar):
        ns = []
        for n in notalar[ad]:
            if ns and ns[-1].midi == n.midi and not ns[-1].legato and abs(ns[-1].bas + ns[-1].sure - n.bas) < 1e-9 \
                    and rnd.random() < 0.5 and (olcu_no(n.bas) == olcu_no(ns[-1].bas) or olcu_no(ns[-1].bas) not in sinir):
                ns[-1].sure += n.sure  # bağ (tie): uzun nota, gerekirse ölçü çizgisini aşar
                continue
            ns.append(n)
        if ns:
            ns[-1].legato = False
        for a, b in zip(ns, ns[1:]):
            if a.legato and olcu_no(a.bas) != olcu_no(b.bas) and olcu_no(a.bas) in sinir:
                a.legato = False
        for i, n in enumerate(ns):
            n.soz = None if i > 0 and ns[i - 1].legato else rnd.choice(HECELER)
        partiler.append(Parti(f"p{vi}", ad, ad, ns))
    if eslikli:
        partiler += _eslik(rnd, iskelet, zaman)
    terim, bpm0 = rnd.choice(TERIMLER[:7])
    tempolar = [(0.0, float(int(bpm0 * rnd.uniform(0.85, 1.12))), terim)]
    if rnd.random() < 0.35 and len(cumleler) > 2:
        q2 = sum(c[0] for c in cumleler[:2]) * olcu_q
        t2, b2 = rnd.choice([t for t in TERIMLER[:7] if t[0] != terim])
        tempolar.append((q2, float(int(b2 * rnd.uniform(0.9, 1.1))), t2))
    yorum = [(n_olcu * olcu_q - 2 * olcu_q, "rit.")] if rnd.random() < 0.4 else []
    son_q = (n_olcu - 1) * olcu_q
    if form.get("ds"):  # D.S.'li parçada çalınan son ölçü Fine ya da Coda'nın sonu
        son_q = (form["fine"] - 1) * olcu_q if form.get("fine") else son_q
    return Parca(f"pro-{tohum:05d}", f"Alıştırma {tohum}", "Nota Uyumu üreteci", "prosedurel", partiler,
                 [Olcu(olcu_q, zaman, str(i + 1)) for i in range(n_olcu)], tempolar, form_normal(form), [son_q], yorum,
                 dizilis, eslikli, melizma, ton, (tonik - 1) % 12 if mod == "minor" else None, tohum)


def _eslik(rnd, iskelet, zaman):
    """Piyano: sağ el akor (blok ya da vuruş başına), sol el kök (+ beşli)."""
    sag, sol = [], []
    vurus = vurus_ceyrek(zaman)
    desen = rnd.choice(["blok", "vurus"])
    for sq, sd, ses, pcs in iskelet:
        ac = sorted(min((m for m in range(60, 77) if m % 12 == pc), key=lambda m: abs(m - 67)) for pc in pcs[:3])
        kok = min((m for m in range(36, 53) if m % 12 == pcs[0]), key=lambda m: abs(m - 45))
        t = sq
        while t < sq + sd - 1e-9:
            d = sd if desen == "blok" else min(vurus, sq + sd - t)
            sag += [Nota(m, t, d) for m in ac]
            t += d
        if sd >= 2 * vurus - 1e-9:
            yarim = vurus * int(sd / vurus / 2)
            sol += [Nota(kok, sq, yarim), Nota(kok + 7 if kok + 7 <= 55 else kok - 5, sq + yarim, sd - yarim)]
        else:
            sol.append(Nota(kok, sq, sd))
    sirala = lambda ns: sorted(ns, key=lambda n: (n.bas, -n.midi))  # noqa: E731 (okuyucuyla aynı sıra)
    return [Parti("pno-sag", "Piyano sağ el", ESLIK, sirala(sag), True), Parti("pno-sol", "Piyano sol el", ESLIK, sirala(sol), True)]
