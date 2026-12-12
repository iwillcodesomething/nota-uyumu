# v6 sonuç: P3 porte bulmanın yeni dış kümede yeniden değerlendirilmesi (K-098)

Ön-kayıt `v6-porte-yenidis-onkayit.md` (Ek 1 dışında değişiklik yok). Tarih 11.12.2026, dal `k098-v6-porte-yeni-dis`.
Yöntem P3, K-097'deki koddan değişiklik olmadan. Küme `testdata-ozel/kulliyat/dis-yeni` (72 parça, 94 sayfa; commit
edilmez). Koşular ön-kayıt §3'teki gibi, her biri bir kez: `NotaOkumaKulliyatTest` (R3+P0, R3Y+P0, R3+P3, R3Y+P3) ve
`PorteBulmaKulliyatTest` (P0, P3). Puanlama `scripts/v43_olc.py --kume dis-yeni`; ortak küme toplamları depo dışı
betikle aynı alanlardan. Eski dış ve test kümesi koşulmadı.

## Karar

- **Ön-kayda göre TUTTU.** Üç ölçüt grubunun hepsi sağlandı (aşağıda). Taban geçerli: her parçada R3 ve R3Y nota özeti
  aynı (P0'da da P3'te de).
- Bu, Ekrem'in onayıyla yapılan ölçüt değişikliğinden sonraki ilk ölçüm: bağ ölçütleri yalnız P0'ın ve P3'ün ikisinin
  de okuduğu parçalarda karşılaştırıldı. Yeni dışta bağ ölçütleri **tüm parçalarda da** gerilemedi (bilgi satırı).
- Bayraklar (`StaffFinder.yedekKoyulastirma`, `yedekEgim`, `yedekSistemEgim`) varsayılan kapalı; ürün bağlaması
  değişmedi; main'e birleştirme yok. Ürüne bağlama ayrı bir karar (Ekrem / ana oturum).

## Sayılar (yeni dış, 72 parça)

### Ölçüt 1: tempo (M-T; okuma / yanlış, doğru / değerlendirilen; değerlendirilemedi)

| Yöntem | Birleşik (R3) | Tesseract'sız (R3Y) | Değerlendirilemedi |
|---|---|---|---|
| P0 | %91,36 / %0 (74/81) | %90,12 / %0 (73/81) | %10,99 |
| P3 | **%96,70 / %2,20** (88/91) | **%95,60 / %2,20** (87/91) | %0 |

Hedef (≥ %90 / ≤ %5, ayrı ayrı) tuttu; değerlendirilemedi artmadı. P3'ün 2 yanlışı iki değer yanlışı (uydurma 0), ikisi
de düşük çözünürlük sayfası: bach-bwv133.6 ve bach-bwv319 (bwv319 P0'da okunamıyordu).

### Ölçüt 2: nota akışı, tüm parçalar (KulliyatOmrTest tanımları; okunamayan parça benzerlik 0)

| Ölçüt | P0 | P3 |
|---|---|---|
| Nota doğruluğu | 80,053 | **94,637** |
| Parti eşleme | 83,33 | **98,61** |
| Piyano ayrımı | 88,89 | **100** |
| Form | 70,83 | **83,33** |
| Form (formlu) | 55,56 | **60,71** |
| Okunamayan parça | %9,72 (7) | **%0** |

Hiçbiri gerilemedi. Nota özeti P0'dan farklı parça 19.

### Ölçüt 3: bağ, ortak küme (P0 ve P3'ün ikisinde de okunan 65 parça)

| Ölçüt | P0 | P3 |
|---|---|---|
| Bağ aynı | %98,90 (10102/10214) | **%99,00** (11006/11117) |
| Bağ bulma | %58,62 (51/87) | **%62,75** (64/102) |

İkisi de gerilemedi. (Aynı 65 parçada nota doğruluğu 88,674 → 94,866.)

### Bilgi satırları (ölçüt değil)

- **Bağ, tüm parçalar:** bağ aynı %98,90 → %98,97, bağ bulma %58,62 → %60,19. Yeni okunan 7 parça (bach-bwv24.6,
  bwv273, bwv274, bwv316, bwv319, bwv60.5, pro-30002): bağ aynı 1373/1391 = %98,71, bağ bulma 1/6. Bileşim etkisi
  burada da var (yeni okunan parçaların bağ aynı oranı ortalamanın altında), ama bu kümede tüm parçalardaki toplamı
  aşağı çekmedi.
- **Porte / sistem bulma** (doğru düzen Verovio'dan, 754 porte, 94 sayfa; fazla porte ikisinde de 0):
  P0 %83,55 / %80,45 / tam sayfa %76,60 → P3 %99,47 / %98,64 / %97,87. P3'te kalan 2 sayfa: bach-bwv283 s.1 (2+2
  porte, 4 tek porte olarak gruplandı), pro-30002 s.1 (6+6; 6+2 bulundu).
- **Bozulmaya göre nota doğruluğu** (P0 → P3): temiz (20) 96,48 → 96,48; tarama (16) 93,15 → 93,15; telefon (26)
  65,78 → 94,20 (okunamayan 5 → 0); düşük (10) 63,35 → 94,45 (okunamayan 2 → 0). Temiz ve tarama sayfalarında çıktı
  değişmedi (P0 porteleri tam bulduğunda yedek seçilmiyor).
- Eski dışla karşılaştırma (K-097, 36 parça): P3 Tesseract'sız tempo %97,62 / %2,38 → yeni dışta %95,60 / %2,20; nota
  doğruluğu P0 → P3 eski %76,40 → %93,29, yeni %80,05 → %94,64.

## Açık kalanlar

- Ürüne bağlama (bayrağı açma) ayrı karar; P3 yedekleri sayfa başına porte bulma süresini yaklaşık iki katına
  çıkarıyor (K-097: 72 kopyada 10 sn → 22 sn, homr hariç); telefonda süre ölçülmedi.
- Bozulmalar üretecin benzetimi; gerçek telefon fotoğrafında ölçülmedi. Test kümesi koşulmadı.
- Bağ bulmada parça içi bileşim etkisi olası (eski dışta ortak kümede de düşmüştü); yeni dışta görülmedi. Bağ ölçütünün
  kalıcı tanımı (ortak küme) METRIKLER'e işlenmedi; sonraki ön-kayıtlar için ana oturum / Ekrem kararı.
- P3'te kalan 2 sistem gruplama hatası (yukarıda) ve düşük çözünürlükte 2 tempo değer yanlışı.
