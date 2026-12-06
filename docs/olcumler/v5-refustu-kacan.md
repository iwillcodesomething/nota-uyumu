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
