#!/usr/bin/env python3
"""K-082 §4.3–4.4: insanlaştırılmış sentetik korist ve "insan doğrusu" külliyatı (insan-dogrusu-v1).

Eski üreteçler DEĞİŞMEZ: OrnekSoyleyis (Kotlin) ve kulliyat_ses.py'ye dokunulmaz; bu modül yalnız onların yardımcılarını
(ünlü formantları, zarf, oda, mikrofon, gürültü, eşlik, çalınma sırası, tempo eğrisi, birim kuralı) çağırır. Bayt eşitliği
scripts/test_insan_korist.py ve OrnekSoyleyisBaytTest ile sınanır.

Fark (eski kulliyat_ses.Sarkici.rastgele uydurma aralıklardan çekiyordu): her insan parametresi gerçek kayıtlardan ölçülen
dağılımdan (docs/olcumler/insan-parametreleri.json, scripts/insan_parametreleri.py) ters birikimli dağılımla örneklenir:
vibrato hızı/genliği/varlığı, kayarak giriş (pay, yön, derinlik, süre), nota sonu düşüşü, akort kayması (genel, eğim,
aralık), nota başına tonlama sapması, giriş/bitiş zamanlaması, ünlü gecikmesi (ünsüz), boşluk/nefes ve legato payı,
legato geçiş süresi ve aşma, kısa süreli titreme (bas aralığı ayrı). Tenor ölçülmedi: Bas + Alto havuzu ("Hepsi" değil;
iki parti dağılımından eşit olasılıkla).

Her kayıt: doğru eş (temiz) + hata eşi (hatalı); aynı şarkıcı, aynı zamanlama, aynı ortam. Hatalar birimlere (Scorer
birim kuralı, kulliyat_ses._birimler): yarım ses (±100, komşu yarım ses), tam ses (±200), oktav (±1200), yanlış nota
(dizide komşu), pes/tiz ±50/±100/±200 c, eksik nota (söylenmez), fazla nota (yazılıda olmayan kısa nota, sus/boşlukta).
Hata algısal perdeye eklenir (kayarak giriş, vibrato, düşüş aynen kalır).

Koşullar: dört parti, tempo 60–176 (ilk tempo ölçeklenir), hızlı pasaj (≥ 140 vuruş ya da < 150 ms notalar), legato,
melizma (parçanın kendi bağları), eşlik (eşlikli parçada yarısı; kayma eşliksiz dağılımın KAYMA_ESLIKLI_CARPAN'ı),
ortam: kuru / oda yankısı / telefon (oda + mikrofon eğrisi + gürültü); kap: wav / m4a (AAC) / opus (yerel ffmpeg).

Bölme (§4.4): eser bazında, sha1("insan-dogrusu-v1:" + eser) → egitim %60 / disarida %20 / test %20. Aynı eser iki
yarıda olmaz. Bölme dosyası: <cikti>/bolme.json ve docs/olcumler/insan-dogrusu-v1-bolme.json (commit edilir; yalnız
eser kimlikleri: music21 Bach korali numarası ya da prosedürel tohum).

Çıktı: <cikti>/<egitim|disarida|test>/<kayıt>/{nota.json, bilgi.json, ses/{temiz.<kap>, hatali.<kap>, etiket.json}},
<cikti>/manifest.json, <cikti>/bolme.json. Etiket biçimi kulliyat_ses ile uyumlu (aynı anahtarlar + ekler, SURUM).

Kullanım:
  python3 scripts/insan_korist.py --kayit 200                  # testdata-ozel/insan-dogrusu-v1
  python3 scripts/insan_korist.py --kayit 4 --cikti /tmp/x     # küçük deneme
"""
import argparse, hashlib, json, math, os, random, subprocess, sys, time
from concurrent.futures import ProcessPoolExecutor
from dataclasses import dataclass, field

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kulliyat_nota as kn  # noqa: E402
import kulliyat_ses as ks  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PARAMETRE = os.path.join(KOK, "docs", "olcumler", "insan-parametreleri.json")
VARSAYILAN_CIKTI = os.path.join(KOK, "testdata-ozel", "insan-dogrusu-v1")
BACH_DIZIN = os.path.join(KOK, "testdata-ozel", "kulliyat", "kaynak", "music21", "music21", "corpus", "bach")
BOLME_DOSYASI = os.path.join(KOK, "docs", "olcumler", "insan-dogrusu-v1-bolme.json")
SURUM = 1
TABAN_TOHUM = 82_2026  # K-082
BOLME_TUZ = "insan-dogrusu-v1:"
SR = ks.SR
SURE_SINIRI = 40.0
KAYMA_ESLIKLI_CARPAN = 0.5   # varsayım: eşlikli kayıtta kayma ölçülmedi (insan-parametreleri.md)
TEMPO_ARALIK = (60.0, 176.0)
HIZLI_SN = 0.15
HATALAR = [("yarim", [100, -100]), ("tam", [200, -200]), ("oktav", [0]), ("yanlis_nota", [0]),
           ("pes_tiz", [50, -50, 100, -100, 200, -200]), ("eksik", [0]), ("fazla", [0])]
