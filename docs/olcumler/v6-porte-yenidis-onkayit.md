# v6 ön-kayıt: P3 porte bulmanın yeni dış kümede yeniden değerlendirilmesi (K-098)

Ölçümden **önce** commit edilir (11.12.2026, dal `k098-v6-porte-yeni-dis`, `k097-v6-porte-bulma` üstüne; main'e
birleştirme yok). Sonradan değişen her şey "Değişiklik" / "Ek" başlığı altında, tarih ve gerekçeyle eklenir; yukarıdaki
metin değiştirilmez.

## 0. Neden ve ölçüt değişikliği beyanı

- K-097 (`v6-porte-onkayit.md`, `v6-porte-sonuc.md`, Y-149): P3 eski dışta porte bulmayı %84,10 → %100,
  Tesseract'sız tempoyu %89,19 / %2,70 → %97,62 / %2,38, nota doğruluğunu %76,40 → %93,29 götürdü; ama **bağ aynı**
  (dış %99,23 → %98,97, eğitim %99,17 → %99,09) ve **bağ bulma** (dış %66,67 → %60,00) gerilediği için ön-kayıt
  kuralıyla ENGEL.
- **Ölçüm sonrası bulunan açıklama (bileşim etkisi):** bağ ölçütleri LCS ile eşleşen notalar üstünden hesaplanıyor;
  P3 önceden okunamayan parçaları da okuyunca paydaya yeni parçalar giriyor. İki koşuda da okunan eğitim parçalarında
  bağ aynı %99,17 → %99,21. Bu açıklama **ölçümden sonra** bulundu; eski dış bu yöntem için harcandı, o yüzden yeni
  dış küme gerekiyor.
- **Bu bir ölçüt değişikliğidir ve Ekrem'in onayıyla yapılıyor** (11.12.2026, ana oturum aracılığıyla): aynı telifsiz
  üreteçle yeni bir dış küme üretilir, ön-kayıt ölçümden önce yazılır, **bağ ölçütleri** (bağ aynı ve bağ bulma) yalnız
  P0'ın ve P3'ün ikisinin de okuyabildiği parçalar (ortak küme) üzerinde karşılaştırılır. Tüm parçalar üzerindeki bağ
  da raporlanır ama ölçüt değildir. Diğer ölçütler K-097 ile aynıdır, gevşetilmez.
- Bilinen risk (önceden yazılır): eski dışta, iki koşuda da okunan 32 parçada bile **bağ bulma** %66,67 → %60,00 düştü
  (bulunan bağ 24 → 27, eşleşen doğru bağ 36 → 45); yani bağ bulmada parça içi bir bileşim etkisi de olabilir. Ekrem'in
  onayladığı değişiklik yalnız ortak kümeye geçiştir; bağ bulma da ortak kümede ölçüttür, başka bir değişiklik yapılmaz.

## 1. Yöntem (değişmez)

- **P3**, K-097'de tanımlandığı gibi (`v6-porte-onkayit.md` §2: P1 + P2 + P3 yedekleri; `StaffFinder.yedekKoyulastirma`,
  `yedekEgim`, `yedekSistemEgim`), commit `21c5fd1`'deki koddan **hiçbir değişiklik olmadan**. Tempo okuyucusu K-095'in
  R3 (birleşik) ve R3Y (Tesseract'sız) yolları. Taban **P0** = bugünkü porte bulucu.
- Bu işte kodda değişiklik yok; bayraklar varsayılan kapalı kalır, ürün bağlaması (`IsTurleri`, uygulama) değişmez.

## 2. Yeni dış küme (`testdata-ozel/kulliyat/dis-yeni`, commit edilmez)

- Üretim: külliyat üretecinin kendi yolu (`scripts/kulliyat_uret.py` `_parca`: `kulliyat_nota` + `kulliyat_gravur`,
  `duzen_rastgele` aynı dağılım, `boz` aynı bozulmalar), depo dışı seçim betiği `/home/claude/v6-log/k098/yenidis_uret.py`.
  Ses üretilmez (yalnız gravür). Gravür için `/home/claude/v6-log/shim` (cairosvg yedeği; K-096/K-097 ile aynı).
- Kaynaklar: aynı music21 commit'inin (`40e95ae`) Bach koralleri, tohum `_tohum(2026, kimlik)` (külliyatla aynı kural),
  sıra `sha1("k098:" + kimlik)`; prosedürel parçalar tohum 30000'den yukarı (eski aralık 2026–2225 ve duman tohumları
  1, 11, 12, 17, 24 dışında), sıra artan tohum.
