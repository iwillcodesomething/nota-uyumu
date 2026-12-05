#!/usr/bin/env bash
# Tam sentetik ölçüm (yalnız sentetik külliyat; gerçek kayıt ve PDF YOK). CI (.github/workflows/sentetik-olcum.yml) ve
# yerel tam koşu aynı betiği kullanır; böylece iki taraf aynı komutları koşar ve çıktılar scripts/ci_yerel_kiyas.py ile
# dosya dosya kıyaslanır. Külliyat HEDEF altında scripts/veri_kur.sh ile sıfırdan, belirlenimci üretilir.
#
# Kullanım: scripts/sentetik_tam.sh AŞAMA KÜME [--dilim i/n] [--hedef DIZIN] [--cikti DIZIN] [--bach-dizin DIZIN] [--is N]
#   AŞAMA   kulliyat-ses   KulliyatX2Test + KulliyatPuanTest (ağır). --dilim ile: yalnız o dilimin parçaları üretilir,
#                          ağır sonuç OLCUM_HAM=yaz ile <cikti>/ham'a, hafif külliyat (wav'sız) <cikti>/hafif'e yazılır
#           ham-birlestir  dilimlerin ham sonuçlarından (OLCUM_HAM=oku) x2.json ve puan.json; HEDEF = birleşik hafif külliyat,
#                          ham <cikti>/ham'da hazır olmalı
#           kulliyat-tempo KulliyatTempoTest      kulliyat-omr  KulliyatOmrTest (homr modelleri gerekir)
#           x5 | x3c | e2  X5TeshisTest | KulliyatX3cTest | E2PartiTest
#           hepsi          yerel tam koşu: külliyat bir kez (tam) üretilir, bütün aşamalar dilimsiz koşar (KÜME: dev|test|hepsi)
#   KÜME    dev | test (hepsi: yalnız "hepsi" aşamasıyla)
# Çıktı: <cikti>/sonuc/ altında testdata-ozel düzeninde: kulliyat/sonuc/<küme>/{x2,puan,tempo,omr}.json,
#        x5/sonuc-<küme>.json, x3c/sonuc-<küme>.json, e2/sonuc-<küme>.json; günlükler <cikti>/gunluk/.
# Ağır iş: yerelde yalnız ölçüm kuyruğundan (CLAUDE.md kural 6). Ortamda GERCEK_SES varsa durur.
set -euo pipefail
KOK="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$KOK"
ASAMA="${1:?aşama}"; KUME="${2:?küme}"; shift 2
DILIM=""; HEDEF="$KOK/testdata-ozel"; CIKTI="$KOK/sentetik-cikti"; BACH=""; IS="${IS:-2}"
while [ $# -gt 0 ]; do
  case "$1" in
    --dilim) DILIM="$2"; shift ;;
    --hedef) HEDEF="$2"; shift ;;
    --cikti) CIKTI="$2"; shift ;;
    --bach-dizin) BACH="$2"; shift ;;
    --is) IS="$2"; shift ;;
    *) echo "bilinmeyen seçenek: $1" >&2; exit 2 ;;
  esac
  shift
done
[ -z "${GERCEK_SES:-}" ] || { echo "GERCEK_SES ayarlı: sentetik ölçüm gerçek kayıtla koşmaz" >&2; exit 2; }
unset E2_GERCEK X5_GERCEK GERCEK_KAYIT
mkdir -p "$HEDEF" "$CIKTI/sonuc" "$CIKTI/gunluk"
HEDEF="$(cd "$HEDEF" && pwd)"; CIKTI="$(cd "$CIKTI" && pwd)"
GRADLE=(./gradlew ${GRADLE_SECENEK:---no-daemon} --max-workers="${GRADLE_IS:-2}" :core:jvmTest --rerun)

