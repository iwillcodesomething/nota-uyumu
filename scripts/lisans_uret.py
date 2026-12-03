#!/usr/bin/env python3
"""Üçüncü taraf lisans bildirimini otomatik üretir (GOREV-7 §3 B1).

Girdiler:
  scripts/lisans/bilesenler.json          elle tutulan bileşen bilgisi (aileler, açıklamalar, lisans metinleri)
  scripts/lisans/android-bagimliliklar.txt  APK'ya giren Maven paketleri (Gradle releaseRuntimeClasspath; --gradle yeniler)
  web/package-lock.json                   npm paketleri ve lisansları (ağ gerekmez)
Çıktılar:
  THIRD_PARTY_NOTICES.md
  app/src/main/assets/lisans/bilesenler.json   (Android ve web Lisanslar ekranı bunu okur)
  app/src/main/assets/lisans/Apache-2.0.txt     (basic-pitch/LICENSE.txt'den, telif satırı atılarak)
  app/src/main/assets/lisans/AGPL-3.0.txt       (LICENSE'ın kopyası)

Kullanım:
  python3 scripts/lisans_uret.py              çıktıları yazar
  python3 scripts/lisans_uret.py --kontrol    yazmaz; çıktılar güncel değilse farkı gösterip 1 ile çıkar (uyum_kontrol: lisans)
  --gradle                                    önce Gradle bağımlılık raporunu çalıştırıp paket listesini yeniler
                                              (ağ yoksa --offline ile yerel önbellekten; lisanslar ~/.gradle önbelleğindeki POM'lardan)
Ağ çağrısı yapmaz (Gradle --offline denenir; olmazsa Gradle'ın kendi önbellek davranışı).
"""
import difflib, fnmatch, glob, json, os, re, subprocess, sys
import xml.etree.ElementTree as ET

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
KAYNAK = os.path.join(KOK, "scripts", "lisans", "bilesenler.json")
LISTE = os.path.join(KOK, "scripts", "lisans", "android-bagimliliklar.txt")
VARLIK = os.path.join(KOK, "app", "src", "main", "assets")
GRADLE_ONBELLEK = os.path.expanduser("~/.gradle/caches/modules-2/files-2.1")

LISANS_ADI = {
    "AGPL-3.0": "GNU Affero General Public License v3.0", "Apache-2.0": "Apache License 2.0", "MIT": "MIT License",
    "OFL-1.1": "SIL Open Font License 1.1", "LGPL-3.0": "GNU Lesser General Public License v3.0",
    "EPL-1.0": "Eclipse Public License 1.0", "MPL-2.0": "Mozilla Public License 2.0", "ISC": "ISC License",
    "BSD-3-Clause": "BSD 3-Clause", "BSD-2-Clause": "BSD 2-Clause", "0BSD": "BSD Zero Clause", "CC0-1.0": "CC0 1.0",
}
NEREDE = [("uygulama", "Android uygulamasında (APK'ya girer)"), ("web", "Web oynatıcıda (yayımlanan sayfaya girer)"),
          ("gelistirme", "Yalnız geliştirme, test ve CI'da (uygulamaya ve web oynatıcıya girmez)")]


class Hata(Exception):
    pass


def oku(yol):
    with open(yol, encoding="utf-8") as f:
        return f.read()


# ------------------------------------------------------------------ Gradle
def gradle_listesi():
    """Gradle releaseRuntimeClasspath ağacından g:a:sürüm kümesi (BOM ve kısıt satırları hariç)."""
    komut = [os.path.join(KOK, "gradlew"), "-q", ":app:dependencies", "--configuration", "releaseRuntimeClasspath"]
    r = subprocess.run(komut + ["--offline"], cwd=KOK, capture_output=True, text=True)
    # Çevrimdışı çözülemeyen paket "FAILED" yazılır, alt ağacı görünmez ama çıkış 0 olur (CI önbelleği main'den
    # geldiğinde yeni bağımlılığın alt paketleri listeden düşer) → o zaman ağdan yeniden çöz.
    if r.returncode != 0 or " FAILED" in r.stdout:
        r = subprocess.run(komut, cwd=KOK, capture_output=True, text=True)
    if r.returncode != 0 or " FAILED" in r.stdout:
        raise Hata("Gradle bağımlılık raporu alınamadı:\n" + r.stderr[-2000:]
                   + "\n".join(x for x in r.stdout.splitlines() if " FAILED" in x)[:2000])
    out = set()
    for satir in r.stdout.splitlines():
        if "(c)" in satir:
            continue
        m = re.search(r"[+\\]--- ([^\s:]+):([^\s:]+)(?::([^\s]+))?(?: -> ([^\s]+))?", satir)
        if m:
            g, a, v, cozulen = m.groups()
            if a.endswith("-bom"):
                continue  # platform: kod içermez
            out.add((g, a, cozulen or v))
    return sorted(out)


