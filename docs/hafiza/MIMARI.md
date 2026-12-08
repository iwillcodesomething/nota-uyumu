# Mimari

- **core/** (Kotlin Multiplatform; K-005): ortak çekirdek.
  - `commonMain`: puanlama (`Scoring.kt`: birimler, merkez perde, neden kodları, kontur; `AlgisalPerde.kt`: K-082 A algısal perde çekirdeği, Söyle ve Kontrol ortak, bayrak kapalı; `AkortKaymasi.kt`: K-082 C akort kayması adayları, bayrak `akortKaymasi` kapalı, yalnız Söyle puanlaması), perde ölçümü (`Yin.kt`,
    `HedefliOlcer.kt`, `PitchTracker.kt`), oktav kararı (`OktavKarari.kt`), oturum sesi (`ZamanliSes.kt`), yavaşlatma
    (`TimeStretch.kt`, WSOLA), form (`Form.kt`, `FormDuzenleyici.kt`), sentez, paket biçimi (`paket/`), eşliksiz söyleme,
    gecikme ölçümü, parti tercihi, hata paketi (`hata/HataPaketi.kt`, EK3 X0).
  - `jvmMain` (Android + testler): MusicXML okuma, OMR (`omr/`, homr ONNX), hizalama ve kayıt analizi (`align/`:
    `ScoreAligner`, `KayitAnalizi` parti varlığı), çözümleme (`transcribe/`: Basic Pitch, `OktavKanitlayici`).
  - `jsMain/web`: web için dışa açılan çekirdek (`WebCore.kt`).
  - `jvmTest`: gerçek kayıt ölçümleri (`GercekPuanTest`, hakem `Hakem.kt`), külliyat testleri (`kulliyat/`).
- **app/** (Android, Compose): `ui/` ekranlar ve `AppViewModel`, `audio/` (kayıt, AAC), `data/` (kitaplık).
- **web/** (TypeScript + Vite, çerçevesiz; K-007): `ui.ts`, `metinler.ts`, `mic-worklet.js`, elle yazılmış service worker
  (K-009); Playwright testleri `web/tests/`.
- **scripts/**: ölçüm (`tam_olcum.sh`, `olcum_topla.py`, `olcum_kuyrugu.py`, `faktoriyel.py`, `kulliyat_*.py`),
  durum tablosu, uyum kontrolü, lisans üretimi.
- **Veri:** `testdata-ozel/` (telifli, asla commit edilmez), `docs/olcumler/` (ölçüm sonuçları JSON).
- **Hafıza:** `docs/hafiza/` (bu klasör); durum `PROGRESS.md`.


### SwiftF0 perde çıkarıcısı (EK3 X2.3, K-041; zincire henüz bağlı değil)

| Parça | Yer |
|---|---|
| Ağ ve ön/son işlem (saf Kotlin, JVM ve JS aynı kod) | `core/src/commonMain/.../SwiftF0.kt`: `SwiftF0.detect(ses, sr, fmin, fmax)` → `SwiftF0Sonuc` (zaman, Hz, güven ≥ 0,5 sesli, düzey dB; kare 16 ms), `SwiftF0.akis()` → `SwiftF0Akis.besle/bitir` |
| Ağırlıklar | `SwiftF0Agirliklar.kt`, üretilir: `python3 -I scripts/swiftf0_disa_aktar.py [--kontrol]` (grafik yapısını denetler; 118 KB ikili, base64 Kotlin dizgileri). Kaynak dosyası yükleme yolu yok: APK'ya dex içinde, web paketine Kotlin/JS çıktısı içinde girer |
| Yeniden örnekleme | `core/.../dsp/YenidenOrnekleyici.kt` (Kaiser sinc, akışlı, gecikmesi dengelenmiş; toplu = akış) |
| Özgün model (yalnız test) | `core/src/jvmTest/resources/swiftf0/model.onnx` (MIT, değiştirilmeden) |
| Testler | `SwiftF0AltinTest` (jvmTest: ONNX Runtime ile ±1 cent / ±0,01 güven; süre), `SwiftF0Test` (commonTest: JVM + JS duman, akış = toplu, süre) |

Hesap yolu ONNX'i izler: DFT, modeldeki gibi iki aşamalı float32 matris çarpımıyla yapılır (float64 FFT yalın tonlarda
log tabanını değiştirip perdeyi 2 cent'e kadar kaydırıyordu). Akış gecikmesi 176 ms (kare zaman damgasından; 10 kare ileri
bakış + karenin kendi atlaması), üstüne besleme bloğu. Her `besle` son 11 + yeni + 10 kare üzerinde ağı yeniden çalıştırır.

### Sesten nota çıkarma, yol (A) (EK3 X4; uygulamaya henüz bağlı değil)

| Parça | Yer |
|---|---|
| API (saf Kotlin, JVM ve JS aynı kod) | `core/src/commonMain/.../cikarma/SestenNotaCikarma.kt`: `SestenNotaCikarma.cikar(ses, sr)` → `List<CikanNota>` (basSn, sonSn, midi, guven); `ayrintili` ara çıktılar; `perdeden` (perde izi elde iken) |
| Zincir | 16 kHz dışı giriş `dsp/PoliFazOrnekleme.kt` (scipy `resample_poly` ile aynı hesap) → `SwiftF0.detect` → `PerdeBolutleyici` (zarf, Viterbi, köprüleme, zarf çukurunda bölme, −40 ms; `x4_ortak.perdeden_notalar` yalın) → `NotaBasi` (10 ms karede 19 özellik, ±8 kare, 16 gizli MLP, yaslama + bölme; `x4_ortak.nb_*`). numpy karşılıkları `cikarma/Diziler.kt` |
| Ağırlık | `cikarma/NotaBasiAgirlik.kt` (üretilir: `python3 -I scripts/x4_nota_basi_disa_aktar.py [--kontrol]`; kaynak `scripts/x4_nota_basi_model.json`, 5 847 float64 base64) |
| Testler | `SestenNotaCikarmaAltinTest` (jvmTest; beklenti `resources/x4/cikarma-altin.json`, üretici `scripts/x4_cikarma_altin.py [--kontrol]`), `SestenNotaCikarmaTest` (commonTest: JVM + Node, 60 sn süre), `SestenNotaCikarmaDumanTest` (X4_DUMAN=1, dev 10 parça, Python F1 ile aynı), `scripts/test_x4_cikarma.py` |

### Ses türü sınıflandırıcısı: mn04 + lojistik kapı (EK3 X2, K-043; ölçere henüz bağlı değil)

| Parça | Yer |
|---|---|
| API (saf Kotlin, JVM ve JS aynı kod) | `core/src/commonMain/.../siniflandirici/SesTuruSiniflandirici.kt`: `SesTuruSiniflandirici(agirlik: ByteArray)`, `logitler(ses, sr)` (pencere başına 527), `pencerePuanlari(ses, sr[, LojistikKapi])` → `PencerePuanlari` (merkezSn, puan, esik; 1 sn pencere, 0,25 sn adım, merkez j·0,25 + 0,5 sn); log-mel `logMel` (EfficientAT tarifi) |
| Ağ | `Mn04Ag.kt` (Conv/derinlemesine Conv + ReLU/HardSwish, SE, artık, GAP, Gemm; float32) |
| Ağırlık | `app/src/main/assets/siniflandirici/mn04.bin` (3,9 MB, float32), üretilir: `python3 -I scripts/mn04_disa_aktar.py [--kontrol] [--dogrula]` (biçim betiğin başında). Android `data/SiniflandiriciVarligi.kt`, web `web/src/siniflandirici.ts` (aynı dosya Vite ile pakete; `fetch` aynı köken) |
| Lojistik kapı | `LojistikKapi.VARSAYILAN` ← `KapiLojistikAgirlik.kt` (aynı betik `core/src/jvmTest/resources/siniflandirici/kapi-lojistik.json`'dan üretir; eğitim `scripts/x2_kapi_egit.py`) |
| Testler | `SesTuruSiniflandiriciAltinTest` (jvmTest: torch altını + ORT, logit ≤ 1e-4, puan ≤ 1e-3; süre), `SesTuruSiniflandiriciJsTest` (Node: puan, süre), külliyat kapısı `kulliyat/SiniflandiriciKapi.kt` ürün koduyla (X2_KAPI=mn04, X2_KAPI_AGIRLIK) |

### Söyle sonrası ölçüm: kapı ve perde kaynağının ürüne bağlanması (EK3 X2, K-045)

| Parça | Yer |
|---|---|
| Ayar (tek yer) | `core/src/commonMain/.../SoyleSonrasiOlcum.kt`: `X2Ayar` (`PERDE_KAYNAGI`, `KAPI_ACIK`, `KAPI_KURALI`, `KAPI_ESIK`; `URUN`). Varsayılan YIN + kapı kapalı → `yenidenOlcer` false: canlı ölçümler aynen kullanılır (X2 öncesi davranış). Lojistik ağırlık `LojistikKapi.VARSAYILAN` |
| Zincir (ortak) | Aynı dosya, `SoyleSonrasiOlcum`: `olc` (HedefliOlcer; perde kaynağı, kapı açıksa `DiziKapisi`; `ZamanliSes` sürümü çapalardan eser zamanı), `oktavla` (OktavKarari; kör oktav adımı ürün varsayılanı, K-069), `zincir`, `puanla` (Scorer). Külliyat ölçümüyle aynı çağrılar |
| Android | `arkaplan/IsTurleri.kt` `SoyleTuru`: ayar yeniden ölçüm istiyorsa ve ses tutulduysa "x2" adımı (`ses.bin` → `kareler-x2.bin`, `x2.json` özet); "oktav" adımı varsa onu okur. mn04 ağırlığı yalnız kapı açıkken, yalnız adım süresince. Ses yoksa (hoparlör) ya da iş kurulamazsa eski akış. Test kancası `IsKancalari.x2Ayar` |
| Web | `WebCore.x2Ayari()`, durumsuz `soyleSonrasiKareler` (üçlüler: zaman, midi, durum 1/0/2=kapı) + `Calisma.soyleSonrasiKareleriKoy` / `hedefliMi`; `web/src/x2.ts` (kayıt yalnız `yenidenOlcer` iken tutulur, `siniflandirici.ts` yalnız kapı açıkken dinamik import, ağırlık ana iş parçacığında okunur), zincir Web Worker'da `web/src/x2-isci.ts` (Vite `worker.format: 'es'`; kurulamazsa ana iş parçacığında), `ui.ts` `sonucHesapla` (çalışma ekranında `#x2-bekle` role=status göstergesi). Test kancası `__NU_X2_TEST_AYARI__`. Web'de oktav kanıtı (Basic Pitch) yok |
| Puan yok nedeni | `PitchSample.kapandi` (kapı kapattı; Android ara dosyasında durum baytı 2), `PerformanceReport.kapiDegerlendirilemeyenOran` ve `puanYokNedeni` (`PuanYokNedeni.KAPI` / `HOPARLOR`). Metin: Android `ui/PuanYokMetni.kt` (`kapi_puan_yok` / `hoparlor_puan_yok`), web `M.sonuc.puanVerilmediKapi` / `puanVerilmedi` |
| Testler | `SoyleSonrasiOlcumTest` (common: kapalıyken HedefliOlcer ile aynı, eser zamanı eşlemesi, sahte puanlayıcıyla konuşma değerlendirilemedi), `SoyleSonrasiOlcumJvmTest` (Basic Pitch'li tam zincir = külliyat zinciri; gerçek mn04; 60 sn süre), `A2UrunDenklikTest` (ürün oktav adımı = #65 yapılandırması bit bit; ölçüm anahtarı `A2Olcum`, `A2_KOR_OKTAV=0` eski), `SoyleSonrasiOlcumJsTest` (Node, gerçek mn04, 20 sn süre), `AgirIslerTest.soyleX2*` (Robolectric), `PuanYokNedeniTest` (common), `X2PuanYokTest` (app, Robolectric'siz), `web/tests/x2.spec.ts` (worker, worker'sız, kapı metni) |

### Kayıt silme ve geri alma (EK3 X1)

- **Android, parti kayıtları** (`data/Library.kt`, `ui/KayitSilme.kt`, `AppViewModel.partiKaydiniSil` /
  `butunPartiKayitlariniSil` / `silmeyiGeriAl`): her kaydın kendi düğmesi ("Bas kaydını kaldır"), iki ve daha çok kayıtta
  ayrı toplu silme; ikisi de onay sorar. Silinen dosyalar tek `rename` ile `scores/cop/<eser>/<süreç>-<işlem>/` altına
  taşınır; Snackbar'daki "Geri al" 10 sn (`GeriAlma.SURE_MS`) geri taşır, süre dolunca (ya da yeni silme, kayıt ekleme,
  görünüm modeli kapanınca) çöp kalıcı silinir. Son kayıt da gidince eksen dosyası en son çöpe gider (eser notanın
  zamanına döner); geri alınca önce eksen döner. Açılışta `Library` başka (ölmüş) süreçten kalan çöpü kalıcı siler ve
  kaydı kalmamış eserin eksenini kaldırır; aynı süreçteki ikinci `Library` örneği bekleyen çöpe dokunmaz (`SUREC`).
  En iyi sonuçlar (`best`), son parti ve tempo silmeden etkilenmez. Testler: `KayitSilmeTest` (Robolectric).
  `deletePartRecordings` (hemen, kalıcı) yalnız form değişince ve eser silinince kullanılır.
- **Web, "Eseri bu cihazdan sil"** (`ui.ts` `eserSilGeriAlinir`): onaydan sonra eser kaydı hemen silinir ve bellekte
  tutulur; "Geri al" (10 sn, `GERI_ALMA_MS`) aynı kaydı parti kayıtlarıyla geri yazar. Sekme kapanırsa silme tamamdır.
  `kv` deposundaki en iyi sonuçlar ve son parti silinmez. Test: `web/tests/eser-silme.spec.ts`.

### Alt partiler (EK3 X3, K-042)

- **Çekirdek** (`core/src/commonMain/.../AltParti.kt`): `AltPartiBilgisi` (VoiceLine.altParti), `AltParti.adaylar`
  (bölünebilir partiler ve önerilen yol), `bol` / `birlestir`, `akorAyir` (yol a), `anaGorunum` (bölünmemiş görünüm),
  `arkaPlanNotalari` (hedefli dinleme: kardeş alt partinin aynı notası arka plan sayılmaz), `secimGerekli` (korist
  yönlendirmesi), `kod` (S1…B2). Biçim: `ScoreCodec` ve `KoroPaketi` sürüm 2 (`surum`, `surumFor`).
- **Öneri** (`core/src/jvmMain/.../align/AltPartiOnerisi.kt`): parti kaydı bölünmüş partiye benzerse "1 mi 2 mi?"
  (ortak ve kayıt yolunda kayıttan çıkarılan notalarla).
- **Kayıttan alt parti (X3 (c), K-046):** `core/src/commonMain/.../KayittanAltParti.kt` (ızgara, oturtma, ritim eşlemesi,
  yön, farklar, `kabulEt`; Android ve web aynı) ve `core/src/jvmMain/.../align/KayittanAltPartiCikarma.kt` (çıkarıcı
  parametresi `Cikarici`, varsayılan Basic Pitch; kaydın zamanından portenin zamanına). Android: ağır iş
  `arkaplan/IsTurleri.kt` `AltKayitTuru` ("altkayit"), `Library.altKayitCoz` / `altKayittanOneri` / `altKayitKabul`,
  onay ekranı `AltKayitOnayDialog` (EditScreen `MeasureRow` yeniden kullanılır). Ölçüm: `scripts/x3c_kulliyat.py`,
  `kulliyat/KulliyatX3cTest`.
- **Android:** `Library.altPartiBol` / `altPartiBirlestir`, `addPartRecording` → `AltPartiSorusu`; `ui/AltPartiBilesenleri.kt`
  (hazırlayan bölümü ve pencereler), `KoristDurumu.altPartiSecimi`; metinler `res/values/strings_altparti.xml`.
- **Web:** `WebCore.notaOzeti` (altParti, kod, altPartiler) ve `altPartiSecimi`; `ui.ts` `altPartiYonlendir`; metinler
  `M.altParti`. Web'de bölme aracı yok (hazırlayan Android'de).
- **Testler:** `AltPartiTest` ve `KayittanAltPartiOrtakTest` (common), `AltPartiAyirmaTest`, `AltPartiOnerisiTest` ve
  `KayittanAltPartiTest` (jvm; sentetik külliyat `AltPartiKulliyati`, S/A/T/B ayrı), `AltPartiAndroidTest` (Robolectric),
  `web/tests/alt-parti.spec.ts`.

### Güvenli içe aktarma (EK2 E1)

Kullanıcının seçtiği ya da başka bir uygulamadan gelen her dosya güvenilmez girdidir. Uzantıya ve MIME türüne bakılmaz;
karar içeriğe göre verilir. Bir dosya reddedilince uygulama ayakta kalır, ekranda Türkçe bir ileti çıkar, kitaplıkta
yarım veri kalmaz.

### İçe aktarma noktaları

| Platform | Nokta | Kod | Amaç (`Amac`) |
|---|---|---|---|
| Android | Kitaplık, "Dosya aç" (`OpenDocument`, `*/*`) | `LibraryScreen.picker` → `AppViewModel.import` | NOTA (Koro Paketi, MusicXML/.mxl; PDF/görsel "Eser hazırla"ya gider) |
| Android | "Eser hazırla" kartı (PDF ya da görsel) | `PrepareCard` → aynı `picker` → `import` → `importScanned` | NOTA, sonra ESER_SAYFASI |
| Android | Galeriden sayfa (`PickMultipleVisualMedia`) | `gallery` → `importScanned` | ESER_SAYFASI |
| Android | Kameradan sayfa (`TakePicture`) | `camera` → `importScanned` | ESER_SAYFASI (uygulamanın kendi dosyası) |
| Android | "Kayıttan eser" ses seçici | `audioPicker` → `pendingAudio` → `importRecording` | SES_KAYDI |
| Android | Eser sayfası, referans kayıt | `PieceScreen.referencePicker` → `importAligned` | SES_KAYDI |
| Android | Eser sayfası, parti kaydı | `PieceScreen.partiPicker` → `partiKaydiEkle` | SES_KAYDI |
| Android | "Birlikte aç" (VIEW) ve "Paylaş" (SEND) | `MainActivity.handleIntent` → `import` | NOTA |
| Web | Kitaplık, `#paket-sec` dosya seçici | `ui.ts` → `paketYukle` | Koro Paketi |
| Web | Paylaşım hedefi (`?paylasilan`, service worker önbelleği) | `gelenPaket` → `paketYukle` | Koro Paketi |
| Web | Dosya ilişkilendirmesi (`launchQueue`) | `gelenPaket` → `paketYukle` | Koro Paketi |

