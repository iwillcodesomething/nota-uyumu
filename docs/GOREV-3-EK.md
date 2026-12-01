# GÖREV 3 – EK: Ölçümü sağlamlaştır, kalan açıkları kapat

> Bu ek `docs/GOREV-3.md`'ye eklenir ve onunla çakıştığında bu belge geçerlidir. Repoya `docs/GOREV-3-EK.md` olarak ekle. Önceki tüm kurallar geçerli.
> Çıkış noktası: dal `ccr-c625953d-t56843`, commit `0a374e5`. Form işaretlerinin okunması 45 işarette 44 (%97) ile tamamlandı; bunun üzerine kur.

---

## 0. Neden bu ek: dışarıdan yapılmış analizin bulguları

Repo ve ölçüm dosyaları (`docs/olcumler/g3-baslangic.json`, `g3-baslangic-hoparlor.txt`, `GERCEK-TEST-SONUCLARI.md`) incelendi. Hedeflerin bir kısmı bugünkü ölçüm yöntemiyle **güvenilir biçimde ölçülemiyor.** Önce ölçüm düzeltilmeli; yoksa doğru olmayan sayılar için ayar yapılmış olur.

| # | Bulgu | Kanıt | Sonuç |
|---|---|---|---|
| B1 | **Tempo için elle işaretlenmiş doğru veri çok az.** Bölüm başına n = 0–9 nota başlangıcı; bazı "medyan" değerleri tek bir notaya dayanıyor. | `tempo.kayitlar[*].bolumler[*].n` | Medyan ve %95 istatistik olarak anlamsız. "Tuttu/tutmadı" kararı verilemiyor. |
| B2 | **Kaçan notalar hesaba katılmıyor.** `TempoGercekTest.kt` içinde `.filter { abs(it) < 500 }` var: 500 ms'den büyük hatalar ölçümden atılıyor, ama raporda yine "500" görünüyor. | `TempoGercekTest.kt:74` | Hata olduğundan iyi görünüyor; kaçırma oranı ayrıca raporlanmıyor. |
| B3 | **Bölüm etiketinde hata.** "olcu: 81–61", "94–33" gibi ters aralıklar var. | g3-baslangic.json | Bölüm seçimi veya etiketlemesinde hata; ölçümün kendisi de etkilenmiş olabilir. |
| B4 | **Referans kayıtların kendisi notadan sapıyor olabilir.** Kızılcıklar'da ceza nedenlerinin en büyüğü "kayıt notadan farklı" (27–50 nota). Kayıtlar insan sesi ve hatasız olmayabilir (ör. `K_z_lc_klar_Bass_F_rat.mp3`). | `puan.kayitlar[*].cezaNedenleri` | "Doğru söylenmiş kayıt ≥ 95 puan" hedefi, kaydın gerçekten doğru olduğu doğrulanmadan anlamsız. Sistem hatalı referansa göre ayarlanma riski taşıyor. |
| B5 | **Hata tanımı tutarsız.** Tolerans ±35 cent, ama "±50 cent hata" da yakalanması gereken hata sayılıyor (Bisiklet: 12/40). Oktav hatası ürün kuralıyla affediliyor (0/40). "Hataların ≥ %99'unu yakala" hedefi bu tanımla ne tutabilir ne de anlamlı. | `puan.kayitlar[0].yakalama` | Hedef yeniden tanımlanmalı. |
| B6 | **Gerçek kayıtla hoparlör testi geçersiz.** Kızılcıklar'da kapsama %39–67, haksız ceza %45–100. Sebep hizalama ve referans sorunu, hoparlör değil. | g3-baslangic hoparlör satırları | B4 ve form düzeltmesinden sonra yinelenmeli. |
| B7 | **`PROGRESS.md` Definition of Done tablosu güncel değil.** Form okuma fiilen %97 iken bütün maddeler "başlamadı". | PROGRESS.md | Durum dışarıdan izlenemiyor. |
| B8 | **Web oynatıcı hâlâ 404.** | `iwillcodesomething.github.io/nota-uyumu/` | iPhone kullanıcıları için ürün yok. |
| B9 | **Ekrem'in cihazları:** Galaxy S25+, Galaxy Tab S10+, MacBook Air M4. **iPhone yok, Apple Developer hesabı yok.** Tablet ve Mac sık sık çevrimdışı. | | iPhone testi Mac'teki ücretsiz araçlarla ve uzaktan yapılmalı. |

---

## 1. Ölçüm altyapısı (önce bu; diğer her şey buna dayanıyor)

