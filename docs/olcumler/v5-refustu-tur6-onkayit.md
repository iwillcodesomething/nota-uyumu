# K-076 tur 6 — v3 + K-079 külliyatında tabanlar ve dört aday (ön-kayıt; ÖLÇÜMDEN ÖNCE yazıldı ve commit edildi)

Dal `v5-refustu-kulliyat3` (iş dalı a278152 birleşik: K-079, K-080). Külliyat v3
(`/home/user/v5-kontrol/testdata-ozel/kontrol-refustu-v3`, `--surum 3`) + K-079 etiketi (aşağıda §1). Bu belge ölçüm
başlamadan commit edilir; sonuçlar §6'ya sonradan eklenir, §1–§5 değişmez.

## 1. K-079 uygulaması: üreteçte (etiket), ölçüt KontrolRefustuTest'te

- Üreteç `scripts/kontrol_refustu_kulliyat.py --son-gecis` (`--surum 3` bunu da açar; varsayılan `--surum 1` bayt bayt
  eskisi): geri sarmada aynı yazılı nota (nota_indeksi, olcu) daha sonraki bir geçişte de söylendiyse önceki söyleyişe
  `onceki_gecis: true`; `refustu.son_gecis_kazanir: true`. Yalnız dogruluk.json değişir; ses (kayit.*, referans.*) ve
  eserler bayt bayt aynı (sha256 ile, §1.1).
- Ölçüt (`RefustuOlcum.topla`): `onceki_gecis` işaretli HATALI notalar yakalama (M-RU.4) paydasından çıkar (haksız
  paydasına da girmez); gri sayımında (M-RU.5) olduğu gibi kalır. İşaretsiz külliyatta (v1/v2) sayım aynı.
