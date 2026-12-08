# K-076 M-RU.1 yer: bulunamayan kayıtların tek tek sınıflaması

Tarih 2026-12-06. Dal `v5-refustu-yer` (0997718'den). Kaynak ölçüm: dev 200, ürün hizası R2-A
(`sonuc/dev/kalinti-r2-q0.25-b1.0-g12-d1-c5949b0/e3.0/refustu.json`): ANA (kosul=refustu) 124/140 = %88,6 doğru,
değerlendirilemedi %0; kulaklık 16/20 (bulamadım %5); eşliksiz 17/20 (bulamadım %10).

Yöntem (ağır koşu yok): 27 kayıtlık alt küme (başarısız 23 + yeni kuralda bozulan 4) ürün yoluyla ayrı koşuldu
(`ReferansTeshisTest` hiza parçaları, `KontrolRefustuTest` kalıntı yolu + döküm); korist notaları üreteçten bellekte yeniden
kuruldu (dogruluk.json ile 23/23 bit bit aynı; ses yazılmadı); `ReferansNotaEslemesi` (referans → nota) ölçü başlarında
üretecin bildiği eşlemeyle kıyaslandı.

## Sonuç

- **Hiza (GCC-PHAT + saat kayması + parçalar) 16 ANA kaydın 14'ünde doğru**: ortanca hata ≤ 0,1 ms, kapsama ≥ %99,7
  (rd-0080: kısa orta parça kaçtı, yere etkisi yok). Yer yine de yanlış sayılıyor → sorun hizadan sonra.
- Yanlışların çoğu üç nedenden: (A) referans → nota kroma DTW'si eserin son ölçülerinde kayıyor (7); (B) yer kenar kuralı
  külliyatta ve motorda farklı (3 + 4); (C) gerçek hiza hataları yalnız 2 (tekrar belirsizliği, sınır).
- Duraklatma, geri sarma, düşük referans düzeyi, kesik başlangıç ve yanlış referans ANA'da birincil neden değil (0).
  Düzey −5,6 ile +11,5 dB arasında dağınık; geri sarmalı 12/12 doğru.

| Sınıf | ANA | Kulaklık | Eşliksiz |
|---|---|---|---|
| A. Referans → nota DTW kayması (fermata/nefes; hiza doğru) | 7 | 0 | – |
| B1. Külliyat: kenar notası kuralı (doğruluk yalnız tümüyle sığan notayı sayıyor) | 3 | 1 | 1 |
| B2. Ölçü eşleme (motor): yer kaydın [0, L] sınırına göre, referansın çaldığı aralığa göre değil | 4 | 0 | 0 |
| C1. Hiza: tekrar belirsizliği (özdeş tekrar geçişine eşlendi) | 1 | 0 | – |
| C2. Hiza: sınır (başlangıç 0,9 sn erken) | 1 | 0 | – |
| D. Kulaklık: sahte GCC parçası (referans kayıtta yok, varmış sayıldı) | – | 1 | – |
| E. Eski sembolik yol (referans duyulmuyor/yok): bulamadım ya da duraklatmalı yer | – | 2 | 2 |
| Toplam | 16 | 4 | 3 |

## Kayıt başına

Gerçek/bulunan: çalınma ölçüsü (başı–sonu); tolerans ±1. "Söylenen": korist notasının en az yarısı parça içinde.

| Kayıt | Koşul | Tür | Düzey dB | Gerçek | Bulunan | Sınıf | Kanıt |
|---|---|---|---|---|---|---|---|
| rd-0000 | refustu | tek_parti_piyano | 2,98 | 2–9 | 1–11 | B1 | hiza hatası 0,1 ms; kenar notaları %83 (ö1) ve %68 (ö11) söylenmiş, doğrulukta yok; söylenen 1–11 |
| rd-0019 | refustu | diger_partiler_piyano | 0,45 | 7–17 | 6–19 | B1 | hiza 0 ms; ö6 %84, ö19 %92 söylenmiş (son notası parça sonundan 0,09 sn taşıyor) |
| rd-0129 | refustu | tek_parti_piyano | −0,22 | 7–17 | 6–19 | B1 | hiza 0 ms; ö6 %75, ö19 %87 söylenmiş |
| rd-0041 | refustu | yalniz_piyano | 3,49 | 4–17 | 2–18 | B2 | hiza 0 ms; ö2 %42, ö18 %37 söylenmiş, motor kayıt sınırına bakıp ekliyor |
| rd-0080 | refustu | tutti_piyano | 2,65 | 3–11 | 1–12 | B2 | 2 duraklatma; hiza 3 parçadan 2'si (kısa orta parça 2,3 sn kaçtı); ö1 %36 söylenmiş; ayrıca DTW kuyruğu −0,9…−3,6 sn |
| rd-0184 | refustu | yalniz_piyano | −0,10 | 4–17 | 3–19 | B2 | duraklatma; hiza 0 ms; ö19 %18 söylenmiş (referans bitti, kayıt 1,5 sn sürdü) |
| rd-0187 | refustu | tutti_piyano | 5,32 | 8–13 | 6–14 | B2 | hiza 0 ms; ö6 %15 söylenmiş |
| rd-0046 | refustu | partili_hoca | −2,18 | 6–20 | 6–17 | A | duraklatma 9,7 sn doğru bulundu (2 parça, 0 ms); DTW ö17–20: −0,8 −1,6 −2,3 −2,4 sn |
| rd-0090 | refustu | diger_partiler_piyano | 7,76 | 1–19 | 1–17 | A | hiza 0,1 ms; DTW ö17–19: −0,8 −1,6 −2,3 sn |
| rd-0101 | refustu | tutti_piyano | 2,79 | 1–20 | 1–18 | A | hiza 0 ms; DTW ö17–20: −0,8 … −2,4 sn |
| rd-0123 | refustu | tutti_piyano | 11,53 | 5–20 | 4–17 | A | hiza 0 ms; DTW ö17–20: −0,8 … −2,4 sn |
| rd-0134 | refustu | yalniz_piyano | 6,72 | 2–20 | 2–17 | A | hiza 0,1 ms; DTW ö17–20: −0,8 … −2,7 sn |
| rd-0156 | refustu | yalniz_piyano | 7,54 | 1–20 | 1–17 | A | hiza 0 ms; DTW ö17–20: −0,8 … −2,7 sn; motor ö17 notasını gerçek ö18'in zamanına koyuyor |
| rd-0157 | refustu | tek_parti_piyano | −5,58 | 1–12 | 1–9 | A | hiza 0 ms; DTW ö9–12: −0,9 … −3,7 sn (tutuş adımıyla da sürüyor) |
| rd-0049 | refustu | yalniz_piyano | 2,80 | 5–10 | 5–7 | C1 | 2. hiza parçası (17,3–20,7 sn) referansın 22,1 sn önceki özdeş tekrarına eşlendi; 10,8–17,3 sn boş; kapsama %67,5 |
| rd-0077 | refustu | yalniz_piyano | 4,06 | 8–13 | 6–13 | C2 | hiza parçası 0,9 sn erken başlıyor (5,58 / doğrusu 6,48); kayma 0 ms |
| rd-0112 | kulaklik | tutti_piyano | – | 7–15 | 5–16 | B1 | (eski yol) ö5 %58, ö16 %52 söylenmiş |
| rd-0032 | kulaklik | diger_partiler_piyano | – | 4–15 | 2–9 | D | kayıtta referans yok; GCC 20,1–24,8 sn'de sahte parça (12 sn yanlış) + kroma parçası → yanlış referans yolu |
| rd-0012 | kulaklik | tutti_piyano | – | 10–15 | bulamadım | E | hiza boş (doğru); eski yol: "aynı müzik eserde birden çok yerde" (tekrarlı form) |
| rd-0102 | kulaklik | tek_parti_piyano | – | 1–11 | 1–9 | E | hiza boş (doğru); eski yol, 2 duraklatma (8,1 + 3,2 sn) sonrası yer kısa |
| rd-0085 | esliksiz | – | – | 3–19 | 1–20 | B1 | ö1 %88 söylenmiş, doğrulukta yok |
| rd-0005 | esliksiz | – | – | 13–17 | bulamadım | E | eski yol: "kayıt esere güvenle oturmadı" (tekrarlı formun 2. geçişi) |
| rd-0055 | esliksiz | – | – | 8–13 | bulamadım | E | eski yol: "kayıt esere güvenle oturmadı" |

Hiza saniye düzeyinde doğru olup yer yanlış sayılan: **ANA 14/16** (A, B1, B2), kulaklık 1 (rd-0112).

## Kök nedenler

**A. Referans → nota DTW'si (en büyük sınıf, 7).** `ReferansNotaEslemesi.dtw` adımları (1,1), (1,2), (2,1): eğim 0,5–2.
Üreteç referansında fermata ×1,6–2,2 tutulur ve ardına nefes boşluğu gelir (`kulliyat_ses._tempo_egrisi`); rd-0156'da
referans 37,0–38,0 sn sessiz, son nota 38,5–40,0 sn. Yol bunu izleyemediği için fermatadan birkaç ölçü önce eğim 0,5'e
iner ve 0,8 sn/ölçü gecikme biriktirir. Bükme (yazılı → kayıt) yanlış olunca son notalar koristin bölütleriyle eşleşmez,
bölge koristin son eşleşen notasında kesilir. Aynı iki eser (pro-07087, pro-07097) bütün A kayıtlarını veriyor; referans
türünden (hoca/piyano) bağımsız.

**B. Kenar kuralı.** Doğruluk `yer` = parçaya TÜMÜYLE sığan notalar (`bb ≥ eb`, `ss ≤ es − 0,05`); korist parçanın kenarına
kadar söylediği için %80–95'i söylenen kenar notası düşüyor (B1). Motor ise bölge notalarını kaydın [0, L] aralığına göre
süzüyor; referans kayıttan sonra başlayıp önce bittiği için %15–42'si söylenen kenar notası giriyor (B2). Aradaki es ya da
uzun nota farkı 2 ölçüye çıkarıyor. İki kural aynı tanıma çekilmeli.

## Yapılan değişiklikler (hepsi bayrak arkasında / yeniden üretim gerektirir)

1. **Üreteç** (`scripts/kontrol_refustu_kulliyat.py`): `yer` artık en az %50'si bir parçanın içinde kalan notalardan
   (`YER_SOYLENEN_ORAN`, `yer.kural`). `notalar[]` değişmedi (dev 200'de 200/200 bit bit aynı). Birim testi
   `scripts/test_refustu_yer.py`. Külliyat yeniden üretilmedi.
2. **Motor** `Ayar.refNotaTutusCezasi` (varsayılan null): DTW'ye (1,0) tutuş adımı + ceza. 27 kayıtta ölçü başı hatası
   > 0,5 sn olan ölçü 40/269 → 11/269 (ceza 0,05) ve 10/269 (ceza 0,2). Temizleme hizası da nota eşlemesini kullandığı için
   kalıntı/gri sonuçlarını da değiştirir (duman: M-RU.3 gri %54 → %40); bütün M-RU'lar ölçülmeli.
3. **Motor** `Ayar.refYerKurali` (varsayılan 0): 1 = bölge notası referansın çaldığı yazılı aralıkta en az `refYerPay`
   (varsayılan %50). 2 (bölge sınırı) ve 3 (kayıt zamanında pay) denendi, geri alındı (Y-91, Y-90); başka değerler 0 gibi.
   Test ortamı: `KONTROL_REFUSTU_YER_PAY`,
   `KONTROL_REFUSTU_TUTUS`, `KONTROL_REFUSTU_YER_KURALI`.

27 kayıtlık alt kümede (ANA 20 kayıt; yeni doğruluk kuralıyla): taban 3/20 doğru → tutuş 11/20 → tutuş + kural 1 15/20 →
**tutuş + kural 2 17/20**. Kalan 3: rd-0049 (C1), rd-0077 (C2), rd-0140 (duraklatma: 2,6 sn'lik ilk parça hizada yok).
Öbür 120 ANA kaydı eski motorla yeni kurala göre doğru; bayraklar onları bozmuyorsa ANA ≈ 137/140 = %97,9 (tahmin;
dev ölçümü kuyruktan).

## Yeniden üretim

`python3 scripts/kontrol_refustu_kulliyat.py --kume hepsi --dev 200 --test 120 --is 4` (belirlenimci; ses ve `notalar[]`
aynı kalır, yalnız `yer` değişir). Dev'de etkilenen 97/200 kayıt (refustu 63, kulaklık 13, eşliksiz 11, susar 10; 90'ı
±1, 7'si ±2 ölçü). Test kümesi hesaplanmadı. Eski doğrulukla motor bayraksız: ANA 124/140; yeni doğrulukla bayraksız: 123/140
(B1'in 3'ü düzelir, B2 yüzünden 4 yeni yanlış: rd-0024, rd-0079, rd-0091, rd-0140) — kural ve motor birlikte değişmeli.

## ≥ %99 için öneriler

| Öneri | Kapsadığı ANA kayıt |
|---|---|
| Külliyat yer kuralı (%50) + motor `refYerKurali=1` (kural 2 kulaklığı bozdu, Y-91) | 7 (B1 3 + B2 4) |
| DTW tutuş adımı (`refNotaTutusCezasi=0,2`); rd-0157 için ek iş (tutuşla da −3,7 sn; kural 2 yeri kurtarıyor) | 7 (A) |
| Hiza: özdeş tekrarda bir önceki parçanın devamı olan adayı seç (süreklilik önceliği) | 1 (rd-0049) |
| Hiza: parça başı sınır inceltmesi (0,9 sn erken başlama) | 1 (rd-0077) |
| Hiza: duraklatmadan önceki kısa (≥ 2 sn) parçayı ilk parçanın gerisinde ara | 1 (rd-0140) |
| Kulaklık: sahte GCC parçasını ret (z / kapsama eşiği) | kulaklık 1 (rd-0032) |

## Ek: kâhin karşılaştırması üzerine not (2026-12-06)

`v5-refustu-kahin` (d21ae6c) TAM kâhin modunda motor sonucun yerini **doğrudan kâhin yeriyle değiştiriyor**
(`yerSon = YerSonucu.Bulundu(kahinYer.first, kahinYer.last, …)`): yer %100 tanım gereği çıkar, yer ölçütünün doğruluğunu
göstermez. Bu belgenin bulgusu değişmiyor: 14/16 ANA yanlışında GCC hizası doğru; kayıp referans → nota DTW'sinde (A) ve
kenar kuralında (B). Kâhinin hiza + referans↔nota eşlemesi (tempo eğrisinden) A'yı da kapsar. Kulaklıkta kâhin hizası
kayıtta duyulmayan referansın zamanını verir; ses hizasıyla erişilemez (ürünün kulaklıkta çalma anını bilmesi gerekir).

## Ön-kayıt (hizalama düzeltmesi, ölçümden önce yazıldı)

Not: yukarıdaki teşhis bölme kuralı gelmeden 23 başarısız kaydın hepsinde (eğitim ve dış) yapıldı; bundan sonraki yöntem
seçimi yalnız eğitim yarısında, dış yarı bir kez.

- **Bölme (geçici):** sha1(eser) son baytı çift = eğitim (7 eser: refustu 89, kulaklık 13, eşliksiz 12, susar 13); dış
  (4 eser: 51 / 7 / 8 / 7). Test ortamı `KONTROL_REFUSTU_YARI=egitim|dis` (çıktı etiketine eklenir).
- **Külliyat yeniden üretilmez**; doğruluk kuralı (tümüyle sığan nota) olduğu gibi. Bu yüzden motor kenar kuralı ona
  uyar: `refYerKurali=2`, `refYerPay=1,0` (referansın çaldığı yazılı aralığa tümüyle sığan notalar).
- **Adaylar** (hepsi bayrak arkasında, varsayılan kapalı, kapalıyken bit bit aynı):
  C1 `KONTROL_REFUSTU_TUTUS=0.2`; C2 C1 + `KONTROL_REFUSTU_YER_KURALI=2 KONTROL_REFUSTU_YER_PAY=1.0`.
  Taban C0: bayraksız ürün yolu (R2-A, `KONTROL_KALINTI_ESIKLER=3`).
- **Gerekçe:** A sınıfı (DTW eğim sınırı fermata/nefesi izleyemiyor) ve B2 (kenar kuralı kayıt sınırına bakıyor).
- **Başarı ölçütü (gevşetilmez):** M-RU.1 yer ≥ %99 (ANA ve kulaklık), duraklatmalı ≥ %98; ANA M-RU.4 yakalama
  gerilemez (≥ C0 − 1 puan), M-RU.3 haksız ≤ C0 + 0,5 puan, M-RU.5 gri ≤ C0 + 1 puan, M-RU.6 güvenilmez ≤ C0 + 1 puan;
  her satırda değerlendirilemedi oranı. Seçim eğitimde; seçilen tek aday dışta bir kez.
- **Beklenti (önceden):** ANA yer hedefi büyük olasılıkla tutmaz (tekrar belirsizliği rd-0049, kısa ilk parça rd-0140,
  rd-0157 DTW kuyruğu, sınır rd-0077 kalır); kulaklıkta bu adaylar etkisiz (referans duyulmuyor, eski yol).
- **Tutmazsa:** yer hedefi tutmayan ama yer'i artıran ve öbür ölçütleri geriletmeyen aday "kısmi" olarak raporlanır,
  varsayılan kapalı kalır; öbür ölçütleri gerileten aday geri alınır ve YASAKLI'ya Y-90… numarasıyla yazılır.

### Ön-kayıt eki (C3, C4; ölçümden önce)

- C2 geçici eğitimde kulaklık yer'ini düşürdü (%76,9 → %69,2, rd-0142); bu yüzden kural 1'e dönüldü.
  - **C3:** `TUTUS=0.2 YER_KURALI=1 YER_PAY=1.0`.
  - **C4:** C3 + kural 3. Kural 3'te pay yazılı zamanda değil, kayıt zamanında hiza parçalarının [kayitBas, kayitSon] aralığına göre alınır; `YER_PAY=0.9`.
  - Gerekçe: C3, son fermatada tutuş yaziliSon'u kısalttığı için 4 kaydı (pro-07090) bozdu.
- Ölçüt, yukarıdaki başarı ölçütüyle aynıdır (gevşetilmedi). Seçim resmi eğitimde yapılır; seçilen aday dışta bir kez koşulur.

## Sonuçlar (resmi bölme `bolme.json`, dev; e3, R2-A; parantez içi değerlendirilemedi)

Sayılar doğrulandı:

| Koşul | Eğitim (kayıt) | Dış (kayıt) |
|---|---|---|
| refüstü | 63 | 77 |
| kulaklık | 9 | 11 |
| eşliksiz | 10 | 10 |
| susar | 9 | 11 |

| Yarı | Aday | ANA yer | duraklatmalı yer | ANA yakalama | ANA haksız | ANA gri | ANA güvenilmez | kulaklık yer | eşliksiz yer |
|---|---|---|---|---|---|---|---|---|---|
| eğitim | C0 | %84,1 (%0) | %90,9 (%0) | %72,5 (%26,4) | %1,9 (%28,6) | %28,4 | %19,0 (%0) | %88,9 (%0) | %80,0 (%20,0) |
| eğitim | C3 | %92,1 (%0) | %90,9 (%0) | %76,9 (%20,9) | %1,6 (%20,5) | %20,5 | %15,9 (%0) | %88,9 (%0) | %80,0 (%20,0) |
| eğitim | **C4** | **%96,8** (%0) | **%100** (%0) | %76,9 (%20,9) | %1,6 (%20,5) | %20,5 | %15,9 (%0) | %88,9 (%0) | %80,0 (%20,0) |
| dış | C0 | %92,2 (%0) | %88,9 (%0) | %77,2 (%21,7) | %1,2 (%22,3) | %22,2 | %20,8 (%0) | %72,7 (%9,1) | %90,0 (%0) |
| dış | C3 | %97,4 (%0) | %94,4 (%0) | %77,2 (%21,7) | %1,2 (%22,3) | %22,2 | %20,8 (%0) | %72,7 (%9,1) | %90,0 (%0) |
| dış | C4 | %94,8 (%0) | %94,4 (%0) | %77,2 (%21,7) | %1,2 (%22,2) | %22,2 | %20,8 (%0) | **%63,6** (%9,1) | %90,0 (%0) |

### Kalan hatalar

- **Eğitim C4:**
  - rd-0000: 2–11, gerçek 2–9.
  - rd-0049: tekrar.
  - eşliksiz 0005 ve 0055: bulamadım.
  - kulaklık 0112.
- **Dış C4:**
  - rd-0140 ve rd-0157.
  - **Yeni:** rd-0019 ve rd-0129 (pro-07085): 6–19 bulundu, gerçek 7–17.
  - **Yeni kulaklık:** rd-0142 (2–5, gerçek 3–15).
  - kulaklık 0012, 0032 ve 0102.
  - eşliksiz 0085.

C3 ve C4'ün her biri dışta bir kez koşuldu. C3'ün dış koşusu, eğitim seçimi C4'e geçmeden önce yapıldı.

### Karar

- **Hedef tutmadı.**
  - ANA yer ≥ %99 sağlanamadı.
  - Kulaklık yer ≥ %99 sağlanamadı.
  - Duraklatmalı yer ≥ %98 dışta sağlanamadı.
  - Kulaklıkta hiza düzeltmesi etkisiz: referans kayıtta duyulmuyor ve eski yol kullanılıyor.
- **C4 (kural 3) geri alındı → Y-90.** Eğitimde en iyisiydi, ama dışta:
  - kulaklık yer'ini C0'ın altına düşürdü (%72,7 → %63,6);
  - ANA'da 2 yeni hata getirdi.
  - Nedeni: kayıt zamanında 0,9 pay, külliyatın "tümüyle sığan nota" kuralının saymadığı kenar notalarını alıyor. Bu eğitime aşırı uyum.
- **Kural 2 (C2) geri alındı → Y-91**, kulaklık gerilemesi yüzünden.
- **C3 (`tutuş 0,2` + kural 1 pay 1,0) "kısmi".**
  - Kazanç: ANA yer eğitimde +8,0 puan, dışta +5,2 puan.
  - Öbür ölçütler: dışta aynı. Eğitimde yakalama +4,4 puan, gri −7,9 puan, güvenilmez −3,1 puan.
  - Kulaklık ve eşliksiz yer'i değişmedi.
  - Varsayılan kapalı kalır.
  - Ürüne almak için külliyatın yeniden üretilmesi (pay ≥ 0,5 kuralı) ve kuralın ona göre yeniden seçilmesi gerekir.
- **Kâhin karşılaştırması.** Kâhin yer'i sonuca gerçek yer'i yazdığı için %100 çıkıyor. Hiza üst sınırı olarak okunmamalı.
- **Kulaklıkta %92 yakalama** ses hizasıyla erişilemez.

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
