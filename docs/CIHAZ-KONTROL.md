# Gerçek cihaz kontrol listesi (S25+ ve iPhone Safari)

Bu liste, otomatik testlerin yapamadığı şeyleri gerçek telefonda doğrulamak içindir. Her maddeyi dene, sonucu yanına yaz (✔ / ✘ + kısa not). ✘ olan maddeyi bir sonraki oturumda düzeltmek için `PROGRESS.md`'ye ekle.

Otomatik olarak sınananlar (her gönderimde, GitHub Actions):
- Çekirdek testleri JVM'de ve JavaScript'te (`:core:jvmTest`, `:core:jsTest`)
- Paket gidiş-dönüş (Kotlin yazar → Kotlin okur; test paketi → web saklar → aynı nota)
- Web: paket açma, dinleme, sahte mikrofonla söyleme ve puan, yanlış söyleyişte düşük puan, sonuç kartı, çevrimdışı açılış (masaüstü ve telefon boyutunda Chromium)
- Android: derleme; emülatörde OMR, PDF, kayıt, eşleştirme ve çalma testleri (`cihaz-testi.yml`)

## A. Ekrem — S25+ (eser hazırlama), hedef: 10 dakika

Hazırlık: koronun bir PDF notası + en az bir parti çalışma sesi (ör. bas). Kronometre başlat.

| # | Adım | Beklenen | Sonuç |
|---|------|----------|-------|
| A1 | Uygulamayı aç → **Eser hazırla** → PDF'i seç | "Nota okunuyor" ilerlemesi; birkaç dakika içinde eser sayfası açılır, üstte "adım 2 / 4" bandı | |
| A2 | **Çalışma sesini seç** → bas kaydını seç | "Kayıt notayla eşleştiriliyor"; bitince düzeltme ekranı açılır | |
| A3 | Düzeltme ekranında partiler arasında geç | Her partide kırmızı nota sayısı parantez içinde görünür | |
| A4 | **Sonraki kırmızı notaya git** → öneri varsa **uygula** | Nota yeşile döner; sayaç azalır | |
| A5 | Bir notada ½ ses ↑/↓, Oktav, Süre ×2 / ÷2, Sil, Sonrasına ekle, Geri al | Hepsi çalışır; geri al son değişikliği geri alır | |
| A6 | **Kaydet** | "Düzeltmeler kaydedildi", eser sayfası "adım 4 / 4" | |
| A7 | **Koro Paketi olarak paylaş** → paket adı yaz → başka eser de seç → çalışma sesi ekli → oluştur | Paylaşım penceresi açılır; WhatsApp'ta kendine (ya da test grubuna) gönder | |
| A8 | Paylaş → **MusicXML olarak paylaş** → bilgisayarda MuseScore ile aç | Partiler, ölçüler, sözler doğru; tenor sekizlik sol anahtarında | |
| A9 | Toplam süre | ≤ 10 dakika | |

## B. Korist — Android (S25+ ya da başka Android)

| # | Adım | Beklenen | Sonuç |
|---|------|----------|-------|
| B1 | WhatsApp'ta türü NOTAUYUMU olan dosyaya dokun → **Birlikte aç** → **Nota Uyumu** | Uygulama açılır, eser(ler) kitaplığa eklenir. Nota Uyumu listede yoksa not et (hangi WhatsApp sürümü) | |
| B1b | Eski bir `.nuk` paketi | Aynı biçimde açılır | |
| B2 | Aynı paketi ikinci kez aç | Eserler çoğalmaz, güncellenir; en iyi skorlar kalır | |
| B3 | Partini seç → **Dinle** | Kendi partin öne çıkar; çalışma sesi notayla eş zamanlı çalar | |
| B4 | Kulaklık tak → **Söyle** | Canlı perde şeridi, cent göstergesi; sonunda yüzde | |
| B5 | Sonuç → **Sonucumu şefe gönder** | Kart görseli WhatsApp'a gider: eser, parti, yüzde, en zor 3 ölçü, tarih | |
| B6 | Uçak modunda uygulamayı aç ve söyle | İnternetsiz çalışır | |

