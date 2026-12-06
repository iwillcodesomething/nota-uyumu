#!/usr/bin/env python3
"""CI sentetik ölçümü ile yerel tam koşunun birebir aynılık kıyası (sentetik-olcum.yml başındaki yoruma bkz.).

Girdi:
  --ci     CI'ın "sentetik-tam" artifact'ının indirildiği dizin (SHA256SUMS ve kulliyat/, x5/, x3c/, e2/ altındaki JSON'lar)
  --yerel  yerel tam koşunun çıktısı: scripts/sentetik_tam.sh hepsi hepsi --cikti D → D/sonuc
Her dosya için: sha256 aynı mı; değilse JSON alan alan kıyas (yol, CI değeri, yerel değer). Sayılar TOLERANSSIZ
kıyaslanır (yuvarlama yok). Yalnız duvar saati süreleri ayrı tutulur ("sure_sn" ve OMR sayfa süresi ölçütlerinin
deger/makine_yuku alanları): bunlar her koşuda değişir, ölçüm sonucu değildir; farkları "süre" diye ayrıca sayılır.
Çıkış kodu: 0 = bütün dosyalar AYNI (sha256 ya da yalnız süre alanları farklı), 1 = fark ya da eksik dosya, 2 = kullanım.

Kullanım: python3 scripts/ci_yerel_kiyas.py --ci INDIRILEN --yerel YEREL/sonuc [--en-cok 20] [--json rapor.json]

Artifact indirilemediğinde (ağ politikası): CI "--ozet DIZIN" ile süre alanları (yukarıdaki tanım) null yapılmış JSON'un
sha256'sını günlüğe yazar ("NORMAL_SHA256 <özet>  <dosya>" satırları); yerelde "--ci-ozet GUNLUK --yerel YEREL/sonuc"
aynı özetleri hesaplayıp kıyaslar. Normal özet eşitse süre dışındaki bütün alanlar (anahtar sırası ve sayı türü dahil)
aynıdır. --ozet ayrıca 2 MB'tan küçük dosyaların içeriğini ("ICERIK <dosya> <gzip+base64>") yazar; --ci-ozet bunları
geri açıp olağan alan alan kıyası yapar (yalnız sentetik çıktı; gerçek kayıt bu iş akışına girmez).
"""
import argparse, base64, gzip, hashlib, json, math, os, re, sys, tempfile

SURE_ANAHTAR = {"sure_sn"}
SURE_YOL = re.compile(r"(^|\.)olcutler\.omr_sayfa_sure_[^.]+\.(deger|makine_yuku)$")


def sha(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""):
            h.update(b)
    return h.hexdigest()


def jsonlar(kok):
    out = {}
    for r, _, fs in os.walk(kok):
        for f in fs:
            if f.endswith(".json"):
                p = os.path.join(r, f)
                out[os.path.relpath(p, kok).replace(os.sep, "/")] = p
    return out


def sure_mi(yol):
    return yol.rsplit(".", 1)[-1] in SURE_ANAHTAR or bool(SURE_YOL.search(yol))


def esit(a, b):
    if isinstance(a, float) and isinstance(b, float) and math.isnan(a) and math.isnan(b):
        return True
    # JSON'da 1 ile 1.0 aynı sayı değildir (yazıcı farkı da fark sayılır)
    return type(a) is type(b) and a == b


def fark(a, b, yol, sonuc):
    if isinstance(a, dict) and isinstance(b, dict):
        if list(a) != list(b):
            for k in [k for k in a if k not in b]:
                sonuc.append((f"{yol}.{k}", a[k], "<yok>"))
            for k in [k for k in b if k not in a]:
                sonuc.append((f"{yol}.{k}", "<yok>", b[k]))
            if set(a) == set(b):
                sonuc.append((yol + " (anahtar sırası)", list(a), list(b)))
        for k in a:
            if k in b:
                fark(a[k], b[k], f"{yol}.{k}" if yol else k, sonuc)
    elif isinstance(a, list) and isinstance(b, list):
        if len(a) != len(b):
            sonuc.append((yol + " (uzunluk)", len(a), len(b)))
        for i, (x, y) in enumerate(zip(a, b)):
            fark(x, y, f"{yol}[{i}]", sonuc)
    elif not esit(a, b):
        sonuc.append((yol, a, b))


def normallestir(v, yol=""):
    """Süre alanlarını (sure_mi) null yapar; yol biçimi fark() ile aynı."""
    if isinstance(v, dict):
        return {k: (None if sure_mi(f"{yol}.{k}" if yol else k) else normallestir(x, f"{yol}.{k}" if yol else k)) for k, x in v.items()}
    if isinstance(v, list):
        return [normallestir(x, f"{yol}[{i}]") for i, x in enumerate(v)]
    return v


def normal_sha(p):
    v = normallestir(json.load(open(p, encoding="utf-8")))
    return hashlib.sha256(json.dumps(v, ensure_ascii=False, separators=(",", ":")).encode("utf-8")).hexdigest()


