# 5.562'den sonraki imzalı sürüme hazırlık

Durum (19.12.2026): yayındaki imzalı sürüm **5.562** (main, 0ab6e658). Sonraki imzalı sürüm, taslak PR zinciri
(#27 → #28 → #29 → #30 → #31 → #32 → sonrakiler) Ekrem'in "birleştir" demesiyle sırayla main'e birleştirilince CI'ın
main'de ürettiği **5.N** olacak (N yeni çalıştırma numarası; deneme numarası değil). Bu belge bir öneridir: birleştirme,
etiket ve yayın yalnız Ekrem'in sözüyle.

Cihazda doğrulanmamış hiçbir madde "tamam" sayılmaz. Saha testi: [S25-SAHA-TESTI.md](S25-SAHA-TESTI.md).

## 1. Kod farkı (5.562 → deneme.576)

Ürün kodunda değişen yerler (belgeler, ölçüm notları ve testler dışında):

| Yer | Ne değişti | Neden (karar) |
|---|---|---|
| `core/CanliNotaSayaci.kt` (yeni) | Söyle ekranında geçen notanın canlı rengi ayrı sınıfta: sessiz kare sayılmaz, vibrato ortalanır, kısa nota kırmızı yerine gri, kulaklıktan sızan öbür parti ve elektrik uğultusu renge girmez | K-119, K-120, K-123, K-126, K-128, K-129 |
| `core/KapiPartiUyumu.kt` (yeni) | Söyle sonrası ölçümde, ses kapısının attığı ama partinin perdesine oturan kareler geri alınır (hızlı sözlü bölümde puansız nota azalır) | K-124 |
| `core/DuzeyDengeleme.kt` (yeni) | Söyle sonrası ses kapısına giden kayıt, en gür yeri −20 dBFS olacak şekilde (en çok +24 dB) yükseltilir; kısık kayıtta doğru notalar gri kalmaz | K-130 |
| `core/SoyleSonrasiOlcum.kt` | K-124 ve K-130 ayarları ürüne bağlandı | K-124, K-130 |
| `core/Scoring.kt` | Ölçüme pencere düzeyi (`duzey`) ve kapı öncesi perde (`kapiOncesi`) eklendi | K-123, K-124 |
| `core/CanliSwiftGirdi.kt`, `core/HedefliOlcer.kt` | Düzey hesaplanır; kapının attığı karenin perdesi saklanır | K-123, K-124 |
| `app/audio/PracticeEngine.kt` | Kare düzeyi (ses iş parçacığında, pencere başına bir toplam); kulaklık mikrofonu seçimi | K-123, K-131 |
| `app/audio/MikrofonYolu.kt` (yeni) | Kulaklık bağlıyken onun mikrofonu (kablolu/USB doğrudan; Bluetooth Android 12+ iletişim aygıtı) | K-131 |
| `app/ui/UiDurumlari.kt`, `AppViewModel.kt` | Canlı renk sayacı ve eşlik notaları oturuma verilir | K-119, K-123 |
| `app/ui/PracticeScreen.kt`, `PieceScreen.kt`, `strings.xml`, `data/Library.kt` | Söyle ekranında "Mikrofon: …" satırı; Ayarlar'da "Kulaklık mikrofonunu kullan" | K-131 |
| `web/…/WebCore.kt` | Web aynı canlı renk sınıfını kullanır (düzey bilinmediği için K-123 kuralı webde yok) | K-119 |

Değişmeyenler: oynatma saati, eşlik sentezi, gecikme telafisi (`latencySec`), puan formülü, kayıt biçimi, imza anahtarı.

## 2. Regresyon riskleri (öncelik sırasıyla)

1. **Bluetooth kulaklık mikrofonu (K-131).** Açıkken kulaklık telefon görüşmesi bağlantısına geçer: eşlik dar bantlı
   duyulur, ses gecikmesi değişebilir (Söyle sonrası hizalama ve canlı renk gecikmesi), dar bantta (8 kHz) Bas
   temel frekansı (≈ 87–175 Hz) kesilir ve oktav kararı zorlaşabilir. Ölçülmedi; saha testinde ilk bakılacak yer.
   Kaçış yolu: Ayarlar > "Kulaklık mikrofonunu kullan" kapalı.
2. **Söyle sonrası kapı (K-124, K-130).** Kulaklıktan sızan ses varken, korist sustuğu bir notada kapının attığı sızıntı
   kareleri geri alınıp nota gri yerine kırmızı görünebilir; tamamen sessiz bir kayıtta kapı girişi +24 dB'e kadar
   yükseltilir. İkisi de yalnız sentetik sesle ölçüldü.
3. **Canlı parti ayrımı (K-123).** Kısık (RMS < 0,005) ve tam öbür partinin perdesinde söylenen yanlış nota canlı renkte
   gri kalır; sonuç ekranı yakalar. Bilinen ödün.
4. **Bas notası ile şebeke uğultusu (K-128/K-129).** 100/150/200 Hz'e yakın notada 35–50 c kayık ve 1,2 sn'den uzun
   düz söylenen yanlış nota canlı renkte gri kalabilir; uğultu anlaşılınca o notanın önceki renkleri geri alınır.
5. **Arayüz yükü.** Canlı renk sayacı notanın bütün karelerini saklar ve her çizimde sıralar (5.562'de sayaç O(1) idi).
   Oturum başına sınırlı (10 dk ≈ 1–2 MB), oturumla birlikte bırakılır: sızıntı değil, ama uzun eserde 120 Hz ekranda
   takılma ya da pil yükü ihtimali. Emülatörde 30 dk `UzunOturumTest` bellek raporu var; pil yalnız cihazda.

Senkron (oynatma–mikrofon zaman ilişkisi) ve gecikme telafisi kodu değişmedi; tek dolaylı etki 1. maddedeki Bluetooth
yolu.

## 3. Sürüm notları

`app/src/main/assets/yenilikler.txt` başına "Sürüm 5, aralık güncellemesi" bölümü eklendi (main'de sürüm gövdesi bu
dosyadan çıkar). Telefonda doğrulanmayan her şey orada "Telefonda henüz denenmedi" başlığıyla açıkça yazılı.

Bu sürüme girmeyen: ortam sesine göre otomatik sessizlik eşiği denendi, korist hiç söylemezken uzaktan konuşmayı
ayıramadığı için geri alındı (Y-249). Kısık söyleyişte kalan gri (dinamikli söyleyişte ≈ %3) üzerinde çalışılmadı.

## 4. Yükseltme adımları (Ekrem "birleştir" deyince)

1. Taslak PR'ların CI'ı yeşil mi bak; hepsini sırayla hazır (draft değil) yap.
2. Sırayla birleştir: #27 (main'e), ardından her biri bir öncekinin dalına bağlı olduğu için #28 … #32 ve sonrakiler.
   GitHub bir PR birleşince sonrakinin tabanını main'e çevirir; her birleştirmeden sonra o PR'ın CI'ının yeşil kaldığını gör.
3. `yenilikler.txt` 3. bölümdeki taslağın cihazda doğrulanan maddeleriyle güncellenmiş olsun (son PR'da).
4. main'de CI: testler, imzalı release APK (`KEYSTORE_BASE64` ile, apksigner doğrulaması ve boyut denetimi), `v5.N`
   etiketi ve "Nota Uyumu 5.N" sürümü otomatik. N = çalıştırma numarası; sürüm kodu 1000 + N.
5. Koristler APK'yı sürümler sayfasından indirip 5.562 ya da herhangi bir deneme sürümünün üzerine kurar: aynı imza,
   daha yüksek sürüm kodu, kaldırmak gerekmez, kitaplık ve kayıtlar kalır.
6. Geri dönüş: 5.562'yi yeniden kurmak mümkün değil (sürüm kodu düşük, Android reddeder; kaldırıp kurmak kitaplığı siler).
   Sorun çıkarsa main'de geri alma PR'ı açılır, CI yeni ve daha yüksek numaralı bir sürüm üretir.
