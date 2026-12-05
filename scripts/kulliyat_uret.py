#!/usr/bin/env python3
"""Görev 7 Ek 1 §2.2: telifsiz test külliyatını tohumdan yeniden üretir (külliyat repoya girmez).

Kaynaklar: music21 corpus'undaki Bach koralleri (sabit commit; yalnız GitHub'dan seyrek klonlanır) ve prosedürel
parçalar (kulliyat_nota.prosedurel). Her parça için: nota JSON (ScoreCodec), MusicXML, doğru bilgisi (bilgi.json:
form, açılım, tempo işaretleri, eşlik, bağlar), isteğe bağlı gravür (Verovio + bozulma) ve sentetik kayıt
(4 senaryo + etiketler). Dev/test ayrımı parça kimliğinin özetiyle (%60/%40).

Çıktı düzeni: <cikti>/<dev|test>/<kimlik>/{nota.json, parca.musicxml, bilgi.json, gravur/, ses/}, <cikti>/manifest.json.

Kullanım:
  python3 scripts/kulliyat_uret.py                      # tam külliyat (testdata-ozel/kulliyat)
  python3 scripts/kulliyat_uret.py --bach 0 --pro 10 --ses 10 --gravur 10   # küçük alt küme
  python3 scripts/kulliyat_uret.py --duman              # commit edilen 5 parçalık duman alt kümesi (sessiz)
"""
import argparse, hashlib, json, os, random, subprocess, sys, time
from concurrent.futures import ProcessPoolExecutor

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kulliyat_nota as kn  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
VARSAYILAN_CIKTI = os.path.join(KOK, "testdata-ozel", "kulliyat")
DUMAN = os.path.join(KOK, "core", "src", "jvmTest", "resources", "kulliyat-duman")
MUSIC21_URL = "https://github.com/cuthbertLab/music21"
MUSIC21_COMMIT = "40e95ae567fe8b8e35317447dc74d5cdbb2fb83d"  # 18.11.2026
SURUM = 1
# Duman alt kümesi: çeşitliliği kapsayan 5 prosedürel parça: SATB eşlikli D.S. (3/4), TTBB D.S., SSA tempo
# değişimli, SATB eşlikli dolaplı tekrar, SATB eşlikli 6/8. Tohumlar külliyatın tohum aralığının (taban + i) dışında.
DUMAN_TOHUMLAR = [1, 11, 12, 17, 24]


def bach_indir(hedef):
    """music21 corpus'unun yalnız Bach klasörünü sabit commit'ten seyrek klonlar (ağ: yalnız GitHub)."""
    d = os.path.join(hedef, "music21")
    bach = os.path.join(d, "music21", "corpus", "bach")
    if os.path.isdir(bach) and os.listdir(bach):
        return bach
    os.makedirs(d, exist_ok=True)
    for a in (["init", "-q"], ["remote", "add", "origin", MUSIC21_URL], ["sparse-checkout", "set", "music21/corpus/bach"],
              ["fetch", "-q", "--depth", "1", "--filter=blob:none", "origin", MUSIC21_COMMIT], ["checkout", "-q", "FETCH_HEAD"]):
        subprocess.run(["git", "-C", d, *a], check=a[0] != "remote")
    return bach


def _tohum(taban, kimlik):
    return (taban * 1_000_003 + int(hashlib.sha1(kimlik.encode()).hexdigest()[:8], 16)) % (1 << 31)


