# v6 ön-kayıt: Tesseract'sız tempo işaretinde düşük çözünürlük / fotoğraf dayanıklılığı (GOREV-7 §7.1), üçüncü parça

Ölçümden **önce** commit edilir (11.12.2026, dal `k096-v6-dusuk-cozunurluk`, `k095-v6-rakam-tanima` üstüne). Biçim, M-T
tanımı, eğitim/dış ayrımı ve seçim kuralı `v6-rakam-onkayit.md` (o da `v6-tempo-onkayit.md`, `v43-onkayit.md`) ile
aynı. Sonradan değişen her şey "Değişiklik" başlığı altında, tarih ve gerekçeyle eklenir; yukarıdaki metin değiştirilmez.

## 0. Neden, taban ve sızıntı beyanı

- K-095: birleşik yol (T7 + tanıyıcı) hedefi tuttu; **Tesseract'sız yol** (telefon için gereken, K-019) R3Y eğitim
  %95,56 / %0 (43/45), dış %89,19 / %2,70 (33/37) → dışta 1 işaret eksik, ENGEL.
- **Sızıntı beyanı:** dış yarının kaçaklarının *sınıfını* `v6-rakam-sonuc.md`'den biliyoruz: 3 işaret telefon fotoğrafı /
  düşük çözünürlük sayfalarında hiç okunmadı; 1 işaret ("Andante ♩=71") R3'te ♩ eşiği rakam eşiğine bağlı olduğu için
  ölçüye yanlış yerleşti. Bu iş tam bu iki sınıfı hedefler. Dış yarının görüntülerine, bant dökümlerine ya da işaret
  bazlı sonuçlarına bu işte **bakılmadı**; ayar yalnız eğitim yarısında ve aşağıdaki eğitim-bozulmuş kümede yapılır.
  Dış yarı her yöntem için bir kez koşulur. Test kümesi koşulmaz.
- Taban (bu makinede): T0, T7, R1–R3 sayıları `v6-rakam-sonuc.md`; R3 seçilen.

## 1. Eğitim-bozulmuş kopya kümesi (ayar ve ek rapor satırı)

- Eğitim yarısının 36 parçası (dev, gravürlü, ad sırasında çift indeks) külliyat üretecinin kendi yoluyla
  (`kulliyat_gravur.sayfalari_ciz`, parçanın kayıtlı düzeni; yeniden çizim temiz sayfalarda bayt bayt aynı) temiz
  çizilir, sonra üretecin kendi `boz` işleviyle **"telefon"** (eğrilik, eğim, perspektif, gölge, bulanıklık, JPEG) ve
  **"dusuk"** (bulanıklık + %40–60 küçültme + JPEG) bozulmasıyla, yeni tohumla (`sha1("k096:<parça>:<tür>")`) iki kopya
  yazılır: 72 kopya, `testdata-ozel/kulliyat/egitim-bozuk` (commit edilmez). Doğru (bilgi.json, nota.json) aynen
  kopyalanır. Üretim betiği depo dışında (`bozuk_uret.py`, iş günlüğü dizini); dış yarıya ve test kümesine dokunmaz.
- Taban bu kümede (değerlendirilemedi %20,21 = 19/94; 12 kopyada OMR hiç sonuç vermedi): **R3Y %73,33 / %5,33**
  (55/75), R2Y %64,00 / %4,00. Nota akışı tabanı bu kümenin kendi T0 koşusu.
- Tanı (yalnız bu kümeden, eğitim kaynaklı): kaçakların çoğunda tanıyıcıya giden bant işareti içermiyor. Düşük
  çözünürlükte porte bulucu sistemin yalnız alt portesini buluyor (üstteki porteler ve işaret bandın dışında kalıyor);
  telefon fotoğrafında yalnız sistemin bir parçası (sağ yarısı) ya da sayfanın ortasındaki bir sistem bulunuyor.
  Porte bulucuyu değiştirmek nota akışını değiştirir (gerileme şartı); bu iş yalnız tempo okuyucusunun arama yerini
  değiştirir.

## 2. Yöntemler (en çok 3; her biri öncekinin üstüne, R3 eşikleri ve bulanık kopyaları aynen)

- **D1: işaretin başı ♩ benzerliğinden bağımsız.** Baş, ♩'nun beklenen yerinden ("=" merkezinden `NOTA_ADIM` solda)
  başlar, sonra K-095 ile aynı bitişik sözcük zinciri (≤ 1u). ♩ eşiği yok. Farkı: R3'te baş yalnız ♩ benzerliği ≥
  `esikRakam` (0,65) ise ♩'dan başlıyordu. (`TempoRakamTanici.notaBagimsizBas`)
- **D2: D1 + geniş arama bölgesi.** Eğik ve düz bantlar sayılı işaret vermezse sistem için ayrıca bir bölge okunur:
  x sayfanın solundan normal bandın sağına; y normal bandın altından yukarı, bu sistemin dışındaki ve ortası üst
  portenin üstünde kalan en yakın sayfa portesinin en alt noktasına (yoksa sayfa başına), en çok 40u. Bölgenin
  bulguları (sayılı ve sözcük) ±1 ölçüde aynı tür yoksa eklenir. Sayfa porteleri `OmrPipeline`'dan geçer (yalnız tempo
  okuması; nota yolu değişmez). (`TempoIsaretOkuyucu.genisBolge`). Farkı: Y-145 bandı eğim ve satırlarla yeniden
  kurdu ama yine bulunan üst portenin hemen üstündeydi; D2 bulunamayan porteler için portenin üstündeki boşluğun
  tamamına bakar.
