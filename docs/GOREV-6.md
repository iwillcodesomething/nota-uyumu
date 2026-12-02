# GÖREV 6: v3.0, koroya gönderilecek sürüm

> Önceki görev belgelerindeki bütün kurallar geçerli: 0 TL, telif, KVKK, AGPL, uyum kontrolü, humanizer ve TASARIM §3, ölçmeden iddia yok, ölçütü gevşetme yok, main'e force-push yok. Ek kural: uygulama **hiçbir ağ çağrısı yapmaz** (güncelleme denetimi dahil); her şey cihazda kalır.
> Bu belgeyi `docs/GOREV-6.md` olarak ekle. Çıkış noktası: `main` = v2.6.246.
> **v3.0'ın tanımı:** §4'teki DoD'un tamamı sağlandığında sürüm 3.0.0 olur. O zamana kadar önizleme sürümleri `v3.0.0-deneme.N` olarak çıkar. Bu sürüm 40 kişilik koroya gönderilecek: koristin ilk 5 dakikası ve sıfır çökme her şeyden önemli.

---

## 0. Başlangıç
1. **Durum tablosunu düzelt.** `PROGRESS.md`'nin başındaki otomatik DoD tablosu hâlâ Görev 3'ünkü. `durum_tablosu.py` artık **etkin görevin** DoD'unu üretsin; eski görevlerin tabloları "Tamamlandı" bölümüne özet olarak insin. Bunu bir testle güvenceye al.
2. **T11 kararı (Ekrem, 02.12.2026):** (a) Şarkı sözü okuma deneysel kalır, uygulamaya bağlanmaz. Doğruluk ≥ %95 olursa yeniden değerlendirilir (§1 T11'e bak).
3. "G6 başlangıç" ölçümünü al ve limit hatırlatıcısını kur.

---

## 1. İş alanı A: kalan teknik engeller

Görev 5'te denenip geri alınan yöntemleri **tekrarlama**; aşağıdaki yeni yaklaşımları dene. Her biri için önce/sonra ölç, iyileştirmeyeni geri al.

### T1/T2: Arka planlı kayıtta ölçer ve hata yakalama
- **Kök neden (G5'te ölçüldü):** Soprano'da 4–5 birimde YIN bir–iki oktav aşağıyı ölçüyor. Oktav hatası yakalamak için tutulan "oktav kabulü" bu yanlış ölçümü geçiriyor. İki hedef birbiriyle çatışıyor.
- **Yeni yaklaşım: oktav kararını ikinci, bağımsız bir tahminciye ver.**
  - Uygulama Basic Pitch modelini (ONNX) zaten içeriyor. Onun nota olasılık çıktısından hedef perdede ve bir/iki oktav altında ayrı ayrı kanıt çıkar.
  - Bir birimi "oktav hatası" saymak için şu iki koşul **birlikte** sağlanmalı:
    - (1) YIN ve Basic Pitch ikisi de alt oktavı göstermeli,
    - (2) hedef oktavdaki kanıt eşiğin altında olmalı.
  - YIN alt oktavı gösteriyor ama Basic Pitch hedef oktavda güçlü kanıt veriyorsa ölçüm hedef oktava düzeltilir.
  - Notadan bilinen öbür partilerin o andaki perdeleri Basic Pitch kanıtında maskelenir.
  - Hesap maliyeti: Basic Pitch yalnızca belirsiz birimlerde ve oktav şüphesi olan notalarda çalışsın. Canlı göstergede değil, sonuç hesabında. S25+'ta süreyi ölç.
- **Kabul:**
  - T1: Arka planlı kayıtlarda ±25 haksız ceza ≤ %5; ölçer belirsizliği (±40/±60 c pencerede) ≤ 15 c.
  - T2: Hata yakalama ≥ %99 (asıl tanım) ve oktav hatası yakalama ≥ %98.
  - Bisiklet gerilemez.
  - Tutmazsa ENGEL: en iyi değer, kalan birimlerin sınıflandırması ve 3 örneğin spektrogram kanıtı.

### T7: Tempo sıçramaları (93 → 20 → hedef 0)
1. **Önce hakemle doğrula.** Kalan 20 sıçramanın her birini görsel olarak incele (kayıt, hizalama yolu, nota). Her birini şu sınıflardan birine koy:
   - **gerçek müzikal değişim:** notada işaretli ya da açıkça duyulan rit., fermata, tempo değişimi,
   - **hizalama hatası,**
   - **notada olmayan bölüm:** giriş, kuyruk, ara.
2. **Ölçütü netleştir (gevşetme değil).** Sıçrama sayısı, yalnız hakemin "hizalama hatası" dediği sıçramaları sayar. Gerçek müzikal değişimler ayrı sütunda raporlanır. Sınıflandırmayı `testdata-ozel/hakem/` altına yaz, sayıları `GERCEK-TEST-SONUCLARI`'na koy.
3. **Hizalama hatası ve notada olmayan bölümler için:** formu bilinmeyen eserde başta ve sonda "ekleme" durumları; bölüm sınırlarında cezalı "notadan sapma" durumu; işaretsiz rit./fermata için yumuşak bir yavaşlama modeli (ardışık ölçülerde tek yönlü, sınırlı değişim cezasız).
4. **Kabul:** Hizalama hatası sınıfındaki sıçrama sayısı = 0. Ölçü yolu örtüşmesi ve güven ölçütleri gerilemez.

### T9: Tempo, tutti kayıtlar
- **Kanıt:** Tek parti hedefleri tuttu, %95 sınırda (150,3 ms). Tutti'de %95 211 ms, kaçırma %3,6.
- **Yaklaşım:**
  - Tutti kayıtta başlangıcı partilerin ortak kanıtıyla belirle: her partinin beklenen notası için ayrı başlangıç olasılığı, sonra uzlaşma.
  - Partilerin ayrı kayıtları varsa tutti başlangıçlarını onlarla çapraz doğrula.
  - Hâlâ 150'den az doğru başlangıcı olan 4 kayıt için doğru veriyi tamamla.
- **Kabul:** Her kayıtta ≥ 150 başlangıç. Tek parti ve tutti ayrı ayrı: medyan ≤ 60 ms, %95 ≤ 150 ms, kaçırma ≤ %2; güven aralığı hedefin içinde.

### T11: Şarkı sözü (deneysel; yalnız doğruluk çalışması)
Ürüne bağlama. Yalnızca doğruluğu artırmayı dene:
- Türkçe heceleme kurallarıyla hece bölme,
- tire, boşluk ve x konumlarıyla dinamik programlama ile hece–nota eşleme,
- OCR'ı porte altı şeridine kırpılmış görüntüde çalıştırma.

≥ %95'e ulaşırsa raporla; karar yine Ekrem'de.

---

## 2. İş alanı B: dağıtıma hazırlık (Android ve web birlikte)

### D1: Korist ve hazırlayan modları
- **Varsayılan korist modu. Kitaplık:**
  - küçük başlık,
  - **en üstte eser listesi** (son çalışılan en üstte),
  - tek ana düğme: "Gruptan gelen eseri aç",
  - gizlilik için tek satır + bağlantı.
  - Eser hazırlama araçları (PDF, fotoğraf, galeri, ses kaydından parti, referans kaydı, düzeltme, paketleme) korist modunda **görünmez.**
- **Hazırlayan modu:** Ayarlar → "Eser hazırlayan benim" anahtarıyla açılır. Bugünkü bütün araçlar burada.
- **Eser ekranı (korist):** "Referans kaydıyla eşleştir" kartı yok. Kayıt varsa yalnız "Kayıttaki tempo, %100" bilgisi görünür.
- **Paket açan kişi** korist modunda kalır.
- Web oynatıcı zaten korist odaklı; aynı Kitaplık düzenine getir.

### D2: Partiyi hatırlama
- İlk açılışta "Partin ne?" sorusu: Soprano 1/2, Alto 1/2, Tenor 1/2, Bas 1/2, "Bilmiyorum".
- Her eserde bu parti seçili açılır. Eserde aynı parti yoksa en yakın eşleşme seçilir (ör. "Bas 1" yoksa "Bas"); yoksa sorulur.
- Parti kartları kompakt bir seçiciye dönüşür. Ayarlardan değiştirilebilir.

### D3: İlk açılış akışı
- Yeni kurulumda sıra: Parti seç → "Koro grubundan gelen eser dosyasına dokun, Nota Uyumu ile aç" (2 görsel; telifsiz örnek eserle) → ilk "Dinle".
- Uygulama paketle açıldıysa doğrudan o esere gider, yalnız parti sorulur.
- **Ölçüt:** Paketle açılan yeni kurulumda ilk sese ≤ 3 dokunuş. Emülatör ve Playwright testi.

### D4: Kurulum ve güncelleme rehberi
- `docs/KORISTLER-ICIN.md` ve uygulama içi Yardım:
  - APK nasıl indirilir,
  - "Bilinmeyen kaynaklardan yükleme" izni nasıl verilir: Samsung (One UI), Xiaomi (HyperOS/MIUI) ve Google Pixel için ayrı, kısa adımlar,
  - güncelleme nasıl yapılır: yeni APK eskinin üzerine kurulur, eserler ve sonuçlar kaybolmaz.
- Ekran görüntüsü üretemediğin arayüzler (Samsung, Xiaomi) için metin yeterli. Ekrem'in sonradan ekleyebileceği görsel yerleri işaretle.
- **Güncelleme denetimi yok** (ağ çağrısı yok). Sürüm numarası Ayarlar'da ve Yenilikler'de görünür.
- **Test:** Eski sürüm (v2.6.246) kurulu emülatöre v3 kurulur. Eserler, skorlar, ayarlar ve parti korunur.

### D5: Sıfır çökme ve veri güvenliği
- **Global hata yakalayıcı:** Çökme olursa yerel bir hata günlüğü yazılsın. Bir sonraki açılışta "Uygulama beklenmedik şekilde kapandı. Hata raporunu paylaşmak ister misin?" sorulsun (Sorun bildir altyapısıyla; ağ yok, kullanıcı WhatsApp ya da e-postayla paylaşır).
- **Bozuk ya da yarım paket, desteklenmeyen dosya, dolu depolama, mikrofon izni reddi, kulaklık çıkarılması, telefon araması gelmesi:** her biri için anlaşılır Türkçe mesaj ve uygulamanın ayakta kalması. Her biri için bir test.
- **Kayıtlı veri biçimi sürümlü olsun.** v2.x verisinin v3'e taşınması test edilsin.

### D6: Performans tabanı
- Soğuk açılış, paket açma, Dinle'ye basınca ses başlama gecikmesi ve uzun eserde (24 sayfa) bellek ölçülsün; emülatörde ve mümkünse Firebase Test Lab ücretsiz kotasında gerçek bir Samsung'da.
- **Hedefler:** Soğuk açılış ≤ 2 sn, Dinle → ses ≤ 300 ms, çökme yok.

---

## 3. Paralel düzen ve hız
En fazla 3 alt ajan, dosya sahipliğine uy:
- **Ana oturum:** T1/T2 (`Scoring`, `Pitch*`, `Yin`, Basic Pitch entegrasyonu)
- **Alt ajan A:** T7, T9 (`ScoreAligner`, tempo, hakem betikleri), sonra T11
- **Alt ajan B:** D1, D2, D3 (Android `ui/` ve web arayüzü; `AppViewModel` bölünmüş yapısını kullan)
- **Alt ajan C:** D4, D5, D6 (yardım, belgeler, hata yakalama, veri taşıma, performans testleri)

Ara denemelerde hızlı alt küme ve önbellek kullan. Tam ölçüm ve emülatör testleri birleştirmeden önce. CI'ı bekleme. PR'ı uyum ve testler yeşilse kendin birleştir. 3 denemede çözülmeyen sorunu ENGEL yaz, kanıtla ve devam et.

## 4. Definition of Done (v3.0)

| # | Ölçüt | Hedef |
|---|---|---|
| T1 | Arka planlı kayıt | ±25 haksız ceza ≤ %5; belirsizlik ≤ 15 c; Bisiklet gerilemez |
| T2 | Hata yakalama | ≥ %99; oktav hatası yakalama ≥ %98 |
| T7 | Tempo sıçraması | Hizalama hatası sınıfında 0; müzikal değişimler ayrı raporlu |
| T9 | Tempo | ≥ 150 başlangıç/kayıt; tek parti ve tutti: medyan ≤ 60, %95 ≤ 150 ms, kaçırma ≤ %2 |
| T11 | Şarkı sözü | Deneysel; doğruluk raporlu |
| D1 | Korist modu | Varsayılan; hazırlayan araçları gizli; Android ve web |
| D2 | Parti hatırlama | İlk açılışta sorulur, her eserde seçili |
| D3 | İlk ses | Paketle yeni kurulumda ≤ 3 dokunuş (test) |
| D4 | Kurulum ve güncelleme | Rehber hazır; v2.6 → v3 güncellemesinde veri korunur (test) |
| D5 | Dayanıklılık | Hata yakalayıcı + 7 hata senaryosu testi; uygulama ayakta kalır |
| D6 | Performans | Soğuk açılış ≤ 2 sn, Dinle → ses ≤ 300 ms |
| — | Durum tablosu | Etkin görevin DoD'u otomatik |
| — | Gerileme | `tam_olcum.sh` yeşil; hiçbir ölçüt gerilemedi |
| — | Sürüm | Hepsi ✓ ya da gerekçeli ENGEL ise sürüm 3.0.0: imzalı APK + web + Türkçe sürüm notu |

**ENGEL ve sürüm:** T1, T2, T9 araştırma gerektiriyor. Bunlardan biri ENGEL kalırsa v3.0 yine çıkabilir, **ama** D1–D6 tamamen ✓ olmalı ve ENGEL'in koriste görünen etkisi (ör. "bu eserde puan yol göstericidir" notu) üründe açıkça belirtilmeli. D maddelerinden biri eksikse sürüm 3.0.0 olmaz.

## 5. Son rapor (Ekrem'e, en fazla 12 satır, sade Türkçe)
- Teknik engellerin önce → sonra sonuçları (tek satır her biri)
- Koristin ilk açılışta ne gördüğü (2–3 cümle) ve önce/sonra ekran görüntüleri
- APK ve web linkleri, kurulum rehberinin yeri
- Koroya göndermeden önce benim yapacağım tek kontrol
