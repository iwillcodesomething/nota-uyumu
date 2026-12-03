# X2: ses imzası, kişisel ses etkinliği ve dayanıklı perde: aday araştırması (EK3 X2.2–X2.3)

Tarih: 03.12.2026. Koşullar: AGPL-3.0, ağ çağrısı yok, modeller APK içinde, ONNX Runtime, korist tarafında gerçek zamanlı.

## Yöntem ve güvenilirlik notu

- Kod lisansları deponun **LICENSE dosyasından** okundu (`raw.githubusercontent.com/<depo>/HEAD/LICENSE`, 03.12.2026).
- ONNX boyutları, [sherpa-onnx `speaker-recongition-models` sürüm sayfasındaki](https://github.com/k2-fsa/sherpa-onnx/releases/tag/speaker-recongition-models)
  varlık listesinden alındı. Diğer boyutlar depodaki dosyanın `content-length` değerinden alındı.
- **Bu oturumdan açılamayan kaynaklar:** `huggingface.co`, `arxiv.org`, `modelscope.cn`. Bu kaynaklardan gelen bilgiler
  yalnız web araması özetinden alındı ve "(arama özeti)" diye işaretlendi.
- AGPL uyumu ölçütü [ses-cikarma.md](ses-cikarma.md) ile aynı: MIT/BSD/Apache/LGPL-3/GPL-3 evet. CC BY 4.0 atıfla evet.
  NC ya da yalnız değerlendirme lisansı **hayır**. Lisans yazılmamışsa ya da LICENSE dosyası yoksa **belirsiz/hayır**
  (lisanssız kod "tüm hakları saklı" sayılır).

---

## 1. Konuşmacı gömme modelleri (X2.2)

| Model | Depo/kaynak | Kod lisansı | Ağırlık lisansı | AGPL uyumu | Parametre / dosya (fp32) | ONNX | Hız | Eğitim verisi | Not |
|---|---|---|---|---|---|---|---|---|---|
| **ECAPA-TDNN (SpeechBrain)** `spkrec-ecapa-voxceleb` | [speechbrain/speechbrain](https://github.com/speechbrain/speechbrain) ([LICENSE](https://github.com/speechbrain/speechbrain/blob/develop/LICENSE)); model kartı HF `speechbrain/spkrec-ecapa-voxceleb` | Apache-2.0 | Model kartı **apache-2.0** (arama özeti) | **evet** | Parametre doğrulanamadı; `embedding_model.ckpt` ≈ **83,3 MB** (arama özeti) | Resmî ONNX yok. Çevrilebilirliği doğrulanamadı | Doğrulanamadı | VoxCeleb (model kartı, arama özeti) | Ağırlık lisansı en temiz aday (Apache). Boyut büyük. |
| **WeSpeaker ResNet34** (VoxCeleb) | [wenet-e2e/wespeaker](https://github.com/wenet-e2e/wespeaker) ([LICENSE](https://github.com/wenet-e2e/wespeaker/blob/master/LICENSE)), [pretrained.md](https://github.com/wenet-e2e/wespeaker/blob/master/docs/pretrained.md) | Apache-2.0 | pretrained.md: "VoxCeleb modeli veri kümesinin lisansını izler: **CC BY 4.0**". VoxCeleb lisans metni CC BY 4.0 ([KAIST kopyası](https://mm.kaist.ac.kr/datasets/voxceleb/files/license.txt), arama özeti) | **evet** (atıfla) | ONNX **25,3 MB** (sherpa-onnx) | **Hazır** (wespeaker + sherpa-onnx) | Doğrulanamadı | VoxCeleb2 | WeSpeaker README: ResNet34 vox1-O EER %0,723 (LM + AS-Norm). |
| **WeSpeaker CAM++** (VoxCeleb) | aynı | Apache-2.0 | CC BY 4.0 (aynı gerekçe) | **evet** (atıfla) | ONNX **27,9 MB** (`_LM` sürümü de 27,9 MB) | **Hazır** | Doğrulanamadı | VoxCeleb | 3D-Speaker README: CAM++ 7,2 M parametre. |
| **WeSpeaker ECAPA512/1024** | aynı | Apache-2.0 | CC BY 4.0 | **evet** (atıfla) | Boyut doğrulanamadı (sherpa listesinde yok) | **Hazır** (wespeaker pretrained.md bağlantısı) | Doğrulanamadı | VoxCeleb | |
| **WeSpeaker ResNet34 (CNCeleb)** | aynı | Apache-2.0 | CNCeleb lisansı **doğrulanamadı** | **belirsiz** | ONNX 25,3 MB | Hazır | — | CN-Celeb (Çince) | VoxCeleb sürümü varken gerek yok. |
| **3D-Speaker CAM++ / ERes2Net** | [modelscope/3D-Speaker](https://github.com/modelscope/3D-Speaker) ([LICENSE](https://github.com/modelscope/3D-Speaker/blob/main/LICENSE)) | Apache-2.0 | ModelScope model kartları açılamadı. Çince CAM++ için Apache-2.0 ikincil kaynakta (arama özeti). VoxCeleb (İngilizce) kartı **doğrulanamadı** | **belirsiz** (eğilim evet) | README: CAM++ 7,2 M; ERes2Net-base 6,61 M; ERes2NetV2 17,8 M. ONNX: CAM++ en-VoxCeleb **28,2 MB**, ERes2Net en-VoxCeleb **25,3 MB**, ERes2NetV2 zh **68,1 MB** | **Hazır** (sherpa-onnx); depoda `runtime/onnxruntime` | Doğrulanamadı | VoxCeleb / 3D-Speaker / 200k Çince konuşmacı | WeSpeaker CAM++ ile aynı mimari. Lisansı daha net olan WeSpeaker sürümü tercih edilmeli. |
| **TitaNet (NeMo)** small / large | [NVIDIA/NeMo](https://github.com/NVIDIA/NeMo) ([LICENSE](https://github.com/NVIDIA/NeMo/blob/main/LICENSE)) | Apache-2.0 | HF model kartı (large): **CC-BY-4.0** (arama özeti). Small kartı doğrulanamadı | large: **evet** (atıfla); small: **belirsiz** | large ~23 M (kart) / 25,3 M (NGC), arama özeti. ONNX: small **38,4 MB**, large **96,7 MB** (sherpa-onnx) | **Hazır** (sherpa-onnx) | Doğrulanamadı | Doğrulanamadı | Boyut/fayda oranı WeSpeaker'dan kötü görünüyor. |
| **Şarkıcı kimliği (Torres vd., ISMIR 2023)** | [SonyCSLParis/ssl-singer-identity](https://github.com/SonyCSLParis/ssl-singer-identity) ([LICENSE](https://github.com/SonyCSLParis/ssl-singer-identity/blob/main/LICENSE)) | MIT | Ağırlıklar HF Hub'da, lisans **doğrulanamadı** | **belirsiz** | Doğrulanamadı | Yok | Doğrulanamadı | Öz-denetimli, şarkı sesi. VocalSet ve M4Singer üzerinde EER değerlendirmesi (README) | **Şarkıda ayırt edicilik:** makale özeti, bu gömmelerin şarkı sesinde konuşmacı doğrulama ve wav2vec 2.0 tabanlarından daha iyi olduğunu bildiriyor (arama özeti, [ISMIR 2023 PDF](https://archives.ismir.net/ismir2023/paper/000053.pdf)). 44,1 kHz. Değerlendirme betikleri (VocalSet çiftleri) kendi ölçümümüz için kullanılabilir. |

**Şarkı sesinde ayırt edicilik, bulunanlar:** Konuşma modellerinin (ECAPA, ResNet, CAM++) şarkı sesinde EER'ini veren
bağımsız ve doğrudan bir ölçüm **bulunamadı**. Torres vd. 2023, şarkıyla eğitilmiş gömmelerinin şarkıda konuşmacı doğrulama
tabanlarını geçtiğini bildiriyor (arama özeti). Konuşma modellerinin şarkıdaki mutlak başarımı bu özetten çıkarılamıyor. Bu yüzden X2.2'de seçim kendi ölçümümüzle yapılmalı: VocalSet ya da kendi korist kayıtlarımızla
"aynı korist / başka korist / eşlik" ayrımında EER.

---

## 2. Kişisel ses etkinliği (pVAD) ve kişiselleştirilmiş gürültü giderme / hedef konuşmacı çıkarma (X2.2)

| Model | Depo/kaynak | Kod lisansı | Ağırlık lisansı | AGPL uyumu | Boyut | ONNX | Hız/gecikme | Eğitim verisi | Not |
|---|---|---|---|---|---|---|---|---|---|
| **Personal VAD (Ding vd., Google)** | Makale [arXiv:1908.04284](https://arxiv.org/abs/1908.04284), [Google sayfası](https://google.github.io/speaker-id/publications/PersonalVAD) (arama özeti) | Resmî kod yok | — | — | Makale: **130 KB** model (arama özeti) | — | Akışlı (makale) | — | Üç sınıf: sessizlik / hedef konuşmacı / başka konuşmacı. Gömme ya da doğrulama skoruyla koşullanır. Yöntem fikri olarak değerli. |
| **personalVAD (pirxus, gayriresmî)** | [pirxus/personalVAD](https://github.com/pirxus/personalVAD) ([LICENSE](https://github.com/pirxus/personalVAD/blob/master/LICENSE)) | **GPL-3.0** | Ağırlıklar VUT Nextcloud'da, depo lisansı dışında beyan yok | **evet** (GPLv3 → AGPLv3), ağırlık için belirsiz | Doğrulanamadı | Yok (PyTorch) | Doğrulanamadı | LibriSpeech + d-vector/x-vector gömmeleri (README) | Konuşma verisi. Şarkı için yeniden eğitim gerekir. |
| **SelfSupervisedPVAD** | [HolgerBovbjerg/SelfSupervisedPVAD](https://github.com/HolgerBovbjerg/SelfSupervisedPVAD) | **LICENSE dosyası yok** | — | **hayır** (lisanssız) | — | — | — | — | |
| **VoiceFilter (mindslab, gayriresmî)** | [mindslab-ai/voicefilter](https://github.com/mindslab-ai/voicefilter) | README "Apache License 2.0", ama **LICENSE dosyası HEAD'de bulunamadı** | VoiceFilter ağırlığı yok. Yalnız d-vector gömme modeli (GDrive) | **belirsiz** | — | Yok | — | LibriSpeech; gömme VoxCeleb2 | Eğitim kodu. VoiceFilter-Lite için resmî ya da açık uygulama **bulunamadı**. |
| **pDeepFilterNet2** (Serre vd. 2024) | Makale [arXiv:2404.08022](https://arxiv.org/abs/2404.08022), demo pdeepfilternet2.github.io (arama özeti) | Kod **bulunamadı** | — | **belirsiz** | — | — | — | — | DeepFilterNet2 + ECAPA-TDNN gömmesi. Fikir olarak bizim yola en yakın. |
| **WeSep** (hedef konuşmacı çıkarma) | [wenet-e2e/wesep](https://github.com/wenet-e2e/wesep) ([LICENSE](https://github.com/wenet-e2e/wesep/blob/master/LICENSE)) | Apache-2.0 | README: resmî ağırlıklar "**coming soon**" | **evet** (kod); ağırlık yok | — | README: "ONNX … To be updated" | — | — | Eğitim gerektirir. |
| **SpeakerBeam (BUT)** | [BUTSpeechFIT/speakerbeam](https://github.com/BUTSpeechFIT/speakerbeam) ([LICENSE.txt](https://github.com/BUTSpeechFIT/speakerbeam/blob/main/LICENSE.txt)) | **"Software License Agreement for Evaluation"** | — | **hayır** | — | — | — | — | Yalnız değerlendirme lisansı. |
| **SpEx (xuchenglin28)** | [xuchenglin28/speaker_extraction_SpEx](https://github.com/xuchenglin28/speaker_extraction_SpEx) ([LICENSE](https://github.com/xuchenglin28/speaker_extraction_SpEx/blob/master/LICENSE)) | GPL-3.0 | Doğrulanamadı | **belirsiz** | — | — | — | — | |

**Sonuç (2):** Hazır, lisansı uygun ve şarkıya uygun bir pVAD ya da kişiselleştirilmiş gürültü giderme ağırlığı **bulunamadı**.
Uygulanabilir yol: hazır gömme modeli (bölüm 1) + kare bazında kosinüs benzerliği, yani pVAD'nin "skor koşullu" basit
biçimi. İstenirse bunun üstüne kendi küçük pVAD başlığımız eğitilir (pirxus GPL-3.0 kodu temel alınabilir).

---

## 3. Gürültüye ve eşliğe dayanıklı perde (X2.3)

Doğruluk ve hız: [lars76/pitch-benchmark](https://github.com/lars76/pitch-benchmark) ([BENCHMARK.md](https://github.com/lars76/pitch-benchmark/blob/main/BENCHMARK.md)).
Tek çekirdek, AMD Ryzen 9 8945HS. Pitch F1 @50 cent. "Hepsi" = sahne gürültüsü (−6…20 dB) + oda + mikrofon bozulması.
Benchmark SwiftF0 yazarınındır.

| Model | Depo | Kod lisansı | Ağırlık lisansı | AGPL uyumu | Parametre / dosya | ONNX | Akış ve gecikme | × gerçek zaman | F1 temiz / sahne / hepsi / Vocadito (şarkı) | Eğitim verisi |
|---|---|---|---|---|---|---|---|---|---|---|
| **SwiftF0** | [lars76/swift-f0](https://github.com/lars76/swift-f0) ([LICENSE](https://github.com/lars76/swift-f0/blob/main/LICENSE)) | MIT | MIT (pakette) | **evet** (veri NC notu) | 14 386 / **0,135 MB** | **Hazır** | `stream()` API'si var. Bir kare, ardından **176 ms** ses gelince kesinleşir | **179,6** | 0,949 / 0,754 / **0,628** / 0,847 | Eğitim veri kümesi CC BY-NC-SA 4.0 ([training README](https://github.com/lars76/swift-f0-training)): konuşma + enstrüman + sentetik vokal stemleri, gürültü/müzik/oda artırımı |
| **RMVPE** | [Dream-High/RMVPE](https://github.com/Dream-High/RMVPE) ([LICENSE](https://github.com/Dream-High/RMVPE/blob/main/LICENSE)) | Apache-2.0 | Resmî ağırlık yok. Yaygın `rmvpe.pt` lisansı **belirsiz** | **belirsiz** | ? / ~**181 MB** (arama özeti) | yxlllc README dışa aktarımı anlatır, RVC'de `rmvpe.onnx` (arama özeti) | Akış API'si yok. Parça bazlı çalıştırılabilir, gecikme doğrulanamadı | 13,6 | 0,943 / 0,749 / 0,591 / **0,862** | MIR-1K + PTDB + M4Singer sentezi (yxlllc sürümü) |
| **FCPE** | [CNChTu/FCPE](https://github.com/CNChTu/FCPE) ([LICENSE](https://github.com/CNChTu/FCPE/blob/main/LICENSE)) | MIT | MIT (`fcpe_c_v001.pt`) | **evet** | 10,64 M (arama özeti) / **43,4 MB** | Hazır yok | Akış desteği doğrulanamadı | 27,8 | 0,935 / 0,716 / 0,513 / 0,786 | Doğrulanamadı |
| **CREPE** full / tiny | [marl/crepe](https://github.com/marl/crepe), [torchcrepe](https://github.com/maxrmorrison/torchcrepe) | MIT | MIT | **evet** | full **89,0 MB**, tiny **1,96 MB** | Hazır yok | Kare bazlı. Akış API'si yok | 0,4 (sürüm/kapasite belirtilmemiş) | 0,914 / 0,657 / 0,489 / 0,781 | MIR-1K, Bach10, RWC-Synth, MedleyDB, MDB-stem-synth, NSynth |
| **PESTO** | [SonyCSLParis/pesto](https://github.com/SonyCSLParis/pesto) ([LICENSE.md](https://github.com/SonyCSLParis/pesto/blob/master/LICENSE.md)) | LGPL-3.0 | LGPL-3.0 (depoda) | **evet** | README "CREPE'nin ~1/800'i" / ckpt **0,53 MB** | **Resmî betik:** `python -m realtime.export_onnx` (durumsuz, önbellek tensörü giriş/çıkış) | **Akış modu var** (`streaming=True`, ör. 5 ms adım). ONNX çağrısı ~**0,7 ms** (README). Gecikme ≈ tampon uzunluğu + CQT penceresi (kesin değer doğrulanamadı) | 20,0 | 0,868 / 0,663 / 0,485 / 0,759 | MIR-1K (öz-denetimli) |
| **pYIN** (YIN ailesi, karşılaştırma) | benchmark içinde | — | — | — | 0 | — | Akışlı | 9,6 | 0,678 / 0,407 / 0,336 / 0,653 | — |

Bizim YIN taban çizgimiz pYIN değil, ama aynı ailedendir. Benchmark'taki pYIN satırı yalnız büyüklük fikri verir. Asıl
karşılaştırma bizim M-X2.7 külliyatımızda yapılmalı. Mobil (ARM) CPU hızları doğrulanamadı. Yukarıdaki × değerleri x86 tek çekirdektir.

---

## 4. Gürültü azaltma

| Yöntem | Kaynak | Lisans | Ağırlık lisansı | AGPL uyumu | Boyut | Not |
|---|---|---|---|---|---|---|
| **RNNoise** | [xiph/rnnoise](https://github.com/xiph/rnnoise) ([COPYING](https://github.com/xiph/rnnoise/blob/main/COPYING)) | BSD-3-Clause | Model dosyaları derleme sırasında Xiph sunucusundan indirilir. README: "yalnız kamuya açık veri kümeleriyle eğitildi" | **evet** | Model boyutu **doğrulanamadı** (dosyalar Git'te değil) | 48 kHz, C kütüphanesi (JNI gerekir), ONNX değil. Konuşmaya göre eğitildiği için şarkıdaki tını ve perdeye etkisi ölçülmeli. |
| **DeepFilterNet2 / 3** | [Rikorose/DeepFilterNet](https://github.com/Rikorose/DeepFilterNet) ([LICENSE](https://github.com/Rikorose/DeepFilterNet/blob/main/LICENSE), [MIT](https://github.com/Rikorose/DeepFilterNet/blob/main/LICENSE-MIT), [Apache](https://github.com/Rikorose/DeepFilterNet/blob/main/LICENSE-APACHE)) | MIT veya Apache-2.0 (çift) | README: "**tüm kod ve model ağırlıkları**" çift lisanslı | **evet** | `DeepFilterNet3_onnx.tar.gz` **8,0 MB**, `DeepFilterNet2_onnx.tar.gz` 8,6 MB, `DeepFilterNet3_ll_onnx.tar.gz` 36,4 MB (depo). DFN3 ~2,1 M parametre (topluluk portu, arama özeti) | **Hazır ONNX**. 48 kHz. Gecikme 40 ms ve RTF 0,19 (i5-8250U) değerleri DFN1 makalesinden (arama özeti). DFN3 için doğrulanamadı. |
| **GTCRN** | [Xiaobin-Rong/gtcrn](https://github.com/Xiaobin-Rong/gtcrn) ([LICENSE](https://github.com/Xiaobin-Rong/gtcrn/blob/main/LICENSE)) | MIT | Depodaki `checkpoints` (MIT kapsamında). Eğitim verisi DNS3 ve VCTK-DEMAND, veri lisansı doğrulanamadı | **evet** (veri notuyla) | **48,2 K** parametre, 33 MMAC/s (README) | Akışlı sürüm var. RTF **0,07** (i5-12400, README). sherpa-onnx destekliyor | Çok küçük, ama konuşma için eğitildi. |
| **WebRTC NS** | [webrtc-sdk/webrtc LICENSE](https://github.com/webrtc-sdk/webrtc/blob/master/LICENSE) (WebRTC aynası) | BSD-3-Clause (+ ayrı PATENTS dosyası) | Model yok (DSP) | **evet** | Model yok; yerel kütüphane boyutu ölçülmedi | Klasik spektral gürültü bastırma. JNI ile taşınır. |
| **Android `NoiseSuppressor`** | [developer.android.com](https://developer.android.com/reference/android/media/audiofx/NoiseSuppressor) | Platform API (API 16+) | — | **evet** (uygulamaya kod/model girmez) | **0 MB** | `isAvailable()` cihaza bağlı. Belgeye göre bazı cihazlarda ses kaynağına göre varsayılan olarak açık olabilir, `getEnabled()` ile denetlenmeli (arama özeti). Davranış üreticiye göre değişir, web'de karşılığı yok. |

Uyarı: Bu modellerin tamamı konuşma için eğitildi. Şarkıda uzun ünlüleri ve vibratoyu "gürültü" sayıp perdeyi bozma riski
**ölçülmeden bilinmiyor**. Gürültü azaltma yalnız perde çıkarma öncesi isteğe bağlı bir dal olarak denenmeli, puanlanan sese uygulanmamalı.

---

## Öneri

**X2.2, modelsiz taban çizgisine (MFCC/spektral zarf tını mesafesi + doğrudan/yansıyan oranı, düşük frekans yakınlık etkisi, seviye) karşı denenecek 2 model:**
1. **WeSpeaker CAM++ (VoxCeleb) ONNX**: 27,9 MB, kod Apache-2.0, ağırlık CC BY 4.0 (atıf yeterli), hazır ONNX, 7,2 M parametre.
   Kare değil pencere (ör. 1–1,5 s kayan) gömmesi alınıp kayıttaki imzayla kosinüs benzerliği hesaplanır.
2. **WeSpeaker ResNet34 (VoxCeleb) ONNX**: 25,3 MB, aynı lisans durumu. Farklı mimari (CNN), en yaygın taban.
   Yedek: ağırlık lisansı en temiz olan **SpeechBrain ECAPA** (Apache-2.0, ~83 MB, ONNX'i bizim çevirmemiz gerekir).
- **Beklenen APK artışı:** her biri +25–28 MB (fp32). İkisi birden denense de sürüme yalnız biri girer. int8 nicemleme ile
  küçülme olası ama doğrulanmadı. Girdi biçimi (ham dalga mı, fbank mı) ONNX dosyasında denetlenmeli. WeSpeaker'ın
  `infer_onnx.py` örneği önişlemeyi dışarıda yapıyor olabilir, doğrulanamadı.
- Ölçüm: [ssl-singer-identity](https://github.com/SonyCSLParis/ssl-singer-identity) betikleriyle VocalSet çiftlerinde EER, ve
  kendi kümemizde M-X2.2 (SNR 0–10 dB yanında başka melodi). Kişiselleştirilmiş gürültü giderme ve pVAD için hazır,
  uygun lisanslı ağırlık bulunamadı, bu yüzden bu turda denenmez.

**X2.3, YIN'e karşı denenecek perde modelleri (3):**
1. **SwiftF0**: MIT, **+0,14 MB**, hazır ONNX ve akış API'si, gürültülü F1'de en iyisi, 180× hız. Risk: 176 ms ileri bakış
   M-X2.8 gecikme bütçesine sığmalı. Sığmazsa kısa ileri bakışlı kendi akış sarmalayıcımız ya da YIN ile iki aşamalı yol.
2. **PESTO**: LGPL-3.0, **+~0,5 MB**, resmî ONNX dışa aktarımı ve durumlu akış, ms düzeyinde çağrı. Doğruluğu SwiftF0'ın
   gerisinde, ama gecikmesi en düşük aday.
3. **FCPE**: MIT, **+~43 MB**, şarkıda (Vocadito) SwiftF0 ve RMVPE'den sonra gelir. ONNX'e kendimiz çevirmeliyiz (risk).
   Boyut nedeniyle yalnız ilk ikisi yetmezse.
- RMVPE (Vocadito'da en iyi, 0,862) ağırlık lisansı belirsiz ve ~181 MB olduğu için APK'ye girmez. Çevrimdışı referans olarak ölçülebilir.
- İki aşamalı yol (EK3): model perdesi + düşük güvenli karelerde YIN çapraz kontrolü. SwiftF0 ve PESTO kare başına güven
  verdiği için doğrudan uygulanabilir.
- **Beklenen APK artışı:** SwiftF0 + PESTO birlikte < 1 MB. FCPE eklenirse +43 MB.

**Doğrulanamayan kritik noktalar:** Konuşma gömmelerinin şarkıdaki EER'i (kendimiz ölçmeliyiz). 3D-Speaker VoxCeleb ve
TitaNet-small ağırlık lisansları. RMVPE ağırlık lisansı. FCPE akış desteği ve ONNX çevrimi. PESTO'nun uçtan uca gecikmesi.
RNNoise model boyutu. Tüm modellerin ARM telefon hızları.
