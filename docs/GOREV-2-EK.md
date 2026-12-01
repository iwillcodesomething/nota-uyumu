EK GÖREV (öncelikli; elindeki işi bitirince başla. PROGRESS.md'deki Definition of Done'a ekle)

# 1) .nuk akışı
Ekrem ".nuk ne, düzgün çalışmıyor" dedi. WhatsApp'tan paylaşılan paketin açılma yolunu uçtan uca doğrula ve emülatör + WebKit testlerine ekle:
- **Android:** WhatsApp bilinmeyen uzantıları genelde `application/octet-stream` olarak gönderir.
- **iPhone:** Safari, Dosyalar uygulaması ve PWA.

Kullanıcı dosyayı "bilinmeyen dosya" olarak görüyorsa çöz:
- Gerekirse uzantıyı daha anlaşılır yap (ör. "Eser adı.notauyumu" ya da .zip tabanlı). Eski .nuk dosyaları açılmaya devam etsin.
- Uygulamaya "Gruptan gelen dosyayı nasıl açarım" yardımını ekle.
- Kullanıcının atacağı hiçbir adım belirsiz kalmasın.

# 2) Hoparlörle puanlama: kulaklık olmadan yalnızca koristin sesini değerlendir

Hedef "neredeyse sıfır hata". Bunu şöyle tanımla: **hoparlör yüzünden korist hiçbir zaman haksız yere ceza almayacak, yanlış söyleyiş de hiçbir zaman doğru sayılmayacak.** Bir an güvenle değerlendirilemiyorsa, o an tahmin edilmez; "değerlendirilemedi" olarak işaretlenir ve puana katılmaz.

Bunu tek bir hileyle değil, birbirini tamamlayan katmanlarla çöz. Her katmanın katkısını ayrı ayrı ölç.

## 2.1 Sorunu kaynağında azalt (çalınan içerik)
- **Kendi partiyi çalma.** Söyleme modunda, hoparlör açıkken koristin kendi partisi hoparlörden hiç çalınmaz. Diğer partiler ve eşlik çalar. Kendi partisini duymak isteyen kulaklık takar; uygulama bunu söyler.
- **Tutti kayıt kullanma.** Tutti çalışma sesinde koristin kendi partisi de vardır. Bu yüzden hoparlörlü söyleme modunda tutti kayıt **çalınmaz**. Bunun yerine:
  - diğer partiler nota üzerinden sentezlenir, ya da
  - şef partileri ayrı kayıt olarak verdiyse kendi parti dışındakiler karıştırılır.
- **Sentez sesi bilerek tasarla.** Sentezlenen ses, spektrumu öngörülebilir olacak şekilde seçilsin: az ve bilinen harmonikli, geniş bantlı olmayan bir tını. Böylece çalınan sesin mikrofona nasıl düşeceği tahmin edilebilir.
- **Ses düzeyi kalibrasyona bağlı.** Kalibrasyon (2.2) yankıyı yüksek bulursa uygulama sesi kendisi kıssın ya da koriste kısmasını söylesin.

## 2.2 Kalibrasyon (her oturumun başında, yaklaşık 2 saniye)
Söyleme başlamadan önce bilinen bir test sinyali çal (log sweep ya da MLS) ve mikrofonla kaydet. Bundan şunları ölç:
- **Gecikme:** hoparlörden mikrofona gecikme ve dalgalanması. Bu, ayrıca planlanan otomatik gecikme ölçümünün yerini tutar.
- **Yankı yolu:** dürtü yanıtı (telefon gövdesi + oda), yankı dönüş kaybı (ERL), oda gürültü tabanı.
- **Hoparlör bozulması:** seçilen ses düzeyinde küçük hoparlörün harmonik bozulması.
- **Kulaklık mı hoparlör mü:** Test sinyali mikrofonda neredeyse hiç duyulmuyorsa kulaklık takılıdır. Bu, kulaklığı otomatik algılamanın tek güvenilir yolu; iPhone'da da çalışır. "Kulaklık takılı" anahtarını bununla otomatikleştir.
- **Android:** `AudioManager.getDevices` ile kablolu/Bluetooth algıla. Bluetooth'ta gecikme büyük ve değişken; kalibrasyonla ölç.
- **Ses yolu değişirse** (kulaklık takıldı/çıkarıldı) kalibrasyonu yenile.

