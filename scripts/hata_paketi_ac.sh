#!/usr/bin/env bash
# EK3 X0: "Bu sonuç yanlış" hata paketlerini (nota-uyumu-hata-*.zip) testdata-ozel/saha/<paket-adı>/ altına açar ve
# testdata-ozel/saha/liste.json'a ekler. Gerileme testi (core jvmTest SahaPaketiTest) bu klasörü okur.
# testdata-ozel/ git dışıdır: paketler (ses içerebilir) asla commit edilmez.
#
#   scripts/hata_paketi_ac.sh <paket.zip> [<paket.zip> ...]
#
# Güvenli açma: yalnız düz dosya adları (hata.json, analiz.json, kayit.wav) kabul edilir; yol aşımı (../, mutlak yol,
# alt klasör, ters bölü), bilinmeyen dosya, şifreli ya da 300 MB'ı aşan girdi reddedilir. Biçimi tutmayan paket açılmaz.
set -euo pipefail
[ $# -ge 1 ] || { echo "Kullanım: $0 <paket.zip>..." >&2; exit 2; }
KOK="$(cd "$(dirname "$0")/.." && pwd)"
HEDEF="${SAHA_KLASORU:-$KOK/testdata-ozel/saha}"
mkdir -p "$HEDEF"
python3 -I - "$HEDEF" "$@" <<'PY'
import json, os, shutil, sys, tempfile, zipfile, datetime

hedef = sys.argv[1]
IZINLI = {"hata.json", "analiz.json", "kayit.wav"}
SINIR = 300 * 1024 * 1024
liste_yolu = os.path.join(hedef, "liste.json")
try:
    with open(liste_yolu, encoding="utf-8") as f:
        liste = json.load(f)
except FileNotFoundError:
    liste = []
hata_sayisi = 0
for yol in sys.argv[2:]:
    ad = os.path.basename(yol)
    if ad.lower().endswith(".zip"):
        ad = ad[:-4]
    if not ad or ad.startswith(".") or "/" in ad or "\\" in ad:
        print(f"RET {yol}: geçersiz paket adı", file=sys.stderr); hata_sayisi += 1; continue
    try:
        with zipfile.ZipFile(yol) as z:
            girdiler = z.infolist()
            for g in girdiler:
                n = g.filename
                if n not in IZINLI or os.path.isabs(n) or ".." in n or "/" in n or "\\" in n or ":" in n:
                    raise ValueError(f"izin verilmeyen girdi: {n!r}")
                if g.flag_bits & 0x1:
                    raise ValueError(f"şifreli girdi: {n}")
                if g.file_size > SINIR:
                    raise ValueError(f"çok büyük girdi: {n} ({g.file_size} bayt)")
            adlar = [g.filename for g in girdiler]
            if len(set(adlar)) != len(adlar):
                raise ValueError("yinelenen girdi")
            if "hata.json" not in adlar or "analiz.json" not in adlar:
                raise ValueError("hata.json ya da analiz.json yok")
            hata = json.loads(z.read("hata.json").decode("utf-8"))
            if hata.get("bicim") != "nota-uyumu-hata" or not isinstance(hata.get("surum"), int):
                raise ValueError("hata.json biçimi tanınmadı")
            json.loads(z.read("analiz.json").decode("utf-8"))
            if hata.get("hamKayitVar") != ("kayit.wav" in adlar):
                raise ValueError("hamKayitVar ile kayit.wav tutarsız")
            gecici = tempfile.mkdtemp(prefix=".acilis-", dir=hedef)
            try:
                for g in girdiler:
                    veri = z.read(g.filename)
                    if len(veri) > SINIR:
                        raise ValueError(f"çok büyük girdi: {g.filename}")
                    with open(os.path.join(gecici, g.filename), "wb") as f:
                        f.write(veri)
                klasor = os.path.join(hedef, ad)
                if os.path.exists(klasor):
                    shutil.rmtree(klasor)
                os.replace(gecici, klasor)
            except BaseException:
                shutil.rmtree(gecici, ignore_errors=True)
                raise
    except (zipfile.BadZipFile, ValueError, UnicodeDecodeError, json.JSONDecodeError, OSError) as e:
        print(f"RET {yol}: {e}", file=sys.stderr); hata_sayisi += 1; continue
    kayit = {
        "ad": ad,
        "tarih": hata.get("tarih"),
        "platform": hata.get("platform"),
        "uygulama": (hata.get("uygulama") or {}).get("surum"),
        "eser": (hata.get("eser") or {}).get("baslik"),
        "parti": (hata.get("parti") or {}).get("ad"),
        "not": hata.get("not"),
        "hamKayitVar": hata.get("hamKayitVar", False),
        "eklenme": datetime.datetime.now().isoformat(timespec="seconds"),
    }
    liste = [k for k in liste if k.get("ad") != ad] + [kayit]
    print(f"AÇILDI {ad} ({kayit['platform']}, {kayit['eser']} / {kayit['parti']}, ses: {'var' if kayit['hamKayitVar'] else 'yok'})")
with open(liste_yolu, "w", encoding="utf-8") as f:
    json.dump(sorted(liste, key=lambda k: k["ad"]), f, ensure_ascii=False, indent=1)
sys.exit(1 if hata_sayisi else 0)
PY
