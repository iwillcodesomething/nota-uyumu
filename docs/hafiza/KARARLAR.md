# Teknik kararlar

Her karar: bağlam → karar → gerekçe / ölçüm. Yeni kararlar sona eklenir.

## K-001 — homr 566 modellerinin kaynağı (30.11.2026)

- **Bağlam:** homr, 566 checkpoint'ini sürüm sayfasından kaldırdı (`encoder/decoder_pytorch_model_566-…zip` → 404). CI bu yüzden kırıldı.
- **Karar:** `scripts/homr_modelleri.sh` önce upstream'i dener; yoksa bu deponun yayımlanmış v2.2.15 APK'sından `assets/homr/*.onnx` dosyalarını çıkarır. İki yolda da `.onnx` SHA-256 değerleri (`ab4135c1…`, `c6075364…`) birebir doğrulanır.
- **Gerekçe:** Aynı dosyalar, aynı lisans (AGPL-3.0), ek maliyet ve repo yazma işlemi yok. Ölçüm: APK'dan çıkarılan iki dosyanın hash'i betikteki beklenen değerlerle eşleşti.
- **Not:** 617 modeline geçiş ayrı bir karar (bkz. `docs/OMR-ARASTIRMA.md`).

## K-002 — Çalışma dalı (30.11.2026)

- **Bağlam:** Görev `koro-v1` dalını öneriyor; bu bulut ortamı yalnızca `ccr-c625953d-t56843` dalına push izni veriyor.
- **Karar:** Çalışma `ccr-c625953d-t56843` dalında yürür; `main`'e PR ile gidilir. CI bu dalda da tetiklenir.

## K-003 — Yerel derleme ortamı (30.11.2026)

- Android SDK (platform 35, build-tools 35.0.0) `dl.google.com`'dan `/opt/android-sdk`'ya kuruldu; ağ izni için kişisel "nota-uyumu" bulut ortamı oluşturuldu.
- Maven Central geçici hız sınırı verdiğinde, derleme doğrulaması GitHub Actions'a bırakılır; sınır aşılmaya çalışılmaz.

## K-004 — Koro Paketi biçimi: zip + kendi JSON'umuz (30.11.2026)

- **Karar:** `.nuk` = zip; `paket.json` manifest + eser başına `nota.json` (uygulamanın iç modeli) + isteğe bağlı MusicXML, ses, sayfa görüntüsü. Ayrıntı: `docs/PAKET-BICIMI.md`.
- **Gerekçe:** MusicXML tek başına yetmiyor: kayda göre esnetilmiş zamanlama (nota + kayıt hizalaması) ve tekrarların açılmış hâli MusicXML'de kayıpsız taşınamaz. `nota.json` bunu birebir taşır; MusicXML yalnızca MuseScore'da açmak için eklenir.
- **Bağımlılık yok:** JSON okuyucu/yazıcı ~150 satır, ortak Kotlin kodu; aynı kod Android'de ve tarayıcıda çalışır. Ölçüm: gidiş-dönüş testleri (`PaketTest`, `CommonCoreTest`, Playwright) bayt bayt aynı çıktı veriyor.

## K-005 — Kotlin Multiplatform sınırı (30.11.2026)

