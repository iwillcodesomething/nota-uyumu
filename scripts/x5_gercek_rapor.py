#!/usr/bin/env python3
"""X5.1 (K-050): gerçek kayıtlarda hızlı pasaj işaretleme ve süre dilimi raporu (teşhis, ölçüt değil).

Girdi: GercekPuanTest'in nota düzeyi dökümü <cikti>/x5-gercek-notalar[-x5urun].json (GERCEK_SES=1 koşusunun yan çıktısı;
X5_URUN=1 ürün zinciri, X5_GERCEK=1 hızlı notaya tek nota hata ekleme). Nota süresi = kaydın eser zamanındaki süre (ÖMR
notası, kayda hizalanmış tempo). Ölçütler yalnız hakemce doğrulanmış (UYUYOR) ve ölçüsü kayda oturmuş notalarda.

Rapor (ekrana ve <girdi>-rapor.json):
  - hızlı pasajlar: art arda en az 2 notası < 250 ms olan yerler (kayıt, ölçü, nota sayısı, en kısa süre)
  - süre dilimleri < 100, 100–150, 150–250, > 250 ms: haksız ceza (değerlendirilen doğrulanmış notada kırmızı),
    değerlendirilemeyen, hata yakalama (kaynak başına: ana = birime ≥ 250 ms, kisa_birim = kısa birime, x5_tek = tek hızlı
    notaya) ve hata eklenen notada değerlendirilemeyen
  - zincirleme: hızlı notanın ±3 komşusunda haksız ceza − genel haksız ceza (puan); x5_tek denemesinde hatalı hızlı notanın
    komşularında kırmızı (hatasız ölçümde kırmızı olmayanlardan)

Kullanım:
  python3 scripts/x5_gercek_rapor.py [--girdi testdata-ozel/cikti-v41/x5-gercek-notalar-x5urun.json]
"""
import argparse, json, os

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DILIMLER = ["<100", "100-150", "150-250", ">250"]
HIZLI = 0.25


def dilim(s):
    return "<100" if s < 0.1 else "100-150" if s < 0.15 else "150-250" if s < 0.25 else ">250"


def oran(k, n):
    return None if n == 0 else round(100.0 * k / n, 2)


