# K-124 ön-kayıt: Söyle sonrası kapının sözlü hızlı söyleyişi konuşma sanması (14.12.2026)

## Neden
Ekrem (S25+, kulaklık, sessiz oda, deneme.565/567, 150 vuruş/dk sözlü parça): Söyle sonrası "Arka planda konuşma ya da
başka bir ses vardı; puan verilmedi" (`kapi_puan_yok`, `PuanYokNedeni.KAPI`). Ayrıca hızlı notalarda doğru söylese de
yetişemediğini söylüyor (bu ön-kaydın kapsamı dışında, K-125).

Tanı (sentetik, geçici test, commit edilmedi): ünlüyle söyleyişte mn04 kapısı karelerin %0–8'ini eler. Nota başlarına
ünsüz (sürtünmeli 50–110 ms ya da patlamalı 15–30 ms) eklenince %22–49'unu eler; değerlendirilen oran 0,51'e iner.
Sızıntı ve gürültü etkisiz. Çıkarım: kapı (scripts/x2_kulliyat.py) yalnız ünlüyle söyleyen sentetik korist ile eğitildi;
"konuşma" sınıfı 0,12–0,28 sn heceler, ünsüzlü ve perdesi ızgaranın dışında. Hızlı sözlü söyleyiş buna benziyor.

## Ölçüm düzeneği
- `InsanSesi.Ayar.soz` (yeni, varsayılan 0 → eski ses bit bit aynı): nota başına ünsüz (sürtünmeli ya da patlamalı).
- `PuanlamaKabulTest` ek senaryolar (`KABUL_EK=1`): `sozlu` (120/150 vuruş/dk, kısa oranı 0,75, soz 1,0) ve
  `sozlu-orta` (72/96, 0,4, soz 1,0). Satırda `puanYok` (puan gösterilmeyen doğru kayıt) ve `kapiGri` (kapı yüzünden
  değerlendirilemeyen oran) raporlanır. `KABUL_UYUM=0` adayı kapatır, `KABUL_KAPI=kapali` kapıyı kapatır.
- `KapiPartiUyumuTest` (yeni, gerçek sınıflandırıcıyla, 4 parti × 4 tohum, `KAPI_TOHUM_BAS`): konuşma vekili
  (x2_kulliyat konuşmasının Kotlin karşılığı) ile üç durum.

