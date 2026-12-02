#!/usr/bin/env bash
# GOREV-6 D6: Android soğuk açılış ölçümü (emülatör ya da USB'li cihaz). `am force-stop` ile süreç öldürülür, `am start -W`
# ile açılır; TotalTime (ilk kareye kadar) toplanır. Ortanca ACILIS_SINIR_MS'yi (varsayılan 2000) aşarsa çıkış kodu 1.
#
#   scripts/android_olcum.sh [paket] [deneme sayısı]
#   örnek: scripts/android_olcum.sh com.notauyumu.studio 7
set -euo pipefail
PAKET=${1:-com.notauyumu.studio}
N=${2:-7}
SINIR=${ACILIS_SINIR_MS:-2000}
ETKINLIK="$PAKET/com.notauyumu.studio.MainActivity"

adb shell am start -W -n "$ETKINLIK" >/dev/null   # ilk kurulum işleri (profil derleme, Yenilikler) ölçüme girmesin
sleep 3
sureler=()
for i in $(seq 1 "$N"); do
  adb shell am force-stop "$PAKET"
  sleep 1
  t=$(adb shell am start -W -n "$ETKINLIK" | tr -d '\r' | awk -F': ' '/TotalTime/ {print $2}')
  echo "NU_TEST D6 soğuk açılış $i: ${t} ms"
  sureler+=("$t")
  sleep 2
done
ortanca=$(printf '%s\n' "${sureler[@]}" | sort -n | awk '{a[NR]=$1} END {print a[int((NR+1)/2)]}')
en_cok=$(printf '%s\n' "${sureler[@]}" | sort -n | tail -n1)
echo "NU_TEST D6 soğuk açılış ($PAKET, $N deneme): ortanca ${ortanca} ms, en çok ${en_cok} ms (hedef ≤ ${SINIR} ms)"
adb shell pidof "$PAKET" >/dev/null || { echo "::error::uygulama açıldıktan sonra kapandı (çökme)"; exit 1; }
if [ "$ortanca" -gt "$SINIR" ]; then echo "::error::soğuk açılış ortancası ${ortanca} ms > ${SINIR} ms"; exit 1; fi
