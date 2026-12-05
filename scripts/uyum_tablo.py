#!/usr/bin/env python3
"""docs/UYUM.md yardımcı aracı: kural satırının durumunu güncelle, özet tablosunu yeniden hesapla, tutarlılığı denetle.

Kullanım:
  python3 scripts/uyum_tablo.py guncelle <no> <durum> "<eklenecek kanıt>"
      (durum: ✓, "planlandı (G7 §7.1)", "Ekrem'e bağlı", "kalıcı sınır")
  python3 scripts/uyum_tablo.py ozet
  python3 scripts/uyum_tablo.py kontrol    (uyum_kontrol: surec çalıştırır; sorun varsa 1)
Durumlar (GOREV-7 B4): ✓ = somut kanıtla sağlanıyor; "Ekrem'e bağlı" = Ekrem'in yapacağı iş kanıtta yazılı;
"kalıcı sınır" = gerekçesi kanıtta yazılı. "kısmi", "✗" ve "açık" artık kullanılmaz.
GOREV-7 EK1 §4: "planlandı (Görev N §x)" = etkin bir görevin bir maddesi bunu ele alıyor (kalıcı sınır olamaz);
"Ekrem'e bağlı" satırında "Ekrem'in yapacağı: ..." ve "Tahmini süre: N dk|saat" yazılı, hepsi docs/EKREM-YAPILACAKLAR.md'de
en kısadan en uzuna sıralı.
Bir satır ✓'ye geçince kanıtın sonuna "Düzeltildi: <commit>" yazılır; özet "düzeltilen" sayısını bundan sayar.
"""
import os, re, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
P = os.path.join(KOK, "docs", "UYUM.md")
DURUMLAR = ["✓", "planlandı", "Ekrem'e bağlı", "kalıcı sınır"]
ESKI = {"kısmi", "✗", "açık"}
# "planlandı (G7 §7.1)", "planlandı (Görev 7 A2 / EK1 §1)": görev numarası ve en az bir madde göstergesi
PLANLANDI = re.compile(r"^planlandı \((?:G|Görev )(\d+) (\S[^)]*)\)$")
SURE = re.compile(r"(\d+(?:[.,]\d+)?)\s*(dk|dakika|saat)\b")


def sinif(durum):
    """Durum hücresinin sınıfı (özet sütunu): "planlandı (...)" → "planlandı"; tanınmayan → None."""
    if PLANLANDI.match(durum):
        return "planlandı"
    return durum if durum in DURUMLAR and durum != "planlandı" else None


def gecerli_durum(durum):
    return sinif(durum) is not None


def gorev_belgesi(n):
    return os.path.join(KOK, "docs", "GOREV.md" if int(n) == 1 else f"GOREV-{int(n)}.md")


def sure_dk(metin):
    """'Tahmini süre: 15 dk' / '2 saat' / '1,5 saat' → dakika; yoksa None."""
    m = re.search(r"Tahmini süre:\s*" + SURE.pattern, metin)
    if not m:
        return None
    v = float(m.group(1).replace(",", "."))
    return round(v * 60) if m.group(2) == "saat" else round(v)


def satirlar(s):
    """Envanter bölümündeki kural satırları: (satır sırası, grup, hücreler)."""
    out, grup = [], None
    for i, l in enumerate(s.split("\n")):
        if l.startswith("## "):
            m = re.match(r"## \d+\. (.+)", l)
            grup = m.group(1).strip() if m else None
        if grup and re.match(r"^\| \d+[a-z]? \|", l):
            out.append((i, grup, [c.strip() for c in l.strip().strip("|").split("|")]))
    return out