## Aday (dev'de seçildi, held-out'tan önce donduruldu): `KapiPartiUyumu`
Kapının kapattığı kare, kapı öncesi ölçümüyle (`PitchSample.kapiOncesi`) geri gelir, eğer:
1. yazılı bir notanın içindeyse (susta değil);
2. ya nota eşleşiyor (ölçülmüş karelerinin ≥ %50'si hedefe oktav katlanmış ±50 c) ve kare hedefe ±50 c yakın;
   ya da nota eşleşmiyor, iki komşusu eşleşmemiş değil ve en az biri eşleşiyor (yanlış söylenen nota: bütün kareleri,
   R-5: hata gizlenmez);
3. ±2 sn penceredeki öbür notalardan (karenin kendi notası sayılmaz) en az 4'ü bilinir ve ≥ %60'ı eşleşir; ayrıca
   önde ve arkada ayrı ayrı (en az 2 nota bilinen yanda) ≥ %60.

Ürün ayarı `X2Ayar.URUN.partiUyumu = true`; yalnız genel (HedefliOlcer) yolda ve kapı açıkken.

Dev (tohum 0–1 kabul, 0–3 uyum testi):

| Aday | sozlu kabul | yakalama | taşma | puanYok | kapiGri | sozlu-orta kabul | söyle-sus kırmızı | konuşma5 haksız |
|---|---|---|---|---|---|---|---|---|
| Kapı, uyum yok (bugün) | %51,8 | %43,8 | %3,1 | 3/8 | 0,423 | %83,9 | 40 | 53 |
| Kapı yok | %98,6 | %90,6 | %7,9 | — | — | — | — | — |
| v1: bütün kareler, %60, tek pencere | %98,2 | %90,6 | %7,9 | 0/8 | — | %98,2 | 41 | 62 (ölçüt dışı) |
| hedefe yakın kare, iki yan, %75 | %96,7 | %65,6 | %6,3 | 0/8 | 0,026 | %97,3 | 45 (ölçüt dışı) | 53 |
| + kendi notası sayılmaz, %75 | %94,2 | %75,0 | %6,3 | 0/8 | 0,049 | %95,9 | — | — |
| + %60 | %97,1 | %78,1 | %7,8 | 0/8 | 0,016 | %96,8 | — | — |
| **+ komşu "eşleşmemiş değil" (seçilen)** | **%97,6** | **%84,4** | **%9,5** | **0/8** | **0,011** | **%96,8** | **40** | **56** |

Seçilen adayda söyle-sus konuşma bölgesinde geri gelen kare ve sus-konuşma geri gelen kare dev'de 0.

## Ölçütler (held-out, bir kez; gevşetilmez)
Held-out: `PuanlamaKabulTest` `KABUL_TOHUM_BAS=10` (`KABUL_EK=1`, `sozlu` ve `sozlu-orta`); karşılaştırma için aynı
tohumlarda `KABUL_UYUM=0` ve `KABUL_KAPI=kapali`. `KapiPartiUyumuTest` `KAPI_TOHUM_BAS=10`.

1. `sozlu` puanYok 0/8 ve kapiGri ≤ 0,05.
2. `sozlu` kabul ≥ %95 ve `sozlu-orta` kabul ≥ %95.
3. `sozlu` yakalama ≥ aynı tohumlarda uyum kapalı yakalama; `sozlu-orta` yakalama ≥ uyum kapalı yakalama.
4. `sozlu` taşma ≤ aynı tohumlarda kapısız taşma + 3,2 puan (bir nota); `sozlu-orta` taşma ≤ uyum kapalı + 3,2 puan.
5. `KapiPartiUyumuTest` üç testi geçer: korist hiç söylemezken geri gelen kare artışı ≤ ölçülen karelerin %1'i ve puan
   verilen kayıt sayısı aynı; korist susunca konuşma bölgesinde geri gelen kare ≤ %1 ve kırmızı artışı ≤ notaların %1'i;
   −5 dB konuşma altında haksız kırmızı artışı ≤ notaların %1'i.
6. Varsayılan `PuanlamaKabulTest` (tohum 0–1, ana senaryolar) gerileme tabanını geçer ve `SoyleSonrasiOlcumJvmTest` yeşil.

Biri tutmazsa aday geri alınır ve YASAKLI-YONTEMLER'e yazılır. Tutarsa iddia yalnız sentetik ölçümle sınırlı yazılır:
gerçek sözlü kayıtta (Ekrem'in S25+ denemesi) doğrulanmadı.

## Sonuç (held-out, 14.12.2026, bir kez)
Tohum 10–11 (kabul), 10–13 (uyum testi). Altı ölçütün hepsi tuttu; aday ürüne girdi.

| Ölçüm | Aday | Uyum kapalı (bugünkü ürün) | Kapı kapalı | Ölçüt |
|---|---|---|---|---|
| sozlu puanYok | 0/8 | 2/8 | 0/8 | 0/8 ✓ |
| sozlu kapiGri | 0,015 | 0,303 | 0 | ≤ 0,05 ✓ |
| sozlu kabul | %97,6 | %61,8 | %99,3 | ≥ %95 ✓ |
| sozlu yakalama | %87,5 | %62,5 | %96,9 | ≥ uyum kapalı ✓ |
| sozlu taşma | %10,9 | %9,4 | %9,4 | ≤ kapısız + 3,2 = %12,6 ✓ |
| sozlu-orta kabul | %95,2 | %88,9 | — | ≥ %95 ✓ |
| sozlu-orta yakalama | %100 | %90,6 | — | ≥ uyum kapalı ✓ |
| sozlu-orta taşma | %0 | %0 | — | ≤ %3,2 ✓ |

`KapiPartiUyumuTest` (held-out): korist hiç söylemezken kapıdan geçen kare 406 → 406, puan verilen kayıt 0/16 → 0/16;
söyleyip susunca konuşma bölgesinde geri gelen kare 0/2739, kırmızı 34 → 34; −5 dB konuşma altında haksız kırmızı
67 → 65, doğru sayılan 603 → 764. Varsayılan `PuanlamaKabulTest` (tohum 0–1): kabul %99,1, gri %0,6, yakalama %97,9,
taşma %1,05, puanYok her senaryoda 0/8; `SoyleSonrasiOlcumJvmTest` yeşil.

Sınırlar: ölçüm tamamen sentetik (ünsüz vekili ve konuşma vekili). Ekrem'in gerçek kaydında doğrulanmadı. Kapı kapalıya
göre sözlü hızlı parçada yanlış nota yakalama hâlâ ≈ 9 puan düşük (kapı bazı yanlış notaların karelerini hâlâ eliyor);
kapının kendisini sözlü söyleyişle yeniden eğitmek ayrı bir iş.