def bilgi(p):
    """Doğru cevap (OMR ve form ölçütleri için): bütün sayılar parça modelinden."""
    acik = kn.acilim(p.form, len(p.olculer)) if p.form else list(range(1, len(p.olculer) + 1))
    sn, _ = kn.tempo_haritasi(p)
    baslar = p.olcu_baslari()

    def olcu(q):
        return max(i + 1 for i, b in enumerate(baslar) if b <= q + 1e-6)
    return {
        "kimlik": p.kimlik, "kaynak": p.kaynak, "kume": kn.kume(p.kimlik), "tohum": p.tohum, "dizilis": p.dizilis,
        "eslikli": p.eslikli, "ses_partileri": [l.ad for l in p.partiler if not l.eslik], "olcu_sayisi": len(p.olculer),
        "form": p.form, "acilim": acik,
        "tempolar": [{"olcu": olcu(q), "bpm": bpm, "metin": m, "sn": round(sn(q), 4)} for q, bpm, m in p.tempolar],
        "yorum": [{"olcu": olcu(q), "metin": m} for q, m in p.yorum],
        "fermatalar": [olcu(q) for q in p.fermatalar], "melizma": p.melizma_sayisi,
        "legato_nota": sum(1 for l in p.partiler for n in l.notalar if n.legato),
        "nota_sayisi": sum(len(l.notalar) for l in p.partiler if not l.eslik),
    }


def _yaz_json(yol, o):
    with open(yol, "w", encoding="utf-8") as f:
        json.dump(o, f, ensure_ascii=False, indent=None, separators=(",", ":"), sort_keys=False)
        f.write("\n")


def _parca(is_):
    """Tek parçanın bütün dosyaları (süreç havuzunda çalışır)."""
    tur, kaynak, kimlik, tohum, cikti, ses, gravur, sure_siniri = is_
    t0 = time.time()
    if tur == "bach":
        p = kn.bach_oku(open(kaynak, "rb").read(), kimlik, tohum)
        if p is None:
            return None
    else:
        p = kn.prosedurel(tohum)
    d = os.path.join(cikti, kn.kume(p.kimlik), p.kimlik)
    os.makedirs(d, exist_ok=True)
    _yaz_json(os.path.join(d, "nota.json"), kn.skor_json(p))
    with open(os.path.join(d, "parca.musicxml"), "w", encoding="utf-8") as f:
        f.write(kn.musicxml(p))
    b = bilgi(p)
    if gravur:
        import kulliyat_gravur as kg
        rnd = random.Random(tohum + 1)
        duzen = kg.duzen_rastgele(rnd, p)
        gd = os.path.join(d, "gravur")
        os.makedirs(gd, exist_ok=True)
        sayfalar = kg.sayfalari_ciz(p, duzen)
        for i, im in enumerate(sayfalar, 1):
            kg.boz(im, duzen["bozulma"], rnd).save(os.path.join(gd, f"sayfa-{i}.png"), optimize=False)
        duzen["sayfa_sayisi"] = len(sayfalar)
        _yaz_json(os.path.join(gd, "duzen.json"), duzen)
        b["gravur"] = duzen
    if ses:
        import kulliyat_ses as ks
        pf = ks.performans(p, tohum + 2, sure_siniri=sure_siniri)
        sd = os.path.join(d, "ses")
        os.makedirs(sd, exist_ok=True)
        for ad, x in pf.ses.items():
            ks.wav_yaz(os.path.join(sd, ad + ".wav"), x, pf.sr)
        _yaz_json(os.path.join(sd, "etiket.json"), pf.etiket)
        ek = ks.kesik_etiket(pf)  # K-047 a: yalnız X4 (A) okur; etiket.json değişmez
        if ek is not None:
            _yaz_json(os.path.join(sd, "etiket_kesik.json"), ek)
        b["ses"] = {"parti": pf.etiket["parti_ad"], "sure": pf.etiket["sure"], "hata_sayisi": sum(1 for n in pf.etiket["notalar"] if n["hata"])}
    _yaz_json(os.path.join(d, "bilgi.json"), b)
    return {"kimlik": p.kimlik, "kume": b["kume"], "kaynak": p.kaynak, "dizilis": p.dizilis, "eslikli": p.eslikli,
            "form": bool(p.form), "ses": bool(ses), "gravur": bool(gravur), "sure_sn": round(time.time() - t0, 2)}


def dilim_ayristir(metin):
    """"i/n" → (i, n); None → None. 0 ≤ i < n."""
    if not metin:
        return None
    i, n = (int(x) for x in metin.split("/"))
    if not (n >= 1 and 0 <= i < n):
        raise ValueError(f"--dilim i/n (0 ≤ i < n): {metin}")
    return i, n


