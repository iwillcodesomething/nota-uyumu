# Durum (14.12.2026)

Kısa durum. Ayrıntı ve kanıt: `docs/DURUM-ANALIZI.md`; kararlar `docs/hafiza/KARARLAR.md` (K-106…K-118).

## Koro sürümü: Bitti tanımına göre

| Madde | Durum | Kanıt |
|---|---|---|
| A1 Doğru söyleme ≥ %95 doğru, yanlış ≥ %90 yakalanır, CI'da rapor | Karşılandı (sentetik) | `PuanlamaKabulTest`: kabul %98,1, yakalama %97,9, gri %1,6 (dev tohum 0–1; held-out 10–11: %97,3 / %98,4 / %2,4); her PR'da tablo, gerileme tabanı CI'da (K-107) |
| A2 Komşu notaya taşma yok | Karşılandı (sentetik) | Taşma %3,9 → %0,8; hızlı geçişte %21,9 → %3,1 (K-107) |
| A3 Bas düşük frekans | Karşılandı (sentetik) | Bas kabul %98,0, yakalama %95,8 |
| B1 PDF → parti → dinle → söyle → puan → ipucu → tekrar | Karşılandı (emülatör) | `KoroAkisiTest` (K-112, cihaz-testi #91): PDF'ten okunan Soprano, 6. ölçü yarım ses pes → yalnız o ölçü kırmızı, ipucu "98 cent pes", yeniden çalışınca %100 |
| B2 Kontrol kendi kaydıyla | Karşılandı | KontrolHikayeTest; sessiz kayıt iletisi (K-109) |
| B3 Kısa, Türkçe, atlanabilir tanıtım | Karşılandı | TanitimTest, tanitim.spec.ts (K-108) |
| B4 Mikrofon ve bildirim izni anlaşılır | Karşılandı | "Ayarları aç" eylemi, bildirim reddi iletisi (K-108) |
| C1 Çökme yok, 30 dk bellek/pil, arka plan | Emülatörde karşılandı; pil cihazda | `UzunOturumTest` (K-110, cihaz-testi #90): 30 dk Söyle çökmeden bitti, PSS tepe 291 MB, 5. dakikadan sona +39 MB, analiz 10 sn; pil ve kapalı uygulama `docs/S25-DENEME.md` 5 dk |
| C2 Bozuk PDF, sessiz kayıt, izin reddi iletileri | Karşılandı | K-109, K-108; OMR iletileri |
| D1 Terim birliği | Karşılandı | Ekranda tek terim "bölüm" / "ölçü"; Ekrem 12.12'de "bölüm kalsın" dedi; hitap her ekranda "sen" (K-115) |
| D2 Kontrast, dokunma hedefi, ekran okuyucu | Karşılandı | `scripts/kontrast.py`, lint, axe, `uyum_kontrol.py` CI'da |
| E1 Testler yeşil ve kararlı | Karşılandı | iPhone yarışı kökten düzeltildi (K-106, #496 kırmızı → #498 yeşil); tam birim koşusunda `TanitimTest` takılması ve K-109'un uzun kaydı sessiz sayması kökten düzeltildi (12.12, #520–#542 yeşil) |
| E2 PR zinciri sırayla birleşebilir | Hazır | #15 → #16 → #17 → #18 → #19 → #20 → #21 → #22 → #23 → #24 (K-114) → #25 (K-115) → K-116…K-118; her dal bir öncekini içerir |
| E3 İmzalı sürüm APK, sürüm notu, korist belgesi | Not ve belge hazır; koroya sunum belgesi `docs/KOROYA-SUNUM.md` (K-115) | İmzalı sürüm main birleşmesinden sonra (Ekrem onayı) |
| E4 DURUM ve yol haritası | Bu belge | |

## Ara APK'lar (v5.0.0-deneme.N)

| Dal | APK |
|---|---|
| K-107 puanlama | .499 |
| K-108 tanıtım, izinler | .520 |
| K-109 sessiz kayıt | .533 |
| K-110 30 dk testi | .534 |
| K-111 sürüm belgeleri | .536 |
| K-112 koro akışı testi | .538 |
| K-113 | .540 |
| K-114 hızlı geçişte yakalama | .545 |
| K-115 korist gözüyle denetim | .546 |
| K-116…K-118 kısık söyleyiş ölçümü, gri metni (zincirin ucu) | (CI) |
| K-119 susarken kırmızı | .563 |
| K-120 + K-123 vibrato, kulaklık sızıntısı (PR #28) | .567 |

## Açık

- Yol haritası V1–V7 (20.12): `docs/YOL-HARITASI-V1-V7.md`. V1: "Bu sonuç yanlış" Android'de herkese görünür, pencerede sorun türü seçilir (`hata.json` → `sorun`); Ayarlar'daki Geliştirici yardımı anahtarı kaldırıldı. Telefonda denenmedi.
- V2 İlk notanı bul (20.12): eser ekranında düğme; partinin seçili aralıktaki ilk notasını 2 sn çalar, sonra dinler; ±tolerans içinde ~1 sn tutunca "Buldun". Karar `IlkNotaBulucu` (kırpılmış ortalama, iki yarı, açıklık); sentetik: doğru söyleyiş (6 perde × 3 vibrato × 3 sapma × 5 tohum) girişten en geç 1,6 sn'de bulundu, 30–60 cent pes/tiz, oktav kayık, kayarak geçen, sessizlik ve gürültü hiç "buldun" olmadı. Telefonda denenmedi.
- V3 Giriş zamanlaması (20.12): sonuç ekranında susmadan sonraki girişlerde "N. ölçüde geç/erken girdin (yaklaşık X sn)" (eşik 0,17 sn); bütün girişler aynı yöne kaymışsa tek genel cümle ve gecikme ölçümü önerisi. Puanı değiştirmez. Held-out (ön-kayıt `docs/olcumler/v3-giris-onkayit.md`): haksız uyarı 0/262, 250 ms kayma yakalama 32/32, sözsüz ve sözlü. Sentetik; sızıntı ve eşlik ölçülmedi; telefonda denenmedi.
- V4 Şef özeti (20.12): sonuç ekranında "Şef için sonuç dosyası gönder" (`.nusonuc`, `nota-uyumu-sonuc` sürüm 1: eser, parti, tarih, tempo, ölçü ölçü yüzde; ses ve isim yok). Şef dosyaya dokunup Nota Uyumu ile açınca kitaplıkta "Koro sonuçları (N)": parti parti ortalama, en zor 3 ölçü (ortalama < %70), giriş uyarılı sonuç sayısı; özet metin olarak paylaşılır. Aynı dosya bir sayılır. Çekirdek ve Robolectric testleri; telefonda ve WhatsApp'ta denenmedi.
- V5 (oda konuşması kırmızısı) gerçek oda kaydı bekliyor; saha tablosu kırmızı/gri sayısını yazıyor. V6 (canlı rengin hızı) denendi: nota sonuna sızan sonraki notayı saymama kuralı toplamlarda iyileştirdi ama ön-kayıt ölçütü satır düzeyinde tutmadı, geri alındı (Y-250). V6 ikinci deneme (22.12): algılayıcının kendisi hızlı (perde değişimi tek karede); nota sınırını
  söylenen perdenin değişim noktasına çekmek held-out'ta kırmızıyı %3,0'tan %1,3'e indirdi ama %1 ölçütü tutmadı, geri alındı
  (Y-251). V7 (kulaklıksız mod) engelli: K-074 şartı gerçek kayıtlarla ölçülüyor, kayıtlar bu ortamda yok.

- K-119 (13.12): ses yokken Söyle ekranında nota artık kırmızı olmuyor (taslak PR). Canlı renkte kalan iki sorun ölçüldü: doğru söyleyişte %11–33 nota kırmızı (kare oranı vibratoya sert; sonuç ekranı doğru sayıyor), susarken öbür partinin çok kısık sızıntısı bile birkaç notayı kırmızı yapıyor. Sonuç ekranı ve puan bunlardan etkilenmiyor.
- K-120 (13.12): vibratolu doğru söyleyişte canlı kırmızı held-out'ta %30,5 → %4,9 (taslak PR, K-119'un üstüne). Renk artık notanın oktava katlanmış merkez sapmasından; gerçek oktav hatası canlı renkte kırmızı olmaz, anlık nokta ve sonuç ekranı yakalar. Susarken eşlik sızıntısında birkaç nota hâlâ kırmızı olabiliyor; iki aday tutmadı (Y-244, Y-245). Gürültü önlemeli kulaklıkta gerçek sızıntı muhtemelen çok daha az; S25+'ta denenecek.
- K-123 (13.12): susarken kulaklıktan sızan öbür parti, uygulamanın varsayılan SwiftF0 canlı zincirinde notaların %80–90'ını kırmızı yapıyordu (önceki ölçümler eski zinciri ölçmüştü). Kural held-out'ta bunu 254 notada 200–215'ten 1–24'e indirdi; doğru ve yanlış söyleyişte değişiklik yok. Tam sıfır değil: sızıntı kısık söyleyiş kadar gür olduğunda birkaç nota hâlâ kırmızı olabilir. SwiftF0 zincirinde 50 Hz elektrik uğultusu ve bazı bant sınırlı gürültüler de kırmızı veriyor (açık).

- K-124 (14.12): Söyle sonrası "arka planda konuşma vardı; puan verilmedi" uyarısı sözlü hızlı söyleyişte yanlış çıkıyordu (kapı ünsüzlü heceyi konuşma sanıyor). Kapının kapattığı kare, söyleyiş yazılı ezgiyi notadan notaya izliyorsa geri geliyor; held-out sözlü hızlı parçada puansız kayıt 2/8 → 0/8, kabul %61,8 → %97,6. Konuşma testlerinde zarar yok. Sentetik; gerçek kayıtta doğrulanmadı.
- K-125 (14.12): hızlı sözlü söyleyişte canlı renk doğru söyleyişin %7–10'unu kırmızı yapıyor (100–250 ms notalar). Renk kuralı adayı held-out'ta ölçütü tutmadı, geri alındı (Y-246); kalan sorun canlı ölçerin hızlı geçişe yetişememesi (açık, sıradaki iş). Sonuç ekranı bu senaryoda %97,6 doğru sayıyor.
- K-126 (14.12): hızlı sözlü söyleyişte 0,2 sn'den kısa nota canlı renkte artık kırmızı olmuyor, gri kalıyor. Held-out'ta doğru söyleyişte kırmızı %6,0 → %1,8; 0,2 sn ve uzun yanlış notaların yakalanması aynı. Çok kısa yanlış nota canlı renkte kırmızı olmaz, sonuç ekranı yakalar. Canlı ölçerin kendisi hızlanmadı (açık). Sentetik.
- K-128 (15.12): korist susarken 50/60 Hz elektrik uğultusu SwiftF0 canlı zincirinde notaların yarıdan fazlasını kırmızı yapıyordu. Perdesi 1,16 sn boyunca 12 c içinde kalan ve şebeke frekansı katına düşen ses artık renge sayılmıyor; held-out'ta uğultu kırmızısı 136–156/246 → 0, doğru söyleyişte hiçbir kare atılmadı. K-129 ile kulaklıkta öbür parti çalarken de sıfır (held-out 7–8/245 → 0). Sentetik; fan ve gürültü önleme tıslaması ölçülmedi.
- Hızlı geçişte yakalama K-114 ile %87,5 → %93,8 (held-out %84,4 → %93,8); haksız kırmızı, gri ve taşma değişmedi. Senaryo bazında hâlâ en zayıf satır.
- Kısık ve yavaş söyleyişte gri (K-132, 19.12): kapının kapattığı yavaş kısık cümle K-124'ün penceresi genişleyince geri geliyor; held-out dinamik gri %4,8 → %0,2, toplam gri %1,5 → %0,4. Sentetik. Açık: K-124 −5 dB konuşma altında held-out 60–63'te haksız kırmızıyı %1,2 artırıyor (K-132'den bağımsız).
- Kulaklık mikrofonu (K-131, K-132): Söyle ve Kontrol kaydı kulaklık bağlıyken onun mikrofonunu kullanır, ekranda yazar. 5.584 Söyle'de var; Kontrol K-132'de. Bluetooth bandı (sentetik, 20.12): Söyle sonrası puanda dar bant 300–3400 Hz kabul %99,3, gri %0,3, yakalama %99,0 (Bas kabul %99,6); geniş bant 100–7000 Hz kabul %99,4, gri %0,2, yakalama %99,0; canlı renkte dar bant doğru söyleyişte kırmızı 0/195, yanlış 30/32 yakalandı. Telefonda denenmedi.
- Susarken odada konuşma (Y-249): korist hiç söylemezken uzaktan konuşma notaların %57–64'ünü kırmızı yapıyor (sentetik); düzey eşiği tutmadı. Ekrem'den gerçek oda kaydı istendi.
- Kısık söyleyişte gri (K-130, 15.12): K-124 sonrası dinamikte gri %2,3; baştan sona kısık kayıtta kapıya giden ses tek kazançla yükseltiliyor, 20 dB kısıkta gri held-out'ta %7,0 → %2,3 (kabul %97,4). Sentetik; gerçek kısık kayıt ve telefonun kendi kazanç denetimi ölçülmedi.
- Nefes senaryosunda gri ≈ %4,2.
- Kontrol sonucunun başlığı ("Notaların %97 doğru") Çalış sonucundaki gösterge biçiminden ("%89 İyi gidiyor") farklı; ikisi farklı ölçüyü anlattığı için bilerek dokunulmadı, korist geri bildirimine göre birleştirilebilir.
- Sentetik ses insan sesi değildir; gerçek koro kayıtlarıyla gerileme (K-087) bulut oturumunda koşulamıyor.
