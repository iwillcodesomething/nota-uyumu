"""v4.3 (GOREV-7 §7.1, §7.2) ölçüm puanlaması; ön-kayıt docs/olcumler/v43-onkayit.md.

    python3 scripts/v43_olc.py <döküm.json> [--kume dev|test] [--taban <T0 dökümü>] [--json çıktı]
    python3 scripts/v43_olc.py --gercek <gerçek döküm.json>

Döküm: NotaOkumaKulliyatTest çıktısı (kulliyat/sonuc/<küme>/v43/<tempo>-<söz>-<yarı>.json). Doğru: parçanın bilgi.json
(tempolar, yorum) ve nota.json (söz). Repoya yalnız sayılar girer.

Tempo (M-T): doğru = aynı türde okunan işaret ±1 ölçüde, sayılıda bpm farkı ≤ %2; yanlış = değeri yanlış + karşılıksız
okunan; değerlendirilemedi = okunamayan parça ya da okunan eserde olmayan ölçü. Söz (M-S): scripts/soz_olcum.py ile
aynı tanım (perde LCS, ölçü ±1; hece sırası metin benzerliğiyle).
"""
import argparse, difflib, json, os, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OZEL = os.path.join(KOK, "testdata-ozel")
sys.path.insert(0, os.path.join(KOK, "scripts"))
from bag_olcum import hizala  # noqa: E402

YAVAS = ("rit", "rall", "riten", "allarg")


def gold_tempo(bilgi):
    g = [{"tur": "SAYILI", "olcu": t["olcu"], "bpm": t["bpm"]} for t in bilgi.get("tempolar", [])]
    for y in bilgi.get("yorum", []):
        m = y["metin"].lower()
        if m.startswith(YAVAS):
            g.append({"tur": "YAVASLAMA", "olcu": y["olcu"], "bpm": None})
        elif "a tempo" in m:
            g.append({"tur": "DONUS", "olcu": y["olcu"], "bpm": None})
    return g


def uyumlu(g, r):
    return g["tur"] == r["tur"] or (g["tur"] == "SAYILI" and r["tur"] == "SOZLU")


def tempo_puanla(gold, okunan, olcu_sayisi):
    s = {"isaret": 0, "degerlendirilemedi": 0, "dogru": 0, "yanlis_deger": 0, "uydurma": 0, "kacan": 0}
    kullanildi = set()
    for g in sorted(gold, key=lambda x: x["olcu"]):
        s["isaret"] += 1
        if olcu_sayisi is None or g["olcu"] > olcu_sayisi:
            s["degerlendirilemedi"] += 1
            continue
        aday = [(abs(r["olcu"] - g["olcu"]), j) for j, r in enumerate(okunan) if j not in kullanildi and uyumlu(g, r) and abs(r["olcu"] - g["olcu"]) <= 1]
        if not aday:
            s["kacan"] += 1
            continue
        j = min(aday)[1]
        kullanildi.add(j)
        r = okunan[j]
        if g["tur"] != "SAYILI" or (r["bpm"] is not None and abs(r["bpm"] / g["bpm"] - 1) <= 0.02):
            s["dogru"] += 1
        else:
            s["yanlis_deger"] += 1
    if olcu_sayisi is not None:
        s["uydurma"] += sum(1 for j in range(len(okunan)) if j not in kullanildi)
    return s


def olcu_tempo(gold_tempolar, olculer, tempo_bpm):
    """Eski omr_tempo_isareti: işaret ölçüsünde okunan ölçü temposu ±%10."""
    d = n = 0
    for t in gold_tempolar:
        n += 1
        i = t["olcu"] - 1
        if olculer is None or i >= len(olculer):
            continue
        q, a, b = olculer[i]
        bpm = q * 60 / (b - a) if q > 0 and b > a else tempo_bpm
        d += abs(bpm / t["bpm"] - 1) <= 0.10
    return d, n


def norm(s):
    return (s or "").strip("-").lower().replace("i̇", "i")


