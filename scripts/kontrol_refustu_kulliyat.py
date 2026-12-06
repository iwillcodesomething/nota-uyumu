#!/usr/bin/env python3
"""K-076: "referans üstüne kayıt" külliyatı (ön-kayıt docs/olcumler/v5-refustu-onkayit.md §1). Telifsiz, sentetik; ağ yok.

Korist, hocanın referans kaydı hoparlörden çalarken üstüne söyler. Sentez, hata ekleme, eser havuzu ve dev/test ayrımı
`kontrol_kulliyat` (içe aktarılır; eser SHA-1 ile `kulliyat_nota.kume`) ve `kulliyat_ses` ile aynı. Çıktı
testdata-ozel/kontrol-refustu (commit edilmez; mevcut testdata-ozel/kontrol'e dokunulmaz):

  eserler/<eser>/nota.json
  <küme>/<örnek>/kayit.<m4a|ogg|wav>    koristin telefon kaydı (kodek zinciri sonrası)
  <küme>/<örnek>/referans.<wav|ogg>     uygulamaya verilen, ÇALINAN dosyanın kendisi (eşliksizde yok)
  <küme>/<örnek>/dogruluk.json          kontrol_kulliyat alanları + kayit_dosyasi, referans_dosyasi, refustu{}
  <küme>/manifest.json

Koşullar (`kosul`): refustu (%70; bunun %40'ı hatalı korist) | kulaklik (%10; sızıntı yok, referans verilir) | esliksiz
(%10; referans "hiçbir şey") | susar (%10; korist susar, yalnız referans çalar). Referans türleri: tek_parti_piyano,
tutti_piyano, partili_hoca, diger_partiler_piyano, yalniz_piyano. Hoca sesi koristten ayrı tohum (vibrato) ve tını (kaynak
tayf eğimi). Zincir: referans → hoparlör {telefon, bluetooth, dizüstü} (bant + hafif doyma) → oda (rt60 0,2–0,9; korist ve
hoparlör için ayrı tepki) → telefon mikrofonu (`kulliyat_ses.mikrofon`) → kodek {m4a/aac 64–128k, ogg/opus 24–32k, wav}.
Referans dosyası %30 opus. Saat kayması ±(0,01–0,1) %, ofset 0–20 sn, duraklatma (%20; 1–2 kez 2–10 sn, korist de susar),
geri sarma (%10; 5–20 sn geri, korist yeniden söyler). Hata ekleme: perde, oktav, eksik, fazla (ritim yok; ayrı iş).
Korist/referans düzeyi (mikrofonda, etkin güç) --duzey-min..--duzey-max (GEÇİCİ −6…+12 dB, ön-kayıt §1).

dogruluk.json `notalar[]`: kayıttaki her söyleyiş (geri sarmada aynı nota iki kez, `gecis` farklı); `kayit_bas/son` kayıt
saniyesi. Susar örneğinde `kayit_bas` null, `plan_bas` notanın çalındığı an. `refustu.referans_yeri`: referans dosyası
saniyesi = eser (çalınan) saniyesi + bas_bosluk_sn; ölçü başlarının referans saniyesi; `parcalar[]` kayıt ↔ referans ↔ eser
eşlemesi (referans_sn = referans_bas + (kayit_sn − kayit_bas) · hiz).

Belirlenimci (tohum; ffmpeg -bitexact). Kullanım:
  python3 scripts/kontrol_refustu_kulliyat.py --kume duman                       # 10 örnek (hızlı doğrulama)
  python3 scripts/kontrol_refustu_kulliyat.py --kume hepsi --dev 200 --test 120 --is 4   # tam (ağır; ölçüm kuyruğundan)
  python3 scripts/kontrol_refustu_kulliyat.py --kume dev-ek --dev-ek 400 --is 2           # kulaklık + eşliksiz ek dev

dev-ek (K-076, moderatör): yalnız kulaklık ve eşliksiz örnekler (dönüşümlü, %50/%50); dev ile aynı eser havuzu ve dev/test
ayrımı (test eserleri kullanılmaz; dev'in 33 eserinin hepsi döner), ayrı tohum (taban + 200 000 + i). Koşul içi tür, hatalı
oranı (%40) ve koşul dışı rastgele dağılımlar `tarif`/`ornek_uret` ile aynı. Mevcut kümelerin üretimi değişmez.

Eğitim / dışarıda tutulan bölmesi (dev ve dev-ek): ESER bazında, `bolme(eser)` = sha1("k076-bolme:" + eser) çift → egitim,
tek → dis. Küme kökünde bolme.json {örnek: "egitim"|"dis"} (dogruluk.json'a dokunulmaz); üretimden sonra yazılır, var olan
küme için yalnız bölme: `--yalniz-bolme --kume dev` (ses üretmez).

v3 külliyatı (`--surum 3`): üç üreteç düzeltmesi birlikte — giriş ilk tam notadan (`--giris-tam-nota`), FAZLA komşulardan
≥ 2 yarım ses (`--fazla-komsu-uzak`), yer doğruluğu payı ≥ %50 (`--yer-pay`); tohumlar, eserler ve bölme aynı. Varsayılan
(`--surum 1`) eski külliyatı bayt bayt üretir (manifest'te yalnız uretim_sn farkı). Ayrı dizine:
  python3 scripts/kontrol_refustu_kulliyat.py --surum 3 --cikti testdata-ozel/kontrol-refustu-v3 --kume hepsi --is 4

K-079 "son geçiş kazanır" (`--son-gecis`; `--surum 3` bunu da açar): geri sarmada aynı yazılı nota (nota_indeksi, olcu)
sonraki bir geçişte yeniden söylendiyse önceki geçişteki söyleyişi `onceki_gecis: true` ile işaretlenir; ölçüm
(KontrolRefustuTest) bu söyleyişlerin hatalarını yakalama paydasından çıkarır (ürün yalnız son geçişi değerlendirir).
Yalnız dogruluk.json değişir (refustu.son_gecis_kazanir + not bayrağı); ses ve öbür alanlar bayt bayt aynı.
"""
import argparse, hashlib, json, math, os, random, subprocess, sys, tempfile, time
from concurrent.futures import ProcessPoolExecutor

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kulliyat_nota as kn  # noqa: E402
import kulliyat_ses as ks  # noqa: E402
import kontrol_kulliyat as kk  # noqa: E402

