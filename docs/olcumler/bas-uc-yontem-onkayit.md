# Bas aralığı üç yöntem — ön-kayıt (Ekrem kararı, K-065 / K-068 / K-069 sonrası)

Tarih: 05.12.2026. Bu belge ilk ölçümden ÖNCE commit edilir; seçim ve karar kuralı sonradan değişmez. Sonradan
eklenen her şey sonda "Sonuç" ve "ön-kayıttan sapma" başlıklarıyla yazılır. Telif: yalnız özet sayılar; ses, nota ve
nota düzeyi döküm commit edilmez.

## 1. Kapsam ve beklenti

- Ekrem: X5 ENGEL (K-068) kabul; gerçek kayıtta hızlı notadaki sorun bas aralığında (#54: hızlı notada genel haksız %4,9,
  Kızılcık Bas %10,4, değ. yok %18,4). A1 Kızılcık Bas haksız %7,30 (26/356; #65, K-069 ürünü).
- A1 teşhisi (`a1-bas-onkayit.md` §1): Kızılcık Bas'ın 26 haksızının %58'i gerçek tiz söyleyiş/ton kayması (ölçüm
  doğru), %12 ölçüm gürültüsü, %12 kısa nota, %12 nota başı, %4 oktav. Üç yöntem de ölçüm katmanında olduğu için
  ulaşılabilecek tavan en çok ≈ 10 nota (gürültü + kısa + nota başı + oktav); A1 ≤ %5 için ≥ 9 notanın düzelmesi gerekir.
  **Önceden beklenti: A1 hedefi büyük olasılıkla tutmaz**; X5 Bas hızlı notada etki ayrıca ölçülür.

## 2. Bas aralığı (hedefsiz kural; `BasAraligi.kapsamda`)

Bir kare (yöntem 1–2) ya da nota (yöntem 3) bas aralığındadır ⇔ şunlardan biri:
- kör ölçülen perde (yöntem 1–2: o karenin kör kestirimi; yöntem 3: notanın ölçümlerinin ortancası) < Sol3 (MIDI 55);
- o andaki yazılı nota < Sol3;
- parti bas partisi: adı Bas/Bass/Basso/B ile başlıyor ya da yazılı notalarının ortancası < Mi3 (52).
Yazılı nota YALNIZ kapsam ve zaman sınırı (pencere nota dışına taşmasın) için okunur; hiçbir yöntemin KARARI yazılı
perdeye bakmaz (düzeltilen değer yalnız ses ve kör kestirimlerden).

## 3. Yöntemler (her biri ayrı bayrak, varsayılan kapalı; ürün değişmez)

**Yöntem 1 — temel doğrulaması (`BAS_TEMEL=<θ>`; `BasAraligi.temelDogrula`).** Bas karesinde kör kestirim f0'ın
(YIN zincirinde YIN, ürün zincirinde SwiftF0) çevresinde 186 ms'lik, nota sınırına kırpılmış Hann pencereli tek
spektrumda harmonik güçleri (±25 c üç noktanın en büyüğü):
- f0/2'nin tek katları (f0/2, 3f0/2, 5f0/2, 7f0/2) toplamı ≥ θ × f0'ın katları (f0…4f0) → temel f0/2 (−12);
- değilse, f0'ın tek katları (f0, 3f0, 5f0, 7f0) < θ/4 × çift katları (2f0…8f0) → temel 2f0 (+12);
- pencere f0/2'nin 4 periyodundan (8/f0 sn) kısaysa karar yok. Düzeltilmiş değer hedefli akışa (`HedefliAkis.karar`)
  kör kestirim olarak girer (geri kalan zincir aynı).
- Adaylar: θ ∈ {0,25; 0,5}.

**Yöntem 2 — yalnız bas aralığında uzun pencere (`BAS_UZUN=<ms>`).** Bas karesinde kör kestirim: YIN zincirinde
karenin merkezine ortalanmış L ms'lik YIN (tek pencere, medyan süzgeçsiz; güven > 0,75), ürün zincirinde (SwiftF0'ın
pencereleri model içinde sabit) aynı L ms içindeki sesli SwiftF0 karelerinin ortancası (≥ 3 kare). Pencere o andaki
yazılı notanın zaman sınırına kırpılır (kısa notada komşu notaya taşmaz); kırpılan pencere 1024 analiz örneğinden (46 ms,
kısa pencere) kısaysa ya da uzun pencere ses bulamazsa kısa pencerenin değeri kalır.
- Adaylar: L ∈ {90; 140} ms (96 Hz'de ≥ 8 periyot; bugünkü YIN'in integral penceresi ≈ 30 ms ≈ 2,9 periyot).