- Bütün geçişleri birleştirme yolu (Y-69, `KONTROL_KALINTI_GECIS`) kapalı kalır.
- Değişen sayılar (v3 etiketinden, yeniden üretimden önce sayıldı; yeniden üretimden sonra §1.1'de doğrulanır):

| Küme | Geri sarmalı ve önceki geçişi işaretlenen kayıt | işaretlenen söyleyiş | bunlardan hatalı (paydadan çıkan) |
|---|---|---|---|
| dev | 19 (refüstü 12, kulaklık 5, susar 2) | 92 | 3 (rd-0114 PERDE eğitim, rd-0132 PERDE eğitim kulaklık, rd-0173 FAZLA dış) |
| dev-ek | 23 (hepsi kulaklık) | 103 | 7 (eğitim 6: re-0060, re-0178, re-0302, re-0318, re-0334, re-0344; dış 1: re-0194) |
| test | 7 | 49 | 4 (ölçülmez) |
| duman | 4 | 15 | 1 |

dev-ek eğitimdeki 6 nota, puanlama ajanının (b) teşhisindeki "kulaklıkta 6 kaçak" ile aynıdır.

## 2. Tabanlar (hepsi v3 + K-079; K-079 öncesi #103–#106 yalnız karşılaştırma için)

- **T (bayraklı ürün = deneysel yol):** `KONTROL_REFUSTU_KALINTI=1 KONTROL_KALINTI_ESIKLER=3,5 KONTROL_KALINTI_SINAMA=0.5
  KONTROL_KALINTI_SINAMA_ESLIK=1` (R2-A + tur 4 (i); `KontrolAyari.DENEYSEL_KALINTI` ile aynı; ürün eşiği e3, e5 yalnız bilgi).
  Not: kuyruk #103 sınamasız koştu (etiket `kalinti-r2-q0.25-b1.0-g12-d1`); deneysel yol sınamalı olduğu için taban bu.
- **B (bayraksız ürün):** ortam bayrağı yok.
- **K (bayraklı TAM kâhin, ayrıştırma):** T + `KONTROL_KAHIN_TAM=1` (yalnız dev).
- Her biri dev ve dev-ek için eğitim ve dış yarıda ayrı koşu (`KONTROL_REFUSTU_BOLME`). Tabanın dış koşusu seçim değildir.

## 3. Adaylar (hepsi varsayılan kapalı bayrak arkasında; T'nin üstüne)

| Aday | Ortam | Tür | Önceki durum |
|---|---|---|---|
| C3 | `KONTROL_REFUSTU_TUTUS=0.2 KONTROL_REFUSTU_YER_KURALI=1 KONTROL_REFUSTU_YER_PAY=1.0` | hizalama/yer | "kısmi" (v2, yer-siniflama) |
| 9-A | `KONTROL_KALINTI_PUAN_KOSUL=1` | sızıntı (kayıt bayrağı) | Y-80 (haksız 13→16; eski ölçüt) |
| A1 | `KONTROL_EKSIK_KOMSU_KISA=0.3` | motor (kısa komşu EKSİK → gri) | Y-70 (gri +0,2; eski ölçüt) |
| A2 | `KONTROL_OKTAV_BIR=1` | motor (≥ 2 oktav → gri) | Y-71 (gri +1 nota; eski ölçüt) |
| birleşim | eğitimde tek başına tutanların hepsi birlikte | | |

Ayar taraması yok; değerler önceki ön-kayıtlardaki tek aday değerleri.

## 4. Başarı ölçütü (M-RU tanımları aynen + K-080; gevşetilmez)

Değerlendirilen satırlar (her biri ayrı, T ile aynı yarı ve aynı kod): dev `ANA`, `ANA:duraklatmali`, `kosul:kulaklik`,
`kosul:esliksiz`, `kosul:susar`; dev-ek `kosul:kulaklik`, `kosul:esliksiz`. Ürün eşiği e3.

Bir aday ancak şunların HEPSİ sağlanırsa "tutar":

1. **Yer (M-RU.1):** hiçbir satırda doğru yer oranı T'den düşük değil; yer artışı o satırın değ. yok oranı da arttıysa
   iyileşme sayılmaz (değ. yok artışının kendisi gerileme sayılır).
2. **Yakalama (M-RU.4):** hiçbir satırda yakalanan nota sayısı ve oranı T'den düşük değil; yakalama değ. yok oranı artarak
   gelen artış iyileşme sayılmaz.
3. **Haksız (M-RU.3):** hiçbir satırda haksız oranı ve haksız nota sayısı T'den yüksek değil.
4. **Gri (M-RU.5):** her satırda gri ≤ T; YA DA (K-080) o satırda üçü birden: haksız oran ve nota sayısı T'den düşük,
   gri ≤ %10, yakalama düşmez. Biri eksikse gri artışı gerilemedir.
5. **Güvenilmez (M-RU.6):** hiçbir satırda T'den yüksek değil; değ. yok (yer bulunamayan kayıt) artmaz.
6. **Susar (M-RU.2):** puanlanan ≤ %1 ve yeşil 0 korunur (T bu ölçütü tutuyorsa); T tutmuyorsa puanlanan T'den kötü değil
   ve yeşil 0. Bayrak öncesi yeşil artmaz.
7. **Kulaklık / eşliksiz gerilemez:** 1–5 bu satırlarda (dev ve dev-ek) aynen.
8. **İyileşme:** en az bir satırda yer, yakalama, haksız, gri ya da güvenilmezden biri T'den kesin iyi (değ. yok
   yükselmeden). Hiçbir şeyi değiştirmeyen aday "etkisiz" sayılır, seçilmez.

## 5. Sıra ve dış yarı

1. T, B, K: dev eğitim/dış, dev-ek eğitim/dış (K yalnız dev).
2. Adaylar yalnız EĞİTİM yarısında (dev eğitim + dev-ek eğitim), T'nin eğitim koşusuna karşı.
3. Eğitimde tutan her aday ve (birden çoksa) birleşimleri eğitimde; birleşim de §4'e göre.
4. Seçilen her aday ve birleşim DIŞ yarıda (dev dış + dev-ek dış) yalnız BİR kez, T'nin dış koşusuna karşı aynı §4 ölçütüyle.
5. Deneysel yola giren: dışta da tutan birleşim (tutuyorsa); tutmuyorsa dışta tutan tek adaylar arasında en yüksek ANA
   yakalama, eşitlikte en düşük ANA haksız, sonra en düşük ANA gri. `KontrolAyari(deneyselRefustu = true)` kurulumuna
   eklenir; varsayılan (`false`) bit bit aynı kalır (`RefustuEsitlikTest`, altınlar değişmez).
