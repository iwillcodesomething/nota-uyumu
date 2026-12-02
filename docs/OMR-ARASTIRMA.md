# OMR ve ses ayrıştırma araştırması (30.11.2026)

Ölçüm düzeneği: `.github/workflows/omr-olcum.yml` (elle ya da ilgili betikler değişince çalışır). Aynı sayfaları dört motorla okur, sonucu bilinen doğru notayla karşılaştırır.

- **Ölçüt:** uygulamanın kendi OMR testindeki ölçüt: her doğru ses hattı için okunan hatlar arasından en benzeyeni seçilir; benzerlik = 2·LCS / (|a|+|b|), MIDI perde dizisi üzerinden (`scripts/omr_karsilastir.py`). 1,00 = notalar ve sıraları birebir doğru.
- **Sayfalar:**
  - `acik`: örnek koral, 4 ayrı porte (S/A/T/B), tenor sekizlik sol anahtarında (Verovio).
  - `kapali`: aynı koral, 2 porte, porte başına 2 ses.
  - `zor`: üretilmiş SATB sayfası, Si♭ majör, 3/4, sekizlik ve noktalı notalar, geçici değiştirici işaretler, şarkı sözleri, 15 ölçü, 3 sistem (`scripts/zor_koral_uret.py`).
  - `*_foto`: aynı sayfaların telefon fotoğrafı benzetimi: eğiklik, perspektif, eşit olmayan ışık, bulanıklık, gürültü, JPEG (`scripts/foto_benzet.py`).
- **Ortam:** GitHub Actions ubuntu-latest, 4 çekirdek CPU, GPU yok.

## 1. Sonuçlar

| Motor | acik | kapali | zor | acik_foto | kapali_foto | zor_foto | Süre (6 sayfa) |
|---|---|---|---|---|---|---|---|
| **Uygulamanın OMR'si** (homr 566, Kotlin + StaffFinder) | **1,00** | **1,00** | **1,00** | **1,00** | **1,00** | **1,00** | ~29 sn (sayfa başı 2,5–7 sn) |
| homr güncel (617, Python) | 0,83 | 0,97 | 1,00 | 0,83 | 0,97 | 1,00 | ~83 sn (model indirme dâhil) |
| Audiveris 5.11 | 0,81 | 0,97 | 0,95 | 0,81 | 0,97 | 0,94 | ~63 sn (kurulum hariç) |
| oemer | — | — | — | — | — | — | çalıştırılamadı (aşağıda) |

Hat ayrıntısı (önemli olanlar):
- homr 617 ve Audiveris, `acik` sayfada **tenoru bir oktav yanlış** okudu (tenor benzerliği 0,33 / 0,35; diğer partiler 0,97–1,00). Sekizlik sol anahtarının "8" işaretini uygulamıyorlar. Uygulamanın OMR'si bu durumu porte konumu ve ses aralığından düzeltiyor (`bb33635` "Okunmamış sekizlik tenor anahtarı için oktav düzeltmesi").
- Audiveris `zor` sayfada her partide 1–2 nota kaçırdı (0,92–0,97): sekizlik bağlarında ve geçici işaretlerde.
- Fotoğraf benzetimi üç motorda da sonucu neredeyse değiştirmedi; benzetim gerçek telefon fotoğrafından kolay. Gerçek fotoğraf testi (`fotograf.jpg`, uygulama: 26–30 ölçü, ilk nota doğru) yalnız yerelde çalışır: görselin kaynağı belgelenmediği için UYUM denetiminde depodan çıkarıldı (`testdata-ozel/omr/`).

**oemer — ENGEL (3 deneme):** (1) güncel onnxruntime ile modeller açılmıyor (`ConvTranspose pads must not contain negative values`); (2) son uyumlu onnxruntime 1.16 yeni Linux çekirdeğinde yüklenmiyor (`cannot enable executable stack`); (3) TensorFlow arka ucu (`--use-tf`) güncel Keras 3 ile modeli yükleyemiyor (`Could not locate class 'Functional'`). Üç denemede çalışmadığı için ölçüm dışı bırakıldı; çalıştırmak için oemer'in eski bağımlılıklarıyla (Python 3.10, TensorFlow 2.15, Keras 2) ayrı bir ortam gerekir. oemer'in yayımlanmış karşılaştırmalarda homr ve Audiveris'in gerisinde kaldığı biliniyor (aşağıda); v1 kararı oemer sonucuna bağlı değil.