def lisans_normal(ad):
    s = (ad or "").lower()
    if "apache" in s:
        return "Apache-2.0"
    if s.startswith("mit") or s == "the mit license":
        return "MIT"
    if "eclipse public license" in s:
        return "EPL-1.0"
    return ad


def pom_lisansi(g, a, v, derinlik=0):
    """Gradle önbelleğindeki POM'dan lisans adı (yoksa üst POM'a bakar)."""
    yollar = glob.glob(os.path.join(GRADLE_ONBELLEK, g, a, v, "*", f"{a}-{v}.pom"))
    if not yollar or derinlik > 4:
        return None
    try:
        kok = ET.parse(yollar[0]).getroot()
    except ET.ParseError:
        return None
    ns = {"m": kok.tag.split("}")[0].strip("{")} if kok.tag.startswith("{") else {"m": ""}
    bul = (lambda e, yol: e.find(yol, ns)) if ns["m"] else (lambda e, yol: e.find(yol.replace("m:", "")))
    ad = bul(kok, "m:licenses/m:license/m:name")
    if ad is not None and ad.text:
        return lisans_normal(ad.text.strip())
    ust = bul(kok, "m:parent")
    if ust is not None:
        pg, pa, pv = (bul(ust, f"m:{x}") for x in ("groupId", "artifactId", "version"))
        if None not in (pg, pa, pv):
            return pom_lisansi(pg.text.strip(), pa.text.strip(), pv.text.strip(), derinlik + 1)
    return None


def liste_yenile():
    satirlar = ["# APK'ya giren Maven paketleri (Gradle :app releaseRuntimeClasspath) ve POM'daki lisansları.",
                "# Üretir: python3 scripts/lisans_uret.py --gradle   (elle düzenleme)"]
    # POM önbellekte yoksa (ör. CI'da yalnız jar'lar önbellekten geldiyse) gözden geçirilmiş kayıtlı listedeki lisans
    # kullanılır; paket kümesi yine Gradle'dan gelir, yeni paket "?" olarak görünür ve denetim onu yakalar.
    kayitli = {(g, a, v): lis for g, a, v, lis in liste_oku(oku(LISTE))} if os.path.exists(LISTE) else {}
    for g, a, v in gradle_listesi():
        lis = pom_lisansi(g, a, v) or kayitli.get((g, a, v)) or "?"
        satirlar.append(f"{g}:{a}:{v}\t{lis}")
    return "\n".join(satirlar) + "\n"


def liste_oku(metin):
    out = []
    for s in metin.splitlines():
        if s.strip() and not s.startswith("#"):
            koord, _, lis = s.partition("\t")
            g, a, v = koord.split(":")
            out.append((g, a, v, lis.strip()))
    return out


# ------------------------------------------------------------------ npm
def npm_paketleri():
    kilit = json.loads(oku(os.path.join(KOK, "web", "package-lock.json")))
    kok = kilit["packages"][""]
    dogrudan_gel = set(kok.get("devDependencies", {}))
    dogrudan_uretim = set(kok.get("dependencies", {}))
    out = []
    for yol, p in sorted(kilit["packages"].items()):
        if not yol:
            continue
        ad = yol.split("node_modules/")[-1]
        out.append({"ad": ad, "surum": p.get("version", "?"), "lisans": p.get("license", "?"),
                    "gelistirme": bool(p.get("dev")), "dogrudan": ad in dogrudan_gel or ad in dogrudan_uretim})
    return out


