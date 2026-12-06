#!/usr/bin/env bash
# Ölçüm önbelleği hız ölçümü (OGRENILENLER 04.12 "Ölçüm hızlandırma"; ürün zincirine önbellek kancası: PerdeKestirici,
# BasicPitchCalistirici). Tek gerçek kaydın GercekPuanTest'i (ürün zinciri, X5_URUN=1 X5_GERCEK=1) dört kez koşar:
#   1) once        : ana dal (varsayılan 53243ca), önbelleksiz (OLCUM_ONBELLEK=0, PERDE_ONBELLEK=0)
#   2) sonra-soguk : kopyanın HEAD'i, OLCUM_ONBELLEK=1, boş önbellek
#   3) sonra-ilik  : aynı önbellekle ikinci koşu (perde izi dahil her şey önbellekten)
#   4) sonra-cekirdek-bayat : "cekirdek" aşaması silinmiş (çekirdekte kod değişmiş gibi): zincir yeniden koşar, SwiftF0
#      ("swiftf0") ve oktav kanıtı ("oktavkanit") önbellekten gelir; yeni kancanın asıl kazancı bu satırdır.
# Her koşunun süresi (yalnız test görevi; derleme ayrı ve önce yapılır) ve çıktılarının (puan-gercek*.json,
# x5-gercek-notalar*.json, hakem/*.json) sha256'sı yazılır; dört koşunun çıktıları bit bit aynı değilse çıkış kodu 1.
#
# Yalıtım: iki geçici git worktree (once, sonra) kurulur; her birinde testdata-ozel GERÇEK bir dizindir ve paylaşılan
# testdata-ozel'in girdilerine sembolik bağ verir, yalnız "hakem" ve "onbellek" koşuya özeldir. Önbellek kökü
# (ONBELLEK_DIZIN) ve SES_CIKTI geçici köktedir: paylaşılan testdata-ozel/onbellek ve cikti'ye yazılmaz.
# Geçici kök sonunda silinir (SAKLA=1 bırakır).
#
# Ağır: yalnız ölçüm kuyruğundan (ana oturum). Kullanım:
#   python3 scripts/olcum_kuyrugu.py ekle --ad "önbellek hız ölçümü" --tur performans --dizin <kopya> \
#     --komut "scripts/onbellek_hiz_olcumu.sh <kopya> [kayıt] [önce-commit]"
set -euo pipefail
KOPYA="$(cd "${1:?kullanım: $0 <kopya dizini> [kayıt] [önce-commit]}" && pwd)"
KAYIT="${2:-K_z_lc_k_-_Soprano.m4a}"
ONCE="${3:-53243ca}"
OZEL="$(readlink -f "$KOPYA/testdata-ozel")"
[ -d "$OZEL/ses" ] || { echo "testdata-ozel yok ya da eksik: $OZEL"; exit 2; }
[ -f "$OZEL/ses/$KAYIT" ] || { echo "kayıt yok: $OZEL/ses/$KAYIT"; exit 2; }
SONRA="$(git -C "$KOPYA" rev-parse HEAD)"
KOK="$(mktemp -d "${TMPDIR:-/tmp}/onbellek-hiz.XXXXXX")"
GRADLE=(./gradlew --max-workers=1 -Dorg.gradle.jvmargs=-Xmx2g)
temizle() {
  for w in once sonra; do [ -d "$KOK/$w" ] && git -C "$KOPYA" worktree remove --force "$KOK/$w" 2>/dev/null || true; done
  git -C "$KOPYA" worktree prune || true
  [ "${SAKLA:-0}" = 1 ] && echo "geçici kök bırakıldı: $KOK" || rm -rf "$KOK"
}
trap temizle EXIT

