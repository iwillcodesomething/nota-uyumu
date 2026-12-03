# Sesten çıkarma: aday model araştırması (EK3 X4.1)

Tarih: 03.12.2026. Kapsam: (A) tek parti kaydından nota/perde, (B) çok partili kayıttan parti ayırma, (C) parti tanıma.
Koşullar: uygulama AGPL-3.0, ağ çağrısı yok, modeller APK içinde, çalışma zamanı ONNX Runtime (mevcut: Basic Pitch
`nmp.onnx` 230 444 bayt, homr kodlayıcı/çözücü ~53 MB + ~47 MB).

## Yöntem ve güvenilirlik notu

- Kod lisansları, deponun **LICENSE dosyasından** okundu (`raw.githubusercontent.com/<depo>/HEAD/LICENSE`, 03.12.2026).
  README'deki lisans rozeti esas alınmadı. LICENSE dosyası olmayan depolar ayrıca belirtildi.
- Dosya boyutları depodaki dosyanın HTTP `content-length` değerinden ya da GitHub sürüm sayfasından alındı. Model dosyası indirilmedi.
- **Bu oturumdan açılamayan kaynaklar:** `huggingface.co`, `arxiv.org`, `frontiersin.org`, `modelscope.cn` ağ kuralı
  nedeniyle açılamadı. Bu kaynaklardan gelen bilgiler yalnız web araması özetinden alındı ve "(arama özeti)" diye işaretlendi.
  Birincil kaynaktan doğrulanmadılar. Hiçbir kaynakta bulunamayan bilgiler "doğrulanamadı" diye yazıldı.
- **AGPL-3.0 uyumu ölçütü:** MIT, BSD-3, Apache-2.0, LGPL-3.0 ve GPL-3.0 kod ya da ağırlık lisansları AGPL-3.0 bir uygulamada
  kullanılabilir (GPLv3 ile AGPLv3 birleştirilebilir, Apache-2.0 GPLv3 ile uyumludur). CC BY 4.0 ağırlıklar atıfla kullanılabilir.
  **NC (ticari olmayan) ya da yalnız değerlendirme lisanslı ağırlıklar AGPL uygulamaya konamaz → "hayır"**, çünkü AGPL ek
  kısıtlama koymayı yasaklar. Ağırlık lisansı açıkça yazılmamışsa ya da ağırlık NC veriyle eğitilmiş ve lisansı belirsizse "belirsiz" denir.
- "Veri riski" notu: Ağırlık izin veren bir lisansla dağıtılsa bile NC veri kümesiyle eğitilmişse hukuki durum tartışmalıdır.
  Bu belgede hukuki görüş verilmez, yalnız durum not edilir.