- **Ortak (`commonMain`, JVM + JS):** `Model`, `Pitch`, `Yin`, `PitchTracker`, `Scoring`, `Synth`, `paket/*` (JSON, manifest, nota kodlayıcı, MusicXML yazıcı), `edit/ScoreEditor`.
- **Yalnız JVM (`jvmMain`):** `MusicXmlParser` (JVM DOM'una bağlı; web paket JSON'unu okuduğu için gerekmez), `omr/*`, `transcribe/*`, `align/*` (ONNX Runtime ve büyük modeller; web oynatıcı eser hazırlamaz), `PaketZip` (java.util.zip; web'de fflate).
- **JS hedefi:** `js(IR)`, ES modülü + TypeScript tanımları; `@JsExport` cephesi `core/src/jsMain/.../WebCore.kt`. Web'e yalnızca metin, sayı ve tip dizileri geçer.
- **wasmJs yerine js:** iOS Safari 16'da WasmGC yok; js hedefi tüm iPhone'larda çalışır.

## K-006 — Paketteki ses: AAC (.m4a) (30.11.2026)

- **Karar:** Çalışma sesi pakete AAC-LC, 22,05 kHz mono, 48 kbit/sn olarak girer (Android `MediaCodec`).
- **Gerekçe:** AAC iPhone Safari, Android Chrome ve masaüstü tarayıcılarda `decodeAudioData` ile çözülür. Opus, eski iOS sürümlerinde (16 öncesi) güvenilir değil. 4 dakikalık kayıt ≈ 1,4 MB; WhatsApp sınırının (100 MB) çok altında.

## K-007 — Web arayüzü: TypeScript + Vite, çerçevesiz (30.11.2026)

- **Karar:** Görev tanımının önerdiği yol: TypeScript + Vite, sade DOM, Web Audio. Compose Multiplatform Web seçilmedi.
- **Gerekçe:** Compose for Web (Wasm) iOS Safari'de WasmGC ister (Safari 18.2+); koristlerin bir kısmı daha eski iOS kullanır. Ayrıca indirme boyutu birkaç MB'tır; bu arayüz ~60 KB (+ Kotlin çekirdeği). Ölçülmeden seçilmedi; ölçüm için iPhone gerekir, bkz. `docs/CIHAZ-KONTROL.md`.
- **Mikrofon:** `AudioWorklet` blokları ana iş parçacığına gelir, perde Kotlin `PitchTracker` (Android ile aynı YIN ayarları) ile bulunur. `pitchy` kullanılmadı; aynı algoritmanın iki uygulaması sonuçların platforma göre farklılaşmasına yol açardı (bkz. `docs/OMR-ARASTIRMA.md` §7).
- **Eşlik:** Seçilen aralık Kotlin sentezleyiciyle tek seferde 22,05 kHz'te üretilir ve `AudioBuffer` olarak çalınır (4 dk ≈ 21 MB bellek). Tempo değişince yeniden üretilir; perde korunarak kayıt hızlandırma (SoundTouch) v1'de yok: kayıt yalnız %100 tempoda çalar (Android ile aynı davranış).

## K-008 — Web'de kulaklık algılama (30.11.2026)

- Tarayıcılar kulaklık takılı olup olmadığını söylemez. Android'deki otomatik davranış yerine "Kulaklık takılı" anahtarı var; kapalıyken söylerken kendi partin çalmaz (mikrofon kendi partini duyup "doğru" sanmasın).

## K-009 — Service worker elle yazıldı (30.11.2026)

- Workbox/vite-plugin-pwa yerine 30 satırlık bir service worker; derleme dosya listesini içine yazar. Gerekçe: bağımlılık ve sürüm riski yok, davranış tamamen okunabilir. Eserler service worker önbelleğinde değil IndexedDB'de; uygulama güncellense de eserler kalır.

## K-010 — homr modelleri kalıcı sürümde (30.11.2026)

- **Karar:** homr 566 kodlayıcı/çözücü ONNX dosyaları bu deponun `homr-modelleri-566` GitHub sürümüne yüklendi (`.github/workflows/modeller-surum.yml`). `scripts/homr_modelleri.sh` önce oradan indirir, SHA-256 doğrular; olmazsa homr'un kendi sürümüne düşer.
- **Gerekçe:** Üçüncü tarafın sürüm sayfası değişirse CI ve APK derlemesi kırılmasın. Dosyalar AGPL-3.0; kaynak ve lisans `THIRD_PARTY_NOTICES.md`'de.

## K-011 — Porte rolü ve parti eşleme (30.11.2026)

- **Sorun:** Porteler sistemdeki sırasıyla partiye bağlanıyordu; piyano sağ eli "ses partisi" sayılıyor, solo porte girince partiler kayıyordu (J'entends %70,4, eşleme %58,5).
- **Karar:** (1) Rol: portelerin ölçü çizgisiyle birbirine bağlı olması (piyano iki portesi bağlı, koro porteleri genelde ayrı), anahtar (Sol + Fa) ve akor oranı birlikte değerlendirilir; bir eserin herhangi bir yerinde piyano bulunduysa yalnız iki porteli piyano sistemleri de piyanodur. (2) Eşleme: ana partiler en sık görülen sistem düzeninden; her sistemin ses porteleri sıra koruyan dinamik programlamayla (anahtar uyuşmazlığı 10, ortalama perde farkı/6, akor oranı farkı ×1,5) bu şablona bağlanır. Fazla porte (solo, küçük grup) ayrı parti olur ve sistemler arası süreklilikle izlenir. (3) Geç başlayan porte ölçüleri sağa hizalanır.
- **Sonuç:** J'entends %100 (eşleme %100), Viva La Vida %98, Brahms %97,7, Bisiklet %99,3; piyano ses partisi sayılması 0. Yanlış sınıflanırsa düzeltme ekranında "Bu porte piyano eşliği / ses partisi" düğmesi var.
- **Eşlik çalma:** Piyano `partName = "Piyano"` ile işaretlenir, söylenecek partiler listesinde yoktur, ayrı ses düzeyiyle (varsayılan %30) isteğe bağlı çalar ve puanlamaya girmez.

## K-012 — Perdeyi bozmadan yavaşlatma: WSOLA, ortak Kotlin (30.11.2026)

- **Karar:** Zaman esnetme ortak çekirdekte (`TimeStretch`, WSOLA: 46 ms pencere, benzerlik araması 4× seyreltilmiş sinyalde). Android ve web aynı kodu kullanır. Web, hız için kaydı önce 22,05 kHz'e indirir (`OfflineAudioContext`).
- **Neden SoundTouch/Rubber Band değil:** Rubber Band GPL (AGPL ile uyumlu ama boyut ve yerel derleme yükü); SoundTouch LGPL C++ (Android'de NDK, web'de ayrı Wasm). Koro sesi için WSOLA yeterli; 4 dk ses web'de 1,0–1,4 sn'de esnetiliyor.
- K-007'deki "kayıt yalnız %100 tempoda çalar" sınırı kalktı.

## K-013 — Tempo haritası: hizalama + başlangıç tepesine oturtma (30.11.2026)

- **Karar:** Ses kaydı notaya DTW ile hizalandıktan sonra (`ScoreAligner.retime`), her nota başlangıcı kayıttaki Basic Pitch başlangıç tepesine (±150 ms) oturtulur. Tepeler, eser ve kayıt zamanında artan en uzun tutarlı zincirle çapa yapılır (açgözlü seçim tek hatalı tepede sonraki çapaları da düşürüyordu); ölçü ve vuruş zamanları çapalar arasında doğrusal yeniden eşlenir. Tempo haritası paket biçiminde ölçü ve vuruş zamanları olarak saklanır (`docs/PAKET-BICIMI.md`).
- **Ölçüm (sentetik, rubato + ritardando + 2 sn fermata):** medyan 77 → 6 ms, %95 153 → 13 ms, fermata sonrası 148 → 8 ms. Gerçek kayıtla ölçüm, kayıt verilince yapılacak.
- **Puanlama:** rubato toleransı 150 ms: nota sınırına yakın, komşu notada kalan ses hata sayılmaz.

## K-014 — Görsel kimlik: tek token kaynağı, aydınlık + karanlık (30.11.2026)

- **Karar:** `tasarim/tokens.json` → `scripts/tasarim_uret.py` → web `tokens.css` ve Android `Tokens.kt`. Yazı tipi Atkinson Hyperlegible Next (SIL OFL), Türkçe alt kümesi gömülü. Tema sistem ayarını izler. Ayrıntı ve önce/sonra: `docs/TASARIM.md`.
- **Gerekçe:** İki platformun ayrı ayrı elle renklendirilmesi kayıyordu; tek kaynak hem tutarlılığı hem kontrast denetimini (`scripts/kontrast.py`) mümkün kılıyor.

## K-015 — Otomatik gecikme ölçümü (30.11.2026)

- **Karar:** Gecikme, söyleme sırasındaki zincirin aynısıyla ölçülür: çalma motoru 8 bip çalar, mikrofon aynı perde algılayıcıyla dinler; bip başlangıçlarıyla duyulma anlarının medyanı gecikme telafisi olur. Tutarsız ölçümde sonuç yazılmaz. Hesap ortak çekirdekte (`GecikmeOlcumu`), Android ve web aynı.
- **Gerekçe:** Ayrı bir "tık + çapraz ilinti" ölçümü yalnız donanım gecikmesini bulurdu; telafinin düzelttiği şey ise algılayıcı gecikmesi dâhil toplam kaymadır.

## K-016 — Paket uzantısı `.notauyumu` (30.11.2026)

- **Sorun:** Koristler WhatsApp'ta ".NUK" türünde bir belge görüyor, ne olduğunu ve neyle açılacağını bilmiyordu.
- **Karar:** Yeni paketler `.notauyumu` uzantısıyla üretilir; WhatsApp belge balonunda tür "NOTAUYUMU" görünür. Paketle birlikte gruba iki platform için adım adım açma metni gider. Uygulama ve web dosyayı uzantıya değil içeriğe (zip imzası + `paket.json`) bakarak tanır; `.nuk`, `.zip` ve uzantısız dosyalar da açılır.
- **Neden `.zip` değil:** iPhone'da Dosyalar `.zip`'e dokununca arşivi kendiliğinden açıp klasöre çeviriyor; koristin seçeceği dosya kayboluyor. Web'deki dosya seçicide `accept` kullanılmıyor, çünkü iPhone tanımadığı uzantıları o listede gri gösterip seçtirmiyor.
- **Test:** Playwright (Chromium + WebKit): `.notauyumu` (tür bilgisi boş, iPhone Dosyalar gibi), `.nuk` (octet-stream), WhatsApp adlandırmasıyla `.zip`. Emülatör: WhatsApp gibi content:// + octet-stream ile VIEW/SEND, uygulamanın seçilebilir olduğu ve paketin kitaplığa girdiği.

## K-017 — Hoparlörle puanlama: hangi katmanlar ürüne girdi (01.12.2026)

- **Karar:** Ürün zinciri 2.1 (kendi parti çalmaz, sentez tınısı tasarlandı) + 2.2 (kalibrasyon) + 2.3 (ham mikrofon) + 2.5 (hedefi bilen perde, oktav adaylarıyla). 2.4 yankı silici (PBFDAF) yazıldı, ölçüldü, **ürüne bağlanmadı**: 2.5'in üstüne eklendiğinde hiçbir koşulda iyileştirmedi, yüksek seste haksız cezayı artırdı (`docs/HOPARLOR.md`, katman tablosu). Platformun konuşma yankı engelleyicisi kapalı.
- **Puan vermeme (2.9):** Kalibrasyon gürültülü ortam ya da "yüksek ses + yankılı salon" bulursa, ya da söylerken ses yolu değişirse o oturumda puan verilmez, canlı perde çalışma modu olarak sürer ve neden söylenir. Kural tek yerde: `Kalibrasyon.Sonuc.puanYok`.
- **Web'de iş parçacığı:** AudioWorklet mikrofonu yakalar; değerlendirme (ortak Kotlin çekirdeği) sayfa iş parçacığında, worklet'in gönderdiği bloklarla çalışır. Çalma önceden üretilmiş tampondan yapıldığı için analiz sesi takıltmaz. Çekirdeği worklet kapsamına taşımak paket boyutunu iki kez yükler ve iOS'ta worklet içinde Kotlin/JS çalışma zamanı denenmedi. Ölçülen yük: işlem/ses oranı 0,06 (Chromium, test makinesi); Android emülatörde 0,019, JVM'de 0,006.

## K-018 — Oktav farkı varsayılan olarak hata (01.12.2026)

- **Karar:** Partisini bir oktav aşağıda ya da yukarıda söyleyen korist, varsayılan ayarda "yanlış" alır ve "bir oktav aşağıda/yukarıda söyledin" uyarısını görür. Ayarlardan "Oktav farkını affet" açılabilir (ör. bir erkek, kadın partisini çalışırken).
- **Gerekçe:** Koroda partinin kendi oktavında söylenmesi esastır. Oktavı affetmek yanlış öğrenmeye yol açar: korist provada da aynı oktavda söyler ve armoni bozulur (GOREV-3-EK §1.4).
- **Geçiş:** Eski sürümlerde ayar varsayılan olarak "affet" idi ve kaydedilmiş ayarlarda bu değer duruyordu. Eski değer okunmaz (Android `octave2` anahtarı, web `ayarSurumu: 2`). Böylece güncelleme sonrası herkes yeni varsayılanla başlar, isteyen ayarı yeniden açar.

## K-019 — Form işaretleri: uygulamada yazı okuma yok, düzeltme form düzenleyiciyle (01.12.2026)

- **Karar:** Telefonda form, homr çıktısı ve görüntüden simge bulmayla okunur. "D.S.", "Fine", "To Coda" gibi yazılı işaretler için telefona yazı okuma (Tesseract4Android) eklenmez. Okunamayan işaret, eser hazırlarken form düzenleyiciyle düzeltilir.
- **Gerekçe:** Yazı okuma yerel ölçümde 45 işaretten 3'ünü ek olarak buluyor (41 → 44). Bunun için APK'ya yaklaşık 20–30 MB kitaplık ve dil verisi eklenirdi. Form zaten eser başına bir kez, şef tarafından ve sade cümleyle gösterilerek kontrol ediliyor; düzenleyiciyle düzeltme birkaç saniye sürer.
- **Yeniden değerlendirme:** Cihaz testinde (CIHAZ-TESTI-20DK 1.3) formu düzeltmek sık gerekiyorsa telefona yazı okuma eklenir.

## K-020 — "Doğru söylenmiş kayıt" ölçümü hakemden geçen notalarda (01.12.2026)

- **Karar:** Gerçek kayıtlarla puanlama ölçütleri yalnız kaydın notaya uyduğu doğrulanmış notalarda hesaplanır (GOREV-3-EK §1.3). Hakem, yazılı perdenin kayıttaki harmonik enerjisine bakar; perde ölçerden bağımsızdır. Sınıflar: uyuyor, okuma hatası, hizalama hatası, kaydı söyleyenin sapması, düzenleme farkı, belirsiz.
- **Gerekçe:** Referans kayıtlar insan sesi ve hatasız değil. Hatalı referansa göre ayar yapmak sistemi bozar. Hakem ölçerden bağımsız olduğu için "ölçer yanıldı" ile "kaydı söyleyen farklı söyledi" ayrılır (ör. Kızılcıklar Soprano kaydında arka planda bas partisi duyuluyor; ölçer ona kayıyor, şarkıcı doğru söylüyor).
- **Eşikler:** yazılı perde, ±7 yarım ses içindeki en güçlü perdenin en az %70'i kadar güçlüyse "uyuyor"; en güçlü aday notaların ortanca düzeyinin %15'inden zayıfsa "belirsiz". Eşik, temiz kayıtta (Bisiklet Bas) notaların %98'ini "uyuyor" sayacak biçimde seçildi.

## K-021 — Form düzenleyici yalnız Android'de, web formu gösterir (01.12.2026)

- **Karar:** Tekrar, dolap, segno, Coda, D.S./D.C. ve Fine işaretleri Android'deki "Formu düzelt" ekranında düzeltilir. Düzeltilen form `kaynak: "kullanici"` ile esere ve Koro Paketi'ne yazılır. Web oynatıcı formu sade metinle ve çalınma sırasıyla gösterir, bu sırayla dinletir ve puanlar; formu değiştirmez.
- **Neden web'de düzenleyici yok:** Web oynatıcı eser hazırlamaz (K-005); paket açar, paket üretmez ve kimseye geri göndermez. Bir koristin telefonunda yapılan düzeltme şefe ve öbür koristlere ulaşmaz; aynı paketle herkes başka sırayla çalışır ve sonuç kartları karşılaştırılamaz. Form, paketi hazırlayan şefin işidir. Web'de yanlış görülen formu korist şefe söyler, şef Android'de düzeltip paketi yeniden gönderir. Web ekranı da bunu söyler.
- **Çalınma sırası:** Android ve web, dinleme, söyleme ve puanlamada `Score.formaGoreAc` ile açılmış eseri kullanır. Ölçü aralığı seçimi bu sıradadır (tekrarlanan ölçü listede birden çok kez görünür). Kayda göre zamanlanmış eserde ölçüler zaten kayıttaki sırada açıktır; orada form gösterilmez, düzeltilmez.
- **D.S./D.C. sonrası tekrarlar:** Seçim yoksa çalma baskı kuralıyla yapılır (dönüşte tekrar yok, son dolap), kayıt hizalaması iki yorumu da dener. Kullanıcı düzenleyicide seçtiyse (`donusteTekrar`) çalma ve hizalama yalnız onu kullanır.
- **Denetim:** Tutarsız form kaydedilmez (tekrar başından sonra tekrar sonu yok, tekrarsız dolap, segnosuz D.S., Coda'sız "Coda'ya git" vb.). Kurallar çekirdekte (`FormDuzenleyici.denetle`), metinler `strings.xml`'de.
- **Parti kayıtları:** Ayrı parti kayıtları çalınma sırasına göre yerleştirilir. Form değişince eski yerleşim tutmaz; kayıtlar kaldırılır ve kullanıcıya yeniden eklemesi söylenir.

## K-022 — Hoparlör modunda gerçek sese göre eşikler ve sert sınır eğrisi (01.12.2026)

- **Karar:** Hoparlörle söylemede (kulaklıksız) hedefi bilen perde ölçerin iki eşiği gerçek korist sesine göre gevşetildi: tabana göre kanıt 15 → 10 dB, alt harmonik bütünlüğü %75 → %50. Puanlamada hoparlör modunda sert sınır eğrisi kullanılır: tolerans (35 cent) ile iki katı (70 cent) arasında puan doğrusal olarak 0'a iner, 70 cent ve üstü yanlış. Kulaklıkla çalışmada PUANLAMA.md'deki yumuşak sınır (35–80 cent) geçerli.
- **Gerekçe (ölçüm):** Gerçek Bisiklet Bas sesiyle, sentezlenen öbür partiler hoparlörden çalarken eski eşikler doğru söylenen notaların çoğunu "ses yok" sayıyordu (sessiz odada haksız ceza %16,7). Yeni eşiklerle %2,7. Puanlama sözleşmesindeki yumuşak sınır (01.12, K-018 ile aynı gün), hedefi bilen ölçerin büyük sapmaları küçük ölçmesi yüzünden sentetik deneyde yanlışı doğru saymayı %0'dan %10–16'ya çıkarmıştı; sert eğriyle yeniden %0. Sentetik deney (6 koşul, gerçekçi dağılım): haksız ceza %0, yanlışı doğru %0, puan farkı %95 ≤ 4,3. Gerçek sesle yanlışı doğru sayma bütün koşullarda %0.
- **Açık kalan (ENGEL):** gerçek sesle orta ve yüksek hoparlör sesinde haksız ceza %11–39. Üç deneme yapıldı (eşikler, eğri, kanıt payı); sayısal oda modeli gerçek odayı tam temsil etmeyebilir. Sonraki adım: iki cihazlı gerçek test (CIHAZ-TESTI-20DK §3) ve gerekirse kalibrasyonun "puan verme" eşiğini daraltmak.

## K-023 — Hoparlörle söylemede, koristin sesi telefonun yankısından güçlü değilse puan gösterilmez (01.12.2026)

- **Karar:** Hoparlör oturumunda her karede (söylenmesi gereken nota varken) mikrofon gücünün beklenen yankı gücüne oranı ölçülür (80 Hz – 5 kHz). Oturum sonunda bu oranın medyanı 0 dB'nin altındaysa puan gösterilmez; uygulama "Telefonun sesi senin sesinden yüksek geldi, puan verilmedi. Telefonun sesini kıs ya da kulaklık tak." der. Kalibrasyondaki kapı (gürültülü oda, yankılı salonda yüksek ses) olduğu gibi kalır. Kulaklıkta kapı açıktır.
- **Gerekçe (ölçüm):** K-022'den sonra gerçek sesle orta ve yüksek seste haksız ceza %14–59 kalmıştı ve ürün bu koşullarda puan veriyordu (UYUM #196 ihlali). Kalibrasyon yalnız yankıyı ölçer, koristin ne kadar yüksek söylediğini bilmez; haksız ceza ise tam bu orana bağlı. Ölçülen oran (dB): sessiz oda +1,1…+5,3 (sentez, 4 parti), +4,7 (gerçek ses); orta ses −1,0…−2,9 ve −1,8…−2,2; yüksek ses −3,3…−4,8. 0 dB eşiği bütün koşulları ayırıyor. Ölçülen oran gerçek düzeyin 6–10 dB altındadır (beklenen yankı tepe tutucuyla fazla tahmin edilir); eşik bu ölçülen birimde seçildi. Sonuç: puanın gösterildiği koşullarda haksız ceza en kötü %38,9 → %2,7, puan farkı 17,7 → 1,4, kapsama %89,1 → %92,2; yanlışı doğru sayma %0 olarak kaldı.
- **Bedel:** sentetik deneyde orta seste haksız ceza %0'dı; o koşullarda da artık puan verilmiyor. Bu bilerek seçildi: gerçek sesle orta seste ceza yüksek. İki cihazlı gerçek testte (CIHAZ-TESTI-20DK §3) oran cihaz günlüğüne `korist_yanki_db` olarak yazılır; eşik o ölçümle yeniden değerlendirilir.
- **Test:** `HoparlorKapisiTest` (aynı oda, korist +16 dB → kapı açık; −6 dB → kapalı).

## K-024 — Hoparlörle puanlama kapatıldı, yerine "Eşliksiz söyle" (01.12.2026)

- **Karar:** Kulaklık olmadan, uygulama hoparlörden çalarken puan verilmez. Hoparlör modunun kodu (kalibrasyon, hedefi bilen değerlendirici, K-022 eşikleri, K-023 kapısı) silinmedi, deneysel bir bayrağa alındı: varsayılan kapalı, arayüzde yok (Android `HoparlorDeneysel.acik`, web `localStorage['nu-hoparlor-deneysel'] = '1'`). Bayrak açıkken eski davranış döner; ölçüm ve deney için durur.
- **Yeni akış:** Kulaklık takılı değilse Söyle iki seçenek sunar: `Kulaklık tak` (takınca kulaklıklı oturum başlar) ve `Eşliksiz söyle`. Eşliksiz söylerken ön sayımda yalnız kendi partinin ilk notası çalar (istenirse öbür partilerin o andaki notalarıyla akor), sonra uygulama tamamen susar. Tempo ekranda yanıp sönen vuruş noktalarıyla verilir; hareket azaltma tercihinde yanıp sönme yerine sabit gösterge ve "Vuruş 2 / 4" metni. Mikrofon yalnız koristi duyar; puanlama kulaklıklı yolla aynıdır (aynı tolerans, sert sınır yok).
- **Kulaklık algılama:** Hoparlör kalibrasyonu (sweep) kalktığı için Android'de çıkış aygıtlarının türünden karar verilir (kablolu, USB, Bluetooth kulaklık, işitme cihazı: takılı; yalnız telefon hoparlörü ya da dış hoparlör: yok; türü belli olmayan çıkış ya da boş liste: belirsiz, kullanıcıya sorulur). Kural `core` içinde (`KulaklikAlgilama`). Tarayıcı kulaklığı güvenilir algılayamaz: web her seferinde sorar.
- **Gerekçe:** Ekrem'in S25+ üzerindeki gerçek testi (v2.4.211): "Uygulama kendi sesini duyuyor, puan anlamsız". Ölçümler de aynı yönde: gerçek sesle orta ve yüksek hoparlör sesinde haksız ceza %11–39 (K-022, ENGEL); K-023 kapısı bu koşullarda puanı gizledi ama bu kez kullanıcı çoğu oturumda puan alamıyordu. Kulaklıksız puanı güvenilir kılmanın ölçülmüş bir yolu yok; eşliksiz söylemede mikrofona uygulamanın sesi hiç girmez.
- **Test:** `EsliksizTest` (JVM: düzenleme yalnız başlangıç notası/akor, sonrası tam sessiz; sahte söyleyişle normal puan), `web/tests/esliksiz.spec.ts` (Playwright: hoparlör seçeneği yok, ses çıkışı başlangıçtan sonra 0, sahte mikrofonla puan, hareket azaltma), emülatör `UcuncuUcTest.t18_esliksizSoyleUctanUca` (enjekte ses).

## K-025 — Hedefi bilen perde ölçer kulaklıklı ve eşliksiz söylemede varsayılan (02.12.2026)

- **Karar:** Perde kararı YIN ile hedefi bilen ölçerin (`HedefliAkis`, `core`) birleşimidir; Android (`PracticeEngine`), web (`ses.ts`) ve gerçek kayıt ölçümü (`GercekPuanTest`) aynı kodu kullanır. YIN'in ölçtüğü perde hedefe ya da oktavına 150 centten yakınsa YIN geçerli. Değilse o anki hedef notanın harmonik bantlarında kanıt aranır; notadan bilinen öbür partilerin o anki perdelerinin ilk 6 harmoniğiyle çakışan bantlar sayılmaz. Hedefte ses bulunursa o perde, güvenle ses yoksa YIN'in ölçümü (yanlış söyleyiş hata olarak görünür), yeterli serbest bant kalmazsa "değerlendirilemedi" (puana katılmaz).
- **Gerekçe:** Alıştırma kayıtlarında YIN öbür partilere kayıyordu: ölçüm belirsizliği Soprano ve Bas'ta 15 centin üstündeydi. Hedefli ölçerle dört kaydın hepsinde ≤ 15 c (GERCEK-TEST-SONUCLARI, Görev 5). Saf hedefli ölçer değerlendirilemeyen oranını %32–50'ye çıkardığı ve oktav hatalarını kaçırdığı için YIN ile birleştirildi.
- **Kapsam dışı:** Hoparlör deneysel modu kendi hedefli değerlendiricisini kullanır (K-024). `OLCER=yin` ölçümde eski ölçeri seçer.

## K-026 — Aynı perdeli notaları birleştirme kuralı değişmedi (02.12.2026)

- **Karar:** Bağ okunduktan sonra (T10) "aralıksız ardışık aynı perdeli notalar tek birim" kuralı yalnız bağ ve legato işaretli notalarla sınırlanmadı.
- **Gerekçe:** Denendi, ölçüldü, geri alındı: Bisiklet Bas haksız ceza %0 → %1,0, Kızılcıklar Soprano %11'e çıktı. Koristler yazılı bağ olmasa da aynı perdeyi kesmeden söylüyor; ayrı ayrı puanlamak haksız ceza üretiyor.

## K-027 — Hoparlör e2e testleri ayrı, zorunlu olmayan işte (02.12.2026)

- **Karar:** `@deneysel` etiketli Playwright testleri (deneysel hoparlör modu) zorunlu `build` işinden çıkarıldı, `deneysel` işinde (`DENEYSEL=1`, hata işi kırmaz) koşar. WebKit tekrar işi de aynı testleri 10 kez koşar.
- **Gerekçe:** Bu testler WebKit'te 50 koşuda 3 kez kararsız düştü; kod K-024'ten beri kullanıcıya kapalı. Ürünün kullandığı yolların (kulaklıklı, eşliksiz, onay) testleri zorunlu işte kalır.

## K-028 — Şarkı sözü okuma deneysel kalır (Ekrem, 02.12.2026)

- **Karar:** PDF'ten şarkı sözü okuma (`SozOkuyucu`, Görev 5 T11, hece–nota eşleme %88,1) uygulamaya bağlanmaz, deneysel kalır. Doğruluk ≥ %95'e ulaşırsa yeniden değerlendirilir; karar yine Ekrem'de.
- **Gerekçe:** Yanlış eşlenen hece melizma birimlerini (Scorer.birimler) bozar; koriste görünen puan değişir.

## K-029 — Oktav kararı ikinci bir tahminciye (Basic Pitch) verilir (02.12.2026)

- **Karar:** Sonuç hesabında, ölçümlerinin en az %25'i hedefin bir ya da iki oktavına düşen notada Basic Pitch'in nota olasılıklarına bakılır (`OktavKarari`). Basic Pitch hedef perdeyi (±1 yarım ses) hem güçlü (≥ 0,3) hem YIN'in gösterdiği oktavdan güçlü görüyorsa ölçümler hedef oktava taşınır; ikisi de alt oktavı gösteriyorsa oktav hatası kalır (K-018). Merkezi hedeften 50–100 cent sapan notada Basic Pitch hedefi komşu yarım sesten iki kat güçlü görüyorsa ölçüm "değerlendirilemedi" sayılır. Öbür partilerin o anki perdeleri kanıttan çıkarılır.
- **Nerede:** Android, kulaklıklı ve eşliksiz söylemede, yalnız sonuç hesabında (oturum sesi bellekte tutulur, cihazdan çıkmaz; `ZamanliSes`). Canlı göstergede yok. Web'de Basic Pitch modeli olmadığı için yok.
- **Ölçüm:** haksız ceza Soprano %7,5 → %3,9, Bas %9,4 → %7,8; belirsizlik (±40/±60) Soprano 192 → 10,4 c; oktav hatası yakalama %98,3 korunur (GERCEK-TEST-SONUCLARI, Görev 6 T1/T2).

## K-030 — Korist modu varsayılan, hazırlama araçları "Eser hazırlayan benim" anahtarında (02.12.2026)

- **Karar:** Uygulama korist modunda açılır: kitaplıkta eser listesi ve tek "Gruptan gelen eseri aç" düğmesi. PDF, fotoğraf, kayıttan parti, referans kaydı, düzeltme ve paketleme Ayarlar → "Eser hazırlayan benim" açıkken görünür. İlk açılışta "Partin ne?" sorulur; parti her eserde seçili açılır (`PartiTercihi.esle`, Android ve web aynı kod). Web'de parti sorusu KVKK onay penceresindedir; partiye dokunmak onay da sayılır.
- **Gerekçe:** 40 kişilik koroya gönderilecek sürümde koristin ilk 5 dakikası (Görev 6 §D1–D3).

## K-031 — Tempo doğru verisi kayıt uzunluğuna göre: başlangıcı olan notaların %95'i, en çok 150 (03.12.2026)

- **Karar:** "Her kayıtta ≥ 150 doğru başlangıç" ölçütü (`tempo_az_dogru_veri`) yalnız rapor olarak kalır. Asıl ölçüt `tempo_dogru_veri_eksik` (G7-A5): bir kayıtta gereken doğru başlangıç sayısı 150'dir; kayıtta başlangıcı olan notaların %95'i 150'den azsa o kadar (yukarı yuvarlanır). Başlangıcı olan nota: notadaki nota sayısından, notada bir önceki notaya bağlı olup kayıtta yeni atak almayan notalar (bağ devamı) düşülür. Bağ devamı yalnız notanın kendisinde (PDF) gözle doğrulanınca etiketlenir (`testdata-ozel/dogru/tempo-etiket/`, `neden: "bag"`). Kod: `scripts/olcum_topla.py` (`gereken_dogru`, `tempo_dogru_veri_olcutu`), test: `scripts/test_olcum_topla.py`.
- **Gerekçe (fiziksel sınır, gevşetme değil):** Bir kayıtta içindeki notalardan çok nota başlangıcı olamaz. Bisiklet Bas kaydında notada 126 nota var, 150 başlangıç bu kayıtta olanaksız. Ayrıca bu 126 notanın 20'si bağ devamı: homr bağı (tie) okumadığı için uzun tutulan nota (ör. 5.–6. ölçüde bağlı iki birlik Re) iki nota olarak geliyor; kayıtta ikincisinin başlangıcı yok. Bunları "bulunamadı" saymak ölçütü hiçbir kayıtla sağlanamaz hale getirir. Uzun kayıtlarda (≥ 158 başlangıçlı nota) ölçüt eskisiyle aynıdır (150).
- **Sınır:** Bağ devamı dışında kalan her nota sayılır. Aynı perdenin hece değişimiyle yeniden söylendiği notalar (ör. "duy-gu-la-rı") başlangıcı olan notadır; bulunamazlarsa eksik sayılır.

## K-034 — (K-035 ile kaldırıldı: APK küçültme durduruldu, modeller ve paketleme başlangıç hâlinde; deneme sonuçları `docs/olcumler/g7-nicemleme.json`)

## K-035 — APK küçültme durduruldu; modeller 32 bit kalır; APK boyutu yalnız izlenir (Ekrem, 03.12.2026)

- **Karar:** APK küçültme çalışması durduruldu (gereksiz ve riskli). Ayrı "korist APK'sı" ya da ayrı derleme türü yok;
  tek APK kalır. homr ve Basic Pitch modelleri orijinal 32 bit hâlleriyle kalır; 16 bit kodlayıcı geri alındı (doğruluğu
  yalnız 8 eserde doğrulanmıştı, risk alınmıyor). Bu karar K-034'ün (APK ≤ 60/90 MB planı, alt ajan dalında) yerini alır.
- **Bütçe:** "APK ≤ 60 MB" bütçesi kaldırıldı. Yeni kural: APK boyutu izlenir; sürümler arasında +10 MB'tan büyük
  artış gerekçe ister (uyum_kontrol denetler).
- **Devam eden iş:** OMR belleği (24 sayfada toplam işlem belleği artışı ≤ 300 MB). Modellere dokunulmadan, yalnız
  çalışma biçimiyle (sayfa sayfa işleme ve bellek bırakma, tek paylaşılan ONNX oturumu, ara görüntü kopyası yok, küçük
  girdi bölmesi); her adımda nota okuma doğruluğu birebir aynı (fark 0).
- **Ölçümler (8 bit denemesi, geri alındı):** 8 bit kodlayıcı Ek 1 §3 korumasını geçmedi (parti eşleme −0,8 puan).

## K-036 — Sürüm adı: v4 çizgisi (Ekrem, v10 yol haritası, 03.12.2026)

- **Karar:** Görev 7 + Ek 1 + EK2 birlikte **v4**'tür. Önizlemeler `v4.1.0-deneme.N`, sürümler `v4.N` (CI ön sürüm ve
  sürüm etiketleri). Önceki geçici `v3.1.0-deneme.N` / `v3.1.N` adlandırması kaldırıldı. Uygulamanın `versionName`
  değeri ilk v4 sürümünde 4.x'e çekilir (Yenilikler metniyle birlikte).
- **Gerekçe:** Ekrem'in v10 yol haritası kararı; GOREV-v4-EK2'deki adlandırmayla uyum.

## K-037 — Model eklenebilir; sesten çıkarma temel özellik; dış sesler ana öncelik (Ekrem, EK3, 03.12.2026)

- **Karar:** Ölçülerek doğruluğu artıran bir model, boyutu ne olursa olsun APK'ya eklenebilir. Her model için lisans
  uyumu (AGPL ile), cihazda çalışma süresi ve bellek ölçülür, gerekçesi yazılır. K-035'teki "+10 MB gerekçe ister"
  kuralı gerekçenin **ölçüm** olması şartıyla geçerli. Ağ kuralı değişmez: model APK'nın içinde gelir, sonradan indirilmez.
- Sesten çıkarma (kayıttan nota, çok partili kayıttan parti ayırma, parti tanıma) temel özelliktir; hedefi EK3 X4 tablosu.
- Dış sesler ve koristin olmayan seslerin puanlanmaması ana önceliktir; E3, EK3 X2'nin parçasıdır.

## K-038 — EK3 sırası, dört partide alt parti, ENGEL kabulü (Ekrem, 03.12.2026)

- **Sıra:** X0 → X1 → X2 (E3'ü kapsar) → X3 → X4 → E4 → v4.1'in kalanı → v4.2 → v4.3. E4 ayrı alt ajanda paralel yürür.
- **Alt partiler:** S1/S2, A1/A2, T1/T2, B1/B2 şimdi ve aynı kodla; testler her parti için ayrı.
- **ENGEL:** OMR belleği 24 sayfada RSS artışı 544 MB (hedef ≤ 300 MB) gerekçeli ENGEL olarak kabul edildi (kalan bellek
  model yükü, ara tensörler ve JVM yığını; düşürmek model değişikliği ister). Kızılcık Bas haksız ceza ve hata yakalama
  X2 ve X4'ten sonra yeniden ölçülür; ENGEL ancak o zaman yazılır.

## K-039 — Pil yardımı izinsiz Intent'le; REQUEST_IGNORE_BATTERY_OPTIMIZATIONS kullanılmaz (E4 ajanı, 03.12.2026)

- **Karar:** Samsung ve benzerlerinde arka plan işleri için Ayarlar'daki "Arka planda kesintisiz çalışma" kartı yalnız ayar
  ekranını açar (`APPLICATION_DETAILS_SETTINGS`, olmazsa `IGNORE_BATTERY_OPTIMIZATION_SETTINGS`). Bunlar izin istemez.
  `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` izni ve doğrudan "muaf tut" penceresi kullanılmaz.
- **Gerekçe:** Play politikası bu izni yalnız belirli uygulama türlerine tanır; Dinle/Söyle önplan servisiyle, nota
  okuma WorkManager ve önplan bildirimiyle zaten korunur. Karar yalnız kullanıcının elinde kalır.

## K-040 — X2 kapsamı netleşti: kişiye özgü ses imzası yok; "yanımda aynı partiyi söyleyen" kapsam dışı (Ekrem, 03.12.2026)

- **Hedef (değişmedi):** koristin sesi dışındaki arka plan sesleri puanlanmaz: TV, konuşma, bağırma, müzik, başka melodi,
  arkada başka partiler. M-X2.1 (≤ %1), M-X2.2, M-X2.3, M-X2.4 ve öbür X2 ölçütleri aynen kalır.
- **Kapsam dışı:** "yanımda başka biri aynı partiyi söylüyor" senaryosu (sentetik `sus_ayni`). DoD'dan ve
  `KulliyatX2Test` ölçütlerinden çıkarıldı. Gerekçe (Ekrem): korist o durumda kayıt almaz. Bu bir ölçüt gevşetmesi
  değil, ürün kararıdır; öbür senaryoların hedefleri ve küme tanımları değişmedi.
- **Eklenmeyecek:** kişiye özgü ses imzası (WeSpeaker CAM++/ResNet34 ve benzeri konuşmacı gömmeleri), tanıma kaydı,
  kişi kaydı (enrollment). 25–28 MB model gelmez. YASAKLI-YONTEMLER Y-21.
- **X2'de bundan sonra:** (1) SwiftF0 çekirdeğe alınır, KulliyatPuanTest ve KulliyatX2Test ile önce/sonra ölçülür.
  (2) Hedef notaya bakmayan kare kapısı (Y-1 yasağı geçerli): SwiftF0 güveni, ses düzeyi/yakınlık, yüksek bant
  harmonikliği, kısa ses elemesi (< 150 ms). Kapının attığı kare kırmızı olmaz, "değerlendirilemedi" olur (R-3).
  (3) Arkadaki başka partiler için nota bilgili perde ayırma; Kızılcık Bas haksız ceza (%7,0) burada yeniden ölçülür.
  (4) Üç yöntemle hedef tutmazsa gerekçeli ENGEL; ölçüt gevşetilmez.

## K-041 — SwiftF0 çekirdeğe saf Kotlin olarak girer, ONNX Runtime'la değil (X2.3 ajanı, 03.12.2026)

- **Karar:** SwiftF0 0.3.0 (MIT) perde çıkarıcısı `core/commonMain`'de saf Kotlin (`SwiftF0.kt`); ağırlıklar ONNX modelinden
  `scripts/swiftf0_disa_aktar.py` ile Kotlin kaynağına çıkarılır. Android ve web aynı kodu çalıştırır; web'e ONNX Runtime
  Web (WASM) eklenmez, Android'de ONNX oturumu açılmaz. Özgün model yalnız jvmTest'te altın karşılaştırma için durur.
- **Hesap yolu:** DFT, modeldeki gibi iki aşamalı float32 matris çarpımıyla yapılır. Float64 FFT matematikçe aynı ama
  yalın tonlarda log tayf tabanını değiştirip perdeyi 1,8 cent, güveni 0,048 kaydırıyordu (altın ölçüt ±1 cent / ±0,01).
- **Ölçüm (altın test, 16 sentetik giriş, 4313 kare, 3790 sesli):** en büyük |Δperde| 0,244 cent, |Δgüven| 0,0049; sesli
  kararı farklı kare 0. Süre, 10 sn ses: JVM 583 ms (RTF 0,058; ONNX Runtime 44 ms), Node.js 2016 ms (RTF 0,20).
  Android süresi ve bellek zincire bağlanınca ölçülür (K-037).
- **Gerekçe:** web'de ve Android'de tek kod; 135 KB'lık model için ONNX Runtime Web'in MB'larca WASM'ı gerekmez; ağırlıklar
  APK'da (~145 KB sıkıştırılmış) ve web paketinde gelir, indirme yok (R-1).

## K-042 — Alt partiler ayrı hat; sürüm 2 yalnız alt parti varsa; korist bir kez yönlendirilir (X3 ajanı, 03.12.2026)

- **Model:** Bölünmüş parti iki ayrı `VoiceLine` olur ("Tenor 1", "Tenor 2"; `partName` "Tenor"), bağları
  `VoiceLine.altParti` (grup, no, yol, eski kimlik ve ad). Böylece Dinle karışımı, puanlama, "Partin ne?" eşleşmesi
  (T1 → "Tenor 1") ve parti kayıtları başka değişiklik olmadan alt parti başına çalışır.
- **Biçim:** nota.json ve paket.json okuyucuları sürüm 2'yi okur. Yazıcı alt parti yoksa 1 yazar (önceki sürümle bayt bayt
  aynı; eski uygulamalar açmaya devam eder), varsa 2 yazar.
- **Yollar:** (a) akorlu dizekte zamana göre ayırma: aynı anda başlayan notalardan üstteki 1, alttaki 2; tek nota iki alt
  partiye de gider; tutulan nota ve bağlar dikkate alınır. MusicXML'de iki ses varsa 1. ses alt parti 1'dir (sıralama ses
  numarasıyla, ortalama perdeyle değil). (b) tek sesli partide iki alt parti aynı notalar. (c) kayıttan çıkarma: K-046.
  Önerilen yol: akor varsa akor, iki ses varsa ses; hazırlayan değiştirir.
- **Kayıt sorusu:** Parti kaydı bölünmüş bir partiye benzerse alt partiler aynı DTW hizalamasıyla yeniden zamanlanır ve
  ayırt eden notalarda Basic Pitch etkinliği karşılaştırılır (`AltPartiOnerisi`); öneri yazılır, son kararı hazırlayan verir.
- **Korist:** Kayıtlı parti bölünmüş partiye kendiliğinden eşlenir ve iki alt parti farklıysa bir kez sorulur (cevap ya da
  Kapat tek seferdir; Android `alt_parti_onay`, web `nu-alt-parti-onay`). Seçim kayıtlı parti olur (S1…B2) ve bütün
  eserlerde geçerlidir; eserde elle seçilen parti varsa sorulmaz.
- **Gerekçe:** Ayrı hat, mevcut hat başına işleyen bütün yolları korur; sürümü yalnız gerektiğinde artırmak eski paketleri
  ve eski uygulamaları bozmaz.

## K-043 — Öncelik ve X2 son yöntem: ses türü sınıflandırıcısı; E4 ağır işlerin hepsi (Ekrem, 03.12.2026 gece)

- **Sıra:** 1) X2 (ana oturum), 2) E4 tamamlama (alt ajan, paralel), 3) A3–A5 yamaları (kuyruk boşken), sonra X3(c) → X4.
- **X2, ENGEL'den önce zorunlu:** açık lisanslı ses türü sınıflandırıcısı (YAMNet Apache-2.0 ya da benzeri; şarkı /
  konuşma / müzik / TV). Kişiye özgü değildir, K-040'a uyar. APK içinde, ağsız, AGPL ile uyumlu. Kapı = SwiftF0 +
  sınıflandırıcı + nota bilgili ayırma birlikte; hedef notaya bakmaz (Y-1); atılan kare "değerlendirilemedi" (R-3).
  M-X2.1–M-X2.4 ve KulliyatPuanTest önce/sonra, değerlendirilemeyen oranıyla. Tutmazsa gerekçeli ENGEL; ölçüt gevşemez.
  Külliyat testleri 4 çekirdeğe dağıtılır.
