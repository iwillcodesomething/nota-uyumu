# v6 sonuç: telefon / düşük çözünürlük sayfalarında sistem gruplaması (K-100)

Ön-kayıt `v6-sistem-onkayit.md` (değişiklik yok). Tarih 11.12.2026, dal `k100-v6-sistem-gruplama`. Ölçüm:
`PorteBulmaKulliyatTest` (PORTE_YONTEM=S1/S2) ve `NotaOkumaKulliyatTest` (NOTA_PORTE=S1/S2; NOTA_TEMPO=R3 birleşik ve
R3Y Tesseract'sız; söz yok) + `scripts/v43_olc.py`; ortak küme ve porte puanları depo dışı betiklerle (K-097 / K-098
alanları). Taban P3 dökümleri K-097 (dev eğitim, eğitim-bozulmuş) ve K-098'den (yeni dış); P3 porte koşusu
eğitim-bozulmuşta yeniden üretildi, sonuç birebir aynı. Eski dış ve test kümesi koşulmadı.

## Karar

- **Ön-kayda göre TUTTU (S2).** S1 ve S2 kalma şartını sağladı; kurala göre en son yöntem S2 seçildi. S3 denenmedi.
  Yeni dışta (bir kez) hiçbir ölçüt gerilemedi, tempo hedefi tuttu, sistem oranı P3'ün altında değil.
- **Ama yeni dışta etki yok:** S2'nin çıktısı yeni dışta P3 ile birebir aynı (nota özeti farklı parça 0; porte/sistem
  oranı aynı). Yeni dıştaki 2 yanlış gruplanan sayfa düzelmedi (ayrıntısına bakılmadı). İyileşme yalnız yöntemin geliştirildiği 3 eğitim-bozulmuş
  sayfada görüldü; genelleme gösterilmedi. Zararı da ölçülmedi: tutarlı gruplanan sayfada çıktı değişmiyor.
- Bayraklar (`StaffFinder.sistemSolBas`, `sistemPerspektif`) varsayılan kapalı. **Öneri (yapılmadı):** `OmrTelefonAyari.ac()`
  içinde ikisinin açılması ayrı bir commit olarak (ve `kapat()`'ta kapanması, `OmrTelefonAyariTest`'e satır). Yarar dış
  kümede gösterilmediği için ana oturum / Ekrem kararı.

## Sınıflandırma (eğitim-bozulmuş, P3; 3 sayfa, 3 yanlış sistem)

| Sayfa | Doğru | P3 | Neden |
|---|---|---|---|
| pro-02033 telefon s.2 | [6] | [5, 1] | sol baş: piyano üst portesinin izi sayfa kenarına taşmış (x0 0 / 65 px, kapı 62); bugünkü yolun gruplaması |
| pro-02089 telefon s.1 | [6, 6] | [6, 4, 2] | sol baş: piyano portelerinin izi köşeli ayraçtan sayfa kenarına taşmış (x0 31 / 102 px, kapı 60) |
| bach-bwv267 telefon s.1 | [2, 2, 2, 2] | [1, 1, 2, 2, 2] | perspektif: sistem çizgisi ≈ 0,06 eğik, porte eğimi ≈ 0; ±0,03 ve porteye dik eğim kaçırıyor |

Soluk / kesik sistem çizgisi ya da porte aralığı kaynaklı hata yok.

## Sayılar

### Sistem gruplaması (porte / sistem / tam sayfa; fazla porte bütün koşularda 0)

| Yöntem | Dev eğitim (358 porte, 102 sistem, 44 sayfa) | Eğitim-bozulmuş (716, 204, 88) | Yeni dış (754, 220, 94) |
|---|---|---|---|
| P3 (taban) | %100 / %100 / %100 | %100 / %98,53 (201) / %96,59 (85) | %99,47 / %98,64 (217) / %97,87 (92) |
| S1 düzeltilmiş sol baş | %100 / %100 / %100 | %100 / %99,51 (203) / %98,86 (87) | koşulmadı |
| S2 = S1 + perspektif eğimi | %100 / %100 / %100 | **%100 / %100 / %100** | %99,47 / %98,64 (217) / %97,87 (92) |