def ozet_kiyas(gunluk, yerel, en_cok=20):
    ci, icerik = {}, {}
    for satir in open(gunluk, encoding="utf-8", errors="replace"):
        m = re.search(r"NORMAL_SHA256 ([0-9a-f]{64})  (\S+)", satir)
        if m:
            ci[m.group(2).removeprefix("./")] = m.group(1)
        m = re.search(r"ICERIK (\S+) ([A-Za-z0-9+/=]+)", satir)
        if m:
            icerik[m.group(1).removeprefix("./")] = gzip.decompress(base64.b64decode(m.group(2)))
    if icerik and set(icerik) >= set(ci):  # içerik tam: olağan alan alan kıyas
        kok = tempfile.mkdtemp(prefix="ci-icerik-")
        for ad, b in icerik.items():
            os.makedirs(os.path.dirname(os.path.join(kok, ad)), exist_ok=True)
            open(os.path.join(kok, ad), "wb").write(b)
            if normal_sha(os.path.join(kok, ad)) != ci.get(ad):
                print(f"UYARI: {ad} günlükteki içerik normal özetle tutmuyor")
        sys.argv = [sys.argv[0], "--ci", kok, "--yerel", yerel, "--en-cok", str(en_cok)]
        return main()
    yr = jsonlar(yerel)
    kotu = 0
    for ad in sorted(set(ci) | set(yr)):
        if ad not in ci or ad not in yr:
            kotu += 1
            print(f"EKSIK  {ad}: {'yerelde' if ad not in yr else 'CI özetinde'} yok")
            continue
        h = normal_sha(yr[ad])
        if h == ci[ad]:
            print(f"AYNI   {ad} (normal sha256 {h[:16]}; süre alanları hariç)")
        else:
            kotu += 1
            print(f"FARK   {ad}: normal sha256 ci={ci[ad][:16]} yerel={h[:16]}")
    n = len(set(ci) | set(yr))
    print(f"SONUÇ: {'AYNI' if kotu == 0 and n else 'FARKLI'} ({n - kotu}/{n} dosya aynı; süre alanları hariç)")
    return 0 if kotu == 0 and n else 1


def kisalt(v, n=80):
    s = json.dumps(v, ensure_ascii=False) if not isinstance(v, str) else v
    return s if len(s) <= n else s[: n - 1] + "…"


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--ci")
    ap.add_argument("--yerel")
    ap.add_argument("--ozet", help="yalnız bu dizindeki JSON'ların normal sha256'larını yaz (CI tarafı)")
    ap.add_argument("--ci-ozet", help="CI günlüğü (NORMAL_SHA256 satırları) ile --yerel'i kıyasla")
    ap.add_argument("--en-cok", type=int, default=20, help="dosya başına yazılacak en çok fark")
    ap.add_argument("--json", help="ayrıntılı raporu bu dosyaya yaz")
    g = ap.parse_args()
    if g.ozet:
        for ad, p in sorted(jsonlar(g.ozet).items()):
            print(f"NORMAL_SHA256 {normal_sha(p)}  ./{ad}")
            if os.path.getsize(p) < 2_000_000:
                print(f"ICERIK ./{ad} {base64.b64encode(gzip.compress(open(p, 'rb').read(), mtime=0)).decode()}")
        return 0
    if g.ci_ozet:
        return ozet_kiyas(g.ci_ozet, g.yerel, g.en_cok) if g.yerel and os.path.isdir(g.yerel) else 2
    if not g.ci or not g.yerel or not os.path.isdir(g.ci) or not os.path.isdir(g.yerel):
        print("dizin yok", file=sys.stderr)
        return 2
    ci, yr = jsonlar(g.ci), jsonlar(g.yerel)
    # CI'ın kendi SHA256SUMS listesi indirilen dosyalarla tutarlı mı (indirme/aktarım bozulması)
    liste = os.path.join(g.ci, "SHA256SUMS")
    if os.path.exists(liste):
        for satir in open(liste, encoding="utf-8"):
            h, ad = satir.split(None, 1)
            ad = ad.strip().removeprefix("./")
            if ad in ci and sha(ci[ad]) != h:
                print(f"UYARI: {ad} CI SHA256SUMS ile tutmuyor (artifact bozuk?)")
    rapor, kotu = {}, 0
    for ad in sorted(set(ci) | set(yr)):
        if ad not in yr or ad not in ci:
            kotu += 1
            rapor[ad] = {"durum": "EKSIK", "nerede_yok": "yerel" if ad not in yr else "ci"}
            print(f"EKSIK  {ad}: {'yerelde' if ad not in yr else 'CI çıktısında'} yok")
            continue
        hc, hy = sha(ci[ad]), sha(yr[ad])
        if hc == hy:
            rapor[ad] = {"durum": "AYNI", "sha256": hc}
            print(f"AYNI   {ad} (sha256 {hc[:16]})")
            continue
        fl = []
        fark(json.load(open(ci[ad], encoding="utf-8")), json.load(open(yr[ad], encoding="utf-8")), "", fl)
        sure = [f for f in fl if sure_mi(f[0])]
        gercek = [f for f in fl if not sure_mi(f[0])]
        if not gercek:
            rapor[ad] = {"durum": "AYNI", "not": "yalnız süre alanları farklı", "sure_farki": len(sure), "sha256_ci": hc, "sha256_yerel": hy}
            print(f"AYNI   {ad} (sha256 farklı; yalnız {len(sure)} süre alanı)")
            continue
        kotu += 1
        rapor[ad] = {"durum": "FARK", "fark_sayisi": len(gercek), "sure_farki": len(sure), "sha256_ci": hc, "sha256_yerel": hy,
                     "farklar": [{"yol": y, "ci": a, "yerel": b} for y, a, b in gercek[: max(g.en_cok, 200)]]}
        print(f"FARK   {ad}: {len(gercek)} alan (+{len(sure)} süre)")
        for y, a, b in gercek[: g.en_cok]:
            print(f"         {y}: ci={kisalt(a)} yerel={kisalt(b)}")
    if g.json:
        with open(g.json, "w", encoding="utf-8") as f:
            json.dump(rapor, f, ensure_ascii=False, indent=1)
    print(f"SONUÇ: {'AYNI' if kotu == 0 else 'FARKLI'} ({len(rapor) - kotu}/{len(rapor)} dosya aynı)")
    return 0 if kotu == 0 and rapor else 1


if __name__ == "__main__":
    sys.exit(main())
