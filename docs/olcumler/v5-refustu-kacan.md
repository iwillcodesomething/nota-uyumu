# K-076 kâhin + sızıntı yok / eşliksiz: kaçan ve haksız notalar tek tek (moderatör, 06.12.2026)

Kaynak: dev 200, tam kâhin bayraksız (`KONTROL_KAHIN_TAM=1`, dal v5-refustu-puan d21ae6c; sonuç
`sonuc/dev/kahintam/refustu.json`). Nota düzeyi döküm: 9 kayıt tek koşuda (`KONTROL_DOKUM`), sonuç tabloyla bit bit aynı
(kulaklık 6/8, eşliksiz 4/7 hatalı nota bu alt kümede). Sınıflar: (A) motor/puanlama, (B) eklenen hata tanımı, (C)
etiket/üreteç, (D) başka (ürün varsayımı ↔ ölçüt tanımı).

## 1. Kaçan hatalı notalar (hepsi "değ. yok": gri ya da eşleşmedi; yanlış yeşil yok)

| Koşul | Kayıt | Nota | Eklenen hata | Motorun gördüğü | Sınıf |
|---|---|---|---|---|---|
| kulaklık | rd-0132 | i4 ö5 (1. geçiş, 20,6 sn) | PERDE −100 c, 2,1 sn | geri sarma: motor yalnız SON geçişi değerlendirir (`referansYolu`, "son geçiş kazanır"); 1. geçiş notaları eşleşmedi | D |
| kulaklık | rd-0132 | i4 ö13 (kaydın son notası) | EKSIK_NOTA (plan 59,7 sn; ardından söylenen nota yok) | bölge kenarı kırpması: sondaki eşleşmeyen nota bölgeden çıkar (söylenmedi ↔ kayıt bitti ayırt edilemez) | B |
| eşliksiz | rd-0005 | i9 ö14, i16 ö17 | PERDE +200 / −200 c (3,3 / 4,9 sn) | kayıt 0,33–4,82 sn'de etiketsiz kesik nota (ö12'nin notası, 4,5 sn); kâhin yer 13–17 bu bölütü i8'e eşler, bütün dizi bir nota kayar (6 notanın 6'sı ±1,5 sn dışında → gri) | C |
| eşliksiz | rd-0055 | i12 ö12 | OKTAV −1200 c (2,9 sn) | baştaki etiketsiz kesik nota (1,6–3,77 sn) + 4 ardışık aynı perde (75): dizi bir nota kayar; yer bir ölçü geri alınınca kesik bölüt oturur ama uzun nota iki bölüte bölünür, kayma sürer | C (+A) |