### 1.1 Tek doğruluk kaynağı ve otomatik durum tablosu
- `scripts/tam_olcum.sh` bütün ölçümleri (OMR, form, ölçü yolu, tempo, puanlama, hoparlör) çalıştırıp tek bir dosyaya yazsın: `docs/olcumler/son.json`.
- `scripts/durum_tablosu.py` bu dosyadan `PROGRESS.md`'deki Definition of Done tablosunu **otomatik** üretsin. Hedef, son değer, başlangıç değeri, ✓/✗ ve son güncelleme commit'i görünsün.
- Bir ölçütü değiştiren her commit'in mesajına değişimi yaz, ör. "Kızılcık Alto 65,8 → 81,2".
- Önceki en iyi değerden geriye gidiş olursa betik hata versin ve hangi ölçütün gerilediğini yazsın.

### 1.2 Tempo için güvenilir doğru veri (B1, B2, B3)
1. **Kapsam:** Her kayıtta eserin **tamamına** yayılmış, **en az 150 nota başlangıcı** işaretle (tek ses kayıtlarında bütün notalar).
2. **Yarı otomatik işaretleme:** İki bağımsız yöntemle aday üret:
   - (a) spektral akı ve faz sapması ile başlangıç tespiti,
   - (b) perde değişimi ile başlangıç: f0 eğrisinde nota değişimi. Şarkı sesinde legato geçişler enerji tepkisi vermediği için bu ikinci yöntem şart.

   Adaylara notadan gelen beklenen sırayı uydur. İki yöntemin **≤ 30 ms** içinde uyuştuğu yerleri kabul et. Uyuşmayanları spektrogram + f0 + nota görselini üst üste koyup tek tek kendin incele ve karar ver. Emin olunamayan notaları "belirsiz" olarak işaretle ve ölçüme katma; oranını raporla.
3. **Düzeltmeler:**
   - `abs(it) < 500` filtresini kaldır. Hatayı olduğu gibi say; ayrıca **kaçırma oranını** (|hata| > 300 ms) raporla.
   - Ters ölçü aralığı hatasını (B3) düzelt ve bunun için bir test yaz.
4. **Rapor:** Her kayıt ve her grup (tek parti / tutti-piyanolu) için şunları yaz: n, medyan, %95 (bootstrap ile %95 güven aralığı), ≤ 50 ms oranı, kaçırma oranı, fermata sonrası medyan. Güven aralığı hedefin iki yanına taşıyorsa sonucu "belirsiz" diye raporla, "tuttu" deme.

### 1.3 Üç yönlü karar: nota mı, okuma mı, kayıt mı? (B4)
Kayıtla notanın uyuşmadığı her nota için şu üç kaynağı karşılaştır:
- **PDF:** gözle doğrulanmış doğru nota,
- **OMR çıktısı,**
- **kayıtta duyulan nota:** f0 ve çok perdeli analiz.

Her uyuşmazlığı şu sınıflardan birine koy:

| Sınıf | Anlamı |
|---|---|
| `OMR_HATASI` | Okuma yanlış |
| `HIZALAMA_HATASI` | Kayıt yanlış yere oturmuş |
| `KAYIT_SAPMASI` | Kaydı söyleyen notadan farklı söylemiş: yanlış nota, süsleme, farklı ritim |
| `DUZENLEME_FARKI` | Kayıt başka bir düzenleme ya da baskı |
| `BELIRSIZ` | Karar verilemiyor |

Sonucu `testdata-ozel/hakem/<kayit>.json` dosyasına yaz.

**Kural:** Puanlama ve "doğru söylenmiş kayıt" ölçütleri yalnızca **kaydın notaya uyduğu doğrulanmış notalarda** hesaplanır. `KAYIT_SAPMASI` olan notalar ölçümden çıkarılır, sayısı raporlanır. Sistem hatalı referansa göre **asla** ayarlanmaz.

Kayıt sapmalarının özetini `GERCEK-TEST-SONUCLARI.md`'ye yaz, ör. "Bas kaydında 380 notadan 31'i notadan farklı söylenmiş". Böylece Ekrem hangi kaydın güvenilir referans olduğunu görür.

### 1.4 Hatanın net tanımı (B5)
Puanlama sözleşmesini `docs/PUANLAMA.md`'de yaz ve testlere bağla:

