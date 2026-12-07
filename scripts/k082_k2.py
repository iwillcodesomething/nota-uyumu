#!/usr/bin/env python3
"""K-082 K2 (ön-kayıt docs/olcumler/k082-K2-onkayit.md): Kontrol eşlik kapısı, kayıt düzeyi sus kanıtı.

Alt komutlar (girdi dizinleri git dışı; gerçek kayıttan türetilmiş sayılar yalnız belgeye özet olarak girer):
  etiket <etiket_dizini> <eslik_dokum_dizini> <ses_dizini>   §1 etiket denetimi: hedef partinin suslarında enerji ve perde.
"""
import gzip, json, os, subprocess, sys
import numpy as np

SR = 22050


def ses_oku(yol):
    b = subprocess.run(["ffmpeg", "-v", "error", "-i", yol, "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"],
                       capture_output=True, check=True).stdout
    return np.frombuffer(b, dtype="<f4")


def rms_db(x, hop=0.01, pen=0.04):
    h = int(hop * SR); w = int(pen * SR)
    n = max(0, (len(x) - w) // h)
    idx = np.arange(w)[None, :] + h * np.arange(n)[:, None]
    e = np.sqrt(np.mean(x[idx].astype(np.float64) ** 2, axis=1) + 1e-12)
    t = (np.arange(n) * h + w / 2) / SR
    return t, 20 * np.log10(e)


def suslar(notalar, en_az=0.5, pay=0.15):
    """Hedef partinin iç susları (ardışık notalar arası boşluk ≥ en_az + 2·pay), iki uçtan pay kırpılmış."""
    n = sorted(notalar)
    out = []
    for a, b in zip(n, n[1:]):
        s, e = a[0] + a[1], b[0]
        if e - s >= en_az + 2 * pay:
            out.append((s + pay, e - pay, a[2], b[2]))
    return out


def pc_fark(a, b):
    return abs(((a - b) + 6) % 12 - 6)


def etiket(etiket_dizini, dokum_dizini, ses_dizini):
    satirlar = []
    for f in sorted(os.listdir(etiket_dizini)):
        d = json.load(open(os.path.join(etiket_dizini, f)))
        ad = d["kayit"]
        dk = json.load(gzip.open(os.path.join(dokum_dizini, f"gercek--{ad}.json.gz")))
        ks = np.array(dk["kareSn"]); km = np.array([np.nan if v is None else v for v in dk["kareMidi"]])
        x = ses_oku(os.path.join(ses_dizini, ad))
        rt, rdb = rms_db(x)
        hedef = next(s for s in d["satirlar"] if s["id"] == d["hedef"])
        obur = [s for s in d["satirlar"] if s["id"] != d["hedef"]]
        hn = hedef["notalar"]
        cek = np.zeros(len(rt), bool)
        for b, s, _ in hn:
            cek |= (rt >= b + s * 0.25) & (rt <= b + s * 0.75)
        ref = np.median(rdb[cek])
        # notaların çekirdeğinde sesli kare payı (karşılaştırma)
        csel = np.zeros(len(ks), bool)
        for b, s, _ in hn:
            csel |= (ks >= b + s * 0.25) & (ks <= b + s * 0.75)
        cek_sesli = float((~np.isnan(km[csel])).mean()) if csel.any() else float("nan")
        sus = suslar(hn)
        top = 0.0; sesli = 0; kare = 0; dbs = []; obur_uy = 0; hedef_uy = 0; obur_calar = 0.0; obur_aktif = 0
        uzun = []
        for a, b, m0, m1 in sus:
            top += b - a
            sel = (ks >= a) & (ks <= b)
            kare += int(sel.sum())
            v = sel & ~np.isnan(km)
            sesli += int(v.sum())
            dbs.extend(list(rdb[(rt >= a) & (rt <= b)]))
            calan = [(n[0], n[0] + n[1], n[2]) for s in obur for n in s["notalar"] if n[0] < b and n[0] + n[1] > a]
            if calan:
                # öbür partilerin bu susta yazılı notayla kapladığı süre (birleşim, kaba: 10 ms ızgara)
                g = np.arange(a, b, 0.01)
                kap = np.zeros(len(g), bool)
                for s2, e2, _ in calan:
                    kap |= (g >= s2) & (g <= e2)
                obur_calar += kap.mean() * (b - a)
            for t, m in zip(ks[v], km[v]):
                aktif = [mm for s2, e2, mm in calan if s2 - 0.1 <= t <= e2 + 0.1]
                if aktif:
                    obur_aktif += 1
                if aktif and min(pc_fark(m, mm) for mm in aktif) <= 0.6:
                    obur_uy += 1
                elif min(pc_fark(m, mm) for mm in (m0, m1)) <= 0.6:
                    hedef_uy += 1
            if sel.sum() and v.sum() / sel.sum() >= 0.5:
                uzun.append(b - a)
        dbs = np.array(dbs)
        satirlar.append({
            "kayit": ad, "parti": hedef["ad"], "sus_sayi": len(sus), "sus_sn": round(top, 1),
            "cekirdek_sesli_pay": round(cek_sesli, 3),
            "sus_sesli_pay": round(sesli / kare, 3) if kare else None,
            "sus_db_ortanca_goreli": round(float(np.median(dbs) - ref), 1) if len(dbs) else None,
            "sus_db_p90_goreli": round(float(np.percentile(dbs, 90) - ref), 1) if len(dbs) else None,
            "kayit_p5_goreli": round(float(np.percentile(rdb, 5) - ref), 1),
            "obur_partiler_yazili_pay": round(obur_calar / top, 3) if top else None,
            "sesli_kare_obur_aktif": round(obur_aktif / sesli, 3) if sesli else None,
            "sesli_kare_obur_perde_uyan": round(obur_uy / sesli, 3) if sesli else None,
            "sesli_kare_hedef_komsu_uyan": round(hedef_uy / sesli, 3) if sesli else None,
            "yarisi_sesli_sus": len(uzun), "yarisi_sesli_sus_sn": round(sum(uzun), 1),
        })
    return satirlar


def _hz(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def _harm(f, f0, tol, hmax=10):
    h = int(np.floor(f / f0 + 0.5))
    return 1 <= h <= hmax and abs(f - h * f0) <= tol


def yabanci_tepeler(dk):
    """EslikAlgisi taban (tur 3) yabancı tepeleri: [(t, f0, [f...])], kare başına (her analiz karesi)."""
    kutu = dk["kutu"]; ksn = dk["kareSn"]; km = dk["kareMidi"]
    oran = 2 ** (70 / 1200) - 1
    out = []; gb = 0
    for k, mx, tp in dk["kareler"]:
        t = ksn[k]
        while gb < k and ksn[gb] < t - 0.3:
            gb += 1
        refler = [_hz(km[k])]; gor = set()
        for q in range(gb, k + 1):
            if km[q] is None:
                continue
            iz = int(np.floor(km[q] * 2 + 0.5))
            if iz not in gor:
                gor.add(iz); refler.append(_hz(iz / 2))
        yab = []
        for i, rel, bel in tp:
            if rel < -40 or bel < 12:
                continue
            f = i * kutu; tol = max(f * oran, 1.5 * kutu)
            if not any(_harm(f, r, tol, 10 ** 6) for r in refler):
                yab.append(f)
        out.append((t, _hz(km[k]), yab))
    return out, kutu


def atif(etiket_dizini, dokum_dizini):
    """Sesli karelerdeki yabancı tepelerin öbür partilerin O ANDA yazılı notalarının harmoniğine (h ≤ 10, ±70 c) düşme payı;
    şans düzeyi: öbür partiler ±1, ±2 yarım ses kaydırılmış (dört kaydırmanın ortalaması). Ayrıca f0/2'nin tek katları payı."""
    satir = []
    for f in sorted(os.listdir(etiket_dizini)):
        d = json.load(open(os.path.join(etiket_dizini, f)))
        ad = d["kayit"]
        dk = json.load(gzip.open(os.path.join(dokum_dizini, f"gercek--{ad}.json.gz")))
        kar, kutu = yabanci_tepeler(dk)
        oran = 2 ** (70 / 1200) - 1
        obur = [n for s in d["satirlar"] if s["id"] != d["hedef"] for n in s["notalar"]]
        obur.sort()
        bas = np.array([n[0] for n in obur]); son = np.array([n[0] + n[1] for n in obur]); mid = np.array([n[2] for n in obur])
        hedef = next(s for s in d["satirlar"] if s["id"] == d["hedef"])["notalar"]
        hb = np.array([n[0] for n in hedef]); hs = np.array([n[0] + n[1] for n in hedef])
        top = 0; uy = 0; sans = np.zeros(4); alt = 0; cok = 0; cok_aciklanan = 0; kapsam = 0
        zs = np.zeros(4); top_d = 0; uy_d = 0; zs_d = np.zeros(4)
        for t, f0, yab in kar:
            if not ((hb - 0.05 <= t) & (hs + 0.05 >= t)).any():
                continue  # yalnız hedef partinin yazılı notası sürerken
            kapsam += 1
            akt = mid[(bas - 0.1 <= t) & (son + 0.1 >= t)]
            acik = 0
            for fr in yab:
                tol = max(fr * oran, 1.5 * kutu)
                top += 1
                if any(_harm(fr, _hz(m), tol) for m in akt):
                    uy += 1; acik += 1
                for j, kay in enumerate((-2, -1, 1, 2)):
                    if any(_harm(fr, _hz(m + kay), tol) for m in akt):
                        sans[j] += 1
                h2 = fr / (f0 / 2)
                altmi = abs(h2 - np.floor(h2 + 0.5)) * (f0 / 2) <= tol and int(np.floor(h2 + 0.5)) % 2 == 1
                if altmi:
                    alt += 1
                gercek = any(_harm(fr, _hz(m), tol) for m in akt)
                if not altmi:
                    top_d += 1; uy_d += gercek
                for j, dt in enumerate((-3.0, -2.0, 2.0, 3.0)):
                    a2 = mid[(bas - 0.1 <= t + dt) & (son + 0.1 >= t + dt)]
                    z = any(_harm(fr, _hz(m), tol) for m in a2)
                    zs[j] += z
                    if not altmi:
                        zs_d[j] += z
            if len(yab) >= 2:
                cok += 1
                if acik >= 2:
                    cok_aciklanan += 1
        satir.append({"kayit": ad, "etiket": d.get("etiket"), "tur": d["tur"], "kare": kapsam, "yabanci_tepe": top,
                      "obur_parti_aciklar": round(uy / top, 3) if top else None,
                      "sans_kaydirilmis": round(float(sans.mean()) / top, 3) if top else None,
                      "sans_zaman_kaydirilmis": round(float(zs.mean()) / top, 3) if top else None,
                      "f0_yari_tek_kat": round(alt / top, 3) if top else None,
                      "f0_yari_disi_aciklar": round(uy_d / top_d, 3) if top_d else None,
                      "f0_yari_disi_sans_zaman": round(float(zs_d.mean()) / top_d, 3) if top_d else None,
                      "cok_perdeli_kare_pay": round(cok / kapsam, 3) if kapsam else None,
                      "cok_perdeli_obur_parti_ile_aciklanan": round(cok_aciklanan / cok, 3) if cok else None})
    return satir


# ---------------------------------------------------------------- §3 adaylar (S1, S2, S3)
ESIKLER = [0.04, 0.06, 0.08, 0.10, 0.12, 0.15, 0.20, 0.25, 0.30]


def puan_sl(dk, L=40.0, B=12.0):
    """EslikAlgisi tur 3 puanı; yabancı tepe yalnız rel ≥ −L ve belirginlik ≥ B ise (taban L=40, B=12)."""
    kutu = dk["kutu"]; ksn = dk["kareSn"]; km = dk["kareMidi"]
    oran = 2 ** (70 / 1200) - 1
    sayi = cok = 0; gb = 0
    for k, mx, tp in dk["kareler"]:
        t = ksn[k]
        while gb < k and ksn[gb] < t - 0.3:
            gb += 1
        refler = [_hz(km[k])]; gor = set()
        for q in range(gb, k + 1):
            if km[q] is None:
                continue
            iz = int(np.floor(km[q] * 2 + 0.5))
            if iz not in gor:
                gor.add(iz); refler.append(_hz(iz / 2))
        y = 0
        for i, rel, bel in tp:
            if rel < -L or bel < B:
                continue
            f = i * kutu; tol = max(f * oran, 1.5 * kutu)
            if not any(_harm(f, r, tol, 10 ** 6) for r in refler):
                y += 1
        sayi += 1
        cok += y >= 2
    return cok / sayi if sayi else float("nan")


def sus_kaniti(ks, km, araliklar):
    top = 0.0; kare = 0; sesli = 0
    for a, b in araliklar:
        top += b - a
        sel = (ks >= a) & (ks <= b)
        kare += int(sel.sum()); sesli += int((sel & ~np.isnan(km)).sum())
    return top, (sesli / kare if kare else float("nan"))


def id_suslar(etiket_json):
    n = sorted((x["plan_bas"], x["plan_son"]) for x in etiket_json["notalar"])
    return [(a[1] + 0.15, b[0] - 0.15) for a, b in zip(n, n[1:]) if b[0] - a[1] >= 0.8]


S2 = {f"S2-L{L}": dict(L=L) for L in (15, 20, 25)}
S3 = {f"S3-B{B}": dict(B=B) for B in (15, 18, 21)}


def aday_kos(dokum, id_kok, etiket_dizini, cikti):
    sonuc = {}
    for ad in sorted(os.listdir(dokum)):
        if not ad.endswith(".json.gz"):
            continue
        dk = json.load(gzip.open(os.path.join(dokum, ad)))
        r = {k: dk[k] for k in ("kaynak", "ad", "kume", "etiket", "taban", "ek")}
        p = {"T0": puan_sl(dk)}
        for a, kw in {**S2, **S3}.items():
            p[a] = puan_sl(dk, **kw)
        ks = np.array(dk["kareSn"]); km = np.array([np.nan if v is None else v for v in dk["kareMidi"]])
        sus = None
        if dk["kaynak"] == "id":
            e = json.load(open(os.path.join(id_kok, dk["kume"], dk["ad"], "ses", "etiket.json")))
            sus = id_suslar(e)
        elif dk["kaynak"] == "gercek":
            f = os.path.join(etiket_dizini, dk["ad"] + ".json")
            if os.path.exists(f):
                d = json.load(open(f))
                hn = next(s for s in d["satirlar"] if s["id"] == d["hedef"])["notalar"]
                sus = [(a, b) for a, b, _, _ in suslar(hn)]
        if sus is not None:
            r["sus"] = sus_kaniti(ks, km, sus)
        r["puan"] = p
        sonuc[dk["kaynak"] + "/" + dk["ad"]] = r
    json.dump(sonuc, open(cikti, "w"))
    fark = [k for k, v in sonuc.items() if not np.isnan(v["taban"]) and abs(v["taban"] - v["puan"]["T0"]) > 0.005]
    print("kayıt %d, taban |Kotlin − Python| > 0,005: %d %s" % (len(sonuc), len(fark), fark[:5]))


GERCEK_KENDI = {"Bisiklet_Bass_yeni.wav", "K_z_lc_klar_Bass_F_rat.mp3"}
GERCEK_BELIRGIN = {"Jentends_le_moulin_soprano-tenor.m4a", "K_z_lc_k_-_Alto.m4a", "K_z_lc_k_-_Soprano.m4a"}


def satir_adlari(r, yari):
    src = r["kaynak"]; kume = r["kume"]
    if src == "v3":
        y = "egitim" if kume.endswith("-egitim") else "dis"
        if yari and y != yari:
            return []
        return ["R-v3 " + r["ek"]["kosul"]]
    if src == "id":
        y = "egitim" if kume == "egitim" else "dis"
        if yari and y != yari:
            return []
        s = "İD-v1 " + ("eşlikli" if r["etiket"] == "eslik" else "kendi")
        out = [s]
        if r["etiket"] != "eslik" and str(r["ek"].get("parti", "")).startswith("Bas"):
            out.append(s + " (Bas)")
        return out
    if yari and yari != "gercek":
        return []
    if r["ad"] in GERCEK_KENDI:
        return ["Gerçek kendi ses (denetimle)"]
    if r["ad"] in GERCEK_BELIRGIN:
        return ["Gerçek, başka parti belirgin"]
    return ["Gerçek çok ses"]


def karar(r, aday, esik, s1=None):
    x = r["puan"][aday]
    if isinstance(x, float) and np.isnan(x):
        return None
    isaret = x >= esik
    if s1 and isaret and r.get("sus"):
        T, V = s1
        top, sp = r["sus"]
        if top >= T and not np.isnan(sp) and sp < V:
            isaret = False
    return isaret


def tablo(puan_dosyasi, yari, adaylar=None, esikler=None, s1=None):
    p = json.load(open(puan_dosyasi))
    for a in adaylar or ["T0", *S2, *S3]:
        for e in esikler or ESIKLER:
            t = {}
            for r in p.values():
                for s in satir_adlari(r, yari):
                    v = t.setdefault(s, [0, 0, 0])
                    k = karar(r, a, e, s1)
                    v[0] += 1
                    if k is None:
                        v[2] += 1
                    elif k:
                        v[1] += 1
            print(a, e, ("S1=%s" % (s1,)) if s1 else "", " | ".join(
                "%s %d/%d%s" % (s, v[1], v[0], (" (değ.yok %d)" % v[2]) if v[2] else "") for s, v in sorted(t.items())))


if __name__ == "__main__":
    if sys.argv[1] == "aday":
        aday_kos(*sys.argv[2:6])
    elif sys.argv[1] == "tablo":
        yari = sys.argv[3] if len(sys.argv) > 3 and sys.argv[3] != "-" else None
        ad = sys.argv[4].split(",") if len(sys.argv) > 4 and sys.argv[4] != "-" else None
        es = [float(x) for x in sys.argv[5].split(",")] if len(sys.argv) > 5 and sys.argv[5] != "-" else None
        s1 = tuple(float(x) for x in sys.argv[6].split(",")) if len(sys.argv) > 6 else None
        tablo(sys.argv[2], yari, ad, es, s1)
    elif sys.argv[1] == "etiket":
        print(json.dumps(etiket(*sys.argv[2:5]), ensure_ascii=False, indent=1))
    elif sys.argv[1] == "atif":
        for r in atif(*sys.argv[2:4]):
            print(json.dumps(r, ensure_ascii=False))
