#!/usr/bin/env python3
"""K-076 teşhis: eski motorun eşlikli/referans üstü kayıtlarda hangi aşamada düştüğü (aşama aşama tablo).

Girdi: külliyat kökü (dogruluk.json) + KONTROL_DOKUM dizini (<örnek>.json sonuç, <örnek>.tani.json). Çıktı: Markdown tablo
(stdout). Aşamalar: (1) eşlik puanı ≥ eşik → kayıt tümüyle "güvenilir değil"; (2) yer bulundu/bulunamadı/yanlış;
(3) nota durumu (yeşil/kırmızı/gri) ve hata yakalama. Gruplar: eşlik modu (yok/piyano/partiler/karisik) ya da refustu türü.
Kullanım: python3 scripts/kontrol_refustu_teshis.py KULLIYAT_KUME_DIZINI DOKUM_DIZINI [--esik 0.08]
"""
import argparse, collections, glob, json, os, statistics


def grup(d):
    r = d.get("refustu")
    if r:
        return f'refustu:{r.get("tur")}' + (":susar" if r.get("korist_susar") else "")
    e = d.get("eslik")
    return f'eslik:{e["mod"]}' if e else f'eksiz:{d["kosul"]}'


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("kume")
    ap.add_argument("dokum")
    ap.add_argument("--esik", type=float, default=0.08)
    a = ap.parse_args()
    G = collections.defaultdict(lambda: collections.Counter())
    P = collections.defaultdict(list)
    for f in sorted(glob.glob(os.path.join(a.kume, "*", "dogruluk.json"))):
        d = json.load(open(f))
        o = d["ornek"]
        sp, tp = os.path.join(a.dokum, o + ".json"), os.path.join(a.dokum, o + ".tani.json")
        if not os.path.exists(sp):
            continue
        s, t = json.load(open(sp)), (json.load(open(tp)) if os.path.exists(tp) else {})
        g = grup(d)
        c = G[g]
        c["kayit"] += 1
        ep = t.get("eslikPuani")
        if ep is not None:
            P[g].append(ep)
        c["guvenilmez"] += bool(s.get("eslikGuvenilmez"))
        y = s["yer"]
        if y["tur"] != "bulundu":
            c["bulamadi"] += 1
        elif d["yer"].get("var") and not (y["olcuBas"] <= d["yer"]["olcu_son"] and y["olcuSon"] >= d["yer"]["olcu_bas"]):
            c["yanlis_yer"] += 1
        durum = {n["i"]: n["durum"] for n in s["notalar"]}
        for n in d["notalar"]:
            c["nota"] += 1
            du = durum.get(n["nota_indeksi"])
            if du is None:
                c["nota_yok"] += 1
                continue
            c["d_" + du] += 1
            if n["hata"] and n["hata"]["tur"] in ("PERDE", "OKTAV"):
                c["hata"] += 1
                c["yakalanan"] += du == "HATALI"
            elif not n["hata"] and not n["etkilenen"]:
                c["temiz"] += 1
                c["haksiz"] += du == "HATALI"
    durumlar = sorted({k[2:] for c in G.values() for k in c if k.startswith("d_")})
    print("| Grup | Kayıt | Eşlik puanı medyan (≥ eşik oranı) | Tümüyle güvenilmez | Bulamadım | Yanlış yer | Nota sonuçsuz | "
          + " | ".join(durumlar) + " | Haksız | Yakalama |")
    print("|" + "---|" * (9 + len(durumlar)))
    pct = lambda x, y: f"%{100 * x / y:.1f}" if y else "—"
    for g in sorted(G):
        c, p = G[g], P[g]
        ep = f"{statistics.median(p):.3f} ({pct(sum(v >= a.esik for v in p), len(p))})" if p else "—"
        print(f"| {g} | {c['kayit']} | {ep} | {pct(c['guvenilmez'], c['kayit'])} | {pct(c['bulamadi'], c['kayit'])} | "
              f"{pct(c['yanlis_yer'], c['kayit'])} | {pct(c['nota_yok'], c['nota'])} | "
              + " | ".join(pct(c['d_' + k], c['nota']) for k in durumlar)
              + f" | {pct(c['haksiz'], c['temiz'])} | {pct(c['yakalanan'], c['hata'])} |")


if __name__ == "__main__":
    main()
