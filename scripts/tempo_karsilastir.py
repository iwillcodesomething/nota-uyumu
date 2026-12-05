#!/usr/bin/env python3
"""G7 A3/A4: iki TempoGercekTest çıktısını (tempo-gercek.json) kayıt kayıt karşılaştırır: doğru başlangıç sayısı,
ortanca, %95, kaçırma (> 300 ms) ve > 150 ms hata sayısı ("tum" bölümü). Yalnız sayılar yazar.
Kullanım: tempo_karsilastir.py <önce/tempo-gercek.json> <sonra/tempo-gercek.json>"""
import json
import sys


def ozet(p):
    d = json.load(open(p, encoding="utf-8"))
    out = {}
    for k in d["kayitlar"]:
        tum = next((b for b in k["bolumler"] if b["tur"] == "tum"), None)
        h = sorted(tum["hatalar"]) if tum else []
        n = len(h)
        out[k["kayit"]] = (k["dogru"], k["nota"], h[n // 2] if n else 0, h[min(n - 1, int(n * 0.95))] if n else 0,
                           sum(1 for x in h if x > 300), sum(1 for x in h if x > 150))
    return out, d["gruplar"]


a, ga = ozet(sys.argv[1])
b, gb = ozet(sys.argv[2])
print(f"{'kayıt':40s} {'doğru':>9s} {'ortanca':>13s} {'%95':>15s} {'>300':>9s} {'>150':>9s}")
for k in a:
    x, y = a[k], b.get(k)
    if not y:
        continue
    print(f"{k[:40]:40s} {x[0]:4d}→{y[0]:<4d} {x[2]:5.0f}→{y[2]:<6.0f} {x[3]:6.0f}→{y[3]:<7.0f} {x[4]:3d}→{y[4]:<4d} {x[5]:3d}→{y[5]:<4d}")
for g in ("tek parti", "tutti/piyanolu"):
    x, y = ga[g], gb[g]
    print(f"{g}: n {x['n']}→{y['n']}, ortanca {x['medyan']:.1f}→{y['medyan']:.1f}, %95 {x['p95']:.1f}→{y['p95']:.1f}, "
          f"kaçırma %{100 * x['kacirma']:.2f}→%{100 * y['kacirma']:.2f}")
