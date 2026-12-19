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
