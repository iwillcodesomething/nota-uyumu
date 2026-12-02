#!/usr/bin/env bash
# T16 (Ekrem onayı 02.12.2026): fotograf.jpg'yi git geçmişinden siler ve dalları/etiketleri zorla gönderir.
# Depo sahibi kendi cihazında çalıştırır (Termux, Mac ya da Linux). Önce GitHub'da kural seti
# "main koruması" Disabled yapılmalı; bitince yeniden Active yapılmalı.
set -e
DEPO=https://github.com/iwillcodesomething/nota-uyumu.git
YOLLAR="app/src/androidTest/assets/fotograf.jpg core/src/test/resources/omr/fotograf.jpg core/src/jvmTest/resources/omr/fotograf.jpg"
if command -v pkg >/dev/null 2>&1; then
  echo "== Termux paketleri kuruluyor (birkaç dakika)"
  yes | pkg update >/dev/null 2>&1 || true
  pkg install -y git python gh >/dev/null
fi
command -v git-filter-repo >/dev/null 2>&1 || pip install -q git-filter-repo
if ! gh auth status -h github.com >/dev/null 2>&1; then
  echo "== GitHub girişi: ekrandaki kodu not al, tarayıcıda iwillcodesomething hesabıyla gir"
  gh auth login -h github.com -p https -w -s workflow < /dev/tty
fi
gh auth setup-git
rm -rf nota-temiz.git
echo "== Depo indiriliyor"
git clone -q --mirror "$DEPO" nota-temiz.git
cd nota-temiz.git
echo "== Fotoğraf geçmişten çıkarılıyor"
ARG=""; for y in $YOLLAR; do ARG="$ARG --path $y"; done
git filter-repo --invert-paths $ARG --force >/dev/null
KALAN=$(git log --all --oneline -- '*fotograf*' | wc -l | tr -d ' ')
if [ "$KALAN" != "0" ]; then echo "DUR: geçmişte hâlâ $KALAN commit var. Gönderilmedi."; exit 1; fi
echo "Kontrol: geçmişte fotoğraf kalmadı (0)."
git remote add origin "$DEPO"
printf "Dallar ve etiketler zorla gönderilsin mi? Kural seti Disabled olmalı. (evet/hayır): "
read -r CEVAP < /dev/tty
if [ "$CEVAP" != "evet" ]; then echo "Gönderilmedi."; exit 1; fi
git push --force origin 'refs/heads/*:refs/heads/*' 'refs/tags/*:refs/tags/*'
echo "BİTTİ. Şimdi kural setini Active yap ve Claude'a 'gönderdim' yaz."