## 2.3 Mikrofonu ham al
- **Android:** `AudioSource.UNPROCESSED` (destekleniyorsa), değilse `VOICE_RECOGNITION`.
- **Web:** `getUserMedia({ echoCancellation:false, noiseSuppression:false, autoGainControl:false })`, 48 kHz.
- **Platformun konuşma yankı engelleyicisi varsayılan olarak kapalı.** Android `AcousticEchoCanceler`/`VOICE_COMMUNICATION` ve WebRTC AEC konuşma için tasarlandı; sürekli tonları ve hoparlörle aynı perdedeki şarkıyı bastırabilir. Bunları yalnızca **ölçerek karşılaştır**. Sonuç daha iyiyse ve perdeyi bozmuyorsa kullan.

## 2.4 Kendi yankı engelleyicimiz (referans sinyal elimizde)
Uygulama hoparlöre giden örnekleri birebir biliyor. Bunu kullan:
- **Doğrusal AEC:** referans sinyal bu örnekler, gecikme kalibrasyondan. Bölümlenmiş blok frekans-alanı uyarlamalı filtre (PBFDAF/NLMS ya da frekans-alanı Kalman).
- **Çift konuşma sorunu:** Korist sürekli söylediği için uyarlama bozulabilir.
  - Yankı yolunu kalibrasyonda ve korist susarken öğren.
  - Söylerken yalnızca koristin hedef harmoniklerinden uzak frekans bantlarında, yavaş uyarla.
  - Ayrışma (divergence) koruması ekle.
- **Artık yankı bastırma:** her frekans bandında beklenen yankı gücünü (yankı yolu × referans spektrumu, doğrusal olmayan bozulma payıyla) hesapla. Bunu bir sonraki katmana "bu banda güvenme" maskesi olarak ver.

## 2.5 Hedefi bilen perde tahmini (katmanların en önemlisi)
Kör YIN yerine nota bilgisinden yararlanan tahmin kullan:
- **Aday perde:** Her an için hedef perde nottan biliniyor. Adaylar hedefin ±1 yarım ses civarı, ayrıca ±12 (oktav hatası) ve tipik yanlış notalar.
- **Bilinen perdeleri dışla:** Hoparlörden o anda çalan bütün perdeler biliniyor (diğer partiler, eşlik; gecikmeye göre hizalı). Her aday için harmonik gücünü yalnızca **çalınan seslerin harmonikleriyle çakışmayan** harmoniklerden hesapla. Çakışma toleransını cent cinsinden belirle.
- **Kanıt eşiği:** Bir harmoniğin kanıt sayılması için mikrofondaki enerjinin, o bantta beklenen artık yankıdan belirgin biçimde yüksek olması gerekir (ör. ≥ 10 dB; eşiği ölçümle ayarla).
- **Değerlendirilemeyen an:** Yeterli sayıda serbest harmonik kalmıyorsa o an "değerlendirilemedi" sayılır. Örnekler: korist başka bir partiyle aynı perdede (unison) ya da oktav aralığındadır, veya eşlik aynı notayı çalıyordur.
- **Ses var mı:** Koristin söyleyip söylemediğine; artık enerji, harmoniklik ve güven skoru birlikte bakarak karar ver.
- **Nota düzeyinde karar:** Kare kare değil, nota nota puanla. Bir notanın güvenle değerlendirilen kare oranı eşiğin altındaysa nota puana katılmaz ve arayüzde gri gösterilir ("hoparlör nedeniyle değerlendirilemedi").

## 2.6 Arayüz
- "Hoparlör modu" göstergesi ve kalibrasyon sonucu: "Ses yüksek, biraz kıs" / "Hazır".
- Gri (değerlendirilemeyen) notalar ve sonuçta "değerlendirilen nota oranı".
- Puan **yalnızca güvenle değerlendirilen notalardan** hesaplanır.