**Sınırlama:** Bu sayfalar temiz, bilgisayarda çizilmiş sayfalar. Gerçek koro PDF'leri (yayınevi taraması, eski baskı, sıkışık sistemler) daha zor. Ekrem'in gerçek PDF'leri telif hakkı nedeniyle bu herkese açık depoya konamaz; ölçüm Ekrem'in bilgisayarında aynı betikle yapılabilir (bkz. §4).

## 2. Karar: homr tek başına yeter mi?

**Evet, v1 için.** Ölçülen altı sayfanın hepsinde uygulamanın kendi OMR'si en iyi sonucu verdi; telefonda, internetsiz çalışıyor. Asıl kazanç "çalışma sesiyle yönlendirme"de (§3): OMR'nin kaçırdığı notalar düzeltme ekranında kırmızı görünüyor ve çoğu tek dokunuşla düzeliyor.

**homr 617'ye geçiş: şimdilik hayır.** Ölçülen sayfalarda 617 hiçbir yerde 566'dan iyi değil; sekizlik tenor anahtarında 566 + bizim düzeltmemiz daha iyi. 617 farklı sözlükler kullanıyor (`tokenizer_rhythm/pitch/lift/note.json`; bizdeki `vocab.json` `rhythm/pitch/lift/articulation/slur`), yani Kotlin çözücüsünün yeniden yazılması gerekir. 617'nin getirdikleri (kirişler, 8va/8vb, sistem bulma iyileştirmeleri) gerçek PDF'lerde fark yaratabilir; gerçek sayfalarla ölçülünce yeniden değerlendirilecek (`docs/SONRAKI-ADIMLAR.md` 5).

**homr'un segmentasyonu ve `StaffFinder`:** homr Python'un kendi porte/sistem bulma modeli, bu sayfalarda `acik`/`kapali` için `StaffFinder` ile aynı porteleri buldu (benzerlik farkı yalnız tenor oktavından). `StaffFinder` ek bir model indirmeden çalışıyor ve fotoğraflar için kıvrım/eğiklik düzeltmesi içeriyor; değiştirmek için ölçülmüş bir gerekçe yok.

## 3. Çalışma sesiyle yönlendirilen OMR

- **Uygulandı:** `ScoreAligner.noteHints` her nota için kayıttaki desteği (0–1) ve kayıtta açıkça başka bir ses duyuluyorsa önerilen perdeyi (±1, ±2 yarım ses, ±12) verir. Hizalama sırasında Basic Pitch çıktısı 8 bitlik olarak saklanır (`ActivationStore`, 4 dk ≈ 1,8 MB) ve düzeltme ekranı her değişiklikten sonra renkleri yeniden hesaplar. Bu, `ScoreAligner.correct(singleNotes = true)`'nun otomatik yaptığını **insan onayıyla** yaptırıyor.
- **`correct(singleNotes)` varsayılanı:** Kapalı kalıyor. Repo geçmişindeki ölçüm ("Bisiklet" kaydı) kazancın ölçülemeyecek kadar küçük, yanlış düzeltme riskinin gerçek olduğunu gösteriyor. Bu oturumda gerçek koro kaydı ve notası olmadığı için yeniden ölçülemedi. Düzeltme ekranındaki öneri, aynı bilgiyi riski olmadan kullanıyor.
- **Birden çok motordan ölçü bazında seçim:** Tasarım: her motorun çıktısı kayda hizalanır, her ölçü için `noteHints` desteği en yüksek olan motorun ölçüsü alınır. Ölçülen sayfalarda motorlar zaten aynı ölçüleri doğru okuduğu için kazanç sıfır çıkar; gerçek PDF'lerde ölçülmeden eklenmedi (`docs/SONRAKI-ADIMLAR.md` 6). Audiveris telefonda çalışmadığı için bu yalnızca bilgisayarda anlamlı.

