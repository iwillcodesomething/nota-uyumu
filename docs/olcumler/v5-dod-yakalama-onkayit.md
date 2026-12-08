# v5 DoD yakalama — kulaklık ve eşliksiz (K-081): teşhis ve ön-kayıt

Tarih 06.12.2026. Dal `v5-dod-yakalama` (56370a0'dan). Külliyat v3 + K-079 (`kontrol-refustu-v3`, salt okunur). Kapsam K-081:
yalnız kulaklıklı ve eşliksiz kayıt. Bu belgenin §1–§4'ü ölçümden ÖNCE commit edilir; sonuçlar §5'e sonradan eklenir.

## 0. Taban ve ölçüm yolu

- **Taban U (ürün):** `KontrolAyari()` ile aynı motor ayarı: `referansHizalama = false`, kalıntı yok. Ölçüm testinin eski
  varsayılanı (`Ayar()`, referans hizalaması açık = tur 6'nın B'si) ürün değildir; teste `KONTROL_REF_HIZA=0` eklendi.
  dev-ek eğitim ve dev eğitimde U ile B bütün kayıtlarda bit bit aynı (217 + 91 döküm `cmp`), tur 6 T satırlarıyla da aynı.
- **K (kâhin):** `KONTROL_KAHIN_TAM=1` (yer, hiza ve referans → nota eşlemesi `dogruluk.json`'dan; çıkarım ve puanlama aynı).
- Bütün teşhis ve seçim EĞİTİM yarısında (`KONTROL_REFUSTU_BOLME=egitim`); dış yarı yöntem başına bir kez; test kümesi yok.

## 1. Teşhis (eğitim; U → K; parantez değerlendirilemedi)

| Küme | Koşul | Kayıt | Yer U → K | Yakalama U → K | Haksız U → K | Gri U → K |
|---|---|---|---|---|---|---|
| dev-ek | kulaklık | 109 | %84,4 (%9,2) → %100 | 120/134 %89,6 (%10,4) → 133/134 %99,3 (%0) | %2,1 33 → %2,0 34 | %11,1 → %5,4 |
| dev-ek | eşliksiz | 108 | %82,4 (%11,1) → %100 | 111/125 %88,8 (%8,8) → 114/125 %91,2 (%6,4) | %1,3 19 → %1,5 24 | %7,7 → %4,3 |
| dev | kulaklık | 9 | %88,9 → %100 | 9/10 %90,0 (%10,0) → 9/10 | %0,9 1 → %0,8 1 | %16,0 → %10,4 |
| dev | eşliksiz | 10 | %70,0 (%30,0) → %100 | 13/16 %81,2 (%18,8) → 14/16 %87,5 (%12,5) | %0 0 → %0,7 1 | %10,8 → %7,2 |

Kaçan ve gri hatalı notaların tek tek sınıflaması (U dökümü K dökümüyle; betik `sinifla.py`, satır satır liste
dodyak/sinif-*.txt). **hiza**: K'da yakalanıyor (yer, bükme, geri sarmada geçiş); **motor**: K'da da kaçıyor, çıkarım/eşleme
(nota eşleşmedi, yanlış yeşil, eşlik kapısı); **puanlama**: K'da eşlendi ama karar yanlış; **külliyat**: etiket/tanım.

| Küme / koşul | Kaçan (değ. yok) | hiza | motor | puanlama | külliyat |
|---|---|---|---|---|---|
| dev-ek kulaklık (n 134) | 14 (14) | 13 | 1 (re-0186 i5 EKSİK, K'da yanlış yeşil) | 0 | 0 |
| dev-ek eşliksiz (n 125) | 14 (11) | 3 (yer: re-0145 kenar, re-0301 / re-0387 bulamadım) | 10 | 0 | 1 (re-0053 i5: 50 c eklendi, 24 c ölçüldü) |
| dev kulaklık (n 10) | 1 (1) | 0 | 0 | 0 | 1 (rd-0132: kayıt sonunda EKSİK) |
| dev eşliksiz (n 16) | 3 (3) | 1 (rd-0055 bulamadım) | 2 (rd-0005 bulamadım, K'da da) | 0 | 0 |

dev-ek eşliksiz motor 10: eşlik kapısı yanlış alarmı re-0285 (puan 0,0857 ≥ 0,08; bütün kayıt gri: 4 hata), aynı perdeli /
yinelenen motifte eşleme bir-iki nota kayıyor (re-0227 i8: hatalı nota FAZLA sayıldı, dizi iki nota kaydı; re-0293 ×2: dört
ardışık 72, OKTAV hatası komşu notaya yazıldı; re-0053 i8; re-0351 i9), eşleşmeyen nota penceresinde oktav ötesi ölçüm → gri
(re-0095). Haksız (temiz notada kırmızı): dev-ek kulaklık 33 (4'ü hiza, 29 puanlama/motor), eşliksiz 19 (puanlama/motor):
v5-refustu-kacan §2/§8 ile aynı kökler (kısa legato notada komşu bölütü, pencere kayması).

Okuma: **kulaklıkta açığın tamamı hizalama** (K'da %99,3, değ. yok %0, gri %5,4). Yer hataları da (re-0100, re-0186, re-0384
bulamadım; re-0010, re-0310, re-0344 kenar) ve geri sarmalı kayıtlarda ilk geçişin değerlendirilmesi (re-0042, re-0060,
re-0302, re-0334, re-0344; K-079 "son geçiş kazanır" ürün davranışı) eski sembolik yoldan: kulaklık kaydında referans kayda
sızmadığı için ürün referansı hiç kullanmıyor. **Eşliksizde** hiza payı küçük (3 nota, yer); kalan motor eşleme ve eşlik kapısı.

Koordinatör notu (tur 7): kulaklıkta GCC hizası bazen sahte parça buluyor (re-0320, rd-0032). Aşağıdaki H yöntemi ürün yolunda
(`referansHizalama = false`) GCC'yi hiç çağırmaz; sahte GCC parçası bu yola giremez.

## 2. Yöntemler (hepsi bayrak arkasında, varsayılan KAPALI; kapalıyken bit bit aynı)

**H — kulaklık hizası koristin sesinden** (`SembolikKontrolMotoru.Ayar.kulaklikHiza`, `KulaklikHizalama.kt`; ölçüm
`KONTROL_KULAKLIK_HIZA=1`). Çalınan referans verilmiş ve dalga biçimi hizası yokken: referans → nota eşlemesi
(`ReferansNotaEslemesi.kur`, kroma DTW) ile her referans anında partinin beklenen yazılı perdesi; kaydın perde izi (SwiftF0,
50 ms ızgara) buna Viterbi ile hizalanır. Durum = öteleme (referans − kayıt) ve "referans çalmıyor"; aynı öteleme 0, ±1 ızgara
1,0, sıçrama (duraklatma, geri sarma) 8,0; çerçeve maliyeti perde SINIFI uzaklığı (tavan 2 yarım ses; oktav hatası hizayı
bozmasın), sesli-sus 0,6, sessiz-beklenen 0,4, dış sesli 0,8 / sessiz 0,1. Parça: atlamasız ardışık çerçeveler, baştaki ve
sondaki sessizlik kırpılır, ≥ 1,5 sn, ≥ 1,0 sn sesli kanıt ve kanıtın ≥ %60'ı perde sınıfında uyumlu. Kabul: toplam ≥ 3 sn
sesli, uyum ≥ %50; yoksa eski yol. Parçalar motorun mevcut referans yoluna (yer, bükme, bölge, son geçiş kazanır) GCC hizası
gibi verilir; puanlama, çıkarım, eşikler değişmez. Hedefe bakmaz (yazılı perde yalnız konum için; ölçülen perde değişmez, Y-1).
Değerler sabit; ayar taraması yok. Geliştirmede yalnız HİZA doğruluğu (yakalama değil) eğitim kulaklıkta teşhis edildi
(`KulaklikHizaTeshisTest`): söylenen notaların kayıt başı → yazılı zaman ±0,25 sn içinde: kâhin eşlemeyle %92,7, ürün
eşlemesiyle %77,3, ürün eşlemesi tutuşlu (0,2) %81,2; ürün eşlemesinin kendisi %81,5 / tutuşlu %86,6. Bu teşhiste parça kanıt
şartı (sessizlik kırpma) eklendi (%87,4 → %92,7 kâhin eşlemeyle).
- **H1:** H, eşleme tutuşsuz (`ReferansNotaEslemesi` varsayılanı).
- **H2:** H + eşlemede tutuş 0,2 (`KONTROL_REFUSTU_TUTUS=0.2` = `refNotaTutusCezasi`; tur 7'de fermata kuyruğu için; ürün
  yolunda (`referansHizalama = false`) yalnız H'nin eşlemesini değiştirir).

**A1 / A2 — K-080 ile koşul bazında yeniden** (YASAKLI Y-70 / Y-71; fark: K-081 ile ANA satırı kapsam dışı, şart koşul
bazında kulaklık ve eşliksizde; ve H ile birlikte, çünkü kulaklıkta K-080 şart 2'yi (gri ≤ %10) bozan şey hizalamadan gelen
gri: K'da kulaklık grisi %5,4). A1 `KONTROL_EKSIK_KOMSU_KISA=0.3`, A2 `KONTROL_OKTAV_BIR=1`; değerler önceki ön-kayıtlardaki tek
aday.

**Aday listesi (eğitim):** H1, H2, A1, A2, Hx + A1, Hx + A2, Hx + A1 + A2 (Hx: H1 ve H2'den §3'e göre tutan ve seçilen;
ikisi de tutmazsa Hx'li birleşimler koşulmaz). Puanlama için ayrı bir yeni yöntem bu turda yok: teşhiste kaçanlar arasında
puanlama sınıfı 0 (eşliksizdeki motor eşleme kayması ve eşlik kapısı sonraki iş; §6).

## 3. Başarı ölçütü (gevşetilmez; her satırda değerlendirilemedi oranı)

Satırlar (her biri ayrı, U ile aynı yarı): dev kulaklık, dev eşliksiz, dev-ek kulaklık, dev-ek eşliksiz. Bir aday ancak
HEPSİ sağlanırsa **tutar**:
1. **Yakalama:** hiçbir satırda yakalanan nota sayısı ve oranı U'dan düşük değil. Yakalama artışı o satırın değ. yok oranı da
   arttıysa iyileşme sayılmaz ("değ. yok yükselerek gelen iyileşme sayılmaz"); hatalı notada değ. yok artışı gerilemedir.
2. **Haksız artmaz:** hiçbir satırda haksız oranı ve haksız nota sayısı U'dan yüksek değil.
3. **Gri:** her satırda gri ≤ U; YA DA (K-080) o satırda üçü birden: haksız oran ve nota sayısı U'dan düşük, gri ≤ %10,
   yakalama düşmez. K-080 yalnız üç şart birlikte tutarsa geçerli; biri eksikse gri artışı gerilemedir.
4. **Yer:** doğru yer oranı U'dan düşük değil; yer değ. yok (bulamadım) artmaz.
5. **Güvenilmez** (eşlik kapısı) artmaz.
6. **Diğer koşul gerilemez:** 1–5 her iki koşulda ve her iki kümede ayrı ayrı (kulaklığa yönelik yöntem eşliksizi, eşliksize
   yönelik kulaklığı geriletemez).
7. **v4 ölçütleri gerilemez:** bayraklar varsayılan kapalı; ürün ve v4 yolları bit bit aynı (birim test + tam jvmTest yeşil;
   `RefustuEsitlikTest` altınları değişmez).
8. **İyileşme:** en az bir satırda yakalama, haksız, gri ya da yer U'dan kesin iyi (değ. yok yükselmeden). Değişiklik yoksa
   "etkisiz".

DoD hedefleri (§E: yakalama nota kaynağıyla ≥ %99, referans ses kaynağıyla ≥ %98; haksız ≤ %2; değerlendirilemeyen ≤ %10, her
koşul ayrı; yer ≥ %98) her satırda ayrıca raporlanır; "tutar" için şart değil (bu tur hedefe yaklaşmayı ölçer).

## 4. Seçim ve dış yarı

- Seçim yalnız eğitimde: tutan adaylar içinden en yüksek dev-ek kulaklık yakalama, eşitlikte dev-ek eşliksiz yakalama, sonra en
  düşük toplam haksız, sonra en basit.
- Eğitimde tutan her aday dış yarıda (dev dış + dev-ek dış) BİR kez, U'nun dış koşusuna karşı aynı §3 ölçütüyle. Dışta
  tutmayan seçilmez. Dış sonucu ayrıntılı incelenmez (dış teşhis yok).
- Kazanan bayrak arkasında, varsayılan kapalı verilir; varsayılana geçiş ana oturumun kararı. Tutmayanlar YASAKLI Y-130'dan.

## 2.1 Ek ön-kayıt (H1/H2 eğitim sonucundan sonra, H3/H4 ÖLÇÜLMEDEN önce yazıldı ve commit edildi)

H1 ve H2 eğitimde dev-ek kulaklığı geriletti (§5.1: yakalama %89,6 → %80,6 / %82,1, yer %84,4 → %70,6 / %75,2): §3'e göre
TUTMADI. Eğitimde yer'i bozulan 23 kaydın teşhisi (yalnız hiza parçaları ve yer; sonuç ölçütü değil): Viterbi tekrarlı
müzikte ötelemeyi ileri-geri sıçratıyor (ör. re-0034: gerçek tek parça, tahmin 3 parça; ortadaki parça eşdeğer bir tekrara
atlıyor), motorun "son geçiş kazanır" kuralı bu sahte sıçramayı geri sarma sayıp önceki bölümü atıyor (yer 1–16 → 1–8);
ayrıca referans → nota eşlemesinin (kroma DTW) hatası (kayıt başı → yazılı ±0,25 sn %81,5) ince hizaya doğrudan giriyor.
İki yeni aday (değerler sabit, tarama yok):

- **H3 — yönlü sıçrama:** H1 + ötelemeyi ARTIRAN sıçramanın cezası 24 (= 3 × 8; azaltan sıçrama 8 kalır). Gerekçe: gerçek
  duraklatma ve geri sarma ötelemeyi (referans − kayıt) yalnız azaltır; artıran sıçrama yalnız ileri sarmada olur.
  (`KONTROL_KULAKLIK_HIZA=1 KONTROL_KH_YUKARI=24`; `Ayar.kulaklikYukariCeza`.)
- **H4 — kaba hiza + sembolik ince eşleme:** H3 hizası yalnız iki kaba bilgi için: (i) geri sarmada önceki geçiş: parçalar
  kayıt sırasının tersinden, yazılı aralığının yarıdan çoğu sonraki parçalarca kaplanan parçanın kayıt aralığındaki bölütler
  düşer (K-079, son geçiş kazanır); (ii) yer araması (Smith–Waterman) tutulan parçaların yazılı aralığı ± 2 sn ile sınırlanır.
  Yer, bükme, bölge ve nota eşlemesi eski sembolik yoldan (eşleme hatası ince hizaya girmez). Aralıkta yer bulunamazsa eski
  arama (süzülmüş bölütlerle). (`KONTROL_KULAKLIK_KABA=1 KONTROL_KH_YUKARI=24`; `Ayar.kulaklikKaba`.)
- Sonra (§2'deki gibi) tutan Hx (H3/H4; ikisi de tutarsa §4 seçimi) ile Hx + A1, Hx + A2, Hx + A1 + A2. A1 ve A2 tek başına
  §2'deki gibi.
- Ölçüt (§3), seçim ve dış yarı (§4) aynen. H1, H2 YASAKLI'ya (Y-130'dan).

## 2.2 Ek ön-kayıt (H3/H4 eğitim sonucundan sonra, H5/H6 ÖLÇÜLMEDEN önce yazıldı ve commit edildi)

H3 ve H4 eğitimde dev-ek kulaklığı geriletti (H3: yakalama %89,6 → %76,1, gri %11,1 → %18,5, yer %84,4 → %67,9; H4: %82,8,
gri %15,6, yer %73,4; dev kulaklıkta H3 yer %88,9 → %77,8, H4 gri %16,0 → %18,1): §3'e göre TUTMADI. H1–H4'ün ortak noktası,
Viterbi'nin beklenen perdeyi referans → nota eşlemesinden (kroma DTW; teşhiste doğru %81,5) almasıydı. İki yeni aday (değerler
sabit, tarama yok):

- **H5 — eşlemesiz kroma hizası + kaba yol:** aynı Viterbi (50 ms ızgara, sıçrama cezaları H3'teki gibi: artıran 24, azaltan 8),
  ama çerçeve maliyeti koristin perde sınıfı ↔ referans SESİNİN kroması (8 kHz, 50 ms adım): sesli korist ve çalan referans
  1 − kroma[sınıf] / en büyük kroma; referans susarken korist sesli 0,6; referans çalarken korist sessiz 0,15; ikisi sessiz 0.
  Parça kabulü H2'deki gibi (uyum: kroma[sınıf] / en büyük ≥ 0,5). Kaba yol H4'teki gibi, ama önceki geçiş REFERANS zamanında
  (eşlemesiz) örtüşmeyle (> %50) düşer; yer araması bütün yazılıda (süzülmüş bölütlerle). (`KONTROL_KULAKLIK_KROMA=1
  KONTROL_KH_YUKARI=24`; `Ayar.kulaklikKroma`.)
- **H6 — H5 + eşlemeyle sınırlı yer araması:** tutulan parçaların referans aralığı eşlemeyle yazılıya çevrilir, yer araması
  ± 4 sn ile sınırlanır (eşleme yoksa ya da aralık 4 notadan kısaysa bütün yazılı). (`... KONTROL_KH_KROMA_PAY=4`;
  `Ayar.kulaklikKromaPay`.)
- Teşhis (ölçüt değil): `KulaklikHizaTeshisTest` kroma hizasının referans zamanı doğruluğunu (`kromaR`, gerçek referans anına
  ±0,25 sn) ve kâhin eşlemesiyle not doğruluğunu (`kromaK`, hizaK ile karşılaştırılabilir) yazar.
- Sonra (§2'deki gibi) tutan Hx ile A1/A2 birleşimleri. Ölçüt (§3), seçim ve dış yarı (§4) aynen. H3, H4 YASAKLI'ya.

## 2.3 Ek ön-kayıt (A1/A2 eğitim sonucundan sonra, A1E/A2E ÖLÇÜLMEDEN önce yazıldı ve commit edildi)

A1 ve A2 eğitimde (§5): eşliksiz satırlarında K-080'in üç şartı tuttu (dev-ek eşliksiz haksız 19 → 15 / 18, gri %7,7 → %7,9 /
%7,7, yakalama aynı; dev eşliksiz değişmedi), ama dev-ek kulaklıkta gri %11,1 → %11,6 / %11,2 (> %10, K-080 şart 2 yok):
TUTMADI. "K-080 koşul bazında" görevini ürünün bilebileceği bir koşulla uygulayan aday: ürün kaydın eşliksiz mi kulaklıklı mı
olduğunu çalınan referansın verilip verilmediğinden bilir (külliyatta eşliksiz ⇔ referans dosyası yok; 220/220 kayıt).

- **A1E:** A1 (`eksikKomsuKisaSn` 0,3) yalnız referanssız kayıtta; referans verildiyse kapalı. (`KONTROL_EKSIK_KOMSU_KISA=0.3
  KONTROL_A_ESLIKSIZ=1`; `Ayar.ayrimYalnizEsliksiz`.)
- **A2E:** A2 (`oktavYalnizBir`) aynı kapıyla. (`KONTROL_OKTAV_BIR=1 KONTROL_A_ESLIKSIZ=1`.)
- **A1E + A2E:** ikisi birlikte.
- Dürüstlük notu: kapı, A1/A2'nin EĞİTİM sonucunda kulaklık satırını geriletip eşliksizi iyileştirdiği görüldükten sonra
  seçildi; bu yüzden dış yarı (yöntem başına bir kez, §4) asıl sınavdır. Değerler sabit (önceki ön-kayıtların tek adayı).
- Ölçüt (§3), seçim ve dış yarı (§4) aynen; taban U (ürün yolu, `KONTROL_REF_HIZA=0`).

## 5. Sonuçlar

### 5.1 Eğitim (dev + dev-ek; U = ürün yolu `KONTROL_REF_HIZA=0`; K = kâhin satırı, aday değil)

| Aday | Küme | Koşul | Yakalama (değ. yok) | Haksız | Gri | Yer (değ. yok) |
|---|---|---|---|---|---|---|
| U | dev | kulaklik | 9/10 %90,0 (%10,0) | %0,9 1 | %16,0 | %88,9 (%0,0) |
| U | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| U | dev-ek | kulaklik | 120/134 %89,6 (%10,4) | %2,1 33 | %11,1 | %84,4 (%9,2) |
| U | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %1,3 19 | %7,7 | %82,4 (%11,1) |
| K | dev | kulaklik | 9/10 %90,0 (%10,0) | %0,8 1 | %10,4 | %100,0 (%0,0) |
| K | dev | esliksiz | 14/16 %87,5 (%12,5) | %0,7 1 | %7,2 | %100,0 (%0,0) |
| K | dev-ek | kulaklik | 133/134 %99,3 (%0,0) | %2,0 34 | %5,4 | %100,0 (%0,0) |
| K | dev-ek | esliksiz | 114/125 %91,2 (%6,4) | %1,5 24 | %4,3 | %100,0 (%0,0) |
| H1 | dev | kulaklik | 9/10 %90,0 (%10,0) | %0,9 1 | %16,0 | %88,9 (%0,0) |
| H1 | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| H1 | dev-ek | kulaklik | 108/134 %80,6 (%18,7) | %2,7 41 | %15,6 | %70,6 (%0,9) |
| H1 | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %1,3 19 | %7,7 | %82,4 (%11,1) |
| H2 | dev | kulaklik | 9/10 %90,0 (%10,0) | %0,8 1 | %11,8 | %88,9 (%0,0) |
| H2 | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| H2 | dev-ek | kulaklik | 110/134 %82,1 (%17,2) | %2,9 45 | %13,1 | %75,2 (%0,9) |
| H2 | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %1,3 19 | %7,7 | %82,4 (%11,1) |
| H3 | dev | kulaklik | 9/10 %90,0 (%10,0) | %0,9 1 | %13,2 | %77,8 (%0,0) |
| H3 | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| H3 | dev-ek | kulaklik | 102/134 %76,1 (%23,9) | %3,0 44 | %18,5 | %67,9 (%0,9) |
| H3 | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %1,3 19 | %7,7 | %82,4 (%11,1) |
| H4 | dev | kulaklik | 9/10 %90,0 (%10,0) | %0,9 1 | %18,1 | %88,9 (%0,0) |
| H4 | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| H4 | dev-ek | kulaklik | 111/134 %82,8 (%16,4) | %2,1 32 | %15,6 | %73,4 (%6,4) |
| H4 | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %1,3 19 | %7,7 | %82,4 (%11,1) |
| H5 | dev | kulaklik | 6/10 %60,0 (%40,0) | %0,0 0 | %54,2 | %11,1 (%33,3) |
| H5 | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| H5 | dev-ek | kulaklik | 86/134 %64,2 (%36,6) | %3,1 35 | %37,5 | %45,9 (%19,3) |
| H5 | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %1,3 19 | %7,7 | %82,4 (%11,1) |
| H6 | dev | kulaklik | 6/10 %60,0 (%40,0) | %1,6 1 | %52,8 | %22,2 (%22,2) |
| H6 | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| H6 | dev-ek | kulaklik | 85/134 %63,4 (%37,3) | %3,2 37 | %36,8 | %47,7 (%14,7) |
| H6 | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %1,3 19 | %7,7 | %82,4 (%11,1) |
| A1 | dev | kulaklik | 9/10 %90,0 (%10,0) | %0,9 1 | %16,0 | %88,9 (%0,0) |
| A1 | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| A1 | dev-ek | kulaklik | 120/134 %89,6 (%10,4) | %1,5 24 | %11,6 | %84,4 (%9,2) |
| A1 | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %1,0 15 | %7,9 | %82,4 (%11,1) |
| A2 | dev | kulaklik | 9/10 %90,0 (%10,0) | %0,9 1 | %16,0 | %88,9 (%0,0) |
| A2 | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| A2 | dev-ek | kulaklik | 120/134 %89,6 (%10,4) | %1,9 31 | %11,2 | %84,4 (%9,2) |
| A2 | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %1,2 18 | %7,7 | %82,4 (%11,1) |
| A1E | dev | kulaklik | 9/10 %90,0 (%10,0) | %0,9 1 | %16,0 | %88,9 (%0,0) |
| A1E | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| A1E | dev-ek | kulaklik | 120/134 %89,6 (%10,4) | %2,1 33 | %11,1 | %84,4 (%9,2) |
| A1E | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %1,0 15 | %7,9 | %82,4 (%11,1) |
| A2E | dev | kulaklik | 9/10 %90,0 (%10,0) | %0,9 1 | %16,0 | %88,9 (%0,0) |
| A2E | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| A2E | dev-ek | kulaklik | 120/134 %89,6 (%10,4) | %2,1 33 | %11,1 | %84,4 (%9,2) |
| A2E | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %1,2 18 | %7,7 | %82,4 (%11,1) |
| A12E | dev | kulaklik | 9/10 %90,0 (%10,0) | %0,9 1 | %16,0 | %88,9 (%0,0) |
| A12E | dev | esliksiz | 13/16 %81,2 (%18,8) | %0,0 0 | %10,8 | %70,0 (%30,0) |
| A12E | dev-ek | kulaklik | 120/134 %89,6 (%10,4) | %2,1 33 | %11,1 | %84,4 (%9,2) |
| A12E | dev-ek | esliksiz | 111/125 %88,8 (%8,8) | %0,9 14 | %8,0 | %82,4 (%11,1) |

### 5.2 Eğitim kararları (§3)

| Aday | Karar | Gerileyen satır |
|---|---|---|
| H1 | TUTMAZ | dev-ek kulaklık: yakalama, değ. yok, haksız, gri, yer |
| H2 | TUTMAZ | dev-ek kulaklık: yakalama, değ. yok, haksız, gri, yer |
| H3 | TUTMAZ | dev-ek kulaklık (hepsi); dev kulaklık yer |
| H4 | TUTMAZ | dev-ek kulaklık (hepsi); dev kulaklık haksız/gri |
| H5 | TUTMAZ | dev-ek ve dev kulaklık (hepsi) |
| H6 | TUTMAZ | dev-ek ve dev kulaklık (hepsi) |
| A1 | TUTMAZ | dev-ek kulaklık gri %11,1 → %11,6 (> %10, K-080 şart 2 yok) |
| A2 | TUTMAZ | dev-ek kulaklık gri %11,1 → %11,2 (K-080 şart 2 yok) |
| A1E | TUTAR | — (dev-ek eşliksiz haksız 19 → 15, K-080 takas) |
| A2E | TUTAR | — (dev-ek eşliksiz haksız 19 → 18, K-080 takas) |
| A1E + A2E | TUTAR | — (dev-ek eşliksiz haksız 19 → 14, gri %7,7 → %8,0, K-080 takas) |

Hx tutmadığından Hx + A birleşimleri koşulmadı. Teşhis (`KulaklikHizaTeshisTest`, dev-ek eğitim kulaklık, n = 1927 nota,
±0,25 sn): H3 hizası kâhin eşlemeyle %92,8, ürün eşlemesiyle %75,2; kroma hizası (H5) referans zamanında %36,0 (kâhin
eşlemeyle %35,8). Eğitim seçimi (§4): yakalama eşit; en düşük toplam haksız → **A1E + A2E**.

### 5.3 Dış yarı (eğitimde tutan üç aday, her biri BİR kez; taban U dış)

| Aday | Küme | Koşul | Yakalama (değ. yok) | Haksız | Gri | Yer (değ. yok) |
|---|---|---|---|---|---|---|
| U | dev | kulaklık | 12/15 %80,0 (%13,3) | %3,4 5 | %14,4 | %81,8 (%9,1) |
| U | dev | eşliksiz | 9/9 %100,0 (%0,0) | %2,5 4 | %0,6 | %90,0 (%0,0) |
| U | dev-ek | kulaklık | 80/91 %87,9 (%12,1) | %1,3 17 | %8,8 | %90,1 (%5,5) |
| U | dev-ek | eşliksiz | 90/102 %88,2 (%11,8) | %1,0 13 | %5,9 | %91,3 (%2,2) |
| A1E = A1E + A2E | dev | eşliksiz | 9/9 %100,0 (%0,0) | %0,6 1 | %2,3 | %90,0 (%0,0) |
| A1E = A1E + A2E | dev-ek | eşliksiz | 90/102 %88,2 (%11,8) | %0,6 8 | %6,2 | %91,3 (%2,2) |
| A2E | dört satır | — | U ile aynı | | | |

Kulaklık satırları üç adayda da U ile aynı. Kararlar: **A1E TUTAR** (K-080 takası iki eşliksiz satırda; üç şart birlikte),
**A1E + A2E TUTAR** (dışta A1E ile aynı sayılar), **A2E ETKİSİZ** (dışta hiçbir satır değişmedi; seçilmez).

### 5.4 Seçim ve sonuç

§4'e göre (eğitim sırası): yakalama eşit, toplam haksız A1E + A2E'de en düşük (eğitim 14 / 15) → **A1E + A2E** seçildi;
dışta A1E ile aynı olduğundan A2E katkısı yalnız eğitimde (1 nota). Bayraklar varsayılan KAPALI
(`ayrimYalnizEsliksiz`, `eksikKomsuKisaSn` 0,3, `oktavYalnizBir`); varsayılana geçiş ana oturumun kararı.
DoD'ye uzaklık değişmedi: yakalama ve yer kulaklıkta ve eşliksizde hedefin altında (eğitim dev-ek kulaklık %89,6 / yer %84,4,
eşliksiz %88,8 / %82,4); kazanan yalnız eşliksizde haksızı düşürür. H1–H6 tutmadı (YASAKLI Y-130…Y-134).