Doğrulama (C): kâhin yeri kesik notanın ölçüsünü de içerecek biçimde bir ölçü geri alınınca rd-0005'te iki hata da yakalanır
(i9 +204 c, i16 −195 c; temiz 4 nota yeşil). Üreteç: `calma_plani` parça başını eserin RASTGELE bir anına koyar
(`p0 = uniform`), korist o anda sürmekte olan notayı parça başından söyler (`notalar_s`), ama `notalar[]` ve `yer` yalnız
parça içinde BAŞLAYAN notaları sayar. Kayıtların büyük çoğunluğunda (kısmi kapsam) baştaki kesik parça 0,2–4,5 sn (dev
kulaklık/eşliksiz 40 kaydın 36'sında > 0,2 sn). Eşliksizde gerçekçi değil (korist notanın ortasından başlamaz); referanslı
koşulda da korist bir sonraki notadan girer.

## 2. Haksız kırmızılar (temiz, etkilenmemiş nota HATALI)

Kulaklık 8 nota (5 kayıt), eşliksiz 3 nota (2 kayıt). Hepsi kısa nota (0,06–0,31 sn; bir tanesi 0,73 sn), 10/11 legato/bağlı
(`bag`): motor legato grubunu tek bölüt görür, bölütü komşu notaya eşler; kısa notanın penceresi bükmeden 0,1–0,35 sn kayar.

| Kayıt | Nota (süre) | Motorun kararı | Neden |
|---|---|---|---|
| rd-0162 (kulaklık) | i2, i3 ö3; i2, i3 ö11 (0,14 sn ×4, legato) | EKSIK_NOTA | pencere komşu (i4, 57) bölütünde; perde uzak → "komşu söyledi, bu söylenmedi" |
| rd-0172 (kulaklık) | i16 ö10 (0,14 sn, legato) | EKSIK_NOTA | aynı |
| rd-0095 (eşliksiz) | i15 (0,73 sn), i16 (0,14 sn) ö10, legato | EKSIK_NOTA | aynı (pencere 0,3 sn erken) |
| rd-0062 (kulaklık) | i17 ö11 (0,06 sn, kısa) | PERDE +100 | pencere 0,1 sn geç, sonraki notanın perdesi |
| rd-0072 (kulaklık) | i13 ö7 (0,31 sn, legato) | PERDE +85 | pencere 0,3 sn geç |
| rd-0085 (eşliksiz) | i3 ö3 (0,14 sn, legato) | PERDE −58 | portamento içinde ölçüm |
| rd-0132 (kulaklık) | i10 ö11 (0,23 sn, legato) | PERDE +39 | portamento (şarkıcı 0,19 sn) içinde ölçüm |

Sınıf: A (R-3 "belirsiz → gri": portamento ≥ nota süresi olan legato kısa notada perde ya da "söylenmedi" kararı
verilemez; motor kırmızı veriyor). Kulaklık haksız %2,9, eşliksiz %1,0: M-RU.3 (≤ %5) zaten tutuyor; yakalama açığına
katkısı yok.

## 3. Dağılım ve tavan

| Koşul | Kaçan (n hatalı) | A | B | C | D | Haksız (A) |
|---|---|---|---|---|---|---|
| kulaklık | 2 (26) | 0 | 1 | 0 | 1 | 8 |
| eşliksiz | 3 (25) | 0 (rd-0055'te ikincil) | 0 | 3 | 0 | 3 |

Ulaşılabilir tavan (bu dev, kâhin): C düzelirse eşliksiz %88,0 → %96–100 (25/25 ancak rd-0055'in bölünen uzun notası da
oturursa); kulaklık %92,3 → D ürün kararıyla (bütün geçişler değerlendirilirse, Y-69 yolu) %96,2, B tanımla (son nota
eksik hatası yerleştirilmezse ya da referans çaldığı sürece "kayıt bitti" sayılmazsa) %100. n = 25–26'da bir nota ≈ 4 puan:
%98 ancak büyütülmüş kümede (dev-ek) sınanabilir.

## 4. Ön-kayıt (ÖLÇÜMDEN ÖNCE; motor düzeltmesi, sınıf A haksız)

**Yöntem.** `SembolikKontrolMotoru.Ayar.eksikKomsuKisaSn` (varsayılan 0 = KAPALI, davranış bit bit aynı; birim test
`KisaKomsuEksikTest`). Eşleşmeyen yazılı notanın penceresi sesli, ses komşu notanın bölütünden ve perdesi bu notaya uzaksa
eski kural EKSİK der; notanın kayıttaki süresi (bükmeyle) eşikten kısaysa gri (KISA_NOTA). Tek aday: **0,30 sn** (gerekçe:
şarkıcı portamentosu 0,1–0,2 sn + KISA_SN 0,15; ayar taraması yok). Sessiz pencere (eksik notanın asıl yolu) ve uzun nota
etkilenmez. PERDE haksızlarına (pencere kayması) bu yöntem dokunmaz; onlar ayrı iş.

**Ölçüm.** dev-ek eğitim yarısı (`KONTROL_REFUSTU_BOLME=egitim`), tam kâhin bayraksız, `KONTROL_EKSIK_KOMSU_KISA=0.3`
(çıktı `.../kahintam/ek0.3`), tabanla aynı koşuda karşılaştırma; ayrıca ANA (bayraklı R2-A yolu, ürün hizası). Dış yarı
yalnız seçilirse, bir kez.

**Başarı ölçütü (hepsi; M-RU tanımları aynen, gevşetilmez).** (1) kulaklık ve eşliksiz satırlarında haksız (M-RU.3)
tabandan düşük; (2) yakalama (M-RU.4) gerilemez ve değ. yok'u (hatalı notada) artmaz; (3) gri (M-RU.5) ≤ %10 kalır ve
taban + 1 puandan fazla artmaz; (4) ANA'da M-RU.3/4/5/6 gerilemez. Tutmazsa YASAKLI Y-70'ten itibaren.

## 5. Üreteç düzeltmesi (sınıf C) — küme yeniden üretimi ürün sahibinin kararı

`scripts/kontrol_refustu_kulliyat.py --giris-tam-nota`: korist parça başından önce başlamış notayı söylemez, ilk tam notadan
girer (her parçada; geri sarmadan sonra da). Etiketler (`notalar[]`, `yer`) değişmez; ses değişir (sentez tohumu akışı
kayar). Bayraksız üretim bayt bayt eskisi (dev kulaklık + eşliksiz 40 kayıtta `cmp` ile doğrulandı). Açıkken değişecek
kayıtlar: kısmi kapsamlı (ya da geri sarmalı / duraklatmalı) ve parça başı bir notanın ortasına düşen her kayıt; dev'de
kulaklık/eşliksiz 40'ın 36'sı (§6), ANA ve susar'da da aynı oran beklenir. Tam kapsamlılar (parça eser başından)
değişmez.

## 6. `--giris-tam-nota` ile sesi değişen dev kayıtları (kulaklık + eşliksiz; üretilerek `cmp` ile)

Değişen 36: rd-0002, 0005, 0012, 0015, 0022, 0025, 0032, 0035, 0042, 0045, 0052, 0055, 0062, 0065, 0072, 0075, 0082,
0085, 0092, 0095, 0102, 0105, 0112, 0115, 0122, 0125, 0132, 0135, 0142, 0152, 0162, 0165, 0172, 0175, 0182, 0192.
Aynı 4: rd-0145, 0155, 0185, 0195 (tam kapsam). `dogruluk.json` 40'ında da yalnız `refustu.giris_tam_nota` alanı eklenir.
ANA/susar listesi yeniden üretimde aynı yolla çıkar (parça başı bir nota içindeyse değişir). Bayrak kapalı üretim 40/40 bayt
bayt aynı.

## 7. Teşhis koşuları (dev kulaklık + eşliksiz 40 kayıt; seçim değil — ön-kayıt ölçümü dev-ek eğitim yarısında)

Tam kâhin bayraksız. Hücre: haksız (değ. yok) / yakalama (değ. yok) / gri.

| Ses | Motor | Kulaklık (n=26) | Eşliksiz (n=25) |
|---|---|---|---|
| mevcut dev | taban | %2,9 (%9,8) / %92,3 (%7,7) / %9,6 | %1,0 (%4,8) / %88,0 (%12,0) / %5,3 |
| mevcut dev | `eksikKomsuKisaSn` 0,3 | %1,1 (%11,4) / %92,3 (%7,7) / **%11,1** | %0,7 (%5,1) / %88,0 (%12,0) / %5,6 |
| `--giris-tam-nota` | taban | %1,8 (%8,8) / %88,5 (%7,7) / %8,7 | %1,3 (%3,2) / %96,0 (%4,0) / %3,2 |
| `--giris-tam-nota` | `eksikKomsuKisaSn` 0,3 | %1,1 (%9,5) / %88,5 (%7,7) / %9,3 | %0,3 (%4,1) / %96,0 (%4,0) / %4,1 |

Okuma. (1) Üreteç düzeltmesi eşliksizde rd-0005'in iki hatasını kurtarır (%88 → %96). rd-0055 kesik parça olmadan da
kaçar: 4 ardışık aynı perde (75) uzun notası iki bölüte bölünür, dizi bir nota kayar → **A** (aynı perdeli ardışık notada
bölütleme/eşleme). Kulaklıkta yeni ses rd-0052'de bir kaçak doğurur: aynı perdeli önceki notadan (69 → 69) sonra EKSIK;
önceki notanın 0,17 sn'lik kuyruğu 1,1 sn'lik notanın penceresinin başında ölçülüp DOĞRU sayılır → **A** (pencere kapsaması
denetimi yok; eski seste rastlantıyla yakalanıyordu). (2) Motor bayrağı haksızı düşürür, yakalama ve hatalı notada değ. yok
aynı; ama mevcut dev kulaklıkta gri %9,6 → %11,1 (+1,5 puan): ön-kayıt §4 ölçüt (3) bu teşhiste TUTMUYOR. Bayrak
kapalı kalır; dev-ek eğitimde bir kez ölçülür, tutmazsa Y-70.

## 8. dev-ek EĞİTİM yarısı (kulaklık 109 kayıt / 141 hatalı nota, eşliksiz 108 / 125; tam kâhin bayraksız; sayılar bölmeyle tutuyor)

Taban: kulaklık yakalama %90,8 (değ. yok %6,4), haksız %1,6 (%6,5), gri %6,5; eşliksiz yakalama %87,2 (%8,0), haksız
%1,4 (%3,2), gri %3,6. Kaçan 13 + 16 nota tek tek (`py/kacan.py` dökümü; sınıf):

| Sınıf | Kulaklık | Eşliksiz | Kök neden |
|---|---|---|---|
| C üreteç: FAZLA perdesi sonraki notanın perdesi (6) ya da ≤ 100 c yakını (1) | 2 (re-0028, 0142) | 5 (0145, 0179, 0277, 0285, 0329) | `_hata_ekle` FAZLA'da "komşu notada yok" yorumu kodda uygulanmıyor (`k ∈ {±2, ±3}` rastgele): fazla, sonraki notanın 0,03–0,12 sn ERKEN girişiyle ayırt edilemez (ritim bu külliyatta yok) |
| C üreteç: etiketsiz kesik baş parçası, kâhin yer dizisi kayar | 0 | 5 (0235, 0245, 0301, 0377 ×2) | §1 ile aynı (`--giris-tam-nota`) |
| D geri sarma: 1. geçiş değerlendirilmez ("son geçiş kazanır") | 6 (0060, 0178, 0302, 0318, 0344; 0334 2. geçiş + duraklatma, motor o bölgede nota üretmedi) | — | ürün varsayımı ↔ ölçüt tanımı; Y-69 |
| A motor | 5: eşlik kapısı yanlış alarm (re-0236 ×2, eşlik puanı 0,0803 ≥ 0,08, bütün kayıt gri); pencere çöküşü (0200: hata perdesi önceki notanın perdesi, bölüt birleşir); aynı perdeli EKSIK'ta önceki notanın bölütü/kuyruğu DOĞRU (0186); 5 sn'lik fazla eşlenmedi (0150) | 5: aynı perdeli dizide eşleme kayması (0053 i8, 0351), eşleşmeyen uzun nota (0227, 0337), EKSIK penceresinde oktav ötesi çöp → gri (0095) | eşleme/pencere; eşlik kapısı eşik kenarı |
| B tanım: 50 c PERDE, doğal sapmayla gerçek 38 c, ölçülen 24 c (< 30 eşik) | 0 | 1 (0053 i5) | eklenen 50 c doğal ±20 c ile eşik altına düşebiliyor |

Haksız 49 (kulaklık 27, eşliksiz 22): 30'u < 0,35 sn kısa nota (EKSIK 22, PERDE 8; legato/kısa; §2 ile aynı A), 19'u uzun
notada pencere kayması / ölçüm (oktav ötesi çöp −515, +392, +1196 c; eşik kenarı 30–51 c): A. Kayan kayıtlarda (re-0235,
re-0155) haksız C kökenli.

Tavan (eğitim, kâhin): C düzelirse kulaklık %90,8 → %92,2, eşliksiz %87,2 → %95,2; D (bütün geçişler) kulaklıkta +4,3 →
%96,5; A 5 + 5 nota motor işiyle → kulaklık ~%100, eşliksiz ~%99,2; B (1) kalır. Yani %98 ancak C + D + A birlikte.

### 8.1 Ön-kayıt §4 ölçümü (eğitim; `eksikKomsuKisaSn` 0,3)

| Koşul | Haksız (değ. yok) | Yakalama (değ. yok) | Gri |
|---|---|---|---|
| kulaklık taban → bayrak | %1,6 (%6,5) → %0,9 (%7,1) | %90,8 (%6,4) → %90,8 (%6,4) | %6,5 → %7,1 |
| eşliksiz taban → bayrak | %1,4 (%3,2) → %1,2 (%3,4) | %87,2 (%8,0) → %87,2 (%8,0) | %3,6 → %3,8 |

Ölçüt (1) ✓, (2) ✓, (3) ✓ (gri ≤ %10, artış ≤ 1 puan); (4) ANA: §8.2.

## 9. Üreteç düzeltmesi 2 (sınıf C, FAZLA): `--fazla-komsu-uzak`

`kontrol_kulliyat._hata_ekle(..., fazla_komsu_uzak=True)`: FAZLA perdesi önceki ve sonraki notadan ≥ 2 yarım ses (≥ 200 c >
`fazlaUzakCent` 150) uzak; çekilen k uymazsa −k, sonra ±3/±2; hiçbiri uymazsa nota atlanır (RNG tüketimi aynı). Kapalıyken
bayt bayt eskisi (dev-ek re-0028/0053/0142/0329 `cmp` ile; mevcut `testdata-ozel/kontrol` üreteci parametreyi geçmez).
Açıkken (dogruluk.json komşularından, en az) değişecek kayıtlar: dev 9 (rd-0020, 0030, 0092, 0096, 0120, 0137, 0156,
0179, 0180), dev-ek 25 (re-0028, 0035, 0045, 0076, 0077, 0111, 0134, 0137, 0142, 0145, 0150, 0161, 0179, 0235, 0252, 0260,
0277, 0285, 0302, 0326, 0329, 0335, 0379, 0386, 0392), test 5 (rt-0055, 0091, 0095, 0096, 0107). `--giris-tam-nota` ile
birlikte kısmi kapsamlı neredeyse her kayıt değişir. Yeniden üretim kararı ürün sahibinin.

## 10. Ön-kayıt 2 (ÖLÇÜMDEN ÖNCE; sızıntı ajanının 9-A haksızları ve FAZLA bulgusu, moderatör 06.12)

Bulgular: (1) ANA eğitim kâhinde 4 FAZLA kaybı: fazla bölüt temiz seste var, komşu yazılı notaya < 150 c → fazla sayılmıyor.
Bu, §8'deki C ile aynı kök (üreteç FAZLA'yı komşu perdeye koyuyor); `--fazla-komsu-uzak` ile düzelir, motor kuralı
(`fazlaUzakCent`) değiştirilmez. (2) 9-A'nın açtığı motor haksızları: 0,06 sn notada sahte EKSIK (→ §4 `eksikKomsuKisaSn`
yolu, pencere komşu bölütünde ise) ve ±2 oktav sapma (→ aşağıdaki bayrak); +66 c PERDE ayrı (bu turda yok). (3) Hoca
kalıntısında EKSIK (−60 dB oran, ayrılamıyor): bilgi; sınıf D/B.

