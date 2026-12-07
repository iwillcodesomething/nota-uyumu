#!/usr/bin/env python3
"""v5 F1 (K-049): Kontrol külliyatı — sentetik korist kayıtları + doğruluk JSON'u (telifsiz; yalnız numpy, dış API yok).

Her örnek: BİR eser + BİR parti, tek kayıt (kayit.wav) ve yanında dogruluk.json. Aynı sentez/ses yolu `kulliyat_ses`
(Sarkici, Ortam, sentezle, ortama_koy, gurultu_ekle, eslik_sentezle), kaynak eserler `kulliyat_nota` (music21 Bach
korallerinin yerel kopyası testdata-ozel/kulliyat/kaynak + prosedürel parçalar). Çıktı testdata-ozel/kontrol (commit edilmez):

  eserler/<eser>/nota.json                 eserin nota JSON'u (ScoreCodec; örnekler eser kimliğiyle başvurur)
  <küme>/<örnek>/kayit.wav, dogruluk.json  küme: dev | test | duman
  <küme>/manifest.json

Koşullar (`kosul`): temiz | hatali | gurultu | eslik | ton_sabit | ton_yavas | ilgisiz. Kapsam (`kapsam`): kismi (15–60 sn,
eserin rastgele yerinden) | tam (eserin tümü, ≤ 150 sn). Hata ekleme (`hatali`): perde ±50/±100/±200 c, oktav, ritim
±100/±200 ms (nota başı + sonu birlikte kayar; doğal zaman sapması modeli ZAMAN_MODELI r2), eksik nota, fazladan nota; iki hata arası ≥ 3 hatasız nota.
Hata türü adları çekirdeğin `HataTuru` enum'uyla aynı (PERDE, OKTAV, ERKEN, GEC, EKSIK_NOTA, FAZLA_NOTA).

dogruluk.json (surum 1) ana alanları:
  yer          {var: true, olcu_bas, olcu_son (çalınma sırasına açılmış ölçü, 1 tabanlı; Score.formaGoreAc ile aynı),
                yazili_olcu_bas/son, olcu_eslemesi: [çalınma ölçüsü → yazılı ölçü], kayit_basi_calinan_sn, ilk_nota (yazılı sıra)}
               ya da {var: false, kaynak_eser, kaynak_parti} (ilgisiz kayıt: "bulamadım" beklenir)
  ton          {kayma_cent (kayıt başında), egim_cent_dk}  — ölçülen − yazılı; hata/doğal sapmadan ayrı
  notalar[]    kayıttaki (kapsanan) her yazılı nota: nota_indeksi, olcu(çalınma), midi, kayit_bas/son (kayıt saniyesi; eksik notada
               null), hata{tur, cent|ms}, etkilenen (komşu hatadan kısalan nota: haksız ceza sayımına girmez), perde_cent
               (ton hariç doğal+hata), ton_cent, zaman_sapma_ms (söylenen − ızgara), kisa (<120 ms)
  fazla_notalar[] eklenen notalar (kayit_bas/son, midi, ardindan_nota)
Dev/test ayrımı eser kimliğinin SHA-1 özetiyle (kulliyat_nota.kume; aynı eser iki yarıda olmaz; ilgisiz kaynak eser de aynı
yarıdan). Tohumlu, belirlenimci: aynı komut aynı baytları üretir.

Kullanım:
  python3 scripts/kontrol_kulliyat.py --kume duman                 # 5 örneklik duman (testdata-ozel/kontrol/duman)
  python3 scripts/kontrol_kulliyat.py --kume hepsi --dev 150 --test 100 --is 4   # tam külliyat (ağır; ölçüm kuyruğundan)
"""
import argparse, copy, hashlib, json, math, os, random, sys, time
from concurrent.futures import ProcessPoolExecutor

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kulliyat_nota as kn  # noqa: E402
import kulliyat_ses as ks  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def _veri_koku():
    """testdata-ozel: KONTROL_VERI, depo içi, ya da (git worktree'de) üst dizinlerdeki ana kopya."""
    if os.environ.get("KONTROL_VERI"):
        return os.environ["KONTROL_VERI"]
    d = KOK
    while True:
        if os.path.isdir(os.path.join(d, "testdata-ozel")):
            return os.path.join(d, "testdata-ozel")
        if os.path.dirname(d) == d:
            return os.path.join(KOK, "testdata-ozel")
        d = os.path.dirname(d)


VERI = _veri_koku()
VARSAYILAN = os.path.join(VERI, "kontrol")
BACH = os.path.join(VERI, "kulliyat", "kaynak", "music21", "music21", "corpus", "bach")
SURUM = 1
SR = ks.SR
TAM_SINIR_SN = 150.0
KISMI_MIN, KISMI_MAX = 15.0, 60.0
KOSULLAR = ["temiz", "hatali", "gurultu", "eslik", "ton_sabit", "ton_yavas", "ilgisiz", "ritim", "giris"]
# Örnek tarifleri (döngüsel): (koşul, kapsam, hatalı). Tam ölçekte her koşul/kapsam/hata birleşimi dengeli dağılır.
TARIFLER = [
    ("hatali", "kismi", True), ("temiz", "kismi", False), ("ilgisiz", "kismi", False), ("gurultu", "kismi", False),
    ("hatali", "tam", True), ("eslik", "kismi", False), ("ton_sabit", "kismi", False), ("hatali", "kismi", True),
    ("ton_yavas", "kismi", False), ("temiz", "tam", False), ("gurultu", "kismi", True), ("eslik", "kismi", True),
    ("ton_sabit", "kismi", True), ("ilgisiz", "kismi", False), ("ton_yavas", "tam", False), ("eslik", "tam", False),
]
DUMAN_TARIFLERI = [0, 3, 5, 8, 2]   # hatalı kısmi, gürültü, eşlikli, yavaş kayma, ilgisiz
PERDE_TURLERI = [("PERDE", 50.0), ("PERDE", -50.0), ("PERDE", 100.0), ("PERDE", -100.0), ("PERDE", 200.0), ("PERDE", -200.0),
                 ("OKTAV", 0.0), ("GEC", 100.0), ("ERKEN", 100.0), ("GEC", 200.0), ("ERKEN", 200.0), ("EKSIK_NOTA", 0.0),
                 ("FAZLA_NOTA", 0.0)]