Tanılama paketi ve sonuç dosyası yalnız dışa aktarılır; içe aktarma noktaları yok. Web'de ses ya da nota dosyası
seçilen başka bir yer yok.

### Katmanlar

```
seçilen adres / File
   │  Android: IceGirisi (boyut okumadan önce, sınırlı kopya ice-gecici/gelen-*)
   │  Web: onDenetim(f.size) okumadan önce
   ▼
core/ice/GuvenliIce (commonMain, JVM ve JS aynı kod)
   Sihirli.tani        ilk 4 KB'tan tür: ZIP, PDF, PNG/JPEG/GIF/WEBP/HEIC, WAV/MP3/M4A/OGG/FLAC/MP4, XML/MusicXML, JSON, metin
   GuvenliIce.onDenetim boş dosya, boyut sınırı, amaca uygun tür
   Sihirli.zipTuru     ZIP içindeki adlardan: Koro Paketi, .mxl, APK, Office belgesi, başka ZIP
   ZipDenetci          yol güvenliği (../, mutlak yol, \, :, NUL), dosya sayısı, açılmış toplam, girdi başı oran
   GuvenliIce.manifest / nota   şema, sürüm, eser listesi, nota çözümü; JSON derinliği ≤ 64
   ▼
core/ice/PaketAcici (jvmMain): geçici klasöre aç, doğrula, tek rename ile hedefe taşı
   ▼
Android Library.importPackageFile: bütün eserler hazırlanır, sonra dosyalar taşınır, kitaplık listesi tek seferde yazılır
Web db.eserleriKaydet: bütün eserler tek IndexedDB işleminde
```

