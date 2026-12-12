# Durum analizi: koroyla denenebilir sürüme ne kaldı

> Güncel durum (K-106…K-111 sonrası) `docs/DURUM.md`. Aşağısı görevin başındaki (12.12 sabah) analizdir.

Tarih: 12.12.2026, İstanbul. Dayanak: depo (dal `k106-v7-gunluk-calisma`, 421362c2), açık PR'lar #15 ve #16, son CI
koşuları (#476 main, #481 PR #15, #491–#495 PR #16 zinciri), `CLAUDE.md`, `docs/hafiza/DEVIR.md`, `KARARLAR.md`
(K-089…K-106), `docs/YOL-HARITASI.md`, `docs/SONRAKI-ADIMLAR.md`, `docs/CIHAZ-TESTI-20DK.md`, `docs/PERFORMANS.md`,
`docs/KORISTLER-ICIN.md`, kaynak kod. Bu belge sonraki işin planıdır; her satır doğrulanmış duruma göre yazıldı,
doğrulanmayan yerde "doğrulanmadı" yazar.

Görev metnindeki yollarla depo arasındaki farklar: `docs/DURUM.md` yok (durum `PROGRESS.md` ve `docs/hafiza/DEVIR.md`'de);
`docs/KARARLAR.md` eski kopya, güncel kararlar `docs/hafiza/KARARLAR.md`; `docs/yol-haritasi/` altında V1–V10 belgeleri
yok, yol haritası tek dosya `docs/YOL-HARITASI.md` ve sürüm görev belgeleri `docs/gorevler/` (v5 Kontrol, v7 Pedagoji;
v6, v8–v10 için ayrı belge yok). Devir notu `docs/hafiza/DEVIR.md`.

## 1. Dallar, PR'lar ve CI

- `main` = fb792815 (08.12, PR #14), son imzalı sürüm **v5.476**. CI #476 yeşil.
- Zincir `main` üstünde doğrusal, 35 commit, tek birleştirme commit'i (bb48eedd, k101 → k100). `main` zincirin atası;
  çakışma beklenmiyor.
  - **PR #15** (taslak, `k089-zaman-kaymasi` → `main`): K-089 + canlı perde noktası düzeltmesi + PROGRESS notu, 3 commit
    (uç 6c7e784e). CI #481, emülatör #89 ve sentetik ölçüm #25 yeşil.
  - **PR'sız ara parça:** K-090…K-103 (canlı gecikme kestirimi, v7 P1–P3 çalışma planı, tempo basamağı, zor yer türü,
    v6 nota okuma ölçümleri K-094…K-102, K-103 belge). Uç `k103-v7-giris-uzun`. Bu aralık için açık PR yok.
  - **PR #16** (taslak, `k106-v7-gunluk-calisma` → `k103-v7-giris-uzun`): K-104 atlama ipucu, K-105 "Önce dinle",
    K-106 "Bugünün çalışması". Ara APK'lar v5.0.0-deneme.491, .492, .493 (push koşuları yeşil).
- **Kırık:** PR #16'nın pull_request koşuları (#494, #495) yalnız `[iphone] medya-oturumu.spec.ts:41` yüzünden kırmızı
  (354 test geçti). Aynı commit'lerin ccr-* push koşuları yeşil. Kök neden incelemesi §5'te; düzeltme bu analizden sonraki
  ilk iş.
- Uzak dallar: birleşmiş ~24 eski dal duruyor (oturum vekili dal silmeyi reddediyor; DEVIR "Ekrem'den beklenen").

## 2. Ne çalışıyor (CI ya da birim testiyle doğrulanmış)

- Söyle → sonuç zinciri: canlı YIN gösterge, Söyle sonrası SwiftF0 + mn04 kapı + Basic Pitch oktav kararı + `Scorer`
  (Android ve web aynı çekirdek). K-089 ile kayıt gecikmesi ve kısa nota zinciri kaynaklı haksız kırmızı benzetimde
  %4–41 → %0 (kare düzeyi benzetim, `InsanZamanlamaTest`; gerçek kayıtla ölçülmedi).
- Kontrol sekmesi (v5): kayıt yükleme, nota/referansa göre hata listesi, A/B dinleme, "Bu bölümü çalış". Kapsam notu
  (`kontrol_kapsam_notu`) kayıt seçmeden önce görünüyor; Android ve web aynı metin. Test: `KontrolKapsamTest`.
- Arka planda çalışma: `DinleServisi` (Media3, mediaPlayback), `KayitServisi` (microphone), WorkManager ön plan işi.
  Testler: `ArkaPlanTest`, `ArkaPlanSenaryoTest`, emülatörde `ArkaPlanCihazTest` (ekran kapalı, doze, kilitli kayıt,
  öldürülünce sürme). Kaydırıp kapatma davranışı kodda var (konum saklanıyor, kayıt parçaları korunuyor), testi yok.
- PDF'ten nota okuma (homr, telefonda ONNX) hazırlayıcı akışında: PDF/foto seçme → arka plan işi → düzeltme →
  paylaşma. Bozuk/şifreli PDF için `pdf_sifreli`, içe aktarmada ret kodu başına ayrı ileti (`strings_ice.xml`).
- v7 pedagoji P1–P6: zor yer ipucu (pes/tiz/sessiz/atlama), oturumlar arası çalışma planı, tempo basamağı, "Önce dinle",
  "Bugünün çalışması". Robolectric + Playwright testleri var.
- Çökme yakalayıcı (`SorunRaporu`, sonraki açılışta bir kez sorar), bellek iletileri (`bellek_azaldi_*`), 24 sayfa OMR
  bellek testi (`OmrBellekTest`).
- Erişilebilirlik denetimleri: Android ekran görüntüsü testinde 48 dp altı tıklanabilir öğe testi düşürür; kontrast
  `scripts/kontrast.py` CI'da; web'de axe (WCAG 2.2 AA, açık ve koyu tema), 44 px hedef, klavye testleri.
  Metin kuralları `MetinKurallariTest` ve web `metinler.spec.ts`.
- İmzalama: `KEYSTORE_BASE64` gizli değişkeni varsa CI imzalı sürüm üretiyor (main ve `v*` etiketlerinde sürüm,
  ccr-* dallarında ön sürüm).

## 3. Ne yarım

- **Puanlama kabul ölçümü (Bitti A):** Görevdeki ölçüt (±25 c içindeki, vibratolu ve insanca zamanlanmış doğru nota
  %95+ doğru; yarım ses ve üstü yanlış %90+ yakalanır) tek bir CI ölçümü olarak yok. Var olanlar parça parça:
  `InsanZamanlamaTest` (kare düzeyi, ölçer yok, yalnız tablo basar, ölçüt yok), `sentetik-olcum.yml` (X5, X3C, E2
  duman külliyatı; yalnız `core/src` değişince PR'da, eşik denetimi yok), `GercekOlcumTest` vb. (testdata-ozel ister,
  CI'da yok). Ses düzeyinde (dalga biçimi → ürün zinciri) sentetik bir kabul seti yok; Bas düşük frekansı, nefes, uzun
  notada düşme ayrı senaryo olarak ölçülmüyor.
- **İlk açılış tanıtımı (Bitti B):** Çok adımlı, atlanabilir bir tanıtım yok. Var olan: "Partin ne?" sorusu (atlanamaz)
  ve yalnız örnek eser varken görünen 2 adımlı "Eserini aç" kartı (Android `IlkAcilisRehberi`, web `rehber()`).
- **İzinler (Bitti B):** Mikrofon ve bildirim izni kullanım anında birlikte isteniyor; sistem penceresinden önce neden
  istendiğini söyleyen açıklama yok. Kalıcı retten sonra metin Ayarlar yolunu yazıyor ama Ayarlar'ı açan düğme yok.
  Bildirim reddi sessiz (iş bildirimi yalnız atlanıyor; kullanıcıya bir şey söylenmiyor).
- **Sağlamlık iletileri (Bitti C):** Nota içermeyen (boş, metin) PDF için ayrı ileti yok (genel "Nota okunamadı").
  Kontrol'de bütün kayıt sessizse ayrı ileti yok (yalnız 2 sn'den kısa kayıt iletisi ve nota başına gri). Söyle'deki
  `mikrofon_az_duydu` iletisinin testi yok.
- **Bellek/pil (Bitti C):** OMR işlem belleği JVM'de 544 MB, hedef 300 MB ("tutmadı", `docs/PERFORMANS.md`); Android
  emülatör ve S25+ sayıları yazılmamış. Pil ölçümü hiç yok (M-E4.6: 30 dk arka plan Dinle'de ≤ %4 tanımlı, ölçülmedi).
  30 dakikalık oturum testi yok (`PerformansTest` 27 dk'lık eserde Dinle ve bellek ölçüyor, Söyle değil).
- **Erişilebilirlik (Bitti D):** Android'de 49 `Icon(` çağrısından 28'i açıklamasız (çoğu süs, ama tek tek
  doğrulanmadı); Espresso erişilebilirlik denetimi yok.
- **Dağıtım belgeleri (Bitti E):** `app/src/main/assets/yenilikler.txt` (sürüm notu) v5'te kalmış, v6/v7 yok.
  `docs/KORISTLER-ICIN.md` 02.12 tarihli; Kontrol sekmesinden hiç söz etmiyor. Sürüm adı CI'da hâlâ `v5.N`.
- **Yol haritası belgesi:** `docs/YOL-HARITASI.md` v4 dönemi sırasını anlatıyor; v6/v7'de yapılanlar ve "koroyla
  denenebilir sürüm" hedefi yazılı değil. `CLAUDE.md` "Etkin görev" bölümü de eski (K-082 / v4.1).

## 4. Ne test edilmemiş

- Gerçek kayıt ölçümleri (testdata-ozel, A2, tam gerileme) K-089'dan beri koşulmadı (K-087 şartı; bulut oturumunda
  gerçek kayıt yok). Görev kuralı gereği Ekrem'den kayıt istenmeyecek; yerine sentetik ve açık lisanslı set kurulacak.
- S25+ üzerinde: v5.0.0-deneme.491–493 cihazda denenmedi; canlı gösterge gecikmesi, 30 dk bellek/pil, arka plan
  davranışı, Bluetooth kulaklık gecikmesi S25+'ta ölçülmedi.
- Emülatör iş akışı (`cihaz-testi.yml`) PR #16 için koşmadı (yol süzgeci), son yeşil #89 (PR #15).
- Kaydırıp kapatma, bildirim reddi, nota içermeyen PDF, tamamen sessiz Kontrol kaydı senaryolarının testi yok.

## 5. Ne kırık

1. **PR #16 iPhone (WebKit) medya oturumu testi.** Test, kilit ekranı denetimlerinden "duraklat" ve hemen ardından
   "oynat" tetikliyor, sonra `playbackState` için `'playing'` bekliyor; `'none'` geliyor. `'none'` yalnız denetimler
   kaldırılınca yazılıyor, yani oturum kendiliğinden bitmiş. Kod incelemesindeki aday kök neden bir yarış:
   "duraklat" `AudioContext.suspend()` çağırıyor ve `medyaDuraklatildi = true` yapıyor; "oynat" bayrağı HEMEN `false`
   yapıp `resume()` çağırıyor. `suspend()`'in `statechange` olayı geç işlenirse ses bağlamı hâlâ `suspended` iken bayrak
   artık `false` olduğundan kesinti izleyicisi (`kesinti.ts`) bunu "arama/başka uygulama" kesintisi sayıp oturumu
   bitiriyor. Olayın ne zaman işlendiği makinenin hızına bağlı olduğundan PR ve push koşularında farklı sonuç veriyor.
   Bu yalnız test sorunu değil: iPhone'da kilit ekranından hızla duraklat-oynat yapan korist için Dinle'nin kendiliğinden
   kapanması demek. Düzeltme 4e9d5cc0 (PR #16 dalında): bayrak `resume()` bitince iner. Yarışı belirlenimci üreten yeni
   test `resume()`'u 400 ms geciktirir; düzeltmesiz hâli `k106-medya-yaris-kanit` dalında elle koşturuldu (sonuç
   `docs/DURUM.md`'de).
2. Bilinen başka kırık test yok (main #476, PR #15 #481 yeşil). `SONRAKI-ADIMLAR` madde 7'deki kararsız WebKit testi
   deneysel hoparlör moduna ait; mod kapalı, son koşularda düşmedi.

## 6. Bitti tanımına göre açık

| Madde | Durum | Açık | Plan |
|---|---|---|---|
| A1 Doğru notalar %95+ doğru, yanlışlar %90+ yakalanır, CI'da otomatik rapor | Yok | Ses düzeyinde sentetik kabul seti ve CI raporu | Ses düzeyinde insan şarkıcı sentezi (vibrato, ±150 ms giriş, legato, hızlı geçiş, nefes, uzun notada düşüş, akort kayması) → ürün zinciri (SwiftF0 + kapı + oktav + Scorer) → oranlar; CI'da her koşuda tablo ve eşik |
| A2 Hızlı geçişte komşuya taşma yok | Benzetimde iyi (K-089), ölçüt yok | Taşma oranı ölçülmüyor | Aynı düzenekte "yanlış notanın komşusu kırmızı" oranı ayrı satır |
| A3 Bas düşük frekansta güvenilir | Belirsiz | Gerçek Bas haksız %9,2 (K-082); sentetik Bas seti yok | Düzenekte E2–C4 Bas senaryosu; açık çıkarsa ayrı iş |
| B1 PDF → parti → dinle → söyle → puan → ipucu → tekrar | Parçalar var | Uçtan uca tek test yok | Robolectric/emülatör uçtan uca senaryo |
| B2 Kontrol kendi kaydıyla | Çalışıyor | Bütün kayıt sessizse ileti yok | İleti + test |
| B3 Kısa, Türkçe, atlanabilir tanıtım | Yarım | Çok adımlı atlanabilir tanıtım yok | 3 adımlı, "Geç" düğmeli tanıtım (Android + web) |
| B4 İzinler anlaşılır | Yarım | Açıklama yok, Ayarlar düğmesi yok, bildirim reddi sessiz | İzin öncesi açıklama, Ayarlar'ı açan düğme, bildirim reddi notu |
| C1 S25+'ta çökme yok, 30 dk bellek/pil makul, arka plan doğrulanmış | Doğrulanmadı | Cihaz ölçümü | Emülatörde 30 dk Söyle/Dinle bellek testi + S25+ için ≤ 5 dk prosedür |
| C2 Bozuk PDF, sessiz kayıt, izin reddi | Çoğu var | Nota içermeyen PDF, sessiz Kontrol kaydı | İleti + test |
| D1 Tutarlı arayüz ve Türkçe terim birliği | Kurallar var | Terim birliği (parti, ölçü, döngü) taranmadı | Terim tarayıcı test + düzeltmeler |
| D2 Kontrast, dokunma hedefi, ekran okuyucu | Büyük ölçüde | Açıklamasız simgeler tek tek denetlenmedi | Simge envanteri, anlamlı olanlara etiket, test |
| E1 Bütün testler yeşil ve kararlı | Hayır | PR #16 iPhone testi | §5.1 düzeltmesi |
| E2 Dal zinciri birleşmeye hazır | Kısmen | K-090…K-103 için PR yok, #16 kırmızı | §7 sırası |
| E3 İmzalı sürüm APK'sı, sürüm notu, 1 sayfalık korist belgesi | Yarım | yenilikler.txt v5'te, korist belgesi Kontrol'süz | Sürüm notu + `docs/KORISTLER-ICIN.md` yenilenir; imzalı sürüm main birleşmesiyle (Ekrem onayı) |
| E4 DURUM ve yol haritası güncel | Hayır | `docs/DURUM.md` yok, yol haritası v4'te | `docs/DURUM.md` (bu belgeden kısa durum) + yol haritası güncellemesi |

## 7. Zinciri main'e güvenle toplama sırası (öneri)

Zincir doğrusal ve `main` atası olduğu için her adım hızlı ileri sarılabilir; çakışma yok. GitHub'da "birleştirme
commit'i" (squash değil) kullanılmalı: squash, sonraki PR'ların tabanını bozup aynı değişiklikleri yeniden gösterir.

1. PR #16'yı yeşile çek (§5.1), sonra bu işin dalları PR #16'nın üstüne eklenir (yeni taslak PR'lar, taban bir öncekinin
   dalı).
2. **PR #15** (`k089` → `main`): yeşil, tek başına birleşebilir. Ekrem'in onayıyla birinci.
3. **Yeni PR: `k103-v7-giris-uzun` → `main`** (K-090…K-103). #15 birleşince bu PR'ın farkı yalnız K-090…K-103 olur.
4. **PR #16'nın tabanı `main`'e çevrilir**, birleşir.
5. Bu görevin sonraki PR'ları aynı sırayla.

Her adımdan önce: PR koşusu yeşil, `scripts/uyum_kontrol.py` yeşil. Gerçek kayıt gerilemesi (K-087 şartı) bulut
oturumunda koşulamıyor; yerine §6 A1'deki sentetik kabul ölçümü her PR'da koşacak. Ekrem gerçek kayıt gerilemesinin
şart olup olmadığına karar verir.

## 8. İş sırası (bu görev)

1. PR #16 iPhone testi: kök neden doğrulama + düzeltme (+ yarışı kesin üreten test).
2. A: ses düzeyinde sentetik puanlama kabul düzeneği, CI'da rapor ve eşik; çıkan açıkların düzeltilmesi (taşma, Bas).
3. B: tanıtım, izin açıklamaları; C: sessiz Kontrol kaydı, nota içermeyen PDF iletileri; 30 dk bellek testi.
4. D: terim birliği ve erişilebilirlik etiketleri.
5. E: sürüm notu, korist belgesi, `docs/DURUM.md`, yol haritası; zincirin birleşmeye hazırlanması.

Veri isteyen ve görev kuralı gereği Ekrem'den istenmeyecek konular (giriş gecikmesi ipucu, fermata hizalama, şarkı
sözü, dinamikler, eşlikli kayıtta haksız kırmızı, Bas eşlik uyarısı, K-082 gerçek ölçümler, OMR bağ) sentetik düzenekle
ölçülebildiği ölçüde ele alınır; S25+ gerektirenler için ≤ 5 dk prosedür yazılır.
