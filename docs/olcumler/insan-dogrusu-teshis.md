# K-082 §5 teşhisi: doğru söyleyişte haksız kırmızı (07.12.2026)

## Ekrem için özet

1. Gerçek 5 kayıtta Söyle sonucu doğru söylenen notaların %4,5'ini kırmızı gösteriyor (Bas %6,9); sentetik kayıtlarda bu oran %0,1. Sentetik yaklaşık 45 kat iyimser.
2. En büyük sorun canlı gösterge: doğru söyleyişte dakikada yaklaşık 117 kez kırmızı yanıp sönüyor (hedef en çok 1). Bunların %88'i 100 ms'den kısa. En sık nedenler anlık oktav sıçraması (%44) ve nota başı/sonu geçişi (%37). 200 ms'den uzun sürenler dakikada 2,5.
3. Kontrol gerçek kayıtların hepsinde "eşlik var" sanıp bütün notaları gri bırakıyor (değerlendirilemeyen %100). Eşlik kapısı kapatılınca doğru notaların %4–38'i kırmızı oluyor.
4. Söyle sonucundaki haksız kırmızının nedenleri: nota geçişi (kayarak giriş ve zamanlama) %30, perde ölçüm hatası %26, oktav %18, bas aralığı %9, akort kayması %5. Kalan %11'de ses gerçekten pes ya da tiz olabilir.
5. Gerçek seste vibrato beklenenden küçük çıktı (±13–27 c; sentetikte daha büyük). Kayarak giriş ortanca 30–70 ms, Kızılcık Bas'ta akort +23 c'den +40 c'ye kayıyor. En büyük payı canlı gösterge için D, Söyle sonucu için A ile B hedefliyor.

## Kapsam ve yöntem

**Ölçüt değildir, seçim yapmaz.** Kod: `4602743` (ürün kodu değişmedi). Teşhis testi
`core/src/jvmTest/.../InsanDogrusuTeshisTest.kt` yalnız `INSAN_TESHIS=gercek|sentetik` ile koşar ve nota düzeyinde döküm
yazar (git dışı, scratchpad). Sınıflama ve tablolar `scripts/insan_dogrusu_teshis.py`. Ağır işler `agir_is.sh` kilidi
altında koştu (gerçek 5 kayıt ≈ 4 dk, sentetik 48 parça ≈ 10 dk).

Aynı ses üç ürün yolundan geçti:

| Yol | Kod (ürün varsayılanı) | Kırmızı |
|---|---|---|
| Söyle sonucu | `SoyleSonrasiOlcum.olc` (X2Ayar.URUN: SwiftF0 + kapı) → `oktavla` (Basic Pitch, kör oktav, K-069) → `Scorer.evaluate` (varsayılan `ScoringSettings`, ±25 c, hataCent 57,1 c) | değerlendirilmiş ve doğruluk < 0,5 |
| Kontrol | `UrunKontrol.urun()` (SembolikKontrolMotoru, varsayılan ayar), ham kayıt + yazılı nota | `HATALI` |
| Canlı gösterge | `PracticeEngine.micLoop` + `SessionView.add` taklidi: YIN 1024/512 (22 050 Hz), güven 0,75, ortanca 5, `HedefliAkis`, `TuningTracker`, `Scorer.canliDerece`; oktav affı kapalı (ayar varsayılanı) | `MISS` karesi |