Her okuyucu `IceSonuc` (Tamam/Ret) döner; ret `IceHata(kod, bulunan, ayrinti)` taşır. Eski giriş noktaları
(`PaketZip.read`, `KoroPaketi.decodeManifest`, `ScoreCodec.decode`, `MusicXmlParser.parse`) yalnız kodlu
`PaketException` ya da `ScoreFormatException` fırlatır. Arayüz kodu ileti metnini koddan kurar (Android
`IceMesajlari` + `strings_ice.xml`, web `M.ice`); teknik açıklama yalnız "Ayrıntılar"da görünür.

Sınırlar (`IceSinirlar`): paket ≤ 500 MB, tek ses ≤ 200 MB, MusicXML ≤ 20 MB, eser sayfası (PDF/görsel) ≤ 100 MB;
ZIP içinde ≤ 2000 dosya, açılmış toplam ≤ 600 MB, 1 MB'ı aşan girdide oran ≤ 100:1; paket.json ≤ 1 MB, nota.json ≤ 20 MB.
Bildirilen boyuta güvenilmez: açılırken gerçek bayt sayılır.

### Yeniden üretme (düzeltmeden önce, 03.12.2026)

Külliyat: `core/src/jvmMain/.../ice/BozukKulliyat.kt` (40 sentetik girdi, telifli dosya yok) ve testte üretilen 1 GB/3 GB
seyrek dosya. Testler: `IceYenidenUretmeTest` (çekirdek), `IceKulliyatTest` (Android, Robolectric), `web/tests/ice.spec.ts`.