# ------------------------------------------------------------------ eser havuzu

def _tohum(taban, kimlik):
    return (taban * 1_000_003 + int(hashlib.sha1(kimlik.encode()).hexdigest()[:8], 16)) % (1 << 31)


def havuz(bach_dizin, taban, pro_sayi):
    """[(kimlik, tur, kaynak)]; kimlik sırası belirlenimci (özet sırası)."""
    out = []
    if bach_dizin and os.path.isdir(bach_dizin):
        for f in sorted(os.listdir(bach_dizin)):
            if f.endswith(".mxl"):
                out.append(("bach-" + f[:-4], "bach", os.path.join(bach_dizin, f)))
    for i in range(pro_sayi):
        out.append((f"pro-{taban + i:05d}", "pro", taban + i))
    out.sort(key=lambda x: hashlib.sha1(f"{taban}:{x[0]}".encode()).hexdigest())
    return out


def eser_yukle(kimlik, tur, kaynak, taban):
    if tur == "bach":
        return kn.bach_oku(open(kaynak, "rb").read(), kimlik, _tohum(taban, kimlik))
    return kn.prosedurel(kaynak)


class Eser:
    """Bir eserin çalınma sırasına açılmış nota akışı ve tempo eğrisi (bir kez hesaplanır; örnekler arası paylaşılır)."""

    def __init__(self, p, tohum):
        self.p, self.skor = p, kn.skor_json(p)
        self.olculer, self.notalar = ks.calinan_sira(self.skor)
        self.esle, self.tau, self.t, self.ferm = ks._tempo_egrisi(p, self.skor, self.olculer, self.notalar, random.Random(tohum))
        self.partiler = [l for l in self.skor["partiler"] if l["parti"] != kn.ESLIK]
        self.yazili_olcu = [mi for _, _, _, mi in self.olculer]       # çalınma ölçüsü (0 tabanlı) → yazılı ölçü
        self.sure = max(self.esle(b + d) for ns in self.notalar.values() for (_, b, d, *_r) in ns) + 1.0


# ------------------------------------------------------------------ performans

# Doğal nota başı zaman sapması, model r2 (v5 ritim; docs/olcumler/v5-ritim-onkayit.md). Ölçüm: Ekrem'in 5 tek parti
# kaydı, yerel tempo eğilimi (±4 dörtlük Huber doğrusu) çıkarıldıktan sonra |sapma| p50 27 / p90 88 / p95 128 / p99 256 ms,
# σ_MAD 40 ms, etiket hatası dahil (scripts/kontrol_ritim_gercek.py). Model: şarkıcı başına σ_s ∈ [25, 50] ms (eski
# atak_sapma_sn ∈ [0, 120] ms'den doğrusal; yeni çekiliş yok), nota başına %7 olasılıkla 4σ_s geniş kuyruk, ±300 ms kırpma.
# Ölçülenden biraz iyimser (kuyrukta etiket/uydurma hatası payı). Model r1 (eski): N(0, A/2), |·| ≤ A, A ∈ [0, 120] ms.
ZAMAN_MODELI = "r2"
ZAMAN_TOHUM = 0x5A3D
ZAMAN_SIGMA_MS = (25.0, 50.0)
ZAMAN_KUYRUK_OLASILIK, ZAMAN_KUYRUK_KAT, ZAMAN_TAVAN_MS = 0.07, 4.0, 300.0


def _zaman_sigma_sn(sar):
    lo, hi = ZAMAN_SIGMA_MS
    return (lo + (hi - lo) * min(1.0, max(0.0, sar.atak_sapma_sn / 0.120))) / 1000.0


def _zaman_sapmasi(rz, sar):
    s = _zaman_sigma_sn(sar)
    kuyruk = rz.random() < ZAMAN_KUYRUK_OLASILIK
    x = rz.gauss(0, s * (ZAMAN_KUYRUK_KAT if kuyruk else 1.0))
    return max(-ZAMAN_TAVAN_MS / 1000, min(ZAMAN_TAVAN_MS / 1000, x))


def _notalar_uret(eser, lid, sar, rnd_tohum):
    """Bir partinin hatasız söyleyişi: [{...}] (kulliyat_ses.performans ile aynı zamanlama kuralı)."""
    ns = eser.notalar[lid]
    r = random.Random(rnd_tohum)
    rz = random.Random(rnd_tohum ^ ZAMAN_TOHUM)   # doğal zaman sapması ayrı akıştan (model r2)
    out, sesli = [], "a"
    yazili_notalar = next(l for l in eser.skor["partiler"] if l["id"] == lid)["notalar"]
    for j, (midi, b, d, k, i, soz, lg) in enumerate(ns):
        pb = eser.esle(b)
        fermatali = round(b, 4) in eser.ferm
        onceki_lg = j > 0 and ns[j - 1][6] and abs(ns[j - 1][1] + ns[j - 1][2] - b) < 1e-6
        bosluk = 0.0 if lg and j + 1 < len(ns) else (r.uniform(0.15, 0.5) if fermatali else r.uniform(0.03, 0.08))
        ps = eser.esle(b + d) - bosluk
        sapma = 0.0
        if not onceki_lg:
            r.gauss(0, 1)                  # model r1'in çekilişi: r akışı (boşluk, perde, hata) aynı kalsın diye tüketilir
            sapma = _zaman_sapmasi(rz, sar)
        gb = max(0.0, pb + sapma)
        gs = max(gb + 0.04, ps)
        dogal = max(-20.0, min(20.0, r.gauss(0, sar.dogal_sapma_cent)))
        sesli = ks._sesli_of(soz, sesli)
        out.append({"j": j, "midi": midi, "plan_bas": pb, "plan_son": ps, "bas": gb, "son": gs, "olcu": k, "yazili_nota": i,
                    "yazili_olcu": yazili_notalar[i][3], "dogal": dogal, "sesli": sesli, "legato": bool(onceki_lg),
                    "sozlu": soz is not None, "bag": bool(lg), "hata": None, "etkilenen": False, "var": True})
    return out