| Sapma | Sınıf | Ürün davranışı | Hedef |
|---|---|---|---|
| ≤ 35 cent | Doğru | yeşil | haksız ceza ≤ %1 |
| 35–80 cent | Sınır | sarı ("biraz pes/tiz"), puanı kısmen düşürür | Ayrıca raporlanır; ≥ %99 hedefine girmez. Sarı veya kırmızı gösterilme oranı ≥ %90 |
| ≥ 80 cent, yanlış nota (≥ 300 cent) | Hata | kırmızı | **≥ %99 yakalanır** |
| Oktav farkı | Oktav | Varsayılan: **hata** ("bir oktav aşağıda söyledin"). Ayarlardan "Oktav farkını affet" açılabilir (ör. bir erkek, kadın partisini çalışırken). | Varsayılan ayarda ≥ %99 yakalanır |

Oktav varsayılanı ürün kararıdır. `KARARLAR.md`'ye gerekçesiyle yaz: koroda partinin kendi oktavında söylenmesi esastır; affetmek yanlış öğrenmeye yol açar. Eski davranışı isteyen kullanıcı için ayar var.

**Hata ekleme testi** bu sınıflara göre yeniden tasarlansın:
- ±40, ±60 cent (sınır),
- ±100, ±200, ±300 cent ve diyatonik yanlış nota (hata),
- ±1200 cent (oktav).

Hatalar yalnızca §1.3'te doğrulanmış notalara eklensin.

---

## 2. Hizalama: güven puanı ve kalan sorunlar

### 2.1 Bölüm bölüm güven puanı (DoD 8)
Her bölüm ve her ölçü için şu özelliklerden bir güven puanı hesapla:
- yerel DTW yolunun ortalama maliyeti (eserin genel ortalamasına göre),
- yerel kroma benzerliği,
- nota başlangıçlarının uyumu (beklenen başlangıçta onset var mı),
- yerel tempo oranının akla yatkınlığı (0,5–2,0 dışında ya da bir önceki ölçüye göre > ×1,4 sıçrama),
- form sıçramasına yakınlık.

**Eşiği ölçümle seç.** §1.2 ve §1.3'teki doğru verilerden "doğru hizalanmış" ve "yanlış hizalanmış" ölçü etiketlerini üret. Basit bir lojistik model ya da ağırlıklı toplam kur. Eşiği öyle seç ki **yanlış hizalanmış ölçülerin ≤ %1'i "güvenilir" sayılsın**; bu koşulda kapsamayı en yükseğe çıkar. ROC eğrisini ve seçilen noktayı raporla.

**Ürün davranışı:**
- Güvensiz ölçüler puana katılmaz.
- Nota şeridinde gri gösterilir: "Kayıt burada notaya tam oturmadı".
- Sonuç kartında "değerlendirilen ölçü oranı" yazar.
- Bölümün yarısından fazlası güvensizse uygulama koriste kaydı ve formu kontrol etmesini önerir.

### 2.2 Tempo akla yatkınlığı hizalamanın içinde olsun (J'entends'teki ×1,5–1,8 sıçramalar)
- DTW ya da Viterbi'ye **eğim kısıtı** ekle: adım deseni ile yerel tempo oranı 0,5–2,0 arasında kalsın.
- Tempo değişimine **düzgünlük cezası** ekle: ardışık ölçülerin tempo oranları arasındaki log farkı cezalandırılsın.
- Notada rit., accel., fermata ya da tempo işareti olan yerlerde bu ceza gevşesin. Form okumada metin işaretleri zaten OCR ile okunuyor; tempo terimlerini de ekle.
- Etkisini J'entends ve Bisiklet'te §1.2'nin doğru verisiyle ölç. Bisiklet gerilememeli.

### 2.3 Oktav katlamalı ve çok partili kayıtlar (J'entends soprano-tenor)
Kroma özellikleri oktav bilgisini attığı için soprano ve tenoru bir oktav aralıkla aynı melodide söyleyen bir kaydı "tek parti" sanıyor. Çözüm:
- Parti tespiti için **oktav bilgisini koruyan** özellikler kullan: CQT ya da Basic Pitch'in çok perdeli çıktısı. Bir notanın iki oktavda da duyulup duyulmadığına bak.
- Her parti adayı için "bu kayıtta bu parti var mı" olasılığını ayrı hesapla; birden fazla partiyi aynı anda kabul edebil.
- Arayüz: "Bu kayıtta Soprano ve Tenor birlikte (oktav aralıklı) söylüyor." Puanlamada koristin seçtiği parti kullanılsın. Oktav kontrolü o partinin kendi oktavına göre yapılsın.

### 2.4 "Notada olmayan ses" (%14–20) ve farklı düzenleme
§1.3'teki karar sınıflarıyla J'entends'in her kaydını incele:
- Fazlalık piyano kaynaklıysa hesaptan piyanonun beklenen perdelerini çıkar.
- Hesaplama hatasıysa düzelt.
- Gerçekten farklı düzenlemeyse kullanıcıya açıkça göster ve o bölümlerin güvenini düşür.

