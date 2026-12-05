#!/usr/bin/env python3
"""Görev 7 Ek 1 §2: test külliyatı üreticisinin birim testleri. Çalıştırma: python3 scripts/kulliyat_testleri.py"""
import importlib.util, json, os, sys, tempfile, unittest

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(KOK, "scripts"))
import kulliyat_nota as kn  # noqa: E402

KUCUK_KORAL = b"""<?xml version="1.0" encoding="UTF-8"?>
<score-partwise version="3.1"><movement-title>Deneme</movement-title>
<part-list>
<score-part id="P1"><part-name>Soprano</part-name></score-part>
<score-part id="P2"><part-name>Alto</part-name></score-part>
<score-part id="P3"><part-name>Tenor</part-name></score-part>
<score-part id="P4"><part-name>Bass</part-name></score-part>
</part-list>
""" + b"".join(
    f"""<part id="P{i}">
<measure number="0"><attributes><divisions>2</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>
<note><pitch><step>{s}</step><octave>{o}</octave></pitch><duration>2</duration><voice>1</voice><type>quarter</type><lyric><text>la</text></lyric></note>
</measure>
<measure number="1"><barline location="left"><repeat direction="forward"/></barline>
<note><pitch><step>{s}</step><octave>{o}</octave></pitch><duration>4</duration><tie type="start"/><voice>1</voice></note>
<note><pitch><step>{s}</step><octave>{o}</octave></pitch><duration>2</duration><tie type="stop"/><voice>1</voice></note>
<note><pitch><step>{s}</step><alter>1</alter><octave>{o}</octave></pitch><duration>2</duration><voice>1</voice><notations><fermata/></notations></note>
<barline location="right"><repeat direction="backward"/></barline>
</measure>
<measure number="2"><note><rest/><duration>2</duration></note><note><pitch><step>{s}</step><octave>{o}</octave></pitch><duration>6</duration><voice>1</voice></note></measure>
</part>
""".encode() for i, (s, o) in enumerate([("G", 4), ("D", 4), ("B", 3), ("G", 2)], 1)) + b"</score-partwise>"


class BachOkumaTest(unittest.TestCase):
    def setUp(self):
        self.p = kn.musicxml_oku(KUCUK_KORAL, "deneme")

    def test_dort_parti_ve_adlar(self):
        self.assertEqual([x.ad for x in self.p.partiler], ["Soprano", "Alto", "Tenor", "Bas"])

    def test_anakruz_olcusu_kisa_ve_etiketi_sifir(self):
        self.assertEqual(self.p.olculer[0].ceyrek, 1.0)
        self.assertEqual(self.p.olculer[0].etiket, "0")
        self.assertEqual(self.p.olculer[1].ceyrek, 4.0)

    def test_bag_birlesir_ve_alterasyon_okunur(self):
        s = self.p.partiler[0].notalar
        self.assertEqual([(n.midi, n.bas, n.sure) for n in s], [(67, 0.0, 1.0), (67, 1.0, 3.0), (68, 4.0, 1.0), (67, 6.0, 3.0)])
        self.assertEqual(s[0].soz, "la")

    def test_tekrar_ve_fermata(self):
        self.assertEqual(self.p.form["tekrarBas"], [2])
        self.assertEqual(self.p.form["tekrarSon"], [2])
        self.assertEqual(self.p.fermatalar, [4.0])


class AcilimTest(unittest.TestCase):
    """Form.ac (Kotlin) ile aynı çalma sırası."""

    def test_dolapli_tekrar(self):
        f = {"tekrarBas": [2], "tekrarSon": [4], "dolaplar": [[4, 1], [5, 2]]}
        self.assertEqual(kn.acilim(f, 6), [1, 2, 3, 4, 2, 3, 5, 6])

    def test_ds_al_fine(self):
        f = {"tekrarBas": [], "tekrarSon": [], "dolaplar": [], "segno": 2, "ds": 5, "fine": 3}
        self.assertEqual(kn.acilim(f, 5), [1, 2, 3, 4, 5, 2, 3])

    def test_ds_al_coda(self):
        f = {"segno": 2, "ds": 4, "codayaGit": 3, "coda": 5}
        self.assertEqual(kn.acilim(f, 6), [1, 2, 3, 4, 2, 3, 5, 6])

    def test_bastan_tekrar(self):
        self.assertEqual(kn.acilim({"tekrarSon": [2]}, 3), [1, 2, 1, 2, 3])


