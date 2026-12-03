#!/usr/bin/env python3
"""docs/UYUM.md yardımcı aracı: kural satırının durumunu güncelle, özet tablosunu yeniden hesapla, tutarlılığı denetle.

Kullanım:
  python3 scripts/uyum_tablo.py guncelle <no> <durum> "<eklenecek kanıt>"   (durum: ✓, "Ekrem'e bağlı", "kalıcı sınır")
  python3 scripts/uyum_tablo.py ozet
  python3 scripts/uyum_tablo.py kontrol    (uyum_kontrol: surec çalıştırır; sorun varsa 1)
Durumlar (GOREV-7 B4): ✓ = somut kanıtla sağlanıyor; "Ekrem'e bağlı" = Ekrem'in yapacağı iş kanıtta yazılı;
"kalıcı sınır" = gerekçesi kanıtta yazılı. "kısmi", "✗" ve "açık" artık kullanılmaz.
Bir satır ✓'ye geçince kanıtın sonuna "Düzeltildi: <commit>" yazılır; özet "düzeltilen" sayısını bundan sayar.
"""
import os, re, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
P = os.path.join(KOK, "docs", "UYUM.md")
DURUMLAR = ["✓", "Ekrem'e bağlı", "kalıcı sınır"]
ESKI = {"kısmi", "✗", "açık"}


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
    if durum not in DURUMLAR:
        sys.exit(f"durum şunlardan biri olmalı: {', '.join(DURUMLAR)}")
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


def ozet_metni(s):
    gruplar = {}
    for _, g, h in satirlar(s):
        d = gruplar.setdefault(g, {k: 0 for k in DURUMLAR + ["diğer", "toplam", "düzeltilen"]})
        d["toplam"] += 1
        d[h[4] if h[4] in DURUMLAR else "diğer"] += 1
        if "Düzeltildi:" in h[5]:
            d["düzeltilen"] += 1
    t = {k: sum(g[k] for g in gruplar.values()) for k in DURUMLAR + ["diğer", "toplam", "düzeltilen"]}
    L = ["| Grup | Kural | ✓ | Ekrem'e bağlı | kalıcı sınır | Denetimde düzeltilen |", "|---|---|---|---|---|---|"]
    for g, d in gruplar.items():
        L.append(f"| {g} | {d['toplam']} | {d['✓']} | {d[DURUMLAR[1]]} | {d[DURUMLAR[2]]} | {d['düzeltilen']} |")
    L.append(f"| **Toplam** | **{t['toplam']}** | **{t['✓']}** | **{t[DURUMLAR[1]]}** | **{t[DURUMLAR[2]]}** | **{t['düzeltilen']}** |")
    L.append("")
    L.append(f"Toplam {t['toplam']} kural: {t['✓']} ✓, {t[DURUMLAR[1]]} Ekrem'e bağlı, {t[DURUMLAR[2]]} kalıcı sınır. "
             f"Denetimde düzeltilen: {t['düzeltilen']}. Ekrem'e bağlı ve kalıcı sınır satırlarının ne beklediği kanıt sütununda.")
    return "\n".join(L)


def ozet():
    s = open(P, encoding="utf-8").read()
    a = s.index("<!-- OZET-BAS -->") + len("<!-- OZET-BAS -->")
    b = s.index("<!-- OZET-SON -->")
    metin = ozet_metni(s)
    s = s[:a] + "\n" + metin + "\n" + s[b:]
    open(P, "w", encoding="utf-8").write(s)
    print(metin)


def sorunlar(s):
    out = []
    for _, _, h in satirlar(s):
        if h[4] not in DURUMLAR:
            out.append(f"#{h[0]} durumu '{h[4]}': ✓, Ekrem'e bağlı ya da kalıcı sınır olmalı (GOREV-7 B4)")
        elif h[4] != "✓" and len(h[5]) < 40:
            out.append(f"#{h[0]} {h[4]}: kanıt sütununda ne beklendiği ya da gerekçe yazılı değil")
    # Belgenin hiçbir tablosunda eski durum hücresi kalmaz (düzeltme planı, görev ekleri dahil)
    for i, l in enumerate(s.split("\n"), 1):
        if l.startswith("|") and ESKI & {c.strip() for c in l.strip().strip("|").split("|")}:
            out.append(f"satır {i}: tabloda eski durum ('kısmi', '✗' ya da 'açık') kaldı: {l[:80]}")
    a = s.index("<!-- OZET-BAS -->") + len("<!-- OZET-BAS -->")
    if s[a:s.index("<!-- OZET-SON -->")].strip() != ozet_metni(s).strip():
        out.append("özet tablosu satırlarla tutarsız (python3 scripts/uyum_tablo.py ozet)")
    return out


if __name__ == "__main__":
    if sys.argv[1] == "guncelle":
        guncelle(sys.argv[2], sys.argv[3], sys.argv[4] if len(sys.argv) > 4 else "")
    elif sys.argv[1] == "kontrol":
        s_ = sorunlar(open(P, encoding="utf-8").read())
        print("\n".join(s_))
        sys.exit(1 if s_ else 0)
    else:
        ozet()