| B7 | Piyanolu bir eseri (ör. J'entends) aç → partiler | Piyano listede değil; altta "Piyano eşliği de okundu" notu; Ses bölümünde **Piyano eşliği** kaydırıcısı | |
| B8 | Piyano eşliği kaydırıcısını aç → **Dinle** | Piyano kısık sesle çalar; **Söyle** sonucunda piyano puana girmez | |
| B9 | Çalışma sesli bir eser → Tempo **%70** → **Dinle** | Kayıt yavaşlar, ses kalınlaşmaz; notalar kayıtla birlikte akar | |
| B10 | Kayıtla eşleştirilmiş eser → Tempo satırı | "Kayıttaki tempo, %100" yazar (eser ve çalışma ekranında); ritardando ve fermatalarda şerit kayıtla birlikte yavaşlar | |
| B11 | Kulaklığı çıkar, sessiz oda → Gelişmiş ayarlar → **Gecikmeyi ölç** | Yaklaşık 7 sn bip; "Gecikme … ms ölçüldü" (S25+ için beklenen 80–200 ms). Değeri not et | |
| B12 | Uygulamayı güncelledikten sonra ilk açılış | **Yenilikler** penceresi bir kez çıkar | |
| B13 | Hakkında → **Sorun bildir** | Paylaşım ekranında sürüm, model ve son iletiler; ses kaydı yok | |

## C. Korist — iPhone Safari (web oynatıcı)

Adres: `https://iwillcodesomething.github.io/nota-uyumu/`

| # | Adım | Beklenen | Sonuç |
|---|------|----------|-------|
| C1 | Safari'de adresi aç | Kitaplık ekranı; "Ana ekrana ekle" ipucu | |
| C2 | Paylaş → **Ana Ekrana Ekle** → simgeden aç | Tam ekran açılır, adres çubuğu yok | |
| C3 | WhatsApp'ta NOTAUYUMU dosyası → paylaş → **Dosyalar'a Kaydet**; uygulamada **Koro Paketi aç** → **Göz At** → dosyayı seç | Dosya gri değil, seçilebilir; eser(ler) açılır | |
| C4 | Partini seç → **Dinle** | Ses dokunuştan hemen sonra başlar; kendi partin önde. Sessize alma anahtarı açıkken de ses gelmeli (gelmiyorsa not et) | |
| C5 | Kulaklık tak, "Kulaklık takılı"yı aç → **Söyle** | Mikrofon izni sorulur (ilk sefer); şerit ve cent göstergesi canlı | |
| C6 | Söyle bitince | Yüzde, ölçü ölçü sonuç, zor ölçüler; bir ölçüye dokununca o ölçü seçilir | |
| C7 | **Sonucumu şefe gönder** | iOS paylaşım sayfası açılır, kart WhatsApp'a gider | |
| C8 | Uçak modu → simgeden aç → eseri dinle/söyle | Çalışır | |
| C9 | Kulaklığı çıkar → Gecikme ayarı → **Gecikmeyi ölç** | "Gecikme … ms ölçüldü"; değeri not et. AirPods'la çalışacaksan elle artır (genelde 250–350 ms) | |
| C10 | Tempo **%70** → **Dinle** (çalışma sesli eser) | Kayıt yavaşlar, ses kalınlaşmaz | |
| C11 | Alttaki **Yenilikler** ve **sorun bildir** bağlantıları | Yenilikler metni; rapor paylaşım sayfası (ya da panoya kopyalandı) | |

## iOS dikkat noktaları (bilinen)

- **Ses yalnızca dokunuşla başlar.** Uygulama, ses bağlamını "Dinle"/"Söyle" dokunuşunun içinde başlatır.
- **Sessize alma anahtarı:** iOS 17 ve sonrasında Web Audio sesi, telefon sessizdeyken kısılabilir. Uygulama `navigator.audioSession.type = "playback"` (iOS 16.4+) ayarlar; eski sürümlerde sessiz anahtarını kapatmak gerekir.
- **Mikrofon açıkken hoparlör kısılır:** iOS, kayıt sırasında sesi "play-and-record" moduna alır; hoparlör sesi düşer ya da ahizeye geçebilir. Kulaklık önerilir. Kulaklık yoksa "Kulaklık takılı" kapalı kalsın: kendi partin çalınmaz, mikrofon yalnızca seni duyar.
- **Mikrofon izni** site başına sorulur; ana ekrana eklenmiş uygulama ile Safari ayrı izin isteyebilir.
- **Depolama:** Safari, uzun süre (7 gün) açılmayan sitelerin verisini silebilir; ana ekrana eklenen uygulamada bu kural uygulanmaz. Bu yüzden koristlere **ana ekrana ekle** önerilir. Uygulama ayrıca kalıcı depolama ister (`navigator.storage.persist`).
- **Bluetooth gecikmesi:** AirPods ve benzerlerinde 200–350 ms gecikme olur; gecikme telafisi ayarı bunun için var.

## D. Hoparlörle puanlama: iki telefonlu test (Ekrem)

Amaç: kulaklık olmadan, telefon hoparlöründen öbür partiler çalarken koristin sesinin doğru değerlendirildiğini
gerçek cihazla ölçmek. Perdeleri ve hataları bilinen bir "test koristi" dosyası kullanılır.

Gerekenler: Telefon A (Nota Uyumu yüklü, kulaklık **takılı değil**), Telefon B (herhangi bir telefon, müzik
çalabilen), `docs/cihaz-testi/test-koristi-soprano.wav` (B'ye WhatsApp'la gönder), `docs/cihaz-testi/beklenen.md`.

| # | Adım | Beklenen | Sonuç |
|---|------|----------|-------|
| D1 | A'yı masaya koy, B'yi A'nın 30–50 cm yanına, hoparlörü A'ya dönük koy. Sessiz bir oda | | |
| D2 | A: Kitaplık → Isınma Korali → Soprano → **Söyle** | Önce kısa bir "tarama" sesi (yaklaşık 2 sn), sonra "Hoparlör modu: Hazır" yazar, ön sayım başlar | |
| D3 | A'nın ön sayımının **ilk vuruşunda** B'de dosyayı oynat | B'deki "korist" A'nın çaldığı öbür partilerle birlikte söyler | |
| D4 | Bitince A'da sonuç ekranı → **Nota nota ayrıntıyı dışa aktar (CSV)** → bana gönder | CSV'de her nota için "değerlendirildi" ve "puan" | |
| D5 | Aynısını A'nın ses düzeyi orta ve en yüksekte tekrarla (D2–D4), bir de yankılı bir odada | Ses çok yüksekse "Ses yüksek, biraz kıs" yazabilir | |
| D6 | A'ya kablolu kulaklık tak, D2'yi tekrarla | "Kulaklık algılandı"; olağan değerlendirme | |
| D7 | Kulaklıksız D2'yi başlat; şarkı sürerken kulaklığı tak (ya da Bluetooth kulaklığı bağla) | Durum satırı "Ses yolu değişti: puan için baştan başlat" olur; bitince puan yerine bu mesaj çıkar | |
| D8 | Gürültülü bir ortamda (TV ya da sohbet açık) D2–D3 | "Ortam gürültülü: puan için kulaklık tak"; bitince puan gösterilmez | |
| D9 | D2–D4'ü orta seviye bir Android'de de tekrarla (varsa) | CSV'nin ilk satırında `islemci_orani` ve `cihaz` yazar: işlemci yükü (0,05 = sesin %5'i kadar işlem süresi) | |