**Yöntem 3 — kör oktav yolunun bas perde sınıfına genişletilmesi (`BAS_SINIF=besli|hepsi`; `OktavKarari.korSinif`).**
K-069 kör oktav adımı bir notada oktav değiştirmediyse ve nota bas aralığındaysa aynı ölçütle (aday Basic Pitch kanıtı
≥ 0,3 ve ortanca kümesinin 2 katı) ek adaylar sorulur: `besli` ±19 yarım ses (1902 c; ölçer 3. harmoniğe ya da 1/3 alt
harmoniğe kaymış), `hepsi` ayrıca ±1 yarım ses (±1 adayı ve ortanca kesin perdeyle, ±19 komşu ±1 yarım sesin en
güçlüsüyle karşılaştırılır). Taşınan kareler: ±19'da ortancaya ±150 c, ±1'de ±50 c yakın olanlar. Yazılı perde
kullanılmaz.

### YASAKLI ve kararlardan farkı

- **Y-40 (BAS_CAPRAZ):** iki kestiricinin (YIN–SwiftF0) ayrışmasında kareyi GRİ yapıyordu (değ. yok +6 puan). Yöntem 1
  tek spektrumun harmonik yapısına bakar ve kareyi griye çevirmez, oktavını düzeltir; yöntem 2 kestiricinin penceresini
  değiştirir. Hiçbiri değ. yok üretmez (kör kestirim yalnız değer değiştirir).
