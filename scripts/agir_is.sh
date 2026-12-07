#!/usr/bin/env bash
# Ağır iş kilidi (K-077, Ekrem 05.12): Gradle testleri, gönderim öncesi kanca, ölçümler, tam ölçüm ve APK derlemesi makinede
# aynı anda EN FAZLA $AGIR_IS_SINIR (varsayılan 2). flock tabanlı semafor: slot dosyalarından boş olanı kilitler, yoksa bekler.
# Kod yazma, okuma, belge işleri bu kilidi kullanmaz. İç içe çağrıda (AGIR_IS_SLOT dolu) yeni slot almaz.
# AGIR_IS_BEKLE (sn, varsayılan 5): yoklama aralığı; ana oturumun push'u gibi öncelikli iş 0.5 verir (rastgele sırada aç kalmasın).
# Kullanım: scripts/agir_is.sh <komut> [argümanlar...]     Durum: scripts/agir_is.sh --durum
set -u
d="${AGIR_IS_DIZIN:-/tmp/agir-is}"; n="${AGIR_IS_SINIR:-2}"
mkdir -p "$d"
if [ "${1:-}" = "--durum" ]; then
  for i in $(seq 0 $((n - 1))); do
    if flock -n "$d/slot$i" true 2>/dev/null; then echo "slot$i boş"; else echo "slot$i dolu: $(cat "$d/slot$i.bilgi" 2>/dev/null)"; fi
  done
  exit 0
fi
[ $# -gt 0 ] || { echo "kullanım: agir_is.sh <komut...>"; exit 2; }
[ -n "${AGIR_IS_SLOT:-}" ] && exec "$@"
bekledi=0; t0=$(date +%s)
while :; do
  for i in $(seq 0 $((n - 1))); do
    exec {fd}>"$d/slot$i"
    if flock -n "$fd"; then
      [ "$bekledi" = 1 ] && echo "agir_is: slot$i alındı ($(( $(date +%s) - t0 )) sn beklendi)" >&2
      echo "$$ $(date -u +%H:%M:%S) $(pwd) :: $*" >"$d/slot$i.bilgi"
      export AGIR_IS_SLOT="$i"
      # Kilit yalnız bu kabukta: alt süreçlere (Gradle daemon) fd geçmez, daemon kilidi tutmaz.
      "$@" {fd}>&-
      rc=$?
      : >"$d/slot$i.bilgi"
      exit $rc
    fi
    exec {fd}>&-
  done
  [ "$bekledi" = 0 ] && echo "agir_is: $n slot dolu, bekleniyor... ($(cat "$d"/slot*.bilgi 2>/dev/null | tr '\n' ';'))" >&2
  bekledi=1; sleep "${AGIR_IS_BEKLE:-5}"
done