def soz_puanla(dogru_hatlar, okunan_hatlar):
    s = {k: 0 for k in ("nota", "hece", "hece_dogru", "hece_metin_tam", "melizma", "melizma_dogru", "hizasiz")}
    for dogru in dogru_hatlar:  # [(ölçü, midi, hece | "_")]
        en = None
        for h in okunan_hatlar:
            ok = [tuple(x) for x in h["notalar"]]
            es = hizala([(m, x) for m, x, _ in dogru], [(m, x) for m, x, _ in ok])
            if en is None or len(es) > len(en[1]):
                en = (ok, es)
        if en is None:
            s["nota"] += len(dogru); s["hizasiz"] += len(dogru)
            continue
        ok, es = en
        eslesme = dict(es)
        ters = {j: i for i, j in es}
        T = [i for i, x in enumerate(dogru) if x[2] != "_"]
        O = [j for j in range(len(ok)) if ok[j][2] is not None and j in ters]
        benz = lambda i, j: difflib.SequenceMatcher(None, norm(ok[j][2]), norm(dogru[i][2])).ratio()
        n, k = len(T), len(O)
        d = [[0.0] * (k + 1) for _ in range(n + 1)]
        for a in range(n - 1, -1, -1):
            for b in range(k - 1, -1, -1):
                d[a][b] = max(d[a + 1][b], d[a][b + 1], d[a + 1][b + 1] + 0.5 + benz(T[a], O[b]))
        hece_es = {}
        a = b = 0
        while a < n and b < k:
            if abs(d[a][b] - (d[a + 1][b + 1] + 0.5 + benz(T[a], O[b]))) < 1e-9:
                hece_es[T[a]] = O[b]; a += 1; b += 1
            elif d[a][b] == d[a + 1][b]:
                a += 1
            else:
                b += 1
        for i, (m, midi, hece) in enumerate(dogru):
            s["nota"] += 1
            j = eslesme.get(i)
            if j is None:
                s["hizasiz"] += 1
                continue
            okunan = ok[j][2]
            if hece == "_":
                s["melizma"] += 1
                s["melizma_dogru"] += okunan is None
            else:
                s["hece"] += 1
                if hece_es.get(i) is not None and ters.get(hece_es[i]) == i:
                    s["hece_dogru"] += 1
                s["hece_metin_tam"] += okunan is not None and norm(okunan) == norm(hece)
    return s


def dogru_soz(nota):
    out = []
    for p in nota["partiler"]:
        if p.get("parti") == "Piyano":
            continue
        ns = p["notalar"]
        if not any(len(x) > 5 and x[5] for x in ns):
            continue
        out.append([(x[3], x[0], (x[5] if len(x) > 5 and x[5] else "_")) for x in ns])
    return out


def yuzde(a, b):
    return round(100.0 * a / b, 2) if b else None


def puanla(dokum, kume, dizin=None):
    dizin = dizin or os.path.join(OZEL, "kulliyat", kume)
    tt = {"isaret": 0, "degerlendirilemedi": 0, "dogru": 0, "yanlis_deger": 0, "uydurma": 0, "kacan": 0}
    ot = [0, 0]
    st = None
    parcalar = {}
    for p in dokum["parcalar"]:
        ad = p["parca"]
        bilgi = json.load(open(os.path.join(dizin, ad, "bilgi.json"), encoding="utf-8"))
        nota = json.load(open(os.path.join(dizin, ad, "nota.json"), encoding="utf-8"))
        hata = "hata" in p
        ts = tempo_puanla(gold_tempo(bilgi), [] if hata else p["tempolar"], None if hata else len(p["olculer"]))
        for k in tt:
            tt[k] += ts[k]
        d, n = olcu_tempo(bilgi.get("tempolar", []), None if hata else p["olculer"], None if hata else p["tempo_bpm"])
        ot[0] += d; ot[1] += n
        kayit = {"tempo": ts, "nota_ozet": p.get("nota_ozet")}
        if dokum.get("soz") not in (None, "yok"):
            ds = dogru_soz(nota)
            ss = soz_puanla(ds, [] if hata else p["hatlar"])
            st = dict(ss) if st is None else {k: st[k] + ss[k] for k in st}
            kayit["soz"] = ss
        parcalar[ad] = kayit
    deg = tt["isaret"] - tt["degerlendirilemedi"]
    ozet = {
        "tempo": {"okuma": yuzde(tt["dogru"], deg), "yanlis": yuzde(tt["yanlis_deger"] + tt["uydurma"], deg),
                  "degerlendirilemedi_orani": yuzde(tt["degerlendirilemedi"], tt["isaret"]), "n": tt["isaret"], **tt,
                  "eski_olcu_tempo_10": yuzde(ot[0], ot[1])},
        "parca": len(dokum["parcalar"]), "okunamayan_parca": sum("hata" in p for p in dokum["parcalar"]),
    }
    # K-097: KulliyatOmrTest nota akışı ölçütleri (dökümde parça başına "omr" varsa; okunamayan parça benzerlik 0)
    if any("omr" in p for p in dokum["parcalar"]):
        sat = [p.get("omr") for p in dokum["parcalar"]]
        n = len(sat)
        ok = [o for o in sat if o]
        bt = sum(o["bag_toplam"] for o in ok); bg = sum(o["bag_gercek"] for o in ok)
        formlu = [o for o in ok if o["formlu"]]
        ozet["omr"] = {"nota_dogrulugu": round(100.0 * sum(o["benzerlik"] for o in ok) / n, 3) if n else None,
                       "parti_esleme": yuzde(sum(o["parti"] for o in ok), n), "piyano_ayrimi": yuzde(sum(o["piyano"] for o in ok), n),
                       "form": yuzde(sum(o["form"] for o in ok), n), "form_formlu": yuzde(sum(o["form"] for o in formlu), len(formlu)),
                       "bag_ayni": yuzde(sum(o["bag_ayni"] for o in ok), bt), "bag_bulma": yuzde(sum(o["bag_bulunan"] for o in ok), bg),
                       "okunamayan": yuzde(n - len(ok), n), "n": n}
    if st is not None:
        hiza = st["hece"] + st["melizma"]
        ozet["soz"] = {"esleme": yuzde(st["hece_dogru"] + st["melizma_dogru"], hiza), "hece_esleme": yuzde(st["hece_dogru"], st["hece"]),
                       "melizma_orani": yuzde(st["melizma_dogru"], st["melizma"]), "metin_tam": yuzde(st["hece_metin_tam"], st["hece"]),
                       "degerlendirilemedi_orani": yuzde(st["hizasiz"], st["nota"]), **st}
    return ozet, parcalar