---

## 3. Kızılcıklar ve tekrarlı eserler: kapanış
1. **Form okuma:** Okunan formun (44/45) doğru açılım sırasını her kayıt için doğru ölçü yoluyla karşılaştır. Okunamayan tek işareti bul; form düzenleyiciyle düzeltilebildiğini test et.
2. **Yeniden ölç:** §1.3'ten sonra yalnızca doğrulanmış notalarda şunları ölç: Kızılcıklar'ın 3 kaydının puanı, ölçü yolu örtüşmesi, tempo.
3. **Hedef tutmazsa:** Kalan haksız cezaları nedenlerine göre sınıflandır: vibrato, portamento, ünsüz, akort, hizalama. Sırayla şu önlemleri dene:
   - **vibrato:** notanın sürdüğü sürece ortalama perde, kısa pencereli medyan değil;
   - **portamento:** notanın baş ve son %15'ini puanlamadan çıkar (perde geçiş bölgesi);
   - **ünsüz ve kısa notalar:** sesli kısım (voiced) en az X ms değilse puanlama.

   Her önlemi ayrı ayrı ölç. Eklenen hataları yakalama oranını düşüren önlemi uygulama.

---

## 4. Puanlama ve hoparlör: kapanış
1. **Karar #3:** Akort kayması affını yalnızca tolerans içindeki ölçümlerden hesapla. Önce/sonra ölçümünü §1.4 tanımlarıyla yap.
2. **Hoparlör deneyini gerçek kayıtlarla yinele:**
   - korist: §1.3'te doğrulanmış notalar;
   - hoparlör: diğer partilerin gerçek kayıtları;
   - başlangıçta Bisiklet, Kızılcıklar ancak §3'ten sonra.

   Hedefler: haksız ceza ≤ %1, hata kaçırma ≤ %1, puan farkı medyan ≤ 2 / %95 ≤ 5, kapsama ≥ %90. Bunlar "puan verilen" koşullarda geçerli; puanın verilmediği koşullar (gürültülü oda, yankılı salonda yüksek ses) ayrıca listelensin.
3. **Kendi yankı engelleyicimiz (2.4):** Zorlu koşullarda puan verilebilen durum sayısını hedefleri bozmadan artırıyorsa uygulamaya bağla. Artırmıyorsa gerekçeyi ölçümle yaz ve kodu deneysel bayrağın arkasında bırak.

---

## 5. Web oynatıcı yayını (B8)
1. Son `main` çalışmasında `pages` işinin günlüğünü oku. Olası durumlar:
   - Pages kaynağı yanlış ya da ayarlanmamış,
   - `github-pages` ortamı için dal koruma kuralı var (deploy yalnızca belirli dallardan),
   - iş hiç çalışmadı,
   - artifact yolu boş.
2. **Kodla çözülebiliyorsa** düzelt. İş akışına `workflow_dispatch` ekle, böylece yayın elle de tetiklenebilir. Yayından sonra CI'da `curl` ile sayfanın 200 döndüğünü, manifest ve service worker dosyalarının bulunduğunu kontrol eden bir **duman testi** ekle.
3. **Sorun depo ayarındaysa** `PROGRESS.md`'ye Ekrem için tam adımları yaz: hangi sayfada, hangi kutuda, neyi seçecek, kaydettikten sonra hangi düğmeye basacak.

---

## 6. Gerçek cihaz testi: Ekrem'in cihazlarına göre (B9)
`docs/CIHAZ-TESTI-20DK.md` hazırla. Her adım "şunu yap, şunu görmelisin, sonucu buraya yaz" biçiminde olsun:

- **Galaxy S25+ (asıl cihaz):**
  - APK kurulumu,
  - Kızılcıklar ile eser hazırlama: süre ve elle düzeltme sayısı,
  - formun kontrol edilmesi,
  - paketi WhatsApp'tan gönderip tekrar açma,
  - kulaklıklı ve hoparlörlü söyleme: puanlar ve gri ölçü oranı,
  - otomatik gecikme ölçümü.
