#!/usr/bin/env python3
"""docs/UYUM.md yardımcı aracı: kural satırının durumunu güncelle ve özet tablosunu yeniden hesapla.

Kullanım:
  python3 scripts/uyum_tablo.py guncelle <no> <durum> "<eklenecek kanıt>"   (durum: ✓ ✗ kısmi açık)
  python3 scripts/uyum_tablo.py ozet
Bir satır ✗/kısmi'den ✓'ye geçince kanıtın sonuna "Düzeltildi: <commit>" yazılır; özet "düzeltilen" sayısını bundan sayar.
"""
import os, re, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
P = os.path.join(KOK, "docs", "UYUM.md")
DURUMLAR = ["✓", "kısmi", "✗", "açık"]


def satirlar(s):
    """Envanter bölümündeki kural satırları: (satır sırası, grup, hücreler)."""
    out, grup = [], None
    for i, l in enumerate(s.split("\n")):
        if l.startswith("## "):
            m = re.match(r"## \d+\. (.+)", l)
            grup = m.group(1).strip() if m else None
        if grup and re.match(r"^\| \d+ \|", l):
            out.append((i, grup, [c.strip() for c in l.strip().strip("|").split("|")]))
    return out


def guncelle(no, durum, kanit):
    s = open(P, encoding="utf-8").read()
    ls = s.split("\n")
    for i, _, h in satirlar(s):
        if h[0] == str(no):
            eski = h[4]
            h[4] = durum
            if kanit:
                h[5] = (h[5] + " " + kanit).strip()
            ls[i] = "| " + " | ".join(h) + " |"
            open(P, "w", encoding="utf-8").write("\n".join(ls))
            print(f"#{no}: {eski} → {durum}")
            return
    sys.exit(f"#{no} bulunamadı")


def ozet():
    s = open(P, encoding="utf-8").read()
    gruplar = {}
    for _, g, h in satirlar(s):
        d = gruplar.setdefault(g, {k: 0 for k in DURUMLAR + ["toplam", "düzeltilen"]})
        d["toplam"] += 1
        d[h[4] if h[4] in DURUMLAR else "kısmi"] += 1
        if "Düzeltildi:" in h[5]:
            d["düzeltilen"] += 1
    t = {k: sum(g[k] for g in gruplar.values()) for k in DURUMLAR + ["toplam", "düzeltilen"]}
    L = ["| Grup | Kural | ✓ | kısmi | ✗ | açık | Denetimde düzeltilen |", "|---|---|---|---|---|---|---|"]
    for g, d in gruplar.items():
        L.append(f"| {g} | {d['toplam']} | {d['✓']} | {d['kısmi']} | {d['✗']} | {d['açık']} | {d['düzeltilen']} |")
    L.append(f"| **Toplam** | **{t['toplam']}** | **{t['✓']}** | **{t['kısmi']}** | **{t['✗']}** | **{t['açık']}** | **{t['düzeltilen']}** |")
    L.append("")
    L.append(f"Toplam {t['toplam']} kural: {t['✓']} ✓, {t['kısmi']} kısmi, {t['✗']} ✗, {t['açık']} açık. Denetimde düzeltilen: {t['düzeltilen']}. "
             "Açık ve ✗ satırların planı belgenin sonunda.")
    a = s.index("<!-- OZET-BAS -->") + len("<!-- OZET-BAS -->")
    b = s.index("<!-- OZET-SON -->")
    s = s[:a] + "\n" + "\n".join(L) + "\n" + s[b:]
    open(P, "w", encoding="utf-8").write(s)
    print("\n".join(L))


if __name__ == "__main__":
    if sys.argv[1] == "guncelle":
        guncelle(sys.argv[2], sys.argv[3], sys.argv[4] if len(sys.argv) > 4 else "")
    else:
        ozet()