KAPLAR = [("wav", 0.5), ("m4a", 0.25), ("opus", 0.25)]
ORTAMLAR = [("kuru", 0.25), ("oda", 0.35), ("telefon", 0.40)]


# ------------------------------------------------------------------ bölme

def kume(eser):
    """Eser bazında deterministik bölme (sha1)."""
    h = int(hashlib.sha1((BOLME_TUZ + eser).encode()).hexdigest()[:8], 16) / 2 ** 32
    return "egitim" if h < 0.6 else "disarida" if h < 0.8 else "test"


# ------------------------------------------------------------------ dağılımlar

class Dagilimlar:
    """insan-parametreleri.json nicelikleri → ters birikimli örnekleme (5–95. nicelik arası doğrusal; uçlar kırpılır)."""

    def __init__(self, yol=PARAMETRE):
        self.d = json.load(open(yol, encoding="utf-8"))["parametreler"]

    def _nic(self, ad, parti):
        p = self.d[ad]
        if parti in p and p[parti]["n"] >= 10:
            return p[parti]
        return p["Hepsi"]

    def ornek(self, rnd, ad, parti):
        if parti == "Tenor":   # ölçülmedi: Bas ya da Alto
            parti = rnd.choice(["Bas", "Alto"])
        d = self._nic(ad, parti)["nicelik"]
        qs = sorted((float(k), v) for k, v in d.items())
        u = rnd.uniform(qs[0][0], qs[-1][0])
        return float(np.interp(u, [q for q, _ in qs], [v for _, v in qs]))

    def ortalama(self, ad, parti):
        if parti == "Tenor":
            return 0.5 * (self._nic(ad, "Bas")["ortalama"] + self._nic(ad, "Alto")["ortalama"])
        return self._nic(ad, parti)["ortalama"]


def parti_grubu(ad):
    t = ks.tini_ad(ad)
    return {"bas": "Bas", "tenor": "Tenor", "alto": "Alto", "soprano": "Soprano"}[t]


# ------------------------------------------------------------------ şarkıcı

@dataclass
class InsanSarkici:
    tini: str
    grup: str
    vibrato_hz: float
    vibrato_pay: float
    kayma_pay: float
    alttan_pay: float
    legato_pay: float
    akort_genel_c: float
    akort_egim_c_dk: float
    akort_aralik_c: float
    nefes: float
    tohum: int

    def sozluk(self):
        return {k: (round(v, 4) if isinstance(v, float) else v) for k, v in self.__dict__.items()}


def sarkici_ornekle(rnd, D, grup, tini, eslikli):
    carpan = KAYMA_ESLIKLI_CARPAN if eslikli else 1.0
    genel = D.ornek(rnd, "akort_genel_c_eksiz", grup) * carpan
    egim = D.ornek(rnd, "akort_egim_c_dk_eksiz", grup) * carpan * rnd.choice([1, -1])
    aralik = D.ornek(rnd, "akort_aralik_c_eksiz", grup) * carpan
    return InsanSarkici(tini=tini, grup=grup, vibrato_hz=D.ornek(rnd, "vibrato_hz", grup),
                        vibrato_pay=D.ortalama("vibrato_var", grup), kayma_pay=D.ortalama("giris_kayma_var", grup),
                        alttan_pay=D.ortalama("giris_yon_alttan", grup), legato_pay=D.ortalama("legato_pay", grup),
                        akort_genel_c=genel, akort_egim_c_dk=egim, akort_aralik_c=abs(aralik),
                        nefes=rnd.uniform(0.005, 0.03), tohum=rnd.randrange(1 << 30))


@dataclass
class InsanNota:
    midi: int
    bas: float
    son: float
    sesli: str = "a"
    merkez_cent: float = 0.0     # yazılıya göre algısal merkez (doğal + hata); kayma ayrıca
    legato: bool = False         # önceki notadan kesintisiz geçiş
    unsuz: bool = False
    unsuz_sn: float = 0.0
    giris_c: float = 0.0         # kayarak giriş başlangıç sapması (merkeze göre)
    giris_sn: float = 0.0
    vib_hz: float = 0.0
    vib_c: float = 0.0
    son_c: float = 0.0           # nota sonu düşüşü (son 80 ms ortancası)
    gecis_sn: float = 0.0
    asma_c: float = 0.0
    titreme_c: float = 0.0
    sessiz: bool = False         # eksik nota (söylenmez)
    fazla: bool = False          # yazılıda olmayan nota


def kayma_egrisi(sar, sure):
    """Akort kayması (cent) zaman fonksiyonu: genel + eğim; ölçülen aralıkla sınırlı."""
    def f(t):
        k = sar.akort_genel_c + sar.akort_egim_c_dk * (t - sure / 2) / 60.0
        lim = sar.akort_aralik_c / 2
        return float(sar.akort_genel_c + np.clip(k - sar.akort_genel_c, -lim, lim))
    return f


# ------------------------------------------------------------------ sentez