def guncelle(no, durum, kanit):
    if not gecerli_durum(durum):
        sys.exit("durum şunlardan biri olmalı: ✓, \"planlandı (G7 §7.1)\", Ekrem'e bağlı, kalıcı sınır")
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
        d[sinif(h[4]) or "diğer"] += 1
        if "Düzeltildi:" in h[5]:
            d["düzeltilen"] += 1
    t = {k: sum(g[k] for g in gruplar.values()) for k in DURUMLAR + ["diğer", "toplam", "düzeltilen"]}
    L = ["| Grup | Kural | ✓ | planlandı | Ekrem'e bağlı | kalıcı sınır | Denetimde düzeltilen |", "|---|---|---|---|---|---|---|"]
    for g, d in gruplar.items():
        L.append(f"| {g} | {d['toplam']} | " + " | ".join(str(d[k]) for k in DURUMLAR) + f" | {d['düzeltilen']} |")
    L.append(f"| **Toplam** | **{t['toplam']}** | " + " | ".join(f"**{t[k]}**" for k in DURUMLAR) + f" | **{t['düzeltilen']}** |")
    L.append("")
    L.append(f"Toplam {t['toplam']} kural: {t['✓']} ✓, {t['planlandı']} planlandı, {t[DURUMLAR[2]]} Ekrem'e bağlı, {t[DURUMLAR[3]]} kalıcı sınır. "
             f"Denetimde düzeltilen: {t['düzeltilen']}. Planlanan maddenin hangi görevde ele alındığı durum hücresinde; "
             "Ekrem'e bağlı satırların işi ve süresi kanıt sütununda ve docs/EKREM-YAPILACAKLAR.md'de.")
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
        if not gecerli_durum(h[4]):
            out.append(f"#{h[0]} durumu '{h[4]}': ✓, planlandı (G7 §x), Ekrem'e bağlı ya da kalıcı sınır olmalı (GOREV-7 EK1 §4)")
            continue
        if h[4] != "✓" and len(h[5]) < 40:
            out.append(f"#{h[0]} {h[4]}: kanıt sütununda ne beklendiği ya da gerekçe yazılı değil")
        if (m := PLANLANDI.match(h[4])) and not os.path.exists(gorev_belgesi(m.group(1))):
            out.append(f"#{h[0]} {h[4]}: G{m.group(1)} görev belgesi yok ({os.path.relpath(gorev_belgesi(m.group(1)), KOK)})")
        if h[4] == "Ekrem'e bağlı" and ("Ekrem'in yapacağı:" not in h[5] or sure_dk(h[5]) is None):
            out.append(f"#{h[0]} Ekrem'e bağlı: kanıtta \"Ekrem'in yapacağı: ...\" ve \"Tahmini süre: N dk\" yazılı olmalı (GOREV-7 EK1 §4.4)")
    # Belgenin hiçbir tablosunda eski durum hücresi kalmaz (düzeltme planı, görev ekleri dahil)
    for i, l in enumerate(s.split("\n"), 1):
        if l.startswith("|") and ESKI & {c.strip() for c in l.strip().strip("|").split("|")}:
            out.append(f"satır {i}: tabloda eski durum ('kısmi', '✗' ya da 'açık') kaldı: {l[:80]}")
    a = s.index("<!-- OZET-BAS -->") + len("<!-- OZET-BAS -->")
    if s[a:s.index("<!-- OZET-SON -->")].strip() != ozet_metni(s).strip():
        out.append("özet tablosu satırlarla tutarsız (python3 scripts/uyum_tablo.py ozet)")
    return out


def ekrem_listesi_sorunlari(uyum, liste):
    """docs/EKREM-YAPILACAKLAR.md: her Ekrem'e bağlı satır listede, süresi satırdakiyle aynı, sıra kısadan uzuna."""
    out, beklenen = [], {h[0]: sure_dk(h[5]) for _, _, h in satirlar(uyum) if h[4] == "Ekrem'e bağlı"}
    sira = []
    for l in liste.split("\n"):
        c = [x.strip() for x in l.strip().strip("|").split("|")] if l.startswith("|") else []
        if len(c) >= 4 and re.fullmatch(r"#\d+[a-z]?", c[1]):
            no, dk = c[1][1:], sure_dk("Tahmini süre: " + c[-1])
            sira.append((no, dk))
            if no not in beklenen:
                out.append(f"#{no} listede ama UYUM.md'de Ekrem'e bağlı değil")
            elif dk != beklenen[no]:
                out.append(f"#{no}: listedeki süre ({c[-1]}) UYUM.md satırındakiyle aynı değil")
    for no in beklenen:
        if no not in {n for n, _ in sira}:
            out.append(f"#{no} Ekrem'e bağlı ama docs/EKREM-YAPILACAKLAR.md'de yok")
    for (a, da), (b, db) in zip(sira, sira[1:]):
        if da is not None and db is not None and db < da:
            out.append(f"liste sırası: #{b} ({db} dk) #{a}'den ({da} dk) önce gelmeli (en kolaydan en zora)")
    return out


if __name__ == "__main__":
    if sys.argv[1] == "guncelle":
        guncelle(sys.argv[2], sys.argv[3], sys.argv[4] if len(sys.argv) > 4 else "")
    elif sys.argv[1] == "kontrol":
        u_ = open(P, encoding="utf-8").read()
        s_ = sorunlar(u_)
        ey = os.path.join(KOK, "docs", "EKREM-YAPILACAKLAR.md")
        s_ += ekrem_listesi_sorunlari(u_, open(ey, encoding="utf-8").read()) if os.path.exists(ey) else ["docs/EKREM-YAPILACAKLAR.md yok (GOREV-7 EK1 §4.4)"]
        print("\n".join(s_))
        sys.exit(1 if s_ else 0)
    else:
        ozet()
