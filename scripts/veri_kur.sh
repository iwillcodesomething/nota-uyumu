#!/usr/bin/env bash
# Veri kurulumu (ANA-TALIMAT-v5 §6, docs/hafiza/VERI-ENVANTERI.md): testdata-ozel içindeki "B" listesini (sentetik /
# açık kaynak; betikle yeniden üretilebilen) tek komutla kurar. Gerçek kayıtlar ve PDF'ler ("A" listesi) üretilemez:
# eksikse sonda açık bir "Ekrem'den yeniden yükle" listesi yazılır (çıkış kodu 3).
#
# Kullanım:
#   scripts/veri_kur.sh [HEDEF] [--kucuk] [--sadece ad,ad] [--is N] [--bach-dizin DIZIN] [--a-denetle-yok]
#     HEDEF          varsayılan: testdata-ozel (depo kökünde)
#     --kucuk        her adımda küçük alt küme (duman/doğrulama; üretilen dosyalar tam kümedekilerle bit-aynıdır)
#     --sadece       adımlar: a,kulliyat,x2,e2,x3c,x5,form (varsayılan hepsi)
#     --bach-dizin   hazır music21/corpus/bach klasörü (verilmezse sabit commit'ten GitHub'dan seyrek klonlanır;
#                    ağ yalnız veri hazırlığında, uygulama ağ kullanmaz)
#     --kume K, --yalniz ses|gravur, --dilim i/n
#                    CI dilimi (sentetik-olcum.yml): külliyatın (ve x2'nin) yalnız bu alt kümesi; seçilen parçaların
#                    dosyaları tam kurulumdakiyle bayt bayt aynı (kulliyat_uret.py suz). Verilmezse davranış aynı.
# İdempotent: her adım tamamlık denetimini geçerse atlanır (tam mod: hedef sayıları; --kucuk: .veri_kur/*.tamam).
# Ağır (tam mod ≈ 1–2 sa, 5 GB): ölçüm kuyruğundan koşturulur; --kucuk dakikalar sürer.
# Kapsam dışı (betikle değil, repodan ya da elle): x2kapi/ (kapı eğitim günlükleri; ağırlıklar repoda), x4_nb_model_*.json
# (X4 eğitim çıktısı; ağırlıklar repoda NotaBasiAgirlik.kt), dogru/ ve hakem/ (A'; bkz. VERI-ENVANTERI), modeller/ (açık
# kaynak wespeaker ONNX; ürün kullanmıyor, Y-21 araştırması için elle indirilir).
set -euo pipefail

KOK="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
HEDEF=""; KUCUK=0; SADECE="a,kulliyat,x2,e2,x3c,x5,form"; IS=2; BACH_DIZIN=""; A_DENETLE=1; DILIM_ARGS=(); X2_KUME=()
while [ $# -gt 0 ]; do
  case "$1" in
    --kucuk) KUCUK=1 ;;
    --sadece) SADECE="$2"; shift ;;
    --is) IS="$2"; shift ;;
    --bach-dizin) BACH_DIZIN="$2"; shift ;;
    --a-denetle-yok) A_DENETLE=0 ;;
    --kume) DILIM_ARGS+=(--kume "$2"); X2_KUME=(--kume "$2"); shift ;;
    --yalniz|--dilim) DILIM_ARGS+=("$1" "$2"); shift ;;
    -h|--help) sed -n 2,23p "${BASH_SOURCE[0]}"; exit 0 ;;
    -*) echo "bilinmeyen seçenek: $1" >&2; exit 2 ;;
    *) HEDEF="$1" ;;
  esac
  shift
done
HEDEF="${HEDEF:-$KOK/testdata-ozel}"
mkdir -p "$HEDEF/.veri_kur"
HEDEF="$(cd "$HEDEF" && pwd)"
PY="${PYTHON:-python3}"
BACH_YOL="$HEDEF/kulliyat/kaynak/music21/music21/corpus/bach"
[ -n "$BACH_DIZIN" ] && BACH_YOL="$BACH_DIZIN"

