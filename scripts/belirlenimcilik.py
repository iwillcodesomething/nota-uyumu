#!/usr/bin/env python3
"""Belirlenimcilik denetimi (GOREV-7 EK1 §5.4): aynı girdi ve aynı kodla iki koşu birebir aynı sayıyı vermeli.

Komutu iki kez çalıştırır; her koşuda ortam değişkeni (varsayılan BELIRLENIM_CIKTI) ayrı bir JSON dosyasını gösterir,
komut sonuçlarını oraya yazar. İki dosya sayı sayı karşılaştırılır (yuvarlama yok); fark varsa yolu ve iki değeri
yazar, çıkış kodu 1.

Kullanım:
  python3 scripts/belirlenimcilik.py [--ortam AD] [--yoksay anahtar,...] -- <komut ...>
CI (sentetik alt küme, gerçek veri yok):
  python3 scripts/belirlenimcilik.py -- ./gradlew --no-daemon :core:jvmTest --tests "*BelirlenimcilikTest*" --rerun
Gerçek ölçümde (kuyruktan) aynı denetim için bir ölçüm betiği sonuç JSON'unu $BELIRLENIM_CIKTI'ya yazmalı; tarih ve
süre gibi alanlar --yoksay ile dışarıda bırakılır.
"""
import argparse, json, os, subprocess, sys, tempfile


def farklar(a, b, yol="", yoksay=frozenset()):
    out = []
    if isinstance(a, dict) and isinstance(b, dict):
        for k in sorted(set(a) | set(b)):
            if k in yoksay:
                continue
            alt = f"{yol}.{k}" if yol else str(k)
            if k not in a or k not in b:
                out.append(f"{alt}: yalnız {'ikinci' if k not in a else 'birinci'} koşuda var")
            else:
                out += farklar(a[k], b[k], alt, yoksay)
    elif isinstance(a, list) and isinstance(b, list):
        if len(a) != len(b):
            out.append(f"{yol}: uzunluk {len(a)} ≠ {len(b)}")
        for i, (x, y) in enumerate(zip(a, b)):
            out += farklar(x, y, f"{yol}[{i}]", yoksay)
    elif a != b or type(a) is not type(b):
        out.append(f"{yol}: {a!r} ≠ {b!r}")
    return out


def yaprak_sayisi(x):
    if isinstance(x, dict):
        return sum(yaprak_sayisi(v) for v in x.values())
    if isinstance(x, list):
        return sum(yaprak_sayisi(v) for v in x)
    return 1


def iki_kez(komut, ortam_ad, dizin, yoksay=frozenset()):
    sonuclar = []
    for n in (1, 2):
        cikti = os.path.join(dizin, f"kosu{n}.json")
        r = subprocess.run(komut, env=dict(os.environ, **{ortam_ad: cikti}))
        if r.returncode != 0:
            raise RuntimeError(f"{n}. koşu başarısız (çıkış {r.returncode})")
        if not os.path.exists(cikti):
            raise RuntimeError(f"{n}. koşu {ortam_ad} dosyasını yazmadı ({cikti})")
        with open(cikti, encoding="utf-8") as f:
            sonuclar.append(json.load(f))
    return farklar(*sonuclar, yoksay=yoksay)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--ortam", default="BELIRLENIM_CIKTI")
    ap.add_argument("--yoksay", default="")
    ap.add_argument("komut", nargs=argparse.REMAINDER)
    a = ap.parse_args()
    komut = a.komut[1:] if a.komut[:1] == ["--"] else a.komut
    if not komut:
        ap.error("komut gerekli")
    with tempfile.TemporaryDirectory() as d:
        try:
            f = iki_kez(komut, a.ortam, d, frozenset(x for x in a.yoksay.split(",") if x))
        except RuntimeError as e:
            print("Belirlenimcilik denetimi çalışmadı:", e)
            return 2
        with open(os.path.join(d, "kosu1.json"), encoding="utf-8") as g:
            n = yaprak_sayisi(json.load(g))
    if f:
        print(f"İki koşu farklı ({len(f)} değer):")
        for s in f[:20]:
            print("  " + s)
        return 1
    print(f"İki koşu birebir aynı ({n} değer karşılaştırıldı).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
