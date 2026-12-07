#!/usr/bin/env python3
"""K-082 §4.3: insanlaştırılmış korist testleri.

1. Eski külliyat üreteci (kulliyat_ses.performans) BAYT BAYT aynı: dev/pro-02147 (03.12.2026'da üretilen dosyaların
   SHA-256'sı aşağıda sabit) yeniden üretilir; dört ses dosyası ve etiket.json aynı olmalı. Yeni modül eski modülü
   değiştirmez (yalnız çağırır); bu test bunu çıktı düzeyinde kanıtlar. OrnekSoyleyis (Kotlin) için aynı kanıt
   core/src/jvmTest/.../OrnekSoyleyisBaytTest.kt.
2. Yeni üreteç belirlenimci (aynı tohum → aynı bayt) ve eski üreteçten farklı (insan parametreleri gerçekten uygulanıyor).
3. Bölme eser bazında ve deterministik; aynı eser iki yarıda olmaz.
4. Etiket biçimi eski külliyatla uyumlu (eski not anahtarlarının hepsi var).

Kullanım: python3 scripts/test_insan_korist.py   (ağ yok; ~30 sn)
"""
import hashlib, io, json, os, sys, tempfile, unittest, wave

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kulliyat_nota as kn  # noqa: E402
import kulliyat_ses as ks  # noqa: E402
import insan_korist as ik  # noqa: E402

# testdata-ozel/kulliyat/dev/pro-02147/ses (scripts/kulliyat_uret.py, taban 2026, süre sınırı 75 sn; 03.12.2026)
ESKI_PRO_02147 = {
    "arkaplan_hatali.wav": "4779f1d01dae26591f2fab68f51e00a82afe28875e49c28989308e14d6945ba6",
    "arkaplan_temiz.wav": "dfe6a3557abaf7799f61543e3b721cca968d72743994a35a1af62edfc25c00eb",
    "hatali.wav": "69582960726e2b1f84deb6343e45d1c84fa7e12497b93c9f0af95ef885c42fd1",
    "temiz.wav": "ecd46f1435d4705952e87f04ee561768c96dd16f6f0bb106237ca98e4e07f4f8",
    "etiket.json": "e5c5106faccb3ea13649ebc84bd92699a212fda4e7a703ad8ef8763300c1b3bf",
}


def _wav_bayt(x, sr):
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as f:
        yol = f.name
    try:
        ks.wav_yaz(yol, x, sr)
        return open(yol, "rb").read()
    finally:
        os.remove(yol)


def _json_bayt(o):
    s = io.StringIO()
    json.dump(o, s, ensure_ascii=False, indent=None, separators=(",", ":"), sort_keys=False)
    s.write("\n")
    return s.getvalue().encode("utf-8")


class EskiUretecBaytTest(unittest.TestCase):
    def test_eski_kulliyat_pro_02147_bayt_bayt_ayni(self):
        p = kn.prosedurel(2147)
        pf = ks.performans(p, 2147 + 2, sure_siniri=75.0)
        for ad, x in pf.ses.items():
            self.assertEqual(hashlib.sha256(_wav_bayt(x, pf.sr)).hexdigest(), ESKI_PRO_02147[ad + ".wav"], ad)
        self.assertEqual(hashlib.sha256(_json_bayt(pf.etiket)).hexdigest(), ESKI_PRO_02147["etiket.json"])


class YeniUretecTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.D = ik.Dagilimlar()
        cls.p = ik.parca_hazirla("pro", None, 1234, 96.0)
        cls.parti = next(l.id for l in cls.p.partiler if not l.eslik)
        cls.kosul = {"tempo_bpm": 96.0, "eslik": False, "eslik_db": None, "ortam": "oda",
                     "ortam_ayrinti": ks.Ortam(0.5, 30, -10, 2, 150, 8000, 3000, 3).sozluk(), "kap": "wav"}

    def _uret(self):
        return ik.performans(self.p, self.parti, 99, self.D, self.kosul, sure_siniri=8.0)

    def test_belirlenimci(self):
        a, b = self._uret(), self._uret()
        for ad in ("temiz", "hatali"):
            self.assertEqual(a.ses[ad].tobytes(), b.ses[ad].tobytes(), ad)
        self.assertEqual(_json_bayt(a.etiket), _json_bayt(b.etiket))

    def test_etiket_eski_bicimle_uyumlu(self):
        pf = self._uret()
        eski = ks.performans(kn.prosedurel(2147), 2149, sure_siniri=8.0, ses_uret=False).etiket
        self.assertTrue(set(eski) - {"sarkici", "ortam"} <= set(pf.etiket), set(eski) - set(pf.etiket))
        for n in pf.etiket["notalar"]:
            self.assertTrue(set(eski["notalar"][0]) <= set(n), set(eski["notalar"][0]) - set(n))
            if n["hata"] is None:
                self.assertAlmostEqual(n["merkez_cent"], n["dogal_cent"] + n["kayma_cent"], places=1)

    def test_hata_esi_farkli_dogru_esi_eskiden_farkli(self):
        pf = self._uret()
        self.assertTrue(any(n["hata"] for n in pf.etiket["notalar"]) or pf.etiket["fazla_notalar"])
        self.assertFalse(np.array_equal(pf.ses["temiz"], pf.ses["hatali"]))
        # insan parametreleri uygulanıyor: kayarak giriş ya da vibrato taşıyan nota var
        self.assertTrue(any(n["giris"] or n["vibrato"] for n in pf.etiket["notalar"]))

    def test_dagilim_ornekleme_olculen_aralikta(self):
        import random
        r = random.Random(1)
        q = self.D.d["vibrato_c"]["Hepsi"]["nicelik"]
        v = [self.D.ornek(r, "vibrato_c", "Hepsi") for _ in range(2000)]
        self.assertGreaterEqual(min(v), q["5"] - 1e-9)
        self.assertLessEqual(max(v), q["95"] + 1e-9)
        self.assertAlmostEqual(float(np.median(v)), q["50"], delta=0.15 * abs(q["50"]) + 1.0)


class BolmeTest(unittest.TestCase):
    def test_eser_bazli_deterministik(self):
        eserler = [f"pro-{i:05d}" for i in range(500)] + [f"bach-bwv{i}.6" for i in range(1, 200)]
        a = {e: ik.kume(e) for e in eserler}
        self.assertEqual(a, {e: ik.kume(e) for e in eserler})
        pay = {k: sum(1 for v in a.values() if v == k) / len(a) for k in ("egitim", "disarida", "test")}
        self.assertAlmostEqual(pay["egitim"], 0.6, delta=0.06)
        self.assertAlmostEqual(pay["disarida"], 0.2, delta=0.05)

    def test_plan_ayni_eser_tek_kume(self):
        isler = ik.plan_yap(12)
        self.assertEqual(isler, ik.plan_yap(12))
        kumeler = {}
        for x in isler:
            eser = x[0].split("--")[0]
            kumeler.setdefault(eser, set()).add(ik.kume(eser))
        self.assertTrue(all(len(v) == 1 for v in kumeler.values()))

    def test_commit_edilen_bolme_dosyasi_kurala_uyar(self):
        if not os.path.exists(ik.BOLME_DOSYASI):
            self.skipTest("bölme dosyası yok")
        b = json.load(open(ik.BOLME_DOSYASI, encoding="utf-8"))
        for e, v in b["eserler"].items():
            self.assertEqual(v["kume"], ik.kume(e))
            self.assertEqual(v["sha1"], hashlib.sha1((ik.BOLME_TUZ + e).encode()).hexdigest())


if __name__ == "__main__":
    unittest.main(verbosity=1)