# ------------------------------------------------------------------ üretim
def uret(liste_metni):
    k = json.loads(oku(KAYNAK))
    izinli = set(k["izinli_lisanslar"])
    sorunlar = []
    bilesenler = [dict(b) for b in k["bilesenler"]]
    aileli = [b for b in bilesenler if b.get("desen")]
    for b in aileli:
        b["paketler"] = []
    for g, a, v, lis in liste_oku(liste_metni):
        koord = f"{g}:{a}"
        aile = next((b for b in aileli if any(fnmatch.fnmatch(koord, d) for d in b["desen"])), None)
        if aile is None:
            sorunlar.append(f"yeni Maven paketi {koord}:{v} hiçbir bileşen ailesine uymuyor: scripts/lisans/bilesenler.json'a ekle")
            continue
        if lis not in ("?", aile["lisans"]):
            sorunlar.append(f"{koord}:{v} POM lisansı '{lis}', ailesi '{aile['ad']}' ise {aile['lisans']}: bilesenler.json'u gözden geçir")
        aile["paketler"].append(f"{koord}:{v}")
    for b in aileli:
        if not b["paketler"]:
            sorunlar.append(f"'{b['ad']}' ailesinin APK'da paketi yok: bağımlılık kaldırıldıysa bilesenler.json'dan da çıkar")
    # npm: üretim paketleri web oynatıcıya girer, lisans metinleri dağıtılır
    npm = npm_paketleri()
    for p in npm:
        if p["lisans"] not in izinli:
            sorunlar.append(f"npm paketi {p['ad']} {p['surum']}: lisans '{p['lisans']}' izin listesinde değil (bilesenler.json izinli_lisanslar)")
        if p["gelistirme"] and not p["dogrudan"]:
            continue
        b = {"id": "npm-" + p["ad"].replace("@", "").replace("/", "-"), "ad": p["ad"], "surum": p["surum"],
             "sahip": k["npm_sahipleri"].get(p["ad"], ""), "lisans": p["lisans"],
             "url": f"https://www.npmjs.com/package/{p['ad']}", "aciklama": k["npm_aciklamalari"].get(p["ad"], ""),
             "nerede": "gelistirme" if p["gelistirme"] else "web"}
        if not p["gelistirme"]:
            if p["ad"] not in k["npm_metinleri"]:
                sorunlar.append(f"yeni npm üretim paketi {p['ad']}: lisans metni dosyası bilesenler.json npm_metinleri'nde tanımlı değil")
            else:
                b["npm_metin"] = f"{p['ad']}/{k['npm_metinleri'][p['ad']]}"
        if not b["aciklama"]:
            sorunlar.append(f"npm paketi {p['ad']}: bilesenler.json npm_aciklamalari'nde açıklama yok")
        bilesenler.append(b)
    # Dağıtılan lisans metinleri gerçekten var mı; web'deki OFL kopyası uygulamadakiyle aynı mı
    for ad, yol in k["lisans_metinleri"].items():
        if ad not in ("Apache-2.0", "AGPL-3.0") and not os.path.exists(os.path.join(VARLIK, yol)):
            sorunlar.append(f"lisans metni yok: app/src/main/assets/{yol}")
    for b in bilesenler:
        if b.get("notice") and not os.path.exists(os.path.join(VARLIK, b["notice"])):
            sorunlar.append(f"NOTICE dosyası yok: app/src/main/assets/{b['notice']}")
    ofl_web = os.path.join(KOK, "web", "public", "yazi", "OFL.txt")
    if os.path.exists(ofl_web) and oku(ofl_web) != oku(os.path.join(VARLIK, k["lisans_metinleri"]["OFL-1.1"])):
        sorunlar.append("web/public/yazi/OFL.txt uygulamadaki OFL metninden farklı")
    if sorunlar:
        raise Hata("\n".join(sorunlar))

    def gruplar(b):
        n = b["nerede"]
        return {"uygulama": ["uygulama"], "web": ["web"], "ikisi": ["uygulama", "web"]}.get(n, ["gelistirme"])

    # Uygulama içi ekranın verisi (Android ve web aynı dosyayı okur)
    ekran = {"kaynak": k["kaynak"], "lisans": "AGPL-3.0", "lisans_metinleri": k["lisans_metinleri"], "gruplar": []}
    for gid, _ in NEREDE:
        uyelar = []
        for b in bilesenler:
            if gid in gruplar(b):
                e = {x: b[x] for x in ("ad", "sahip", "lisans", "url", "aciklama") if b.get(x)}
                if b.get("paketler"):
                    e["paketler"] = b["paketler"]
                for x in ("metin", "notice", "npm_metin", "surum"):
                    if b.get(x):
                        e[x] = b[x]
                uyelar.append(e)
        ekran["gruplar"].append({"id": gid, "bilesenler": uyelar})

    # THIRD_PARTY_NOTICES.md
    md = ["# Üçüncü taraf bileşenler", "",
          "<!-- Bu dosya `python3 scripts/lisans_uret.py` ile üretilir; elle düzenleme. Kaynak: scripts/lisans/bilesenler.json,",
          "     scripts/lisans/android-bagimliliklar.txt (Gradle), web/package-lock.json (npm). Uyum kontrolü farkı yakalar. -->", "",
          "Nota Uyumu, **GNU Affero General Public License v3.0** ile lisanslıdır (bkz. `LICENSE`), çünkü AGPL-3.0 lisanslı",
          f"homr'u kullanır. Kaynak kodu: {k['kaynak']}. Her yayımlanan sürümün kaynağı bu deponun sürüm etiketindedir",
          f"(ör. {k['kaynak']}/tree/v3.0.259). Uygulamada ve web oynatıcıda Ayarlar → Hakkında → Lisanslar ekranı",
          "bu listeyi, lisans metinlerini ve Basic Pitch NOTICE içeriğini gösterir.", ""]
    for gid, baslik in NEREDE:
        md += [f"## {baslik}", ""]
        if gid == "web":
            ortak = [b["ad"] for b in bilesenler if b["nerede"] == "ikisi"]
            md += ["Android bölümündeki " + ", ".join(ortak) + " web oynatıcıya da girer.", ""]
        for b in bilesenler:
            if gid not in gruplar(b):
                continue
            if gid == "web" and b["nerede"] == "ikisi":
                continue
            sahip = f" ({b['sahip']})" if b.get("sahip") else ""
            surum = f" {b['surum']}" if b.get("surum") else ""
            md.append(f"### {b['ad']}{surum}{sahip}: {LISANS_ADI.get(b['lisans'], b['lisans'])}")
            md.append("")
            md.append(b.get("aciklama", ""))
            md.append("")
            md.append(f"- Kaynak: {b['url']}")
            for a in b.get("ayrinti", []):
                md.append(f"- {a}")
            if b.get("metin"):
                md.append(f"- Lisans metni: `app/src/main/assets/{k['lisans_metinleri'][b['metin']]}`")
            if b.get("notice"):
                md.append(f"- NOTICE: `app/src/main/assets/{b['notice']}`")
            if b.get("npm_metin"):
                md.append(f"- Lisans metni: `web/node_modules/{b['npm_metin']}` (web oynatıcının Lisanslar ekranına derlemede girer)")
            if b.get("paketler"):
                md.append(f"- Maven paketleri ({len(b['paketler'])}): " + ", ".join(f"`{p}`" for p in b["paketler"]))
            md.append("")
        if gid == "web":
            md += ["Web oynatıcı nota okuma (homr) ve ses çözümleme (Basic Pitch) **içermez**; yalnız hazırlanmış Koro Paketlerini çalar.", ""]
    md += ["## Ek: bütün npm paketleri (`web/package-lock.json`)", "",
           "Yalnız üretim paketleri web oynatıcıya girer; geliştirme paketleri derleme ve test içindir.", "",
           "| Paket | Sürüm | Lisans | Kullanım |", "|---|---|---|---|"]
    for p in npm:
        md.append(f"| {p['ad']} | {p['surum']} | {p['lisans']} | {'geliştirme' if p['gelistirme'] else 'web oynatıcı'} |")
    md.append("")
    return "\n".join(md), json.dumps(ekran, ensure_ascii=False, indent=1) + "\n"


