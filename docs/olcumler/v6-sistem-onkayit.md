# v6 ön-kayıt: telefon / düşük çözünürlük sayfalarında sistem gruplaması (K-100)

Ölçümden **önce** commit edilir (11.12.2026, dal `k100-v6-sistem-gruplama`, `k099-v6-telefon-tempo` üstüne; main'e
birleştirme yok). Sonradan değişen her şey "Değişiklik" / "Ek" başlığı altında, tarih ve gerekçeyle eklenir; yukarıdaki
metin değiştirilmez.

## 0. Neden, taban ve sızıntı beyanı

- K-097 / K-098 açık kalanı: P3 açıkken (ürün yolunda `OmrTelefonAyari.ac()`) eğitim-bozulmuş kümede porteler %100
  bulunuyor ama 3 telefon sayfasında portelerin sistemlere bölünmesi yanlış (sistem oranı %98,53, 201/204; tam sayfa
  %96,59, 85/88). Yanlış gruplama nota akışını (parti eşleme, piyano ayrımı, form) ve tempo işaretinin bandını bozar.
- **Taban: P3** (K-097 tanımı, `OmrTelefonAyari` ile aynı porte ayarı; tempo R3 birleşik ve R3Y Tesseract'sız). P3
  dökümleri K-097 (dev eğitim, eğitim-bozulmuş) ve K-098'den (yeni dış) olduğu gibi kullanılır; P3 kodu o günden beri
  değişmedi (yeni bayraklar kapalıyken çıktı aynı).
- **Sınıflandırma** (yalnız eğitim-bozulmuş, P3; tanı: sayfa başına porte sol başı, eğim, ardışık porte çifti için
  sistem çizgisi taraması):
  1. **Sol baş yanlış (2 sistem):** pro-02033 telefon s.2 (doğru [6], bulunan [5, 1]) ve pro-02089 telefon s.1 (doğru
     [6, 6], bulunan [6, 4, 2]). Porte izi sola doğru köşeli ayraç / sayfa kenarı / kâğıt dışı dokunun içine taşıyor
     (x0 ≈ 0–35 px; gerçek baş 65–125 px). İki portenin x0 farkı 4 birim kapısını aşıyor (65 > 62, 71 > 60) ve sistem
     çizgisi yanlış yerde aranıyor. pro-02033 s.2'de P0 da 6 porte bulduğu için hata bugünkü yolun gruplamasından
     (yedek yol seçilmiyor).
  2. **Perspektif (1 sistem):** bach-bwv267 telefon s.1 (doğru [2, 2, 2, 2], bulunan [1, 1, 2, 2, 2]). Sol başlar doğru
     (fark 17 px); sistem çizgisi dikeyden ≈ 0,06 eğik (yamuk perspektif). Bugünkü ±0,03 eğimler ve P3'ün porteye dik
     eğimi (bu portede eğim ≈ 0) çizgiyi kaçırıyor. Sonraki sistemlerde porte eğimi farklı olduğu için P3 eğimi tutuyor.
  - Sistem çizgisinin bulunamadığı (soluk / kesik) ya da porte aralığından kaynaklanan hata yok.
- **Sızıntı beyanı:** yöntemler yalnız bu 3 eğitim-bozulmuş sayfanın tanısıyla geliştirildi ve ölçümden önce yalnız bu
  3 sayfada denendi (S1 ilk ikisini, S2 üçünü de düzeltiyor). Dev eğitimde ve eğitim-bozulmuşun geri kalanında
  ölçüm yapılmadı. Yeni dış küme (`dis-yeni`) bu yöntem için **bir kez** koşulur; K-098 sonuç belgesinde oradaki iki
  yanlış gruplanan sayfanın adı ve bulunan boyları yazılı, bu belge okunmuştu; o sayfaların görüntülerine, tanısına ya
  da ayrıntı dökümlerine bakılmadı, onlara göre ayar yapılmadı. Eski dış ve test kümesi koşulmaz.

## 1. Yöntemler (en çok 3; her biri öncekinin üstüne; bayrakla, varsayılan kapalı)

Ortak kural (`StaffFinder.systems`, hem bugünkü hem yedek yol): bugünkü gruplama (bağlantı + boşluk yedeği) önce yapılır.
Yalnız sistem boyları birbirinden farklıysa (tutarsız gruplama, en az 2 sistem) gruplama yeniden yapılır; yeni
gruplamanın **farklı boy sayısı kesin olarak azsa** o alınır, yoksa bugünkü kalır. Bütün sistemleri aynı boyda bulunan
sayfada çıktı değişmez. Porte bulma (find / iz) değişmez.

- **S1: düzeltilmiş sol baş** (`StaffFinder.sistemSolBas`). Yeniden gruplamada her portenin sol başı `solBas` ile
  bulunur: izin x0'ından sağa doğru, beş çizgiden en az dördünün koyu ve dört aralık ortasından en az üçünün açık
  olduğu en az 3 ardışık sütunun başı (15 birim içinde yoksa x0). Köşeli ayraç, sistem çizgisi, sayfa kenarı ve kâğıt
  dışı doku aralıkları da koyulaştırdığı için atlanır. 4 birim kapısı ve sistem çizgisi arama aralığı (±2 birim) bu
  başlara göre; eğimler bugünkü (yedek yolda P3'ünkiler dahil).
- **S2: S1 + perspektif eğimi** (`StaffFinder.sistemPerspektif`). Sistem çizgisi ayrıca iki portenin düzeltilmiş sol
  başlarını birleştiren eğimde (Δx / Δy, ±0,015) aranır.
- **S3 (yedek; yalnız S2 kalma şartını bozarsa denenir):** S2, ama yeni gruplama yalnız bütün sistemleri aynı boyda
  ise alınır (en son sistem daha az porte içerebilir).
- Farkı (YASAKLI): Y-149 (P1–P3) porte bulmayı ve P3'te porteye dik sistem çizgisini kapsıyordu (P3 sonra K-098'de
  tuttu); sol başın yeniden bulunması ve perspektif eğimi orada yok. Y-20 homr girdi bölmesi. Sistem gruplamasında
  denenmiş, geri alınmış yöntem yok.

## 2. Ölçütler (K-098 ile aynı, gevşetilmez; taban P3)

"Gerilemez": Sn'nin değeri P3'ün altında değil (eşitlik gerileme değil), `v43_olc.py`'nin hassasiyetinde (yüzde iki
ondalık; nota doğruluğu üç ondalık). Okunamayan parça ve tempo "değerlendirilemedi" oranı artmaz.