def _hata_ekle(nl, rnd, tur_kaydir, t0, t1, turler=None, fazla_komsu_uzak=False):
    """Kayıt penceresi [t0, t1] içindeki notalara hata ekler (yerinde; hata pencereye girer). İki hata arası ≥ 3 hatasız
    nota; ilk/son 2 nota ve bağlı (legato) notalar dışarıda. [turler]: PERDE_TURLERI yerine kullanılacak alt liste
    (K-076 referans üstü külliyatı ritimsiz); None = eski davranış (bayt bayt aynı). [fazla_komsu_uzak] (K-076 teşhisi,
    docs/olcumler/v5-refustu-kacan.md §8): FAZLA perdesi önceki ve sonraki notadan ≥ 2 yarım ses uzak (yoksa −k, sonra ±3/±2
    denenir; hiçbiri olmazsa nota atlanır); yorumdaki "komşu notada yok" kuralı. False = eski davranış (bayt bayt aynı)."""
    n = len(nl)
    adaylar = [j for j in range(2, n - 2) if not nl[j]["legato"] and not nl[j]["bag"] and not nl[j - 1]["bag"]
               and nl[j]["son"] - nl[j]["bas"] >= 0.30 and nl[j - 1]["bas"] >= t0 + 0.4 and nl[j]["son"] <= t1 - 0.5]
    rnd.shuffle(adaylar)
    hedef = max(4, len([c for c in nl if t0 <= c["bas"] <= t1]) // 7)
    dolu, sayac, ti = set(), 0, 0
    sira = list(PERDE_TURLERI if turler is None else turler)
    random.Random(tur_kaydir).shuffle(sira)
    for j in adaylar:
        if sayac >= hedef:
            break
        if any(x in dolu for x in range(j - 3, j + 4)):
            continue
        tur, deger = sira[ti % len(sira)]
        c = nl[j]
        sure = c["son"] - c["bas"]
        if tur == "PERDE":
            c["hata"] = {"tur": "PERDE", "cent": deger}
        elif tur == "OKTAV":
            c["hata"] = {"tur": "OKTAV", "cent": -1200.0 if c["midi"] >= 60 else 1200.0}
        elif tur == "GEC":
            d = deger / 1000.0
            yeni_son = c["son"] + d
            if j + 1 < n:
                yeni_son = min(yeni_son, nl[j + 1]["bas"] - 0.02)
            if yeni_son - (c["bas"] + d) < 0.15:
                ti += 1
                continue
            c["bas"], c["son"] = c["bas"] + d, yeni_son
            c["hata"] = {"tur": "GEC", "ms": deger}
        elif tur == "ERKEN":
            d = deger / 1000.0
            o = nl[j - 1]
            if not o["var"] or o["son"] - d - o["bas"] < 0.15 or o["bag"]:
                ti += 1
                continue
            c["bas"], c["son"] = c["bas"] - d, c["son"] - d
            o["son"] = min(o["son"], c["bas"] - 0.02)
            o["etkilenen"] = True
            c["hata"] = {"tur": "ERKEN", "ms": -deger}
        elif tur == "EKSIK_NOTA":
            c["var"] = False
            c["hata"] = {"tur": "EKSIK_NOTA"}
        else:  # FAZLA_NOTA: uzun notanın son %35'i farklı bir perdeyle (komşu notada yok)
            if sure < 0.8:
                ti += 1
                continue
            kes = c["bas"] + 0.62 * sure
            k = rnd.choice([2, 3, -2, -3])
            if fazla_komsu_uzak:
                komsu = [nl[x]["midi"] for x in (j - 1, j + 1) if 0 <= x < n]
                uygun = [a for a in (k, -k, 3 if abs(k) == 2 else 2, -3 if abs(k) == 2 else -2)
                         if all(abs(c["midi"] + a - m) >= 2 for m in komsu)]
                if not uygun:
                    ti += 1
                    continue
                k = uygun[0]
            c["fazla"] = {"bas": kes + 0.03, "son": c["son"], "midi": c["midi"] + k}
            c["son"] = kes
            c["etkilenen"] = True
            c["hata"] = None
            c["fazla_hata"] = True
        dolu.add(j)
        sayac += 1
        ti += 1
    return nl


# Bölüm düzeyi ritim hataları (K-072; ön-kayıt docs/olcumler/v5-bolum-ritim-onkayit.md §3). Yalnız `ritim` koşulunda
# (`--ritim N`, yalnız dev). Hepsi KALICI: hatadan sonra şarkıcı yeni konumdan aynı tempoyla sürer (tek başına söyleyiş).
#  ACELE α:     6 nota boyunca ([T, T+D], D = 6 nota aralığı, 3–15 sn, içinde fermata yok) hız 1 → 1+α doğrusal artar;
#               sonrası −Δ kaymış
#  SURUKLEME α: aynı bölgede süre çarpanı 1 → 1+α doğrusal artar; sonrası +Δ kaymış
#  ERKEN_GIRIS Δ / GEC_GIRIS Δ: bir ölçü başındaki notadan (önceki nota fermatalı değil) itibaren bütün notalar −Δ / +Δ
#               (erken: önceki nota kısalır; geç: araya sessizlik girer). Sentetik eserlerde yazılı sus yok: giriş = ölçü başı.
BOLUM_TURLERI = [("ACELE", 0.20), ("SURUKLEME", 0.20), ("ERKEN_GIRIS", 250.0), ("GEC_GIRIS", 250.0),
                 ("ACELE", 0.10), ("SURUKLEME", 0.10), ("ERKEN_GIRIS", 150.0), ("GEC_GIRIS", 150.0)]
BOLUM_TOHUM = 0xB01


def _bolum_hata_ekle(eser, lid, nl, rnd, kaydir, t0, t1):
    """Pencereye bir (uzun kayıtta iki) bölüm ritim hatası ekler; dönüş hata kayıtları (eser zamanı)."""
    ns = eser.notalar[lid]
    L = t1 - t0
    sayi = 1 if L < 40.0 else 2
    out, son_kullanilan = [], -1

    def kaydir_notalar(j0, f):
        for c in nl[j0:]:
            c["bas"] = f(c["bas"])
            c["son"] = max(c["bas"] + 0.04, f(c["son"]))

    for m in range(sayi):
        # yer: kaydın %20–%60'ı (tek hata) ya da %15–%45 ve %55–%80'i; bağlam için önce ≥ 8 nota
        lo, hi = (0.2, 0.6) if sayi == 1 else ((0.15, 0.45) if m == 0 else (0.55, 0.8))
        adaylar = [j for j in range(6, len(nl) - 7) if j > son_kullanilan + 6 and t0 + lo * L <= nl[j]["bas"] <= t0 + hi * L
                   and nl[j - 6]["bas"] >= t0 + 0.3 and not nl[j]["legato"]]
        rnd.shuffle(adaylar)
        for deneme in range(len(BOLUM_TURLERI)):
            tur, deger = BOLUM_TURLERI[(kaydir + m + deneme) % len(BOLUM_TURLERI)]
            secilen = None
            for j in adaylar:
                if tur in ("ERKEN_GIRIS", "GEC_GIRIS"):
                    if nl[j]["olcu"] == nl[j - 1]["olcu"] or round(ns[j - 1][1], 4) in eser.ferm:
                        continue
                    if tur == "ERKEN_GIRIS" and nl[j - 1]["son"] - nl[j - 1]["bas"] < deger / 1000.0 + 0.15:
                        continue
                    if nl[min(len(nl) - 1, j + 5)]["bas"] > t1 - 1.0:
                        continue
                    secilen = j
                    break
                T = nl[j]["bas"]
                D = nl[j + 6]["bas"] - T
                if not 3.0 <= D <= 15.0 or nl[j + 6]["bas"] > t1 - 1.0:
                    continue
                if any(round(ns[k][1], 4) in eser.ferm for k in range(j - 1, j + 6)):
                    continue
                secilen = (j, D)
                break
            if secilen is None:
                continue
            if tur in ("ERKEN_GIRIS", "GEC_GIRIS"):
                j = secilen
                d = (-1 if tur == "ERKEN_GIRIS" else 1) * deger / 1000.0
                kaydir_notalar(j, lambda t, d=d: t + d)
                if j > 0:
                    nl[j - 1]["son"] = min(nl[j - 1]["son"], nl[j]["bas"] - 0.02)
                bolge = list(range(j, min(len(nl), j + 6)))
            else:
                j, D = secilen
                T = nl[j]["bas"]
                a = deger
                if tur == "ACELE":   # t' = T + D/α · ln(1 + α (t−T)/D)
                    def f(t, T=T, D=D, a=a):
                        if t <= T:
                            return t
                        u = min(t - T, D)
                        return T + D / a * math.log(1 + a * u / D) + max(0.0, t - T - D)
                else:                # t' = T + u + α u² / (2D)
                    def f(t, T=T, D=D, a=a):
                        if t <= T:
                            return t
                        u = min(t - T, D)
                        return T + u + a * u * u / (2 * D) + max(0.0, t - T - D)
                bolge = list(range(j, j + 6))
                kaydir_notalar(j, f)
            son_kullanilan = bolge[-1]
            out.append({"tur": tur, "deger": deger, "yon": -1 if tur in ("ACELE", "ERKEN_GIRIS") else 1, "j": bolge})
            break
    return out


# K-075 (a) GİRİŞ (ön-kayıt docs/olcumler/v5-ritim-iki-onkayit.md §3). Sentetik eserlerde yazılı sus yok: `giris`
# koşulunda hedef partide (en çok notalı) bir notadan önceki nota silinir (yazılı sus): giriş ölçü başındaysa sus ≥ 0,5
# dörtlük, değilse ≥ 1 dörtlük; silinen nota fermatasız, bağsız; iki sus arası ≥ 4 nota, en çok 10. Eser kopyası `<kimlik>~sus` (aynı tempo eğrisi tohumu). Hatalı örnekte 1–2 giriş
# ±Δ kayar (KALICI: şarkıcı yeni konumdan sürer); erken girişte araya giren sus kısalır.
GIRIS_TURLERI = [("ERKEN_GIRIS", 250.0), ("GEC_GIRIS", 250.0), ("ERKEN_GIRIS", 150.0), ("GEC_GIRIS", 150.0)]
GIRIS_TOHUM = 0x6125
SUS_ARALIK, SUS_EN_COK = 4, 10


def sus_ekle(p):
    """Parça kopyası: en çok notalı (eşlik olmayan) partide giriş olacak notalardan öncekileri siler. Dönüş (kopya, parti id)."""
    p2 = copy.deepcopy(p)
    p2.kimlik = p.kimlik + "~sus"
    hat = max([l for l in p2.partiler if not l.eslik and l.parti != kn.ESLIK], key=lambda l: len(l.notalar))
    ns = sorted(hat.notalar, key=lambda n: (n.bas, -n.midi))
    baslar = {round(q, 6) for q in p2.olcu_baslari()}
    ferm = {round(x, 6) for x in p2.fermatalar}
    sil, son = [], -SUS_ARALIK
    for k in range(5, len(ns) - 2):
        a, o, n = ns[k - 2], ns[k - 1], ns[k]
        if k - son < SUS_ARALIK or len(sil) >= SUS_EN_COK:
            continue
        if (round(n.bas, 6) not in baslar and o.sure < 1.0) or o.sure < 0.5 or o.legato or round(o.bas, 6) in ferm or round(n.bas, 6) in ferm:
            continue
        if abs(a.bas + a.sure - o.bas) > 1e-6 or abs(o.bas + o.sure - n.bas) > 1e-6 or a.bas >= o.bas:
            continue
        sil.append(o)
        a.legato = False
        son = k
    kimlikler = {id(x) for x in sil}
    hat.notalar = [x for x in hat.notalar if id(x) not in kimlikler]
    return p2, hat.id


def _giris_hata_ekle(eser, lid, nl, rnd, kaydir, t0, t1):
    """Pencerede yazılı sustan sonraki 1 (uzun kayıtta 2) girişi ±Δ kaydırır (KALICI). Dönüş hata kayıtları."""
    ns = eser.notalar[lid]
    girisler = [j for j in range(9, len(nl) - 3) if ns[j][1] - (ns[j - 1][1] + ns[j - 1][2]) > 1e-3
                and nl[j - 8]["bas"] >= t0 + 0.3 and nl[j + 2]["son"] <= t1 - 1.0]
    sayi = 1 if (t1 - t0) < 40.0 or len(girisler) < 3 else 2
    rnd.shuffle(girisler)
    out, kullanilan = [], []
    for m in range(sayi):
        tur, deger = GIRIS_TURLERI[(kaydir + m) % len(GIRIS_TURLERI)]
        d = (-1 if tur == "ERKEN_GIRIS" else 1) * deger / 1000.0
        for j in girisler:
            if any(abs(j - u) < 9 for u in kullanilan):
                continue
            if d < 0 and nl[j]["bas"] + d < nl[j - 1]["bas"] + 0.2:
                continue
            for c in nl[j:]:
                c["bas"] += d
                c["son"] += d
            nl[j - 1]["son"] = min(nl[j - 1]["son"], nl[j]["bas"] - 0.02)
            kullanilan.append(j)
            out.append({"tur": tur, "deger": deger, "yon": -1 if d < 0 else 1, "j": list(range(j, min(len(nl), j + 3)))})
            break
    return out


def _pencere(eser, nl, rnd, kapsam):
    """Kayıt penceresi [t0, t1] (eser zamanı). Kısmi: 15–60 sn eserin rastgele yerinden (nota başına yakın bir noktadan)."""
    toplam = eser.sure - 1.0
    if kapsam == "tam" or toplam <= KISMI_MIN + 4:
        return 0.0, min(toplam + 0.5, TAM_SINIR_SN)
    L = rnd.uniform(KISMI_MIN, min(KISMI_MAX, toplam - 2.0))
    en_gec = max(0.5, toplam - L)
    basla = [n["bas"] for n in nl if n["bas"] <= en_gec]
    t0 = max(0.0, (rnd.choice(basla) if basla else 0.0) - rnd.uniform(0.0, 0.3))
    return t0, min(t0 + L, toplam + 0.5)


def _kes(nl, t0, t1):
    """Pencereye giren notalar (kayıt saniyesine kaydırılmış sentez listesi) ve kapsanan notaların indeksi."""
    sentez, kapsanan = [], []
    L = t1 - t0
    for c in nl:
        if not c["var"]:
            continue
        b, s = c["bas"] - t0, c["son"] - t0
        if s <= 0.02 or b >= L - 0.02:
            continue
        sentez.append((c, max(0.0, b), min(L, s)))
    for j, c in enumerate(nl):
        b = (c["bas"] - t0) if c["var"] else (c["plan_bas"] - t0)
        s = (c["son"] - t0) if c["var"] else (c["plan_son"] - t0)
        if b >= 0.0 and s <= L - 0.05:
            kapsanan.append(j)
    return sentez, kapsanan


def _gurultu_ev(x, sr, rnd, nrng):
    """Ev gürültüsü: şebeke uğultusu + birkaç ani ses (kapı/tabak) + (yarı olasılıkla) sürekli oda uğultusu."""
    t = np.arange(len(x)) / sr
    guc = float(np.sqrt(np.mean(x ** 2)) + 1e-9)
    y = x + guc * 10 ** (-32 / 20) * (np.sin(2 * np.pi * 50 * t) + 0.4 * np.sin(2 * np.pi * 100 * t))
    olay = []
    for _ in range(rnd.randint(2, 5)):
        t0 = rnd.uniform(0.5, max(0.6, len(x) / sr - 1.0))
        k = int(rnd.uniform(0.04, 0.35) * sr)
        s0 = int(t0 * sr)
        g = nrng.normal(0, 1, k) * np.exp(-np.linspace(0, 8, k))
        g = np.convolve(g, np.ones(rnd.choice([1, 3, 9])) / 1.0, mode="same")
        a = rnd.uniform(0.3, 1.2) * guc * 3
        b = min(len(y), s0 + k)
        y[s0:b] += a * g[: b - s0] / (np.max(np.abs(g)) + 1e-9)
        olay.append(round(t0, 2))
    return y, olay


def ornek_uret(eser, eser2, ornek_id, kume, tarif, tohum, hata_kaydir):
    """Bir örnek: (dogruluk dict, kayıt float32). [eser2]: ilgisiz kayıtta ses kaynağı eser (aksi halde None)."""
    kosul, kapsam, hatali = tarif
    rnd = random.Random(tohum)
    nrng = np.random.default_rng(tohum)
    ses_eser = eser2 if kosul == "ilgisiz" else eser
    pr = [l for l in ses_eser.partiler]
    hedef = rnd.choice(pr)
    if kosul == "ritim":   # bölüm ritim örneği: en çok notalı parti (seyrek partide 6 notalık bölüm sığmaz)
        hedef = max(pr, key=lambda l: len(ses_eser.notalar[l["id"]]))
    elif kosul == "giris":  # giriş örneği: sus eklenen parti
        hedef = next(l for l in pr if l["id"] == ses_eser.sus_parti)
    sar = ks.Sarkici.rastgele(rnd, ks.tini_ad(hedef["ad"]))
    sar.kayma_cent_dk = 0.0
    ortam = ks.Ortam.rastgele(rnd)
    ortam.snr_db = rnd.uniform(28, 40)
    nl = _notalar_uret(ses_eser, hedef["id"], sar, sar.tohum)
    t0, t1 = _pencere(ses_eser, nl, rnd, kapsam)
    bolum_h = []
    if kosul == "ritim":
        bolum_h = _bolum_hata_ekle(ses_eser, hedef["id"], nl, random.Random(tohum ^ BOLUM_TOHUM), hata_kaydir, t0, t1)
    elif kosul == "giris":
        if hatali:
            bolum_h = _giris_hata_ekle(ses_eser, hedef["id"], nl, random.Random(tohum ^ GIRIS_TOHUM), hata_kaydir, t0, t1)
    elif hatali:
        _hata_ekle(nl, rnd, hata_kaydir, t0, t1)
    L = t1 - t0
    sentez_listesi, kapsanan = _kes(nl, t0, t1)
    # genel ton (ölçülen − yazılı): kayıt başında kayma + eğim; hata ve doğal sapmadan ayrı
    ton = {"kayma_cent": 0.0, "egim_cent_dk": 0.0}
    if kosul == "ton_sabit":
        ton["kayma_cent"] = rnd.choice([-1, 1]) * rnd.uniform(20, 100)
    elif kosul == "ton_yavas":
        ton["kayma_cent"] = rnd.uniform(-30, 30)
        ton["egim_cent_dk"] = rnd.choice([-1, 1]) * rnd.uniform(10, 60)

    def ton_cent(trel):
        return ton["kayma_cent"] + ton["egim_cent_dk"] * trel / 60.0

    notalar_s, extra = [], []
    for c, b, s in sentez_listesi:
        hc = c["hata"].get("cent", 0.0) if c["hata"] else 0.0
        mid = (b + s) / 2
        notalar_s.append(ks.SesNota(c["midi"], b, s, c["sesli"], c["dogal"] + hc + ton_cent(mid), c["legato"], c["sozlu"]))
        if c.get("fazla"):
            f = c["fazla"]
            fb, fs = f["bas"] - t0, min(L, f["son"] - t0)
            if fs - fb > 0.05 and fb >= 0:
                notalar_s.append(ks.SesNota(f["midi"], fb, fs, c["sesli"], c["dogal"] + ton_cent((fb + fs) / 2), False, True))
                extra.append((c, fb, fs))
    notalar_s.sort(key=lambda n: n.bas)
    x = ks.sentezle(notalar_s, sar, SR, np.random.default_rng(sar.tohum), L)
    eslik_bilgi = None
    if kosul == "eslik":
        diger = [l for l in ses_eser.skor["partiler"] if l["id"] != hedef["id"]]
        arka = np.zeros_like(x)
        mod = rnd.choice(["partiler", "piyano", "karisik"]) if any(l["parti"] != kn.ESLIK for l in diger) else "piyano"
        for l in diger:
            if l["parti"] == kn.ESLIK and mod == "partiler":
                continue
            lns = ses_eser.notalar[l["id"]]
            sn = [ks.SesNota(m, max(0.0, ses_eser.esle(b) - t0), min(L, ses_eser.esle(b + d) - t0 - 0.04)) for (m, b, d, *_r) in lns
                  if ses_eser.esle(b + d) - t0 > 0.05 and ses_eser.esle(b) - t0 < L - 0.05]
            if not sn:
                continue
            if l["parti"] == kn.ESLIK or mod == "piyano":
                arka += ks.eslik_sentezle(sn, SR, L)[: len(arka)]
            else:
                s2 = ks.Sarkici.rastgele(rnd, ks.tini_ad(l["ad"]))
                s2.kayma_cent_dk = 0.0
                for q in sn:
                    q.legato, q.unsuz = False, True
                arka += ks.sentezle(sn, s2, SR, np.random.default_rng(s2.tohum), L)[: len(arka)]
        db = rnd.uniform(-11.0, -3.0)
        g_ana, g_arka = ks._aktif_guc(x, SR), ks._aktif_guc(arka, SR) or 1.0
        arka *= math.sqrt(g_ana / g_arka * 10 ** (db / 10))
        x = x + arka
        eslik_bilgi = {"mod": mod, "seviye_db": round(db, 2)}
    gurultu_bilgi = None
    if kosul == "gurultu":
        ortam.snr_db = rnd.uniform(5, 15)
        x, olay = _gurultu_ev(x, SR, rnd, nrng)
        gurultu_bilgi = {"snr_db": round(ortam.snr_db, 2), "ani_ses_sn": olay, "sebeke_uguldusu": True}
    kayit = ks.ortama_koy(x, ortam, np.random.default_rng(tohum + 7), SR).astype(np.float32)

    # ---------- doğruluk
    notalar_d = []
    for j in kapsanan:
        c = nl[j]
        trel = ((c["bas"] + c["son"]) / 2 - t0) if c["var"] else ((c["plan_bas"] + c["plan_son"]) / 2 - t0)
        hc = c["hata"].get("cent", 0.0) if c["hata"] else 0.0
        hata = None
        if c["hata"]:
            hata = dict(c["hata"])
        elif c.get("fazla_hata"):
            hata = {"tur": "FAZLA_NOTA"}
        zms = (c["bas"] - c["plan_bas"]) * 1000.0 if c["var"] else None
        notalar_d.append({
            "nota_indeksi": c["yazili_nota"], "olcu": c["olcu"], "yazili_olcu": c["yazili_olcu"], "midi": c["midi"],
            "kayit_bas": round(c["bas"] - t0, 4) if c["var"] else None, "kayit_son": round(c["son"] - t0, 4) if c["var"] else None,
            "plan_bas": round(c["plan_bas"] - t0, 4), "hata": hata, "etkilenen": bool(c["etkilenen"]),
            "perde_cent": round(c["dogal"] + hc, 2) if c["var"] else None, "ton_cent": round(ton_cent(trel), 2),
            "zaman_sapma_ms": round(zms, 1) if zms is not None else None,
            "kisa": bool(c["var"] and (c["son"] - c["bas"]) < 0.12), "bag": bool(c["bag"] or c["legato"]),
        })
    fazla = [{"ardindan_nota": c["yazili_nota"], "midi": c["midi"] + 0, "kayit_bas": round(fb, 4), "kayit_son": round(fs, 4)}
             for c, fb, fs in extra]
    for f, (c, fb, fs) in zip(fazla, extra):
        f["midi"] = c["fazla"]["midi"]
    if kosul == "ilgisiz":
        yer = {"var": False, "kaynak_eser": ses_eser.p.kimlik, "kaynak_parti": hedef["ad"]}
    else:
        ilk = min((nl[j] for j in kapsanan), key=lambda c: c["olcu"]) if kapsanan else nl[0]
        son = max((nl[j] for j in kapsanan), key=lambda c: c["olcu"]) if kapsanan else nl[-1]
        yer = {"var": True, "olcu_bas": ilk["olcu"], "olcu_son": son["olcu"], "yazili_olcu_bas": ilk["yazili_olcu"],
               "yazili_olcu_son": son["yazili_olcu"], "olcu_eslemesi": eser.yazili_olcu, "kayit_basi_calinan_sn": round(t0, 3),
               "ilk_nota": ilk["yazili_nota"], "son_nota": son["yazili_nota"]}
    tur_say = {}
    for n in notalar_d:
        if n["hata"]:
            tur_say[n["hata"]["tur"]] = tur_say.get(n["hata"]["tur"], 0) + 1
    for h in bolum_h:
        k = f'{h["tur"]}_{h["deger"]:g}'
        tur_say[k] = tur_say.get(k, 0) + 1
    d = {
        "surum": SURUM, "ornek": ornek_id, "kume": kume, "eser": eser.p.kimlik, "parti": hedef["ad"], "parti_id": hedef["id"],
        "kosul": kosul, "kapsam": "tam" if (kapsam == "tam" and L > 0.9 * (ses_eser.sure - 1.0)) else kapsam, "hatali": bool(hatali),
        "tohum": tohum, "sr": SR, "sure_sn": round(L, 3), "yer": yer, "ton": {k: round(v, 2) for k, v in ton.items()} if kosul != "ilgisiz" else None,
        "eslik": eslik_bilgi, "gurultu": gurultu_bilgi, "ortam": ortam.sozluk(), "sarkici": sar.sozluk(),
        "zaman_modeli": {"ad": ZAMAN_MODELI, "sigma_ms": round(_zaman_sigma_sn(sar) * 1000, 1)},
        "notalar": notalar_d, "fazla_notalar": fazla,
        "bolum_hatalari": [{"tur": h["tur"], "deger": h["deger"], "yon": h["yon"],
                            "nota_indeksleri": [nl[k]["yazili_nota"] for k in h["j"]],
                            "olcu_bas": nl[h["j"][0]]["olcu"], "olcu_son": nl[h["j"][-1]]["olcu"],
                            "kayit_bas": round(nl[h["j"][0]]["bas"] - t0, 4), "kayit_son": round(nl[h["j"][-1]]["son"] - t0, 4)}
                           for h in bolum_h],
        "ozet": {"nota": len(notalar_d), "hata_sayilari": tur_say, "kisa_nota": sum(1 for n in notalar_d if n["kisa"])},
    }
    return d, kayit


# ------------------------------------------------------------------ iş listesi

def _araliklar(eser, lid):
    ns = eser.notalar[lid]
    return [ns[i + 1][0] - ns[i][0] for i in range(len(ns) - 1)]


def _ngram(a, n=7):
    return {tuple(a[i:i + n]) for i in range(len(a) - n + 1)}


def ilgisiz_kaynak(adaylar, eser, yukle):
    """Eserin hiçbir partisiyle 7 ardışık aralık paylaşmayan (başka koral/prosedürel) bir kaynak eser seçer."""
    hedef = set()
    for l in eser.partiler:
        hedef |= _ngram(_araliklar(eser, l["id"]))
    for k in adaylar:
        e2 = yukle(k)
        if e2 is None or e2.p.kimlik == eser.p.kimlik:
            continue
        if all(not (_ngram(_araliklar(e2, l["id"])) & hedef) for l in e2.partiler):
            return e2
    return None


_ONBELLEK = {}


def _yukle(taban, kaynak):
    kimlik, tur, kay = kaynak
    if kimlik not in _ONBELLEK:
        p = eser_yukle(kimlik, tur, kay, taban)
        _ONBELLEK[kimlik] = None if p is None else Eser(p, _tohum(taban, kimlik))
        if len(_ONBELLEK) > 24:
            _ONBELLEK.pop(next(iter(_ONBELLEK)))
    return _ONBELLEK[kimlik]


def _yukle_sus(taban, kaynak):
    kimlik, tur, kay = kaynak
    k2 = kimlik + "~sus"
    if k2 not in _ONBELLEK:
        p = eser_yukle(kimlik, tur, kay, taban)
        if p is None:
            _ONBELLEK[k2] = None
        else:
            p2, lid = sus_ekle(p)
            _ONBELLEK[k2] = Eser(p2, _tohum(taban, kimlik))
            _ONBELLEK[k2].sus_parti = lid
        if len(_ONBELLEK) > 24:
            _ONBELLEK.pop(next(iter(_ONBELLEK)))
    return _ONBELLEK[k2]


def _is(is_):
    (ornek_id, kume, kaynak, ilgisiz_adaylar, tarif, tohum, hata_kaydir, taban, cikti) = is_
    t0 = time.time()
    eser = _yukle_sus(taban, kaynak) if tarif[0] == "giris" else _yukle(taban, kaynak)
    if eser is None:
        return None
    eser2 = None
    if tarif[0] == "ilgisiz":
        eser2 = ilgisiz_kaynak(ilgisiz_adaylar, eser, lambda k: _yukle(taban, k))
        if eser2 is None:
            return None
    d, kayit = ornek_uret(eser, eser2, ornek_id, kume, tarif, tohum, hata_kaydir)
    od = os.path.join(cikti, kume, ornek_id)
    os.makedirs(od, exist_ok=True)
    ed = os.path.join(cikti, "eserler", eser.p.kimlik)
    os.makedirs(ed, exist_ok=True)
    if not os.path.exists(os.path.join(ed, "nota.json")):
        _yaz_json(os.path.join(ed, "nota.json"), eser.skor)
    ks.wav_yaz(os.path.join(od, "kayit.wav"), kayit, SR)
    _yaz_json(os.path.join(od, "dogruluk.json"), d)
    return {"ornek": ornek_id, "kume": kume, "eser": d["eser"], "kosul": d["kosul"], "kapsam": d["kapsam"], "hatali": d["hatali"],
            "sure_sn": d["sure_sn"], "nota": d["ozet"]["nota"], "hata_sayilari": d["ozet"]["hata_sayilari"],
            "uretim_sn": round(time.time() - t0, 2)}


def _yaz_json(yol, o):
    with open(yol, "w", encoding="utf-8") as fh:
        json.dump(o, fh, ensure_ascii=False, separators=(",", ":"))
        fh.write("\n")


def is_listesi(g, kaynaklar):
    """Küme başına örnek planı: örnek i → eser (kümenin eser havuzundan döngüsel), tarif (i mod 16), tohum (taban + sıra)."""
    isler = []
    per = {"dev": [k for k in kaynaklar if kn.kume(k[0]) == "dev"], "test": [k for k in kaynaklar if kn.kume(k[0]) == "test"]}
    if g.kume == "duman":
        # duman: ayrım gerekmez; havuzun ilk eserleri (prosedürel + Bach karışık), tarif seçili 5
        havuz_d = [k for k in kaynaklar if k[1] == "pro"][:3] + [k for k in kaynaklar if k[1] == "bach"][:3]
        havuz_d = (havuz_d or kaynaklar)
        for i in range(g.duman):
            tarif = TARIFLER[DUMAN_TARIFLERI[i % len(DUMAN_TARIFLERI)]]
            kay = havuz_d[(i * 2 + 1) % len(havuz_d)]
            aday = [k for k in havuz_d if k[0] != kay[0]] + [k for k in kaynaklar if k[0] != kay[0]][:40]
            isler.append((f"kd-{i:03d}", "duman", kay, aday, tarif, g.tohum + 90_000 + i, i * 3, g.tohum, g.cikti))
        return isler
    if g.giris:
        # K-075 (a): yalnız dev eserlerinden giriş örnekleri (kg-NNNN); i mod 3 = 0 temiz (sus var, hata yok), diğerleri hatalı
        eserler = per["dev"]
        for i in range(g.giris):
            kay = eserler[(i * 13 + 3) % len(eserler)]
            isler.append((f"kg-{i:04d}", "dev", kay, [], ("giris", "tam", i % 3 != 0), g.tohum + 70_000 + i, i, g.tohum, g.cikti))
        return isler
    if g.ritim:
        # K-072: yalnız dev eserlerinden bölüm ritim örnekleri (kr-NNNN); test yarısına dokunulmaz
        eserler = per["dev"]
        for i in range(g.ritim):
            kay = eserler[(i * 11 + 5) % len(eserler)]
            tarif = ("ritim", "tam", True)
            isler.append((f"kr-{i:04d}", "dev", kay, [], tarif, g.tohum + 50_000 + i, i, g.tohum, g.cikti))
        return isler
    for kume, sayi in (("dev", g.dev if g.kume in ("dev", "hepsi") else 0), ("test", g.test if g.kume in ("test", "hepsi") else 0)):
        eserler = per[kume]
        if sayi and not eserler:
            raise SystemExit(f"{kume} kümesi için eser yok (Bach dizini: {g.bach_dizin})")
        for i in range(sayi):
            kay = eserler[i % len(eserler)]
            tarif = TARIFLER[i % len(TARIFLER)]
            aday = [eserler[(i * 7 + 3 + s) % len(eserler)] for s in range(1, min(40, len(eserler)))]   # aynı küme
            isler.append((f"k{kume[0]}-{i:04d}", kume, kay, aday, tarif, g.tohum + 1000 * (kume == "test") + i, i * 5, g.tohum, g.cikti))
    return isler


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--cikti", default=VARSAYILAN)
    a.add_argument("--bach-dizin", default=BACH, help="music21 corpus/bach (yerel; ağ yok)")
    a.add_argument("--pro", type=int, default=60, help="prosedürel eser sayısı")
    a.add_argument("--kume", default="duman", choices=["dev", "test", "hepsi", "duman"])
    a.add_argument("--dev", type=int, default=150)
    a.add_argument("--test", type=int, default=100)
    a.add_argument("--duman", type=int, default=5)
    a.add_argument("--tohum", type=int, default=6060)
    a.add_argument("--is", dest="is_sayisi", type=int, default=2)
    a.add_argument("--ritim", type=int, default=0, help="K-072: yalnız N bölüm ritim örneği (dev; kr-NNNN), başka örnek üretilmez")
    a.add_argument("--giris", type=int, default=0, help="K-075 (a): yalnız N giriş örneği (dev; kg-NNNN; yazılı suslu eser kopyası)")
    g = a.parse_args()
    kaynaklar = havuz(g.bach_dizin, g.tohum, g.pro)
    isler = is_listesi(g, kaynaklar)
    t0 = time.time()
    if g.is_sayisi > 1 and len(isler) > 1:
        with ProcessPoolExecutor(g.is_sayisi) as h:
            sonuc = list(h.map(_is, isler))
    else:
        sonuc = [_is(x) for x in isler]
    sonuc = [s for s in sonuc if s]
    os.makedirs(g.cikti, exist_ok=True)
    for kume in sorted({s["kume"] for s in sonuc}):
        ss = [s for s in sonuc if s["kume"] == kume]
        sayi = {}
        for s in ss:
            sayi[s["kosul"]] = sayi.get(s["kosul"], 0) + 1
        _yaz_json(os.path.join(g.cikti, kume, "manifest-giris.json" if g.giris else ("manifest-ritim.json" if g.ritim else "manifest.json")), {"surum": SURUM, "taban_tohum": g.tohum, "kume": kume, "ornekler": ss,
                  "kosul_sayilari": sayi, "zaman_modeli": ZAMAN_MODELI, "eser_sayisi": len({s["eser"] for s in ss})})
        print(f"kontrol {kume}: {len(ss)} örnek, eser {len({s['eser'] for s in ss})}, " + ", ".join(f"{k} {v}" for k, v in sorted(sayi.items())))
    print(f"süre {time.time() - t0:.1f} sn")


if __name__ == "__main__":
    main()
