# v6 sonuç: Tesseract'sız tempo işaretinde düşük çözünürlük / fotoğraf dayanıklılığı, üçüncü parça (K-096)

Ön-kayıt `v6-dusuk-onkayit.md` (Değişiklik 1). Tarih 11.12.2026, dal `k096-v6-dusuk-cozunurluk`. Ölçüm:
`NotaOkumaKulliyatTest` (NOTA_TEMPO=D1…D3 birleşik, D1Y…D3Y Tesseract'sız; söz yok) + `scripts/v43_olc.py --taban T0`.
Külliyat, çizim ve homr önbelleği K-094/K-095 ile aynı; eğitim-bozulmuş küme (72 kopya) ön-kayıt §1'deki gibi üretildi.

## Karar

- **Tesseract'sız yol: hedef yine TUTMADI → ENGEL.** Üç yöntem de dışta R3Y ile birebir aynı çıktı verdi (36 dış
  parçanın hiçbirinde tempo okuması değişmedi): dış %89,19 / %2,70 (33/37), hedef ≥ %90. 3 yöntem kullanıldı.
- Eğitimde kazanç var ama dışa taşınmadı: D2/D3 eğitim %97,78 / %0 (R3 %95,56), eğitim-bozulmuş Tesseract'sız
  %73,33 → %88,00 (yanlış %5,33 aynı). Kazanç eğitim kaynaklı bozulmalarda (porte bulucunun üst porteleri / üst
  sistemleri kaçırması) ölçüldü; dıştaki 3 telefon / düşük çözünürlük işaretinin kökü bu değilmiş ya da geniş bölgede
  de okunamıyor (dışta tanı yapılmadı, sızıntı kuralı).
- Birleşik yol değişmedi (D3 dış %91,89 / %2,70 = R3; hedef K-095'te tuttu). Nota akışı her koşuda T0 ile aynı.
- Bayraklar (`TempoRakamTanici.notaBagimsizBas`, `TempoIsaretOkuyucu.genisBolge`, `genisSayfaBasi`) varsayılan kapalı;
  `IsTurleri` / uygulama bağlaması değişmedi. Tempo okuması uygulamada çağrılmaz (K-019).

## Sayılar (M-T; okuma / yanlış)

| Yöntem | Eğitim birleşik | Eğitim Tesseract'sız | Dış birleşik | Dış Tesseract'sız |
|---|---|---|---|---|
| R3 (taban, K-095) | %95,56 / %0 (43/45) | %95,56 / %0 (43/45) | %91,89 / %2,70 (34/37) | %89,19 / %2,70 (33/37) |
| D1 ♩'dan bağımsız baş | %95,56 / %0 | %95,56 / %0 | %91,89 / %2,70 | %89,19 / %2,70 |
| D2 = D1 + geniş arama bölgesi | **%97,78 / %0** (44/45) | **%97,78 / %0** (44/45) | %91,89 / %2,70 | %89,19 / %2,70 |
| D3 = D2 + sayfa başına uzama | **%97,78 / %0** (44/45) | **%97,78 / %0** (44/45) | %91,89 / %2,70 | %89,19 / %2,70 |

Değerlendirilemedi: eğitim %4,26 (2/47), dış %11,90 (5/42), bütün koşularda aynı.

**Ek satır (hedef değil): eğitim-bozulmuş küme** (eğitim parçalarının "telefon" ve "dusuk" kopyaları; değerlendirilemedi
%20,21 = 19/94, 12 kopyada OMR sonuç vermedi; nota akışı kendi T0'ıyla aynı):

| Yöntem | Birleşik | Tesseract'sız |
|---|---|---|
| R3 | %74,67 / %5,33 (56/75) | %73,33 / %5,33 (55/75) |
| D1 | %74,67 / %5,33 | %73,33 / %5,33 |
| D2 | %84,00 / %5,33 (63/75) | %82,67 / %5,33 (62/75) |
| D3 | **%89,33 / %5,33** (67/75) | **%88,00 / %5,33** (66/75) |

Kalma şartı (eğitim): D1 karşılamadı (iki kümede de R3 ile aynı çıktı; ön-kayıt gereği D2/D3 içinde kaldı), D2 ve D3
karşıladı. **Gerileme:** nota özeti her koşuda T0 ile aynı (eğitim, dış, eğitim-bozulmuş; farklı parça 0); R3Y eğitim
bayraklar kapalıyken yeniden koşuldu, çıktı K-095 ile birebir aynı. Test kümesi koşulmadı.

## Yöntemler (özet)

- D1: işaretin başı ♩'nun beklenen yerinden ("=" merkezinden `NOTA_ADIM` solda), ♩ eşiği yok; sonra bitişik sözcük.
  K-095'in dış tanısındaki yerleştirme hatasını hedefliyordu; dışta çıktı değişmedi → o kaçağın kökü ♩ eşiği değil
  (ya da yalnız o değil).
- D2: eğik/düz bant sayılı vermezse geniş bölge: x sayfa solundan, y bu sistemin üstündeki en yakın sayfa portesinin
  altından (yoksa en çok 40u) normal bandın altına. Sayfa porteleri `OmrPipeline`'dan yalnız tempo okumasına geçer.
- D3: üstte sayfa portesi yoksa 40u sınırı kalkar, bölge sayfa başına uzar.

## Açık kalanlar

- Tesseract'sız yol dışta hâlâ 1 işaret eksik. Dıştaki kaçakların kökü bu işte (bilerek) incelenmedi; eğitim-bozulmuş
  kümedeki kökler (porte bulucu) dışın 3 işaretini açıklamıyor. Sonraki deneme için dış harcamadan yapılabilecekler:
  eğitim-bozulmuş kümenin kalan 9 kaçağı (540 px sayfa, rakam karışması 86 → 89, telefon sayfasında ölçü kayması,
  OMR'nin hiç sonuç vermediği 12 kopya), farklı tohumla ikinci bir bozulmuş küme; ya da dış yarıyı yeni bir dış
  kümeyle (test değil, yeni üretilmiş dev parçaları) değiştirme kararı (Ekrem / ana oturum).
- Porte bulucu düşük çözünürlükte sistemin yalnız alt portesini, telefon fotoğrafında yalnız bir kısmını buluyor
  (eğitim-bozulmuş tanısı). Bu nota okumasının kendisini de bozuyor; tempo işinden büyük, ayrı bir iş.
- Şablonlar tek yazı tipinden; gerçek sayfalarla genelleme ölçülmedi (K-095 ile aynı).