**Yöntem.** `Ayar.oktavYalnizBir` (varsayılan false = KAPALI, bit bit aynı; `KisaKomsuEksikTest.ikiOktavBayraklaGri`):
|k| ≥ 2 oktavlık sapma OKTAV değil, oktav ötesi → gri (R-3; külliyat yalnız ±1200 c ekler, iki oktav sapma çıkarım hatasıdır).
Tek aday, ayar yok. §4 ile birleşik aday: `eksikKomsuKisaSn` 0,3 + `oktavYalnizBir`.

**Ölçüm.** Resmî bölme eğitim yarısı: dev-ek (kulaklık, eşliksiz) ve dev ANA (bayraklı R2-A yolu), tam kâhin bayraksız /
ürün hizası, taban ile aynı kod. **Başarı ölçütü** §4 (1)–(4) aynen; ek olarak (5) yakalamada OKTAV yakalanan nota sayısı
düşmez. Tutmazsa Y-70'ten itibaren.

### 8.2 ANA (dev eğitim 63 kayıt, bayraklı R2-A, ürün hizası; e3)

Taban → bayrak: haksız %1,9 (%28,6) → %1,7 (%28,7); yakalama %72,5 (%26,4) → %72,5 (%26,4); gri %28,4 → %28,6; güvenilmez
%19,0 → %19,0. Ölçüt (4) TUTMADI (gri +0,2 puan). §4 yöntemi seçilmedi → YASAKLI Y-70; bayrak kapalı kalır; dış yarıda
ölçülmez.