bach() {
  [ -n "$BACH" ] && { echo "$BACH"; return; }
  # sabit commit'ten seyrek klon (kulliyat_uret.MUSIC21_COMMIT); yalnız açık kaynak music21 Bach koralleri
  python3 -c "import sys; sys.path.insert(0, 'scripts'); import kulliyat_uret as k; print(k.bach_indir(sys.argv[1]))" "$HEDEF/.kaynak" | tail -n1
}
veri() { scripts/veri_kur.sh "$HEDEF" --a-denetle-yok --is "$IS" "$@"; }
# Basic Pitch etkinlik önbelleği (.act/.onset, 8 bit nicemli) ölçümü değiştirir: her koşu soğuk başlar (CI ile aynı)
onbellek_sil() { find "$1" \( -name '*.act' -o -name '*.onset' \) -delete 2>/dev/null || true; }
kos() {  # kos GÜNLÜK TEST... (ortam çağırandan)
  local g="$CIKTI/gunluk/$1.log"; shift
  local a=(); for t in "$@"; do a+=(--tests "$t"); done
  echo "== ${a[*]} ($(date -u +%T))"
  "${GRADLE[@]}" "${a[@]}" -i > "$g" 2>&1 || { tail -n 60 "$g"; echo "ölçüm başarısız: $g" >&2; exit 1; }
  grep -E "^(X5|X3C|E2|X2|KULLIYAT)[ -].*(TOPLU|TOPLAM|yazıldı)|ham yazıldı" "$g" | cut -c1-200 || true
}
al() {  # al KAYNAK HEDEF_GÖRELİ: çıktı yoksa ölçüm sessizce atlanmış demektir → hata
  [ -f "$1" ] || { echo "beklenen çıktı yok: $1" >&2; exit 1; }
  mkdir -p "$(dirname "$CIKTI/sonuc/$2")"; cp "$1" "$CIKTI/sonuc/$2"
}

kulliyat_ses() {  # küme, dilim
  local k="$1" d="$2"
  if [ -n "$d" ]; then
    veri --sadece kulliyat,x2 --bach-dizin "$(bach)" --kume "$k" --yalniz ses --dilim "$d"
    OLCUM_HAM=yaz OLCUM_HAM_DIZIN="$CIKTI/ham" KULLIYAT=1 KULLIYAT_KUME="$k" KULLIYAT_DIZIN="$HEDEF/kulliyat" \
      kos "kulliyat-ses-$k-${d/\//of}" '*KulliyatX2Test' '*KulliyatPuanTest'
    local n; n=$(find "$HEDEF/kulliyat/$k" -path '*/ses/x2/x2.json' | wc -l)
    [ "$(find "$CIKTI/ham/x2/$k" -name '*.bin' 2>/dev/null | wc -l)" = "$n" ] && [ "$(find "$CIKTI/ham/puan/$k" -name '*.bin' 2>/dev/null | wc -l)" = "$n" ] \
      || { echo "ham dosya sayısı parça sayısını ($n) tutmuyor" >&2; exit 1; }
    # hafif külliyat: birleştirme işi wav'sız koşar (nota, etiket, x2.json, bilgi)
    mkdir -p "$CIKTI/hafif/kulliyat"
    (cd "$HEDEF/kulliyat" && find "$k" -type f ! -name '*.wav' ! -name '*.act' ! -name '*.onset' -print0 | tar --null -cf - -T - ) | tar -xf - -C "$CIKTI/hafif/kulliyat"
    echo "dilim $k $d: $n parça"
  else
    [ "$ASAMA" = hepsi ] || veri --sadece kulliyat,x2 --bach-dizin "$(bach)" --kume "$k" --yalniz ses
    KULLIYAT=1 KULLIYAT_KUME="$k" KULLIYAT_DIZIN="$HEDEF/kulliyat" kos "kulliyat-ses-$k" '*KulliyatX2Test' '*KulliyatPuanTest'
    al "$HEDEF/kulliyat/sonuc/$k/x2.json" "kulliyat/sonuc/$k/x2.json"
    al "$HEDEF/kulliyat/sonuc/$k/puan.json" "kulliyat/sonuc/$k/puan.json"
  fi
}
ham_birlestir() {
  local k="$1"
  OLCUM_HAM=oku OLCUM_HAM_DIZIN="$CIKTI/ham" KULLIYAT=1 KULLIYAT_KUME="$k" KULLIYAT_DIZIN="$HEDEF/kulliyat" \
    kos "ham-birlestir-$k" '*KulliyatX2Test' '*KulliyatPuanTest'
  al "$HEDEF/kulliyat/sonuc/$k/x2.json" "kulliyat/sonuc/$k/x2.json"
  al "$HEDEF/kulliyat/sonuc/$k/puan.json" "kulliyat/sonuc/$k/puan.json"
}
kulliyat_tempo() {
  local k="$1"
  [ "$ASAMA" = hepsi ] || veri --sadece kulliyat --bach-dizin "$(bach)" --kume "$k" --yalniz ses
  onbellek_sil "$HEDEF/kulliyat/$k"
  KULLIYAT=1 KULLIYAT_KUME="$k" KULLIYAT_DIZIN="$HEDEF/kulliyat" kos "kulliyat-tempo-$k" '*KulliyatTempoTest'
  al "$HEDEF/kulliyat/sonuc/$k/tempo.json" "kulliyat/sonuc/$k/tempo.json"
}
kulliyat_omr() {
  local k="$1"
  [ -f app/src/main/assets/homr/encoder.onnx ] || ./scripts/homr_modelleri.sh
  [ "$ASAMA" = hepsi ] || veri --sadece kulliyat --bach-dizin "$(bach)" --kume "$k" --yalniz gravur
  KULLIYAT=1 KULLIYAT_KUME="$k" KULLIYAT_DIZIN="$HEDEF/kulliyat" kos "kulliyat-omr-$k" '*KulliyatOmrTest'
  al "$HEDEF/kulliyat/sonuc/$k/omr.json" "kulliyat/sonuc/$k/omr.json"
}
x5() {
  local k="$1"
  [ "$ASAMA" = hepsi ] || veri --sadece x5
  X5=1 X5_KUME="$k" X5_DIZIN="$HEDEF/x5" kos "x5-$k" '*X5TeshisTest'
  al "$HEDEF/x5/sonuc-$k.json" "x5/sonuc-$k.json"
}
x3c() {
  local k="$1"
  [ "$ASAMA" = hepsi ] || veri --sadece x3c
  onbellek_sil "$HEDEF/x3c"
  X3C=1 X3C_KUME="$k" X3C_DIZIN="$HEDEF/x3c" kos "x3c-$k" '*KulliyatX3cTest'
  al "$HEDEF/x3c/sonuc-$k.json" "x3c/sonuc-$k.json"
}
e2() {
  local k="$1"
  [ "$ASAMA" = hepsi ] || veri --sadece e2 --bach-dizin "$(bach)"
  onbellek_sil "$HEDEF/e2"
  E2=1 E2_KUME="$k" E2_DIZIN="$HEDEF/e2" kos "e2-$k" '*E2PartiTest'
  al "$HEDEF/e2/sonuc-$k.json" "e2/sonuc-$k.json"
}

