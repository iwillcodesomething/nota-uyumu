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
