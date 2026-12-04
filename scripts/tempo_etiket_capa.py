#!/usr/bin/env python3
"""G7 A5 (v4.1 yeniden kurulum): doğru başlangıcı bulunamayan notaları bağımsız çapalar arasında elle karara bağlamak.

tempo-etiket/ kaybolunca (DEVIR, 04.12.2026) eski etiketler zaten geçersizdi: skor-g3j bağları birleştirerek yeniden
yazıldı, nota anahtarları ("parti#sıra") kaydı. Bu araç etiketleri yeniden üretmek içindir.

Dairesellik olmasın diye pencere uygulamanın zamanından DEĞİL, aynı partide bağımsız bulunmuş (TempoGercekTest'in otomatik
uzlaşması: akı + perdeye özgü yükseliş + perde geçişi, uygulamanın zamanı seçimde kullanılmaz) iki komşu doğru başlangıçtan
gelir: bir notanın başlangıcı, önceki ve sonraki çapa arasında olmak zorundadır (nota sırası). Arada k nota varsa ve
aralıkta bu notaların perde dizisine uyan k olay (perde geçişi, perdeye özgü yükseliş, aynı perdede hece çukuru + ünsüz)
görülüyorsa sırayla atanır; sayı tutmazsa ya da olay seçilemiyorsa nota "belirsiz" kalır (t = null). Kaydın başı ya da
sonundaki gruplarda eksik çapanın yerine kaydın başı/sonu kullanılır. Görsellerde uygulamanın zamanı yoktur.

Panel: üstte perde satırları (grubun perdeleri −5 … +13 yarım ses; satır başına bir yarım ses, gruptaki perdeler yeşil
işaretli), altta grubun her perdesi için harmonik enerji E (renkli), yüksek bant (2,5–8 kHz) H (mor) ve spektral akı (gri).
Dikey: yeşil kalın = çapa (bağımsız doğru başlangıç), kırmızı = hece çukuru önerisi (perde başına), kısa işaretler:
beyaz A (akı tepesi), turuncu B (perdeye özgü yükseliş), pembe C (perde geçişi; TempoGercekTest'in aday dökümünden).
Alt ölçek 0,1 sn (uzun çizgi 0,5 sn).

Kullanım:
  tempo_etiket_capa.py levha <tum-kayıt.json> <ses> <çıktı dizini> [anahtar,...]
      → <çıktı>/grup-NNN.png ve <çıktı>/gruplar.json (grup → notalar, çapalar, öneriler)
  tempo_etiket_capa.py etiket <tum-kayıt.json> <kararlar.json> <etiket.json>
      kararlar.json: {"anahtar": {"t": sn | null, "kanit": "..."}, ...}; denetler (perde, çapa aralığı, sıra) ve
      TempoGercekTest'in okuduğu biçimi yazar: {"kayit", "notalar": [{"anahtar", "midi", "t", "kaynak", "kanit"}]}.
Çıktıda ses yok; yalnız sayılar, nota anahtarları ve görseller (hepsi testdata-ozel/ altına; repoya girmez).
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from tempo_etiket_gorsel import HOP, NFFT, SR, bant, coz, harmonik, hz, stft, yumusat  # noqa: E402

PAY = 0.03  # çapaya bu kadar yakın olay o çapanın notasıdır
RENK = [(255, 255, 255), (0, 200, 255), (255, 230, 0), (120, 255, 120), (255, 140, 140)]


def font(b=13):
    for p in ("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",):
        if os.path.exists(p):
            return ImageFont.truetype(p, b)
    return ImageFont.load_default()


def satirlar(notalar):
    """Parti → sıralı notalar (anahtar "parti#sıra")."""
    out = {}
    for n in notalar:
        out.setdefault(n["anahtar"].rsplit("#", 1)[0], []).append(n)
    for v in out.values():
        v.sort(key=lambda n: int(n["anahtar"].rsplit("#", 1)[1]))
    return out


def muzik_zamani(notalar, dokum, skor):
    """Notaların müzik zamanı (çeyrek), yalnız notadan: kaydın açılmış ölçü dizisi (TEMPO_DOKUM "olculer": etiket, çeyrek,
    sabit tempolu q0; uygulamanın ölçü zamanları kullanılmaz) ve skor dosyasındaki ölçü içi konum. Kayıttaki notalar
    (anahtar sırası) ölçü etiketlerinin ardışık koşularına bölünür, her koşu açılmış dizide sıradaki aynı etiketli ölçüye,
    koşunun notaları o ölçünün notalarına (akor grubu başına bir, başlangıç sırasıyla) eşlenir. Sayı tutmazsa q yok."""
    olc = dokum["olculer"]
    sk = {o["etiket"]: o for o in skor["olculer"]}
    out = {}
    for parti, L in satirlar(notalar).items():
        sp = next((p for p in skor["partiler"] if p["id"] == parti), None)
        if sp is None:
            continue
        olcu_nota = {}
        gor = set()
        for n in sorted(sp["notalar"], key=lambda n: n[1]):
            if n[4] in gor:
                continue
            gor.add(n[4])
            olcu_nota.setdefault(n[3], []).append(n)
        kosu = []
        for n in L:
            if kosu and kosu[-1][0] == n["olcu"]:
                kosu[-1][1].append(n)
            else:
                kosu.append((n["olcu"], [n]))
        j = 0
        for et, ns in kosu:
            while j < len(olc) and olc[j]["etiket"] != et:
                j += 1
            if j >= len(olc):
                break
            mi = next((i for i, o in enumerate(skor["olculer"]) if o["etiket"] == et), None)
            sn = olcu_nota.get(mi + 1, []) if mi is not None else []
            if len(sn) == len(ns) and et in sk:
                m = sk[et]
                for n, s in zip(ns, sn):
                    out[n["anahtar"]] = olc[j]["q0"] + (s[1] - m["bas"]) / max(1e-9, m["son"] - m["bas"]) * olc[j]["q"]
            j += 1
    return out


def gruplar(notalar, sure):
    """Doğru başlangıcı olmayan ardışık notalar ve iki yanlarındaki bağımsız çapalar."""
    out = []
    for parti, L in satirlar(notalar).items():
        i = 0
        while i < len(L):
            if L[i].get("dogru") is not None:
                i += 1
                continue
            j = i
            while j < len(L) and L[j].get("dogru") is None:
                j += 1
            once = L[i - 1] if i > 0 else None
            sonra = L[j] if j < len(L) else None
            out.append({"parti": parti, "notalar": L[i:j], "once": once, "sonra": sonra,
                        "a": once["dogru"] if once else 0.0, "b": sonra["dogru"] if sonra else sure})
            i = j
    return out


def cukurlar(E, H, t, a, b, derin=4.0, htepe=3.0):
    """Hece çukuru adayları (scripts/hece_cukuru.py ile aynı kural), [a, b] içinde: (zaman, derinlik dB)."""
    i0, i1 = np.searchsorted(t, a), np.searchsorted(t, b)
    k = 26
    out = []
    for i in range(max(i0, 3), min(i1, len(E) - 3)):
        if E[i] > E[i - 1] or E[i] > E[i + 1]:
            continue
        sol = E[max(0, i - k):i].max(); sag = E[i + 1:i + 1 + k].max()
        d = min(sol, sag) - E[i]
        if d < derin:
            continue
        hp = H[max(0, i - 10):min(len(H), i + 11)].max(); hc = np.median(H[max(0, i - 3 * k):i + 3 * k])
        if hp - hc < htepe:
            continue
        hedef = E[i] + d / 2; j = i
        while j < len(E) - 1 and E[j] < hedef:
            j += 1
        out.append((float(t[j]), float(d)))
    return out


def beklenen(g, q):
    """Notadan beklenen başlangıç: iki bağımsız çapa arasında müzik zamanıyla doğrusal ara değer (uygulamanın zamanı yok)."""
    once, sonra = g["once"], g["sonra"]
    if not once or not sonra or once["anahtar"] not in q or sonra["anahtar"] not in q:
        return {}
    qa, qb = q[once["anahtar"]], q[sonra["anahtar"]]
    if qb - qa <= 1e-6:
        return {}
    return {n["anahtar"]: g["a"] + (g["b"] - g["a"]) * (q[n["anahtar"]] - qa) / (qb - qa)
            for n in g["notalar"] if n["anahtar"] in q and qa < q[n["anahtar"]] < qb}


def levha(tum, ses, cikti, secili, dokum=None, skor=None):
    os.makedirs(cikti, exist_ok=True)
    d = json.load(open(tum, encoding="utf-8"))
    q = muzik_zamani(d["notalar"], json.load(open(dokum, encoding="utf-8")), json.load(open(skor, encoding="utf-8"))) if dokum and skor else {}
    x = coz(ses)
    spek = stft(x)
    t = (np.arange(spek.shape[0]) * HOP + NFFT / 2) / SR
    sure = float(len(x)) / SR
    H = yumusat(10 * np.log10((bant(spek, 2500, 8000) ** 2).sum(axis=1) + 1e-9))
    ls = np.log(spek + 1e-6)
    aki = np.concatenate([[0], np.maximum(0, np.diff(ls, axis=0)).sum(axis=1)])
    aki = yumusat(aki, 3)
    gs = [g for g in gruplar(d["notalar"], sure) if not secili or any(n["anahtar"] in secili for n in g["notalar"])]
    f13, f11 = font(13), font(11)
    ozet = []
    for gi, g in enumerate(gs):
        a, b = g["a"], g["b"]
        bek = beklenen(g, q)
        G0, G1 = max(0.0, a - 0.25), min(sure, b + 0.25)
        # Uzun grup 4 sn'lik (0,3 sn örtüşen) dilimlere bölünür: 5,8 ms'lik karelerin ayrıntısı görünsün
        dilimler = [(G0, G1)] if G1 - G0 <= 4.3 else [(float(z), float(min(G1, z + 4.0))) for z in np.arange(G0, G1 - 0.3, 3.7)]
        for di, (g0, g1) in enumerate(dilimler):
            dn = len(dilimler)
            perdeler = sorted({n["midi"] for n in g["notalar"]} | {m["midi"] for m in (g["once"], g["sonra"]) if m})
            sira = list(range(min(perdeler) - 5, max(perdeler) + 14))
            gen = 1500; sy = 9; ust = len(sira) * sy; egri = 170; yuk = ust + egri + 60
            img = Image.new("RGB", (gen, yuk), "black"); dr = ImageDraw.Draw(img)
            i0, i1 = np.searchsorted(t, g0), np.searchsorted(t, g1)
            sut = np.arange(i0, i1)

            def px(z):
                return int((z - g0) / (g1 - g0) * (gen - 60)) + 50
            ref = max(bant(spek[sut], hz(m) * 2 ** (-0.5 / 12), hz(m) * 2 ** (0.5 / 12)).max() for m in perdeler)
            for r, m in enumerate(sira):
                v = bant(spek[sut], hz(m) * 2 ** (-0.5 / 12), hz(m) * 2 ** (0.5 / 12)).max(axis=1) / max(ref, 1e-9)
                v = np.clip(1 + np.log10(v + 1e-6) / 2, 0, 1)
                yy = 20 + (len(sira) - 1 - r) * sy
                for c, val in zip(sut, v):
                    xx = px(t[c]); x2 = max(xx + 1, px(t[min(c + 1, len(t) - 1)]) - 1)
                    dr.rectangle([xx, yy, x2, yy + sy - 1], fill=(int(255 * val),) * 3)
                if m in perdeler:
                    k = perdeler.index(m) % len(RENK)
                    dr.rectangle([40, yy + 2, 48, yy + sy - 2], fill=RENK[k])
                if m % 12 == 0:
                    dr.text((2, yy - 3), f"C{m // 12 - 1}", fill=(150, 150, 150), font=f11)
            ey0 = 20 + ust + 10
            eg = []
            for k, m in enumerate(perdeler):
                E = yumusat(harmonik(spek, m)); eg.append((E, RENK[k % len(RENK)]))
            for vv, renk in eg + [(H, (200, 80, 255)), (aki, (130, 130, 130))]:
                seg = vv[sut]; lo, hi = np.percentile(seg, 2), seg.max()
                pts = [(px(t[c]), ey0 + egri - int(np.clip((vv[c] - lo) / max(1e-6, hi - lo), 0, 1) * egri)) for c in sut[::2]]
                dr.line(pts, fill=renk, width=1)
            # notadan beklenen yer (çapalar arası müzik zamanı): mavi üçgen ve nota sırası
            for n in g["notalar"]:
                z = bek.get(n["anahtar"])
                if z is not None and g0 < z < g1:
                    dr.polygon([(px(z) - 5, 14), (px(z) + 5, 14), (px(z), 22)], fill=(80, 160, 255))
                    dr.text((px(z) + 6, 8), n["anahtar"].rsplit("#", 1)[1], fill=(80, 160, 255), font=f11)
            # aday işaretleri (TempoGercekTest dökümü; uygulamanın zamanı değil, sinyal olayları)
            for n in g["notalar"]:
                for alan, renk, y in (("A", (255, 255, 255), 0), ("B", (255, 150, 0), 6), ("C", (255, 90, 200), 12)):
                    for z in n.get(alan, []):
                        if g0 < z < g1:
                            dr.line([px(z), ey0 + egri + 8 + y, px(z), ey0 + egri + 13 + y], fill=renk, width=2)
            for k, m in enumerate(perdeler):
                E = eg[k][0]
                for z, dd in cukurlar(E, H, t, a + PAY, b - PAY):
                    if not g0 < z < g1:
                        continue
                    dr.line([px(z), 20, px(z), 20 + ust], fill=(255, 40, 40), width=1)
                    dr.text((px(z) + 2, 20 + ust - 12 - 12 * (k % 3)), f"{dd:.0f}", fill=RENK[k % len(RENK)], font=f11)
            for z in (a, b):
                if g0 <= z <= g1:
                    dr.line([px(z), 18, px(z), ey0 + egri], fill=(0, 255, 0), width=3)
            z = math.ceil(g0 * 10) / 10
            while z < g1:
                uzun = round(z * 10) % 5 == 0
                dr.line([px(z), yuk - 22, px(z), yuk - (10 if uzun else 17)], fill=(120, 120, 255))
                if round(z * 10) % 5 == 0:
                    dr.text((px(z) + 2, yuk - 14), f"{z:.1f}", fill=(120, 120, 255), font=f11)
                z += 0.1
            once = g["once"]; sonra = g["sonra"]
            baslik = (f"grup {gi}{'' if dn == 1 else f' ({di + 1}/{dn})'}  {g['parti']}  çapa {once['perde'] + '@' + format(a, '.2f') if once else 'kayıt başı'} | "
                      + " ".join(f"{n['anahtar'].rsplit('#', 1)[1]}:{n['perde']}" for n in g["notalar"])
                      + f" | {sonra['perde'] + '@' + format(b, '.2f') if sonra else 'kayıt sonu'}   [{g0:.2f}–{g1:.2f} sn]")
            dr.text((50, 2), baslik, fill=(255, 255, 0), font=f13)
            for k, m in enumerate(perdeler):  # E eğrilerinin renk açıklaması
                dr.text((gen - 70 * (len(perdeler) - k), ey0 - 2), f"E midi {m}", fill=RENK[k % len(RENK)], font=f11)
            img.save(os.path.join(cikti, f"grup-{gi:03d}{'' if dn == 1 else f'-{di}'}.png"))
        oneriler = {}
        for m in sorted({n["midi"] for n in g["notalar"]}):
            E = yumusat(harmonik(spek, m))
            for z, dd in cukurlar(E, H, t, a + PAY, b - PAY):
                oneriler.setdefault(m, []).append((round(z, 3), round(dd, 1)))
        once = g["once"]; sonra = g["sonra"]
        ozet.append({"grup": gi, "parti": g["parti"], "a": a, "b": b, "once": once and once["anahtar"], "sonra": sonra and sonra["anahtar"],
                     "notalar": [{"anahtar": n["anahtar"], "perde": n["perde"], "midi": n["midi"], "durum": n["durum"],
                                  "q": q.get(n["anahtar"]), "beklenen": bek.get(n["anahtar"]),
                                  "A": [z for z in n.get("A", []) if a + PAY < z < b - PAY],
                                  "B": [z for z in n.get("B", []) if a + PAY < z < b - PAY],
                                  "C": [z for z in n.get("C", []) if a + PAY < z < b - PAY],
                                  "uzlasma": [z for z in n.get("uzlasma", []) if a + PAY < z < b - PAY]} for n in g["notalar"]],
                     "hece": {str(m): v for m, v in oneriler.items()}})
    json.dump(ozet, open(os.path.join(cikti, "gruplar.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"{len(gs)} grup, {sum(len(g['notalar']) for g in gs)} nota")


def etiket(tum, kararlar, cikti):
    d = json.load(open(tum, encoding="utf-8"))
    k = json.load(open(kararlar, encoding="utf-8"))
    sure = max(n["uyg"] + n["sure"] for n in d["notalar"]) + 5
    yer = {}
    for g in gruplar(d["notalar"], sure):
        for n in g["notalar"]:
            yer[n["anahtar"]] = (g, n)
    out = []; hata = []
    son = {}
    for anahtar, v in k.items():
        if anahtar.startswith("_"):
            continue
        if anahtar not in yer:
            hata.append(f"{anahtar}: otomatik doğru başlangıcı var ya da nota yok"); continue
        g, n = yer[anahtar]
        tt = v.get("t")
        if tt is not None:
            if not (g["a"] + PAY <= tt <= g["b"] - PAY):
                hata.append(f"{anahtar}: {tt} çapa aralığının ({g['a']:.3f}, {g['b']:.3f}) dışında")
            sira = int(anahtar.rsplit("#", 1)[1]); parti = anahtar.rsplit("#", 1)[0]
            son.setdefault(parti, []).append((sira, tt))
        e = {"anahtar": anahtar, "midi": n["midi"], "t": tt, "kaynak": "baskinlik" if n["durum"] == "baskinlik" else "uyusmazlik",
             "kanit": v.get("kanit", "")}
        if v.get("neden"):
            e["neden"] = v["neden"]
        out.append(e)
    for parti, L in son.items():
        L.sort()
        for (s0, t0), (s1, t1) in zip(L, L[1:]):
            if t1 <= t0:
                hata.append(f"{parti}: sıra bozuk #{s0}@{t0} ≥ #{s1}@{t1}")
    if hata:
        print("\n".join(hata)); sys.exit(1)
    os.makedirs(os.path.dirname(os.path.abspath(cikti)), exist_ok=True)
    json.dump({"kayit": d["kayit"], "yontem": "tempo_etiket_capa.py: bağımsız çapalar arası, görselle (perde, E, H, akı)",
               "notalar": out}, open(cikti, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"{d['kayit']}: {len(out)} etiket, {sum(1 for e in out if e['t'] is not None)} başlangıç, "
          f"{sum(1 for e in out if e['t'] is None)} belirsiz")


if __name__ == "__main__":
    if sys.argv[1] == "levha":
        arg = sys.argv[5:]

        def secenek(ad):
            return arg[arg.index(ad) + 1] if ad in arg else None
        levha(sys.argv[2], sys.argv[3], sys.argv[4], set((secenek("--anahtar") or "").split(",")) - {""},
              secenek("--dokum"), secenek("--skor"))
    elif sys.argv[1] == "etiket":
        etiket(sys.argv[2], sys.argv[3], sys.argv[4])
    else:
        sys.exit(__doc__)
