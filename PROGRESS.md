# PROGRESS — v4.1: Görev 7 + Ek 1 + EK2 (K-036)

> Hiç bağlamı olmayan yeni bir oturum yalnız `CLAUDE.md`, `docs/hafiza/DEVIR.md` ve bu dosyayla devam edebilmelidir.
> Görev tanımları: `docs/gorevler/GOREV-v4-EK2.md` (önce, E1 → E4), `docs/GOREV-7.md`, `docs/GOREV-7-EK1.md`.
> Hafıza: `docs/hafiza/` (kurallar, kararlar, yasaklı yöntemler, ölçütler, sözlük, öğrenilenler, mimari, devir).
> Çalışma dalı: `ccr-c625953d-t56843`; geliştirme `g7-ana`, ölçüm kopyası `/home/user/g7-olcum`. Çıkış: `main` = v3.0.259.
> Önizlemeler `v4.1.0-deneme.N`, sürümler `v4.N` (K-036). Uygulama hiçbir ağ çağrısı yapmaz.

## Definition of Done (etkin görev: v4.1, EK2 + Görev 7 + Ek 1)

Bu tablo `scripts/durum_tablosu.py` ile üretilir ve her zaman etkin görevin DoD'udur (`AKTIF`); elle düzenleme. Ölçülmeyen maddeler `docs/olcumler/dod-elle-v41.json`'dan, başlangıç `docs/olcumler/g7-baslangic.json`'dan okunur. Test: `scripts/test_durum_tablosu.py` (uyum kontrolü çalıştırır).

