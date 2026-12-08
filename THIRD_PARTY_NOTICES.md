# Üçüncü taraf bileşenler

<!-- Bu dosya `python3 scripts/lisans_uret.py` ile üretilir; elle düzenleme. Kaynak: scripts/lisans/bilesenler.json,
     scripts/lisans/android-bagimliliklar.txt (Gradle), web/package-lock.json (npm). Uyum kontrolü farkı yakalar. -->

Nota Uyumu, **GNU Affero General Public License v3.0** ile lisanslıdır (bkz. `LICENSE`), çünkü AGPL-3.0 lisanslı
homr'u kullanır. Kaynak kodu: https://github.com/iwillcodesomething/nota-uyumu. Her yayımlanan sürümün kaynağı bu deponun sürüm etiketindedir
(ör. https://github.com/iwillcodesomething/nota-uyumu/tree/v3.0.259). Uygulamada ve web oynatıcıda Ayarlar → Hakkında → Lisanslar ekranı
bu listeyi, lisans metinlerini ve Basic Pitch NOTICE içeriğini gösterir.

## Android uygulamasında (APK'ya girer)

### homr (Christian Liebhardt ve katkıda bulunanlar): GNU Affero General Public License v3.0

PDF ve fotoğraftan nota okur. Porte okuma modeli ve Kotlin'e aktarılmış çözümleme kodu.

- Kaynak: https://github.com/liebharc/homr
- Model dosyaları depoda değildir. Derleme sırasında `scripts/homr_modelleri.sh` onları homr'un GitHub sürümünden, orada artık yoksa bu deponun `homr-modelleri-566` sürümünden alır ve SHA-256 ile doğrular: `encoder_pytorch_model_566-ccd1cb31….onnx` → `app/src/main/assets/homr/encoder.onnx`, `decoder_pytorch_model_566-ccd1cb31….onnx` → `app/src/main/assets/homr/decoder.onnx`.
- `homr-modelleri-566` sürümündeki ONNX dosyaları homr'un kendi sürümündeki dosyaların değiştirilmemiş kopyasıdır: https://github.com/liebharc/homr/releases/tag/onnx_checkpoints
- `core/src/jvmMain/kotlin/com/notauyumu/core/omr/HomrModel.kt`, homr'un `homr/transformer/staff2score.py` ve `decoder_inference.py` dosyalarının Kotlin aktarımıdır; `core/src/jvmMain/resources/homr/vocab.json`, `homr/transformer/vocabulary.py`'den üretildi.
- homr'un lisans SSS'sine göre model ağırlıklarının eğitim verileri: DeepScoresV2 (CC BY 4.0), OpenScore Lieder ve StringQuartets (CC0), GrandStaff, PDMX (CC BY 4.0, `no_license_conflict` alt kümesi).
- Porte bulma ve fotoğraf düzeltme (`StaffFinder.kt`) bu projeye özgüdür; homr'un segmentasyon modelini kullanmaz.
- `core/src/jvmTest/resources/omr/tabi.png` ve `app/src/androidTest/assets/tabi.png`, homr deposundaki `figures/tabi.svg` dosyasından üretildi (yalnız test).
- Lisans metni: `app/src/main/assets/lisans/AGPL-3.0.txt`

### Basic Pitch (Spotify AB): Apache License 2.0

Ses kaydından nota çıkarır. Model dosyası değiştirilmeden uygulamaya girer.

- Kaynak: https://github.com/spotify/basic-pitch
- Model dosyası: `app/src/main/assets/basic-pitch/nmp.onnx` (özgün `basic_pitch/saved_models/icassp_2022/nmp.onnx`, değiştirilmeden; SHA-256 `2c3c1d144bfa61ad236e92e169c13535c880469a12a047d4e73451f2c059a0ec`).
- Lisans ve NOTICE modelle birlikte dağıtılır: `app/src/main/assets/basic-pitch/LICENSE.txt`, `NOTICE.txt`.
- `core/src/jvmMain/kotlin/com/notauyumu/core/transcribe/BasicPitch.kt`, `basic_pitch/inference.py` ve `basic_pitch/note_creation.py` dosyalarının Kotlin'e aktarımıdır.
- Bittner, R. M., Bosch, J. J., Rubinstein, D., Meseguer-Brocal, G., & Ewert, S. (2022). A Lightweight Instrument-Agnostic Model for Polyphonic Note Transcription and Multipitch Estimation. ICASSP 2022.
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- NOTICE: `app/src/main/assets/basic-pitch/NOTICE.txt`

### SwiftF0 (Lars Nieradzik): MIT License

Sesten perde (temel frekans) çıkarır. Modelin ağırlıkları Kotlin koduna aktarıldı; ONNX Runtime gerekmez.

- Kaynak: https://github.com/lars76/swift-f0
- Model: swift-f0 0.3.0 tekerleğindeki `swift_f0/model.onnx`, değiştirilmeden `core/src/jvmTest/resources/swiftf0/model.onnx` (SHA-256 `6385e8c2ebc3872e82c9ff5946228de44cd3be77a750ea53698b7dbfe94b0a22`; yalnız testte ONNX Runtime ile karşılaştırma için).
- Uygulamaya ve web oynatıcıya giren ağırlıklar ve sabit tablolar `scripts/swiftf0_disa_aktar.py` ile bu modelden çıkarılır: `core/src/commonMain/kotlin/com/notauyumu/core/SwiftF0Agirliklar.kt`.
- `core/src/commonMain/kotlin/com/notauyumu/core/SwiftF0.kt`, modelin hesap grafiğinin ve swift-f0'ın `swift_f0/core.py` ön/son işleminin Kotlin aktarımıdır.
- Nieradzik, L. (2025). SwiftF0: Fast and Accurate Monophonic Pitch Detection. https://arxiv.org/abs/2508.18440
- Lisans metni: `app/src/main/assets/lisans/MIT-swiftf0.txt`

### ONNX Runtime (Microsoft): MIT License

homr ve Basic Pitch modellerini telefonda çalıştırır.

- Kaynak: https://github.com/microsoft/onnxruntime
- ONNX Runtime'ın kendi içerdiği bileşenlerin bildirimi: https://github.com/microsoft/onnxruntime/blob/main/ThirdPartyNotices.txt
- Lisans metni: `app/src/main/assets/lisans/MIT-onnxruntime.txt`
- Maven paketleri (1): `com.microsoft.onnxruntime:onnxruntime-android:1.20.0`

### Material Icons (Google, Android Open Source Project): Apache License 2.0

Uygulamadaki simgeler (Compose Material Icons Core ve Extended).

- Kaynak: https://developer.android.com/jetpack/androidx/releases/compose-material
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (4): `androidx.compose.material:material-icons-core:1.7.5`, `androidx.compose.material:material-icons-core-android:1.7.5`, `androidx.compose.material:material-icons-extended:1.7.5`, `androidx.compose.material:material-icons-extended-android:1.7.5`

### Jetpack Compose (Google, Android Open Source Project): Apache License 2.0

Uygulamanın ekranları (ui, foundation, material3, runtime, animation).

- Kaynak: https://developer.android.com/jetpack/androidx/releases/compose
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (30): `androidx.compose.animation:animation:1.7.5`, `androidx.compose.animation:animation-android:1.7.5`, `androidx.compose.animation:animation-core:1.7.5`, `androidx.compose.animation:animation-core-android:1.7.5`, `androidx.compose.foundation:foundation:1.7.5`, `androidx.compose.foundation:foundation-android:1.7.5`, `androidx.compose.foundation:foundation-layout:1.7.5`, `androidx.compose.foundation:foundation-layout-android:1.7.5`, `androidx.compose.material:material-ripple:1.7.5`, `androidx.compose.material:material-ripple-android:1.7.5`, `androidx.compose.material3:material3:1.3.1`, `androidx.compose.material3:material3-android:1.3.1`, `androidx.compose.material3:material3-window-size-class:1.3.1`, `androidx.compose.material3:material3-window-size-class-android:1.3.1`, `androidx.compose.runtime:runtime:1.7.5`, `androidx.compose.runtime:runtime-android:1.7.5`, `androidx.compose.runtime:runtime-saveable:1.7.5`, `androidx.compose.runtime:runtime-saveable-android:1.7.5`, `androidx.compose.ui:ui:1.7.5`, `androidx.compose.ui:ui-android:1.7.5`, `androidx.compose.ui:ui-geometry:1.7.5`, `androidx.compose.ui:ui-geometry-android:1.7.5`, `androidx.compose.ui:ui-graphics:1.7.5`, `androidx.compose.ui:ui-graphics-android:1.7.5`, `androidx.compose.ui:ui-text:1.7.5`, `androidx.compose.ui:ui-text-android:1.7.5`, `androidx.compose.ui:ui-unit:1.7.5`, `androidx.compose.ui:ui-unit-android:1.7.5`, `androidx.compose.ui:ui-util:1.7.5`, `androidx.compose.ui:ui-util-android:1.7.5`

### AndroidX ExifInterface (Google, Android Open Source Project): Apache License 2.0

Fotoğrafın yönünü okur, nota fotoğrafı düz çevrilir.

- Kaynak: https://developer.android.com/jetpack/androidx/releases/exifinterface
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (1): `androidx.exifinterface:exifinterface:1.3.7`

### AndroidX Media3 (session) (Google, Android Open Source Project): Apache License 2.0

Dinle'nin bildirim ve kilit ekranı denetimleri; ekran kapalıyken çalma sürer.

- Kaynak: https://developer.android.com/jetpack/androidx/releases/media3
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (4): `androidx.media3:media3-common:1.4.1`, `androidx.media3:media3-database:1.4.1`, `androidx.media3:media3-datasource:1.4.1`, `androidx.media3:media3-session:1.4.1`

### AndroidX WorkManager (Google, Android Open Source Project): Apache License 2.0

Nota okuma gibi uzun işler uygulama kapatılsa da sürer ve kaldığı yerden devam eder. Ağ kullanmaz.

- Kaynak: https://developer.android.com/jetpack/androidx/releases/work
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (7): `androidx.room:room-common:2.5.0`, `androidx.room:room-ktx:2.5.0`, `androidx.room:room-runtime:2.5.0`, `androidx.sqlite:sqlite:2.3.0`, `androidx.sqlite:sqlite-framework:2.3.0`, `androidx.work:work-runtime:2.9.1`, `androidx.work:work-runtime-ktx:2.9.1`

### AndroidX WebKit (Google, Android Open Source Project): Apache License 2.0

Porte görünümünün WebView'ına uygulamadaki dosyaları ağsız verir (WebViewAssetLoader).

- Kaynak: https://developer.android.com/jetpack/androidx/releases/webkit
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (1): `androidx.webkit:webkit:1.12.1`

### AndroidX (Google, Android Open Source Project): Apache License 2.0

Android temel kitaplıkları (activity, core, lifecycle, savedstate ve bağımlılıkları).

- Kaynak: https://developer.android.com/jetpack/androidx
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (47): `androidx.activity:activity:1.9.3`, `androidx.activity:activity-compose:1.9.3`, `androidx.activity:activity-ktx:1.9.3`, `androidx.annotation:annotation:1.8.1`, `androidx.annotation:annotation-experimental:1.4.1`, `androidx.annotation:annotation-jvm:1.8.1`, `androidx.arch.core:core-common:2.2.0`, `androidx.arch.core:core-runtime:2.2.0`, `androidx.autofill:autofill:1.0.0`, `androidx.collection:collection:1.4.4`, `androidx.collection:collection-jvm:1.4.4`, `androidx.collection:collection-ktx:1.4.4`, `androidx.concurrent:concurrent-futures:1.1.0`, `androidx.core:core:1.13.1`, `androidx.core:core-ktx:1.13.1`, `androidx.customview:customview-poolingcontainer:1.0.0`, `androidx.emoji2:emoji2:1.3.0`, `androidx.graphics:graphics-path:1.0.1`, `androidx.interpolator:interpolator:1.0.0`, `androidx.lifecycle:lifecycle-common:2.8.7`, `androidx.lifecycle:lifecycle-common-java8:2.8.7`, `androidx.lifecycle:lifecycle-common-jvm:2.8.7`, `androidx.lifecycle:lifecycle-livedata:2.8.7`, `androidx.lifecycle:lifecycle-livedata-core:2.8.7`, `androidx.lifecycle:lifecycle-livedata-core-ktx:2.8.7`, `androidx.lifecycle:lifecycle-process:2.8.7`, `androidx.lifecycle:lifecycle-runtime:2.8.7`, `androidx.lifecycle:lifecycle-runtime-android:2.8.7`, `androidx.lifecycle:lifecycle-runtime-compose:2.8.7`, `androidx.lifecycle:lifecycle-runtime-compose-android:2.8.7`, `androidx.lifecycle:lifecycle-runtime-ktx:2.8.7`, `androidx.lifecycle:lifecycle-runtime-ktx-android:2.8.7`, `androidx.lifecycle:lifecycle-service:2.8.7`, `androidx.lifecycle:lifecycle-viewmodel:2.8.7`, `androidx.lifecycle:lifecycle-viewmodel-android:2.8.7`, `androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7`, `androidx.lifecycle:lifecycle-viewmodel-compose-android:2.8.7`, `androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7`, `androidx.lifecycle:lifecycle-viewmodel-savedstate:2.8.7`, `androidx.media:media:1.7.0`, `androidx.profileinstaller:profileinstaller:1.3.1`, `androidx.savedstate:savedstate:1.2.1`, `androidx.savedstate:savedstate-ktx:1.2.1`, `androidx.startup:startup-runtime:1.1.1`, `androidx.tracing:tracing:1.0.0`, `androidx.versionedparcelable:versionedparcelable:1.1.1`, `androidx.window:window:1.0.0`

### kotlinx-coroutines (JetBrains): Apache License 2.0

Uzun işleri (nota okuma, ses çözümleme) ekranı dondurmadan arka planda yürütür.

- Kaynak: https://github.com/Kotlin/kotlinx.coroutines
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (3): `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0`, `org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0`, `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.9.0`

### Kotlin standart kitaplığı (JetBrains): Apache License 2.0

Kotlin dilinin temel kitaplığı. Web oynatıcıda Kotlin/JS ile derlenen çekirdeğe girer.

- Kaynak: https://github.com/JetBrains/kotlin
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (4): `org.jetbrains.kotlin:kotlin-stdlib:2.0.21`, `org.jetbrains.kotlin:kotlin-stdlib-common:2.0.21`, `org.jetbrains.kotlin:kotlin-stdlib-jdk7:1.8.0`, `org.jetbrains.kotlin:kotlin-stdlib-jdk8:1.8.0`

### JetBrains Java Annotations (JetBrains): Apache License 2.0

Kotlin kitaplıklarının derleme işaretleri; çalışan kodu yoktur.

- Kaynak: https://github.com/JetBrains/java-annotations
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (1): `org.jetbrains:annotations:23.0.0`

### Guava ListenableFuture (Google): Apache License 2.0

AndroidX'in kullandığı tek arayüzlük Guava parçası.

- Kaynak: https://github.com/google/guava
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (1): `com.google.guava:listenablefuture:9999.0-empty-to-avoid-conflict-with-guava`

### Guava (Google): Apache License 2.0

Media3'ün kullandığı Google ortak Java kitaplığı.

- Kaynak: https://github.com/google/guava
- Lisans metni: `app/src/main/assets/lisans/Apache-2.0.txt`
- Maven paketleri (2): `com.google.guava:failureaccess:1.0.2`, `com.google.guava:guava:33.0.0-android`

### Atkinson Hyperlegible Next (Braille Institute of America): SIL Open Font License 1.1

Arayüz yazı tipi. Yeniden adlandırılmadı, tek başına satılmıyor.

- Kaynak: https://www.brailleinstitute.org/freefont/
- Android: `app/src/main/res/font/atkinson_*.ttf`; web: `web/src/yazi/atkinson-*.woff2` (yalnız Türkçe ve Latin karakter alt kümesi, `pyftsubset` ile).
- Web oynatıcıdaki lisans metni: `web/public/yazi/OFL.txt` (uygulamadakiyle aynı; üretici denetler).
- Lisans metni: `app/src/main/assets/lisans/OFL-atkinson.txt`

### OpenSheetMusicDisplay 3.0.0 (PhonicScore ve OpenSheetMusicDisplay katkıcıları): BSD 3-Clause

Çalışma ekranının porte görünümünü çizer (MusicXML'den SVG). Android'de çevrimdışı WebView içinde, web oynatıcıda doğrudan çalışır; ağ kullanmaz.

- Kaynak: https://github.com/opensheetmusicdisplay/opensheetmusicdisplay
- Dosya: `app/src/main/assets/porte/opensheetmusicdisplay.min.js`, npm paketi opensheetmusicdisplay 3.0.0'ın `build/opensheetmusicdisplay.min.js` dosyası, değiştirilmeden (SHA-256 `919b33bdc0e8142dec5f5d1c596535ed654a04447bc9c609f195c5907ddd5454`). Web oynatıcı aynı dosyayı derlemeye alır (K-083).
- Dosyanın içinde paketlenmiş bileşenler: VexFlow 1.2.93 (MIT, OpenSheetMusicDisplay'in yamalı sürümü), JSZip 3.10.2 (MIT ya da GPLv3; MIT seçeneğiyle), pako 1.0.11, typescript-collections 1.3.3, loglevel, immediate, setimmediate, lie (hepsi MIT). Hepsinin lisans metni `app/src/main/assets/lisans/OSMD-paketi.txt` dosyasında; paketin kendi özeti `app/src/main/assets/porte/opensheetmusicdisplay.min.js.LICENSE.txt`.
- Sürücü (`app/src/main/assets/porte/surucu.js`, `porte.html`) bu projeye özgüdür (AGPL-3.0).
- Lisans metni: `app/src/main/assets/lisans/OSMD-paketi.txt`

### EfficientAT (mn04_as) (Florian Schmid): MIT License

Ses türü sınıflandırıcısı (AudioSet): konuşma, TV gibi koro dışı sesleri ayırır. Modelin ağırlıkları ayrı bir dosyaya çıkarıldı, hesap Kotlin'e aktarıldı; ONNX Runtime gerekmez.

- Kaynak: https://github.com/fschmid56/EfficientAT
- Model: GitHub sürümü v0.0.1 `mn04_as_mAP_432.pt` (SHA-256 `899a8c6217063f6941793102a2780b3dd788ab11fce468d9cf5f0577c453321c`), `models/mn` koduyla ONNX'e çevrildi (opset 17, giriş log-mel [N,1,128,T]): `core/src/jvmTest/resources/siniflandirici/mn04.onnx` (SHA-256 `69085074a3217ed6e7ac80ac121ba7175b7088c0bd7e289326c4b7fd666ea2d7`; yalnız testte ONNX Runtime ile karşılaştırma için).
- Uygulamaya ve web oynatıcıya giren ağırlıklar `scripts/mn04_disa_aktar.py` ile bu modelden değiştirilmeden (float32, BatchNorm Conv'a katlanmış hâliyle) çıkarılır: `app/src/main/assets/siniflandirici/mn04.bin`.
- `core/src/commonMain/kotlin/com/notauyumu/core/siniflandirici/Mn04Ag.kt` modelin (`models/mn`, MobileNetV3 tabanlı) hesap grafiğinin; `SesTuruSiniflandirici.kt` ve `scripts/x2_kapi_egit.py`'deki log-mel EfficientAT'nin `models/preprocess.py` dosyasının (AugmentMelSTFT, değerlendirme kipi) Kotlin aktarımıdır.
- Schmid, F., Koutini, K., & Widmer, G. (2023). Efficient Large-Scale Audio Tagging via Transformer-to-CNN Knowledge Distillation. ICASSP 2023.
- Lisans metni: `app/src/main/assets/lisans/MIT-efficientat.txt`

## Web oynatıcıda (yayımlanan sayfaya girer)

Android bölümündeki SwiftF0, Kotlin standart kitaplığı, Atkinson Hyperlegible Next, OpenSheetMusicDisplay, EfficientAT (mn04_as) web oynatıcıya da girer.

### fflate 0.8.3 (101arrowz): MIT License

Koro Paketi zip dosyasını tarayıcıda açar.

- Kaynak: https://www.npmjs.com/package/fflate
- Lisans metni: `web/node_modules/fflate/LICENSE` (web oynatıcının Lisanslar ekranına derlemede girer)

Web oynatıcı nota okuma (homr) ve ses çözümleme (Basic Pitch) **içermez**; yalnız hazırlanmış Koro Paketlerini çalar.

## Yalnız geliştirme, test ve CI'da (uygulamaya ve web oynatıcıya girmez)

### Verovio (RISM Digital Center): GNU Lesser General Public License v3.0

CI'da ve test külliyatı üretiminde test için nota görselleri üretir (`scripts/koro_gorselleri.py`, `scripts/kulliyat_gravur.py`). Çıktısı yalnız test verisidir; uygulamaya girmez.

- Kaynak: https://github.com/rism-digital/verovio

### music21 corpus: Bach koralleri (Michael Scott Asato Cuthbert ve music21 katkıcıları; koral kodlamaları Margaret Greentree (jsbchorales.net)): BSD 3-Clause

Test külliyatının nota kaynağı (GOREV-7-EK1 §2). `scripts/kulliyat_uret.py` music21 deposunun yalnız `music21/corpus/bach` klasörünü sabit commit'ten (40e95ae5) GitHub'dan seyrek klonlar. Dosyalar depoya ve uygulamaya girmez.

- Kaynak: https://github.com/cuthbertLab/music21
- music21 yazılımı BSD-3-Clause lisanslıdır. Corpus için `music21/corpus/license.txt`: eserler ABD'de telif dışıdır ya da izinle dağıtılır; kodlamaların kendi lisansı ve ticari kullanım kısıtı olabilir. J. S. Bach'ın eserleri kamu malıdır; koral kodlamaları (jsbchorales.net, 2004) music21'e izinle verilmiştir.
- Bu yüzden koral dosyaları ve onlardan üretilen görüntü ve sesler depoya girmez (testdata-ozel/kulliyat, git dışı). Depodaki duman alt kümesi yalnız bu projenin ürettiği prosedürel parçalardır.

### CairoSVG (Kozea): GNU Lesser General Public License v3.0

Test külliyatında Verovio'nun SVG çıktısını PNG'ye çevirir (`scripts/kulliyat_gravur.py`, Python paketi). Uygulamaya girmez.

- Kaynak: https://github.com/Kozea/CairoSVG

### Tesseract OCR (Tesseract OCR katkıcıları): Apache License 2.0

Yalnız yerel ölçümde ve deneysel şarkı sözü okumada form işaretlerinin yazısını (D.S., Fine, Coda) okur (`GercekSesTest.TesseractOkuyucu`, komut satırı aracı). Uygulamaya girmez.

- Kaynak: https://github.com/tesseract-ocr/tesseract

### JUnit 4 (JUnit ekibi): Eclipse Public License 1.0

Birim testleri.

- Kaynak: https://junit.org/junit4/

### Robolectric (Robolectric katkıcıları): MIT License

Android ekran testlerini emülatörsüz çalıştırır.

- Kaynak: https://github.com/robolectric/robolectric

### Roborazzi (takahirom): Apache License 2.0

Ekran görüntüsü testleri.

- Kaynak: https://github.com/takahirom/roborazzi

### AndroidX Test (Google, Android Open Source Project): Apache License 2.0

Emülatör testleri ve Compose ekran testleri.

- Kaynak: https://developer.android.com/training/testing

### @axe-core/playwright 4.10.2 (Deque Systems): Mozilla Public License 2.0

axe-core'u Playwright testlerinde çalıştırır.

- Kaynak: https://www.npmjs.com/package/@axe-core/playwright

### @playwright/test 1.63.0 (Microsoft): Apache License 2.0

Web uçtan uca testleri.

- Kaynak: https://www.npmjs.com/package/@playwright/test

### axe-core 4.10.3 (Deque Systems): Mozilla Public License 2.0

Erişilebilirlik denetimi.

- Kaynak: https://www.npmjs.com/package/axe-core

### typescript 5.9.3 (Microsoft): Apache License 2.0

Web kodunun tür denetimi.

- Kaynak: https://www.npmjs.com/package/typescript

### vite 8.3.8 (Vite katkıcıları): MIT License

Web oynatıcıyı derler.

- Kaynak: https://www.npmjs.com/package/vite

## Ek: bütün npm paketleri (`web/package-lock.json`)

Yalnız üretim paketleri web oynatıcıya girer; geliştirme paketleri derleme ve test içindir.

| Paket | Sürüm | Lisans | Kullanım |
|---|---|---|---|
| @axe-core/playwright | 4.10.2 | MPL-2.0 | geliştirme |
| @emnapi/core | 2.0.0-beta.2 | MIT | geliştirme |
| @emnapi/runtime | 2.0.0-beta.2 | MIT | geliştirme |
| @emnapi/wasi-threads | 2.2.0 | MIT | geliştirme |
| @napi-rs/wasm-runtime | 1.2.6 | MIT | geliştirme |
| @oxc-project/types | 0.156.0 | MIT | geliştirme |
| @playwright/test | 1.63.0 | Apache-2.0 | geliştirme |
| @rolldown/binding-android-arm-eabi | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-android-arm64 | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-darwin-arm64 | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-darwin-x64 | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-freebsd-x64 | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-linux-arm-gnueabihf | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-linux-arm64-gnu | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-linux-arm64-musl | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-linux-ppc64-gnu | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-linux-s390x-gnu | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-linux-x64-gnu | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-linux-x64-musl | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-openharmony-arm64 | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-wasm32-wasi | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-win32-arm64-msvc | 1.2.19 | MIT | geliştirme |
| @rolldown/binding-win32-x64-msvc | 1.2.19 | MIT | geliştirme |
| @rolldown/pluginutils | 1.1.1 | MIT | geliştirme |
| @tybys/wasm-util | 0.10.5 | MIT | geliştirme |
| axe-core | 4.10.3 | MPL-2.0 | geliştirme |
| detect-libc | 2.1.2 | Apache-2.0 | geliştirme |
| fdir | 6.5.0 | MIT | geliştirme |
| fflate | 0.8.3 | MIT | web oynatıcı |
| fsevents | 2.3.3 | MIT | geliştirme |
| lightningcss | 1.33.0 | MPL-2.0 | geliştirme |
| lightningcss-android-arm64 | 1.33.0 | MPL-2.0 | geliştirme |
| lightningcss-darwin-arm64 | 1.33.0 | MPL-2.0 | geliştirme |
| lightningcss-darwin-x64 | 1.33.0 | MPL-2.0 | geliştirme |
| lightningcss-freebsd-x64 | 1.33.0 | MPL-2.0 | geliştirme |
| lightningcss-linux-arm-gnueabihf | 1.33.0 | MPL-2.0 | geliştirme |
| lightningcss-linux-arm64-gnu | 1.33.0 | MPL-2.0 | geliştirme |
| lightningcss-linux-arm64-musl | 1.33.0 | MPL-2.0 | geliştirme |
| lightningcss-linux-x64-gnu | 1.33.0 | MPL-2.0 | geliştirme |
| lightningcss-linux-x64-musl | 1.33.0 | MPL-2.0 | geliştirme |
| lightningcss-win32-arm64-msvc | 1.33.0 | MPL-2.0 | geliştirme |
| lightningcss-win32-x64-msvc | 1.33.0 | MPL-2.0 | geliştirme |
| nanoid | 3.3.20 | MIT | geliştirme |
| picocolors | 1.1.1 | ISC | geliştirme |
| picomatch | 4.0.7 | MIT | geliştirme |
| playwright | 1.63.0 | Apache-2.0 | geliştirme |
| playwright-core | 1.63.0 | Apache-2.0 | geliştirme |
| postcss | 8.5.34 | MIT | geliştirme |
| rolldown | 1.2.19 | MIT | geliştirme |
| source-map-js | 1.3.0 | BSD-3-Clause | geliştirme |
| tinyglobby | 0.2.17 | MIT | geliştirme |
| tslib | 2.9.1 | 0BSD | geliştirme |
| typescript | 5.9.3 | Apache-2.0 | geliştirme |
| vite | 8.3.8 | MIT | geliştirme |
