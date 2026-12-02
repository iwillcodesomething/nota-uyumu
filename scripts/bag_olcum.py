"""G5 T10: homr bağ çıktısının doğruluğu (yerel; telifli dosyalar git'e girmez).

    python3 scripts/bag_olcum.py --dizin <BAG_DIZIN> [--json docs/olcumler/g5-t10-bag.json]

Girdi:
- <BAG_DIZIN>/bas/<eser>.json: OmrBagOlcumTest çıktısı (nota başı düzeyinde, her notada "sonrakine bağlı" bayrağı),
- testdata-ozel/dogru/<kısa ad>.txt: doğru nota başları,
- testdata-ozel/dogru/bag/<kısa ad>.txt: sayfa görüntüsünde gözle işaretlenmiş bağ eğrileri ("S: 6.6 7.6 ...":
  ölçü 6'nın 6. nota başı bir sonrakine bağlı).

Doğru parti, okunan hatlardan en benzeyenine eşlenir; iki dizi ölçü penceresi (±1) içinde perde LCS'iyle hizalanır.
Hizalanmış ve okunan hatta da ardışık olan her nota çifti için "bağlı mı" karşılaştırılır. Bağ (aynı perde) ve legato
(farklı perde) ayrı sayılır. Ayrıca puanlama açısından önemli olan aynı perdeli ardışık çiftler için: eski kural
("aralıksız aynı perde = birleştir", bağ bilgisi yok) ile yeni bilgi (yalnız bağlıysa birleştir) kaç çifti doğru sınıflıyor.
Repoya yalnız sayılar yazılır.
"""
import argparse, json, os, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OZEL = os.path.join(KOK, "testdata-ozel")
sys.path.insert(0, os.path.join(KOK, "scripts"))
import dogru_nota  # noqa: E402

ESERLER = {"k_z_lc_klar_oldu_mu_1": "kizilciklar", "Bisiklet_SSATB": "bisiklet", "10.s_n_f_c_ok_sesli_koro_10": "kirlara_dogru",
           "Brahms_Werke_Band_20_Breitkopf_JB_104_Op_52_filter": "brahms_op52", "Viva-La-Vida": "viva_la_vida", "jentends_le_moulin": "jentends"}


def bag_oku(yol):
    out = {}
    for satir in open(yol, encoding="utf-8"):
        satir = satir.strip()
        if not satir or satir.startswith("#") or ":" not in satir:
            continue
        k, v = [x.strip() for x in satir.split(":", 1)]
        if k == "olcu":  # bağ verisinin kapsadığı ölçüler (doğru notanın aralığını daraltır)
            out[k] = [tuple(int(y) for y in r.split("-")) for r in v.split(",")]
            continue
        out[k] = {tuple(int(y) for y in t.split(".")) for t in v.split()}
    return out


def hizala(a, b):
    """a, b: [(ölçü, midi)]; perde eşit ve ölçü farkı ≤ 1 olanlarla LCS; [(i, j)] eşleşmeleri."""
    n, m = len(a), len(b)
    d = [[0] * (m + 1) for _ in range(n + 1)]
    for i in range(n - 1, -1, -1):
        for j in range(m - 1, -1, -1):
            if a[i][1] == b[j][1] and abs(a[i][0] - b[j][0]) <= 1:
                d[i][j] = d[i + 1][j + 1] + 1
            else:
                d[i][j] = max(d[i + 1][j], d[i][j + 1])
    i = j = 0
    out = []
    while i < n and j < m:
        if a[i][1] == b[j][1] and abs(a[i][0] - b[j][0]) <= 1 and d[i][j] == d[i + 1][j + 1] + 1:
            out.append((i, j)); i += 1; j += 1
        elif d[i + 1][j] >= d[i][j + 1]:
            i += 1
        else:
            j += 1
    return out