- **Çakışmasızlık** (seçimde, görüntü çizilmeden):
  1. `kume(kimlik) == "dev"` (test kümesine ait hiçbir kimlik alınmaz);
  2. kimlik; eski dev gravürlü parçaların (eğitim + dış, 72; eğitim-bozulmuş kopyalar bunların kopyası), **bütün** test
     kümesi parçalarının (gravürlü ya da değil, 233) ve duman parçalarının hiçbiriyle aynı değil;
  3. nota imzası (bütün ses partilerinin midi dizileri) bu 305 eski parçanın hiçbiriyle aynı değil;
  4. ezgi: ilk ses partisinin aralık dizisi (aktarım bağımsız) eski parçalarla ve yeni kümede birbiriyle aynı değil, ve
     difflib benzerliği eski parçaların ve önceden seçilen yeni parçaların hepsiyle < 0,90 (aynı koral ezgisinin başka
     armonizasyonu da alınmaz).
  Doğrulama üretimden sonra yeniden yapılır (kimlik, nota imzası, ezgi; dizin adlarıyla eski kümeler arasında kesişim
  boş) ve "Ek 1"e yazılır.
- **Boyut ve oranlar:** 72 parça = eski dışın (36 parça) kaynak × bozulma sayılarının iki katı: Bach telefon 20, temiz
  12, tarama 10, düşük 6; prosedürel temiz 8, telefon 6, tarama 6, düşük 4 (eski dış: Bach 10/6/5/3, prosedürel
  3/4/3/2). Bozulma türü parçanın tohumundan gelen düzenden okunur (görüntü çizilmeden); kota dolan türdeki aday
  atlanır. Diğer düzen değişkenleri (yazı tipi, ölçek, sayfa, kapalı porte, çözünürlük) üretecin kendi dağılımından.
- Seçim, bu belge yazılmadan önce bir kez "kuru" koşuldu (yalnız kotaların dolduğunu görmek için; görüntü çizilmedi,
  hiçbir ölçüm yapılmadı).
- Doğru porte düzeni: her sayfada sistem ve sistem başına porte sayısı Verovio'nun düzeninden (K-097'nin depo dışı
  `dogru_porte.py`'si, yalnız küme yolu değişir), ölçümden önce üretilir.
- **Sızıntı beyanı:** yeni kümenin görüntülerine, düzen sonuçlarına ve okuma sonuçlarına ölçümden önce bakılmaz; hiçbir
  ayar yapılmaz. Eski dış yeniden koşulmaz. Test kümesi koşulmaz.

## 3. Koşular (her biri bir kez; ikinci koşu yok)

`cd /home/claude/derle-v6`, `KULLIYAT_DIZIN=/home/claude/v6/testdata-ozel/kulliyat KULLIYAT_KUME=dis-yeni NOTA_YARI=hepsi`:
- `NotaOkumaKulliyatTest` (NOTA_OKUMA=1, KULLIYAT=1, NOTA_SOZ=yok): NOTA_PORTE=P0 ve P3, her biri NOTA_TEMPO=R3 ve R3Y.
- `PorteBulmaKulliyatTest` (PORTE_OLC=1): PORTE_YONTEM=P0 ve P3.
- Puanlama: `scripts/v43_olc.py --kume dis-yeni` (tempo ve parça başına "omr" nota akışı ölçütleri,
  `KulliyatOmrTest.karsilastir` / `formAyni` tanımları); ortak küme bağ toplamları aynı alanlardan
  (`bag_ayni/bag_toplam`, `bag_bulunan/bag_gercek`), depo dışı küçük betikle.