**Gerçek veri.** `testdata-ozel/ses`'teki 10 kaydın 5'i tek partili (KayitAnalizi `TEK_PARTI`) ve teşhise girdi:
Bisiklet Bass_yeni, Kızılcık Alto, Kızılcık Soprano, Kızılcıklar Bass, J'entends soprano-tenor. Öbür 5'i çok sesli
(3 Bisiklet "tutti, bir parti öne çıkarılmış", J'entends Alto_Bas "birkaç parti", jentends_le_moulin.mp3 "parti +
piyano"). Tek sesli perde izleyici bu kayıtlarda öbür partileri de duyduğu için "doğru söyleyen insan" ölçümü
olamazlar; dışarıda kaldılar. Hakem: `testdata-ozel/hakem/<kayıt>.json` (+ `guncelleme-`), nota başlangıcıyla eşlendi
(4 kayıtta 1 136/1 139 nota eşleşti). "Doğru" nüfus = hakemin `UYUYOR` dediği ya da etiketlemediği notalar.
J'entends soprano-tenor'un hakemi yok, bütün notaları etiketsiz. Partisi OMR'de yalnız "2. porte" (Do#4–La4) diye
geçtiği için tablolarda **S/T\*** sütununda duruyor. Gerçek hatalar (`KAYIT_SAPMASI`), `HIZALAMA_HATASI`,
`OMR_HATASI` ve `BELIRSIZ` ayrı satırda verildi.

**Sentetik veri.** `testdata-ozel/kulliyat/dev`, etiketli 93 parçadan her partide adı sıralı eşit aralıklı 12 parça
(48 parça, 2 449 nota). Kullanılan kayıt doğru eş `temiz.wav`; hatalı eşin hata eklenecek notaları da bu kayıtta doğru
söylenmiş. Üreteç `scripts/kulliyat_ses.py` (`Sarkici.rastgele`). §2'deki "±15 c vibrato" `OrnekSoyleyis`'e ait
(birim testleri); külliyatın üreteci başka (aşağıda ölçüldü).

**Varsayımlar.** (1) Gerçek kayıtta eser zamanı `KayitAnalizi`'nin kayda hizaladığı nota zamanıdır. Gerçek Söyle'de
zaman çalan eşlikten gelir ve hizalanmaz. Bu yüzden buradaki zamanlama payı Söyle için **iyimser** (alt sınır). (2) Canlı
taklitte cihaz gecikmesi 0 alındı. (3) Kontrol notası döküm notasına aynı yazılı perde ve en büyük zaman örtüşmesiyle
eşlendi; eşlenmeyen Kontrol notaları sayılmadı. (4) "Yanıp sönme" = arka arkaya gelen `MISS` kareleri (aralarında
> 60 ms boşluk ya da başka renk varsa ayrı sayılır). Dakika, partinin ilk notasından son notasına kadar geçen süredir.

## Neden kuralları (kare düzeyinde kanıt, öncelik sırası)

Söyle sonucu kırmızısı için kanıt, notanın puanlamadaki karar kareleridir (`Scorer.evaluate` `tani`: güvenilir,
rubato dışı kareler, akort ofseti düşülmüş sapma). Yanına kör SwiftF0 karesi (güven ≥ 0,2) ve kaydın yerel genel
sapması konur. Yerel genel sapma, ±10 sn içindeki öbür notaların kör SwiftF0 çekirdek ortancası (|c| < 100,
en az 4 nota) olarak hesaplanır. Kural sırası:

1. **Ünsüz/sessiz kare:** karar karesi < 3, ya da merkez eşik altında olduğu hâlde sesli payı düşük olduğu için doğruluk < 0,5.
2. **Oktav kararı:** |merkez| ≥ 600 c. Ayrıntıda kör SwiftF0'ın hedef oktavında olup olmadığı yazılır.
3. **Zamanlama/hizalama:** karelerin ≥ %30'u komşu notanın perdesinde (±50 c) ve bunlar atılınca merkez eşik altında kalıyor.
   Ayrıca baştaki ve sondaki eşik üstü kare dizileri atılınca kalan çekirdek (≥ 3 kare) eşik altına iniyorsa ve uç
   kareler komşu notanın yönünde, aralığın en az yarısı kadar uzaktaysa (erken geçiş ya da geç bırakma) bu sınıfa girer.
4. **Kayarak giriş/çıkış:** 3'teki gibi uçlar atılınca çekirdek eşik altında kalıyor ama uçlar komşu notanın yönünde değil.
   Kayarak giriş, notanın başında başka yerden gelip oturan perdedir. Nota sonu düşüşü de buraya sayılır.
5. **Vibrato tepesi:** doğrusal eğilimi düşülmüş dizide 3,5–9 Hz salınım, ±genlik ≥ 30 c (p5–p95'in yarısı) ve tam
   döngüler üzerinden ortalama eşik altında.
6. **Akort kayması:** notanın ham ortancası yerel genel sapmaya 35 c yakın, yerel genel sapma ≥ 20 c ve ürünün akort
   ofseti bunu karşılamamış.
7. **Bas aralığı:** Bas partisi, Sol3 altı ve kör SwiftF0 ile ürün 50 c'ten çok ayrışıyor ya da kare yayılımı > 120 c.
8. **Perde kestirim hatası (YIN/SwiftF0):** kör SwiftF0 aynı ofsetle eşik altında ama ürün > 30 c farklı, ya da ürün karelerinin p10–p90 yayılımı > 150 c.
9. **Kısa nota:** < 150 ms ya da kısa birim (kontur yolu).
10. **Tutarlı sapma (gerçek pes/tiz adayı):** iki kestirici de aynı yönde ≥ 57 c gösteriyor. Hakem perde sınıfına
    baktığı için (yarım ses), 60–80 c'lik gerçek detonasyonu "doğru" saymış olabilir. Bu notalar "haksız" sayılmamalı,
    ayrıca dinlenmeli.
11. **Diğer.**

Canlı gösterge yanıp sönmesi aynı sırayla, o anki notanın kareleriyle sınıflandı. Notanın başında veya sonunda
olup notanın geri kalanı ≥ %60 yeşil/sarıysa kayarak giriş/çıkış. İlk/son 150 ms'de ve komşu notanın perdesindeyse
zamanlama. Süresi yarım vibrato periyodundan kısaysa ve notanın döngü ortalaması eşik altındaysa vibrato tepesi.
Canlıda oktav adımı yoktur, bu yüzden "oktav kararı" burada anlık kestiricinin oktav/alt harmonik sıçraması demektir.
Kontrol `HATALI` notası için ayrım şöyle: sapma 30–57 c ise Söyle'nin sarı bandı. Söyle de kırmızıysa Söyle'nin
nedeni. Söyle yeşil ya da sarıysa "Kontrol'ün kendi kestirimi". Sapma yoksa eksik nota.

## Ana tablo: doğru notada kırmızı, gerçek ve sentetik ayrı

Her hücre: haksız kırmızı (değerlendirilen doğru notada) ve parantez içinde değerlendirilemedi oranı. Canlı gösterge
hücresi: dakikada yanıp sönme (≥ 200 ms sürenler/dk; gri ya da sessiz kare payı).

| Yol | Veri | Soprano | Alto | Tenor | Bas | S/T\* | Toplam |
|---|---|---|---|---|---|---|---|
| Söyle sonucu | gerçek | %3,9 (%2,1) | %1,6 (%0,0) | — | **%6,9 (%12,3)** | %4,2 (%3,4) | %4,5 (%5,5) |
| Söyle sonucu | sentetik | %0,0 (%0,0) | %0,1 (%0,0) | %0,0 (%0,2) | %0,1 (%0,6) | — | %0,1 (%0,2) |
| Kontrol (ürün) | gerçek | — (**%100**) | — (**%100**) | — | — (**%100**) | — (**%100**) | — (%100; 5/5 kayıt "eşlik" işaretli, Kızılcıklar Bass'ta yer bulunamadı) |
| Kontrol (ürün) | sentetik | %3,0 (%9,2) | %0,1 (%1,0) | %0,6 (%0,8) | %0,3 (%1,1) | — | %0,8 (%2,7) |
| Kontrol, eşlik kapısı kapalı (yalnız teşhis) | gerçek | %37,6 (%10,6) | %19,7 (%2,9) | — | %4,4 (%2,2) | %37,0 (%8,0) | %28,4 (%6,8) |
| Canlı gösterge | gerçek | 171,7/dk (1,9; %19,8) | 94,9/dk (0,6; %11,4) | — | 92,5/dk (3,0; %8,5) | 135,7/dk (3,8; %9,2) | **116,6/dk** (2,5; %11,3) |
| Canlı gösterge | sentetik | 44,7/dk (1,7; %7,4) | 70,6/dk (6,0; %8,6) | 82,1/dk (3,4; %11,9) | 69,5/dk (5,1; %20,7) | — | 66,9/dk (4,2; %12,1) |

Nota sayıları: gerçek doğru nüfus 1 342 nota (değerlendirilen 1 268), sentetik 2 454 (2 449). Kontrol gerçek kayıtta
yalnız bulduğu bölümü değerlendirir: doğru notaların 499'u Kontrol notasıyla eşlendi (Kızılcıklar Bass'ta yer bulunamadı). Gerçek Söyle
sonucundaki 57 haksız kırmızının nedeni (pay): perde kestirim hatası 15 (%26), kayarak giriş/çıkış 10 (%18), oktav
kararı 10 (%18), zamanlama/hizalama 7 (%12), tutarlı sapma 6 (%11), bas aralığı 5 (%9), akort kayması 3 (%5), diğer 1.
Canlıdaki 1 226 yanıp sönmenin nedeni: oktav sıçraması %44, kayarak giriş/çıkış %23, zamanlama %13, diğer %7, perde
kestirimi %6, bas %2, akort %2. Yanıp sönmelerin %88'i 100 ms'den kısa (1 kare %48, 2–4 kare %40).


## 1. Gerçek insan sesi: ayrıntılı tablolar (5 kayıt)

### Söyle sonucu: doğru notada kırmızı, neden × parti (nota sayısı)

| Neden | Soprano | Alto | Bas | S/T* | Toplam | Pay |
|---|---:|---:|---:|---:|---:|---:|
| ünsüz/sessiz kare | 0 | 0 | 0 | 0 | 0 | %0.0 |
| oktav kararı | 4 | 1 | 1 | 4 | 10 | %17.5 |
| zamanlama/hizalama | 2 | 1 | 3 | 1 | 7 | %12.3 |
| kayarak giriş/çıkış | 1 | 1 | 8 | 0 | 10 | %17.5 |
| vibrato tepesi | 0 | 0 | 0 | 0 | 0 | %0.0 |
| akort kayması | 0 | 0 | 3 | 0 | 3 | %5.3 |
| bas aralığı | 0 | 0 | 5 | 0 | 5 | %8.8 |
| perde kestirim hatası | 6 | 1 | 2 | 6 | 15 | %26.3 |
| kısa nota | 0 | 0 | 0 | 0 | 0 | %0.0 |
| tutarlı sapma (gerçek pes/tiz adayı) | 0 | 0 | 5 | 1 | 6 | %10.5 |
| diğer | 0 | 0 | 1 | 0 | 1 | %1.8 |
| **Kırmızı toplam** | 13 | 4 | 28 | 12 | 57 | |
| Haksız kırmızı (değerlendirilen doğru notada) | %3.9 (13/334) | %1.6 (4/244) | %6.9 (28/405) | %4.2 (12/285) | %4.5 (57/1268) | |
| Değerlendirilemedi | %2.1 | %0.0 | %12.3 | %3.4 | %5.5 | |

### Nota süresi (ms) dilimi: doğru notada haksız kırmızı ve nedenler

| Dilim | Nota | Değ. yok | Haksız kırmızı | Başlıca nedenler |
|---|---:|---:|---:|---|
| < 150 | 132 | %0.0 | %0.0 (0) | — |
| 150–250 | 570 | %8.4 | %7.3 (38) | perde kestirim hatası 12, kayarak giriş/çıkış 7, tutarlı sapma (gerçek pes/tiz adayı) 5 |
| 250–500 | 436 | %5.3 | %3.6 (15) | zamanlama/hizalama 5, perde kestirim hatası 3, kayarak giriş/çıkış 3 |
| > 500 | 204 | %1.5 | %2.0 (4) | oktav kararı 4 |

### Tempo (vuruş/dk) dilimi: doğru notada haksız kırmızı ve nedenler

| Dilim | Nota | Değ. yok | Haksız kırmızı | Başlıca nedenler |
|---|---:|---:|---:|---|
| 90–120 | 295 | %3.4 | %4.2 (12) | perde kestirim hatası 6, oktav kararı 4, tutarlı sapma (gerçek pes/tiz adayı) 1 |
| 120–150 | 1047 | %6.1 | %4.6 (45) | kayarak giriş/çıkış 10, perde kestirim hatası 9, zamanlama/hizalama 6 |

### Hakem/üretim sınıfı ayrı satırlar (doğru nüfusa katılmaz)

| Sınıf | Nota | Değ. yok | Kırmızı |
|---|---:|---:|---:|
| BELIRSIZ | 7 | %14.3 | %66.7 (4) |
| HIZALAMA_HATASI | 50 | %6.0 | %29.8 (14) |
| KAYIT_SAPMASI | 30 | %3.3 | %48.3 (14) |
| OMR_HATASI | 4 | %0.0 | %25.0 (1) |

HIZALAMA_HATASI (hakem: doğru perde, zamanı kaymış) notalarındaki kırmızının nedeni: tutarlı sapma (gerçek pes/tiz adayı) 6, kayarak giriş/çıkış 3, zamanlama/hizalama 3, perde kestirim hatası 1, oktav kararı 1

### Ayar varyantları (YALNIZ teşhis; seçim değil): aynı karelerle

| Ayar | Soprano | Alto | Bas | S/T* | Toplam | Değ. yok (toplam) | Gerçek hata notasında kırmızı |
|---|---:|---:|---:|---:|---:|---:|---:|
| ürün (varsayılan) | %3.9 | %1.6 | %6.9 | %4.2 | %4.5 | %5.5 | 14/29 |
| vibratoOrtalama=true | %3.9 | %1.6 | %6.9 | %4.2 | %4.5 | %5.5 | 14/29 |
| portamentoPay=0,2 | %3.3 | %2.0 | %6.9 | %5.3 | %4.7 | %5.7 | 14/29 |
| portamentoPay=0,3 | %3.0 | %2.9 | %10.1 | %7.4 | %6.2 | %5.7 | 12/29 |
| ikisi (0,2) | %3.3 | %2.0 | %6.9 | %5.3 | %4.7 | %5.7 | 14/29 |

### Kontrol (SembolikKontrolMotoru): doğru notada HATALI

| Yol | Parti | Kayıt (eşlik işaretli) | Eşlenen doğru nota | Değ. yok | HATALI | perde / ritim / eksik nota | Perde kırmızısının dökümü |
|---|---|---:|---:|---:|---:|---|---|
| ürün | Alto | 1 (1) | 68 | %100.0 | %— (0) | 0 / 0 / 0 | — |
| ürün | Bas | 2 (2) | 92 | %100.0 | %— (0) | 0 / 0 / 0 | — |
| ürün | S/T* | 1 (1) | 226 | %100.0 | %— (0) | 0 / 0 / 0 | — |
| ürün | Soprano | 1 (1) | 113 | %100.0 | %— (0) | 0 / 0 / 0 | — |
| eşlik kapısı kapalı (teşhis) | Alto | 1 (0) | 68 | %2.9 | %19.7 (13) | 10 / 0 / 3 | ≥ 57 c ama Söyle yeşil/sarı 8, eşik 30 c: Söyle sarı bandında (30–57 c) 2 |
| eşlik kapısı kapalı (teşhis) | Bas | 2 (0) | 92 | %2.2 | %4.4 (4) | 4 / 0 / 0 | eşik 30 c: Söyle sarı bandında (30–57 c) 3, ≥ 57 c ama Söyle yeşil/sarı 1 |
| eşlik kapısı kapalı (teşhis) | S/T* | 1 (0) | 226 | %8.0 | %37.0 (77) | 56 / 0 / 21 | ≥ 57 c ama Söyle yeşil/sarı 29, eşik 30 c: Söyle sarı bandında (30–57 c) 26, Söyle de kırmızı: tutarlı sapma (gerçek pes/tiz adayı) 1 |
| eşlik kapısı kapalı (teşhis) | Soprano | 1 (0) | 113 | %10.6 | %37.6 (38) | 35 / 0 / 3 | eşik 30 c: Söyle sarı bandında (30–57 c) 18, ≥ 57 c ama Söyle yeşil/sarı 16, Söyle de kırmızı: perde kestirim hatası 1 |

### Canlı gösterge: doğru söyleyişte kırmızı yanıp sönme

| Parti | Süre (dk) | Yanıp sönme | /dk | ≥ 100 ms /dk | ≥ 200 ms /dk | Kırmızı kare payı | Gri/sessiz kare payı (değ. yok) | Nedenler (adet) | Hakem dışı notada |
|---|---:|---:|---:|---:|---:|---:|---:|---|---:|
| Soprano | 2.1 | 368 | 171.7 | 14.0 | 1.9 | %16.8 | %19.8 | oktav kararı 216, kayarak giriş/çıkış 51, zamanlama/hizalama 45, diğer 26, perde kestirim hatası 25, vibrato tepesi 4, kısa nota 1 | 32 |
| Alto | 1.8 | 171 | 94.9 | 13.3 | 0.6 | %10.5 | %11.4 | oktav kararı 72, kayarak giriş/çıkış 53, zamanlama/hizalama 23, diğer 11, perde kestirim hatası 9, kısa nota 3 | 37 |
| Bas | 4.7 | 439 | 92.5 | 9.9 | 3.0 | %10.1 | %8.5 | oktav kararı 169, kayarak giriş/çıkış 100, zamanlama/hizalama 54, bas aralığı 29, diğer 29, perde kestirim hatası 25, akort kayması 20, vibrato tepesi 7, tutarlı sapma (gerçek pes/tiz adayı) 3, kısa nota 3 | 33 |
| S/T* | 1.8 | 248 | 135.7 | 22.4 | 3.8 | %17.4 | %9.2 | kayarak giriş/çıkış 80, oktav kararı 79, zamanlama/hizalama 42, diğer 21, perde kestirim hatası 16, kısa nota 8, tutarlı sapma (gerçek pes/tiz adayı) 2 | 0 |
| **Toplam** | 10.5 | 1226 | 116.6 | 13.5 | 2.5 | %12.7 | %11.3 | oktav kararı 536, kayarak giriş/çıkış 284, zamanlama/hizalama 164, diğer 87, perde kestirim hatası 75, bas aralığı 29, akort kayması 20, kısa nota 15, vibrato tepesi 11, tutarlı sapma (gerçek pes/tiz adayı) 5 | 102 |

Canlı neden payı (toplam yanıp sönme içinde): oktav kararı %43.7, zamanlama/hizalama %13.4, kayarak giriş/çıkış %23.2, vibrato tepesi %0.9, akort kayması %1.6, bas aralığı %2.4, perde kestirim hatası %6.1, kısa nota %1.2, tutarlı sapma (gerçek pes/tiz adayı) %0.4, diğer %7.1

Yanıp sönme uzunluğu (kare = 23 ms): 1 kare 590 (%48.1), 2–4 kare 494 (%40.3), ≥ 5 kare 142 (%11.6)

≥ 200 ms süren yanıp sönmelerin nedenleri: oktav kararı 11, zamanlama/hizalama 4, kayarak giriş/çıkış 2, akort kayması 2, bas aralığı 1, perde kestirim hatası 1, tutarlı sapma (gerçek pes/tiz adayı) 5

Yanıp sönmenin HedefliAkis dalı (neden:dal, en sık 8): oktav kararı:HEDEFLI_BULDU 233, oktav kararı:YIN_KABUL 211, kayarak giriş/çıkış:YIN_KABUL 206, zamanlama/hizalama:YIN_KABUL 96, oktav kararı:YIN_UZAK 92, zamanlama/hizalama:YIN_UZAK 62, kayarak giriş/çıkış:YIN_UZAK 60, diğer:YIN_KABUL 56

### İnsan parametreleri (kör SwiftF0, doğru notalar; ortanca / p90 / p95)

| Parti | Vibratolu uzun nota | Vibrato genliği ±c | Vibrato hızı Hz | Kayarak giriş süresi ms | Giriş derinliği |c| | Alttan / üstten |
|---|---:|---|---|---|---|---|
| Soprano | 1/9 (≥ ±30 c) | 17 / 25 / 29 | 5.4 / 8.0 / 8.2 | 72 / 176 / 206 | 43 / 154 / 264 | 26 / 19 |
| Alto | 0/13 (≥ ±30 c) | 14 / 22 / 23 | 5.5 / 8.3 / 8.6 | 32 / 128 / 198 | 33 / 131 / 202 | 12 / 4 |
| Bas | 3/42 (≥ ±30 c) | 13 / 27 / 31 | 4.6 / 6.9 / 7.8 | 64 / 192 / 309 | 55 / 162 / 223 | 53 / 35 |
| S/T* | 3/6 (≥ ±30 c) | 27 / 53 / 62 | 7.4 / 7.8 / 7.8 | 48 / 144 / 190 | 49 / 118 / 166 | 65 / 32 |

Akort kayması (çekirdek ortancalarının ilk 20 sn → son 20 sn ortancası; 10 sn kayan ortancanın aralığı):

| Kayıt | Parti | İlk 20 sn | Son 20 sn | Kayan ortanca aralığı |
|---|---|---:|---:|---|
| K_z_lc_k_-_Soprano.m4a | Soprano | +18 c | +20 c | +5 … +35 c |
| K_z_lc_k_-_Alto.m4a | Alto | +17 c | +20 c | +6 … +37 c |
| Bisiklet_Bass_yeni.wav | Bas | +0 c | -4 c | -13 … +2 c |
| K_z_lc_klar_Bass_F_rat.mp3 | Bas | +23 c | +40 c | +7 … +49 c |
| Jentends_le_moulin_soprano-tenor.m4a | S/T* | -1 c | -6 c | -18 … +10 c |

## 2. Sentetik külliyat, doğru eş (48 parça): ayrıntılı tablolar

### Söyle sonucu: doğru notada kırmızı, neden × parti (nota sayısı)

| Neden | Soprano | Alto | Tenor | Bas | Toplam | Pay |
|---|---:|---:|---:|---:|---:|---:|
| ünsüz/sessiz kare | 0 | 0 | 0 | 0 | 0 | %0.0 |
| oktav kararı | 0 | 0 | 0 | 1 | 1 | %50.0 |
| zamanlama/hizalama | 0 | 1 | 0 | 0 | 1 | %50.0 |
| kayarak giriş/çıkış | 0 | 0 | 0 | 0 | 0 | %0.0 |
| vibrato tepesi | 0 | 0 | 0 | 0 | 0 | %0.0 |
| akort kayması | 0 | 0 | 0 | 0 | 0 | %0.0 |
| bas aralığı | 0 | 0 | 0 | 0 | 0 | %0.0 |
| perde kestirim hatası | 0 | 0 | 0 | 0 | 0 | %0.0 |
| kısa nota | 0 | 0 | 0 | 0 | 0 | %0.0 |
| tutarlı sapma (gerçek pes/tiz adayı) | 0 | 0 | 0 | 0 | 0 | %0.0 |
| diğer | 0 | 0 | 0 | 0 | 0 | %0.0 |
| **Kırmızı toplam** | 0 | 1 | 0 | 1 | 2 | |
| Haksız kırmızı (değerlendirilen doğru notada) | %0.0 (0/513) | %0.1 (1/736) | %0.0 (0/492) | %0.1 (1/708) | %0.1 (2/2449) | |
| Değerlendirilemedi | %0.0 | %0.0 | %0.2 | %0.6 | %0.2 | |

### Nota süresi (ms) dilimi: doğru notada haksız kırmızı ve nedenler

| Dilim | Nota | Değ. yok | Haksız kırmızı | Başlıca nedenler |
|---|---:|---:|---:|---|
| < 150 | 1 | %0.0 | %0.0 (0) | — |
| 150–250 | 38 | %0.0 | %2.6 (1) | zamanlama/hizalama 1 |
| 250–500 | 558 | %0.4 | %0.2 (1) | oktav kararı 1 |
| > 500 | 1857 | %0.2 | %0.0 (0) | — |

### Tempo (vuruş/dk) dilimi: doğru notada haksız kırmızı ve nedenler

| Dilim | Nota | Değ. yok | Haksız kırmızı | Başlıca nedenler |
|---|---:|---:|---:|---|
| < 90 | 2176 | %0.2 | %0.1 (2) | oktav kararı 1, zamanlama/hizalama 1 |
| 90–120 | 201 | %0.0 | %0.0 (0) | — |
| 120–150 | 59 | %0.0 | %0.0 (0) | — |
| ≥ 150 | 18 | %0.0 | %0.0 (0) | — |

### Ayar varyantları (YALNIZ teşhis; seçim değil): aynı karelerle

| Ayar | Soprano | Alto | Tenor | Bas | Toplam | Değ. yok (toplam) | Gerçek hata notasında kırmızı |
|---|---:|---:|---:|---:|---:|---:|---:|
| ürün (varsayılan) | %0.0 | %0.1 | %0.0 | %0.1 | %0.1 | %0.2 | — |
| vibratoOrtalama=true | %0.0 | %0.1 | %0.0 | %0.1 | %0.1 | %0.2 | — |
| portamentoPay=0,2 | %0.0 | %0.1 | %0.0 | %0.1 | %0.1 | %0.2 | — |
| portamentoPay=0,3 | %0.0 | %0.0 | %0.0 | %0.1 | %0.0 | %0.2 | — |
| ikisi (0,2) | %0.0 | %0.1 | %0.0 | %0.1 | %0.1 | %0.2 | — |

### Kontrol (SembolikKontrolMotoru): doğru notada HATALI

| Yol | Parti | Kayıt (eşlik işaretli) | Eşlenen doğru nota | Değ. yok | HATALI | perde / ritim / eksik nota | Perde kırmızısının dökümü |
|---|---|---:|---:|---:|---:|---|---|
| ürün | Alto | 12 (0) | 734 | %1.0 | %0.1 (1) | 1 / 0 / 0 | Söyle de kırmızı: zamanlama/hizalama 1 |
| ürün | Bas | 12 (0) | 712 | %1.1 | %0.3 (2) | 1 / 0 / 1 | Söyle de kırmızı: oktav kararı 1 |
| ürün | Soprano | 12 (1) | 512 | %9.2 | %3.0 (14) | 14 / 0 / 0 | ≥ 57 c ama Söyle yeşil/sarı 13, eşik 30 c: Söyle sarı bandında (30–57 c) 1 |
| ürün | Tenor | 12 (0) | 491 | %0.8 | %0.6 (3) | 2 / 0 / 1 | ≥ 57 c ama Söyle yeşil/sarı 2 |
| eşlik kapısı kapalı (teşhis) | Soprano | 1 (0) | 44 | %0.0 | %2.3 (1) | 1 / 0 / 0 | eşik 30 c: Söyle sarı bandında (30–57 c) 1 |

### Canlı gösterge: doğru söyleyişte kırmızı yanıp sönme

| Parti | Süre (dk) | Yanıp sönme | /dk | ≥ 100 ms /dk | ≥ 200 ms /dk | Kırmızı kare payı | Gri/sessiz kare payı (değ. yok) | Nedenler (adet) | Hakem dışı notada |
|---|---:|---:|---:|---:|---:|---:|---:|---|---:|
| Soprano | 10.2 | 458 | 44.7 | 4.5 | 1.7 | %4.7 | %7.4 | oktav kararı 236, zamanlama/hizalama 91, vibrato tepesi 71, kayarak giriş/çıkış 50, perde kestirim hatası 10 | 0 |
| Alto | 13.1 | 927 | 70.6 | 13.6 | 6.0 | %10.4 | %8.6 | oktav kararı 511, vibrato tepesi 226, zamanlama/hizalama 130, kayarak giriş/çıkış 37, perde kestirim hatası 20, diğer 3 | 0 |
| Tenor | 9.7 | 799 | 82.1 | 8.9 | 3.4 | %10.1 | %11.9 | oktav kararı 545, vibrato tepesi 132, zamanlama/hizalama 71, kayarak giriş/çıkış 29, perde kestirim hatası 20, diğer 2 | 0 |
| Bas | 11.2 | 777 | 69.5 | 14.3 | 5.1 | %10.2 | %20.7 | oktav kararı 539, vibrato tepesi 142, zamanlama/hizalama 56, kayarak giriş/çıkış 21, perde kestirim hatası 15, bas aralığı 2, diğer 2 | 0 |
| **Toplam** | 44.3 | 2961 | 66.9 | 10.6 | 4.2 | %8.9 | %12.1 | oktav kararı 1831, vibrato tepesi 571, zamanlama/hizalama 348, kayarak giriş/çıkış 137, perde kestirim hatası 65, diğer 7, bas aralığı 2 | 0 |

Canlı neden payı (toplam yanıp sönme içinde): oktav kararı %61.8, zamanlama/hizalama %11.8, kayarak giriş/çıkış %4.6, vibrato tepesi %19.3, bas aralığı %0.1, perde kestirim hatası %2.2, diğer %0.2

Yanıp sönme uzunluğu (kare = 23 ms): 1 kare 1469 (%49.6), 2–4 kare 1021 (%34.5), ≥ 5 kare 471 (%15.9)

≥ 200 ms süren yanıp sönmelerin nedenleri: oktav kararı 183, zamanlama/hizalama 3

Yanıp sönmenin HedefliAkis dalı (neden:dal, en sık 8): oktav kararı:YIN_KABUL 1016, oktav kararı:HEDEFLI_BULDU 478, vibrato tepesi:YIN_KABUL 363, oktav kararı:YIN_UZAK 337, vibrato tepesi:HEDEFLI_BULDU 198, zamanlama/hizalama:YIN_KABUL 170, zamanlama/hizalama:YIN_UZAK 141, kayarak giriş/çıkış:HEDEFLI_BULDU 72

### İnsan parametreleri (kör SwiftF0, doğru notalar; ortanca / p90 / p95)

| Parti | Vibratolu uzun nota | Vibrato genliği ±c | Vibrato hızı Hz | Kayarak giriş süresi ms | Giriş derinliği |c| | Alttan / üstten |
|---|---:|---|---|---|---|---|
| Soprano | 216/335 (≥ ±30 c) | 36 / 50 / 53 | 5.8 / 6.9 / 7.2 | 0 / 32 / 58 | 11 / 40 / 117 | 35 / 47 |
| Alto | 314/492 (≥ ±30 c) | 35 / 54 / 60 | 5.7 / 6.9 / 7.0 | 0 / 16 / 48 | 9 / 31 / 45 | 35 / 43 |
| Tenor | 150/281 (≥ ±30 c) | 31 / 49 / 54 | 6.3 / 7.4 / 7.8 | 0 / 16 / 79 | 9 / 33 / 54 | 34 / 27 |
| Bas | 219/365 (≥ ±30 c) | 33 / 44 / 49 | 5.7 / 7.0 / 7.8 | 0 / 16 / 32 | 10 / 41 / 74 | 92 / 35 |

Akort kayması (çekirdek ortancalarının ilk 20 sn → son 20 sn ortancası; 10 sn kayan ortancanın aralığı):

Üreteç (kulliyat_ses.py Sarkici) parametreleri, parça başına: vibrato derinliği (min+max)/2 ±c, hız, portamento (yalnız legato notada), atak sapması, kayma; yanında bu betiğin ölçtüğü vibrato genliği ortancası (yöntem doğrulaması):

- Soprano: üreteç vibrato ±59 / 61 / 62 c (ölçülen ±34 / 45 / 46 c), hız 5.8 Hz, portamento 91 / 171 / 179 ms, atak sapması 85 / 111 / 111 ms, kayma |c/dk| 17 / 25 / 26 (ortanca / p90 / p95)
- Alto: üreteç vibrato ±54 / 65 / 66 c (ölçülen ±37 / 52 / 54 c), hız 5.6 Hz, portamento 130 / 176 / 183 ms, atak sapması 76 / 104 / 108 ms, kayma |c/dk| 13 / 24 / 25 (ortanca / p90 / p95)
- Tenor: üreteç vibrato ±49 / 66 / 66 c (ölçülen ±29 / 41 / 42 c), hız 6.3 Hz, portamento 90 / 131 / 162 ms, atak sapması 58 / 107 / 109 ms, kayma |c/dk| 17 / 29 / 29 (ortanca / p90 / p95)
- Bas: üreteç vibrato ±47 / 58 / 60 c (ölçülen ±33 / 38 / 41 c), hız 5.3 Hz, portamento 136 / 175 / 177 ms, atak sapması 61 / 110 / 113 ms, kayma |c/dk| 21 / 24 / 24 (ortanca / p90 / p95)

- Soprano (12 parça): |son − ilk| ortanca 4 c, p90 9 c; kayan ortanca aralığı ortanca 14 c
- Alto (12 parça): |son − ilk| ortanca 5 c, p90 18 c; kayan ortanca aralığı ortanca 13 c
- Tenor (12 parça): |son − ilk| ortanca 8 c, p90 12 c; kayan ortanca aralığı ortanca 17 c
- Bas (12 parça): |son − ilk| ortanca 8 c, p90 17 c; kayan ortanca aralığı ortanca 17 c

## Gerçek ve sentetik farkı: §2'deki "sentetik iyimser" iddiası

| Ölçü | Gerçek | Sentetik | Sonuç |
|---|---|---|---|
| Söyle sonucu haksız kırmızı | %4,5 (Bas %6,9) | %0,1 (Bas %0,1) | **Doğrulandı:** sentetik ≈ 45 kat iyimser (X5'teki ~25 kattan da büyük) |
| Söyle değerlendirilemedi | %5,5 (Bas %12,3) | %0,2 | Doğrulandı: gerçek Bas %10 sınırını aşıyor |
| Kontrol (ürün) | %100 gri (eşlik yanlış algılanıyor) | %0,8 kırmızı, %2,7 gri | Doğrulandı: sentetik, Kontrol'ün gerçek seste hiç çalışmadığını gizliyor |
| Canlı yanıp sönme / dk | 116,6 | 66,9 | Kısmen: toplamda 1,7 kat iyimser; ≥ 200 ms sürenlerde sentetik daha kötü (4,2 ve 2,5) |
| Vibrato genliği (ölçülen, ortanca) | ±13–27 c | ±29–37 c (üreteç ±47–59) | **Çürütüldü:** külliyatın sentetiği gerçekten daha çok vibratolu; "insanda ±50–100 c" bu 5 koristte yok |
| Vibratolu (≥ ±30 c) uzun nota payı | %10 (7/70) | %61 (899/1 473) | Çürütüldü (yukarıdaki gibi) |
| Kayarak giriş süresi (ortanca / p95) | 32–72 / 190–309 ms | 0 / 32–79 ms | **Doğrulandı:** sentetikte kayarak giriş yok denecek kadar az |
| Kayarak giriş derinliği (ortanca / p95) | 33–55 / 166–264 c | 9–11 / 45–117 c | Doğrulandı |
| Akort kayması | Kızılcıklar Bass +23 → +40 c (kayan ortanca +7…+49 c); Kızılcık S/A sabit ≈ +18…+20 c (+5…+37 c) | \|son − ilk\| ortanca 4–8 c (üreteç 13–21 c/dk) | **Doğrulandı:** "+25 → +50 c" iddiası ölçülen +23 → +40 c, tepe +49 c ile uyumlu |
| Haksız kırmızının nedeni | geçiş, kestirim, oktav, bas, akort | 2 nota (oktav 1, zamanlama 1) | Sentetik gerçek nedenleri üretmiyor |

**Vibrato ölçümünün doğrulaması.** Aynı ölçüm sentetikte üretecin bildiği derinliğin ≈ 0,64'ünü okuyor (S 34/59,
A 37/54, T 29/49, B 33/47). Fark oda yankısı ve SwiftF0 penceresinden kaynaklanıyor olabilir. Gerçek değerler bu
katsayıyla düzeltilse bile ortanca ±20–42 c, p95 ±36–97 c çıkıyor (±97 yalnız J'entends S/T\*). §2'nin vibrato
öncülü bu kayıtlarda geçerli değil. Gerçekte haksız kırmızının nedeni de vibrato değil: Söyle'de 0, canlıda %1 pay.

**Tempo.** Gerçek kayıtlarda yalnız iki tempo dilimi var (J'entends 96, öbürleri 133–148 dörtlük/dk). İki dilimde haksız
kırmızı birbirine yakın (%4,2 ve %4,6). Tempo etkisi için veri yetersiz. **Süre.** Haksız kırmızının üçte ikisi
150–250 ms'lik notalarda (%7,3; değerlendirilemedi %8,4). 150 ms altındaki notalar kontur yoluna gidiyor ve hiç
kırmızı olmadı (132 nota, %0).

## Ayar varyantları (yalnız teşhis; seçim yapılmadı)

- `vibratoOrtalama=true` hiçbir şeyi değiştirmiyor, çünkü bu ayar `Scoring.kt` içinde tanımlı ama hiçbir yerde
  okunmuyor (ölü ayar). Gerçekte ve sentetikte sonuçlar bit bit aynı.
- `portamentoPay=0,2`: gerçekte haksız kırmızı %4,5 → %4,7 (S %3,9 → %3,3, A %1,6 → %2,0, Bas aynı, S/T\* %4,2 → %5,3).
  `0,3`: %6,2 (Bas %10,1). Kenar payı genişleyince pencerede daha az kare kalıyor ve kestirim gürültüsü baskınlaşıyor.
  Gerçek hata notalarında (KAYIT_SAPMASI) kırmızı 14/29 → 14/29 (0,2) ve 12/29 (0,3). Bu varsayılan kapalı ayarlar
  haksız kırmızıyı azaltmıyor. A yöntemi sabit oranlı pay yerine uyarlamalı sabitlenme kullanmalı.

## Hangi yöntem en büyük payı hedefliyor (A–E)

| Yer | Pay | Yöntem |
|---|---|---|
| Canlı gösterge, 116,6/dk | oktav sıçraması %44 + geçiş %37 + kestirim %6 (yanıp sönmelerin %88'i < 100 ms) | **D** (kısa süreli algısal perde, ≥ 200 ms histerezis, sabitlenme öncesi kırmızı yok) neredeyse hepsini hedefliyor. Hesap: yalnız ≥ 200 ms süren kırmızılar kalsa 2,5/dk olur (hedef ≤ 1). Kalanın nedenleri oktav 11, tutarlı sapma 5, zamanlama 4, akort 2, kayarak 2, bas 1, kestirim 1. Oktav sıçramaları `HedefliAkis`'in `YIN_KABUL` dalından (YIN'in ±12 yarım ses kabulü oktav kaymış değeri olduğu gibi geçiriyor) ve `HEDEFLI_BULDU` dalından geliyor. Bu yüzden D'nin canlı oktav kararını da içermesi gerekiyor. |
| Söyle sonucu, %4,5 | kestirim %26 + kayarak %18 + zamanlama %12 + vibrato 0 | **A** (sabitlenme + çekirdek; kestirim yayılımının ve kayarak girişin çoğu, en çok ≈ %44), sonra **B** (%12 ve ayrı satırdaki HIZALAMA_HATASI notalarının 14 kırmızısı) |
| Söyle sonucu | bas %9 (Bas partisinde haksız %6,9, değerlendirilemedi %12,3) | **E** |
| Söyle sonucu | akort %5 (Kızılcıklar Bass) | **C** |
| Söyle sonucu | oktav %18 | A–E'nin hiçbiri doğrudan hedeflemiyor (Söyle oktav adımı K-069). Açık bir boşluk |
| Söyle sonucu | tutarlı sapma %11 | Düzeltilmemeli: iki kestirici de ≥ 57 c gösteriyor, gerçek pes/tiz olabilir. Hakem bu notalarda cent düzeyinde yeniden etiketlemeli |
| Kontrol | gerçek kayıtta %100 gri | A–E dışında: Kontrol'ün eşlik algısı (EslikAlgisi, eşik 0,08) tek sesli insan sesini eşlikli sayıyor (Y-47 ile aynı kök: vibrato/yankı "yabancı" görünüyor). Kapı kapatılınca %28,4 kırmızı: 30–57 c bandı (Kontrol perde eşiği 30 c, Söyle 57 c) ve Kontrol'ün kendi perde/ton kestirimi. Burada **A** ve **C** ortak çekirdekle hedefleniyor |

Toplam hacme göre en büyük payı **D** hedefliyor. Söyle sonucunda en büyük pay **A**'da, ardından B ve E geliyor.
Kontrol için A–E'den önce eşlik algısının gerçek seste yanlış alarmı giderilmeli. Bu, ön-kayıtlı ayrı bir iş olarak
DEVIR'e önerilir.

## Sınırlar

- Gerçek veri 5 kayıt ve 4 koristten ibaret. Tenor yok (S/T\* kaydı hakemsiz). Bulgular yönü gösteriyor, ölçüt yerine geçmez.
- Söyle'deki zamanlama payı alt sınırdır: burada notalar kayda hizalandı, gerçek Söyle'de eşlik zamanı kullanılır.
- Neden kuralları elle konmuş eşiklerle çalışır (bu belgede yazılı). Tek bir notada birden çok neden olabilir; tabloda yalnız ilk tutan neden sayıldı.
- Kayıtlar ve kayıttan türetilen dökümler commit edilmedi. Bu belgedeki sayılar yeniden üretilebilir:
  `INSAN_TESHIS=gercek|sentetik INSAN_TESHIS_CIKTI=<dizin> [INSAN_TESHIS_PARTI_BASI=12] scripts/agir_is.sh ./gradlew :core:jvmTest --tests com.notauyumu.core.InsanDogrusuTeshisTest --rerun`,
  ardından `python3 -I scripts/insan_dogrusu_teshis.py <dizin>`.
