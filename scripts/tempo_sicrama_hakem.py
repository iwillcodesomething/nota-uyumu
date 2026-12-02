#!/usr/bin/env python3
"""G6 T7: tempo sıçramalarının hakem kanıtı.

Girdi: TempoGercekTest'in TEMPO_DOKUM dökümü (kayıt başına: ölçüler, doğru başlangıcı bilinen notalar; git dışı).
Her sıçrama (a→b, ardışık iki ölçü) için:
  - uygulamanın ölçü temposu (çeyrek/dk) ve oranı,
  - doğru başlangıçlardan tempo: ölçünün notalarının ve bir sonraki ölçünün ilk notasının doğru zamanları müzik zamanına
    (çeyrek) karşı doğru çizgiyle uydurulur (en az 2 nota, en az 1 çeyrek aralık),
  - o iki ölçüde uygulamanın nota zamanı hatası (ortanca, en büyük; ms).
Kullanım: tempo_sicrama_hakem.py <döküm dizini> [--json çıktı]
Çıktıda ses, görüntü ya da nota yok; yalnız sayılar ve dosya adları.
"""
import json
import os
import statistics
import sys


def egim(nok):
    if len(nok) < 2:
        return None
    qs = [q for q, _ in nok]
    if max(qs) - min(qs) < 1.0:
        return None
    mq = statistics.mean(qs)
    mt = statistics.mean(t for _, t in nok)
    pay = sum((q - mq) * (t - mt) for q, t in nok)
    payda = sum((q - mq) ** 2 for q in qs)
    return pay / payda if payda > 0 else None


def olcu_tempo(d, i, alan="dogru"):
    """i. ölçünün doğru zamanlarla temposu: ölçünün notaları + sonraki ölçünün ilk notası."""
    n = [x for x in d["notalar"] if x["olcu"] == i]
    s = sorted([x for x in d["notalar"] if x["olcu"] == i + 1], key=lambda x: x["q"])[:1]
    nok = [(x["q"], x[alan]) for x in n + s]
    e = egim(nok)
    return (60.0 / e if e and e > 0 else None), len(nok)


def incele(d):
    m = d["olculer"]
    out = []
    for c in d["sicramalar"]:
        a, b = c.split(" ")[0].split("→")
        oran = float(c.split("×")[1])

        def ut(k):
            o = m[k]
            return o["q"] * 60 / (o["bit"] - o["bas"])
        # Tekrarlı kayıtta aynı ölçü çifti birden çok kez geçer: oranı tutan geçiş
        i = next((k for k in range(1, len(m)) if m[k - 1]["etiket"] == a and m[k]["etiket"] == b and abs(ut(k) / ut(k - 1) - oran) < 0.02), None)
        if i is None:
            continue
        t0, n0 = olcu_tempo(d, i - 1)
        t1, n1 = olcu_tempo(d, i)
        hat = [abs(x["uyg"] - x["dogru"]) * 1000 for x in d["notalar"] if x["olcu"] in (i - 1, i)]
        ny = [r for r in d.get("notadaYok", []) if r[1] > m[i - 1]["bas"] - 2 and r[0] < m[i]["bit"] + 2]
        out.append({"sicrama": c, "sira": i, "uyg_tempo": [round(ut(i - 1), 1), round(ut(i), 1)], "uyg_oran": round(ut(i) / ut(i - 1), 2),
                    "dogru_tempo": [round(t0, 1) if t0 else None, round(t1, 1) if t1 else None], "dogru_n": [n0, n1],
                    "dogru_oran": round(t1 / t0, 2) if t0 and t1 else None,
                    "hata_ortanca_ms": round(statistics.median(hat)) if hat else None, "hata_en_buyuk_ms": round(max(hat)) if hat else None,
                    "hata_n": len(hat), "olcu_zaman": [round(m[i - 1]["bas"], 2), round(m[i]["bas"], 2), round(m[i]["bit"], 2)],
                    "kayit_olcu_sayisi": len(m), "notada_yok_yakin": ny})
    return out


def main():
    dizin = sys.argv[1]
    sonuc = {}
    for f in sorted(os.listdir(dizin)):
        if f.endswith(".json"):
            with open(os.path.join(dizin, f), encoding="utf-8") as fp:
                d = json.load(fp)
            r = incele(d)
            if r:
                sonuc[d["kayit"]] = r
    for k, v in sonuc.items():
        for s in v:
            print(k, json.dumps(s, ensure_ascii=False))
    if "--json" in sys.argv:
        with open(sys.argv[sys.argv.index("--json") + 1], "w", encoding="utf-8") as fp:
            json.dump(sonuc, fp, ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