istendi() { case ",$SADECE," in *",$1,"*) return 0 ;; *) return 1 ;; esac; }
say() { find "$1" -mindepth 1 -maxdepth 1 -type d 2>/dev/null | wc -l; }
tamam_kucuk() { [ -f "$HEDEF/.veri_kur/kucuk-$1.tamam" ]; }
isaretle_kucuk() { date -u +%FT%TZ > "$HEDEF/.veri_kur/kucuk-$1.tamam"; }

# adım ADI TAMAM_KOMUTU KOMUT...  (tamam komutu 0 dönerse atlanır)
adim() {
  local ad="$1" tamam="$2"; shift 2
  istendi "$ad" || return 0
  if eval "$tamam"; then echo "[$ad] zaten tamam, atlandı"; return 0; fi
  echo "[$ad] kuruluyor: $*"
  "$@"
  [ "$KUCUK" = 1 ] && isaretle_kucuk "$ad"
  echo "[$ad] bitti"
}

# --- A listesi: yalnız Ekrem'den ---------------------------------------------------------------------------------
EKSIK=()
a_denetle() {
  local f
  [ -d "$HEDEF/ses" ] || EKSIK+=("ses/ (10 gerçek kayıt + manifest.json)")
  if [ -d "$HEDEF/ses" ]; then
    local n; n=$(find "$HEDEF/ses" -maxdepth 1 -type f \( -name '*.wav' -o -name '*.m4a' -o -name '*.mp3' \) | wc -l)
    [ "$n" -ge 10 ] || EKSIK+=("ses/ altında 10 kayıttan yalnız $n var")
  fi
  [ -d "$HEDEF/ses-ek" ] && [ "$(find "$HEDEF/ses-ek" -maxdepth 1 -type f | wc -l)" -ge 3 ] || EKSIK+=("ses-ek/ (Kızılcık Tenor .m4a, Bisiklet İlk Demo .wav, Bisiklet2.mscz)")
  for f in Bisiklet_SSATB.pdf jentends_le_moulin.pdf k_z_lc_klar_oldu_mu_1.pdf; do
    [ -f "$HEDEF/$f" ] || EKSIK+=("$f")
  done
  [ -d "$HEDEF/dogru" ] || EKSIK+=("dogru/ (gözle doğrulanmış doğru notalar; yoksa scripts/pdf_vektor_dogru.py ve elle yeniden)")
  [ -d "$HEDEF/hakem" ] || EKSIK+=("hakem/ (tempo sıçrama hakemi; elle hazırlanır, yedekten)")
}
[ "$A_DENETLE" = 1 ] && istendi a && a_denetle

# --- B listesi ---------------------------------------------------------------------------------------------------
if [ "$KUCUK" = 1 ]; then
  KUL_ARGS=(--pro 6 --ses 6 --gravur 0); [ -d "$BACH_YOL" ] && KUL_ARGS+=(--bach 3 --bach-dizin "$BACH_YOL") || KUL_ARGS+=(--bach 0)
  X2_ARGS=(--en-cok 2); E2_ARGS=(--dev 2 --test 1); X3C_ARGS=(--dev 1 --test 0); X5_ARGS=(--dev 2 --test 0 --kume dev)
  KUL_TAMAM='tamam_kucuk kulliyat'; X2_TAMAM='tamam_kucuk x2'; E2_TAMAM='tamam_kucuk e2'; X3C_TAMAM='tamam_kucuk x3c'; X5_TAMAM='tamam_kucuk x5'