class SkorJsonTest(unittest.TestCase):
    def test_zamanlar_tempo_degisimine_uyar(self):
        p = kn.musicxml_oku(KUCUK_KORAL, "deneme")
        p.tempolar = [(0.0, 60.0, None), (5.0, 120.0, "Allegro")]
        j = kn.skor_json(p)
        self.assertEqual(j["bicim"], "nota-uyumu-nota")
        o = j["olculer"]
        self.assertAlmostEqual(o[0]["bas"], 0.0)
        self.assertAlmostEqual(o[1]["bas"], 1.0)
        self.assertAlmostEqual(o[2]["bas"], 5.0)  # 4 çeyrek × 1 sn
        self.assertAlmostEqual(o[2]["son"], 7.0)  # q5–9 120 bpm: 4 × 0,5 sn
        sop = j["partiler"][0]["notalar"]
        self.assertAlmostEqual(sop[3][1], 5.5)  # q6 = 5 + 1 × 0,5
        self.assertAlmostEqual(sop[3][2], 1.5)
        self.assertEqual(j["partiler"][0]["notalar"][0][5], "la")
        self.assertEqual(j["form"]["tekrarSon"], [2])

    def test_akor_gruplari_parti_icinde_artar(self):
        j = kn.skor_json(kn.musicxml_oku(KUCUK_KORAL, "deneme"))
        gruplar = [n[4] for l in j["partiler"] for n in l["notalar"]]
        self.assertEqual(len(gruplar), len(set(gruplar)))


class ProsedurelTest(unittest.TestCase):
    def test_deterministik(self):
        a = kn.skor_json(kn.prosedurel(7))
        b = kn.skor_json(kn.prosedurel(7))
        self.assertEqual(json.dumps(a), json.dumps(b))
        self.assertNotEqual(json.dumps(a), json.dumps(kn.skor_json(kn.prosedurel(8))))

    def test_ses_yurutme_kurallari(self):
        for t in range(25):
            p = kn.prosedurel(t)
            self.assertEqual(kn.ses_yurutme_ihlalleri(p), [], f"tohum {t}")

    def test_cesitlilik(self):
        ps = [kn.prosedurel(t) for t in range(40)]
        turler = {p.dizilis for p in ps}
        self.assertTrue({"SATB", "SSA", "TTBB"} <= turler)
        self.assertTrue(any(p.eslikli for p in ps) and any(not p.eslikli for p in ps))
        self.assertTrue(any(p.form and p.form.get("ds") for p in ps))
        self.assertTrue(any(p.form and p.form.get("dolaplar") for p in ps))
        self.assertTrue(any(len(p.tempolar) > 1 for p in ps))
        self.assertTrue(any(any(n.legato for l in p.partiler for n in l.notalar) for p in ps))
        # melizma: bir hecede birden çok nota (sonraki notaların sözü yok, legato)
        self.assertTrue(any(p.melizma_sayisi > 0 for p in ps))
        sureler = {n.sure for p in ps for l in p.partiler for n in l.notalar}
        self.assertTrue(min(sureler) <= 0.25 and max(sureler) >= 4.0)

    def test_eslik_partisi_piyano(self):
        p = next(kn.prosedurel(t) for t in range(40) if kn.prosedurel(t).eslikli)
        eslik = [l for l in p.partiler if l.eslik]
        self.assertTrue(eslik and all(l.parti == "Piyano" for l in eslik))


class MusicXmlYazmaTest(unittest.TestCase):
    def test_gidis_donus(self):
        for t in range(6):
            p = kn.prosedurel(t)
            x = kn.musicxml(p)
            q = kn.musicxml_oku(x.encode(), p.kimlik)
            for a, b in zip(p.partiler, q.partiler):
                self.assertEqual([(n.midi, n.bas, n.sure) for n in a.notalar], [(n.midi, n.bas, n.sure) for n in b.notalar], f"tohum {t} {a.ad}")
            self.assertEqual(p.form or {}, {k: v for k, v in (q.form or {}).items()} or {}, f"tohum {t}")
            self.assertEqual([round(t_[1]) for t_ in p.tempolar], [round(t_[1]) for t_ in q.tempolar])


class KumeTest(unittest.TestCase):
    def test_deterministik_ve_orani(self):
        ad = [f"p{i}" for i in range(1000)]
        k = [kn.kume(a) for a in ad]
        self.assertEqual(k, [kn.kume(a) for a in ad])
        oran = k.count("test") / len(k)
        self.assertTrue(0.36 < oran < 0.44, oran)


