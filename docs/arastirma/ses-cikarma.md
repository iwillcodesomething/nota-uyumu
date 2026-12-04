# Sesten çıkarma: aday model araştırması (EK3 X4.1)

Tarih: 03.12.2026 (ilk sürüm: kaynak taraması), güncelleme 03.12.2026 gece (bu makinede ölçüm, öneriler, deney tasarımı,
(A) prototip duman ölçümü). Kapsam: (A) tek parti kaydından nota/perde, (B) çok partili kayıttan parti ayırma,
(C) parti tanıma. Koşullar: uygulama AGPL-3.0, ağ çağrısı yok (R-1), modeller APK içinde (K-037), hazırlayan tarafında
ağır iş olarak (X4.2, K-044). Mevcut modeller: Basic Pitch `nmp.onnx` 230 444 bayt (ONNX Runtime), SwiftF0 saf Kotlin
(K-041, ~145 KB), homr kodlayıcı/çözücü ~53 MB + ~47 MB.

## Özet (03.12.2026 gece)

- **(A) en güçlü aday: SwiftF0 (zaten çekirdekte) + yeni perde-izi bölütleyicisi.** Duman ölçümünde (dev, 10 parça,
  511 nota, 49 085 kare, `scripts/x4_nota_olc.py`) nota F1 %80,6 → %86,2 (Basic Pitch zinciri → SwiftF0 + bölütleyici,
  Basic Pitch'siz), RPA %56,3 → %95,6. FCPE aynı bölütleyiciyle F1 %87,4, RPA %93,7, ama +43 MB ve torch/ORT gerektirir.
  Bölütleyici ayarları aynı 10 parçada seçildi (örneklem içi); tam ölçüm dışarıda tutulan 83 parçada kuyruğa bırakıldı.
  Hedef M-X4.1 ≥ %98 ve M-X4.2 ≥ %98 **tutmuyor**. Kalan hatanın neredeyse hepsi zaman: perde yanlış nota 0/511;
  kaçırılanlar geç başlangıç (> 50 ms, 33) ve birleşen tekrarlı nota (45). Darboğaz perde değil, **nota başlangıcı**.
- **(B) önerilen yol: mevcut `NmfAyirma`'yı (nota bilgili NMF) yumuşak maske + yeniden sentezle genişletmek.** Ağırlık
  yok, lisans temiz, APK +0. Tutmazsa ikinci yol: kendi sentetik SATB külliyatımızla eğitilecek, nota koşullu küçük maske
  ağı. Demucs/HTDemucs partileri ayırmaz, M-X4.3'e katkısı yok.
- **(C) önerilen yol:** E2 `PartiVarligi` + nota bilgili varlık + NMF parti enerjisi, dev kümesinde lojistik birleştirici.
  Model yok.
- Elenenler (bu makinede ölçümle): CREPE full (4 dk ses tek iş parçacığında ~19 dk CPU), CREPE tiny ve PESTO (bu
  külliyatta RPA %57 / %47, nota F1 %33 / %39). Ölçülmeden elenenler lisans nedeniyle: RMVPE (ağırlık lisansı belirsiz,
  indirilmedi), SOME, umxl (NC), ROSVOT (M4Singer NC), MT3/YourMT3 (ağırlık lisansı belirsiz, JAX/T5, cihaz için ağır).

## Bu makinede ölçüm: süre, bellek, ONNX (X4.1)

Betik: `scripts/x4_aday_sure.py`; sonuç: `docs/olcumler/x4-aday-sure.json`. Ses: dev kümesindeki sıralı `temiz.wav`'lar uç
uca, **240 sn** (telifsiz sentetik), 16 kHz. Her aday ayrı süreçte, **tek iş parçacığı** (ORT intra/inter 1, torch 1,
OMP/MKL 1). Makine: Intel Xeon 2,30 GHz, 4 sanal çekirdek. **Ölçüm sırasında makinede başka işler vardı** (load average
4–15): CPU süresi (process_time) duvar süresinden az etkilenir, yine de sayılar üst sınır gibi okunmalı. Bellek: sürecin
tepe RSS'i (VmHWM); torch adaylarında torch'un kendi ~608 MB'ı dahil, "artış" sütunu ondan sonrası (4 dk ses dizileri dahil).

**S25+ tahmini:** cihazda ölçülmedi. `docs/PERFORMANS.md`'deki mevcut varsayım "telefonda 3–6 kat yavaş" kullanıldı:
tahmin = ölçülen CPU × 3 (iyimser) … × 6 (kötümser). Varsayım: S25+ ağır işi tek çekirdekte koşar; çok çekirdek
kullanılırsa daha kısa. M-X4.8 hedefi: 4 dk eser ≤ 3 dk (180 sn) arka planda.

| Aday | Kod / ağırlık lisansı | AGPL | Parametre | Dosya (fp32) | CPU 4 dk (sn) | RTF | Tepe / artış (MB) | S25+ tahmini (sn) | ONNX dışa aktarım (bu makinede) | Saf Kotlin aktarım (K-041 deseni) | Şarkı verisiyle eğitim |
|---|---|---|---|---|---|---|---|---|---|---|---|
| **Basic Pitch** (mevcut, ORT) | Apache-2.0 / Apache-2.0 | evet | doğrulanamadı | 0,23 MB | **4,4** | 0,018 | 260 / 214 | 13–27 | hazır (`nmp.onnx`) | orta (CQT + küçük Conv2d); gerek yok, ORT zaten APK'da | evet (iKala, MedleyDB vokal) |
| **SwiftF0** (ORT; çekirdekte saf Kotlin) | MIT / MIT | evet (veri NC notu) | 14 386 | 0,135 MB | **3,5** (ilk koşu 2,3) | 0,014 | 284 / 238 | ORT 10–21; saf Kotlin (JVM RTF 0,058, K-041) 4 dk ≈ 14 sn → 42–84 | hazır | **yapıldı** (K-041) | kısmen (MDB-stem-synth vokal; koro yok) |
| **FCPE** (`fcpe_c_v001.pt`, torch) | MIT / MIT (pip `torchfcpe` 0.0.4) | evet | **10 832 592** | 43,4 MB | **9,3** | 0,039 | 1 233 / 625 | 28–56 (ORT Android'de benzer varsayıldı) | **başarılı**: ağ (mel girişli) 43,3 MB, en büyük fark 1,8e-7; op: Conv, LayerNorm, InstanceNorm, MatMul, Sigmoid, LeakyRelu… (13 tür). Mel ön işlemesi ağın dışında | orta-zor: 13 op + mel; saf Kotlin hızı SwiftF0'daki gibi ORT'nin ~13 katı yavaşsa 4 dk ≈ 2 dk masaüstü → S25+ 6–12 dk: **M-X4.8'i aşar**, bu yüzden ORT ile | doğrulanamadı |
| **CREPE tiny** (torchcrepe 0.0.24) | MIT / MIT | evet | 486 552 | 1,96 MB | **59,3** | 0,25 | 902 / 293 | 178–356 | başarılı (1,96 MB, fark 1,8e-7; Conv/BN/MaxPool/Gemm) | kolay ama yavaş (1024 örnek/10 ms çerçeve) | evet (MIR-1K, MDB-stem-synth) |
| **CREPE full** | MIT / MIT | evet | 22 239 976 | 89,0 MB | **1 143** (30 sn'den ölçekli) | 4,8 | 1 544 / 935 | 3 400–6 900 | başarılı (89 MB) | anlamsız (çok yavaş) | evet |
| **PESTO** (`mir-1k_g7`, pip `pesto-pitch` 2.0.1) | LGPL-3.0 / LGPL-3.0 | evet | 130 574 | 0,53 MB | **30,1** | 0,13 | 4 375 / 3 767 (bütün ses tek CQT; `num_chunks` ile düşer) | 90–180 | torch.onnx.export **başarısız** (izleyici "state_dict changed"); depodaki `realtime.export_onnx` denenmedi | orta (CQT + küçük ağ) | evet (MIR-1K) |
| RMVPE | Apache-2.0 (resmî kod) / **belirsiz** | belirsiz | ~90 M (arama özeti) | ~181 MB | ölçülmedi (indirilmedi) | — | — | — | — | — | evet (M4Singer NC dahil) |
| MT3 / YourMT3 | Apache-2.0 / GPL-3.0; ağırlık belirsiz | belirsiz | T5 boyutu | — | ölçülmedi | — | — | — | yok (JAX/T5X) | çok zor | kısmen |
| Onsets and Frames | Apache-2.0; ağırlık MAESTRO NC | belirsiz | — | — | ölçülmedi | — | — | — | yok | — | hayır (piyano) |

Sürelere bölütleyici eklenir: 4 dk için zarf 0,1 sn + Viterbi bölütleme 0,4 sn (Python, bu makinede; `x4_ortak.perdeden_notalar`).
Paketler ve ağırlıklar yalnız scratch'teki sanal ortama kuruldu (PyPI; `download.pytorch.org` ağ kuralıyla kapalıydı),
depoya ve `testdata-ozel`'e hiçbir model eklenmedi.

## (A) prototip duman ölçümü (Basic Pitch zinciri → aday)

Betik: `scripts/x4_nota_olc.py --n 10 --kaynaklar swiftf0,fcpe,crepe_tiny,pesto`; sonuç `docs/olcumler/x4-a-duman.json`.
Küme: `testdata-ozel/kulliyat/dev`, KulliyatVeri düzeni, eşit aralıklı **10 parça** (7 Bach, 3 prosedürel; partiler:
Bas 6, Soprano 2, Alto 2), **552,9 sn** ses, **511 nota**, **49 085 sesli kare** (10 ms). Kayıt: `ses/temiz.wav`
(tek parti, oda yankısı RT60 ve gürültü SNR etikette).

**Doğru cevap.** Nota: `etiket.json` (bas, son, midi; temizde hata yok, merkez = doğal + kayma). Perde (RPA): etiketteki
zamanlar 4 basamağa yuvarlı olduğundan sentezin rastgele sayı akışı etiketten kurulamıyor (vibrato fazı kayıyor); bu
yüzden parça `kulliyat_uret`'teki gibi yeniden kurulur ve sentezdeki perde izinin **aynısı** alınır
(`x4_ortak.sentez_perde_izi`; yeniden üretilen nota listesi etiketle birebir aynı değilse o parça RPA'da atlanır;
10/10 parçada aynıydı).

**Ölçütler.** M-X4.1: birebir eşleme, başlangıç ±50 ms ve perde |100·midi − gerçek merkez| ≤ 50 c (mir_eval
"onset-only" ile aynı ölçüt), F1 ana sayı; kesinlik ve duyarlık ayrıca. Değerlendirilemeyen: hiçbir tahminle zamanda
örtüşmeyen ref notası oranı (yöntem orada çıktı vermedi; bu notalar yine kaçırma sayılır). M-X4.2: RPA ±50 c, ref sesli
karelerde, tahminin sessiz dediği kare yanlış sayılır; değerlendirilemeyen = o karelerin oranı. "Ham" sütunu sesli/sessiz
kararını yok sayar (yalnız perde kalitesi).

**Taban çizgisi:** uygulamadaki tek parti zinciri, Basic Pitch → `BasicPitch.notes(36..84)` → `VoiceSplitter.monophonic`
(`x4_ortak`'ta birebir Python aktarımı; `scripts/test_x4_ortak.py` Kotlin `TranscribeLogicTest` beklentilerini sınar).
RPA için Basic Pitch kontur çıktısı (3 kutu/yarım ses, tepe çevresi ağırlıklı ortalama, güven ≥ 0,3).

**Aday bölütleyici** (`x4_ortak.perdeden_notalar`): perde izi (güven ≥ 0,5) → 80 ms hareketli ortalama → Viterbi
(sessiz + 36..84, değişim cezası) → aynı perdeli koşular arasındaki < 150 ms boşluk köprülenir → tekrarlanan nota
zarf çukurunda (ve istenirse Basic Pitch onset'inde) bölünür → bütün sınırlar 40 ms öne alınır. "Yalın" = Basic Pitch'siz
(yalnız perde + zarf).

| Yöntem (n = 10 parça) | M-X4.1 F1 | Kesinlik | Duyarlık | Değ. yok (nota) | M-X4.2 RPA | RPA ham | Değ. yok (kare) | Kaçırma sınıfları (perde / geç / birleşik / yok) |
|---|---|---|---|---|---|---|---|---|
| **Önce:** Basic Pitch zinciri (mevcut) | %80,55 | %75,21 | %86,69 | %1,96 | %56,30 | %73,56 | %31,84 | 0 / 21 / 36 / 11 |
| **Sonra:** SwiftF0 + bölütleyici, yalın | **%86,23** | %87,98 | %84,54 | %0,20 | **%95,56** | %96,45 | %1,34 | 0 / 33 / 45 / 1 |
| SwiftF0 + bölütleyici + BP onset | %84,48 | %81,34 | %87,87 | %0,20 | %95,56 | %96,45 | %1,34 | 0 / 31 / 30 / 1 |
| FCPE + bölütleyici, yalın | %87,37 | %91,08 | %83,95 | %1,96 | %93,74 | %93,74 | %3,47 | 0 / 15 / 52 / 15 |
| FCPE + bölütleyici + BP onset | %85,63 | %83,86 | %87,48 | %1,96 | %93,74 | %93,74 | %3,47 | 0 / 15 / 34 / 15 |
| CREPE tiny + bölütleyici, yalın | %33,66 | %29,10 | %39,92 | %6,26 | %57,24 | %59,17 | %7,38 | 95 / 88 / 18 / 105 |
| PESTO + bölütleyici, yalın | %39,09 | %39,64 | %38,55 | %17,81 | %46,74 | %68,41 | %25,58 | 50 / 94 / 17 / 153 |

Kaçırma sınıfları tanı içindir (`x4_ortak.hata_siniflari`, n = 511 ref nota): "perde" başlangıç tutuyor perde yanlış,
"geç" aynı perdeli tahmin var ama başlangıcı > 50 ms geç, "birleşik" tekrarlanan nota bir öncekiyle birleşmiş, "yok"
hiçbir şey. Gözlemler:

1. Değerlendirilemeyen oranı düşerek geldi (nota %1,96 → %0,20, kare %31,84 → %1,34); iyileşme bu oranı yükselterek
   gelmedi.
2. SwiftF0 ve FCPE'de perde yanlışı 0. Kalan hata nota başlangıcı (geç) ve tekrarlı notanın bölünememesi. Parça başı RPA
   %82–99 (en düşük pro-02212 Bas 1). bach-bwv1.6'da bir notada izin vibrato tepelerini yankı yüzünden basık gösterdiği
   görüldü (tek örnek, sayılmadı).
3. Basic Pitch onset'i eklemek kesinliği düşürüyor (vibratoda onset tepeleri): yalın daha iyi; Basic Pitch bu zincirde gereksiz.
4. CREPE tiny'de oktav hatası çok (oktavsız RPA %72,7), PESTO'da güven ölçeği sesli/sessiz için uygun değil (ham %68,4).
   İkisi için de ayar denenmedi (varsayılan çözücü/eşik; `weighted_argmax`, güven ≥ 0,5): adil olmayabilir, ama süre ve
   boyutta da SwiftF0'ın gerisindeler.
5. Örneklem içi uyarısı: bölütleyici ayarları (80 ms, değişim cezası 12, bölme eşiği 1,5, −40 ms) bu 10 parçada küçük ızgarayla
   seçildi. Denenip seçilmeyenler fonksiyonun açıklamasında. Tam ölçüm aşağıdaki kuyruk komutuyla dışarıda tutulan 83 parçada.
6. Duman kümesinde Bas ağırlıklı (6/10); parti başına sayılar tam ölçümde.

## (A) öğrenilmiş nota başı dedektörü (X4, 03.12.2026 gece)

Betikler: `scripts/x4_nota_basi.py` (önbellek, eğitim, eşik araması, hızlı değerlendirme), `x4_ortak.nb_*` (özellikler,
model, bölütleyiciye uygulama), `x4_nota_olc.py` yeni satır `swiftf0_yalin_nb`. Model `scripts/x4_nota_basi_model.json`
(65 KB JSON): girdi 19 kare özelliği × ±8 kare (±80 ms) = 323, 16 gizli birim (ReLU), sigmoid; 5 201 parametre, numpy.
Dış ağırlık yok, ağ çağrısı yok.

**Özellikler** (10 ms kare, yalnız 16 kHz ses + SwiftF0): 20 ms RMS zarfı (dB, parça içi göreli), 1/3 karelik artışı,
zarf çukuru, 2,5–8 kHz / 0,1–2,5 kHz oranı (ünsüz), spektral akı (toplam ve 4 bant), SwiftF0 güveni ve değişimi,
perde sıçraması (±1, ±3, ±6 kare), sesli bayrağı, gürültü tabanına göre düzey, vibrato şiddeti (önceki/sonraki 150 ms;
gerçek nota başından sonra vibrato 150–350 ms gecikir, vibrato başlangıcı sahte baş veriyordu).
**Uygulama** (`nb_uygula`, yalın bölütleyicinin çıktısına): her notanın başı en yakın olasılık tepesine (≥ 0,7,
[−500, +80] ms penceresi) yaslanır; nota içinde ≥ 0,93 tepe varsa orada bölünür (aynı perdeli tekrar).

**Ölçüm disiplini.** dev'in `temiz.wav`'lı 93 parçası adla sıralandı; sıra indeksi çift = EĞİTİM yarısı (47), tek =
ÖLÇÜM yarısı (46). Hızlı deneme sınırı nedeniyle eğitimde çift yarıdan eşit aralıklı **20 parça** kullanıldı (duman
kümesinin çift yarıdaki 6 parçası bunların içinde). Model ve eşik seçimi bu 20 parçada 2 katlı iç doğrulamayla
(10 parçada eğit, öbür 10'da eşik seç ve ölç; iki katta ortak en iyi ayar); son model 20 parçanın hepsiyle eğitildi.
Ölçüm yarısından eşit aralıklı 20 parça (duman parçası **yok**) yalnız bir kez değerlendirildi. Test kümesine dokunulmadı.

| Küme | Yöntem | M-X4.1 F1 | Kesinlik | Duyarlık | Değ. yok (nota) | Kaçırma (perde / geç / birleşik / yok) |
|---|---|---|---|---|---|---|
| EĞİTİM yarısı, 20 parça, iç doğrulama (kat dışı) | önce: SwiftF0 + yalın bölütleyici | %82,76 | %85,06 | %80,58 | %0,10 | 3 / 50 / 132 / 3 |
| ″ | sonra: + nota başı | %96,96 | %96,71 | %97,21 | %0,10 | 1 / 15 / 8 / 3 |
| **ÖLÇÜM yarısı, 20 parça (duman yok)** | önce: SwiftF0 + yalın bölütleyici | %78,13 | %80,10 | %76,26 | %0,23 | 3 / 58 / 144 / 3 |
| ″ | **sonra: + nota başı** | **%95,33** | %93,91 | %96,80 | %0,23 | 3 / 17 / 5 / 3 |
| ÖLÇÜM yarısı, 10 parça (`x4_nota_olc --yari tek --n 10`; 4'ü duman parçası) | Basic Pitch zinciri (uygulama) | %87,83 | %87,47 | %88,19 | %1,83 | 7 / 21 / 20 / 10 |
| ″ | SwiftF0 + yalın bölütleyici | %86,74 | %84,96 | %88,59 | %0,61 | 0 / 27 / 26 / 3 |
| ″ | SwiftF0 + yalın + nota başı | %97,08 | %96,02 | %98,17 | %0,61 | 1 / 4 / 1 / 3 |

Sonuç dosyaları: `docs/olcumler/x4-a-nota-basi-tek20.json`, `docs/olcumler/x4-a-nota-basi-olc-tek10.json`.
M-X4.2 (RPA) değişmez: nota başı perde izine dokunmaz (10 parçada SwiftF0 RPA %96,43, değ. yok kare %1,47; Basic
Pitch RPA %68,70, değ. yok kare %23,69). Değerlendirilemeyen nota oranı önce ve sonra aynı; iyileşme o oranı yükselterek
gelmedi. M-X4.1 hedefi (≥ %98) hızlı denemelerde tutmadı (%95,3 dışarıda tutulan 20 parça).

Model seçiminde denenip seçilmeyenler (EĞİTİM yarısı, iç doğrulama, ortak en iyi ayarda F1): lojistik (gizli 0) %87,40;
MLP 32 gizli %92,64 (16 gizli %93,31; ikisi de ilk 10 özellik, ±60 ms); L2 0,01 %95,92 (L2 1e-4 %96,96). Sürüm 2
özellikleri (bantlı akı, taban, sıçrama ±1/±6; ±80 ms) %93,31 → %94,20; sürüm 3 (vibrato) → %94,95; yaslamayı en yakın
tepeye ve uzun geri pencereye almak → %96,96.

Kalan hatalar (yalnız EĞİTİM yarısında incelendi): düşük SNR'li parçalarda (≈ 10 dB) perde değişimli notanın başı 57–147 ms
geç (tepe < 0,7), uzun notalarda vibrato/yankı kaynaklı sahte bölme, nota geçişlerinde kısa yanlış perdeli parçalar.

### Nota başı 2. tur: hata dökümü ve uygulama sonrası temizlik (X4, 03.12.2026)

**İç doğrulama kümeleri (hepsi EĞİTİM = çift yarı):** (D) depodaki modelin eğitiminde olmayan 27 çift parçadan eşit
aralıklı 20'si (depodaki model); (O) modelin 20 eğitim parçası, 2 katlı kat dışı modellerle (10'da eğit, öbür 10'da
olasılık); ikisinin birleşimi 40 parça (ayar seçimi burada). Kalan 7 çift parça ayrıca bakıldı.

**Hata dökümü (D, önce: depodaki ayar; F1 %95,20, 48 fazla + 23 kaçırma):** fazla tahminlerin en büyük kaynağı
bölütleyicinin zarf çukurundan gelen sahte bölmesi (22; 15'i tek parçada, vibrato titreşimi 150 ms'de bir zarf
çukuru verir; nota başı dedektörü bu sınırlarda p ≈ 0, ama `nb_uygula` yalnız bölüyor, birleştirmiyordu), geç baş (19,
çoğu yaslamanın yakındaki zayıf "perde oturması" tepesini, 70–280 ms önceki p ≈ 1 gerçek baş yerine seçmesi), kısa
geçiş parçaları (9 kısa yanlış perde + 5 atakta oktav/yarım ses hatalı kısa parça). (O)'da en büyük kalan: legato
perde değişiminde SwiftF0 güveni düşer, bölütleyici başı güvensiz boşluğun SONUNA koyar (gerçek baş boşluğun başında,
55–118 ms geç), dedektör p ≈ 0 (düşük SNR: 10–11 dB parçalar).

**Değişiklik** (`nb_uygula` sürüm 2 seçenekleri, varsayılanları kapalı; model JSON'unun `uygula_ayar`'ında açık):
`yasla_secim: "uzaklik"` (p − 0,75 · |Δt|), `birlestir_esik: 0,8` (desteksiz aynı perdeli sınır birleşir),
`kisa_sn: 0,2` / `kisa_esik: 0,7` / `kisa_ileri_esik: 0,9` (kısa geçiş parçası önceki notaya katılır ya da atak
parçası sonraki notanın başı olur), `bosluk_yasla_sn: 0,25` (desteksiz perde değişiminde baş önceki notanın sonuna).
Model ağırlıkları değişmedi.

| Küme | F1 | Kesinlik | Duyarlık | Değ. yok |
|---|---|---|---|---|
| EĞİTİM (D) 20 parça, önce → sonra | %95,20 → %97,66 | %92,92 → %97,00 | %97,59 → %98,32 | %0,10 → %0,10 |
| EĞİTİM (O) 20 parça, kat dışı | %96,29 → %97,42 | %96,00 → %97,42 | %96,59 → %97,42 | %0,21 → %0,21 |
| EĞİTİM (D)+(O) 40 parça (seçim) | %95,74 → %97,54 | %94,44 → %97,21 | %97,09 → %97,87 | %0,16 → %0,16 |
| EĞİTİM kalan 7 parça | %96,85 → %97,44 | %96,13 → %97,29 | %97,58 → %97,58 | %0,60 → %0,60 |
| **ÖLÇÜM (tek) yarısı, 20 parça (duman yok), bir kez** | **%95,33 → %96,49** | %93,91 → %95,73 | %96,80 → %97,26 | %0,23 → %0,23 |

Ablasyon (40 parça, dördünden biri çıkarılınca F1 kaybı): birleştirme
−0,03, kısa parça −0,45, uzaklık −0,57, boşluk yaslaması −0,28 puan. Denenip seçilmeyen: yaslama penceresini önceki
notanın yaslanmış başıyla sınırlamak (40 parçada uzaklıkla %97,26 → %96,1–96,5; D %97,81 → %96,50) — geri alındı.

Kalanlar (40 parça, sonra): aynı perdeli tekrarın kaçırılması (birleşik, 20; dedektör p düşük, model işi), geç baş 9,
yanlış perde 7. Ölçüt notu: parça sesi 75 sn'de kesilir; son 0,3 sn'de başlayan notalar etikette yok, tahminde var
(40 parçada 6 "sessizde" fazla tahmin; düzeltilmedi, ölçüt yapıtı olarak not edildi).

### Nota başı 3. tur: aynı perdeli tekrar için özellikler (X4, 04.12.2026)

**Düzen:** 2. turun D/O iç doğrulaması aynen (hepsi çift yarı): D = depodaki modelin eğitiminde olmayan 20 parça (O'nun 20
parçasıyla eğitilen modelle), O = 20 eğitim parçası (2 katlı kat dışı). Her yapılandırma için üç model (tam O, iki kat)
yeniden eğitildi; `nb_uygula` ayarı 2. turdakiyle aynı (eşik ızgarası bol_esik 0,85–0,96 × birlestir_esik 0,6–0,9 düz,
0,93 / 0,8 kaldı). Tohum farkı büyük (aynı yapılandırma, tohum 0 ↔ 1: taban %97,56 ↔ %97,15), bu yüzden aday
karşılaştırmaları iki tohumla. Önce: depodaki yapılandırma (19 özellik, ±8 kare) yeniden eğitimle %97,56 (2. turda %97,54;
O katlarının yeniden eğitimi ±1 nota).

**Hata dökümü (önce, 40 parça):** kaçan aynı perdeli tekrarların çoğunda önceki notayla boşluk yok ya da negatif (atak
sapması önceki notanın sonundan önce başlatıyor: sentez zarfı iki notanın en büyüğü, çukur 3–5 dB, yankı dolduruyor);
kalan ipuçları ünlü değişimi (formant), vibratonun kesilmesi (yeni notada 150–350 ms gecikir) ve perde izinde kırılma.

**Yeni özellikler (sürüm 4, 8 sütun; `nb_ozellikler`):** tayf şekli değişimi (24 log bant, kare ortalaması çıkarılmış;
önceki/sonraki 3, 6, 12 kare ortalamaları arasında RMS fark; şeklin DCT'sinde 6 kare), önceki/sonraki 200 ms'de eğilimden
arındırılmış perde std'si ve oranı (vibrato kesilmesi), perde ikinci farkı. Bağlam ±12 kare (±120 ms). 27 × 25 = 675
giriş, 16 gizli birim; 10 833 parametre.

| Yapılandırma (D+O 40 parça, eski ölçüt) | Tohum 0 | Tohum 1 | Birleşik (t0 / t1) | Değ. yok |
|---|---|---|---|---|
| **önce:** 19 özellik, ±8 | %97,56 | %97,15 | 19 / 21 | %0,10 / %0,16 |
| 19 özellik, ±12 | %97,41 | %97,14 | 23 / 27 | %0,16 / %0,16 |
| + şekil (4 sütun), ±12 | %97,74 | %97,64 | 21 / 19 | %0,16 / %0,10 |
| + vstd + jerk (4 sütun), ±12 | %97,11 | — | 31 | %0,16 |
| + 8 sütun, ±8 | %97,74 | — | 23 | %0,10 |
| + 8 sütun, ±8, tekrar başı ağırlığı ×3 | %97,82 | — | 19 | %0,10 |
| + 8 sütun, ±12, tekrar başı ağırlığı ×3 | %97,74 | — | 20 | %0,10 |
| **sonra: + 8 sütun, ±12 (seçilen)** | **%97,95** | %97,77 | 19 / 18 | %0,10 / %0,16 |

| Küme | F1 | Kesinlik | Duyarlık | Değ. yok |
|---|---|---|---|---|
| EĞİTİM (D) 20, önce → sonra | %97,66 → %98,33 | %97,00 → %98,12 | %98,32 → %98,53 | %0,10 → %0,10 |
| EĞİTİM (O) 20 kat dışı | %97,47 → %97,57 | %97,52 → %97,52 | %97,42 → %97,62 | %0,10 → %0,10 |
| EĞİTİM (D)+(O) 40 (seçim) | %97,56 → %97,95 | %97,26 → %97,82 | %97,87 → %98,08 | %0,10 → %0,10 |
| EĞİTİM kalan 7 | %97,44 → %98,04 | %97,29 → %97,89 | %97,58 → %98,19 | %0,60 → %0,60 |
| **ÖLÇÜM (tek) 20 parça (2. turla aynı liste), bir kez** | **%96,49 → %96,60** | %95,73 → %95,84 | %97,26 → %97,37 | %0,23 → %0,23 |

Kesik parça ölçüt düzeltmesiyle (aşağıda) aynı satırlar: D+O %97,79 → %98,18 (tohum 1: %97,38 → %98,00); ÖLÇÜM 20
%96,60 → %96,71. Düzeltme yalnız fazla tahmin siler (önce satırında D+O 9, ÖLÇÜM 20 parçada 2); hedefe yaklaşma bununla açıklanmaz.

Sonuç dürüstçe: iyileşme tekrar kaçırmasından gelmedi (birleşik 19 → 19 / 18; tekrar notalarında kaçan 14 → 12), sahte
baş/geç baş azaldı (kesinlik +0,6). ÖLÇÜM yarısında kazanç bir nota (%96,49 → %96,60): iç doğrulamadaki +0,4'ün çoğu
dışarıya taşınmadı. Seçilen yapılandırma iki tohumda da öncekinden iyi olduğu için tutuldu; M-X4.1 (≥ %98) tutmadı.
Sonuç: `docs/olcumler/x4-a-nota-basi-tur3-tek20.json`.

YASAKLI adayları (iç doğrulamada iyileştirmedi): yalnız bağlamı ±12'ye genişletmek (%97,56 / 97,15 → %97,41 / 97,14);
yalnız vibrato/perde kırılması özellikleri (vstd, jerk; ±12'de %97,11); tekrar başı karelerine ×3 örnek ağırlığı
(±12'de %97,95 → %97,74; birleşik değişmedi); bol_esik'i düşürmek (0,85: birleşik 19 → 16 ama F1 %97,95 → %97,85,
sahte bölme artar).

Kalan: aynı perdeli tekrar, boşluksuz/üst üste binen ve ünlüsü değişmeyen notalarda (p < 0,1) — bu sentezde ipucu
çok zayıf; gerçek kayıtta ünsüz daha güçlü olabilir. Sıradaki aday: EĞİTİM yarısının 47 parçasıyla eğitim (tohum
farkı veri azlığına işaret ediyor; kuyruk komutu aşağıda, ±12).

### Nota başı 4. tur: kesik etiket düzeltmesi (K-047 a) ve aynı perdeli tekrar (X4, 04.12.2026)

**Etiket düzeltmesi (ölçüt değişmedi).** `kulliyat_ses.performans` sesi 75 sn'de keser ve etiket.json'a yalnız son ≤
süre − 0,2 sn notaları yazar. Kesik bölümde başlayan (ya da kesime 0,2 sn'den yakın biten) notalar seste var, etikette
yoktu; bazıları uzun (pro-02033'te 60,56 sn'de başlayıp 76,15'e süren nota, 14,4 sn sesi etiketsiz). Tanım: başlangıcı
süre − 0,1 sn'den önce olan her nota etikete girer (kayıtta ≥ 100 ms duyulur; daha kısa parçada SwiftF0 + 80 ms
düzleştirmeyle perde kurulamaz), sonu süreye kırpılır (özgün son `son_ozgun`'da). Düzeltme **ayrı dosyada**
(`ses/etiket_kesik.json`, `kulliyat_ses.kesik_etiket`; var olan külliyat için `scripts/x4_etiket_kesik.py`, ses
üretmez, ~1 sn): etiket.json'u X2 (`x2_kulliyat`, `x2_kapi_*`), X3 (`x3c_kulliyat`), E2 (`e2_parti_uret`),
`gercek_olcum`, `olcum_topla`, `tempo_sicrama_hakem`, X4 (B) (`x4_ayirma`, yalnız tempo haritası) ve Kotlin külliyat
testleri (`KulliyatVeri`: KulliyatX2Test, KulliyatX3cTest, KulliyatPuanTest, KulliyatTempoTest, E2PartiTest) okur;
yerinde düzeltme onların sayılarını sessizce değiştirirdi. Yalnız X4 (A) okur: `x4_ortak.etiket_oku` (kesilen kayıtta
dosya yoksa hata), `x4_nota_olc`, `x4_nota_basi` (eğitim etiketi dahil), `SestenNotaCikarmaDumanTest`. Bilgi seçenekleri:
`--eski-etiket` (yalnız etiket.json), `--kesik-duzelt` (eski etiket + 3. turdaki süzgeç). dev kümesi: 93 sesli parçanın
19'u kesik, 17 ek nota (14'ü kırpık), 2 nota < 0,1 sn duyulduğu için alınmadı; çift yarıda 8, ÖLÇÜM 20'de 2 ek nota.
Test kümesinin dosyası üretilmedi (dokunulmadı): `python3 scripts/x4_etiket_kesik.py --kume test`.

Etiketin etkisi (3. turun kat dışı olasılıkları, değişiklik yok): D+O 40 %97,95 → %98,16 (tohum 1 %97,77 → %97,98),
ÖLÇÜM 20 %96,60 → %96,72; eklenen notaların hepsi bulundu, kesik bölümdeki tahminler artık doğru sayılıyor; değ. yok aynı.

**Düzen (seçim yalnız çift yarı).** Çift yarının 47 parçasının tamamı; 1. aşama olasılıkları 3. turun kat dışı
olasılıkları (D ve kalan 7: O'da eğitilen model; O: 2 katlı kat dışı), iki tohum (0, 1). Kural eşikleri iki tohumun
ortalama F1'iyle seçildi; öğrenilen 2. aşama denemeleri parça katlı (5 kat) iç doğrulamayla. Model ağırlıkları değişmedi.

**Döküm (önce, 47 parça, tohum 0; F1 %98,14).** Kaçırma 43 (birleşik 20, perde 8, yok 8, geç 7), fazla 41: sahte bölme
20 (çoğu p ≈ 0: bölütleyicinin güven düşüşünde 0,05–0,5 sn boşluk açıp aynı perdeyi bölmesi; birleştirme yalnız
≤ 0,05 sn boşluğa bakıyordu), yanlış perde 8, kısa geçiş/geç 6, sessizde 7 (çoğu oktav). Kaçan 14 aynı perdeli tekrarın
9'unda nota içinde p tepesi 0,5–0,93 var (bölme eşiği 0,93'ün altında); 12'sinde tekrar başından sonraki 150 ms'de perde
düz (vibrato yeni notada 150–350 ms gecikir). Nota içi p ≥ 0,3 tepelerinde (iki tohum, ~120 aday, 11–12 doğru) tepeden
sonraki eğilimsiz perde std'si ortanca: tekrar başı 1,4–1,6 cent, sahte tepe 7,7–9,0 cent (AUC 0,11–0,21).

**Değişiklik (`nb_uygula` ayarı + sürüm 3; Kotlin `NotaBasi.uygula(…, perde)` aynı):**
(1) `birlestir_bosluk_sn` 0,05 → 0,5, `birlestir_esik` 0,8 → 0,9: aynı perdeli iki nota arasında ≤ 0,5 sn boşluk ve
ikincinin başında p < 0,9 ise birleşir. (2) `tekrar_bol_esik` 0,5: temizlikten sonra nota içindeki p ≥ 0,5 tepede,
tepeden sonraki 30–180 ms'de eğilimsiz perde std'si ≤ 2 cent ve önceki 30–250 ms ile ortanca perde farkı ≤ 8 cent ise
bölünür (`nb_tekrar_ozellik`; SwiftF0 izi gerekir).

| Küme (çift yarı, düzeltilmiş etiket) | Tohum | F1 önce → sonra | Kesinlik | Duyarlık | Birleşik | Değ. yok |
|---|---|---|---|---|---|---|
| 47 parça | 0 | %98,14 → **%98,47** | %98,19 → %98,54 | %98,10 → %98,41 | 20 → 13 | %0,18 → %0,18 |
| 47 parça | 1 | %97,97 → **%98,28** | %97,92 → %98,28 | %98,01 → %98,28 | 21 → 15 | %0,22 → %0,22 |
| D+O 40 | 0 / 1 | %98,16 / %97,98 → %98,55 / %98,24 | | | 19 / 18 → 13 / 15 | %0,10 / %0,16 |
| kalan 7 | 0 / 1 | %98,04 / %97,89 → %98,05 / %98,49 | | | 1 / 3 → 0 / 0 | %0,60 |

Ablasyon (47, iki tohum ortalaması; önce %98,06): yalnız birleştirme %98,28; yalnız bölme %98,15; ikisi %98,38.
tekrar_bol_esik 0,4 / 0,5 / 0,6: %98,36 / %98,38 / %98,39 (düz; ortadaki seçildi).

**ÖLÇÜM (tek) yarısı, 20 parça (2. ve 3. turla aynı liste), bir kez, depodaki model:** eski etiket + 3. tur ayarı %96,60 →
düzeltilmiş etiket %96,72 → **tur 4 %97,33** (kesinlik %96,07 → %97,06, duyarlık %97,38 → %97,61, birleşik 6 → 4, değ.
yok %0,23 aynı). Sonuç `docs/olcumler/x4-a-nota-basi-tur4-tek20.json`. M-X4.1 (≥ %98) çift yarıda tuttu, ÖLÇÜM 20'de
tutmadı; tam ÖLÇÜM yarısı ve 47 parçayla yeniden eğitim kuyrukta (aşağıda).

YASAKLI adayları (47 parça, iki tohum ortalaması, önce %98,06): öğrenilen 2. aşama sınır sınıflandırıcısı (lojistik,
15 elle + 27 kare özelliği, birleştirme ve bölme adayları; en iyi %98,37 — kural %98,38 ile aynı, daha karmaşık; elle
özelliklerle %98,25); vibrato yeniden başlama tepelerinden ek bölme adayı (818 adayda 3 doğru; %98,36 → %98,37);
1. aşamada iki tohumun olasılık ortalaması (%98,05; tepeler 0,93'ün altına iner, birleşik 20 → 24).

Kalan (47, tohum 0, sonra): birleşik 13 (p < 0,1, vibratosu zayıf ya da önceki nota kısa), yanlış perde 8 (kısa notanın
perdesi sonrakine katılıyor), oktav hatalı kısa "sessizde" notalar.

## Önerilen yollar (her iş için tek yol ya da birleşim)

**(A) Tek parti → nota/perde.** Önerilen: **SwiftF0 (saf Kotlin, mevcut) + perde-izi bölütleyici + öğrenilmiş nota başı
dedektörü**. Gerekçe: RPA'da en iyi (%95,6, değ. yok %1,3), APK +0, Android ve web aynı kod, 4 dk için tahmini 42–84 sn
(M-X4.8 içinde). Bölütleme darboğaz olduğu için iki ek kol: (1) **nota başı dedektörü**: zarf + log-mel + SwiftF0
özelliklerinden "burada nota başlıyor" olasılığı veren küçük bir ağ ya da lojistik model, kendi sentetik külliyatımızla
eğitilir (veri telifsiz ve bizim; lisans sorunu yok). (2) **X3(c) için nota bilgili bölütleme**: alt partinin ritmi
porteden bilindiğinde başlangıçlar DTW hizalamasından gelir, yalnız perde kayıttan okunur. Bu, M-X4.1'in X3(c) kullanımında
en güçlü yol. FCPE ikinci perde kaynağı olarak faktöriyel deneyde kalır. Ancak SwiftF0'a göre RPA'da kazancı yok, F1'de
+1,1 puan (n = 10, örneklem içi). Tam ölçümde ≥ 1 puan fark ve M-X4.8 tutmazsa eklenmez (+43 MB).

**(B) Tutti → parti ayırma.** Önerilen: **nota bilgili NMF (`NmfAyirma`) + yumuşak (Wiener) maske + ISTFT**. Gerekçe:
literatürde gerçek koro kaydında en iyi bildirilen açık yöntem (Gover ve Depalle 2020, arama özeti), ağırlık yok, kod
elimizde. `NmfAyirma` bugün yalnız başlangıç için kullanılıyor; maske ve yeniden sentez eklenmeli. Ölçüm kolay:
külliyatta `temiz.wav` (yalnız hedef parti) ve `arkaplan_temiz.wav` (hedef + öbür partiler) var, SDR artışı
SDR(ayrılmış, temiz) − SDR(karışım, temiz). Yedek: NMF 8 dB'i tutmazsa nota koşullu maske ağı (U-Net benzeri, giriş
log-spektrogram + hedef partinin piyano rulosu), sentetik SATB külliyatıyla eğitilir, ORT ile Android'de. umss (Apache-2.0)
aynı fikrin yayınlanmış biçimi, ağırlığı yok.

**(C) Parti tanıma.** Önerilen: **E2 `PartiVarligi` + nota bilgili varlık + NMF parti enerjisi, lojistik birleştirici**
(dev'de eğitilir, eşik dev'de seçilir). Gerekçe: E2 test kümesinde M-E2.3 %85, M-E2.4 %87,5. Kalan hatalar "Basic Pitch
partiyi hiç duymadı" ve "üst parti alttakinin harmoniği". NMF enerjisi, notadaki zamanında o partiye ayrılan enerjiye
baktığı için harmonik çakışmada da kanıt verir. Model yok.

## Faktöriyel deney tasarımı (X4)

Ortak kurallar: seçim dev kümesinde, test kümesi kilometre taşı başına bir kez; her satırda n ve değerlendirilemeyen
oranı; değerlendirilemeyeni yükselterek gelen iyileşme sayılmaz; elenen yöntem ölçümüyle YASAKLI'ya. Bloklar (her
etkende ayrı raporlanır): parti (S/A/T/B), oda (RT60 < 0,5 / ≥ 0,5 sn), SNR (< 20 / ≥ 20 dB), kaynak (Bach / prosedürel).

**(A)** 2 × 4 × 2 + taban çizgisi:
- P, perde kaynağı: SwiftF0 | FCPE (taban: Basic Pitch kontur).
- S, bölütleme: perde-Viterbi + zarf (yalın) | + Basic Pitch onset | + öğrenilmiş nota başı | + nota bilgili (partisyon
  ritmi, X3(c) senaryosu) (taban: `BasicPitch.notes` + `monophonic`).
- K, başlangıç düzeltmesi: sabit −40 ms | yok.
- Kayıt koşulu (ayrı tablo): `temiz` | `arkaplan_temiz` (öbür partiler −5…−15 dB) | X2 senaryoları (konuşma/TV).
- Ölçütler: **M-X4.1** F1 (+ kesinlik, duyarlık, kaçırma sınıfları), **M-X4.2** RPA (+ ham), değ. yok (nota ve kare),
  **M-X4.8** 4 dk CPU (tek iş parçacığı) + S25+ tahmini, tepe bellek.

**(B)** 2 × 2 × 2 × 2 + üst sınır:
- Y, yöntem: NMF + Wiener maske | NMF + harmonik ikili maske (ileride: nota koşullu ağ).
- T, NMF etkinlik toleransı: 0,2 | 0,4 sn. I, yineleme: 30 | 60. H, harmonik sayısı: 8 | 12.
- Hizalama: mevcut DTW (gerçekçi) | etiket zamanları (üst sınır; yöntem farkını hizalama hatasından ayırmak için).
- Ölçütler: **M-X4.3** SDR artışı (dB; parti başına; değ. yok = notadaki zamanında bileşeni sıfır kalan nota oranı),
  **M-X4.4** ayrılmış partiyle haksız ceza − temiz kayıtla haksız ceza (puan; değ. yok iki tarafta), **M-X4.8** süre ve bellek.

**(C)** 7 × 2:
- Kanıt alt kümesi: {E2, nota bilgili varlık, NMF enerjisi}'nin boş olmayan 7 alt kümesi.
- Birleştirici: tek eşik (dev'de ızgara) | lojistik (dev'de eğitim).
- Ölçütler: **M-X4.5** çok partili doğru tanıma, **M-X4.6** ikilide iki parti, **M-X4.7** tek parti korunur (≥ %99),
  M-E2.5 sahte parti ≤ %1; değ. yok = "sorulan" kayıt oranı (her satırda).

Veri notu: (B) ve (C) için E2 külliyatı (`testdata-ozel/e2`, tutti ve ikililer) bu kapta yok. `scripts/e2_parti_uret.py`
ile yeniden üretilmeli. Kulliyat `arkaplan_temiz` hedef + öbür partileri içerir, (B) SDR'ı için yeterli.

## Ürüne aktarma önerisi (bu görevde yapılmadı)

**Güncelleme (03.12.2026):** (A) zinciri (SwiftF0 + yalın bölütleyici + nota başı) çekirdeğe saf Kotlin olarak alındı:
`SestenNotaCikarma.cikar(ses, sr)` (bkz. `docs/hafiza/MIMARI.md`). Altın test: Python'un perde iziyle özellik farkı
≤ 5e-6 (JSON yuvarlaması), olasılık ≤ 2e-15, notalar bit bit aynı; uçtan uca (Kotlin SwiftF0) sınır farkı ≤ 5e-16 sn.
Duman (dev 10 parça, `X4_DUMAN=1`): Kotlin ve Python F1 aynı (%98,93; 509/511 eşleşen, 518 tahmin; nota başı modelinin
eğitim yarısındaki 6 parça içeride, örneklem içi). Akışlı `YenidenOrnekleyici` ile 2 nota farklı eşleşiyordu (%98,73);
ürün bu yüzden `resample_poly` hesabını kullanır (`PoliFazOrnekleme`). Süre (60 sn ses, 16 kHz, bu makine, yüklü):
JVM ≈ 4,1 sn, Node ≈ 9,9 sn. Uygulamaya iş türü olarak henüz bağlı değil (E4).


- **SwiftF0:** zaten `core/commonMain`'de saf Kotlin (K-041). Bölütleyici (Viterbi + zarf) saf Kotlin'e kolay (~150 satır,
  model yok). Altın test: `x4_ortak.perdeden_notalar` çıktısıyla aynı notalar (K-041'deki gibi). APK etkisi 0.
- **FCPE (yalnız tam ölçüm kazanç gösterirse):** saf Kotlin değil, **ORT Android** (ORT zaten APK'da; hazırlayan yalnız
  Android'de, web eser hazırlamaz, K-005). `fcpe.onnx` (mel girişli, 43,3 MB) + mel ön işlemesi Kotlin'de (torchfcpe'nin
  STFT ve mel süzgeçlerinin altın testli aktarımı). APK +~43 MB (fp32 ağırlık zor sıkışır): K-035 +10 MB sınırını aşar,
  `docs/olcumler/apk-boyut.json`'a ölçüm gerekçesi gerekir (K-037). Lisans: MIT → `LISANSLAR`.
- **Nota başı dedektörü:** küçük (≤ 50 K parametre) bir model hedeflenir. SwiftF0 gibi saf Kotlin'e çıkarılır (K-041 deseni:
  ağırlık → Kotlin kaynağı, ORT'ye karşı altın test).
- **(B) NMF maske ve sentez:** saf Kotlin (`NmfAyirma` + `dsp.Fft`), model yok. Bellek: 4 dk, 22 050 Hz, hop 256 →
  ~20 700 kare × 150 kutu float ≈ 12 MB spektrogram. W, H küçük. Bölüm D bütçesi içinde (hesap, ölçülmedi).
- **E4 bağlantısı (K-044):** yeni iş türü "sesten çıkarma". Adımlar ve kontrol noktaları:
  (1) çöz → PCM float32 (mevcut). (2) perde → SwiftF0 f0 + güven float32. (3) bölütle → notalar double. Yalnız (B)/(C):
  (4) hizala → DTW sonucu (mevcut referans eşleme adımı). (5) NMF → her 10 yinelemede W ve H float32 (süreç ölürse en çok 10
  yineleme yeniden). (6) maske ve sentez → parti sesleri float32. (7) varlık → parti kararı. Her adım atomik yazılır,
  idempotent, `bellek.log`. Sonuç pakete girer (X4.2), koristin telefonu yeniden yapmaz.

## (B) ölçüm: nota bilgili ayırma + Wiener maske (03.12.2026)

Kod: `NmfAyirma.ayir` (Kotlin, `core/jvmMain`), prototip ve ölçüm `scripts/x4_ayirma.py`. Kotlin ile Python aynı
sentetik testte aynı sonucu veriyor (14,13 / 14,27 dB, `NmfAyirmaAyirTest`).

**Yöntem.** Doğrusal STFT (2048/256, Hann, 22 050 Hz). Her (parti, perde) için 9 alt-perde şablonu (±60 c, 15 c
aralık). Her şablon 8 kHz'e kadar harmonik tarak, harmonik çevresinde ±8 c (en az ±2 kutu) destek. Etkinlik yalnız
notadaki zamanın 0,2 sn öncesinden 0,2 sn sonrasına kadar. KL çarpımsal güncelleme: 40 yineleme, ilk 10'unda W sabit.
Parti başına Wiener maske (p = 2), pay tabanı τ = 0,1 (modellenmeyen kutu karenin parti payını alır). 8 kHz üstü üst
bandın payını alır. ISTFT. Seçimi en çok etkileyen alt-perde şablonları oldu: vibrato (±50–58 c) ve kayma tek şablonun
dışına taşıyor. Aynı 4 parçada eşit düzeyde 7,70 → 11,13 dB.

**Veri ve doğru cevap.** Karışım `arkaplan_temiz.wav`, doğru cevap karışımdaki hedef r = g·`temiz.wav` (g en küçük
kareler; iki dosya ayrı ayrı tepe normalize). Öbür partiler bu külliyatta −3…−20 dB (`ozgun`). Hocanın tam kaydına
yakın koşul için `esit` eklendi: arka = karışım − r, gücü hedefe eşitlenir (0 dB tutti). SDR kestirimi ölçeklemeden
hesaplanıyor (SI-SDR ayrıca yazılıyor). Notalar `nota.json` + etiketteki tempo haritası. Bu, hizalamanın kusursuz
olduğu durum (DTW yok). Şarkıcının atak sapması (±~0,1 sn) ise içinde. Değerlendirilemeyen: parça (yükleme/ayırma
hatası) ve nota (zamanında hedef bileşen etkinliği sıfır).

**Ayar seçimi:** dev kümesinin çift sıralı yarısı (0 tabanlı sıra 0, 2, …; ilk 8 parça, eşit düzey). **Rapor:** tek
sıralı yarı, ilk 12 parça. Dışarıda tutulan ölçüm, ama yalnız Bach. Bu 12 parçada eşlikli ya da prosedürel parça
yok. Test kümesine dokunulmadı.

SDR artışı (dB, ortalama; parantezde ortanca), dev tek yarı, n = 12, değerlendirilemeyen parça 0/12, nota 0/811 (%0):

| Koşul | Parti (n) | Karışım SDR | Önce: mevcut NMF + yalın maske | Sonra: `ayir` | Kâhin IRM (üst sınır) |
|---|---|---|---|---|---|
| eşit (0 dB tutti) | Tümü (12) | 0,0 | 4,89 (4,72) | **9,10 (9,39)** | 12,37 |
| | Soprano (3) | | 4,51 | 9,17 | 14,50 |
| | Alto (2) | | 5,86 | 10,26 | 12,99 |
| | Tenor (1) | | 5,59 | 10,02 | 12,44 |
| | Bas (6) | | 4,64 | 8,53 | 11,08 |
| özgün (−3…−20 dB) | Tümü (12) | 10,36 | −5,08 (−5,13) | **2,29 (3,07)** | 8,22 |
| | Soprano (3) | | −4,06 | 2,09 | 11,48 |
| | Alto (2) | | −3,82 | 5,00 | 8,61 |
| | Tenor (1) | | −1,22 | 6,20 | 9,64 |
| | Bas (6) | | −6,66 | 0,83 | 6,23 |

"Önce": `NmfAyirma` bugün ses üretmiyor. Satır, mevcut log-frekans NMF'nin (150 kutu, ±0,4 sn, 30 yineleme) Python
aktarımına eklenen en yalın maskedir (hedef payı, log kutudan doğrusal kutuya).

Okuma:
- Eşit düzeyde M-X4.3 eşiği (≥ 8 dB) dev'de geçiliyor. Bu bir test kümesi sonucu değil. n küçük ve yalnız Bach; Bas
  (8,53) eşiğe en yakın parti.
- Özgün koşulda (öbür partiler zaten 3–20 dB kısık) 8 dB **STFT maskesiyle erişilemez**: kâhin maske bile 8,22 dB.
  Ayırma, hedefin kendi bozulmasıyla sınırlı. Karışım yalnız hedef olunca (öbür partiler notada var ama sessiz) çıkış
  SDR'si tek şablonlu sürümde 10–12 dB (n = 3). Bas
  hedefte en zayıf (yankı ve alçak harmoniklerin üst partilerle çakışması).
- Süre: Python/numpy tek iş parçacığında parça başına 12–22 sn (yük 11–17 iken; 5–40 sn ses). Kotlin süresi ve
  M-X4.8 ölçülmedi.

YASAKLI adayları (ölçüldü, seçilmedi; yalnız dev çift, n küçük):
- Serbest gürültü bileşeni: 8 parça eşit 9,89 → 9,78, özgün −0,76 → −2,09. n = 6, tek şablonla eşit 6,77 → 5,61.
- Parti başına geniş bantlı bileşen: yalnız hedef sınamasında 8,53 → 8,51 (n = 3). Koddan çıkarıldı.
- p = 1 Wiener: 9,89 → 9,58 (eşit), −0,76 → −1,83 (özgün). Pay tabanı 0,3: 9,70. Arka pencere 0,35 sn: 10,04 → 9,87.
  Yineleme 60: 9,97. fmax 5 kHz: 9,88.
- Mevcut log-frekans NMF + yalın maske (önce satırı): özgün koşulda SDR'yi 5 dB düşürüyor. Ürüne girmemeli.

## (B) tur 2: döküm ve eşlik düzeltmesi (04.12.2026)

Çıkış noktası: dışarıda tutulan dev tek yarı (46 parça, `docs/olcumler/x4-b-dev-tek.json`) eşit düzeyde ortalama
7,85 dB (ortanca 8,96), hedef M-X4.3 ≥ 8 dB. Bu turda seçim ve döküm yalnız **dev çift yarıda** (47 parça), eşit düzey.

**Döküm (çift yarı, n = 47, değ. yok parça 0/47, nota 0/2262; artış 8,29 dB, ortanca 8,65; kâhin IRM 12,84):**

| Tür | n | `ayir` | IRM | Parti | n | `ayir` | IRM |
|---|---|---|---|---|---|---|---|
| Bach | 31 | 9,59 | 12,81 | Soprano | 12 | 9,46 | 14,45 |
| Prosedürel (eşliksiz) | 7 | 7,11 | 13,48 | Alto | 12 | 9,57 | 13,45 |
| Eşlikli (piyano) | 9 | 4,74 | 12,47 | Tenor | 9 | 7,93 | 12,13 |
| | | | | Bas | 14 | 6,43 | 11,40 |

En düşük 12 parçanın (≤ 7,5 dB) 10'u eşlikli ya da prosedürel; en kötü 5'i Bas ya da Bas 1/2. Hata kaynakları:
- **Hizalama değil.** Hedefin notalarına etiketteki gerçek başlangıç/bitiş (atak sapması dahil) verilince 8,29 → 8,27.
- **Vibrato, kayma, ünsüz, yankı küçük.** Açık (IRM − `ayir`) ile korelasyon: vibrato −0,17, portamento −0,24,
  ünsüz −0,02, RT60 +0,14, SNR +0,04. Hata enerjisinin (hedef enerjisine oranla) %17,1'i notanın sürüşünde, %1,1'i
  atakta (−30…+80 ms), %0,05'i hedefin sustuğu yerde; bantta 300 Hz–1 kHz %10,7, 1–3 kHz %5,2.
- **Asıl kaynak: aynı perde ya da oktav çakışması.** Hedef notasının süresinde başka bir partinin hedefle oktav ilişkisinde
  olduğu pay ile açık arasında r = +0,60; eşlikle aynı perde (unison) payıyla r = +0,44. Eşlikli parçalarda piyano
  partileri katlıyor (hedefle unison süre payı 9 parçada %0–97, ortanca %49,5).
- **Mekanizma: öbür partilerin şablonları hedefin harmoniklerini "çalıyor".** 14 parçalık alt kümede karışım = yalnız
  hedef iken: yalnız hedefin notaları verilince çıkış SDR'si 33–243 dB; bütün partilerin notaları (öbürleri sessiz)
  verilince 3,3–20 dB. En kötü parçalarda (pro-02148, -02168, -02091) bu sayı eşit düzeydeki sonuçla aynı (≈ 3 dB):
  kayıp karışımdan değil, çakışan şablonların serbest W ile hedef enerjisini almasından.

**Seçilen düzeltme: eşliğe tek şablon (`eslik_tek`, Kotlin `AyirmaAyar.eslikTek`, varsayılan açık).** Piyano akortlu,
vibratosu yok. Ona 9 alt-perde yerine yalnız yazılı perdenin şablonu verilince alt-perde şablonları yalnız sesi izler
(katlanan seste vibratolu kısım sese kalır). Eşlik olmayan parçada hesap birebir aynı.

| Yarı, koşul | n | Önce | Sonra | Soprano | Alto | Tenor | Bas | Değ. yok |
|---|---|---|---|---|---|---|---|---|
| çift, eşit (seçim) | 47 | 8,29 (8,65) | **8,54 (8,90)** | 9,46 → 9,71 | 9,57 → 9,70 | 7,93 → 8,07 | 6,43 → 6,83 | parça 0/47, nota 0/2262 |
| çift, eşit, yalnız eşlikli | 9 | 4,74 | 6,02 | | | | | |
| tek, eşit, eşlikli 10 parça (bir kez) | 10 | 3,73 (3,46) | **4,66 (4,22)** | 6,76 → 8,25 (2) | – | 3,28 → 4,00 (4) | 2,66 → 3,52 (4) | parça 0/10, nota 0/228 |
| tek, özgün, aynı 10 parça | 10 | −7,57 | −6,19 | −2,51 → 0,99 | – | −6,72 → −5,86 | −10,95 → −10,10 | parça 0/10, nota 0/228 |

Tek yarıda eşliksiz 36 parça değişmez (hesap aynı). Buna göre tam tek yarı için kestirim 7,85 + 0,93 · 10/46 ≈ 8,05 dB;
**ölçülmedi**, tam ölçüm kuyrukta (aşağıda). Kestirim eşiğe çok yakın; tam ölçüm 8'in altında da çıkabilir.

YASAKLI adayları (ölçüldü, iyileştirmedi, koddan çıkarıldı; çift yarının 14 parçalık alt kümesi: 8 en kötü + 6 karışık,
taban `eslik_tek` ile 6,96 dB; değ. yok nota hepsinde 0/540):
- **Parti başına ortak tayf zarfı** (W = tarak · E_parti(f), E partinin bütün perdelerinden; ilk 15 serbest yineleme,
  sonra serbest W): 6,96 → 6,61 (Bach 8,84 → 9,25, prosedürel 4,77 → 4,30, eşlikli 6,02 → 4,85). Eşliksiz tabanla
  15/30 yineleme: 6,14 → 6,09 / 6,03. 1/6 oktav bantlı zarf: 6,48; 1/3 oktav, 30 yineleme: 5,38. Bach'ta +0,4,
  bölünmüş partili (SSA/TTBB) ve eşlikli parçada −0,5…−1,7.
- **Harmonik zarf düzgünlüğü** (a_h ← a_h^(1−λ)·((a_{h−1}+2a_h+a_{h+1})/4)^λ, her W güncellemesinden sonra; testere dişi
  zarfla çalmayı önlemek için): λ = 0,5: 6,53; λ = 1: 6,12. Formant tepelerini de düzleştiriyor.
- **N_FFT 4096** (hop 256): 6,66 (Soprano 10,25 → 9,24).
- **W sabit ilk 20 yineleme** (10 yerine): 6,99 (+0,03, gürültü düzeyinde; seçilmedi).
- Denenmedi, gerekçeyle: nota sınırında yumuşak pencere (hata enerjisinin yalnız %1,1'i atakta; üst sınır ≈ 0,3 dB).
  Parti başına maske üssü/tabanı (tur 1'de genel p = 1 ve τ = 0,3 kötüleştirdi; parti başına seçimin ürün karşılığı yok).

**Özgün koşul üzerine görüş (karar Ekrem'in).** M-X4.3 görev belgesinde "Tutti'den parti ayırma" diye tanımlı
(GOREV-v4-EK3 X4.3). Özgün koşul (`arkaplan_temiz`) bir tutti değil: hedef parti öne çıkmış, öbürleri −3…−20 dB kısık
bir çalışma kaydı. Karışım SDR'si zaten ~10 dB, kâhin maske bile 8,74 dB artış veriyor (Bas 6,04), yani 8 dB artış bu
koşulda STFT maskesiyle fiilen tavana dayalı. Belgeye dayanarak özgün koşulu M-X4.3 hedefinin dışında tutmak tanımla
tutarlı görünüyor. Ama orada ayrı bir koruma ölçütü gerekir: `ayir` özgün koşulda kaydı bozuyor (çift yarıda ölçülmedi;
tek yarıda −0,60 dB, Bas −3,86). Öneri: "öne çıkmış parti kaydında artış ≥ 0 dB" türünden bir bozmama ölçütü, ya da
üründe hedef zaten baskınsa ayırmayı atlamak. Bu bir öneri, karar değil.

## (B) tur 3: hedef zaten baskınsa ayırma atlanır (K-047 b, 04.12.2026)

Karar: hedef parti kayıtta zaten baskınsa ayırma yapılmaz, kayıt olduğu gibi kullanılır (artış 0 dB sayılır). Ölçüt:
özgün koşulda SDR artışı ≥ 0 dB (bozmama; ortalama ve parça başına bozulan oran). Eşit koşulda ≥ 8 dB aynen.

**Ölçü (baskınlık, dB).** Hedef ses düzeyine bakmaz; yalnız kayıt ve partisyon. `pay` = ayrılmış hedefin enerjisi /
kaydın enerjisi. Aynı partisyondan eşit düzeyli bir sentetik karışım kurulur: her parti genel bir sesle (5,5 Hz ±30 c
vibrato, 1/h harmonikler 8 kHz'e kadar; eşlik partisi 5 harmonikli sönümlü piyano), öbürlerinin toplam gücü hedefinkine
eşit. Aynı ayırma bu karışıma da uygulanır. Baskınlık = logit_dB(pay_kayıt) − logit_dB(pay_sentez). Sentetik pay,
ayırmanın bu parçaya ve partiye özgü yanlılığını taşır (Bas'ın harmoniklerini üst partilerin şablonları alıyor:
eşit düzeyde Bas'ın ham payı 0,19–0,43, gerçek 0,5). Eşik: baskınlık ≥ 1,5 dB → atla. Kod: Python
`x4_ayirma.baskinlik` (`olc` içinde `yeni` yöntemi, `atla_esik_db`), Kotlin `NmfAyirma.ayirHedef` / `baskinlikDb`.
Maliyet: ikinci bir ayırma (sentetik karışım) ve sentez.

**Uygulamadaki yeri.** Bugün üründe ayrılmış ses kullanan bir yol yok; ayırmanın tek çağrıldığı yer X4 (C) parti
tanımanın ayırma payı (`PartiVarligi.nmfPaylari` → `NmfAyirma.ayir`). O yol değişmedi (`ayir` aynı;
`NmfAyirmaAtlamaTest.esikKapatilincaHicAtlanmaz` ve `PartiVarligiTest` yeşil). Atlama yalnız `ayirHedef`'te, ayrılmış
sesin kullanılacağı yol için.

**Eşik seçimi yalnız dev çift yarıda** (47 parça). Eşit koşulda baskınlık −3,46…+0,90 dB; eşik 1,5 dB eşit koşulun
en büyüğünden 0,6 dB yukarıda (eşit koşulda atlanan 0 kalsın diye pay bırakıldı; çift yarıda özgün ortalamasını en çok
yükselten eşik değil). Dev tek yarıya bakılmadı.

Dev çift yarı, n = 47, değ. yok parça 0/47, nota 0/2262 (her iki koşulda), baskınlığı hesaplanamayan 0
(`docs/olcumler/x4-b-dev-cift-tur3.json`). Önce = atlamasız `ayir`, sonra = K-047 (b):

| Koşul | Parti (n) | Önce ort. (ortanca) | Bozulan | Sonra ort. (ortanca) | Bozulan | Atlanan |
|---|---|---|---|---|---|---|
| eşit | Tümü (47) | 8,54 (8,90) | %0 | **8,54 (8,90)** | %0 | 0/47 |
| | Soprano (12) / Alto (12) | 9,71 / 9,70 | | 9,71 / 9,70 | | 0 / 0 |
| | Tenor (9) / Bas (14) | 8,07 / 6,83 | | 8,07 / 6,83 | | 0 / 0 |
| özgün | Tümü (47) | −0,41 (0,06) | %48,9 | **−0,32 (0,00)** | **%6,4** | 42/47 |
| | Soprano (12) | 1,10 | %58 | 0,00 | %0 | 12 |
| | Alto (12) | 2,27 | %25 | 0,00 | %0 | 12 |
| | Tenor (9) | −1,20 | %56 | 0,76 | %0 | 8 |
| | Bas (14) | −3,49 | %57 | −1,56 | %21 | 10 |

Okuma:
- Eşit koşul bozulmadı (atlanan 0; M-X4.3 ≥ 8 dB satırı aynı).
- Özgün koşulda parça başına bozulma %48,9 → %6,4. Ortalama −0,41 → −0,32: **≥ 0 dB ölçütü çift yarıda tutmadı.**
  Kalan bozulan üç parça: pro-02033 Bas 1 (−6,30 dB, baskınlık 1,09), pro-02148 Bas 2 (−7,75; 0,09), pro-02168 Bas
  (−9,66; 0,76). Üçü de prosedürel, ayırmanın eşit koşulda da zayıf olduğu (2,7–4,1 dB) Bas parçaları. Sentetik
  kalibrasyon onların yanlılığını tam karşılamıyor: eşit koşulda baskınlıkları −3,4…−2,8 dB, özgünde 0,1…1,1 dB.
  Bu üçünü yakalayacak eşik (0,0 dB: özgün +0,04, bozulan %0) eşit koşulda 13 parçayı atlatıyor (8,54 → 5,96).
- Atlanan 42 parçanın 22'sinde ayırma aslında kazandırıyordu (atlanmamış artış ortalaması −0,10 dB); Soprano ve Alto'nun
  özgündeki +1,1/+2,3 dB'lik kazancı atlamayla 0'a iniyor. Karar gereği (baskınsa kayıt olduğu gibi) bu bekleniyor.

YASAKLI adayları (ölçüldü, seçilmedi; yalnız dev çift, eşit ve özgün; ayrıntı yalnız çalışma notu):
- **Ham ayırma payı** (Σy²/Σx², bütün kayıt; yalnız hedef notalarında; yalnız özgü notalarında: üçü aynı sonuç):
  eşit koşulda atlanan 0 kalan eşiklerde (≥ 0,55) özgün −0,79…−0,19; 0,55–0,70 arası −0,50…−0,79, en iyisi 0,825:
  −0,19, bozulan %21. Eşit koşul payı 0,19–0,53, özgün 0,35–0,97: Bas çakışıyor.
- **W sabit (yalnız H güncellenen) ayırmanın payı** (40 ya da 20 yineleme): Bas'ta daha kötü (özgün 0,23–0,61);
  eşit atlanan 0 iken (eşik ≥ 0,525) özgün −1,02…+0,06; +0,06 yalnız eşik 0,825'te (bozulan %21), komşu eşiklerde
  −0,04 / +0,01.
- **NMF'siz çakışmasız harmonik enerjisi** (hedefin ve öbürlerinin başka partinin harmoniğine ±100 c yaklaşmayan
  harmoniklerinde ortalama enerji farkı, h ≤ 1, 3, 6; ayrıca oktav bantlarına göre eşleştirilmiş): partiye bağlı yanlılık
  ±10 dB (Soprano yüksek, Bas düşük); eşit koşulda −15…+25 dB, özgünle tamamen çakışıyor. Eşit atlanan 0 iken özgün
  −0,59…+0,02, bozulan ≥ %26.
- Sentetik kalibrasyonun çeşitleri (12 harmonik, eşliğe piyano yok / var): eşit en büyük 1,15 / 1,15 dB, eşik 1,5'te
  özgün −0,19 / −0,32. Seçilen sürüm (8 kHz'e kadar harmonik, piyanolu eşlik) gerçekçi ses gerekçesiyle; fark gürültü
  düzeyinde.

## (B) tur 4: baskın yolda kayıt geri katılır (K-047 b, 04.12.2026)

Tur 3'te tam atlama özgün ortalamasını −0,32 dB'de bıraktı. Kalan kayıp üç prosedürel Bas parçasında (baskınlıkları
0,1–1,1 dB, eşiğin altı). Tur 4'te iki yol denendi. Seçim ölçütü aynı: özgün ortalaması ≥ 0 dB, eşit ≥ 8 dB payla.
Seçim yalnız dev çift yarıda (47 parça) yapıldı, dev tek yarıya bakılmadı.

**Seçilen: kısmi geri katma.** Baskınlık ≥ 1,5 dB ise (eşik tur 3'ten aynı) çıkış = α·kayıt + (1 − α)·ayrılmış,
α = 0,6. α = 1 tur 3'ün tam atlamasıdır. Baskın kayıtta kaydın hatası (öbür partiler) ile ayırmanın hatası (hedeften
kesilen enerji) büyük ölçüde ayrı yerlerde. Bu yüzden ikisinin karışımı çoğu parçada ikisinden de iyi; ör. bwv12.7
Soprano: kayıt 0, ayırma −2,15, karışım (α = 0,5) +0,65 dB. Eşit koşulda baskın yola giren parça yok (en büyük
baskınlık 0,90 dB), eşit sonuç aynen kalır. Kod: Python `VARSAYILAN["baskin_karisim"]`, `baskin_cikis`; Kotlin
`NmfAyirma.ayirHedef(baskinKarisim)`, `BASKIN_KARISIM`. Ek maliyet yok. α seçimi (eşik 1,5 dB, özgün ortalaması /
bozulan): 1,0 → −0,32 / %6,4; 0,9 → +0,18 / %10,6; 0,8 → +0,55 / %14,9; 0,7 → +0,78 / %19,1; **0,6 → +0,90 / %21,3**;
0,5 → +0,93 / %27,7; 0,4 → +0,86 / %27,7. Ortalama 0,4–0,7 arasında düz. 0,6 ortaya yakın ve 0,5'ten daha az
bozuyor. Eşiğe duyarlılık (α = 0,6): eşik 1,0 / 1,25 / 2 / 3 / 4 dB → +0,95 / +0,82 / +0,76 / +0,72 / +0,87.

**Bu, K-047 (b)'nin harfiyen okunuşundan sapmadır.** Karar "baskınsa ayırma atlanır" diyor, tur 4 ise ayırmayı %40
payla tutuyor. Tam atlama (α = 1) ≥ 0 dB'ye ulaşmadı. Ulaşan tek yol bu. Bedeli parça başına bozulmanın
%6,4 → %21,3'e çıkması (10 parça; 7'si Bas). Ekrem'in seçimi: ortalama mı, parça başına bozmama mı? İkisi
birlikte isteniyorsa α = 0,9 ara noktadır (+0,18 / %10,6).

Dev çift yarı, n = 47, değ. yok parça 0/47, nota 0/2262 (iki koşulda da), baskınlığı hesaplanamayan 0
(`docs/olcumler/x4-b-dev-cift-tur4.json`; satırlarda `artis_ham` önce, `artis_tur3` α = 1, `artis` α = 0,6):

| Koşul | Parti (n) | Önce ort. (ortanca) / bozulan | Tur 3 (α = 1) | **Tur 4 (α = 0,6)** | Baskın yol |
|---|---|---|---|---|---|
| eşit | Tümü (47) | 8,54 (8,90) / %0 | 8,54 (8,90) / %0 | **8,54 (8,90) / %0** | 0/47 |
| | Soprano / Alto / Tenor / Bas | 9,71 / 9,70 / 8,07 / 6,83 | aynı | aynı | 0 |
| özgün | Tümü (47) | −0,41 (0,06) / %48,9 | −0,32 (0,00) / %6,4 | **+0,90 (1,73) / %21,3** | 42/47 |
| | Soprano (12) | 1,10 / %58 | 0,00 / %0 | 2,09 / %0 | 12 |
| | Alto (12) | 2,27 / %25 | 0,00 / %0 | 2,18 / %8 | 12 |
| | Tenor (9) | −1,20 / %56 | 0,76 / %0 | 1,43 / %22 | 8 |
| | Bas (14) | −3,49 / %57 | −1,56 / %21 | −1,55 / %50 | 10 |

Özgünde tur 4'te bozulan 10 parça: pro-02168 Bas −9,66, pro-02148 Bas 2 −7,75, pro-02033 Bas 1 −6,30 (üçü
baskın yola girmiyor, tur 3'teki gibi), pro-02091 Bas 2 −4,52, bwv180.7 Bas −3,84, pro-02137 Tenor 2 −3,57, bwv352
Bas −2,55, bwv9.7 Bas −1,20, pro-02128 Alto −0,99, bwv360 Tenor −0,12 (yedisi atlamasızda −4,5…−11,6 idi).

**Denenen, tutmayan (YASAKLI adayları; ayrıntı yalnız çalışma notunda):**
- **Öngörülen kazanç (sentetik ızgara).** Partisyondan kurulan sentetik karışım −6…+15 dB'lik 8 düzeyde ayrıldı
  (bilinen sentetik doğru cevapla). Kural: baskınlık ≥ 1,5 ya da G_sentez(baskınlık) < g. Sentetik kazanç
  gerçeğinden çok iyimser: 0 dB'de 7,8–13,8 dB (gerçek eşit 2,7–11,8). Sorunlu üç Bas'ta öngörü özgünde +7,8 / +10,2 /
  +10,4 dB, gerçek −7,75 / −6,30 / −9,66. Eşit atlanan 0 kaldıkça en iyi özgün −0,16 (g = 8–9, yalnız pro-02148
  yakalanıyor). g = 11'de +0,18 ama eşit 8,54 → 6,47.
- **Sentetik güvenilirlik (eşit sentetik ayırma SDR'si, hedef tek başınayken sentetik ayırma SDR'si).** Sorunlu
  Bas'ları ayırmıyor: pro-02168 sentetik solo 39,5 dB, sentetik eşit 10,8 dB (Bach Bas'larıyla aynı aralıkta).
  Tanı (yalnız inceleme, kural değil; 8 parça): gerçek temiz kayıt tek başına ayrıldığında bu üç Bas ve pro-02091
  Bas 2 3,3–5,3 dB, pro-02212 Bas 1 6,8 dB, denetim için bakılan öbür üçü (bwv300 Bas, bwv338 Tenor, pro-02100 Tenor)
  13,6–16,7 dB. Ayırma bu seslerin kendi tınısını bozuyor; partisyondan kurulan sentetik ses bunu taşımıyor. Kayıtta
  oktav kayması yok (üç Bas'ta yazılı perdenin harmoniklerine oturan enerji %85–91).
- **Yeniden ayırma tutarlılığı** C = SDR(ayır(y), y) (8 parça × 2 koşul): pro-02033 özgün 20,1 dB, Bach'lar
  19,7–23,1. Ayırmıyor.
- **Yumuşak geçiş** α = (b − b0)/(b1 − b0), 0…1 (b0 −1…1, b1 1,5…3). Eşit koşulda baskınlığı > 0 olan 13 parçayı
  kısmen karıştırıyor: özgün ≥ 0'a en yakın −0,01 iken eşit 6,58. b0 ≥ 1,0'da eşit aynı, özgün −0,37…−0,44.

## Tam ölçüm için kuyruk komutları (ana oturum ekler)

<WT> = bu dalın worktree'si (ana oturumda birleştirildiyse ana kopya). Duman parçaları `--atla-duman` ile dışarıda (83 parça).

```
python3 scripts/olcum_kuyrugu.py ekle --dizin <WT> --ad x4-a-dev-swiftf0 --tur faktoriyel --butce-dk 30 \
  --komut "python3 scripts/x4_nota_olc.py --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --kume dev --n 0 --atla-duman --kaynaklar swiftf0 --cikti docs/olcumler/x4-a-dev.json"
```

Nota başı dedektörü (dışarıda tutulan sonuç, tur 3 modeli: 27 özellik, ±12 kare; 1. adım depodaki 20 parçalık modelle, 2. adım EĞİTİM yarısının 47
parçasıyla yeniden eğitip aynı yarıda; eşikler depodaki modelden):

```
python3 scripts/olcum_kuyrugu.py ekle --dizin <WT> --ad x4-a-nota-basi-tek-tur3 --tur faktoriyel --butce-dk 40 \
  --komut "nice -n 10 python3 scripts/x4_nota_olc.py --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --kume dev --yari tek --n 0 --atla-duman --kaynaklar swiftf0 --cikti docs/olcumler/x4-a-nota-basi-tek-tur3.json && nice -n 10 python3 scripts/x4_nota_basi.py onbellek --yari cift --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --onbellek /home/user/nota-uyumu/testdata-ozel/x4_nb_onbellek && nice -n 10 python3 scripts/x4_nota_basi.py egit --yari cift --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --onbellek /home/user/nota-uyumu/testdata-ozel/x4_nb_onbellek --gizli 16 --baglam 12 --adim 800 --cikti /home/user/nota-uyumu/testdata-ozel/x4_nb_model_cift47_tur3.json && nice -n 10 python3 scripts/x4_nota_olc.py --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --kume dev --yari tek --n 0 --atla-duman --kaynaklar swiftf0 --nb-model /home/user/nota-uyumu/testdata-ozel/x4_nb_model_cift47_tur3.json --cikti docs/olcumler/x4-a-nota-basi-tek-cift47-tur3.json"
```

Tur 4 (düzeltilmiş etiket, tur 4 `uygula_ayar`; 1. adım depodaki 20 parçalık model, 2.–3. adım EĞİTİM yarısının 47
parçasıyla iki tohumda yeniden eğitip aynı ÖLÇÜM yarısında; eğitim etiketi de düzeltilmiş, eşikler depodaki modelden.
Kuyruk #35 (tur 3) eski etiketle ölçtü; karşılaştırma için onun JSON'u `--eski-etiket` satırı sayılır):

```
python3 scripts/olcum_kuyrugu.py ekle --dizin <WT> --ad x4-a-nota-basi-tek-tur4 --tur faktoriyel --butce-dk 90 \
  --komut "nice -n 10 python3 scripts/x4_nota_olc.py --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --kume dev --yari tek --n 0 --atla-duman --kaynaklar swiftf0 --cikti docs/olcumler/x4-a-nota-basi-tek-tur4.json && nice -n 10 python3 scripts/x4_nota_basi.py onbellek --yari cift --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --onbellek /home/user/nota-uyumu/testdata-ozel/x4_nb_onbellek && for t in 0 1; do nice -n 10 python3 scripts/x4_nota_basi.py egit --yari cift --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --onbellek /home/user/nota-uyumu/testdata-ozel/x4_nb_onbellek --gizli 16 --baglam 12 --adim 800 --tohum \$t --cikti /home/user/nota-uyumu/testdata-ozel/x4_nb_model_cift47_tur4_t\$t.json && nice -n 10 python3 scripts/x4_nota_olc.py --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --kume dev --yari tek --n 0 --atla-duman --kaynaklar swiftf0 --nb-model /home/user/nota-uyumu/testdata-ozel/x4_nb_model_cift47_tur4_t\$t.json --cikti docs/olcumler/x4-a-nota-basi-tek-cift47-tur4-t\$t.json || exit 1; done"
```

Yalnız `onnxruntime`, `numpy`, `scipy` ister (sistem Python'unda var). `swift-f0` paketi yoksa depodaki aynı model
(`core/src/jvmTest/resources/swiftf0/model.onnx`, sha256 6385e8c2…) kullanılır. FCPE kolu torch ister, sistem Python'unda
yok: torch + torchfcpe kurulu bir sanal ortamla `--kaynaklar swiftf0,fcpe` (ayrı iş, `--cikti docs/olcumler/x4-a-dev-fcpe.json`).
Tahmini süre: aynı komut sistem Python'uyla 10 duman parçasında 20 sn duvar süresi sürdü (yük 14 iken). 83 parça
için ≈ 3 dk. Sistem Python'u ve depodaki model ile duman sonuçları: F1 aynı, RPA %95,61 (pip paketiyle %95,56; ORT
sürüm farkı).

(B), dev tek sıralı yarının tamamı (46 parça; eşlikli ve prosedürel parçalar dahil), iki koşul. Yalnız numpy ister.
Tahmini süre tek iş parçacığında ~40–60 dk:

```
python3 scripts/olcum_kuyrugu.py ekle --dizin <WT> --ad x4-b-dev-tek --tur faktoriyel --butce-dk 90 \
  --komut "OMP_NUM_THREADS=1 python3 scripts/x4_ayirma.py --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --yari tek --yontem karisim,irm,mevcut,yeni --kosul esit,ozgun --cikti docs/olcumler/x4-b-dev-tek.json"
```

(B) tur 2 (`eslik_tek` varsayılan), dev tek yarının tamamı, iki koşul; karışım ve IRM değişmediği için yalnız `yeni`
(karşılaştırma `x4-b-dev-tek.json` ile). Tahmini süre tek iş parçacığında ~35–50 dk:

```
python3 scripts/olcum_kuyrugu.py ekle --dizin <WT> --ad x4-b-dev-tek-tur2 --tur faktoriyel --butce-dk 75 \
  --komut "OMP_NUM_THREADS=1 nice -n 10 python3 scripts/x4_ayirma.py --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --yari tek --yontem karisim,yeni --kosul esit,ozgun --cikti docs/olcumler/x4-b-dev-tek-tur2.json"
```

(B) tur 3 (K-047 b atlama, eşik 1,5 dB), dev tek yarının tamamı, iki koşul, yalnız `yeni` (satırlarda `artis_ham`
atlamasız, `artis` atlamalı; özetlerde `atlanan`, `bozulan_oran`). Parça başına iki ayırma + sentez. Dev çift yarı
(47 parça, iki koşul) `--paralel 3` ile makine yükü 17–20 iken ~90 dk sürdü; boş makinede ~25–35 dk beklenir:

```
python3 scripts/olcum_kuyrugu.py ekle --dizin <WT> --ad x4-b-dev-tek-tur3 --tur faktoriyel --butce-dk 120 \
  --komut "OMP_NUM_THREADS=1 nice -n 10 python3 scripts/x4_ayirma.py --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --yari tek --yontem yeni --kosul esit,ozgun --paralel 3 --cikti docs/olcumler/x4-b-dev-tek-tur3.json"
```

(B) tur 4 (baskın yolda α = 0,6 geri katma; varsayılan ayar), dev tek yarının tamamı, iki koşul, yalnız `yeni`. Tur 3
işinin yerine geçer: satırlardaki `artis_ham` (atlamasız) ve `atlandi` (baskın yol) ile tur 3 (α = 1) sonucu da aynı
koşudan çıkar (baskın satırda artış 0). Süre tur 3 ile aynı (dev çift yarı `--paralel 3`, yük 7–8 iken ~45 dk):

```
python3 scripts/olcum_kuyrugu.py ekle --dizin <WT> --ad x4-b-dev-tek-tur4 --tur faktoriyel --butce-dk 120 \
  --komut "OMP_NUM_THREADS=1 nice -n 10 python3 scripts/x4_ayirma.py --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --yari tek --yontem yeni --kosul esit,ozgun --paralel 3 --cikti docs/olcumler/x4-b-dev-tek-tur4.json"
```

## Açık kalanlar

- Tam ölçüm (yukarıdaki kuyruk işi); parti başına ve blok başına tablolar.
- Nota başı dedektörü: hızlı denemede (20 + 20 parça) F1 %78,1 → %95,3; tam ölçüm (ÖLÇÜM yarısının duman dışı 42
  parçası) ve EĞİTİM yarısının tamamıyla (47 parça) yeniden eğitim kuyrukta (aşağıda). %98 için kalan: düşük SNR'de
  perde değişimli notanın başı, vibrato/yankı sahte bölmesi.
- (B) kod ve dev duman ölçümü yapıldı (yukarıda). Açık kalanlar: dev tek yarının tamamı (kuyruk), DTW hizalamasıyla
  (gerçekçi) koşul, M-X4.4 (ayrılmış partiyle puanlama), Kotlin süre/bellek (M-X4.8), test kümesi (kilometre taşında
  bir kez). (C) birleştirici E2 külliyatını yeniden üretmeyi ister.
- S25+'ta gerçek süre ve bellek (CIHAZ-KONTROL); 3–6 kat varsayımı doğrulanmadı.
- PESTO'nun kendi ONNX betiği ve CREPE'nin Viterbi çözücüsü denenmedi (ikisi de süre/boyutta SwiftF0'ın gerisinde).
- RMVPE: ağırlık lisansı netleşirse yalnız çevrimdışı "altın referans" olarak ölçüme girebilir.

---

# Kaynak taraması (ilk sürüm, 03.12.2026)

## Yöntem ve güvenilirlik notu

- Kod lisansları, deponun **LICENSE dosyasından** okundu (`raw.githubusercontent.com/<depo>/HEAD/LICENSE`, 03.12.2026).
  README'deki lisans rozeti esas alınmadı. LICENSE dosyası olmayan depolar ayrıca belirtildi.
- Dosya boyutları depodaki dosyanın HTTP `content-length` değerinden ya da GitHub sürüm sayfasından alındı. İlk sürümde model dosyası indirilmedi. Gece güncellemesinde lisansı uygun olanlar (SwiftF0, FCPE, CREPE, PESTO) pip paketleriyle yalnız scratch'e kuruldu. Ölçümler yukarıda.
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

## İlk öneri: faktöriyel deneye girecek adaylar (lisans önce; güncel öneri yukarıda "Önerilen yollar")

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
