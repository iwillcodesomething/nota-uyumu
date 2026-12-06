# v5 Kontrol — referans üstüne kayıt, yöntem (c): nota bilgili kalıntı temizleme — ön-kayıt EK'i (K-076 3c, 05.12.2026)

Ana ön-kayıt: `docs/olcumler/v5-refustu-onkayit.md` (külliyat §1, ölçütler §2). Bu ek ölçümden ÖNCE commit edilir; ölçüt
gevşetilmez; seçim yalnız `dev` yarısında, `test` kilometre taşında bir kez. Her satırda değ. yok oranı verilir.

## 1. Yöntem (`KalintiTemizleyici`, commonMain, saf Kotlin, ağ yok)

**Revizyon 1 (05.12.2026, HİÇBİR külliyat ölçümünden önce; birim test sonucu):** ilk commit'teki KL-NMF modeli (referans
spektrogramı × durağan aktarım G + serbest korist harmonik tarakları + gürültü, Wiener maskesi, maskeli oran) sentetik birim
testte tutmadı (susan koristte yazılı perdede oran en büyük +5,5 dB, 16 notadan 3'ü eşik üstü; SDR +2,6 dB): serbest taraklar
büyüklük modelinin hatasını emiyor. YASAKLI Y-62. Yerine aşağıdaki yöntem; ızgara (§2) buna göre. Duman ve dev ölçümü bu
revizyondan sonra.

Girdi: kayıt — ham kayıt YA DA (a) uyarlamalı süzgeç/Wiener ya da (b) hazır AEC çıktısı (aynı arayüz, `FloatArray`); çalınan
referans dosyası; referans ↔ kayıt hizası (parçalı: kayıt başı/sonu, referans başı, hız; üründe `ReferansHizalama`, ölçümde
§3); referansın notadaki yeri (eser saniyesi = referans saniyesi − baş boşluğu); eser ve koristin partisi.

1. Doğrusal kalan: STFT (~90 ms Hann, %75 örtüşme, 8 kHz'e kadar) her kutuda çok gecikmeli (−2…+12 kare) karmaşık aktarım
   işlevi, kaydın TAMAMI üzerinden toplu en küçük kareler (çevrimdışı; K-076 nedensel olmayan yöntemlere izin verir):
   `Ŷ = Σ_τ A(k,τ)·P(k,t−τ)`, `E = X − Ŷ`. Korist referansla ilintisiz (ayrı perde izi, faz), aynı partiyi söylese de
   kestirim sapmaz. Girdi (a)/(b) çıktısıysa bu adım yalnız kalan doğrusal payı alır.
2. Doğrusal olmayan kalıntı (doyma, kodek, uzun yankı): kalıntı gücü `ρ(k)·|Ŷ|²`; ρ, ±2 yarım ses bantta "güçlü sızıntı"
   hücrelerinde (|Ŷ|² > 30 × kutunun gürültü tabanı) `|E|²/|Ŷ|²` oranının q niceliği (korist hücrelerin yalnız bir kısmında:
   öbür partiler, piyano, vibrato farkı; düşük nicelik koristi dışarıda bırakır).
3. Çıkış: `E · sqrt(max(0,1; 1 − β·ρ|Ŷ|²/|E|²))`, ISTFT.
4. **Nota başına kalıntı oranı (K-076 §4):** notanın kayıt penceresinde, motorun temizlenmiş sesten ÖLÇTÜĞÜ perdenin ilk 6
   harmoniğinin yarım ses kutularında korist = max(Σ|E|² − Σβρ|Ŷ|² − Σ gürültü tabanı, 0), kalıntı = Σβρ|Ŷ|²; oran (dB) <
   eşik → nota `DEGERLENDIRILEMEDI` (`GriNeden.ESLIK`), asla yeşil. Nota bilgisi: pencere hiza + yazılı nota / motorun
   eşlemesinden, perde ölçülen perde (referansta koristin kendi partisi varken susan koristin ölçülen perdesi hocanınkidir:
   orada kalıntı büyük, korist ≈ 0; yanlış söyleyen koristin perdesi başka kutularda: oran yüksek).

Motor entegrasyonu (`SembolikKontrolMotoru.Ayar.kalinti`, varsayılan **null = KAPALI**; bayraksız davranış bit bit aynı):
çalınan referans ve hiza varsa kayıt temizlenir → çıkarım temizlenmiş sesten → ölçülen her nota (ve FAZLA_NOTA adayı bölüt)
oran eşiğinin altındaysa gri; eksik nota kararı için gri komşu "sesli" sayılmaz. Bayrak açıkken kayıt düzeyi K-051 eşlik
kapısı (eşlik puanı ≥ 0,08) yerine K-076 kuralı: kalıntı nedeniyle gri nota oranı > %10 → "eşlik nedeniyle güvenilir değil"
(mevcut davranış: notalar gri, hata yok).

**Revizyon 2 (05.12.2026, ρ kestirimi; dev ölçümünden ÖNCE, yalnız birim test ve duman ile denenir).** Sorun: korist
söylerken güçlü sızıntı hücrelerinin bir kısmına korist enerjisi girer, |E|²/|Ŷ|² niceliği şişer (susarken ~−25 dB, söylerken
~−9 dB); hocayla aynı perdedeki doğru notalar griye düşer (kırmızı test: AUC 0,90, eşik üstü doğru 8–11/16). YASAKLI'da
ρ / kalıntı oranı kestirimi için kayıt yok (Y-62 NMF modelidir; Y-36 puanlama kuralıdır). Denenecekler, sırayla; ilk
tutan kalır, tutmayan geri alınır ve Y-63'ten itibaren yazılır:

- **R2-A (nota bilgili dışlama):** ρ histogramına koristin YAZILI partisinin (hiza ile kayıt zamanına taşınmış) harmonik
  bantları girmez: her yazılı notanın penceresinde (−0,1 sn / +0,3 sn: zamanlama payı + koristin yankı kuyruğu), f ≤ fmax
  bütün harmoniklerin ±1 yarım ses kutuları. ρ öbür partilerin / piyanonun sızıntı hücrelerinden (aynı hoparlör + oda
  zinciri: doğrusal olmayan kalıntı oranı kaynağa değil zincire bağlı varsayımı). Bantta < 20 hücre kalırsa en yakın kutu.
  Notaya eşlenemeyen hizada (ürün: `ReferansNotaEslemesi` null) dışlama yok (eski kestirim). Bu kural susarken de aynıdır
  (koristin söyleyip söylemediği bilinmez): susan korist testinde (`susarkenKalanSizinti…`) eşik üstü 0 korunmalı.
- **R2-B (A tutmazsa):** ρ yalnız koristin yazılı notası OLMAYAN karelerden (nota pencereleri dışı: sus, giriş öncesi)
  öğrenilir ve dondurulur; yetersizse A.
- **R2-C (B de tutmazsa):** kare kümesi başına (1 sn) korist enerjisi kestirimi düşük olan kümelerden ρ.

Ölçüt değişmez (§4 birim test: 0 dB'de AUC ≥ 0,98, doğru notaların ≥ %75'i eşik üstü; yanlış notalar hep eşik üstü; susan
koristte eşik üstü 0; SDR ≥ +5 dB). Sonuç §6.R2'de.

Ayrıca (K-076 birleşik dal): ürün yolunda hiza kâhinden değil `ReferansHizalama`'dan (ham kayıt; yer de aynı hizayı
kullanır); kâhin yalnız ölçümde `KONTROL_KALINTI_KAHIN=1`. Kalıntı açıkken yer referans hizasından, koristin söyleyip
söylemediğinden bağımsız (susar kayıtlar puanlama yoluna girer, notalar SESSIZ/ESLIK gri; M-RU.2 ölçülebilir).

## 2. Parametre ızgarası (yalnız dev'de seçilir)

| Parametre | Değerler |
|---|---|
| Girdi | ham kayıt; (a) çıktısı; (b) çıktısı (hazır oldukça; yoksa yalnız ham) |
| Oran eşiği `oranEsikDb` | 3, **5**, 7, 9 dB (tek koşuda hepsi; temizleme ortak) |
| ρ niceliği `quantil` | **0,25**, 0,3, 0,4 |
| Kalıntı çarpanı `β` | **1**, 2 |
| Aktarım gecikmesi `gecikmeSonra` | **12**, 20 kare |

Kalın: başlangıç (birim testlerde kullanılan) değerleri; seçim değildir.

## 3. Hiza varsayımı

Hizalama ayrı ajanda (`ReferansHizalama`). Bu ekin ölçümünde hiza `dogruluk.json` `refustu.referans_yeri.parcalar`dan
(bilinen) verilir: sonuç (c)'nin hizalama hatasız ÜST SINIRIdır; ürün sayısı hizalamayla birlikte ayrıca ölçülür. Yer
(M-RU.1) motorun kendi yer bulmasıdır (hiza motorun yer kararına girmez).

## 4. Seçim kuralı ve ölçütler (ana ön-kayıt §2'den, değişmez)

1. Zorunlu: M-RU.2 (korist susarken puanlanan ≤ %1, yeşil = 0) VE M-RU.4 (yakalama ≥ %98; ayrıca referansta koristin
   partisi varken ≥ %98).
2. Zorunluları geçen ayarlar arasında en düşük M-RU.3 (haksız ≤ %5), eşitlikte en düşük M-RU.5 (gri ≤ %10), sonra en ucuz.
3. Hiçbiri zorunluları geçmezse: gerekçeli ENGEL, `YASAKLI-YONTEMLER` Y-62'den itibaren; değ. yok'u yükselterek gelen
   iyileşme sayılmaz (M-RU.5 ve M-RU.6 her satırda raporlanır).
4. Ayrıca: M-RU.7 (eşliksiz ve kulaklıklı alt küme gerilemez; bayrak yalnız çalınan referans + hiza varken etkin),
   M-RU.8 süre (3 dk kayıt, JVM; S25+ ayrıca).
5. (a)/(b) çıktısıyla birleşim ölçülürse aynı kural; ham girdiyle kıyas aynı tabloda.

Birim testler (sentetik, telifsiz; `KalintiTemizleyiciTest`): korist susarken (referansta kendi partisi var/yok) eşik üstü
nota 0; aynı parti referanstayken doğru + yanlış söyleyen koristin notaları ile susan koristin kalıntısı arasında AUC ≥ 0,98 ve
yanlış söylenen notaların hepsi eşik üstü, 0 dB düzeyde doğru notaların ≥ %75'i eşik üstü; temizleme korist SDR'sini
≥ 5 dB artırır; ön temizlenmiş girdi aynı arayüzden. Bayrak kapalıyken motor sonucu bit bit aynı; açıkken susan koriste
puanlanan 0, yanlış notalar yakalanır (`KalintiMotorTest`).

## 5. Koşu

Duman (yalnız yol doğrulaması, seçim değil): `KONTROL_REFUSTU=1 KONTROL_REFUSTU_KUME=duman KONTROL_REFUSTU_KALINTI=1`.
Dev (kuyruktan; ızgaranın her (q, β, gecikme) noktası bir iş, eşikler aynı işte):
`python3 scripts/olcum_kuyrugu.py ekle ...` (komut DEVIR/rapor'da).

## 6. Sonuçlar (05.12.2026; birim test + duman, seçim DEĞİL)

Birim testler (sentetik, 16 kHz, nicelik 0,25, eşik 5 dB):
- Korist susarken (referansta kendi partisi var / yok): eşik üstü nota 0/16 ve 0/16 (en büyük oran −4,7 / −60 dB). ✓
- Aynı parti referanstayken yanlış söylenen notaların hepsi eşik üstü (+13…+25 dB); susan koristin bütün notaları eşik altı. ✓
- **Ayırt edicilik ölçütü TUTMADI:** 0 dB düzeyde AUC 0,90 (hedef ≥ 0,98); doğru notaların 8–11/16'sı eşik üstü (hedef
  ≥ %75). Hocanın kalıntısıyla aynı perdedeki doğru notaların bir kısmı gri kalıyor (ρ kestirimi korist söylerken şişiyor:
  susarken ~−25 dB, söylerken ~−9 dB). M-RU.2 yönü güvenli, M-RU.5 (gri) riski. Nicelik 0,3'te motor testinde 0 dB'de
  notaların tamamı gri (16/16) → 0,25 bırakıldı. Test (`ayniPartiReferanstayken_dogruVeYanlisKoristKalintidanAyrilir`)
  gevşetilmedi, KIRMIZI.
- SDR (0 dB): +6,7 / +7,4 / +13,3 dB (aynı parti doğru / aynı parti yanlış / parti yok). 3 dk 22,05 kHz: +18,6 dB. ✓
- Motor (bayrak açık): susan koristte puanlanan 0 (yer bulunamadı), aynı parti + yanlış korist (0 dB): gri 0/16, 4 hatanın 4'ü
  yakalandı, haksız 0; bayraksız eski yol aynı kayıtta "güvenilir değil", hata 0. Bayrak kapalıyken sonuç bit bit aynı. ✓
- Hız (M-RU.8 girdisi): 183 sn kayıt, temizleme 6,05 sn (JVM, tek iş parçacığı).

Duman (`duman`, 10 örnek, hiza bilinen, nicelik 0,25, β 1, gecikme 12; yalnız yol doğrulaması): ANA (6 kayıt) eşik 3 / 5 / 7 dB:
yer %100 / %100 / %100 (bayraksız %50); yakalama %62,5 (değ. yok %37,5) / %62,5 / %12,5 (bayraksız %0, değ. yok %100);
haksız %0 (değ. yok %29 / %38 / %60); gri %29,8 / %37,5 / %62,5 (bayraksız %100); güvenilmez %16,7 / %33,3 / %50 (bayraksız
%100). Susar 2 kayıt: puanlanan 0, yeşil 0 (ikisi de yer bulunamadı). Kulaklık ve eşliksiz gerilemedi (eşik 3: aynı). Duman n
küçük; seçim dev ızgarasında.

### 6.R2 Revizyon 2 sonuçları (05.12.2026; birim test + duman, seçim DEĞİL; dal `v5-refustu-birlesik`)

**R2-A tuttu; B ve C denenmedi.** Birim testler (aynı sentez, nicelik 0,25, eşik 5 dB, ölçüt değişmedi):
- `ayniPartiReferanstayken_dogruVeYanlisKoristKalintidanAyrilir` YEŞİL: 0 dB AUC 0,90 → **1,00**; eşik üstü doğru
  8–11/16 → **16/16** (en küçük +5,9 dB); −6 dB AUC 1,00, 13/16 (ölçüt yalnız 0 dB'de); yanlış notalar +18,6…+30,4 dB.
- Susan korist (parti var / yok): eşik üstü 0/16 ve 0/16 (en büyük −7,6 / −7,9 dB; önce −4,7 / −60). SDR +7,0 / +7,6 / +13,1.
- Motor, ürün hizası (kâhin yok, `ReferansHizalama`): susar (parti var/yok) yer bulundu, 16 nota, puanlanan 0 (SESSIZ 16 /
  ESLIK 16); aynı parti + yanlış korist: 4 hatanın 4'ü yakalandı, gri 0/16, haksız 0.

Susar yolu (duman ilk koşusu, eşik 3): yer 2/2 bulundu ama puanlanan %12 (yeşil 0): oktav ötesi sapan kalıntı ölçümü
komşuyu "sesli" yaptı → EKSIK_NOTA kırmızı; tek kısa kalıntı bölütü bölgeyi 1 notaya kırptı. Düzeltme (yalnız kalıntı yolu):
eksik kararında oktav ötesi sapan komşu sesli sayılmaz; kenar kırpma çapası kalıntı baskın olmayan, ≥ 0,15 sn bölüt.
Sonra susar puanlanan %0 (eşik 3 ve 5), bayrak öncesi de %0.

Duman (10 örnek, ürün hizası, q 0,25, β 1, gecikme 12; parantez değ. yok):

| Satır | Yer | Susar puanlanan (yeşil) | Haksız | Yakalama | Gri | Güvenilmez |
|---|---|---|---|---|---|---|
| ANA bayraksız (6) | %83,3 (%0) | — | — (%100) | %0 (%100) | %100 | %100 |
| ANA R2-A e3 | %83,3 (%0) | — | %1,9 (%45,8) | %62,5 (%37,5) | %45,2 | %16,7 |
| ANA R2-A e5 | %83,3 (%0) | — | %0 (%54,2) | %50,0 (%50,0) | %53,8 | %33,3 |
| ANA ρ eski (d0) e3 | %83,3 (%0) | — | %1,7 (%39,6) | %62,5 (%37,5) | %39,4 | %0 |
| ANA ρ eski (d0) e5 | %83,3 (%0) | — | %0 (%66,7) | %12,5 (%87,5) | %68,3 | %50,0 |
| ANA R2-A e3 kâhin hiza | %83,3 (%0) | — | %2,0 (%46,9) | %62,5 (%37,5) | %46,2 | %16,7 |
| susar (2) R2-A e3 / e5 | yer 2/2 | %0 (0) (%50) / %0 (0) (%50) | — | — | — | %50 / %50 |
| kulaklık (1) R2-A e3 | %100 | — | %0 (%10) | %50 (%0) | %8,3 | %0 |
| eşliksiz (1) R2-A e3 | %0 | — | %20 (%0) | %0 (%100) | %16,7 | %0 |

Eşliksiz bayraksızla aynı. Kulaklıkta yakalama ve haksız aynı, gri %0 → %8,3 (12 notadan 1'i kalıntı gri; kâhin hizada %0): M-RU.7 riski, dev'de izlenir. Duman n küçük ve karışık
(e3'te R2-A gri %39,4 → %45,2, e5'te %68,3 → %53,8 ve yakalama %12,5 → %50); seçim dev ızgarasında (§2 + `koristDisla`).


## 7. Tur 3 (06.12.2026; dal `v5-refustu-tur3`, taban c5949b0). Her yöntem ölçümden ÖNCE buraya yazılır

Ölçüt değişmez (ana ön-kayıt §2, bu ek §4). Duman yalnız yol doğrulaması; seçim dev'de (kuyruk). Duman bu turda iki küme:
`duman` (40 örnek, `--duman 40`; ilk on örnek mevcut dumanla aynı tohum) ve `kul` (20 kulaklık, tohum 8123; kulaklık alt
kümesi dumanda 4 örnekle küçük). İkisi de `/tmp` altında üretilir, commit edilmez; dev/test değil.

### 7.1 Hedef 1 — M-RU.7 kulaklık gerilemesi: sızıntı sınaması (tur 3-A)

Teşhis (duman, `KalintiTeshisTest`): kulaklık gerilemesi `ReferansHizalama`'nın kulaklık kaydında koristin kendi partisini
(hocanın aynı partiyi söylediği `tek_parti_piyano`) referans sanmasından (24 kulaklığın 2'sinde `icerir`, 9–13 sn parça):
doğrusal kestirim koristi "sızıntı" diye açıklar, kalıntı grisi %4 / %36. Bayraksız yolda aynı hiza yalnız yer için
kullanılır, temizleme yok. Ölçü: hiza parçalarında, koristin yazılı partisinin R2-A dışlama hücreleri DIŞINDA ve kutu başına
referans gücünün üst %20'sindeki hücrelerde ERLE = 10·log10(Σ|X|² / Σ|X − Ŷ|²) (`disErleGucluDb`). Dumanda kulaklık
(yanlış hiza) +0,2 / −1,2 dB; referans üstü 24 kayıtta en küçük +0,9 dB (korist +8,7 dB), susar ≥ +16 dB.

Kural (ölçümden önce, eşik dumandan): `disErleGucluDb < 0,5 dB` VE çalınan referans gücünün dışlama dışı payı ≥ %5 →
"sızıntı yok": kayıt bayraksız yoldan değerlendirilir (ham sesten çıkarım, kalıntı grisi yok, K-051 eşlik kapısı; yer aynı
hizadan) — bayraksız yolla bit bit aynı. Pay < %5 (referansta yalnız koristin partisi) ya da ölçü yoksa sınama yapılmaz
(kalıntı yolu, M-RU.2 yönü güvenli). `KalintiTemizleyici.Ayar.sizintiSinamaDb` (null kapalı). Başarı: kulaklık satırı
bayraksızla aynı (M-RU.7), ANA ve susar satırları gerilemez. Tutmazsa geri alınır, Y-63.

### 7.2 Hedef 2 ve 3 — susar puanlanan ve kalıntı grisi: düzey dilimli ρ (tur 3-B)

Teşhis (duman, 20 susar örneği `sus` + 40 `duman`; `KalintiTeshisTest`): susarda puanlanan notalar eşikten bağımsız
(dev e3 → e9: bayrak öncesi %5,0 → %4,4; `yalniz_piyano` %15,9 → %17,5). Susar kaydında |E|²/|Ŷ|² oranı sızıntı düzeyiyle
düşüyor: düzey (|Ŷ|²/taban) her 5 dB arttıkça oranın çeyreği ve ortancası ~4 dB azalıyor (kalan güç ≈ |Ŷ|^0,2; doğrusal
olmayan kalıntı hücrenin kendi düzeyiyle orantılı DEĞİL). Tek ρ(k) (bütün düzeylerin 0,25 niceliği, sayıca düşük düzeyli
hücreler baskın) düşük düzeyli hücrelerde kalıntıyı 5–13 dB eksik, yüksek düzeyli hücrelerde 10 dB'ye kadar fazla kestiriyor.
Sonuç: (i) susar kaydında öbür partilerin / piyanonun orta düzeyli hücrelerindeki kalıntı "korist" sayılıyor (oran +3…+15 dB;
PERDE/OKTAV kırmızı, bunların komşusunda EKSIK_NOTA; ton kestirimi bu çöpten ±2–35 yarım ses); (ii) hocanın koristle aynı
perdeyi söylediği güçlü hücrelerde kalıntı fazla kestirilip doğru korist notası gri (dev `tek_parti_piyano` gri %43,7).

Yöntem (ölçümden önce): ρ(k, d) düzey dilimli. Düzey d = 10·log10(|Ŷ|²/taban) 15 dB'den 5 dB adımla 8 dilim (son dilim
açık); her (kutu ± `bantYariYs`, dilim) için R2-A dışlamasıyla aynı güçlü hücrelerde |E|²/|Ŷ|² oranının `duzeyQuantil`
niceliği; dilimde < `enAzHucre` hücre varsa en yakın dolu dilim, kutuda hiç yoksa en yakın kutu (önceki kural). Güçlü eşik
altındaki hücreler ilk dilimin ρ'sunu alır. Kalıntı `β·ρ(k, d(k,t))·|Ŷ|²` hem çıkış kazancında hem nota oranında. Nicelik
dilim içi dağılımın üst tarafından seçilir (dilim içinde korist kirlenmesi R2-A ile dışlanır; susar güvenliği oranın
ortalamaya göre kestirilmesini ister): ızgara `duzeyQuantil` ∈ {0,5; **0,75**; 0,9} (dumanda 0,75), eşik 3/5 dB.
`KalintiTemizleyici.Ayar.duzeyDilimli` (false → eski tek ρ, bit bit aynı). Başarı (dev): susar puanlanan ≤ %1, bayrak öncesi
yeşil 0; ANA gri ve haksız gerilemez, yakalama gerilemez (M-RU.4). Tutmazsa geri alınır, Y-63/64.

Sonuç (duman; seçim değil): TUTMADI, geri alındı (YASAKLI Y-63). e3, R2-A + §7.1 tabanına göre: ANA gri %17,9 → %23,1 /
%44,5 / %71,9 (q 0,5 / 0,75 / 0,9), yer %91,7 → %83,3 / %70,8 / %70,8, yakalama %87,8 → %75,5 / %59,2 / %38,8; susar (20)
bayrak öncesi puanlanan %3,2 (5 yeşil) → %8,8 (9) / %1,6 (0) / %0,3 (1). Tek ρ'nun yüksek düzeyde fazla kestirimi susarı
koruyan paymış; dilim içi yüksek nicelik koristi de griye atıyor.

### 7.3 Hedef 2 — susar: ton tavanı (tur 3-C)

Teşhis (aynı duman): susarda puanlanan notaların yeşilleri çoğunlukla kalıntı çöpünden kestirilen saçma genel tondan
(dumanda +1,96 / −4,6 / ±7 / −16 / +19 / +35 yarım ses): ton düzeltmesinden sonra rastgele perdeli kalıntı notası yazılı
perdeye "oturuyor". Referans üstü kayıtta korist çalan referansla birlikte söyler; genel ton ≈ 0 olmalı (külliyatta ton
kayması hep 0; gerçek kayıtta referansın kendi akordu ± birkaç on cent).

Yöntem (ölçümden önce; yalnız kalıntı yolu, `KalintiTemizleyici.Ayar.tonTavanCent`, null kapalı): kalıntı temizlenmiş
kayıtta kestirilen genel ton (bir-dışarıda kestirimden önce, bütün nota zamanlarında) |ton| > 100 cent ise ton geçersiz:
ton düzeltmesi yapılmaz (mutlak; raporda ton yok). (ii) `tonTavanBayrak`: aynı durumda kayıt düzeyi "eşlik nedeniyle
güvenilir değil" (kalıntı çöpü ölçülmüş). Dumanda (i) tek başına ve (i)+(ii) ayrı satır. Başarı: susar bayrak öncesi yeşil
0'a iner, puanlanan (ii ile) ≤ %1; ANA yakalama/haksız/gri gerilemez, güvenilmez artışı raporlanır. Tutmazsa geri, Y-64.

Sonuç (duman; seçim değil): TUTTU, kalır (varsayılan açık: tavan 100 c, bayrak açık). ANA satırları (40'lık duman, e3/e5)
bit bit aynı (dumanda ANA'da ton geçersiz olmadı). Susar, e3: `duman` bayrak öncesi %6,9 (3 yeşil) → %6,3 (1); `sus` (20)
bayrak öncesi %3,2 (5) → %2,8 (2), bayrak sonrası puanlanan %0,6 (1 yeşil) → (ii) ile %0,1 (1 yeşil), değ. yok %40 → %70.
e5: `sus` bayrak sonrası %0,0 (0), bayrak öncesi %1,8 (1). Kalan yeşil: `yalniz_piyano` susarında piyanonun koristin yazılı
perdesindeki kısa (0,22 sn) kalıntı notası, ton ≈ 0, oran +4,6 dB (eşik 3 üstü, 5 altı). Kulaklık/eşliksiz aynı.

### 7.4 Hedef 4 — yer: duraklatmada süreklilik önceliği (tur 3-D)

Teşhis (eski 10'luk duman `rd-004`, `yalniz_piyano`, eserde 5–8. ölçüler tekrarlı, bir duraklatma): `ReferansHizalama`
ilk parçayı (kayıt 16,1–24,7 sn) tekrarın ÖBÜR geçişine oturtuyor (referans 18,25 yerine 9,6 sn; fark tekrar boyu 8,6 sn) ve
yalnız 2,75 sn'sini buluyor; duraklatmadan sonraki parça doğru (referans 12,32 = ilk parçanın gerçek sonu). Sentetik
referansta tekrar bit bit aynı olduğundan iki aday kaba ve ince ilintide eşit; zincir rastgele seçiyor. Motor yeri 7–18
(gerçek 2–19).

Yöntem (ölçümden önce): kaba zincirde (`zincir`) uyumsuz geçiş normalde `atlamaCezasi`; geçiş "duraklatma sürekliliği"ne
uyuyorsa (referans arada durmuş: d_yeni ∈ [d_eski − Δmerkez − tol, d_eski + tol], d = referans − kayıt) ceza
`atlamaCezasi × 0,25`; bu tür geçiş için geriye bakış 8 yerine 20 pencere. Geri sarma (d, Δmerkez'den çok azalır) ve ileri
atlama değişmez. `ReferansHizalama.Ayar.sureklilikKat` (null kapalı, bayraksız yol bit bit aynı); yalnız kalıntı yolu açar
(`KalintiTemizleyici.Ayar.hizaSureklilik`); sızıntı sınaması "yok" derse (§7.1) yer varsayılan hizadan yeniden kurulur
(bayraksızla bit bit aynı kalsın). Başarı (dev): ANA yer ve duraklatmalı satırda yer artar, öbür satırlar gerilemez.

Sonuç (duman; seçim değil): TUTMADI, geri alındı (YASAKLI Y-64). `rd-004` yer 7–18 → 10–17; 40'lık duman ANA aynı;
eski 10'luk duman ANA gri %45,2 → %47,1; kulaklıkta yer/haksız değişti (bayraksız eşdeğerliği bozuldu). Kaba aday dökümü
(`KalintiTeshisTest`, `ReferansHizalama.Teshis`): `rd-004`'ün ilk parçasında doğru gecikme (−12,40 sn) kaba adaylarda HİÇ
yok (pencere z'leri 6–10, adaylar 19,78 / −14,38 / −9,28 / −3,78 …); sorun eşit adaylar arasında seçim değil, aday üretimi.
Süreklilik d'nin azalmasını ucuzlattığından zincir sahte adaylar üzerinden atlıyor.

### 7.5 (a) FDAF ön aşaması — denenmedi

origin/v5-sizinti-a SizintiGiderici'nin tek başına dev sonucu (ANA gri %89,1, yakalama %10,4, kulaklık gri %54)
(c)'nin önüne konacak kadar temiz çıktı vermiyor. Tur 3 teşhisine göre ANA grisinin kaynağı da sızıntı değil:
güvenilmez bayraklı düşük düzeyli tek_parti_piyano kayıtları (%6,5), motor içi gri (%3,6) ve geri sarmadaki
"son geçiş kazanır" yüzünden çıktıda yer almayan notalar (%7,8). Bu yüzden ölçüm yapılmadı; ölçüm olmadığı için YASAKLI'ya da yazılmadı.
Sıradaki aday: geri sarmada geçişlerin birleştirilmesi (gri ve yer, rd-012).

### 7.6 Tur 3 dev sonucu (kuyruk #89, 39d743f, 06.12.2026; dev 200, e3; seçim kuralı §4)

| Satır (e3) | R2-A (c5949b0) | Tur 3 (39d743f) | Bayraksız taban |
|---|---|---|---|
| ANA yer / yakalama / haksız | %88,6 / %74,9 (%24,0) / %1,5 | aynı | %85,0 / %0 / — |
| ANA gri / güvenilmez | %25,1 / %20,0 | %26,0 / %20,7 | %100 / %100 |
| susar puanlanan (yeşil), değ. yok | %1,9 (0), %55 | **%0,0 (0)**, %90 | %0 (0), %100 |
| susar bayrak öncesi | %5,0 (2 yeşil) | %4,4 (2 yeşil) | — |
| kulaklık yakalama / gri / güvenilmez | %69,2 / %27,7 / %5,0 | %76,9 / %25,6 / %5,0 | %76,9 / %25,6 / %0,0 |
| eşliksiz | aynı | aynı | aynı |

Kayıt kayıt fark (susar dışı 3 kayıt): rd-0142 (kulaklık) tabana döndü (§7.1 amaçlandığı gibi); rd-0032 (kulaklık,
`yanlis_yer`) yalnız `guvenilmez` true oldu (tabanda false); rd-0136 (referans üstü, `tek_parti_piyano`, +11,8 dB) R2-A'da
temizleniyordu (gri 7, doğru yeşil 30), tur 3'te sınama "sızıntı yok" dedi ve bayraksız yola düştü (gri 32).
Değerlendirme: §7.3 dev'de M-RU.2'yi karşıladı (susar puanlanan ≤ %1, yeşil 0; değ. yok susarda istenen yön, R-3).
§7.1'in başarı ölçütü dev'de KARŞILANMADI: kulaklık satırı bayraksızla aynı değil (rd-0032) ve ANA geriledi (rd-0136).
Hangi değişikliğin hangi farkı getirdiği ayrık koşularla ölçülüyor (kuyruk #92 yalnız ton tavanı, #93 yalnız sınama);
karar onlardan sonra. Zorunlu M-RU.4 (yakalama ≥ %98) hâlâ çok uzakta: genel seçim yok, K-076 ENGEL sürer.

**Ayrım (kuyruk #92 yalnız ton tavanı, #93 yalnız sınama; e3; R2-A'ya göre susar dışı kayıt farkları):**

| Koşu | ANA | kulaklık yakalama / güvenilmez | susar puanlanan (yeşil) | değişen kayıt |
|---|---|---|---|---|
| yalnız ton tavanı (§7.3) | R2-A ile bit bit aynı | %69,2 / %10,0 | **%0,0 (0)**, bayrak öncesi %4,4 (2) | rd-0032 güvenilmez olur |
| yalnız sınama (§7.1) | gri %26,0, güvenilmez %20,7 (rd-0136) | **%76,9 / %0,0 (tabanla aynı)** | %1,9 (0) | rd-0136 temizlenmez; rd-0142 tabana döner |
| ikisi (tur 3) | gri %26,0, güvenilmez %20,7 | %76,9 / %5,0 | %0,0 (0) | rd-0032, rd-0136, rd-0142 |

Karar (ön-kayıt ölçütleriyle): §7.1 TUTMADI (ANA geriledi) → YASAKLI Y-65, seçilmez. §7.3 M-RU.2'yi dev'de karşıladı ve ANA'yı
değiştirmedi, ama kendi başarı ölçütünün "bayrak öncesi yeşil 0" kısmı tutmadı (2) ve kulaklıkta 1 kayıt yeni "güvenilmez"
(M-RU.7 gerilemesi; yön muhafazakâr, kırmızı yok). Bu yüzden §7.3 de SEÇİLMEDİ; aday olarak dalda kalır. K-076 için genel seçim
zaten yok (M-RU.4 zorunlusu %74,9, hedef %98). Tur 4 adayları: (1) rd-0032 kulaklık kaydında ton tavanının neden tetiklendiği
(yanlış hiza üstünde kalıntı yolu), (2) rd-0136'da sınamanın yanlış "yok"u, (3) geri sarmada geçiş birleştirme (gri ve yer).

## 8. Tur 4 (06.12.2026; dal `v5-refustu-tur4`, taban e77d913). Her yöntem ölçümden ÖNCE buraya yazılır

Ölçüt değişmez (ana ön-kayıt §2, bu ek §4). Duman yalnız yol doğrulaması; seçim dev'de (kuyruk). Teşhis yalnız tek kayıt
koşularıyla (dev'den yalnız rd-0032, rd-0136, rd-0142; duman 10) yapıldı; dev 200 koşusu yok.

### 8.0 Varsayılanlar

Tur 3 ayrımında seçilmeyen iki ayar varsayılan KAPALI: `sizintiSinamaDb` (§7.1, Y-65) ve `tonTavanCent` (§7.3) null. Bayraksız
ve R2-A davranışı değişmez; ikisi env ile açılır (`KONTROL_KALINTI_SINAMA=0.5`, `KONTROL_KALINTI_TON=100`). Varsayılana bağlı
iki birim test bayrağı açıkça verir, beklentileri aynı (commit 8af0498).

### 8.1 (i) Sızıntı sınamasına eşlik koşulu (tur 4-A)

Teşhis (rd-0136: `tek_parti_piyano`, telefon hoparlörü 323 Hz / doyma 2,21, opus 32/31 kbps, korist sızıntıdan +11,8 dB):
- Ürün hizası doğru (kâhinle aynı: kayıt 4,875 sn ↔ referans 0, hız 1,0004705). Kâhin hizayla da `disErleGucluDb` 0,5 dB.
- ERLE düşüklüğü bantta ve zamanda yaygın: kutu bandı ortancaları 0,2–0,4 dB, 5 sn bloklar 0,0–2,1 dB; koristin yazılı
  partisinin hiç çalmadığı 8,2 sn'lik karelerde bile 0,3 dB.
- Kodek ve doyma neden değil: kayıt dışı deney (rd-0136 referansı aynı hoparlör modelinden, bağımsız bir müzik sinyaliyle
  karışım; opus 32k / aac 128k / kodeksiz) ERLE'yi değiştirmiyor; korist +11,8 dB'de toplam ERLE 0,3–0,4 dB iken sızıntının
  baskın olduğu hücrelerde 8–10 dB. ERLE bir oran olarak korist / sızıntı düzeyine bağlı (≈ 10·log10(1 + L/K)); yüksek korist
  düzeyinde aynı hücrelere korist taşması (ve hoca ile koristin aynı perdedeki hücrelerinde aktarım kestiriminin korist ile
  bozulması) sınamayı kulaklıktan ayırt edilemez kılıyor. Eşiği oynatmak çözmez (kulaklık 0,6 dB'ye çıkıyor: rd-0032 kısa yanlış
  hizada aşırı uyum).
- Ayırıcı: ham kaydın K-051 eşlik puanı (bayraksız yolun KENDİ algısı). rd-0136 0,215 (≥ 0,08: bayraksız yolda kayıt
  "güvenilir değil", dev'de gri 7 → 32); kulaklık rd-0032 / rd-0142 / duman rd-005: 0,013 / 0,004 / 0,015; dumanın
  referans üstü ve susar kayıtları 0,48–0,97.

Kural (eşik yeni değil: ürünün K-051 eşiği `eslikEsik` 0,08): §7.1 sınaması "sızıntı yok" dese de ham kayıtta eşlik puanı
≥ `eslikEsik` ise sızıntı VAR sayılır, kalıntı yolu sürer. Gerekçe tutarlılık: bayraksız yola gönderilen kaydı o yolun kendi
algısı "eşlikli" sayıyorsa "sızıntı yok" kararı kendi içinde çelişkilidir. `KalintiTemizleyici.Ayar.sinamaEslikKosulu`
(false kapalı), env `KONTROL_KALINTI_SINAMA=0.5 KONTROL_KALINTI_SINAMA_ESLIK=1`. Y-65'ten farkı: ERLE eşiği aynı, karar
ikinci ve bağımsız bir kanıta bağlandı. Önce denenip bırakılan: çapraz doğrulanmış açıklama oranı (Y-66, birim testte yüksek
korist düzeyinde yanlış "yok").

Başarı (dev, e3; hepsi birlikte): kulaklık satırı bayraksız tabanla aynı (yakalama %76,9, gri %25,6, güvenilmez %0,0; M-RU.7);
ANA R2-A'ya göre hiçbir sütunda gerilemez (yer %88,6, yakalama %74,9, haksız %1,5, gri %25,1, güvenilmez %20,0); susar R2-A'dan
kötü değil (puanlanan %1,9, yeşil 0). Tutmazsa geri, Y-67.

### 8.2 (ii) Ton tavanı yalnız sızıntı kanıtlıyken (tur 4-B)

Teşhis (rd-0032: kulaklık, `diger_partiler_piyano`, referansta koristin partisi yok): ürün hizası yanlış (tek GCC parçası kayıt
20,11–24,82 sn → referans 24,37; gerçek 12,44, 11,9 sn kayık; artı kroma yedek parça), yer ölçü 2–9 (gerçek 4–15). Kalıntı grisi
0. Temizlenmiş seste tavan öncesi genel ton −113 c, sabit (eğim 0), 11 notadan: yanlış yere oturmuş KORİSTİN kendi notaları
(yarım ses kayık), kalıntı çöpü değil. Tavan (100 c) bunu "kalıntı çöpü" sayıp kaydı güvenilmez yapıyor (M-RU.7 gerilemesi).
Sızıntı ölçüsü: çapraz doğrulanmış açıklama oranı R (`Sonuc.cvAciklamaR`; aktarım 1 sn'lik tek/çift blokların öbüründen,
dışlama dışı hücrelerde R = (Σ|X|² − Σ|X − Ŷcv|²)/Σ|Ŷcv|²; sızıntısız kayıtta beklenen −1, doğrusal sızıntı kestirim
gürültüsünü aştıkça > 0). rd-0032 −1,01, rd-0142 −1,00, duman kulaklık rd-005 −1,00; duman susar 0,99 / 0,98; referans üstü
−0,27…0,97 (rd-0136 −0,16).

Kural (ölçümden önce): §7.3 tavanı yalnız R ≥ −0,8 iken (ölçü yoksa eskisi gibi) uygulanır. −0,8 teşhisten değil modelden:
sızıntısız kayıtta R = −1; −0,8 doğrusal sızıntı gücünün kestirim gürültüsünün ~%11'i olduğu noktadır. Yön muhafazakâr: R
yüksek korist düzeyinde −1'e yaklaşabilir (Y-66), o zaman tavan kalkar ve ton koristin baskın sesinden kestirilir.
`tonTavanSizintiR` (null kapalı), env `KONTROL_KALINTI_TON=100 KONTROL_KALINTI_TON_BAYRAK=1 KONTROL_KALINTI_TON_SIZINTI=-0.8`.

Başarı (dev, e3): §7.3'ün ölçütü AYNEN (susar bayrak öncesi yeşil 0; bayrak sonrası puanlanan ≤ %1, yeşil 0; ANA yakalama /
haksız / gri gerilemez) VE kulaklık satırı R2-A'dan kötü değil (güvenilmez ≤ %5, rd-0032 güvenilmez olmaz). Bayrak öncesi yeşil
tur 3'te 2 idi ve bu değişiklik onu hedeflemez; o kısım tutmazsa §7.3 + §8.2 yine seçilmez (gevşetilmez). Tutmazsa geri, Y-68.

### 8.3 (iii) Geri sarmada geçişlerin birleştirilmesi (tur 4-C)

Teşhis: `referansYolu` geri sarmada aynı yazılı bölümün SON geçişini tutar; ilk geçişin notaları çıktıda yok, ölçümde gri sayılır
(§7.5: ANA grisinin ~%7,8'i). Dev'deki 19 geri sarmalı kaydın R2-A ayrıntısında beklenen / motor notası ör. rd-0040 48 / 35,
rd-0063 31 / 19, rd-0114 24 / 17, rd-0116 30 / 24.

Yöntem (yalnız kalıntı yolu): parçalar kayıt sırasıyla; bir parçanın yazılı başı o ana dek çalınan en büyük yazılı zamandan
> 1 sn gerideyse yeni geçiş. Geçişler sanal yazılı çizgide ardışık dizilir (geçiş k'nin kaydırması o_k = o_{k−1} +
w_max(k−1) − w_min(k) + 4 sn), yazılı notalar geçiş geçiş kopyalanır (ilk geçiş baştan, son geçiş sona açık); bükme, bölge,
DP, ton ve sınıflama bu sanal listede eskisi gibi; yer ölçüleri geçişlerin en küçük / en büyük ölçüsü. Tek geçişte eski yol
(bit bit aynı). Sözleşme değişmez (nota indeksi tekrarlı formdaki gibi yinelenir). `KalintiTemizleyici.Ayar.gecisBirlestir`
(false kapalı), env `KONTROL_KALINTI_GECIS=1`. Y-64'ten farkı: hiza zinciri değişmez; yalnız hizanın parçaları motorda nasıl
kullanılıyor.

Başarı (dev, e3): ANA gri R2-A'dan (%25,1) düşük; ANA yer, yakalama, haksız ve güvenilmez gerilemez; `ANA:geri_sarmali`
satırında gri düşer; susar (puanlanan %1,9, yeşil 0) ve kulaklık R2-A'dan kötü değil. Tutmazsa geri, Y-69.

### 8.4 Birleşim ve seçim

Her aday ayrı dev koşusu (R2-A tabanına göre kayıt kayıt fark), sonra tutanların birleşimi. Seçim §4 kuralıyla: zorunlu M-RU.4
(yakalama ≥ %98) R2-A'da %74,9; tur 4 adaylarının hiçbiri bunu kapatmayı hedeflemiyor → genel seçim yok, K-076 ENGEL sürer;
tutan adaylar dalda "aday" kalır, tutmayanlar geri alınıp Y-67…Y-69'a yazılır.

### 8.5 Duman (yol doğrulaması, seçim DEĞİL; 06.12.2026)

Küme: `duman` 10 + teşhis kayıtları rd-0032 / rd-0136 / rd-0142 (dev'den; yalnız yol için), e3, ürün hizası. ANA 7, kulaklık 3,
susar 2. Parantez değ. yok.

| Koşu | ANA yakalama / haksız / gri / güvenilmez | kulaklık yakalama / gri / güvenilmez | susar puanlanan (yeşil), değ. yok | not |
|---|---|---|---|---|
| bayraksız | %0 (%100) / — / %100 / %100 | %50,0 / %66,1 / %0 | %0 (0), %100 | |
| R2-A | %62,5 / %1,3 / %39,7 / %14,3 | %16,7 / %80,4 / %33,3 | %0 (0), %50 | |
| (i) sınama + eşlik koşulu | R2-A ile aynı | **bayraksızla aynı** | %0 (0), %50 | rd-0136 kalıntı yolunda kalır (gri 7, yeşil 30) |
| tur 3 tavanı (§7.3) | R2-A ile aynı | %16,7 / %80,4 / %66,7 | %0 (0), %100 | rd-0032 güvenilmez (dev'deki gibi) |
| (ii) tavan + sızıntı koşulu | R2-A ile aynı | R2-A ile aynı (%33,3) | %0 (0), %100 | rd-0032 güvenilir kalır |
| (iii) geçiş birleştirme | %50,0 / %0,0 / %36,8 / %28,6 | R2-A ile aynı | %0 (0), %0 | rd-001 gri 20→12, rd-003 4→0; rd-000 güvenilmez olur, 1 yakalama kayıp |
| (i)+(ii)+(iii) | (iii) ile aynı | bayraksızla aynı | %0 (0), %50 | |

Duman n küçük; (iii)'te iki yönlü değişim (geri sarmalı rd-001 / rd-003 iyileşir, rd-000 güvenilmez olur; rd-004'te yanlış
hizanın sahte geri sarması da yeni geçiş sayılıyor). Karar dev'de §8.1–§8.3 ölçütleriyle.

## 9. Tur 5 (06.12.2026; dal `v5-refustu-sizinti-d`, taban d21ae6c). Sızıntı/temizleme kaybı, TAM kâhin hizada

Amaç (moderatör, ürün sahibi onaylı): ayrıştırmadaki sızıntı kaynaklı farkı kapatmak (kâhin hiza: kulaklık bayraksız yakalama
%92,3 / gri %9,6 ↔ ANA bayraklı R2-A %82,5 (değ. yok %15,3) / haksız %1,5 / gri %16,2 / güvenilmez %14,3). Hizalama ve
puanlama ayrı ajanlarda; bu turun bütün ölçümleri `KONTROL_KAHIN_TAM=1` ile (hizalama hatası karışmasın), bulunan yöntem bir
kez ürün hizasıyla da ölçülür.

### 9.0 Eğitim / dış bölmesi

Dev eser bazında ikiye: `int(sha1(eser UTF-8).hexdigest(), 16) % 2 == 0` → **eğitim**, değilse **dış**. Dev'de 11 eser; eğitim
127 kayıt (ANA 89, susar 13, kulaklık 13, eşliksiz 12), dış 73 (ANA 51, susar 7, kulaklık 7, eşliksiz 8). Teşhis ve yöntem
seçimi YALNIZ eğitimde; dış yarı aşağıdaki son ölçüm için bir kez (kâhin), artı bir kez ürün hizasıyla. Bölme, ayrı ajanın
`KONTROL_REFUSTU_BOLME` env'i gelene dek külliyat dizinine bağlarla (symlink) yapılır; kural aynıdır.

### 9.1 Teşhis (eğitim, kâhin, e3, R2-A; `KalintiKayipTeshisTest`, bayrak öncesi nota kararları)

Eğitim ANA: yakalama %86,7 (değ. yok %10,5), haksız %1,0 (değ. yok %15,9), gri %15,6, güvenilmez %12,4; 105 hatalı notadan
14'ü kayıp:
- **Kayıt bayrağı (kalıntı grisi > %10 → "güvenilir değil"): 5 kayıp** (11 kayıt; bayrak öncesi 2'si zaten yakalanmış PERDE)
  ve gri payının ~9 puanı (bu 11 kayıtta bayrak öncesi 98 doğru yeşil, 3 haksız, 38 kalıntı grisi). Kayıtların 10'u düzey
  [−6, 6) dB, tür tek_parti_piyano 5, partili_hoca 3; korist partisi referansta 8/11. Kalıntı grisi oranı 0,12–0,54, ama bayrak
  öncesi puanlanan pay 0,46–0,85 (koristin kendisi açıkça ölçülüyor). Susar kayıtlarında bayraklı 6 kaydın puanlanan payı
  0–0,10 (kalıntı grisi puanlanandan hep çok); bayrak öncesi 2 yeşil bunlardan birinde (rd-0008).
- Kalıntı grisi tek notada (eşik altı oran): 3 (EKSIK 2, FAZLA 1). EKSIK notada korist susuyor, pencerede hocanın kalıntısı
  ölçülüyor (oran −60 dB); aynı oranda 8 doğru (temiz) nota da var: ayrılamıyor, yöntem önerilmez.
- FAZLA_NOTA bildirilmemesi: 4 (fazla bölüt temizlenmiş seste VAR; komşu yazılı notaya < 150 cent: puanlama kuralı, bu turun
  konusu değil; puanlama ajanına not). Diğer: eşleşmeme 1, KISA 1, PERDE 51 c (ölçülen 27 c) 1.
- Temizleme koristi silmiyor: kaçan/gri hatalı notaların hepsinde temizlenmiş seste o perdede bölüt var (EKSIK hariç).
- Haksız (bayrak öncesi 16): 6 sahte EKSIK (çoğu < 0,15 sn nota), 5 oktav/oktav ötesi, 2 PERDE eşik yakını, 3 diğer. Oktav
  türündekilerin 3'ünde ölçülen kare perdesi (çekirdek ortancası) notanın KENDİ bölütünün perdesinden ≥ 10,5 yarım ses sapıyor
  (temizlenmiş seste kalıntı harmoniği / alt oktav); gerçek OKTAV hatalarının 13/13'ünde ikisi uyumlu, doğru notalarda uyumsuz 1.

### 9.2 Yöntemler (ölçümden ÖNCE; ikisi de bayrak arkasında, varsayılan kapalı, kapalıyken bit bit aynı — `KalintiTur5Test`)

- **9-A Kayıt bayrağında puanlanan koşulu** (`KalintiTemizleyici.Ayar.kayitPuanKosulu`, env `KONTROL_KALINTI_PUAN_KOSUL=1`,
  etiket `-pk`): kayıt "eşlik nedeniyle güvenilir değil" ancak kalıntı grisi oranı > `kayitGriEsik` (0,10, değişmez) VE kalıntı
  grisi nota sayısı ≥ bayrak öncesi puanlanan nota sayısı ise. Eşik yeni değil (oran 1: puanlanan koristin baskın olduğu
  notalar kalıntı baskın notalardan çoksa korist açıkça söylüyor); teşhisteki dağılım bu ayrımı gösteriyor (susar ≤ 0,10 puanlanan
  pay, ANA bayraklı ≥ 0,46). Ton tavanı bayrağı değişmez (varsayılan kapalı).
- **9-B Oktav tutarlılığı grisi** (`oktavTutarlilik`, env `KONTROL_KALINTI_OKTAV=1`, etiket `-ot`): kalıntı yolunda ölçülen
  notanın kare perdesi kendi bölütünün perdesinden ≥ 1200 − `oktavPayCent` (150) cent sapıyorsa nota gri (OLCULEMEDI). Gerçek
  oktav hatasında bölüt de kayar: yakalama etkilenmez. 9-A'nın açtığı notalardaki haksızı da (rd-0151 −2404 c) karşılar.

Koşular (eğitim, kâhin, e3; her biri ayrı, sonra birleşim): `-pk`, `-ot`, `-pk-ot`.

### 9.3 Başarı ölçütü (§4 aynen; taban = eğitim yarısında R2-A kâhin e3)

ANA'da kâhin yakalama ARTAR; ANA haksız, güvenilmez ve her satırın değ. yok oranı GERİLEMEZ (haksız ≤ taban %1,0 oranı,
yakalamanın değ. yok'u ≤ %10,5); susar puanlanan ≤ %1 ve yeşil 0 ölçütü bozulmaz (taban puanlanan %2,4, yeşil 0: yeşil 0 kalır,
puanlanan tabandan kötü olmaz); kulaklık satırı değişmez (yakalama %86,7, haksız %3,3, gri %9,8, güvenilmez %0). Eğitimde
tutan yöntem (ya da birleşim) dış yarıda bir kez aynı ölçütle (dış taban aynı koşudan) ölçülür; dışta da tutarsa "aday" (K-076
genel seçimi M-RU.4 ≥ %98 zorunlusu yüzünden yine yok). Tutmayan geri alınır: YASAKLI Y-80 (9-A), Y-81 (9-B), Y-82 (birleşim).

### 9.4 9-B birim test sonucu (külliyat ölçümünden ÖNCE): TUTMADI, geri alındı (YASAKLI Y-81)

`oktavTutarliligi_gercekOktavHatasiniKorur` (sentetik, 0 dB, aynı parti referansta; yanlış notalar 3:+2, 7:−1, 11:+12, 14:−2)
KIRMIZI: 9-B açıkken gerçek oktav hatası (nota 11) gri oldu, yakalanmadı (PERDE 3, 7, 14 yakalandı). Sentetik koristin oktav
üstü notasında X4 bölüt perdesi kare perdesiyle birlikte kaymıyor: "gerçek oktavda ikisi birlikte kayar" varsayımı genel değil
(eğitim külliyatındaki 13/13 uyum bu varsayımı sınamaya yetmiyor). Test gevşetilmedi; yöntem ve env (`KONTROL_KALINTI_OKTAV`)
kaldırıldı. Ölçüm yalnız 9-A ile (`-pk`); birleşim koşusu yok.

### 9.5 9-A eğitim sonucu (kâhin, e3; 06.12.2026): TUTMADI (YASAKLI Y-80); dış yarı ölçülmedi

| Eğitim (e3, kâhin) | ANA yakalama (değ. yok) | haksız (değ. yok) | gri | güvenilmez | susar puanlanan (yeşil), değ. yok | kulaklık yak. / haksız / gri / güvz |
|---|---|---|---|---|---|---|
| taban R2-A | %86,7 (%10,5) n=105 | %0,98 = 13/1323 (%15,9) | %15,6 | %12,4 | %2,4 (0), %46,2 [öncesi %3,6 (2)] | %86,7 / %3,3 / %9,8 / %0 |
| 9-A `-pk` | **%88,6 (%8,6)** | **%1,13 = 16/1421** (%9,7) | **%9,6** | **%1,1** | aynı | aynı |

Kayıt bayrağı 11 → 1 kayıt (rd-0179 kalır): yakalama +2 nota, gri −6,0, güvenilmez −11,3 puan, değ. yok her satırda düştü; susar
ve kulaklık bit bit aynı. Ama ön-kayıtlı "haksız gerilemez" tutmadı: açılan 98 notada 3 haksız (rd-0096 PERDE +66 c, rd-0124
0,06 sn notada sahte EKSIK, rd-0151 −2404 c iki oktav; hepsi oranı yüksek, kalıntıdan değil motorun kendi hatası). Ölçüt
gevşetilmez: 9-A seçilmedi, dış yarı (§9.0) harcanmadı, ürün hizası ölçümü yapılmadı. Kod dalda varsayılan kapalı (env
`KONTROL_KALINTI_PUAN_KOSUL=1`), bayrak kapalıyken bit bit aynı (`KalintiTur5Test`). Sızıntı farkının (eğitimde 14 kayıp hatalı
notanın) mekanizma dağılımı §9.1'de; kalan büyük pay kayıt bayrağı (5), FAZLA kuralı (4, puanlama) ve EKSIK'te hoca kalıntısı (2).

Not (bölme): §9 koşuları geçici kuralla (sha1(eser) çift) yapıldı; koordinatörün resmî bölmesi (`bolme.json`,
sha1("k076-bolme:"+eser) çift = eğitim; env `KONTROL_REFUSTU_BOLME`) bu turdan sonra geldi ve dala birleştirildi. Sonraki
koşular resmî bölmeyle; §9'un eğitim kümesi resmî eğitimle aynı değil (dış yarı bu turda hiç kullanılmadı).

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