- Hız sütununda, aksi yazılmadıkça [lars76/pitch-benchmark](https://github.com/lars76/pitch-benchmark) (MIT) ölçümü kullanıldı:
  tek çekirdek (AMD Ryzen 9 8945HS), "×gerçek zaman" = ses süresi / CPU süresi. Bu benchmark SwiftF0 yazarınındır, bunu
  çıkar çatışması olarak not ediyoruz.

---

## (A) Tek parti kaydından nota/perde

| Model | Depo/kaynak | Kod lisansı | Ağırlık lisansı | AGPL uyumu | Parametre / dosya (fp32) | ONNX | Bildirilen hız (CPU) ve kaynak | Eğitim verisi | Not |
|---|---|---|---|---|---|---|---|---|---|
| **Basic Pitch** (mevcut) | [spotify/basic-pitch](https://github.com/spotify/basic-pitch), [LICENSE](https://github.com/spotify/basic-pitch/blob/main/LICENSE) | Apache-2.0 | Ağırlıklar depoda (`saved_models/icassp_2022`), Apache-2.0 kapsamında | **evet** (zaten kullanılıyor) | Parametre sayısı doğrulanamadı (makaleye erişilemedi); `nmp.onnx` = **0,23 MB** | **Hazır** (`nmp.onnx`) | pitch-benchmark: **59,7×** gerçek zaman; F1 (gürültülü koşullar ortalaması) 0,557 | Depodaki veri modülleri: GuitarSet, iKala, MAESTRO, MedleyDB-Pitch, Slakh ([datasets](https://github.com/spotify/basic-pitch/tree/main/basic_pitch/data/datasets)) | Çok sesli, nota olayı verir. Veri riski: MAESTRO CC BY-NC-SA 4.0 ([MAESTRO sayfası](https://magenta.tensorflow.org/datasets/maestro), arama özeti). README: "tek enstrümanda en iyi". |
| **RMVPE** | Resmî kod: [Dream-High/RMVPE](https://github.com/Dream-High/RMVPE) ([LICENSE](https://github.com/Dream-High/RMVPE/blob/main/LICENSE)); yeniden eğitim: [yxlllc/RMVPE](https://github.com/yxlllc/RMVPE) | Dream-High: Apache-2.0. yxlllc: **LICENSE dosyası yok** | Resmî depoda ağırlık yok. Yaygın ağırlık `rmvpe.pt` (lj1995/VoiceConversionWebUI, HF) için "MIT" etiketi yalnız arama özetinde görüldü. yxlllc sürümünde lisans beyanı yok | **belirsiz** | Parametre: doğrulanamadı (FCPE makalesi 90,42 M diyor, arama özeti). `rmvpe.pt` ≈ **181 MB** (ayna sayfası, arama özeti) | yxlllc README dışa aktarımı anlatır (PyTorch ≥2.1, sabit `hop_length`). RVC'de `rmvpe.onnx` var (arama özeti) | **13,6×**; Vocadito (solo şarkı) F1 **0,862**, en yüksek | yxlllc: MIR-1K + PTDB + M4Singer vokoder sentezi ([sürüm notu](https://github.com/yxlllc/RMVPE/releases)). M4Singer **CC BY-NC-SA 4.0** ([lisans](https://github.com/M4Singer/M4Singer/blob/master/dataset_license.md)) | Eşlikli müzikte vokal perdesi için tasarlandı (Interspeech 2023). Tek perde, nota bölütleme yok. Boyut cihaz için büyük. |
| **FCPE** (torchfcpe) | [CNChTu/FCPE](https://github.com/CNChTu/FCPE), [LICENSE](https://github.com/CNChTu/FCPE/blob/main/LICENSE) | MIT | Depodaki `torchfcpe/assets/fcpe_c_v001.pt` MIT kapsamında. Makaledeki "DDSP-200K" HF'de, lisansı doğrulanamadı | **evet** (depodaki ağırlık) | 10,64 M (arama özeti); `fcpe_c_v001.pt` = **43,4 MB** | Hazır ONNX yok. Resmî dışa aktarım betiği bulunamadı | **27,8×**; F1 0,728; Vocadito 0,786 | Doğrulanamadı (README "deney ayrıntıları sonra" diyor) | Perde verir, "MIDI" çıkarımı nicemleme (sinir ağı değil). |
| **CREPE** full | [marl/crepe](https://github.com/marl/crepe) ([LICENSE](https://github.com/marl/crepe/blob/master/LICENSE)); PyTorch: [maxrmorrison/torchcrepe](https://github.com/maxrmorrison/torchcrepe) | MIT / MIT | Ağırlıklar depolarda, MIT | **evet** | ~22 M (dosyadan çıkarım); `full.pth` = **89,0 MB** | Hazır yok. torch → ONNX düz CNN (betik bulunamadı) | **0,4×** (gerçek zamandan yavaş) | MIR-1K, Bach10, RWC-Synth, MedleyDB, MDB-stem-synth, NSynth (README) | Doğruluğu SwiftF0, RMVPE ve FCPE'nin gerisinde. Cihazda pahalı. |
| **CREPE** tiny | aynı | MIT | MIT | **evet** | `tiny.pth` = **1,96 MB** | aynı | ayrı ölçüm doğrulanamadı | aynı | Hız/doğruluk ödünleşimi ölçülmeli. |
| **SwiftF0** | [lars76/swift-f0](https://github.com/lars76/swift-f0), [LICENSE](https://github.com/lars76/swift-f0/blob/main/LICENSE); eğitim: [swift-f0-training](https://github.com/lars76/swift-f0-training) | MIT | Paketle gelen `model.onnx` MIT | **evet** (veri riski notuyla) | **14 386** parametre (README); `model.onnx` = **0,135 MB** | **Hazır** (paket yalnız onnxruntime kullanır; tarayıcı demosu ORT Web) | **179,6×**; F1 **0,781** (en yüksek, RMVPE ile istatistiksel olarak ayrışmıyor); Vocadito 0,847 | Eğitim veri kümesi HF'de **CC BY-NC-SA 4.0** (training README). Bileşenler: MDB-stem-synth, NSynth, PTDB-TUG, MOCHA-TIMIT, CMU Arctic + gürültü/müzik/oda havuzu | Tek sesli. Aralık 46,9–2093,8 Hz. Akışta 176 ms ileri bakış. Nota bölütleme yok. |
| **PESTO** | [SonyCSLParis/pesto](https://github.com/SonyCSLParis/pesto), [LICENSE.md](https://github.com/SonyCSLParis/pesto/blob/master/LICENSE.md) | **LGPL-3.0** | Depoda `pesto/weights/mir-1k_g7.ckpt` (LGPL kapsamında) | **evet** (LGPLv3 → AGPLv3) | README: "CREPE'nin ~800'de biri" (kesin sayı doğrulanamadı); ckpt = **0,53 MB** | **Dışa aktarım betiği var**: `python -m realtime.export_onnx`; durumsuz, önbellek girişli | **20,0×**; F1 0,680; Vocadito 0,759. README: ONNX çağrısı ~0,7 ms | MIR-1K (README: "tek model MIR-1K ile") | Öz-denetimli. Akış modu var. |
| **MT3** | [magenta/mt3](https://github.com/magenta/mt3), [LICENSE](https://github.com/magenta/mt3/blob/main/LICENSE) | Apache-2.0 | `gs://mt3/checkpoints` için ayrı lisans beyanı bulunamadı | **belirsiz** | T5 tabanlı. Kontrol noktası boyutu doğrulanamadı | Yok (T5X/JAX). Çevirme zor, betik bulunamadı | Doğrulanamadı | Çok veri kümeli (MAESTRO NC dahil; ayrıntı doğrulanamadı) | Çok enstrümanlı. Cihaz için ağır. Hazırlayan tarafında bile JAX bağımlılığı var. |
| **YourMT3 / YourMT3+** | [mimbres/YourMT3](https://github.com/mimbres/YourMT3), [LICENSE](https://github.com/mimbres/YourMT3/blob/main/LICENSE) | **GPL-3.0** | Ağırlıklar HF'de, lisans doğrulanamadı | **belirsiz** (kod uyumlu) | Doğrulanamadı | Yok | Doğrulanamadı | Arama özeti: CMedia (şarkı), Slakh, SMT-Bass ve diğerleri. Çapraz stem artırımıyla şarkı | Ağır transformer. Yalnız hazırlayan tarafı ve yalnız referans olarak düşünülebilir. |
| **Onsets and Frames** | [magenta/magenta … onsets_frames_transcription](https://github.com/magenta/magenta/tree/main/magenta/models/onsets_frames_transcription) ([LICENSE](https://github.com/magenta/magenta/blob/main/LICENSE)); ByteDance türevi: [bytedance/piano_transcription](https://github.com/bytedance/piano_transcription) | Apache-2.0. ByteDance: README "Apache 2.0", LICENSE dosyası ham adresten okunamadı | Kontrol noktası lisansı ayrıca yazılmamış. Veri MAESTRO **CC BY-NC-SA 4.0** | **belirsiz** | Doğrulanamadı | Yok | Doğrulanamadı | Piyano (MAESTRO) | Koro sesi için uygun değil. Yalnız mimari fikir (onset+frame başlıkları). |
| **ROSVOT** | [RickyL-2000/ROSVOT](https://github.com/RickyL-2000/ROSVOT), [LICENSE](https://github.com/RickyL-2000/ROSVOT/blob/main/LICENSE) | MIT | Ağırlık Google Drive'da, lisans beyanı yok. **Yalnız M4Singer ile eğitildi** (README); M4Singer CC BY-NC-SA 4.0 | **belirsiz** (eğilim hayır) | Doğrulanamadı | Yok | Doğrulanamadı | M4Singer (Çince şarkı) + MUSAN gürültü | Gürültüye dayanıklı şarkı nota transkripsiyonu (ACL 2024). Kendi verimizle yeniden eğitilebilir (kod MIT). |
| **SOME** | [openvpi/SOME](https://github.com/openvpi/SOME), [LICENSE](https://github.com/openvpi/SOME/blob/main/LICENSE) | MIT | Sürüm sayfası: **model dosyaları CC BY-NC-SA 4.0** ([releases](https://github.com/openvpi/SOME/releases)) | **hayır** (ağırlık) | Doğrulanamadı | Yok | README: i5-12400'de **9×** | Doğrulanamadı | Şarkı sesinden MIDI. Kod MIT olduğu için kendi verimizle eğitilebilir. |
| **VOCANO** | [B05901022/VOCANO](https://github.com/B05901022/VOCANO), [LICENSE](https://github.com/B05901022/VOCANO/blob/main/LICENSE) | MIT | Ağırlık lisansı ayrıca yazılmamış | **belirsiz** | Doğrulanamadı | Yok | Doğrulanamadı | Yarı denetimli. Not bölütleme tek sesli veriyle | Perde (Patch-CNN) + not bölütleme (PyramidNet-110). Çok sesli kayıtta ön ayırma gerekir (README). |
| **MusicYOLO** | [itec-hust/MusicYOLO](https://github.com/itec-hust/MusicYOLO), [LICENSE](https://github.com/itec-hust/MusicYOLO/blob/main/LICENSE) | Apache-2.0 | Doğrulanamadı | **belirsiz** | Doğrulanamadı | YOLOX tabanlı (YOLOX'un ONNX yolu var; bu depo için doğrulanamadı) | Doğrulanamadı | ISMIR2014, MIR-ST500, SSVD (README) | Spektrogramda nesne algılama ile nota. |
| **Çok sesli vokal F0 (Cuesta vd.)** | [helenacuesta/multif0-estimation-polyvocals](https://github.com/helenacuesta/multif0-estimation-polyvocals), [LICENSE](https://github.com/helenacuesta/multif0-estimation-polyvocals/blob/master/LICENSE) | MIT | Eğitilmiş modeller depoda (`models/exp*multif0.pkl`), MIT kapsamında | **evet** (veri riski: veri kümelerinin lisansı doğrulanamadı) | `exp3multif0.pkl` = **15,3 MB** | Yok (Keras/TF 1.x). Keras → ONNX (tf2onnx) olası, denenmedi | Doğrulanamadı | **Vokal topluluk/koro** karışımları (ISMIR 2020). README'de BSQ ve yankılı kopyalar geçiyor | Koroya özgü tek açık ağırlıklı çok-F0 modeli. (B) ve (C) için de girdi. |

**(A) gözlemleri**
- Gürültüye dayanıklılık ([BENCHMARK.md](https://github.com/lars76/pitch-benchmark/blob/main/BENCHMARK.md), pitch F1):
  "Sahne+Oda+Mikrofon" bozulmasında SwiftF0 0,628, RMVPE 0,591, FCPE 0,513, CREPE 0,489, PESTO 0,485, pYIN 0,336.
- Şarkı sesine özel nota bölütleme modellerinin (ROSVOT, SOME, VOCANO) hiçbirinde AGPL'e konabilecek açık lisanslı ağırlık
  doğrulanamadı. Bu nedenle (A) için pratik yol şu: lisansı temiz bir perde modeli + kendi nota bölütlememiz (onset/HMM)
  + Basic Pitch onset'leri. Partisyon hizalaması zaten elimizde.

---

## (B) Çok partili kayıttan parti ayırma

| Model / yöntem | Depo/kaynak | Kod lisansı | Ağırlık lisansı | AGPL uyumu | Parametre / dosya | ONNX | Hız | Eğitim verisi | Not |
|---|---|---|---|---|---|---|---|---|---|
| **Nota bilgili NMF** (Ewert & Müller, ICASSP 2012) | Uygulama: [matangover/score-informed-nmf](https://github.com/matangover/score-informed-nmf), [LICENSE](https://github.com/matangover/score-informed-nmf/blob/master/LICENSE) | MIT | Ağırlık yok (eğitimsiz) | **evet** | Model dosyası yok (0 MB) | Gerekmez (Kotlin/JS'ye taşınır) | Ölçülmedi. Yinelemeli NMF, hazırlayan tarafında yeter | Yok | Gover & Depalle (ISMIR 2020, [poster](https://program.ismir2020.net/poster_2-09.html), arama özeti): sentetikle eğitilen Wave-U-Net gerçek kayda genelleşmedi, **nota bilgili NMF gerçekte daha iyi**. Nota bilgisi en çok iç partilerde (A/T) işe yaradı. |
| **Nota bilgili Wave-U-Net** (Gover & Depalle 2020) | Sentez araçları: [matangover/synthesize-chorales](https://github.com/matangover/synthesize-chorales) ([LICENSE](https://github.com/matangover/synthesize-chorales/blob/master/LICENSE)) | MIT (sentez aracı) | Modelin kodu/ağırlığı bulunamadı | **belirsiz** | — | — | — | Sentetik Bach koralleri | Sentetik SATB külliyatımız için veri üretme yöntemi olarak yararlı. |
| **Denetimsiz parametrik ayırma (umss)**, Schulze-Forster vd. | [schufo/umss](https://github.com/schufo/umss), [LICENSE](https://github.com/schufo/umss/blob/main/LICENSE) | **Apache-2.0** (LICENSE dosyası). README sonu "All rights reserved" diyor; çelişki not edildi | Hazır ağırlık yayınlanmamış (README yalnız eğitim/değerlendirme) | **evet** (kod); ağırlığı biz eğitiriz | Doğrulanamadı | Yok | Doğrulanamadı | CSD (Choral Singing Dataset) ve BC/BQ (README'deki değerlendirme komutu: `--test-set 'CSD'`, örnek etiket `satb_bcbq_mf0`) | F0 bilgisiyle DDSP kaynak modeli. SATB karışımlarında çalışır. Bizdeki notadan F0 verilebilir. |
| **Petermann vd., F0 koşullu U-Net** (ISMIR 2020) | Makale [arXiv:2008.07645](https://arxiv.org/abs/2008.07645) (arama özeti) | Kod deposu bulunamadı | — | **belirsiz** | — | — | — | Koro veri kümeleri | Her parti grubunun F0 eğrisiyle koşullanır. Açık kod doğrulanamadı. |
| **Chandna vd. 2022, koro ayırma/analiz çerçevesi** | [Frontiers DOI 10.3389/frsip.2022.808594](https://www.frontiersin.org/articles/10.3389/frsip.2022.808594) (açılamadı, arama özeti) | Kod doğrulanamadı | — | **belirsiz** | — | — | — | Açık koro veri kümeleri | Konuşma ve müzik ayırma modellerini koroya uyarlar. |
| **Demucs / HTDemucs** | [facebookresearch/demucs](https://github.com/facebookresearch/demucs), [LICENSE](https://github.com/facebookresearch/demucs/blob/main/LICENSE) | MIT | Ağırlıklar için ayrı lisans beyanı yok (README: "MIT"). Eğitim MUSDB HQ + 800 iç şarkı | **belirsiz** (eğilim evet) | Resmî parametre sayısı doğrulanamadı. Topluluk ONNX'leri fp32 **~174–316 MB** bildiriyor (HF, arama özeti) | Resmî yok. Topluluk `demucs-onnx` (PyPI) STFT yamasıyla dışa aktarıyor (arama özeti) | Topluluk: M4 Pro CPU'da RTF ~0,20 (arama özeti) | MUSDB18-HQ + 800 şarkı | **Partileri birbirinden ayırmaz.** Yalnız vokal ↔ eşlik ayrımı yapar. Piyano eşlikli kayıtta ön adım olabilir. Cihaz için çok büyük. |
| **Open-Unmix** `umxhq` / `umx` | [sigsep/open-unmix-pytorch](https://github.com/sigsep/open-unmix-pytorch), [LICENSE](https://github.com/sigsep/open-unmix-pytorch/blob/master/LICENSE) | MIT | `umxhq`, `umx`: Zenodo (lisans alanı doğrulanamadı) | **belirsiz** | Doğrulanamadı | Resmî yok | Doğrulanamadı | MUSDB18(-HQ) | Vokal/davul/bas/diğer. Parti ayırmaz. |
| **Open-Unmix** `umxl` | aynı | MIT | README: **"weights are only licensed for non-commercial use (CC BY-NC-SA 4.0)"** | **hayır** | — | — | — | Özel stem veri kümesi | Kullanılamaz. |
| **BS-RoFormer / MSST** | [lucidrains/BS-RoFormer](https://github.com/lucidrains/BS-RoFormer), [ZFTurbo/Music-Source-Separation-Training](https://github.com/ZFTurbo/Music-Source-Separation-Training) | MIT / MIT | Ağırlık başına değişiyor, tek tek doğrulanamadı | **belirsiz** | Doğrulanamadı | Doğrulanamadı | Doğrulanamadı | Çoğunlukla MUSDB + özel | Koro partisi ayırma ağırlığı bulunamadı. |
| **Cuesta çok-F0 + nota → harmonik maske** (yöntem) | [multif0-estimation-polyvocals](https://github.com/helenacuesta/multif0-estimation-polyvocals) (yukarıda) | MIT | MIT (depoda) | **evet** | 15,3 MB | Yok (çevrilebilir) | Doğrulanamadı | Vokal topluluk | Notadaki her parti için F0'ı kayıttan bulup harmonik ikili/yumuşak maske kurmak. NMF'ye başlangıç değeri de olabilir. |

**Veri kümeleri (yalnız eğitim/değerlendirme için)**
- **Dagstuhl ChoirSet:** Zenodo [4608395](https://zenodo.org/record/4608395). Lisans: mirdata yükleyicisi ve dergi makalesi
  **CC BY 4.0** diyor (arama özeti). Zenodo kaydındaki lisans alanı doğrulanamadı.
- **Choral Singing Dataset (CSD):** Zenodo [1286485](https://zenodo.org/record/1286485). Lisans **doğrulanamadı**.
- **M4Singer:** CC BY-NC-SA 4.0 ([lisans](https://github.com/M4Singer/M4Singer/blob/master/dataset_license.md)). AGPL uygulamaya girecek ağırlıkların eğitiminde kullanılmamalı.

---

## (C) Parti tanıma

(C) ayrı bir model gerektirmiyor, üç kanıtın birleşimi. (1) E2'nin harmonik farkındalıklı yöntemi (`PartiVarligi`,
[GERCEK-TEST-SONUCLARI](../GERCEK-TEST-SONUCLARI.md)): partiye özgü notalar, harmonik eleme (×2..×6, ×8; kendi onset'i yok,
zarf alçak sesi izliyor), parti başına bulunma oranı, onset/enerji payı. (2) Nota bilgili varlık ölçüsü: hizalanmış partisyondaki
her partinin notaları için, kayıtta o perdede ve o zaman aralığında, harmoniği olmayan enerji var mı. Basic Pitch ve Cuesta
çok-F0 çıktılarıyla iki ayrı varlık skoru alınabilir. (3) (B)'nin maskelerinden parti enerjisi: nota bilgili NMF'nin her parti
için ayırdığı bileşenlerin enerji payı. Partisi olmayan bir sesin NMF bileşeni düşük enerjide kalmalı. Üç skor, dev kümesinde
eşik ya da küçük bir lojistik birleştiriciyle karara bağlanır (model dosyası yok, lisans sorunu yok). Ek APK maliyeti: Cuesta
modeli kullanılırsa ~15 MB, kullanılmazsa 0.

---

## Öneri: faktöriyel deneye girecek adaylar (lisans önce)

**(A) Tek parti → nota/perde (en fazla 3):**
1. **Basic Pitch (mevcut)**: Apache-2.0, 0,23 MB, taban çizgisi. Onset ve nota olayı verir.
2. **SwiftF0 + kendi nota bölütlememiz**: MIT, 0,135 MB, hazır ONNX. Gürültülü benchmark'ta en yüksek F1, 180× hız.
   Veri kümesi NC (veri riski notu). Onset'ler Basic Pitch'ten ya da enerji/perde değişiminden alınır.
3. **FCPE (`fcpe_c_v001.pt`)**: MIT, 43 MB. Gürültülü koşulda RMVPE'ye yakın, ondan 4 kat küçük. ONNX dışa aktarımı bizim
   yapmamız gerekiyor (risk). Alternatif yedek: **PESTO** (LGPL, 0,5 MB, resmî ONNX betiği).
- Dışarıda kalanlar: RMVPE (ağırlık lisansı belirsiz, 181 MB; yalnız çevrimdışı "altın referans" olarak ölçüme girebilir, APK'ye
  girmez), SOME ve umxl (NC, hayır), ROSVOT (M4Singer NC), MT3/YourMT3 (boyut + belirsiz ağırlık).

**(B) Çok partili → parti ayırma (en fazla 3):**
1. **Nota bilgili NMF** (Ewert & Müller; matangover MIT): ağırlık yok, lisans temiz. Koroda gerçek kayıtta en iyi bildirilen yöntem.
2. **Nota + kayıttan F0 ile harmonik maske**, NMF başlangıcı olarak da: F0 kaynağı SwiftF0 (parti başına, NMF sonrası) ya da
   Cuesta çok-F0 (MIT, 15 MB).
3. **umss** (Apache-2.0 kod): hazır ağırlık yok. Dagstuhl ChoirSet (CC BY 4.0) + telifsiz sentetik SATB külliyatıyla kendimiz
   eğitiriz. Eğitim maliyeti yüksek, sonuç belirsiz, bu yüzden üçüncü sırada.
- Demucs/HTDemucs yalnız eşlikli kayıtta "vokal ↔ eşlik" ön adımı olarak, hazırlayan tarafında ve ağırlık lisansı netleşirse.
  Partileri ayırmadığı için M-X4.3'e doğrudan katkısı yok.

**(C) Parti tanıma:** E2 `PartiVarligi` + nota bilgili varlık skoru + NMF parti enerjisi birleşimi. Model yok. Cuesta çok-F0 isteğe bağlı 4. kanıt.

**Doğrulanamayan kritik noktalar:** RMVPE ağırlık lisansı. FCPE parametre sayısı ve ONNX'e çevrilebilirliği. Basic Pitch
parametre sayısı. Demucs ağırlık lisansı ve boyutu. CSD lisansı. Petermann/Chandna kodlarının varlığı.
