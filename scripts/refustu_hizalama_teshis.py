#!/usr/bin/env python3
"""K-076 hizalama teşhis tablosu (ölçüm değil).

Girdi: ReferansTeshisTest dökümü (KONTROL_REFUSTU_TESHIS=<dizin>) ve külliyatın dogruluk.json'ları.
Örnek başına: kaba zincirin doğru gecikmeye uyumu, saat oranı kestirimleri (kaba / tur sonları) ve doğrusu, ince
pencerelerin doğru gecikmede tepe verme oranı ve z'leri, tur sonu nokta sayıları, parça koşulunu düşüren eşik.

Kullanım: python3 scripts/refustu_hizalama_teshis.py <döküm dizini> <küme dizini> [--ayrinti]
"""
import json
import statistics as st
import sys
from pathlib import Path


def dogru_fn(d):
    ps = d["refustu"]["referans_yeri"]["parcalar"]

    def f(t):
        for p in ps:
            if p["kayit_bas"] <= t < p["kayit_son"]:
                return p["referans_bas"] + (t - p["kayit_bas"]) * p["hiz"]
        return None
    return f, ps


def satir(tj, d):
    f, ps = dogru_fn(d)
    r = d["refustu"]
    hiz_d = ps[0]["hiz"] if ps else None
    out = {
        "ornek": tj["ornek"], "kosul": d.get("kosul"), "kodek": (r.get("kodek") or {}).get("kayit", {}).get("bicim"),
        "kbps": (r.get("kodek") or {}).get("kayit", {}).get("kbps"),
        "hop": (r.get("hoparlor") or {}).get("tur"), "duzey": r.get("duzey_db"), "hiz_d": hiz_d,
        "calan_sn": sum(p["kayit_son"] - p["kayit_bas"] for p in ps),
    }
    # kaba: zincir pencerelerinin doğru gecikmeye uzaklığı
    kab = [(k, m, dd, z) for k, m, dd, z in tj["kaba"]]
    hata = []
    for k, m, dd, z in kab:
        g = f(m)
        if g is not None:
            hata.append(abs(m + dd - g))
    out["kaba_n"] = len(kab)
    out["kaba_ic"] = len(hata)
    out["kaba_dogru"] = sum(1 for h in hata if h < 0.05)
    out["kaba_med_ms"] = round(st.median(hata) * 1000, 1) if hata else None
    out["hiz_kaba"] = tj["hiz_kaba"]
    out["ilk_kaba"], out["ilk_bir"] = tj["ilk_kaba"], tj["ilk_bir"]
    out["tur_hiz"] = tj["tur_hiz"]
    # ince ham: tur başına pencere sayısı, doğru gecikmede (±2 ms) tepe, z
    for tur in (-1, 0, 1, 2):
        h = [x for x in tj["ham"] if int(x[0]) == tur]
        if not h:
            continue
        dog = []
        for _, k, t, rr, z in h:
            g = f(t)
            if g is not None and abs(rr - g) < 0.002:
                dog.append(z)
        out[f"t{tur}_pencere"] = len(h)
        out[f"t{tur}_dogru"] = len(dog)
        out[f"t{tur}_dogru_z7"] = sum(1 for z in dog if z >= 7)
        out[f"t{tur}_dogru_zmed"] = round(st.median(dog), 1) if dog else None
        out[f"t{tur}_ic"] = sum(1 for _, k, t, rr, z in h if f(t) is not None)
    out["tur_nokta"] = tj["tur_nokta"]
    out["deneme"] = [round(x, 1) for x in tj["deneme"]]
    out["kabul"] = tj["kabul"]
    nson = tj["tur_nokta"][-1] if tj["tur_nokta"] else []
    neden = []
    for k, n in enumerate(nson):
        if k in tj["kabul"]:
            continue
        den = tj["deneme"][k] if k < len(tj["deneme"]) else 0
        neden.append(f"z{k}:n={n}<6" if n < 6 else f"z{k}:oran={n}/{den:.0f}<0,25")
    out["dusuren"] = neden
    out["hiz"] = tj["hiz"]
    out["parcalar"] = [(round(p["kb"], 2), round(p["ks"], 2), round(p["hiz"], 5), p["kroma"]) for p in tj["parcalar"]]
    out["dogru_parcalar"] = [(round(p["kayit_bas"], 2), round(p["kayit_son"], 2)) for p in ps]
    # kapsama: doğru çalınan sürenin GCC parçasıyla (±50 ms ofset) kapsanan payı
    kap = 0.0
    t = 0.0
    son = max([p["kayit_son"] for p in ps] + [0])
    while t < son:
        g = f(t)
        if g is not None:
            for p in tj["parcalar"]:
                if not p["kroma"] and p["kb"] <= t < p["ks"] and abs(p["rb"] + (t - p["kb"]) * p["hiz"] - g) < 0.05:
                    kap += 0.1
                    break
        t += 0.1
    out["kapsama"] = round(kap / out["calan_sn"], 2) if out["calan_sn"] else None
    return out


def main():
    dok, kume = Path(sys.argv[1]), Path(sys.argv[2])
    ayr = "--ayrinti" in sys.argv
    rows = []
    for p in sorted(dok.glob("*.json")):
        tj = json.loads(p.read_text())
        d = json.loads((kume / tj["ornek"] / "dogruluk.json").read_text())
        rows.append(satir(tj, d))
    print("| örnek | koşul | kodek | hop. | düzey dB | kaba doğru/iç | hız doğru | hız kaba | ilk nokta kaba/1,0 | tur hızları | "
          "t0 doğru tepe (z≥7)/iç | tur sonu nokta | düşüren | kapsama |")
    print("|" + "---|" * 14)
    for o in rows:
        th = ", ".join(f"{h:.5f}" for h in o["tur_hiz"])
        t0 = f"{o.get('t0_dogru', 0)} ({o.get('t0_dogru_z7', 0)}) / {o.get('t0_ic', 0)}"
        if "t-1_dogru" in o:
            t0 += f"; 1,0: {o['t-1_dogru']} ({o['t-1_dogru_z7']})"
        hd = f"{o['hiz_d']:.5f}" if o["hiz_d"] else "—"
        print(f"| {o['ornek']} | {o['kosul']} | {o['kodek']} {o['kbps'] or ''} | {o['hop'] or '—'} | {o['duzey'] if o['duzey'] is not None else '—'} | "
              f"{o['kaba_dogru']}/{o['kaba_ic']} (n {o['kaba_n']}, ort. {o['kaba_med_ms']} ms) | {hd} | {o['hiz_kaba']:.5f} | "
              f"{o['ilk_kaba']}/{o['ilk_bir']} | {th} | {t0} | {o['tur_nokta'][-1] if o['tur_nokta'] else '—'} | "
              f"{'; '.join(o['dusuren']) or '—'} | {o['kapsama']} |")
    if ayr:
        for o in rows:
            print(json.dumps(o, ensure_ascii=False))


if __name__ == "__main__":
    main()
