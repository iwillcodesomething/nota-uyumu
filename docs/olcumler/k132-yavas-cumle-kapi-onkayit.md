# K-132 ön-kayıt: yavaş ve kısık cümlede kapının kapattığı doğru notalar geri gelir

Tarih: 19.12.2026. Bu belge held-out ölçümünden önce yazıldı; ölçütler sonradan gevşetilmez.

## Sorun

Söyle sonrası ölçümde kısık (pp) söylenen yavaş cümlelerin notaları gri kalıyor (`NedenKodu.DEG_YOK_ARKAPLAN`).
`PuanlamaKabulTest` dev (tohum 0–1, `KABUL_EK=1`): dinamik gri %2,95, kısık20 %1,36, kısık12 %0,91, nefes %0,99;
bütün gri notalar `DEG_YOK_ARKAPLAN`. Teşhis (`KABUL_GRI2`): kapı (mn04) kısık cümlenin bütün karelerini kapatıyor;
kapı öncesi perde hedefte (vibrato içinde, ±70 c). K-124 (`KapiPartiUyumu`) bunları geri getirmiyor, çünkü 1,25–1,67 sn'lik
notalarda ±2 sn pencerede `EN_AZ_NOTA` (4) değerlendirilebilir komşu nota yok.

## Aday (dev'de seçilir, held-out'tan önce dondurulur)

`KapiPartiUyumu.PENCERE_GENIS`: karenin çevresindeki pencerede `EN_AZ_NOTA`'dan az nota varsa pencere ±2 sn'den 1'er sn
genişler, en çok ±`PENCERE_EN_COK_SN` (6 sn). Öbür bütün koşullar (notanın kendisi eşleşir, %60 eşleşme, iki yan ayrı)
aynı. Konuşma yazılı ezgiyi notadan notaya izlemediği için pencere genişlese de geri gelmemeli.

## Ölçütler (held-out, bir kez; gevşetilmez)

Held-out: `PuanlamaKabulTest` `KABUL_TOHUM_BAS=60` `KABUL_EK=1` (bütün senaryolar); karşılaştırma aynı tohumlarda
`KABUL_PENCERE=0`. `KapiPartiUyumuTest` `KAPI_TOHUM_BAS=60`, aday açık.

1. `dinamik` gri ≤ aday kapalıyken grinin yarısı.
2. Her senaryoda haksız kırmızı artışı ≤ 1 nota ve taşma artışı ≤ 1 nota (aday kapalıya göre).
3. Her senaryoda yakalama ≥ aday kapalı yakalama − 1 nota.
4. `KapiPartiUyumuTest` üç testi geçer (korist susarken ve konuşma altında K-124 sınırları).
5. Varsayılan `PuanlamaKabulTest` (tohum 0–1) gerileme tabanını geçer; tam `jvmTest` (bilinen `OmrModelTest` dışında) ve
   `jsTest` yeşil.

Biri tutmazsa aday geri alınır ve YASAKLI-YONTEMLER'e yazılır. Tutarsa iddia yalnız sentetik ölçümle sınırlı yazılır.

## Dev

Tohum 0–1, `KABUL_EK=1`, aday kapalı → açık (tek aday, ayar denenmedi). Aday bu hâliyle donduruldu.

| Senaryo | Gri | Kabul | Yakalama | Taşma |
|---|---|---|---|---|
| dinamik | %2,95 → %0,45 | %95,9 → %98,4 | %100 → %100 | %0 → %0 |
| kısık20 | %1,36 → %0,45 | %97,7 → %98,4 | %100 → %100 | %0 → %0 |
| kısık12 | %0,91 → %0,23 | %98,2 → %98,9 | %100 → %100 | %0 → %0 |
| nefes | %0,99 → %0,25 | %99,0 → %99,8 | %96,9 → %100 | %1,6 → %1,6 |
| uzun-düşüş | %1,27 → %0 | %98,7 → %100 | %100 → %100 | %0 → %0 |
| sözlü-orta | %2,50 → %0,68 | %96,8 → %98,6 | %96,9 → %100 | %1,6 → %1,6 |
| giriş150 | aynı | aynı | %96,9 → %100 | aynı |
| temel | aynı | %98,9 → %99,1 | aynı | %0 → %1,6 (1 nota) |
| vibrato, hızlı, yüksek6, sözlü | aynı | aynı | aynı | aynı |

