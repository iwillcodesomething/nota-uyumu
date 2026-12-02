#!/usr/bin/env bash
# GOREV-6 D4: v2.6.246 kurulu emülatöre v3 üstten kurulur; eserler, en iyi sonuçlar, ayarlar ve son parti korunur.
#
# Adımlar (emülatör açık, adb bağlı):
#   1. Eski sürümün debug APK'sı ESKI_REF'ten (varsayılan v2.6.246; etiket yoksa main'in o sürümdeki birleştirme
#      commit'i) ayrı bir çalışma ağacında derlenir. Yeni sürümle aynı hata ayıklama anahtarıyla imzalanır; böylece
#      `adb install -r` gerçek güncelleme gibi veriyi korur. (GitHub sürümündeki imzalı v2.6.246 APK'sı kullanılırsa
#      yeni APK da aynı anahtarla imzalanmalı ve ikisi de hata ayıklanamaz olur: veri `run-as` ile hazırlanamaz.)
#   2. Eski uygulama kurulur; örnek Koro Paketi (telifsiz, core OrnekPaketTest üretir) uygulamanın kendisine açtırılır
#      (VIEW intent), sonra eski biçimde en iyi sonuç, tolerans, gecikme ve son parti yazılır.
#   3. Yeni APK `adb install -r` ile üstten kurulur; GuncellemeTest (androidTest) veriyi denetler.
#
# Ortam değişkenleri: ESKI_REF, ESKI_APK (verilirse derlenmez), YENI_APK, TEST_APK, ORNEK.
set -euo pipefail
cd "$(dirname "$0")/.."
KOK=$PWD
PAKET=com.notauyumu.studio.debug
YENI_APK=${YENI_APK:-app/build/outputs/apk/debug/app-debug.apk}
TEST_APK=${TEST_APK:-app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk}
ORNEK=${ORNEK:-core/build/ornek/ornek.nuk}
ESKI_REF=${ESKI_REF:-v2.6.246}
IS=$(mktemp -d)
trap 'git -C "$KOK" worktree remove --force "$IS/eski" >/dev/null 2>&1 || true' EXIT

if [ -z "${ESKI_APK:-}" ]; then
  git fetch --quiet --tags origin 2>/dev/null || true
  if ! git rev-parse --verify --quiet "$ESKI_REF^{commit}" >/dev/null; then
    echo "::warning::$ESKI_REF bulunamadı; main'in v2.6.246 commit'i (54cde5d) kullanılıyor"
    ESKI_REF=54cde5d
  fi
  git worktree add --detach "$IS/eski" "$ESKI_REF"
  # homr modelleri git dışı (AGPL, ayrı indirilir); derleme için aynı dosyalar
  ln -s "$KOK/app/src/main/assets/homr" "$IS/eski/app/src/main/assets/homr"
  [ -f "$KOK/local.properties" ] && cp "$KOK/local.properties" "$IS/eski/"
  (cd "$IS/eski" && ./gradlew --no-daemon -q -Pemulator :app:assembleDebug)
  ESKI_APK="$IS/eski/app/build/outputs/apk/debug/app-debug.apk"
fi
[ -f "$ORNEK" ] || ./gradlew --no-daemon -q :core:jvmTest --tests '*OrnekPaket*'

ras() { adb shell run-as "$PAKET" "$@"; }

echo "== Eski sürüm kuruluyor: $ESKI_REF"
adb uninstall "$PAKET" >/dev/null 2>&1 || true
adb uninstall "$PAKET.test" >/dev/null 2>&1 || true
adb install "$ESKI_APK"
adb shell am start -W -n "$PAKET/com.notauyumu.studio.MainActivity" >/dev/null
sleep 3
adb shell am force-stop "$PAKET"

echo "== Eski sürüm paketi açıyor"
adb exec-in "run-as $PAKET sh -c 'cat > files/ornek.notauyumu'" < "$ORNEK"
adb shell am start -W -a android.intent.action.VIEW -t application/octet-stream \
  -d "file:///data/data/$PAKET/files/ornek.notauyumu" -n "$PAKET/com.notauyumu.studio.MainActivity" >/dev/null
ESER=""
for _ in $(seq 1 30); do
  ESER=$(ras ls files/scores 2>/dev/null | tr -d '\r' | grep -o '^nuk-[^ ]*\.json$' | head -n1 | sed 's/\.json$//' || true)
  [ -n "$ESER" ] && break
  sleep 1
done
[ -n "$ESER" ] || { echo "::error::eski sürüm paketi açamadı"; exit 1; }
sleep 2
adb shell am force-stop "$PAKET"

echo "== Eski biçimde sonuç ve ayarlar yazılıyor ($ESER)"
adb exec-out run-as "$PAKET" cat "files/scores/$ESER.json" > "$IS/eser.json"
adb exec-out run-as "$PAKET" cat shared_prefs/library.xml > "$IS/library.xml"
PARTI=$(python3 -I - "$IS/eser.json" "$IS/library.xml" "$ESER" <<'PY'
import json, sys, xml.etree.ElementTree as ET
eser = json.load(open(sys.argv[1]))
parti = eser["partiler"][-1]["id"]
agac = ET.parse(sys.argv[2]); kok = agac.getroot()
def koy(etiket, ad, **o):
    for e in list(kok):
        if e.get("name") == ad: kok.remove(e)
    e = ET.SubElement(kok, etiket, name=ad, **{k: str(v) for k, v in o.items() if k != "metin"})
    if "metin" in o: e.text = o["metin"]
# v2.6.246 Library.recordScore / savePrefs / setLastLine ile aynı anahtarlar ve biçim
koy("string", "best", metin=json.dumps({f"{sys.argv[3]}|{parti}": 0.83}))
koy("int", "tolerans4", value=40)
koy("int", "latency", value=140)
koy("string", f"lastLine|{sys.argv[3]}", metin=parti)
agac.write(sys.argv[2], encoding="utf-8", xml_declaration=True)
print(parti)
PY
)
adb exec-in "run-as $PAKET sh -c 'cat > shared_prefs/library.xml'" < "$IS/library.xml"
# Eski sürüm yazdığımız veriyle açılır (biçim o sürüme uygun)
adb shell am start -W -n "$PAKET/com.notauyumu.studio.MainActivity" >/dev/null
sleep 3
adb shell pidof "$PAKET" >/dev/null || { echo "::error::eski sürüm hazırlanan veriyle açılmadı"; exit 1; }
adb shell am force-stop "$PAKET"

echo "== Yeni sürüm üstten kuruluyor (adb install -r)"
adb install -r "$YENI_APK"
adb install -r "$TEST_APK"
adb shell am instrument -w -e class com.notauyumu.studio.GuncellemeTest -e guncelleme 1 \
  -e eser "$ESER" -e parti "$PARTI" -e skor 0.83 -e tolerans 40 -e gecikme 140 \
  "$PAKET.test/androidx.test.runner.AndroidJUnitRunner" | tee "$IS/sonuc.txt"
grep -q 'OK (1 test)' "$IS/sonuc.txt" || { echo "::error::güncelleme testi geçmedi"; exit 1; }
echo "GUNCELLEME TESTI TAMAM: $ESER ($PARTI) eser, sonuç, ayarlar ve son parti korundu"