- D3: D1/D2'nin eğitim ve eğitim-bozulmuş sonucuna göre, dış koşusundan önce "Değişiklik" ile yazılır (adaylar:
  bozulmuş kopyalardan şablon, çok ölçekli arama farkıyla; Y-147 sahte okuma artışı nedeniyle ölçek araması yalnız
  satırdaki rakam yüksekliğinden kestirilirse).

## 3. Ölçüt, hedef, seçim (gevşetilmez)

- M-T aynen (`scripts/v43_olc.py`). Hedef aynı: **okuma ≥ %90 ve yanlış ≤ %5, eğitimde ve dışta ayrı**; birleşik
  (`D1`…) ve Tesseract'sız (`D1Y`…) satırları ayrı. Değerlendirilemedi her satırda verilir.
- **Ek satır (hedef değil, bilgi):** eğitim-bozulmuş kümede okuma / yanlış / değerlendirilemedi (Tesseract'sız ve
  birleşik).
- Kalma şartı (eğitim): Tesseract'sız satırda okuma artar ya da aynı kalıp eğitim-bozulmuş okuma artar; birleşik
  satır gerilemez; yanlış ≤ %5 (eğitimde); değerlendirilemedi artmaz; nota akışı (nota özeti) T0 ile aynı.
- Dış yarı her yöntem için **bir kez** (birleşik ve Tesseract'sız birlikte), ayar yok.
- 3 yöntem tutmazsa gerekçeli ENGEL; tutmayan yöntem YASAKLI-YONTEMLER'e yeni Y- numarasıyla.

## 4. Ürün

Bayraklar varsayılan kapalı; `IsTurleri` / uygulama bağlaması değişmez (tempo okuması uygulamada çağrılmaz, K-019).
Sınır K-095 ile aynı: şablonlar külliyatın tek yazı tipinden; bozulmalar üretecin benzetimi, gerçek telefon fotoğrafı
değil.

## Değişiklik 1 (11.12.2026; D1/D2 eğitim sonucundan sonra, D3 tanımı, dış koşusundan önce commit)

- Eğitim ve eğitim-bozulmuş (değerlendirilemedi eğitim %4,26, eğitim-bozulmuş %20,21 her koşuda; nota akışı her
  koşuda kendi T0'ıyla aynı; okuma / yanlış):

  | Yöntem | Eğitim birleşik | Eğitim Tesseract'sız | Eğ.-bozulmuş birleşik | Eğ.-bozulmuş Tesseract'sız |
  |---|---|---|---|---|
  | R3 (taban) | %95,56 / %0 (43/45) | %95,56 / %0 (43/45) | %74,67 / %5,33 (56/75) | %73,33 / %5,33 (55/75) |
  | D1 | %95,56 / %0 | %95,56 / %0 | %74,67 / %5,33 | %73,33 / %5,33 |
  | D2 | **%97,78 / %0** (44/45) | **%97,78 / %0** (44/45) | %84,00 / %5,33 (63/75) | %82,67 / %5,33 (62/75) |

- **D1 eğitimde etkisiz** (iki kümede de çıktı R3 ile aynı): eğitimde ♩'sı eşiğin altında kalıp önünde terim olan
  işaret yok. Tek başına kalma şartını sağlamıyor; D2 ön-kayıtta "D1 + geniş bölge" olarak tanımlandığı için D2 ve D3
  içinde kalıyor. Dışta D1'in katkısı (R3Y'ye göre) eğitimden kanıtı olmayan bir kazançtır; sonuçta ayrıca belirtilir.
- **D2 kalır** (eğitim +1: pro-02137 ölçü 1, K-094 sınıf E "OMR yanlış üst porte", geniş bölgeyle okundu;
  eğitim-bozulmuş +7 / +7; yanlış ve uydurma aynı).
- D2Y'nin eğitim-bozulmuş kaçakları (tanı yalnız bu kümede): 4 telefon kopyasında porte bulucu sayfanın üst
  sistemlerini tümden kaçırıyor; bulunan ilk sistem sayfa ortasında, işaret 40u sınırının üstünde kalıyor. Kalanlar
  540 px sayfa (bwv197.5, K-094 sınıf A), rakam karışması (86 → 89) ve telefon sayfasında ölçü kayması.
- **D3 (D2 üstüne): sayfa başına uzama.** Sistemin üstünde hiç sayfa portesi yoksa geniş bölge 40u sınırı olmadan
  sayfa başına uzar (`TempoIsaretOkuyucu.genisSayfaBasi`). Eğitim: birleşik ve Tesseract'sız %97,78 / %0 (aynı);
  eğitim-bozulmuş: birleşik %89,33 / %5,33 (67/75), Tesseract'sız %88,00 / %5,33 (66/75); uydurma aynı (2). Kalma
  şartını sağlıyor. Eşikler ve bulanık kopyalar R3 ile aynı; başka ayar yok.
- **Dış koşusu için son tanım:** D1, D2, D3 yukarıdaki gibi; dış her yöntem için bir kez (birleşik ve Tesseract'sız).