Değerlendirme: `beklenen.md`'deki ✓ notalar "puan ≥ 0,5", ✗ notalar "puan < 0,5" olmalı (değerlendirilmeyenler
hariç). CSV'nin ilk satırı kalibrasyonu (gecikme, yankı, oda, bozulma, gürültü) ve işlemci yükünü içerir; ses
kaydı içermez. Sonuçları gönderince eşikleri gerçek veriye göre ayarlayacağım.

## E. Arka planda ve kapalıyken çalışma — S25+ (EK2 E4)

Otomatik karşılığı emülatörde koşar (`ArkaPlanCihazTest`, `scripts/arkaplan_senaryosu.sh`); bu adımlar gerçek
Samsung'un pil yönetimi ve kilit ekranı içindir.

| # | Adım | Beklenen | Sonuç |
|---|------|----------|-------|
| E1 | Bir eser → **Dinle** → yan tuşla ekranı kilitle, 2 dakika bekle | Çalma sürer. Kilit ekranında eser adı, oynat/duraklat, ölçü geri/ileri ve hız düğmesi | |
| E2 | Kilit ekranında duraklat → oynat → ölçü ileri ×2 → hız düğmesi | Hepsi çalışır; ölçü atlayınca çalma o ölçüden sürer; hız %90, %80, %70, %100 sırasıyla değişir | |
| E3 | Dinle sürerken kulaklığı çıkar; Bluetooth kulaklıkta çal/duraklat tuşuna bas | Kulaklık çıkınca duraklar; Bluetooth tuşu oynatır/duraklatır | |
| E4 | Dinle sürerken uygulamayı son uygulamalardan kaydırıp kapat → yeniden aç → eseri aç | Çalma durmuş, bildirim kalkmış; eser kalınan ölçüden açılır ("Kaldığın yerden: N. ölçü" notu) | |
| E5 | Kulaklık tak → **Söyle** → ekranı kilitle → eserin sonuna kadar söyle | Bildirimde "Kayıt yapılıyor" ve **Kaydı durdur**; bitince açınca puan ekranı. Kayıt kesintisiz | |
| E6 | Söyle sürerken bildirimden **Kaydı durdur** | Mikrofon kapanır (durum çubuğunda yeşil nokta söner) | |
| E7 | Söyle sürerken uygulamayı kaydırıp kapat → yeniden aç | "Yarım kalan çalışma" sorulur; **Gör** ile söylenen kısmın sonucu açılır, **Sil** ile kayıt silinir | |
| E8 | Telefonu yeniden başlat; uygulamayı açmadan bekle | Mikrofon hiçbir zaman açılmaz (yeşil nokta yok) | |
| E9 | 4 sayfalık PDF → **Eser hazırla** → hemen ana ekrana dön, uygulamayı kaydırıp kapat | Bildirimde "Nota okunuyor" ve sayfa sayısı; bitince "Eser hazır" bildirimi; açınca eser kitaplıkta | |
| E10 | E9'u tekrarla, okuma sürerken Ayarlar → Uygulamalar → Nota Uyumu → **Durmaya zorla** → uygulamayı aç | Okuma kaldığı sayfadan sürer, eser tek kez eklenir | |
| E11 | Ayarlar → **Arka planda kesintisiz çalışma** kartı → **Pil ayarını aç** | Uygulama bilgisi ya da pil ekranı açılır; "Kısıtsız" seçip dönünce kart durumu güncellenir. Uygulama izin penceresi açmaz | |
| E12 | Açık bir eser → **Parti kaydı ekle** → 2–3 dakikalık kayıt seç → hemen yan tuşla ekranı kilitle, 2 dakika bekle → aç | Bildirimde "Parti kaydı ekleniyor" ve ilerleme; ekran kapalıyken sürer. Açınca kaydın özeti ("… partisi eklendi") ya da parti sorusu | |
| E13 | E12'yi tekrarla; kayıt seçilince uygulamayı son uygulamalardan kaydırıp kapat | Bildirim sürer; bitince "Parti kaydı hazır" bildirimi. Bildirime dokun: uygulama o esere açılır, kayıt eklenmiş (ya da parti sorusu sorulur) | |
| E14 | Kulaklık tak → **Söyle** → eserin sonuna kadar söyle → bitince hemen ekranı kilitle, 1 dakika bekle → aç | Puanlama ekran kapalıyken sürer; açınca sonuç ekranı. Uygulama kapalıysa "Puanın hazır" bildirimi, dokununca sonuç ekranı | |
| E15 | Söyle bitince (puan hesaplanırken) uygulamayı kaydırıp kapat → bildirimi bekle → dokun | "Puanın hazır" bildirimi gelir; dokununca sonuç ekranı açılır, puan uygulama açıkken alınanla aynı türde (nota nota) | |
| E16 | **Paylaş** → 2 eser, **Çalışma sesi** açık → paket hazırlanırken ekranı kilitle → sonra uygulamayı kaydırıp kapat | Bildirimde "Koro Paketi hazırlanıyor"; bitince "Koro Paketi hazır". Dokununca paylaşım penceresi açılır, paket bir kez hazırlanmıştır | |
| E17 | Kitaplık → **Ses kaydından parti çıkar** → kayıt seçilince ekranı kilitle, sonra **Durmaya zorla** → uygulamayı aç | Çözümleme kaldığı adımdan sürer (bitmiş adım yeniden yapılmaz); bitince eser kitaplıkta bir kez | |
| E18 | Android 13+: Ayarlar → Uygulamalar → Nota Uyumu → Bildirimler kapalı → E13'ü tekrarla → uygulamayı aç | Bildirim gelmez ama iş biter; uygulama açılınca sonuç ("Parti kaydı hazır" iletisi ya da soru) görünür | |

