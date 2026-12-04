#!/usr/bin/env bash
# HIZ TALİMATI 2: yalnız İNDİRME komutları (npm ci, playwright install) için ağ katmanında yeniden deneme.
# Test komutları bununla sarılmaz; test başarısızlığı asla yeniden denenmez.
# Kullanım: scripts/ag_tekrar.sh <deneme> <komut...>
set -u
n=$1; shift
for i in $(seq 1 "$n"); do
  "$@" && exit 0
  kod=$?
  [ "$i" -lt "$n" ] && { echo "İndirme başarısız (çıkış $kod); $i/$n, $((i * 20)) sn sonra yeniden"; sleep $((i * 20)); }
done
exit "$kod"