else
  KUL_ARGS=(); [ -d "$BACH_YOL" ] && KUL_ARGS+=(--bach-dizin "$BACH_YOL")
  X2_ARGS=(); E2_ARGS=(--dev 72 --test 8 --atla); X3C_ARGS=(--dev 12 --test 10); X5_ARGS=(--dev 40 --test 30)
  # tamamlık: külliyat manifest'i 607 parça; e2 72+8; x3c 48+40 parça-parti; x5 40+30 (+ manifest)
  KUL_TAMAM='[ -f "$HEDEF/kulliyat/manifest.json" ] && grep -q "\"parca\": 607" "$HEDEF/kulliyat/manifest.json"'
  X2_TAMAM='[ "$(find "$HEDEF/kulliyat" -path "*/ses/x2/x2.json" 2>/dev/null | wc -l)" -ge 100 ] && [ "$(find "$HEDEF/kulliyat" -path "*/ses/temiz.wav" | wc -l)" = "$(find "$HEDEF/kulliyat" -path "*/ses/x2/x2.json" | wc -l)" ]'
  E2_TAMAM='[ "$(say "$HEDEF/e2/dev")" -ge 72 ] && [ "$(say "$HEDEF/e2/test")" -ge 8 ]'
  X3C_TAMAM='[ "$(say "$HEDEF/x3c/dev")" -ge 48 ] && [ "$(say "$HEDEF/x3c/test")" -ge 40 ]'
  X5_TAMAM='[ "$(say "$HEDEF/x5/dev")" -ge 40 ] && [ "$(say "$HEDEF/x5/test")" -ge 30 ]'
fi

# CI dilimi: tamamlık denetimi tam külliyatı anlatır; dilimde her zaman üretilir (hedef boş dizin)
[ ${#DILIM_ARGS[@]} -gt 0 ] && KUL_TAMAM=false && X2_TAMAM=false
adim kulliyat "$KUL_TAMAM" "$PY" "$KOK/scripts/kulliyat_uret.py" --cikti "$HEDEF/kulliyat" --is "$IS" ${KUL_ARGS[@]+"${KUL_ARGS[@]}"} ${DILIM_ARGS[@]+"${DILIM_ARGS[@]}"}

# e2 ve eski yollar külliyat/kucuk/kaynak'ı arar: kaynağa bağ (yoksa yaratılır)
if [ -d "$HEDEF/kulliyat/kaynak" ] && [ ! -e "$HEDEF/kulliyat/kucuk/kaynak" ]; then
  mkdir -p "$HEDEF/kulliyat/kucuk"; ln -s ../kaynak "$HEDEF/kulliyat/kucuk/kaynak"
fi

adim x2 "$X2_TAMAM" "$PY" "$KOK/scripts/x2_kulliyat.py" --kulliyat "$HEDEF/kulliyat" --is "$IS" ${X2_ARGS[@]+"${X2_ARGS[@]}"} ${X2_KUME[@]+"${X2_KUME[@]}"}
if istendi e2 && [ ! -d "$BACH_YOL" ]; then
  echo "[e2] UYARI: Bach kaynağı yok ($BACH_YOL); e2 yalnız prosedürel parçalarla kurulursa mevcut kümeyle aynı olmaz. Önce kulliyat adımını (bach ile) koştur." >&2
fi
adim e2 "$E2_TAMAM" "$PY" "$KOK/scripts/e2_parti_uret.py" --cikti "$HEDEF/e2" --bach-dizin "$BACH_YOL" ${E2_ARGS[@]+"${E2_ARGS[@]}"}
adim x3c "$X3C_TAMAM" "$PY" "$KOK/scripts/x3c_kulliyat.py" --cikti "$HEDEF/x3c" ${X3C_ARGS[@]+"${X3C_ARGS[@]}"}
adim x5 "$X5_TAMAM" "$PY" "$KOK/scripts/x5_kulliyat.py" --cikti "$HEDEF/x5" --is "$IS" ${X5_ARGS[@]+"${X5_ARGS[@]}"}
# K-071: okunamayan form işaretli telifsiz sentetik eser (FormDuzeltmeTest); tek sayfa, deterministik (her iki modda aynı)
FORM_TAMAM='[ -f "$HEDEF/cikti/sayfalar/sentetik_form_coda/sayfa-01.png" ] && [ -f "$HEDEF/dogru/form/sentetik_form_coda.json" ]'
adim form "$FORM_TAMAM" "$PY" "$KOK/scripts/form_sentetik_uret.py" --ozel "$HEDEF"

# --- sonuç -------------------------------------------------------------------------------------------------------
if [ ${#EKSIK[@]} -gt 0 ]; then
  echo
  echo "=== Ekrem'den yeniden yükle (betikle üretilemez) ==="
  printf ' - %s\n' "${EKSIK[@]}"
  exit 3
fi
echo "veri_kur: tamam ($HEDEF)"
