# v4.3 ön-kayıt: tempo işaretleri (§7.1) ve şarkı sözü (§7.2)

Ölçümden **önce** commit edilir (06.12.2026). Sonradan değişen her şey "değişiklik" başlığı altında, tarih ve gerekçeyle
eklenir; yukarıdaki metin değiştirilmez.

## 0. Veri ve ayrım

- Külliyat (`testdata-ozel/kulliyat`, telifsiz, GOREV-7-EK1 §2). Gravürlü parçalar ada göre sıralanır.
- **dev eğitim** = sıradaki çift indeksli (0, 2, 4, …) dev parçaları; **dev dış** = tek indeksli. Seçim, eşik ve kural
  ayarı **yalnız eğitim** yarısında. Dış yarı her yöntem için **bir kez** koşulur (sonuca bakılarak ayar yapılmaz).
- **test** kümesi v4.3 kilometre taşında **bir kez** (seçilen yöntemle).
- Gerçek eserler: Bisiklet, Kızılcıklar (tempo işareti doğrusu `docs/olcumler/tempo-isaretleri.json`). Söz doğrusu
  gerçek eserde bugün yok (envanter §2); varsa ayrı "gerçek" sütunu.
- Ölçüm testi: `core/src/jvmTest/.../kulliyat/NotaOkumaKulliyatTest.kt` (`NOTA_OKUMA=1`, `NOTA_YARI=egitim|dis|hepsi`,
  `KULLIYAT_KUME`, `NOTA_TEMPO`, `NOTA_SOZ`). homr sembolleri önbellekli (OMR'nin kendisi değişmez).

## 1. Ölçütler (gevşetilmez)

### Tempo işareti (M-T)
- Doğru işaret kümesi: `bilgi.json` `tempolar` (sayılı; sözlü terim varsa sayıyla birlikte tek işaret) + `yorum`
  (rit./a tempo). Fermata ana ölçüte girmez, ayrı satırda raporlanır (Bach'ta her dizede fermata var, sayıyı boğar).
- **Doğru okuma:** aynı türde okunan işaret, doğru ölçünün ±1 ölçüsünde; sayılıda bpm farkı ≤ %2; rit./a tempo türü aynı.
- **Yanlış okuma:** değeri yanlış okunan işaret + karşılığı olmayan (uydurma) okunan işaret.
- **Değerlendirilemedi:** OMR'nin hiç okuyamadığı parçadaki ya da okunan eserde o ölçünün bulunmadığı işaretler.
- Oranlar: okuma = doğru / değerlendirilen; yanlış = yanlış / değerlendirilen; değerlendirilemedi = / bütün işaretler.
- **Hedef:** okuma ≥ %90 **ve** yanlış ≤ %5, eğitimde, dışta ve testte ayrı ayrı.
- Süreklilik için eski `omr_tempo_isareti` (işaret ölçüsünde okunan ölçü temposu ±%10) da verilir.

### Söz (M-S, G5 T11 tanımı, `scripts/soz_olcum.py` ile aynı)
- Doğru: sözü olan her doğru ses hattı. Okunan hatlardan perde LCS'i en uzun olan seçilir, notalar LCS ile hizalanır.
- Hece notası doğru: okunan hecelerin doğru hecelerle sıra korunarak (metin benzerliği + 0,5) hizalanmasında bu notanın
  hecesi bu notaya verilmiş. Melizma notası (sözsüz) doğru: okunan notada hece yok.
- **Eşleme doğruluğu** = (hece doğru + melizma doğru) / hizalanan nota. **Metin tam** ayrıca.
- **Değerlendirilemedi** = hizalanamayan doğru nota + okunamayan parçanın notaları, bütün doğru notalara oranı.
- **Hedef:** eşleme ≥ %95 (eğitim, dış, test). Değerlendirilemedi taban yöntemdekinden yüksekse iyileşme sayılmaz.

### Gerileme (§7.4)
Form, parti eşleme, piyano ayrımı, bağ aynı/bulma, nota doğruluğu: dev'de taban = yöntem (tempo ve söz OMR nota
akışını değiştirmez; değişirse gerileme sayılır). Elle düzeltme yükü: değişmemeli (form değişmiyorsa aynı).

## 2. Yöntemler (sırayla; her biri öncekinin üstüne, yalnız eğitimde iyileştirirse kalır)

### Tempo
- **T0 (taban):** görüntüden okuma yok (bugünkü ürün).
- **T1 OCR:** her sistemin üst portesi üstündeki bant (FormIsaretBulucu ile aynı bant: 7 aralık) Tesseract
  `--psm 11` TSV, `eng+ita` ile okunur. Sözcükler: `= N` (N 30–250; önündeki nota simgesinin yanlış okunması
  yok sayılır, vuruş birimi çeyrek), `TempoIsaretleri` sözlüğündeki terimler, rit./rall./a tempo. Konum ölçüye
  `olcuSinirlari` ile. Sayı ve terim aynı sistemde ±1 ölçüde ise tek işaret (sayı öncelikli).
- **T2 rakam tanıma:** T1 + "=" işaretinin sağındaki bileşenler ayrı kırpılıp yalnız rakam (`tessedit_char_whitelist
  0123456789`, `--psm 7`) okunur; T1'in sayısıyla çelişirse rakam okuması geçerli; T1 sayı bulamadıysa ve "="
  (iki kısa yatay çizgi) görüntüde bulunursa rakam okuması eklenir.

### Söz (G5'ten fark: G5 her heceyi ayrı, tek dil `tur`, psm 8/10 okuyor; heceleme yalnız bölme; DP uzatma
çizgisini kullanmıyor)
- **S0 (taban):** G5 `SozOkuyucu` + `TesseractHece("tur")`.
- **S1 satır modu + dil karışımı:** porte altı şeridin bulunan söz satırı **bir kez** `--psm 7` TSV ile
  `tur+ita+lat+eng+fra` okunur; sözcük kutuları bileşen gruplarına (hece kutuları) x örtüşmesiyle dağıtılır;
  örtüşen sözcük yoksa grup tek hece kipinde (S0) okunur.
