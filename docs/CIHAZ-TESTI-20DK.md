# 20 dakikalık cihaz testi

Bu plan, otomatik testlerin yapamadığı şeyleri senin cihazlarında sınar: Galaxy S25+, Galaxy Tab S10+ ve MacBook Air M4. Her adımı yap, ne görmen gerektiğine bak, sonucu "Sonuç" sütununa yaz (✔ ya da ✘ ve kısa not). Bitince bu dosyanın doldurulmuş hâlini ya da ekran görüntüsünü bana gönder. ✘ olan her madde bir sonraki oturumda düzeltilir.

Ayrıntılı uzun liste `docs/CIHAZ-KONTROL.md`'de. Bu plan onun en önemli kısmı, 20 dakikaya sığacak biçimde.

## Hazırlık (2 dakika, testten önce)

- S25+'a son önizleme APK'yı kur. Bağlantı `PROGRESS.md`'nin başında ya da sürüm sayfasında: https://github.com/iwillcodesomething/nota-uyumu/releases (en üstteki "önizleme").
- Kızılcıklar PDF'i ve bas çalışma sesi telefonda olsun (WhatsApp'tan kendine göndermen yeter).
- Kablolu ya da Bluetooth bir kulaklık, bir de Tab S10+ yanında olsun.
- Kronometreyi aç.

## 1. Galaxy S25+ (asıl cihaz), 10 dakika

| # | Şunu yap | Şunu görmelisin | Sonuç |
|---|---|---|---|
| 1.1 | APK'yı aç, kur, uygulamayı aç | Kitaplık açılır, "Yenilikler" penceresi bir kez çıkar | |
| 1.2 | **Eser hazırla**, Kızılcıklar PDF'ini seç. Kronometreye bak | "Nota okunuyor" ilerlemesi; eser sayfası açılır. **Sayfa başına süreyi yaz** (toplam süre ÷ sayfa sayısı) | |
| 1.3 | Eser sayfasında formu aç (tekrar ve D.S. bilgisi) | Form sade cümleyle yazılı (ör. "1–4 iki kez, D.S. al Coda"). Notadakiyle aynı mı? Değilse düzelt ve kaydet | |
| 1.4 | **Çalışma sesini seç**, bas kaydını seç | "Kayıt notayla eşleştiriliyor"; düzeltme ekranı açılır | |
| 1.5 | Kırmızı notaları **Sonraki kırmızı nota** ile gez, öneri varsa uygula | **Elle düzelttiğin nota sayısını yaz** | |
| 1.6 | **Koro Paketi olarak paylaş**, WhatsApp'ta kendine gönder | Paket gider | |
| 1.7 | WhatsApp'ta gönderdiğin pakete dokun, **Birlikte aç**, **Nota Uyumu** | Eser kitaplıkta; aynı paketi ikinci kez açınca çoğalmaz | |
| 1.8 | Kulaklık tak, Bas partisini **Söyle** (bir bölüm yeter) | Canlı perde şeridi; sonunda puan. **Puanı ve gri ölçü oranını yaz** (gri: "Kayıt burada notaya tam oturmadı") | |
| 1.9 | Kulaklığı çıkar, sessiz odada aynı bölümü **Söyle** (hoparlörle) | Önce kısa bir tarama sesi, sonra "Hoparlör modu: Hazır". **Puanı yaz**. Kulaklıklı puanla farkı 5'ten az olmalı | |
| 1.10 | Gelişmiş ayarlar, **Gecikmeyi ölç** (kulaklıksız, sessiz oda) | Yaklaşık 7 saniye bip; "Gecikme … ms ölçüldü". **Değeri yaz** (beklenen 80–200 ms) | |
| 1.11 | 1.9'un sonuç ekranında **Nota nota ayrıntıyı dışa aktar (CSV)**, bana gönder | CSV'nin ilk satırında `islemci_orani` (işlem yükü) ve `cihaz` yazar | |

## 2. Galaxy Tab S10+, 3 dakika

| # | Şunu yap | Şunu görmelisin | Sonuç |
|---|---|---|---|
| 2.1 | APK'yı kur, 1.6'daki paketi WhatsApp'tan aç | Eser açılır | |
| 2.2 | Tableti dik ve yatay tut, eser ve söyleme ekranına bak | Yazılar kesilmez, düğmeler üst üste binmez, nota şeridi ekranı doldurur | |
| 2.3 | Bölünmüş ekran: WhatsApp ile Nota Uyumu'nu yan yana aç, **Dinle** | İkisi de çalışır, ses kesilmez | |

## 3. İki cihazla hoparlör testi, 3 dakika

