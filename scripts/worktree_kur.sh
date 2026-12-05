#!/usr/bin/env bash
# Alt ajan / ölçüm kopyası (git worktree) kurulumu: git dışı yerel varlıkları ana kopyadan SEMBOLİK bağlar.
# Böylece OmrModelTest, gönderim kancası (.githooks/pre-push) ve ölçümler kopyadan da geçer; gönderim ana kopyayı beklemez.
# Bağlananlar hiçbir zaman commit edilmez (hepsi .gitignore'da): homr modelleri, testdata-ozel (gerçek kayıtlar, telif),
# local.properties (Android SDK yolu), web/node_modules. Kullanım: scripts/worktree_kur.sh [WORKTREE_DIZINI] [ANA_KOPYA]
set -euo pipefail
wt="$(cd "${1:-.}" && git rev-parse --show-toplevel)"
ana="${2:-${ANA_KOPYA:-/home/user/nota-uyumu}}"
[ "$wt" = "$(cd "$ana" && pwd -P)" ] && { echo "Ana kopyanın kendisi; bir şey yapılmadı."; exit 0; }
bagla() { # $1 = depo köküne göre yol
  local hedef="$ana/$1" yer="$wt/$1" yol="$1"
  [ -d "$hedef" ] && yol="$1/"
  [ -L "$yer" ] && rm -f "$yer"   # eski bağ; aşağıda yeniden kurulur (git sembolik bağın altına bakmaz)
  git -C "$wt" check-ignore -q --no-index "$yol" || { echo "HATA: $1 .gitignore'da değil, bağlanmadı"; exit 1; }
  [ -e "$hedef" ] || { echo "atlandı (ana kopyada yok): $1"; return 0; }
  if [ -e "$yer" ]; then echo "atlandı (kopyada gerçek dosya/dizin var): $1"; return 0
  else mkdir -p "$(dirname "$yer")"; ln -s "$hedef" "$yer"; fi
  echo "bağlandı: $1"
}
bagla app/src/main/assets/homr
bagla testdata-ozel
bagla local.properties
bagla web/node_modules
# Sembolik bağ git için dosyadır; "dizin/" kalıbı onu kapsamaz. Ortak exclude'a eğiksiz kalıp eklenir (yerel, commit edilmez).
ex="$(git -C "$wt" rev-parse --git-common-dir)/info/exclude"; mkdir -p "$(dirname "$ex")"
for k in /app/src/main/assets/homr /testdata-ozel /local.properties /web/node_modules; do grep -qxF "$k" "$ex" 2>/dev/null || echo "$k" >>"$ex"; done
[ -z "$(git -C "$wt" status --porcelain -- app/src/main/assets/homr testdata-ozel local.properties web/node_modules)" ] \
  || { echo "HATA: bağlar git'te izlenmemiş görünüyor"; exit 1; }
git -C "$wt" config core.hooksPath .githooks
echo "Hazır: $wt"