- **S2 Türkçe heceleme denetimi:** S1 + okunan hece Türkçe hece kalıbına (V, VC, CV, CVC, VCC, CVCC; tek ünlü)
  uymuyorsa ve satırın ≥ %60'ı Türkçe kalıba uyuyorsa (Türkçe satır): ünlüsüz hece atılır (gürültü),
  çok ünlülü hece `turkceHecele` ile bölünür. Türkçe olmayan satıra dokunulmaz.
- **S3 DP: uzatma ve tire:** S2 + `esle`'de uzatma çizgili hecenin ardındaki notaları atlamak (melizma) 0 maliyet,
  uzatmasız hecenin ardındaki hece almayan nota 1,5 (bugünkü); tireli hecenin ardından gelen hece aynı ölçü içinde
  ya da bir sonraki ölçüde olmalı (aksi 1,0 ek maliyet).

Bir adım eğitimde eşlemeyi artırmazsa (ya da değerlendirilemediyi artırırsa) geri alınır, YASAKLI'ya Y-140'tan
başlayarak yazılır, sonraki adım bir önceki **kalan** yöntemin üstüne kurulur.

## 3. Ürün bağlama

- Tempo ≥ %90 ve yanlış ≤ %5 tutarsa: Tesseract telefonda K-019'a aykırı olduğundan **öneri** olarak Ekrem'e
  (APK boyut etkisi ölçülür); masaüstü/test yolunda kalır.
- Söz < %95 ise K-028 gereği deneysel kalır.

## Değişiklik 1 (06.12.2026 21:50, S0 eğitim sonucuna bakıldıktan sonra; ölçümden önce commit)

- **Yeni yöntem S4 (kapalı porte sözü):** S0 eğitim kırılımı: açık portede prosedürel temiz %98,9, kapalı portede
  (S+A tek portede) %29,6. Neden: hece, aynı anda başlayan akor olayının yalnız homr'un ilk verdiği notasına yazılıyor;
  ses ayırmada üst ses (en yüksek perde) çoğu zaman hecesiz kalıyor. S4: iki sese ayrılan portede o başlangıcın hecesi
  **üst ve alt sese** birlikte verilir (koro düzeninde iki ses aynı sözü söyler). Puanlama değişmez (sözsüz doğru hat
  ölçülmez). S4 en iyi S yönteminin üstüne eklenir; aynı seçim kuralı.
- Hata ayıklama için `NOTA_PARCA`/`NOTA_SINIR` koşuları `-deneme` adıyla yazılır; ölçüt sayılmaz.

## Değişiklik 2 (06.12.2026 21:55; T1/T2 eğitim sonucundan sonra, ölçümden önce commit)

- T2 eğitimde T1 ile birebir aynı (okuma %75,0, yanlış %2,27): rakam kipi hiçbir işareti değiştirmedi → geri alınır (Y-140).
- **Yeni yöntem T3 (T1 üstüne):** (a) bant, aralık 24 piksel olacak biçimde büyütülerek okunur (bant yüksekliği 168 px'ten
  küçükse); (b) "=" okunamayıp nota simgesiyle birleşen sözcük ("1374", "J374", "d=74" gibi): satırdaki **ilk** sözcük
  `^[1Jjdl|4♩][=3:](\d{2,3})$` kalıbına uyarsa sayılı işaret (sayı 30–250). Kalıp, ölçü numarasını (önek yok) almaz.
  Tanı (yalnız eğitim, ayrıntı koşusu): bwv396 bandı "1374" okunuyor.

## Değişiklik 3 (06.12.2026 22:05; S2–S4 eğitim sonuçlarından sonra, ölçümden önce commit)

- Eğitim: S2 %58,56 < S1 %60,49 → geri (Y-142). S3 (S1 üstüne) S1 ile birebir aynı → geri (Y-143). S1+S4 %61,36 → kalır.
  T3 %70,45 < T1 %75,0 → geri (Y-141).
- **Yeni yöntem S5 (S1+S4 üstüne), kıta satırı seçimi:** tanı (pro-02057, eğitim, ayrıntı koşusu): kapalı portede
  portenin altına sarkan sap uçları 8 bileşenlik bir "satır" oluşturuyor ve sözden önce kıta satırı seçiliyor (gerçek
  söz satırı 19 bileşen). S5: kıta satırı adayında bileşen eni ortancası ≥ 0,25 aralık olmalı (harf; sap ucu ≈ 0,1).
- **Yeni yöntem T4 (T1 üstüne):** T3'ün iki parçası ayrıştırılır: yalnız (b) bitişik sayı kalıbı, büyütme yok.

## Değişiklik 4 (06.12.2026 22:20; eğitim sonuçlarından sonra, dış koşudan önce commit)

- Eğitim: S1+S4+S5 %61,76 (S1+S4 %61,36) → S5 kalır. T4 = T1 (okuma %75,0, yanlış %2,27) → geri (Y-144).
- Eğitimde seçilen: **tempo T1**, **söz S1+S4+S5**. Dış yarı her yöntem için bir kez koşulur (ayar yok).

## Değişiklik 5 (06.12.2026 23:05; dış sonuçtan sonra, yalnız kayıt)

- Dış sonuçlar envanter §4'te. Yöntem seçimi değişmedi (dışa göre ayar yok). test kümesi koşulmadı; karar bekliyor.