- **Galaxy Tab S10+:** Aynı paketi aç. Tablet yerleşimi bozuk mu? Bölünmüş ekranda (split screen) çalışıyor mu?
- **İki cihazla hoparlör testi:** S25+ uygulamayı çalıştırır, Tab S10+ "test koristi" dosyasını çalar (önceki D1–D9). Sonuç tek dokunuşla CSV olarak dışa aktarılsın.
- **iPhone yerine, MacBook Air M4 ile** (iPhone ve ücretli Apple Developer hesabı yok):
  - Mac'te **Safari** ile web oynatıcı: paket açma, dinleme, mikrofonla söyleme.
  - **Xcode'un ücretsiz iOS Simülatörü** (ücretli hesap gerekmez): simülatördeki iPhone Safari'de web oynatıcıyı aç, ana ekrana ekle, paketi Dosyalar'dan aç. Simülatörün mikrofon ve ses kısıtlarını belgede belirt.
  - Kurulum adımlarını yaz: Xcode'u App Store'dan indirme, Simülatörü açma. Yaklaşık indirme boyutunu da belirt.
- **Uzaktan gerçek cihaz (isteğe bağlı):**
  - Firebase Test Lab'ın ücretsiz kotasıyla gerçek bir Samsung'da enstrümantasyon testleri.
  - BrowserStack'in açık kaynak programına uygunluk.

  Gerekli hesap adımlarını `EKREM'İN YAPMASI GEREKENLER`'e yaz. Ekrem yapmazsa bu kısım atlanır, iş durmaz.

---

## 7. Güncellenmiş Definition of Done
§1.1'deki betik bu tabloyu otomatik üretir. "Tuttu" denebilmesi için güven aralığının hedefin içinde kalması gerekir.

| # | Ölçüt | Hedef |
|---|---|---|
| 1 | Form işaretleri | ≥ %95 (şu an %97) ve okunamayan işaret düzenleyiciyle düzeltilebilir |
| 2 | Ölçü yolu örtüşmesi (10 kayıt) | ≥ %98 |
| 3 | Doğru söylenmiş kayıtlar, yalnızca §1.3'te doğrulanmış notalarda | ≥ 95 puan |
| 4 | Hata yakalama (§1.4: ≥ 80 cent, yanlış nota, oktav [varsayılan]) | ≥ %99 |
| 4a | Sınır (35–80 cent) sarı/kırmızı gösterimi | ≥ %90, ayrıca raporlanır |
| 5 | Tempo (≥ 150 doğru başlangıç/kayıt) | medyan ≤ 60 ms; %95 ≤ 150 ms; kaçırma ≤ %2; fermata sonrası ≤ 60 ms; tek parti ve tutti ayrı |
| 6 | J'entends | oktav katlamalı çok partili kayıt doğru tanınır; "notada olmayan ses" açıklanır; akla yatkın olmayan tempo sıçraması 0 |
| 7 | Hoparlör (puan verilen koşullarda, gerçek kayıtlarla) | haksız ceza ≤ %1, hata kaçırma ≤ %1, fark ≤ 2 / ≤ 5, kapsama ≥ %90 |
| 8 | Hizalama güveni | yanlış hizalanmış ölçünün ≤ %1'i "güvenilir" sayılır; güvensizler gri ve puan dışı |
| 9 | Web oynatıcı | canlı + CI duman testi |
| 10 | Gerileme | `tam_olcum.sh` yeşil; DoD tablosu otomatik |
| 11 | Belgeler | `PUANLAMA.md`, `CIHAZ-TESTI-20DK.md` (S25+, Tab S10+, Mac Safari + iOS Simülatörü), sürüm notları, E3 raporu |

---

## 8. Çalışma sırası
1. §1 (ölçüm altyapısı) → yeni başlangıç ölçümü "G3-EK başlangıç".
2. §3 (Kızılcıklar) ve §2.1 (güven puanı).
3. §2.2–2.4 (tempo akla yatkınlığı, J'entends).
4. §4 (puanlama ve hoparlör).
5. §5 (Pages). Paralel yürüyebilir; erken bitir, çünkü Ekrem bekliyor.
6. §6 (cihaz planı), belgeler, PR → `main` → imzalı APK + web yayını → son rapor.

İş bölümü: bağımsız işleri alt ajanlarla paralel yürüt. Örneğin §5 ve §6, §1–3 ile aynı anda ilerleyebilir.

## 9. Son rapor (Ekrem'e, sade Türkçe)
- **Önce/sonra:** ör. "Kızılcıklar'da doğru söylenmiş alto kaydı 66 puan alıyordu, şimdi 96".
- **Referans kayıtlar ne kadar güvenilir:** ör. "Bas kaydında 380 notadan 31'i notadan farklı söylenmiş".
- **Hangi durumlarda puan verilmiyor ve neden.**
- **Web oynatıcının linki ve çalıştığının kanıtı.**
- **20 dakikalık test planı:** S25+, Tab S10+, Mac.
- **Hâlâ tutmayanlar** ve dürüst gerekçeleri.
