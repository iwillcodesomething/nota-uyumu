# v6 ön-kayıt: görüntüden tempo işareti okuma (GOREV-7 §7.1, UYUM #186), ilk parça

Ölçümden **önce** commit edilir (11.12.2026, dal `k094-v6-nota-okuma`). Biçim ve ölçüt `v43-onkayit.md` ile aynı; o
belgedeki M-T tanımı, eğitim/dış ayrımı ve seçim kuralı aynen geçerli. Sonradan değişen her şey "Değişiklik" başlığı
altında, tarih ve gerekçeyle eklenir; yukarıdaki metin değiştirilmez.

## 0. Ortam ve taban (bu makinede yeniden üretildi)

- Külliyat `scripts/kulliyat_uret.py --ses 0` ile üretildi (gravür 119: dev 72, test 47; tempo işareti sayıları
  v43-envanter ile aynı: dev 48 sayılı + 31 sözlü+sayılı, rit. 10). **Fark:** bu makinede `cairosvg` yok (paket
  kurulmadı); SVG → PNG, depo dışındaki yerel bir yedek modülle sistemdeki librsvg-2 + libcairo üzerinden (ctypes)
  çizildi. Sayfa görüntüleri bu yüzden v4.3'tekilerle piksel düzeyinde aynı değil (yazı tipi seçimi, metin aralığı).
- Taban (NotaOkumaKulliyatTest, `scripts/v43_olc.py`):

  | Yarı | T0 okuma / yanlış | T1 okuma / yanlış | Değerlendirilemedi | Okunamayan parça | v4.3'te T1 |
  |---|---|---|---|---|---|
  | dev eğitim (36) | %0 / %0 | **%68,89 / %0** (31/45) | %4,26 | 2 | %75,0 / %2,27 (değ. yok %6,38) |
  | dev dış (36) | %0 / %0 | **%62,16 / %0** (23/37) | %11,9 | 4 | %56,76 / %0 (değ. yok %11,9) |

  Nota akışı (nota özeti) T0 = T1, iki yarıda da.

## 1. Eğitimde okunamayan 14 işaretin sınıflandırması (T1, tanı dökümü; yalnız eğitim)

| Sınıf | Sayı | Parçalar |
|---|---|---|
| A. Bant işaretin altını kesiyor (sayfa eğik: tarama/telefon, bwv197.5 düşük çözünürlük; bant yatay dikdörtgen, üst çizginin en yüksek ucuna göre) | 4 | bwv166.6, bwv190.7-inst, bwv197.5, pro-02148 |
| B. Bant tam, "♩=NN" okunamıyor (nota simgesi ve "=" rakamlarla birleşiyor: "1378", "1272", ya da hiç) | 4 | bwv248.59-6, bwv32.6, bwv427, bwv70.11 |
| C. "rit." iki sözcüğe bölünüyor ("ri", "t.") | 3 | pro-02033, pro-02102, pro-02145 |
| D. Açık bantta kısmi okuma ("Allegretto♩=112" → "=1") | 1 | pro-02145 (ölçü 9) |
| E. Sistemin üst portesi yanlış (bant söz satırına düşüyor; OMR porte/sistem bulma) | 2 | pro-02137 (ölçü 1 ve 7) |

En büyük kalem A + B (8/14). E OMR nota akışına dokunmadan düzeltilemez; bu işte hedeflenmez.

## 2. Yöntemler (sırayla; her biri öncekinin üstüne, yalnız eğitimde iyileştirirse kalır; en çok 3)

- **T5 (A + C): eğimi izleyen bant + bölünmüş yavaşlama terimi.** (a) Bant her sütunda üst portenin o sütundaki üst
  çizgisine göre kurulur: x sütununda satırlar `top(x) − 7u … top(x) − 0,3u` (sütun başına dikey kaydırma; x
  korunur, ölçü eşleme aynı). (b) Aynı satırda bitişik iki sözcüğün birleşimi ("ri" + "t.") yavaşlama kalıbına
  uyuyorsa yavaşlama işareti. Farkı: Y-140/141/144 bandın içeriğini (rakam kipi, büyütme, bitişik kalıp) değiştirdi;
  T5 bandın geometrisini değiştirir, okuma ve büyütme aynı.