## F. Kontrol (v5) — S25+ ve Tab S10+

Otomatik karşılığı: `KontrolHikayeTest`, `KontrolAkisTest`, `KontrolTekrarTest` (Robolectric), `web/tests/kontrol*.spec.ts`
(Playwright). Bu adımlar gerçek WhatsApp, gerçek mikrofon ve Samsung'un pil yönetimi içindir. Her adımı önce S25+'ta,
sonra Tab S10+'ta dene; iki cihazda farklıysa iki sonucu da yaz. Hazırlık: kitaplıkta bir eser (PDF'ten), o eserin
hocadan gelen tek partili kaydı (ör. bas), aynı eserin piyanolu ya da tutti kaydı, kronometre.

| # | Adım | Beklenen | Sonuç |
|---|------|----------|-------|
| F1 | WhatsApp'ta kendine eserin 30–60 sn'lik bir yerini sesli mesaj olarak at → mesaja uzun bas → **Paylaş** → **Nota Uyumu** | Uygulama **Kontrol** sekmesinde açılır; ilk kez "Ses kaydı kullanılsın mı?" sorulur → **Kabul ediyorum** → "Hangi esere göre kontrol edilsin?" | |
| F2 | F1'in devamı: **PDF ya da fotoğraf ekle** → hocanın PDF'ini seç → partini seç | "Nota okunuyor" sonra "Kayıt kontrol ediliyor"; eser sayfası açılmaz, doğrudan sonuç: "Notaların %… doğru", "… partisi, ölçü A–B" (A–B söylediğin yer) | |
| F3 | F1'i tekrarla → **Referans ses ekle** → hocanın bas kaydını seç → çıkan partiyi seç | Sonuç gelir; bulunan ölçüler söylediğin yerle aynı. Referansta hocanın notadan farklı söylediği yer varsa not et | |
| F4 | Piyanolu/tutti referans: Ayarlar → **Eser hazırlayan benim** açık → Kitaplık → **Ses kaydından parti çıkar** → **Tutti** → piyanolu kaydı seç → bitince **Kontrol** → F1'deki sesli mesaj → **Kitaplıktan seç** → bu eser → kendi partin | Partiler listelenir (piyano parti olarak çıkmamalı); yalnız seçtiğin partiye göre sonuç. Kontrol ekranındaki **Referans ses ekle** piyanolu kayıtta henüz tek parti çıkarır (bilinen eksik; F4'ü bu yoldan dene) | |
| F5 | Sonuçta kırmızı bir satıra dokun | Önce "Önce doğrusu çalıyor" (doğru nota), sonra "Şimdi senin kaydın çalıyor" (aynı yer, senin sesin); **Tekrar dinle** ve **Durdur** çalışır. Hoparlörden ve kulaklıktan ayrı dene | |
| F6 | Bir ya da iki hatalı satırı işaretle → **Bu bölümü çalış** | Eser sayfası o ölçülerle, senin partinle açılır; üstte "Kontrol sonucundan çalışıyorsun" bandı. Tempo **%60** → **Dinle**: o bölüm yavaş çalar | |
| F7 | F6'nın devamı: bantta **Bu bölümü yeniden kontrol et** → **Şimdi kaydet** → yalnız o bölümü söyle → **Kaydı bitir** | Eser ve parti sorulmaz; sonuçta "Önceki kontrole göre" önce/sonra yan yana; Geçmiş'te iki kayıt | |
| F8 | Eşliksiz, bilerek bütün eseri biraz pes söyle (ya da telefonun akordunu düşük bir piyanoyla söyle) → kontrol et | Notalar topluca kırmızı değil; özette "Genel olarak … pes söyledin" | |
| F9 | Ekran kapalı analiz: 3 dakikalık kayıt seç → eser ve parti seç → "Kayıt kontrol ediliyor" görünür görünmez yan tuşla ekranı kilitle, kronometreyi başlat | Kilit ekranında ilerleme bildirimi; bitince "Kontrol bitti: <eser>" bildirimi. Süreyi yaz (K9: hedef ≤ 90 sn) | |
| F10 | F9'u tekrarla; analiz sürerken uygulamayı son uygulamalardan kaydırıp kapat → bildirimi bekle → bildirime dokun | Sonuç ekranı açılır; Geçmiş'te bu kontrol **bir kez** görünür (iki kez çıkıyorsa ✘) | |
| F11 | F9'u tekrarla; analiz sürerken Ayarlar → Uygulamalar → Nota Uyumu → **Durmaya zorla** → uygulamayı aç | Analiz kaldığı adımdan sürer ya da yeniden başlar; sonuç bir kez yazılır | |
| F12 | Uçak modunda F1–F2 | Hepsi internetsiz çalışır | |
| F13 | Geçmiş'te bir kontrolü sil → 10 sn içinde **Geri al**; bir kez daha sil ve bekle | Geri al çalışır; ikincisinde kayıt ve ses telefondan kalkar | |
| F14 | iPhone Safari (web): Kontrol → **Dosyadan seç** → WhatsApp'tan kaydedilmiş sesli mesaj (.opus) | Açılırsa sonuç gelir; açılmazsa Türkçe "Bu ses dosyası açılamadı" iletisi (çökme yok). Hangisi olduğunu ve iOS sürümünü yaz | |

