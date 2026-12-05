# A1 Kızılcık Bas — hedefsiz akort ızgarası (`A1_IZGARA`): ön-kayıt (05.12.2026, yöntem ölçümünden önce)

K-065 (ENGEL kabul edilmez). Bu belge yöntemin ilk ölçümünden ÖNCE commit edilir; sonradan değişen her şey "ön-kayıttan
sapma" başlığıyla sonuna eklenir. Telif: yalnız özet sayılar; ses, nota ve nota düzeyi döküm commit edilmez.

## 1. Teşhis (ürün = K-069 kör oktav; #65 ile bit bit aynı)

Araç: `A1TeshisTest` (A1_TESHIS=1; #65'in temiz perde izi önbellekten, hakem #65'in dosyalarından; yeni ölçüm yok) +
`scripts/a1_teshis.py` (sınıflandırma). Önbellekten yeniden puanlama (`PERDE_ONBELLEK=salt`) #65'in `puan-gercek.json`'unu
bit bit verdi (Kızılcık Bas haksız %7,30 = 26/356, değ. yok %1,11; hata yakalama 1007/1016 = %99,11; oktav 127/127).

Kızılcık Bas, haksız kırmızı 26 nota (sınıflar sırayla denenir; ilk tutan):

| Sınıf | Nota | Pay | Ölçüt |
|---|---|---|---|
| Ton kayması, yerel eğilim (komşular da aynı yönde ≥ 20 c) | 12 | %46 | \|medyan\| 35–150 c, SwiftF0 uyumlu, ±5 sn komşu çekirdek ortancası aynı işaret |
| Ton kayması, tek nota | 3 | %12 | aynı, komşular kaymamış |
| Kısa nota (kontur birimi) | 3 | %12 | kisaBirim / KONTUR_* |
| Ölçüm gürültüsü (SwiftF0 ürün merkezinden > 50 c ayrı) | 3 | %12 | |
| Nota başı / geçiş (son üçte ikide ±35 içinde) | 3 | %12 | |
| Hizalama (ölçülen = komşu yazılı perde ±50 c) | 1 | %4 | (bu nota da +51 c'lik eğilim bölgesinde) |
| Oktav / alt harmonik karışımı | 1 | %4 | |
| Değerlendirilemeyen (doğrulanmış, ayrı) | 4 / 360 | %1,11 | DEG_YOK_ARKAPLAN / KISA |

Ana bulgu: kırmızıların ≥ %58'i ÖLÇÜM hatası değil, şarkıcının gerçek tiz söyleyişi; SwiftF0, YIN ve çoğunda Basic Pitch
(+1 yarım ses kanıtı hedeften güçlü) aynı +50…+90 c'yi görüyor. Kayıt boyunca hedefe göre ortanca sapma +25 c (0–40 sn)
→ +40…+55 c (60–120 sn) kayıyor (5 sn adımlı ±6 sn pencere). Karar #3'ün akort kestirimi yalnız hedefe ±25 c içindeki
ölçümleri aldığı için bu dağılımın ucunu görüyor (+9…+13 c); 90–120 sn'de kırmızı 18/26 burada. Hakem (belirginlik oranı
≥ 0,7) bu notaları "UYUYOR" sayıyor. Öbür kayıtlar: Alto +20…+30 c (kırmızı 0), Soprano +10…+35 c (kırmızı 8: 2 yerel
eğilim, 2 oktav, 2 kısa, 1 gürültü, 1 tek nota), Bisiklet Bas −12…+2 c (kırmızı 0).

## 2. Yöntem: hedefsiz akort ızgarası (`ScoringSettings.akortIzgaraSn`, `AkortIzgarasi.kt`)

Puanlamanın akort kayması (offset) kestirimi, bayrak açıkken yazılı notaya BAKMADAN şarkıcının kendi ızgarasından gelir:
- Kareler: güvenilir, sesli ve kararlı (önceki güvenilir kareyle ≤ 50 ms ve ≤ 15 c fark) ölçümler.
- Her yarım saniyede ±W sn penceredeki karelerin yarım ses içi konumunun (cent mod 100) dairesel ortalaması g ∈ (−50, 50].
- Zamanda süreklilik: g + 100k, bir önceki değere en yakın dal (başlangıç 0); < 15 kare ya da yoğunlaşma R < 0,15 ise
  önceki değer korunur. Çıkış ±45 c ile sınırlı (`maxTuningCents`, değişmez).
- Gerisi aynı: kare sapması d = c − offset; tolerans ±25, kırmızı ≥ 57 c, ≥ 80 c hiçbir ayarda yeşil değil.
Tek notadaki ±100/±200/±300 c ve oktav hatası mod 100'de ızgarayı değiştirmez; ±40/±60 c hata yalnız kendi karelerinin
pencere payı kadar etkiler.

Bayrak: GercekPuanTest/KulliyatPuanTest `A1_IZGARA=<W>` (boş: kapalı, ürün aynı). Ölçüm katmanı değişmez → hata eklenen
seslerin perde izleri #65 önbelleğinde: aday puanlaması `PERDE_ONBELLEK=salt` ile yeni ölçüm yapmadan (eksikse durur).
Hakem güncellemesi ve hata ekleme adayları bayrak açıkken de taban puanlamayla seçilir (karşılaştırılabilirlik).

## 3. YASAKLI ve kararlardan farkı

- **Y-1/Y-3/Y-4** (hedefli kanıtla ölçme/oktav), **Y-37 k** (komşu perdeye göre nota başına ±1200 katlama): ızgara ne
  hedefe ne komşu notaya bakar; nota başına perde düzeltmesi yok, yalnız yavaş, kayıt düzeyi akort referansı.
- **Y-12/Y-14** (plato/vibrato merkezi), **Y-13**, **Y-40** (gri/değ. yok kuralları): birim merkezi ve değerlendirilebilirlik
  aynı; değ. yok bu yöntemle artamaz (yalnız offset değişir).
- **Y-19** (hakem güncellemesi ölçüte): hakem dokunulmaz; güncelleme taban puanlamayla sabit.
- **Karar #3** (±60 → ±35 → ±25 hedef yakınlık penceresi): pencere GENİŞLETİLMEZ (±60'a dönüş denenmez); hedef tabanlı
  kestirimin yerine hedefsiz kestirim. Ürüne alınması Karar #3'ün kapsamını değiştirdiği için Ekrem onayı ister.
- K-065'in önerdiği bas yöntemleri (alt harmonik, uzun pencere, çapraz gri) teşhise göre en büyük sınıfa dokunmuyor
  (o sınıfta ölçüm doğru); Y-40 zaten tutmadı.

## 4. Seçim (eğitim yarısı) ve karar

Yarı: nota ölçü sırasına göre — eğitim = tek sıralı ölçüler, doğrulama = çift (`A1_YARI`; yalnız sayım süzülür).
Örneklem uyarısı: teşhis ve yöntem fikri bütün notalardan (aynı 4 kayıt); yarılar yalnız parametre seçimini korur.

- Adaylar: W ∈ {6, 12} sn. Taban = bayrak kapalı, aynı yarı.
- **Seçim (yalnız eğitim yarısı, 4 kayıt):** Kızılcık Bas haksızı en düşük W; şartlar: her kayıtta haksız ≤ taban,
  değ. yok ≤ taban + 1 puan, hata yakalama (hata + oktav sınıfı) ≥ %99 ve tabandan düşmez, oktav ≥ %98. Şartı sağlayan
  yoksa yöntem tutmadı → YASAKLI (Y-49).
- **Karar (doğrulama yarısı, bir kez) + tam koşu:** seçilen W ile doğrulama yarısında aynı şartlar ve Bas haksız düşer;
  tam (bütün notalar) koşu kuyruktan (ana oturum) resmî sayı: Kızılcık Bas haksız ≤ %5, öbür kayıtlar haksız gerilemez,
  değ. yok her satırda en çok +1 puan (iyileşme değ. yok artışıyla gelmez), hata yakalama ≥ %99, A2 oktav ≥ %98. Ek
  gerileme denetimi: K2 külliyat dev (sentetik, akort kayması yok) `A1_IZGARA=<W>` ile haksız/değ. yok/yakalama
  gerilemez (her parti haksız ≤ +0,5 puan, değ. yok ≤ +1 puan, yakalama düşmez). Tutmazsa bayrak kapalı kalır, YASAKLI.
- Tutarsa ürün varsayılanı ancak Ekrem onayıyla (Karar #3).

## 5. Sonuç (eğitim yarısı, 05.12.2026; önbellekten, yeni ölçüm yok) — TUTMADI (Y-49)

`A1_YARI=egitim`, `PERDE_ONBELLEK=salt`; haksız % / değ. yok % (doğrulanmış nota):

| Kayıt | taban | W = 6 | W = 12 |
|---|---|---|---|
| Kızılcık Bas (179) | 8,38 / 1,10 | 4,47 / 1,10 | 4,47 / 1,10 |
| Kızılcık Soprano (177) | 2,82 / 0,56 | 3,95 / 0,56 | 4,52 / 0,56 |
| Kızılcık Alto (122) | 0,00 / 1,61 | **87,70** / 1,61 | 0,82 / 1,61 |
| Bisiklet Bas (53) | 0,00 / 0,00 | 0,00 / 0,00 | 0,00 / 0,00 |
| Hata yakalama (hata + oktav) | 435/440 %98,86 | 454/458 %99,13 | 434/438 %99,09 |
| Oktav | 55/55 | 55/55 | 55/55 |

Seçim şartı "her kayıtta haksız ≤ taban" iki adayda da bozuldu (Soprano, Alto) → yöntem tutmadı; doğrulama yarısı ve tam
koşu yapılmadı, bayrak kapalı kalır. W = 6'da Alto'da ızgara ±50 c belirsizliğinde dal değiştirdi (çıkarım: +40 c hata yakalama
3/18 → 18/18, −60 c 6/18 → 0/18, yani offset −45 c sınırına kaydı; kare düzeyinde doğrulanmadı). W = 12'de dal sağlam görünüyor (Python benzetimi, yalnız doğrulanmış nota kareleriyle: Bas +20 → +56, Alto/Soprano +15…+32 c) ama
Soprano ve Alto'da notaların çoğu yazılı perdeye yakın, bir kısmı tiz: ortalama ızgara doğru söylenen notaları −25…−60 c'ye
itiyor. Kök: Kızılcık kayıtlarındaki "kayma" kayıt düzeyinde tek bir akort referansı değil, notaya/perdeye bağlı
entonasyon; tek bir yavaş offset (hedefsiz de olsa) bir partide düzeltirken öbüründe haksız üretiyor.