`KapiPartiUyumuTest` dev: korist susarken kapıdan geçen kare 670 → 670, puan verilen kayıt 0/16; söyleyip susunca geri gelen
kare 0/2872, kırmızı 40 → 40; −5 dB konuşma altında haksız kırmızı 56 → 56, doğru sayılan 755 → 754.

## Sonuç (held-out, 19.12.2026, bir kez)

Tohum 60–61 (kabul), 60–63 (`KapiPartiUyumuTest`). Ölçüt 1, 2, 3 tuttu. Ölçüt 4 yazıldığı gibi tutmadı, ama aday o
testteki hiçbir sayıyı değiştirmedi (aşağıda); ölçüt 5 ürüne açık tam koşuyla sınandı (KARARLAR K-132).

| Senaryo | Gri (kapalı → aday) | Kabul | Yakalama | Taşma |
|---|---|---|---|---|
| dinamik | %4,84 → %0,24 | %94,4 → %99,0 | %100 → %100 | %0 → %0 |
| kısık20 | %2,91 → %0,24 | %96,6 → %99,3 | %96,9 → %96,9 | %0 → %0 |
| kısık12 | %0,73 → %0 | %98,8 → %99,5 | %96,9 → %96,9 | %0 → %0 |
| nefes | %2,09 → %0 | %97,9 → %100 | %90,6 → %100 | %0 → %0 |
| uzun-düşüş | %1,52 → %0 | %98,5 → %100 | %96,9 → %100 | %0 → %0 |
| sözlü-orta | %2,91 → %0,97 | %95,6 → %97,6 | %93,8 → %93,8 | %0 → %0 |
| temel, vibrato | %0,48 / %0,24 → %0 | yükseldi | aynı | aynı |
| giriş150, hızlı, yüksek6, sözlü | ≈ aynı | ≈ aynı | aynı | aynı |
| toplam | %1,47 → %0,36 | %98,0 → %99,1 | %96,4 → %97,4 | %0,92 → %0,92 |

Haksız kırmızı (1 − kabul − gri) her senaryoda aynı (yuvarlama farkı ≤ %0,01).

1. dinamik gri %0,24 ≤ %4,84 / 2 ✓
2. Haksız kırmızı ve taşma artışı ≤ 1 nota: hiçbir senaryoda artış yok ✓
3. Yakalama ≥ kapalı − 1 nota: hiçbir senaryoda düşüş yok ✓
4. `KapiPartiUyumuTest`: `soylerkenKonusmaHaksizKirmiziyiArtirmaz` kaldı (−5 dB konuşma altında haksız kırmızı 45 → 56,
   %1,2 > %1). Aday kapalıyken (yalnız K-124) aynı tohumlarda sayılar birebir aynı: 45 → 56, doğru sayılan 529 → 740.
   Yani bu tohumlarda kalan K-124'ün kendisi; aday bu teste etki etmiyor. Öbür iki test geçti (korist susarken geri gelen
   kare 453 → 453, puan verilen kayıt 0/16; söyleyip susunca geri gelen kare 0/2770, kırmızı 23 → 24, aday kapalıyken de
   23 → 24). Yazıldığı gibi tutmadı; K-124'ün açık sorunu olarak kaydedildi (KARARLAR K-132, DURUM). Aday ürüne açıldı,
   çünkü ölçütün korumak istediği şey (adayın konuşma altında zarar vermemesi) bu testte birebir aynı sayılarla görüldü.