| Nokta | Girdi | Düzeltmeden önce |
|---|---|---|
| Android "Dosya aç" | nota.json çok derin iç içe (`[[[…`) | **Çökme**: `StackOverflowError` (`vm.import` yalnız `Exception` yakalıyordu) |
| Android "Dosya aç" | 3 GB dosya | **Çökme**: `OutOfMemoryError` (`readBytes`); 256 MB yığınlı telefonda ~300 MB'lık dosya yeter |
| Android "Dosya aç" | ikinci eseri bozuk paket | **Yarım veri**: ilk eser kitaplığa yazılıp kaldı |
| Çekirdek `PaketZip.read` | manifestte `eserler: [1,2,3]` | `ClassCastException` sızıyordu |
| Çekirdek `MusicXmlParser.parse` | `PK` + rastgele bayt, kesik ZIP | `EOFException` sızıyordu |
| Android, ileti | M4A, MP4 | "PDF ya da fotoğraf" sanılıyordu |
| Android, ileti | yol aşımlı ZIP, bozuk ZIP, APK | teknik ya da genel ileti ("Pakette geçersiz dosya yolu: ../..", "Dosya açılamadı") |
| Web | aynı külliyat | kod incelemesi (web testi düzeltmeyle birlikte yazıldı, eski kodda koşulmadı): `paketYukle` her hatayı yakalıyordu, iletiler genel ("Paket açılamadı"), boyut denetimi yoktu, dosya önce belleğe okunuyordu, eserler tek tek yazılıyordu |

Düzeltmeden sonra: üç platformda külliyatın her girdisi kodlu, Türkçe ve eylem öneren bir iletiyle reddedilir, kitaplıkta
ve geçici klasörde dosya kalmaz, geçerli paket ardından açılır.

### Ölçütler (önce → sonra, 03.12.2026)