## G. Yeni canlı gösterge (K-082 D, deneysel) — S25+

Anahtar varsayılan kapalıdır; kapalıyken Söyle bugünkü gibi çalışır. Ölçüm: `docs/olcumler/k082-D-sonuc.md`.

| # | Adım | Beklenen |
|---|---|---|
| G1 | Eser → ayarlar → **Gelişmiş** → "Deneysel: yeni canlı gösterge" anahtarını aç | Anahtar açık kalır |
| G2 | Kulaklıkla, bildiğin bir eseri normal söyleyişinle en az 1 dakika söyle | Doğru söylediğin yerlerde kırmızı çok seyrek (dakikada birkaç kez); renk yaklaşık çeyrek–yarım saniye geç gelir |
| G3 | Aynı yerde bir notayı bilerek yarım ses pes, uzun tutarak söyle | Yaklaşık yarım saniye içinde kırmızı olur |
| G4 | Oturumu bitir, sonuç ekranına bak | Kesin sonuç eskisiyle aynı mantıkta; canlıda kırmızı görmediğin kısa hatalar burada görünür |
| G5 | Ayarlar → Gelişmiş'e dön, "Son oturum: gösterge gecikmesi … ms (kuyrukta en çok … ms), işlem yükü %…" satırını oku ve bildir | Kuyruk gecikmesi 100 ms altında, işlem yükü %60 altında ise telefon yetişiyor; değilse sayıları bildir |