## 4. Ölçütler ve karar

**"Gerilemez"** K-097 ön-kaydıyla aynı: P3'ün değeri P0 tabanının **altında değil** (≥ taban; eşitlik gerileme
değil), `v43_olc.py`'nin verdiği hassasiyette (yüzde iki ondalık; nota doğruluğu üç ondalık). Okunamayan parça oranı
ve tempo "değerlendirilemedi" oranı için: artmaz (≤ taban).

Taban geçerliliği: her parçada R3+P0 ve R3Y+P0 nota özeti aynı olmalı (tempo nota akışını değiştirmez); P3 için de
R3 ve R3Y nota özeti aynı olmalı. Değilse karar verilmez, neden yazılır.

**TUTTU** için hepsi (P3, yeni dış):
1. **Tempo (M-T, hedef aynı):** birleşik (R3+P3) okuma ≥ %90 ve yanlış ≤ %5; Tesseract'sız (R3Y+P3) okuma ≥ %90 ve
   yanlış ≤ %5 (ayrı ayrı). Her ikisinde değerlendirilemedi oranı P0'ınkinden (R3+P0, R3Y+P0) yüksek değil.
2. **Nota akışı, tüm parçalar (P0'a göre gerilemez):** nota doğruluğu, parti eşleme, piyano ayrımı, form, form
   (formlu); okunamayan parça oranı artmaz.
3. **Bağ, ortak küme (birincil bağ ölçütü):** ortak küme = R3+P0 ve R3+P3 koşularının ikisinde de okunan (hata vermeyen)
   parçalar. Bu kümede bağ aynı (Σ bağ aynı / Σ bağ toplam) ve bağ bulma (Σ bulunan / Σ eşleşen doğru bağ) P0'a göre
   gerilemez.

Biri tutmazsa **ENGEL** (gerekçeli). Karar ne olursa olsun bayraklar kapalı kalır ve main'e birleştirme yoktur; sonuç
Ekrem'in sonraki kararı içindir.

**Bilgi satırları (ölçüt değil):** tüm parçalar üzerinde bağ aynı ve bağ bulma (bileşim etkisi yüzünden ölçütten
çıkarıldı, bkz. §0); porte bulma / sistem bulma / tam sayfa oranı (K-097 §1 (2) tanımları); nota özeti P0'dan farklı
parça sayısı; yeni okunan parçaların bağ toplamları; bozulma türüne göre kırılım.

## 5. Sınır

Bozulmalar üretecin benzetimi, gerçek telefon fotoğrafı değil. Yeni dış küme eski dışla aynı dağılımdan; tek koşu.

## Ek 1 (11.12.2026; üretimden sonra, ölçümden önce commit)

- `dis-yeni` üretildi: 72 parça (Bach 48, prosedürel 24), 94 sayfa (eski dış 36 parça, 47 sayfa); kaynak × bozulma
  §2'deki kotayla birebir. Kapalı porte 29, eşlikli 15. Doğru porte düzeni: 754 porte
  (`testdata-ozel/kulliyat/sonuc/porte-dogru-dis-yeni.json`).
- Seçimde elenen aday: test kümesine düşen kimlik 98, eski kimlik 20, nota imzası 0, aynı aralık dizisi 4, ezgi
  benzerliği ≥ 0,90 22, kota dolu 34; okunamayan 0. Prosedürel tohumlar 30001–30070 arasından.
- Üretim sonrası doğrulama (yazılan `nota.json` / `bilgi.json` dosyalarından): yeni kimliklerin eski dev gravürlü,
  test, eğitim-bozulmuş ve duman kimlikleriyle kesişimi 0; nota imzası eskiyle 0, yeni içinde tekrar 0; aralık dizisi
  eskiyle 0, yeni içinde tekrar 0; eski parçalara en yüksek ezgi benzerliği 0,894 (< 0,90); bütün kimlikler `dev`
  kümesinde; bütün sayfa görüntüleri var. Görüntülere bakılmadı.
