#!/usr/bin/env python3
"""Görev 3 EK §1.1: bütün gerçek ölçümleri tek dosyada topla, önceki en iyiyle karşılaştır.

Girdi: testdata-ozel/cikti/{form-okuma,ses-analiz,tempo-gercek,puan-gercek,hoparlor-gercek}.json
       (yerel testlerin çıktıları; yalnız sayılar ve dosya adları içerir).
Çıktı: docs/olcumler/son.json (repoya girer: yalnız sayılar ve dosya adları).
En iyi: docs/olcumler/en-iyi.json. Bir ölçüt en iyiden toleransın ötesinde kötüleşirse çıkış kodu 1 ve hangi
ölçütün gerilediği yazılır. --en-iyiyi-guncelle verilirse iyileşen ölçütler en-iyi.json'a yazılır.

Her ölçüt: {"deger", "hedef", "yon": "en_az"|"en_cok", "birim", "tolerans", "dod"}.
  yon "en_az": değer en az hedef olmalı (büyük iyi); "en_cok": değer en çok hedef olmalı (küçük iyi).
"""
import argparse, datetime, json, os, subprocess, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CIKTI = os.path.join(KOK, "testdata-ozel", "cikti")
OLCUM = os.path.join(KOK, "docs", "olcumler")


def oku(ad):
    p = os.path.join(CIKTI, ad)
    if not os.path.exists(p):
        return None
    with open(p, encoding="utf-8") as f:
        return json.load(f)


def olcut(deger, hedef, yon, birim, tolerans, dod, **ek):
    d = {"deger": deger, "hedef": hedef, "yon": yon, "birim": birim, "tolerans": tolerans, "dod": dod}
    d.update(ek)
    return d


def topla():
    o = {}
    f = oku("form-okuma.json")
    if f and f.get("toplam"):
        o["form_isaret"] = olcut(round(100.0 * f["dogru"] / f["toplam"], 1), 95, "en_az", "%", 0.0, "1",
                                 ayrinti=f"{f['dogru']}/{f['toplam']}, fazla {f['fazla']}")
        o["form_fazla"] = olcut(f["fazla"], 0, "en_cok", "işaret", 0, "1")
    s = oku("ses-analiz.json")
    if s:
        yol = {k["kayit"]: k["yolOrtusme"] for k in s["kayitlar"] if "yolOrtusme" in k}
        if yol:
            o["yol_ortusme_en_dusuk"] = olcut(round(100 * min(yol.values()), 1), 98, "en_az", "%", 0.5, "2",
                                              kayitlar={k: round(100 * v, 1) for k, v in yol.items()}, kayit_sayisi=len(yol),
                                              karar=None if len(yol) >= 10 else f"belirsiz: {len(yol)}/10 kayıtta doğru yol var")
        # DoD 6 (EK §2.2): J'entends kayıtlarında ardışık ölçüler arası > ×1,4 tempo sıçraması (KayitAnalizi.tempoSicramalari)
        js = {k["kayit"]: k["tempoSicrama"] for k in s["kayitlar"] if k.get("eser") == "jentends_le_moulin" and "tempoSicrama" in k}
        if js:
            o["jentends_tempo_sicrama"] = olcut(sum(js.values()), 0, "en_cok", "sıçrama", 0, "6", kayitlar=js)
            o["jentends_oktav_ikizi"] = olcut(sum(1 for k in s["kayitlar"] if k.get("eser") == "jentends_le_moulin" and k.get("ikizler")),
                                              1, "en_az", "kayıt", 0, "6",
                                              karar="soprano-tenor kaydında bir oktav aşağıda ses bulunamadı (PROGRESS Aktif iş)")
    p = oku("puan-gercek.json")
    if p:
        for k in p["kayitlar"]:
            ad = k["kayit"]
            deger = k.get("puanDogrulanmis", k["puan"])
            o[f"puan:{ad}"] = olcut(round(deger, 1), 95, "en_az", "puan", 1.0, "3",
                                    dogrulanmis="puanDogrulanmis" in k, nota=k.get("nota"))
        sn = p.get("siniflar", {})  # sınıf → [kırmızı, toplam, sarı/kırmızı]; PUANLAMA.md
        hata = [t for t in ("hata", "oktav") if t in sn]
        if hata:
            y = sum(sn[t][0] for t in hata); n = sum(sn[t][1] for t in hata)
            o["hata_yakalama"] = olcut(round(100.0 * y / max(1, n), 1), 99, "en_az", "%", 0.5, "4",
                                       siniflar={t: f"{sn[t][0]}/{sn[t][1]}" for t in hata})
        if "sınır" in sn:
            o["sinir_gosterim"] = olcut(round(100.0 * sn["sınır"][2] / max(1, sn["sınır"][1]), 1), 90, "en_az", "%", 1.0, "4a",
                                        n=sn["sınır"][1])
    t = oku("tempo-gercek.json")
    if t and "gruplar" in t:
        for g, ad in (("tek parti", "tek"), ("tutti/piyanolu", "tutti")):
            ist = t["gruplar"].get(g) or {}
            if not ist.get("n"):
                continue
            o[f"tempo_{ad}_medyan"] = olcut(round(ist["medyan"], 1), 60, "en_cok", "ms", 5.0, "5", ga=ist.get("medyanGA"), n=ist["n"],
                                            karar=ist.get("karar", {}).get("medyan"))
            o[f"tempo_{ad}_p95"] = olcut(round(ist["p95"], 1), 150, "en_cok", "ms", 10.0, "5", ga=ist.get("p95GA"), n=ist["n"],
                                         karar=ist.get("karar", {}).get("p95"))
            o[f"tempo_{ad}_kacirma"] = olcut(round(100 * ist["kacirma"], 2), 2, "en_cok", "%", 0.5, "5", n=ist["n"],
                                             karar="belirsiz: doğru veri yöntemi henüz güvenilir değil")
            for k in (f"tempo_{ad}_medyan", f"tempo_{ad}_p95"):
                o[k]["karar"] = "belirsiz: doğru veri yöntemi henüz güvenilir değil"
        az = [k for k in t["kayitlar"] if k.get("dogru", 0) < 150]
        o["tempo_az_dogru_veri"] = olcut(len(az), 0, "en_cok", "kayıt", 0, "5", kayitlar=[k["kayit"] for k in az])
    h = oku("hoparlor-gercek.json")
    if h and h.get("satirlar"):
        pv = [r for r in h["satirlar"] if not r.get("puanYok")]
        if pv:
            o["hoparlor_haksiz_en_kotu"] = olcut(round(100 * max(r["haksiz"] for r in pv), 1), 1, "en_cok", "%", 0.5, "7")
            o["hoparlor_kacirma_en_kotu"] = olcut(round(100 * max(r["yanlisDogru"] for r in pv), 1), 1, "en_cok", "%", 0.5, "7")
            o["hoparlor_kapsama_en_dusuk"] = olcut(round(100 * min(r["kapsama"] for r in pv), 1), 90, "en_az", "%", 1.0, "7")
            o["hoparlor_puan_farki_en_kotu"] = olcut(round(max(r["puanFarki"] for r in pv), 1), 5, "en_cok", "puan", 0.5, "7")
    return o


