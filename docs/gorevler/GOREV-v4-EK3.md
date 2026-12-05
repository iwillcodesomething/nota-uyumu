# EK3: Kayıt silme, alt partiler (Tenor 1 / Tenor 2), sesten çıkarma kalitesi, alakasız seslerin değerlendirilmesi

> **Ajana:** Bu belge v4.1'in parçasıdır. Önce repoya `docs/gorevler/GOREV-v4-EK3.md` olarak ekle, ardından CLAUDE.md, DEVIR.md ve PROGRESS'i güncelle. Bütün kurallar geçerli (KURALLAR.md). Raporlar Türkçe.
>
> Bu belgedeki bütün sorunlar Ekrem'in `v4.1.0-deneme.271` sürümünü telefonda kullanırken yaşadığı sorunlardır. Bu yüzden v4.1'in geri kalanından önce gelirler.
>
> **Yeni sıra:** **X0 → X1 → X2 (E3'ü kapsar) → X3 → X4 → E4**, sonra Görev 7'nin kalanı.


> **Ekrem'in düzeltmeleri (03.12.2026, K-038):**
> 1. EK3, E3'ün yerini alır ve önce gelir. Sıra: **X0 → X1 → X2 (E3'ü kapsar) → X3 → X4 → E4 → v4.1'in kalanı → v4.2 → v4.3**.
>    E4 dosyaları ayrı olduğu için ayrı alt ajanda paralel yürüyebilir. X2'nin kapsamı daraltılmaz; DoD'u geçerli.
> 2. **X3 dört partinin hepsi için şimdi:** S1/S2, A1/A2, T1/T2, B1/B2. Paket biçimi, kayıt yükleme, parti algılama, korist
>    parti seçimi, Dinle karışımı ve puanlama dört parti için aynı kodla çalışır; testler her parti için ayrı. Aşağıdaki
>    "ileride S1/S2…" ifadesi bu düzeltmeyle geçersizdir.
> 3. ENGEL'ler: OMR belleği (544 MB) gerekçeli ENGEL olarak kabul. Kızılcık Bas haksız ceza ve hata yakalama X2 ve X4'ten
>    sonra yeniden ölçülür; kapanmazlarsa ENGEL o zaman yazılır.

---

## Ekrem'in yeni kararları (KARARLAR'a K-0xx olarak yaz)

1. **Model eklenebilir.** Uygulama bir kez indirilir. Ölçülerek doğruluğu artıran bir model, boyutu ne olursa olsun eklenebilir. Her model için lisans uyumu (AGPL ile), cihazda çalışma süresi ve bellek ölçülür ve gerekçesi yazılır. K-035'teki "+10 MB gerekçe ister" kuralı, gerekçenin **ölçüm** olması şartıyla geçerli kalır. Ağ kuralı değişmez: model APK'nın içinde gelir, sonradan indirilmez.
2. **Sesten çıkarma neredeyse kusursuz olmalı.** Bu iş artık bir yan özellik değil, temel özellik.
3. **Dış sesler ve alakasız sesler ana önceliktir.** E3 (gürültü) bu belgedeki X2'nin parçası oldu ve kapsamı genişledi.

---

## X0. Yanlış sonucu bildirme aracı (önce bu; en fazla 2 saat)

Gerçek kullanımdaki hataları ölçüme çevirebilmek için:
- Sonuç ekranına bir **"Bu sonuç yanlış"** düğmesi ekle. Yalnız hazırlayan modunda ya da Ayarlar'da "geliştirici yardımı" açıkken görünür.
- Basıldığında yerel bir **hata paketi** oluşur ve kullanıcı bunu kendi eliyle paylaşır (ağ çağrısı yok). İçeriği:
  - ham kayıt (açık onayla, KVKK metni),
  - analiz çıktısı (kare kare perde, güven, neden kodları),
  - eser ve parti,
  - ayarlar,
  - uygulama sürümü,
  - kullanıcının isteğe bağlı kısa notu ("burada doğru söyledim", "arkada TV vardı").