import numpy as np  # noqa: E402
import kulliyat_ses as ks  # noqa: E402


def f0_tahmin(x, sr):
    """Otokorelasyonla temel frekans (test yardımcısı; üreticiden bağımsız)."""
    x = x - x.mean()
    n = len(x)
    r = np.fft.irfft(np.abs(np.fft.rfft(x, 2 * n)) ** 2)[:n]
    lo, hi = int(sr / 1000), int(sr / 60)
    k = lo + int(np.argmax(r[lo:hi]))
    a, b, c = r[k - 1], r[k], r[k + 1]
    k = k + 0.5 * (a - c) / (a - 2 * b + c)
    return sr / k


class SentezTest(unittest.TestCase):
    sr = 22050

    def test_duz_nota_perdesi(self):
        for midi, tini in ((45, "bas"), (69, "soprano")):
            sar = ks.Sarkici.duz(tini)
            x = ks.sentezle([ks.SesNota(midi, 0.1, 1.2, sesli="a")], sar, self.sr)
            f = f0_tahmin(x[int(0.5 * self.sr):int(0.9 * self.sr)], self.sr)
            self.assertLess(abs(1200 * np.log2(f / (440 * 2 ** ((midi - 69) / 12)))), 3, (midi, f))

    def test_merkez_kaymasi_etiketi_uyar(self):
        sar = ks.Sarkici.duz("tenor")
        x = ks.sentezle([ks.SesNota(57, 0.1, 1.2, sesli="o", merkez_cent=-150)], sar, self.sr)
        f = f0_tahmin(x[int(0.5 * self.sr):int(0.9 * self.sr)], self.sr)
        self.assertLess(abs(1200 * np.log2(f / 220.0) + 150), 4)

    def test_tini_farki(self):
        a = ks.sentezle([ks.SesNota(60, 0.0, 1.0, sesli="a")], ks.Sarkici.duz("bas"), self.sr)
        b = ks.sentezle([ks.SesNota(60, 0.0, 1.0, sesli="a")], ks.Sarkici.duz("soprano"), self.sr)
        self.assertGreater(np.mean(np.abs(a - b)), 0.01)

    def test_sarkici_parametre_araliklari(self):
        import random
        for t in range(200):
            s = ks.Sarkici.rastgele(random.Random(t), "alto")
            self.assertTrue(4.5 <= s.vibrato_hz <= 7.0 and 15 <= s.vibrato_cent_min <= s.vibrato_cent_max <= 80)
            self.assertTrue(0.040 <= s.portamento_sn <= 0.200)
            self.assertTrue(0 <= s.atak_sapma_sn <= 0.120)
            self.assertTrue(0 <= abs(s.kayma_cent_dk) <= 30)

    def test_ortam_araliklari(self):
        import random
        for t in range(200):
            o = ks.Ortam.rastgele(random.Random(t))
            self.assertTrue(0.2 <= o.rt60 <= 1.2 and 10 <= o.snr_db <= 40 and -20 <= o.arkaplan_db <= -3)

    def test_snr_karisimi(self):
        rnd = np.random.default_rng(1)
        x = np.sin(np.arange(self.sr * 2) * 2 * np.pi * 200 / self.sr).astype(np.float64)
        y, gurultu = ks.gurultu_ekle(x, 20.0, rnd, self.sr, ayri=True)
        snr = 10 * np.log10(np.mean(x ** 2) / np.mean(gurultu ** 2))
        self.assertAlmostEqual(snr, 20.0, delta=0.3)

    def test_oda_yankisi_rt60(self):
        h = ks.oda_tepkisi(0.8, self.sr, np.random.default_rng(3))
        e = np.cumsum(h[::-1] ** 2)[::-1]
        db = 10 * np.log10(e / e[0] + 1e-30)
        t5, t35 = np.argmax(db <= -5), np.argmax(db <= -35)
        rt = (t35 - t5) / self.sr * 2.0  # T30 × 2
        self.assertAlmostEqual(rt, 0.8, delta=0.15)