## 4. 0 TL ile nerede çalışır?

| Yer | Doğruluk (bu ölçüm) | Süre | Zorluk | Not |
|---|---|---|---|---|
| **Telefonda (bugün)** | En iyi (1,00) | Sayfa başı ~5–15 sn (S25+; CI CPU'da 2,5–7 sn) | Yok | İnternet gerekmez, PDF telefondan çıkmaz. **v1 yolu.** |
| GitHub Actions `workflow_dispatch` | homr 617: 0,83–1,00 · Audiveris: 0,81–0,97 | 1–2 dk + kuyruk | Orta | **Telif sorunu:** herkese açık depoda yüklenen PDF ve çıkan MusicXML (artifact) herkese açık olur. Koro notaları için uygun değil. Ölçüm için yalnızca telifsiz sayfalar. |
| Ekrem'in bilgisayarında (Audiveris / homr Python) | Audiveris: 0,81–0,97 | Sayfa başı ~10 sn | Orta–yüksek (Java 21 / Python kurulumu) | Gerçek PDF'lerle ölçüm ve çoklu motor için tek uygun yer. |
| MuseScore 4 "PDF içe aktar" | — | Dakikalar | Düşük | MuseScore'un PDF içe aktarması Audiveris'i kullanır (MuseScore 4'te bulut hizmeti üzerinden); PDF'in MuseScore sunucusuna gitmesi telif açısından aynı soruyu doğurur. Çıktı uygulamada **Aç → MusicXML** ile kullanılabilir. |

## 5. Şarkı sözü okuma (v1.1, yalnız araştırma)

- Yöntem: porte bölgeleri `StaffFinder`'dan bilindiği için sözler portenin hemen altındaki şeritte. Bu şeritleri kırpıp Tesseract `tur` ile okumak; heceleri nota başlangıçlarının x konumlarıyla eşlemek.
- Tesseract `tur` modeli (tessdata_best, Apache-2.0) ~ 15 MB. Android'de `tesseract4android` (Apache-2.0) ile telefonda çalışır.
- Zorluklar: hece tireleri ve uzatma çizgileri, sistem başına birden çok kıta, italik basım. Ölçüm için `zor` sayfadaki sözler (Verovio çizimi) hazır bir doğru veri.
- Alternatif: homr 617 sözleri okumuyor; Audiveris Tesseract ile söz okuyor (ölçüm adımına `tesseract-ocr` kuruldu, Türkçe dil paketi eklenince karşılaştırılabilir).

## 6. Referans kayıttan parti ayıklama

- Mevcut: Basic Pitch (Apache-2.0, ~0,2 MB ONNX) + `VoiceTracker` (zamansal Viterbi). Repo geçmişindeki ölçüm: "Bisiklet" tutti ortalaması %68 → %83.
- Demucs / HTDemucs (MIT) vokali enstrümandan ayırır; koro içindeki S/A/T/B'yi ayırmaz. SATB ayrıştırma için yayımlanmış modeller (ör. Choral Singing Dataset üzerinde eğitilen U-Net'ler) araştırma aşamasında, telefona uygun ve lisansı net bir sürüm yok.
- v1'de gerekmiyor: çalışma sesleri parti bazında geliyor ve nota + kayıt hizalaması zaten partileri notadan alıyor.

## 7. Web için seçimler

| Konu | Seçim | Gerekçe |
|---|---|---|
| Perde algılama | Kotlin `PitchTracker` (YIN), Kotlin/JS | Android ile **aynı kod**, aynı ayarlar: iki platformda aynı puan. `pitchy` (McLeod, MIT) ayrı bir algoritma; korist Android'de ve iPhone'da farklı puan görürdü. Uçtan uca testte doğru söyleyiş ≥%80, yarım ses yanlış söyleyiş <%30 puan aldı. |
| Nota gösterimi | v1'de yok (perde şeridi) | OpenSheetMusicDisplay (BSD-3) ve Verovio (LGPL-3.0) ikisi de paketteki MusicXML'i çizebilir; Verovio WASM ~7 MB, OSMD ~1,2 MB. İleride OSMD (`docs/SONRAKI-ADIMLAR.md` 4). |
| Tempo değişince kayıt | v1'de kayıt yalnız %100'de | SoundTouchJS (LGPL-2.1) ya da rubberband-wasm (GPL) perdeyi koruyarak yavaşlatır. Lisans ve iOS performansı ölçülmeden eklenmedi. |
| Basic Pitch tarayıcıda | Not | `@spotify/basic-pitch` (Apache-2.0, TensorFlow.js). iPhone'da nota + kayıt hizalamasını mümkün kılar; v2. |

## 8. Piyanolu partisyonlarda hata sınıflandırması (Görev 2 / A)

Gerçek eserlerde (dosyalar depoda değil, `testdata-ozel/`; ölçüm `scripts/gercek_olcum.py`) başlangıç hataları
sınıflandırıldı. Sayılar J'entends le moulin (S/A + piyano, m1–18 ve m86–97) içindir.

| Sınıf | Önce | Kök neden | Sonra |
|---|---|---|---|
| Piyano sağ eli ses partisi sanıldı | her sistemde | Piyano yalnız 5+ porteli sistemde aranıyordu | 0 (porteler arası ölçü çizgisi bağı + anahtar + akor oranı) |
| Parti kayması (S→A, A→piyano) | 11–12. sayfadan sonra | Porteler sistemdeki sırayla bağlanıyordu; solo porte girince sıra kaydı | 0 (şablon + sıra koruyan DP) |
| Solo/küçük grup portesi ana partiye karıştı | m86–97 | Ek porte için ayrı parti yoktu | Ayrı "Solo · N. porte" partisi, sistemler arası süreklilik |
| Geç başlayan portede ölçü kayması | m86 | Porte sistemin ortasından başlıyordu | Ölçüler sağa hizalanıyor |
| Nota okuma hatası (homr) | birkaç nota | Model hatası (sık çizgili sayfa, küçük nota) | değişmedi; kalan hatanın tamamı bu sınıf |

Sonuç: koro doğruluğu %70,4 → %100, parti eşleme %58,5 → %100. Diğer eserler: Viva La Vida %98, Brahms Op. 52
%97,7 (kalan: soprano ve basta tek tük nota okuma hatası), Bisiklet SSATB %99,3, Kırlara Doğru %100.

**homr 617 ve Audiveris yeniden değerlendirmesi yapılmadı.** Gerekçe: (1) homr 617 yeni bir sembol sözlüğü
getiriyor; Kotlin çözücünün yeniden yazılması gerekir. (2) Audiveris masaüstü Java uygulaması; telefonda
çalışmaz, yalnız şefin bilgisayarında seçenek olabilir. (3) Kalan hataların tamamı nota okuma sınıfında ve
566 ile hedef (koro ≥ %97) zaten tutuyor. İkisi de `docs/SONRAKI-ADIMLAR.md`'de (5. ve 6. madde) duruyor;
ölçüm düzeneği (`scripts/gercek_olcum.py`) hazır, model değişince aynı komutla önce/sonra alınır.

## 9. Form işaretlerini okuma (Görev 3 / A)

Tekrar, dolap (volta), segno, Coda, D.S., D.C. ve Fine işaretleri üç kaynaktan okunur ve birleştirilir:

1. **homr çıktısı:** tekrar çizgileri ve dolap başlangıç/bitişleri (`repeatStart`, `repeatEnd`, `voltaStart` …). Her porte ayrı okunduğu için işaret, sistemdeki portelerin oylamasıyla ölçüye yazılır.
2. **Görüntüden simge bulma** (`FormIsaretBulucu`): segno ve Coda simgeleri (bileşen, delik sayısı, çapraz çizgi), dolap köşeli parantezleri (ince yatay çizgi ve soldaki kanca), ölçü çizgileri (portelerin en az 3/4'ünde ortak).
3. **Yazı okuma (Tesseract, `tur` + `ita`):** "D.S. al Coda", "D.C. al Fine", "Fine", "To Coda". Yalnız yerel ölçümde kullanılır, uygulamada yok (K-019).

Kurallar: ilk ölçüdeki tekrar başı yazılmaz (anlamsız), dolaplar sırayla numaralanır, D.S. ancak segno varsa, "Coda'ya git" ancak Coda varsa kabul edilir.

**Ölçüm (10 eser, 45 işaret, gözle okunmuş doğru form `testdata-ozel/dogru/form/`):** yazı okuma açıkken 44/45 (%97,8), fazladan okunan 0; yazı okuma kapalıyken 41/45 <!-- olcum-disi: OCR kapalı, 2c134b8 son.json --> (yazılı işaretler kaçar). Okunamayan tek işaret Viva La Vida'nın 65. ölçüsündeki Coda; form düzenleyiciyle düzeltilir.

**Uyarı:** kurallar aynı 10 eser üzerinde ayarlandı; yeni eserlerde doğruluk daha düşük olabilir. Bu yüzden uygulama okunan formu sade cümleyle gösterir ve düzeltmeye izin verir.

## 10. Bağ ve legato (Görev 5 / T10)

**Sözlük.** homr 566'nın `slur` çıktısı (`vocab.json`) kiriş ve bağ eğrisi belirteçlerini birlikte verir: `slurStart`, `slurStop`, `slurStart_slurStop`, `beamStart_slurStart` gibi. `articulation` çıktısı staccato, fermata, tenuto, nüans ve süsleri taşır. Anlamı homr 0.7.1'in kendi MusicXML üreticisinden doğrulandı (PyPI paketi, `music_xml_generator.py`): model bağı (tie) ve legato bağını **bilerek tek sınıf** olarak öğrenir. `slurStart` eğrinin bu notada başladığını, `slurStop` bittiğini söyler. `slurStart_slurStop` önceki eğriyi bitirip yenisini başlatır. homr'un kuralı: eğri bir notadan aynı sesteki bir sonraki olaya, aynı perdeye gidiyorsa bağdır. Eğri numarası yoktur.

**Uygulama.** `HomrModel` iki çıktıyı da `OmrSymbol.slur` ve `OmrSymbol.articulation` olarak saklar. `OmrScoreBuilder.bagla`, homr'un kuralıyla bağları bulur ve MusicXML okuyucusundaki gibi tek uzun notaya birleştirir. Ölçü çizgisini ve sistem sonunu aşan bağlar da birleşir, çünkü bağ partinin bütün notaları üzerinde aranır. Kalan eğriler başlangıç ve bitişleri eşlenerek `Note.legato` bayrağına çevrilir. Kapanmayan ve 16 notadan uzun eğriler sayılmaz, böylece OMR'nin kaçırdığı bir bitiş eserin geri kalanını legato yapmaz. MusicXML okuyucusu `<slur>` ile aynı bayrağı doldurur. Dışa aktarım legato zincirini `<slur>` ile yazar; ölçü çizgisini aşan uzun notayı zaten bağla bölüyordu. Nota şeridi (Android ve web) legato notalarını alttan bir eğriyle bağlar. Paket biçimi: `docs/PAKET-BICIMI.md` (isteğe bağlı 7. alan).

**Ölçüm** (`scripts/bag_olcum.py`, `docs/olcumler/g5-t10-bag.json`): doğru veri sayfa görüntülerinde gözle işaretlendi (`testdata-ozel/dogru/bag/`, git dışı): Kızılcıklar 1–26, Kırlara Doğru 1–10 ve Bisiklet 1–16, toplam 143 bağlı nota çifti (89 bağ, 54 legato). Sonuçlar `docs/GERCEK-TEST-SONUCLARI.md` "Görev 5 T10" bölümünde. Kısaca: bağların hepsi bulundu, legatonun 2'si kaçtı, yanlış bağ yok.

**Koro doğruluğu ölçümü değişmedi:** doğru notalar bağlı nota başlarını ayrı yazdığı için `GercekOlcumTest` bağları birleştirmeden okur (`baglariBirlestir = false`). Bu kipte nota başları önceki okumayla (`skor-g3j`) altı eserde birebir aynı.

## 11. Şarkı sözü okuma (Görev 5 / T11, DENEYSEL)

Uygulamada yazı okuma yok (K-019). `SozOkuyucu` yalnız bir hece okuyucu (`OmrPipeline.read(soz = …)`) verilince çalışır. Android ve web bu okuyucuyu vermez. Yerelde ölçüm Tesseract'la yapıldı (`SozOlcumTest`).

1. Portenin altındaki şerit kırpılır. Şerit bir sonraki porteye kadar uzanır, en çok 10 aralık.
2. Harf boyundaki bileşenler taban çizgisine göre satırlara toplanır. En kalabalık satırın en az %40'ı kadar harfi olan ilk satır ilk kıtadır. <!-- olcum-disi: eşik değeri --> Taban çizgisi eğik olabilir; doğru uydurulur.
3. Bileşenler hecelere ayrılır. Harf arası ve hece arası boşluk, boşluk dağılımındaki ilk büyük sıçramayla ayrılır. İki yanı boş ince yatay çizgi tiredir; tabandaki uzun çizgi uzatma (melizma) çizgisidir. Her hece ayrı okunur. Sıkışık yerde birleşik okunan grup Türkçe heceleme kuralıyla bölünür. Nüans işaretleri (p, mf, f) atılır.
4. Eşleme: portedeki hece sayısı hece alabilecek nota sayısına eşitse sırayla eşlenir. Bağ eğrisinin içindeki notalar (ilki dışında) hece almaz. Sayı tutmazsa konum maliyetli sıralı hizalama kullanılır. Nota konumu ölçü çizgilerinden ve başlangıç zamanından tahmin edilir.

**Ölçüm** (`scripts/soz_olcum.py`, `docs/olcumler/g5-t11-soz.json`): doğru veri ilk kıta için gözle yazıldı (`testdata-ozel/dogru/soz/`): Kızılcıklar (Soprano 1–18, Alto 6–18), Kırlara Doğru (dört parti, 1–10), Bisiklet (beş parti, 1–16). Kurallar Kızılcıklar ve Kırlara Doğru üzerinde ayarlandı; Bisiklet ayrı sınamadır. Eşleme, OCR'ın metin hatasından ayrı ölçülür. Sonuç hedefin altında: **ENGEL**, deneysel kalır. Sayılar ve hata sınıfları `docs/GERCEK-TEST-SONUCLARI.md` "Görev 5 T11" bölümünde.

**Ürüne bağlamanın yolu (karar Ekrem'in, K-019):** cihazda 0 TL ve AGPL uyumlu seçenek Tesseract4Android'dir (Apache-2.0) ve `tur` dil verisi (tessdata_best, Apache-2.0). K-019'daki ölçüme göre APK'ya 20–30 MB eklenir. <!-- olcum-disi: K-019'daki tahmin --> Kod hazır: Android'de `Library.kt` `OmrPipeline.read`'e bir `HeceOkuyucu` verirse sözler notalara yazılır. Önce eşleme hedefi tutmalı ve K-019 değişmeli.

## Kaynaklar

- homr: https://github.com/liebharc/homr (Changelog: 617 modeli, kirişler, oktav anahtarları)
- Audiveris 5.11 (Temmuz 2026): https://github.com/Audiveris/audiveris
- oemer: https://github.com/BreezeWhite/oemer
- Sheet Music Transformer (MIT; ağırlıklar yalnız piyano/GrandStaff için): https://huggingface.co/antoniorv6/smt-grandstaff , https://arxiv.org/abs/2405.12105
- LEGATO (ICLR 2026, uçtan uca, ABC çıktısı): https://arxiv.org/abs/2506.19065
- Sheet Music Benchmark: https://arxiv.org/abs/2506.10488
- notes2tone karşılaştırması (Audiveris / homr / oemer, OMR-NED): https://github.com/dasrinkana/notes2tone — görevdeki referans değerler (Audiveris temiz sayfa ~%88, fotoğraf ~%50) bu ölçümde doğrulanamadı; buradaki sayfalar daha temiz.
- "Clarity-OMR" adlı bir model aramada bulunamadı.
