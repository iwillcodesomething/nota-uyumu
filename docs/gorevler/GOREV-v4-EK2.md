# EK2: Arka planda çalışma, gürültüye dayanıklılık, tek parti algılama, dosya yüklemede çökme

> **Ajana:** Bu belge `docs/YOL-HARITASI.md` (v10 yol haritası) ve Görev 7–EK1'e eklenen **EK2**'dir. Önce repoya `docs/gorevler/GOREV-v4-EK2.md` olarak ekle. Sonra `CLAUDE.md` ve `DEVIR.md`'deki etkin görev işaretçisini güncelle, `PROGRESS.md`'ye yeni bölüm aç.
>
> Bu dört sorun Ekrem'in **gerçek kullanımda yaşadığı** sorunlar. Bu yüzden v4.1'in geri kalanından **önce** gelirler. Kendi aralarındaki sıra: **E1 → E2 → E3 → E4**.
>
> Bölüm B'deki 12 kural aynen geçerli: Türkçe rapor, 0 TL, ağ yok, telif, iddia = ölçüm, ölçüt gevşetme yok, YASAKLI-YONTEMLER kontrolü, ENGEL kuralı, main'e doğrudan push yok.
>
> **Ara teslim:** E1 ve E2 bitince hemen önizleme APK'sı çıkar (`v4.1.0-deneme.N`). Ekrem bunları beklemeden denesin.

---

## 0. Başlamadan önce (zorunlu)

1. Elindeki atomik işi bitir, commit et ve DEVIR.md'yi güncelle.
2. `YASAKLI-YONTEMLER.md` içinde şu kavramları ara ve bulduklarını PROGRESS'e yaz. E3'te seçeceğin yöntemlerin bunlardan **farkını** yazmadan deneme yapma:
   - oktav, hedefli, YIN, tepe, arka plan, hoparlör, AEC, gürültü.
3. Her sorun için **önce yeniden üretme** yap. Sorunu otomatik bir testle tekrar oluşturmadan düzeltmeye başlama. Her düzeltme kendi gerileme testiyle gelir.
4. Ölçüt kimlikleri `METRIKLER.md`'ye eklenir (M-E1…, M-E2…, …). Hedefler aşağıda.

---

## E1. Alakasız dosya seçince çökme (öncelik: en yüksek)

**Belirti:** Eser paketi, kayıt ya da benzeri yükleme ekranlarında ilgisiz bir dosya seçilince uygulama kapanıyor.

**Yapılacaklar:**
1. **Bütün dosya seçme noktalarının envanteri:**
   - Koro Paketi `.notauyumu` (ve eski `.nuk`),
   - eser PDF/görsel,
   - referans kayıt,
   - MusicXML,
   - sonuç dosyası (v7 için şimdiden),
   - tanı paketi,
   - "Birlikte aç" ve "Paylaş" ile gelen girişler (Intent).

   Listeyi `MIMARI.md`'ye yaz.
2. **Tek bir güvenli içe aktarma katmanı** (`core` içinde, platformdan bağımsız):
   - **Sihirli bayt denetimi:** Dosya türüne uzantıyla ya da MIME ile değil, içerikle karar ver. ZIP, PDF, PNG/JPEG, WAV/MP3/M4A/OGG/FLAC, XML.
   - **Boyut sınırları:** Okumadan önce boyutu denetle (ör. paket ≤ 500 MB, tek ses ≤ 200 MB). Sınırı aşan dosyada nazik bir ret mesajı göster.
   - **ZIP güvenliği:**
     - yol aşımı (`../`, mutlak yol) reddedilir,
     - zip bombası: toplam açılmış boyut ve sıkıştırma oranı sınırı,
     - dosya sayısı sınırı,
     - bozuk ya da kesik arşiv.
   - **Şema ve sürüm doğrulama:** Manifest eksik ya da bozuksa, sürüm desteklenmiyorsa ya da başka bir uygulamanın ZIP'iyse açık bir mesaj ver.
   - **Atomik içe aktarma:** Önce geçici klasöre aç, doğrula, sonra tek adımda taşı. Hata olursa yarım veri kalmaz.
   - Bütün ayrıştırıcılar `Result`/`sealed` hata türü döner. Arayüz katmanına istisna sızmaz.