def olc(eser, kisa, dizin):
    meta, parts = dogru_nota.parse(os.path.join(OZEL, "dogru", kisa + ".txt"))
    baglar = bag_oku(os.path.join(OZEL, "dogru", "bag", kisa + ".txt"))
    araliklar = baglar.pop("olcu", None) or dogru_nota.olcu_araligi(meta) or [(1, 10 ** 6)]
    hatlar = json.load(open(os.path.join(dizin, "bas", eser + ".json"), encoding="utf-8"))
    ic = lambda mm: any(a <= mm <= b for a, b in araliklar)
    sayac = {k: 0 for k in ("dogru_bag", "okunan_bag", "dogru_okunan", "cift", "tie_dogru", "tie_bulunan", "legato_dogru", "legato_bulunan",
                            "ayni_perde_cift", "ayni_perde_eski_dogru", "ayni_perde_yeni_dogru")}
    for p, olculer in parts.items():
        if p not in baglar:
            continue
        dogru = []  # (ölçü, midi, sıra)
        for mi, notes in enumerate(olculer, start=1):
            k = 0
            for midi, *_ in notes:
                if midi is None:
                    continue
                k += 1
                if ic(mi):
                    dogru.append((mi, midi, k))
        en = None
        for h in hatlar:
            ok = [(x[0], x[1], x[2]) for x in h["notalar"] if ic(x[0])]
            es = hizala([(m, x) for m, x, _ in dogru], [(m, x) for m, x, _ in ok])
            if en is None or len(es) > len(en[1]):
                en = (ok, es)
        ok, es = en
        eslesme = dict(es)
        for i in range(len(dogru) - 1):
            j = eslesme.get(i); j2 = eslesme.get(i + 1)
            if j is None or j2 != j + 1:
                continue
            gercek = (dogru[i][0], dogru[i][2]) in baglar[p]
            okunan = ok[j][2] == 1
            ayni = dogru[i][1] == dogru[i + 1][1]
            sayac["cift"] += 1
            sayac["dogru_bag"] += gercek; sayac["okunan_bag"] += okunan; sayac["dogru_okunan"] += gercek and okunan
            if ayni:
                sayac["tie_dogru"] += gercek; sayac["tie_bulunan"] += gercek and okunan
                sayac["ayni_perde_cift"] += 1
                sayac["ayni_perde_eski_dogru"] += gercek  # eski kural: hepsini birleştir
                sayac["ayni_perde_yeni_dogru"] += gercek == okunan
            else:
                sayac["legato_dogru"] += gercek; sayac["legato_bulunan"] += gercek and okunan
    return sayac


def oran(a, b):
    return None if b == 0 else round(a / b, 3)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dizin", required=True)
    ap.add_argument("--json")
    args = ap.parse_args()
    toplam, eserler = None, {}
    for e, k in ESERLER.items():
        if not os.path.exists(os.path.join(OZEL, "dogru", "bag", k + ".txt")) or not os.path.exists(os.path.join(args.dizin, "bas", e + ".json")):
            continue
        s = olc(e, k, args.dizin)
        eserler[e] = s
        toplam = dict(s) if toplam is None else {x: toplam[x] + s[x] for x in s}
    sonuc = {"eserler": eserler, "toplam": toplam}
    if toplam:
        t = toplam
        sonuc["ozet"] = {
            "bag_duyarlilik": oran(t["dogru_okunan"], t["dogru_bag"]),
            "bag_kesinlik": oran(t["dogru_okunan"], t["okunan_bag"]),
            "cift_dogrulugu": oran(t["cift"] - (t["dogru_bag"] + t["okunan_bag"] - 2 * t["dogru_okunan"]), t["cift"]),
            "tie_duyarlilik": oran(t["tie_bulunan"], t["tie_dogru"]),
            "legato_duyarlilik": oran(t["legato_bulunan"], t["legato_dogru"]),
            "ayni_perde_eski": oran(t["ayni_perde_eski_dogru"], t["ayni_perde_cift"]),
            "ayni_perde_yeni": oran(t["ayni_perde_yeni_dogru"], t["ayni_perde_cift"]),
        }
    print(json.dumps(sonuc, ensure_ascii=False, indent=1))
    if args.json:
        json.dump(sonuc, open(args.json, "w", encoding="utf-8"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
