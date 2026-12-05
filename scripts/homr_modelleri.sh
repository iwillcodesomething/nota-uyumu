#!/bin/sh
# homr (AGPL-3.0, https://github.com/liebharc/homr) nota okuma modellerini indirir,
# SHA-256 ile doğrular ve uygulamanın assets klasörüne koyar. Modeller depoya eklenmez.
#
# Kaynak sırası:
#  0) Bu deponun kalıcı "homr-modelleri-566" sürümü (K-010; .github/workflows/modeller-surum.yml oluşturur).
#  1) homr'un kendi sürüm sayfası (onnx_checkpoints). homr 2026 sonunda 617 modeline geçti ve
#     566 dosyalarını kaldırdı; bu yüzden bu adım artık 404 verebilir.
#  2) Bu deponun yayımlanmış bir APK'sı (aynı 566 modellerini içerir). APK içinden çıkarılan
#     .onnx dosyaları aşağıdaki SHA-256 değerleriyle birebir doğrulanır; uymazsa betik durur.
# Gerekçe: docs/hafiza/KARARLAR.md, K-001.
set -eu
URL=${HOMR_URL:-https://github.com/liebharc/homr/releases/download/onnx_checkpoints}
ENC=${HOMR_ENCODER:-encoder_pytorch_model_566-ccd1cb311c368b5711dd238d2464c615397a3f2b}
DEC=${HOMR_DECODER:-decoder_pytorch_model_566-ccd1cb311c368b5711dd238d2464c615397a3f2b}
SURUM_URL=${HOMR_SURUM_URL:-https://github.com/iwillcodesomething/nota-uyumu/releases/download/homr-modelleri-566}
APK_URL=${HOMR_APK_URL:-https://github.com/iwillcodesomething/nota-uyumu/releases/download/v2.2.15/NotaUyumu.apk}
DEST="$(dirname "$0")/../app/src/main/assets/homr"
TMP=$(mktemp -d)
mkdir -p "$DEST"

dogrula() {
  cat > "$TMP/sums2" <<SUMS
ab4135c1ad65883bf9a63f19cb600911d69f3ef5e8cb9deaccfa562b326db38c  $DEST/encoder.onnx
c6075364b02bd2cc7b47e428d518fa5c5e84412ae62bf38542ea4e567afbed47  $DEST/decoder.onnx
SUMS
  sha256sum -c "$TMP/sums2"
}

if [ -f "$DEST/encoder.onnx" ] && [ -f "$DEST/decoder.onnx" ] && dogrula >/dev/null 2>&1; then
  echo "homr modelleri zaten yerinde ve doğrulandı."
  rm -rf "$TMP"; exit 0
fi

if [ "$SURUM_URL" != "yok" ] && curl -fsSL -o "$DEST/encoder.onnx" "$SURUM_URL/encoder.onnx" && curl -fsSL -o "$DEST/decoder.onnx" "$SURUM_URL/decoder.onnx"; then
  echo "homr modelleri kalıcı sürümden alındı: $SURUM_URL"
elif curl -fsSL -o "$TMP/enc.zip" "$URL/$ENC.zip" && curl -fsSL -o "$TMP/dec.zip" "$URL/$DEC.zip"; then
  cat > "$TMP/sums" <<SUMS
1914488f396bd4d45586c97270945e1394c59488a16e2af38db103de5f3b61fa  $TMP/enc.zip
ba267f67b6d7b5c1ec5ed6f3b10dc0a6ab1d2a6408df83e9d691c9ddbddbf4e1  $TMP/dec.zip
SUMS
  sha256sum -c "$TMP/sums"
  unzip -o -q "$TMP/enc.zip" -d "$TMP" && mv "$TMP/$ENC.onnx" "$DEST/encoder.onnx"
  unzip -o -q "$TMP/dec.zip" -d "$TMP" && mv "$TMP/$DEC.onnx" "$DEST/decoder.onnx"
else
  echo "homr sürüm sayfasında 566 modeli yok; yayımlanmış APK'dan alınıyor: $APK_URL"
  curl -fsSL -o "$TMP/app.apk" "$APK_URL"
  unzip -o -q "$TMP/app.apk" 'assets/homr/encoder.onnx' 'assets/homr/decoder.onnx' -d "$TMP/apk"
  mv "$TMP/apk/assets/homr/encoder.onnx" "$DEST/encoder.onnx"
  mv "$TMP/apk/assets/homr/decoder.onnx" "$DEST/decoder.onnx"
fi
dogrula
rm -rf "$TMP"
ls -la "$DEST"
