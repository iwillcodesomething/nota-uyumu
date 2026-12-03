"""G7 §4.5 (K-034): küçültülmüş (fp16 ya da 8 bit) kodlayıcının nota okuma doğruluğuna etkisi (yerel; telifli dosyalar git'e girmez).

    python3 scripts/homr_nicemleme_olcum.py [--okuma-yok]

Uygulamadaki kodlayıcı (assets/homr/encoder.onnx; scripts/homr_modelleri.sh nicemler) ile gerçek eserleri okur
(GercekOlcumTest, çıktı testdata-ozel/cikti/nicemleme/cikti/) ve fp32 kodlayıcının son ölçüm çıktısıyla
(testdata-ozel/cikti/sayfalar/cikti/, scripts/gercek_olcum.py) aynı ölçütlerle karşılaştırır: koro doğruluğu, parti
eşleme, fazla ses partisi, ölçü sayısı, sayfa başı süre. Sonuç docs/olcumler/g7-nicemleme-son.json.a yazılır (yalnız sayılar).
Uzun iki piyanolu eser (Jennifer, Ad Astra; 36 sayfa) süre için dışarıda bırakılır.
"""
import json, os, subprocess, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(KOK, "scripts"))
import gercek_olcum as g  # noqa: E402

DISARIDA = {"Jennifer-Lucy-Cook-Time", "Ad_Astra_2_1"}
HEDEF = os.path.join(g.OZEL, "cikti", "nicemleme")


def main():
    eserler = [e for e in g.ESERLER if e not in DISARIDA and os.path.isdir(os.path.join(g.SAYFALAR, e))]
    os.makedirs(HEDEF, exist_ok=True)
    for e in eserler:
        bag = os.path.join(HEDEF, e)
        if not os.path.exists(bag):
            os.symlink(os.path.join(g.SAYFALAR, e), bag)
    if "--okuma-yok" not in sys.argv:
        env = dict(os.environ, GERCEK_DIR=HEDEF, GERCEK_ESER=",".join(eserler))
        r = subprocess.run([os.path.join(KOK, "gradlew"), "-q", ":core:jvmTest", "--tests", "*GercekOlcumTest*", "--rerun"],
                           cwd=KOK, env=env, capture_output=True, text=True)
        if r.returncode != 0:
            print(r.stdout[-3000:], r.stderr[-3000:])
            sys.exit(1)
    sonuc = {}
    for e in eserler:
        satir = {}
        for ad, yol in (("fp32", os.path.join(g.SAYFALAR, "cikti", e + ".json")), ("aday", os.path.join(HEDEF, "cikti", e + ".json"))):
            if not os.path.exists(yol):
                continue
            ok = json.load(open(yol, encoding="utf-8"))
            s = {"olcu": ok.get("olcuSayisi"), "sure_sayfa": round(ok.get("sure", 0) / max(1, len([f for f in os.listdir(os.path.join(g.SAYFALAR, e)) if f.endswith(".png")])), 1)}
            dogru = os.path.join(g.OZEL, "dogru", g.ESERLER[e][0] + ".txt")
            if os.path.exists(dogru) and not ok.get("hata"):
                k = g.karsilastir(ok, dogru)
                s.update({x: k[x] for x in ("koro_dogruluk", "parti_esleme", "fazla_ses_partisi")})
            satir[ad] = s
        sonuc[e] = satir
        print(e, json.dumps(satir, ensure_ascii=False))
    ozet = {}
    for olcut in ("koro_dogruluk", "parti_esleme"):
        for ad in ("fp32", "aday"):
            v = [s[ad][olcut] for s in sonuc.values() if ad in s and olcut in s[ad]]
            ozet[f"{olcut}_{ad}_ortalama"] = round(sum(v) / len(v), 4) if v else None
    print("ÖZET", json.dumps(ozet, ensure_ascii=False))
    json.dump({"aciklama": "G7 §4.5: fp32 ve 8 bit homr kodlayıcısıyla gerçek eser okuma (yalnız sayılar)", "eserler": sonuc, "ozet": ozet},
              open(os.path.join(KOK, "docs", "olcumler", "g7-nicemleme-son.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