<!-- DOD-BAS -->
| # | Ölçüt | Hedef | Başlangıç (v3.0.259) | Son | Durum |
|---|---|---|---|---|---|
| E1 | Alakasız dosyada çökme yok (M-E1) | Fuzz 10 000 girdi: çökme 0, asılı 0, yarım veri 0 | — | ✓ fuzz 10 000 girdi (kuyruk #15): çökme 0, asılı 0, yarım veri 0, en uzun 40 ms; önce 2 çökme + 1 yarım veri → 0; Türkçe eylem öneren iletiler (IceMesajlariTest, ice.spec); IceIntentTest yalnız CI'da | ✓ |
| E2 | Tek parti algılama (M-E2) | Tek parti ≥ %99 (her parti ≥ %98); harmonikten sahte parti ≤ %1; T1 kötüleşmez | — | ENGEL (gerekçeli, yalnız çok partili M-E2.3 %97,2 < %98, K-057); dev tek yarı #55: tek parti %100 ✓, Bas %100 ✓, ikili %96,5 ✓ (≥ %95), sahte %0,1 ✓; gerçek 4/4 tek parti, sahte 0/13 ✓; test kümesi (tur 1, bir kez) tek %98,7, ikili %96,9, çok partili %97,5 | ENGEL |
| X0 | Yanlış sonucu bildirme (EK3 X0) | Bu sonuç yanlış düğmesi + yerel hata paketi + hata_paketi_ac.sh | — | ✓ birleşti (2e6eaff): 'Bu sonuç yanlış' düğmesi (yalnız hazırlayan), yerel hata paketi (hata.json, analiz.json; kayıt yalnız açık onayla), scripts/hata_paketi_ac.sh; web 4/4; Android HataPaketiTest beklemesi 459a867'de düzeltildi, CI'da doğrulanıyor | ✓ |
| X1 | Tek kayıt silme (EK3 X1) | Diğer kayıtlar etkilenmez; Geri al çalışır; veri kaybı 0 | — | ✓ birleşti (2e6eaff): kayıt başına silme, toplu silme ayrı, onay + 10 sn Geri al, çöp klasörü; web eser-silme 8/8; Android KayitSilmeTest CI'da geçti (47136540248). Android 'Eseri sil' en iyi sonuçları da siliyordu (veri kaybı): düzeltildi, eser çöpe taşınır, 10 sn Geri al, sonuçlar silinmez, aynı nota yeniden eklenince geri gelir; EserSilmeTest 5 test CI'da geçti (47177978443); önizleme v4.1.0-deneme.294 | ✓ |
| X2 | Dış ve alakasız sesler (EK3 X2, E3 dahil; M-X2) | Konuşma, TV, bağırma (K-045): korist susarken puanlanan yabancı kare ≤ %1; bağırmadan kırmızı ≤ %1; gürültüde hata yakalama ≥ %98; korist kalan ≥ %90 ve değerlendirilemeyen nota ≤ %10 | — | ✓ yöntem 4 (K-047, #39/#40, dışarıda tutulan dev tek yarı): korist susarken puanlanan yabancı kare konuşma %34,62 → %0,00, TV %23,98 → %0,02, bağırma %40,28 → %0,00 ✓; bağırmadan kırmızı %5,88 → %0,98 ✓ (değ. yok nota %38,24, varsayım DEVIR'de); hata yakalama en düşük %98,74 ✓; korist kalan konuşma %93,70, TV %92,33, bağırma %95,63 ✓ (değ. yok nota en çok %5,49); A2 %100, temiz haksız ceza %0,06 ✓. Ürün varsayılanı SwiftF0 + kapı açık | ✓ |
| X3 | Alt partiler S1/S2, A1/A2, T1/T2, B1/B2 (EK3 X3) | Akordan alt parti ≥ %98; kayıttan ≥ %95; öneri ≥ %95; eski paket açılır | — | kısmen: (a) akordan alt parti ve (b) ortak nota birleşti (0228482): sentetik 4×70 eser, akordan çıkarma S/A/T/B %100 (17 132 nota, değ. yok %0), öneri 4×40/40 (%100), taşıma testi ✓, Android/web aynı kural; AltPartiAndroidTest CI'da; (c) kayıttan çıkarma ✓ dev %91,9 → %96,5, test kümesi (bir kez) %97,5 (her parti ≥ %96,5; çıkarılamayan %1,7), onay ekranı Android'de; S25+ denemesi Ekrem'de | açık |
| X4 | Sesten çıkarma (EK3 X4; M-X4) | Nota çıkarma ≥ %98; parti ayırma SDR ≥ 8 dB; çok partili tanıma ≥ %98 | — | ENGEL (gerekçeli, yalnız C çok partili M-E2.3, K-057); (dışarıda tutulan dev tek yarı, sentetik): (A) nota çıkarma F1 Basic Pitch %84,72 → %98,41 ✓ (4. tur, çift 47 eğitim; değ. yok nota %1,24 → %0,33); (B) parti ayırma tutti SDR artışı 4,75 → 8,05 dB ✓ (ortanca 9,14), özgün koşulda −0,30 → +0,34 dB ✓ (tur 4, baskın yolda kısmi karışım; bozulan %26,1); (C) parti tanıma: çok partili gerekçeli ENGEL (K-057; 3 tur, dev tek yarı tur 1 %97,2, tur 3 %97,8, test %97,5; hedef %98), ikili %87,5 → %96,9 ✓; tur 2 gerçek kayıtta sahte %69,2, geri alınacak, tek parti %98,7 → %100 ✓, sahte %0; değerlendirilemedi azaldı | ENGEL |
| X5 | Hızlı nota geçişleri (K-050; GOREV-v5-KONTROL §A) | < 150 ms notada haksız ceza ≤ %5; hızlı notada hata yakalama ≥ %95; değerlendirilemeyen ≤ %10; komşu 3 notada haksız ceza genelden ≤ 1 puan fazla; A1, A2, X2–X4 gerilemez | — | ENGEL (K-068): beş aile tutmadı (Y-38 r, Y-39 p, Y-41 q, Y-42 s, Y-48 t); en iyisi q hızlı yakalama %79,9 (değ. yok %12,1; hedef %95); t oktavı çözdü ama oktav içi perde SwiftF0'dan kötü (doğru hızlı notada > 100 c %6,0 → %16,1); ürün bayrakları kapalı | ENGEL |
| E4 | Arka planda çalışma (M-E4, R-4) | Çalma ve kayıt uygulama arka plandayken sürer; kendiliğinden mikrofon yok | — | kısmen: Dinle, Söyle, OMR, parti kaydı ekleme, Söyle sonrası puan ve kayıttan alt parti ağır işleri arka planda (AgirIsler, K-044); Robolectric AgirIslerTest CI'da yeşil; S25+ adımları CIHAZ-KONTROL E1–E18 Ekrem'de bekliyor | açık |
| A1 | Arka planlı kayıt (T1) | Haksız ceza ≤ %5; değerlendirilemeyen ≤ %10; Bisiklet gerilemez | Haksız ceza ±25, arka planlı kayıtta en kötü: 7,8 %; Değerlendirilemeyen nota, en kötü: 10,5 %; Haksız ceza ±25, Bisiklet: 0 % | Haksız ceza ±25, arka planlı kayıtta en kötü: 7,3 %; Değerlendirilemeyen nota, en kötü: 1,2 %; Haksız ceza ±25, Bisiklet: 0 % | ✗ ENGEL (K-071): Kızılcık Bas haksız %7,30 (hedef ≤ %5; değ. yok %1,1); kırmızıların %58'i ölçüme göre gerçek tiz söyleyiş (üç kestirici aynı +50…+90 c), insan kulağıyla doğrulanmadı; beş yöntem tutmadı (Y-40, Y-49, Y-51, Y-52, Y-53). Açık: Ekrem 90–120. sn kulak doğrulaması → TİZ ise etiket düzeltilir, aynı kodla yeniden ölçülür |
| A2 | Hata yakalama (T2) | ≥ %99; oktav ≥ %98 | Yakalanan hata: 98,8 %; Oktav hatası yakalama: 98,3 % | Yakalanan hata: 99,1 %; Oktav hatası yakalama: 100 % | ✓ ✓ (K-069; ürün varsayılanı 68a3f81): gerçek #65 hata yakalama %99,1, oktav %100 (değ. yok %0,1; örneklem içi); K2 külliyat aynı kodla dev/test (#68/#66): hata yakalama %100/%100, oktav %99,1/%98,6 (önceki dev %94,5), değ. yok %3,8/%5,8 (dev'de değişmedi → iyileşme değ. yok artışından değil), haksız %0,6/%0,8; Bas değ. yok dev %5,1 → %6,8; açık kalan: arka plan oktav test %93,8 (dev %97,1, hedef %98) A2 ölçütü dışında, ayrı satır |
| A3 | Tempo (yerel hizalama) | Tek parti ve tutti: %95 ≤ 150 ms, kaçırma ≤ %2 | Tek parti, %95 hata: 150,3 ms [güven aralığı 125–172] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 1,27 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 226,9 ms [güven aralığı 196–259] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 3,48 % (belirsiz: doğru veri yöntemi henüz güvenilir değil) | Tek parti, %95 hata: 149,5 ms [güven aralığı 131–170] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 1,81 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 255,8 ms [güven aralığı 213–318] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 4,09 % (belirsiz: doğru veri yöntemi henüz güvenilir değil) | ✗ ENGEL (gerekçeli, yalnız tutti, K-067: X4 B ayırma sonrası hizalama turu #62 tutmadı): tek parti %95 149,5 ms ✓, kaçırma %1,81 ✓; tutti %95 255,8 → 255,2 ms ✗ (≤ 150), kaçırma %4,09 → %3,75 ✗ (≤ 2), ortanca 20,5 → 14,5 ms |
| A4 | Tempo sıçraması | Hizalama hatası sınıfında 0 | Tempo sıçraması (hakeme göre hizalama hatası): 5 sıçrama | Tempo sıçraması (hakeme göre hizalama hatası): 4 sıçrama | ✗ ENGEL (gerekçeli, K-067): #62 ayırma turunda hizalama sıçraması 7 → 4 (toplam 22 → 19; 12 müzikal, 3 notada yok ayrı); hedef 0 tutmadı |
| A5 | Tempo doğru verisi | ≥ 150 başlangıç/kayıt | 150'den az doğru başlangıcı olan kayıt: 2 kayıt | 150'den az doğru başlangıcı olan kayıt: 1 kayıt | ✗ ENGEL (gerekçeli, K-055) yalnız Bisiklet Bas 76/150; Kızılcık Alto 154 ✓, Kızılcık Bas 155 ✓, Soprano 229 ✓ (#56) |
| B | Uyum borcu (B1–B4) | UYUM açık madde yok; uyum_kontrol yeşil | — | ✓ B1–B4 kapandı (uyum_kontrol yeşil) | ✓ |
| C | Doğruluk ve güvenilirlik (§4 1–5) | OMR belleği 24 sayfada ≤ 300 MB artış; doğruluk farkı 0 | — | ✓ / gerekçeli ENGEL kabul (K-038): OMR 24 sayfa RSS artışı 2366 → 544 MB (hedef ≤ 300), yığın 1594 → 149 MB, doğruluk farkı 0 (8 eser); puan rengi tek kural, roller, ekran görüntüleri gerçek zincirden | ✓ |
| K1 | Faktöriyel deney (Ek 1 §1) | 8 kombinasyon + hakem satırı; kısa birim ve neden kodları raporlu | — | ✓ 8 kombinasyon + hakem satırı; kısa birim: haksız 11/14 → 4/13 ama yakalama F-c ile %53,6 (15/28; F-c kapalı 4/4) — ele alınacak | ✓ |
| K2 | Test külliyatı (Ek 1 §2) | Dev/test ayrımı; test kümesi kilometre taşı başına bir kez | — | altyapı birleşti; #13 kök nedeni (_yazim, bemollü tonda natürel perde) 2af5acb'de düzeldi; tam üretim yeniden koştu (kuyruk #1, 13,1 dk) ve dev ölçümü tamamlandı (#2, 30,3 dk; eski #14'ün yerine). Test kümesi kilometre taşında bir kez | açık |
| H | Hafıza sistemi | docs/hafiza/; DEVIR A.3 biçiminde; H7 testi geçti | — | ✓ docs/hafiza/ (8 belge, eski yollarda yönlendirme); DEVIR A.3 biçiminde; CLAUDE.md oturum protokolü; YASAKLI-YONTEMLER 21 kayıt; H7 testi geçti (SKILLS.md) | ✓ |
| — | Gerileme | tam_olcum.sh yeşil; hiçbir ölçüt gerilemedi | — | açık | açık |
| — | Sürüm | Hepsi ✓ ya da gerekçeli ENGEL ise v4.N: imzalı APK + web + Türkçe sürüm notu | — | açık | açık |

_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i f45bf51 (2026-12-08)._
<!-- DOD-SON -->

## v5 — Kontrol DoD (K-049; GOREV-v5-KONTROL §E; v4.3'ten sonra etkin görev)

Ayrı dal `v5-kontrol`; önizleme `v5.0.0-deneme.N`. F0 (araştırma/tasarım) v4 sürerken paralel. Elle durumlar `docs/olcumler/dod-elle-v5.json`.

Tablo: [`docs/PROGRESS-v5.md`](docs/PROGRESS-v5.md) (`scripts/durum_tablosu.py` üretir; PROGRESS'te tek DoD tablosu kuralı).

## Yerel ön denetim atlandı (11.12.2026, k089-mikrofon-gostergesi, k090-canli-kayma, k091-calisma-plani, k092-tempo-basamagi, k093-zor-yer-ipucu, k094-v6-nota-okuma, k095-v6-rakam-tanima, k096-v6-dusuk-cozunurluk, k097-v6-porte-bulma, k098-v6-porte-yeni-dis, k099-v6-telefon-tempo, k100-v6-sistem-gruplama, k101-v6-hiz, k102-v6-birlesik, k103-v7-giris-uzun, k104-v7-atlama-ipucu, k105-v7-once-dinle, k106-v7-gunluk-calisma)

Bulut oturumundan dl.google.com erişilemediği için `.githooks/pre-push` derlemesi koşamadı; Ekrem'in onayıyla `ON_KONTROL=0` ile gönderildi. Aynı denetimler (çekirdek JVM/JS testleri, Android derlemesi, Robolectric, lint) CI'da "Test ve APK" iş akışında koşar.

## Yerel ön denetim atlandı (13.12.2026, k120-canli-vibrato)

Bulut oturumundan dl.google.com erişilemediği için `.githooks/pre-push` derlemesi koşamadı; Ekrem'in bu gönderim için verdiği onayla `ON_KONTROL=0` ile gönderildi (k120-canli-vibrato ve ccr-k120-canli-vibrato). Aynı denetimler CI'da "Test ve APK" iş akışında koştu ve geçti (deneme.565).

## Yerel ön denetim atlandı (14.12.2026, k120-canli-vibrato, K-123)

Bulut oturumundan dl.google.com erişilemediği için `.githooks/pre-push` derlemesi yine koşamadı; Ekrem'in 14.12.2026'da bu gönderim için verdiği onayla K-123 commit'leri `ON_KONTROL=0` ile gönderildi (k120-canli-vibrato ve ccr-k120-canli-vibrato). Yerelde çekirdek JVM testleri (757 test; yalnız OmrModelTest yerelde model dosyası olmadığı için düştü) ve JS derlemesi geçti; uygulama modülünün derlemesi ve tüm denetimler CI'da "Test ve APK" iş akışında koşar.

## Yerel ön denetim atlandı (14.12.2026, k124-kapi-sozlu, K-124)

Bulut oturumundan dl.google.com erişilemediği için `.githooks/pre-push` derlemesi koşamadı; Ekrem'in 14.12.2026 akşamı bu gönderim için verdiği onayla ("Yerel kontrolü bu seferlik atlayarak taslak PR'a gönder") K-124 commit'leri `ON_KONTROL=0` ile gönderildi (k124-kapi-sozlu ve ccr-k124-kapi-sozlu). Yerelde çekirdek JVM testleri (761 test; yalnız OmrModelTest yerelde model dosyası olmadığı için düştü) geçti; uygulama modülünün derlemesi ve tüm denetimler CI'da "Test ve APK" iş akışında koşar.

## Yerel ön denetim atlandı (14.12.2026 akşam, k124-kapi-sozlu + k126-canli-kisa-birim, K-124 test düzeltmesi ve K-126)

Neden aynı: bulut oturumundan dl.google.com erişilemiyor, `.githooks/pre-push` derlemesi koşamıyor. CI deneme.569
`SoyleSonrasiOlcumJsTest.webIsciIsleviZincirleAyniVeKapiNedeni` testinde düştü (K-124'ün eklediği `kapiOncesi` web
kodlamasında taşınmıyor; test beklentisi düzeltildi). Ekrem'in 14.12.2026 akşamı verdiği onayla ("İkisini de yerel kontrolü
bu seferlik atlayarak taslak PR'a gönder") `ON_KONTROL=0` ile gönderildi. Yerelde çekirdek jsTest 449/449 ve
CanliNotaSayaciTest 20/20 yeşil; uygulama modülü ve tüm denetimler CI'da koşar.

## Yerel ön denetim atlandı (21.12.2026, V1 test düzeltmesi, v1-saha-dongusu … v6-canli-kuyruk)

Ekrem'in onayı (kelimesi kelimesine): "V1 test düzeltmesini yerel kontrolü bu seferlik atlayarak taslak PR'lara gönder".
Neden: CI'da RollerTest.koristModundaHazirlayanDugmesiYok ve HataPaketiTest.pencereKayitVarsayilanKapali V1'e uyarlanmamıştı;
ön denetim Google Maven'a ulaşamadığı için bu ortamda koşamıyor, Android birim testleri yalnız CI'da koşuyor.

## Yerel ön denetim atlandı (21.12.2026, k132-kontrol-mik-gri atomik yazma + v1-saha-dongusu … v6-canli-kuyruk)

Ekrem'in onayı (kelimesi kelimesine): "Atomik yazma düzeltmesini ve V1–V6 işlerini yerel kontrolü bu seferlik atlayarak taslak PR'lara gönder".
Neden: ön denetim Google Maven'a ulaşamadığı için bu ortamda koşamıyor; CI aynı denetimleri koşuyor. Yerelde tam jvmTest
(786 test; yalnız modeli olmayan OmrModelTest) ve jsTest yeşil; Android kodu yerelde derlenmedi.

## Yerel ön denetim atlandı (19.12.2026, k132-kontrol-mik-gri, K-132)

Ekrem'in onayı (kelimesi kelimesine): "Kontrol mikrofonu ve kısık nota düzeltmesini yerel kontrolü bu seferlik atlayarak taslak PR'a gönder".
Neden: ön denetim Google Maven'a ulaşamadığı için bu ortamda koşamıyor; CI aynı denetimleri koşuyor. Yerelde tam jvmTest
(763 test; yalnız modeli olmayan OmrModelTest) ve jsTest yeşil.

## Yerel ön denetim atlandı (19.12.2026, k131-kulaklik-ortam, sürüm notu ve belgeler)

Ekrem'in onayı (kelimesi kelimesine): "Sürüm notu ve belgeleri yerel kontrolü bu seferlik atlayarak taslak PR'a gönder".
Neden: ön denetim Google Maven'a ulaşamadığı için bu ortamda koşamıyor; CI aynı denetimleri koşuyor. İçerik: yenilikler.txt
(aralık güncellemesi, telefonda doğrulanmayanlar açıkça), docs/SURUM-HAZIRLIK.md, docs/S25-SAHA-TESTI.md, Y-249.
Ardından Ekrem'in "Nota Uyumu'nu birleştir ve imzalı sürümü çıkar" sözüyle #27–#32 main'e birleştirilir.

## Yerel ön denetim atlandı (26.12.2026, v29-surum-hazirligi, V26–V29 ve sürüm notu)

Neden aynı: bulut oturumundan dl.google.com erişilemiyor, `.githooks/pre-push` Android derlemesi koşamıyor; çekirdek
JVM testlerinde OmrModelTest modeli yerelde olmadığı için düşüyor. Ekrem'in 26.12.2026 22:22'de bu gönderim için
verdiği onayla ("V26–V29 ve sürüm notunu yerel kontrolü bu seferlik atlayarak taslak PR'a gönder") `ON_KONTROL=0` ile
gönderildi; main'e birleştirme yok. Yerelde: birleştirme provasında çekirdek JVM 813/814 (yalnız OmrModelTest), JS
509/509, web tür denetimi ve derlemesi, uyum_kontrol geçti. V28'in Android testi (EserEkraniV9V11Test) yalnız CI'da
derlenir ve koşar.

## Yerel ön denetim atlandı (23.12.2026, v20-web-sonuc-testleri … v25-bas-zayif-temel, V20–V25)

Neden aynı: bulut oturumundan dl.google.com erişilemiyor, `.githooks/pre-push` Android derlemesi koşamıyor. Ekrem'in
23.12.2026 10:57'de bu gönderim için verdiği onayla ("V20–V25 işlerini yerel kontrolü bu seferlik atlayarak taslak PR'a
gönder") `ON_KONTROL=0` ile gönderildi; main'e birleştirme yok. Yerelde: web `npm run build` ve TypeScript tür denetimi,
Playwright metin denetimi (metinler.spec, 3/3), Kotlin/JS testleri, IlkNotaBulucuTest ve ölçüm testleri, uyum_kontrol
geçti. Tarayıcılı Playwright testleri (sonuc-v20, ilk-nota axe denetimi) yalnız CI'da. Ürün kodu değişikliği yalnız web
(`ilk-nota.ts`, `metinler.ts`); V23 adayı geri alındı (Y-252).

## Yerel ön denetim atlandı (23.12.2026, v6b-canli-algilayici … v19-web-sozler, V6 ikinci deneme ve V8–V19)

Neden aynı: bulut oturumundan dl.google.com erişilemiyor, `.githooks/pre-push` Android derlemesi koşamıyor. Ekrem
23.12.2026 08:28'de, iki gönderim partisini (1: V6 ikinci deneme ve V8–V12; 2: web V13–V19) sıralayan mesaja "onay onay"
yazdı; bu, iki parti için yerel kontrolü bu seferlik atlayarak taslak PR'lara gönderme onayı sayıldı. `ON_KONTROL=0` ile
gönderildi; main'e birleştirme yok. Yerelde: çekirdek JVM testleri (798 test; yalnız OmrModelTest yerelde model dosyası
olmadığı için düşer, bilinen), Kotlin/JS testleri (yeni 13 web testi dahil) yeşil, web TypeScript tür denetimi ve
uyum_kontrol geçti. Android uygulaması (V8–V12) yerelde derlenmedi; kod elle gözden geçirildi, derleme ve Robolectric
testleri CI'da. Playwright testleri (ses-isinmasi, ilk-nota) yerelde koşmadı (tarayıcı indirilemiyor), CI'da.

## Yerel ön denetim atlandı (18.12.2026, k131-kulaklik-ortam, K-131 kulaklık mikrofonu)

Ekrem'in onayı (kelimesi kelimesine): "Mikrofon düzeltmesini yerel kontrolü bu seferlik atlayarak taslak PR'a gönder".
Neden: ön denetim Google Maven'a ulaşamadığı için bu ortamda koşamıyor; CI aynı denetimleri (Android derlemesi dahil) koşuyor.
Değişiklik yalnız uygulamada: kulaklık bağlıyken onun mikrofonu seçilir (Bluetooth'ta Android 12+ iletişim aygıtı), Söyle
ekranında hangi mikrofonun dinlendiği yazar, ayarlardan kapatılınca telefon mikrofonu. Ölçüm yok (cihazda denenecek).

## Yerel ön denetim atlandı (15.12.2026, k130-kisik-kapi, K-128 + K-129 + K-130)

Neden aynı: bulut oturumundan dl.google.com erişilemiyor, `.githooks/pre-push` derlemesi koşamıyor. Ekrem'in 15.12.2026
sabahı bu gönderim için verdiği onayla ("K-128, K-129 ve K-130'u yerel kontrolü bu seferlik atlayarak taslak PR'a gönder")
`ON_KONTROL=0` ile gönderildi (k130-kisik-kapi ve ccr-k130-kisik-kapi; K-127 ön-kayıt ve geri alma commit'leri de dalda).
Yerelde ürün ayarları açıkken çekirdek JVM testleri (762 test; yalnız OmrModelTest yerelde model dosyası olmadığı için
düştü) ve jsTest 449/449 yeşil, uyum kontrolü ✓; uygulama modülü ve tüm denetimler CI'da koşar.

## X5 (K-050) hızlı nota geçişleri: önceden kayıt (04.12.2026, ölçümden önce)

- **Külliyat:** `scripts/x5_kulliyat.py` dev 40 / test 30 (parça kimliği özetiyle ayrık). Dev ikiye bölünür: **çift yarı
  eğitim/eşik seçimi**, **tek yarı dışarıda tutulan değerlendirme**. Test kümesi kilometre taşında bir kez.
- **Teşhis (X5.1, ölçüt değil):** kuyruk #53 (dev), #54 (gerçek kayıt). Duman gözlemi (3 parça): kaçan hızlı hataların
  çoğu kısa birim kuralından (birim 3 sn / 18 notaya uzuyor, birim içi zamanlama payı 0,15 sn, birim merkezi hatayı
  siliyor); ürün zincirinde değerlendirilemeyenin nedeni X2 kapısı; ölçüm ızgarası SwiftF0 16 ms yerine YIN 23 ms.
- **Teşhis sonucu (#53, dev 40 parça, ürün zinciri; `docs/olcumler/x5-teshis-dev.json`):** hızlı notada haksız %0,2,
  hata yakalama %15,0 (n = 346; < 100 ms %3,9, 100–150 ms %1,5, 150–250 ms %34,6; yavaş notada %68,6), değerlendirilemeyen
  %14,0 (neredeyse tümü X2 kapısı); zincirleme: hatalı hızlı notanın komşusunda haksız %2,0 (hatasızda %0,2). Kaçan
  hızlı hataların kökü: kısa birim komşu aday 96, birim merkezi 90, pencere komşu perde 34, kapı 17. YIN yolu: yakalama
  %17,0, değ. yok %0,3.
- **Gerçek kayıt teşhisi (#54, Ekrem'in 4 kaydı, Söyle sonrası ürün zinciri, X2 kapısı açık, cihaz ayarları;
  `docs/olcumler/x5-gercek-teshis.json`):** hızlı (< 250 ms) doğrulanmış notada haksız ceza **%4,9** (n = 532,
  değ. yok %8,3), yavaşta %3,4 (değ. yok %4,1). < 150 ms'de haksız %0 (n = 77), 150–250 ms'de %5,7 (n = 455, değ. yok
  %9,5). Kayıt bazında hızlı notada: Kızılcık Bas **%10,4** (değ. yok %18,4; yavaşta %7,4), Soprano %2,8, Alto %0,8,
  Bisiklet Bas %0. Haksız cezaların tamamı "perde hatası" (oktav ya da kısa birim kaynaklı değil); Kızılcık Bas'ta
  19'un 8'i birleşik birimde. Zincirleme: tek nota hatasının komşusunda kırmızı %0,2 (n = 2144); hızlı notaların
  komşusunda haksız %4,2 = genel %4,2 → **gerçek kayıtta zincirleme yok**. Hata yakalama: kayda eklenen tek hızlı nota
  hatasında %20,0 (değ. yok %0) — sentetikteki %15 ile aynı düzey, sorun gerçek.
- **Çelişkinin kök neden tablosu (sentetik %0,2 ↔ gerçek %4,9):**

  | Etken | Sentetik | Gerçek | Durum |
  |---|---|---|---|
  | Hızlı notada haksız ceza | %0,2 | %4,9 (Bas %10,4) | ölçüldü; sentetik ~25 kat iyimser |
  | Ses aralığı / kayıt | sentez 4 parti eşit | ceza Bas'ta yoğun, Bas yavaşta da %7,4 | ölçüldü: sorunun büyük kısmı bas aralığı + kayıt (mp3), hız +3 puan ekliyor |
  | Ceza türü | çoğu kısa birim kuralı | tamamı perde hatası | ölçüldü |
  | Zincirleme | +1,8 puan | yok (%0,2) | ölçüldü; sentetik kötümser |
  | Perde merkezi | sentez notası tam perdede, düz | şarkıcı notaya kayarak girer, vibrato | varsayım; X5 (b) geçiş dışlama gerçek kayıtta ölçülecek |
  | Legato / tempo | sentezde sert nota başı | legato geçiş kısa notanın büyük payını kaplar | varsayım; X5 (a)+(b) ile ölçülecek |

  Sonuç: Ekrem'in şikâyeti doğru; gerçek kayıtta hızlı pasajda haksız ceza X5 hedefinin (%5) sınırında, Bas'ta iki
  katı. Sentetik külliyat bu nedenle X5.2'de tek başına yeterli değil: her yöntem birleşimi gerçek kayıtta da ölçülür
  (gerçek kayıt kazanır).
- **X5.2 tur 1, dev ÇİFT yarı taraması (#58, a410020; seçim yarısı, ölçüt değil):** hızlı notada (< 250 ms)

  | Yöntem birleşimi | haksız | değ. yok | yakalama (değ. yok) | genel haksız | hatalı hızlının komşusu hatalı / hatasız |
  |---|---|---|---|---|---|
  | taban (hepsi kapalı) | %0,2 | %14,0 | %18,1 (%19,4) | %0,2 | %2,6 / %0,4 |
  | yalnız a / b / d / f / g | %0,2–0,5 | %4,7–14,0 | %15,7–19,1 | %0,2–0,4 | %1,5–2,8 / %0,4–0,6 |
  | yalnız h | %0,5 | %12,4 | %29,4 (%17,5) | %0,4 | %2,1 / %0,4 |
  | yalnız c | %4,0 | %19,7 | %47,5 (%22,3) | %2,6 | %6,8 / %3,0 |
  | a,b,c,h | %4,6 | %21,5 | %91,0 (%24,3) | %3,1 | %8,0 / %2,4 |
  | a,b,c,d,f,h | %4,8 | %11,8 | %90,7 (%16,5) | %3,2 | %3,8 / %3,0 |
  | a,b,c,d,f,g,h | %5,1 | %11,5 | %90,7 (%16,5) | %3,4 | %4,0 / %3,2 |

  Kontur eşiği (40/70, 60/90, 70/110) d açıkken etkisiz. **Tur 1 hiçbir birleşimde tutmuyor:** yakalama ≤ %91 (hedef
  %95), değ. yok ≥ %11,5 (hedef %10) ve c açıldığında genel haksız ceza %0,2 → %2,6–3,4 (temiz kümede haksız ceza
  gerilemez kuralı ✗). Yakalamanın kaynağı c (zincir kesme) + h (tekrar ayrı); haksızın kaynağı da c. Bayraklar kapalı
  kalır; tek yarıya gidilmedi. Gerçek kayıt denetimi #59 (tam birleşim), #60 (yalnız b) kuyrukta.
- **X5.2 tur 2 (alt ajan, dev çift yarı 10 parça teşhis + tam çift yarı koşusu; 84f8fea):** c açıkken doğru hızlı
  notadaki 29 haksızın kökü: önceki notanın perdesi (yankı/kalıntı, nota başından ~90 ms) 12, kaba ölçüm (> 600 c) 9,
  sesli kare az 5, diğer 3; tabanda 26'sı zincir birimi merkeziyle örtülüyordu. Yakalanan gerçek hataların kareleri de
  aynı sınıflarda → kural ayırt edemiyor. Yeni bayrak **i** (90 ms kalıntı dışlama, kapalı): a,b,c,d,f,h hızlı haksız
  %4,8 → %4,0, değ. yok %11,8 → %11,8, yakalama %90,7 → %90,7, genel haksız %3,2 → %2,7 → **tutmadı** (Y-36).
  Sonuç: kalan haksız ölçüm katmanında (SwiftF0 hızlı notada yanlış perde); tur 3 ölçüm katmanına yönelir.
- **X5.2 tur 3 önceden kayıt (04.12 15:45, ölçümden önce; ölçüm katmanı, hedefe bakmadan):**
  j) kısa notada (< 250 ms) iki kestirici uyumu: notanın çekirdek karelerinde SwiftF0 ve hedefsiz YIN aynı kareyi ±50 c
  içinde veriyorsa kare sayılır; uyuşmayan kare dışlanır; uyuşan kare < 3 ise eski davranış (hiçbir kare griye dönmez
  sırf uyuşmazlıktan). k) bağlamla oktav/harmonik katlama: kısa notanın ölçülen perdesi iki komşu notanın ölçülen
  perdelerinden ≥ 600 c uzak ve ±1200/±1902 c katlandığında komşu bölgesine ≤ 100 c yaklaşıyorsa katlanmış perde
  kullanılır (yazılı hedef kullanılmaz; Y-3/Y-4 hedefliydi, fark bu).
  Seçim dev çift yarıda (a,b,c,d,f,h,i + j / k / j,k), ölçüt tek yarıda; ölçütler aynen (hızlı haksız ≤ %5, yakalama
  ≥ %95, değ. yok ≤ %10, zincirleme ≤ 1 puan, genel haksız gerilemez); ayrıca gerçek kayıtta hızlı haksız gerilemez.
  Tur 3 tutmazsa X5 için gerekçeli ENGEL (3 tur kuralı).
- **X5.2 tur 3 sonucu (alt ajan, dev çift yarı; kod alınmadı):** a,b,c,d,f,h,i tabanına göre +j: hızlı haksız %4,0 →
  %3,8, değ. yok %11,8 → %11,8, yakalama %90,7 → %90,7, genel haksız %2,7 → %2,6; +k: yakalama %84,9 (gerçek oktav
  hatasını da katlıyor); +j,k: haksız %3,6, yakalama %84,9. **Tutmadı (Y-37) → X5 yakalama ve değ. yok gerekçeli
  ENGEL (K-058).** Ürün bayrakları kapalı.
- **Gerçek kayıt denetimi #59 (a,b,c,d,f,g,h; ürün zinciri; 4 kayıt):** taban (#54) → birleşim: hızlı haksız %4,9 →
  **%10,5** (değ. yok %8,3 → %9,0), < 100 ms %0 → %30,0 (n=20), 100–150 ms %0 → %13,5, 150–250 ms %5,7 → %9,2; yavaş
  haksız %3,4 → %6,4; genel %4,2 → %8,6; hızlı hata yakalama (x5_tek) %20,0 → **%99,2** (değ. yok %0,2); zincirleme:
  tek nota hatası komşusunda kırmızı %0,2 → %1,0. **Sentetik–gerçek çelişkisi:** gerçek kayıtta yakalama sentetikten
  yüksek (%99,2 / %90,7), haksız ceza çok daha kötü (%10,5 / %5,1) → bağlayıcı kısıt gerçek kayıtta haksız ceza.
- **Gerçek kayıt denetimi #60 (yalnız b; ürün zinciri; 61,9 dk):** taban → b: hızlı haksız %4,9 → %5,5 (değ. yok
  %8,3 → %8,3), 150–250 ms %5,7 → %6,4, yavaş %3,4 → %3,6, genel %4,2 → %4,6 (değ. yok %6,4 → %6,4); < 150 ms değişmedi
  (%0). b tek başına da gerçek kayıtta geriletiyor; ürüne girmez (X5Ayar.URUN değişmedi). X5 aile 3 (r, kanıt birleşimi)
  tek yarıda tutmadı → Y-38.
- **Yöntemler (her biri ayrı bayrak, varsayılan kapalı; sırayla eklenerek ölçülür):**
  a) nota sınırları X4 (A) nota başı modelinden + SwiftF0 16 ms kareleri; b) geçiş bölgesi dışlama
  min(60 ms, sürenin %25'i), çekirdek < 3 güvenilir kare ise gri; c) zincirleme kesme: her nota kendi penceresinde,
  çapalar arası yerel hizalama, komşu kayması pencereyi kaydırmaz; kısa birim kuralı yalnız gerçekten ölçülemeyen
  notaya uygulanır; d) F-c kısa birimde: yakalamayı düşürüyorsa kapatılır ya da eşik çift yarıda seçilir;
  e) canlı göstergede kısa notada kırmızı yanıp sönme yok.
- **Ölçütler (aynen GOREV-v5-KONTROL §A):** < 150 ms haksız ceza ≤ %5 (< 100 ms ayrıca); hızlı notada hata yakalama
  ≥ %95; hızlı nota değerlendirilemeyen ≤ %10; komşu 3 notada haksız ceza genelden ≤ 1 puan fazla; gerilemez: A1, A2,
  X2, X3, X4, temiz kümede haksız ceza. Değerlendirilemeyeni yükselterek gelen iyileşme sayılmaz.
- **Karar kuralı:** tek yarıda ölçütlerin hepsi + gerileme denetimi tutarsa ürüne (K-052 önizleme şartı); tutmazsa
  bayrak kapalı kalır, yöntem YASAKLI'ya. 3 yöntem turu tutmazsa gerekçeli ENGEL.

## X4 (C) tur 3 resmî ölçüm (kuyruk #55, c75b20c, dışarıda tutulan dev tek yarı 540 kayıt + gerçek 13; 04.12.2026)

| Parti tanıma ayarı | tek parti M-E2.1 | Bas | çok partili M-E2.3 (≥ %98) | ikili M-E2.4 (≥ %95) | sahte M-E2.5 | gerçek sahte | gerçek tek |
|---|---|---|---|---|---|---|---|
| Ürün (tepe kapalı, tur 1) | %100 (350/350) | %100 | %97,2 (175/180) ✗ | %96,5 ✓ | %0,1 | 0/13 | 4/4 |
| Tepe açık (tur 3, 11 dB) | %99,4 (348/350) | %98,5 | %97,8 (176/180) ✗ | %97,2 ✓ | %0,2 | 0/13 | 4/4 |

Değerlendirilemeyen ("sor"): tek %0, çok %0,6 (1/180) her iki ayarda. Kaçan 5 karışımın 5'i ikili (tutti 36/36):
ikinci partinin 1–2 notası olan 2 parça, Bas'ı Tenor altında bulunamayan 2 parça, 1 "sor". Tepe yalnız birini kurtarıp
tek parti Bas'ı geriletiyor → ürün tur 1'de kalır; M-E2.3 üç turda tutmadı → **gerekçeli ENGEL (K-057)**.

## A3/A4 tutti tur (K-066) — önceden kayıt (04.12.2026, ölçümden önce)

- **Yöntem (bayrak `AYIRMA_X4B=1`, varsayılan kapalı):** tutti / tutti-vurgulu / piyanolu kayıtta duyulan her parti için
  X4 (B) `NmfAyirma.ayir` (ürün varsayılanları: baskın yolda α = 0,6 kısmi karışım; tutti SDR artışı 8,05 dB) ile ayrılmış
  sinyal; Basic Pitch etkinlikleri ve nota başı inceltmesi (A3 yerel hizalama) her partinin ayrılmış sinyalinde, o
  partinin notalarıyla; hizalama yolu karışımdan (o0) başlar, yalnız parti içi zamanlar ayrılmış sinyalde yeniden
  inceltilir. Tek parti kayıtlar değişmez.
- **YASAKLI farkı:** #51 NMF=1 (`NmfAyirma.baslangiclar`, G7 A4) karışımın tamamında ayrı bir başlangıç NMF'siydi ve
  çapa olarak karışım hizalamasına eklenirdi (tutti 256 → 348 ms); bu tur X4 (B) ayırma hattını (W şablonları + baskın yol)
  kullanır ve inceltmeyi parti başına ayrılmış sinyalde yapar. Y-5, Y-6, Y-10, Y-11 hizalayıcı varyasyonlarıydı.
- **Serbest parametre yok** (X4 B varsayılanları sabit) → seçim yarısı gerekmez; ölçüt doğrudan: A3 tutti %95 ≤ 150 ms,
  kaçırma ≤ %2; A4 hizalama sıçraması 0; tek parti gerilemez (149,5 ms, %1,81); doğru başlangıç belirsiz oranı (değ. yok)
  yan yana. Tutmazsa A3 tutti / A4 gerekçeli ENGEL geri gelir (K-066).

- **A3/A4 tutti turu sonucu (K-067; #62, 2d29865, AYIRMA_X4B=1):** tutti %95 255,8 → 255,2 ms ✗, kaçırma %4,09 → %3,75 ✗,
  ortanca 20,5 → 14,5 ms; sıçrama toplam 22 → 19, hizalama kaynaklı 7 → 4; tek parti değişmedi. Tutmadı → gerekçeli ENGEL.

- **A2 kör oktav (#65, ca8fba6, A2_KOR_OKTAV=1 KARE=0; önce #46):** hata yakalama %98,72 → **%99,1** (payli %99,2), oktav
  %96,85 → **%100** (123 → 127/127), hata notalarında değ. yok %0,1 (değişmedi); A1 en kötü haksız %7,3 (değişmedi),
  Bisiklet haksız %0; kör adım dört kayıtta 59 265 notaya baktı, 104 notayı taşıdı. **Örneklem içi:** parametreler aynı
  kayıtların teşhisinden; ürüne alınırsa K2 test kümesinde bir kez doğrulanır. Basic Pitch süresi kayıt başına 6–13 dk.

## v4.1 gerçek kayıt yeniden ölçümü (A1–A5; kuyruk #46, #49–#51; 04.12.2026; `docs/olcumler/gercek-v41-yeniden.json`)

Eski (v3.0.259 dönemi) değerlerle **karşılaştırılamaz**: skor-g3j bağlar birleşik yeniden üretildi (≈ 2111 → 1908 nota),
doğru nota yeniden yazıldı, tempo-etiket/ ve tempo sıçrama hakemi kayboldu.

| Koşu türü | Kızılcık Bas haksız | Değ. yok en kötü | Hata yakalama | Oktav | Hatalı notada değ. yok |
|---|---|---|---|---|---|
| Ürün (E2 §6 arka plan kuralı, #46) | %7,3 | %1,23 | %98,72 | %96,85 | %0,13 |
| E2_ARKA=eski (#49, ayrıştırma) | %8,07 | %10,56 | %98,95 | %97,52 | %1,31 |

M-E2.6 ayrıştırması: değerlendirilemeyen oranın %10,6 → %1,2 düşüşü E2 §6 (tek partide arka plan notası boş) kaynaklı;
haksız ceza da 0,8 puan düştü, hata yakalama 0,2 / oktav 0,7 puan düştü (eklenen hata sayısı 118 → 127; fark gürültü
düzeyinde). A1 ve A2 iki koşuda da hedef altı.

A3 (#50): tek parti %95 = 150,3 ms (GA 131–171; belirsiz), kaçırma %1,8 ✓; tutti %95 = 256 ms ✗, kaçırma %4,1 ✗.
NMF=1 (#51) tutti'yi kötüleştirdi (348 ms, %7,8) → açılmaz. A5: 10 kaydın 3'ünde doğru başlangıç < 150.

**#56 (tempo-etiket ve sıçrama hakemi geri kuruldu, Kızılcık Bas 17→18 müzikal; K-055):**
- A3: tek parti %95 = 149,5 ms (GA 131–170) ✓, kaçırma %1,81 ✓; tutti %95 = 255,8 ms ✗, kaçırma %4,09 ✗. Doğru başlangıç
  belirsiz oranı kayıt başına %27–62 (değerlendirilemeyen). `olcum_topla` tutti medyanda 9,6 → 20,5 ms gerileme bayrağı
  verdi; en iyi değer eski etiket kümesinden, karşılaştırılabilirlik doğrulanmadı.
- A4: 22 sıçrama = 12 müzikal + 3 notada yok + **7 hizalama hatası** ✗ (Bisiklet Bas 18→19, 25→26, 26→27; Kızılcık Bas
  20→21; J'entends tutti 3→4, 28→29, 29→30).
- A5: doğru başlangıç < 150 yalnız Bisiklet Bas (76) → gerekçeli ENGEL (K-055); Kızılcık Alto 154 ✓, Bas 155 ✓.

## EK3 X2 (K-045) dışarıda tutulan değerlendirme: yöntem 1 (SwiftF0 + mn04 kapı, kural DIZI, eşik 4,009)

Kural ve eşik yalnız dev çift yarıda (47 parça) seçildi; aşağıdaki sayılar dev tek yarıda (46 parça), kuyruk #16 (kapısız,
cf18ef7) / #17 (kapı, a365137). Kaynak: `docs/olcumler/g7-x2-k045-tek.json`. Puan satırları #12 (kapısız) / #18 (kapı).

| X2 ölçütü | Hedef | kapısız (#16) | kapı (#17) | Değerlendirilemeyen kapısız (#16) / kapı (#17) |
|---|---|---|---|---|
| M-X2.1 konuşma: korist susarken puanlanan yabancı kare | ≤ %1 | %34,62 (n=107973) | %0,00 (n=107973) | %0,01 (n=218374) / %0,00 (n=218374) |
| M-X2.1 TV yanında | ≤ %1 | %23,98 (n=107973) | %0,00 (n=107973) | %0,01 (n=218374) / %0,00 (n=218374) |
| M-X2.1 bağırma (bağırma anları) | ≤ %1 | %40,28 (n=2428) | %0,00 (n=2428) | %0,01 (n=218374) / %0,00 (n=218374) |
| M-X2.3 bağırmadan kırmızı nota | ≤ %1 | %5,88 (n=102) | %5,88 (n=102) | %4,90 (n=102) / %9,80 (n=102) |
| M-X2.4 hata yakalama, konuşma 5 dB | ≥ %98 | %99,69 (n=322) | %99,68 (n=308) | %22,65 (n=543) / %25,78 (n=543) |
| M-X2.4 hata yakalama, TV 5 dB | ≥ %98 | %99,04 (n=314) | %99,32 (n=296) | %24,31 (n=543) / %28,18 (n=543) |
| M-X2.4 hata yakalama, bağırma | ≥ %98 | %100,00 (n=333) | %100,00 (n=326) | %19,52 (n=543) / %20,81 (n=543) |
| M-X2.9 korist kalan, konuşma 5 dB | ≥ %90 | %91,12 (n=77336) | %89,60 (n=77274) | %3,04 (n=1676) / %5,49 (n=1676) |
| M-X2.9 korist kalan, TV 5 dB | ≥ %90 | %87,59 (n=77336) | %84,10 (n=77274) | %3,88 (n=1676) / %9,01 (n=1676) |
| M-X2.9 korist kalan, bağırma | ≥ %90 | %98,79 (n=77336) | %97,53 (n=77274) | %0,66 (n=1676) / %1,91 (n=1676) |
| M-X2.2 konuşma 5 dB yanında haksız ceza (bilgi) | temizden kötü değil | %1,97 (n=1625) | %1,77 (n=1584) | %3,04 (n=1676) / %5,49 (n=1676) |
| M-X2.2 TV 5 dB yanında haksız ceza (bilgi) | temizden kötü değil | %1,55 (n=1611) | %1,25 (n=1525) | %3,88 (n=1676) / %9,01 (n=1676) |
| A2 hata yakalama (puan, temiz) | ≥ %99, gerilemez | %100,00 (n=223) | %100,00 (n=223) | %19,15 (n=543) / %19,34 (n=543) |
| Temiz kümede haksız ceza (puan) | gerilemez | %0,06 (n=1671) | %0,06 (n=1670) | %0,30 (n=1676) / %0,36 (n=1676) |
| Arka planlı kümede haksız ceza (puan, bilgi) | gerilemez | %1,30 (n=1611) | %1,43 (n=1610) | %3,88 (n=1676) / %3,94 (n=1676) |

Sonuç: M-X2.1 (konuşma, TV, bağırma) ve M-X2.4 tuttu; **M-X2.9 konuşma (%89,60) ve TV (%84,10) tutmadı; M-X2.3 (%5,88)
tutmadı.** TV'de korist kalan kapısız zincirde de %87,59: kayıp kapıdan değil, 5 dB TV altında perde ölçümünden; hiçbir kapı
eşiği bu tavanı aşamaz. A2 %100 korundu; temiz haksız ceza %0,06 aynı (değ. yok %0,30 → %0,36); arka planlı haksız
ceza %1,30 → %1,43 (bilgi). Yöntem 2 (YIN perde kaynağı, kapısız/kapılı) kuyruk #25/#26; M-X2.3 için not ayrıntısı tanısı eklendi.
**M-X2.3 tanısı (#27):** 6 kırmızı notanın hepsinde bağırma notanın %68–100'ünü örtüyor, sesli oran 0,91–1,00 ve sapma
500–930 cent: SwiftF0 bağırmanın perdesini izliyor ve kapı, korist de söylediği için bu kareleri geçiriyor (korist + bağırma
pencereleri eğitimde etiketsizdi). Kapı korist susarken bağırmayı %100 atıyor (M-X2.1 %0,00); sorun yalnız üst üste binmede.

## EK3 X2 (K-045) yöntem 3: SwiftF0 sesli eşik 0,3 + mn04 kapı DIZI 3,795 (dev tek yarı; kuyruk #29 / #30)

Sesli eşik ve kapı eşiği yalnız çift yarıda, "korist %99 kalır" kuralıyla seçildi (önceden kayıtlı, DEVIR 04.12). Kaynak:
`docs/olcumler/g7-x2-yontem3-tek.json`. Puan satırları #12 (kapısız) / #30.

| X2 ölçütü | Hedef | kapısız (#16) | yöntem 3 (#29) | Değerlendirilemeyen kapısız / yöntem 3 |
|---|---|---|---|---|
| M-X2.1 konuşma: korist susarken puanlanan yabancı kare | ≤ %1 | %34,62 (n=107973) | %0,00 (n=107973) | %0,01 (n=218374) / %0,00 (n=218374) |
| M-X2.1 TV yanında | ≤ %1 | %23,98 (n=107973) | %0,00 (n=107973) | %0,01 (n=218374) / %0,00 (n=218374) |
| M-X2.1 bağırma (bağırma anları) | ≤ %1 | %40,28 (n=2428) | %0,00 (n=2428) | %0,01 (n=218374) / %0,00 (n=218374) |
| M-X2.3 bağırmadan kırmızı nota | ≤ %1 | %5,88 (n=102) | %5,88 (n=102) | %4,90 (n=102) / %8,82 (n=102) |
| M-X2.4 hata yakalama, konuşma 5 dB | ≥ %98 | %99,69 (n=322) | %99,36 (n=311) | %22,65 (n=543) / %24,68 (n=543) |
| M-X2.4 hata yakalama, TV 5 dB | ≥ %98 | %99,04 (n=314) | %99,34 (n=305) | %24,31 (n=543) / %25,97 (n=543) |
| M-X2.4 hata yakalama, bağırma | ≥ %98 | %100,00 (n=333) | %100,00 (n=328) | %19,52 (n=543) / %20,44 (n=543) |
| M-X2.9 korist kalan, konuşma 5 dB | ≥ %90 | %91,12 (n=77336) | %92,68 (n=77932) | %3,04 (n=1676) / %4,65 (n=1676) |
| M-X2.9 korist kalan, TV 5 dB | ≥ %90 | %87,59 (n=77336) | %89,91 (n=77932) | %3,88 (n=1676) / %6,32 (n=1676) |
| M-X2.9 korist kalan, bağırma | ≥ %90 | %98,79 (n=77336) | %98,03 (n=77932) | %0,66 (n=1676) / %1,61 (n=1676) |
| M-X2.2 konuşma 5 dB yanında haksız ceza (bilgi) | temizden kötü değil | %1,97 (n=1625) | %1,81 (n=1598) | %3,04 (n=1676) / %4,65 (n=1676) |
| M-X2.2 TV 5 dB yanında haksız ceza (bilgi) | temizden kötü değil | %1,55 (n=1611) | %0,89 (n=1570) | %3,88 (n=1676) / %6,32 (n=1676) |
| A2 hata yakalama (puan, temiz) | ≥ %99, gerilemez | %100,00 (n=223) | %100,00 (n=224) | %19,15 (n=543) / %19,15 (n=543) |
| Temiz kümede haksız ceza (puan) | gerilemez | %0,06 (n=1671) | %0,06 (n=1670) | %0,30 (n=1676) / %0,36 (n=1676) |
| Arka planlı kümede haksız ceza (puan, bilgi) | gerilemez | %1,30 (n=1611) | %1,59 (n=1638) | %3,88 (n=1676) / %2,27 (n=1676) |

Sonuç: M-X2.1, M-X2.4, A2 ve temiz haksız ceza tuttu; korist kalan konuşma %89,60 → %92,68 ✓ ve değerlendirilemeyen nota
%6,32'ye indi (TV), ama **M-X2.9 TV %89,91 (hedef ≥ %90) ve M-X2.3 %5,88 (hedef ≤ %1) tutmadı.** Üç yöntem de tutmadığı
için X2 gerekçeli ENGEL yazıldı; K-047 ile kaldırıldı, yöntem 4 ve 5 deneniyor. Yöntem 4 tuttu (aşağıda). #31/#32 (eşik 0,2) yalnız bilgi.
**Bilgi (#31/#32, eşik 0,2 + kapı 3,676; karar değil, `docs/olcumler/g7-x2-yontem3-sesli02-bilgi.json`):** korist kalan
konuşma %93,32, TV %91,82 (değ. yok nota %6,26), yabancı kare %0,00; ama M-X2.3 %6,86 (değ. yok %7,84). Kalan tek engel
bağırma + korist üst üste binmesi.

**Yöntem 4 (K-047, önceden kayıtlı K1; #39/#40, `docs/olcumler/g7-x2-yontem4-tek.json`):** kapı eğitiminde korist +
bağırma üst üste binen pencereler "yabancı" etiketlendi (`x2_kapi_egit.py --ust-uste`); SwiftF0 sesli eşiği 0,2, kural DIZI,
eşik 2,237. Ağırlık, kural ve eşikler yalnız dev çift yarıda seçildi; ölçüm dışarıda tutulan dev tek yarıda (46 parça).

| X2 ölçütü | Hedef | kapısız (#16) | yöntem 4 (#39) | Değerlendirilemeyen kapısız / yöntem 4 |
|---|---|---|---|---|
| M-X2.1 konuşma: korist susarken puanlanan yabancı kare | ≤ %1 | %34,62 (n=107973) | %0,00 (n=107973) | %0,01 (n=218374) / %0,00 (n=218374) |
| M-X2.1 TV yanında | ≤ %1 | %23,98 (n=107973) | %0,02 (n=107973) | %0,01 (n=218374) / %0,00 (n=218374) |
| M-X2.1 bağırma (bağırma anları) | ≤ %1 | %40,28 (n=2428) | %0,00 (n=2428) | %0,01 (n=218374) / %0,00 (n=218374) |
| M-X2.3 bağırmadan kırmızı nota | ≤ %1 | %5,88 (n=102) | %0,98 (n=102) | %4,90 (n=102) / %38,24 (n=102) |
| M-X2.4 hata yakalama, konuşma 5 dB | ≥ %98 | %99,69 (n=322) | %99,69 (n=320) | %22,65 (n=543) / %22,65 (n=543) |
| M-X2.4 hata yakalama, TV 5 dB | ≥ %98 | %99,04 (n=314) | %98,74 (n=317) | %24,31 (n=543) / %23,39 (n=543) |
| M-X2.4 hata yakalama, bağırma | ≥ %98 | %100,00 (n=333) | %100,00 (n=325) | %19,52 (n=543) / %21,36 (n=543) |
| M-X2.9 korist kalan, konuşma 5 dB | ≥ %90 | %91,12 (n=77336) | %93,70 (n=77979) | %3,04 (n=1676) / %3,64 (n=1676) |
| M-X2.9 korist kalan, TV 5 dB | ≥ %90 | %87,59 (n=77336) | %92,33 (n=77979) | %3,88 (n=1676) / %5,49 (n=1676) |
| M-X2.9 korist kalan, bağırma | ≥ %90 | %98,79 (n=77336) | %95,63 (n=77979) | %0,66 (n=1676) / %4,36 (n=1676) |
| M-X2.2 konuşma 5 dB yanında haksız ceza (bilgi) | temizden kötü değil | %1,97 (n=1625) | %1,92 (n=1615) | %3,04 (n=1676) / %3,64 (n=1676) |
| M-X2.2 TV 5 dB yanında haksız ceza (bilgi) | temizden kötü değil | %1,55 (n=1611) | %0,88 (n=1584) | %3,88 (n=1676) / %5,49 (n=1676) |
| A2 hata yakalama (puan, temiz) | ≥ %99, gerilemez | %100,00 (n=223) | %100,00 (n=224) | %19,15 (n=543) / %18,97 (n=543) |
| Temiz kümede haksız ceza (puan) | gerilemez | %0,06 (n=1671) | %0,06 (n=1665) | %0,30 (n=1676) / %0,66 (n=1676) |
| Arka planlı kümede haksız ceza (puan, bilgi) | gerilemez | %1,30 (n=1611) | %1,58 (n=1647) | %3,88 (n=1676) / %1,73 (n=1676) |

Sonuç: **X2 ölçütlerinin hepsi tuttu.** Varsayım (DEVIR): M-X2.3'te bağırmadan kırmızı %0,98'e inerken değerlendirilemeyen
nota %4,90 → %38,24'e çıktı (bağırma altında kapı notayı "değerlendirilemedi" sayıyor, R-3). K-045'in değ. yok sınırı
(≤ %10) korist kalan (M-X2.9) için ve orada en yüksek %5,49; M-X2.3'e ayrı sınır yok. Ekrem'e ayrıca bildirildi.
Ürün varsayılanı yöntem 4'e geçti: SwiftF0 + kapı (y4) + DIZI 2,237 + sesli 0,2 (`X2Ayar.URUN`).
**Bilgi (K3, #41/#42, `docs/olcumler/g7-x2-yontem4-k3-bilgi.json`):** M-X2.1'i %0'a indiren eşik 7,672'de korist kalan
konuşma %78,99, TV %68,97, bağırma %64,38; temiz kayıtta değ. yok nota %25,66; bağırmadan kırmızı %1,19. Açılmaz (K1 kalır).

## EK3 X3 (c) kayıttan alt parti (dev, 12 parça × 4 parti, 96 kayıt; kuyruk #21 → #23)

Kaynak: `docs/olcumler/g7-x3c-dev.json`. Eşik 3+3 parçalık ayrı altkümede seçildi (8443b15).

| X3 (c) ölçümü | Hedef | 5a8a5dd (#21) | 8443b15 (#23) | Çıkarılamayan önce / sonra |
|---|---|---|---|---|
| X3 (c) doğruluk, toplam | ≥ %95 | %91,9 (1398/1521) | %94,5 (1398/1479) | %2,7 / %2,9 |
| X3 (c) Soprano | ≥ %95 | %93,0 | %93,8 | %1,1 / %1,1 |
| X3 (c) Alto | ≥ %95 | %94,5 | %96,3 | %2,7 / %3,2 |
| X3 (c) Tenor | ≥ %95 | %90,8 | %94,3 | %2,3 / %2,4 |
| X3 (c) Bas | ≥ %95 | %89,6 | %93,7 | %4,2 / %4,4 |

Kazanç fazla (sahte) notaların atılmasından; doğru nota sayısı aynı (1398). Hedef tutmadı (%94,5). Eşlenemeyen kayıt 0/96;
öneride yanlış 0.

**Tur 2 (20e2069, kuyruk #33; kaynak `docs/olcumler/g7-x3c-dev-tur2.json`):** porte atlama penceresi 4 → 8 + Bas alt harmonik.

| X3 (c) tur 2 ölçümü | Hedef | 8443b15 (#23) | 20e2069 (#33) | Çıkarılamayan önce / sonra |
|---|---|---|---|---|
| X3 (c) doğruluk, toplam | ≥ %95 | %94,5 (1398/1479) | %96,5 (1416/1468) | %2,9 / %2,8 |
| X3 (c) Soprano | ≥ %95 | %93,8 | %97,2 | %1,1 / %1,1 |
| X3 (c) Alto | ≥ %95 | %96,3 | %96,3 | %3,2 / %3,2 |
| X3 (c) Tenor | ≥ %95 | %94,3 | %97,0 | %2,4 / %1,9 |
| X3 (c) Bas | ≥ %95 | %93,7 | %95,6 | %4,4 / %4,5 |

Dev'de hedef tuttu (her parti ≥ %95); çıkarılamayan oran artmadı. Tur 2 seçiminde 12 parçanın 6'sı kullanıldı; test kümesi
(10 parça × 4 parti) bir kez kuyrukta.

**Test kümesi (bir kez; kuyruk #37, 5fc2026; kaynak `docs/olcumler/g7-x3c-test.json`; 10 parça × 4 parti, 80 kayıt, eşlenmeyen 0):**

| X3 (c) test kümesi | Hedef | Sonuç | Çıkarılamayan |
|---|---|---|---|
| X3 (c) test doğruluk, toplam | ≥ %95 | %97,5 (1312/1346) | %1,7 |
| X3 (c) test Soprano / Alto / Tenor / Bas | ≥ %95 | %96,5 / %97,8 / %98,8 / %96,8 | %3,5 / %1,0 / %0,9 / %1,5 |

X3 (c) hedefi test kümesinde tuttu.

## EK3 X4 (A) nota çıkarma (dev tek yarı, duman dışı 42 parça; kuyruk #22)

Kaynak: `docs/olcumler/x4-a-nota-basi-tek.json`, `x4-a-nota-basi-tek-cift47.json`. Nota başı modeli çift yarıda eğitildi.

| X4 nota çıkarma | M-X4.1 nota F1 | Değerlendirilemeyen nota |
|---|---|---|
| X4 Basic Pitch zinciri (mevcut) | %84,72 | %1,24 |
| X4 SwiftF0 + bölütleyici | %82,08 | %0,24 |
| X4 SwiftF0 + bölütleyici + nota başı (20 parça eğitim) | %96,17 | %0,24 |
| X4 SwiftF0 + bölütleyici + nota başı (çift 47 parça eğitim) | %96,31 | %0,24 |
| X4 nota başı 2. tur temizlik (20 parça eğitim; kuyruk #28) | %97,16 | %0,24 |
| X4 nota başı 2. tur temizlik (çift 47 parça eğitim; kuyruk #28) | %97,16 | %0,24 |
| X4 nota başı 3. tur (27 özellik, ±12; 20 parça eğitim; kuyruk #35 ilk adımı, eski etiket) | %97,21 | %0,29 |
| X4 nota başı 4. tur (20 parça eğitim; kuyruk #43, düzeltilmiş etiket) | %97,91 | %0,33 |
| X4 nota başı 4. tur (çift 47 eğitim, tohum 0; kuyruk #43; **ürüne giren**) | %98,41 | %0,33 |
| X4 nota başı 4. tur (çift 47 eğitim, tohum 1; kuyruk #43) | %98,50 | %0,33 |

4. tur (K-047 a: kesik etiket `ses/etiket_kesik.json`'da kesik bölüme kadar düzeltildi, ölçüt aynı; tekrar eden notalar için
geniş birleştirme ve vibrato gecikmeli bölme; kuyruk #43, `x4-a-nota-basi-tek-tur4.json`, `-cift47-tur4-t0.json`, `-t1.json`):
**çift 47 parçayla eğitilen modelde M-X4.1 %98,41 / %98,50 (iki tohum) ✓**, değ. yok nota %0,33 (3. turda %0,29; +0,04 puan,
iyileşme ondan gelmiyor). Kalan hatalar (tohum 0): perde 9, geç 8, birleşik 8, yok 9 / 2106. Referans nota sayısı etiket
düzeltmesiyle 2097 → 2106. Ürüne önceden belirlenen ilk tohum (t0) girdi (`NotaBasiAgirlik.kt`).
Hedef ≥ %98 tutmadı (2. turdan sonra kalan 0,84 puan; `x4-a-nota-basi-tek-tur2.json`, `-cift47-tur2.json`). RPA (M-X4.2) dev 83 parçada %71,38 → %97,04 (`docs/olcumler/x4-a-dev.json`).

## EK3 X4 (B) nota bilgili parti ayırma (dev tek yarı, 46 parça; kuyruk #24)

Kaynak: `docs/olcumler/x4-b-dev-tek.json`. Ayar dev çift yarıda seçildi. Değerlendirilemeyen parça 0/46, nota %0.

| X4 parti ayırma, SDR artışı (dB) | Hedef | Mevcut NMF + yalın maske | Yeni (nota koşullu NMF + Wiener) | Kâhin IRM |
|---|---|---|---|---|
| X4 eşit düzey (0 dB tutti), ortalama | ≥ 8 | 4,75 | 7,85 (ortanca 8,96) | 12,93 |
| X4 özgün külliyat (öbür partiler −3…−20 dB), ortalama | ≥ 8 | −5,88 | −0,60 (ortanca −0,12) | 8,74 |

Hedef tutmadı: eşit düzeyde ortalama 7,85 dB (ortanca 8,96; 12 parçalık dumanda 9,10 idi). Özgün koşulda kâhin bile 8,74.

**Tur 2 (eşlik hattına tek şablon, 3bbb1f3; kuyruk #34; kaynak `docs/olcumler/x4-b-dev-tek-tur2.json`; değ. yok parça 0/46, nota %0):**

| X4 parti ayırma tur 2, SDR artışı (dB) | Hedef | Tur 1 (#24) | Tur 2 (#34) | Parti bazında tur 2 (S / A / T / B) |
|---|---|---|---|---|
| X4 eşit düzey (tutti), ortalama | ≥ 8 | 7,85 | 8,05 (ortanca 9,14) | 8,91 / 9,80 / 6,50 / 6,75 |
| X4 özgün koşul, ortalama (K-047 b: yeni ölçüt ≥ 0) | ≥ 0 | −0,60 | −0,30 (ortanca −0,12) | 1,23 / 2,92 / −1,07 / −3,63 |

Tutti hedefi (M-X4.3 ≥ 8 dB) ortalamada tuttu, sınırda. Özgün koşulda bozmama ölçütü (K-047 b) henüz tutmuyor; "hedef
baskınsa ayırmayı atla" kuralı geliştiriliyor (x4-b-ozgun).

**Tur 3 (K-047 b, birleşti 9fa11ca; `docs/olcumler/x4-b-dev-cift-tur3.json`, yalnız dev çift yarı 47 parça):** baskınlık
(kayıttaki ayırma payı, partisyondan kurulan eşit düzeyli sentetik karışımın payına göre, dB) ≥ 1,5 ise ayırma atlanır.
Eşit 8,54 → 8,54 (atlanan 0/47); özgün −0,41 → −0,32 (bozulan %48,9 → %6,4, atlanan 42/47); değ. yok 0/47. **Özgün ≥ 0
tutmadı** (kalan: eşit düzeyde de zayıf ayrılan 3 prosedürel Bas). Tur 4 (öngörülen kazanç kuralı) alt ajanda; tek yarı
ölçümü tur 4'ten sonra.

**Tur 4 (birleşti 9c0a7ec; baskın yolda çıkış = 0,6·kayıt + 0,4·ayrılmış, eşik 1,5 dB; dev tek yarı 46 parça, #48,
`docs/olcumler/x4-b-dev-tek-tur4.json`):** eşit 8,05 dB ✓ (ortanca 9,14; atlanan 0), özgün −0,30 → **+0,34 dB ✓** (ortanca
1,96; bozulan %26,1; baskın yol 38/46); değ. yok parça 0/46. Varsayım (DEVIR): K-047 (b) "atlanır" yerine kısmi karışım.

## EK3 X4 (C) parti tanıma (E2 test kümesi, 8 parça, 118 kayıt; bir kez; kuyruk #36)

Kaynak: `docs/olcumler/x4-c-test.json`. Yöntem (5fc2026) dev'de seçildi: Basic Pitch kanıtı zayıf kalan parti, en az 1 özgü
notası bulunduysa ve X4 (B) ayırma payı ≥ 0,12 ise "var". Değerlendirilemedi = "sor" (uygulama kullanıcıya sorar).

| X4 (C) ölçütü | Hedef | Önce (yalnız Basic Pitch) | Sonra (+ ayırma payı) | Değerlendirilemedi önce / sonra |
|---|---|---|---|---|
| M-X4.5 çok partili kaydın tanınması | ≥ %98 | %85,0 (34/40) | %95,0 (38/40) | %7,5 / %0,0 |
| M-X4.6 ikili karışımda iki partinin bulunması | ≥ %95 | %87,5 (28/32) | %93,8 (30/32) | — |
| M-X4.7 tek parti kayıtlarında | ≥ %99 | %98,7 (77/78) | %100,0 (78/78) | %1,3 / %0,0 |
| Tek parti, Bas | ≥ %98 | %96,7 (29/30) | %100,0 (30/30) | — |
| Sahte parti (M-E2.5) | ≤ %1 | %0,0 (0/298) | %0,0 (0/298) | — |

Değerlendirilemedi oranı düştü (iyileşme ondan gelmiyor). Kalan 2 hata: Soprano+Bas ve Tenor+Bas karışımında üst parti
bulunmuyor, kayıt tek Bas sanılıyor (eşleme maliyeti 0,22–0,25). M-X4.5 ve M-X4.6 tutmadı; tur 2 dev'de.

**Tur 2 (birleşti 6170cf0; `docs/olcumler/x4-c-dev-tur2.json`; dev 72 parça, seçim çift / rapor tek yarı):** nota bilgili
tepe belirginliği (partinin öbür partilerle çakışmayan harmoniklerinde tayf tepesi / çevre, ≥ 9 dB ve ≥ 2 nota → "var").
Rapor yarısında çok partili %97,2 → %98,3, ikili %96,5 → %97,9, tek %100,0 → %99,4 (Bas 2 kayıt geriledi, yankı), sahte
%0,1 → %0,2; değ. yok tek %0,0 → %0,0, çok %0,6 → %0,6. Test kümesi bir kez: kuyruk #44.

**Tur 2 test kümesi (bir kez; #44/#47, `docs/olcumler/x4-c-test-tur2.json`):** çok partili %95,0 → %97,5 (39/40; hedef %98 ✗),
ikili %93,8 → %96,9 ✓, tek %100 ✓, sahte %0 ✓; değ. yok (sor) %0 → %0. **Gerçek kayıtlarda (yeniden yüklenen 10 kayıt, ölçüte
katılmaz) tepe kanıtı tek partili kayıtlara olmayan partiler ekliyor: sahte %0 → %69,2 (9/13).** Tur 2 kuralı bu haliyle
ürüne kalamaz; geri alınıp gerçek kayıtla birlikte yeni tur açılıyor.

## EK3 X2.1 teşhis (dev kümesi, 93 parça; kuyruk #5, 03.12.2026; zincir = v4.1.0-deneme.271)

**K-045 (03.12.2026 gece):** X2'de hedef yalnız konuşma, TV ve ani bağırma. Arkada başka şarkıcı / başka parti kapsam dışı;
bu bölümdeki X2 tablolarından o satırlar ve sütunlar çıkarıldı (eski değerler git geçmişinde). Keşif tablolarındaki
"farklı melodi / başka şarkıcı" sütunları yalnız kayıt içindir, ölçüt değildir.

Ölçüm: `KulliyatX2Test` (`scripts/x2_kulliyat.py` senaryoları; yabancı kaynak aynı odada, DRR 6–12 dB düşük, aynı telefon
mikrofonu). Ham sonuç `testdata-ozel/kulliyat/sonuc/dev/x2.json`. Her satırda değerlendirilemeyen oranı yanında.

| X2 ölçütü | Hedef | Önce (deneme.271) | Değerlendirilemeyen |
|---|---|---|---|
| M-X2.1 korist susarken puanlanan yabancı kare, toplam (K-045 öncesi kapsam, farklı melodi dahil; yeni kapsamda sınıf satırlarına bak) | ≤ %1 | %23,6 (n=636 819 kare) | kare %0,1 (senaryoların toplamı; senaryo başına ayrı yazılmamıştı) |
| – konuşma (−10 dB) / TV (−3 dB) | | %15,2 / %17,5 | |
| M-X2.2 konuşma 5 dB, haksız ceza | ≤ %5 | %3,3 | %17,5 |
| M-X2.3 bağırmadan kırmızı | ≤ %1 | %11,2 (n=187) | %8,6 |
| M-X2.4 gürültüde hata yakalama | ≥ %98 | konuşma %98,2; bağırma %99,0 (K-045 öncesi toplam %97,8 melodi dahildi) | hatalı notada %24–34 |

**Kök nedenler (puanlanan yabancı karelerin karar dalı, `HedefliYol`):**

| Kök neden (EK3 X2.1 sınıfı) | Kanıt | Pay |
|---|---|---|
| Ses etkinliği tespiti eksik: "bu ses koristin mi?" kapısı yok | YIN'in tek kapısı RMS 0,008 ve güven 0,75; her periyodik ses aday | bütün yabancı kareler |
| YIN'in yabancı sese kilitlenmesi (YIN_UZAK: hedefte ses yok, YIN'in yabancı perdesi koristin yanlış perdesi sayılıyor) | konuşma %59, TV %62 | en büyük |
| Hedefli aramanın yabancı sesin harmoniğini hedef bantta bulması (HEDEFLI_BULDU) | konuşma %22, TV %23 | ikinci |
| Rastlantısal yakınlık: yabancı perde hedefin ±150 c'unda (YIN_KABUL) | konuşma %19, TV %16 | üçüncü |
| Kısa sesler (< 150 ms dizi) | konuşmada 8157 kısa / 11 uzun dizi; TV 9566 / 43 | konuşma/TV'de baskın |
| Uzun süreli konuşma/TV | uzun dizi az; ama dizilerin toplamı notaların %46–50'sini puanlatıyor | |
| Kulaklık sızıntısı | sentetik kümede yok; saha paketleri (X0) gerekli | ölçülmedi |
| Eşik ayarı | düzey, periyodiklik, tayf eğimi dağılımları korist ve yabancıda örtüşüyor (keşif: 2 parça) | eşik ayarıyla çözülmez |

**YASAKLI farkı:** Y-1 (hedefte ses yoksa ölçmeme) ve Y-2 (öbür partilerin perdesinde YIN'i arka plan sayma) hedefe ya da
notaya bakarak eliyordu. X2.2 kapısı hedef notaya bakmaz: yalnız koristin kendi ses imzasına (tanıma kaydından tını, düzey,
yakınlık) göre "bu kare koristin mi?" diye sorar. Emin değilse kare `guvenilir=false` (DEG_YOK_ARKAPLAN) olur, susmuş
sayılmaz (kırmızıya dönüşmez, R-5), ama hatası gizlenmez: M-X2.4 ve hatalı notada değerlendirilemeyen oranı birlikte izlenir.

## EK3 X2.2 fizibilite (keşif, ölçüt değil; dev, 15–30 parça, 03.12.2026)

Soru: korist karelerinin %99'u kalacak eşikte, korist susarken yabancı karelerin kaçı "koristin" sayılıyor (hedef M-X2.1 ≤ %1)?

| Kare ayırıcı | Konuşma | TV | Farklı melodi | Aynı parti (K-040 kapsam dışı) |
|---|---|---|---|---|
| WeSpeaker CAM++ gömmesi, 0,5 sn / 1 sn pencere | %85 / %78 | %91 / %89 | %94 / %93 | %98 / %97 |
| WeSpeaker ResNet34 gömmesi, 0,5 sn / 1 sn pencere | %62 / %33 | %81 / %60 | %93 / %87 | %97 / %95 |
| Tanıma kaydına göre kare düzeyi (periyodik kareler) | %81 | %97 | %95 | %97 |
| Yüksek bant (2–5 kHz) harmonikliği (uzaklık) | %97 | %96 | %99 | %99 |

Değerlendirilemedi oranı: bu keşifte kapı uygulanmadı; karar kapısı korist karelerinin %1'ini atacak biçimde kuruldu
(korist tarafında %1 değerlendirilemez). Sonuç: hiçbiri tek başına hedefe yaklaşmıyor; en iyisi ResNet34 1 sn (konuşma %33).
Sınır: sentetik yabancı sesler koristle aynı kaynak-süzgeç sentezleyicisinden geliyor; kimlik gömmesi burada gerçekte
olduğundan kötü görünebilir. **K-040:** kişiye özgü ses imzası eklenmez (Y-21); bu tablo yalnız kayıt içindir.
Yeniden üretim (ölçüm = betik): `python3 -I scripts/x2_fizibilite_gomme.py testdata-ozel/kulliyat/dev <model.onnx> 15`
(WeSpeaker modelleri `testdata-ozel/modeller/`, commit edilmez), `scripts/x2_fizibilite_duzey.py ... 30`,
`scripts/x2_fizibilite_uzaklik.py ... 30` (ikisi 03.12'de yeniden koşuldu, aynı sayılar). Düzey ve uzaklık kapı
bileşeni olarak K-040 (2)'de yeniden değerlendirilir.

## EK3 X2.3 perde çıkarıcı karşılaştırması (keşif; dev, 20 parça, 1244 nota, 03.12.2026)

Doğru perde: nota içi (baştan 80 ms, sondan 40 ms atılır), yazılı perde + doğal sapma + kayma. YIN = PitchTracker'ın
numpy eşi (46 ms pencere, güven > 0,75, medyan 5); SwiftF0 0.3.0 (MIT, 135 KB ONNX, 16 ms kare, güven ≥ 0,5).
Yeniden üretim: `python3 -I scripts/x2_perde_karsilastir.py testdata-ozel/kulliyat/dev <swift_f0 paket dizini> 20`
(paket: `pip download --no-deps swift-f0==0.3.0` tekerleğinin açılmış hali).
"Ölçülemeyen kare" değerlendirilemedi oranıdır (RPA'da yanlış sayılır). Uygulama zincirindeki hedefli arama ve oktav
kararı burada yok: bu ham perde izleyici karşılaştırmasıdır, puan değil.

| Perde senaryosu | Yöntem | RPA ±50 c | RPA ±(50 c + vibrato) | Ölçülemeyen kare | Nota ortancası ±50 c | n kare / nota |
|---|---|---|---|---|---|---|
| sahne arkaplan_temiz | SwiftF0 | %83.8 | %86.8 | %8.2 | %91.6 | 54919 / 1244 |
| sahne arkaplan_temiz | YIN | %53.7 | %54.8 | %26.5 | %71.1 | 37828 / 1244 |
| sahne temiz | SwiftF0 | %96.5 | %98.7 | %0.4 | %99.6 | 54919 / 1244 |
| sahne temiz | YIN | %75.9 | %77.0 | %10.0 | %88.1 | 37828 / 1244 |
| sahne x2/bagirma | SwiftF0 | %94.9 | %97.0 | %0.6 | %98.2 | 54919 / 1244 |
| sahne x2/bagirma | YIN | %71.5 | %72.6 | %13.7 | %85.1 | 37828 / 1244 |
| sahne x2/konusma_5 | SwiftF0 | %82.6 | %85.4 | %6.0 | %92.6 | 54919 / 1244 |
| sahne x2/konusma_5 | YIN | %42.3 | %43.2 | %41.9 | %71.9 | 37828 / 1244 |

Sonuç: SwiftF0 her senaryoda önde (temiz %96,5 / YIN %75,9; konuşma 5 dB %82,6 / %42,3; K-045 ile kapsam dışı kalan melodi satırları çıkarıldı) ve
ölçülemeyen kare oranını da düşürüyor. M-X2.7 (gürültülü vokalde ≥ %97) henüz tutmuyor. Karar: SwiftF0 çekirdeğe saf
Kotlin olarak alınır (Android ve web aynı kod, ONNX Runtime gerekmez), sonra zincirde KulliyatPuanTest/KulliyatX2Test
ile önce/sonra ölçülür.

**Saf Kotlin SwiftF0 (K-041, 03.12.2026; zincire bağlı değil):** `core/commonMain` `SwiftF0.kt`. Altın test
(`SwiftF0AltinTest`, ONNX Runtime ile, 16 sentetik giriş, 4313 kare / 3790 sesli): en büyük |Δperde| 0,244 cent, |Δgüven|
0,0049 (ölçüt ±1 cent / ±0,01), sesli kararı farklı kare 0. 10 sn ses: JVM 583 ms (RTF 0,058), Node.js 2016 ms (RTF 0,20);
akış (256 ms blok) JVM 1327 ms. Akış gecikmesi 176 ms + blok. Android süresi/belleği zincire bağlanınca ölçülecek (M-X2.8).

## EK3 X2 önce/sonra: YIN ve SwiftF0 (KulliyatX2Test dev, 93 parça; kuyruk #6 / #7, ff9ca93, 03.12.2026)

Kör perde kaynağı dışında zincir aynı (kapı yok). Her satırda değerlendirilemeyen oranı; iyileşme o oranı yükselterek gelmiyor
(SwiftF0'da her senaryoda düşüyor).

| Ölçüt (hedef) | YIN | SwiftF0 | Değerlendirilemeyen YIN / SwiftF0 |
|---|---|---|---|
| M-X2.1 korist susarken puanlanan yabancı kare, toplam (K-045 öncesi kapsam, farklı melodi dahil) | %23,6 | %35,9 | %0,0 / %0,0 (n 636 819) |
| M-X2.1 alt sınıf konuşma | %15,2 | %33,8 | sınıf içinde aynı |
| M-X2.1 alt sınıf TV | %17,5 | %23,4 | sınıf içinde aynı |
| M-X2.2 yanında konuşma 5 dB, haksız ceza | %3,3 | %1,8 | %17,5 / %3,6 |
| M-X2.3 bağırmadan kırmızı nota (≤ %1) | %11,2 | %5,5 | %8,6 / %5,0 |
| M-X2.4 hata yakalama, gürültülü (≥ %98; K-045 öncesi toplam, melodi dahil) | %97,8 | %99,5 | konuşma %34,1 / %23,5; bağırma %24,0 / %20,5 |
| Temiz kümede haksız ceza (bilgi) | %0,5–0,7 | %0,03 | %3,8 / %0,2 |
| Ölçüm süresi | 22,8 dk | 90,4 dk | — |

Sonuç: SwiftF0 korist söylerken her ölçütte önde (M-X2.4 hedefi ilk kez tuttu), ama korist susarken yabancı sesi daha iyi
izlediği için M-X2.1 kötüleşti (%23,6 → %35,9). Varsayılan perde kaynağı değişmedi; SwiftF0 ancak kapı ya da ayırma ile
birlikte M-X2.1'i düşürürse varsayılan olur. Puan (KulliyatPuanTest, #8) sürüyor.

## EK3 X2 önce/sonra: puan (KulliyatPuanTest dev, 93 parça; kuyruk #2 YIN / #9 SwiftF0, 03.12.2026)

| Puan ölçütü | YIN | SwiftF0 | n YIN / SwiftF0 |
|---|---|---|---|
| Temiz kayıt, haksız ceza | %0,57 | %0,03 | 3175 / 3294 |
| Temiz kayıt, değerlendirilemeyen | %3,85 | %0,24 | 3302 / 3302 |
| Arkada öbür partiler, haksız ceza | %3,30 | %1,80 | 2996 / 3164 |
| Arkada öbür partiler, değerlendirilemeyen | %9,27 | %4,18 | 3302 / 3302 |
| Hata yakalama (sapma ≥ 80 c) | %100 | %100 | 438 / 441 |
| Oktav hatası yakalama | %94,5 | %100 | 110 / 117 |
| Arkada öbür partiler, oktav yakalama | %91,3 | %100 | 103 / 112 |
| Hatalı notada değerlendirilemeyen | %22,4 | %20,4 | 1077 / 1077 |
| Arkada öbür partiler, hatalı notada değerlendirilemeyen | %27,5 | %22,3 | 1077 / 1077 |
| En kötü parti haksız ceza | %0,94 (Tenor) | %0,11 (Alto) | 426 / 927 |
| Ölçüm süresi | 6,5 dk | 30,3 dk | — |

Sonuç: korist söylerken SwiftF0 puanda her ölçütte önde ve değerlendirilemeyen oranı her satırda düşük (iyileşme o orandan
gelmiyor). Tek engel M-X2.1 (korist susarken yabancı ses %23,6 → %35,9; yukarıdaki tablo). SwiftF0 bir kare kapısıyla
birlikte M-X2.1'i en az YIN düzeyine indirirse varsayılan olur.

## EK3 X2 kare kapısı keşfi (K-040 madde 2; keşif, ölçüt değil; dev, 15 parça, 03.12.2026)

Hedef notaya bakmayan öznitelikler birlikte: SwiftF0 güveni, kesintisiz perde dizisi (16 ms kare), düzey (dBFS, 32 ms),
alçak/yüksek bant harmonikliği. Korist susarken (sus_*) yabancı sesli karelerden kapıdan geçen pay; korist (temiz) kalan
≥ %95 koşuluyla en iyi eşik takımları. n: korist 46 145, konuşma 29 904, TV 19 705, farklı melodi 41 952 sesli kare.
Yeniden üretim: `python3 -I scripts/x2_kapi_kesif2.py testdata-ozel/kulliyat/dev <swift_f0 paket dizini> 15`

| Eşik takımı | Korist kalan | Konuşma geçen | TV geçen | Farklı melodi geçen |
|---|---|---|---|---|
| güven 0,5, dizi ≥ 7, düzey ≥ −30 dBFS | %95,2 | %26,6 | %63,1 | %54,6 |
| güven 0,5, dizi ≥ 19, düzey ≥ −32 dBFS | %95,8 | %19,7 | %25,1 | %65,7 |
| güven 0,5, dizi ≥ 13, düzey ≥ −32 dBFS | %96,8 | %29,8 | %44,2 | %68,3 |
| güven 0,5, dizi ≥ 19, düzey ≥ −35 dBFS | %96,8 | %29,8 | %27,4 | %80,4 |

Sonuç: kare düzeyinde hedefe bakmayan kapı, koristin %95'ini korurken yabancı seslerin en az %55'ini geçiriyor (en kötü
sınıf); M-X2.1 ≤ %1 için yetmez. Yüksek bant harmonikliği 15 parçada ayırmadı (korist %10'luk dilimi 0,27). Düzey mutlak
dBFS'tir (telefona ve kazanca bağlı); ürüne bu biçimde girmez. Sıradaki: yöntem 3 (nota bilgili ayırma), sonra gerekirse
gerekçeli ENGEL (K-040 madde 4).

## EK3 X2 ses türü sınıflandırıcısı fizibilitesi (K-043; keşif, ölçüt değil)

Hazır AudioSet sınıflandırıcıları ONNX'e çevrildi, log-mel ön işlemesi numpy ile yazıldı (özgün TF / torch çıktısıyla en büyük
fark: YAMNet puanı 1,0e-5, EfficientAT logiti 2e-5). Dev, 15 parça; pencere 1 sn (YAMNet 0,975 sn, adım 0,48 sn; EfficientAT
adım 0,5 sn). Korist eşiği: temiz pencerelerin %95'i kalır. Hedef notaya bakılmaz (Y-1). n (pencere, YAMNet / EfficientAT):
korist 1693 / 1627, konuşma 1458 / 1391, TV 1735 / 1652, başka şarkıcı 1729 / 1650; melodi_5 ve konusma_5 korist 1693 / 1627.
Yeniden üretim: `python3 -I scripts/x2_siniflandirici_fizibilite.py testdata-ozel/kulliyat/dev <model dizini> <swift_f0 paket> 15`

| Aday ve özellik | Lisans (kod / ağırlık) | ONNX | Süre / ses sn (1 çekirdek) | Katmanlar |
|---|---|---|---|---|
| aday YAMNet | Apache-2.0 / Apache-2.0 | 14,9 MB | 8,0 ms | 27 Conv (BN katlı, derinlemesine), ReLU, ortalama havuz, Dense |
| aday EfficientAT mn04_as | MIT / MIT (GitHub sürümü) | 4,0 MB | 7,0 ms | MobileNetV3: Conv, HardSwish, ReLU, SE (Gemm, Sigmoid), Dense |
| aday EfficientAT mn01_as | MIT / MIT | 0,6 MB | 6,1 ms | mn04 ile aynı, dar |
| aday EfficientAT mn10_as | MIT / MIT | 19,5 MB | ölçülmedi | 1 sn pencerede bozuk (özgün torch'ta da en büyük logit 104); dışarıda |

| Aday ve kural (pencere) | Korist kalan | Konuşma geçen | TV geçen | Başka şarkıcı geçen | melodi_5 korist kalan | konusma_5 korist kalan |
|---|---|---|---|---|---|---|
| YAMNet şarkı − konuşma (eğitimsiz) | %95,0 | %71,7 | %85,0 | %83,9 | %98,5 | %98,8 |
| mn04 şarkı − konuşma (eğitimsiz) | %95,0 | %56,1 | %71,1 | %86,0 | %97,8 | %89,7 |
| mn01 konuşma yok (eğitimsiz) | %95,0 | %57,8 | %70,6 | %88,6 | %96,1 | %89,5 |
| YAMNet lojistik, bütün logitler (3 kat ÇD) | %88,7 | %6,8 | %25,6 | %57,6 | %85,6 | %58,8 |
| mn04 lojistik, bütün logitler (3 kat ÇD) | %83,8 | %0,1 | %0,2 | %5,0 | %54,9 | %21,3 |

| Birleşim (SwiftF0 sesli karesi) | Korist kalan | Konuşma geçen | TV geçen | Başka şarkıcı geçen | melodi_5 korist kalan | konusma_5 korist kalan |
|---|---|---|---|---|---|---|
| mn04 lojistik + güven 0,5 | %95,0 | %0,4 | %0,9 | %19,9 | %80,6 | %47,0 |
| mn04 lojistik + güven 0,5, dizi ≥ 13 | %95,1 | %0,8 | %1,0 | %26,0 | %71,3 | %47,6 |
| mn01 lojistik + güven 0,5 | %95,0 | %4,1 | %2,6 | %42,7 | %87,1 | %61,9 |
| YAMNet lojistik + güven 0,5, dizi ≥ 19 | %95,3 | %24,2 | %25,6 | %82,3 | %74,6 | %71,7 |

Kare n: korist 46 145, konuşma 29 904, TV 19 705, başka şarkıcı 41 952, melodi_5 44 288, konusma_5 43 140. Birleşimde
sınıflandırıcı eşiği, çapraz doğrulama puanlarının korist %5 diliminden seçildi (eşik seçimi örneklem içi; kapı keşfiyle aynı).

Sonuç: hazır sınıf olasılıkları tek başına ayırmıyor (eğitimsiz kurallarda en iyi sınıf bile %56 geçiyor; sentetik korist
çoğunlukla "Music" diye etiketleniyor). Ayırma, bu külliyatta eğitilen lojistik katmandan geliyor: mn04 ile konuşma ve TV
%1'in altına iniyor, ama başka şarkıcı %20–26 kalıyor ve korist söylerken yabancı varsa korist karesinin yarısı atılıyor
(konusma_5 %47 kalır: "değerlendirilemedi" oranı yükselir). Lojistik katman sentezleyicinin konuşmasına ve odasına göre
öğrendi; gerçek sese genellemesi ölçülmedi. Lojistik eşiği çapraz doğrulamada korist %95'i tutmuyor (%84–89).

## İş dağılımı

- Ana oturum: A1/A2 (faktöriyel deney, puanlama), ölçüm kuyruğu çalıştırıcısı, birleştirmeler, sürüm.
- Alt ajanlar (en fazla 3, worktree): E1 güvenli içe aktarma; E2 tek parti algılama; §4 doğruluk/OMR belleği.

## Aktif iş

- Devir (03.12.2026 21:30): yeni oturum `docs/hafiza/DEVIR.md`'den başlar. Sıra X0 → X1 → X2 → X3 → X4 → E4 (K-038, K-040).
- Son önizleme v4.1.0-deneme.273 (X0 + X1). Sıradaki önizleme: E4 + X3 + X1 eser silme düzeltmesi (a857897), CI yeşil olunca.
- Kuyruk: #11–#14 X2 mn04 kapısı, dışarıda tutulan değerlendirme (dev tek sıralı 46 parça; lojistik katman çift sıralı 47
  parçayla eğitildi, `testdata-ozel/x2kapi/`). #11/#12 kapısız SwiftF0, #13/#14 kapılı. Çalışan alt ajan yok.
- G7 A3–A5 sentetik külliyat önce/sonra (KulliyatTempoTest dev, 93 parça; #2 önce / #10 sonra 8d3386f; değerlendirilemeyen
  %0, hizalama güveni kapsamı %100 her ikisinde): tek kaçırma %18,5 → %18,3, tutti kaçırma %19,7 → %19,5, tek medyan
  13,0 → 13,0 ms, tek p95 619,1 → 622,3 ms, yol örtüşmesi %99,6 → %99,6. Etki yok denecek kadar küçük; A3–A5 gerçek
  kayıtları hedefliyor, DoD A3–A5 satırları ancak `testdata-ozel/ses` geri gelince GercekPuanTest ile ölçülür.

## OMR belleği önce/sonra (G7 §4.4, K-035; JVM, 24 sayfa, fp32)

- Yığın tepesi: önce (v3.0) 1594 MB → sonra 149 MB (çöp toplama sonrası 19 MB).
- RSS artışı tepesi: önce 2366 MB → sonra 544 MB; hedef ≤ 300 MB, gerekçeli ENGEL olarak kabul (K-038).
- Nota okuma doğruluğu farkı (8 eser): 0 nota (hedef 0).

Kalan 544 MB: modeller ~141 MB, JVM yığını 70–135 MB, kodlayıcı ara tensörleri ~250 MB (sabit 256 × 1280 girdi).
Süreler makine yüklüyken alındı (geçersiz). Android PSS kesin değeri CI emülatör işinde (`OmrBellekTest`).

## Ölçüm kuyruğu (GOREV-7 EK1 §5)

Ağır işler (tam ölçüm, faktöriyel deney, test kümesi, emülatör, performans) yalnız kuyruktan çalışır. Alt ajan ekler:
`python3 scripts/olcum_kuyrugu.py ekle --ad "..." --tur faktoriyel --komut "..." --dizin .`; ana oturum tek
çalıştırıcıyı açar: `python3 scripts/olcum_kuyrugu.py calistir`. `scripts/tam_olcum.sh` kuyruk dışından çağrılınca
kendini kuyruğa ekler. Aşağıdaki blok çalıştırıcı her iş başlayıp bittiğinde yenilenir; elle düzenleme.

<!-- KUYRUK-BAS -->
_`python3 scripts/olcum_kuyrugu.py durum --progress` ile güncellenir; son güncelleme 2026-12-08 06:38._

Bekleyen 0, çalışan 0.

- #105 K-076 v3 taban: dev bayraklı TAM KÂHİN (28402a3) (faktoriyel, ekleyen v5-kulliyat3): bitti, 5.4 dk; bütçe 60.0 dk
- #106 K-076 v3 taban: dev-ek eğitim bayraksız ürün (28402a3) (faktoriyel, ekleyen v5-kulliyat3): bitti, 4.8 dk; bütçe 60.0 dk
- #107 K-076 v3 C3 (tutuş 0,2 + kural 1 pay 1,0): dev eğitim bayraklı (28402a3) (faktoriyel, ekleyen v5-kulliyat3): iptal; bütçe 60.0 dk
- #108 v4.2 §5.1 porte çizici karşılaştırması (OSMD 3.0.0 / Verovio 6.4.1; 5 tekrar, 1× ve 4× CPU) (performans, ekleyen nota-uyumu): bitti, 4.2 dk; bütçe 20.0 dk
- #109 v4.2 §5.1 porte ölçümü (dilim 4/8/16, CPU 1×/4×, 672 ölçü) (performans, ekleyen nota-uyumu): bitti, 6.1 dk; bütçe 30.0 dk; süre ve bellek geçersiz
- #110 v4.2 §5.1 porte ölçümü TEKRAR (#109 yükte geçersizdi; iş dalı f515926, makine boş) (performans, ekleyen nota-uyumu): bitti, 3.4 dk; bütçe 30.0 dk
- #111 tam ölçüm (tam_olcum, ekleyen nota-uyumu): bitti, 5.0 dk; bütçe 30 dk
- #112 v5 tam ölçüm: Kontrol TEST kümesi (bir kez; ürün ayarı A1E+A2E, f45bf51) (test_kumesi, ekleyen nota-uyumu): bitti, 2.1 sn; bütçe 60.0 dk
- #113 Kontrol külliyatı v3 yeniden üretimi (kapsayıcı yenilendi; --surum 3, aynı tohumlar) (diger, ekleyen nota-uyumu): bitti, 9.6 dk; bütçe 120.0 dk
- #114 v5 tam ölçüm: Kontrol TEST kümesi (bir kez; ürün ayarı A1E+A2E, f45bf51; #112 atlanmıştı) (test_kumesi, ekleyen nota-uyumu): bitti, 4.2 dk; bütçe 60.0 dk

Biten işlerin süreleri (tür başına son koşu):

- diger: #113 Kontrol külliyatı v3 yeniden üretimi (kapsayıcı yenilendi; --surum 3, aynı tohumlar), 9.6 dk (bütçe 120.0 dk)
- faktoriyel: #106 K-076 v3 taban: dev-ek eğitim bayraksız ürün (28402a3), 4.8 dk (bütçe 60.0 dk)
- tam_olcum: #111 tam ölçüm, 5.0 dk (bütçe 30 dk)
- test_kumesi: #114 v5 tam ölçüm: Kontrol TEST kümesi (bir kez; ürün ayarı A1E+A2E, f45bf51; #112 atlanmıştı), 4.2 dk (bütçe 60.0 dk)
- performans: #110 v4.2 §5.1 porte ölçümü TEKRAR (#109 yükte geçersizdi; iş dalı f515926, makine boş), 3.4 dk (bütçe 30.0 dk)

Bütçe aşımları:

- #73 tam ölçüm YEREL=0 (bb52834 yerel yeniden hizalama kapalı; karşılaştırma #70; 1e65e30) (tam_olcum): 57.4 dk, bütçe 45.0 dk. En uzun aşamalar: Sentetik testler (çekirdek JVM ve JS) 53.0 dk, TempoGercekTest 1.2 dk, GercekSesTest 1.2 dk
<!-- KUYRUK-SON -->

## Oturum başlangıcı (her yeni oturumda)

1. Skill'ler: `SessionStart` hook'u `scripts/skills_kur.sh`'i çalıştırır (`.claude/settings.json`). Hook çalışmadıysa elle çalıştır. Skill'ler `.claude/skills/` altındadır (git dışı); Skill aracında görünmüyorsa `SKILL.md`'yi Read ile okuyup uygula.
2. Gerçek test dosyaları: `testdata-ozel/` (git dışı, **asla commit edilmez**). Bulut oturumu yeniden başlarsa bu klasör boş olur; Ekrem'in yüklediği PDF'ler `/root/.claude/uploads/<oturum>/` altındadır, `testdata-ozel/<ad>.pdf` olarak kopyala (dosya adındaki `xxxxxxxx-` önekini at). Doğru notalar `testdata-ozel/dogru/*.txt` (kaybolursa `docs/GERCEK-TEST-SONUCLARI.md`'deki kapsamla yeniden yazılmalı).
2b. Gerçek ses kayıtları (Ek görev 3): `testdata-ozel/ses/` (git dışı). Oturum yeniden başlarsa `/root/.claude/uploads/31fa8276-c72a-5873-aaf7-767fae8e3ac6/` altındaki `*.wav, *.m4a, *.mp3` dosyalarını, adlarındaki `xxxxxxxx-` önekini atarak oraya kopyala. Orada da yoksa Ekrem'den yeniden yüklemesini iste. Doğrulama: `testdata-ozel/ses/manifest.json` SHA-256 (`python3 scripts/ses_envanteri.py` yeniden üretir; karşılaştırma için önce eskisini sakla).
3. Ölçüm: `python3 scripts/gercek_olcum.py --etiket "<ne değişti>" [--eser a,b]` → `docs/GERCEK-TEST-SONUCLARI.md`.
4. Yerel derleme: Android SDK `/opt/android-sdk` (yoksa `docs/hafiza/KARARLAR.md` K-003), `local.properties` içinde `sdk.dir`. Kotlin/JS için `-PyerelNode`.

## Açık sorunlar / ENGEL

- Görev 6'dan devreden ENGEL'ler (T1, T2, T7, T9) bu görevin A1–A5 maddeleridir (yukarıdaki tablo).
- **X2 (K-045) ENGEL'i K-047 ile kaldırıldı (04.12 gündüz; yöntem 4–5 deneniyor). Gece yazılan gerekçe:** üç yöntem dışarıda tutulan dev tek yarıda ölçüldü, hiçbiri ölçütlerin
  hepsini tutmadı. Yöntem 1 (SwiftF0 + kapı 4,009, #17/#18): korist kalan konuşma %89,60, TV %84,10; M-X2.3 %5,88.
  Yöntem 2 (YIN, #25): kapısız tavan konuşma %74,29, TV %70,52 (kapı yalnız düşürür). Yöntem 3 (sesli 0,3 + kapı 3,795,
  #29/#30): TV %89,91, M-X2.3 %5,88. M-X2.1 (konuşma, TV, bağırma) her SwiftF0+kapı koşusunda %0,00. Kök neden (#27):
  bağırma koristle üst üste bindiğinde SwiftF0 bağırmanın perdesini izliyor, kapı bu pencereleri eğitimde görmediği için
  geçiriyor. Sıradaki yöntem önerisi (önceden kayıtlı değil): korist + yabancı üst üste binen pencereleri kapı eğitiminde
  "yabancı" etiketlemek. Varsayılan YIN, kapı kapalı (ürün davranışı değişmedi).
- GitHub Actions artifact'ları bu oturumdan indirilemiyor (ağ politikası); CI çıktıları günlükten okunuyor.

## EKREM'İN KARARI GEREKİYOR

- (şu an yok) T11 kararı verildi (02.12.2026): şarkı sözü okuma deneysel kalır, uygulamaya bağlanmaz; doğruluk ≥ %95 olursa yeniden değerlendirilir.

## EKREM'İN YAPMASI GEREKENLER

1. Pages: kod tarafında ayar gerekmiyor (son yayın başarılı). Sayfa yine açılmazsa: Settings → Pages → Build and deployment → Source: "GitHub Actions" seçili olmalı.
2. Gerçek cihaz testleri: `docs/CIHAZ-KONTROL.md` D1–D9 (20 dakikalık plan §G'de hazırlanacak).
3. ~~`main` dalını koru~~ Yapıldı (01.12.2026): "main koruması" kural seti etkin; silme ve zorla itme yasak, `uyum` ve `build` kontrolleri ve PR zorunlu (GitHub API ile doğrulandı).
4. **20 dakikalık cihaz testi:** `docs/CIHAZ-TESTI-20DK.md` (S25+, Tab S10+, iki cihazlı hoparlör, Mac Safari ve iOS Simülatörü). Doldurup bana gönder.
5. **Uzaktan gerçek cihaz (isteğe bağlı; yapmazsan iş durmaz):**
   - Firebase Test Lab: console.firebase.google.com → Google hesabınla gir → **Proje ekle** (ad: nota-uyumu, Analytics'i kapat) → soldan **Test Lab** → **İlk testini çalıştır** → **Robo** → sürüm sayfasındaki APK'yı yükle → cihaz olarak bir Samsung seç → **Başlat**. Ücretsiz Spark planı kredi kartı istemez; günlük sınırlı sayıda gerçek cihaz testi verir. Sonuç sayfasının bağlantısını bana gönder.
   - BrowserStack açık kaynak programı: browserstack.com/open-source → **Apply** → GitHub hesabınla başvur, depo adresini yaz (github.com/iwillcodesomething/nota-uyumu). Onaylanırsa gerçek iPhone'da web oynatıcıyı deneyebiliriz.
6. **Kızılcıklar için arka plansız tek parti kaydı (isteğe bağlı, DoD 3 için):** her partiden birinin kulaklıkla, yalnız kendi partisini söylediği kayıt (telefonla, sessiz oda). Gönderirsen DoD 3'ü onlarla ölçerim.

## Tamamlandı (kapanan görevler, özet)

Kapanan görevlerin tabloları git geçmişinde; özetler `docs/olcumler/gorev-ozetleri.json`'dan üretilir.

<!-- ESKI-BAS -->
- **Koro v1 (PR #4, #5; v2.2.38):** Koro Paketi, Eser Hazırla, düzeltme ekranı, KMP çekirdek, web oynatıcı.
- **Görev 2 + Ek görev 1–2 (PR #6; v2.3.100):** piyanolu partisyonlar (koro doğruluğu ≥ %97,7, piyano karışması 0), tempo haritası, perde bozulmadan yavaşlatma, tasarım, `.notauyumu` uzantısı, hoparlörle puanlama (K-017).
- **Ek görev 3 (PR #7; v2.3.124):** kayıt tanıma ve özeti, ayrı parti kayıtları, gerçek kayıtla ölçümler (`docs/GERCEK-TEST-SONUCLARI.md`).
- **Görev 3 + EK (PR #8; v2.4.211):** 12 DoD maddesinden 4'ü ✓ (form işaretleri, ölçü yolu, sınır gösterimi, hizalama güveni); kalanlar Görev 4–5'e devredildi. Son tablo: `git show 54cde5d:PROGRESS.md` (Görev 3 ölçüm tablosu).
- **Görev 4 (PR #9; v2.5.222):** ±25 cent, birim düzeyinde merkez perde, Eşliksiz söyle (K-024), kayıttaki tempo %100, web KVKK onayı. Bisiklet haksız ceza %0; Kızılcıklar ENGEL (arka plan). Son tablo: `git show 54cde5d:PROGRESS.md`.
- **Görev 5 (PR #10; v2.6.246):** 16 maddeden 11'i ✓ (T3–T6, T8, T10, T12–T16), 5 ENGEL: T1 (haksız ceza Soprano %27,6 → %7,5, Bas %23,4 → %9,4), T2 (%98,8), T7 (93 → 20 sıçrama), T9 (kısmen), T11 (%88,1). Geçmiş temizlendi (T16). Son tablo: `git show 54cde5d:PROGRESS.md`.
- **Görev 6 (PR #11; v3.0.259):** D1–D6 ✓ (korist modu, parti hatırlama, 2 dokunuşta ilk ses, güncelleme, dayanıklılık, performans); 4 ENGEL: T1 (Bas %7,8), T2 (%98,8), T7 (5 hizalama sıçraması), T9 (tutti %95 226,9 ms). Son tablo: `git show 67d861e:PROGRESS.md`.
<!-- ESKI-SON -->