6. Tutmayanlar varsayılan kapalı bayrak arkasında kalır, YASAKLI Y-92'den itibaren (Y-70/71/80 için "K-080 ile yeniden
   ölçüldü" notu). Test kümesinde ölçüm yok.

Her satırda değ. yok raporlanır. K-076 DoD (yakalama ≥ %98 vb.) bu turda beklenmiyor; bu tur yalnız deneysel yolun seçimi.

## 6. Sonuçlar (06.12.2026; §1–§5 ölçümden önce commit 293f250; e3, ürün hizası; parantez: değ. yok)

### 6.1 K-079 yeniden üretim doğrulaması

`--surum 3` ile v3'ün dört kümesi (dev 200, test 120, dev-ek 400, duman 10) geçici dizine yeniden üretildi: 1272 ses /
eser / bolme dosyası sha256 ile eskisiyle bayt bayt aynı (0 fark); 730 dogruluk.json'un hepsi yalnız
`refustu.son_gecis_kazanir` ve §1 tablosundaki `onceki_gecis` işaretleri kadar farklı (beklenmeyen fark 0); manifest
yalnız `uretim_sn` + `son_gecis_kazanir`. Yalnız dogruluk.json'lar v3'e kopyalandı (manifest'e anahtar eklendi). `--surum 1`
duman: ses, dogruluk ve eserler bayt bayt aynı, manifest `uretim_sn` dışında aynı. K-079 öncesi sonuçlar
`sonuc-k079-oncesi/`. Sayılar §1 tablosuyla aynı.

### 6.2 Eğitim (dev eğitim 91 kayıt, dev-ek eğitim 217)

| Satır | Aday | Kayıt | Yer | Yakalama | Haksız | Gri | Güvenilmez |
|---|---|---|---|---|---|---|---|
| dev ANA | T | 63 | %84,1 (%0,0) | %74,4 67/90 (%24,4) | %1,6 14 (%26,0) | %25,9 | %12,7 |
| dev ANA | C3 | 63 | %88,9 (%0,0) | %84,4 76/90 (%13,3) | %1,4 13 (%18,3) | %18,0 | %9,5 |
| dev ANA | 9-A | 63 | %84,1 (%0,0) | %85,6 77/90 (%13,3) | **%2,0 20** (%15,6) | %15,5 | %0,0 |
| dev ANA | A1 | 63 | %84,1 | %74,4 67/90 (%24,4) | %1,5 13 (%26,1) | **%26,0** | %12,7 |
| dev ANA | A2 | 63 | %84,1 | %74,4 67/90 (%24,4) | %1,5 13 (%26,1) | **%26,0** | %12,7 |
| dev duraklatmalı | T / C3 / 9-A | 11 | %81,8 / %90,9 / %81,8 | 13 / 17 / 17 (19) | 0 / 0 / **5** | %49,0 / %38,2 / %21,6 | %27,3 / %18,2 / %0 |
| dev kulaklık | hepsi | 9 | %88,9 | %90,0 9/10 (%10,0) | %0,9 1 | %16,0 | %0 |
| dev eşliksiz | hepsi | 10 | %70,0 (%30,0) | %81,2 13/16 (%18,8) | %0 | %10,8 | %0 |
| dev susar | T / C3 / 9-A / A1 / A2 | 9 | puanlanan %4,2 / %4,2 / **%5,6** / %4,2 / %4,2; yeşil 0 / **2** / 0 / 0 / 0 | | | | |
| dev-ek kulaklık | T (= C3 = 9-A) | 109 | %84,4 (%9,2) | %89,6 120/134 (%10,4) | %2,1 33 (%11,0) | %11,1 | %0 |
| dev-ek kulaklık | A1 / A2 | 109 | aynı | aynı | %1,5 24 / %1,9 31 | **%11,6 / %11,2** | %0 |
| dev-ek eşliksiz | T (= C3 = 9-A) | 108 | %82,4 (%11,1) | %88,8 111/125 (%8,8) | %1,3 19 (%7,6) | %7,7 | %0,9 |
| dev-ek eşliksiz | A1 / A2 | 108 | aynı | aynı | %1,0 15 / %1,2 18 | %7,9 / %7,7 (K-080 ✓) | %0,9 |

Karar (§4): **hiçbiri tutmadı.** C3: susar rd-0178 (partili_hoca) 2 yeşil (taban 0) → §4.6. 9-A: ANA haksız 14 → 20
(rd-0024, rd-0046 ×4, rd-0079; bayrağı kalkan partili kayıtlar), susar puanlanan %4,2 → %5,6 → §4.3, §4.6. A1/A2: ANA
1 haksız → gri (rd-0013 / rd-0169) ama ANA gri %25,9 > %10 ve dev-ek kulaklık gri %11,1 > %10 → K-080 şart 2 yok → §4.4.
Birleşim koşulmadı (tek başına tutan yok); dış yarıda hiçbir aday ölçülmedi; deneysel yol değişmedi. YASAKLI: Y-92 (C3);
Y-70, Y-71, Y-80 satırlarına "K-080 ile yeniden ölçüldü" notu.

### 6.3 Tabanlar (seçim değil)

| Yarı | Satır | Taban | Kayıt | Yer | Yakalama | Haksız | Gri | Güvenilmez |
|---|---|---|---|---|---|---|---|---|
| eğitim | ANA | B / K | 63 | %81,0 / %100 | %0 0/90 (%100) / %83,3 75/90 (%16,7) | — / %1,9 19 | %100 / %15,7 | %100 / %9,5 |
| eğitim | susar | B / K | 9 | puanlanan %0 / %3,5; yeşil 0 / 2 | | | | |
| dış | ANA | T | 77 | %92,2 (%0) | %86,8 79/91 (%14,3) | %1,6 18 (%17,8) | %17,7 | %15,6 |
| dış | ANA | B / K | 77 | %92,2 / %100 | %0 (%100) / %87,9 80/91 (%12,1) | — / %1,1 13 | %100 / %13,2 | %100 / %10,4 |
| dış | kulaklık | T (= B) | 11 | %81,8 (%9,1) | %80,0 12/15 (%13,3) | %3,4 5 | %14,4 | %0 |
| dış | eşliksiz | T (= B) | 10 | %90,0 | %100 9/9 | %2,5 4 | %0,6 | %0 |
| dış | susar | T / B / K | 11 | puanlanan %0,5 / %0 / %2,7; yeşil 0 / 0 / 0 | | | | |
| dış | dev-ek kulaklık | T (= B) | 91 | %90,1 (%5,5) | %87,9 80/91 (%12,1) | %1,3 17 | %8,8 | %0 |
| dış | dev-ek eşliksiz | T (= B) | 92 | %91,3 (%2,2) | %88,2 90/102 (%11,8) | %1,0 13 | %5,9 | %2,2 |

dev-ek'te T bayraksızla bit bit aynı satırlar verir (kulaklıkta sızıntı sınaması bayraksız yola döndürüyor; eşliksizde
referans yok). Bayraksız ürün ANA'yı hiç puanlamaz (gri %100; K-076 öncesi davranış).

### 6.4 Deneysel yol, dev bütünü (200 kayıt; v3 + K-079; T = R2-A + tur 4 (i), e3)

| Durum | Kayıt | Yer | Yakalama | Haksız | Gri | Güvenilmez |
|---|---|---|---|---|---|---|
| Referans üstüne kayıt, tümü | 140 | %88,6 (%0) | %80,7 146/181 (%19,3) | %1,6 (32 nota) | %21,5 | %14,3 |
| Kesintisiz (duraklatma/geri sarma yok) | 111 | %90,1 (%0) | %82,7 115/139 (%18,0) | %1,7 | %17,8 | %13,5 |
| Kulaklıkla | 20 | %85,0 (%5,0) | %84,0 21/25 (%12,0) | %2,3 | %15,1 | %0 |
| Eşliksiz | 20 | %80,0 (%15,0) | %88,0 22/25 (%12,0) | %1,3 | %5,6 | %0 |
| Korist susarken | 20 | puanlanan %1,9, yeşil 0 (bayrak öncesi yeşil 2) | | | | |
