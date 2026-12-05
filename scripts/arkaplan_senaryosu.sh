#!/usr/bin/env bash
# EK2 E4: uygulama kapatılınca ağır işin (nota okuma) tamamlanması (M-E4.3) ve süreç ölümünden sonra yeniden yapılan
# iş (M-E4.4), gerçek süreç ölümüyle. İki senaryo: `am kill` (sistem belleği geri alıyor gibi) ve `am force-stop`
# (kullanıcı "Durmaya zorla" dedi; WorkManager işleri sistemce silinir, uygulama yeniden açılınca kendisi kurar).
#
# Her senaryo: ArkaPlanSenaryoTest#a_isBaslat (iş başlar, 2. sayfada test biter, süreç ölür) → uygulama açılır, ana
# ekrana dönülür, süreç öldürülür → ArkaPlanSenaryoTest#b_isBitti (iş biter, porte iki kez okunmaz).
# Emülatör açık, adb bağlı. Ortam: YENI_APK, TEST_APK.
set -euo pipefail
cd "$(dirname "$0")/.."
PAKET=com.notauyumu.studio.debug
YENI_APK=${YENI_APK:-app/build/outputs/apk/debug/app-debug.apk}
TEST_APK=${TEST_APK:-app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk}
KOSUCU="$PAKET.test/androidx.test.runner.AndroidJUnitRunner"
SINIF=com.notauyumu.studio.ArkaPlanSenaryoTest

adb install -r "$YENI_APK" >/dev/null
adb install -r "$TEST_APK" >/dev/null

test_kos() { # $1 senaryo, $2 yöntem
  local cikti
  cikti=$(adb shell am instrument -w -e senaryo "$1" -e class "$SINIF#$2" "$KOSUCU")
  echo "$cikti" | tail -n 5
  echo "$cikti" | grep -q "^OK (1 test)"
}

hata=0
for s in kill force; do
  echo "== E4 senaryo: $s"
  test_kos "$s" a_isBaslat || { echo "a_isBaslat başarısız ($s)"; hata=1; continue; }
  adb shell am start -W -n "$PAKET/com.notauyumu.studio.MainActivity" >/dev/null
  sleep 8
  adb shell input keyevent 3 # ana ekran: süreç arka planda
  sleep 3
  if [ "$s" = kill ]; then adb shell am kill "$PAKET"; else adb shell am force-stop "$PAKET"; fi
  sleep 2
  echo "süreç: $(adb shell pidof "$PAKET" || echo yok)"
  test_kos "$s" b_isBitti || { echo "b_isBitti başarısız ($s)"; hata=1; }
done
adb logcat -d -s NU_TEST:I | grep "E4 senaryo" | tail -n 10 || true
exit $hata
