"""Ek görev 3 §2c: doğru nota genişletme taslağı.

    python3 scripts/dogru_taslak.py <eser PDF adı> <kısa ad> <ilk ölçü> <son ölçü>

Okunan notadan (testdata-ozel/cikti/skor/<eser>.json) ve kayıt ipuçlarından (testdata-ozel/cikti/ipuclari/<eser>.json)
doğru nota biçiminde bir taslak yazar: testdata-ozel/dogru/<kısa ad>.taslak.txt (git dışı). Kayıtta duyulmayan
notalar satır sonunda yorum olarak listelenir; bunlar PDF sayfasında gözle incelenir, karar doğru nota dosyasına
elle işlenir (OMR hatası → düzeltilir; kayıt farklı → not alınır). Taslak doğru nota sayılmaz.
"""
import json, os, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OZEL = os.path.join(KOK, "testdata-ozel")
AD = ["C", "C#", "D", "Eb", "E", "F", "F#", "G", "G#", "A", "Bb", "B"]
SURE = [(4.0, "1"), (3.0, "2."), (2.0, "2"), (1.5, "4."), (1.0, "4"), (0.75, "8."), (0.5, "8"), (0.375, "16."), (0.25, "16")]


def isim(m):
    return f"{AD[m % 12]}{m // 12 - 1}"


def parcala(q):
    """Çeyrek cinsinden süre → süre simgeleri (en büyükten; 1/16'ya yuvarlanır)."""
    q = round(q * 4) / 4
    out = []
    while q > 0.2:
        for v, s in SURE:
            if v <= q + 1e-6:
                out.append(s); q -= v
                break
        else:
            break
    return out


def main():
    eser, kisa, a, b = sys.argv[1], sys.argv[2], int(sys.argv[3]), int(sys.argv[4])
    s = json.load(open(os.path.join(OZEL, "cikti", "skor", f"{eser}.json")))
    ipy = os.path.join(OZEL, "cikti", "ipuclari", f"{eser}.json")
    ip = {p["id"]: p for p in json.load(open(ipy))["partiler"]} if os.path.exists(ipy) else {}
    k = s["tempo"] / 60.0  # sn → çeyrek
    olculer = s["olculer"]
    L = [f"# Taslak: {eser}, ölçü {a}–{b}. OMR + kayıt; gözle incelenmeden doğru nota sayılmaz.", f"olcu: {a}-{b}"]
    for p in s["partiler"]:
        if p["parti"] in ("Piyano",) or p["id"].startswith("omr-piano"):
            continue
        destek = {}
        for m, midi, d, o in ip.get(p["id"], {}).get("notalar", []):
            destek.setdefault(m, []).append((midi, d, o))
        olcu_metin, notlar = [], []
        for mi in range(a, b + 1):
            ol = olculer[mi - 1]
            bas, son = ol["bas"], ol["son"]
            ns = sorted([n for n in p["notalar"] if n[3] == mi], key=lambda n: n[1])
            tok, t = [], bas
            for n in ns:
                if n[1] - t > 0.05:
                    tok += [f"r/{x}" for x in parcala((n[1] - t) * k)]
                if n[1] < t - 0.05:  # akor: aynı anda başlayan ikinci nota (doğru notada üst ses yazılır)
                    continue
                sim = parcala(n[2] * k) or ["8"]
                tok.append(f"{isim(n[0])}/{sim[0]}")
                tok += [f"{isim(n[0])}/{x}" for x in sim[1:]]
                t = n[1] + n[2]
            if son - t > 0.05:
                tok += [f"r/{x}" for x in parcala((son - t) * k)]
            olcu_metin.append(" ".join(tok) or "r/1")
            for i, (midi, d, o) in enumerate(destek.get(mi, [])):
                if d is not None and d < 0.3:
                    notlar.append(f"{mi}.{i + 1} {isim(midi)}" + (f"→{isim(o)}" if o else ""))
        ad = p["ad"].split(" ·")[0]
        L.append(f"{ad}: " + " | ".join(olcu_metin))
        if notlar:
            L.append(f"# {ad} kayıtta duyulmayan: " + ", ".join(notlar))
    yol = os.path.join(OZEL, "dogru", f"{kisa}.taslak.txt")
    open(yol, "w").write("\n".join(L) + "\n")
    print(yol)


if __name__ == "__main__":
    main()