1. **Tempo (M-T):** birleşik (R3+Sn) ve Tesseract'sız (R3Y+Sn) ayrı ayrı okuma ≥ %90 ve yanlış ≤ %5; doğru sayısı
   P3'ün altında değil; değerlendirilemedi artmaz.
2. **Nota akışı, tüm parçalar** (KulliyatOmrTest tanımları; okunamayan parça benzerlik 0): nota doğruluğu, parti
   eşleme, piyano ayrımı, form, form (formlu) gerilemez; okunamayan parça oranı artmaz.
3. **Bağ, ortak küme** (K-098 tanımı): R3+P3 ve R3+Sn koşularının ikisinde de okunan parçalarda bağ aynı (Σ bağ aynı /
   Σ bağ toplam) ve bağ bulma (Σ bulunan / Σ eşleşen doğru bağ) gerilemez. Tüm parçalardaki bağ bilgi satırı.
4. **Ek satır: doğru gruplanan sistem oranı** (K-097 §1 (2) "sistem bulma oranı" = Σ_sayfa |bulunan sistem boyları ∩
   doğru sistem boyları| (çoklu küme) / Σ doğru sistem; doğru düzen Verovio'dan), porte bulma oranı, fazla porte ve
   tam sayfa oranı. Eğitim-bozulmuşta sistem oranı **artar**; dev eğitimde porte, sistem ve tam sayfa oranı gerilemez,
   fazla porte artmaz.

Taban geçerliliği: her parçada R3+Sn ve R3Y+Sn nota özeti aynı olmalı (tempo nota akışını değiştirmez); P3 ile Sn'nin
gruplaması aynı kalan sayfalarda nota özeti P3 dökümüyle aynı olmalı. Değilse karar verilmez, nedeni yazılır.

## 3. Koşular ve seçim

- Her yöntem için `PorteBulmaKulliyatTest` (PORTE_YONTEM=Sn) ve `NotaOkumaKulliyatTest` (NOTA_PORTE=Sn; NOTA_TEMPO=R3
  ve R3Y; NOTA_SOZ=yok): dev eğitim yarısı ve eğitim-bozulmuş (hepsi). Puanlama `scripts/v43_olc.py` (taban T0 aynı
  küme / yarı) ve depo dışı porte / ortak küme betikleri (K-097 / K-098'deki aynı alanlar).
- **Kalma şartı (eğitim):** dev eğitimde ve eğitim-bozulmuşta §2'nin 1–3'ü (tempo hedefi eğitim-bozulmuşta bilgi;
  doğru sayısı ve değerlendirilemedi orada da gerilemez), §2 4'ün iki şartı.
- **Seçim:** kalma şartını sağlayan en son yöntem; yeni dışta (`dis-yeni`, 72 parça) **bir kez** koşulur:
  `PorteBulmaKulliyatTest` ve `NotaOkumaKulliyatTest` R3 ve R3Y. Taban K-098'in P3 dökümleri (yeniden koşulmaz).
- **TUTTU:** yeni dışta §2'nin 1–3'ü (tempo hedefi dahil) ve sistem oranı P3'ün altında değil. Biri tutmazsa ENGEL.
  Hiçbir yöntem kalma şartını sağlamazsa gerekçeli ENGEL; tutmayan yöntemler YASAKLI-YONTEMLER'e yeni Y- numarasıyla.

## 4. Ürün

Bayraklar varsayılan kapalı. TUTTU ise `OmrTelefonAyari.ac()` içinde açılması ayrı bir commit olarak **önerilir**, bu
işte yapılmaz. Sınır: bozulmalar üretecin benzetimi, gerçek telefon fotoğrafı değil; eğitim-bozulmuşta hata 3 sayfa
(küçük örneklem).
