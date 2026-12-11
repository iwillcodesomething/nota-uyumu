# v6 ön-kayıt: yazı okuyucusuz rakam tanıma ile tempo işareti (GOREV-7 §7.1, UYUM #186), ikinci parça

Ölçümden **önce** commit edilir (11.12.2026, dal `k095-v6-rakam-tanima`, `k094-v6-nota-okuma` üstüne). Biçim, M-T
tanımı, eğitim/dış ayrımı ve seçim kuralı `v6-tempo-onkayit.md` (o da `v43-onkayit.md`) ile aynı. Sonradan değişen
her şey "Değişiklik" başlığı altında, tarih ve gerekçeyle eklenir; yukarıdaki metin değiştirilmez.

## 0. Neden ve taban

- K-094 (Y-145): Tesseract tabanlı T5–T7 zinciri eğitim %88,89 / %0, dış %81,08 / %2,70; hedef tutmadı. Kalan
  kaçakların kökü Tesseract'ın küçük "♩=NN" ve bozuk rakamları okuyamaması (sınıf B, D ve A'nın "bant tam" kısmı).
- Telefonda Tesseract yok (K-019): ürün yolu için Tesseract'sız bir okuyucu gerekli.
- Taban (bu makinede, `v6-tempo-sonuc.md`): T0 %0 / %0 (iki yarı); T7 eğitim %88,89 / %0 (40/45), dış %81,08 / %2,70
  (30/37). Değerlendirilemedi eğitim %4,26 (2/47), dış %11,90 (5/42). Eğitimde 47 işaret = 40 sayılı + 7 "rit.";
  dışta 42 = 39 sayılı + 3 "rit.".
- Külliyat, çizim (librsvg yedeği) ve homr önbelleği K-094 ile aynı; yeniden üretilmez.

## 1. Tanıyıcı (`TempoRakamTanici`, saf Kotlin)

- Yalnız `kotlin.math` ve depodaki `GrayImage`; ağ yok, yeni bağımlılık yok; commonMain'e taşınabilir.
- **Şablonlar** `scripts/v6_rakam_sablon.py` ile üretilir: külliyatla aynı çizim yolu (Verovio → SVG →
  `svg_duzelt` → svg2png), elle yazılmış küçük bir MusicXML (metronom ♩=120, 34, 56, 78, 90; italik "rit.",
  "rall.", "a tempo"). Külliyat görüntülerinden (ne eğitim ne dış) ve test kümesinden hiçbir şey alınmaz. u = 14 px
  ölçeğe alan ortalamasıyla küçültülüp `TempoSablonlari.kt` (üretilmiş Kotlin kaynağı, 15 şablon) olarak yazılır.
