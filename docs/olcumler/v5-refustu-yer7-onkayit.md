# K-076 M-RU.1 yer, tur 7: v3 külliyatında yer hataları ve ön-kayıt

Tarih 2026-12-06. Dal `v5-refustu-yer7` (`origin/v5-refustu-kulliyat3` 28402a3'ten). Külliyat v3
(`kontrol-refustu-v3`, dev; yer kuralı `pay>=0.5`: yer, payının ≥ %50'si bir hiza parçasında kalan notalardan). Bölme
`dev/bolme.json`, bu belgedeki bütün teşhis ve seçim yalnız **eğitim** yarısında (`KONTROL_REFUSTU_BOLME=egitim`; refüstü 63,
kulaklık 9, eşliksiz 10, susar 9). Ölçüm kalıbı: R2-A kalıntı yolu, `KONTROL_KALINTI_ESIKLER=3,5`, tablolar e3.

## 1. v3 + C3 eğitim sınıflaması (ölçümden önce yapılan tek ölçüm: taban C0 ve önceki turun C3'ü)

C3 = `KONTROL_REFUSTU_TUTUS=0.2 KONTROL_REFUSTU_YER_KURALI=1 KONTROL_REFUSTU_YER_PAY=1.0` (önceki turun "kısmi" adayı).

| Aday | ANA yer | dur. yer | yakalama (değ. yok) | haksız (değ. yok) | gri | güvenilmez | kulaklık yer (değ. yok) | eşliksiz yer (değ. yok) | susar puanlanan / yeşil |
|---|---|---|---|---|---|---|---|---|---|
| C0 | %84,1 (63) | %81,8 | %73,6 (%25,3) | %1,6 (%26,0) | %25,9 | %12,7 | %88,9 (%0) | %70,0 (%30,0) | %4,2 / 0 |
| C3 | %88,9 (63) | %90,9 | %83,5 (%14,3) | %1,4 (%18,3) | %18,0 | %9,5 | %88,9 (%0) | %70,0 (%30,0) | %4,2 / **2** |

C3, v3'te iki yeni sorun taşıyor: (1) kenar kuralı pay 1,0, v3 külliyatının pay 0,5 kuralından katı (v2'deki "tümüyle sığan
nota" kuralına göre seçilmişti); (2) tutuş temizleme hizasını da değiştirdiği için susar rd-0178'de (pro-07087, partili hoca)
2 yeşil nota çıktı (C0: 0) → M-RU.2 "yeşil 0" bozuluyor.

Teşhis (`YerTeshisTest`, ölçüm değil): her kayıtta hiza parçaları gerçek parçalarla, referans → nota eşlemesi
(`ReferansNotaEslemesi`) ölçü başlarında üretecin bildiği eşlemeyle (`olcu_basi_referans_sn`) kıyaslandı; kenar notalarının
gerçek payı (gerçek parçalar) ve motor payı (hiza parçaları × eşleme) yan yana. Eşlemenin ölçü başı hatası doğruluk
`plan_bas`'larıyla doğrulandı (rd-0011: 13/13 not bit bit aynı).

| Kayıt | Eser | Koşul | Gerçek | C0 | C3 | Sınıf | Kanıt |
|---|---|---|---|---|---|---|---|
| rd-0024, 0046, 0079, 0090, 0101, 0123, 0134, 0156, 0167 | pro-07087 | refüstü (0024, 0046 duraklatmalı) | ~1–20 | x–17/18 | doğru | A | eşleme son ölçülerde −2,3…−2,7 sn (tutuşsuz); tutuş 0,2 ile ≤ 0,35 sn |
| rd-0011 | pro-07090 | refüstü | 1–16 | doğru | 1–14 | A + B | eşleme ö15–16 −1,1 / −2,2 sn (tutuşla da); son notanın motor payı 0,56 (gerçek 1,0) |
| rd-0044 | pro-07090 | refüstü | 2–16 | doğru | 2–14 | A + B | ö16 motor payı 0,34 (gerçek 1,0); eşleme −2,2 sn |
| rd-0121 | pro-07090 | refüstü | 1–16 | doğru | 2–14 | A + B | ö1 0,59, ö16 0,52 (gerçek 1,0) |
| rd-0059 | pro-07134 | refüstü | 5–19 | doğru | 5–17 | A | eşleme ö17–19 −1,4 … −3,0 sn; durgun tutuşla 0,13 sn |
| rd-0000 | pro-07090 | refüstü | 1–11 | doğru | 2–9 | B | ö1 g0,80 / m0,65, ö11 g0,66 / m0,73: pay 1,0 dışarıda bırakıyor, 0,5 alır |
| rd-0026 | pro-07134 | refüstü, duraklatmalı | 3–15 | doğru | 5–14 | B | ö3 m0,92, ö15 m0,66 (gerçek 1,0 / 0,56) |
| rd-0077 | pro-07090 | refüstü | 8–14 | 6–13 | doğru | C2 | hiza 0,6 sn erken başlıyor (5,85 / gerçek 6,48); ö6 gerçek pay 0,50 |
| rd-0170 | pro-07098 | refüstü | 7–19 | doğru | 9–19 | C1 | hiza 4 parça, 2'si özdeş tekrara (ofset 10,33 ve 12,11; gerçek tek parça 7,16) |
| rd-0112 | pro-07087 | kulaklık | 5–16 | 7–16 | 7–16 | E | hiza boş (doğru), eski yol |
| rd-0005, 0055, 0165 | pro-07098 / 07090 | eşliksiz | – | bulamadım | bulamadım | E | eski yol (tekrarlı form) |

Sınıflar: **A** referans → nota DTW kuyruğu (son ölçülerde rit. + fermata; pro-07087'yi tutuş düzeltiyor, pro-07090 ve
pro-07134'ü tutuş düzeltmiyor); **B** kenar kuralı (motor yer'i puanlama bölgesinden ve pay 1,0 ile alıyor, külliyat v3
hiza parçasında pay ≥ 0,5 ile); **C1/C2** hiza (tekrar belirsizliği, sınır); **E** eski yol (referans duyulmuyor/yok).
Önceki turun kulaklık rd-0032 sahte GCC parçası v3 eğitiminde yer hatası değil (sahte parça reddinin eğitimde hedefi yok →
aday değil).

DTW eşleme varyantları (eğitimde referanslı 81 kayıt — refüstü, susar, kulaklık — hiza teşhisi; ölçü başı hatası > 0,5 sn olan ölçü / son ölçüsü > 0,5 sn kayan
kayıt): tutuş 0,2: 124 / 18; durgun tutuş 0,2: 110 / 13; 0,5d: 111 / 13; 1,0d: 119 / 16. Sessiz çerçevede cezasız tutuş
(0,2s) 0,2 ile aynı (fermata sönümü sessiz eşiğin üstünde).

## 2. Ön-kayıt (ölçümden önce; bu belge commit edildikten sonra ölçülür)

**Yöntem (iki):**
1. **Yer'i yazılı nota aralığından alma (kenar kuralı)** `Ayar.refYerYazili` (`KONTROL_REFUSTU_YER_YAZILI=1`): referans yolunda
   sonuçtaki yer yalnız hizadan: her hiza parçasının referans aralığı yer eşlemesiyle yazılı zamana çevrilir
   ([notaSn(refBas), notaSn(refSon)]); yazılı notalardan payı ≥ 0,5 olanların ölçü aralığı (v3 külliyat tanımıyla aynı;
   geri sarmada bütün parçaların birleşimi). Bölge, bükme, puanlama ve kalıntı temizleme **değişmez** (C3'ün susar ve
   puanlama yan etkisi olmasın) → yer dışındaki bütün ölçütler C0 ile bit bit aynı olmalı (ölçümde denetlenir).
2. **DTW'de fermata/sönüm için yerel tutuş (yalnız yer eşlemesi)** `Ayar.refYerTutus`, `Ayar.refYerDurgun`
   (`KONTROL_REFUSTU_YER_TUTUS=<ceza>[d]`): yer eşlemesi ayrı kurulur; (1,0) tutuş adımı; "d" ile tutuş cezası referansın
   değişimiyle ölçeklenir: ceza · min(1, (1 − kos(R[i], R[i−1])) / 0,1), sessiz çerçevede 0 (durgun ses = fermata tutuşu,
   sönüm: ucuz; referans değişirken tam ceza).

**Adaylar** (hepsi bayrak arkasında, varsayılan kapalı, kapalıyken bit bit aynı):
- Y1: `YER_YAZILI=1` (yer eşlemesi tutuşsuz, puanlamayla aynı).
- Y2: Y1 + `YER_TUTUS=0.2`.
- Y3: Y1 + `YER_TUTUS=0.2d`.

Taban C0 (bayraksız ürün yolu). Parametre araması yok (ceza 0,2 önceki turdan, durgun ölçeği 0,1 sabit).

**Başarı ölçütü (gevşetilmez; her satırda değerlendirilemedi oranı):**
- Hedef: ANA yer ≥ %99, duraklatmalı yer ≥ %98 (M-RU.1). Hedefe yaklaşma: ANA yer C0'dan yüksek.
- Gerilemez (C0'a göre): ANA yakalama, haksız, gri, güvenilmez (K-080 şartlarıyla; bu adaylarda bit bit aynı beklenir);
  susar yeşil 0 ve susar puanlanan C0'dan yüksek değil; kulaklık yer ve eşliksiz yer C0'dan düşük değil; duraklatmalı yer
  C0'dan düşük değil.
- "Değerlendirilemedi" oranını yükselterek gelen yer iyileşmesi sayılmaz (yer satırında değ. yok C0'dan yüksek olamaz).

**Seçim:** eğitimde ölçütleri geriletmeyen adaylar içinden en yüksek ANA yer; eşitlikte duraklatmalı yer, sonra en basit
(Y1 < Y2 < Y3). Seçilen tek aday dışta bir kez koşulur; dış sonucu da aynı ölçütle okunur (gerilemede seçim geri alınır).

**Beklenti (önceden):** Y1 B'yi (rd-0000, rd-0026) düzeltir, pro-07087 A'sını düzeltmez; Y2 pro-07087'yi de düzeltir;
Y3 ayrıca pro-07134 kuyruğunu (rd-0059). pro-07090 kuyruğu (rd-0011, 0044, 0121) pay 0,5'te sınırda (motor payı 0,34–0,59;
±1 toleransla çoğu doğru). Kalacak bilinen: rd-0170 (C1, tekrar), rd-0077 (C2, Y'lerde sınır payı 0,65 → 6–14, gerçek
8–14), kulaklık rd-0112 (E). Eğitimde ANA %99 = 63'te en çok 0 hata; tahmin 61–62/63 → hedef büyük olasılıkla tutmaz.

**Tutmazsa:** ANA yer'i artıran ve hiçbir ölçütü geriletmeyen aday "kısmi", varsayılan kapalı kalır (ürüne alma kararı ana
oturumda); ölçüt gerileten ya da yer'i artırmayan aday geri alınır, YASAKLI'ya Y-95'ten başlayarak yazılır.

## 3. Eğitim sonucu (ön-kayıt 8a7bbf9'dan sonra; e3, parantez içi değerlendirilemedi)

| Aday | ANA yer | dur. yer | yakalama (değ. yok) | haksız (değ. yok) | gri | güvenilmez | kulaklık yer (değ. yok) | eşliksiz yer (değ. yok) | susar puanlanan / yeşil |
|---|---|---|---|---|---|---|---|---|---|
| C0 | %84,1 (%0) | %81,8 | %73,6 (%25,3) | %1,6 (%26,0) | %25,9 | %12,7 | %88,9 (%0) | %70,0 (%30,0) | %4,2 / 0 |
| Y1 | %95,2 (%0) | %100 | %73,6 (%25,3) | %1,6 (%26,0) | %25,9 | %12,7 | %88,9 (%0) | %70,0 (%30,0) | %4,2 / 0 |
| **Y2** | **%96,8** (%0) | **%100** | %73,6 (%25,3) | %1,6 (%26,0) | %25,9 | %12,7 | %88,9 (%0) | %70,0 (%30,0) | %4,2 / 0 |
| Y3 | %95,2 (%0) | %100 | %73,6 (%25,3) | %1,6 (%26,0) | %25,9 | %12,7 | %88,9 (%0) | %70,0 (%30,0) | %4,2 / 0 |

- Yer dışındaki bütün alanlar (91 kayıt × nota/gri/hata/yakalanan/haksız/yeşil/güvenilmez) üç adayda da C0 ile bit bit aynı
  (e3 ve e5). e5'te ANA yer C0 %84,1 → Y1 %95,2, Y2 %96,8, Y3 %95,2; duraklatmalı %72,7 → %100.
- Kalan hatalar Y2: rd-0044 (2–14, gerçek 2–16; pro-07090 kuyruğu, eşleme −2,2 sn), rd-0077 (6–14, gerçek 8–14; hiza 0,6 sn
  erken, C2), kulaklık rd-0112 (eski yol). Y1 ayrıca rd-0090 (1–17, gerçek 1–19; pro-07087 kuyruğu, tutuş düzeltiyor).
  Y3 rd-0064'ü bozdu (4–9 → 6–9; durgun tutuşta eşleme 11 sn kaydı, teşhiste de görüldü).
- **Seçim: Y2** (en yüksek ANA yer, öbür ölçütler aynı). Eğitimde ANA %99 hedefi tutmadı (61/63). Dışta bir kez koşulur.

## 4. Dış sonucu (Y2 bir kez; C0 taban; e3, parantez içi değerlendirilemedi)

| Küme | Aday | ANA yer | dur. yer | yakalama (değ. yok) | haksız (değ. yok) | gri | güvenilmez | kulaklık yer (değ. yok) | eşliksiz yer (değ. yok) | susar puanlanan / yeşil |
|---|---|---|---|---|---|---|---|---|---|---|
| dev dış (109) | C0 | %92,2 (%0) | %83,3 | %85,9 (%15,2) | %1,6 (%17,8) | %17,7 | %15,6 | %81,8 (%9,1) | %90,0 (%0) | %0,5 / 0 |
| dev dış (109) | Y2 | **%96,1** (%0) | %88,9 | %85,9 (%15,2) | %1,6 (%17,8) | %17,7 | %15,6 | %81,8 (%9,1) | %90,0 (%0) | %0,5 / 0 |
| dev-ek eğitim (217) | C0 | – | – | – | – | – | – | %84,4 (%9,2) | %82,4 (%11,1) | – |
| dev-ek eğitim (217) | Y2 | – | – | – | – | – | – | %84,4 (%9,2) | %82,4 (%11,1) | – |
| dev-ek dış (183) | C0 | – | – | – | – | – | – | %90,1 (%5,5) | %91,3 (%2,2) | – |
| dev-ek dış (183) | Y2 | – | – | – | – | – | – | **%89,0** (%5,5) | %91,3 (%2,2) | – |

- dev dış: yer dışı bütün alanlar C0 ile bit bit aynı (e3, e5). ANA'da düzelen: rd-0096, rd-0146, rd-0150, rd-0157; yeni hata
  rd-0067 (pro-07101; 2–16, gerçek 2–9); kalan rd-0003, rd-0140.
- dev-ek eğitim: 217 kayıtta bütün alanlar bit bit aynı. dev-ek dış: tek fark kulaklık **re-0320** (C0 1–16 doğru → Y2 1–13):
  kulaklık kaydında hiza parça buluyor (referans duyulmuyor; önceki turun rd-0032 sahte GCC parçası türü) ve Y2 yer'i o
  parçalardan alıyor. Dış ayrıntısı ön-kayıt kuralı gereği incelenmedi (dış teşhis yok).

## 5. Karar

- **Hedef tutmadı** (ANA yer eğitim %96,8, dış %96,1; ≥ %99 değil). Duraklatmalı yer eğitimde %100 (≥ %98), dışta %88,9.
- **Y2 geri alınmalı (ön-kayıt kuralı).** Ön-kayıtlı "kulaklık yer gerilemez" ölçütü dev-ek dışta tutmadı (%90,1 → %89,0, re-0320). Öbür
  bütün ölçütler bit bit aynı; ANA yer +12,7 (eğitim) / +3,9 (dış) puan. Kod varsayılan kapalı bayrak arkasında kalır
  (`refYerYazili`, `refYerTutus`).
- **Y3 (durgun tutuş) eğitimde elendi**: eğitimde Y2'den kötü (rd-0064'te eşleme 11 sn kayıyor), dışa çıkmadı.
- Y1 (tutuşsuz) seçilmedi, dışta koşulmadı (Y2'nin alt kümesi; kulaklık riski aynı).
- **Sıradaki için öneri:** Y2'nin kulaklık riski sahte parça reddiyle (kulaklıkta referans yolunu açan zayıf GCC parçası)
  birlikte yeniden ön-kayıtlanmalı; eğitimde örnek bulunmalı (dev-ek eğitimde Y2 ile C0 bit bit aynı, yani eğitimde sahte
  parça yer'i etkilemiyor: önce eğitimde ref_yol açılan kulaklık kayıtlarını say). Kalan ANA hataları: pro-07090 kuyruğu
  (rd-0044; tutuş/durgun düzeltmiyor), hiza sınırı rd-0077, dış rd-0067 / rd-0003 / rd-0140.

## 6. K-081 ile durduruldu (06.12.2026)

Ekrem kararı K-081: referans hoparlördeyken alınan kayıt kapsam dışı, K-076 kapandı. Bu tur durduruldu; YASAKLI kaydı
yapılmadı (K-081 altında toplu işlenecek). Bayraklar varsayılan kapalı; kapalıyken bit bit aynı (ReferansHizalamaTest,
eğitim/dış koşularında yer dışı bütün alanlar C0 ile aynı). Ham sonuçlar §3–§4'te.

| Yöntem | Durum |
|---|---|
| Y1 yer yalnız hizadan (tutuşsuz) | eğitimde ölçüldü (ANA yer %84,1 → %95,2); dışta koşulmadı |
| Y2 Y1 + yer eşlemesinde tutuş 0,2 | eğitimde ölçüldü ve seçildi (%96,8); dışta bir kez ölçüldü: ANA %92,2 → %96,1, dev-ek dış kulaklık %90,1 → %89,0 (re-0320) → ön-kayıt ölçütüne göre geri alınmalı |
| Y3 Y1 + durgun tutuş | eğitimde ölçüldü (%95,2, rd-0064 bozuldu); elendi |
| Sahte GCC parçası reddi | başlamadı (v3 eğitiminde hedef kayıt yok) |

Ürüne alınacak bir seçim yapılmadı. Kulaklık bulgusu (yeni kapsam için): kulaklık kayıtlarında (sızıntı yok) hiza bazen
parça buluyor (re-0320, önceki turda rd-0032); bu parçalardan yer almak kulaklıkta yer'i bozabilir. Kulaklıkta yer ve
yakalama Y'lerden etkilenmedi (dev-ek eğitim 217 kayıt bit bit aynı); kulaklık yer hataları eski sembolik yoldan
(rd-0112 7–16 / 5–16, tekrarlı formda bulamadım).
