# K-130 ön-kayıt: Baştan sona kısık söyleyişte ses türü kapısının doğru notaları griye çevirmesi (15.12.2026)

## Neden
Açık iş "pp notalar gri" (DURUM). K-124 sonrası ürünle yeniden ölçüldü (`PuanlamaKabulTest`, `KABUL_EK=1`, tohum 0–1):
dinamik gri %2,3 (eski %17,4), kısık12 %1,1, kısık20 %7,3 (eski %43,9); kısık20 kabul %91,4 < %95, yakalama %90,6.
Kalan gri kapıdan (`kapiGri` kısık20 0,099); en çok Alto (%10,8) ve Tenor (%11,3). Telefon uzak ya da yumuşak sesli
korist için baştan sona kısık kayıt sık bir durum.

## Önceki deneme ve fark (YASAKLI Y-242)
K-117 aynı soruna yerel tepe zarfı kazancı (±0,75 sn) uyguladı; K-124'ten önceki üründe dinamik ölçütü tutmadı.
Bu oturumda aynı yerel zarf K-124 sonrası üründe dev'de yeniden ölçüldü: kısık20 gri %0,9, ama gür kayıtta da cümle
kenarlarını yükseltiyor: giris150 Soprano 3 doğru nota griye döndü, nefes Alto 2, sözlü-orta yakalama %96,9 → %90,6.
Bu yüzden aday farklı: bütün kayda **tek** kazanç; yeterince gür kayıtta kazanç 1, ses bit bit aynı.

## Aday (dev'de seçildi, held-out'tan önce donduruldu): `DuzeyDengeleme`, `X2Ayarlari.duzeyDengele`
Kapıya (yalnız ses türü sınıflandırıcısına, `SoyleSonrasiOlcum.kapi`) giden ses: 0,1 sn pencere, 0,05 sn adım RMS'lerinin
en büyüğü −20 dBFS'ye çekilir; kazanç 0 ile +24 dB arası (yalnız yükseltir). Perde ölçümü (SwiftF0) değişmez.
Hedef −26 dBFS de denendi (dev): kısık20 gri %4,6, dinamik gri %2,7; daha kötü, seçilmedi.

Dev (tohum 0–1, `KABUL_EK=1`; kapalı → aday):

| Senaryo | Kabul | Gri | Yakalama | Taşma |
|---|---|---|---|---|
| temel, vibrato, giris150, hizli, nefes, uzun-dusus, yuksek6, sozlu, sozlu-orta | aynı | aynı | aynı | aynı |
| dinamik | %96,6 → %95,9 | %2,3 → %3,0 | %96,9 → %100 | %0 → %0 |
| kisik12 | %97,95 → %98,2 | %1,1 → %0,9 | %100 → %100 | %0 → %0 |
| kisik20 | %91,4 → %97,7 | %7,3 → %1,4 | %90,6 → %100 | %0 → %0 |

Bilinen bedel: dinamikte (cümleden cümleye 0 ile −24 dB) 3 doğru nota griye dönüyor (Soprano %0,9 → %3,6); kapı küçük
kazançta da düzeye duyarlı. Ölçüt 2 bunu sınırlar.

## Ölçütler (held-out, bir kez; gevşetilmez)
Held-out: `PuanlamaKabulTest` `KABUL_EK=1 KABUL_TOHUM_BAS=40` (tohum 40–41, hiç kullanılmadı), aday (`KABUL_DUZEY=1`)
ve kapalı (`KABUL_DUZEY=0`) aynı tohumlarda.

1. kisik20: gri ≤ %3, kabul ≥ %95, yakalama ≥ %90.
2. dinamik: gri ≤ %5, kabul ≥ %95, yakalama ≥ kapalı yakalama.
3. kisik12: kabul ≥ kapalı kabul − 1 nota, yakalama ≥ kapalı.
4. Öbür dokuz senaryo: her biri kabul, gri, yakalama, taşma kapalıyla aynı ya da daha iyi (en çok 1 nota geri).
5. Her senaryoda haksız kırmızı ≤ kapalı + 1 nota (kırmızı gizlenmez, R-5).
6. Ürün ayarı açıkken bütün `:core:jvmTest` ve `:core:jsTest` yeşil (KapiPartiUyumuTest dahil: korist söylemezken
   konuşma kapıdan geçmemeli).

Biri tutmazsa aday geri alınır ve YASAKLI-YONTEMLER'e yazılır. Tutarsa iddia yalnız sentetik ölçümle sınırlı yazılır:
gerçek kısık kayıtta (S25+) doğrulanmadı; telefonun kendi kazanç denetimi (AGC) de ölçülmedi.

## Sonuç (held-out tohum 40–41, bir kez; 15.12.2026)

| Senaryo | Kabul | Gri | Yakalama | Taşma |
|---|---|---|---|---|
| kisik20 | %92,7 → %97,4 | %7,0 → %2,3 | %93,8 → %96,9 | %0 → %0 |
| kisik12 | %98,6 → %98,8 | %1,2 → %0,9 | %100 → %100 | %0 → %0 |
| dinamik | %96,0 → %96,0 | %3,75 → %3,75 | %96,9 → %96,9 | %0 → %0 |
| öbür dokuz senaryo | aynı | aynı | aynı | aynı |

Haksız kırmızı her senaryo × partide kapalıyla aynı. Ölçüt 1–5 tuttu (dinamikte dev'deki 3 notalık bedel held-out'ta
çıkmadı; en gür cümle hedefe ulaştığı için kazanç 1). Ölçüt 6 (ürün ayarı açık, bütün `:core:jvmTest` ve `:core:jsTest`)
aşağıda.

Ölçüt 6: ürün ayarı açıkken `:core:jvmTest` 762 test, yalnız `OmrModelTest` düştü (bu ortamda git dışı OMR model dosyası
yok; bilinen, OGRENILENLER 04.12; CI'da koşar); `KapiPartiUyumuTest` ve `SoyleSonrasiOlcumJvmTest` dahil öbürleri yeşil.
`:core:jsTest` 449/449. Altı ölçüt tuttu; `X2Ayar.DUZEY_DENGELE = true`.