SURUM = 1
SR = ks.SR
VARSAYILAN = os.path.join(kk.VERI, "kontrol-refustu")
REF_TURLERI = ["tek_parti_piyano", "tutti_piyano", "partili_hoca", "diger_partiler_piyano", "yalniz_piyano"]
KORIST_PARTILI = {"tek_parti_piyano", "tutti_piyano", "partili_hoca"}   # koristin partisi hoca sesiyle referansta
HATA_TURLERI = [t for t in kk.PERDE_TURLERI if t[0] not in ("GEC", "ERKEN")]
# 10'luk döngü: 7 refustu, 1 kulaklık, 1 eşliksiz, 1 susar
KOSUL_DONGUSU = ["refustu", "refustu", "kulaklik", "refustu", "refustu", "esliksiz", "refustu", "refustu", "susar", "refustu"]
HOPARLOR = {"telefon": ((300, 450), (6000, 8000), (2.0, 3.0)), "bluetooth": ((70, 120), (12000, 16000), (1.1, 1.6)),
            "dizustu": ((180, 280), (9000, 12000), (1.5, 2.2))}   # yüksek geçiren Hz, alçak geçiren Hz, doyma kazancı
KAYIT_KODEK = [("m4a", 0.45), ("ogg", 0.30), ("wav", 0.25)]
TAM_SINIR_SN = kk.TAM_SINIR_SN
HOCA_TOHUM = 0x40CA
# Yer doğruluğu (M-RU.1): notanın en az bu kadarı çalınan bir parçanın içindeyse o notanın ölçüsü yere girer. Eskiden yalnız
# parçaya tümüyle sığan notalar (notalar[] kuralı: bb ≥ eb, ss ≤ es − 0,05) sayılıyordu; korist parçanın kenarına kadar
# söylediği için %80–95'i söylenen kenar notası yerden düşüyor, aradaki es/uzun nota ile fark 2 ölçüye çıkıyordu
# (docs/olcumler/v5-refustu-yer-siniflama.md). notalar[] (nota puanlaması) değişmez.
YER_SOYLENEN_ORAN = 0.5
# duman: her koşul/tür ve duraklatma/geri sarma en az bir kez (zorla)
DUMAN = [
    {"kosul": "refustu", "tur": "tek_parti_piyano", "hatali": True, "duraklat": 1},
    {"kosul": "refustu", "tur": "tutti_piyano", "hatali": False, "geri": True},
    {"kosul": "refustu", "tur": "partili_hoca", "hatali": True, "ref_kodek": "ogg"},
    {"kosul": "refustu", "tur": "diger_partiler_piyano", "hatali": False},
    {"kosul": "refustu", "tur": "yalniz_piyano", "hatali": True, "duraklat": 2},
    {"kosul": "kulaklik", "tur": "tek_parti_piyano", "hatali": True},
    {"kosul": "esliksiz", "tur": None, "hatali": True},
    {"kosul": "susar", "tur": "tek_parti_piyano", "hatali": False},
    {"kosul": "susar", "tur": "tutti_piyano", "hatali": False, "geri": True},
    {"kosul": "refustu", "tur": "tek_parti_piyano", "hatali": False, "ref_kodek": "ogg"},
]


# ------------------------------------------------------------------ tarif

