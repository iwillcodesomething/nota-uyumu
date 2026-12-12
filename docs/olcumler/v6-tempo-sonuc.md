# v6 sonuç: görüntüden tempo işareti okuma, ilk parça (K-094; ön-kayıt `v6-tempo-onkayit.md`)

Tarih 11.12.2026, dal `k094-v6-nota-okuma`. Ölçüm: `NotaOkumaKulliyatTest` (NOTA_TEMPO=T0…T7, söz yok) +
`scripts/v43_olc.py`. Külliyat bu makinede yeniden üretildi; `cairosvg` olmadığı için SVG → PNG sistem librsvg-2 +
libcairo ile (depo dışı yerel yedek, paket kurulmadı). Görüntüler v4.3'tekilerle piksel düzeyinde aynı değil.

## Karar: **ENGEL** (3 yöntem, hedef tutmadı)

Hedef (okuma ≥ %90 ve yanlış ≤ %5, eğitimde ve dışta ayrı) iki yarıda da tutmadı. Seçilen zincir T5+T6+T7 tabanı açık
biçimde aşıyor (eğitim %68,9 → %88,9, dış %62,2 → %81,1) ama dışta 9 puan eksik. Bayraklar
(`TempoIsaretOkuyucu.egimBant`, `satirMetin`, `ikiBant`) varsayılan kapalı; ürün yolu (`IsTurleri`, K-019) değişmedi.

## Sayılar (M-T)

| Yöntem | Eğitim okuma / yanlış | Dış okuma / yanlış | Karar (eğitim) |
|---|---|---|---|
| T0 (taban, okuma yok) | %0 / %0 | %0 / %0 | – |
| T1 (v4.3 seçimi) | %68,89 / %0 (31/45) | %62,16 / %0 (23/37) | taban |
| T5 eğik bant + bölünmüş rit. | %71,11 / %2,22 (32/45) | %64,86 / %0 (24/37) | kalır |
| T6 = T5 + satır psm 7 | %80,00 / %0 (36/45) | %72,97 / %0 (27/37) | kalır |
| T7 = T6 + iki bant birleşimi | **%88,89 / %0** (40/45) | **%81,08 / %2,70** (30/37; 1 uydurma) | kalır (seçilen) |

Değerlendirilemedi: eğitim %4,26 (2/47), dış %11,90 (5/42), bütün yöntemlerde aynı (okunamayan parça 2 / 4).
Eski ölçü (`omr_tempo_isareti`, ±%10): eğitim %27,5 → %90,0, dış %28,2 → %74,4.
Gerileme: nota özeti (bütün hatların [ölçü, midi] dizisi) her yöntemde T0 ile aynı, iki yarıda da → nota doğruluğu,
parti eşleme, piyano ayrımı, bağ ve form değişmedi (tempo okuma yalnız zamanlamayı değiştirir). Söz ölçülmedi (bu işin
kapsamı dışı).

## v4.3 tabanıyla fark (T1)

Eğitim %75,0 / %2,27 → %68,89 / %0 (değ. yok %6,38 → %4,26); dış %56,76 / %0 → %62,16 / %0 (değ. yok aynı). Parça
seçimi ve işaret sayıları aynı (47 / 42); fark görüntülerden: SVG çizici farklı (librsvg yazı tipi ve metin aralığı:
"Andante♩=74" boşluksuz), Tesseract'ın psm 11 okuması bu küçük değişimlere çok duyarlı (T5'te bant geometrisindeki
küçük değişim 6 işaret kazandırıp 5'ini kaybettirdi). OMR'nin okunamayan parça sayısı aynı; eğitimde bir işaret daha
değerlendirilebilir oldu.

## Sınıflandırma (eğitim, T1'in 14 kaçağı → T7'de 5)

| Sınıf | T1 | T7'de kalan |
|---|---|---|
| A. Bant işaretin altını kesiyor (eğik sayfa) | 4 | 2 (bwv166.6: bant tam ama "♩=84" okunmuyor; bwv197.5: 540 px sayfa, bant yanlış sisteme düşüyor) |
| B. "♩=NN" okunamıyor (simge rakamla birleşiyor) | 4 | 1 (bwv248.59-6) |
| C. "rit." bölünüyor | 3 | 0 |
| D. Açık bantta kısmi okuma | 1 | 1 (pro-02145 ölçü 9, "=1") |
| E. Yanlış üst porte (OMR sistem bulma) | 2 | 1 (pro-02137 ölçü 1) |

Dıştaki tek yanlış: iki bant aynı işareti farklı ölçüye (1 ve 2) yerleştirdi; T7'nin tekilleştirmesi yalnız aynı ölçüye
bakıyor (dışa göre ayar yapılmadı).

## Neden ENGEL

Kalan kaçakların çoğu Tesseract'ın küçük ve bozulmuş metni ("♩=NN", düşük çözünürlük, tarama) okuyamaması ve OMR
porte/sistem bulma hatası. Üç yöntem bandın geometrisini ve okuma birleşimini değiştirdi; OCR motorunun kendisi
(küçük punto rakam tanıma) ve porte bulma bu işin kapsamında değil. Bir sonraki deneme için fark şunlardan biri
olmalı: (1) işaret satırına özgü rakam tanıyıcı (ör. Tesseract yerine kendi küçük model ya da şablon; telefon için de
K-019'u çözer), (2) porte/sistem bulma düzeltmesi (nota akışını değiştirir, ayrı ön-kayıt), (3) iki bant okumasının ±1
ölçü toleranslı tekilleştirilmesi (dış yanlışının kökü).

test kümesi koşulmadı.
