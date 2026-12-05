#!/usr/bin/env python3
"""Ölçüm önbelleği (GOREV-7 EK1 §5.3). OMR çıktıları, hizalama yolları, perde eğrileri ve Basic Pitch olasılıkları
girdi özeti (SHA-256) + kod sürümü (+ ayar) anahtarıyla saklanır. Faktöriyel deneyde yalnız değişen aşama yeniden
hesaplanır: bir aşamanın kod sürümü yalnız o aşamanın kaynak dosyalarından ve modelinden çıkar.

Düzen: <kök>/<aşama>/<kod sürümü>/<anahtar[:2]>/<anahtar>.<uzantı>
  kök: ONBELLEK_DIZIN ya da testdata-ozel/onbellek (git dışı; çalışma ağaçlarında ana kopyaya bağlı)
  kod sürümü: aşamanın dosyaları için sha256(her dosya: göreli yol \\0 içerik sha256 \\n), ilk 16 hane; eksik dosya
              "yol \\0 yok \\n" olarak girer (model inince sürüm değişir)
  anahtar: sha256("<girdi sha>\\n<kod sürümü>\\n<ayar>")
Bir aşamanın girdisi önceki aşamanın çıktısına bağlıysa girdi, birlesik(kayıt sha, önceki anahtar) olur.
Kotlin karşılığı: core/src/jvmTest/kotlin/com/notauyumu/core/Onbellek.kt (aynı sözleşme, OnbellekTest denetler).

Eski düzenler (anahtarsız): testdata-ozel/cikti/act/<kayıt>.act|.onset (kayıt adıyla) ve
testdata-ozel/cikti/homr-onbellek/<görüntü sha1>.json. `eski-al` bunları bugünkü kod sürümüne aktarır; yalnız o
dosyaları üreten kod (Basic Pitch modeli, HomrModel) değişmediyse kullan.

Kullanım:
  python3 scripts/onbellek.py surum [aşama ...]          kod sürümleri
  python3 scripts/onbellek.py durum                      aşama ve sürüm başına dosya sayısı ve boyut
  python3 scripts/onbellek.py temizle                    bugünkü sürüm dışındaki sürüm klasörlerini siler
  python3 scripts/onbellek.py eski-al basicpitch|homr    eski düzeni bugünkü sürüme aktarır
"""
import hashlib, os, shutil, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
_C = "core/src/commonMain/kotlin/com/notauyumu/core"
_J = "core/src/jvmMain/kotlin/com/notauyumu/core"
ASAMA_YOLLARI = {
    # homr ham çıktısı (porte görüntüsü → semboller): yalnız model ve önişleme
    "homr": [f"{_J}/omr/HomrModel.kt", "app/src/main/assets/homr/encoder.onnx", "app/src/main/assets/homr/decoder.onnx"],
    # eser (sayfalar → Score): bütün OMR zinciri
    "omr": [f"{_J}/omr", f"{_C}/Model.kt", f"{_C}/Form.kt", "app/src/main/assets/homr/encoder.onnx", "app/src/main/assets/homr/decoder.onnx"],
    "basicpitch": [f"{_J}/transcribe/BasicPitch.kt", f"{_J}/transcribe/OrtBasicPitchModel.kt", "app/src/main/assets/basic-pitch/nmp.onnx"],
    "perde": [f"{_C}/Yin.kt", f"{_C}/PitchTracker.kt", f"{_C}/Pitch.kt", f"{_C}/HedefliOlcer.kt", f"{_C}/dsp"],
    "hizalama": [f"{_J}/align", f"{_C}/Model.kt"],
    # SwiftF0 (ses → perde/güven/düzey kareleri): yalnız bu dosyalar ve yeniden örnekleyici
    "swiftf0": [f"{_C}/SwiftF0.kt", f"{_C}/SwiftF0Agirliklar.kt", f"{_C}/dsp"],
    # Oktav kanıtlayıcının Basic Pitch'i (ses dilimi → etkinlikler; ürün zincirinin içi, OlcumOnbellek.basicPitchCalistirici)
    "oktavkanit": [f"{_J}/transcribe/OktavKanitlayici.kt", f"{_J}/transcribe/BasicPitch.kt", f"{_J}/transcribe/OrtBasicPitchModel.kt", "app/src/main/assets/basic-pitch/nmp.onnx"],
    # Bütün çekirdek: ürün zincirini bütünüyle koşan ara sonuçlar (perde izi) için; çekirdekte her değişiklik geçersiz kılar
    "cekirdek": [f"{_C}", f"{_J}", "app/src/main/assets/basic-pitch/nmp.onnx", "app/src/main/assets/siniflandirici"],
}


def varsayilan_kok():
    if os.environ.get("ONBELLEK_DIZIN"):
        return os.environ["ONBELLEK_DIZIN"]
    return os.path.join(os.path.realpath(os.path.join(KOK, "testdata-ozel")), "onbellek")


def sha256_bayt(b):
    return hashlib.sha256(b).hexdigest()


def sha256_dosya(yol):
    h = hashlib.sha256()
    with open(yol, "rb") as f:
        for parca in iter(lambda: f.read(1 << 20), b""):
            h.update(parca)
    return h.hexdigest()


def birlesik(*parcalar):
    """Birden çok girdi özetinden tek girdi özeti (sıra önemli)."""
    return sha256_bayt("\n".join(parcalar).encode())