- **T6 (B + D): satır düzeyinde ikinci okuma.** T5 bandı yatay izdüşümle (koyu piksel satırı) metin satırlarına
  bölünür; yüksekliği 0,8u–3u olan her satır ±0,2u payla kırpılıp `--psm 7` (`eng+ita`, büyütmesiz) okunur. psm 11
  okumasının sayılı işaret bulmadığı satır için psm 7 okumasındaki sayılı işaret ("= NN", aynı ayrıştırıcı) eklenir;
  aynı ölçüde psm 11 sayılı işareti varsa o kalır. Farkı: Y-140 yalnız "=" bulunan yerin sağını rakam kipinde okudu;
  T6 "=" okunamayan satırı da okur, bütün satırı ve sözcük kipini kullanır; büyütme yok (Y-141'den farkı).
- T7: T5/T6 eğitim sonucuna göre, ölçümden önce "Değişiklik" ile yazılır (yalnız eğitim tanısına dayanarak).

## 3. Seçim ve gerileme

- Kalma şartı (eğitim): okuma artar **ve** yanlış ≤ %5 **ve** değerlendirilemedi artmaz **ve** nota akışı (nota özeti)
  T0 ile aynı (tempo okuma OMR notalarını değiştirmez; değişirse yöntem geri).
- Dış yarı her yöntem için **bir kez**, ayar yok. test kümesi bu işte koşulmaz.
- Hedef (gevşetilmez): okuma ≥ %90 ve yanlış ≤ %5, eğitimde ve dışta ayrı.
- 3 yöntem tutmazsa gerekçeli ENGEL (CLAUDE.md). Tutmayan yöntem YASAKLI-YONTEMLER'e yeni Y- numarasıyla.

## 4. Ürün

Bayraklar varsayılan kapalı; uygulamada yazı okuma yok (K-019), `IsTurleri` bağlaması değişmez. Hedef tutsa bile
telefona bağlama Ekrem kararıdır.

## Değişiklik 1 (11.12.2026; T5/T6 eğitim sonucundan sonra, T7 ölçümünden önce commit)

- Eğitim: T5 %71,11 / %2,22 (32/45; +6 kazanç, −5 kayıp: Tesseract psm 11 okuması bant geometrisindeki küçük
  değişime çok duyarlı) → şart tutuyor, kalır. T6 (T5 üstüne) %80,0 / %0 (36/45) → kalır. Değerlendirilemedi %4,26,
  nota akışı T0 ile aynı (ikisinde de).
- T6'da kalan 9 işaretin 4'ünü (bwv244.54, bwv396, pro-02171, pro-02185) T1'in düz bandı doğru okuyordu.
- **T7 (T6 üstüne): iki bandın birleşimi.** Aynı sistem hem eğik (T5) hem düz (T1) bantla okunur; ikisinde de psm 11 +
  satır psm 7 (T6). Birleşim önceliği, ölçü başına: sayılı işaret eğik bant psm 11 → düz bant psm 11 → eğik bant
  satır → düz bant satır (ilk bulunan; aynı ölçüde ikinci sayılı eklenmez). Yavaşlama/dönüş/sözlü: iki bandın psm 11
  okumasının birleşimi, aynı ölçüde aynı tür tekillenir. Farkı: Y-140/141/144 tek bandın içeriğini değiştirdi; T7
  okumayı değiştirmez, iki geometriden gelen okumaları birleştirir.

## Değişiklik 2 (11.12.2026; dış sonuçtan sonra, yalnız kayıt)

- Eğitim: T7 %88,89 / %0 (40/45) → kalır. Dış (her yöntem bir kez, ayar yok): T5 %64,86 / %0, T6 %72,97 / %0, T7
  %81,08 / %2,70. Hedef iki yarıda da tutmadı; 3 yöntem kullanıldı → gerekçeli ENGEL (`v6-tempo-sonuc.md`).
