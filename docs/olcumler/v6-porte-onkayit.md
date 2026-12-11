# v6 ön-kayıt: düşük çözünürlük ve telefon fotoğrafında porte bulma (GOREV-7 §7.1 v6), dördüncü parça

Ölçümden **önce** commit edilir (11.12.2026, dal `k097-v6-porte-bulma`, `k096-v6-dusuk-cozunurluk` üstüne). M-T
tanımı, eğitim/dış ayrımı ve külliyat `v6-dusuk-onkayit.md` (o da `v6-rakam-onkayit.md`, `v43-onkayit.md`) ile aynı.
Sonradan değişen her şey "Değişiklik" başlığı altında, tarih ve gerekçeyle eklenir; yukarıdaki metin değiştirilmez.

## 0. Neden, taban ve sızıntı beyanı

- K-096 tanısı (yalnız eğitim-bozulmuş kümede): düşük çözünürlükte porte bulucu sistemin yalnız bir kısmını (çoğu
  zaman alt porteyi) ya da hiç porte bulmuyor; telefon fotoğrafında sistemin yalnız bir parçasını ya da bazı sistemleri.
  Tempo işareti bu yüzden bandın dışında kalıyor; nota okumanın kendisi de bozuluyor.
- Tesseract'sız tempo yolu (telefon için gereken, K-019) R3Y dış %89,19 / %2,70 (33/37), hedef ≥ %90.
- **Sızıntı beyanı:** dış yarının görüntülerine, porte/sistem sonuçlarına ve işaret bazlı sonuçlarına bu işte
  bakılmadı. Yöntemler geliştirilirken (aşağıda §2) **yalnız** eğitim yarısında ve K-096'nın eğitim-bozulmuş kümesinde
  (72 kopya, `testdata-ozel/kulliyat/egitim-bozuk`, commit edilmez) porte bulma oranına ve eğitim-bozulmuş tanı
  resimlerine bakıldı (homr ve tempo koşulmadı). Doğru düzen dosyası (aşağıda §1) Verovio'nun sayfa düzeninden bütün
  dev gravür parçaları (eğitim + dış) için tek seferde üretildi; dış satırlarına bakılmadı. Dış yarı her yöntem için
  **bir kez** koşulur. Test kümesi koşulmaz.
