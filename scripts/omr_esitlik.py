"""G7 §4.4: nota okumanın çıktısı fp32 tabanla nota nota aynı mı (yerel; telifli dosyalar git'e girmez).

    python3 scripts/omr_esitlik.py --etiket <ad> [--okuma-yok]

8 gerçek eseri (Jennifer ve Ad Astra uzun piyanolu eserler dışında) uygulamanın OMR hattıyla okur (GercekOlcumTest;
BELLEK_AYAR ortam değişkeni ONNX çalışma ayarını seçer) ve çıktıyı fp32 tabanla (testdata-ozel/cikti/sayfalar/cikti/,
scripts/gercek_olcum.py, 01.12.2026) karşılaştırır: parti sayısı, ölçü sayısı ve her partinin (ölçü, perde) dizisi birebir
aynı olmalı. Çıktı testdata-ozel/cikti/bellek-esitlik/<etiket>/ altında; özet docs/olcumler/g7-omr-esitlik.json'a eklenir
(yalnız sayılar). Fark varsa 1 ile çıkar.
"""
import argparse, json, os, subprocess, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(KOK, "scripts"))
import gercek_olcum as g  # noqa: E402

DISARIDA = {"Jennifer-Lucy-Cook-Time", "Ad_Astra_2_1"}
OZET = os.path.join(KOK, "docs", "olcumler", "g7-omr-esitlik.json")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--etiket", required=True)
    ap.add_argument("--okuma-yok", action="store_true")
    a = ap.parse_args()
    hedef = os.path.join(g.OZEL, "cikti", "bellek-esitlik", a.etiket)
    eserler = [e for e in g.ESERLER if e not in DISARIDA and os.path.isdir(os.path.join(g.SAYFALAR, e))]
    os.makedirs(hedef, exist_ok=True)
    for e in eserler:
        bag = os.path.join(hedef, e)
        if not os.path.exists(bag):
            os.symlink(os.path.join(g.SAYFALAR, e), bag)
    if not a.okuma_yok:
        env = dict(os.environ, GERCEK_DIR=hedef, GERCEK_ESER=",".join(eserler))
        r = subprocess.run([os.path.join(KOK, "gradlew"), "--no-daemon", "-q", ":core:jvmTest", "--tests", "*GercekOlcumTest*", "--rerun"],
                           cwd=KOK, env=env, capture_output=True, text=True)
        if r.returncode != 0:
            print(r.stdout[-3000:], r.stderr[-3000:])
            sys.exit(1)
    satirlar, toplam_fark = {}, 0
    for e in eserler:
        taban = json.load(open(os.path.join(g.SAYFALAR, "cikti", e + ".json"), encoding="utf-8"))
        yeni = json.load(open(os.path.join(hedef, "cikti", e + ".json"), encoding="utf-8"))
        tp, yp = taban.get("partiler", []), yeni.get("partiler", [])
        fark = abs(len(tp) - len(yp)) + abs((taban.get("olcuSayisi") or 0) - (yeni.get("olcuSayisi") or 0))
        for x, y in zip(tp, yp):
            fark += sum(1 for p, q in zip(x["notalar"], y["notalar"]) if p != q) + abs(len(x["notalar"]) - len(y["notalar"]))
        toplam_fark += fark
        satirlar[e] = {"nota_farki": fark, "olcu": yeni.get("olcuSayisi"), "sure_sn": round(yeni.get("sure", 0), 1)}
        print(e, json.dumps(satirlar[e], ensure_ascii=False))
    kayit = {"etiket": a.etiket, "bellek_ayar": os.environ.get("BELLEK_AYAR", ""), "toplam_nota_farki": toplam_fark, "eserler": satirlar}
    gecmis = json.load(open(OZET, encoding="utf-8")) if os.path.exists(OZET) else []
    gecmis.append(kayit)
    json.dump(gecmis, open(OZET, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print("TOPLAM NOTA FARKI", toplam_fark)
    sys.exit(0 if toplam_fark == 0 else 1)


if __name__ == "__main__":
    main()