3. **Kullanıcıya mesaj (Türkçe, sade, humanizer'dan geçirilmiş):** Ne seçildiğini ve ne beklendiğini söyle. Örnek: "Bu bir koro paketi değil, bir PDF dosyası. Notayı eklemek için 'Eser hazırla'yı kullanın." Teknik ayrıntı yalnız "Ayrıntılar" altında görünür.
4. **Son savunma hattı:** Yakalanmamış istisnalar için yerel bir çökme kaydı tut ve sonraki açılışta "son oturum beklenmedik biçimde kapandı, tanı paketi oluşturulsun mu?" diye sor. Kayıt ağa gitmez.
5. **Fuzz ve bozuk girdi testleri.** v9'daki işin bir bölümü buraya, öne çekiliyor. Her içe aktarma noktası için:
   - Hazır külliyat:
     - 0 bayt dosya,
     - rastgele bayt,
     - doğru uzantılı ama yanlış içerikli dosya,
     - JPG, PDF, APK, başka bir uygulamanın ZIP'i,
     - kesik ZIP, yol aşımlı ZIP, zip bombası,
     - bozuk JSON manifest,
     - gelecek sürüm manifesti,
     - 1 GB'lık boş dosya (sınır testi; üretilir, commit edilmez).
   - Rastgele bozulma (mutasyon) fuzz'ı: JVM'de en az 10.000 girdi.
   - Android enstrümantasyon testi: dosya seçici yerine doğrudan Intent ile her kötü girdiyi ver; uygulama ayakta kalmalı ve doğru mesajı göstermeli.
   - Web oynatıcıda da aynı külliyat.

**DoD (E1):**

| Kimlik | Ölçüt | Hedef |
|---|---|---|
| M-E1.1 | Bozuk girdi külliyatında çökme | 0 (JVM, Android, web) |
| M-E1.2 | Mutasyon fuzz'ı (10.000 girdi) | çökme 0, asılı kalma 0 (girdi başı ≤ 5 sn) |
| M-E1.3 | Başarısız içe aktarmadan sonra yarım veri | 0 |
| M-E1.4 | Her ret için Türkçe, eylem öneren mesaj | %100 (birim testi: mesaj kodu → metin) |
| M-E1.5 | Geçerli paketlerde gerileme | 0 |

---

## E2. Tek parti kaydının "tek parti değil" sanılması

**Belirti:**
- Ekrem yalnız bas partisi olan bir kayıt yüklüyor, uygulama "bu tek bir partiye ait değil" diyor.
- Çoklu yükleme yolunda %99 bas diyor, ama kayıtta olmamalarına rağmen tenor, alto ve soprano da duyuluyor diyor.

**Muhtemel kök neden** (doğrulamadan kabul etme): Bas sesinin **üst harmonikleri** ayrı notalar olarak algılanıyor. 2., 3. ve 4. harmonikler oktav, oktav+beşli ve iki oktav yukarıda; tam da tenor, alto ve soprano aralığına düşüyorlar. Basic Pitch gibi çok sesli algılayıcılar ve chroma tabanlı yöntemler, zengin tınılı alçak erkek seslerinde bu hatayı sık yapar. İkinci olası neden, sabit eşikli "her partide en az X nota varsa var" kuralı.

**Yapılacaklar:**
1. **Yeniden üret:** İlgili kodu bul (ör. `tek bir parti` mesajını ve parti algılama fonksiyonunu ara). Telifsiz külliyattan şu kayıtları üret:
   - her parti tek başına (S, A, T, B),
   - parlak ve koyu tınılarla,
   - bas için E2–C3 gibi en alçak aralıkta.

   Algılayıcının hangi partileri "var" saydığını tablola. Ekrem'in kaydı varsa `testdata-ozel` altında aynı testi yap; o kayıt commit edilmez.
2. **Harmonik farkındalığı:** Bir üst partinin notası, aynı anda çalan daha alçak bir notanın tam katına (×2, ×3, ×4, ×5; ±30 cent) denk geliyorsa ve
   - kendi başlangıcı (onset) yoksa,
   - enerji zarfı alçak notayı izliyorsa,
   - perde konturu alçak notayla birlikte hareket ediyorsa (vibrato dahil),

   o nota **harmonik** sayılır ve parti varlığına katkı vermez.
3. **Nota bilgili varlık ölçüsü:** Partisyon elimizde. Her parti için yalnız o partiye özgü notaları kullan; başka bir partinin harmoniği olamayacak notaları seç. Bu notaların kayıtta bağımsız olarak bulunma oranını hesapla. Parti varlığı = bu oran + toplam enerji payı + bağımsız onset sayısı. Eşikler dev kümesinde ayarlanır, test kümesinde doğrulanır.
4. **Karar mantığı:**
   - Baskın parti payı ≥ %90 ve öteki partilerin her birinin bağımsız kanıtı eşiğin altındaysa → **tek parti**.
   - Arada kalırsa uygulama ret etmez, sorar: "Bu kayıt büyük ölçüde bas (%97). Diğer partilerin izleri çok zayıf. Bas referansı olarak kullanılsın mı?" **[Evet] [Hayır, çok partili]**.
   - Hazırlayan her zaman elle seçim yapabilir ("Bu kayıt yalnız: Bas"). Elle seçim kalite uyarısıyla birlikte kabul edilir, asla engellenmez.
5. **Arayüz dili:** "Tenor, alto ve soprano da duyuluyor" gibi kesin ama yanlış ifadeler kaldırılır. Bulgu, güven düzeyiyle birlikte söylenir.
6. **Puanlamaya etki:** Tek parti olarak işaretlenen kayıtta hakem ve arka plan bastırma mantığı, harmonikleri öbür partilerin sesi saymamalı. T1 (bas haksız ceza) ölçümünü bu düzeltmeden önce ve sonra tekrarla.

**DoD (E2):**

| Kimlik | Ölçüt | Hedef (test kümesinde) |
|---|---|---|
| M-E2.1 | Tek parti kayıtlarının "tek parti" sınıflanması | ≥ %99 (bas dahil, her parti ayrı ayrı ≥ %98) |
| M-E2.2 | Doğru partinin bulunması | ≥ %99 |
| M-E2.3 | Tutti/çok partili kayıtların "çok partili" sınıflanması | ≥ %98 |
| M-E2.4 | İki partili karışımlarda (ör. T+B) iki partinin de bulunması | ≥ %95 |
| M-E2.5 | Yalnız harmonikten doğan sahte parti algısı | ≤ %1 |
| M-E2.6 | T1 bas haksız ceza | düzeltme öncesine göre kötüleşmez; iyileşirse raporla |

---

## E3. Gürültüye, ani sıçramalara ve vibratoya dayanıklı puanlama

**Belirti:** Doğru söylenen bir notada, dışarıdan gelen tek bir bağırma ya da ani bir ses perdeyi bir oktav fırlatıyor ve bütün nota hatalı sayılıyor. Kayıtta ses titremesi (vibrato) de var.

**Temel ilke (KURALLAR.md'ye R-xx olarak ekle):**
> **Gürültü hiçbir zaman kırmızıya dönüşmez.** Uygulama bir bölümden emin değilse o bölümü puanlamaz ve "değerlendirilemedi (ortam sesi)" der. Koristin doğru söylediği bir nota, dış ses yüzünden hata sayılmamalıdır.

Bu ilke **oktav hatasını varsayılan olarak hata sayma** kuralını bozmaz. Bir notanın çoğunluğu gerçekten bir oktav kaymışsa o nota hâlâ hatadır. Değişen tek şey şu: kısa ve dış kaynaklı bir sıçrama artık bütün notayı belirleyemez.

### E3.1 Kare düzeyinde güvenilirlik (hedeften bağımsız)
Her analiz karesi için hedef notaya **bakmadan** bir güven puanı hesapla. YASAKLI-YONTEMLER'deki "hedefli" yöntemlerden farkı budur; bunu PROGRESS'e yaz.
- **Harmoniklik:** YIN aperiodiklik değeri ve harmonik/gürültü oranı.
- **Ani enerji artışı:** kısa süreli enerjinin, önceki 300 ms'nin medyanına oranı.
- **Spektral akı ve spektral düzlük.**
- **Perde sürekliliği:** önceki ve sonraki karelere göre sıçrama büyüklüğü.
- **Tını değişimi:** MFCC ya da spektral zarf mesafesi. Koristin kendi sesinden farklı bir sesi yakalamaya yarar. Koristin ilk birkaç saniyelik sesinden bir "ses izi" çıkarmak bu adım için serbesttir, ama hedef notaya bakılmaz.

### E3.2 Ani sıçrama (dış ses) tespiti
Bir kare bölümü **dış ses şüphesi** sayılır, eğer:
- kısa sürüyorsa (≤ 250 ms),
- perde komşu bölümlere göre ≥ 500 cent sıçrıyor ve sonra geri dönüyorsa,
- ve şu belirtilerden en az ikisi varsa: ani enerji artışı, tını değişimi, harmoniklik düşüşü, başka bir başlangıç (onset).

Şüpheli kareler notanın merkez perdesine **katılmaz**.

### E3.3 Vibrato ile sıçramanın ayrılması
- **Vibrato:** 4–8 Hz civarında düzenli salınım, genliği tipik olarak ±30–120 cent. Notanın merkez perdesi, salınımın **tam döngüleri** üzerinden ortalanır (ya da ~3 Hz alçak geçirgen süzgeçle bulunur). Tepe noktaları değil, merkez puanlanır.
- **Sıçrama:** Düzenli değildir ve tek seferliktir. Kısa süreyle büyük bir perde değişimi olur.
- Vibrato analizi, gürültüden temizlenmiş karelerde yapılır.

### E3.4 Notanın sağlam merkez perdesi
- Merkez perde güven ağırlıklı ve aykırı değere dayanıklı bir istatistikle hesaplanır: güven ağırlıklı medyan ya da kırpılmış ortalama.
- **Dışlanan kare payına göre karar:**
  - Dışlanan pay ≤ %30 → nota kalan karelerle normal puanlanır.
  - %30–60 → nota puanlanır ama "kısmen ölçüldü" işareti alır. Sonuç sarı ya da kırmızıysa güven düşük olarak gösterilir.
  - \> %60 → **değerlendirilemedi (ortam sesi)**.
- Sonuç ekranında, dışlanan bölümlerin üstüne küçük bir "ortam sesi" işareti konur. Oturum sonunda bir uyarı gösterilir: "3 yerde dış ses algılandı. Bu anlar puanlanmadı. Daha sessiz bir yerde tekrar deneyebilirsin."

### E3.5 Gürültü azaltma (uyarlamalı, ölçerek)
**Önemli uyarı:** Gürültü azaltıcı modellerin çoğu **konuşma** için eğitilmiştir. Bu modeller uzun tutulan şarkı seslerini gürültü sanıp bastırabilir, harmonikleri silebilir ya da perdeyi bozabilir. Bu yüzden:
- **Bir gürültü azaltıcı, temiz kayıtta puanlamayı bozmuyorsa kabul edilir.**
- Gürültü azaltma yalnız ortam gürültüsü tahmini bir eşiğin üstündeyse açılır (uyarlamalı). Eşik, sinyal/gürültü oranı tahminine göre belirlenir.
- Gürültü azaltılmış ses **yalnız perde analizi için** kullanılır. Ham kayıt değişmez. Ses kaydı yine cihazdan çıkmaz.

**Karşılaştırılacak adaylar** (her birinin lisansını, boyutunu ve gerçek zamanlı maliyetini **kendin doğrula**, PROGRESS'e tablo olarak yaz):

| Aday | Not |
|---|---|
| Android platform efektleri (`NoiseSuppressor`, `AutomaticGainControl`, ses kaynağı `VOICE_RECOGNITION` / `UNPROCESSED`) | 0 bayt ek boyut. Cihaza göre davranışı değişir. Perdeyi bozup bozmadığı ölçülmeli. |
| WebRTC ses işleme (gürültü bastırma) | BSD lisanslı, klasik ve hafif. |
| RNNoise | BSD lisanslı, çok küçük. Konuşma odaklı; şarkı sesini bastırma riski ölçülmeli. |
| DeepFilterNet (ONNX) | Daha kaliteli ama daha ağır. Boyut ve hız bütçesi denetlenmeli. |
| **Gürültüye dayanıklı perde modelleri** (ör. CREPE küçük sürümleri, SwiftF0, PESTO) | Gürültüyü temizlemek yerine perdeyi doğrudan sağlam bulur; çoğu zaman daha doğru bir yoldur. Lisansı (ör. LGPL ise dağıtım koşulları) ve ONNX'e çevrilebilirliği doğrulanmalı. YIN'in yerine değil, düşük güvenli karelerde ikinci görüş olarak denenebilir. |

**Seçim ölçütleri** (faktöriyel deneyle; EK1'deki deney altyapısı kullanılır):
- gürültülü kümede haksız ceza,
- temiz kümede gerileme (izin verilen: ≤ 0,5 puan),
- hata yakalama,
- APK artışı (Bölüm D bütçesi),
- gerçek zamanlı oran (S25+ sınıfında kare başı süre),
- pil.

Hiçbir aday temiz kümeyi bozmadan kazanç sağlamazsa yalnız E3.1–E3.4 ile devam et. Denenen adayları YASAKLI-YONTEMLER'e ölçümleriyle kaydet.

### E3.6 Gürültülü test külliyatı (telifsiz)
- **Temel:** telifsiz külliyattaki sentetik şarkı sesi, vibratolu ve vibratosuz.
- **Gürültü türleri:**
  - pembe ve kahverengi gürültü,
  - "kalabalık" (sentezlenmiş üst üste konuşma ve ünlüler),
  - **ani bağırma** (farklı perdelerde, 100–400 ms süren yüksek sesli ünlü patlamaları; korist sesinin oktavı ve beşlisi dahil),
  - kapı çarpması ve vuruş gibi dürtüler,
  - TV ya da müzik (telifsiz sentez).
- **Ayrıntı düzeyleri:**
  - SNR: 30 / 20 / 10 / 5 / 0 dB,
  - bağırma yoğunluğu: 30 saniyede 1 / 3 / 10 olay.
- Açık lisanslı gürültü verileri (CC0 ya da CC-BY) kullanılabilir. Repoya konmaz; bir indirme betiğiyle CI önbelleğine alınır ve atıflar `LISANSLAR`a yazılır.
- **Doğru hatalı söyleme örnekleri de eklenir** (yanlış nota, 50 ve 100 cent sapma, gerçek oktav hatası). Amaç, dayanıklılığın hata yakalamayı köreltmediğini kanıtlamak.

**DoD (E3):**

| Kimlik | Ölçüt | Hedef (test kümesinde) |
|---|---|---|
| M-E3.1 | Doğru söylenen notada, tek bir dış ses yüzünden kırmızı olma | ≤ %1 |
| M-E3.2 | Haksız ceza, SNR 10 dB + 30 sn'de 3 bağırma | ≤ %5 |
| M-E3.3 | Haksız ceza, SNR 0–5 dB | ≤ %5 (puanlanamayan bölümler değerlendirilemedi sayılır) |
| M-E3.4 | Hata yakalama (gürültülü kümede gerçek hatalar) | ≥ %98; temizde ≥ %99 korunur |
| M-E3.5 | Gerçek oktav hatasının (notanın çoğunluğu) yakalanması | ≥ %99 |
| M-E3.6 | Vibratolu doğru notalarda haksız ceza (±100 c'ye kadar, 4–8 Hz) | ≤ %1 |
| M-E3.7 | Vibratolu, merkezi 40 c kaymış notanın sarı ya da kırmızı bulunması | ≥ %95 |
| M-E3.8 | Değerlendirilemeyen pay, SNR 10 dB | ≤ %15 |
| M-E3.9 | Temiz kümede gerileme | ≤ 0,5 puan, her ölçütte |
| M-E3.10 | Dinle/Söyle gecikmesi ve APK bütçesi | Bölüm D içinde |

**Gerçek cihaz testi (cihaz kontrolü sihirbazına ekle):**
- "Gürültülü oda" adımı: TV ya da konuşma açıkken söyleme.
- "Bağırma" adımı: korist söylerken yanında biri kısa bir ses çıkarır.

Sihirbaz sonuç dosyası bu iki adımın ölçümlerini de içerir.

---

## E4. Uygulamanın arka planda ve kapalıyken çalışması

**Anlamı açıkça** (Ekrem'in isteği, uygulamanın üç işi için ayrı ayrı):

| İş | Ekran kilitliyken / başka uygulamadayken | Uygulama son uygulamalardan kaydırılıp kapatıldığında |
|---|---|---|
| **Dinle** (çalma, parti karışımı) | Kesintisiz sürer. Bildirimden ve kilit ekranından oynat/durdur, ±ölçü, hız. | Çalma durur, çünkü kullanıcının isteği budur. Bildirimden yeniden başlatılabilir. Kalınan yer saklanır. |
| **Söyle / kayıt** | Kayıt ve analiz sürer. "Kayıt yapılıyor" bildirimi sürekli görünür (KVKK şeffaflığı). | Kayıt güvenli biçimde kapatılır, o ana kadarki bölüm kaybolmaz ve puanlanır. Yeniden açılınca "yarım kalan çalışmanı gör" seçeneği çıkar. |
| **Ağır işler** (nota okuma/OMR, paket hazırlama, referans kayıt analizi, hizalama) | Sürer. İlerleme bildirimde görünür. | **Sürer.** Süreç öldürülse bile sayfa ya da adım düzeyinde kaldığı yerden devam eder. Bitince bildirim gelir. |

**Android uygulaması:**
1. **Dinle:** Media3 `MediaSessionService`.
   - Kilit ekranı ve bildirim denetimleri,
   - ses odağı (audio focus),
   - kulaklık çıkınca duraklatma,
   - Bluetooth düğmeleri.
2. **Söyle:** Ön plan servisi, `foregroundServiceType="microphone"` (uygulama öndeyken başlatılır; Android 14+ kuralları).
   - Gerekli izinler: `FOREGROUND_SERVICE_MICROPHONE`.
   - Kayıt parça parça diske yazılır (ör. 5 saniyelik bloklar). Süreç ölse bile kayıt kaybolmaz.
3. **Ağır işler:** WorkManager ile uzun süren işler.
   - Ön plan bildirimi `setForeground`. Tür: Android 15+ cihazlarda `mediaProcessing`, eskilerde `dataSync`. Sürüm koşullu olarak bildirilir.
   - **Kontrol noktaları:** OMR sayfa başına, hizalama adım başına, ara çıktılar diske yazılır. Yeniden başlayınca tamamlanan adımlar atlanır. İşler tekrar çalıştırılsa da aynı sonucu vermeli (idempotent).
   - Hata ve iptal durumları; aynı anda en fazla bir ağır iş, diğerleri kuyrukta.
   - Bellek bütçesi Bölüm D'ye göre (OMR ≤ 300 MB).
4. **Samsung pil optimizasyonu:** Samsung, arka plandaki uygulamaları agresif biçimde uyutabiliyor ("Derin uyku"). Ayarlar'a bir "Arka planda kesintisiz çalışma" yardımı ekle: durumu algıla, açıklama göster ve tek dokunuşla ilgili sistem ayarını aç. `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` iznini yalnız gerçekten gerekirse ve gerekçesini `KARARLAR.md`'ye yazarak kullan.
5. **Ağ kuralı değişmez:** Arka plan işlerinin hiçbiri ağ kullanmaz. WorkManager kısıtlarında ağ istenmez.
6. **Gizlilik:** Mikrofon yalnız kullanıcı "Söyle"yi başlattığında açılır. Arka planda **kendiliğinden** kayıt başlatılmaz. Bildirimden "Kaydı durdur" her zaman erişilebilir.

**Web/PWA (iPhone ve Mac):** Platform sınırlarını dürüstçe belgele.
- Dinle için Media Session API ile kilit ekranı denetimleri ve arka planda çalma (iOS'ta mümkün olduğu kadar).
- Tarayıcıda arka planda mikrofon kaydı ve kapalıyken işleme iOS'ta mümkün değil. Bunu ENGEL olarak değil, **platform sınırı** olarak yaz ve kullanıcıya bir kez kısa bir not göster: "iPhone'da kayıt sırasında ekranı açık tut."
- Ağır işler web tarafında sekme açıkken Web Worker'da çalışır.

**Testler:**
- **Enstrümantasyon/emülatör:**
  - Dinle sırasında ekranı kapat (`input keyevent 26`), 2 dakika bekle, çalma sürüyor mu?
  - Söyle sırasında ekranı kilitle ve ardından aç; kayıt kesintisiz mi?
  - OMR başlat, süreci öldür (`am kill` / `am force-stop` farkını da test et); iş devam ediyor ve sonuç doğru mu?
  - Doze zorlaması (`dumpsys deviceidle force-idle`).
  - Düşük bellekte süreç ölümü.
- **Veri bütünlüğü:** Süreç ölümünden sonra kayıt dosyası ve iş durumu bozulmamalı. Bunu bir gerileme testiyle doğrula.
- **Gerçek cihaz (sihirbaza ekle):** S25+'ta ekran kilitliyken Dinle ve Söyle; 4 sayfalık eser hazırlarken uygulamayı kapatma.

**DoD (E4):**

| Kimlik | Ölçüt | Hedef |
|---|---|---|
| M-E4.1 | Ekran kapalıyken 10 dk Dinle'de kesinti | 0 |
| M-E4.2 | Ekran kilitliyken Söyle kaydında kayıp örnek | 0 (≤ 1 blok tolerans yalnız süreç öldürülürse) |
| M-E4.3 | Uygulama kapatılınca ağır işin tamamlanması | %100 (emülatör senaryolarında) |
| M-E4.4 | Süreç ölümünden sonra yeniden yapılan iş | ≤ 1 sayfa ya da 1 adım |
| M-E4.5 | Arka plan işlerinde ağ çağrısı | 0 (ağ denetim testi) |
| M-E4.6 | 30 dk arka planda Dinle'de pil tüketimi | ölçülüp raporlanır; hedef ≤ %4 (S25+ sınıfı) |
| M-E4.7 | Kendiliğinden mikrofon açılması | 0 |

---

## 5. Sıra, sürümleme ve rapor

1. **E1** → önizleme `v4.1.0-deneme.N`.
2. **E2** → aynı ya da bir sonraki önizleme. **Ekrem'e kısa not:** neyi denemesi gerektiği (alakasız dosya seçmek, bas kaydını yeniden yüklemek).
3. **E3** → faktöriyel deney ve külliyat. Ara rapor: hangi yöntem seçildi, gürültülü ve temiz kümede önce/sonra tablosu.
4. **E4** → önizleme. Ekrem'e kısa not: kilit ekranı ve kapatma denemeleri.
5. Sonra v4.1'in geri kalanına devam.

**Belgeler:**
- `YOL-HARITASI.md`: EK2'yi v4.1'e ekle. Fuzz işinin bir bölümü v9'dan öne alındı, bunu not et.
- `METRIKLER.md`: M-E1…M-E4.
- `KURALLAR.md`: "Gürültü kırmızıya dönüşmez" ve "Arka planda kendiliğinden mikrofon yok".
- `YASAKLI-YONTEMLER.md`: E3'te elenen adaylar.
- `PUANLAMA.md`: E3.4'ün dışlama payı kuralları, kullanıcıya görünen açıklamasıyla birlikte.
- `KVKK` metni: arka planda kayıt bildirimiyle ilgili bir cümle.

**Ekrem'e rapor** (her E bitiminde en fazla 6 satır, Türkçe, sade):
1. Ne düzeldi (bir cümle).
2. Ölçüm: önce → sonra (en önemli 2 sayı).
3. Telefonda neyi denemeli (en fazla 2 madde).
4. Kalan sınır ya da ENGEL (varsa).
5. Sıradaki iş ve tahmini süre.

**Tahmini süre:**
- E1: 2–3 saat
- E2: 3–5 saat
- E3: 8–12 saat
- E4: 5–7 saat
- Toplam: **18–27 ajan saati.**
