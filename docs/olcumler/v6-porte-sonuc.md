# v6 sonuç: düşük çözünürlük ve telefon fotoğrafında porte bulma, dördüncü parça (K-097)

Ön-kayıt `v6-porte-onkayit.md` (değişiklik yok). Tarih 11.12.2026, dal `k097-v6-porte-bulma`. Ölçüm:
`PorteBulmaKulliyatTest` (porte/sistem bulma; doğru düzen Verovio'dan, depo dışı `dogru_porte.py`) ve
`NotaOkumaKulliyatTest` (NOTA_PORTE=P0…P3; NOTA_TEMPO=R3 birleşik, R3Y Tesseract'sız; söz yok) +
`scripts/v43_olc.py --taban T0` (tempo, nota özeti ve parça başına KulliyatOmrTest ölçütleri). Külliyat, çizim ve
eğitim-bozulmuş küme (72 kopya) K-096 ile aynı; homr önbelleği yeni porte görüntüleri için büyüdü (model aynı).

## Karar

- **Ön-kayıt kuralına göre ENGEL.** Kalma şartını (eğitim) yalnız P1 sağladı. P2 ve P3 eğitimde nota akışı şartını
  tek ölçütte, **bağ aynı**da bozdu: %99,17 → %99,09. Seçilen P1 dışta nota akışında geriledi: bağ aynı %99,23 → %99,05,
  bağ bulma %66,67 → %58,54, formlu form %57,89 → %55,00. P1 dışta tempo hedefini de tutturamadı (Tesseract'sız
  %87,80). 3 yöntem kullanıldı.
- **Ama P2/P3'ün sayıları çok güçlü** (aşağıda). Tesseract'sız tempo dışta **%97,62 / %2,38** (hedef ≥ %90 / ≤ %5;
  eğitim %95,74 / %4,26). Nota doğruluğu dışta %76,40 → %93,29, okunamayan parça %11,11 → %0. Porte bulma
  eğitim-bozulmuşta %67,88 → %100.
- Bağ ölçütlerindeki düşüş bir bileşim etkisi (aşağıda "Ayrıştırma"). Oran, LCS ile eşleşen notalar üstünden
  hesaplanıyor; yöntem daha çok nota okuyunca payda büyüyor. Önceden okunamayan parçalar artık okunuyor; iki koşuda da
  okunan parçalarda da bulunan bağ sayısı artıyor (24 → 27), ama eşleşen doğru bağ daha hızlı artıyor (36 → 45).
  Ön-kayıttaki ölçüt bu ayrımı yapmıyor; burada **gevşetilmedi**. Ölçütün böyle okunup okunmayacağı (iki koşuda da
  okunan parçalar ya da mutlak sayılar) ana oturumun / Ekrem'in kararı, yeni ön-kayıtla.
- Bayraklar (`StaffFinder.yedekKoyulastirma`, `yedekEgim`, `yedekSistemEgim`) varsayılan kapalı. `OmrPipeline`
  `StaffFinder.sayfaPorteleri`'ni çağırıyor; bayraklar kapalıyken eski yolla aynı (P0 koşuları K-095 R3/R3Y ile
  birebir aynı; omr jvmTest'leri yeşil). `IsTurleri` / uygulama bağlaması değişmedi. Test kümesi koşulmadı.

## Sayılar

### Porte / sistem bulma (porte oranı / sistem oranı / tam sayfa; fazla porte bütün koşularda 0)

| Yöntem | Dev eğitim (358 porte, 44 sayfa) | Eğitim-bozulmuş (716 porte, 88 sayfa) | Dış (390 porte, 47 sayfa) |
|---|---|---|---|
| P0 (bugünkü) | %89,94 / %88,24 / %88,64 | %67,88 / %61,27 / %53,41 | %84,10 / %77,48 / %78,72 |
| P1 koyulaştırma yedeği | %98,32 / %97,06 / %97,73 | %84,50 / %77,45 / %69,32 | %89,74 / %81,98 / %82,98 |
| P2 = P1 + eğimli şerit | **%100 / %100 / %100** | **%100** / %94,61 / %93,18 | **%100** / %96,40 / %95,74 |
| P3 = P2 + eğime dik sistem çizgisi | **%100 / %100 / %100** | **%100 / %98,53 / %96,59** | **%100 / %99,10 / %97,87** |

Eğitim-bozulmuşta OMR'nin hiç sonuç vermediği kopya: P0 12, P1 5, P2 0, P3 0.

### Tempo (M-T; okuma / yanlış, doğru / değerlendirilen; değerlendirilemedi)

| Yöntem | Eğitim birleşik | Eğitim Tesseract'sız | Dış birleşik | Dış Tesseract'sız | Değ. yok eğitim / dış |
|---|---|---|---|---|---|
| P0 (R3/R3Y, taban) | %95,56 / %0 (43/45) | %95,56 / %0 (43/45) | %91,89 / %2,70 (34/37) | %89,19 / %2,70 (33/37) | %4,26 / %11,90 |
| P1 | %95,65 / %4,35 (44/46) | %95,65 / %4,35 (44/46) | %90,24 / %4,88 (37/41) | %87,80 / %4,88 (36/41) | %2,13 / %2,38 |
| P2 | %95,74 / %4,26 (45/47) | %95,74 / %4,26 (45/47) | %100 / %2,38 (42/42) | **%97,62 / %2,38** (41/42) | %0 / %0 |
| P3 | %95,74 / %4,26 (45/47) | %95,74 / %4,26 (45/47) | %100 / %2,38 (42/42) | **%97,62 / %2,38** (41/42) | %0 / %0 |

Eğitimdeki 2 yanlış P1–P3'te aynı iki değer yanlışı (uydurma 0): bwv197.5 (540 px sayfa; P0'da işaret kaçıyordu, şimdi
porte bulunuyor ama sayı yanlış okunuyor) ve bwv377 (P0'da okunamıyordu).

**Ek satır (hedef değil): eğitim-bozulmuş**, birleşik / Tesseract'sız: P0 %74,67 / %5,33 (56/75), %73,33 / %5,33
(55/75), değerlendirilemedi %20,21; P1 %85,88 / %3,53 (73/85), %84,71 / %3,53 (72/85), %9,57; P2 %96,81 / %3,19
(91/94), %95,74 / %2,13 (90/94), %0; P3 %96,81 / %2,13 (91/94), %95,74 / %2,13 (90/94), %0.

### Nota akışı (KulliyatOmrTest tanımları; yarı toplamı, okunamayan parça benzerlik 0)

Nota doğruluğu / parti eşleme / piyano ayrımı / form (formlu) / bağ aynı / bağ bulma / okunamayan; nota özeti T0'dan
farklı parça sayısı.

| Yöntem | Dev eğitim | Dış |
|---|---|---|
| P0 | 85,20 / 88,89 / 94,44 / 75,00 (61,11) / 99,17 / 77,78 / 5,56; fark 0 | 76,40 / 80,56 / 86,11 / 66,67 (57,89) / 99,23 / 66,67 / 11,11; fark 0 |
| P1 | 89,69 / 94,44 / 97,22 / 77,78 (63,16) / 99,19 / 78,95 / 2,78; fark 4 | 82,74 / 86,11 / 91,67 / 72,22 (**55,00**) / **99,05** / **58,54** / 2,78; fark 8 |
| P2 | 92,10 / 97,22 / 100 / 80,56 (63,16) / **99,09** / 78,95 / 0; fark 5 | 92,41 / 94,44 / 97,22 / 77,78 (61,90) / **98,98** / **60,00** / 0; fark 10 |
| P3 | 92,10 / 97,22 / 100 / 80,56 (63,16) / **99,09** / 78,95 / 0; fark 5 | 93,29 / 97,22 / 97,22 / 80,56 (66,67) / **98,97** / **60,00** / 0; fark 10 |

Kalın: tabanın altında kalan (ön-kayıt §1 (1) gerilemesi). Eğitim-bozulmuş (bilgi): P0 64,83 / 68,06 / 80,56 / 56,94 /
99,09 / 75,51 / 16,67; P3 93,50 / 97,22 / 100 / 77,78 / 99,13 / 74,03 / 0.

### Ayrıştırma (bağ ölçütleri; rapor için, ayar yapılmadı)

- Dev eğitim, P2/P3: iki koşuda da okunan 34 parçada bağ aynı 5358/5403 = %99,17 → 5627/5672 = %99,21, bağ bulma
  28/36 → 30/38. Düşüşün tamamı yeni okunan 2 parçadan (bwv377, bwv409: 263/272 = %96,69).
- Dış, P3: iki koşuda da okunan 32 parçada nota doğruluğu %85,95 → %95,69, parti 29 → 32, form 24 → 26; bağ aynı
  4774/4811 = %99,23 → 5338/5388 = %99,07; bulunan bağ 24 → 27, eşleşen doğru bağ 36 → 45 (%66,67 → %60,00). Yeni
  okunan 4 parça: bağ aynı 594/606 = %98,02.
- Nota özeti T0'dan farklı parçalar yalnız P0'ın porteleri eksik bulduğu sayfalar. P0'ın tam bulduğu sayfada yedek
  seçilmiyor, çıktı aynı kalıyor.

## Yöntemler (özet; ayrıntı ön-kayıt §2)

Ortak kural: bugünkü yol önce koşulur. Bir yedek deneme kesin olarak daha çok porte bulursa ve sonucu makulse (porte
aralıkları ≤ 1,3 kat; üst üste binme yok; sayfa içinde) seçilir. Seçilen denemenin görüntüsü sonraki her adımda
kullanılır.
- P1: kâğıt beyaza çekilip γ ∈ {2, 3} ile koyulaştırılmış sayfada aynı arama. 540–700 px sayfa büyütülünce açık griye
  dönen ince çizgileri buluyor (düşük çözünürlük sayfalarının hepsi tamam). Makulluk denetimi olmadan telefon
  sayfalarında kâğıt dokusu sahte porte veriyordu (geliştirmede dev eğitimde 315 fazla porte); denetimle 0.
- P2: yedek denemelerde her 80 px şerit −0,08…+0,08 eğimle taranıyor. Perspektif / kâğıt eğriliğiyle yerel olarak eğik
  kalan porteleri buluyor (bütün porteler bulundu).
- P3: yedek yolda sistem çizgisi ayrıca portenin eğimine dik aranıyor; eğik sayfada portelerin sistemlere
  gruplanmasını düzeltiyor.

## Açık kalanlar

- Karar bekleyen: bağ aynı / bağ bulma ölçütünün, okunan nota sayısı arttığında nasıl karşılaştırılacağı. Seçenekler:
  iki koşuda da okunan parçalar, mutlak sayılar ya da hat başına. Yeni bir ön-kayıtla P3 yeniden değerlendirilebilir.
  Dış bir kez harcandı; yeni bir değerlendirme yeni dış küme ister (ana oturum / Ekrem).
- Eğitim-bozulmuşta 3 sayfa sistem gruplaması hâlâ yanlış (P3): bwv267 telefon, pro-02033 telefon s.2, pro-02089 telefon.
- Bozulmalar üretecin benzetimi; gerçek telefon fotoğrafında ölçülmedi. Yedek denemeler sayfa başına süreyi yaklaşık iki
  katına çıkarıyor (porte bulma, homr hariç: 72 kopyada 10 sn → 22 sn).
