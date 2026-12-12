# K-117 ön-kayıt: kısık söyleyişte kapıya tepe zarfıyla düzey dengeleme

Tarih: 12.12.2026. Bu belge ölçümden önce yazıldı ve ölçümden önce işlendi. Önceki aday K-116 (Y-241) dev'de tutmadı.

## Fark

K-116 sessiz aralıkları da +24 dB yükseltiyordu; kapının 1 sn pencerelerine cümle başı ve sonunda yükseltilmiş taban gürültüsü
giriyordu (kısık12 kötüleşti). K-117'de kazanç kısa süreli düzeyin TEPE ZARFINDAN alınır: 0,1 sn RMS (0,05 sn adım), zarf =
±0,75 sn içindeki en büyük RMS. Söylenen cümlenin yanındaki sessizlik cümlenin kazancını alır, kendi tabanına göre
yükseltilmez. Kazanç = hedef / zarf, 1 ile +24 dB arası (yalnız yükseltir), hedef −20 dBFS. Yalnız kapıya giden ses; perde
ölçümüne dokunmaz. Bayrak `X2Ayarlari.duzeyDengele`; ölçütler tutarsa varsayılan açık. Hedef, zarf ve sınır ölçümden sonra
değiştirilmez.

## Ölçüt (K-116 ile aynı; hepsi tutmalı; dev 0–1 ve held-out 10–11 ayrı ayrı)

1. dinamik: gri ≤ %5, kabul ≥ %95, yakalama ≥ %90, haksız kırmızı ≤ %2.
2. kısık20: gri ≤ %5, kabul ≥ %95, yakalama ≥ %90.
3. Altı temel senaryo ve kısık12, yüksek6: hiçbir satırda kabul, yakalama ya da taşma 1 notadan fazla kötüleşmez;
   `GERILEME` tabanı tutar.
4. Kapı ve hoparlör testleri ile tam `:core:jvmTest` beklenti değişmeden yeşil.

Tutmazsa kod geri alınır, YASAKLI'ya yazılır; bu oturumda üçüncü aday denenmez.

## Sonuç

(ölçümden sonra eklenecek)