def apache_metni():
    satirlar = oku(os.path.join(VARLIK, "basic-pitch", "LICENSE.txt")).splitlines(keepends=True)
    return "".join(satirlar[next(i for i, s in enumerate(satirlar) if "Apache License" in s):])


def hedefler(liste_metni):
    notlar, ekran = uret(liste_metni)
    return {
        os.path.join(KOK, "THIRD_PARTY_NOTICES.md"): notlar,
        os.path.join(VARLIK, "lisans", "bilesenler.json"): ekran,
        os.path.join(VARLIK, "lisans", "Apache-2.0.txt"): apache_metni(),
        os.path.join(VARLIK, "lisans", "AGPL-3.0.txt"): oku(os.path.join(KOK, "LICENSE")),
    }


def main():
    kontrol = "--kontrol" in sys.argv
    try:
        liste_metni = liste_yenile() if "--gradle" in sys.argv else oku(LISTE)
        hedef = hedefler(liste_metni)
    except Hata as e:
        print("Lisans bildirimi üretilemedi:\n" + str(e))
        sys.exit(1)
    if "--gradle" in sys.argv:
        hedef[LISTE] = liste_metni
    farkli = []
    for yol, icerik in hedef.items():
        eski = oku(yol) if os.path.exists(yol) else ""
        if eski != icerik:
            farkli.append(yol)
            if kontrol:
                fark = difflib.unified_diff(eski.splitlines(), icerik.splitlines(), os.path.relpath(yol, KOK), "üretilen", lineterm="", n=1)
                satir = list(fark)
                print("\n".join([x for x in satir if x.startswith("+")][:20] + satir[:20]))
            else:
                os.makedirs(os.path.dirname(yol), exist_ok=True)
                with open(yol, "w", encoding="utf-8") as f:
                    f.write(icerik)
    if kontrol and farkli:
        print("Lisans bildirimi güncel değil: " + ", ".join(os.path.relpath(y, KOK) for y in farkli)
              + "\nDüzeltmek için: python3 scripts/lisans_uret.py" + (" --gradle" if "--gradle" in sys.argv else ""))
        sys.exit(1)
    if not kontrol:
        print("Yazıldı: " + (", ".join(os.path.relpath(y, KOK) for y in farkli) or "değişiklik yok"))


if __name__ == "__main__":
    main()