- `scripts/hata_paketi_ac.sh`: paketi `testdata-ozel/saha/` altına açar ve gerileme testine ekler. Bu dosyalar asla commit edilmez.
- **Ekrem'e not:** "Bu sonuç yanlış" deyip paketi bana WhatsApp ya da Drive ile gönderin, `testdata-ozel`'e koyacağım.

---

## X1. "Parti kayıtlarını kaldır" bütün kayıtları siliyor (hata)

**Belirti:** Tek bir partinin kaydını kaldırmak isteyince eserin bütün parti kayıtları siliniyor.

**Yapılacaklar:**
1. Yeniden üret: Android ve web arayüz testleriyle.
2. Her kaydın **kendi** silme düğmesi olsun ("Bas kaydını kaldır"). Toplu silme ayrı ve açıkça adlandırılmış bir seçenek olsun: "Bu eserin bütün kayıtlarını kaldır (4 kayıt)".
3. Silmeden önce onay iste. Silindikten sonra 10 saniye boyunca **Geri al** seçeneği sun. Dosya bu sürede gerçekten silinmez.
4. Koristin ilerleme verisi kayıt silinince kaybolmaz.
5. Testler: tek silme, toplu silme, geri alma, süreç ölümü sırasında silme.

**DoD:**
- Tek kayıt silindiğinde diğer kayıtlar etkilenmez (test).
- Geri alma çalışır.
- Ölçülmüş veri kaybı 0.

---

## X2. Dış sesler ve "söylediğim sesten alakasız seslerin değerlendirilmesi" (E3'ün genişletilmiş hali)

**Belirti** (deneme.271, gerçek telefon):
- Dışarıdan gelen sesler hâlâ puanı bozuyor. E3 henüz başlamamıştı.
- Daha önemlisi, uygulama **koristin sesi olmayan** sesleri, kısa olmayanları da, perde olarak alıp puanlıyor.

**Temel ilke** (R-3'ün genişletilmesi, KURALLAR'a yaz):
> **Puanlanan her kare koristin kendi sesi olmalı.** Bir karenin koriste ait olduğundan emin değilsen o kareyi puanlama. Dış ses hiçbir zaman kırmızıya dönüşmez. Ama koristin gerçek hatası da gürültü bahanesiyle gizlenmez (R-2).

### X2.1 Önce teşhis (zorunlu)
- X0'dan gelen gerçek hata paketleriyle (Ekrem'den) ve sentetik külliyatla çalış. Alakasız sesin hangi yoldan puana girdiğini kare kare göster:
  - hangi perde algılayıcı,
  - hangi güven değeri,
  - hangi birim,
  - hangi karar.
- Kök nedenleri sınıfla ve PROGRESS'e tablo olarak yaz:
  - ses etkinliği tespiti eksik ya da gevşek,
  - eşikler,
  - YIN'in arka plan perdesine kilitlenmesi,
  - kısa sesler,
  - uzun süreli konuşma ya da TV,
  - başka şarkıcılar (koro çalışmasında yan yana söyleyenler),
  - kendi kulaklık sızıntısı.

### X2.2 Koristin ses imzası (kişisel ses etkinliği) — K-040: kişiye özgü ses imzası, tanıma kaydı ve enrollment yok; yerine hedefe bakmayan kare kapısı (K-040 madde 2)
- Her oturumun başında, ya da ilk kullanımda bir kez, **3–5 saniyelik "ses tanıma"** adımı: korist rahat bir ünlü söyler. Bundan bir ses imzası çıkarılır:
  - tını (MFCC ya da spektral zarf),
  - perde aralığı,
  - mikrofona yakınlık göstergeleri: doğrudan sesin yansımalara oranı, düşük frekans yakınlık etkisi, seviye.
- Her kare için "bu koristin sesi mi?" olasılığı hesaplanır. Düşük olasılıklı kareler puanlanmaz ve "ortam sesi" olarak işaretlenir.
- **Aday modeller** (lisansı, boyutu ve hızı kendin doğrula; karşılaştırarak seç):
  - konuşmacı gömme modelleri: ECAPA-TDNN (SpeechBrain), WeSpeaker ve benzerleri. Küçük ONNX sürümleri; şarkı sesinde ne kadar ayırt edici oldukları ölçülmeli.
  - kişiselleştirilmiş ses etkinliği tespiti ve kişiselleştirilmiş gürültü giderme modelleri (açık kaynak ve uygun lisanslı olanlar).
  - modelsiz taban çizgisi: tını mesafesi ile yakınlık göstergelerinin birleşimi.