case "$ASAMA" in
  kulliyat-ses) kulliyat_ses "$KUME" "$DILIM" ;;
  ham-birlestir) ham_birlestir "$KUME" ;;
  kulliyat-tempo) kulliyat_tempo "$KUME" ;;
  kulliyat-omr) kulliyat_omr "$KUME" ;;
  x5) x5 "$KUME" ;;
  x3c) x3c "$KUME" ;;
  e2) e2 "$KUME" ;;
  hepsi)
    [ -z "$DILIM" ] || { echo "hepsi dilimsiz koşar" >&2; exit 2; }
    B="$(bach)"
    # tam kurulum (ses + gravür + x2 + e2/x3c/x5); dosyalar CI dilimlerininkiyle bayt bayt aynı
    veri --sadece kulliyat,x2,e2,x3c,x5 --bach-dizin "$B"
    for k in $([ "$KUME" = hepsi ] && echo dev test || echo "$KUME"); do
      kulliyat_ses "$k" ""; kulliyat_tempo "$k"; kulliyat_omr "$k"; x5 "$k"; x3c "$k"; e2 "$k"
    done ;;
  *) echo "bilinmeyen aşama: $ASAMA" >&2; exit 2 ;;
esac
(cd "$CIKTI/sonuc" && find . -name '*.json' ! -name SHA256SUMS | sort | xargs -r sha256sum > SHA256SUMS)
echo "sentetik_tam: $ASAMA $KUME${DILIM:+ dilim $DILIM} tamam → $CIKTI/sonuc"
