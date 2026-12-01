"""Elle yazılmış doğru nota (ground truth) dosyalarını okur ve MusicXML'e çevirir.

Biçim (testdata-ozel/dogru/<eser>.txt; telifli eserlerden türetildiği için git'e girmez):
    # yorum
    zaman: 4/4            ölçü birimi
    tempo: 112
    olcu: 1-18            (isteğe bağlı) doğru notanın kapsadığı ölçüler; ölçüm bu aralıkla sınırlanır
    S: D4/4 | G4/4. A4/8 ...   parti adı: ölçüler '|' ile ayrılır
Nota: <Ad><değiştirici><oktav>/<süre>[.]  (çalan ses; Bb3, F#4). Sus: r/<süre>. Süre: 1 2 4 8 16.
Bölüm: 'S@86: ...' S partisinin 86. ölçüden başlayan bölümü. Belirsiz bir nota '?' ile başlarsa (ör. ?C4/4) ölçüme katılmaz.

Kullanım:
    python dogru_nota.py <dogru.txt> <cikti.musicxml> [cizim.png]   # MusicXML (+ Verovio çizimi)
"""
import re, sys

STEP = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}
TYPES = {1: "whole", 2: "half", 4: "quarter", 8: "eighth", 16: "16th", 32: "32nd"}


def parse(path):
    meta, parts = {}, {}
    for raw in open(path, encoding="utf-8"):
        line = "" if raw.lstrip().startswith("#") else raw.strip()
        if not line or ":" not in line:
            continue
        k, v = [x.strip() for x in line.split(":", 1)]
        if k in ("zaman", "tempo", "olcu", "piyano"):
            meta[k] = v
            continue
        bas = 1
        if "@" in k:  # bölüm: "S@86" → S partisi, 86. ölçüden başlar
            k, b = k.split("@")
            bas = int(b)
        measures = parts.setdefault(k, {})
        for mi, m in enumerate(v.split("|"), start=bas):
            notes = []
            for tok in m.split():
                unsure = tok.startswith("?")
                tok = tok.lstrip("?")
                name, dur = tok.split("/")
                dots = dur.count(".")
                d = int(dur.rstrip("."))
                q = 4.0 / d * (1.5 if dots else 1.0)
                if name == "r":
                    notes.append((None, q, d, dots, False))
                    continue
                mm = re.fullmatch(r"([A-G])(#|b|##|bb)?(-?\d)", name)
                if not mm:
                    raise ValueError(f"{path}: anlaşılmayan nota {tok}")
                alter = {"#": 1, "##": 2, "b": -1, "bb": -2}.get(mm.group(2) or "", 0)
                midi = (int(mm.group(3)) + 1) * 12 + STEP[mm.group(1)] + alter
                notes.append((midi, q, d, dots, unsure))
            measures[mi] = notes
    # ölçü sırası → nota listesi; boşluklar sus
    out = {}
    for k, ms in parts.items():
        n = max(ms) if ms else 0
        out[k] = [ms.get(i, []) for i in range(1, n + 1)]
    return meta, out


def olcu_araligi(meta):
    """'1-18,86-97' → [(1, 18), (86, 97)]; yoksa None."""
    v = meta.get("olcu")
    if not v:
        return None
    return [tuple(int(x) for x in r.split("-")) for r in v.split(",")]


def pitch_sequences(parts):
    """Parti → [(ölçü sırası, midi, emin)] (sus hariç)."""
    out = {}
    for name, measures in parts.items():
        seq = []
        for mi, notes in enumerate(measures, start=1):
            for midi, _, _, _, unsure in notes:
                if midi is not None:
                    seq.append((mi, midi, not unsure))
        out[name] = seq
    return out


def to_musicxml(meta, parts, title="Doğru nota"):
    beats, beat_type = (meta.get("zaman", "4/4").split("/") + ["4"])[:2]
    names = {0: ("C", 0), 1: ("C", 1), 2: ("D", 0), 3: ("E", -1), 4: ("E", 0), 5: ("F", 0), 6: ("F", 1), 7: ("G", 0), 8: ("A", -1), 9: ("A", 0), 10: ("B", -1), 11: ("B", 0)}
    x = ['<?xml version="1.0" encoding="UTF-8"?><score-partwise version="4.0">', f"<work><work-title>{title}</work-title></work><part-list>"]
    for i, n in enumerate(parts):
        x.append(f'<score-part id="P{i+1}"><part-name>{n}</part-name></score-part>')
    x.append("</part-list>")
    for i, (n, measures) in enumerate(parts.items()):
        allm = [m for ms in measures for m, *_ in ms if m is not None]
        med = sorted(allm)[len(allm) // 2] if allm else 67
        clef = "<sign>F</sign><line>4</line>" if med < 52 else ("<sign>G</sign><line>2</line><clef-octave-change>-1</clef-octave-change>" if med < 60 else "<sign>G</sign><line>2</line>")
        x.append(f'<part id="P{i+1}">')
        for mi, notes in enumerate(measures, start=1):
            x.append(f'<measure number="{mi}">')
            if mi == 1:
                x.append(f"<attributes><divisions>4</divisions><time><beats>{beats}</beats><beat-type>{beat_type}</beat-type></time><clef>{clef}</clef></attributes>")
            for midi, q, d, dots, _ in notes:
                dur = int(round(q * 4))
                tail = f"<duration>{dur}</duration><voice>1</voice><type>{TYPES.get(d, 'quarter')}</type>" + ("<dot/>" if dots else "")
                if midi is None:
                    x.append(f"<note><rest/>{tail}</note>")
                else:
                    st, al = names[midi % 12]
                    alt = f"<alter>{al}</alter>" if al else ""
                    x.append(f"<note><pitch><step>{st}</step>{alt}<octave>{midi // 12 - 1}</octave></pitch>{tail}</note>")
            x.append("</measure>")
        x.append("</part>")
    x.append("</score-partwise>")
    return "".join(x)


if __name__ == "__main__":
    meta, parts = parse(sys.argv[1])
    xml = to_musicxml(meta, parts)
    open(sys.argv[2], "w", encoding="utf-8").write(xml)
    if len(sys.argv) > 3:
        import verovio, cairosvg
        tk = verovio.toolkit()
        tk.setOptions({"pageWidth": 2100, "pageHeight": 2970, "scale": 45, "adjustPageHeight": True, "header": "none", "footer": "none"})
        tk.loadData(xml)
        cairosvg.svg2png(bytestring=tk.renderToSVG(1).encode(), write_to=sys.argv[3], output_width=1400, background_color="white")
    print({k: sum(1 for ms in v for n in ms if n[0] is not None) for k, v in parts.items()})