- Bu adım hedef notaya bakmaz. YASAKLI'daki "hedefli" yöntemlerden farkı budur; bunu PROGRESS'e yaz.

### X2.3 Gürültüye ve eşliğe dayanıklı perde çıkarma
YIN, güçlü bir dış ses varken o sese kilitlenebiliyor. Şunları karşılaştır:
- **RMVPE** ya da **FCPE** türü modeller: eşlikli ve gürültülü müzikte vokal perdesi çıkarmak için geliştirilmiş, şarkı sesine özel modeller.
- CREPE, SwiftF0, PESTO.
- Mevcut YIN (taban çizgisi).
- İki aşamalı yol: sağlam model + düşük güvenli karelerde YIN ile çapraz kontrol.

Gürültü azaltma adayları (RNNoise, DeepFilterNet, WebRTC, platform efektleri) EK2 E3.5'teki gibi uyarlamalı ve **yalnız perde analizi için** kullanılır.

### X2.4 E3'ün maddeleri aynen geçerli
- kare güveni,
- ani sıçrama tespiti,
- vibrato ile sıçramanın ayrılması,
- sağlam merkez perde ve dışlama payı kuralları,
- kullanıcıya "şu anlar puanlanmadı" bilgisi,
- gürültülü külliyat.

### X2.5 Yeni test külliyatı
- EK2 E3.6'daki külliyata şunları ekle:
  - **sürekli yabancı ses** (konuşma, TV, başka bir şarkıcının farklı bir melodisi; ~~aynı partiyi söyleyen ikinci bir şarkıcı~~ K-040 ile kapsam dışı),
  - **yakın ve uzak mikrofon benzetimi** (oda yankısı: telifsiz, sentetik oda tepkileri).
- Sentetik "ikinci şarkıcı" farklı tınıyla sentezlenir.
- Gerçek hata paketleri (X0) ayrı bir "saha" kümesi olarak raporlanır.

**DoD (X2):**

