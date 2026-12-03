#!/usr/bin/env bash
# Görev 3 EK §1.1: bütün gerçek ölçümleri çalıştırır, docs/olcumler/son.json'u ve PROGRESS.md DoD tablosunu üretir.
# Önceki en iyiden gerileme varsa çıkış kodu 1'dir (hangi ölçütün gerilediği yazılır).
# Kullanım: scripts/tam_olcum.sh [--etiket "ne değişti"] [--en-iyiyi-guncelle] [--omr] [--hizli]
#   --omr   : PDF okuma ölçümünü de (scripts/gercek_olcum.py, uzun) çalıştırır
#   --hizli : kayıt analizini (GercekSesTest) atlar, var olan ses-analiz.json'u kullanır
# Gerekenler: testdata-ozel/ (git dışı), homr modelleri, yerel Android SDK/Gradle. Süre: ~30–60 dk.
#
# GOREV-7 EK1 §5: ağır iş olduğu için yalnız ölçüm kuyruğundan çalışır. Kuyruk dışından çağrılınca kendini kuyruğa
# ekler ve çıkar; işi tek çalıştırıcı (python3 scripts/olcum_kuyrugu.py calistir) sırası gelince başlatır.
# Kuyruğu bilerek atlamak için (ör. makinede başka iş yokken elle): KUYRUKSUZ=1 scripts/tam_olcum.sh ...
set -euo pipefail
cd "$(dirname "$0")/.."
if [ -z "${OLCUM_KUYRUGU_IS:-}" ] && [ -z "${KUYRUKSUZ:-}" ]; then
  exec python3 scripts/olcum_kuyrugu.py ekle --ad "tam ölçüm" --tur tam_olcum --dizin "$PWD" \
    --komut "$(python3 -c 'import shlex, sys; print(shlex.join(sys.argv[1:]))' scripts/tam_olcum.sh "$@")"
fi
ETIKET=""; GUNCELLE=""; OMR=0; HIZLI=0
while [ $# -gt 0 ]; do
  case "$1" in
    --etiket) ETIKET="$2"; shift 2;;
    --en-iyiyi-guncelle) GUNCELLE="--en-iyiyi-guncelle"; shift;;
    --omr) OMR=1; shift;;
    --hizli) HIZLI=1; shift;;
    *) echo "bilinmeyen seçenek: $1"; exit 2;;
  esac
done
[ -d testdata-ozel ] || { echo "testdata-ozel yok: gerçek ölçüm yapılamaz (PROGRESS.md 'Oturum başlangıcı' 2–2b)"; exit 2; }
export GERCEK_SES=1 SKOR_DIZIN="${SKOR_DIZIN:-skor-g3j}"
GUNLUK=testdata-ozel/cikti/tam-olcum.log; : > "$GUNLUK"
kos() { echo "== $1"; ./gradlew :core:jvmTest --tests "*$1*" --rerun -i >> "$GUNLUK" 2>&1 || { echo "$1 başarısız (ayrıntı: $GUNLUK)"; exit 1; }; }
echo "== Sentetik testler (çekirdek JVM ve JS)"
./gradlew :core:jvmTest :core:jsTest >> "$GUNLUK" 2>&1 || { echo "Sentetik testler başarısız (ayrıntı: $GUNLUK)"; exit 1; }
[ "$OMR" = 1 ] && python3 scripts/gercek_olcum.py --etiket "${ETIKET:-tam ölçüm}"
[ "$HIZLI" = 1 ] || kos GercekSesTest
kos HizalamaGuveniGercekTest
kos FormOkumaTest
kos TempoGercekTest
kos GercekPuanTest
kos HoparlorGercekTest
durum=0
python3 scripts/olcum_topla.py --etiket "$ETIKET" $GUNCELLE || durum=$?
python3 scripts/durum_tablosu.py > /dev/null
exit $durum