### 10.1 Sonuç (eğitim)

dev-ek eğitim: haksız 49 → 48 nota (kulaklık %1,6 aynı, eşliksiz %1,4 → %1,3), yakalama 237 aynı (değ. yok aynı), gri
189 → 190. ANA eğitim: haksız %1,9 → %1,8, yakalama %72,5 aynı, gri %28,4 → %28,5, güvenilmez aynı. Ölçüt (4) TUTMADI
(1 nota gri) → Y-71, seçilmedi. Gözlem: (4) yazıldığı haliyle her haksız→gri takasını reddeder; sızıntı ajanının 9-A'sı
için iki kural birlikte bile ANA'da en çok 2 haksız kapatır. Takasın kabulü ürün sahibinin kararı (ölçüt değiştirilmedi).
`kontrol.*` testleri yeşil (yeni testlerle).

## K-080 ile değişen ölçüt (Ekrem, 06.12.2026; ölçümden ÖNCE işlendi)

Bu belgedeki "gri gerilemez" / "gri ≤ taban + … puan" / "ANA gerilemez (M-RU.5)" şartları bundan sonraki her ölçümde
şöyle okunur (K-080, R-3 ile uyumlu): bir aday haksız kırmızıyı griye çevirerek griyi artırdığında, aynı satırda (her koşul
ayrı: ANA, kulaklık, eşliksiz, susar dışı) aşağıdaki **üç şart birlikte** sağlanıyorsa gri artışı gerileme SAYILMAZ:

1. haksız ceza azalır (M-RU.3 oranı VE haksız kırmızı nota sayısı tabandan düşük);
2. gri ≤ %10 kalır (M-RU.5 hedefi; o koşulun satırında);
3. hata yakalama düşmez (M-RU.4 yakalanan nota sayısı ve oranı tabandan az değil).

Biri sağlanmazsa eski şart aynen geçerlidir. "Değ. yok yükselerek gelen iyileşme sayılmaz" kuralı yakalama ve yer için
aynen geçerlidir (yakalama/yer artışı, o satırın değ. yok oranı da arttıysa iyileşme sayılmaz). Öbür şartlar (susar
puanlanan ≤ %1 ve yeşil 0, güvenilmez gerilemez, kulaklık/eşliksiz gerilemez) değişmez. Geçmiş kararlar (Y-70, Y-71, Y-80)
eski ölçümle seçilmez; v3 + K-079 külliyatında yeni şartla yeniden ölçülür (ön-kayıt `v5-refustu-tur6-onkayit.md`).
