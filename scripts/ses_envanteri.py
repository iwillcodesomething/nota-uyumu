"""Ek görev 3 §1.1: testdata-ozel/ses/ altındaki kayıtların manifesti (SHA-256, süre, örnekleme hızı, kanal).

    python3 scripts/ses_envanteri.py

Çıktı: testdata-ozel/ses/manifest.json (git dışı). Kayıtların kendisi ve onlardan üretilen hiçbir şey commit edilmez.
"""
import hashlib, json, os, subprocess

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


def main():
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


if __name__ == "__main__":
    main()
