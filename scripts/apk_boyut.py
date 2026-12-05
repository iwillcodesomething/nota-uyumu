"""APK boyutu bütçesi (K-035): APK boyutu izlenir; sürümler arasında +10 MB'tan büyük artış gerekçe ister.

Kayıt: docs/olcumler/apk-boyut.json  {"kayitlar": [{"surum": "3.0.0", "bayt": 133872415, "gerekce": null, "not": "..."}]}

    python3 scripts/apk_boyut.py denetle            # kayıtlar arası artış kuralı (uyum_kontrol "apk" bunu çağırır)
    python3 scripts/apk_boyut.py olc <apk> <sürüm>  # CI: imzalı APK'nın boyutunu yazdırır, son kayda göre farkı söyler;
                                                    # +10 MB'ı aşıp gerekçesi kayıtlı değilse 1 ile çıkar
"""
import json, os, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
KAYIT = os.path.join(KOK, "docs", "olcumler", "apk-boyut.json")
SINIR = 10 * 1000 * 1000  # 10 MB


def kayitlar(yol=KAYIT):
    return json.load(open(yol, encoding="utf-8"))["kayitlar"]


def ihlaller(kayit):
    """Önceki kayda göre +10 MB'tan büyük artışı olup gerekçesi boş olan kayıtlar (hata metinleri)."""
    out = []
    for onceki, k in zip(kayit, kayit[1:]):
        fark = k["bayt"] - onceki["bayt"]
        if fark > SINIR and not (k.get("gerekce") or "").strip():
            out.append(f"APK {onceki['surum']} → {k['surum']}: +{fark / 1e6:.1f} MB (sınır +10 MB), gerekçe yok (docs/olcumler/apk-boyut.json)")
    return out


def main():
    if len(sys.argv) >= 2 and sys.argv[1] == "olc":
        apk, surum = sys.argv[2], sys.argv[3]
        bayt = os.path.getsize(apk)
        k = kayitlar()
        kayitli = next((x for x in k if x["surum"] == surum), None)
        onceki = [x for x in k if x["surum"] != surum]
        son = onceki[-1] if onceki else None
        fark = bayt - son["bayt"] if son else 0
        print(f"APK_BOYUT surum={surum} bayt={bayt} ({bayt / 1e6:.1f} MB)" + (f" onceki={son['surum']} fark={fark / 1e6:+.1f} MB" if son else ""))
        if fark > SINIR and not (kayitli and (kayitli.get("gerekce") or "").strip()):
            print(f"::error::APK +{fark / 1e6:.1f} MB büyüdü (sınır +10 MB); docs/olcumler/apk-boyut.json'a {surum} için gerekçe yaz")
            sys.exit(1)
        return
    hatalar = ihlaller(kayitlar())
    for h in hatalar:
        print(h)
    sys.exit(1 if hatalar else 0)


if __name__ == "__main__":
    main()