class PerformansTest(unittest.TestCase):
    def setUp(self):
        self.p = kn.prosedurel(3)

    def test_deterministik(self):
        a = ks.performans(self.p, tohum=5)
        b = ks.performans(self.p, tohum=5)
        self.assertEqual(json.dumps(a.etiket), json.dumps(b.etiket))
        self.assertTrue(np.array_equal(a.ses["temiz"], b.ses["temiz"]))

    def test_etiketler_ve_hata_siniflari(self):
        sinif = set()
        for t in range(6):
            pf = ks.performans(kn.prosedurel(t), tohum=t, sure_siniri=None, ses_uret=t == 0)
            e = pf.etiket
            self.assertIn(e["parti"], [l["id"] for l in kn.skor_json(kn.prosedurel(t))["partiler"]])
            for n in e["notalar"]:
                self.assertLessEqual(abs(n["bas"] - n["plan_bas"]), 0.121)
                if n["hata"]:
                    sinif.add(n["hata"].split(":")[0])
            bas = [n["plan_bas"] for n in e["notalar"]]
            self.assertEqual(bas, sorted(bas))
            if t == 0:
                self.assertEqual(set(pf.ses), {"temiz", "hatali", "arkaplan_temiz", "arkaplan_hatali"})
        self.assertTrue({"sinir", "yarim", "tam", "ucluk", "yanlis_nota", "oktav", "kisa_aralik"} <= sinif, sinif)

    def test_kesik_etiket(self):
        # K-047 a: kesilen kayıtta etikete giremeyen notalar ayrı düzeltmede; etiket.json'un notaları değişmez
        sinirsiz = ks.performans(self.p, tohum=5, sure_siniri=None, ses_uret=False).etiket["notalar"]
        orta = next(n for n in sinirsiz[len(sinirsiz) // 2:] if n["son"] - n["bas"] > 0.4)
        sinir = orta["bas"] + 0.2                                # bir notanın ortasında kes (0,2 sn duyulur)
        pf = ks.performans(self.p, tohum=5, sure_siniri=sinir, ses_uret=False)
        self.assertEqual(pf.etiket["notalar"], [n for n in sinirsiz if n["son"] <= sinir - 0.2])
        self.assertEqual(pf.etiket["notalar"] + pf.kesik_notalar, sinirsiz)
        ek = ks.kesik_etiket(pf)
        beklenen = [n for n in sinirsiz if n["son"] > sinir - 0.2 and n["bas"] <= sinir - ks.KESIK_DUYULUR_MIN_SN]
        self.assertEqual([n["bas"] for n in ek["ek_notalar"]], [n["bas"] for n in beklenen])
        self.assertTrue(ek["ek_notalar"])
        for n in ek["ek_notalar"]:
            self.assertLessEqual(n["son"], sinir)
            self.assertEqual(n["kirpik"], n["son_ozgun"] > sinir)
        self.assertTrue(ek["ek_notalar"][-1]["kirpik"])
        self.assertIsNone(ks.kesik_etiket(ks.performans(self.p, tohum=5, sure_siniri=None, ses_uret=False)))

    def test_form_acilimina_gore_sira(self):
        p = next(kn.prosedurel(t) for t in range(30) if (kn.prosedurel(t).form or {}).get("ds"))
        pf = ks.performans(p, tohum=1, sure_siniri=None, ses_uret=False)
        acik = kn.acilim(p.form, len(p.olculer))
        yazili = {l["id"]: l["notalar"] for l in kn.skor_json(p)["partiler"]}[pf.etiket["parti"]]
        # çalınan ölçü k'deki nota, yazılı notada açılımın k. ölçüsünde başlar; D.S. ile bazı notalar iki kez çalınır
        for n in pf.etiket["notalar"]:
            self.assertEqual(yazili[n["yazili_nota"]][3], acik[n["olcu"] - 1])
        self.assertGreater(len(pf.etiket["notalar"]), len(yazili))

    def test_birimler_scorer_kuralina_uyar(self):
        # (midi, baş, süre, ölçü, sıra, söz, legato)
        ns = [(60, 0.0, 1.0, 1, 0, "la", False), (60, 1.0, 1.0, 1, 1, "le", False),  # aynı perde bitişik → bir birim
              (62, 2.0, 0.1, 1, 2, "li", False), (64, 2.1, 0.9, 1, 3, "lo", False),  # kısa nota iki komşusuyla
              (65, 3.0, 0.5, 2, 4, "na", False), (67, 3.5, 0.5, 2, 5, None, False),  # hecesiz (melizma)
              (69, 4.5, 0.5, 2, 6, "ne", False)]                                     # boşluklu: ayrı
        # kısa nota (62) önceki birimin son notasıyla da birleşir (Scorer: "son ya da g kısa")
        self.assertEqual(ks._birimler(ns), [[0, 1, 2, 3], [4, 5], [6]])

    def test_fermata_ve_rit_yavaslatir(self):
        p = kn.prosedurel(3)
        pf = ks.performans(p, tohum=2)
        h = pf.etiket["tempo_haritasi"]  # [yazılı sn, çalınan sn]
        oran = [(b[1] - a[1]) / (b[0] - a[0]) for a, b in zip(h, h[1:]) if b[0] > a[0]]
        self.assertTrue(all(o > 0 for o in oran))
        self.assertGreater(max(oran), 1.3)  # fermata tutuşu


class KapaliPorteTest(unittest.TestCase):
    def test_kapali_yazim_gidis_donus(self):
        for t in range(8):
            p = kn.prosedurel(t)
            x = kn.musicxml(p, kapali=True)
            q = kn.musicxml_oku(x.encode(), p.kimlik)
            ses_p = [l for l in p.partiler if not l.eslik]
            ses_q = [l for l in q.partiler if not l.eslik]
            self.assertEqual(len(ses_p), len(ses_q), f"tohum {t}")
            self.assertLess(x.count("<score-part "), len(p.partiler), f"tohum {t}")
            for a, b in zip(ses_p, ses_q):
                self.assertEqual([(n.midi, n.bas, n.sure) for n in a.notalar], [(n.midi, n.bas, n.sure) for n in b.notalar], f"tohum {t} {a.ad}")


import kulliyat_gravur as kg  # noqa: E402


class GravurTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.p = kn.prosedurel(3)
        cls.duzen = {"font": "Leipzig", "olcek": 40, "sayfa": "A4", "kapali": False, "genislik_px": 1240}
        cls.sayfalar = kg.sayfalari_ciz(cls.p, cls.duzen)

    def test_sayfa_cizilir(self):
        self.assertGreaterEqual(len(self.sayfalar), 1)
        im = self.sayfalar[0]
        self.assertEqual(im.mode, "L")
        self.assertEqual(im.size[0], 1240)
        self.assertGreater((np.asarray(im) < 128).mean(), 0.01)

    def test_yazi_tipi_ve_kapali_fark_eder(self):
        b = kg.sayfalari_ciz(self.p, dict(self.duzen, font="Petaluma"))[0]
        c = kg.sayfalari_ciz(self.p, dict(self.duzen, kapali=True))[0]
        a = np.asarray(self.sayfalar[0], dtype=float)
        for x in (b, c):
            self.assertGreater(np.abs(a - np.asarray(x.resize(self.sayfalar[0].size), dtype=float)).mean(), 1.0)

    def test_metronom_isareti_kutu_degil(self):
        svg = kg.svg_duzelt('<tspan font-family="Leipzig" font-size="720px"></tspan>')
        self.assertNotIn("", svg)
        self.assertIn("♩", svg)

    def test_bozulmalar_deterministik_ve_farkli(self):
        import random
        im = self.sayfalar[0]
        for tur in ("tarama", "telefon", "dusuk"):
            a = kg.boz(im, tur, random.Random(4))
            b = kg.boz(im, tur, random.Random(4))
            self.assertEqual(np.asarray(a).tobytes(), np.asarray(b).tobytes(), tur)
            self.assertEqual(a.mode, "L")
            if tur == "dusuk":
                self.assertLess(a.size[0], im.size[0])
            else:
                self.assertGreater(np.abs(np.asarray(a, dtype=float) - np.asarray(im.resize(a.size), dtype=float)).mean(), 2.0, tur)

    def test_duzen_cesitliligi(self):
        import random
        d = [kg.duzen_rastgele(random.Random(t), self.p) for t in range(60)]
        self.assertEqual({x["font"] for x in d}, {"Leipzig", "Bravura", "Petaluma", "Gootville"})
        self.assertTrue(any(x["kapali"] for x in d) and any(not x["kapali"] for x in d))
        self.assertGreater(len({x["olcek"] for x in d}), 5)
        self.assertEqual({x["bozulma"] for x in d}, {"temiz", "tarama", "telefon", "dusuk"})


import kulliyat_uret as ku  # noqa: E402


class UretimTest(unittest.TestCase):
    def test_kucuk_uretim_dosyalari_ve_belirlenimcilik(self):
        with tempfile.TemporaryDirectory() as d1, tempfile.TemporaryDirectory() as d2:
            for d in (d1, d2):
                ku.uret(d, bach_dizin=None, bach_sayi=0, pro_sayi=2, ses_sayi=1, gravur_sayi=1, taban=7, is_sayisi=1, sure_siniri=12)
            m = json.load(open(os.path.join(d1, "manifest.json")))
            self.assertEqual(len(m["parcalar"]), 2)
            ilk = m["parcalar"][0]
            yol = os.path.join(d1, ilk["kume"], ilk["kimlik"])
            for f in ("nota.json", "parca.musicxml", "bilgi.json", "gravur/duzen.json", "gravur/sayfa-1.png",
                      "ses/etiket.json", "ses/temiz.wav", "ses/hatali.wav", "ses/arkaplan_temiz.wav", "ses/arkaplan_hatali.wav"):
                self.assertTrue(os.path.exists(os.path.join(yol, f)), f)
            ikinci = m["parcalar"][1]
            self.assertFalse(os.path.exists(os.path.join(d1, ikinci["kume"], ikinci["kimlik"], "ses")))
            for f in ("nota.json", "ses/etiket.json", "ses/hatali.wav", "gravur/sayfa-1.png"):
                a, b = (open(os.path.join(d, ilk["kume"], ilk["kimlik"], f), "rb").read() for d in (d1, d2))
                self.assertEqual(a, b, f)
            bilgi = json.load(open(os.path.join(yol, "bilgi.json")))
            self.assertEqual(bilgi["kume"], kn.kume(ilk["kimlik"]))
            self.assertIn("acilim", bilgi)


import kulliyat_olc as ko  # noqa: E402


class OlcumBetigiTest(unittest.TestCase):
    def test_kilometre_tasi(self):
        self.assertEqual(ko.kilometre_tasi('        versionName = "3.1.4"\n'), "v3.1")
        self.assertEqual(ko.kilometre_tasi('versionName = "3.0.0"'), "v3.0")

    def test_test_kumesi_bir_kez(self):
        kayit = []
        izin, mesaj = ko.test_izni(kayit, "v3.1", None)
        self.assertTrue(izin)
        ko.test_kaydet(kayit, "v3.1", "abc123", None, {"haksiz_ceza": 1.0})
        izin, mesaj = ko.test_izni(kayit, "v3.1", None)
        self.assertFalse(izin)
        self.assertIn("gerekçe", mesaj)
        izin, mesaj = ko.test_izni(kayit, "v3.1", "kod değişmedi, makine yükü yüzünden süre geçersizdi")
        self.assertTrue(izin)
        self.assertIn("UYARI", mesaj)
        self.assertTrue(ko.test_izni(kayit, "v3.2", None)[0])

    def test_genelleme_acigi_ve_asiri_uyum(self):
        dev = {"haksiz_ceza": 2.0, "hata_yakalama": 99.5, "tempo_tek_medyan": 40.0, "oktav_yakalama": 99.0}
        test = {"haksiz_ceza": 4.5, "hata_yakalama": 99.2, "tempo_tek_medyan": 52.0, "oktav_yakalama": 97.0}
        r = {x["olcut"]: x for x in ko.genelleme(dev, test)}
        self.assertAlmostEqual(r["haksiz_ceza"]["acik"], 2.5)
        self.assertTrue(r["haksiz_ceza"]["asiri_uyum"])           # % ölçüt, kötü yönde > 2 puan
        self.assertTrue(r["haksiz_ceza"]["kabul"])                # ikisi de ≤ 5
        self.assertFalse(r["hata_yakalama"]["asiri_uyum"])
        self.assertTrue(r["tempo_tek_medyan"]["asiri_uyum"])      # ms ölçüt, %30 kötüleşme > %20
        self.assertFalse(r["oktav_yakalama"]["kabul"])            # test'te 98'in altında
        self.assertFalse(r["oktav_yakalama"]["asiri_uyum"])         # açık tam 2 puan: sınırda, işaret yok

    def test_toplama(self):
        with tempfile.TemporaryDirectory() as d:
            os.makedirs(os.path.join(d, "sonuc", "dev"))
            json.dump({"olcutler": {"haksiz_ceza": {"deger": 3.0, "birim": "%", "n": 10}}}, open(os.path.join(d, "sonuc", "dev", "puan.json"), "w"))
            json.dump({"olcutler": {"tempo_tek_medyan": {"deger": 20.0, "birim": "ms", "n": 5}}}, open(os.path.join(d, "sonuc", "dev", "tempo.json"), "w"))
            self.assertEqual(ko.topla(d, "dev"), {"haksiz_ceza": 3.0, "tempo_tek_medyan": 20.0})


if __name__ == "__main__":
    unittest.main()
