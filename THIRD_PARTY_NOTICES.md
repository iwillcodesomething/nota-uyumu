# Üçüncü taraf bileşenler

Nota Uyumu, **GNU Affero General Public License v3.0** ile lisanslıdır (bkz. `LICENSE`), çünkü AGPL-3.0 lisanslı homr'u kullanır.

## homr — Christian Liebhardt ve katkıda bulunanlar (AGPL-3.0)

PDF ve fotoğraftan nota okuma, açık kaynak **homr** projesinin porte okuma modelini kullanır.

- Kaynak: https://github.com/liebharc/homr
- Model dosyaları (depoda değildir; derleme sırasında `scripts/homr_modelleri.sh` homr'un GitHub sürümünden, orada artık yoksa bu deponun yayımlanmış APK'sından alır ve SHA-256 ile doğrular):
  - `encoder_pytorch_model_566-ccd1cb31….onnx` → `app/src/main/assets/homr/encoder.onnx`
  - `decoder_pytorch_model_566-ccd1cb31….onnx` → `app/src/main/assets/homr/decoder.onnx`
- `core/src/jvmMain/kotlin/com/notauyumu/core/omr/HomrModel.kt`, `homr/transformer/staff2score.py` ve `decoder_inference.py` dosyalarının Kotlin aktarımıdır; `core/src/jvmMain/resources/homr/vocab.json`, `homr/transformer/vocabulary.py`'den üretilmiştir.
- `core/src/jvmTest/resources/omr/tabi.png`, homr deposundaki `figures/tabi.svg` dosyasından üretilmiştir.
- homr'un lisans SSS'sine göre model ağırlıklarının eğitim verileri: DeepScoresV2 (CC BY 4.0), OpenScore Lieder ve StringQuartets (CC0), GrandStaff, PDMX (CC BY 4.0, `no_license_conflict` alt kümesi).
- Porte bulma ve fotoğraf düzeltme (`StaffFinder.kt`) bu projeye özgüdür; homr'un segmentasyon modelini kullanmaz.

## Basic Pitch — Spotify AB (Apache License 2.0)

Ses kaydından nota çıkarma, Spotify'ın açık kaynak **Basic Pitch** modelini kullanır.

- Kaynak: https://github.com/spotify/basic-pitch
- Model dosyası: `app/src/main/assets/basic-pitch/nmp.onnx` (özgün `basic_pitch/saved_models/icassp_2022/nmp.onnx`, değiştirilmeden; SHA-256 `2c3c1d144bfa61ad236e92e169c13535c880469a12a047d4e73451f2c059a0ec`)
- Lisans ve NOTICE: `app/src/main/assets/basic-pitch/LICENSE.txt`, `NOTICE.txt`
- `core/src/jvmMain/kotlin/com/notauyumu/core/transcribe/BasicPitch.kt`, `basic_pitch/inference.py` ve `basic_pitch/note_creation.py` dosyalarının Kotlin'e aktarımıdır.

Bittner, R. M., Bosch, J. J., Rubinstein, D., Meseguer-Brocal, G., & Ewert, S. (2022). *A Lightweight Instrument-Agnostic Model for Polyphonic Note Transcription and Multipitch Estimation.* ICASSP 2022.

## ONNX Runtime — Microsoft (MIT License)

Modeli telefonda çalıştırmak için kullanılır. https://github.com/microsoft/onnxruntime

## Atkinson Hyperlegible Next — Braille Institute of America (SIL Open Font License 1.1)

Arayüz yazı tipi. Android: `app/src/main/res/font/atkinson_*.ttf`; web: `web/src/yazi/atkinson-*.woff2` (yalnız
Türkçe ve Latin karakter alt kümesi, `pyftsubset` ile). Lisans metni: `web/public/yazi/OFL.txt`. Yazı tipi
yeniden adlandırılmadı ve tek başına satılmıyor.

## homr modellerinin kopyası

`homr-modelleri-566` GitHub sürümündeki ONNX dosyaları homr'un kendi sürümündeki dosyaların değiştirilmemiş
kopyasıdır (AGPL-3.0, yukarıda). Kaynak: https://github.com/liebharc/homr/releases/tag/onnx_checkpoints

## Android kitaplıkları (APK'ya girer)

- **AndroidX** (activity-compose, core-ktx, lifecycle, exifinterface) ve **Jetpack Compose** (ui, foundation, material3, Material Icons Extended) — Google / Android Open Source Project, Apache License 2.0. https://developer.android.com/jetpack/androidx
- **Kotlin standart kitaplığı** ve **kotlinx-coroutines** — JetBrains, Apache License 2.0. https://github.com/JetBrains/kotlin, https://github.com/Kotlin/kotlinx.coroutines

## Yalnız geliştirme ve testte kullanılanlar (APK'ya ve web oynatıcıya girmez)

- **JUnit 4** — Eclipse Public License 1.0. **Robolectric** — MIT. **Roborazzi** — Apache-2.0 (ekran görüntüsü testleri). **AndroidX Test** — Apache-2.0.
- **Verovio** — LGPL-3.0: CI'da test için koro görselleri üretir (`scripts/koro_gorselleri.py`); çıktısı yalnız test verisidir.
- **Tesseract OCR** — Apache-2.0: yalnız yerel ölçümde form işaretlerinin yazılarını (D.S., Fine, Coda) okur (`GercekSesTest.TesseractOkuyucu`, komut satırı aracı). Uygulamaya girmez.

## axe-core — Deque Systems (MPL-2.0)

Yalnız geliştirme sırasında erişilebilirlik denetiminde kullanılır (`web/tests/erisilebilirlik.mjs`); uygulamaya girmez.

## Web oynatıcı (web/)

Web oynatıcı nota okuma (homr) ve ses çözümleme (Basic Pitch) **içermez**; yalnızca hazırlanmış Koro Paketlerini çalar.
Kotlin çekirdeği Kotlin/JS ile derlenir (Kotlin standart kitaplığı: Apache-2.0, JetBrains).

- **fflate** — 101arrowz (MIT License): Koro Paketi zip dosyasını tarayıcıda açmak için. https://github.com/101arrowz/fflate
- Geliştirme araçları (yayına girmez): Vite (MIT), TypeScript (Apache-2.0), Playwright (Apache-2.0).

Web oynatıcının kaynak kodu bu depodadır: https://github.com/iwillcodesomething/nota-uyumu (AGPL-3.0).
