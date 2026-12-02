"""G5 T11: PDF'ten şarkı sözü, hece–nota eşleme doğruluğu (yerel; telifli dosyalar git'e girmez).

    python3 scripts/soz_olcum.py --dizin <SOZ_DIZIN> [--json docs/olcumler/g5-t11-soz.json]

Girdi:
- <SOZ_DIZIN>/soz/<eser>.json: SozOlcumTest çıktısı (her hattın notaları [ölçü, midi, hece]),
- testdata-ozel/dogru/<kısa ad>.txt: doğru nota başları,
- testdata-ozel/dogru/soz/<kısa ad>.txt: sayfada gözle yazılmış ilk kıta ("S@6: kı zıl cık lar ol du _ mu | ...";
  her nota başına bir hece, "_" hecesiz nota: melizma).

Doğru parti en benzeyen okunan hatla eşlenir ve perde LCS'iyle (ölçü ±1) hizalanır. Eşleme, OCR'ın metin hatasından ayrı
ölçülür: okunan heceler (nota sırasıyla) doğru hecelerle sıra korunarak hizalanır (her eşleşme 0,5 + metin benzerliği
puanı; böylece "e" yerine "C" okunsa da hece sırada yerini bulur). Hizalanan her doğru nota için:
- hece notası: kendisiyle hizalanan okunan hece bu notaya verilmiş → doğru eşleme (bir kayma ya da eksik hece yanlış sayılır);
- melizma notası: okunan notada hece yok → doğru.
Eşleme doğruluğu = doğru / hizalanan doğru nota. Metin doğruluğu (aynı notada tam eşit hece) ayrıca verilir.
Repoya yalnız sayılar girer.
"""
import argparse, difflib, json, os, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OZEL = os.path.join(KOK, "testdata-ozel")
sys.path.insert(0, os.path.join(KOK, "scripts"))
import dogru_nota  # noqa: E402
from bag_olcum import hizala  # noqa: E402

ESERLER = {"k_z_lc_klar_oldu_mu_1": "kizilciklar", "10.s_n_f_c_ok_sesli_koro_10": "kirlara_dogru", "Bisiklet_SSATB": "bisiklet"}


def soz_oku(yol):
    out = {}
    for satir in open(yol, encoding="utf-8"):
        satir = satir.strip()
        if not satir or satir.startswith("#") or ":" not in satir:
            continue
        k, v = [x.strip() for x in satir.split(":", 1)]
        p, bas = (k.split("@") + ["1"])[:2]
        for mi, m in enumerate(v.split("|"), start=int(bas)):
            out.setdefault(p, {})[mi] = m.split()
    return out


def norm(s):
    return (s or "").strip("-").lower().replace("i̇", "i")


def olc(eser, kisa, dizin):
    meta, parts = dogru_nota.parse(os.path.join(OZEL, "dogru", kisa + ".txt"))
    sozler = soz_oku(os.path.join(OZEL, "dogru", "soz", kisa + ".txt"))
    hatlar = json.load(open(os.path.join(dizin, "soz", eser + ".json"), encoding="utf-8"))
    s = {k: 0 for k in ("nota", "hece", "hece_dogru", "hece_metin_tam", "melizma", "melizma_dogru", "hizasiz")}
    for p, olculer in sozler.items():
        dogru = []  # (ölçü, midi, hece)
        for mi, heceler in olculer.items():
            notalar = [x for x in parts[p][mi - 1] if x[0] is not None]
            if len(notalar) != len(heceler):
                raise SystemExit(f"{kisa} {p} ölçü {mi}: {len(notalar)} nota, {len(heceler)} hece")
            dogru += [(mi, n[0], h) for n, h in zip(notalar, heceler)]
        olculer_k = set(olculer)
        en = None
        for h in hatlar:
            ok = [x for x in h["notalar"] if x[0] in olculer_k or x[0] - 1 in olculer_k or x[0] + 1 in olculer_k]
            es = hizala([(m, x) for m, x, _ in dogru], [(m, x) for m, x, _ in ok])
            if en is None or len(es) > len(en[1]):
                en = (ok, es)
        ok, es = en
        eslesme = dict(es)
        ters = {j: i for i, j in es}
        # Okunan ve doğru hece dizilerini sıra korunarak hizala (metin benzerliğiyle); okunan hecenin notası doğru mu?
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


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dizin", required=True)
    ap.add_argument("--json")
    args = ap.parse_args()
    eserler, t = {}, None
    for e, k in ESERLER.items():
        if not os.path.exists(os.path.join(OZEL, "dogru", "soz", k + ".txt")) or not os.path.exists(os.path.join(args.dizin, "soz", e + ".json")):
            continue
        s = olc(e, k, args.dizin)
        t = dict(s) if t is None else {x: t[x] + s[x] for x in s}
        # Bisiklet ayrı sınamadır: kurallar ona bakılmadan yazıldı (Kızılcıklar ve Kırlara Doğru üzerinde ayarlandı)
        eserler[e] = dict(s, esleme_dogrulugu=round((s["hece_dogru"] + s["melizma_dogru"]) / max(1, s["hece"] + s["melizma"]), 3),
                          ayarlamada=e != "Bisiklet_SSATB")
    sonuc = {"eserler": eserler, "toplam": t}
    ayar = [s for s in eserler.values() if s["ayarlamada"]]
    if ayar:
        sonuc["ayarlama_kumesi_esleme"] = round(sum(s["hece_dogru"] + s["melizma_dogru"] for s in ayar) / max(1, sum(s["hece"] + s["melizma"] for s in ayar)), 3)
    if t:
        hiza = t["hece"] + t["melizma"]
        sonuc["ozet"] = {
            "esleme_dogrulugu": round((t["hece_dogru"] + t["melizma_dogru"]) / max(1, hiza), 3),
            "hece_esleme": round(t["hece_dogru"] / max(1, t["hece"]), 3),
            "melizma_dogru": round(t["melizma_dogru"] / max(1, t["melizma"]), 3),
            "metin_tam": round(t["hece_metin_tam"] / max(1, t["hece"]), 3),
            "hizalanan_nota": round(hiza / max(1, t["nota"]), 3),
        }
    print(json.dumps(sonuc, ensure_ascii=False, indent=1))
    if args.json:
        json.dump(sonuc, open(args.json, "w", encoding="utf-8"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