def suz(gorevler, kume=None, yalniz=None, dilim=None):
    """CI dilimi: tam listenin (ses/gravür bayrakları tam listedeki sıraya göre zaten verilmiş) alt kümesi. Seçilen
    parçaların dosyaları tam üretimdekiyle bayt bayt aynıdır; yalnız hangi parçaların yazıldığı değişir.
    kume: dev|test; yalniz: ses|gravur (o bayrağı taşıyanlar); dilim: (i, n) süzülmüş listede i, i+n, i+2n, ..."""
    g = [x for x in gorevler if (kume is None or kn.kume(x[2]) == kume)
         and (yalniz is None or (x[5] if yalniz == "ses" else x[6]))]
    if dilim:
        g = g[dilim[0]::dilim[1]]
    return g


def uret(cikti, bach_dizin, bach_sayi, pro_sayi, ses_sayi, gravur_sayi, taban=2026, is_sayisi=2, sure_siniri=75.0, bach_kaynak=None,
         kume=None, yalniz=None, dilim=None):
    """Külliyatı üretir. ses_sayi/gravur_sayi: kaç parçaya ses ve gravür üretileceği (sıra deterministik; dev ve
    test kümesinden orantılı düşer, çünkü ayrım kimlik özetine bağlı). kume/yalniz/dilim verilirse yalnız o alt küme
    yazılır ([suz]); manifest.json o zaman yazılmaz (alt küme sayıları tam külliyatı anlatmaz), manifest-dilim.json yazılır."""
    t0 = time.time()
    os.makedirs(cikti, exist_ok=True)
    isler = []
    if bach_sayi and bach_dizin:
        dosyalar = sorted(f for f in os.listdir(bach_dizin) if f.endswith(".mxl"))
        for f in dosyalar:
            kimlik = "bach-" + f[:-4]
            isler.append(("bach", os.path.join(bach_dizin, f), kimlik, _tohum(taban, kimlik)))
    for i in range(pro_sayi):
        t = taban + i
        isler.append(("pro", None, f"pro-{t:05d}", t))
    # sıra: kimlik özetine göre karışık (ses/gravür alt kümesi iki kaynaktan da düşsün)
    isler.sort(key=lambda x: hashlib.sha1(f"{taban}:{x[2]}".encode()).hexdigest())
    bach_say = 0
    secili = []
    for x in isler:
        if x[0] == "bach":
            if bach_say >= bach_sayi:
                continue
            bach_say += 1
        secili.append(x)
    gorevler = [(*x, cikti, k < ses_sayi, k < gravur_sayi, sure_siniri) for k, x in enumerate(secili)]
    suzuldu = kume is not None or yalniz is not None or dilim is not None
    if suzuldu:
        gorevler = suz(gorevler, kume, yalniz, dilim)
    if is_sayisi > 1:
        with ProcessPoolExecutor(is_sayisi) as h:
            sonuc = list(h.map(_parca, gorevler))
    else:
        sonuc = [_parca(g) for g in gorevler]
    parcalar = [s for s in sonuc if s]
    manifest = {
        "surum": SURUM, "taban_tohum": taban, "music21": {"url": MUSIC21_URL, "commit": MUSIC21_COMMIT} if bach_sayi else None,
        "bach_kaynak": bach_kaynak, "sure_siniri_sn": sure_siniri,
        "sayilar": {"parca": len(parcalar), "bach": sum(p["kaynak"] == "bach" for p in parcalar),
                    "prosedurel": sum(p["kaynak"] == "prosedurel" for p in parcalar), "ses": sum(p["ses"] for p in parcalar),
                    "gravur": sum(p["gravur"] for p in parcalar), "dev": sum(p["kume"] == "dev" for p in parcalar),
                    "test": sum(p["kume"] == "test" for p in parcalar)},
        "uretim_sn": round(time.time() - t0, 1), "parcalar": parcalar,
    }
    # manifest'in belirlenimci kısmı (süreler hariç) ayrı özetlenir
    ozet = json.dumps([{k: v for k, v in p.items() if k != "sure_sn"} for p in parcalar], sort_keys=True)
    manifest["icerik_ozeti"] = hashlib.sha1(ozet.encode()).hexdigest()
    if suzuldu:
        manifest["dilim"] = {"kume": kume, "yalniz": yalniz, "dilim": f"{dilim[0]}/{dilim[1]}" if dilim else None}
    _yaz_json(os.path.join(cikti, "manifest-dilim.json" if suzuldu else "manifest.json"), manifest)
    return manifest