| Kimlik | Ölçüt | Hedef |
|---|---|---|
| M-X2.1 | Korist susarken, yabancı sesin (konuşma/TV/bağırma, ayrı ayrı) puanlanan kare oranı (K-040: aynı partiyi söyleyen ikinci şarkıcı, K-045: başka şarkıcı kapsam dışı) | ≤ %1 |
| M-X2.2 | ~~Korist söylerken yanında başka bir melodi (SNR 0–10 dB): doğru söylenen notada haksız ceza~~ (K-045: kapsam dışı; konuşma/TV yanında haksız ceza M-X2.9 ile izlenir) | ~~≤ %5~~ |
| M-X2.3 | Tek bir bağırma yüzünden kırmızı nota | ≤ %1 |
| M-X2.4 | Hata yakalama (gürültülü kümede gerçek hatalar) | ≥ %98; temizde ≥ %99 korunur |
| M-X2.5 | Temiz kümede gerileme | ≤ 0,5 puan |
| M-X2.6 | Saha kümesi (Ekrem'in hata paketleri) | Her paketin kök nedeni yazılı. Düzeltilenler önce/sonra tablosuyla. Hiçbiri "kalıcı sınır" ilan edilmeden önce 3 yöntem denenmiş olmalı |
| M-X2.7 | Perde çıkarma doğruluğu (RPA, ±50 c), gürültülü vokal külliyatında | seçilen yöntemle ≥ %97 |
| M-X2.8 | Dinle/Söyle gecikmesi | Bölüm D içinde; model eklenince de |
| M-X2.9 | Korist koruma (K-045): korist söylerken arkada konuşma, TV ya da bağırma (ayrı ayrı); korist kalan kare ve değerlendirilemeyen nota | korist kalan ≥ %90, değerlendirilemeyen nota ≤ %10 |

---

## X3. Alt partiler: Tenor 1 / Tenor 2 (divisi), PDF'te yazmasa bile

**Durum:**
- Bazı eserlerde partisyonda tek bir "Tenor" portesi var, ama hoca "Tenor 1" ve "Tenor 2" kayıtlarını ayrı veriyor.
- Notada bu bölünme ya aynı portede akor (iki nota üst üste) olarak yazılıyor ya da hiç yazılmıyor; hoca sözlü olarak bölüyor.

**Yapılacaklar:**
1. **Parti modeli:** Bir partinin alt partileri olabilir: T → T1, T2; ve ileride S1/S2, A1/A2, B1/B2. Koro Paketi biçimi buna göre genişletilir, bunun için sürüm artırılır ve eski paketlerin taşınması test edilir.
2. **Hazırlayan, alt partiyi elle tanımlar:** "Tenoru ikiye böl". Kayıt yüklerken "Bu kayıt: Tenor 1" seçilebilir.
3. **Alt partinin notaları için üç yol** (otomatik seçim, hazırlayan değiştirebilir):
   - **(a) Notada akor varsa:** üst ses T1, alt ses T2. Ses ayırma (voice) bilgisi varsa o kullanılır.
   - **(b) Notada tek ses varsa ve iki kayıt da aynı melodiyi söylüyorsa:** iki alt parti aynı notaları paylaşır. Kayıttan doğrulanır.
   - **(c) Notada olmayan bir bölünme varsa:** alt partinin notaları **kayıttan çıkarılır** (X4'ün sesten nota çıkarma hattı) ve tenor portesinin ritmine ve armonisine hizalanır. Hazırlayana farklar porte görünümünde gösterilir ve onaylatılır.
4. **Tek parti algılama (E2) alt partilerle de çalışır:** "Bu kayıt Tenor gibi; Tenor 1 mi, Tenor 2 mi?" Üst/alt ses ve notayla benzerlik üzerinden bir öneri sunulur, son kararı hazırlayan verir.
5. **Korist tarafı:**
   - "Partin ne?" sorusunda alt parti seçilebilir.
   - Dinle karışımında T1 ve T2 ayrı kanallar olur.
   - Puanlama, seçilen alt partinin notalarına göre yapılır.
   - Alt parti seçilmezse ve iki alt parti farklıysa korist bir kez seçim yapmaya yönlendirilir.

**DoD (X3):**
- Akorlu tenor portesinden T1/T2 notalarının doğru çıkarılması: test külliyatında ≥ %98.
- Notada olmayan bölünmede kayıttan çıkarılan alt parti notalarının doğruluğu: ≥ %95 (X4 hattıyla). Hazırlayanın onay ekranı var.
- Alt parti kaydının doğru alt partiye önerilmesi: ≥ %95.
- Eski paketler bozulmadan açılır (taşıma testi).
- Android ve web'de aynı davranış.

---

## X4. Sesten çıkarma: "neredeyse kusursuz"

"Sesten çıkarma" burada üç işi kapsar. Her birini ayrı ölç:
- **(A) Kayıttan nota çıkarma:** tek parti kaydından nota, perde ve zaman. Alt partiler (X3-c) ve doğrulama için.
- **(B) Çok partili kayıttan parti ayırma:** tutti ya da çok partili referans kayıttan bir partiyi öne çıkarma ya da ayırma.
- **(C) Parti tanıma:** E2'nin açık kalan kısmı. Çok partili %85 ve ikili %87,5, hedefin altında.

### X4.1 Aday araştırması (önce yaz, sonra dene)
`docs/arastirma/ses-cikarma.md` dosyasında her aday için şunları tablola: lisans (AGPL ile uyum), boyut, cihazda süre ve bellek, ONNX'e çevrilebilirlik, şarkı ya da koro verisiyle eğitilmiş olup olmadığı.

En az şunlara bak:
- **(A) için:**
  - Basic Pitch (mevcut),
  - vokal perde modelleri (RMVPE, FCPE, CREPE),
  - çok sesli transkripsiyon modelleri (MT3 ailesi, Onsets and Frames türleri),
  - koro ve vokal odaklı açık modeller.
- **(B) için:**
  - **nota bilgili ayırma:** Partisyon elimizde. Bilinen notalarla NMF ya da maske tahmini en güçlü yoldur.
  - genel kaynak ayırma modelleri (Demucs/HTDemucs ve benzerleri; vokali öbür seslerden ayırır ama partileri birbirinden ayırmaz),
  - koro/SATB ayırma için yayınlanmış açık modeller (varsa).
- **(C) için:** E2'nin harmonik farkındalıklı yöntemi + nota bilgili varlık ölçüsü + (B)'nin ayırma maskelerinden gelen parti enerjileri.

Sonuç: her iş için en iyi tek yol ya da birleşim, faktöriyel deneyle seçilir. Eleneni YASAKLI'ya ölçümüyle yaz.

### X4.2 Uygulama yeri
- Ağır modeller **hazırlayan tarafında** çalışır (eser hazırlarken, arka planda, E4'ün iş altyapısıyla). Sonuçlar pakete girer. Koristin telefonu bu işi yeniden yapmaz.
- Korist tarafındaki gerçek zamanlı perde çıkarma X2'de seçilen yöntemdir.

### X4.3 Külliyat ve ölçüm
- Telifsiz sentetik SATB külliyatı (mevcut), farklı tınılar ve oda yankısıyla.
- Gerçek kayıt varsa (testdata-ozel; Ekrem'in hocadan aldığı kayıtlar) ayrı bir "gerçek" küme. Burada da yine dev/test ayrımı yapılır.

**DoD (X4):**

| Kimlik | Ölçüt | Hedef (test kümesi) |
|---|---|---|
| M-X4.1 | (A) Tek parti kaydından nota çıkarma, nota doğruluğu (perde + başlangıç ±50 ms) | ≥ %98 sentetik, ≥ %95 gerçek |
| M-X4.2 | (A) Perde doğruluğu (RPA ±50 c) | ≥ %98 |
| M-X4.3 | (B) Tutti'den parti ayırma, SDR artışı | ≥ 8 dB sentetik |
| M-X4.4 | (B) Ayrılmış partiyle puanlama, temiz tek parti kaydına göre fark | haksız ceza farkı ≤ 1 puan |
| M-X4.5 | (C) Çok partili kaydın doğru tanınması | ≥ %98 |
| M-X4.6 | (C) İkili karışımlarda iki partinin de bulunması | ≥ %95 |
| M-X4.7 | (C) Tek parti kayıtlarında | ≥ %99 korunur (E2) |
| M-X4.8 | Hazırlayan tarafında 4 dakikalık eserin işlenme süresi (S25+ sınıfı tahmini) | ≤ 3 dk, arka planda |

"Neredeyse kusursuz" hedefi bu tablodur. Bir ölçüt üç farklı yöntemle tutmazsa ENGEL yazılır, ama iş durmaz.

---

## Sıra, sürümleme, rapor

1. **X0 ve X1** → önizleme `v4.1.0-deneme.N`. Ekrem'e kısa not: silmeyi deneyin; yanlış sonuçları "Bu sonuç yanlış" ile gönderin.
2. **X2** → ara önizleme. Ekrem'e kısa not: gürültülü bir ortamda deneyin, sonuçları gönderin.
3. **X3** → önizleme. Tenor 1 / Tenor 2 kayıtlarıyla deneme.
4. **X4** → önizleme. E2'nin açık kalan kısmı burada kapanır.
5. **E4** (arka planda çalışma), sonra Görev 7'nin kalanı.

**Her adım sonunda Ekrem'e en fazla 6 satırlık Türkçe rapor:**
1. ne düzeldi,
2. önce → sonra (2 sayı),
3. telefonda neyi denemeli,
4. kalan sınır,
5. sıradaki iş ve tahmini süre.

**Tahmini süre:**
- X0: 1–2 saat
- X1: 1 saat
- X2: 10–14 saat
- X3: 6–8 saat
- X4: 12–18 saat
- Toplam: **30–43 ajan saati.**