def gercek_gold(metinler):
    """docs/olcumler/tempo-isaretleri.json girdisi: {"ölçü": "♩=135 [B]" | "rit." | "A tempo" | "fermata"}."""
    import re
    g = []
    for o, m in metinler.items():
        ml = m.lower()
        sayi = re.search(r"=\s*(\d{2,3})", m)
        if sayi:
            g.append({"tur": "SAYILI", "olcu": int(o), "bpm": float(sayi.group(1))})
        elif ml.startswith(YAVAS):
            g.append({"tur": "YAVASLAMA", "olcu": int(o), "bpm": None})
        elif "a tempo" in ml:
            g.append({"tur": "DONUS", "olcu": int(o), "bpm": None})
    return g


def gercek(dokum):
    gold = json.load(open(os.path.join(KOK, "docs/olcumler/tempo-isaretleri.json"), encoding="utf-8"))["eserler"]
    tt = {"isaret": 0, "degerlendirilemedi": 0, "dogru": 0, "yanlis_deger": 0, "uydurma": 0, "kacan": 0}
    ayr = {}
    for p in dokum["parcalar"]:
        hata = "hata" in p
        ts = tempo_puanla(gercek_gold(gold.get(p["parca"], {})), [] if hata else p["tempolar"], None if hata else len(p["olculer"]))
        ayr[p["parca"]] = {"puan": ts, "okunan": [] if hata else p["tempolar"]}
        for k in tt:
            tt[k] += ts[k]
    deg = tt["isaret"] - tt["degerlendirilemedi"]
    return {"tempo": {"okuma": yuzde(tt["dogru"], deg), "yanlis": yuzde(tt["yanlis_deger"] + tt["uydurma"], deg),
                      "degerlendirilemedi_orani": yuzde(tt["degerlendirilemedi"], tt["isaret"]), **tt}, "eserler": ayr}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("dokum")
    ap.add_argument("--kume", default="dev")
    ap.add_argument("--taban", help="nota akışı karşılaştırması için T0 dökümü (gerileme)")
    ap.add_argument("--json")
    ap.add_argument("--ayrinti", action="store_true")
    ap.add_argument("--gercek", action="store_true")
    a = ap.parse_args()
    dokum = json.load(open(a.dokum, encoding="utf-8"))
    if a.gercek:
        print(json.dumps(gercek(dokum), ensure_ascii=False, indent=1))
        return
    ozet, parcalar = puanla(dokum, a.kume)
    ozet["etiket"] = {k: dokum.get(k) for k in ("tempo", "soz", "yari")}
    if a.taban:
        taban = {p["parca"]: p.get("nota_ozet") for p in json.load(open(a.taban, encoding="utf-8"))["parcalar"]}
        fark = [ad for ad, k in parcalar.items() if ad in taban and taban[ad] != k["nota_ozet"]]
        ozet["gerileme_nota_akisi_farkli_parca"] = fark
    if a.ayrinti:
        for ad, k in parcalar.items():
            print(ad, k["tempo"], k.get("soz", ""))
    print(json.dumps(ozet, ensure_ascii=False, indent=1))
    if a.json:
        json.dump(ozet, open(a.json, "w", encoding="utf-8"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