def duman(hedef=DUMAN):
    """Commit edilen duman alt kümesi: 5 prosedürel parça (telifsiz), ses dosyası yok (etiketler var)."""
    import kulliyat_ses as ks
    os.makedirs(hedef, exist_ok=True)
    for t in DUMAN_TOHUMLAR:
        p = kn.prosedurel(t)
        d = os.path.join(hedef, p.kimlik)
        os.makedirs(d, exist_ok=True)
        _yaz_json(os.path.join(d, "nota.json"), kn.skor_json(p))
        with open(os.path.join(d, "parca.musicxml"), "w", encoding="utf-8") as f:
            f.write(kn.musicxml(p))
        _yaz_json(os.path.join(d, "bilgi.json"), bilgi(p))
        _yaz_json(os.path.join(d, "etiket.json"), ks.performans(p, t + 2, sure_siniri=None, ses_uret=False).etiket)


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--cikti", default=VARSAYILAN_CIKTI)
    a.add_argument("--bach", type=int, default=10_000, help="en çok kaç koral (varsayılan: hepsi)")
    a.add_argument("--bach-dizin", help="hazır music21/corpus/bach klasörü (yoksa GitHub'dan indirilir)")
    a.add_argument("--pro", type=int, default=200, help="prosedürel parça sayısı")
    a.add_argument("--ses", type=int, default=160, help="sentetik kayıt üretilecek parça sayısı (test kümesi süre bütçesi ≤ 30 dk)")
    a.add_argument("--gravur", type=int, default=120, help="gravür (OMR) üretilecek parça sayısı (sayfa başına OMR ≈ 10–25 sn)")
    a.add_argument("--tohum", type=int, default=2026)
    a.add_argument("--is", dest="is_sayisi", type=int, default=2, help="paralel süreç sayısı")
    a.add_argument("--sure", type=float, default=75.0, help="kayıt süresi sınırı (sn)")
    a.add_argument("--duman", action="store_true", help="yalnız duman alt kümesini yaz (core/src/jvmTest/resources)")
    # CI dilimleri (sentetik-olcum.yml): tam listeden alt küme; seçilen parçalar tam üretimdekiyle bayt bayt aynı
    a.add_argument("--kume", choices=["dev", "test"], help="yalnız bu kümenin parçaları")
    a.add_argument("--yalniz", choices=["ses", "gravur"], help="yalnız sesi (ya da gravürü) üretilecek parçalar")
    a.add_argument("--dilim", help="i/n: süzülmüş listede her n parçadan i. sıradaki (0 tabanlı)")
    g = a.parse_args()
    if g.duman:
        duman()
        print(f"duman alt kümesi: {DUMAN}")
        return
    bach = None
    if g.bach > 0:
        bach = g.bach_dizin or bach_indir(os.path.join(g.cikti, "kaynak"))
    m = uret(g.cikti, bach, g.bach, g.pro, g.ses, g.gravur, g.tohum, g.is_sayisi, g.sure, bach_kaynak=bach and os.path.relpath(bach, KOK),
             kume=g.kume, yalniz=g.yalniz, dilim=dilim_ayristir(g.dilim))
    print(json.dumps(m["sayilar"], ensure_ascii=False), f"{m['uretim_sn']} sn", m["icerik_ozeti"])


if __name__ == "__main__":
    main()