def kod_surumu(yollar, kok=KOK):
    dosyalar, eksik = set(), []
    for y in yollar:
        tam = os.path.join(kok, y)
        if os.path.isfile(tam):
            dosyalar.add(y.replace(os.sep, "/"))
        elif os.path.isdir(tam):
            for d, _, ds in os.walk(tam, followlinks=True):
                for f in ds:
                    dosyalar.add(os.path.relpath(os.path.join(d, f), kok).replace(os.sep, "/"))
        else:
            eksik.append(y)
    h = hashlib.sha256()
    for f in sorted(dosyalar):
        h.update(f.encode() + b"\0" + sha256_dosya(os.path.join(kok, f)).encode() + b"\n")
    for y in sorted(eksik):
        h.update(y.encode() + b"\0yok\n")
    return h.hexdigest()[:16]


def anahtar(girdi_sha, kod, ayar=""):
    return sha256_bayt(f"{girdi_sha}\n{kod}\n{ayar}".encode())


class Onbellek:
    def __init__(self, asama, kok=None, kod=None):
        self.asama = asama
        self.kok = kok or varsayilan_kok()
        self.kod = kod or kod_surumu(ASAMA_YOLLARI[asama])

    def yol(self, girdi_sha, ayar="", uzanti="bin"):
        a = anahtar(girdi_sha, self.kod, ayar)
        return os.path.join(self.kok, self.asama, self.kod, a[:2], f"{a}.{uzanti}")

    def al(self, girdi_sha, hesapla, ayar="", uzanti="bin"):
        """Önbellekte varsa okur; yoksa hesapla() → bayt, yazar (yarım dosya kalmasın diye geçici ad + yeniden adlandırma)."""
        y = self.yol(girdi_sha, ayar, uzanti)
        if os.path.exists(y):
            with open(y, "rb") as f:
                return f.read()
        v = hesapla()
        self.koy(y, v)
        return v

    @staticmethod
    def koy(y, v):
        os.makedirs(os.path.dirname(y), exist_ok=True)
        gecici = f"{y}.{os.getpid()}.yeni"
        with open(gecici, "wb") as f:
            f.write(v)
        os.replace(gecici, y)


def eski_surumleri_temizle(kok, guncel):
    """guncel: {aşama: kod sürümü}. Bu sürümler dışındaki sürüm klasörlerini siler; silinenleri döner."""
    silinen = []
    for a in sorted(os.listdir(kok)) if os.path.isdir(kok) else []:
        if a not in guncel:
            continue
        for s in sorted(os.listdir(os.path.join(kok, a))):
            if s != guncel[a]:
                shutil.rmtree(os.path.join(kok, a, s))
                silinen.append(os.path.join(kok, a, s))
    return silinen


def eski_act_aktar(act_dizin, ses_dizin, o):
    """cikti/act/<kayıt>.act|.onset → basicpitch önbelleği (girdi: kayıt dosyasının sha256'sı)."""
    n = 0
    for f in sorted(os.listdir(act_dizin)):
        if not f.endswith(".act"):
            continue
        ad = f[:-4]
        kayit, onset = os.path.join(ses_dizin, ad), os.path.join(act_dizin, ad + ".onset")
        if not (os.path.exists(kayit) and os.path.exists(onset)):
            continue
        g = sha256_dosya(kayit)
        for uz, kaynak in (("act", os.path.join(act_dizin, f)), ("onset", onset)):
            with open(kaynak, "rb") as k:
                o.koy(o.yol(g, uzanti=uz), k.read())
        n += 1
    return n


def eski_homr_aktar(dizin, o):
    """cikti/homr-onbellek/<sha1>.json → homr önbelleği (girdi: eski anahtarın kendisi, görüntü özeti)."""
    n = 0
    for f in sorted(os.listdir(dizin)):
        if f.endswith(".json"):
            with open(os.path.join(dizin, f), "rb") as k:
                o.koy(o.yol(f[:-5], uzanti="json"), k.read())
            n += 1
    return n


def main(a):
    if not a or a[0] == "surum":
        for s in a[1:] or ASAMA_YOLLARI:
            print(f"{s}: {kod_surumu(ASAMA_YOLLARI[s])}")
    elif a[0] == "durum":
        kok = varsayilan_kok()
        for s in sorted(os.listdir(kok)) if os.path.isdir(kok) else []:
            guncel = kod_surumu(ASAMA_YOLLARI[s]) if s in ASAMA_YOLLARI else None
            for v in sorted(os.listdir(os.path.join(kok, s))):
                ds = [os.path.join(d, f) for d, _, fs in os.walk(os.path.join(kok, s, v)) for f in fs]
                print(f"{s}/{v}{' (güncel)' if v == guncel else ''}: {len(ds)} dosya, {sum(map(os.path.getsize, ds)) / 1e6:.1f} MB")
    elif a[0] == "temizle":
        for s in eski_surumleri_temizle(varsayilan_kok(), {s: kod_surumu(y) for s, y in ASAMA_YOLLARI.items()}):
            print("silindi:", s)
    elif a[0] == "eski-al" and a[1:] == ["basicpitch"]:
        ozel = os.path.join(KOK, "testdata-ozel")
        print(eski_act_aktar(os.path.join(ozel, "cikti", "act"), os.path.join(ozel, "ses"), Onbellek("basicpitch")), "kayıt aktarıldı")
    elif a[0] == "eski-al" and a[1:] == ["homr"]:
        print(eski_homr_aktar(os.path.join(KOK, "testdata-ozel", "cikti", "homr-onbellek"), Onbellek("homr")), "porte aktarıldı")
    else:
        print(__doc__)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
