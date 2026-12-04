#!/usr/bin/env python3
"""HIZ TALİMATI 2: CI'da koşan test sayısı (JUnit XML). Ağ katmanı değişikliğinden önce/sonra aynı olmalı."""
import glob, os, sys, xml.etree.ElementTree as E

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GRUPLAR = {"çekirdek JVM": "core/build/test-results/jvmTest/*.xml", "çekirdek JS": "core/build/test-results/js*Test/*.xml",
           "Android (Robolectric)": "app/build/test-results/testDebugUnitTest/*.xml"}
for ad, desen in GRUPLAR.items():
    t = s = f = e = 0
    for p in glob.glob(os.path.join(KOK, desen), recursive=True):
        r = E.parse(p).getroot()
        for ts in ([r] if r.tag == "testsuite" else r.iter("testsuite")):
            t += int(ts.get("tests", 0)); s += int(ts.get("skipped", 0)); f += int(ts.get("failures", 0)); e += int(ts.get("errors", 0))
    print(f"TEST-SAYISI {ad}: koşan {t}, atlanan {s}, başarısız {f}, hata {e}")