| Kimlik | Önce | Sonra |
|---|---|---|
| M-E1.1 | Android "Dosya aç"ta 42 girdinin 2'si çöküyordu; çekirdekte 3 girdi istisna sızdırıyordu | JVM 40/40, Android (Robolectric) 42/42 + 6 tuhaf Intent (Intent okuması ve içe aktarma), web 29/29 + 1 GB: çökme 0. Emülatörde VIEW/SEND: `IceIntentTest`, CI |
| M-E1.2 | ölçülmedi | 10.000 girdi (kuyruk #15, tohum 20261203): çökme 0, asılı 0, yarım veri 0; 53 kabul, 9947 kodlu ret; en uzun girdi 40 ms, toplam 9,9 sn |
| M-E1.3 | 1 (ikinci eseri bozuk paket) | 0 (üç platformda klasör ve kitaplık karşılaştırması) |
| M-E1.4 | genel ya da teknik iletiler, M4A/MP4 için yanlış tür | her kod × amaç × tür için Türkçe, eylem öneren ileti (`IceMesajlariTest`, `ice.spec.ts`) |
| M-E1.5 | — | `PaketTest`, `OrnekPaketTest`, `MusicXmlParserTest`, `oynatici.spec.ts` (Koro Paketi testleri dahil) yeşil |

### Son savunma hattı

`SorunRaporu.kur` (Görev 6 D5) varsayılan yakalanmamış istisna işleyicisini kurar; bütün iş parçacıklarını, coroutine'leri
de (viewModelScope yakalanmamış istisnayı iş parçacığının işleyicisine verir) kapsar. İçe aktarma yolunda bir hata yine de
kaçarsa `son_cokme.txt` yazılır ve sonraki açılışta sorulur. Uygulama her açılışta (`savedInstanceState == null`)
`ice-gecici` klasörünü siler, böylece içe aktarma ortasında öldürülen süreçten kalan geçici dosya birikmez.

### Testler

| Test | Ne | Nerede |
|---|---|---|
| `GuvenliIceTest` | sihirli bayt, boyut, külliyatın her girdisi beklenen kodla, yarım veri yok, girdi başı < 5 sn, 1 GB seyrek dosya | `:core:jvmTest` |
| `IceFuzzTest` | mutasyon fuzz'ı; varsayılan 300 girdi, 10.000 girdi ölçüm kuyruğundan (`ICE_FUZZ_SAYI`) | `:core:jvmTest` |
| `IceKulliyatTest`, `IceMesajlariTest` | Android: külliyat, tuhaf Intent'ler, kod → metin | `:app:testDebugUnitTest` |
| `IceIntentTest` | külliyatın her girdisi VIEW ve SEND Intent'iyle; tuhaf Intent'ler etkinliği düşürmez | yalnız CI emülatörü |
| `ice.spec.ts` | web: kod kapsamı, külliyat, 1 GB, Ayrıntılar | Playwright |


### "Bu sonuç yanlış" hata paketi (EK3 X0)

Sahadaki yanlış sonuçları ölçüme çevirmek için. Biçim: `docs/HATA-PAKETI.md`.

| Parça | Yer |
|---|---|
| Şema, ZIP (sıkıştırmasız), WAV yazıcı/okuyucu | `core/src/commonMain/.../hata/HataPaketi.kt` (`HataBilgisi`, `HataAnalizi`, `Zip`); JVM ve JS aynı kod |
| Web'e açılış | `WebCore.kt`: `Calisma.hataPaketi(bilgiJson, bitisAni, kayit, hiz, baslangicSn)`, `hataDosyaAdi` |
| Android | `AppViewModel.hataPaketiKur` / `hataPaketiPaylas` (son oturum `hataIcinSakla`; ses `PracticeEngine.sesKaydi`, yalnız düğme görünürken tutulur), `HataBildir.kt` (düğme ve pencere), `KoristDurumu.gelistiriciYardimi` |
| Web | `web/src/hata-paketi.ts` (pencere, paylaşım ya da indirme), `ses.ts` `Oturum.kayit()` (22,05 kHz; yalnız geliştirici yardımı açıkken), Ayarlar anahtarı `nu-gelistirici` |
| Saha klasörü | `scripts/hata_paketi_ac.sh` → `testdata-ozel/saha/<paket>/` ve `liste.json` (git dışı) |
| Gerileme tabanı | `core` jvmTest `SahaPaketiTest` → `core/build/saha/saha-tablosu.tsv` (klasör yoksa atlanır) |
| Testler | `HataPaketiTest` (commonTest: JVM + JS), `app` `HataPaketiTest` (Robolectric), `web/tests/hata-paketi.spec.ts` |

Görünürlük: Android'de "Eser hazırlayan benim" ya da Ayarlar → "Geliştirici yardımı"; web'de yalnız "Geliştirici yardımı"
(web'de hazırlayan rolü yok). Ses yalnız "Ham kaydı ekle" işaretlenirse pakete girer. Ağ çağrısı yok (R-1).

### Arka planda ve kapalıyken çalışma (EK2 E4)

Kod `app/src/main/java/com/notauyumu/studio/arkaplan/`. Her şey süreç içinde; ağ yok (R-1, manifestte INTERNET kaldırılır).

| İş | Nasıl | Sınır |
|---|---|---|
| Dinle | `DinleServisi` (Media3 `MediaSessionService`, mediaPlayback). Oynatıcı `KopruOynatici` (`SimpleBasePlayer`) motoru yönetmez; `CalmaKoprusu` üzerinden `AppViewModel`'in `CalmaDenetimi`'ne bağlanır. Sonraki/önceki = ±1 ölçü, özel düğme hız (%100→90→80→70). Ses odağı, kulaklık çıkınca durma ve Bluetooth düğmeleri Media3'ten. | Uygulama kaydırılınca (`onTaskRemoved`) çalma durur; kalınan ölçü `arka_plan` tercihlerine yazılır, eser oradan açılır. |
| Söyle | `KayitServisi` (microphone FGS). Yalnız kullanıcı Söyle'ye basınca ve `OnPlan.onde` iken başlar; sistem yeniden başlatırsa (eylemsiz Intent) mikrofon açmadan kapanır (`START_NOT_STICKY`, R-4). Bildirim sürekli, "Kaydı durdur" eylemi her zaman var. | Kayıt `ParcaliKayit` ile 5 sn'lik parçalarla `files/yarim-kayit/` altına yazılır (NUP2 biçimi, önce `.gecici`). Süreç ölürse açılışta "Yarım kalan çalışma" sorulur; `KayitYenidenOlcer` canlı perde döngüsünü çevrimdışı yeniden kurar ve sonuç ekranı açılır. |
| Ağır işler (K-043, K-044) | `AgirIsler` (genel altyapı) + `IsTurleri.kt` (türler) + `OmrIsci` (tek WorkManager `CoroutineWorker`, adı tarihsel; `setForeground`: Android 15+ mediaProcessing, eskilerde dataSync). Tek zincir (`agir-isler`, APPEND_OR_REPLACE), ağ kısıtı yok. Tür = adım listesi + adım işlevi (`AgirIsler.Tur`, `kaydet`): `omr` (oku, tempo), `kayit` (coz, ayir), `esle` (coz, esle), `parti` (coz, esle), `soyle` (olcum, oktav), `paket` (eser-i…, zip). X4 yeni bir tür olarak eklenir. Girdiler `files/agir-is/<id>/` altına kopyalanır; sonuç `sonuc.json`/`hata.json` atomik. "İş bitti" bildirimi iş kimliğini taşır (`Bildirimler.EK_AGIR_IS`), dokununca `AppViewModel.agirIsSonucunaGit`. | Adım kontrol noktası: ara çıktılar atomik (kayıpsız ikili, `IsKodlari`), sonra `adim-<ad>.tamam`; yeniden başlayan iş tamamlanmış adımı atlar (`adimlar.log`, `bellek.log`). OMR'de adım içinde porte kontrol noktası (`PorteOnbellegi`). İş kimliği iş kurulurken sabit; eser yazan işler eseri bu kimlikle yazar (idempotent). Söyle'de ses kaydı yoksa (hoparlör) model işi yok, puan önceki gibi görünüm modelinde. |
| Pil | `PilYardimi` (Ayarlar → "Arka planda kesintisiz çalışma"): izinsiz Intent ile uygulama ayrıntıları ya da pil iyileştirme listesi açılır (K-039). | |

Web: `web/src/medya-oturumu.ts` Dinle'de Media Session eylemlerini kaydeder; Söyle'de kaydetmez. Platform sınırları
`docs/PLATFORM-SINIRLARI.md`. Testler: `app` `ArkaPlanTest` ve `AgirIslerTest` (Robolectric), `androidTest` `ArkaPlanCihazTest` ve
`ArkaPlanSenaryoTest` (+ `scripts/arkaplan_senaryosu.sh`, `cihaz-testi.yml`), `web/tests/medya-oturumu.spec.ts`.

### v5 Kontrol çekirdek sözleşmesi (SABİT, 04.12.2026; ANA-TALIMAT-v5 §4)

`core/src/commonMain/kotlin/com/notauyumu/core/kontrol/KontrolSonucu.kt` — Android (F3) ve web (F4) yalnız bunu kullanır:
- Giriş: `KontrolMotoru.kontrolEt(KontrolGirdisi, ilerleme: (adim, oran) -> Unit): KontrolSonucu`. `KontrolGirdisi`: tek
  kanal ses + örnekleme, `Score`, eserId, parti, `KaynakTuru` (NOTA/REFERANS), isteğe bağlı referans ses, kullanıcının
  seçtiği başlangıç ölçüsü (yer bulunamadıysa), isteğe bağlı çalınan referans (`calinanReferans`, K-076: kayıt sırasında
  çalınan dosya; "neye göre kontrol"dan ayrı).
- Çıkış: `KontrolSonucu` (sürüm alanlı JSON: `json()` / `KontrolSonucu.json(metin)`), `YerSonucu.Bulundu(olcuBas,
  olcuSon, kayitBasSn)` ya da `Bulunamadi(neden)`; `KontrolNotasi` (durum DOGRU/HATALI/DEGERLENDIRILEMEDI, ton sonrası
  sapma cent/ms, `GriNeden`), `KontrolHatasi` (`HataTuru` PERDE/OKTAV/ERKEN/GEC/EKSIK_NOTA/FAZLA_NOTA, ölçü aralığı, yön,
  miktar, kayıttaki zaman — A/B dinleme bu zamanlarla), `GenelTon` (kayma cent, eğim cent/dk), `eslikNedeniyleGuvenilmez`
  (K-051). `dogruOrani` değerlendirilenler içinde; `degerlendirilemeyenOrani` ayrı.
- Değişiklik yalnız geriye uyumlu (alan ekleme); kırıcı değişiklikte `SURUM` artar ve okuyucu eski sürümü de okur.

### v5 Kontrol motoru (F2, 04.12.2026; ön-kayıt `docs/olcumler/v5-f2-onkayit.md`)

- `kontrol/SembolikKontrolMotoru.kt`: gerçek `KontrolMotoru` (S2 yolu). `Cikarim` (X4 A çıkarımı: 16 ms kare perdesi +
  bölütler + eşlik puanı) → yer (`SembolikHizalama.bul`; aralık SW, bulamazsa mutlak perde SW, z ≥ 2,0; başlangıç ölçüsü
  verildiyse atlanır) → parça parça doğrusal bükme → DP nota hizalaması → kararlı çekirdek perdesi → `TonKestirimi` →
  sınıflama (OKTAV > PERDE ≥ 30 c > ERKEN/GEC ≥ 100 ms; EKSIK, FAZLA ≥ 150 ms ve ≥ 150 c) → ardışık aynı tür+yön birleşir.
  Belirsiz → `DEGERLENDIRILEMEDI` + `GriNeden` (R-3). `Ayar` eşikleri dev'de seçildi (ön-kayıt Ek 1).
  Tur 2 (`docs/olcumler/v5-f2-tur2-onkayit.md`): ritim eşiği max(120 ms, 2,5 × kaydın σ̂) ± 20 ms bandı gri; oktav ötesi
  sapma (≥ 1350 c, oktav bandı dışı) gri; yerde kesik son nota aralığa girmez, ikinci geçişte bitiş çapalı bükme + DP,
  özdeş bölüm (ikinci aday ≥ 0,80 × puan, başka yazılı yer) → `Bulunamadi`. Kapalı kalanlar Y-43…Y-46.
- `kontrol/TonKestirimi.kt`: Huber (δ 25 c) doğrusal ton, bir-dışarıda; eğim ancak ≥ 20 sn ve ≥ 8 notada.
- `kontrol/EslikAlgisi.kt` (tur 3, `docs/olcumler/v5-f2-tur3-onkayit.md`): sesli karelerde kaydın şimdiki ve son 0,3 sn'deki
  kendi perdelerinin harmoniklerine (±70 c) uymayan ≥ 2 belirgin tepeli ("çok perdeli") kare payı; ≥ 0,08 →
  `eslikNedeniyleGuvenilmez` (yer bulunamasa da), notalar gri. Hedefe ve yazılı partiye bakmaz. Tur 1–2 enerji payı Y-47.
- `kontrol/KalintiTemizleyici.kt` (K-076 3c, `docs/olcumler/v5-sizinti-c-onkayit.md`): referans üstüne kayıtta kalan
  sızıntı. Kutu başına çok gecikmeli karmaşık toplu en küçük kareler (Ŷ, E = X − Ŷ) + doğrusal olmayan kalıntı ρ(k)·|Ŷ|²
  (ρ: güçlü sızıntı hücrelerinde |E|²/|Ŷ|² niceliği; R2: koristin yazılı partisinin harmonik bantları ρ'dan dışlanır) →
  temizlenmiş ses ve nota başına "korist / kalıntı" oranı (ölçülen perdenin harmoniklerinde; KL-NMF Y-62). Girdi ham ya da
  (a)/(b) çıktısı. Hiza (`ReferansHizasi`) üründe motorun `referansOnHizala` → `ReferansHizalama` (GCC parçaları) +
  `ReferansNotaEslemesi`; yer de aynı hizayı kullanır. `KontrolGirdisi.calinanHiza` yalnız ölçüm kâhini
  (`KONTROL_KALINTI_KAHIN=1`). Motor bayrağı `SembolikKontrolMotoru.Ayar.kalinti` (varsayılan null = kapalı, bit bit aynı):
  açıkken oran eşik altı nota gri (ESLIK), yer referans hizasından (korist susarken de; notalar SESSIZ/ESLIK gri), kayıt
  düzeyi eşlik kapısı yerine kalıntı gri > %10. Ölçüm `KontrolRefustuTest` + `KONTROL_REFUSTU_KALINTI=1`.
- **Ürün yolu (04.12.2026):** `kontrol/UrunKontrol.kt` → `UrunKontrol.motor()` = `SembolikKontrolMotoru` (varsayılan `Ayar`)
  + adım anahtarlarının Türkçe metni. Android `arkaplan/KontrolTuru.kt` `KontrolMotorlari.varsayilan` (ağır iş: WorkManager,
  `Dispatchers.Default`; ses `AudioDecoder` → `ses.f32`), web `KontrolWeb.kt` `webKontrolMotoru()` (`kontrol-isci.ts`
  Worker'ı). Perde izi iki platformda da çekirdeğin saf Kotlin SwiftF0'ı + X4 A (`Cikarim.sesten`); model APK/paket içinde,
  ağ yok. Sahte `OrnekKontrol` yalnız test/önizleme (`KontrolMotorlari.sahte`; Robolectric akış testleri sabit sesle).
- **Deneysel kapı (K-076, 06.12.2026):** ürün motoru `UrunKontrol.urun(KontrolAyari)`; `KontrolAyari.deneyselRefustu`
  (varsayılan false) kapalıyken referans hizalaması ve kalıntı temizleme kapalı, çalınan referans yok sayılır (0720c60 ile bit
  bit aynı: `RefustuEsitlikTest` altınları). Açıkken ürün hizası + R2-A e3 + tur 4 (i). Android: Kontrol sekmesi "Kontrol
  ayarları" anahtarı (`KontrolDurumu.deneyselRefustu`, SharedPreferences `kontrol`), "Kaydı alırken hangi kaydı çaldın?" yalnız
  açıkken; geçmiş kaydı `bilgi.json` `deneysel` → sonuç ekranında "Deneysel – doğrulama sürüyor". Web: anahtar yok (kapalı).
  Parti uygulamalardan hat kimliğiyle (`VoiceLine.id`) gelir; `yaziliNotalar` ad → parti adı → kimlik sırasıyla arar.
- **Referans üstüne kayıt (K-076 aşama 1, 05.12.2026):** `kontrol/ReferansHizalama.kt` (saf Kotlin, 8 kHz): 16 bantlı enerji
  eğrileriyle kaba yer (6 sn pencere, DAG zinciri; parçalı: duraklatma/geri sarma/atlama) → GCC-PHAT ince (1,5 sn, Lanczos
  ile saat oranına yeniden örnekleme, 3 tur, Theil–Sen saat oranı) → parça sınırı (bin başına aktarım kestirimli sızıntı
  kazancı, yarı yol eşiği) → GCC parçası olmayan ≥ 4 sn aralıkta kroma yedeği. `tara()`: ilk 60 sn hızlı denetim (öneri).
  `kontrol/ReferansNotaEslemesi.kt`: referans zamanı → nota zamanı (eserin kendi kaydı özdeş, başka dosya kroma alt dizi DTW).
  Motor: `KontrolGirdisi.calinanReferans` doluysa ve kayıt referansı içeriyorsa yer ve büküm bu yoldan (`Ayar.referansHizalama`);
  değilse eski yol bit bit aynı. Girdi: Android `KontrolDurumu` `Asama.CALINAN` + `KontrolScreen.CalinanSecimi`
  ("Kaydı alırken hangi kaydı çaldın?"), `KontrolTuru` çözümü/önerisi (`calinan.json`); web `#kontrol-calinan`,
  `kontrol-cagri.ts`, çekirdek `kontrolEtReferansla` / `calinanDuyuluyor`.
  Uçtan uca: commonTest `KontrolUctanUcaTest` (sentetik söylenmiş ses → ürün motoru), app `KontrolAkisTest.urunMotoru*`,
  web `kontrol.spec.ts` (sentetik WAV, `soylenmisKayit`).
- Varsayımlar: `KontrolNotasi.olcu` çalınma ölçüsü (tekrarlı formda açılmış); `GenelTon.kaymaCent` kayıt başında (t = 0);
  eşlik işaretinde yer ve ton bilgi olarak kalır. Ölçüm: `KontrolKulliyatTest` + `NotaDegerlendirme` (jvmTest; çıkarım
  önbelleği `core/build/kontrol-onbellek`, yalnız hız).

### v5 Kontrol (taslak; F0, 04.12.2026 — ürün kodu yok, K-049)

Araştırma ve gerekçeler: `docs/arastirma/v5-F0-KONTROL.md`. Aşağıdaki ekran ayrıntıları **varsayım**dır (GOREV-v5 §F:
arayüz ayrıntısı sorulmaz); F3/F4'te DEVIR'e "varsayım" olarak yazılır.

**Çekirdek (commonMain; Android ve web aynı kod)**

| Modül (önerilen yer) | Görev |
|---|---|
| `core/.../hizalama/Ozellik.kt` | Perde kroması (SwiftF0, tek sesli korist), spektral kroma (`NmfAyirma.spektrogram` taşınır; çok sesli referans), nota başı kanalı (X4 A `NotaBasi`) |
| `core/.../hizalama/AltDiziDtw.kt` | `ScoreAligner.align` motorunun taşınmışı: serbest baş/son, ölçü sınırında sıçrama (Kontrol'de geri sıçrama her ölçü başında), "notada yok" durumları, 12 aktarım, tempo düzgünlüğü; maliyet işlevi parametre. jvm `ScoreAligner` bunu çağıran sarmalayıcıya döner |
| `core/.../hizalama/YerBulma.kt` | Kaba ızgarada k aday, null dağılımı (ters/karıştırılmış nota), z/Δ/κ → `Bulundu(gecisler)` / `Bulunamadi` / `Ozdes(adaylar)` |
| `core/.../hizalama/SembolikHizalama.kt` | Aralık tabanlı Smith–Waterman (yedek ve ikinci görüş) |
| `core/.../hizalama/YerelCapalar.kt` | A3/A4 yerel yeniden hizalamanın taşınmışı (nota başı kanıtı NotaBasi) |
| `core/.../hizalama/SesSesHizalama.kt` | Referans ↔ korist perde eğrisi DTW'si (yol B) |
| `core/.../kontrol/TonKestirimi.kt` | Huber + parçalı doğrusal kayma, bir-dışarıda kestirim, eğim/adım/tavan sınırları |
| `core/.../kontrol/KontrolDegerlendirme.kt` | Nota başına ölçüm (Scorer, X5 kararlı çekirdek), iki kanıt birleşimi, "kaynak belirsiz" |
| `core/.../kontrol/HataSiniflama.kt` | Karar ağacı → `KontrolHatasi(tur, yon, kova, olcuBas, olcuSon, notaSayisi, deneme, …)`, gruplama |
| `core/.../kontrol/KontrolSonucu.kt` | Sonuç modeli + JSON codec (sürüm alanı); özet (doğru oranı, en çok hatalı 3 bölüm, genel ton, ritim sapması) |
| `core/.../kontrol/KontrolGecmisi.kt` | Aynı eserin kontrolleri; bölüm (ölçü aralığı) bazında ilerleme; önce/sonra |
| `core/.../ice/OggAyristirici.kt` | Yedek: Ogg sayfa/paket ayrıştırma (platform Opus çözücüsü açamazsa) |
| jvmMain `align/KontrolReferansHazirlik.kt` | Çok partili/piyanolu referans: X4 (C) `PartiVarligi` + X4 (B) `NmfAyirma` + X4 (A); yalnız Android |

**Android**

- **Giriş:** Alt gezinme çubuğu iki hedefli: "Çalış" (bugünkü Kitaplık → Eser → Dinle/Söyle) ve "Kontrol" (varsayım;
  bugün `Screen` enum'unda alt çubuk yok, `Screen.Kontrol`, `Screen.KontrolSonuc` eklenir). Eser sayfasında ayrıca
  "Kaydımı kontrol et" düğmesi (eser önceden seçili gelir).
- **Kontrol sekmesi:** üstte iki büyük düğme "Dosyadan seç" (`OpenDocument`, `audio/*`) ve "Şimdi kaydet" (yalnız
  kayıt, canlı gösterge yok; isteğe bağlı eşlik yalnız kulaklık takılıyken; R-4: kullanıcı başlatır, `KayitServisi`);
  altında geçmiş (eser başına gruplu kartlar: tarih, süre, doğru oranı, ölçü aralığı; kaydırınca sil → X1 onay + Geri al).
- **Paylaş → Nota Uyumu:** manifestte `SEND` için `audio/*` (ve `application/ogg`) eklenir; `MainActivity.handleIntent`
  ses türünü (`Sihirli.tani`) görünce Kontrol akışına yönlendirir. Dosya `IceGirisi` ile uygulama alanına kopyalanır
  (`files/kontrol/gelen/`), KVKK onayı yoksa önce onay. Ardından alt sayfa: **"Hangi esere göre kontrol edilsin?"**
  — (1) Kitaplıktan seç (son çalışılan eser en üstte, arama), (2) PDF ya da fotoğraf ekle (OMR ağır işi, sonra devam),
  (3) Referans ses ekle (hocanın kaydı; dosya seçici). Seçimden sonra **parti** (alt partiler dahil, X3; son parti
  önerili) ve kaynak (nota / referans / ikisi; ikisi varsa varsayılan referans, C2).
- **Analiz:** `AgirIsler` türü `KontrolTuru` ("kontrol"); adımlar `coz` (MediaCodec → `ses.f32`), `perde` (SwiftF0 +
  NotaBasi → `kareler.bin`), `kapi` (mn04; yalnız ses türü sınıflandırıcısı ortam sesi/eşlik görürse), `kaynak`
  (referans hazırlığı; referans kimliğiyle `files/kontrol/referans/<id>/` önbelleği; çok partiliyse X4 C/B), `hizala`
  (YerBulma + AltDiziDtw + YerelCapalar; `Bulunamadi` → iş "soru" sonucu ile biter: "başlangıç ölçüsünü seç", cevap
  yeni iş, çözümleme devralınır — K-044 parti kaydı sorusu düzeni), `degerlendir` (ton + Scorer + sınıflama →
  `sonuc.json`). İlerleme bildirimi; bitince "Kontrol bitti: Ölçü 9–24, 4 hata" bildirimi → sonuç ekranı. Söyle
  puanı öncelikli zincirde kalır (K-047 c).
- **Sonuç ekranı (`KontrolSonucEkrani`):** başlık özeti (doğru nota oranı, genel ton cümlesi, kayma varsa küçük çizgi
  grafik, ritim sapması); "Mutlak değerlendirme" anahtarı; porte görünümü (mevcut porte bileşeni; yalnız kaydın
  kapsadığı ölçüler; yeşil/kırmızı/gri, kırmızıda ↓/↑ ve "½" ya da cent); altında ölçü ölçü hata listesi (§4 şablonları;
  gri satırlar kısa neden). Satıra ya da kırmızı notaya dokun → **A/B**: önce doğrusu (referans ses dilimi; yoksa
  `Synth` ile nota sentezi), 300 ms ara, sonra koristin kaydı; "Tekrar dinle", "Yalnız benimki". Çoklu seçim →
  **"Bu bölümü çalış"**. Menüde "Bu sonuç yanlış" (X0 hata paketi; ses yalnız işaretlenirse) ve "Kaydı sil" (X1).
  Eşlikli kayıt ölçütü tutmazsa puan yerine "Eşlik nedeniyle sonuç güvenilir değil" (K-051), porte gri.
- **Bu bölümü çalış:** Dinle ekranı seçili ölçü aralığında döngü, hız %60/%75/%100 (WSOLA, K-012), karışım "yalnız
  partin" / "partin önde"; ardından "Bu bölümü yeniden kontrol et": Söyle (bölüm sınırlı) ya da "Şimdi kaydet"; sonuç
  önce/sonra iki sütun (bölüm doğru oranı, hata sayısı) ve geçmişe bölüm kaydı.
- **Geçmiş:** `files/kontrol/<eserId>/<kontrolId>/{kayit.<uzantı>, sonuc.json}`; kitaplık listesinde eser başına
  "son kontrol" rozeti (varsayım). Bölüm ilerlemesi: aynı ölçü aralığını kapsayan kontrollerin doğru oranı zaman çizgisi.
- **Metinler:** `res/values/strings_kontrol.xml`; hata türleri `KontrolHatasi` → anahtar.

**Web**

- Kitaplık üstünde "Kontrol" sekmesi (varsayım): dosya seç + sayfaya sürükle bırak + "Şimdi kaydet"; eser seçimi
  yalnız yüklü paketlerden (PDF yok → "Notayı telefonda hazırla ya da paket olarak aç"); referans ses dosyası eklenebilir
  (tek parti; çok partiliyse paket hazır ayrılmış parti taşımıyorsa dürüst ileti).
- Analiz `web/src/kontrol-isci.ts` (Web Worker; adım sırası Android ile aynı; ilerleme iletisi; ağırlıklar ana iş
  parçacığında okunup aktarılır, `x2-isci.ts` düzeni). Sekme kapanırsa iş kaybolur (ileti: "Analiz sürerken sekmeyi
  kapatma"); yarım adım IndexedDB'ye yazılmaz (varsayım).
- Sonuç ve A/B `web/src/kontrol.ts`; geçmiş IndexedDB `kontroller` deposu (kayıt + sonuç; X1 Geri al düzeni);
  metinler `M.kontrol`. **Uygulanan (F4/F5):** geçmiş `kv` deposunda (`kontrol-dizin`, `kontrol|<id>`; ses saklanmaz), hesaplar
  `kontrol-tur.ts`, motor kapısı `KontrolWeb.kt`; Android geçmiş hesapları `core/.../kontrol/KontrolGecmisi.kt`. Ogg Opus çözülemezse yedek wasm çözücü dinamik import (yalnız gerekince).
- Web'de olmayanlar (öneri, karar ana oturumda; araştırma §6): OMR, çok partili ayırma/parti tanıma, Basic Pitch oktav
  ikinci görüşü, 3gp/AMR.

**Testler (taslak):** commonTest `YerBulmaTest`, `AltDiziDtwTest`, `TonKestirimiTest`, `HataSiniflamaTest`,
`SesSesHizalamaTest`, `OggAyristiriciTest`, `KontrolKabul1..5Test`; jvmTest `KulliyatKontrolTest` (külliyat, kuyruktan),
`KontrolKabul3Test`; app `KontrolAkisTest`, `PaylasKontrolTest`, `SonucEkraniTest`, `BuBolumuCalisTest`,
`AgirIslerTest.kontrolTuru`; androidTest `ArkaPlanSenaryoTest` (ekran kapalı kontrol), `IceIntentTest` (SEND audio);
web `kontrol-*.spec.ts`; `IceFuzzTest` yeni giriş yolları.