def tuttu(m):
    return m["deger"] >= m["hedef"] if m["yon"] == "en_az" else m["deger"] <= m["hedef"]


def daha_kotu(yeni, eski):
    if yeni["yon"] == "en_az":
        return yeni["deger"] < eski["deger"] - eski.get("tolerans", 0)
    return yeni["deger"] > eski["deger"] + eski.get("tolerans", 0)


def daha_iyi(yeni, eski):
    return yeni["deger"] > eski["deger"] if yeni["yon"] == "en_az" else yeni["deger"] < eski["deger"]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--en-iyiyi-guncelle", action="store_true")
    ap.add_argument("--etiket", default="")
    a = ap.parse_args()
    olcutler = topla()
    commit = subprocess.run(["git", "rev-parse", "--short", "HEAD"], capture_output=True, text=True, cwd=KOK).stdout.strip()
    son = {"tarih": datetime.date.today().isoformat(), "commit": commit, "etiket": a.etiket, "olcutler": olcutler}
    os.makedirs(OLCUM, exist_ok=True)
    with open(os.path.join(OLCUM, "son.json"), "w", encoding="utf-8") as f:
        json.dump(son, f, ensure_ascii=False, indent=1)
    p = os.path.join(OLCUM, "en-iyi.json")
    en_iyi = json.load(open(p, encoding="utf-8")) if os.path.exists(p) else {"olcutler": {}}
    gerileme = []
    # Gerekçesi yazılı kabul edilen gerilemeler: docs/olcumler/gerileme-kabul.json {"ölçüt": {"deger": ..., "neden": "..."}}
    kp = os.path.join(OLCUM, "gerileme-kabul.json")
    kabul = json.load(open(kp, encoding="utf-8")) if os.path.exists(kp) else {}
    for k, m in olcutler.items():
        e = en_iyi["olcutler"].get(k)
        if e is None:
            continue
        if k in kabul and kabul[k].get("deger") == m["deger"]:
            print(f"KABUL EDİLEN GERİLEME {k}: {e['deger']} → {m['deger']} ({kabul[k].get('neden')})")
            continue
        if daha_kotu(m, e):
            gerileme.append(f"{k}: {e['deger']} → {m['deger']} {m['birim']} (en iyi {e.get('commit', '?')})")
    for k, m in olcutler.items():
        d = "✓" if tuttu(m) else "✗"
        print(f"{d} {k}: {m['deger']} {m['birim']} (hedef {'≥' if m['yon'] == 'en_az' else '≤'} {m['hedef']})")
    if a.en_iyiyi_guncelle:
        for k, m in olcutler.items():
            e = en_iyi["olcutler"].get(k)
            if e is None or daha_iyi(m, e):
                en_iyi["olcutler"][k] = dict(m, commit=commit)
        with open(p, "w", encoding="utf-8") as f:
            json.dump(en_iyi, f, ensure_ascii=False, indent=1)
    if gerileme:
        print("GERİLEME:\n  " + "\n  ".join(gerileme))
        sys.exit(1)


if __name__ == "__main__":
    main()