kur() { # $1 = ad, $2 = commit
  local wt="$KOK/$1"
  git -C "$KOPYA" worktree add --detach "$wt" "$2" > /dev/null
  for y in app/src/main/assets/homr local.properties; do
    [ -e "$KOPYA/$y" ] && { mkdir -p "$(dirname "$wt/$y")"; ln -s "$(readlink -f "$KOPYA/$y")" "$wt/$y"; }
  done
  mkdir "$wt/testdata-ozel"
  for g in "$OZEL"/*; do
    case "$(basename "$g")" in hakem|onbellek) ;; *) ln -s "$g" "$wt/testdata-ozel/$(basename "$g")";; esac
  done
  echo "== $1: $(git -C "$wt" log --oneline -1) (derleniyor)"
  (cd "$wt" && "${GRADLE[@]}" :core:jvmTestClasses -q > "$KOK/derleme-$1.log" 2>&1) || { echo "derleme başarısız: $KOK/derleme-$1.log"; SAKLA=1; exit 1; }
}

kos() { # $1 = koşu adı, $2 = worktree adı, sonra ortam atamaları
  local ad="$1" wt="$KOK/$2"; shift 2
  local cikti="$KOK/cikti-$ad"; mkdir -p "$cikti"
  rm -rf "$wt/testdata-ozel/hakem"; mkdir "$wt/testdata-ozel/hakem"
  local bas son
  bas=$(date +%s.%N)
  (cd "$wt" && env GERCEK_SES=1 SKOR_DIZIN=skor-g3j X5_URUN=1 X5_GERCEK=1 GERCEK_KAYIT="$KAYIT" SES_CIKTI="$cikti" \
     ONBELLEK_DIZIN="$KOK/onbellek" "$@" \
     "${GRADLE[@]}" :core:jvmTest --tests '*GercekPuanTest*' --rerun -i > "$KOK/kosu-$ad.log" 2>&1) \
    || { echo "$ad başarısız: $KOK/kosu-$ad.log"; SAKLA=1; exit 1; }
  son=$(date +%s.%N)
  cp -r "$wt/testdata-ozel/hakem" "$cikti/hakem"
  local girdi=""; for a in swiftf0 oktavkanit cekirdek; do girdi+=" $a=$({ find "$KOK/onbellek/$a" -type f -name '*.bin' 2>/dev/null || true; } | wc -l)"; done  # önbelleksiz koşuda dizin yoktur: set -e + pipefail sessizce düşürmesin
  printf '%-22s %8.1f sn   önbellek dosyaları:%s\n' "$ad" "$(awk -v a="$bas" -v b="$son" 'BEGIN{print b-a}')" "$girdi" | tee -a "$KOK/sureler.txt"
  grep -h "^PUAN " "$KOK/kosu-$ad.log" | grep -v "süresi" > "$KOK/puan-satirlari-$ad.txt" || true  # bilgi; kıyas JSON'larda
}

kur once "$ONCE"
kur sonra "$SONRA"
echo "== koşular (kayıt: $KAYIT)"
kos once once OLCUM_ONBELLEK=0 PERDE_ONBELLEK=0
kos sonra-soguk sonra OLCUM_ONBELLEK=1
kos sonra-ilik sonra OLCUM_ONBELLEK=1
rm -rf "$KOK/onbellek/cekirdek"
kos sonra-cekirdek-bayat sonra OLCUM_ONBELLEK=1

echo "== çıktıların bit-aynılığı (sha256; ölçüt: hepsi 'once' ile aynı)"
durum=0
(cd "$KOK/cikti-once" && find . -type f | sort) > "$KOK/dosyalar.txt"
[ -s "$KOK/dosyalar.txt" ] || { echo "once çıktı üretmedi"; durum=1; }
while read -r f; do
  ref=$(sha256sum "$KOK/cikti-once/$f" | cut -c1-16)
  satir="$f once=$ref"
  for k in sonra-soguk sonra-ilik sonra-cekirdek-bayat; do
    if [ -f "$KOK/cikti-$k/$f" ] && cmp -s "$KOK/cikti-once/$f" "$KOK/cikti-$k/$f"; then satir+=" $k=aynı"
    else satir+=" $k=FARKLI"; durum=1; fi
  done
  echo "$satir"
done < "$KOK/dosyalar.txt"
for k in sonra-soguk sonra-ilik sonra-cekirdek-bayat; do
  fazla=$(cd "$KOK/cikti-$k" && find . -type f | sort | comm -13 "$KOK/dosyalar.txt" -)
  [ -z "$fazla" ] || { echo "$k fazladan dosya: $fazla"; durum=1; }
done
echo "== süreler"; cat "$KOK/sureler.txt"
[ "$durum" = 0 ] && echo "SONUÇ: dört koşunun çıktıları bit bit aynı" || { echo "SONUÇ: FARK VAR (SAKLA=1 ile geçici kök bırakılır)"; SAKLA=1; }
exit $durum