def tarif(i):
    """Küme içi i. örneğin koşulu, referans türü ve hatalı olup olmadığı (döngüsel, dengeli)."""
    kosul = KOSUL_DONGUSU[i % 10]
    blok = i // 10
    if kosul == "refustu":
        r = blok * 7 + KOSUL_DONGUSU[: i % 10].count("refustu")
        # her 5 ardışık refustu örneğinde tam 2 hatalı; hatalı olan tür blok blok döner (tür × hata dengeli)
        return {"kosul": kosul, "tur": REF_TURLERI[r % 5], "hatali": (r + r // 5) % 5 < 2}
    tur = None if kosul == "esliksiz" else REF_TURLERI[blok % 5]
    return {"kosul": kosul, "tur": tur, "hatali": kosul != "susar" and (blok + blok // 5) % 5 < 2}


EK_KOSULLAR = ["kulaklik", "esliksiz"]
EK_TOHUM = 200_000
BOLME_TUZ = "k076-bolme:"
BOLMELI = ("dev", "dev-ek")


def tarif_ek(i):
    """dev-ek: i çift → kulaklık, tek → eşliksiz; koşul içi sıra j için tür ve hatalı `tarif`teki blok kuralıyla aynı."""
    kosul, j = EK_KOSULLAR[i % 2], i // 2
    return {"kosul": kosul, "tur": None if kosul == "esliksiz" else REF_TURLERI[j % 5], "hatali": (j + j // 5) % 5 < 2}


def bolme(eser):
    """Eser bazında belirlenimci eğitim / dışarıda tutulan bölmesi."""
    return "dis" if int(hashlib.sha1((BOLME_TUZ + eser).encode("utf-8")).hexdigest(), 16) % 2 else "egitim"


def bolme_yaz(cikti, kume):
    """<küme>/bolme.json: {örnek: "egitim"|"dis"} (dogruluk.json'lardan; sıralı)."""
    kd = os.path.join(cikti, kume)
    b = {}
    for o in sorted(os.listdir(kd)):
        dy = os.path.join(kd, o, "dogruluk.json")
        if os.path.isfile(dy):
            with open(dy, encoding="utf-8") as f:
                b[o] = bolme(json.load(f)["eser"])
    kk._yaz_json(os.path.join(kd, "bolme.json"), b)
    print(f"bolme {kume}: egitim {sum(v == 'egitim' for v in b.values())}, dis {sum(v == 'dis' for v in b.values())}")
    return b


# ------------------------------------------------------------------ ses yardımcıları

def _ffmpeg(*args):
    subprocess.run(["ffmpeg", "-v", "error", "-nostdin", "-y", *args], check=True)


def kodla(x, yol, bicim, kbps):
    """float → dosya (wav 16 bit; m4a aac; ogg libopus 48 kHz). Belirlenimci (bitexact, üstveri yok)."""
    if bicim == "wav":
        ks.wav_yaz(yol, x, SR)
        return
    with tempfile.TemporaryDirectory() as td:
        w = os.path.join(td, "g.wav")
        ks.wav_yaz(w, x, SR)
        kod = ["-c:a", "aac", "-b:a", f"{kbps}k"] if bicim == "m4a" else ["-c:a", "libopus", "-b:a", f"{kbps}k", "-ar", "48000"]
        _ffmpeg("-i", w, "-map_metadata", "-1", *kod, "-fflags", "+bitexact", "-flags:a", "+bitexact", "-bitexact", yol)


def coz(yol, sr=SR):
    """Dosya → float64 (sr, tek kanal). wav kendi okuyucumuzla (ffmpeg'siz), öbürleri ffmpeg."""
    if yol.endswith(".wav"):
        import wave
        with wave.open(yol, "rb") as w:
            return np.frombuffer(w.readframes(w.getnframes()), dtype="<i2").astype(np.float64) / 32768.0
    p = subprocess.run(["ffmpeg", "-v", "error", "-nostdin", "-i", yol, "-ac", "1", "-ar", str(sr), "-f", "f32le", "-"],
                       check=True, capture_output=True)
    return np.frombuffer(p.stdout, dtype="<f4").astype(np.float64)


def hoparlor(x, hp, lp, doyma):
    """Küçük hoparlör: 2. derece yüksek geçiren + dik alçak geçiren, sonra tanh hafif doyma."""
    N = len(x)
    L = ks._L(N)
    f = np.fft.rfftfreq(L, 1 / SR) + 1e-3
    H = (f / hp) ** 2 / np.sqrt(1 + (f / hp) ** 4) / np.sqrt(1 + (f / lp) ** 8)
    y = np.fft.irfft(np.fft.rfft(x, L) * H, L)[:N]
    y /= (np.max(np.abs(y)) or 1.0)
    return np.tanh(doyma * y) / math.tanh(doyma)


def _guc(x):
    return ks._aktif_guc(x, SR) or 1e-12


# ------------------------------------------------------------------ referans dosyası

def referans_uret(eser, korist_lid, tur, rh, lead):
    """Hocanın referans kaydı (eser zamanı + lead). Dönüş (float, içerik listesi, hoca bilgisi)."""
    sure = min(eser.sure, TAM_SINIR_SN) + lead + 0.5
    N = int(sure * SR)
    egim = rh.uniform(0.55, 1.1)            # korist 0,8; hoca tınısı farklı
    hoca, icerik, sesler = {}, [], []

    def vokal(l):
        sar = ks.Sarkici.rastgele(rh, ks.tini_ad(l["ad"]))
        sar.kayma_cent_dk = 0.0
        nl = kk._notalar_uret(eser, l["id"], sar, sar.tohum)
        ns = [ks.SesNota(c["midi"], c["bas"] + lead, c["son"] + lead, c["sesli"], c["dogal"], c["legato"], c["sozlu"])
              for c in nl if c["bas"] + lead < sure - 0.1]
        hoca[l["ad"]] = dict(sar.sozluk(), egim=round(egim, 3))
        return ks.sentezle(ns, sar, SR, np.random.default_rng(sar.tohum), sure, egim=egim)[:N]

    def piyano(lidler):
        ns = []
        for l in eser.skor["partiler"]:
            if l["id"] in lidler:
                ns += [ks.SesNota(m, eser.esle(b) + lead, eser.esle(b + d) + lead - 0.04) for (m, b, d, *_r) in eser.notalar[l["id"]]
                       if eser.esle(b) + lead < sure - 0.1]
        return ks.eslik_sentezle(ns, SR, sure)[:N] if ns else np.zeros(N)

    vokaller = eser.partiler
    eslik_lid = [l["id"] for l in eser.skor["partiler"] if l["parti"] == kn.ESLIK]
    if tur == "tek_parti_piyano":
        sec_v = [l for l in vokaller if l["id"] == korist_lid]
        pi = [l["id"] for l in vokaller] + eslik_lid
    elif tur == "tutti_piyano":
        sec_v, pi = list(vokaller), [l["id"] for l in vokaller] + eslik_lid
    elif tur == "partili_hoca":
        sec_v, pi = list(vokaller), []
    elif tur == "diger_partiler_piyano":
        sec_v = [l for l in vokaller if l["id"] != korist_lid]
        pi = [l["id"] for l in vokaller if l["id"] != korist_lid] + eslik_lid
    else:  # yalniz_piyano
        sec_v, pi = [], [l["id"] for l in vokaller] + eslik_lid
    ref = np.zeros(N)
    for l in sec_v:
        v = vokal(l)
        db = rh.uniform(-1.5, 1.5)      # partiler arası küçük düzey farkı
        ref += v * math.sqrt(10 ** (db / 10) / _guc(v)) * 0.1
        icerik.append({"tur": "hoca", "parti": l["ad"], "koristin_partisi": l["id"] == korist_lid, "db": round(db, 2)})
    if pi:
        p = piyano(set(pi))
        if sec_v:
            db = rh.uniform(-8.0, -3.0)
            p *= math.sqrt(_guc(ref) * 10 ** (db / 10) / _guc(p))
        else:
            db = 0.0
        ref += p
        icerik.append({"tur": "piyano", "partiler": [l["ad"] for l in eser.skor["partiler"] if l["id"] in pi], "db": round(db, 2),
                       "koristin_partisi": korist_lid in pi})
    ref *= 0.8 / (np.max(np.abs(ref)) or 1.0)
    return ref, icerik, hoca


def yer_secimi(adaylar, esik=YER_SOYLENEN_ORAN):
    """adaylar: [(oran, nota sözlüğü)] (oran: notanın bir parçanın içinde kalan payı). Payı ≥ esik olan notalardan en küçük
    ve en büyük ölçülü iki nota (ilk, son); hiçbiri yoksa None."""
    secilen = [c for o, c in adaylar if o >= esik - 1e-9]
    if not secilen:
        return None
    return min(secilen, key=lambda c: c["olcu"]), max(secilen, key=lambda c: c["olcu"])


def parca_payi(bb, ss, eb, es):
    """[bb, ss] notasının [eb, es] parçası içinde kalan payı (0–1)."""
    if ss <= bb:
        return 1.0 if eb <= bb <= es else 0.0
    return max(0.0, min(ss, es) - max(bb, eb)) / (ss - bb)


# ------------------------------------------------------------------ çalma planı

def calma_plani(r, eser_sure, lead, ref_len, kapsam, duraklat, geri, oynatici):
    """Parçalar [{kayit_bas, referans_bas, referans_son}], duraklatmalar, geri sarmalar, hız, ofset, kayıt süresi."""
    hiz = 1.0
    if oynatici:
        hiz = 1.0 + r.choice([-1, 1]) * r.uniform(0.0001, 0.001)
    ofset = r.uniform(0.0, 20.0) if oynatici else r.uniform(0.3, 2.0)
    icerik_son = min(eser_sure, TAM_SINIR_SN) + lead      # referansta müziğin bittiği yer (sonrası sessiz kuyruk)
    if kapsam == "tam" or eser_sure - 1.0 <= kk.KISMI_MIN + 4:
        p0, L = 0.0 if oynatici else lead, icerik_son - (0.0 if oynatici else lead)
    else:
        L = r.uniform(kk.KISMI_MIN, min(kk.KISMI_MAX, eser_sure - 3.0))
        p0 = r.uniform(lead, max(lead, icerik_son - L - 0.5))
    olay = []
    for _ in range(duraklat):
        olay.append((r.uniform(0.15, 0.85) * L, "dur", r.uniform(2.0, 10.0)))
    geri_sn = 0.0
    if geri:
        geri_sn = r.uniform(5.0, 20.0)
        olay.append((r.uniform(0.4, 0.8) * L, "geri", geri_sn))
    olay.sort()
    # olaylar arası ≥ 2 sn (çok kısa parça olmasın)
    temiz = []
    for o in olay:
        if not temiz or o[0] - temiz[-1][0] >= 2.0:
            temiz.append(o)
    parcalar, duraklar, geriler = [], [], []
    t, cur, oynanan = ofset, p0, 0.0
    Lplay = L + geri_sn            # geri sarılan bölüm yeniden çalınır; referansın kapsadığı süre ≈ L
    for u, tip, v in temiz:
        n = u - oynanan
        if n <= 0.5:
            continue
        son = min(cur + n, ref_len)
        parcalar.append({"kayit_bas": t, "referans_bas": cur, "referans_son": son})
        t += (son - cur) / hiz
        oynanan += son - cur
        cur = son
        if tip == "dur":
            duraklar.append({"kayit_bas": round(t, 4), "sure_sn": round(v, 3)})
            t += v
        else:
            yeni = max(0.0, cur - v)
            ara = r.uniform(0.3, 1.5)              # sarma sırasında çalar sessiz
            geriler.append({"kayit_sn": round(t, 4), "referans_den": round(cur, 4), "referans_e": round(yeni, 4),
                            "geri_sn": round(cur - yeni, 3), "sessiz_sn": round(ara, 3)})
            t += ara
            cur = yeni
    kalan = Lplay - oynanan
    son = min(cur + max(0.5, kalan), ref_len)
    parcalar.append({"kayit_bas": t, "referans_bas": cur, "referans_son": son})
    t += (son - cur) / hiz
    sure = t + r.uniform(0.5, 2.0)
    for p in parcalar:
        p["kayit_son"] = p["kayit_bas"] + (p["referans_son"] - p["referans_bas"]) / hiz
    return parcalar, duraklar, geriler, hiz, (parcalar[0]["kayit_bas"]), sure


def calinan_sinyal(ref, parcalar, hiz, N):
    """Kayıt zaman çizgisinde çaların çıkışı (saat kayması: referans konumu hiz ile ilerler; parça uçlarında 10 ms geçiş)."""
    y = np.zeros(N)
    idx = np.arange(len(ref))
    for p in parcalar:
        n0 = int(round(p["kayit_bas"] * SR))
        n1 = min(N, int(round(p["kayit_son"] * SR)))
        if n1 <= n0:
            continue
        poz = p["referans_bas"] * SR + np.arange(n1 - n0) * hiz
        seg = np.interp(poz, idx, ref, right=0.0)
        k = min(int(0.01 * SR), (n1 - n0) // 2)
        if k:
            w = 0.5 - 0.5 * np.cos(np.linspace(0, np.pi, k))
            seg[:k] *= w
            seg[-k:] *= w[::-1]
        y[n0:n1] += seg
    return y


# ------------------------------------------------------------------ örnek

def son_gecis_isaretle(notalar):
    """K-079: aynı (nota_indeksi, olcu) daha sonraki bir geçişte de varsa önceki söyleyişe `onceki_gecis: true`.
    İşaretlenen söyleyiş sayısını döndürür; listeyi yerinde değiştirir (başka alana dokunmaz)."""
    son = {}
    for n in notalar:
        k = (n["nota_indeksi"], n["olcu"])
        son[k] = max(son.get(k, -1), n["gecis"])
    say = 0
    for n in notalar:
        if n["gecis"] < son[(n["nota_indeksi"], n["olcu"])]:
            n["onceki_gecis"] = True
            say += 1
    return say


def ornek_uret(eser, ornek_id, kume, tr, tohum, hata_kaydir, duzey, od, zorla=None):
    """Bir örnek: (dogruluk dict, kayıt float, kayıt (biçim, kbps), referans (biçim, kbps)). Referans dosyası [od]'a yazılır;
    hoparlörden çalınan sinyal o dosyanın çözülmüş halidir (opus referansta kodek izi sızıntıda da var)."""
    zorla = zorla or {}
    kosul, tur, hatali = tr["kosul"], tr["tur"], tr["hatali"]
    # --giris-tam-nota (K-076 teşhis, docs/olcumler/v5-refustu-kacan.md): korist parçanın başlangıcından ÖNCE başlamış notayı
    # söylemez, ilk tam notadan girer (kesik baş parçası etiketsiz ve yer dışında kalıyordu). Kapalıyken bayt bayt eskisi.
    giris_tam = bool(tr.get("giris_tam"))
    # --fazla-komsu-uzak (aynı belge §8): FAZLA perdesi komşu notalardan ≥ 2 yarım ses uzak. Kapalıyken bayt bayt eskisi.
    fazla_uzak = bool(tr.get("fazla_uzak"))
    # yer kuralı (docs/olcumler/v5-refustu-yer-siniflama.md B1): yer, payının ≥ YER_SOYLENEN_ORAN'ı bir parçada kalan notalardan.
    # Kapalıyken eski kural (yalnız parçaya tümüyle sığan notalar), bayt bayt eskisi.
    yer_pay = bool(tr.get("yer_pay"))
    # K-079 (--son-gecis): geri sarmada önceki geçişin söyleyişi işaretlenir (yalnız etiket; ses değişmez)
    son_gecis = bool(tr.get("son_gecis"))
    rnd = random.Random(tohum)
    nrng = np.random.default_rng(tohum)
    rh = random.Random(tohum ^ HOCA_TOHUM)
    hedef = rnd.choice(eser.partiler)
    sar = ks.Sarkici.rastgele(rnd, ks.tini_ad(hedef["ad"]))
    sar.kayma_cent_dk = 0.0
    ortam = ks.Ortam.rastgele(rnd)
    ortam.snr_db = rnd.uniform(28, 40)
    ortam.rt60 = rnd.uniform(0.2, 0.9)
    ortam.drr_db = rnd.uniform(0.0, 8.0)          # telefon korist ağzına yakın
    oynatici = kosul != "esliksiz"
    kulaklik = kosul == "kulaklik"
    susar = kosul == "susar"
    kapsam = "tam" if rnd.random() < 0.3 else "kismi"
    duraklat = (1 + (rnd.random() < 0.5)) if (oynatici and rnd.random() < 0.20) else 0
    geri = oynatici and rnd.random() < 0.10
    if "duraklat" in zorla:
        duraklat = zorla["duraklat"]
    if "geri" in zorla:
        geri = zorla["geri"]
    h_ad = rnd.choice(sorted(HOPARLOR))
    (hp0, hp1), (lp0, lp1), (d0, d1) = HOPARLOR[h_ad]
    hop = {"tur": h_ad, "yuksek_geciren_hz": round(rnd.uniform(hp0, hp1), 1), "alcak_geciren_hz": round(rnd.uniform(lp0, lp1), 1),
           "doyma": round(rnd.uniform(d0, d1), 3)}
    hop_drr = rnd.uniform(-4.0, 4.0)
    u = rnd.random()
    k_bicim = "m4a" if u < KAYIT_KODEK[0][1] else ("ogg" if u < KAYIT_KODEK[0][1] + KAYIT_KODEK[1][1] else "wav")
    k_kbps = rnd.choice([64, 96, 128]) if k_bicim == "m4a" else (rnd.randint(24, 32) if k_bicim == "ogg" else None)
    r_bicim = "ogg" if rnd.random() < 0.30 else "wav"
    r_bicim = zorla.get("ref_kodek", r_bicim)
    r_kbps = rnd.randint(24, 32) if r_bicim == "ogg" else None
    duzey_db = rnd.uniform(*duzey)
    lead = rh.uniform(0.3, 2.0) if oynatici else 0.0

    # ---- referans (çalınan dosya; çalınan sinyal = dosyanın çözülmüş hali)
    ref = icerik = hoca = None
    ref_len = min(eser.sure, TAM_SINIR_SN) + lead + 0.5
    if oynatici:
        ref, icerik, hoca = referans_uret(eser, hedef["id"], tur, rh, lead)
        ref_yol = os.path.join(od, f"referans.{r_bicim}")
        kodla(ref, ref_yol, r_bicim, r_kbps)
        ref = coz(ref_yol)
        ref_len = len(ref) / SR
    parcalar, duraklar, geriler, hiz, ofset, Lrec = calma_plani(rnd, eser.sure, lead, ref_len, kapsam, duraklat, geri, oynatici)
    N = int(Lrec * SR)

    def kayda(e):
        """eser saniyesi → [(parça, kayıt saniyesi)] (geri sarmada birden çok)."""
        out = []
        for k, p in enumerate(parcalar):
            rs = e + lead
            if p["referans_bas"] <= rs <= p["referans_son"]:
                out.append((k, p["kayit_bas"] + (rs - p["referans_bas"]) / hiz))
        return out

    # ---- korist
    nl = kk._notalar_uret(eser, hedef["id"], sar, sar.tohum)
    e0 = min(p["referans_bas"] for p in parcalar) - lead
    e1 = max(p["referans_son"] for p in parcalar) - lead
    if hatali:
        kk._hata_ekle(nl, rnd, hata_kaydir, e0, e1, turler=HATA_TURLERI, fazla_komsu_uzak=fazla_uzak)
    notalar_s, notalar_d, fazla, yer_aday = [], [], [], []
    for k, p in enumerate(parcalar):
        eb, es = p["referans_bas"] - lead, p["referans_son"] - lead

        def m(e, p=p):
            return p["kayit_bas"] + (e + lead - p["referans_bas"]) / hiz
        ilk = True
        for c in nl:
            bb, ss = (c["bas"], c["son"]) if c["var"] else (c["plan_bas"], c["plan_son"])
            pay = parca_payi(bb, ss, eb, es)
            if pay > 0:
                yer_aday.append((pay, {"olcu": c["olcu"], "yazili_olcu": c["yazili_olcu"], "nota_indeksi": c["yazili_nota"]}))
            if c["var"] and ss > eb + 0.02 and bb < es - 0.02 and not susar and not (giris_tam and bb < eb):
                b, s = max(m(c["bas"]), p["kayit_bas"]), min(m(c["son"]), p["kayit_son"])
                hc = c["hata"].get("cent", 0.0) if c["hata"] else 0.0
                notalar_s.append(ks.SesNota(c["midi"], b, s, c["sesli"], c["dogal"] + hc, c["legato"] and not ilk, c["sozlu"]))
                ilk = False
                if c.get("fazla"):
                    f = c["fazla"]
                    fb, fs = m(f["bas"]), min(m(f["son"]), p["kayit_son"])
                    if fs - fb > 0.05 and f["bas"] >= eb:
                        notalar_s.append(ks.SesNota(f["midi"], fb, fs, c["sesli"], c["dogal"], False, True))
                        fazla.append({"ardindan_nota": c["yazili_nota"], "midi": f["midi"], "kayit_bas": round(fb, 4),
                                      "kayit_son": round(fs, 4), "gecis": k})
            if bb >= eb and ss <= es - 0.05:
                hc = c["hata"].get("cent", 0.0) if c["hata"] else 0.0
                hata = dict(c["hata"]) if c["hata"] else ({"tur": "FAZLA_NOTA"} if c.get("fazla_hata") else None)
                sung = c["var"] and not susar
                notalar_d.append({
                    "nota_indeksi": c["yazili_nota"], "olcu": c["olcu"], "yazili_olcu": c["yazili_olcu"], "midi": c["midi"],
                    "kayit_bas": round(m(c["bas"]), 4) if sung else None, "kayit_son": round(m(c["son"]), 4) if sung else None,
                    "plan_bas": round(m(c["plan_bas"]), 4), "hata": None if susar else hata,
                    "etkilenen": bool(c["etkilenen"]) and not susar,
                    "perde_cent": round(c["dogal"] + hc, 2) if sung else None, "ton_cent": 0.0,
                    "zaman_sapma_ms": round((c["bas"] - c["plan_bas"]) * 1000.0, 1) if sung else None,
                    "kisa": bool(sung and (c["son"] - c["bas"]) < 0.12), "bag": bool(c["bag"] or c["legato"]), "gecis": k,
                    "tekrar": any(q["nota_indeksi"] == c["yazili_nota"] and q["olcu"] == c["olcu"] for q in notalar_d)})
    notalar_s.sort(key=lambda n: n.bas)
    if son_gecis:
        son_gecis_isaretle(notalar_d)
    xk = np.zeros(N)
    if notalar_s:
        xk = ks.sentezle(notalar_s, sar, SR, np.random.default_rng(sar.tohum), Lrec)[:N]
        xk = np.pad(xk, (0, N - len(xk)))
        xk = ks._evrisim(xk, ks.oda_tepkisi(ortam.rt60, SR, nrng, ortam.drr_db))

    # ---- sızıntı (hoparlör → oda → mikrofon)
    xh = np.zeros(N)
    if oynatici and not kulaklik:
        calan = calinan_sinyal(ref, parcalar, hiz, N)
        calan = hoparlor(calan, hop["yuksek_geciren_hz"], hop["alcak_geciren_hz"], hop["doyma"])
        xh = ks._evrisim(calan, ks.oda_tepkisi(ortam.rt60, SR, nrng, hop_drr))
        if susar:
            xh *= math.sqrt(0.01 / _guc(xh))
        else:
            xh *= math.sqrt(_guc(xk) / 10 ** (duzey_db / 10) / _guc(xh))
    x = xk + xh
    x = ks.gurultu_ekle(x + 1e-9 * nrng.normal(size=N), ortam.snr_db, nrng, SR)
    x = ks.mikrofon(x, ortam, SR)
    kayit = x * (0.5 / (np.max(np.abs(x)) or 1.0))

    # ---- doğruluk
    if notalar_d:
        eski = (min(notalar_d, key=lambda c: c["olcu"]), max(notalar_d, key=lambda c: c["olcu"]))
        ilk_n, son_n = (yer_secimi(yer_aday) or eski) if yer_pay else eski
        p0 = parcalar[0]
        yer = {"var": True, "olcu_bas": ilk_n["olcu"], "olcu_son": son_n["olcu"], "yazili_olcu_bas": ilk_n["yazili_olcu"],
               "yazili_olcu_son": son_n["yazili_olcu"], "olcu_eslemesi": eser.yazili_olcu,
               "kayit_basi_calinan_sn": round(p0["referans_bas"] - lead - p0["kayit_bas"] * hiz, 3),
               "ilk_nota": ilk_n["nota_indeksi"], "son_nota": son_n["nota_indeksi"]}
        if yer_pay:
            yer["kural"] = f"pay>={YER_SOYLENEN_ORAN}"
    else:
        yer = {"var": False, "kaynak_eser": eser.p.kimlik, "kaynak_parti": hedef["ad"]}
    tur_say = {}
    for n in notalar_d:
        if n["hata"]:
            tur_say[n["hata"]["tur"]] = tur_say.get(n["hata"]["tur"], 0) + 1
    korist_partisi = bool(icerik and any(c["koristin_partisi"] and c["tur"] == "hoca" for c in icerik))
    refustu = {
        "tur": tur if oynatici else "yok", "icerik": icerik, "koristin_partisi_var": korist_partisi,
        "piyano_koristin_partisini_calar": bool(icerik and any(c["tur"] == "piyano" and c["koristin_partisi"] for c in icerik)),
        "hoparlor": None if (kulaklik or not oynatici) else hop,
        "oda": {"rt60": round(ortam.rt60, 3), "korist_drr_db": round(ortam.drr_db, 2),
                "hoparlor_drr_db": None if (kulaklik or not oynatici) else round(hop_drr, 2)},
        "kodek": {"kayit": {"bicim": k_bicim, "kbps": k_kbps}, "referans": {"bicim": r_bicim, "kbps": r_kbps} if oynatici else None},
        "duzey_db": round(duzey_db, 2) if (oynatici and not kulaklik and not susar) else None,
        "duzey_araligi_db": list(duzey), "saat_kaymasi": round(hiz - 1.0, 7), "ofset_sn": round(ofset, 4) if oynatici else None,
        "duraklatmalar": duraklar, "geri_sarmalar": geriler, "kulaklik": kulaklik, "korist_susar": susar,
        "referans_yeri": None if not oynatici else {
            "bas_bosluk_sn": round(lead, 4),
            "olcu_basi_referans_sn": [round(eser.esle(b) + lead, 4) for (_e, b, _s, _mi) in eser.olculer],
            "parcalar": [{"kayit_bas": round(p["kayit_bas"], 4), "kayit_son": round(p["kayit_son"], 4),
                          "referans_bas": round(p["referans_bas"], 4), "referans_son": round(p["referans_son"], 4),
                          "eser_bas": round(p["referans_bas"] - lead, 4), "eser_son": round(p["referans_son"] - lead, 4), "hiz": hiz}
                         for p in parcalar]},
        "hoca": hoca,
    }
    if giris_tam:
        refustu["giris_tam_nota"] = True
    if fazla_uzak:
        refustu["fazla_komsu_uzak"] = True
    if yer_pay:
        refustu["yer_pay"] = YER_SOYLENEN_ORAN
    if son_gecis:
        refustu["son_gecis_kazanir"] = True
    d = {
        "surum": tr.get("surum", SURUM), "ornek": ornek_id, "kume": kume, "eser": eser.p.kimlik, "parti": hedef["ad"], "parti_id": hedef["id"],
        "kosul": kosul, "kapsam": kapsam, "hatali": bool(hatali), "tohum": tohum, "sr": SR, "sure_sn": round(Lrec, 3), "yer": yer,
        "ton": {"kayma_cent": 0.0, "egim_cent_dk": 0.0}, "eslik": None, "gurultu": None, "ortam": ortam.sozluk(),
        "sarkici": sar.sozluk(), "zaman_modeli": {"ad": kk.ZAMAN_MODELI, "sigma_ms": round(kk._zaman_sigma_sn(sar) * 1000, 1)},
        "kayit_dosyasi": f"kayit.{k_bicim}", "referans_dosyasi": f"referans.{r_bicim}" if oynatici else None,
        "notalar": notalar_d, "fazla_notalar": [] if susar else fazla, "bolum_hatalari": [],
        "ozet": {"nota": len(notalar_d), "hata_sayilari": tur_say, "kisa_nota": sum(1 for n in notalar_d if n["kisa"])},
        "refustu": refustu,
    }
    return d, kayit, (k_bicim, k_kbps), (r_bicim, r_kbps)


# ------------------------------------------------------------------ iş

def _is(is_):
    (ornek_id, kume, kaynak, tr, tohum, hata_kaydir, taban, cikti, duzey) = is_
    t0 = time.time()
    eser = kk._yukle(taban, kaynak)
    if eser is None:
        return None
    od = os.path.join(cikti, kume, ornek_id)
    os.makedirs(od, exist_ok=True)
    ed = os.path.join(cikti, "eserler", eser.p.kimlik)
    os.makedirs(ed, exist_ok=True)
    if not os.path.exists(os.path.join(ed, "nota.json")):
        kk._yaz_json(os.path.join(ed, "nota.json"), eser.skor)
    for f in os.listdir(od):       # önceki koşudan kalan (başka uzantılı) dosyalar
        os.remove(os.path.join(od, f))
    d, kayit, (kb, kk_), _ = ornek_uret(eser, ornek_id, kume, tr, tohum, hata_kaydir, duzey, od, tr.get("zorla"))
    kodla(kayit, os.path.join(od, d["kayit_dosyasi"]), kb, kk_)
    kk._yaz_json(os.path.join(od, "dogruluk.json"), d)
    r = d["refustu"]
    return {"ornek": ornek_id, "kume": kume, "eser": d["eser"], "kosul": d["kosul"], "tur": r["tur"], "hatali": d["hatali"],
            "kapsam": d["kapsam"], "sure_sn": d["sure_sn"], "nota": d["ozet"]["nota"], "hata_sayilari": d["ozet"]["hata_sayilari"],
            "kayit_kodek": r["kodek"]["kayit"]["bicim"], "referans_kodek": (r["kodek"]["referans"] or {}).get("bicim"),
            "hoparlor": (r["hoparlor"] or {}).get("tur"), "duzey_db": r["duzey_db"], "duraklatma": len(r["duraklatmalar"]),
            "geri_sarma": len(r["geri_sarmalar"]), "koristin_partisi_var": r["koristin_partisi_var"],
            "uretim_sn": round(time.time() - t0, 2)}


def is_listesi(g, kaynaklar):
    isler = []
    giris_tam = bool(getattr(g, "giris_tam_nota", False))
    fazla_uzak = bool(getattr(g, "fazla_komsu_uzak", False))
    yer_pay = bool(getattr(g, "yer_pay", False))
    son_gecis = bool(getattr(g, "son_gecis", False))
    surum = getattr(g, "surum", SURUM)

    def tr_of(tr):
        ek = {**({"giris_tam": True} if giris_tam else {}), **({"fazla_uzak": True} if fazla_uzak else {}),
              **({"yer_pay": True} if yer_pay else {}), **({"son_gecis": True} if son_gecis else {}),
              **({"surum": surum} if surum != SURUM else {})}
        return dict(tr, **ek) if ek else tr
    per = {"dev": [k for k in kaynaklar if kn.kume(k[0]) == "dev"], "test": [k for k in kaynaklar if kn.kume(k[0]) == "test"]}
    duzey = (g.duzey_min, g.duzey_max)
    if g.kume == "duman":
        havuz_d = [k for k in kaynaklar if k[1] == "pro"][:3] + [k for k in kaynaklar if k[1] == "bach"][:3]
        havuz_d = havuz_d or kaynaklar
        for i in range(g.duman):
            z = dict(DUMAN[i % len(DUMAN)])
            tr = {"kosul": z.pop("kosul"), "tur": z.pop("tur"), "hatali": z.pop("hatali"), "zorla": z}
            isler.append((f"rd-{i:03d}", "duman", havuz_d[(i * 2 + 1) % len(havuz_d)], tr_of(tr), g.tohum + 90_000 + i, i * 3, g.tohum,
                          g.cikti, duzey))
        return isler
    if g.kume == "dev-ek":
        eserler = per["dev"]
        if not eserler:
            raise SystemExit(f"dev-ek kümesi için eser yok (Bach dizini: {g.bach_dizin})")
        for i in range(g.dev_ek):
            j = i // 2
            isler.append((f"re-{i:04d}", "dev-ek", eserler[(j * 7 + 3 * (i % 2)) % len(eserler)], tr_of(tarif_ek(i)),
                          g.tohum + EK_TOHUM + i, i * 5, g.tohum, g.cikti, duzey))
        return isler
    for kume, sayi in (("dev", g.dev if g.kume in ("dev", "hepsi") else 0), ("test", g.test if g.kume in ("test", "hepsi") else 0)):
        eserler = per[kume]
        if sayi and not eserler:
            raise SystemExit(f"{kume} kümesi için eser yok (Bach dizini: {g.bach_dizin})")
        for i in range(sayi):
            isler.append((f"r{kume[0]}-{i:04d}", kume, eserler[(i * 3 + 1) % len(eserler)], tr_of(tarif(i)),
                          g.tohum + 1000 * (kume == "test") + i, i * 5, g.tohum, g.cikti, duzey))
    return isler


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--cikti", default=VARSAYILAN)
    a.add_argument("--bach-dizin", default=kk.BACH)
    a.add_argument("--pro", type=int, default=60)
    a.add_argument("--kume", default="duman", choices=["dev", "test", "hepsi", "duman", "dev-ek"])
    a.add_argument("--dev", type=int, default=200)
    a.add_argument("--test", type=int, default=120)
    a.add_argument("--duman", type=int, default=10)
    a.add_argument("--dev-ek", dest="dev_ek", type=int, default=400, help="dev-ek örnek sayısı (yarısı kulaklık, yarısı eşliksiz)")
    a.add_argument("--yalniz-bolme", action="store_true", help="ses üretme; var olan dev / dev-ek için bolme.json yaz")
    a.add_argument("--tohum", type=int, default=7076)
    a.add_argument("--is", dest="is_sayisi", type=int, default=2)
    a.add_argument("--duzey-min", type=float, default=-6.0, help="korist/referans düzeyi alt sınır dB (GEÇİCİ; ön-kayıt §1)")
    a.add_argument("--duzey-max", type=float, default=12.0, help="korist/referans düzeyi üst sınır dB (GEÇİCİ)")
    a.add_argument("--giris-tam-nota", action="store_true",
                   help="korist parça başından önce başlamış (kesik) notayı söylemez, ilk tam notadan girer (K-076 teşhisi; "
                        "varsayılan kapalı: mevcut kümeler bayt bayt aynı)")
    a.add_argument("--fazla-komsu-uzak", action="store_true",
                   help="FAZLA perdesi komşu notalardan >= 2 yarım ses uzak (K-076 teşhisi; varsayılan kapalı: bayt bayt aynı)")
    a.add_argument("--yer-pay", action="store_true",
                   help="yer doğruluğu payı >= %%50 parçada kalan notalardan (K-076 yer B1; varsayılan kapalı: bayt bayt aynı)")
    a.add_argument("--son-gecis", action="store_true",
                   help="K-079: geri sarmada önceki geçişin söyleyişini onceki_gecis ile işaretle (yalnız etiket; varsayılan "
                        "kapalı: bayt bayt aynı)")
    a.add_argument("--surum", type=int, default=SURUM, choices=[SURUM, 3],
                   help="3: v3 külliyatı = --giris-tam-nota + --fazla-komsu-uzak + --yer-pay + --son-gecis (dogruluk/manifest surum 3); "
                        f"varsayılan {SURUM}: eski külliyat bayt bayt")
    g = a.parse_args()
    if g.surum == 3:
        g.giris_tam_nota = g.fazla_komsu_uzak = g.yer_pay = g.son_gecis = True
    if g.yalniz_bolme:
        for kume in (BOLMELI if g.kume == "hepsi" else (g.kume,)):
            if kume not in BOLMELI:
                raise SystemExit(f"bölme yalnız {BOLMELI}")
            bolme_yaz(g.cikti, kume)
        return
    kaynaklar = kk.havuz(g.bach_dizin, g.tohum, g.pro)
    isler = is_listesi(g, kaynaklar)
    t0 = time.time()
    if g.is_sayisi > 1 and len(isler) > 1:
        with ProcessPoolExecutor(g.is_sayisi) as h:
            sonuc = list(h.map(_is, isler))
    else:
        sonuc = [_is(x) for x in isler]
    sonuc = [s for s in sonuc if s]
    for kume in sorted({s["kume"] for s in sonuc}):
        ss = [s for s in sonuc if s["kume"] == kume]

        def say(k):
            c = {}
            for s in ss:
                c[str(s[k])] = c.get(str(s[k]), 0) + 1
            return dict(sorted(c.items()))
        dag = {k: say(k) for k in ("kosul", "tur", "hatali", "kapsam", "kayit_kodek", "referans_kodek", "hoparlor", "duraklatma",
                                   "geri_sarma", "koristin_partisi_var")}
        kk._yaz_json(os.path.join(g.cikti, kume, "manifest.json"),
                     {"surum": g.surum, "taban_tohum": g.tohum, "kume": kume, "duzey_araligi_db": [g.duzey_min, g.duzey_max],
                      "ornekler": ss, "dagilim": dag, "eser_sayisi": len({s["eser"] for s in ss}),
                      **({"giris_tam_nota": True} if g.giris_tam_nota else {}),
                      **({"fazla_komsu_uzak": True} if g.fazla_komsu_uzak else {}),
                      **({"yer_pay": YER_SOYLENEN_ORAN} if g.yer_pay else {}),
                      **({"son_gecis_kazanir": True} if g.son_gecis else {})})
        print(f"kontrol-refustu {kume}: {len(ss)} örnek, eser {len({s['eser'] for s in ss})}")
        for k, v in dag.items():
            print(f"  {k}: " + ", ".join(f"{a_} {b}" for a_, b in v.items()))
        if kume in BOLMELI:
            bolme_yaz(g.cikti, kume)
    print(f"süre {time.time() - t0:.1f} sn")


if __name__ == "__main__":
    main()