def perde_izi(N, notalar, sar, sr, rng, kayma):
    c = np.full(N, np.nan)
    t = np.arange(N) / sr
    onceki = None
    for n in notalar:
        if n.sessiz:
            continue
        s0, s1 = int(n.bas * sr), min(N, int(n.son * sr))
        if s1 <= s0:
            continue
        hedef = 100.0 * (n.midi - 69) + n.merkez_cent
        tt = t[s0:s1] - n.bas
        seg = np.full(s1 - s0, hedef)
        if n.legato and onceki is not None and n.gecis_sn > 0:
            k = min(s1 - s0, max(1, int(n.gecis_sn / 0.7 * sr)))   # %15→%85 süresi ≈ 0,7 × toplam (yükseltilmiş kosinüs)
            w = 0.5 - 0.5 * np.cos(np.linspace(0, np.pi, k))
            seg[:k] = onceki + (hedef - onceki) * w
            if n.asma_c > 0:
                k2 = min(s1 - s0 - k, int(0.15 * sr))
                if k2 > 2:
                    seg[k:k + k2] += np.sign(hedef - onceki) * n.asma_c * np.sin(np.linspace(0, np.pi, k2))
        elif n.giris_sn > 0 and n.giris_c != 0:
            k = min(s1 - s0, int(n.giris_sn * sr))
            if k > 1:
                w = 0.5 - 0.5 * np.cos(np.linspace(0, np.pi, k))
                seg[:k] += n.giris_c * (1 - w)
        if n.vib_c > 0:
            gec = max(n.giris_sn, 0.08)
            acilis = np.clip((tt - gec) / 0.2, 0, 1)
            hz = np.clip(n.vib_hz + np.cumsum(rng.normal(0, 0.002, len(tt))), 3.5, 9.0)
            faz = 2 * np.pi * np.cumsum(hz) / sr + rng.uniform(0, 2 * np.pi)
            seg += n.vib_c * acilis * np.sin(faz)
        if n.titreme_c > 0:
            # 5 karelik (80 ms) kayan ortalamadan sapma ölçüsüne uyan, ~6–20 Hz bantlı gürültü
            m = max(8, int(0.016 * sr))
            g = rng.normal(0, 1, (len(tt) // m) + 3)
            gi = np.interp(np.arange(len(tt)) / m, np.arange(len(g)), g)
            seg += n.titreme_c * gi / (np.std(gi) + 1e-9) * 0.8
        if n.son_c != 0:
            k = min(s1 - s0, int(0.12 * sr))
            if k > 1:
                seg[-k:] += np.linspace(0, 1.5 * n.son_c, k)
        c[s0:s1] = seg
        onceki = hedef
    gecerli = ~np.isnan(c)
    if not gecerli.any():
        return np.zeros(N)
    idx = np.where(gecerli, np.arange(N), 0)
    np.maximum.accumulate(idx, out=idx)
    c = c[idx]
    c[: np.argmax(gecerli)] = c[np.argmax(gecerli)]
    kv = np.array([kayma(x) for x in np.arange(0, N / sr + 0.5, 0.25)])
    return c + np.interp(t, np.arange(len(kv)) * 0.25, kv)


def sentezle(notalar, sar, sr, rng, sure, kayma, egim=0.8):
    """kulliyat_ses.sentezle ile aynı kaynak-süzgeç modeli; perde izi ve ünsüz süresi insan parametrelerinden."""
    N = int(sure * sr)
    sesli_notalar = [n for n in notalar if not n.sessiz]
    c = perde_izi(N, sesli_notalar, sar, sr, rng, kayma)
    f0 = 440.0 * 2 ** (c / 1200.0)
    faz = 2 * np.pi * np.cumsum(f0) / sr
    zarf = ks._zarf(N, sesli_notalar, sr)
    sesli = ks._sesli_izi(N, sesli_notalar, sr)
    olcek = ks.TINI[sar.tini]
    B = 256
    nb = (N + B - 1) // B
    merkez = np.minimum(np.arange(nb) * B + B // 2, N - 1)
    f0b, sb = f0[merkez], sesli[merkez]
    kmax = int(min(60, 0.45 * sr / f0.min()))
    A = np.zeros((nb, kmax))
    for s in np.unique(sb):
        m = sb == s
        fk = f0b[m][:, None] * np.arange(1, kmax + 1)[None, :]
        A[m] = ks._zarf_tayf(fk, int(s), olcek) * (np.arange(1, kmax + 1)[None, :] ** -egim) * (fk < 0.45 * sr)
    x = np.zeros(N)
    for k in range(kmax):
        x += np.interp(np.arange(N), merkez, A[:, k]) * np.sin((k + 1) * faz)
    x *= zarf
    L = ks._L(N)
    G = np.fft.rfft(rng.normal(0, 1, L))
    fr = np.fft.rfftfreq(L, 1 / sr)
    nefes = np.fft.irfft(G * ((fr > 800) & (fr < 6000)), L)[:N]
    unsuz = np.fft.irfft(G * (fr > 2000), L)[:N]
    rms = np.sqrt(np.mean(x[zarf > 0.5] ** 2)) if (zarf > 0.5).any() else 0.1
    x += sar.nefes * 4 * rms * nefes / (np.std(nefes) + 1e-12) * zarf
    pat = np.zeros(N)
    for n in sesli_notalar:
        if n.unsuz and n.unsuz_sn > 0.005:
            s0 = int(n.bas * sr)
            k = int(n.unsuz_sn * sr)
            a, b = max(0, s0 - k), min(N, s0 + int(0.01 * sr))
            if b - a > 1:
                pat[a:b] = np.hanning(2 * (b - a))[: b - a] ** 0.5
    x += 0.5 * rms * unsuz / (np.std(unsuz) + 1e-12) * pat
    tepe = np.max(np.abs(x)) or 1.0
    return x * (0.3 / tepe)


# ------------------------------------------------------------------ performans

def _dizi_komsu(midi, dizi_pc, yon):
    return next((midi + d * yon for d in (1, 2, 3) if (midi + d * yon) % 12 in dizi_pc), midi + 2 * yon)


def performans(p, parti_id, tohum, D, kosul, sr=SR, sure_siniri=SURE_SINIRI, ses_uret=True):
    rnd = random.Random(tohum)
    skor = kn.skor_json(p)
    olculer, notalar_tum = ks.calinan_sira(skor)
    hedef = next(l for l in skor["partiler"] if l["id"] == parti_id)
    grup = parti_grubu(hedef["ad"])
    esle, tau, tt_, ferm = ks._tempo_egrisi(p, skor, olculer, notalar_tum, rnd)
    sar = sarkici_ornekle(rnd, D, grup, ks.tini_ad(hedef["ad"]), kosul["eslik"])
    r = random.Random(sar.tohum)
    ns = notalar_tum[hedef["id"]]
    dizi_pc = {n[0] % 12 for n in hedef["notalar"]}

    # 1) zamanlama ve bağlantı (doğru ve hatalı eş aynı)
    plan = []
    for j, (midi, b, d, k, i, soz, lg) in enumerate(ns):
        plan.append((esle(b), esle(b + d)))
    gb_list = []
    for j in range(len(ns)):
        onceki_lg = j > 0 and ns[j - 1][6] and abs(ns[j - 1][1] + ns[j - 1][2] - ns[j][1]) < 1e-6
        dev = 0.0 if onceki_lg else D.ornek(r, "zaman_giris_ms", grup) / 1000.0
        gb_list.append(max(0.0, plan[j][0] + dev))
    for j in range(1, len(gb_list)):   # sıra korunur, en kısa nota 50 ms
        gb_list[j] = max(gb_list[j], gb_list[j - 1] + 0.05)
    notalar, etiket_notalar = [], []
    sesli = "a"
    toplam_kayma = None
    for j, (midi, b, d, k, i, soz, lg) in enumerate(ns):
        gb = gb_list[j]
        sonraki_var = j + 1 < len(ns)
        yaz_sus = sonraki_var and ns[j + 1][1] - (b + d) > 1e-6
        yaz_lg = lg and sonraki_var
        onceki_lg = j > 0 and ns[j - 1][6] and abs(ns[j - 1][1] + ns[j - 1][2] - b) < 1e-6
        if sonraki_var and not yaz_sus:
            if yaz_lg or r.random() < sar.legato_pay:
                gs, baglanti = gb_list[j + 1], "legato"
            else:
                bos = max(0.03, D.ornek(r, "bosluk_kesik_ms", grup) / 1000.0)
                gs, baglanti = gb_list[j + 1] - bos, "bosluk"
        else:
            gs, baglanti = plan[j][1] + D.ornek(r, "zaman_bitis_ms", grup) / 1000.0, "sus"
            if sonraki_var:
                gs = min(gs, gb_list[j + 1] - 0.03)
        gs = max(gb + 0.05, gs)
        legato_giris = j > 0 and notalar and notalar[-1].son >= gb - 1e-6 and etiket_notalar[-1]["baglanti"] == "legato"
        dogal = D.ornek(r, "dogal_sapma_c", grup)
        n = InsanNota(midi, gb, gs, ks._sesli_of(soz, sesli), dogal, legato_giris, not legato_giris)
        sesli = n.sesli
        if legato_giris:
            n.gecis_sn = D.ornek(r, "legato_gecis_ms", grup) / 1000.0 if midi != notalar[-1].midi else 0.0
            n.asma_c = D.ornek(r, "legato_asma_c", grup) if midi != notalar[-1].midi else 0.0
        else:
            n.unsuz_sn = max(0.0, D.ornek(r, "unlu_gecikme_ms", grup) / 1000.0)
            if r.random() < sar.kayma_pay:
                if r.random() < sar.alttan_pay:
                    n.giris_c = -D.ornek(r, "giris_alttan_derinlik_c", grup)
                    n.giris_sn = D.ornek(r, "giris_alttan_sure_ms", grup) / 1000.0
                else:
                    n.giris_c = D.ornek(r, "giris_ustten_derinlik_c", grup)
                    n.giris_sn = D.ornek(r, "giris_ustten_sure_ms", grup) / 1000.0
                n.giris_sn = min(n.giris_sn, 0.6 * (gs - gb))
        if r.random() < sar.vibrato_pay and gs - gb >= 0.5:
            n.vib_hz = min(9.0, max(3.5, sar.vibrato_hz + r.gauss(0, 0.3)))
            n.vib_c = D.ornek(r, "vibrato_c", grup)
        if baglanti != "legato":
            n.son_c = D.ornek(r, "son_dusus_c", grup)
        n.titreme_c = D.ornek(r, "titreme_bas_araligi_c" if midi < 55 else "titreme_ust_aralik_c", grup)
        notalar.append(n)
        etiket_notalar.append({
            "i": j, "midi": midi, "olcu": k, "yazili_nota": i, "yazili_bas": round(b, 4), "yazili_sure": round(d, 4),
            "plan_bas": round(plan[j][0], 4), "plan_son": round(plan[j][1], 4), "bas": round(gb, 4), "son": round(gs, 4),
            "dogal_cent": round(dogal, 2), "kayma_cent": None, "hata_cent": 0.0, "merkez_cent": None, "hata": None,
            "kisa": (gs - gb) < 0.12, "birim": None,
            # ekler (insan-dogrusu): algısal perde = merkez_cent; ayrıntılar
            "hizli": (plan[j][1] - plan[j][0]) < HIZLI_SN, "legato": legato_giris, "baglanti": baglanti,
            "giris": {"c": round(n.giris_c, 1), "sn": round(n.giris_sn, 3)} if n.giris_c else None,
            "vibrato": {"hz": round(n.vib_hz, 2), "c": round(n.vib_c, 1)} if n.vib_c else None,
            "son_dusus_c": round(n.son_c, 1), "gecis_sn": round(n.gecis_sn, 3), "asma_c": round(n.asma_c, 1),
            "unsuz_sn": round(n.unsuz_sn, 3), "titreme_c": round(n.titreme_c, 1), "melizma": bool(onceki_lg or (lg and sonraki_var)),
        })
    toplam = max(n.son for n in notalar) + 1.0
    if sure_siniri:
        toplam = min(toplam, sure_siniri)
    kayma = kayma_egrisi(sar, toplam)
    for e in etiket_notalar:
        e["kayma_cent"] = round(kayma((e["bas"] + e["son"]) / 2), 2)
        e["merkez_cent"] = round(e["dogal_cent"] + e["kayma_cent"], 2)
        e["algisal_cent"] = e["merkez_cent"]

    # 2) hata eşi: birimlere (komşu iki birim birden değil)
    birim = ks._birimler(ns, esle)
    for bi, u in enumerate(birim):
        for x in u:
            etiket_notalar[x]["birim"] = bi
    adaylar = [u for u in birim[1:-1] if etiket_notalar[u[-1]]["son"] <= toplam - 0.3]
    rnd.shuffle(adaylar)
    hatalar, kullanilan, fazla = {}, set(), []

    def serbest(bi):
        return not ({bi - 1, bi, bi + 1} & kullanilan)
    # fazla nota: arkasında ≥ 0,30 sn boşluk olan birimlerden en çok max(1, n/30) tanesine
    fazla_hedef = max(1, len(adaylar) // 30)
    for u in adaylar:
        if len(fazla) >= fazla_hedef:
            break
        bi = birim.index(u)
        son_n = notalar[u[-1]]
        sonraki = notalar[u[-1] + 1] if u[-1] + 1 < len(notalar) else None
        bosluk = (sonraki.bas - son_n.son) if sonraki else 0.0
        if bosluk < 0.30 or not serbest(bi):
            continue
        fs = min(0.25, bosluk - 0.08)
        fb = son_n.son + 0.04
        fm = _dizi_komsu(ns[u[-1]][0], dizi_pc, rnd.choice([1, -1]))
        fazla.append({"midi": fm, "bas": round(fb, 4), "son": round(fb + fs, 4), "sonra_birim": bi, "hata": "fazla",
                      "yer": "bosluk", "ev_sahibi_i": None})
        kullanilan.add(bi)
    if not fazla:
        # boşluk yoksa: uzun (≥ 0,9 sn) tek notalı birimin son %30'unda komşu perdeli fazla nota; ev sahibi notanın
        # hatalı eşteki sonu kısalır (ilk %65'i doğru söylenir), etiketi değişmez ("ev_sahibi_i" ile işaretli)
        for u in adaylar:
            n0 = notalar[u[-1]]
            bi = birim.index(u)
            if len(u) != 1 or n0.son - n0.bas < 0.9 or not serbest(bi):
                continue
            fb = n0.bas + 0.65 * (n0.son - n0.bas) + 0.04
            fm = _dizi_komsu(ns[u[0]][0], dizi_pc, rnd.choice([1, -1]))
            fazla.append({"midi": fm, "bas": round(fb, 4), "son": round(n0.son, 4), "sonra_birim": bi, "hata": "fazla",
                          "yer": "uzun_nota_sonu", "ev_sahibi_i": u[0]})
            kullanilan.add(bi)
            break
    # öbür türler sırayla (her biri en az bir kez, birimlerin ~1/4'üne kadar)
    turler = [h for h in HATALAR if h[0] != "fazla"]
    hedef_sayi = len(kullanilan) + max(len(turler), len(adaylar) // 4)
    tur_i = rnd.randrange(len(turler))
    for u in adaylar:
        if len(kullanilan) >= hedef_sayi:
            break
        bi = birim.index(u)
        if not serbest(bi):
            continue
        tur, secenek = turler[tur_i % len(turler)]
        tur_i += 1
        midi = ns[u[0]][0]
        if tur == "oktav":
            c = -1200.0 if midi >= 60 else 1200.0
        elif tur == "yanlis_nota":
            c = 100.0 * (_dizi_komsu(midi, dizi_pc, rnd.choice([1, -1])) - midi)
        elif tur == "eksik":
            c = 0.0
        else:
            c = float(rnd.choice(secenek))
        for x in u:
            hatalar[x] = (f"{tur}:{int(c):+d}" if tur != "eksik" else "eksik", c, tur == "eksik")
        kullanilan.add(bi)
    for x, (ad, c, eksik) in hatalar.items():
        e = etiket_notalar[x]
        e["hata"], e["hata_cent"] = ad, c
        e["merkez_cent"] = round(e["dogal_cent"] + e["kayma_cent"] + c, 2)
        e["algisal_cent"] = None if eksik else e["merkez_cent"]
    kesik = [e for e in etiket_notalar if e["son"] > toplam - 0.2]
    etiket_notalar = [e for e in etiket_notalar if e["son"] <= toplam - 0.2]
    fazla = [f for f in fazla if f["son"] <= toplam - 0.2]
    etiket = {
        "surum": SURUM, "uretici": "scripts/insan_korist.py", "parca": p.kimlik, "eser": p.kimlik, "kume": kume(p.kimlik),
        "parti": hedef["id"], "parti_ad": hedef["ad"], "parti_grubu": grup, "tohum": tohum, "sr": sr, "sure": round(toplam, 3),
        "sarkici": sar.sozluk(), "kosul": kosul, "ortam": kosul.get("ortam_ayrinti"),
        "olculer": [{"etiket": e, "plan_bas": round(esle(b), 4), "plan_son": round(esle(s), 4), "yazili_olcu": mi}
                    for e, b, s, mi in olculer if esle(b) < toplam],
        "tempo_haritasi": [[round(float(a), 3), round(float(b), 4)] for a, b in zip(tau[::50], tt_[::50])],
        "notalar": etiket_notalar, "fazla_notalar": fazla, "kesik_nota_sayisi": len(kesik),
    }
    pf = ks.Performans(etiket, sr=sr)
    if not ses_uret:
        return pf
    hatali_n = []
    for j, n in enumerate(notalar):
        h = hatalar.get(j)
        m = InsanNota(**{**n.__dict__})
        if h:
            m.merkez_cent = n.merkez_cent + h[1]
            m.sessiz = h[2]
        hatali_n.append(m)
    for f in fazla:
        if f["ev_sahibi_i"] is not None:
            ev = hatali_n[f["ev_sahibi_i"]]
            ev.son = f["bas"] - 0.04
            ev.son_c, ev.vib_c = 0.0, ev.vib_c if ev.son - ev.bas >= 0.5 else 0.0
        hatali_n.append(InsanNota(f["midi"], f["bas"], f["son"], "a", D.ornek(r, "dogal_sapma_c", grup), False, True,
                                  unsuz_sn=0.03, son_c=D.ornek(r, "son_dusus_c", grup), fazla=True))
    hatali_n.sort(key=lambda n: n.bas)
    temiz = sentezle(notalar, sar, sr, np.random.default_rng(sar.tohum), toplam, kayma)
    hatali = sentezle(hatali_n, sar, sr, np.random.default_rng(sar.tohum), toplam, kayma)
    eslik = None
    if kosul["eslik"]:
        el = [l for l in skor["partiler"] if l["parti"] == kn.ESLIK]
        if el:
            nsx = [ks.SesNota(m_, esle(b_), esle(b_ + d_)) for l in el for (m_, b_, d_, *_r) in notalar_tum[l["id"]]]
        else:   # a cappella parça: öbür partiler piyano gibi (prova eşliği)
            nsx = [ks.SesNota(m_, esle(b_), esle(b_ + d_)) for l in skor["partiler"] if l["id"] != hedef["id"]
                   for (m_, b_, d_, *_r) in notalar_tum[l["id"]]]
        eslik = ks.eslik_sentezle(nsx, sr, toplam)[: len(temiz)]
        g_ana, g_es = ks._aktif_guc(temiz, sr), ks._aktif_guc(eslik, sr) or 1.0
        eslik *= math.sqrt(g_ana / g_es * 10 ** (kosul["eslik_db"] / 10))
    o = kosul.get("ortam_ayrinti")
    for ad, x in (("temiz", temiz), ("hatali", hatali)):
        y = x + eslik if eslik is not None else x
        if kosul["ortam"] == "kuru":
            y = ks.gurultu_ekle(y, 45.0, np.random.default_rng(tohum + 7), sr)
            y = y * (0.5 / (np.max(np.abs(y)) or 1.0))
        elif kosul["ortam"] == "oda":
            orng = np.random.default_rng(tohum + 7)
            y = ks._evrisim(y, ks.oda_tepkisi(o["rt60"], sr, orng, o["drr_db"]))
            y = ks.gurultu_ekle(y, o["snr_db"], orng, sr)
            y = y * (0.5 / (np.max(np.abs(y)) or 1.0))
        else:
            y = ks.ortama_koy(y, ks.Ortam(**o), np.random.default_rng(tohum + 7), sr)
        pf.ses[ad] = y.astype(np.float32)
    return pf


# ------------------------------------------------------------------ kap ve dosyalar

def kaba_yaz(yol_wav, kap):
    """wav → kap (yerel ffmpeg; ağ yok). Belirlenimci: bitexact, üstveri yok."""
    if kap == "wav":
        return yol_wav
    hedef = yol_wav[:-4] + "." + kap
    kod = ["-c:a", "aac", "-b:a", "96k"] if kap == "m4a" else ["-c:a", "libopus", "-b:a", "32k", "-application", "voip"]
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", yol_wav, *kod, "-map_metadata", "-1", "-fflags", "+bitexact",
                    "-flags:a", "+bitexact", hedef], check=True)
    os.remove(yol_wav)
    return hedef


def _sec(rnd, secenekler):
    return rnd.choices([a for a, _ in secenekler], [w for _, w in secenekler])[0]


def kosul_sec(rnd, p):
    eslik = p.eslikli and rnd.random() < 0.5 or (not p.eslikli and rnd.random() < 0.15)
    ortam = _sec(rnd, ORTAMLAR)
    o = ks.Ortam.rastgele(rnd).sozluk()
    return {"tempo_bpm": None, "eslik": bool(eslik), "eslik_db": round(rnd.uniform(-9, -3), 1) if eslik else None,
            "ortam": ortam, "ortam_ayrinti": o if ortam != "kuru" else None, "kap": _sec(rnd, KAPLAR)}


def parca_hazirla(tur, kaynak, tohum, tempo):
    p = kn.bach_oku(open(kaynak, "rb").read(), "bach-" + os.path.basename(kaynak)[:-4], tohum) if tur == "bach" \
        else kn.prosedurel(tohum)
    if p is None:
        raise ValueError("okunamadı: " + str(kaynak))
    ilk = kn.tempo_haritasi(p)[1]
    f = tempo / ilk
    p.tempolar = [(q, bpm * f, m) for q, bpm, m in p.tempolar] or [(0.0, tempo, None)]
    return p


def _kayit(is_):
    (kayit_id, tur, kaynak, ptohum, parti_id, tohum, tempo, kosul, cikti, D_yol) = is_
    t0 = time.time()
    D = Dagilimlar(D_yol)
    p = parca_hazirla(tur, kaynak, ptohum, tempo)
    k = kume(p.kimlik)
    d = os.path.join(cikti, k, kayit_id)
    os.makedirs(os.path.join(d, "ses"), exist_ok=True)
    pf = performans(p, parti_id, tohum, D, kosul)
    with open(os.path.join(d, "nota.json"), "w", encoding="utf-8") as f:
        json.dump(kn.skor_json(p), f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")
    dosyalar = {}
    for ad, x in pf.ses.items():
        w = os.path.join(d, "ses", ad + ".wav")
        ks.wav_yaz(w, x, pf.sr)
        dosyalar[ad] = os.path.relpath(kaba_yaz(w, kosul["kap"]), d)
    et = pf.etiket
    et["dosyalar"] = dosyalar
    with open(os.path.join(d, "ses", "etiket.json"), "w", encoding="utf-8") as f:
        json.dump(et, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")
    ns = et["notalar"]
    b = {"kayit": kayit_id, "eser": p.kimlik, "kaynak": p.kaynak, "kume": k, "parti": et["parti_ad"], "grup": et["parti_grubu"],
         "tempo_bpm": tempo, "kosul": {x: kosul[x] for x in ("eslik", "ortam", "kap")}, "sure": et["sure"], "nota": len(ns),
         "hizli_nota": sum(n["hizli"] for n in ns), "legato_nota": sum(n["legato"] for n in ns),
         "melizma_nota": sum(n["melizma"] for n in ns),
         "hata": {t: len({n["birim"] for n in ns if n["hata"] and n["hata"].split(":")[0] == t}) for t, _ in HATALAR if t != "fazla"},
         "fazla": len(et["fazla_notalar"]), "sn": round(time.time() - t0, 1)}
    b["hata"]["fazla"] = b.pop("fazla")
    with open(os.path.join(d, "bilgi.json"), "w", encoding="utf-8") as f:
        json.dump(b, f, ensure_ascii=False, indent=1)
        f.write("\n")
    return b


def plan_yap(n_kayit, taban=TABAN_TOHUM, bach_dizin=BACH_DIZIN):
    """Deterministik kayıt planı: yarı Bach korali (varsa), yarı prosedürel; eser başına 2 kayıt (iki ayrı parti)."""
    rnd = random.Random(taban)
    bach = sorted(f for f in os.listdir(bach_dizin) if f.endswith(".mxl")) if bach_dizin and os.path.isdir(bach_dizin) else []
    rnd.shuffle(bach)
    isler, eser_i, parti_sayac = [], 0, 0
    gruplar = ["Soprano", "Alto", "Tenor", "Bas"]
    while len(isler) < n_kayit:
        tur = "bach" if bach and eser_i % 2 == 0 and eser_i // 2 < len(bach) else "pro"
        ptohum = taban + 1000 + eser_i
        kaynak = os.path.join(bach_dizin, bach[eser_i // 2]) if tur == "bach" else None
        try:
            p = parca_hazirla(tur, kaynak, ptohum, 90.0)
        except Exception as e:   # okunamayan koral atlanır (kayıt düşer)
            print("atlandı:", kaynak, e, file=sys.stderr)
            eser_i += 1
            continue
        sesler = [l for l in p.partiler if not l.eslik]
        for _ in range(2):
            if len(isler) >= n_kayit:
                break
            istenen = gruplar[parti_sayac % 4]
            parti_sayac += 1
            aday = [l for l in sesler if parti_grubu(l.ad) == istenen] or sesler
            l = rnd.choice(aday)
            # tempo: 60–176 düzgün; kayıtların ~%20'si hızlı (≥ 140)
            tempo = round(rnd.uniform(140, 176) if rnd.random() < 0.2 else rnd.uniform(*TEMPO_ARALIK), 1)
            kosul = kosul_sec(rnd, p)
            kosul["tempo_bpm"] = tempo
            tohum = rnd.randrange(1 << 30)
            kid = f"{p.kimlik}--{l.id}--{tohum % 100000:05d}"
            isler.append((kid, tur, kaynak, ptohum, l.id, tohum, tempo, kosul))
        eser_i += 1
    return isler


def uret(cikti, n_kayit, is_sayisi=2, D_yol=PARAMETRE, bolme_yaz=True):
    os.makedirs(cikti, exist_ok=True)
    isler = plan_yap(n_kayit)
    t0 = time.time()
    with ProcessPoolExecutor(is_sayisi) as ex:
        bilgiler = list(ex.map(_kayit, [(*x, cikti, D_yol) for x in isler]))
    eserler = sorted({b["eser"] for b in bilgiler})
    bolme = {"surum": SURUM, "kural": f"sha1('{BOLME_TUZ}' + eser)[:8] / 2^32: < 0,6 egitim, < 0,8 disarida, aksi test",
             "eserler": {e: {"sha1": hashlib.sha1((BOLME_TUZ + e).encode()).hexdigest(), "kume": kume(e)} for e in eserler}}
    with open(os.path.join(cikti, "bolme.json"), "w", encoding="utf-8") as f:
        json.dump(bolme, f, ensure_ascii=False, indent=1)
        f.write("\n")
    if bolme_yaz:
        with open(BOLME_DOSYASI, "w", encoding="utf-8") as f:
            json.dump(bolme, f, ensure_ascii=False, indent=1)
            f.write("\n")
    say = lambda k: sum(1 for b in bilgiler if b["kume"] == k)  # noqa: E731
    man = {"surum": SURUM, "taban_tohum": TABAN_TOHUM, "uretici": "scripts/insan_korist.py", "parametre": os.path.relpath(D_yol, KOK),
           "parametre_sha1": hashlib.sha1(open(D_yol, "rb").read()).hexdigest(), "kayit": len(bilgiler), "eser": len(eserler),
           "kume": {k: {"kayit": say(k), "eser": sum(1 for e in eserler if kume(e) == k)} for k in ("egitim", "disarida", "test")},
           "sure_sn": round(time.time() - t0, 1), "kayitlar": bilgiler}
    with open(os.path.join(cikti, "manifest.json"), "w", encoding="utf-8") as f:
        json.dump(man, f, ensure_ascii=False, indent=1)
        f.write("\n")
    return man


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--cikti", default=VARSAYILAN_CIKTI)
    a.add_argument("--kayit", type=int, default=200)
    a.add_argument("--is", dest="is_sayisi", type=int, default=2)
    a.add_argument("--parametre", default=PARAMETRE)
    g = a.parse_args()
    m = uret(g.cikti, g.kayit, g.is_sayisi, g.parametre, bolme_yaz=os.path.abspath(g.cikti) == os.path.abspath(VARSAYILAN_CIKTI))
    print(json.dumps({k: v for k, v in m.items() if k != "kayitlar"}, ensure_ascii=False))


if __name__ == "__main__":
    main()
