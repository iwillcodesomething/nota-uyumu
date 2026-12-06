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