- Taban: **P0** = bugünkü porte bulucu (`StaffFinder.preparePage` → `find` → `systems`). Tempo okuyucusu K-095'te
  seçilen **R3** (birleşik) ve **R3Y** (Tesseract'sız); K-096'nın D1–D3'ü (Y-148) kullanılmaz.

## 1. Ölçütler

### (1) Nota akışı gerilemesi (şart)
- **Temiz eğitim** (dev eğitim yarısı) ve **dış**: her parçanın nota özeti (hatların ölçü:midi dizisi, SHA-1)
  T0 dökümüyle (`T0-yok-<yarı>.json`, bugünkü yol) birebir aynı **ya da** farklıysa KulliyatOmrTest'in nota akışı
  ölçütleri (`KulliyatOmrTest.karsilastir` / `formAyni` ile aynı tanımlar; `NotaOkumaKulliyatTest` parça başına "omr"
  olarak yazar, `scripts/v43_olc.py` toplar; okunamayan parça benzerlik 0) yarı toplamında **hiçbiri gerilemez**:
  nota doğruluğu (2·LCS/(|a|+|b|), hat ortalaması, parça ortalaması), parti eşleme, piyano ayrımı, form (ve formlu),
  bağ aynı, bağ bulma; okunamayan parça oranı artmaz. Taban bu ölçütlerin R3+P0 koşusundaki değeridir (tempo nota
  akışını değiştirmez; R3+P0 nota özeti T0 ile aynı olmalı, değilse taban geçersiz).
- Eğitim-bozulmuş kümede aynı ölçütler **bilgi** satırı (taban kendi P0 koşusu).

### (2) Porte / sistem bulma (eğitim-bozulmuşta ana; ayrı satırlar)
- Doğru düzen: her dev gravür parçasının her sayfasında sistemler ve sistem başına porte sayısı, Verovio'nun
  çizimdeki düzeninden (aynı ayarlar; SVG'de `system` ve ilk ölçüdeki `staff` sayısı; depo dışı betik
  `dogru_porte.py`, çıktı `testdata-ozel/kulliyat/sonuc/porte-dogru.json`). Eğitim-bozulmuş kopya kaynak parçanın
  düzenini alır.
- Ölçüm: `PorteBulmaKulliyatTest` (PORTE_OLC=1; homr/OCR yok) sayfa başına bulunan sistemlerin porte sayılarını yazar.
  - **porte bulma oranı** = Σ_sayfa min(bulunan porte, doğru porte) / Σ doğru porte; **fazla porte** ayrı;
  - **sistem bulma oranı** = Σ_sayfa |bulunan sistem boyları ∩ doğru sistem boyları| (çoklu küme) / Σ doğru sistem;
  - **sayfa tam** = bulunan sistem boyları listesi doğruyla aynı olan sayfa oranı.
- **Değerlendirilemedi** (tempo, M-T) her satırda ayrı; eğitim-bozulmuşta "OMR sonuç vermedi" kopya sayısı ayrı.

### (3) Tempo (M-T, hedef aynı, gevşetilmez)
- `scripts/v43_olc.py` aynen. Hedef: **okuma ≥ %90 ve yanlış ≤ %5, eğitimde ve dışta ayrı**; birleşik (R3+Pn) ve
  Tesseract'sız (R3Y+Pn) satırları ayrı. Eğitim-bozulmuş satırı bilgi.

## 2. Yöntemler (en çok 3; her biri öncekinin üstüne; hepsi ürün yolunda, bayrakla kapalı)

Ortak kural (`StaffFinder.sayfaPorteleri`): bugünkü yol (P0) her zaman önce koşulur; yedek denemelerden biri bugünkü
yoldan **kesin olarak daha çok** porte bulursa ve sonucu "makul"se (porte aralıkları en büyük / en küçük ≤ 1,3; iki porte
üst üste binmiyor; porteler sayfanın içinde) o deneme seçilir; seçilen denemenin sayfa görüntüsü sonraki her adımda
(homr girdisi, düzen, form/tempo işaretleri) kullanılır. Eşitlikte bugünkü yol kalır; bugünkü yolun tam bulduğu sayfada
çıktı değişmez.

- **P1: koyulaştırılmış sayfada yedek arama** (`StaffFinder.yedekKoyulastirma`). Kâğıt beyaza çekilir (sayfanın %60
  dilimi 255), sonra v' = 255·(v/255)^γ, γ ∈ {2, 3}; aynı `find`/`systems`. Gerekçe (eğitim-bozulmuş tanı): 540–700 px
  sayfa 1920'ye büyütülünce ince çizgiler 205–220 griye açılıyor, çizgi eşiği 215.
- **P2: P1 + eğimli şerit taraması** (`StaffFinder.yedekEgim`). Yedek denemelerde (koyulaştırmasız sayfa dahil) her
  80 px şerit −0,08…+0,08 (0,02 adım) eğimle kaydırılarak taranır; en çok porte veren (eşitlikte en düz) eğim.
  Gerekçe: telefonda perspektif ve kâğıt eğriliği yüzünden porte, sayfa eğikliği düzeltildikten sonra da yerel olarak
  eğik; çizgi şerit satırını kaplamıyor.
- **P3: P2 + portenin eğimine dik sistem çizgisi** (`StaffFinder.yedekSistemEgim`). Yedek yolda sistem çizgisi
  bugünkü ±0,03 eğimlerine ek olarak portenin üst çizgisinden ölçülen eğime dik (±0,03 çevresi) aranır.
- Farkı (YASAKLI): Y-145/Y-148 porte bulucuya dokunmadan tempo bandını genişletiyordu; Y-20 (homr girdi bölmesi) ve
  Y-15/Y-16 modelle ilgili. Porte bulucunun kendisinde denenmiş, geri alınmış bir yöntem yok.

## 3. Koşular ve seçim

- Her yöntem için: `PorteBulmaKulliyatTest` (dev eğitim, eğitim-bozulmuş; dış bir kez) ve `NotaOkumaKulliyatTest`
  (NOTA_PORTE=Pn; NOTA_TEMPO=R3 ve R3Y; dev eğitim, eğitim-bozulmuş; dış bir kez, ikisi birlikte).
- P0 tabanı aynı testlerle bir kez yeniden koşulur (OMR ölçütlerini eklemek için). P0 dış koşusu yöntem değil, taban
  yeniden üretimidir: tempo çıktısı K-095 R3/R3Y dökümüyle birebir aynı olmalı.
- **Kalma şartı (eğitim):** (a) eğitim-bozulmuşta porte ya da sistem bulma oranı artar, dev eğitimde ikisi de gerilemez;
  (b) dev eğitimde nota akışı §1 (1)'e göre gerilemez; (c) dev eğitimde tempo doğru sayısı (birleşik ve
  Tesseract'sız) gerilemez, yanlış ≤ %5. Değerlendirilemedi oranındaki düşüş (okunamayan parçanın okunması) iyileşme
  olarak sayılmaz, ayrıca raporlanır; artış şartı bozar.
- **Seçim:** kalma şartını sağlayan en son yöntem. Dış yalnız raporlanır (ayar yok). Seçilen yöntemin dışta nota
  akışı §1 (1)'e göre gerilerse karar ENGEL.
- 3 yöntem tutmazsa gerekçeli ENGEL; tutmayan yöntem YASAKLI-YONTEMLER'e yeni Y- numarasıyla.

## 4. Ürün

Bayraklar varsayılan kapalı; `OmrPipeline` yalnız `StaffFinder.sayfaPorteleri`'ni çağıracak biçimde değişir
(bayraklar kapalıyken preparePage + find + systems ile aynı). `IsTurleri` / uygulama bağlaması değişmez; main'e
birleştirme yok. Sınır: bozulmalar üretecin benzetimi, gerçek telefon fotoğrafı değil.