- **E4:** "Ağır işler" satırı tamamen: referans/parti kaydı analizi, Söyle sonrası hizalama ve puanlama, paket hazırlama
  ve X4 sesten çıkarma için genel altyapı (OMR'ye özel değil). Adım düzeyinde kontrol noktası, idempotent, tek ağır iş +
  kuyruk, ağsız, Bölüm D bellek bütçesi; her iş için ArkaPlanCihazTest'te "süreç öldürüldü → devam etti → sonuç aynı".
  S25+ adımları CIHAZ-KONTROL'e. Bu dört iş bitmeden E4 ✓ olmaz.
- **A3–A5:** `docs/hafiza/devir-yamalari/g7-a3-a5` kuyruk boşalınca `git am`, çakışmalar çözülür, ölçümler yeniden.

## K-044 — Ağır işler tek genel altyapıda; adım kontrol noktası; Söyle puanı da kuyruktan (E4 ajanı, 03.12.2026)

- **Karar:** Bütün ağır işler `AgirIsler` altyapısında, tek WorkManager zincirinde (aynı anda bir iş, öbürleri sırada,
  ağ kısıtı yok). Bir iş türü yalnız adım listesi ve adım işlevidir; kontrol noktası, iptal, ön plan bildirimi (Android
  15+ mediaProcessing, eskilerde dataSync), "iş bitti" bildirimi ve bildirimden sonuca gitme altyapıdan gelir. Türler:
  nota okuma (oku, tempo; adım içinde porte kontrol noktası), kayıttan eser (çöz, ayır), referans kaydı eşleme (çöz,
  eşle), parti kaydı (çöz, eşle), Söyle sonrası analiz (ölçüm, oktav kararı), Koro Paketi (eser başına bir adım, zip).
  X4 yeni bir tür olarak eklenir.
- **Kontrol noktası:** Adım çıktısı önce atomik yazılır (kayıpsız ikili; ses float32, Basic Pitch etkinliği float32,
  notalar ve ölçümler double), sonra adım işareti. Süreç ölürse en çok yarım kalan adım yeniden yapılır (M-E4.4).
  Değişken girdiler iş kurulurken sabitlenir: iş kimliği (eser bu kimlikle yazılır), parti kaydında "ilk kayıt mı",
  pakette oluşturma zamanı, Söyle'de hedef ve öbür partilerin notaları. Böylece aynı girdi aynı baytları verir.
- **Söyle:** Hedefli söylemede (mikrofon sesi tutuluyorsa) oktav kararı (Basic Pitch) ağır iştir ve kuyruğa girer;
  ekran kapalıyken ve uygulama kapatılınca da biter. Puan (Scorer) model içermez, bu kontrol noktasından görünüm
  modelinde hesaplanır. Ses kaydı yoksa (hoparlör yolu) iş kurulmaz, akış eskisi gibi. Sonuç: kuyrukta uzun bir nota
  okuma varken Söyle puanı onu bekler (tek ağır iş kuralı); bu nadir durum kabul edildi.
- **Referans eşleme:** Eşleme özeti (kaydın zamanına taşınmış nota) büyük bir nesnedir, süreç içinde tutulur. Süreç
  özet gösterilmeden ölürse özet, diskteki çözümlemeden (adımın girdisi) bir kez yeniden kurulur; bu, M-E4.4'ün
  "≤ 1 adım" payı içindedir ve `adimlar.log`a "esle-yeniden" olarak yazılır.
- **Parti kaydı sorusu:** Soru da işin sonucudur; cevap yeni bir iştir ve çözümlemeyi önceki işten devralır (Basic
  Pitch yeniden koşmaz). Soru kapanınca iş klasörü silinir.
- **Bellek (Bölüm D):** Her adımın öncesi ve sonrası VmRSS ve VmHWM `bellek.log`a yazılır; cihaz testi NU_TEST
  satırında raporlar. OMR bütçesi (≤ 300 MB, K-038 ENGEL) değişmedi; öbür işlerin değerleri CI emülatöründe ölçülüp
  METRIKLER'e yazılacak (bu kararda ölçüm yok).

## K-045 — X2'de "arkada başka şarkıcı / başka parti" kapsam dışı; nota bilgili ayırma X2'de yok; korist koruma ölçütü (Ekrem, 03.12.2026 gece)

- **Karar:** Korist sessiz bir ortamda söyler. X2'de "arkada başka şarkıcı söylüyor" ve "arkada başka parti söylüyor"
  senaryoları kapsam dışıdır. Sentetik külliyatta `sus_sarkici`, `melodi_0/5/10`, `melodi_hatali_5` ölçüt değildir;
  M-X2.2'nin farklı melodi kolu DoD'dan, `KulliyatX2Test` ölçütlerinden ve PROGRESS X2 tablolarından çıkar.
  Nota bilgili ayırma X2 için yapılmaz (K-040 madde 3 ve K-043'teki "+ nota bilgili ayırma" bu kararla düşer).
  YASAKLI-YONTEMLER Y-22.
- **Değişmeyen:** X4'teki "hocanın kaydından parti ayırma" ayrı iştir, aynen sürer.
- **X2 hedefi:** yalnız üç yabancı ses: konuşma, TV, ani bağırma. Kapı = SwiftF0 + EfficientAT mn04 lojistik; ürüne
  saf Kotlin girer (APK ve web'de aynı kural, ağsız, MIT lisansı LISANSLAR'da). Hedef notaya bakmaz (Y-1); atılan kare
  kırmızı olmaz, "değerlendirilemedi" olur (R-3). Kapı kararı tek kareden değil, yarım saniye / nota düzeyinde,
  SwiftF0 güveniyle birlikte verilir.
- **Yeni ölçüt (M-X2.9, korist koruma):** korist söylerken arkada konuşma, TV ya da bağırma varken korist kalan ≥ %90 ve
  değerlendirilemeyen nota ≤ %10 (üç ses türü ayrı ayrı). Külliyata "korist + TV (5 dB)" senaryosu eklenir (`tv_5`,
  `tv_hatali_5`; x2_kulliyat SURUM 3; öbür senaryolar bayt bayt aynı).
- **Ölçütler (dışarıda tutulan küme, önce/sonra):** M-X2.1 ≤ %1 (konuşma, TV, bağırma ayrı ayrı), M-X2.3 ≤ %1,
  M-X2.4 ≥ %98, A2 hata yakalama ≥ %99 gerilemez, temiz kümede haksız ceza gerilemez; her satırda değerlendirilemeyen.
- **Varsayılan perde kaynağı:** kapıyla birlikte ölçütler tutarsa SwiftF0 varsayılan olur, tutmazsa YIN kalır.
- **Gerekçe:** Ürün kararı (korist o durumda kayıt almaz); ölçüt gevşetmesi değildir. Kalan üç ses türünün hedefleri
  ve küme tanımları değişmedi.

## K-046 — X3 (c) notada olmayan bölünme: kayıttan çıkarma, portenin ritmine oturtma, onaylı kabul (X3c ajanı, 03.12.2026 gece)

- **Akış:** Hazırlayan partiyi "Kayıttan çıkar" ile böler: iki alt parti önce portenin notalarıyla (ortak yol) kurulur.
  Alt partinin kaydı eklendikten sonra "Tenor 2: kayıttan notaları çıkar" ağır işi (`AltKayitTuru`, K-044 altyapısı;
  adımlar çöz + çıkar) öneri verir; onay ekranında porte görünümünde farklar renkli, çıkarılamayanlar soluk. Kabul edene
  kadar eser değişmez; kabulde yalnız o alt parti değişir ve grubun iki hattı `kayit` yolunda olur (nota.json sürüm 2,
  yeni yol kodu; eski okuyucu tanımadığı yolu yok sayar, hat sıradan parti açılır). Web'de çıkarma yok (hazırlayan ve
  Basic Pitch yalnız Android'de); web `kayit` yollu paketi açar.
- **Yöntem (`KayittanAltParti` ortak, `KayittanAltPartiCikarma` JVM):** çıkarıcı işlev parametresidir (bugün Basic Pitch
  notaları; X4 değiştirir). Perde kayıttan (notanın ortasındaki baskın perde, ±1; porteye göre oktav katlama),
  başlangıç portenin başlangıçlarına ya da sekizlik ızgaraya. Kaydın zamanı portenin zamanına ritim eşlemesiyle taşınır
  (çıkan başlangıçlar ↔ porte başlangıçları, dinamik programlama; kroma eşlemesi alt parti porteden ayrılınca bozulduğu
  için yalnız hız adayı verir). Kayıtta ses var ama nota çıkmadıysa porte notası "çıkarılamadı" olarak konur
  (değerlendirilemedi, R-3).
- **Varsayımlar:** kayıt notadan en çok ±2 yarım ses kayık; kaydın hızı notanın ×0,5–×2'si; tekrarlı eserde alt parti
  tekrarlarda aynı söyler (ölçünün ilk söylenişi kullanılır); aynı perdenin porte başlangıcı olmayan yerde yeniden
  başlaması (≤ 0,4 sn boşlukla) aynı notadır.
- **Ölçüt (M-X3c, öneri):** çıkarılan alt parti notalarının doğruluğu ≥ %95 (perde aynı, başlangıç ±50 ms; payda
  max(doğru cevap, önerilen)), yanında çıkarılamayan oranı; kayıt önerisi (kabulden sonra öbür kayıt) ≥ %95. Külliyat
  `scripts/x3c_kulliyat.py` (S/A/T/B ayrı, iki alt parti ayrı sentez), ölçüm `KulliyatX3cTest`; dev'de ayar, test bir kez.
- **Gerekçe:** Notada olmayan bölünmede hazırlayanın elindeki tek kaynak kayıttır; öneri + onay, yanlış çıkarmanın
  eseri sessizce bozmasını önler.

## K-047 — X2 ENGEL kaldırıldı; X4 ölçüt kararları; Söyle puanı kuyruğun önünde (Ekrem, 04.12.2026 gündüz)

- **X2:** 04.12 gece yazılan gerekçeli ENGEL kaldırıldı. Gerekçe: bağırmanın notayı bozması ve yabancı sesin puanlanması
  Ekrem'in bildirdiği iki asıl sorun; ürün değişmedi; TV korist kalan %89,91 sınırda. İki yöntem daha denenir:
  yöntem 4 (korist + bağırma üst üste binen pencereler kapı eğitiminde "yabancı"), yöntem 5 (nota perdesi hesaplanırken
  nota içindeki kısa ani sıçramalar aykırı değer olarak dışlanır; hedef notaya bakılmaz, Y-1). Ölçütler aynen (M-X2.1,
  M-X2.3, M-X2.4, M-X2.9, A2). Tutarsa kapı + SwiftF0 varsayılan → önizleme. İkisi de tutmazsa ENGEL; ama M-X2.1'i
  %0'a indiren kapı koristi en iyi koruyan eşikle ayrıca ölçülür ve Ekrem'e tek satırda "açılsın mı?" diye sunulur.
- **(a) X4 (A) kesik parça:** ölçüt değişmez. Külliyat etiketi kesik bölüme kadar düzeltilir (75. saniyede kesilen
  seste o ana kadar başlayan notalar etikete yazılır), sonuçlar yeniden ölçülür. `--kesik-duzelt` yalnız bilgi kalır.
- **(b) X4 (B) özgün koşul:** hedef parti zaten baskınsa ayırma atlanır. Yeni ölçüt: özgün koşulda SDR artışı ≥ 0 dB
  (bozmama). Tutti (eşit düzey) koşulunda ≥ 8 dB hedefi aynen kalır (M-X4.3).
- **(c) Söyle sonrası puan** ağır iş kuyruğunun önüne alınır (K-044'teki öneri onaylandı). Uygulama: Söyle işi ayrı
  WorkManager zincirinde (`ZINCIR_ONCELIKLI`); öbür işler her adımdan önce öncelikli iş bitene dek bekler. Aynı anda yine
  tek ağır adım koşar; Söyle puanı en çok o an koşan adımı (ör. nota okumanın bir adımı) bekler.

## K-048 — X4 (C) parti tanıma yalnız Android'de (hazırlayan tarafı); web'de kayıt analizi yok (ana oturum, 04.12.2026 gündüz)

- **Karar:** Çok partili ve ikili parti tanıma (Basic Pitch kanıtı + X4 (B) ayırma payı) jvm çekirdekte kalır ve yalnız
  Android uygulamasında çalışır. Web oynatıcıya taşınmaz.
- **Gerekçe:** Parti tanıma yalnız "parti kaydı ekle" / referans kaydı akışında gerekir; bu akış hazırlayanındır ve
  yalnız Android'de var (EK3 X4.2: ağır modeller hazırlayan tarafında çalışır, sonuçlar pakete girer, koristin cihazı
  yeniden yapmaz). Web oynatıcı koristin aracıdır: paketi açar, dinletir, Söyle'yi puanlar; kayıt yükleyip parti
  tanımlayan bir akışı yok (web/src'de kayıt analizi çağrısı yok). Web'e taşımak Basic Pitch + NMF'yi tarayıcıya
  getirir (boyut ve süre), karşılığında kullanılacak bir akış yoktur. Paketteki parti bilgisi Android'de tanınmış
  hâliyle web'e gelir; iki platform aynı sonucu gösterir.
- **Koşul:** Web'e kayıt yükleme/hazırlama akışı eklenirse bu karar yeniden açılır ve tanıma ortak çekirdeğe (commonMain)
  taşınır.

## K-049 — "Kontrol" yeni sürüm teması: v5; yol haritası bir kayar (Ekrem, 04.12.2026)

- **Karar:** "Kontrol" (koristin herhangi bir kaydını nota/PDF'e ya da hocanın referans sesine göre değerlendirme)
  yeni bir sürüm temasıdır: **v5**. v4.1'in parçası değildir. Görev belgesi `docs/gorevler/GOREV-v5-KONTROL.md`.
- **Yol haritası bir kayar:** v6 nota okuma, v7 pedagoji, v8 koro katmanı, v9 ses, v10 platform, v11 sürüm adayı
  (koroya gönderim v11). `docs/YOL-HARITASI.md` güncellendi.
- **Adlandırma:** v5 önizlemeleri `v5.0.0-deneme.N`, sürümler `v5.N`. v5 ayrı dalda (`v5-kontrol`); v4 dalı bozulmaz.
- **Sıra:** v4.1 (X4 C + X5 + kalanı) → v4.2 → v4.3 → v5. İstisna: v5 F0 (araştırma/tasarım) v4 sürerken bir alt
  ajanda paralel yürüyebilir; v5 ürün kodu v4.3 sonrasına.

## K-050 — Hızlı nota geçişleri (X5) bir hatadır, v4.1'de çözülür (Ekrem, 04.12.2026)

- **Karar:** Hızlı geçişlerde (sekizlik/onaltılık dizi, melizma, legato kayma) doğru söylenenin hatalı sayılması ve
  hatanın komşu notalara taşması bir hatadır; v4.1 DoD'una **X5** olarak eklenir (ölçütler GOREV-v5-KONTROL §A).
  v5 bu düzeltmenin üzerine kurulur; X5 ölçütleri Kontrol'de de tutmalıdır.

## K-051 — Kontrol'de eşlikli/prova kaydı ancak ölçüt tutarsa puanlanır; web'de kayıt analizi (Ekrem, 04.12.2026)

- **Karar:** K-024 canlı Söyle içindir. Kontrol'de (v5) eşlikli ya da prova kaydı X2 kapısı + X4 (B) ayırmayla
  işlenir ve **yalnız** eşlikli kümede haksız ceza ≤ %5 tutarsa puanlanır. Tutmazsa (ya da kayıt o koşulda
  güvenilir sayılamazsa) puan yerine "Eşlik nedeniyle sonuç güvenilir değil" uyarısı gösterilir; R-3 gereği kırmızı
  yoktur.
- **K-048 ile ilişki:** v5 web'e kayıt yükleme akışı getirir; K-048'in koşulu (web'e kayıt yükleme gelirse karar
  yeniden açılır) v5 F0'da yeniden değerlendirilecek. O zamana dek K-048 geçerli; web'de olmayan yetenek için gerekçe
  KARAR'a ve arayüzde dürüst ileti olarak yazılır.

## K-052 — Hız talimatı: boşta bekleme yok, CI ağ katmanı, önizleme şartları, v4.1 kapsamı donduruldu (Ekrem, 04.12.2026)

- Belge `docs/gorevler/HIZ-TALIMATI.md`. Kalite kuralıyla çelişirse kalite kuralı kazanır; çelişki DEVIR'e yazılır.
- **Önizleme şartı:** CI yeşil + özelliğin DoD ölçümü yapılmış + tam gerileme denetiminde gerileme yok. Ölçülmemiş ya da
  ölçütü tutmamış değişiklik varsayılan olarak kapalı bayrakla kalır.
- **v4.1 kapsamı donduruldu:** X4 (C), X5 ve DoD'daki kalan ölçümler; yeni fikir v5+'ya. DoD'dan madde çıkmaz.
- **Süre ölçümleri** yalnız makine boşken (paralel iş varken alınan süre geçersiz).
- **CI ağ katmanı (uygulama):** Robolectric SDK jar'ları Gradle bağımlılığı (Maven Central'ın Google Cloud yansısı, yalnız
  `org.robolectric` grubu) ve `robolectric.offline`; Gradle indirme yeniden denemesi (`gradle.properties`); npm ci ve
  Playwright tarayıcı indirmesi `scripts/ag_tekrar.sh` ile (yalnız indirme komutları); Playwright tarayıcı önbelleği.
  Testler, şartları ve zaman aşımları değişmedi; koşan test sayısı `scripts/test_sayisi.py` ile CI günlüğünde.

## K-053 — v5 F0 sonrası varsayımlar: yanlış yer, büyük ton kayması, Y-1 sınırı, ölçüt numaraları (ana oturum, 04.12.2026)

Ekrem'in "arayüz/ayrıntı sorulmaz, makul olanı yap" talimatıyla verildi; F0 belgesi `docs/arastirma/v5-F0-KONTROL.md`
(dal `v5-kontrol`). İtiraz gelirse yeniden açılır.

- **Kısmi kayıtta yanlış yer:** DoD "doğru yer ≥ %98; bulamazsa yanlış yer yerine bulamadım" aynen. Test kümesinde
  yanlış yer hedefi **%0**; "bulamadım" eşikleri dev kümesinde yanlış yer ≤ %0,5 kısıtıyla seçilir (tasarım kısıtı,
  ölçüt değil). Notada **birebir özdeş** iki yer (kıta tekrarı) varsa "ikisinden biri" doğru yer sayılır, çünkü
  değerlendirme iki yerde aynıdır; notada en az bir nota farklıysa sayılmaz.
- **Yarım ses ve daha büyük ton kayması:** kaydın tamamı sabit olarak ≥ 100 c kaymışsa notalar topluca kırmızı
  yapılmaz; sonuç başında "Eseri yaklaşık N yarım ses pes/tiz söyledin" bildirilir ve notalar o tona göre (göreli)
  değerlendirilir; "Mutlak değerlendirme" anahtarı açıksa hepsi hata sayılır. Göreli kip yalnız kayma kaydın ≥ %80'inde
  sabitse (kesim ±30 c) devreye girer; değilse mutlak.
- **Y-1 sınırı:** düşük serbestlikli genel ton/kayma kestirimi (eser ya da bölüm düzeyinde, Huber, parçalı doğrusal)
  serbesttir; tek bir notanın ölçülen perdesini kendi hedefine bakarak değiştirmek Y-1 gereği yasaktır. Bir notaya
  uygulanan düzeltme o nota dışarıda tutularak kestirilir.
- **v5 DoD numaraları** K1–K11 (`docs/PROGRESS-v5.md`) GOREV §E sırasıyla aynen.

## K-054 — X4 (C) tepe kanıtı ürün varsayılanında kapalı (ana oturum, 04.12.2026; K-052 önizleme şartı)

- Tur 2 (mutlak tepe) gerçek kayıtta sahte parti %69,2 verdi; tur 3 (başvuruya göre göreli, 11 dB) gerçekte 0/13'e indirdi
  ama dışarıda tutulan dev tek yarıda çok partili %97,8 (hedef %98) ve tek parti %100 → %99,4. Ölçütü tutmayan değişiklik
  varsayılan olarak girmez: `PartiVarligi.TEPE_ACIK = false` (ürün tur 1 kararı), ölçüm `E2_TEPE_ACIK=1`.
- Resmî kuyruk ölçümü #55 (tepe açık/kapalı, tek yarı + gerçek). Üç tur (tur 1, 2, 3) çok partili ≥ %98'i dışarıda tutulan
  yarıda tutturamadıysa M-E2.3 için gerekçeli ENGEL yazılır (ikili ≥ %95 tur 1'de de tutuyor).

## K-055 — A5 Bisiklet Bas gerekçeli ENGEL; A4 Kızılcık Bas 17→18 müzikal; X5 önce gerçek kayıt çelişkisi (Ekrem, 04.12.2026)

- **A5 Bisiklet Bas: gerekçeli ENGEL.** Legato aynı perde tekrarında (aynı hecede yeni atak yok) doğru başlangıç verisi
  kurulamıyor; test verisi sınırı. Bağ doğrulaması: skor-g3j bağları zaten birleştiriyor, bağ devamı 0, gereken 99,
  doğru 76. Yeniden kayıt istenmez. Diğer kayıtlarda A5 ölçütü aynen geçerli.
- **A4 Kızılcık Bas 17→18: müzikal tempo değişimi** (hizalama hatası değil). Doğru girişlerden oran 0,64, uygulama 0,63.
  Hakem dosyası (`testdata-ozel/hakem/tempo-sicrama.json`) buna göre güncellendi.
- **X5:** Sentetik teşhiste hızlı notada haksız ceza %0,2 iken Ekrem'in şikâyeti doğru söylenen hızlı notanın hatalı
  sayılması ve komşuların bozulması. Bu çelişki çözülmeden X5.2'ye (yöntem taraması) geçilmez: önce gerçek kayıtlardaki
  hızlı pasajlarda (Söyle sonrası zincir, X2 kapısı açık, cihaz ayarları) haksız ceza ve zincirleme ayrıca raporlanır;
  sentetiğin bunu neden göstermediği kök neden tablosuna eklenir. Yakalama %15 de ayrıca çözülür. Kuyruk #57 (X5.2
  çift yarı taraması) bu yüzden iptal edildi; çelişki çözülünce yeniden eklenir.

## K-057 — X4 (C) çok partili tanıma (M-E2.3) gerekçeli ENGEL (ana oturum, 04.12.2026; kuyruk #55)

- Üç tur dışarıda tutulan dev tek yarıda %98'e ulaşmadı: tur 1 (ürün) %97,2 (175/180), tur 2 mutlak tepe gerçek kayıtta
  sahte %69,2 (Y-34), tur 3 göreli tepe (11 dB) %97,8 (176/180) ama tek parti %100 → %99,4, Bas %100 → %98,5 (gerileme).
  Test kümesinde tur 1: %97,5. Kural "3 yöntem → gerekçeli ENGEL".
- Gerekçe (#55 kaçanlar, ürün): 5 kaçağın 5'i de ikili karışım (tutti 36/36 doğru). 2'sinde ikinci partinin
  parçada 1–2 notası var (Soprano 0/1, 0/2 bulundu); 2'sinde Bas notalarının çoğu Tenor altında bulunamıyor (6/26, 1/16);
  1'i belirsiz → "sor". Tepe kanıtı bunlardan yalnız birini kurtarıyor; daha gevşek tepe söylenmeyen partide de 8–19 dB
  tepe görüyor (Y-34, Y-35), ayrım sinyal düzeyinde çakışıyor.
- Ürün: tur 1 (TEPE_ACIK = false) kalır. İkili M-E2.4 %96,5 ✓ (≥ %95), gerçek kayıt 4/4 doğru, sahte 0/13 ✓.
- Yeniden açma koşulu: parti başına kaynak ayırma güveni ya da nota bilgili yeni kanıt (YASAKLI Y-22/Y-34 farkı yazılarak).

## K-058 — X5 hızlı notada hata yakalama ve değerlendirilemeyen: gerekçeli ENGEL (ana oturum, 04.12.2026) — X5 kısmı K-061 ile kaldırıldı

- Üç tur dev çift yarıda tutmadı: tur 1 a–h (#58) en iyi yakalama %90,7, değ. yok %11,8, genel haksız %0,2 → %3,2;
  tur 2 i (kalıntı dışlama) haksız %4,8 → %4,0, diğerleri aynı (Y-36); tur 3 j/k (ölçüm katmanı) yakalama ≤ %90,7,
  değ. yok %11,8 (Y-37). Kural "3 yöntem → gerekçeli ENGEL"; tek yarıya gidilmedi (seçim yarısında bile tutmadı).
- Gerekçe (ölçülen): yakalamayı açan c (zincir kesme) doğru notada haksız cezayı da açıyor; haksız ve gerçek hata
  kareleri aynı sınıflarda (önceki perde, > 600 c kaba ölçüm, az sesli kare). 250 ms altındaki notada SwiftF0'ın tek
  başına verdiği perde, hatayı haksızdan ayıracak kadar güvenilir değil.
- Ürün: X5 bayrakları kapalı kalır (X5Ayar.URUN); bugünkü davranış hızlı notayı birime katıp merkezi puanlar → doğru
  notada haksız sentetikte %0,2, gerçek kayıtta %4,9 (Bas %10,4), zincirleme yok. Haksız ceza ölçütü (≤ %5) gerçek kayıtta
  sınırda; gerçek kayıt denetimi #59/#60 sonucuyla ayrıca yazılır.
- Yeniden açma koşulu: hızlı nota için ayrı eğitilmiş perde kestiricisi ya da nota başı modeliyle ortak kestirim (v6/v9
  ses katmanı), YASAKLI Y-36/Y-37 farkı yazılarak.

## K-059 — v4.1 A1, A3 (tutti), A4 gerekçeli ENGEL; A2 açık kalır (ana oturum, 04.12.2026)

- GOREV-7 §9: A1–A4 "yeni yöntemle denenmiş, önce → sonra ölçülmüş" ise ENGEL olabilir. Kural "3 yöntem → ENGEL".
- **A1 (Kızılcık Bas haksız ≤ %5):** denenen yöntemler Y-1, Y-2, Y-3, Y-4 (G5/G6 T1), Y-12 (plato/vibrato merkezi),
  Y-13 (belirsiz → değ. yok), Y-14 (A1 v1–v2), Y-19 (hakem güncellemesi ölçüte), E2 §6 arka plan kuralı (#46: %8,07 →
  %7,3), X5 tur 1–3 (hızlı notada ölçüm katmanı). Bugün %7,3, değ. yok en kötü %1,23. Kök: kayıt mp3 + bas aralığında
  SwiftF0/YIN perde güveni; Soprano %2,8, Alto %0,8, Bisiklet Bas %0.
- **A3 tutti (%95 ≤ 150 ms, kaçırma ≤ %2):** Y-5, Y-6, Y-10, Y-11 (yerel hizalama 1–2), NMF=1 (#51, 256 → 348 ms);
  #56: 255,8 ms, %4,09. Tek parti ✓ (149,5 ms, %1,81).
- **A4 (hizalama hatası sıçraması 0):** aynı hizalayıcı yöntemleri (Y-5, Y-6, Y-10, Y-11); #56'da 7 (Bisiklet Bas 3,
  Kızılcık Bas 1, J'entends tutti 3). Müzikal 12 ve notada yok 3 ayrı.
- **A2 (hata yakalama ≥ %99, oktav ≥ %98) açık:** yalnız Y-3 ve Y-13 hedefe yönelikti; kaçan 4 oktav hatasının hepsi
  Kızılcık Bas. Bir yöntem turu daha denenir; tutmazsa ENGEL.
- Yeniden açma: v6/v9 ses katmanında bas aralığı için ayrı perde kestiricisi; tutti için parti ayırma (X4 B) sonrası hizalama.

## K-060 — Ana talimat v4.1 + v5 (Ekrem, 04.12.2026)

- `docs/gorevler/ANA-TALIMAT-v5.md`; önceki dağınık talimatların (hız K-052, sürekli geliştirme, sıra, takvim, ölçüm
  hızlandırma) yerine geçer. Soru yok; belirsizlik → DEVIR "varsayım". Her 6 saatte DEVIR üstüne "Hedeflere yetişiyor mu".
  DEVIR üstünde "EKREM İÇİN ÖZET" (≤ 10 satır). Durma yalnız geri alınamaz işlem / değişmez kural / kökten tasarım.

## K-061 — X5 ENGEL'i kaldırıldı; üç yaklaşım ailesi paralel (Ekrem, 04.12.2026)

- K-058'in X5 kısmı geri alındı. Gerekçe (Ekrem): hızlı notada haksız ceza asıl gerçek kullanım şikâyeti; önceki üç tur
  (a–h, i, j/k) aynı aile (kare düzeyi düzeltmeler).
- Aileler aynı anda üç alt ajanda (Opus, high): (1) nota düzeyi (X4 A nota başı + kararlı kısımdan tek perde, geçiş
  dışlanır); (2) öğrenilmiş karar (nota + hedefsiz komşu bağlamıyla doğru/hatalı/değ. yok sınıflandırıcısı; Y-1 yasak);
  (3) kanıt birleşimi (SwiftF0 + YIN + Basic Pitch; çelişkide gri). Her biri ön-kayıt + YASAKLI farkı + çift/tek yarı +
  gerçek kayıt hızlı pasaj raporu. Kazanan Söyle ve Kontrol çekirdeğine; üçü de tutmazsa yeni gerekçeli ENGEL.

## K-062 — Sıra v4.1 → v5 → v4.2 → v4.3 → v6 (Ekrem, 04.12.2026; K-049/K-050 sırasını değiştirir)

- v5 v4.1'i beklemez, paralel başlar (dal v5-kontrol). Hedef: X5 5 Aralık; v4.N 5–6 Aralık; Kontrol Android ilk önizleme
  6 Aralık, tamamı 6 akşamı–7 Aralık; Kontrol web 8 Aralık; sonra v4.2, v4.3.

## K-063 — X5 süresince alt ajan sınırı 5 (Ekrem, 04.12.2026)

- CLAUDE.md kuralı 7'nin (en fazla 3) geçici istisnası; X5 bitince yeniden 3. Mekanik işler Sonnet, tasarım/ölçüm yorumu
  ve birleştirme öncesi inceleme Opus.

## K-064 — Ölçüm hızlandırma (Ekrem, 04.12.2026)

- Ara sonuç önbelleği (kilit: önbellekli = önbelleksiz bit bit; disk sınırı), tek geçişte eşik taraması, sentetik
  ölçümler GitHub Actions matrix'te (yerel ile birebir aynı değilse kullanılmaz; gerçek kayıt GitHub'a asla), yerelde
  doğruluk ölçümleri eşzamanlı (süre ölçümleri yalnız makine boşken). Veri güvencesi: VERI-ENVANTERI.md + scripts/veri_kur.sh.

## K-065 — Bas aralığı perde güveni: ENGEL kabul edilmez, şimdi açılır (moderatör denetimi, Ekrem onaylı, 04.12.2026)

- K-059'daki A1 ENGEL'i ve A2'nin bas kısmı geri alındı; v6/v9'a ertelenmez. Ortak kök: bas aralığında perde güveni
  (A1 Kızılcık Bas haksız %7,3; A2 kaçan 4 oktav hatasının hepsi Kızılcık Bas; X5 gerçek kayıtta Bas hızlı haksız %10,4).
- İş: bas aralığına özgü perde kestirimi (alt harmonik/temel doğrulaması, yalnız bas aralığında daha uzun pencere, bas
  aralığında SwiftF0–YIN çelişkisinde gri). Ön-kayıt, eğitim/dışarıda tutulan yarı; A1, A2 ve X5 Bas için önce/sonra;
  diğer partiler gerilemez. X5 ailelerinin yanında 4. iş (A2 teşhis ajanı bu işe genişletildi; alt ajan sınırı 5 korunur).

## K-066 — A3/A4 tutti: ENGEL kabul edilmez; X4 (B) parti ayırma sonrası hizalama bir tur (moderatör, Ekrem onaylı, 04.12.2026)

- K-059'un A3 tutti ve A4 ENGEL'i askıya alındı. K-059'da yazılan yeniden açma yöntemi (X4 B parti ayırma sonrası
  hizalama) hazır (X4 B tutti SDR artışı 8,05 dB ✓). Bir tur denenir (ön-kayıt; NMF=1 #51 farkı yazılır: o eski ayırma
  yoluydu); tutmazsa gerekçeli ENGEL geri gelir.
- EKREM İÇİN ÖZET'te önizleme numarası her güncellemede gerçek son etiketten yazılır (şu an v4.1.0-deneme.351).

## K-067 — A3 tutti ve A4: K-066 turu tutmadı, gerekçeli ENGEL geri geldi (04.12.2026)

- Ön-kayıtlı tek tur (PROGRESS "A3/A4 tutti tur (K-066)"; bayrak `AYIRMA_X4B=1`, kuyruk #62, 2d29865): tutti %95 nota
  başı sapması 255,8 → 255,2 ms (hedef ≤ 150), kaçırma %4,09 → %3,75 (≤ 2), ortanca 20,5 → 14,5 ms; tempo sıçraması
  toplam 22 → 19, hizalama kaynaklı 7 → 4 (hedef 0). Tek parti değişmedi (149,5 ms, %1,81).
- Gözlem (doğrulanmadı, kök neden adayı): baskın olmayan partiler ayırmada yalnız −6…−14 dB; tutti kuyruğu ayırma
  kalitesiyle sınırlı. K-066'nın koşulu gereği A3 tutti ve A4 gerekçeli ENGEL; bayrak kapalı kalır.
- Yeniden açma koşulu: parti ayırmada baskın olmayan partilerde ≥ +6 dB ek SDR sağlayan bir yöntem (ön-kayıtla).

## K-068 — X5 hızlı nota: beş aile tükendi, gerekçeli ENGEL (ana oturum, 04.12.2026)

- K-061 ile açılan X5'te beş yöntem ailesi tutmadı: r kanıt birleşimi (Y-38), p nota düzeyi (Y-39), q öğrenilmiş karar
  (Y-41, en iyi hızlı yakalama %79,9; hedef %95), s spektral tek kestirim (Y-42), t perde sınıfı spektral + oktav ürün/kör
  kararından (Y-48; oktav payı %18–24 → %2,3–2,7 ile oktav çözüldü, ama oktav içi perde SwiftF0'dan kötü: doğru hızlı
  notada |r| > 100 c %6,0 → en iyi %16,1, eşik ≤ %3,0).
- Gerekçe (ölçülen): 250 ms altındaki notada bu cihazda kullanılabilen hiçbir hedefsiz kestirici (SwiftF0, YIN, Basic
  Pitch, SHS, ACF) doğru notayı hatalı notadan ayıracak kadar isabetli perde vermiyor; karar katmanı da ölçüm katmanı da
  denendi. Ölçüt gevşetilmedi.
- Ürün: bütün X5 bayrakları kapalı (X5Ayar.URUN değişmez); hızlı notada bugünkü davranış sürer.
- Yeniden açılma şartı: hızlı notada (< 250 ms) doğru notaların ≤ %3'ünü > 100 c saptıran yeni bir perde kestiricisi
  (dev çift teşhisinde ölçülmüş) ya da Ekrem'in ölçüt kararı.

## K-069 — A2 kör oktav ürün yoluna alındı; K2 test kümesinde bir kez doğrulanır (05.12.2026)

- Ürün varsayılanı = kuyruk #65'te ölçülen yapılandırma: `OktavKarari` kurucusunun varsayılanı `korOktav = true`,
  `korEnAzKare = 0` (`OktavKarari.URUN_KOR_OKTAV`, `URUN_KOR_EN_AZ_KARE`). Ürünün tek oktav adımı
  `SoyleSonrasiOlcum.oktavla` bu varsayılanla kurar: Android `SoyleAnalizi.oktavKarari` (ağır iş "oktav" adımı) ve web
  `soyleSonrasiZinciri` (web'de Basic Pitch kanıtı yok; oktav adımı bugün de ölçümleri değiştirmez) aynı işlevi çağırır.
- Bit bit denklik: `A2UrunDenklikTest` — ürün `oktavla` çıktısı = GercekPuanTest yolunun `A2_KOR_OKTAV=1 A2_KOR_KARE=0`
  çıktısı (sentetik kanıt ve gerçek Basic Pitch modeliyle); `A2_KOR_OKTAV=0` aynı girdide farklı (ayırt edici).
- Ölçüm testleri (GercekPuanTest, KulliyatPuanTest, KulliyatX2Test) varsayılan olarak ürünü ölçer; `A2_KOR_OKTAV=0` eski
  davranış (önce/sonra), `A2_KOR_KARE=<n>` kare eşiği (`A2Olcum`). GercekPuanTest önbellek anahtarı varsayılanda #65'inkiyle
  aynı (`|a2kor0`), `A2_KOR_OKTAV=0`'da #46'nınkiyle aynı.
- Gerekçe: #65 örneklem içinde A2'yi tutturdu (yakalama %99,1, oktav %100, değ. yok değişmedi, A1 değişmedi); parametreler
  aynı kayıtların teşhisinden (örneklem içi) → v4.1 kilometre taşında K2 test kümesi (`scripts/kulliyat_olc.py --kume
  test`) bir kez koşulur; A2 satırı ancak dev ve test birlikte tutarsa ✓. Tutmazsa ürün varsayılanı geri alınır
  (`URUN_KOR_OKTAV = false`) ve YASAKLI-YONTEMLER'e yazılır.
- Maliyet: kör adım her notada Basic Pitch'e sorar (JVM'de 3 notada 62 → 144 ms); telefonda analiz süresi ölçülmeli.

## K-070 — Ekrem kararları: form doğrusu, Kontrol ritim, bas aralığı, limit düzeni (05.12.2026)

1. FormDuzeltmeTest şartı değişmez, dosya yüklenmez: `testdata-ozel/dogru/form/` eldeki üç PDF'ten (vektör PDF + gözle
   denetim) yeniden üretilir, kaynağı VERI-ENVANTERI'ne yazılır, tam ölçüm yeniden koşulur.
2. Kontrol ritim ölçütü (100 ms) değişmez. Doğal zamanlama sapması Ekrem'in gerçek kayıtlarından ölçülür, külliyat buna
   göre (gerçekçi, kötümser değil) yeniden üretilir; gerçekte de 100 ms ayırt edilemiyorsa kanıtıyla raporlanır.
3. X5 ENGEL (K-068) kabul. Gerçek kayıtta hızlı notada sorun bas aralığında (genel haksız %4,9, Bas %10,4): bas aralığına
   üç yöntem — alt harmonik/temel doğrulaması, yalnız bas aralığında uzun pencere, K-069 kör oktav yolunun bas perde
   sınıfına genişletilmesi. Ön-kayıt; A1 ve X5 Bas önce/sonra. v4.N'nin önündeki tek açık iş.
4. Haftalık limit: mekanik işler Sonnet alt ajanlarda; tekrarlanan ölçümler önbellekten; bağlama uzun çıktı dökülmez.

## K-071 — A1 gerekçeli ENGEL; form testi için telifsiz sentetik girdi; Kontrol bölüm ritmi (Ekrem, 05.12.2026)

1. **A1 gerekçeli ENGEL.** Kızılcık Bas haksız %7,30 (hedef ≤ %5; değ. yok %1,1). Gerekçe: kırmızıların %58'i ölçüme göre
   gerçek tiz söyleyiş (SwiftF0, YIN ve çoğunda Basic Pitch aynı +50…+90 c); insan kulağıyla doğrulanmadı. Denenen beş
   yöntem tutmadı (Y-40, Y-49, Y-51, Y-52, Y-53). Etiket ürünün kendi ölçümüne dayanarak değiştirilmez (döngüsel olur).
   Açık iş: Ekrem Kızılcık Bas 90–120. saniyeyi dinler; TİZ ise dogru/ etiketi "kayıtta gerçek hata" olarak düzeltilir
   (kaynak: Ekrem kulak doğrulaması), A1 aynı kodla yeniden ölçülür, tutarsa ✓. v4.N bunu beklemez.
2. **FormDuzeltmeTest:** test şartı değişmez; Viva La Vida beklenmez. Kendi üretilen telifsiz bir notaya bilerek okunamayan
   form işareti konur, eser girdisi olarak eklenir; test o girdiyle geçmeli.
3. **Kontrol ritim (K-072 olarak uygulanır):** tek nota 100 ms kırmızısı yerine bölüm düzeyinde birikimli ritim uyarısı
   (acele, sürükleme, erken/geç giriş). Ölçüt tanımı ölçümden önce ön-kayda; temel gerçek doğal sapma (p95 128 ms);
   temiz kayıtta haksız ritim uyarısı ≤ %2.
4. Sonra hemen v4.N PR'ı ve sürümü.

## K-072 — Kontrol ritmi bölüm düzeyinde (Ekrem, 05.12.2026)

- Tek notalık 100 ms ritim kırmızısı kalkar (nota rengi yalnız perdeden; `SembolikKontrolMotoru.Ayar.notaRitim = false`).
  Gerekçe: gerçek doğal sapma p95 128 ms, tek nota düzeyinde ayrılamıyor (v5-ritim-onkayit).
- Yerine bölüm düzeyi birikimli ritim uyarısı (acele, sürükleme, erken/geç giriş); sözleşme değişmez: ERKEN/GEC türünde çok
  notalı `KontrolHatasi`, gösterilen tür `BolumRitim.tur` ile mevcut alanlardan; Android ve web'de turuncu Türkçe satır (R-3).
- Ön-kayıt `docs/olcumler/v5-bolum-ritim-onkayit.md`: dev'de TUTMADI (gerçek kayıtta haksız blok %8,6, büyük boy yakalama
  %1,8). Uyarı motor varsayılanında kapalı (Y-54); açmak ya da ölçütü yeniden ele almak Ekrem kararı.

## K-073 — form_isaret yalnız gerçek eserlerden (ana oturum, 05.12.2026)

- K-071 gereği FormDuzeltmeTest için eklenen `sentetik_form_coda` bilerek okunamaz kılınmış bir işaret taşır (test girdisi).
  `olcum_topla.py` `form_isaret`/`form_fazla` toplamına `sentetik_` adlı eserler katılmaz; ölçüt tanımı (gerçek eserlerde
  form işareti okuma doğruluğu, hedef ≥ %95) ve eşiği değişmez. Gerçek eserlerde 13/13 (%100), fazla 0. Sentetik eserin
  sonucu (4/5, eksik yalnız bozulan codayaGit@8) form-okuma.json'da ayrıca görünür.

## K-074 — v4.N gerileme kabulü (Ekrem onayı, 05.12.2026)

- Tam ölçüm #70 (67f077b) üç satırda en iyiden geriledi; Ekrem `gerileme-kabul.json`'u onayladı:
  - **Tutti medyan 20,6 → 20,5 ms:** iyileşmedir; bu satır için tam eşitlik şartı yerine yön denetimi doğru (kabul değeri
    tavan; gerileme kabulü değil). `olcum_topla.py` `"yon": true` satırlarını böyle denetler.
  - **Hoparlör kaçırma 12,0 → 13,3, kapsama 67,2 → 54,7:** hoparlörle puanlama ürün içinde kapalı (K-024). Kaynak bb52834
    (A3 yerel yeniden hizalama; git bisect #72; A2 değil, #71). Yerel hizalamanın tempo kazancı kullanıcı yolunda net
    (sıçrama 27 → 19, hizalama hatası sıçraması 11 → 4; #73 YEREL=0). **Şart:** hoparlör modu ileride açılacaksa bu
    gerileme önce giderilir (YOL-HARITASI hoparlör maddesi).
- Sonra v4.N: PR → testler yeşil → birleştir → imzalı APK + Türkçe sürüm notu.

## K-075 — Kontrol ritmi: Y-54'ten farklı iki yöntem, iki ajanda (Ekrem, 05.12.2026)

- Kontrol'de şu an ritim geri bildirimi yok (K-072, Y-54). Kural gereği Y-54'ten FARKLI iki yöntem, her biri ayrı
  varsayılan-kapalı ayar: (a) GİRİŞ — yalnız sus / nefes sonrası girişlerde erken / geç (önce gerçek kayıtlarda girişlerin
  doğal sapması ayrı ölçülür; yerel tempo referansı girişten önceki cümleden; eşik bu dağılımdan); (b) EĞİLİM — bölüm boyunca
  tempo eğilimi (acele / sürükleme), yazılı ↔ gerçekleşen zaman regresyon eğimi, güven aralığı doğal sapma ve κ'dan;
  fermata / rit. / tempo işaretli ölçüler hariç.
- İki ajanlı düzen: (a) dal `v5-ritim-iki`, ön-kayıt `docs/olcumler/v5-ritim-iki-onkayit.md`; (b) dal `v5-ritim-egilim`,
  `docs/olcumler/v5-ritim-egilim-onkayit.md`. Aynı külliyat ve aynı ölçüt: temiz kayıtta (r2 dev + gerçek 5 kayıt) haksız ritim
  uyarısı ≤ %2; seçim yalnız dev; değ. yok her satırda. YASAKLI numaraları: (a) Y-55 / Y-56'dan.
- Tutan yöntem ayarıyla açılır ve Android / web'de mevcut turuncu Türkçe ritim satırında gösterilir (R-3); tutmayan kapalı
  kalır ve YASAKLI'ya yazılır. Sözleşme `KontrolSonucu.kt` değişmez.
- **Sonuç (05.12 akşam): iki yöntem de TUTMADI → Kontrol ritim uyarısı gerekçeli ENGEL.** (a) giriş (Y-55): girişler gerçek
  kayıtta iç notalardan keskin değil (σ_MAD 68 / 62 ms, |d| p95 215 / 222 ms); r2 temizde haksız %16,7 (1/6), yakalama
  250 ms 0/46, 150 ms 0/54. (b) eğilim (Y-57): haksız tutuyor (r2 %0, gerçek %1,4) ama parçaların %65–92'si sınanamıyor,
  acele/sürükleme yakalama %20,8 (hedef ≥ %80). Birleşim ölçülmedi (kural: yalnız ikisi de tutarsa). Ortak kök neden: doğal
  tempo oynaması (κ %1,6, ~5 sn ufuk) ve seyrek notalı külliyatta kısa ufuk yok; dış zaman referansı yok.
  **Koriste görünen etki:** Kontrol ritim uyarısı vermez; nota rengi yalnız perdeden (K-072). Üç yöntem de varsayılan kapalı
  kodda kalır (`bolumRitim`, `girisRitim`, `ritimEgilim`). **Yeniden açma yolu:** K-076 referans üstüne kayıtta çalınan
  referans hizalanınca dış zaman referansı (hoca kaydının tempo eğrisi) elde olur; ritim o referansa göre (kayıt ↔ referans
  zaman farkı) yeniden ön-kayıtla denenir. Ayrıca yoğun notalı gerçek külliyat ya da ≥ 4 ölçü kalıcı eğilim hatası.

## K-076 — Kontrol'ün ana kullanım durumu: referans üstüne kayıt (Ekrem, 05.12.2026; en yüksek öncelik)

- Önceki "eşlikli kayıt" talimatının yerine geçer. Gerçek kullanım (S25+): korist, hocanın referans kaydı hoparlörden
  çalarken üstüne söyler; referansta piyano, diğer partiler ve çoğu zaman koristin kendi partisi (hoca sesiyle) vardır.
  Eski tasarım eşlikliyi istisna saydı (külliyat dev 122 eşliksiz / 28 eşlikli); motor "bulamadım" ya da "eşlik nedeniyle
  güvenilir değil" diyor.
- Referans sızıntısı gürültü değil, elde birebir bulunan bilinen sinyaldir: önce hizalama kanıtı (GCC-PHAT/çapraz ilinti,
  saat kayması doğrusal düzeltme, duraklatma/atlama için parçalı hizalama + kroma DTW yedek), sonra kayıttan çıkarılır.
  Kayıt sonradan işlendiği için nedensel olmayan, iki geçişli yöntemler serbest. Oda/hoparlör aktarımı kayıttan kestirilir.
  APK içinde, ağ yok (R-1).
- Girdi: "Kaydı alırken hangi kaydı çaldın?" (varsayılan: eserin kayıtlı referansı; dosya/WhatsApp; "hiçbir şey").
  Referans seçilmemiş/yanlışsa kitaplıktaki referanslarla çapraz ilinti, eşleşen önerilir. Kulaklıklı kayıt aynı yol.
- Çıkarma üç yöntem aynı anda, ön-kayıtlı: (a) FDAF/NLMS ya da Kalman yankı giderici + Wiener son süzgeci; (b) açık lisanslı
  hazır AEC (WebRTC AEC3 / SpeexDSP, BSD) çevrimdışı, lisans/boyut/hız tablosu; (c) (a)/(b) + nota bilgili kalan temizleme.
- Kritik risk: referansta koristin kendi partisi. Nota başına korist enerjisi / kestirilen kalıntı; kalıntı baskınsa gri,
  asla yeşil. Zorunlu testler: korist susarken puanlanan nota ≤ %1 ve yeşil = 0; korist bilerek yanlışken hata yakalama ≥ %98.
- "Eşlik nedeniyle güvenilir değil" kaydın tamamı için yalnız temizleme başarısızsa (gri > %10); varsayılan nota düzeyinde gri.
- DoD (ana satır): yer ≥ %99 (duraklatmalı ≥ %98); susarken puanlanan ≤ %1, yeşil 0; haksız ≤ %5; yakalama ≥ %98 (aynı
  parti referanstayken ayrıca); değ. yok ≤ %10; tümüyle güvenilmez kayıt ≤ %5; eşliksiz ve kulaklıklı v5 DoD gerilemez;
  3 dk kayıtta S25+ süresi (temizleme dahil). Ölçütler gevşemez; gerçek kayıt sentetikle çelişirse gerçek kazanır.
- K-024 (canlı Söyle'de hoparlörle puanlama kapalı) aynen kalır; çözüm ölçümle kanıtlanırsa Söyle'de hoparlör modunun
  yeniden açılması YOL-HARITASI'na öneri olarak yazılır.
- Sıra: teşhis → hizalama → temizleme; her ölçülen iyileşme önizleme. Ritim alt ajanda, v4.N ve hızlandırma durmaz.

## K-077 — OMR bellek testi ENGEL ile uyumlu; ağır iş kilidi; Kontrol ritim ENGEL kabulü (Ekrem, 05.12.2026)

- **OmrBellekTest:** test tepe PSS'i ölçüp 300 MB HEDEFİNİ raporlamaya devam eder (NU_TEST satırı); KALMA sınırı K-038'de
  gerekçeli ENGEL olarak kabul edilen 544 MB'tır, aşılırsa test düşer. Gerekçe: yeni gevşetme değil, mevcut ENGEL (K-038) ile
  testin uyumu; 3 Aralık'tan beri (K-035, 32 bit modeller) test 433–450 MB ile kırmızıydı ve PR #12'yi (v4.N) kilitliyordu.
  Bellek 544'ü aşarsa gerileme olarak yakalanır.
- **Ağır iş kilidi:** makine 4 çekirdekte yük 22–27 iken paralellik ters tepti (gönderimler 40 dk sınırında öldü). Gradle
  testleri, gönderim öncesi kanca, ölçümler (kuyruk), tam ölçüm ve APK derlemesi `scripts/agir_is.sh` (flock semaforu)
  içinde aynı anda EN FAZLA 2. Kod yazma, okuma ve belge işleri serbest. Gönderim öncesi kanca yalnız belge değişen
  gönderimde (*.md, docs/, PROGRESS*) derleme/testleri atlar (uyum kontrolü koşar); kod değiştiyse testler aynen koşar; CI
  aynen koşar.
- **Kontrol ritim (K-075):** üç ayrı yöntemle (Y-54, Y-55, Y-57) gerekçeli ENGEL kabul. Kontrol şimdilik yalnız perde
  değerlendirir; arayüzde ritimle ilgili yanıltıcı öğe kalmaz. Yeniden açma yolu K-076 referans tempo eğrisi.

## K-078 — Önizleme adı v5.0.0-deneme.N (moderatör denetimi, Ekrem onaylı, 06.12.2026)

İş dalı (ccr-*) ve bütün deneme dallarının önizlemeleri v5 içeriği taşıdığı için bundan sonra `v5.0.0-deneme.N`,
başlık "Nota Uyumu 5, önizleme N" (`android.yml` KAYNAK_ETIKETI). main sürümleri `v4.N`; v4.416 olduğu gibi kalır.
Etiket numarası iş akışının run_number'ı; v5-kontrol dalının eski v5.0.0-deneme.N etiketleriyle çakışmaz (aynı sayaç).

## K-079 — Geri sarmada "son geçiş kazanır" (Ekrem, 06.12.2026)

Korist bir yeri geri sarıp yeniden söylediğinde ürün yalnız SON geçişi değerlendirir; bu ürün davranışı olarak kalır
(koristin düzeltilmiş hâli değerlendirilir). Refüstü külliyatının etiketi ve ölçüt buna uyar: geri sarılan bölümde hatalı
nota, yalnız son geçişte söylenen hâliyle sayılır; önceki geçişlerdeki hatalar yakalama paydasından çıkar. Bütün
geçişleri birleştirme yolu (Y-69) kapalı kalır. Gerekçe: puanlama ajanının (b) teşhisinde (dev-ek eğitim, kâhin)
kulaklıkta 6 kaçak yalnız bu tanım çelişkisinden geliyordu (ürün değil, ölçüt tanımı).

## K-080 — Ölçüt değişikliği: haksız → gri takası gerileme sayılmaz (Ekrem, 06.12.2026; R-3 ile uyumlu)

Bir aday, haksız kırmızıyı griye çevirerek griyi artırdığında aşağıdaki ÜÇ şart BİRLİKTE sağlanıyorsa "gri gerilemez"
ölçütü ihlal edilmiş sayılmaz:
1. haksız ceza azalır (oran ve nota sayısı olarak);
2. gri ≤ %10 kalır (M-RU gri hedefi; her koşul ayrı);
3. hata yakalama düşmez.

Biri sağlanmazsa eski kural geçerlidir. Gerekçe: R-3 belirsizliğin kırmızı değil "değerlendirilemedi" olmasını ister;
haksız kırmızıyı griye çevirmek R-3'ün yönündedir. Eski kural (her gri artışını gerileme saymak) haksız kırmızıyı azaltan
her adayı reddediyordu (Y-70, Y-71, Y-80'in bir bölümü). Bu bir gevşetme değil, R-3'e uyum; "değ. yok yükselerek gelen
iyileşme sayılmaz" kuralı yakalama ve yer için aynen geçerlidir. Açık K-076 ön-kayıtlarına (v5-sizinti-c-onkayit,
v5-refustu-kacan, v5-refustu-yer-siniflama) ölçümden önce işlenir; geçmiş kararlar (Y-70, Y-71, Y-80) yeni şartla yeniden
ölçülür, eski ölçümle seçilmez.

## K-081 — Kontrol kapsamı: yalnız koristin kendi sesi; referans hoparlördeyken kayıt kapsam dışı (Ekrem, 06.12.2026)

- **Karar:** Kontrol yalnız koristin kendi sesinin olduğu kayıtlar içindir: eşliksiz kayıt ya da referansı kulaklıktan
  dinleyerek alınmış kayıt. Referans hoparlörden çalarken alınan kayıt KAPSAM DIŞI. K-076'nın "ana kullanım durumu"
  hükmü kaldırılır; K-076 "kapsam dışı (K-081)" olarak kapanır.
- **Gerekçe (ölçüm):** v3 + K-079 dev eğitim yarısında referans üstü (ANA) yakalama %74,4 (değ. yok %24,4), gri %25,9;
  kâhin hizada bile yakalama %83,3, gri %15,7 (hedef ≥ %98, gri ≤ %10). Tur 1–6'da 20'yi aşkın yöntem (Y-62…Y-92)
  ölçüldü; tutan aday kalmadı (tur 6: C3, 9-A, A1, A2 tutmadı). Sızıntı/hizalama/öğrenilmiş model turları durur.
- **Ürün:** Android'de "Deneysel: referans üstüne kayıt" anahtarı arayüzden kaldırılır; `KontrolAyari.deneyselRefustu`
  ve bayraklı yöntemler kodda varsayılan kapalı kalır (bayrak kapalıyken motor bit bit aynı; RefustuEsitlikTest).
  Android + web Kontrol ekranında kayıt seçmeden önce not: "Kontrol yalnız kendi sesinin olduğu kayıtlarda çalışır.
  Referansı kulaklıktan dinleyerek kaydet; hoparlörden çalan eşlik ya da başka sesler varsa sonuç verilemez."
  Eşlik kapısı eşlik algılarsa "güvenilir değil" damgası yerine aynı açıklama + ne yapılacağı gösterilir (R-3).
- **v5 DoD:** kulaklıklı ve eşliksiz kayıt için (GOREV-v5-KONTROL §E ölçütleri aynen; gevşetme yok); v3 külliyatıyla
  ölçüm, kabul testleri, test kümesi bir kez, tam gerileme → v5.0; sonra v4.2 → v4.3. K-076 DoD satırları (yer ≥ %99,
  susar ≤ %1, ANA yakalama ≥ %98 …) v5 DoD'dan çıkar.
- **Yeniden açma yolu:** referans üstü kayıt ancak yeni bir Ekrem kararıyla ve Y-62…Y-92'den farkı yazılmış bir yöntemle
  yeniden açılır. K-024 (canlı Söyle'de hoparlörle puanlama kapalı) aynen kalır.

## K-082 — Ana hedef: "Doğru söyleyen insanı hatalı gösterme" (Ekrem, 06.12.2026; bütün işlerin önünde)

- **Bağlam:** gerçek kullanımda korist doğru söylese de Söyle canlı göstergesi, Söyle sonucu ve Kontrol sürekli kırmızı
  gösteriyor; insan sesi (vibrato, kayarak giriş, akort kayması, zamanlama) robot gibi değil. Sentetik korist
  (OrnekSoyleyis: vibrato ±15 c, kayma yok) haksız ceza ölçümlerini iyimser yapıyor.
- **Karar:** ±25 c tolerans ve kırmızı eşiği (hataCent) DEĞİŞMEZ; değişen, toleransın uygulandığı şey: anlık kare yerine
  notanın algısal perdesi (sabitlenme → bırakılma, vibrato döngüsü ortalaması) ve müzikal zaman penceresi. Akort kayması
  nota nota kırmızı üretmez, ayrıca bildirilir. Canlı göstergede kırmızı yalnız ≥ 200 ms süren sapmada.
- **Ölçütler:** insan doğrusu külliyatında (gerçek + insanlaştırılmış) haksız kırmızı ≤ %5 her partide; canlı yanıp sönme
  ≤ 1/dk; yakalama ≥ %98, A2 ≥ %99 gerilemez; değerlendirilemeyen ≤ %10; v4/v5 ölçütleri gerilemez. Gerçek ses sentetikle
  çelişirse gerçek kazanır. Ayrıntı: `docs/gorevler/GOREV-INSAN-DOGRUSU.md`.
- **Sıra:** bu iş bütün işlerin önünde; v4.2/v4.3 alt ajanlarda sürebilir. v5.0 bu işe bağlı (Kontrol aynı çekirdek).

## K-083 — Porte görünümü: OpenSheetMusicDisplay 3.0.0 (ana oturum, 07.12.2026; Görev 7 §5.1, v4.2)

- **Karar:** porte görünümü OSMD 3.0.0 (BSD-3-Clause) ile; web'de doğrudan, Android'de çevrimdışı WebView
  (`WebViewAssetLoader`, ağ yok, R-1). Verovio WASM (LGPL-3.0) ve Verovio NDK reddedildi. Eser ölçü dilimleriyle
  çizilir (görünen + sonraki dilim).
- **Ölçüm (kuyruk #108; 5 tekrar ortancası, masaüstü ve 4× CPU):** gzip 0,38 MB / 2,37 MB; yükleme 1,7–2,3× hızlı;
  672 ölçülük eserde görünür kısım 1,7–2,3×, tamamı 1,5–1,7× hızlı; JS yığını 14,3 / 31,6 MB. Tek ters satır: 8 ölçülük
  parçada 4× yavaşlatmada Verovio çizimi hızlı (521 / 779 ms), yükleme + ilk dilimde OSMD yine önde (1 401 / 1 599 ms).
  Ayrıntı `docs/olcumler/v42-porte-karsilastirma.md`.
- **Açık:** 4× benzetimde yükleme + 8 ölçü 1,4 sn; "ilk çizim ≤ 1 sn" hedefi bu benzetimde tutmuyor (Görev 7 §9: ENGEL
  gösterilemez). Yol: kütüphane ekran açılmadan önceden yüklenir, dilim boyu kuyrukta ölçülerek seçilir, gerçek değer
  S25+ cihaz kontrolü raporuyla doğrulanır.

## K-084 — K-082 D canlı gösterge: deneysel anahtarla önizleme; varsayılan kararı Ekrem'de (07.12.2026)

- Ölçüm (ön-kayıt + EK 1–3, `docs/olcumler/k082-D-sonuc.md`): ≤ 1 yanıp sönme/dk ölçütü tutmadı (dış: sentetik 3,3/dk,
  Bas 8,1; gerçek 1,5). Bu yüzden `ScoringSettings.canliAlgisal = null` ve `PracticePrefs.yeniCanliGosterge = false`
  (varsayılan kapalı); kapalıyken canlı derece bit bit eski.
- Önizlemeye yalnız deneysel anahtar girer (Android, Gelişmiş): SwiftF0 akışı (`CanliSwiftGirdi`, ayrı iş parçacığı,
  sabit gecikme ≈ 269 ms) + `CanliAlgisalAyar.URUN_ADAYI` (150 ms ortanca pencere, sabitlenme öncesi kırmızı yok,
  250 ms histerezis, oktav katlama yok). Tolerans ve hataCent aynen.
- Geçiş payı ve oktav histerezisi alınmadı (hata gösterme %62–74'e düşüyor; Y-150). Canlıda X2 kapısı alınmadı (Y-151).
- Açık: S25+ gecikme/işlem yükü; web'de SwiftF0 girdisi; Bas'ta 8,1/dk (A/O sonuçlarıyla yeniden); varsayılan kararı.


## K-085 — OSMD porte: ağ izin listesine XMLHttpRequest satırı ONAYLANDI (Ekrem, 07.12.2026)

- Karar: `scripts/uyum/ag-izinli.txt`'e `app/src/main/assets/porte/opensheetmusicdisplay.min.js:*XMLHttpRequest*` eklenir;
  `v42-porte` iş dalına birleşir.
- Gerekçe: satır değiştirilmemiş OSMD 3.0.0'ın adresten MusicXML okuma yoludur; sürücü OSMD'ye yalnız metin verir, kod
  yolu ölüdür. Ayrıca üç bağımsız engel: Android'de INTERNET izni yok, sayfada CSP `default-src 'none'`, WebView ağ
  yüklemeleri kapalı ve bilinmeyen adres 403. R-1 (uygulama ağ çağrısı yapmaz) korunur.
- Seçilmeyen: OSMD'yi yamalayıp satırı silmek (SHA/lisans denetimi ve sürüm güncellemesi bakımı zorlaşır).
- Açık: porte performans ölçümü (kuyruk #109) sonucu; S25+'ta çizim ve 60 fps; sürüm APK'sı boyut farkı.

## K-086 — Limit tasarrufu: hafıza diyeti, alt ajan ≤ 2, dal temizliği (Ekrem, 07.12.2026)

- DEVIR yalnız son özet + karar bekleyenler + açık işler + dikkat + takvim; eskiler `docs/hafiza/arsiv/`.
- KARARLAR, YASAKLI, PROGRESS için `DIZIN-*.md` (numara + tek satır, `scripts/hafiza_dizin.py`); tam metin grep ile.
- Oturum ve alt ajan başlangıcında yalnız CLAUDE.md + DEVIR üstü + etkin görev dosyası.
- Aynı anda en çok 2 alt ajan (K-063'ün 5'i kalktı); birleşmiş dallar ve worktree'ler silinir; uzun çıktı bağlama dökülmez.
- Öncelik: (i) D canlı göstergenin S25+ önizlemesi, (ii) Kontrol eşlik kapısı yanlış alarmı, (iii) A algısal perde.
  P, O, C, B′ durduruldu (worktree'leri duruyor), slot açılınca sürer.

## K-087 — Kesin iyileşme kuralı; D, O1 k3, A1E+A2E varsayılan açıldı (Ekrem, 08.12.2026)

- Kural: bayrak arkasındaki aday, hedefe tam ulaşmasa da (1) gerçek kayıtta ana ölçütü iyileştirir, (2) hiçbir ölçüt
  gerilemez (hata yakalama, A2 ≥ %99, değerlendirilemeyen ≤ %10), (3) tam gerileme yeşilse VARSAYILAN olur. Hedef açık kalır.
- Aday tablosu (yeni ölçüm turu yok; mevcut sonuç belgeleri):

| Aday | Önce → sonra (ana ölçüt) | Gerileme | Karar |
|---|---|---|---|
| D canlı gösterge (`URUN_ADAYI`) | gerçek yanıp sönme 70,9 → 1,5/dk (Bas 27,0 → 0,4); gri %10,7 → %5,2 | Söyle sonucu değişmez; canlı gösterimde hata gösterme %89,5 → %86,4, gecikme 45 → 520 ms (bedel) | AÇ |
| O1 `k3` | gerçek haksız 45 → 43/881; gri aynı | gerileme denetimi: `A2UrunDenklikTest` kırıldı (bütünüyle alt harmonikte ölçülen nota artık düzeltilmiyor; A2 ≥ %99 kanıtı ürünü kapsamaz) | ÇIKARILDI |
| A1E + A2E (Kontrol) | eşliksiz haksız dev %2,5 → %0,6, dev-ek %1,0 → %0,6 | yakalama 9/9, 90/102 aynı; gri %0,6 → %2,3 ve %5,9 → %6,2 (≤ %10) | AÇ |
| C2b W12 | gerçek Bas %9,2 → %4,6 | −100 c kaydırmada gerçek yeşil +2,0 puan | uymaz |
| K2 S2 | gerçek 2/2 → 2/2 | — (iyileşme yok) | uymaz |
| M2/M3 | — | 6 hata gizlendi | uymaz |
| P2 / P3 | — | gerçek Alto 1,6 → 2,9 / sentetik 211 → 218 | uymaz |
| A V1–V4, B, O2, O3 | — | gerçek kötüleşti / yakalama düştü / gri arttı | uymaz |

- Varsayım (DEVIR'e yazıldı): "hata yakalama" kesin sonuçtur (Söyle sonucu, Kontrol); D'nin canlı gösterim bedeli ayrı
  satırda raporlanır. Web D yalnız sentetik (YIN girdisi, 7,5/dk) ölçüldü. A1E+A2E gerçek kayıtta eşlik kapısı nedeniyle ölçülemedi.
- Uygulama: `CanliAlgisalAyar.URUN_ADAYI` (Android `yeniCanliGosterge = true`, web `WebCore` ayarı), `KontrolAyari.motorAyari()`
  A1E+A2E. O1 açıldı, gerileme denetiminde çıkarıldı (`OktavAyar.URUN = KAPALI`); yeniden aday olması için A2 ile birlikte ölçülmeli.
- Sürüm adı: main `v5.N`, etiket `v5.0` (K-078'in main `v4.N` maddesini değiştirir).

## K-088 — Bekleyen iki karar: "Ekrem: öneri kabul" (08.12.2026)

- Göreli perde: Ekrem: öneri kabul. C kapalı kalır; Kızılcıklar Bass'taki 14 nota dinlenip ayrılınca C2b yalnız dış yarıda yeniden sınanır.
- Eşlikli notaların gösterimi: Ekrem: öneri kabul. Eşlik sızan notalar gri + "kulaklık tak". Uygulaması ön-kayıtlı ölçüm
  ister ("yeni araştırma yok" talimatı nedeniyle) v5.0 sonrası açık iş; v5.0'da davranış değişmedi.

## K-089 — Kayıt gecikmesi ve kısa nota zinciri: doğru söyleneni hata sayma (aday, 11.12.2026)

- İstek (Ekrem, 11.12): "notaları doğru söylemeye rağmen çok hata gösterebiliyor".
- Teşhis 1 (gecikme): Söyle'de ölçümler eşliğin çalma konumundan SABİT bir gecikme (`latencyMs`, varsayılan 120 ms,
  yalnız hoparlör bip'iyle ölçülür) düşülerek eser zamanına konur. Kulaklığın gerçek gecikmesi (Bluetooth) ya da
  koristin eşliğin arkasından gelmesi bunu 80–300 ms aşınca hızlı notalarda her notanın penceresine komşu notanın perdesi
  düşer. Ölçüm külliyatı (testdata-ozel) KayitAnalizi ile hizalanmış kayıtlardan oluştuğu için bu durum önceki
  ölçümlerde hiç görünmedi. Eşliksizde (K-024) koristin tempo kayması aynı etkiyi yapar.
- Teşhis 2 (zincir): 150 ms'den kısa notalar komşu birimle birleşir; zincir halinde birleşince (uzun nota + kısa + uzun +
  kısa …) birimin TEK merkez perdesi yanlış notayı gizliyor, kırmızı birim ise bütün notalarına (komşu doğru notalara) taşıyordu.
- Çözüm (ortak çekirdek, Android + web aynı):
  - `ZamanKaymasi` (yeni): kayıttaki kaymayı perde izinden kestirir, ölçüm zamanlarını geri taşır. Tek genel kayma
    (−0,25…+0,45 sn), uzun kayıtta 8 sn'lik pencerelerde pencereden pencereye ±0,12 sn yavaş değişim (en çok ±1,5 sn).
    Eşleşme akorttan bağımsız (sapma ortancası düşülür), kazanç eşiği var; kare dışlanmaz, gri üretilmez, perde değişmez.
    K-082 B'den (Y-180) farkı: nota nota sınır aranmaz.
  - `birimler(zincirSinirli)`: kısa nota zinciri, perdesi farklı ikinci bir uzun (≥ 150 ms) notayı birime katmaz.
    Birden çok perdeli birimde merkez perde uzun notaların karelerinden hesaplanır (`anaSapmalar`).
  - Ayarlar: `ScoringSettings.zamanKaymasi = ZamanKaymasi.URUN`, `zincirSinirli = true` (taslak PR'da açık).
- Benzetim (core jvmTest `InsanZamanlamaTest`, insan benzeri söyleyiş: legato kayma, vibrato, gürültü, nota başı
  sapması; 40 eser × tempo; her esere 4 yanlış nota):
  - Doğru söyleyişte haksız kırmızı: gecikme 80/150/250 ms yavaş eser %11,0/%24,9/%40,6 → %0; hızlı eser %3,6/%10,0/%20,1 → %0.
  - Tempo kayması %3 (eşliksiz): yavaş %53,2 → %1,6, hızlı %27,6 → %1,3.
  - Hata yakalama: yavaş %97,5–99,4 → %100; hızlı %50–61 → %90–94. Gri artmadı (%0–0,6).
- AÇIK (K-087 koşulu): gerçek kayıt ölçümü (testdata-ozel, A2 ≥ %99, tam gerileme) bu ortamda koşulamadı (veri yok,
  Android derlemesi dl.google.com'a erişemedi). Merge'den önce gerçek kayıtla ölçülmeli; gerilerse bayrak kapatılır.

## K-090 — Canlı göstergede oturum içi gecikme kestirimi (taslak; 11.12.2026)

- Sorun: K-089 son puanda kaydın gecikmesini kendisi buluyor; canlı rulo ve renk ise ölçümü ayardaki sabit gecikmeyle
  eser zamanına koyuyordu. Gerçek gecikme farklıysa her nota geçişinde komşu notanın perdesi bu notanın penceresine düşer,
  doğru söyleyiş canlıda kırmızı yanıp söner.
- Çözüm (ortak çekirdek, Android `SessionView` + web `WebCore` aynı): `CanliKayma` son 7,5 sn'nin güvenilir sesli
  karelerinden her 1 sn'de `ZamanKaymasi.kestir`'in genel kaymasını bulur (aynı aday aralığı, akorttan bağımsız eşleşme,
  kazanç eşiği), son üç kestirimin ortancasını kullanır. Yalnız yeni canlı göstergede (canliAlgisal açıkken); puan ham
  ölçümle hesaplanır. Kestirim değişince geri sıçrayan noktaya çizgi çekilmez.
- Benzetim (core jvmTest `CanliKaymaOlcumTest`, K-082 D ürün adayı, 30 eser; ölçüt değil):
  - Doğru söyleyişte kırmızıya geçiş: gecikme 150 ms yavaş 3,6 → 0,5/dk, hızlı 2,7 → 0,5; 250 ms yavaş 41,5 → 1,1,
    hızlı 38,6 → 1,7; tempo kayması %3 + 150 ms 58,9 → 31,1/dk (haksız kare %22,8 → %7,8). 0, 80, −80 ms'de 0 → ≤ 0,1.
  - Yanlış notayı kırmızı gösterme (yanlış perdenin kendi kareleri): her satırda aynı ya da daha iyi (ör. 80 ms yavaş
    %61,7 → %76,7), ±1 nota (n = 120) farkla eşit olanlar: 250 ms yavaş %78,3 → %77,5, −80 ms hızlı %51,7 → %50,8.
- AÇIK: gerçek kayıt ve S25+ denemesi yapılmadı (veri yok); merge'den önce ölçülmeli.

## K-091 — v7 pedagoji ilk parça: oturumlar arası çalışma planı (taslak; 11.12.2026)

- Ekrem'in talimatı (11.12.2026): v6 ve v7'ye veri istemeden başla. Kapsam: `docs/gorevler/GOREV-v7-PEDAGOJI.md`.
- `CalismaPlani.oner` (ortak çekirdek): ilerleme geçmişinin son 5 denemesi; bir ölçü en az 3 denemede puanlı,
  denemelerin en az %60'ında ve son denemede `Sonuc.ZOR_ESIK` (0,85) altındaysa kalıcı zor yerdir. Komşu kalıcı ölçüler
  en fazla 4 ölçülük döngüye birleşir, en fazla 2 döngü (en düşük ortalama önce). İlk döngüye tempo önerisi: ortalama
  < 0,60 → şimdiki tempo × 0,70, < 0,75 → × 0,85 (5'e yuvarlanır, en az %40, hızlandırmaz). Son iki denemede eşiği
  geçen ve önceki denemelerin çoğunda altında kalan ölçü "oturdu" bilgisi olarak gösterilir.
- Neden yalnız yavaşlatma: geçmiş denemelerin temposunu saklamıyor; hangi puanın hangi tempoda alındığı bilinmeden
  hızlandırma önerilmez (P2'de geçmiş biçimi tempo ile genişleyecek).
- Sonuç ekranı (Android `ResultScreen`, web `sonucEkrani`): "Birkaç denemedir zorlandığın yerler" düğmeleri döngüyü
  önerilen tempoyla açar. Kurallar ölçülmüş iddia değildir; metin "önerilir" der.
- Testler: core `CalismaPlaniTest` (9), app `CalismaPlaniEkraniTest` (2).

## K-092 — v7 pedagoji: tempo basamağı (taslak; 11.12.2026)

- İlerleme geçmişi denemenin tempo yüzdesini de saklar (`Deneme.tempo`, JSON'da isteğe bağlı "p"; eski kayıt null
  okunur, eski sürüm anahtarı yok sayar; biçim sürümü değişmedi).
- `CalismaPlani`: son iki deneme şimdiki tempoda (100'ün altında), aynı ölçü aralığında ve her ölçüsü 0,85'in
  üstündeyse tempo 10 artırılması önerilir (en çok 100). Tempo bilgisi olmayan denemeyle önerilmez. Sonuç ekranında
  "Tempo %N ile çalış" düğmesi aynı aralığı yeni tempoyla açar (Android ve web).
- Testler: core `CalismaPlaniTest` (+3), `IlerlemeGecmisiTest` (+1); app `CalismaPlaniEkraniTest` (+1).

## K-093 — v7 pedagoji: zor yerin türü (taslak; 11.12.2026)

- Sonuç ekranı zor yeri gösteriyor ama ne tür hata olduğunu söylemiyordu. `Sonuc.zorYerIpucu` (ortak çekirdek): zor
  yerin değerlendirilen notalarından (gri notalar sayılmaz, R-3; en az 3 nota) en az %60'ında ses %40'ın altındaysa
  "sesin duyulmadı"; değilse sesi olan notaların en az %60'ı aynı yöne tolerans dışında ve ortanca sapma en az 15 cent
  ise "notaların çoğu pes/tiz kaldı (ortanca N cent)". Karışık hatada söylenecek tek şey olmadığı için ipucu yok.
- Yalnız puanlamanın zaten verdiği bilgilerle; yeni ölçüm iddiası yok. Android ve web aynı karar ve metin.
- Testler: core `ZorYerIpucuTest` (6), app `CalismaPlaniEkraniTest` (+1).


## K-094 — v6 nota okuma ilk parça: görüntüden tempo işareti (ENGEL; 11.12.2026)

- GOREV-7 §7.1 / UYUM #186. Ön-kayıt `docs/olcumler/v6-tempo-onkayit.md`, sonuç `docs/olcumler/v6-tempo-sonuc.md`.
- Taban bu makinede yeniden üretildi (cairosvg yok; SVG sistem librsvg ile çizildi, depo dışı yedek): T1 eğitim
  %68,89 / %0, dış %62,16 / %0 (v4.3: %75,0 / %2,27 ve %56,76 / %0; fark görüntü çiziminden).
- Üç yöntem (T5 eğik bant + bölünmüş rit., T6 satır psm 7, T7 iki bant birleşimi) her biri eğitimde iyileştirdi;
  seçilen T7: eğitim %88,89 / %0, dış %81,08 / %2,70. Hedef (≥ %90, ≤ %5, iki yarıda) tutmadı → gerekçeli ENGEL
  (Y-145). Nota akışı değişmedi; test kümesi koşulmadı.
- Bayraklar (`TempoIsaretOkuyucu.egimBant`, `satirMetin`, `ikiBant`) varsayılan kapalı; uygulamada yazı okuma yok
  (K-019), ürün bağlaması değişmedi.

## K-095 — v6 nota okuma ikinci parça: Tesseract'sız rakam tanıma (birleşik TUTTU, Tesseract'sız ENGEL; 11.12.2026)

- GOREV-7 §7.1 / UYUM #186. Ön-kayıt `docs/olcumler/v6-rakam-onkayit.md` (Değişiklik 1–2), sonuç
  `docs/olcumler/v6-rakam-sonuc.md`. K-094'ün kökü (Tesseract küçük "♩=NN"'yi okuyamıyor; telefonda Tesseract yok).
- `TempoRakamTanici`: saf Kotlin şablon eşleme ("=" + eş aralıklı rakamlar, ♩, "rit."/"rall."/"a tempo"); şablonlar
  `scripts/v6_rakam_sablon.py` ile Verovio'nun külliyatla aynı yolla çizdiği el yapımı MusicXML'den
  (`TempoSablonlari.kt`). Ağsız, yeni bağımlılıksız.
- Seçilen R3 (rakam şablonları + sözcük şablonları + bulanık kopyalar): birleşik yol (T7 + tanıyıcı) eğitim
  %95,56 / %0, dış %91,89 / %2,70 → hedef TUTTU. Tesseract'sız yol eğitim %95,56 / %0, dış %89,19 / %2,70 → dışta 1
  işaretle tutmadı → ENGEL (Y-146). Nota akışı değişmedi; test kümesi koşulmadı.
- Bayraklar (`TempoIsaretOkuyucu.rakamTanici`, `sozcukSablon`, `TempoRakamTanici.bulanikSigma`) varsayılan kapalı;
  uygulamada yazı okuma yok (K-019), ürün bağlaması değişmedi. Birleşik yol Tesseract istediği için telefona
  uygulanamaz; Tesseract'sız yol hedefe ulaşmadan bağlama önerilmez (Ekrem kararı). Şablonlar tek yazı tipinden:
  gerçek basılı sayfalarla genelleme ölçülmedi.

## K-096 — v6 nota okuma üçüncü parça: Tesseract'sız yolda düşük çözünürlük / fotoğraf (ENGEL; 11.12.2026)

- Ön-kayıt `docs/olcumler/v6-dusuk-onkayit.md` (Değişiklik 1), sonuç `docs/olcumler/v6-dusuk-sonuc.md`. Hedef K-095'te
  dışta 1 işaretle kalan Tesseract'sız yol; dış kaçaklarının sınıfı (telefon / düşük çözünürlük; ♩ yerleştirme)
  ön-kayıtta beyan edildi, ayar yalnız eğitimde ve eğitim parçalarından üretilmiş 72 bozulmuş kopyada (üretecin kendi
  "telefon"/"dusuk" yolu, depo dışı betik, commit edilmez).
- D1 (♩'dan bağımsız işaret başı), D2 (bantlar sayılı vermezse sayfa portelerine göre sınırlı geniş arama bölgesi),
  D3 (üstte porte yoksa sayfa başına). Eğitim %95,56 → %97,78 / %0, eğitim-bozulmuş Tesseract'sız %73,33 → %88,00;
  ama dışta üçünün çıktısı R3Y ile birebir aynı (%89,19 / %2,70) → ENGEL (Y-148). Birleşik yol ve nota akışı
  değişmedi; test kümesi koşulmadı.
- Bayraklar (`notaBagimsizBas`, `genisBolge`, `genisSayfaBasi`) varsayılan kapalı; ürün bağlaması değişmedi.
  Sonraki adım dış harcamadan: eğitim-bozulmuş kalan kaçaklar ya da yeni dış küme (ana oturum / Ekrem kararı).
  Eğitim-bozulmuş tanısı porte bulucunun düşük çözünürlükte üst porteleri kaçırdığını gösterdi (ayrı iş).

## K-097 — v6 nota okuma dördüncü parça: düşük çözünürlük ve telefon fotoğrafında porte bulma (ENGEL; 11.12.2026)

- Ekrem onayıyla (porte bulmayı düzelt; önce ön-kayıt, sonra ölç; main'e birleştirme yok). Ön-kayıt
  `docs/olcumler/v6-porte-onkayit.md`, sonuç `docs/olcumler/v6-porte-sonuc.md`. Ayar yalnız dev eğitimde ve K-096'nın
  eğitim-bozulmuş kümesinde; dış her yöntem için bir kez; test kümesi koşulmadı. Doğru porte düzeni Verovio'dan
  (depo dışı betik, `testdata-ozel`), ölçüm `PorteBulmaKulliyatTest`.
- P1 (koyulaştırılmış sayfada yedek arama), P2 (+ eğimli şerit), P3 (+ eğime dik sistem çizgisi). Bugünkü yol tam
  bulduğunda yedek seçilmez. P3: porte bulma eğitim-bozulmuş %67,88 → %100, dış %84,10 → %100; Tesseract'sız tempo dış
  %89,19 → %97,62 / %2,38 (eğitim %95,74 / %4,26; değ. yok %0); nota doğruluğu dış %76,40 → %93,29.
- **Ön-kayıt kuralıyla ENGEL (Y-149):** P2/P3 eğitimde bağ aynıda geriledi (%99,17 → %99,09); kuralla seçilen P1 dışta
  bağ aynı, bağ bulma ve formlu formda geriledi; tempo hedefini de tutmadı (%87,80). Düşüş bileşim etkisi (yeni okunan
  parçalar, eşleşen nota artışı); ölçüt gevşetilmedi.
- Bayraklar varsayılan kapalı; `OmrPipeline` `StaffFinder.sayfaPorteleri`'ni çağırıyor (kapalıyken eski yolla aynı).
  Ürün bağlaması değişmedi. Karar bekleyen (ana oturum / Ekrem): bağ ölçütünün okunan nota arttığında karşılaştırma
  tabanı. Yeni ön-kayıt ve yeni dış kümeyle P3 yeniden değerlendirilebilir.

## K-098 — v6 porte bulma P3 yeni dış kümede yeniden değerlendirme (TUTTU; 11.12.2026)

- Ekrem'in seçimi (K-097 ENGEL'inden sonra): aynı telifsiz üreteçle yeni dış küme, önce ön-kayıt, bağ ölçütleri
  (bağ aynı, bağ bulma) yalnız P0 ve P3'ün ikisinin de okuduğu parçalarda (ortak küme); tüm parçalardaki bağ bilgi
  satırı. **Ölçüt değişikliği Ekrem onayıyla**; diğer ölçütler K-097 ile aynı. Ön-kayıt
  `docs/olcumler/v6-porte-yenidis-onkayit.md`, sonuç `docs/olcumler/v6-porte-yenidis-sonuc.md`. Kodda değişiklik yok.
- Yeni dış `testdata-ozel/kulliyat/dis-yeni` (commit edilmez): 72 parça / 94 sayfa (eski dışın kaynak × bozulma
  sayılarının iki katı), yalnız `dev` kimlikleri; eski eğitim/dış, bütün test ve duman parçalarıyla kimlik, nota
  imzası ve ezgi (benzerlik < 0,90) çakışması yok. P0 ve P3 birer kez koşuldu.
- P0 → P3: tempo birleşik %91,36 / %0 → %96,70 / %2,20, Tesseract'sız %90,12 / %0 → %95,60 / %2,20 (değ. yok
  %10,99 → %0); nota doğruluğu 80,05 → 94,64, parti 83,33 → 98,61, piyano 88,89 → 100, form 70,83 → 83,33 (formlu
  55,56 → 60,71), okunamayan %9,72 → %0; ortak küme (65) bağ aynı %98,90 → %99,00, bağ bulma %58,62 → %62,75; tüm
  parçalar bağ aynı %98,90 → %98,97 (bilgi); porte bulma %83,55 → %99,47.
- Bayraklar varsayılan kapalı, ürün bağlaması değişmedi, main'e birleştirme yok. Karar bekleyen (Ekrem / ana oturum):
  P3'ü ürüne bağlama (süre yaklaşık iki kat, telefonda ölçülmedi) ve ortak küme bağ tanımının kalıcı ölçüt olması.

## K-099 — v6 telefon yolu deneme sürümünde açık (11.12.2026)

- K-098'de tutan yol uygulamaya bağlandı: `OmrTelefonAyari.ac()` (porte yedekleri P3 + Tesseract'sız tempo işareti
  okuma R3Y; NotaOkumaKulliyatTest'in `NOTA_PORTE=P3`, `NOTA_TEMPO=R3Y` koşusuyla aynı ayar, `OmrTelefonAyariTest`
  denetler) ve `Library.importScanned` tempo işaretlerini boş yazı okuyucusuyla okur. Telefonda Tesseract yok (K-019 ile
  uyumlu). Çekirdekte bayraklar varsayılan kapalı kalır; yalnız uygulama açar.
- Yalnız ayrı deneme sürümü (ccr- dalı); main'e birleştirme yok. Ölçülmeyen: telefonda süre (porte bulma bulut
  makinesinde yaklaşık iki kat) ve gerçek telefon fotoğrafı. Deneme sürümünde Ekrem'in denemesiyle bakılır.

## K-100 — v6 sistem gruplaması S2 (ön-kayda göre TUTTU, yeni dışta etki yok; 11.12.2026)

- K-097 / K-098 açık kalanı: P3 açıkken eğitim-bozulmuşta 3 telefon sayfasında porteler sistemlere yanlış bölünüyordu.
  Sınıflandırma: 2 sistem sol baş (porte izi köşeli ayraç / sayfa kenarına taşıyor, 4 birim kapısı aşılıyor), 1 sistem
  perspektif (sistem çizgisi ≈ 0,06 eğik). Ön-kayıt `docs/olcumler/v6-sistem-onkayit.md`, sonuç
  `docs/olcumler/v6-sistem-sonuc.md`; ölçütler K-098 ile aynı, taban P3, ek satır doğru gruplanan sistem oranı.
- Yöntem: yalnız sistem boyları tutarsızsa yeniden gruplama; S1 düzeltilmiş sol baş (`StaffFinder.sistemSolBas`),
  S2 + sol başları birleştiren eğim (`sistemPerspektif`). S2: eğitim-bozulmuşta sistem %98,53 → %100, tam sayfa
  %96,59 → %100, parti 97,22 → 98,61, form (formlu) 77,78 (60,53) → 80,56 (65,79), nota doğruluğu 93,498 → 93,560;
  dev eğitimde çıktı aynı; tempo ve bağ her yerde aynı.
- Yeni dışta (bir kez) S2 çıktısı P3 ile birebir aynı: gerileme yok, tempo hedefi tutuyor, ama iyileşme de yok.
  Bayraklar varsayılan kapalı; `OmrTelefonAyari.ac()`'ta açılması ayrı commit olarak önerildi, yapılmadı (ana oturum /
  Ekrem kararı). Süre farkı yok.

## K-101 — v6 telefon yolunun hızı, çıktı değişmeden (11.12.2026)

- K-099'un telefon yolunda (porte P3 + Tesseract'sız tempo R3Y) homr dışındaki süre, çıktı birebir aynı kalarak
  düşürüldü. Sonuç `docs/olcumler/v6-hiz-sonuc.md`; döküm `HizOlcumKulliyatTest` (tek iş parçacığı, CPU saati, homr
  önbellekten), karşılaştırma `scripts/hiz_karsilastir.py`.
- Profil (önce): eğimli şerit taraması %60, boxMax %12, 1920 px'e boyutlama %9. Değişiklikler: şerit taraması koyu piksel
  sütun dizini üstünde (yuvarlama eşitliği kanıtlı; şüpheli sütun eski yoldan), dizin / koyulaştırılmış sayfa / kâğıt
  düzeyi denemeler arasında paylaşılır, boxMax kayan en büyük, boyutlamada konumlar bir kez, ışık dengelemede tablolar,
  tempo tanıyıcıda şablon kopyası ve toplamları bir kez. İsteğe bağlı `OmrPipeline.asamaOlayi` (aşama süresi için).
- Sayfa başına CPU ortancası (3 tekrar) önce → sonra: eğitim hazırlama + porte 746 → 149 ms (porte 528 → 52), tempo
  86 → 48 ms; eğitim-bozulmuş 740 → 143 ms (porte 513 → 49), tempo 100 → 46 ms; dış-yeni (bir kez) 728 → 131 ms,
  tempo 90 → 46 ms. Sistem boyları, porte sayıları, nota özeti ve tempo işaretleri üç kümede bütün koşularda birebir
  aynı; omr testleri yeşil, test beklentisi değişmedi.
- Açık: telefonda (ART) süre ve bellek ölçülmedi (dizin en kötü sayfada ≈ 6,6 MB geçici). Çıktıyı değiştirebilecek
  hızlandırmalar (yedekleri tutarlı sayfada atlamak, daha az eğim) yalnız öneri, ayrı ön-kayıt ister.

## K-102 — v6 telefon yolu: sistem gruplaması S2 ve hız birlikte (11.12.2026)

- K-100 (S2, ön-kayda göre tuttu) `OmrTelefonAyari.ac()` içinde açıldı; K-101 hız değişiklikleri (çıktı birebir aynı)
  aynı dalda birleştirildi. Birleşimden sonra S2 + R3Y yolunun çıktısı eğitim-bozulmuş kümede K-100'ün S2 dökümüyle
  karşılaştırılır (nota özeti, tempo işaretleri, porte/sistem sayıları birebir aynı olmalı); sonuç
  `docs/olcumler/v6-hiz-sonuc.md` sonuna eklenir.
- Yalnız ayrı deneme sürümü; main'e birleştirme yok. Telefonda süre ve gerçek fotoğraf hâlâ ölçülmedi.

## K-103 — v7 pedagoji P3: giriş gecikmesi ve uzun notada düşme ipucu EKLENMEDİ (veri yok; 11.12.2026)

- K-093'ün zor yer ipucuna GEC_GIRIS ve UZUN_NOTA_DUSME türleri eklenecekti, yalnız puanlamanın zaten hesapladığı
  alanlarla. Puanlama bu bilgiyi vermiyor: `NoteResult` yalnız accuracy, meanCents, voicedRatio, evaluated, medyanSapma,
  hizalamaGuvensiz, kisaBirim, neden, grup taşıyor; `PerformanceReport`'ta nota başına başlangıç sapması ya da nota
  içi perde gidişi (son kısım sapması, eğim) yok. `ZamanKaymasi` bütün kayıt için tek (ya da yavaş değişen) bir
  kayma kestirir, notaya ya da ölçüye özgü değildir ve rapora girmez; `Scorer` içindeki plato ve kare tanısı
  (`BirimTani`) da rapora çıkmaz.
- Bu yüzden iki tür de eklenmedi (yeni ölçüm iddiası yok, R-3, kural 3). meanCents ile medyanSapma farkından "sonda
  düştü" çıkarmak denenmedi: fark başta aşağıdan giriş (scoop) ya da akort kayması düşümünden de gelir, ölçülmeden
  söylenemez. Mevcut ipucu davranışı (SESSIZ > PES/TIZ) ve testleri değişmedi.
- Açık iş: bu iki ipucu için puanlamaya nota başına alan eklemek (ör. ilk sesli karenin nota başına göre gecikmesi,
  uzun notanın son üçte birindeki ortanca sapmanın plato merkezine farkı) ayrı bir ölçüm işidir; insan doğrusu
  kayıtlarında (K-082) yanlış ipucu oranı ölçülmeden ürüne girmez.

## K-104 — v7 pedagoji P4: zor yerde atlama (aralık) ipucu (taslak; 11.12.2026)

- Ekrem'in 11.12 talimatı (v6/v7'yi geliştir, veri isteme). K-093'ün zor yer ipucuna `IpucuTuru.ATLAMA` eklendi; öncelik
  SESSIZ > PES/TIZ > ATLAMA (yön ya da ses türü varsa o söylenir).
- Kural (`Sonuc.zorYerIpucu` → `atlamaIpucu`): zor yerde tolerans dışı (sarı/kırmızı) notaların en az 2'si ve en az
  %60'ı ([IPUCU_ORAN]) eserde bir önceki notadan en az 5 yarım ses (tam dörtlü) uzakta ve önceki nota en çok 0,5 sn
  önce bitiyor (daha uzun susma atlama değil, giriştir). Önceki nota zor yerin dışında olabilir. `yarimSes` bu
  atlamaların en genişi; metin aralığın adını verir (tam dörtlü … oktav, "oktavdan geniş").
- Yalnız notanın eserdeki yerine ve puanlamanın zaten verdiği merkez sapmaya bakar; yeni ölçüm iddiası yok (R-3, kural 3).
  Metin "önerilir" der, "atlama yüzünden" demez (GOREV-v7 Kurallar). Gri notalar sayılmaz; mevcut ipuçlarının davranışı
  ve testleri değişmedi (ZorYerIpucuTest +6 test).
- Android `zor_yer_ipucu_atlama` + `aralik_*`, web `metinler.ts` `zorIpucu`/`aralikAdi` aynı metin; WebCore ipucuna
  `yarimSes` alanı. Yalnız deneme sürümü (ccr- dalı); main'e birleştirme Ekrem onayıyla.

## K-105 — v7 pedagoji P5: çok zayıf döngüde "Önce dinle" (taslak; 11.12.2026)

- Çalışma planındaki (K-091) bir döngünün ortalaması [CalismaPlani.COK_ZAYIF] (0,60) altındaysa `KaliciZorYer.onceDinle`;
  sonuç ekranı "Bu ölçülerde ortalaman %N. Söylemeden önce partini burada bir kez dinlemek önerilir." notu ve
  "Önce dinle" düğmesini gösterir. Düğme döngüyü (ilk döngüde önerilen tempoyla) seçip Dinle'yi başlatır
  (Android `calismaPlaniniDinle`, web `.plan-dinle`).
- Çalışma kuralıdır (model → taklit: önce duy, sonra söyle), ölçülmüş iddia değildir. Eşik yavaş tempo önerisinin
  %70 basamağıyla aynı; yeni eşik yok. Mevcut plan davranışı değişmedi.
- Testler: CalismaPlaniTest +1, CalismaPlaniEkraniTest +3 (önce dinle düğmesi, orta zayıflıkta yok, K-104 atlama metni).

## K-106 — v7 pedagoji P6: kitaplıkta "Bugünün çalışması" (taslak; 11.12.2026)

- Çalışma planı (K-091) yalnız sonuç ekranında, bitirilen eser ve parti için görünüyordu; kitaplığı açan koristin
  "nereden başlayayım" sorusunun cevabı yoktu. Çekirdek `GunlukCalisma.sec` ilerleme geçmişindeki her eser ve parti için
  `CalismaPlani.oner`'i çalıştırır, en düşük ortalamalı kalıcı zor yeri seçer (eşitlikte son denenen önce).
- Aday: kitaplıkta duran eser, son denemesi son 14 gün içinde (`TAZE_GUN`). Tempo: o partinin son denemesindeki tempo
  (yoksa %100) şimdiki tempo sayılır; öneri CalismaPlani'nın %70/%85 kuralı, öneri yoksa o tempo.
- Kitaplıkta "Bugünün çalışması" başlığı, "{eser}: {ölçüler}, tempo %N" düğmesi ve "Son denemelerinde en çok burada
  zorlandın (ortalama %N)..." notu. Dokununca eser açılır, geçmişteki parti (eserde varsa), döngü ve tempo uygulanır
  (Android `gunlukOneriyiAc`, web `gunlukAc`). Geçmiş yoksa ya da okunamazsa kart görünmez.
- Çalışma kuralıdır, ölçülmüş iddia değildir; yeni eşik yok (14 gün geçmişin "bugünü anlatma" sınırı). Mevcut davranış
  değişmedi.
- Testler: GunlukCalismaTest (7), GunlukCalismaEkraniTest (2, Robolectric), web gunluk-calisma.spec.ts (1, Playwright).


## K-107 — Komşu notaya taşma: kırmızı birimde kısa üye kendi karelerine göre (taslak; 12.12.2026)

- Ekrem'in 12.12 koro sürümü kapsamı (Bitti tanımı A: hızlı geçişte hatanın komşu notaya taşması hatadır). Yeni
  `PuanlamaKabulTest` (sentetik insan sesi, ürün Söyle sonrası zinciri, ±25 c) taşmayı ölçtü: toplam %3,9, `hizli`
  senaryosunda %21,9; 14 taşmanın 14'ü de yanlış uzun notanın birimine (K-089 `zincirSinirli`) katılmış doğru kısa
  komşuydu. Birimin merkezi uzun notanın karelerinden çıkıyor, sonuç bütün üyelere yazılıyordu.
- Değişiklik (`ScoringSettings.kisaUyeAyri`, varsayılan açık): birim KIRMIZI ise, birimdeki her kısa (< 0,15 sn) üye
  (uzun üyelerle aynı perdede değilse) kendi yazılı penceresindeki (başı + min(%25, 30 ms), sonu) güvenilir, kapının
  kapatmadığı sesli karelerle ayrı puanlanır; < 3 kare varsa birimin sonucunu devralır. Birim yeşilse hiçbir şey
  değişmez, bu yüzden doğru söyleyişte yeni kırmızı ya da gri oluşamaz (Y-36'dan farkı bu).
- Ön-kayıt ve sonuç: docs/olcumler/k107-kisa-uye-onkayit.md (V1 geliştirme yarısında ölçüt 1'i tutmadı, V2 donduruldu).
  Geliştirme taşma %3,9 → %0,79 (`hizli` %21,9 → %3,1), dışarıda tutulan %3,14 → %0,79 (`hizli` %17,19 → %3,13); kabul,
  gri ve yakalama iki yarıda da aynen; X5 dev 40 parça `haksiz_nota` 6 → 6, `deg_yok_nota` 667 → 667.
- Açık: `hizli` senaryosunda yakalama %84–88 (toplam %96,9); ayrı ön-kayıt gerekir.
- Testler: PuanlamaKabulTest (yeni, gerileme taban çizgisiyle; CI ana `:core:jvmTest` adımında koşar ve iş özetine
  raporlar). Var olan test beklentileri değişmedi.

## K-108 — İlk açılış tanıtımı ve izin iletileri (taslak; 12.12.2026)

- Bitti tanımı B (kısa, Türkçe, geçilebilir ilk kullanım tanıtımı; anlaşılır mikrofon ve bildirim izni). Kitaplıkta
  eserlerin altında üç adımlık kart ("Üç adımda çalış": eserini aç ve partini seç; önce dinle, sonra kulaklıkla söyle;
  kırmızı ölçüleri döngüye al, kendi kaydını Kontrol'den de puanlat). "Anladım" bir kez kapatır (Android `ipuclari`
  tercihinde `tanitim`, web `localStorage` `nu-tanitim`). Mevcut öğeleri itmemek için listenin sonunda.
- İzin: Android mikrofonu bir daha sormayacaksa ret iletisinde "Ayarları aç" düğmesi uygulamanın ayar sayfasını açar
  (Söyle ve Kontrol). Mikrofon verilip bildirim reddedilirse (Android 13+) kaydın süreceği, durdurmanın uygulamadan
  yapılacağı söylenir; kayıt engellenmez.
- Ölçülmüş iddia yok; metin ve akış kararı. Testler: TanitimTest (Robolectric, 2), web tanitim.spec.ts (Playwright, 1).

## K-109 — Kontrol'de sessiz kayıt anlaşılır iletiyle durur (taslak; 12.12.2026)

- Bitti tanımı C (sessiz kayıtta açık Türkçe ileti). Mikrofonu kapalı ya da tıkalı kayıt, ya da yanlış dosya, analize
  giriyor; kullanıcı "başlangıç ölçüsünü seç" sorusu ya da bütünüyle gri sonuçla karşılaşıyordu.
- Çekirdek `SesDenetimi.sessiz`: RMS'i 0,003 (≈ −50 dBFS) üstünde olan 50 ms pencereler toplam 0,5 sn'den kısaysa
  sessiz. Tek tık kaydı sesli yapmaz; −40 dBFS'lik ses ve 3 dakikalık kaydın yalnız 10 sn'sinde söylenen ses sesli
  sayılır (SesDenetimiTest). İlk biçim "%95'lik dilim" idi; kaydın %95'inden fazlası sessizken söylenmiş kaydı da
  reddediyordu, CI'da KontrolHikayeTest.hikaye8 (3 dk kayıt, 10 sn ses) bunu yakaladı (12.12, #521). Android
  `KontrolTuru` "coz" adımında (dosya ve mikrofon kaydı), web `analizBaslat`'ta aynı işlev; ileti iki yerde aynı
  ("Kayıtta ses duyulmadı. Mikrofonun önü açık olsun, ...").
- Puanlama ya da Kontrol motoru değişmedi (yalnız girişte reddetme). Eşik ölçülmüş ürün iddiası değil; sesli kaydı
  reddetmeyecek kadar düşük seçildi. Testler: SesDenetimiTest (6), KontrolHikayeTest.hikaye9, web kontrol-hikaye.spec.ts.
- Notasız ya da bozuk PDF zaten anlaşılır iletiyle duruyor (OmrPipeline "Sayfada porte bulunamadı...", `pdf_sifreli`);
  değişiklik gerekmedi.

## K-110 — 30 dakikalık Söyle oturumu emülatörde otomatik; S25+ için 5 dakikalık deneme (taslak; 12.12.2026)

- Bitti tanımı C (30 dk bellek ve pil, arka plan ve kapalı uygulama). Uzun oturum hiç otomatik koşmuyordu.
- `UzunOturumTest` (androidTest): `vm.testMikrofonu` ile gerçek zamanlı yapay ses (6 harmonik, 5,5 Hz vibrato, nota
  perdesinde) besleyerek 750 ölçülük tek partili eserde 30 dk eşliksiz Söyle; dakikada bir PSS yazar ("NU_TEST K110"),
  sonra oturumu bitirip analiz sonucunu bekler. Ölçüt: analiz biter ve 5. dakikadan sona PSS artışı ≤ 120 MB. Sınır
  sızıntı yakalamak için, ölçülmüş ürün iddiası değil; ilk koşunun değerleri gelince daraltılabilir.
- cihaz-testi iş akışında ayrı `emulator-uzun-oturum` işi (ana işte bu sınıf hariç); bellek satırları iş özetine yazılır.
  `uzunOturumDk` argümanı süreyi kısaltır.
- Pil, ekran kilidi ve uygulama kapatma emülatörde güvenilir ölçülemez: `docs/S25-DENEME.md` 6 adımlık, kayıt istemeyen
  5 dakikalık S25+ denemesi.

## K-111 — Koro sürümü belgeleri: sürüm notu, korist belgesi, DURUM (taslak; 12.12.2026)

- Bitti tanımı E3/E4. `yenilikler.txt` Sürüm 5'e K-107…K-109'un kullanıcıya görünen değişiklikleri eklendi.
  `docs/KORISTLER-ICIN.md` kısa mesajına zor ölçüyü çalışma ve Kontrol (yalnız kendi sesinin olduğu kayıt) eklendi.
- `docs/DURUM.md` (yeni): Bitti tanımının madde madde durumu ve kanıtı. `DURUM-ANALIZI.md` görev başındaki analiz olarak
  kalır. `YOL-HARITASI.md` ve `CLAUDE.md` etkin görev satırı koro sürümüne işaret eder.
- İmzalı sürüm APK'sı main birleşmesiyle çıkar; birleştirme Ekrem'in onayına bağlı.

## K-112 — Koristin bütün akışı tek uçtan uca testte (taslak; 12.12.2026)

- Bitti tanımı B1. Akışın parçaları ayrı ayrı testliydi (UcuncuUcTest t05 PDF, t18 eşliksiz Söyle), birlikte değil.
- `KoroAkisiTest` (androidTest, emülatör ana işi): PDF (PdfRenderer + homr) → dört ardışık notalı ölçüsü olan ilk parti →
  Dinle (eser zamanı ilerler) → enjekte sentetik sesle eşliksiz Söyle, bir ölçü bütünüyle yarım ses pes → yalnız o ölçü
  kırmızı, `Sonuc.zorYerler` onu önerir, `zorYerIpucu` PES der → `practiceMeasures` (sonuçta ölçüye dokunmakla aynı eylem)
  → o ölçü doğru söylenince kırmızı kalmaz. Ürün kodu değişmedi.

## K-113 — Hızlı geçişte birim içi aday payı: denendi, açılmadı (12.12.2026)

- `hizli` senaryosunda yakalama %87,5 (dev) / %84,4 (held-out); genel yakalama %96,9 hedefin (%90) üstünde.
- Ön-kayıtlı yöntem (üyenin kendi süresine göre birim içi pay) dev'de 1 nota daha yakaladı, held-out'ta hiçbir şeyi
  değiştirmedi; ölçüt tutmadı, kod geri alındı (YASAKLI Y-240). Sonuç tablosu `docs/olcumler/k113-uye-payi-onkayit.md`.
- `PuanlamaKabulTest`'e `KACAN` teşhis satırı eklendi (yalnız `KABUL_TESHIS=1` ile; ölçüt değişmedi).

## K-114 — Birimde ikinci uzun nota yeni birim: hızlı geçişte yakalama %93,8 (12.12.2026)

- Kare düzeyi teşhis (`KABUL_KARE=1`, keşif tohumları 20–23): kaçan 10 yanlış notanın 6'sı, doğru söylenen ikinci bir
  uzun notayla aynı birimdeydi; birim merkezi (K-089) doğru notanın kareleriyle ~0 c çıkıp yanlışı örtüyordu. K-089'un
  "ikinci uzun nota yeni birim" kuralı iki yoldan deliniyordu: aynı perdeli kısa notadan sonra gelen uzun nota "aynı perde"
  kuralıyla, birimdeki ilk uzunla aynı perdedeki uzun nota hiç kesilmeden katılıyordu.
- `ScoringSettings.uzunAyri` (varsayılan açık): birimde uzun nota ve farklı perde varken gelen uzun nota yeni birim
  başlatır; saf aynı perdeli zincir ve melizma değişmez. Ön-kayıt ve sonuç `docs/olcumler/k114-uzun-uye-onkayit.md`.
- `hizli` yakalama dev %87,5 → %93,8, held-out %84,4 → %93,8; toplam yakalama %96,9 → %97,9 / %98,4. Kabul, gri,
  haksız kırmızı, taşma hiçbir satırda değişmedi. Gerileme tabanı yakalama 0,958 → 0,969. Testler: `UzunAyriBirimTest`.

## K-115 — Korist gözüyle ekran denetimi: hitap birliği, tek gri kutusu, koroya sunum belgesi (12.12.2026)

- Ekrem 12.12: "gerçekten profesyonel yap, sonra koroya sunalım". Ekranlar Roborazzi ile çizilip (aydınlık, karanlık,
  büyük yazı; `ekranlar.yml`) tek tek incelendi; dokunma hedefi sorunu yok; renk kontrastı bütün metin renklerinde
  ≥ 4,5:1 (yalnız `dogru` rengi `yuzey2` üstünde 4,49:1, yazı olarak kullanılmıyor).
- Cihaz kontrolü metinleri "siz" hitabındaydı, uygulamanın geri kalanı "sen": Android ve web metinleri "sen"e çevrildi.
- Söyle sonucu gri notaları iki kutuda anlatıyordu ("Değerlendirmediğim notalar…" ve nedeni ne olursa olsun "Arka planda
  başka sesler duyulduğu için…"). Tek kutu: neden biliniyorsa neden + puan tabanı (+ yalnız arka plan nedeninde "Sessiz bir
  yerde…"), bilinmiyorsa oran. "Bu oturumda puan yol göstericidir" kalktı. Android ve web aynı.
- `docs/KOROYA-SUNUM.md`: şef için tek paragraf tanıtım, gruba atılacak duyuru, provada 5 dakikalık gösterim, sık
  sorulanlar, bugünkü sınırlar, ilk hafta önerisi.

## K-116, K-117 — Kısık söyleyişte gri: ölçüldü, iki aday tutmadı (12.12.2026)

- `PuanlamaKabulTest`'e ölçüt dışı ek senaryolar (`KABUL_EK=1`): cümleden cümleye 0…−24 dB dinamik, baştan sona −12/−20/+6
  dB. Dinamikte gri %17,4, −20 dB'de %43,9; nedeni ses türü kapısının mutlak düzeye duyarlı olması (kapı kapalıyken %0,2).
- K-116 (kısa süreli düzeye göre yükseltme) ve K-117 (tepe zarfıyla yükseltme) ön-kayıtlı ölçütü dev'de tutmadı (Y-241,
  Y-242); kod geri alındı. K-117 kısık20'yi çözdü (gri %3,9), dinamikte gri %6,6'da kaldı: sonraki oturumun en yakın adayı.
- Fermata ayrıca ölçülmedi: Söyle'de korist uygulamanın çalmasına uyar; Kontrol fermatayı zaten ele alıyor.

## K-118 — Gri nedeni metni: "başka sesler" yerine "net ayırt edilemedi" (12.12.2026)

- `DEG_YOK_ARKAPLAN` kısık söyleyişte de çıkıyor (K-116 ölçümü). Sonuç ekranı koriste yanlışlıkla "başka sesler duyuldu"
  diyordu. Android ve web: "N notada sesin net ayırt edilemedi"; öneri "Biraz daha gür söylersen ya da sessiz bir yerde
  çalışırsan daha doğru sonuç alırsın."

## K-119 — Ses yokken Söyle ekranında nota kırmızı olmaz (13.12.2026)

- S25+ bildirimi (5.562, gürültü önlemeli kulaklık): hiç ses çıkarmayınca da geçen notalar kırmızıya dönüyordu. Kök neden
  kulaklık değil: canlı renk sayacı (Android `SessionView.noteStats`, web `notaIsabetiEkle`) sessiz kareyi paydaya
  katıyordu; sessiz koristin her notası %0 → kırmızı. Sonuç ekranı aynı notaları gri gösteriyordu (DEG_YOK_KISA).
- Çekirdekte `CanliNotaSayaci` (Android ve web aynı sınıf): yalnız sesli ve güvenilir kare sayılır; 3'ten az sesli kare
  varsa nota gri. Puan ve sonuç ekranı değişmez. `CanliNotaSayaciTest`: uygulamanın canlı zinciriyle sessizlik, oda
  gürültüsü, bant sınırlı kulaklık mikrofonu gürültüsü, 50 Hz uğultu dev ve held-out'ta 0 kırmızı (eski kural her notada
  kırmızı); 200 cent yanlış uzun notalar kırmızı kalıyor.
- Rengi merkez sapmadan vermek (madde 2) ön-kayıt ölçütünü dev'de tutmadı (Y-243). Açık: canlıda doğru söyleyişte %11–33
  kırmızı (kare oranı vibratoya sert), susarken öbür partinin −60 dBFS sızıntısında bile birkaç nota kırmızı (hedefli
  ölçer düzey kapısının altındaki sesten perde veriyor). Ön-kayıt: docs/olcumler/k119-canli-renk-onkayit.md.

## K-120 — Söyle ekranında vibratolu doğru nota kırmızı olmaz (13.12.2026)

- Teşhis: canlı YIN doğru bas notasını sık sık bir oktav tiz ölçüyor (+1200 c), 55 c vibrato karelerin çoğunu ±25 c dışına
  itiyor, nota başı önceki perdeyi taşıyor (ortanca gecikmesi + kayış). Kare oranı bu üçüne sert; doğru söyleyişte canlı
  kırmızı %11–33.
- `CanliNotaSayaci` artık notanın güvenilir sesli karelerinin sapmasını (akort kayması düşülmüş) en yakın oktava katlar,
  yazılı başından ilk 100 ms'yi atar, `Scorer.merkezPerde` ile merkezi bulur ve rengi nota puanının perde kısmından verir
  (sonuç ekranıyla aynı ölçek). 3'ten az sesli kare: gri (K-119 aynen). Android ve web aynı sınıf.
- Held-out (501–505, bir kez): doğru söyleyişte kırmızı %30,5 → %4,9 (12/246); sessizlikte 0; yanlış uzun nota 40/40
  kırmızı. Ödün: gerçek oktav hatası canlı renkte kırmızı olmaz (anlık nokta ve sonuç ekranı yakalar). Ön-kayıt:
  docs/olcumler/k120-canli-renk-vibrato-onkayit.md.
- Açık: susarken eşlik sızıntısı (rms 0,001'de birkaç nota kırmızı). K-121 (hedefli dalda uzak kareyi saymamak) ve K-122
  (aynısı yalnız kısık hedefli pencerede) tutmadı (Y-244, Y-245).

## K-123 — Söyle ekranında kulaklıktan sızan öbür parti notaları büyük ölçüde kırmızı yapmaz (13.12.2026)

- Teşhis: K-119/K-120 ölçümleri eski YIN zinciriyle yapılmıştı; uygulamanın varsayılan canlı zinciri (K-087: SwiftF0 +
  `HedefliAkis` + `CanliKayma`) susarken kulaklıktan sızan öbür partiyi düzeyden bağımsız ölçüyor: rms 0,001'de bile
  notaların ≈ %80–90'ı kırmızı. Ekrem'in "hiçbir şey söylemesem bile kırmızı" şikâyetinin büyük olasılıkla nedeni bu.
- `CanliNotaSayaci(ayar, eslik)`: kare kısıksa (pencere RMS < 0,005; `PitchSample.duzey`), hedefin ±25 c dışındaysa ve o
  sırada kulaklıkta çalan bir eşlik notasının perde sınıfına ±50 c içindeyse (gecikme kestirimi düşülmüş ve ham zaman
  birlikte) renge sayılmaz; notada sızıntı karesi kalan kareden çoksa nota gri. Uygulama eşliği kulaklıklı Söyle'de
  `AltParti.arkaPlanNotalari` ile verir; hoparlör ve eşliksiz söyleyişte boş. Web düzey vermez, kural orada kapalı.
- Held-out (601–605, öbür parti tohum 71–75, bir kez): sızıntı rms 0,001/0,002/0,003 kırmızı nota SwiftF0 200/214/215 →
  1/5/24 (254 nota), YIN 29/29/37 → 0/1/10. Ön-kayıt ölçütü 1 (sıfır) **tutmadı**; doğru, yanlış, kısık doğru ve kısık
  yanlış söyleyişte hiçbir sayı değişmedi. İyileştirdiği ve zararı ölçülmediği için kalıyor; iddia "büyük ölçüde azalır".
  Ön-kayıt ve sonuç: docs/olcumler/k123-eslik-perdesi-onkayit.md. Dondurmadan önceki dev sayımı hatalıydı (grep satırları
  bulamadı, boş sonuç sıfır sanıldı); doğru sayımla seçilen aday dev'de de sıfırı tutmuyordu (SwiftF0 2/7/48 / 450).
  `CanliNotaSayaciTest.eslik_sizintisi_kirmiziyi_azaltir` yalnız gerileme korumasıdır (5.562'nin onda birinden az).
- Ödün: kısık sesle tam öbür partinin perdesinde (±50 c) söylenen yanlış nota canlı renkte kırmızı olmayabilir (held-out'ta
  görülmedi); sonuç ekranı etkilenmez.
- Açık: rms 0,003 sızıntının tepeleri kısık söyleyişle aynı düzeyde (düzeyle ayrılamaz). SwiftF0 canlı zincirinde bant
  sınırlı gürültüde (rms 0,02) bazı kümelerde bir nota ve 50 Hz uğultuda notaların çoğu kırmızı; `CanliNotaSayaciTest`
  bu iki senaryoyu SwiftF0'da raporlar, K-119 ölçütünü YIN zincirinde (K-119'un ölçüldüğü zincir) tutar. K-120 SwiftF0
  zincirinde de tutuyor (dev doğru söyleyişte kırmızı 14/450).


## K-124 — Söyle sonrası kapı sözlü hızlı söyleyişi konuşma sanmaz (14.12.2026)

- Bildirim: Ekrem (S25+, kulaklık, sessiz oda, 150 vuruş/dk sözlü parça) "Arka planda konuşma ya da başka bir ses vardı;
  puan verilmedi" uyarısı aldı (`PuanYokNedeni.KAPI`).
- Teşhis (sentetik): mn04 kapısı yalnız ünlüyle söyleyen sentetik koristle eğitildi; nota başına ünsüz eklenince
  karelerin %22–49'unu eliyor. Sözlü hızlı parçada (dev) 8 kaydın 3'ünde puan yok, değerlendirilmeyen oran 0,42.
- `KapiPartiUyumu` (genel `HedefliOlcer` yolu, kapı açıkken, `X2Ayar.URUN.partiUyumu`): kapının kapattığı kare, yazılı
  notanın içindeyse ve nota söyleyişle eşleşiyorsa (kare hedefe ±50 c) ya da nota eşleşmiyor ama komşuları eşleşiyorsa
  (yanlış söylenen nota, bütün kareleri; R-5) ve ±2 sn penceredeki öbür notaların ≥ %60'ı (iki yanda ayrı) eşleşiyorsa
  kapı öncesi ölçümüyle (`PitchSample.kapiOncesi`) geri gelir. Konuşma yazılı ezgiyi notadan notaya izlemez.
- Held-out (tohum 10–11 kabul, 10–13 uyum, bir kez; altı ölçüt tuttu): sözlü hızlı parçada puansız kayıt 2/8 → 0/8, kabul
  %61,8 → %97,6, yakalama %62,5 → %87,5 (kapısız %96,9), taşma %9,4 → %10,9. Konuşma testlerinde zarar yok (sus-konuşma
  geri gelen kare 0, korist susunca 0/2739). Ön-kayıt ve sonuç: docs/olcumler/k124-kapi-sozlu-onkayit.md.
- Ölçüm düzeneği: `InsanSesi.Ayar.soz` (ünsüz vekili; 0'da eski ses bit bit aynı), `PuanlamaKabulTest` ek senaryolar
  `sozlu`/`sozlu-orta` (`KABUL_EK=1`), `KapiPartiUyumuTest`.
- Açık: gerçek kayıtta doğrulanmadı; kapı sözlü söyleyişle yeniden eğitilmedi (yanlış nota yakalama kapısıza göre ≈ 9 puan
  düşük).

## K-126 — Söyle ekranında 0,2 sn'den kısa nota canlı renkte kırmızı olmaz, gri kalır (14.12.2026)

- Bildirim: Ekrem (S25+, hızlı sözlü parça) "hızlı notalarda tam doğru söylesem de yetişemeyebiliyorum".
- Teşhis (sentetik, K-125): 120/150 vuruş/dk sözlü söyleyişte canlı ölçer 100–125 ms notalarda perdeye çoğu zaman
  oturmuyor; doğru söyleyişin %6–10'u kırmızı. K-125 renk kuralı tutmadı (Y-246).
- `CanliNotaSayaci.oran`: yazılı süresi < `KISA_GRI_SN` (0,20) notada canlı renk kırmızı çıkarsa gri. Sonuç ekranı, puan,
  anlık nokta ve ≥ 0,2 sn notalar değişmez.
- Held-out (tohum 20–23, bir kez; beş ölçüt tuttu): doğru söyleyişte kırmızı 13/217 → 4/217, ≥ 0,2 sn yanlış yakalama
  13/15 → 13/15, komşu kırmızı 8/48 → 3/48, gri +%4,1. Ön-kayıt ve sonuç: docs/olcumler/k126-kisa-nota-gri-onkayit.md.
- Ödün: 0,2 sn'den kısa yanlış nota canlı renkte kırmızı olmaz (kısa yanlış 19/24 → 13/24); sonuç ekranı karar verir.
- Üst sınır deneyi: sonuç ekranı puanlayıcısı aynı canlı karelerle doğru söyleyişte 0 kırmızı veriyor ama kısa yanlışın
  yalnız 13/24'ünü yakalıyor; canlı renge taşınmadı (gri 43/227).
- Açık: canlı ölçerin kendisi hızlanmadı (SwiftF0 penceresi, `CanliKayma`); gerçek kayıtta doğrulanmadı.

## K-128 — Söyle ekranında korist susarken elektrik uğultusu notaları kırmızı yapmaz (15.12.2026)

- Bildirim: Ekrem (S25+, gürültü önlemeli kulaklık) "ben hiçbi şey söylemesem bile kırmızıya dönüyo", "tamamen sessizdi
  ... yine de durduk yere böyle hata veriyor".
- Teşhis (sentetik): SwiftF0 canlı zinciri 50/60 Hz uğultunun perdesini şebeke frekansı olarak veriyor; korist susarken
  notaların yarıdan fazlası kırmızı (dev 266–295/450, held-out 136–156/246). YIN zinciri vermiyordu.
- `CanliNotaSayaci.duraganMi`: art arda `DURAGAN_KARE` (50, ≈ 1,16 sn) sesli karenin perde aralığı ≤ `DURAGAN_CENT` (12 c)
  ve ortası 50/60 Hz'in 1.–4. katına ≤ `SEBEKE_CENT` (15 c) ise koşu uğultu sayılır; önceki kareleri renkten geri alınır,
  nota gri kalır. Sonuç ekranı ve puan değişmez.
- Held-out (801–805, bir kez; dört ölçüt tuttu): sus + uğultu kırmızı 136–156/246 → 0; doğru söyleyişin altı senaryosunda
  hiçbir kare atılmadı, kırmızı ve gri kural kapalıyla aynı; uzun yanlış yakalama aynı (39/40, 40/40). Ön-kayıt ve sonuç:
  docs/olcumler/k128-sebeke-ugultusu-onkayit.md. Yalnız düzlüğe bakan K-127 tutmadı (Y-247).
- Ödün: doğru notadan 20–35 c sapıp 1,16 sn boyunca 12 c içinde düz kalan ses şebeke katına düşerse gri kalır.
- Açık: gerçek uğultunun harmonik yapısı, fan ve gürültü önleme tıslaması ölçülmedi; telefonda denenmeli.

## K-129 — Kulaklıkta öbür parti çalarken de uğultu notaları kırmızı yapmaz (15.12.2026)

- Teşhis (dev): K-128 eşliksiz ölçümde uğultu kırmızısını sıfırladı; kulaklıkta öbür parti çalarken (uygulamadaki gerçek
  durum) parti başına 0–7 kırmızı kaldı (14–19/450). Uğultu kısa boşluklarla bölününce yeni koşu 50 kareyi dolduramadan
  renge sayılıyordu.
- `CanliNotaSayaci.duraganMi`: anlaşılan uğultunun perdesi `UGULTU_HAFIZA_SN` (5 sn) hatırlanır; bu sürede o perdeye
  ≤ 12 c ölçüm doğrudan uğultu sayılır.
- Held-out (901–905, bir kez; beş ölçüt tuttu): eşlikli uğultu kırmızısı 7–8/245 → 0, eşliksiz 0; doğru söyleyişte kırmızı
  ve gri hafızasızla aynı, yanlış yakalama aynı. `ses_yokken_kirmizi_yok` artık SwiftF0 zincirinde uğultuyu da ölçüt olarak
  denetliyor. Ön-kayıt: docs/olcumler/k129-ugultu-hafizasi-onkayit.md.

## K-130 — Baştan sona kısık söyleyişte doğru notalar griye dönmez (15.12.2026)

- Açık iş "pp notalar gri" K-124 sonrası ürünle yeniden ölçüldü: dinamik gri %2,3, kısık12 %1,1, kısık20 %7,3 (kabul
  %91,4 < %95); kalan gri ses türü kapısından (mn04 sınıflandırıcı mutlak düzeye duyarlı).
- `DuzeyDengeleme` + `X2Ayar.DUZEY_DENGELE`: kapıya (yalnız sınıflandırıcıya) giden ses bütün kayda tek kazançla
  yükseltilir; en gür 0,1 sn penceresi −20 dBFS'ye, kazanç 0…+24 dB (yalnız yükseltir). Gür kayıt hiç değişmez; perde
  ölçümü değişmez. Yerel tepe zarfı (K-117 biçimi) bu üründe de gür kayıtta cümle kenarlarını bozdu (Y-242'ye ek).
- Held-out (tohum 40–41, bir kez; ön-kayıt docs/olcumler/k130-kisik-kapi-onkayit.md): kısık20 gri %7,0 → %2,3, kabul
  %92,7 → %97,4, yakalama %93,8 → %96,9; kısık12 gri %1,2 → %0,9; öbür on senaryo ve haksız kırmızı aynı.
- Ödün (dev): cümleden cümleye dinamikte en gür cümle −20 dBFS'nin altında kalırsa birkaç doğru nota griye dönebilir
  (dev 3/440; held-out 0).
- Açık: gerçek kısık kayıt ve telefonun kendi kazanç denetimi (AGC) ölçülmedi; canlı renk değişmedi.


## K-131 — Kulaklık bağlıyken onun mikrofonu (18.12.2026)

- Bildirim: Ekrem (S25+, deneme.574) "hala ortamdaki EN EN EN ufak sesi alıyo. bi de kulaklığın mikrofonunu kullanmıyo".
- `MikrofonYolu`: kablolu/USB kulaklık mikrofonu tercih edilen giriş; Bluetooth kulaklık mikrofonu (Android 12+) iletişim
  aygıtı. Söyle ekranında "Mikrofon: …"; Ayarlar "Kulaklık mikrofonunu kullan" (varsayılan açık). Ödün: Bluetooth'ta eşlik
  dar bantlı duyulur, gecikme değişebilir. Sürüm 5.584'te. Ekrem 19.12'de 5.584 için "büyük oranda düzeldi" dedi.
- Düzey eşiği denendi, tutmadı (Y-249).

## K-132 — Kontrol kaydı da kulaklık mikrofonuyla; yavaş kısık cümlede doğru notalar gri kalmaz (19.12.2026)

- Kontrol "Şimdi kaydet" K-131'in `MikrofonYolu`nu kullanır; kaydederken "Mikrofon: …" yazar. Cihazda denenmedi.
- Teşhis (sentetik): kısık ve yavaş söylenen cümlede kapı (mn04) bütün kareleri kapatıyor; kapı öncesi perde hedefte.
  K-124 geri getirmiyordu, çünkü 1,25–1,67 sn'lik notalarda ±2 sn pencerede 4 nota yok. Gri notaların hepsi `DEG_YOK_ARKAPLAN`.
- `KapiPartiUyumu.PENCERE_GENIS`: pencerede yeterli nota yoksa ±6 sn'ye dek 1'er sn genişler; öbür koşullar aynı.
- Held-out (tohum 60–61, bir kez): dinamik gri %4,84 → %0,24, kabul %94,4 → %99,0; toplam gri %1,47 → %0,36, yakalama
  %96,4 → %97,4; haksız kırmızı ve taşma hiçbir senaryoda artmadı. Ön-kayıt ve sonuç:
  docs/olcumler/k132-yavas-cumle-kapi-onkayit.md.
- Ön-kayıt ölçütü 4 yazıldığı gibi tutmadı: `KapiPartiUyumuTest` −5 dB konuşma altında haksız kırmızı tohum 60–63'te 45 → 56
  (%1,2 > %1). Aday kapalıyken sayılar birebir aynı; kalan K-124'ün kendisi. Açık iş: K-124'ün konuşma altındaki haksız
  kırmızısı (tohuma duyarlı; dev 0–3'te %0,3).
- Açık: gerçek kayıtta doğrulanmadı.

## K-133 — Yol haritası V1–V7; V1 hata düğmesi herkese, V2 ilk notanı bul, V3 giriş zamanlaması (20.12.2026)

- Ekrem 5.584 için "büyük oranda düzeldi ama hâlâ bir şeyler eksik" dedi ve V1'den V10'a yol haritası istedi; değerli fikir
  V7'de bitti, V7'de durduk (`docs/YOL-HARITASI-V1-V7.md`). Her sürüm ayrı dal ve taslak PR.
- V1: "Bu sonuç yanlış" Android'de herkese görünür, pencerede sorun türü (`hata.json` → `sorun`). Gerekçe: kalan büyük
  sorunlar gerçek kayıt bekliyor, düğme gizliyken kayıt gelmiyordu. Ses yine yalnız açık onayla. Ayarlar'daki
  Geliştirici yardımı anahtarı kaldırıldı (Android'de işlevi kalmadı); web değişmedi.
- V2: "İlk notanı bul" (`IlkNotaBulucu`): çal, sonra dinle. Karar kırpılmış ortalama, iki yarı ve açıklıkla; ortanca
  yarım vibrato döngüsünde 4 c kayıyordu. Sentetik: doğru söyleyiş ≤ 1,6 sn'de bulundu, 30 c ve üstü sapma hiç "buldun"
  olmadı.
- V3: giriş zamanlaması (`GirisZamanlamasi`), yalnız bilgi. Ön-kayıt ve held-out: docs/olcumler/v3-giris-onkayit.md
  (haksız uyarı 0/262, yakalama 32/32, sözsüz ve sözlü). Kayıt başına ortanca kaymaya göre değerlendirme kötüleştirdi
  (yakalama %74 → %59), kapalı. Kapının kapattığı erken girişi kapı öncesi ölçümle geri alma açık; hedefe yakın perdede
  çalan öbür nota varsa geri alınmaz. Y-55 (Kontrol giriş uyarısı) dış zaman referansı şartıyla yasaktı; V3 yalnız eşlik
  ya da kayıt çalarken Söyle'de çalışır, eşliksizde hesaplanmaz.
- V4: şef özeti (`KoroSonucu`, `SefOzeti`): koristin küçük sonuç dosyası (ses ve isim yok), şefin telefonunda içerikten
  tanınır ve birikir; parti × ölçü özeti, düz metin paylaşım. Sunucu yok; uygulama dosyayı kendisi göndermez.
- Hepsi telefonda denenmedi; V3'te sızıntı ve eşlik ölçülmedi.

## K-134 — V6 ikinci deneme geri alındı; V7 engelli; V8 ses ısınması (22.12.2026)

- Ekrem: "olabildiğince iş yapsınlar", "beni beklemeden geliştirmeye devam etsinler"; cihaz testi gereken parça atlanır.
- V6 ikinci deneme: önce algılayıcının hızı ölçüldü; SwiftF0 canlı zinciri basamak tonunda değişimi tek karede ve doğru
  zamanda gösteriyor. Kalan kırmızı karenin notaya atfında. Nota sınırını söylenen perdenin hedeften bağımsız değişim
  noktasına çekmek held-out'ta kırmızıyı %3,0 → %1,3 indirdi, yakalama aynı; ≤ %1 ölçütü tutmadı, geri alındı (Y-251;
  docs/olcumler/v6b-degisim-noktasi-onkayit.md).
- V7 (kulaklıksız mod): K-074 şartı (hoparlör kaçırma ≤ %12,0, kapsama ≥ %67,2) `HoparlorGercekTest` ile gerçek kayıtlarda
  ölçülüyor; `testdata-ozel` gerçek kayıtları bu ortamda yok. Başlanmadı; kayıt istenmedi (11.12 isteği).
- V8: yerleşik "Ses ısınması" (`SesIsinmasi`, `Library.ISINMA_ID`): eser gibi söylenir, silinmez ve düzeltilmez. Yalnız
  Android; web değişmedi. Telefonda denenmedi.
- V9: "Zor aralıkları çalış" (`ZorAraliklar`): partideki ≥ 5 yarım seslik sıçramalar; V2 penceresi parametreli (önce ilk
  nota çalar, ikinciyi dinler). Yeni ölçüm yöntemi yok. Yalnız Android; telefonda denenmedi.
- V10: sonuç ekranında "Söyleyişini dinle" (`KendiSesi`, `KendiniDinleSesi`): bellekteki oturum sesi kırpılıp en çok 8 kat
  yükseltilerek çalınır; dosya yok, gönderim yok. Yalnız Android; telefonda denenmedi.
- V11: "Akorda notanı duy" (`AkordaNota`): seçili ölçüde koristin en uzun notası akorun içinde çalınır (akor, öne çıkmış
  nota, tek nota). Mikrofon ve ölçüm yok. Yalnız Android; telefonda denenmedi.
- V12: aralık geçmişi (`AralikGecmisi`, `Library.aralikGecmisi`): "Zor aralıkları çalış" zorlanılan aralıkla başlar.
  Yalnız cihazda (SharedPreferences). Telefonda denenmedi.
- V13: web'de ses ısınması (`sesIsinmasiNotasi`, kitaplıkta "Ses ısınmasını aç"; kayıt kimliği `yerlesik/ses-isinmasi`).
- V14: web'de akorda notanı duy (`ilkAkorOlcusu`, `akordaNotaSesi`; eser sayfasında `#akor-dinle`).
- V15: web'de söyleyişini dinle (`kendiSesiHazirla`; sonuç ekranında `#kendini-dinle`; ses yalnız bellekte).
- V16: web'de ilk notanı bul ve zor aralıklar (`ilk-nota.ts`, `IlkNotaDinleyici`, `zorAraliklarJson`, `aralikGecmisiEkle`; kv anahtarı `aralik|eser|parti`).
- V17: web'de giriş zamanlaması (`Calisma.girisOzeti`; sonuç ekranında `#giris-zamani`; eşliksizde yok).
- V18: web'de şef için sonuç dosyası (`Calisma.sonucDosyasi`; sonuç ekranında `#sef-dosyasi`; paylaşılamazsa indirilir).
- V19: web çalışma ekranında sözler (`Calisma.sozler`, kayan notaların altında hece).
- V20–V21: web sonuç ekranı uçtan uca testi; "İlk notanı bul" penceresinde erişilebilirlik (ilerleme adı, aria-busy, axe).
- V22: koristler için kılavuza V8–V19. V23: "İlk notanı bul" geniş vibrato ölçüldü (±80 c 51/60, ±100 c 40/60 doğru bulunuyor); yumuşatma adayı ölçütü tutmadı, geri alındı (Y-252).
- V24–V25: "İlk notanı bul" kayarak giriş ve Bas zayıf temel sentetik ölçüldü; ikisinde de sorun yok, değişiklik yok.
