"""Ek görev 3 §2: kayıtlı eserlerde iki ek ölçüt (gercek_olcum.py raporu çağırır).

a) Eserin tamamında kayıtla uyum: her parti için, partinin bulunduğu kayıt(lar)da duyulmayan (destek < 0,3; düzeltme
   ekranında kırmızı) nota oranı. OMR'nin eserin tamamındaki kalitesi için ikinci ölçüt.
b) Elle düzeltme yükü: "Eser Hazırla" akışı başsız (PDF → OMR → kayıtla eşleme → öneriler; GercekSesTest
   testdata-ozel/cikti/ipuclari/<eser>.json yazar). Doğru notanın kapsadığı ölçülerde okunan her parti doğru notayla
   ölçü ölçü hizalanır (düzenleme uzaklığı); her hata:
     - tek dokunuş: uygulamanın önerisi doğru perdeyi gösteriyor,
     - otomatik: kayıt bütün partiyi oktav kaydırarak düzeltti,
     - elle: öneri yok ya da yanlış; eksik/fazla nota.
   Oranlar doğru notadaki nota sayısına göre. Hedef: elle ≤ %1.
Yalnız sayılar ve dosya adları raporlanır.
"""
import json, os, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OZEL = os.path.join(KOK, "testdata-ozel")
IPUCU = os.path.join(OZEL, "cikti", "ipuclari")
sys.path.insert(0, os.path.join(KOK, "scripts"))
import dogru_nota  # noqa: E402

DESTEK_OK = 0.3


def hizala(a, b):
    """Düzenleme uzaklığı hizalaması: [(i|None, j|None)] (a: okunan, b: doğru)."""
    n, m = len(a), len(b)
    d = [[0] * (m + 1) for _ in range(n + 1)]
    for i in range(n + 1):
        d[i][0] = i
    for j in range(m + 1):
        d[0][j] = j
    for i in range(1, n + 1):
        for j in range(1, m + 1):
            d[i][j] = min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + (0 if a[i - 1] == b[j - 1] else 1))
    out, i, j = [], n, m
    while i > 0 or j > 0:
        if i > 0 and j > 0 and d[i][j] == d[i - 1][j - 1] + (0 if a[i - 1] == b[j - 1] else 1):
            out.append((i - 1, j - 1)); i -= 1; j -= 1
        elif i > 0 and d[i][j] == d[i - 1][j] + 1:
            out.append((i - 1, None)); i -= 1
        else:
            out.append((None, j - 1)); j -= 1
    return out[::-1]


def tum_eser_uyumu(ip):
    """§2a: parti → (kayıtta duyulmayan oran, kapsanan nota sayısı)."""
    out = {}
    for p in ip["partiler"]:
        if p["rol"] != "ses" or not p["kayitlar"]:
            continue
        kap = [n for n in p["notalar"] if n[2] is not None]
        if not kap:
            continue
        kirmizi = sum(1 for n in kap if n[2] < DESTEK_OK)
        out[p["ad"]] = (kirmizi / len(kap), len(kap))
    return out


def duzeltme_yuku(ip, dogru_yolu):
    """§2b: {'toplam', 'dogru', 'tek_dokunus', 'otomatik', 'elle', 'partiler': {...}} (doğru notanın ölçülerinde)."""
    meta, parts = dogru_nota.parse(dogru_yolu)
    araliklar = dogru_nota.olcu_araligi(meta) or [(1, 10 ** 6)]
    icinde = lambda m: any(a <= m <= b for a, b in araliklar)  # noqa: E731
    seqs = dogru_nota.pitch_sequences(parts)
    sesler = [p for p in ip["partiler"] if p["rol"] == "ses"]

    def olcu_olcu(notalar):
        d = {}
        for n in notalar:
            if icinde(n[0]):
                d.setdefault(n[0], []).append(n)
        return d

    # Doğru parti → en benzeyen okunan parti (gercek_olcum.karsilastir ile aynı ölçüt)
    sys.path.insert(0, os.path.join(KOK, "scripts"))
    from gercek_olcum import benzer
    toplam = dogru = tek = oto = elle = 0
    partiler = {}
    for ad, ts in seqs.items():
        hedef = {}
        for m, x, emin in ts:
            if icinde(m):
                hedef.setdefault(m, []).append((x, emin))
        hseq = [x for m in sorted(hedef) for x, _ in hedef[m]]
        en = max(sesler, key=lambda p: benzer([n[1] for n in p["notalar"] if icinde(n[0])], hseq), default=None)
        if en is None:
            continue
        kayma = en.get("otomatikKaydirma", 0)
        okunan = olcu_olcu(en["notalar"])
        pt = {"toplam": 0, "dogru": 0, "tek_dokunus": 0, "otomatik": 0, "elle": 0}
        for m in sorted(set(hedef) | set(okunan)):
            h = hedef.get(m, []); o = okunan.get(m, [])
            for i, j in hizala([n[1] for n in o], [x for x, _ in h]):
                if j is not None and not h[j][1]:
                    continue  # doğru notada "emin değil" işaretli: sayılmaz
                if j is not None:
                    pt["toplam"] += 1
                if i is not None and j is not None:
                    okun, gercek = o[i][1], h[j][0]
                    if okun == gercek:
                        pt["dogru"] += 1
                    elif kayma and okun + kayma == gercek:
                        pt["otomatik"] += 1
                    elif o[i][3] is not None and o[i][3] == gercek:
                        pt["tek_dokunus"] += 1
                    else:
                        pt["elle"] += 1
                else:
                    pt["elle"] += 1  # eksik ya da fazla nota
        partiler[ad] = pt
        toplam += pt["toplam"]; dogru += pt["dogru"]; tek += pt["tek_dokunus"]; oto += pt["otomatik"]; elle += pt["elle"]
    return {"toplam": toplam, "dogru": dogru, "tek_dokunus": tek, "otomatik": oto, "elle": elle, "partiler": partiler,
            "aralik": meta.get("olcu", "tümü")}


def olc(eserler_haritasi):
    """eserler_haritasi: PDF adı → (doğru nota kısa adı, tür). Dönen: eser → {'uyum': ..., 'yuk': ...}."""
    out = {}
    if not os.path.isdir(IPUCU):
        return out
    for f in sorted(os.listdir(IPUCU)):
        eser = f[:-5]
        ip = json.load(open(os.path.join(IPUCU, f)))
        r = {"kayitlar": ip["kayitlar"], "uyum": tum_eser_uyumu(ip)}
        kisa = eserler_haritasi.get(eser, (None,))[0]
        dy = os.path.join(OZEL, "dogru", f"{kisa}.txt") if kisa else None
        if dy and os.path.exists(dy):
            r["yuk"] = duzeltme_yuku(ip, dy)
        out[eser] = r
    return out


if __name__ == "__main__":
    from gercek_olcum import ESERLER
    print(json.dumps(olc(ESERLER), ensure_ascii=False, indent=1))
