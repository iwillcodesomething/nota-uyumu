# Devir notu

Oturum bitiminde güncellenir (CLAUDE.md "Oturum bitişi"). Biçim: YOL-HARITASI Bölüm A.3. Son güncelleme: 04.12.2026 01:10 (İstanbul).

## SABAH RAPORU (04.12, gece çalışması; taslak, gece boyunca güncellenir)

1. Ne bitti: arka plan sesi (X2) üç yöntemle denendi. Korist susarken konuşma/TV/bağırma artık hiç puanlanmıyor (%35 → %0),
   ama TV yanında koristin %89,9'u kalıyor (hedef %90) ve bağırma bazen koristin notasını kırmızı yapıyor (%5,9; hedef %1):
   gerekçeli ENGEL, uygulama eskisi gibi çalışıyor. Kayıttan nota çıkarma %84,7 → %97,2 (hedef %98), parti ayırma 4,8 → 7,9 dB
   (hedef 8), notada olmayan alt partiyi kayıttan çıkarma %91,9 → %96,5 (hedef %95 ✓, deneme verisinde; test verisi ölçümde).
2. Önizleme: v4.1.0-deneme.317 (CI APK). S25+'ta: (a) bir eser sil → kitaplıktan kalktığını gör; (b) CIHAZ-KONTROL E1–E14
   (kilit ekranında Dinle, Söyle, parti kaydı ekleme); (c) tek partili bir kayıtla "Parti kaydı ekle": parti doğru tanınmalı.
3. Takılan: X2'de bağırma koristle aynı anda olunca ayırt edilemiyor; nota çıkarmada aynı perdede tekrarlanan notalar.
4. Tek istek: gerçek kayıtlar ve üç eserin PDF'leri (liste aşağıda "Ekrem'den beklenen").
5. Bugün: X3(c) ve X4 ölçümlerini bitirip ölçütleri tutanları ürüne almak, çok partili tanımayı %85'ten yukarı çekmek.

## Şu an ne yapılıyor