S25+ uygulamayı çalıştırır, Tab S10+ "test koristi" sesini çalar (koristin yerine geçer).

| # | Şunu yap | Şunu görmelisin | Sonuç |
|---|---|---|---|
| 3.1 | `docs/cihaz-testi/test-koristi-soprano.wav` dosyasını tablete al (GitHub'da dosyaya dokun, indir) | Dosya tablette | |
| 3.2 | S25+'ı masaya koy, tableti 30–50 cm yanına, hoparlörü telefona dönük. S25+'ta Isınma Korali, Soprano, **Söyle** | Tarama sesi, sonra ön sayım | |
| 3.3 | Ön sayımın **ilk vuruşunda** tablette dosyayı çal | Telefon öbür partileri çalar, tablet sopranoyu söyler | |
| 3.4 | Sonuç ekranında **CSV** dışa aktar, bana gönder | Beklenen değerler `docs/cihaz-testi/beklenen.md`'de; sonucu ben karşılaştırırım | |

## 4. MacBook Air M4: Safari ve iOS Simülatörü, 5 dakika (iPhone yerine)

iPhone ve ücretli Apple Developer hesabı yok; bu yüzden iPhone yerine Mac'teki ücretsiz araçlar kullanılır.

**Bir kez kurulum (testten önce, internet hızına göre 30–60 dakika):**
1. Mac'te **App Store**'u aç, **Xcode**'u ara, **Al / Yükle**'ye bas. İndirme yaklaşık 3–4 GB, kurulu hâli 10 GB'tan fazla yer kaplar.
2. Xcode'u bir kez aç, lisansı kabul et. "Platforms" sorulursa **iOS**'u seç (iOS simülatörü ayrıca yaklaşık 7–8 GB iner).
3. Simülatörü açmak için: Xcode menüsünde **Open Developer Tool → Simulator**. Açılan pencerede **File → Open Simulator → iPhone 16** (ya da listedeki herhangi bir iPhone).

Ücretli hesap gerekmez; simülatörde Safari ücretsiz çalışır.

| # | Şunu yap | Şunu görmelisin | Sonuç |
|---|---|---|---|
| 4.1 | Mac'te **Safari**'de https://iwillcodesomething.github.io/nota-uyumu/ aç | Kitaplık açılır | |
| 4.2 | 1.6'daki paketi Mac'e al (WhatsApp Web ya da AirDrop), **Koro Paketi aç** ile seç, **Dinle** | Ses dokunuştan hemen sonra başlar | |
| 4.3 | Safari'de **Söyle**, mikrofon izni ver, bir bölüm söyle | Canlı şerit, sonunda puan | |
| 4.4 | Simülatördeki iPhone'da Safari'yi aç, aynı adrese git; paylaş simgesi, **Ana Ekrana Ekle** | Ana ekranda Nota Uyumu simgesi; simgeden tam ekran açılır | |
| 4.5 | Paketi Mac'ten simülatör penceresine **sürükle bırak** (Dosyalar'a kaydedilir); uygulamada **Koro Paketi aç**, **Göz At**, dosyayı seç | Dosya seçilebilir, eser açılır | |
| 4.6 | Simülatörde **Dinle** | Ses Mac'in hoparlöründen gelir | |

**Simülatörün sınırları:** WhatsApp simülatörde kurulamaz (paket sürükle bırakla verilir). Mikrofon olarak Mac'in mikrofonu kullanılır; gerçek iPhone'daki gecikme, kulaklık algılama ve "sessize alma anahtarı" davranışı simülatörde sınanamaz. Bunlar için bir koristin gerçek iPhone'da `docs/CIHAZ-KONTROL.md` C bölümünü denemesi gerekir.

## 5. Uzaktan gerçek cihaz (isteğe bağlı)

Yapmazsan iş durmaz; bu kısım atlanır. Adımlar `PROGRESS.md` "EKREM'İN YAPMASI GEREKENLER"de.

- **Firebase Test Lab** (Google, ücretsiz Spark planı: günde sınırlı sayıda gerçek cihaz testi): uygulamanın otomatik testleri gerçek bir Samsung'da koşar.
- **BrowserStack açık kaynak programı:** açık kaynak projelere ücretsiz gerçek iPhone ve Android erişimi verir; başvuru gerekir.

## Sonuçları gönder

Bu dosyanın doldurulmuş hâlini, 1.11 ve 3.4'teki iki CSV'yi ve varsa ekran görüntülerini bana gönder. 1.2 (sayfa başına okuma süresi) ve 1.11 (işlem yükü) değerleri `docs/UYUM.md`'deki #93 ve #94 maddelerini kapatır.