## 2.7 Doğrulama (iddiaları ölçüm olmadan kabul etme)

### a) Sentetik test seti
- **Korist sesi:** Perdesi bilinen gerçek tek şarkıcı kayıtları. Açık koro veri setlerine bak: Dagstuhl ChoirSet, Choral Singing Dataset, ESMUC Choir Dataset. Lisanslarını kontrol et; uygun değilse yalnızca yerelde kullan, repoya koyma.
- **Hoparlör simülasyonu:** Çalınan sesi gerçekçi telefon + oda dürtü yanıtlarıyla ve hoparlör bozulma modeliyle (yumuşak kırpma, harmonik bozulma) mikrofona karıştır.
- **Koşulları tara:**
  - ses düzeyleri
  - oda yankı süreleri (RT60 0,2–1,2 sn)
  - gürültü
  - unison ve oktav anları, vibrato, nefes ve ünsüzler
  - korist sesi / yankı oranları

### b) Hata enjeksiyonu
Bilinen doğru söyleyişe kasıtlı hatalar ekle: ±20, ±50, ±100 cent, yarım ses, yanlış nota, oktav kayması, geç giriş.

### c) Ölçütler
- **Haksız ceza (false reject):** doğru söylenen notanın yanlış sayılma oranı.
- **Yanlışı doğru sayma (false accept):** hatalı söylenen notanın doğru sayılma oranı.
- Hoparlörlü puan ile temiz (kulaklıklı) puan arasındaki fark.
- Kapsama: değerlendirilen nota oranı.
- Cent hatası (RMSE).

### d) Hedefler (değerlendirilen notalarda)
| Ölçüt | Hedef |
|---|---|
| Haksız ceza | ≤ %1 |
| Yanlışı doğru sayma | ≤ %1 |
| Puan farkı | medyan ≤ 2, %95 ≤ 5 puan |
| Kapsama | unison/oktav anları hariç ≥ %90 |

Önce/sonra tablosunu her katman için ayrı ayrı ver: yalnız 2.1, +2.4, +2.5, hepsi.

### e) Gerçek cihaz testi (Ekrem'in yapacağı, sen hazırla)
İki telefonla, perdesi bilinen bir test yap:
- **Telefon B:** Senin ürettiğin "test koristi" ses dosyasını çalar. Dosyanın perdeleri biliniyor ve içine kasıtlı hatalar konmuş.
- **Telefon A:** Uygulama hoparlör modunda eseri çalıp B'yi dinler.

Hazırlaman gerekenler:
- Test dosyasını (telifsiz örnek eser "Isınma Korali" ile) ve beklenen sonuç tablosunu üret.
- `docs/CIHAZ-KONTROL.md`'ye adım adım ekle.
- Uygulamaya bu testin sonucunu tek dokunuşla dışa aktarma ekle. Sonuçları Ekrem'den alınca eşikleri gerçek veriye göre ayarla.

## 2.8 Performans
- Bütün işlem telefonda, gerçek zamanlı çalışsın. S25+'ta ve orta seviye bir Android'de işlemci yükünü ölç.
- iPhone Safari'de `AudioWorklet` içinde çalışsın. Ortak mantık KMP'de dursun, tek kaynaktan hem Android'de hem web'de kullanılsın.

## 2.9 Hedefe ulaşılamazsa
Hangi koşulda tutmadığını açıkça raporla (ör. "ses %80'in üstünde, yankılı salonda"). O koşulda uygulama şöyle davransın:
- Puan vermesin, canlı perdeyi "çalışma modu" olarak göstersin.
- "Puan için kulaklık tak ya da sesi kıs" desin.

Asla güvenilmez bir puan gösterme.

# 3) Rapor
Son rapora Ekrem'in anlayacağı dille şunları yaz:
- .nuk akışında ne değişti.
- Hoparlörle puanlamanın hangi koşullarda güvenilir olduğu ve önce/sonra rakamları. Örneğin: "doğru söylenen 100 notadan kaçı haksız yere yanlış sayıldı".