- **Y-42 (s, spektral tek kestirim) / Y-48 (t, perde sınıfı spektral + oktav kararından):** spektral kestirim perdenin
  KENDİSİNİN yerine geçiyordu (oktav içi perde SwiftF0'dan kötü). Yöntem 1 perdeyi spektrumdan kestirmez; yalnız kör
  kestirimin ±12 oktavını harmonik dizisi uyumuyla seçer, oktav içi değer kestiricinin kalır. Yöntem 3 Basic Pitch'in
  nota olasılığıyla yalnız bas aralığında ±1/±19 adayını sorar; Y-48 spektral SHS/ACF ile her perde sınıfını
  kestiriyordu ve bas sınırı yoktu.
- **Y-37 k (komşu ölçülen perdeye göre ±1200/±1902 katlama):** komşu notaların ölçümüne bakıyordu (gerçek oktav
  hatalarını da katladı). Yöntem 3 notanın kendi sesinde Basic Pitch kanıtına bakar; yöntem 1 kendi spektrumuna.
- **Y-1/Y-3/Y-4 (hedefli kanıtla oktav/perde):** hedef perdeye bakıyordu; burada karar hiçbir yerde yazılı perdeyi
  kullanmaz (§2).
- **Y-49 (akort ızgarası):** puanlama referansını değiştiriyordu; burada ölçüm katmanı.
- **K-069:** kör oktav ürün yolu değişmez (yöntem 3 yalnız oktav adayı başarısız olduğunda devreye girer).

## 4. Ölçüm ve seçim (yalnız eğitim yarısı)

- Araç: `BasUcYontemTest` (`BAS_UC=1`): dört gerçek kaydın TEMİZ sesi (hata eklenmez), iki zincir: `a1` = GercekPuanTest
  varsayılan yolu (HedefliOlcer YIN + oktav kararı, K-069), `x5` = GercekPuanTest `X5_URUN=1` yolu (SoyleSonrasiOlcum:
  SwiftF0 + X2 kapısı + aynı oktav kararı). Hakem #65'in `hakem/` dosyaları (UYUYOR, KAYIT_SAPMASI çıkarılır).
  Taban = bütün bayraklar kapalı, aynı kod, aynı yarı (taban `a1` ölçümü #65 önbelleğiyle bit bit karşılaştırılır).
- Yarı: `A1_YARI=egitim` (tek sıralı ölçüler) seçim; `dogrulama` (çift) karar. Örneklem uyarısı: teşhis bütün notalardan.
- Ölçütler (eğitim yarısı): A1 haksız ve değ. yok her kayıt (`a1` zinciri); X5 hızlı (< 250 ms) ve yavaş notada haksız
  ve değ. yok her kayıt ve genel (`x5` zinciri; `x5_gercek_rapor.py` tanımı: doğrulanmış, hizalaması güvenli).
- **Seçim kuralı (her yöntem için ayrı, eğitim yarısında):** adaylardan Kızılcık Bas A1 haksızı en düşük olan; şartlar:
  (i) Kızılcık Bas A1 haksız < taban; (ii) öbür üç kayıtta A1 haksız ≤ taban; (iii) her kayıtta A1 değ. yok ≤ taban +
  1 puan; (iv) `x5` zincirinde hızlı notada genel haksız ≤ taban ve her kayıtta hızlı değ. yok ≤ taban + 1 puan.
  Eşitlikte daha küçük değişiklik (θ büyük, L küçük, `besli`). Şartı sağlayan aday yoksa yöntem TUTMADI → YASAKLI
  (Y-51'den itibaren), bayrak kapalı kalır.
- Değ. yok artışıyla gelen iyileşme sayılmaz ((iii), (iv)).

## 5. Karar (doğrulama yarısı bir kez) ve resmî ölçüm (kuyruk)

- Seçilen her yapılandırma doğrulama yarısında BİR kez (`A1_YARI=dogrulama BAS_UC_SEC=taban,<seçilen>`), aynı şartlar
  (i)–(iv). Tutmazsa YASAKLI.
- Tutarsa resmî A1/A2 ölçümü kuyruktan (ana oturum; hata ekleme ağır): GercekPuanTest bayrakla, bütün notalar.
  Kabul (A1 ölçütleri aynen): Kızılcık Bas haksız ≤ %5; öbür kayıtlar haksız gerilemez; değ. yok her satırda ≤ +1 puan;
  hata yakalama ≥ %99; A2 oktav ≥ %98 (korunur). X5: aynı bayrakla `X5_URUN=1` koşusu, hızlı Bas haksız ve genel önce/
  sonra (değ. yok dahil). Sentetik gerileme: K2 külliyat dev çift yarı (her parti haksız ≤ +0,5 puan, değ. yok ≤ +1
  puan, yakalama düşmez).
- A1 hedefi tutmayıp şartlar (i)–(iv) tutarsa yöntem "kısmi" raporlanır, ölçüt gevşetilmez: A1 satırı açık kalır.
- Tutan yöntem ürüne ALINMAZ (Ekrem kararı): bayrakla kalır, raporlanır.

## 6. Önce/sonra raporu

Her yöntem için tablo: A1 Kızılcık Bas haksız / değ. yok, öbür kayıtlar, X5 hızlı Bas haksız / değ. yok, X5 hızlı genel
haksız / değ. yok; eğitim yarısı (seçim), doğrulama yarısı (yalnız seçilen). Referans: #54 (K-069 öncesi, kör oktav
yok) hızlı genel %4,9, Kızılcık Bas %10,4; taban bu koddan yeniden ölçülür (K-069 ürünü ve #65 hakemi), önce/sonra
farkı aynı tabana göre.

## 7. Sonuç (05.12.2026; `BasUcYontemTest`, temiz kayıt, 02a8dfd) — ÜÇ YÖNTEM DE TUTMADI (Y-51, Y-52, Y-53)

Taban `a1` ölçümü dört kayıtta #65 önbelleğiyle bit bit aynı; taban iki yarı toplamı #65 ve #54 ile tutarlı (A1
Kızılcık Bas 26/356 = %7,30; `x5` hızlı Bas 19/182 = %10,4, hızlı genel 26/532 = %4,9).

Eğitim yarısı (seçim). A1 = `a1` zinciri haksız % (kırmızı/n) / değ. yok %; X5 = `x5` zinciri hızlı notada haksız
(kırmızı/değerlendirilen) / değ. yok %:

| Yapılandırma | A1 Kızılcık Bas | A1 Soprano | A1 Alto | A1 Bisiklet | X5 hızlı Bas | X5 hızlı genel | Şart |
|---|---|---|---|---|---|---|---|
| taban | 8,38 (15/179) / 1,10 | 2,82 / 0,56 | 0,00 / 1,61 | 0,00 / 0,00 | 9,09 (8/88) / 19,27 | 4,85 (13/268) | — |
| bt25 (yöntem 1) | 7,82 (14/179) / 1,10 | aynı | aynı | aynı | aynı | aynı | (i)–(iv) ✓ |
| bt50 (yöntem 1) | 7,82 (14/179) / 1,10 | aynı | aynı | aynı | aynı | aynı | (i)–(iv) ✓ → seçildi |
| bu90 (yöntem 2) | 6,15 (11/179) / 1,10 | aynı | aynı | aynı | 10,23 (9/88) / 19,27 | 5,22 (14/268) | (iv) ✗ |
| bu140 (yöntem 2) | 6,15 (11/179) / 1,10 | aynı | aynı | aynı | 10,23 (9/88) / 19,27 | 5,22 (14/268) | (iv) ✗ |
| bsbesli (yöntem 3) | 8,38 / 1,10 (taşınan 0) | aynı | aynı | aynı | aynı (taşınan 0) | aynı | (i) ✗ |
| bshepsi (yöntem 3) | 8,89 (16/180) / 0,55 (taşınan 12) | aynı | aynı | aynı | aynı (taşınan 4) | aynı | (i) ✗ |

Doğrulama yarısı (bir kez, yalnız bt50): Kızılcık Bas A1 6,21 (11/177) → 6,21; öbür kayıtlar ve `x5` (hızlı Bas 11,70
(11/94) / değ. yok 20,34; genel 13/264) değişmedi → şart (i) ✗ → yöntem 1 TUTMADI.

- Yöntem 1: yalnız YIN zincirinde, eğitim yarısında tek nota (oktav/alt harmonik sınıfı); SwiftF0 zincirinde etkisiz.
- Yöntem 2: YIN zincirinde Kızılcık Bas eğitim %8,38 → %6,15 (−4 nota; değ. yok aynı), ama SwiftF0 zincirinde (uzun
  pencere = kare ortancası) hızlı Bas +1 kırmızı → ön-kayıtlı (iv) bozuldu; kural gereği doğrulama yarısı koşulmadı.
- Yöntem 3: Basic Pitch ±19 adayı hiçbir notada eşiği geçmedi; ±1 adayı 12 notada kareleri taşıdı, Kızılcık Bas +1
  kırmızı (Basic Pitch'in komşu yarım sesi ton kaymasında da güçlü; A1 teşhisindeki "tiz söyleyiş" sınıfı).
- Hiçbiri A1 hedefine (≤ %5) yaklaşamadı (§1 beklentisi): kırmızıların çoğu ölçüm hatası değil.
- Resmî kuyruk ölçümü (§5) gerekmedi; bayraklar kapalı, ürün değişmedi.