- **Okuma** (bant başına; bantlar T7'deki eğik ve düz bant):
  1. bant u = 14 px'e ölçeklenir; mürekkep haritası = yerel kâğıt düzeyine (1,5u bloklarda %80 dilim, 3×3 blokta en
     büyük) göre koyuluk, 0–1;
  2. bağlı bileşenlerden (mürekkep ≥ 0,5) yazı satırı adayları: yüksekliği 1,2u–2,45u, genişliği ≤ 10u bileşenler;
     tabanı ±0,3u ve aralığı ≤ 3u olanlar bir satır, satır tabanı ortanca alt kenar;
  3. satırda "=" şablonu (her x'te taban ±2 px; Pearson benzerliği); ±0,5u içinde yerel en büyük ve ≥ `esikEsit`;
  4. "=" sağında rakamlar: her basamakta 10 rakam şablonundan en iyisi (konum ±birkaç px, taban ±2), ilk iki basamak
     ≥ `esikRakam`, üçüncü ≥ `esikUcuncu` ve 3 basamaklı değer 30–250 ise; değer 30–250 değilse işaret yok;
  5. işaretin başı (ölçü ataması için): "=" solunda ♩ şablonu ≥ `esikRakam` ise oradan, sonra aynı tabanda ≤ 1u
     aralıklı bileşen zinciri sola ("Andante ♩=74" → "Andante"nın başı).
- Başlangıç eşikleri `esikEsit` 0,55, `esikRakam` 0,55, `esikUcuncu` 0,65, `esikSozcuk` 0,6. **Ayar yalnız eğitim
  yarısında**; dış koşusundan önce son değerler "Değişiklik" ile yazılır.

## 2. Yöntemler (en çok 3; her biri öncekinin üstüne, yalnız eğitimde iyileştirirse kalır)

- **R1: sayılı işaret kendi tanıyıcıyla.** Eğik bant, sonra düz bant okunur; tanıyıcının sayılı işaretleri ±1 ölçüde
  tekilleşir (önce eğik). Birleşik yol: T7'nin Tesseract okuması korunur; Tesseract'ın sayılı işareti yalnız
  tanıyıcının ±1 ölçüde sayılı bulmadığı yerde eklenir; yavaşlama/dönüş Tesseract'tan. Tesseract'sız yol (`R1Y`):
  yazı okuyucu boş, yalnız tanıyıcı. Farkı: Y-140/141/144 Tesseract'ın girdisini ya da kipini değiştirdi, Y-145 bant
  geometrisini ve Tesseract okumalarının birleşimini; R1 rakamı OCR motoru olmadan, külliyatın yazı tipinden
  (Verovio çizimi) şablonla tanır.
- **R2: R1 + sözcük şablonları** ("rit.", "rall." → yavaşlama, "a tempo" → dönüş; satırda ≥ `esikSozcuk` yerel en
  büyük, şablon genişliğinin yarısı içinde). Birleşik yolda Tesseract'ın aynı türdeki işareti ±1 ölçüde tanıyıcı
  bulduysa eklenmez. Tesseract'sız yolda yavaşlama işaretlerini okuyabilmenin tek yolu.
- R3: R1/R2 eğitim tanısına göre, eğitim sonucundan sonra ve ölçümden önce "Değişiklik" ile yazılır.

## 3. Ölçüt, hedef, seçim (gevşetilmez)

- M-T aynen (`scripts/v43_olc.py`): doğru = aynı türde ±1 ölçüde, sayılıda bpm farkı ≤ %2; yanlış = değeri yanlış +
  karşılıksız okunan; değerlendirilemedi ayrıca verilir.
- **Hedef (birleşik yol):** okuma ≥ %90 ve yanlış ≤ %5, eğitimde ve dışta ayrı.
- **Tesseract'sız yol (ayrı satır):** aynı M-T ve aynı hedef (≥ %90, ≤ %5, iki yarıda), yalnız kendi tanıyıcıyla
  okuma (`R1Y`, `R2Y`, `R3Y`). Bilgi için ayrıca yalnız sayılı işaretlerdeki okuma oranı verilir (hedef değil).
- Kalma şartı (eğitim): birleşik ya da Tesseract'sız satırda okuma artar ve öbür satır gerilemez, **ve** yanlış ≤ %5
  **ve** değerlendirilemedi artmaz **ve** nota akışı (nota özeti) T0 ile aynı.
- Dış yarı her yöntem için **bir kez** (birleşik ve Tesseract'sız koşu birlikte), ayar yok. test kümesi koşulmaz.
- 3 yöntem tutmazsa gerekçeli ENGEL; tutmayan yöntem YASAKLI-YONTEMLER'e yeni Y- numarasıyla.

## 4. Ürün

Bayraklar (`TempoIsaretOkuyucu.rakamTanici`, `sozcukSablon`) varsayılan kapalı; `IsTurleri` / uygulama bağlaması
değişmez. Tanıyıcı Tesseract'sız olduğu için K-019'un engeli bu yolda yok, ama telefona bağlama Ekrem kararıdır.
Sınır: şablonlar külliyatın tek metin yazı tipinden (librsvg'nin seçtiği serif); gerçek basılı notalarda başka yazı
tipleriyle genelleme bu ölçümle sınanmaz.

## Değişiklik 1 (11.12.2026; R1/R2 eğitim sonucundan sonra, R3 ölçümünden önce commit)

- **R1'de iki uygulama hatası düzeltildi (eğitim tanısıyla):** (a) "=" araması satır adayının solundan 1u başlıyordu;
  "=" ve ♩ rakam boyunda olmadığından satır adayına girmez, "=" rakamların 1,5u'ya kadar solunda → arama 3u'dan başlar.
  (b) Rakamlar eş genişlikli (tabular): basamak araması şablon sağ kenarından değil, merkezden merkeze aralıkla
  (`TempoSablonlari.ESIT_ADIM`, `RAKAM_ADIM`, `NOTA_ADIM`; şablon betiği aynı Verovio çiziminden ölçer), ±4 px.
  İlk (hatalı) koşu: R1Y eğitim %62,22 / %4,44 ("112" → "142": "1"in dar kutusu yüzünden ikinci basamak kayıyordu).
  Ölçülen ve seçilen R1 düzeltilmiş hâlidir; eşikler başlangıç değerlerinde (0,55 / 0,55 / 0,65 / 0,6).
- Eğitim (değerlendirilemedi %4,26 her koşuda, nota akışı T0 ile aynı):

  | Yöntem | Birleşik okuma / yanlış | Tesseract'sız okuma / yanlış |
  |---|---|---|
  | T7 (taban) | %88,89 / %0 (40/45) | – |
  | R1 | **%93,33 / %0** (42/45) | %68,89 / %0 (31/45) |
  | R2 | %93,33 / %0 (42/45) | **%84,44 / %0** (38/45; 7 "rit." da okundu) |

  R1 ve R2 kalma şartını sağlıyor (R2'de birleşik aynı, Tesseract'sız artıyor).
- R2Y'nin eğitimdeki 7 kaçağı: 5'i düşük çözünürlük / tarama / telefon (bulanık "=" bitişik çubukları ve rakamlar;
  "=" benzerliği 0,22–0,50), bwv197.5 (540 px sayfa, bant yanlış sisteme düşüyor; K-094 sınıf A) ve pro-02137 ölçü 1
  (OMR yanlış üst porte; sınıf E).
- **R3 (R2 üstüne): bulanık şablon kopyaları.** Rakam, "=" ve ♩ şablonlarının Gauss bulanık kopyaları da denenir (σ
  ∈ {0; 1,0; 1,8} şablon pikseli, kopyalar kodda üretilir, ek veri yok); her konumda kopyaların en iyisi. Bulanık
  kopyalar sahte eşleşmeyi artırdığı için R3'te eşikler `esikEsit` 0,65, `esikRakam` 0,65, `esikUcuncu` 0,70
  (sözcük şablonları bulanık kopyasız, `esikSozcuk` 0,6 aynı). Bu değerler yalnız eğitim yarısının bant dökümleriyle
  seçildi (doğru okumalar 0,74–0,91; sahte sayılılar ≤ 0,61). Ölçek araması (yazı/u × {0,88; 1; 1,12}) eğitim
  dökümünde sahte okumayı artırdı (sözcük 0,77'ye, sayılı 0,62'ye) ve kaçak kazandırmadı → R3'e alınmadı (`olcekler`
  = {1}). Farkı: R1/R2 tek keskin şablon; R3 bulanık görüntüye bulanık şablon.
- **Dış koşusu için son değerler:** R1/R2 başlangıç eşikleriyle, R3 yukarıdaki eşiklerle; dış her yöntem için bir kez.

## Değişiklik 2 (11.12.2026; dış sonuçtan sonra, yalnız kayıt)

- Eğitim: R3 birleşik %95,56 / %0, Tesseract'sız %95,56 / %0 (43/45) → kalır (seçilen). Dış (her yöntem bir kez, ayar
  yok; birleşik / Tesseract'sız): R1 %91,89 / %0 ve %83,78 / %0; R2 %91,89 / %0 ve %89,19 / %0; R3 %91,89 / %2,70 ve
  %89,19 / %2,70. Birleşik hedef iki yarıda tuttu; Tesseract'sız hedef dışta tutmadı; 3 yöntem kullanıldı → o satır
  için gerekçeli ENGEL (`v6-rakam-sonuc.md`). Dışta tanı koşusu yapılmadı.
