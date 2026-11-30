"""OMR motorlarının çıktısını (MusicXML / MXL) bilinen doğru notayla karşılaştırır.

Ölçüt, uygulamanın kendi testleriyle aynıdır (OmrModelTest): her doğru ses hattı için okunan ses hatları
arasından perde dizisi en çok benzeyen seçilir; benzerlik = 2·LCS / (|a|+|b|). Sonuç: hat başına benzerlik
ve ortalama. Kullanım: python omr_karsilastir.py <dogru.musicxml> <okunan.(musicxml|mxl)> [ad]
"""
import json, sys, zipfile
import xml.etree.ElementTree as ET

STEP = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}

def load(path):
    if path.endswith(".mxl") or zipfile.is_zipfile(path):
        z = zipfile.ZipFile(path)
        name = None
        try:
            c = ET.fromstring(z.read("META-INF/container.xml"))
            name = c.find(".//{*}rootfile").get("full-path")
        except Exception:
            name = next(n for n in z.namelist() if n.endswith(".xml") and not n.startswith("META-INF"))
        return ET.fromstring(z.read(name))
    return ET.parse(path).getroot()

def lines(root):
    """Parti + ses başına (çalan) MIDI dizileri. Akorlarda en üst nota alınır; bağlı notalar tek sayılır."""
    out = {}
    for pi, part in enumerate(root.findall("part")):
        transpose = 0
        seqs = {}
        for m in part.findall("measure"):
            for el in m:
                if el.tag == "attributes":
                    tr = el.find("transpose")
                    if tr is not None:
                        transpose = int(tr.findtext("chromatic", "0")) + 12 * int(tr.findtext("octave-change", "0"))
                if el.tag != "note" or el.find("grace") is not None or el.find("rest") is not None:
                    continue
                p = el.find("pitch")
                if p is None:
                    continue
                midi = (int(p.findtext("octave")) + 1) * 12 + STEP[p.findtext("step").strip()] + int(float(p.findtext("alter", "0") or 0)) + transpose
                ties = [t.get("type") for t in el.findall("tie")]
                v = (el.findtext("voice") or "1").strip()
                s = seqs.setdefault(v, [])
                if el.find("chord") is not None:
                    if s and midi > s[-1]:
                        s[-1] = midi
                    continue
                if "stop" in ties and s and s[-1] == midi:
                    continue
                s.append(midi)
        for v, s in seqs.items():
            if s:
                out[f"P{pi + 1}/v{v}"] = s
    return out

def lcs(a, b):
    prev = [0] * (len(b) + 1)
    for x in a:
        cur = [0]
        for j, y in enumerate(b):
            cur.append(prev[j] + 1 if x == y else max(prev[j + 1], cur[-1]))
        prev = cur
    return prev[-1]

def sim(a, b):
    return 2.0 * lcs(a, b) / max(1, len(a) + len(b))

def compare(truth_path, got_path):
    t = lines(load(truth_path))
    g = lines(load(got_path))
    res = {}
    for k, seq in t.items():
        best = max((sim(seq, s), name) for name, s in g.items()) if g else (0.0, None)
        res[k] = round(best[0], 3)
    return res

if __name__ == "__main__":
    truth, got = sys.argv[1], sys.argv[2]
    name = sys.argv[3] if len(sys.argv) > 3 else got
    try:
        r = compare(truth, got)
        mean = round(sum(r.values()) / max(1, len(r)), 3)
    except Exception as e:  # okunamayan çıktı = 0
        r, mean = {"hata": str(e)[:200]}, 0.0
    print(json.dumps({"ad": name, "ortalama": mean, "hatlar": r}, ensure_ascii=False))
