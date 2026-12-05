#!/usr/bin/env python3
"""G7 A5: aynı perdenin tekrarında (hece değişimi) nota başlangıcı için dördüncü bağımsız yöntem: hece çukuru.

Aynı perde art arda söylenirken perde değişmez; spektral akı ve perdeye özgü yükseliş tepki vermez (TempoGercekTest'in
üç yöntemi). Hece sınırında ise ünsüz vardır: notanın perdesinin ilk 4 harmoniğindeki enerji (E) çukur yapar ve yüksek
bantta (2,5–8 kHz, H) ünsüz enerjisi yükselir. Başlangıç: E'nin çukurdan sonra çukur derinliğinin yarısını geri kazandığı
an. Koşullar: çukur iki yandaki (150 ms) en büyüğe göre ≥ DERIN dB ve çukurun ±60 ms içinde H tepesi (çevresine göre
≥ 3 dB). Pencerede koşulu sağlayan tek aday yoksa nota belirsiz kalır. Uygulamanın zamanı yalnız pencereyi ortalar.

Doğrulama: doğru başlangıcı bilinen aynı perdeli notalarda (bütün tek partili kayıtlar) yöntemin hatası.
Kullanım:
  hece_cukuru.py dogrula <tum dizini> <ses dizini>
  hece_cukuru.py oner <tum-kayıt.json> <ses dosyası> <çıktı.json> [anahtar,...]
Çıktıda ses yok; yalnız sayılar ve nota anahtarları.
"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from tempo_etiket_gorsel import HOP, NFFT, SR, bant, coz, harmonik, stft, yumusat  # noqa: E402

DERIN = float(os.environ.get("HECE_DERIN", "4"))
HTEPE = float(os.environ.get("HECE_H", "3"))


def hazirla(ses):
    spek = stft(coz(ses))
    t = (np.arange(spek.shape[0]) * HOP + NFFT / 2) / SR
    H = yumusat(10 * np.log10((bant(spek, 2500, 8000) ** 2).sum(axis=1) + 1e-9))
    return spek, t, H


def bul(spek, t, H, midi, a, b):
    E = yumusat(harmonik(spek, midi))
    i0, i1 = np.searchsorted(t, a), np.searchsorted(t, b)
    k = 26  # ≈ 150 ms
    adaylar = []
    for i in range(max(i0, 3), min(i1, len(E) - 3)):
        if E[i] > E[i - 1] or E[i] > E[i + 1]:
            continue
        sol = E[max(0, i - k):i].max(); sag = E[i + 1:i + 1 + k].max()
        d = min(sol, sag) - E[i]
        if d < DERIN:
            continue
        j0, j1 = max(0, i - 10), min(len(H), i + 11)
        hp = H[j0:j1].max(); hc = np.median(H[max(0, i - 3 * k):i + 3 * k])
        if hp - hc < HTEPE:
            continue
        hedef = E[i] + d / 2; j = i
        while j < len(E) - 1 and E[j] < hedef:
            j += 1
        adaylar.append((float(t[j]), float(d)))
    if not adaylar:
        return None, 0
    en = max(d for _, d in adaylar)
    guclu = [x for x in adaylar if x[1] >= 0.6 * en]
    return (guclu[0][0], len(guclu)) if len(guclu) == 1 else (None, len(guclu))


def akiyla(o, n):
    """G5 T9 kuralıyla iki yöntemin uyuşması: hece çukuru, spektral akının (A) bir tepesiyle 30 ms içinde uyuşmalı;
    zaman akınınki (daha keskin). AKI=0 kapatır (yalnız hece çukuru)."""
    if o is None or os.environ.get("AKI") == "0":
        return o
    a = [x for x in n.get("A", []) if abs(x - o) <= 0.03]
    return min(a, key=lambda x: abs(x - o)) if a else None


def pencere(notalar, n):
    uyg = sorted(x["uyg"] for x in notalar)
    u = n["uyg"]; i = uyg.index(u)
    onceki = uyg[i - 1] if i > 0 else u - 1.5
    sonraki = uyg[i + 1] if i + 1 < len(uyg) else u + 1.5
    return max(u - 0.6, (onceki + u) / 2), min(u + 0.6, (u + sonraki) / 2)


def dogrula(dizin, ses_dizin):
    tum = []
    for f in sorted(os.listdir(dizin)):
        d = json.load(open(os.path.join(dizin, f), encoding="utf-8"))
        ad = d["kayit"]
        hedef = [n for n in d["notalar"] if n["onceki"] == n["perde"] and n.get("dogru") is not None]
        if not hedef:
            continue
        spek, t, H = hazirla(os.path.join(ses_dizin, ad))
        h = []; bos = 0
        for n in hedef:
            a, b = pencere(d["notalar"], n)
            o, _ = bul(spek, t, H, n["midi"], a, b)
            o = akiyla(o, n)
            if o is None:
                bos += 1
            else:
                h.append((o - n["dogru"]) * 1000)
        tum += h
        if h:
            ah = sorted(abs(x) for x in h)
            print(f"{ad[:38]:38s} n={len(hedef):3d} bulunan={len(h):3d} ortanca={ah[len(ah) // 2]:5.0f} ms ≤50ms=%{100 * sum(1 for x in ah if x <= 50) / len(ah):3.0f} işaretli ortanca={sorted(h)[len(h) // 2]:+5.0f}")
    ah = sorted(abs(x) for x in tum)
    print(f"TOPLAM bulunan={len(ah)} ortanca={ah[len(ah) // 2]:.0f} ms %95={ah[int(0.95 * len(ah))]:.0f} ms ≤50ms=%{100 * sum(1 for x in ah if x <= 50) / len(ah):.1f} >150ms={sum(1 for x in ah if x > 150)}")


def oner(tum, ses, cikti, anahtarlar):
    d = json.load(open(tum, encoding="utf-8"))
    spek, t, H = hazirla(ses)
    out = {}
    for n in d["notalar"]:
        if anahtarlar and n["anahtar"] not in anahtarlar:
            continue
        if not anahtarlar and n.get("dogru") is not None:
            continue
        a, b = pencere(d["notalar"], n)
        o, k = bul(spek, t, H, n["midi"], a, b)
        o = akiyla(o, n)
        out[n["anahtar"]] = {"midi": n["midi"], "t": round(o, 3) if o is not None else None, "aday_sayisi": k}
    json.dump(out, open(cikti, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"{len(out)} nota, {sum(1 for v in out.values() if v['t'] is not None)} başlangıç")


if __name__ == "__main__":
    if sys.argv[1] == "dogrula":
        dogrula(sys.argv[2], sys.argv[3])
    else:
        oner(sys.argv[2], sys.argv[3], sys.argv[4], set(sys.argv[5].split(",")) if len(sys.argv) > 5 else set())