def yuzde(v):
    return "-" if v is None else f"%{v:.1f}"


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--girdi", default=None)
    g = a.parse_args()
    girdi = g.girdi
    if girdi is None:
        for ad in ("x5-gercek-notalar-x5urun.json", "x5-gercek-notalar.json"):
            for d in ("cikti-v41", "cikti"):
                y = os.path.join(KOK, "testdata-ozel", d, ad)
                if os.path.exists(y) and girdi is None:
                    girdi = y
    if not girdi or not os.path.exists(girdi):
        raise SystemExit("girdi yok: önce GERCEK_SES=1 ile GercekPuanTest (x5-gercek-notalar*.json)")
    veri = json.load(open(girdi, encoding="utf-8"))
    say = {}

    def ekle(anahtar, b):
        s = say.setdefault(anahtar, [0, 0])
        s[1] += 1
        s[0] += 1 if b else 0

    pasajlar = []
    kayit_ozet = []
    for k in veri["kayitlar"]:
        ns = k["notalar"]
        gecerli = [n for n in ns if n["dogrulanmis"] and not n["hizalama_guvensiz"]]
        # hızlı pasajlar
        i = 0
        while i < len(ns):
            if ns[i]["sure"] < HIZLI:
                j = i
                while j + 1 < len(ns) and ns[j + 1]["sure"] < HIZLI and ns[j + 1]["t"] - (ns[j]["t"] + ns[j]["sure"]) < 0.1:
                    j += 1
                if j > i:
                    pasajlar.append({"kayit": k["kayit"], "olcu": f"{ns[i]['olcu']}–{ns[j]['olcu']}", "t": round(ns[i]["t"], 2),
                                     "nota": j - i + 1, "en_kisa_ms": round(1000 * min(n["sure"] for n in ns[i:j + 1]))})
                i = j + 1
            else:
                i += 1
        hizli_idx = [i for i, n in enumerate(ns) if n["sure"] < HIZLI]
        komsu = {j for i in hizli_idx for j in range(i - 3, i + 4) if j != i and 0 <= j < len(ns)}
        for i, n in enumerate(ns):
            if not (n["dogrulanmis"] and not n["hizalama_guvensiz"]):
                continue
            d = dilim(n["sure"])
            hy = "hizli" if n["sure"] < HIZLI else "yavas"
            for e in (d, hy, "genel", f"{k['kayit']}|{hy}"):
                ekle(f"deg_yok|{e}", not n["degerlendirildi"])
                if n["degerlendirildi"]:
                    ekle(f"haksiz|{e}", n["dogruluk"] < 0.5)
            if n["degerlendirildi"]:
                if i in komsu:
                    ekle("zincir|komsu_tum", n["dogruluk"] < 0.5)
                    if n["sure"] >= HIZLI:
                        ekle("zincir|komsu_yavas", n["dogruluk"] < 0.5)
                elif n["sure"] >= HIZLI:
                    ekle("zincir|uzak_yavas", n["dogruluk"] < 0.5)
        for h in k["hatalar"]:
            d = dilim(h["sure"])
            for e in (d, "hizli" if h["sure"] < HIZLI else "yavas", "genel"):
                ekle(f"hata_deg_yok|{h['kaynak']}|{e}", not h["degerlendirildi"])
                if h["degerlendirildi"]:
                    ekle(f"yakalama|{h['kaynak']}|{e}", h["kirmizi"])
            if h["kaynak"] == "x5_tek":
                s = say.setdefault("zincir2|x5_tek_komsu", [0, 0])
                s[0] += h.get("komsu_kirmizi", 0)
                s[1] += h.get("komsu_n", 0)
        kayit_ozet.append({"kayit": k["kayit"], "parti": k["parti"], "olcer": k.get("olcer"), "nota": len(ns), "dogrulanmis": len(gecerli),
                           "hizli": len(hizli_idx), "hizli_dogrulanmis": sum(1 for n in gecerli if n["sure"] < HIZLI)})

    def o(anahtar):
        s = say.get(anahtar, [0, 0])
        return {"oran": oran(*s), "n": s[1]}
    kaynaklar = sorted({h["kaynak"] for k in veri["kayitlar"] for h in k["hatalar"]})
    dil = {}
    for d in DILIMLER + ["hizli", "yavas", "genel"]:
        dil[d] = {"haksiz_ceza": o(f"haksiz|{d}"), "degerlendirilemeyen": o(f"deg_yok|{d}"),
                  "yakalama": {kk: {"yakalama": o(f"yakalama|{kk}|{d}"), "degerlendirilemeyen": o(f"hata_deg_yok|{kk}|{d}")} for kk in kaynaklar}}
    genel = o("haksiz|genel")["oran"]
    zinc = {k: dict(o(f"zincir|{k}"), genelden_fark_puan=(None if o(f"zincir|{k}")["oran"] is None or genel is None else round(o(f"zincir|{k}")["oran"] - genel, 2)))
            for k in ("komsu_tum", "komsu_yavas", "uzak_yavas")}
    zinc["x5_tek_komsu_kirmizi"] = o("zincir2|x5_tek_komsu")
    zinc["genel_haksiz"] = genel
    rapor = {"girdi": os.path.relpath(girdi, KOK) if girdi.startswith(KOK) else girdi, "olcut_degil": "X5.1 teşhis",
             "kayitlar": kayit_ozet, "dilimler": dil, "zincirleme": zinc, "hizli_pasajlar": pasajlar,
             "kayit_dilimleri": {k["kayit"]: {hy: {"haksiz": o(f"haksiz|{k['kayit']}|{hy}"), "deg_yok": o(f"deg_yok|{k['kayit']}|{hy}")} for hy in ("hizli", "yavas")} for k in veri["kayitlar"]}}
    cikti = girdi[:-5] + "-rapor.json"
    json.dump(rapor, open(cikti, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"X5 gerçek kayıt raporu ({len(veri['kayitlar'])} kayıt; ölçer {', '.join(sorted({str(k.get('olcer')) for k in veri['kayitlar']}))})")
    for k in kayit_ozet:
        print(f"  {k['kayit']}: {k['nota']} nota, doğrulanmış {k['dogrulanmis']}, hızlı (< 250 ms) {k['hizli']} (doğrulanmış {k['hizli_dogrulanmis']})")
    for d in DILIMLER + ["hizli", "yavas", "genel"]:
        x = dil[d]
        yk = "; ".join(f"{kk} yakalama {yuzde(v['yakalama']['oran'])} (n={v['yakalama']['n']}, değ.yok {yuzde(v['degerlendirilemeyen']['oran'])})" for kk, v in x["yakalama"].items())
        print(f"  {d:8s} haksız {yuzde(x['haksiz_ceza']['oran'])} (n={x['haksiz_ceza']['n']}, değ.yok {yuzde(x['degerlendirilemeyen']['oran'])})  {yk}")
    print(f"  zincirleme: komşu tüm {yuzde(zinc['komsu_tum']['oran'])} (n={zinc['komsu_tum']['n']}), komşu yavaş {yuzde(zinc['komsu_yavas']['oran'])}, "
          f"uzak yavaş {yuzde(zinc['uzak_yavas']['oran'])}, genel {yuzde(genel)}; tek nota hatası komşusunda kırmızı "
          f"{yuzde(zinc['x5_tek_komsu_kirmizi']['oran'])} (n={zinc['x5_tek_komsu_kirmizi']['n']})")
    print(f"  hızlı pasaj: {len(pasajlar)} yer; ilk 10: " + ", ".join(f"{p['kayit'][:14]} ö.{p['olcu']} {p['nota']} nota ≥{p['en_kisa_ms']} ms" for p in pasajlar[:10]))
    print(f"yazıldı: {cikti}")


if __name__ == "__main__":
    main()