- Etkin görev: **v4.1** (K-036, K-038, K-040, K-043, K-045). Gece sırası: X2 → X3(c) → X4 → v4.1'in kalanı.
- **X2 gerekçeli ENGEL (04.12 ~05:15):** üç yöntem dışarıda tutulan dev tek yarıda tutmadı (PROGRESS "Açık sorunlar /
  ENGEL" ve "yöntem 3" tablosu; `docs/olcumler/g7-x2-yontem3-tek.json`). En iyi yöntem 3 (SwiftF0 sesli 0,3 + kapı 3,795):
  yabancı kare %0,00 (konuşma, TV, bağırma), korist kalan konuşma %92,68 ✓, TV %89,91 ✗, bağırmadan kırmızı %5,88 ✗.
  Ürün davranışı değişmedi (varsayılan YIN, kapı kapalı), bu yüzden X2 önizlemesi çıkmadı. Kök neden ve sıradaki yöntem
  önerisi: korist + bağırma üst üste binen pencereleri kapı eğitiminde "yabancı" etiketlemek (önceden kayıtlı değil).
- **X3(c):** tur 2 dev %94,5 → %96,5 (#33; her parti ≥ %95, çıkarılamayan %2,8). Test kümesi bir kez kuyruk #37.
- **X4 (A) nota çıkarma:** tur 3 birleşti (27 özellik, bağlam ±12; çift yarı D+O F1 %97,56 → %97,95; tek yarı 20 parça bir
  kez %96,49 → %96,60, değ. yok %0,23 aynı). Aynı perdede tekrarlanan notalar (birleşik 19) çözülmedi. Tam ölçüm kuyruk #35
  (`/home/user/g7-olcum3`, 445b75c). **Varsayım:** ajanın "kesik parça sonu" ölçüt düzeltmesi (75 sn'de kesilen seste
  etikete giremeyen son notalara düşen tahminleri saymamak) varsayılan yapılmadı; `--kesik-duzelt` ile yalnız bilgi.
- **X4 (B) parti ayırma:** tur 2 birleşti (eşlik hattına tek şablon; çift yarı 8,29 → 8,54 dB); tam tek yarı kuyruk #34
  (`/home/user/g7-olcum`, 3bbb1f3). Kestirim ≈ 8,05 dB, sınırda.
- **X4 (C) parti tanıma birleşti (x4-c-tanima):** Basic Pitch kanıtı zayıf kalan partiye, en az 1 özgü notası bulunduysa
  ve X4 (B) ayırma payı ≥ 0,12 ise "var" (yalnız jvm; web kayıt analizi yapmıyor). Dev 36 parça (530 kayıt): çok partili
  %93,9 → %97,8, ikili %94,4 → %97,9, tek parti %99,7 aynı, sahte %0,1 aynı, "sor" çok %3,9 → %0,6. Test kümesi kuyruk #36
  (`/home/user/g7-olcum4`; çıktı `olcum-cikti/x4c-test-*.txt`). AgirIslerTest yerelde koşulamadı (Maven 429), CI'da bakılacak.
- **Kuyruk:** #31/#32 (X2 eşik 0,2, yalnız bilgi), #33 (X3c), #34 (X4 B), #35 (X4 A), #36 (X4 C test).
- Ortam: Android SDK `/opt/android-sdk`; `testdata-ozel/ses` ve eser PDF'leri bu kapta YOK.

## Gece çalışması (Ekrem'in 04.12 gece talimatı) ve varsayımlar

- Sıra: X2 bitir → X3(c) → X4. Soru sorulmaz; belirsizlikte makul yorum + burada "varsayım". Sabah raporu bu dosyanın
  en üstüne ve son mesaja (≤ 10 satır, teknik terimsiz).
- Alt ajanlar (3): X3(c) kayıttan alt parti (dal `x3c-kayittan-alt-parti`), X4 aday araştırması + (A) duman ölçümü
  (dal `x4-arastirma`), X2 kapısını Söyle sonrası analize bağlama (dal `x2-kapi-baglama`, `X2Ayar` bayrağı kapalı gelir).
- **X2 kural seçimi (yalnız eğitim yarısı, dev çift 47 parça; `testdata-ozel/x2kapi/kural-cift2.txt`):** kural DIZI (ses
  dizisi tek karar), eşik 4,009 = korist (temiz + konuşma/TV/bağırma yanında) karelerinin %99'u kalır. Çift yarıda: korist
  kalan temiz %99,9, konusma_5 %98,6, tv_5 %97,7, bagirma %99,5; yabancı geçen konuşma/TV/bağırma %0,0. Ölçüt sayıları
  dışarıda tutulan tek yarıda kuyruk #17/#18'den (kapısız dayanak #16, #12).
- **Varsayım 1:** Ürüne giren lojistik ağırlık, ölçülen ağırlıkla aynıdır (çift yarıyla eğitilen `kapi-k045-cift.json`);
  93 parçanın hepsiyle yeniden eğitilmez (ölçülmemiş ağırlık ürüne girmesin).
- **Varsayım 2:** Kapı ve SwiftF0 yalnız Söyle SONRASI analizde (kaydedilen sesten yeniden ölçüm) çalışır; canlı gösterge
  (YIN) değişmez. Gerekçe: külliyat ölçümü bu zinciri ölçüyor; canlı yol ayrı ölçülmedi.
- **Varsayım 3:** "Temiz kümede haksız ceza gerilemez" = KulliyatPuanTest haksız ceza ve değerlendirilemeyen oranı kapısız
  dayanaktan (#12) kötü değil (değerlendirilemeyen dahil; KURALLAR).
- CI: AgirIslerTest.partiKaydiSorusu... düşüyor (cevap işi Tamam değil); ileti görünsün diye test günlüğü tam biçim
  (a365137). Olası neden (doğrulanmadı): tutti yapay kayıt, seçilen partiyle eşlemede maliyet > 0,32.

- **X4 araştırması (birleştirildi, 2d7efc1/447c52b; `docs/arastirma/ses-cikarma.md`):** aday tablosu (lisans, boyut, hız)
  ölçümle. Duman (dev 10 parça, örneklem içi): Basic Pitch zinciri → SwiftF0 + bölütleyici nota F1 %80,55 → %86,23
  (değ. yok nota %1,96 → %0,20), RPA %56,30 → %95,56 (değ. yok kare %31,84 → %1,34). Hedef ≥ %98 tutmadı; darboğaz nota
  başı (geç başlayan 33, birleşen tekrarlı 45; perde yanlışı 0/511). Tam dev ölçümü kuyruk #19. Nota başı dedektörü alt
  ajanda (dal `x4-nota-basi`).
- **Varsayım 4:** X4 için SwiftF0 (MIT, saf Kotlin, APK +0) ana aday; FCPE (+43 MB) yalnız tam ölçümde ≥ 1 puan kazanırsa.

- **X2 kapı uygulamaya bağlandı (birleştirildi, `x2-kapi-baglama`):** `SoyleSonrasiOlcum` + `X2Ayar` (varsayılan YIN,
  kapı kapalı → davranış bugünküyle aynı). Android "x2" adımı (ses.bin → kareler-x2.bin), web `x2.ts`. Süre (JVM, 60 sn ses):
  SwiftF0 + kapı tam zincir ~7–8 sn; Node 20 sn sese 6,2 sn → tarayıcıda 60 sn ~18 sn ana iş parçacığında. **Kapı açılmadan
  önce gerekli:** web'de Worker ya da ilerleme göstergesi; kapının neden olduğu "puan yok" için hoparlör metninden ayrı ileti.
  Robolectric testleri (soyleVarsayilanAyardaX2AdimiYok, soyleX2AdimiKayittan...) yalnız CI'da.

- **X3 (c) birleştirildi (K-046; dallar x3c-kayittan-alt-parti + x3c-iyilestirme 8443b15):** kayıttan alt parti çıkarma,
  Android onay ekranı, web paketi açar. Duman (dev, scratch, örneklem dışı 3 parça × 4 parti): doğruluk %95,0 → %95,8,
  çıkarılamayan %3,0 → %3,0; seçim altkümesinde %93,5. Tam dev: kuyruk #20 (külliyat) → #21 (5a8a5dd, önce) → #23 (8443b15,
  sonra). Robolectric ve web spec yalnız CI'da.
- **X4 nota başı birleştirildi (x4-nota-basi):** dev tek yarı 20 parça (örneklem dışı) F1 %78,13 → %95,33, değ. yok nota
  %0,23 → %0,23. Tam: kuyruk #22 (42 parça, çift 47 ile yeniden eğitim dahil). Kalan 2,7 puan: düşük SNR'de geç baş,
  vibrato sahte bölme, geçişte kısa yanlış perde. X4 (B) parti ayırma SDR alt ajanda (dal x4-parti-ayirma).
- **Varsayım 5:** Alt ajanın 93 parçalık önbellek kurması izin sınıflandırıcısınca reddedildi; ağır iş kuralı gereği aynı
  adım kuyruk işine (#22) konuldu (kural: ağır ölçüm yalnız kuyruktan).

- **X2 yöntem 1 sonucu (dışarıda tek yarı, #16 → #17; PROGRESS + `docs/olcumler/g7-x2-k045-tek.json`):** M-X2.1 konuşma
  %34,62 → %0,00, TV %23,98 → %0,00, bağırma %40,28 → %0,00 (değ. yok kare %0,00); M-X2.4 %99,68 / %99,32 / %100 tuttu.
  **Tutmayan:** M-X2.9 korist kalan konuşma %91,12 → %89,60, TV %87,59 → %84,10 (değ. yok nota %5,49 / %9,01); M-X2.3
  %5,88 → %5,88 (değ. yok %4,90 → %9,80). TV'de kapısız tavan %87,59 < %90: kayıp perde ölçümünden, kapıdan değil.
  Yöntem 2 = YIN perde kaynağı (kuyruk #25 kapısız / #26 kapılı); M-X2.3 kırmızı nota tanısı #27 (570183c). Yöntem 3
  tanıya göre seçilecek. Üçü de tutmazsa gerekçeli ENGEL (varsayılan YIN, kapı kapalı kalır) ve sıradaki işe geçilir.
- CI 05d533d kırmızısı Android testinden değil `lisans_uret.py --gradle --kontrol` adımında bağımlılık çözümünden
  (FAILED satırları; muhtemelen Maven erişimi). 64991ba koşusu izleniyor.

- **X2 yöntem 2 (YIN) tutmadı (#25, kapısız):** korist kalan konuşma %74,29, TV %70,52 (değ. yok nota %16,71 / %19,93);
  kapı yalnız düşürebileceği için ≥ %90 olamaz. Kapılı koşu (#26) kap yeniden başlarken öldü, yeniden koşturulmadı.
- **X2 yöntem 3 = SwiftF0 sesli eşiği 0,3 + kapı DIZI eşik 3,795 (ÖNCEDEN KAYITLI, 04.12 ~04:40):** eşik çift yarıda
  seçildi (kapısız vekil TV kalan %85,0 → %93,5; kapı "korist %99 kalır" kuralıyla yeniden seçildi,
  `testdata-ozel/x2kapi/kural-cift-sesli0.3.txt`). Karar yalnız #29/#30 (0,3) ile verilir. #31/#32 (eşik 0,2) yalnız
  bilgidir; tek yarıya bakılarak 0,2 seçilmez (o zaman tek yarı örneklem içi olur).

- **X3 (c) tur 2 birleştirildi (x3c-tur2):** ritim eşlemesi porte atlama penceresi 4 → 8 + Bas alt harmonik düzeltmesi.
  Dev 6+6 (ajanın worktree'sinde): rapor yarısı (örneklem dışı) %95,1 → %96,2, çıkarılamayan %2,8 → %2,7; 12 parça %94,5 →
  %96,5. Tam ölçüm kuyruk #33 (aynı 12 parça; yarısı seçimde kullanıldı, ölçüt sayısı rapor yarısı).

## Açık hipotezler

- mn04 lojistik kapı konuşma ve TV'yi %1'in altına indirir (dev 3 kat ÇD %0,3 / %0,1); risk korist söylerken yabancı varken
  korist karelerinin atılması (konuşma 5 dB'de pencere düzeyinde %47). Beklenti: yeni etiketler (korist + yabancı pencereler
  korist sayılır) ve yarım saniye/nota düzeyinde karar + SwiftF0 güveni M-X2.9'u (≥ %90, değ. yok ≤ %10) tutturur.
- Bağırma: kısa ve yüksek; pencere 1 sn olduğundan kapı bağırmayı yakalarken çevresindeki korist notalarını da değerlendirilemez
  yapabilir (3 parçalık göstergede bağırmada değ. yok %23,7 → %63,2). Yarım saniye düzeyi ve sus_bagirma etiketi bunu düşürmeli.
- Kızılcık Bas haksız ceza (%7,0) ve değerlendirilemeyen (%10,6): K-045 ile X2'de ele alınmaz; X4 parti ayırma sonrası
  yeniden ölçülür.
- Kontur denetimi (F-c) kısa birimde yakalamayı düşürüyor (%53,6; hedef ≥ %95): eşikler yeniden ele alınmalı.

## Sıradaki 3 adım

1. #33 (X3c) ve #34 (X4 B) sonuçlarını PROGRESS + docs/olcumler'e yaz; X4 (B) 8 dB'i geçerse DoD'a işle.
2. X4 nota başı tur 3 alt ajanını birleştir, tek yarı ölçümünü kuyruğa koy (hedef F1 ≥ %98); sonra çok partili tanıma
   (M-X4) ve E4 altyapısı.
3. CI yeşilse v4.1.0-deneme önizlemesi (X3c + X4 çekirdek değişiklikleri); X2 için yöntem 4 (üst üste binme etiketi) ancak
   X3/X4'ten sonra ve önceden kayıtla.

## Takvim (İstanbul saati; günde bir ~5 sa 15 dk limit duraklaması varsayıldı)

| İş | Ajan saati | Tahmini bitiş |
|---|---|---|
| X2 (K-045): yeni etiketler, karar kuralı, ölçüm, saf Kotlin kapı ürüne, önizleme | 10–14 | 5 Aralık |
| X3 (c) kayıttan alt parti | 4–6 | 6 Aralık |
| X4 (nota çıkarma ≥ %98, parti ayırma SDR ≥ 8 dB, çok partili tanıma ≥ %98; ağır iş, E4 altyapısıyla) | 12–18 | 8 Aralık |
| v4.1'in kalanı (A1/A2 yeniden ölçüm, test kümesi bir kez, tam ölçüm, PR, v4.N) | 6–8 | 9 Aralık |
| v4.2 (Görev 7 §5–6) | 16–20 | 11 Aralık |
| v4.3 (Görev 7 §7) | 8–10 | 12 Aralık |

## Dikkat

- K-045: KulliyatX2Test kapsam dışı türleri (`ayni`, `sarkici`) atlar; eski x2.json'larda dursalar da ölçülmez. #15'ten önceki
  külliyatta tv_5 / sus_bagirma yok: M-X2.9 TV ve M-X2.1 bağırma satırları ancak #15 sonrası koşularda dolar.
- Kapı lojistik ağırlığı eğitim verisi ve ölçüm parçaları ayrık olmalı (çift yarı eğit, tek yarı ölç); 93 parçanın hepsiyle
  eğitilen `kapi-lojistik.json` ile dev ölçümü örneklem içidir, ölçüt sayılmaz.
- `./gradlew --stop` asla; ağır ölçüm yalnız kuyruktan (çalıştırıcı ana kopyadan, `setsid nohup ... &` ile ayrık). Kuyruk
  PROGRESS.md'deki bloğu her işte yazar; commit'e dahil et. Gradle kuyruk işleri `/home/user/g7-olcum`'da (b90e2e7);
  yeni kodla ölçmeden önce oraya `git fetch` + `checkout --detach`, yalnız kuyruk boşken.
- Gönderim ana kopyadan (pre-push kancası jvmTest + jsTest); kanca sürerken ikinci itme yok (aynı ağaçta iki Gradle).
- OMR belleği 544 MB gerekçeli ENGEL kabul (K-038). Ölçümler `SKOR_DIZIN=skor-g3j` ister.
- testdata-ozel asla commit edilmez; test kümesi kilometre taşı başına bir kez (test kümesinde ses yok, X2 dev yarılarıyla).

## Ekrem'den beklenen

- Gerçek kayıtlar (tek satır): Kızılcıklar Oldu mu'nun Soprano, Alto ve Bas kayıtlarını; Bisiklet'in Soprano, Mezzo, Alto
  ve Bas kayıtlarını; J'entends le moulin'in Soprano-Tenor, Alto-Bas ve piyanolu tam kaydını (toplam 10 ses) ve bu üç eserin
  nota PDF'lerini yeniden yükle.
- Yeni önizleme çıkınca telefonda deneme; yanlış sonuçlar için "Bu sonuç yanlış" paketleri.
- Varsa Tenor 1 / Tenor 2 (ya da S1/S2, A1/A2, B1/B2) ayrı kayıtları (X3 için).
- **Karar bekliyor (X4 A, ölçüt):** sentetik seste 75. saniyede kesilen parçalarda son notalar etikete yazılmıyor; bu
  bölgedeki tahminler "sahte" sayılıyor. Düzeltme F1'i ~%0,1–0,4 yükseltir. Öneri: külliyat etiketi düzeltilsin (kesik
  bölüme kadar etiketlensin), ölçüt aynı kalsın. Onaysız varsayılan yapılmadı.
- **Karar bekliyor (X4 B, özgün koşul):** hedef partinin öne çıktığı kayıtta ayırma kaydı bozuyor (tek yarı −0,60 dB, Bas
  −3,86 dB; kâhin tavanı 8,74). Öneri: M-X4.3 tutti tanımıyla ölçülsün, özgün koşulda "artış ≥ 0 dB" bozmama ölçütü
  eklensin ya da hedef zaten baskınsa ayırma atlansın. Varsayım (gece): ölçüt eşit (tutti) koşulda; özgün yalnız bilgi.
- **Karar bekliyor:** Söyle puanının oktav adımı ağır iş kuyruğunda (K-044); öneri: Söyle puanı kuyruğun önüne alınsın.
