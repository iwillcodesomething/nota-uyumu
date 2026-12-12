# K-116 ön-kayıt: kısık söyleyişte ses türü kapısına düzey dengeleme

Tarih: 12.12.2026. Bu belge ölçümden önce yazıldı ve ölçümden önce işlendi.

## Gözlem (keşif, ürün değişmeden)

`PuanlamaKabulTest`'e ölçüt dışı ek senaryolar (`KABUL_EK=1`) eklendi; dev tohum 0–1:

| Senaryo | Kabul | Gri | Yakalama |
|---|---|---|---|
| dinamik (cümleden cümleye 0 ile −24 dB, uzun notada ±6 dB) | %82,0 | %17,4 | %90,6 |
| kısık12 (baştan sona −12 dB) | %95,9 | %3,4 | %93,8 |
| kısık20 (baştan sona −20 dB) | %55,9 | %43,9 | %62,5 |
| yüksek6 (baştan sona +6 dB) | %98,4 | %0,9 | %100 |

Dinamik senaryosunda grinin 76/77'si `DEG_YOK_ARKAPLAN`; ses türü kapısı kapatıldığında (`KABUL_KAPI=kapali`) gri %0,2'ye
iniyor. Neden: kapının sınıflandırıcısı (mn04, log-mel) mutlak düzeye duyarlı; kısık söylenen koro sesini "korist sesi değil"
sayıyor ve sonuç ekranı koriste yanlışlıkla "sessiz bir yerde çalış" diyor. Koroda pp pasajlar olağan, telefonların mikrofon
duyarlılığı da farklı.

## Yöntem (tek aday)

Yalnız kapıya giden ses (perde ölçümü değil) kısa süreli düzeyine göre yükseltilir: 0,5 sn pencere RMS'i (0,1 sn adım,
doğrusal ara değer) hedef −25 dBFS'nin altındaysa kazanç = hedef / RMS, en çok +24 dB; hiçbir zaman kısılmaz. Hedefin
üstündeki kayıtlar değişmez. Bayrak `X2Ayarlari.duzeyDengele`; ölçütler tutarsa varsayılan açık.

Hedef ve sınır ölçümden önce seçildi (sentetik ses normal düzeyde −15…−24 dBFS; hedef bunun altında ki normal kayıtlar
değişmesin). Ölçümden sonra değiştirilmez.

## Ölçüt (hepsi tutmalı; dev 0–1 ve held-out 10–11 ayrı ayrı)

1. dinamik: gri ≤ %5, kabul ≥ %95, yakalama ≥ %90, haksız kırmızı ≤ %2.
2. kısık20: gri ≤ %5, kabul ≥ %95, yakalama ≥ %90.
3. Altı temel senaryo: hiçbir satırda kabul, yakalama ya da taşma 1 notadan fazla kötüleşmez; `GERILEME` tabanı tutar.
4. Kapı ve hoparlör testleri (`SiniflandiriciKapiTest`, `HoparlorKapisiTest`, `HoparlorDeneyiTest`, `EsliksizTest` ve tam
   `:core:jvmTest`) beklenti değişmeden yeşil.

Tutmazsa kod geri alınır, YASAKLI'ya yazılır.

## Sonuç

Dev tohum 0–1, bayrak açık (ek senaryolarda kapalı değerler yukarıdaki gözlem tablosu):

| Senaryo | Kabul | Gri | Yakalama |
|---|---|---|---|
| dinamik | %82,0 → %91,1 | %17,4 → %8,2 | %90,6 → %100 |
| kısık12 | %95,9 → %94,6 | %3,4 → %4,8 | %93,8 → %87,5 |
| kısık20 | %55,9 → %90,0 | %43,9 → %9,3 | %62,5 → %87,5 |

Ölçüt 1 ve 2 dev'de tutmadı (gri > %5, kabul < %95); kısık12 kötüleşti. Held-out harcanmadı, temel senaryo karşılaştırması
yapılmadı. Kod geri alındı (YASAKLI Y-241). Olası kök (ölçülmedi): sessiz aralıklar da +24 dB yükseltildiği için kapının 1 sn
pencerelerine cümle başı ve sonunda yükseltilmiş taban gürültüsü giriyor.
