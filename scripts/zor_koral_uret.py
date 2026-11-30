"""OMR ölçümü için zorlu bir SATB koro sayfası (MusicXML) üretir: 2 bemollü donanım, 3/4, sekizlikler,
noktalı notalar, geçici değiştirici işaretler, bağlar, şarkı sözleri, 15 ölçü (3 sistem, tek sayfa).
Tohumla tekrarlanabilir. Kullanım: python zor_koral_uret.py <cikti.musicxml> [tohum]"""
import random, sys

out = sys.argv[1]
rnd = random.Random(int(sys.argv[2]) if len(sys.argv) > 2 else 3)
STEPS = ["C", "D", "E", "F", "G", "A", "B"]
SYL = "ka ra de niz ü zer ri ne a ğır ak şam o lur gü neş bat ar yel e se".split()

def midi_to_xml(m):
    names = {0: ("C", 0), 1: ("C", 1), 2: ("D", 0), 3: ("E", -1), 4: ("E", 0), 5: ("F", 0), 6: ("F", 1), 7: ("G", 0), 8: ("A", -1), 9: ("A", 0), 10: ("B", -1), 11: ("B", 0)}
    st, al = names[m % 12]
    return st, al, m // 12 - 1

# Donanımda B♭ ve E♭ var: yazıda alter yine de verilir (doğru perde), işaret gerekirse accidental eklenir.
KEY_ALTERS = {"B": -1, "E": -1}

RANGES = {"S": (65, 79), "A": (58, 72), "T": (50, 65), "B": (41, 57)}
DURS = [(4, "quarter", False), (2, "eighth", False), (6, "quarter", True), (8, "half", False), (12, "half", True)]

def voice(name, measures=15):
    lo, hi = RANGES[name]
    cur = (lo + hi) // 2
    res = []
    for mi in range(measures):
        left = 12  # 3/4, divisions=4
        notes = []
        while left > 0:
            choices = [d for d in DURS if d[0] <= left]
            d = rnd.choice(choices if mi < measures - 1 else [max(choices)])
            step = rnd.choice([-2, -1, -1, 0, 1, 1, 2, 3, -3])
            cand = cur + step
            # diyatonik ya da ara sıra kromatik
            if rnd.random() < 0.93:
                while (cand - 70) % 12 not in [0, 2, 4, 5, 7, 9, 11]:
                    cand += 1 if step >= 0 else -1
            cur = max(lo, min(hi, cand))
            notes.append((cur, d))
            left -= d[0]
        res.append(notes)
    return res

parts = {n: voice(n) for n in "SATB"}
names = {"S": "Soprano", "A": "Alto", "T": "Tenor", "B": "Bas"}
clefs = {"S": "<sign>G</sign><line>2</line>", "A": "<sign>G</sign><line>2</line>",
         "T": "<sign>G</sign><line>2</line><clef-octave-change>-1</clef-octave-change>", "B": "<sign>F</sign><line>4</line>"}
xml = ['<?xml version="1.0" encoding="UTF-8"?><score-partwise version="4.0"><work><work-title>Akşam (ölçüm sayfası)</work-title></work><part-list>']
for i, n in enumerate("SATB"):
    xml.append(f'<score-part id="P{i+1}"><part-name>{names[n]}</part-name></score-part>')
xml.append("</part-list>")
for i, n in enumerate("SATB"):
    xml.append(f'<part id="P{i+1}">')
    syl = 0
    for mi, notes in enumerate(parts[n]):
        xml.append(f'<measure number="{mi+1}">')
        if mi == 0:
            tr = "<transpose><diatonic>-7</diatonic><chromatic>-12</chromatic></transpose>" if n == "T" else ""
            xml.append(f"<attributes><divisions>4</divisions><key><fifths>-2</fifths></key><time><beats>3</beats><beat-type>4</beat-type></time><clef>{clefs[n]}</clef>{tr}</attributes>")
            if n == "S":
                xml.append('<direction placement="above"><direction-type><metronome><beat-unit>quarter</beat-unit><per-minute>84</per-minute></metronome></direction-type><sound tempo="84"/></direction>')
        for m, (dur, typ, dot) in notes:
            written = m + 12 if n == "T" else m
            st, al, octv = midi_to_xml(written)
            acc = ""
            if al != KEY_ALTERS.get(st, 0):
                acc = f"<accidental>{ {1: 'sharp', 0: 'natural', -1: 'flat'}[al] }</accidental>"
            alter = f"<alter>{al}</alter>" if al else ""
            lyr = f'<lyric number="1"><syllabic>single</syllabic><text>{SYL[syl % len(SYL)]}</text></lyric>' if n in "SB" else ""
            syl += 1
            xml.append(f"<note><pitch><step>{st}</step>{alter}<octave>{octv}</octave></pitch><duration>{dur}</duration><voice>1</voice><type>{typ}</type>{'<dot/>' if dot else ''}{acc}{lyr}</note>")
        xml.append("</measure>")
    xml.append("</part>")
xml.append("</score-partwise>")
open(out, "w", encoding="utf-8").write("".join(xml))
print("yazıldı", out)
