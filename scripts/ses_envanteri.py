"""Ek görev 3 §1: testdata-ozel/ses/ altındaki kayıtların manifesti ve envanter tablosu.

    python3 scripts/ses_envanteri.py            # manifest (SHA-256, süre, örnekleme hızı, kanal)
    python3 scripts/ses_envanteri.py --analiz   # + kayıt analizi (Gradle: GercekSesTest) → docs/ses-envanteri.json
                                                #   ve docs/GERCEK-TEST-SONUCLARI.md "Ses envanteri" bölümü

Çıktı: testdata-ozel/ses/manifest.json (git dışı). Kayıtların kendisi ve onlardan üretilen hiçbir şey commit edilmez.
"""
import argparse, hashlib, json, os, subprocess, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SES = os.path.join(KOK, "testdata-ozel", "ses")
UZANTI = (".wav", ".m4a", ".mp3", ".aac", ".ogg", ".flac")


def bilgi(yol):
    r = subprocess.run(["ffprobe", "-v", "error", "-select_streams", "a:0", "-show_entries",
                        "stream=sample_rate,channels,codec_name:format=duration", "-of", "json", yol],
                       capture_output=True, text=True, check=True)
    j = json.loads(r.stdout)
    s = j["streams"][0]
    return {"sure": round(float(j["format"]["duration"]), 3), "ornekleme": int(s["sample_rate"]),
            "kanal": int(s["channels"]), "kodek": s.get("codec_name")}


DOCS_JSON = os.path.join(KOK, "docs", "ses-envanteri.json")


def analiz_calistir():
    env = dict(os.environ, GERCEK_SES="1")
    r = subprocess.run([os.path.join(KOK, "gradlew"), "--no-daemon", "-q", ":core:jvmTest", "--tests", "*GercekSesTest*", "--rerun"], cwd=KOK, env=env)
    if r.returncode != 0:
        sys.exit("GercekSesTest başarısız")


def envanter_yaz(manifest):
    """Repoya yalnız sayılar ve dosya adları: süre, örnekleme, eşleşme, tür, partiler, ton, ölçü yolu, tempo."""
    yol = os.path.join(KOK, "testdata-ozel", "cikti", "ses-analiz.json")
    analiz = {k["kayit"]: k for k in json.load(open(yol))["kayitlar"]}
    out = []
    for m in manifest:
        a = analiz.get(m["dosya"], {})
        out.append({
            "kayit": m["dosya"], "sure": m["sure"], "ornekleme": m["ornekleme"], "kanal": m["kanal"],
            "eser": a.get("eser"), "maliyet": round(a.get("maliyet", 9), 3), "ikinciMaliyet": round(a.get("ikinciMaliyet", 9), 3),
            "tur": a.get("tur"), "partiler": a.get("partiler"), "yarimSes": a.get("yarimSes"),
            "ilkOlcu": a.get("ilkOlcu"), "sonOlcu": a.get("sonOlcu"), "tamami": a.get("tamami"), "tekrar": a.get("tekrar"), "yol": a.get("yol"),
            "tempo": round(a.get("tempo", 0), 1), "tempoDegisimleri": a.get("tempoDegisimleri"),
            "aciklanmayan": round(a.get("aciklanmayan", 0), 3),
            "uyum": {k: round(v, 2) for k, v in (a.get("uyum") or {}).items()},
        })
    with open(DOCS_JSON, "w") as f:
        json.dump({"kayitlar": out}, f, ensure_ascii=False, indent=1)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--analiz", action="store_true")
    args = ap.parse_args()
    kayitlar = []
    for ad in sorted(os.listdir(SES)):
        if not ad.lower().endswith(UZANTI):
            continue
        yol = os.path.join(SES, ad)
        h = hashlib.sha256()
        with open(yol, "rb") as f:
            for parca in iter(lambda: f.read(1 << 20), b""):
                h.update(parca)
        kayitlar.append({"dosya": ad, "sha256": h.hexdigest(), "bayt": os.path.getsize(yol), **bilgi(yol)})
    with open(os.path.join(SES, "manifest.json"), "w") as f:
        json.dump({"kayitlar": kayitlar}, f, ensure_ascii=False, indent=1)
    for k in kayitlar:
        print(f"{k['dosya']}: {k['sure']:.1f} sn, {k['ornekleme']} Hz, {k['kanal']} kanal, {k['kodek']}")
    if args.analiz:
        analiz_calistir()
        envanter_yaz(kayitlar)
        sys.path.insert(0, os.path.join(KOK, "scripts"))
        import gercek_olcum
        gercek_olcum.rapor_yaz(json.load(open(gercek_olcum.GECMIS)))


if __name__ == "__main__":
    main()