### Tempo (M-T; okuma / yanlış, doğru / değerlendirilen; değerlendirilemedi bütün koşularda %0)

| Yöntem | Dev eğitim birleşik | Dev eğitim Tesseract'sız | Eğitim-bozulmuş birleşik | Eğitim-bozulmuş Tesseract'sız | Yeni dış birleşik | Yeni dış Tesseract'sız |
|---|---|---|---|---|---|---|
| P3 | %95,74 / %4,26 (45/47) | %95,74 / %4,26 (45/47) | %96,81 / %2,13 (91/94) | %95,74 / %2,13 (90/94) | %96,70 / %2,20 (88/91) | %95,60 / %2,20 (87/91) |
| S1 | aynı | aynı | aynı | aynı | — | — |
| S2 | aynı | aynı | aynı | aynı | **aynı (hedef tuttu)** | **aynı (hedef tuttu)** |

### Nota akışı (tüm parçalar; nota doğruluğu / parti / piyano / form (formlu) / okunamayan)

| Yöntem | Dev eğitim (36) | Eğitim-bozulmuş (72) | Yeni dış (72) |
|---|---|---|---|
| P3 | 92,099 / 97,22 / 100 / 80,56 (63,16) / 0 | 93,498 / 97,22 / 100 / 77,78 (60,53) / 0 | 94,637 / 98,61 / 100 / 83,33 (60,71) / 0 |
| S1 | aynı | 93,560 / 98,61 / 100 / 79,17 (63,16) / 0 | — |
| S2 | aynı | **93,560 / 98,61 / 100 / 80,56 (65,79)** / 0 | aynı |

Nota özeti P3'ten farklı parça: dev eğitim 0; eğitim-bozulmuş S1 2, S2 3 (yalnız gruplaması düzelen 3 sayfanın
parçaları); yeni dış 0. Her koşuda R3 ve R3Y nota özeti aynı (taban geçerli).

### Bağ, ortak küme (P3 ve Sn'nin ikisinde de okunan parçalar = bütün parçalar; bağ aynı / bağ bulma)

| Yöntem | Dev eğitim | Eğitim-bozulmuş | Yeni dış |
|---|---|---|---|
| P3 | %99,09 (5890/5944) / %78,95 (30/38) | %99,13 (11835/11939) / %74,03 (57/77) | %98,97 (12379/12508) / %60,19 (65/108) |
| S1, S2 | aynı | aynı | aynı (S2) |

Okunamayan parça olmadığı için ortak küme tüm parçalarla aynı; bilgi satırı (tüm parçalar) ayrıca aynı.

### Süre

Porte bulma (homr hariç), eğitim-bozulmuş 72 kopya, art arda iki kez: P3 27,1 / 26,7 sn, S2 26,8 / 26,1 sn (fark yok;
yeniden gruplama yalnız tutarsız sayfada koşar).

## Yöntemler (özet; ayrıntı ön-kayıt §1)

Bugünkü gruplama önce yapılır; yalnız sistem boyları farklıysa yeniden gruplanır, yeni gruplamanın farklı boy sayısı
kesin olarak azsa alınır.
- S1: her portenin sol başı, izin x0'ından sağa ilk "yalnız çizgi" sütun dizisinden (çizgiler koyu, aralıklar açık);
  4 birim kapısı ve sistem çizgisi araması bu başlara göre.
- S2: sistem çizgisi ayrıca iki portenin sol başlarını birleştiren eğimde (±0,015) aranır.

## Açık kalanlar

- Yarar yalnız geliştirme sayfalarında; yeni dışta etki yok. Ürüne bağlama önerisi ana oturum / Ekrem kararı.
- Yeni dıştaki 2 gruplama hatası ve 2 tempo değer yanlışı (K-098) bu işte incelenmedi (sızıntı kuralı); yeni bir iş
  yeni bir dış küme ister.
- Bozulmalar üretecin benzetimi; gerçek telefon fotoğrafında ölçülmedi.
- Tutmayan yöntem yok (YASAKLI'ya yeni satır eklenmedi).
