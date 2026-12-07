# v5 F0 — Kontrol: araştırma ve tasarım

> GOREV-v5-KONTROL §D F0. Yalnız belge; ürün kodu yok (K-049: v5 ürün kodu v4.3'ten sonra). Tarih 04.12.2026.
> Kararı ana oturum verir; buradaki her seçim **öneri**dir. "Tahmin" yazan süre ve boyutlar ölçülmemiştir; F2'de
> ölçülür ve METRIKLER'e yazılır. Arayüz ayrıntıları "varsayım" olarak işaretli (GOREV §F).

## 0. Özet

- **Hizalama ilk seçim:** mevcut `ScoreAligner` DTW'si (zaten alt dizi DTW: serbest baş/son, ölçü sınırında sıçrama,
  "notada yok" durumları, 12 aktarım) **commonMain'e taşınır** ve Basic Pitch'e bağlı kroma yerine korist kaydında
  **SwiftF0 perde kroması + X4 (A) nota başı olasılığı** kullanılır. Üstüne: iki geçişli aday arama (kaba 0,4 sn
  ızgarada en iyi k yer, ince 0,1 sn), geri sıçramaya (aynı yeri iki kez, durup yeniden başlama) her ölçü başında izin,
  "bulamadım" için **null dağılıma göre z-puanı + ikinci adaydan ayrışma + kaplama** üçlüsü. Ardından mevcut A3/A4
  çapa tabanlı yerel hizalama (commonMain'e taşınmış hâli).
- **Hizalama yedek:** X4 (A)'nın çıkardığı nota dizisi ile notadaki dizi arasında **aralık tabanlı Smith–Waterman**
  (sembolik yerel hizalama). Ton değişmez, çok hızlı, "bulamadım" için doğal bir puan verir; ilk seçim K4'ü tutmazsa ya
  da iki yöntem çelişince ikinci görüş.
- **Ses–ses:** referans ses ↔ korist kaydı, aynı DTW motoru, özellik = SwiftF0 perde eğrisi (oktav katlanmış cent
  farkı) + nota başı + enerji. İki kanıt (nota çıkarma yolu A, doğrudan ses–ses yolu B) nota başına karşılaştırılır;
  çelişki kuralı §2.3'te. Çelişki oranı ayrıca raporlanır, K7'ye sayılır (değerlendirilemeyeni artırarak gelen kazanç
  yok, CLAUDE.md kural 3).
- **Genel ton:** Huber kayıplı, ceza terimli parçalı doğrusal kayma eğrisi; **bir-dışarıda** (leave-one-out) kestirim
  (bir notaya uygulanan kayma o notasız kestirilir), eğim ve adım sınırı. Y-1 sınırı §3.3'te.
- **Hata sınıflaması:** nota başına karar ağacı + ardışık aynı türdeki hataları ölçü aralığına toplayan gruplama +
  şablonlu sade Türkçe ileti (§4).
- **Web:** bütün yeni çekirdek commonMain; web'e korist kaydı ↔ paket notası, tek partili referans ses, kısmi kayıt,
  genel ton, sınıflama gelir. Gelmeyenler: PDF/fotoğraftan nota okuma (OMR, ONNX), çok partili/piyanolu referansın
  ayrılması (K-048'deki parti tanıma). Ayrıntı ve K-048 için öneri §6.

## 1. Mevcut yetenekler (kodda incelendi)

| Yetenek | Yer | Kontrol için durum |
|---|---|---|
| Alt dizi DTW + sıçrama + "notada yok" (G5 T7) | `core/src/jvmMain/.../align/ScoreAligner.kt` `align(sc, rawRec, mf, duzgun)` | Kısmi kayıt zaten destekleniyor (serbest başlangıç/bitiş satırı). Sıçrama yalnız ölçü sonundan ölçü başına, formaGore'de yalnız bölüm sınırında. Özellik Basic Pitch kroması (jvm). Saf Kotlin hesap; `Math.floorMod` ve `@JvmStatic` dışında JVM bağımlılığı yok → commonMain'e taşınabilir. |
| 12 aktarım (ton farkı yarım ses) | `ScoreAligner.alignAnyKey` (kaba ×4 havuz, sonra ince) | Aynen kullanılır; yarım ses altı kayma §3'te. |
| Ölçü düzeyinde tempo düzgünlüğü | `duzgunSinirlar` (Viterbi, eğim 0,5–2,0, log fark cezası) | Aynen. |
| Ölçü başına hizalama güveni | `align/HizalamaGuveni.kt` (12 özellik, lojistik; `OlcuGuveni.ESIK`) | Ölçü grisi için aynen; özellikleri Basic Pitch'e bağlı (`destek`, `f0Uyum`) → commonMain'de SwiftF0 karşılıkları gerekir. |
| A3/A4 yerel yeniden hizalama | `ScoreAligner.yerelYenidenHizala` (güçlü çapalar arası kısıtlı DP), `nmfIncelt` | Kontrol'de nota başı kanıtı Basic Pitch onset yerine X4 (A) `NotaBasi` olasılığı. Y-10, Y-11 (kare düzeyinde kısıtlı DTW) tekrar denenmez. |
| Form açma (tekrar, dolap, D.S.) | `Form.kt` `formaGoreAc`, `KayitAnalizi.eslesme` (iki D.S. yorumu) | Aynen; korist formdan farklı söyleyebilir → §2.1 serbest geri sıçrama. |
| Perde | `SwiftF0.kt` (commonMain, 16 ms, güven), `HedefliOlcer`, `Yin` | SwiftF0 ana kaynak. JVM RTF 0,058, Node 0,2 (`docs/olcumler/g7-x23-swiftf0.json`). |
| X2 kapısı (yabancı ses) | `siniflandirici/` mn04 + lojistik (commonMain), `SoyleSonrasiOlcum` | Ev gürültüsü/eşlik koşulunda aynen. |
| X4 (A) sesten nota | `cikarma/SestenNotaCikarma.kt`, `NotaBasi.kt` (commonMain) | Referans ses → nota ve korist kaydının nota bölütleri (fazladan nota, ritim). |
| X4 (B) nota bilgili NMF | `align/NmfAyirma.kt` (jvmMain; yalnız `Fft` kullanır, saf Kotlin) | Piyanolu/tutti referansta hedef partiyi ayırma; commonMain'e taşınabilir. |
| X4 (C) parti varlığı | `align/PartiVarligi.kt` (jvm; Basic Pitch kanıtı) | Çok partili referansta korist partisini doğrulama; Basic Pitch'e bağlı. |
| Oktav ikinci görüşü | `OktavKarari.kt` + Basic Pitch (K-029; yalnız Android) | Kontrol'de de; web'de yok (§6). |
| Ağır işler | `app/.../arkaplan/AgirIsler` + `IsTurleri.kt` (K-044, K-047 c) | Yeni tür `KontrolTuru` (§9). |
| Hata paketi (X0), silme (X1) | `hata/HataPaketi.kt`, `ui/KayitSilme.kt`, web `eserSilGeriAlinir` | Kontrol sonucuna aynen bağlanır. |
| Güvenli içe aktarma (E1) | `ice/GuvenliIce.kt` (`Sihirli.tani`: WAV/MP3/M4A(+AMR, ADTS)/OGG/FLAC/MP4) | Ses türleri tanınıyor; yeni giriş noktaları fuzz'a eklenir. |
| Ses çözme, Android | `app/.../audio/AudioDecoder.kt` (MediaExtractor + MediaCodec → mono 22,05 kHz, ≤ 12 dk) | m4a/aac, mp3, wav, flac, 3gp/AMR platform çözücüsüyle açılır. **Ogg Opus (WhatsApp):** Opus çözücü Android 5+'ta var, Ogg içinde Opus'u MediaExtractor'ün minSdk 26–28'de açıp açmadığı belgelerden kesin değil → F2 başında emülatör API 26/28/34 duman testi; açılmazsa saf Kotlin Ogg ayrıştırıcı (sayfa/paket, ~200 satır, commonMain) + platformun `audio/opus` MediaCodec'i. |
| Ses çözme, web | `web/src/ses.ts` `decodeAudioData` | Chrome/Firefox: Ogg Opus, FLAC, MP3, AAC, WAV açılır. **Safari'de `decodeAudioData` ile Ogg Opus kesin değil** (WebKit hata kayıtları çoğunlukla WebM Opus'tan söz ediyor) → Playwright WebKit + iPhone'da doğrulanır; açılmazsa libopus (BSD-3) WebAssembly çözücü (+~150–300 KB, tahmin) yalnız gerektiğinde dinamik yüklenir. 3gp/AMR tarayıcılarda genelde açılmaz → dürüst ileti ("Bu ses biçimi tarayıcıda açılamıyor; telefonda Nota Uyumu uygulamasıyla aç ya da m4a/mp3 olarak kaydet"). |

## 2. Alt dizi hizalama (a) ve ses–ses hizalama (b)

### 2.1 Durumlar ve adaylar

Kontrol kaydının nota ile ilişkisi: (1) eserin herhangi bir yerinden başlayıp biter (kısmi; 15 sn–tam eser);
(2) formdan farklı yol (tekrarı atlama, dolabı yanlış alma, D.S.'yi yapmama); (3) durup yeniden başlama (çoğu zaman
ölçü başından, bazen birkaç vuruş geriden); (4) aynı yeri iki kez söyleme (çalışma kaydı); (5) aralarda konuşma,
uzun sessizlik, piyano. Tempo farkı ve rubato her durumda var.

| # | Aday | Ne yapar | Artı | Eksi |
|---|---|---|---|---|
| H1 | **Alt dizi DTW + sıçrama (JumpDTW benzeri)**, mevcut `ScoreAligner` motoru | Kaydın tamamını notanın bir yoluna oturtur; serbest baş/son; ölçü sonu → ölçü başı sıçraması cezalı; "notada yok" durumları (giriş, kuyruk, sapma) | Kodda var, gerçek kayıtlarla ayarlı (G5–G7); 1–5 hepsini aynı çerçevede kapsar | Basic Pitch kromasına bağlı; geri sıçrama yalnız ölçü sınırında; tek en iyi yol verir (ikinci aday yok → "bulamadım" zayıf) |
| H2 | Açık uçlu DTW (open-begin/open-end) | Başı ya da sonu serbest standart DTW | Basit | Sıçrama yok → 2–4'ü kapsamaz; H1'in özel hâli |
| H3 | **Sembolik yerel hizalama (Smith–Waterman)**, aralık tabanlı | X4 (A) nota dizisi ↔ notanın nota dizisi; eşleşme puanı = aralık (yarım ses farkı) uyumu + süre oranı uyumu; boşluk cezası; yerel en iyi parça(lar) | Ton ve genel kaymadan bağımsız; çok hızlı (n·m ~ 400×2000); birden çok yerel eşleşme (tekrar) doğal; puanın null dağılımı (karıştırılmış dizi) kolay → "bulamadım" | Nota çıkarmanın hatasına duyarlı (X4 (A) F1 ~%98, hızlı pasajda düşer); zaman çözünürlüğü nota düzeyinde → ince hizalama için H1 gerekir |
| H4 | Özellik: **perde kroması** (SwiftF0) | Tek sesli korist için kare başına 12 boyutlu yumuşak tek-sıcak vektör: perde sınıfına Gauss (σ ≈ 35 c), güvenle ağırlıklı; sessiz karede sıfır | Korist kaydında Basic Pitch kromasından temiz (harmonik yok); commonMain; web'de var | Çok sesli referansta işe yaramaz (orada spektral kroma) |
| H5 | Özellik: **spektral kroma** (log-frekans spektrogramdan, `NmfAyirma.spektrogram` taşınır) | Piyanolu/tutti referans için | Basic Pitch'siz, commonMain | Harmonik sızıntısı; Basic Pitch kromasından gürültülü (ölçülmeli) |
| H6 | Özellik: **nota başı kanalı** (X4 (A) `NotaBasi` olasılığı; notada nota başlangıcı) | DLNCO benzeri: kroma maliyetine başlangıç uyumu eklenir | Ritim hassasiyeti (nota başı ±30 ms); tekrar eden perdede ayırt edici | Ek ağırlık ayarı |
| H7 | Çok ölçekli DTW (kaba → ince bant) | Bellek/süre için | 3 dk × uzun eserde bellek düşer | Kaba aşamada yanlış bant → hata; H1'de gerekmeyebilir (§5 hesap) |

**Önerilen birleşim (ilk seçim, "H1+")**:

1. Özellik: korist kaydında H4 + H6 (maliyet = (1 − kroma benzerliği) + λ·|başlangıç farkı|; λ dev'de seçilir);
   notada parti notalarından aynı biçimde. Referans ses tek partiyse H4 + H6, çok partiliyse önce X4 (C/B) ile hedef
   parti ayrılır (§2.3); ayrılamıyorsa H5.
2. **Kaba aday arama:** 0,4 sn havuzda, 12 aktarımda, sıçramasız alt dizi DTW'nin son satırındaki yerel en küçükler →
   birbirinden en az kaydın yarısı kadar ayrı en iyi k = 5 aday (FMP "subsequence DTW, multiple matches" yöntemi).
   Kaydın bütünü değil, ilk ve son ~20 sn'lik parçaları ayrı ayrı da aranır (ortada durup başka yere atlayan kayıt
   için).
3. **İnce hizalama:** en iyi aday çevresinde (± kayıt süresi) 0,1 sn adımlı tam H1. Değişiklik: Kontrol modunda
   ölçü sonundan **geri** (aynı ya da önceki ölçülerin başına) sıçrama her ölçü sınırında serbest ama cezalı
   (`geriSicramaCezasi`, dev'de); ileri sıçrama (atlama) yalnız formdaki bölüm sınırlarında ya da yüksek cezayla.
   Durup yeniden başlama genellikle sessizlikten sonra gelir → sessizlikten sonra gelen geri sıçrama cezası
   yarıya iner (varsayım, dev'de ölçülür). Sonuç bir **geçiş listesi** (`Visit`): aynı ölçü iki kez söylendiyse
   iki ayrı geçiş, her biri ayrı değerlendirilir ("2. deneme").
4. **Yerel çapalar:** A3/A4 yerel yeniden hizalama (güçlü çapa = ölçü başı ya da kesin nota başı) her geçişin içinde.
   Nota başına zaman penceresi bundan; X5 (c) kuralı (bir notanın kayması komşunun penceresini kaydırmaz) aynen.
5. **Ölçü güveni:** `HizalamaGuveni` özellikleri SwiftF0 karşılıklarıyla (destek → perde sınıfı uyumu, f0Uyum →
   aynen SwiftF0'dan) yeniden uydurulur; eşik dev'de, "yanlış ölçüde puan" ≤ %0,5 olacak biçimde.
6. **Yedek / ikinci görüş H3:** H1+ "bulamadım" dediğinde ya da en iyi iki aday yakınsa H3 koşar; ikisi aynı yeri
   (±1 ölçü) gösteriyorsa yer kabul edilir, değilse "bulamadım".

### 2.2 "Bulamadım" kararı: güven ölçüsü ve eşik

Bulunan yer için üç sayı:

- **z (null'a göre):** kaydın ortalama yol maliyeti, aynı kaydın **zamanda ters çevrilmiş** ve **ölçüleri karıştırılmış
  notaya** (eserin perde dağılımı korunur, ezgi bozulur; 8 karıştırma) hizalanmasının maliyet dağılımıyla
  karşılaştırılır: z = (μ_null − c) / σ_null. Ezgisi aynı perde kümesinden ama bu eserin olmayan kaydı düşük z verir.
- **Δ (ayrışma):** en iyi aday ile ikinci aday (müzikçe **farklı** yer) maliyet farkı / σ_null. Müzikçe **özdeş** yer
  (aynı notalar: kıtalı eser, tekrar) ayrı aday sayılmaz: ikisi de doğru kabul edilir, arayüz "Ölçü 5–12 (21–28 ile
  aynı)" der ve koriste hangisi olduğunu sorar (varsayım; ölçüt tanımı için §11 soru 1).
- **κ (kaplama):** kaydın sesli dilimlerinin "notada yok"a düşmeyen payı.

Karar: `z ≥ z*` ve `Δ ≥ Δ*` ve `κ ≥ κ*` → yer bulundu; değilse "Kaydın eserde nereye denk geldiğini bulamadım,
başlangıç ölçüsünü seç." Kullanıcı ölçü seçince hizalama o ölçüden açık başlangıçlı (H2) koşar.

**Eşik seçimi (önceden kayıtlı):** dev kümesinde üç eşik ızgarada taranır; amaç işlevi: "yanlış yer" (bulundu deyip
başlangıcı ±1 ölçüden fazla yanlış ya da notaların < %90'ı doğru ölçüde) ≤ %0,5 kısıtı altında "doğru yer" en büyük.
Negatif kayıtlar (başka eser, konuşma, uğultu, sessizlik) aynı ızgarada; negatiflerde "bulundu" ≤ %0,5. Seçilen
eşikler test kümesinde **bir kez** doğrulanır. Gerekirse eşik yerine üç sayıyı alan lojistik model (HizalamaGuveni
gibi), aynı kısıtla.

### 2.3 Ses–ses hizalama ve iki kanıt

**Referansın hazırlanması (bir kez, önbellekli; hazırlayan ya da korist cihazında):**

- Tek parti: SwiftF0 perde eğrisi + `NotaBasi` + X4 (A) nota dizisi.
- Çok partili/piyanolu: X4 (C) korist partisini tanır (`PartiVarligi`), X4 (B) `NmfAyirma` ayırır (nota yoksa
  önce referansın kendisinden çıkarılmış notalarla; K-047 b: hedef baskınsa ayırma atlanır), sonra tek parti gibi.
  X4 (C/B) Basic Pitch ve PDF'ten gelen notaya dayanır; **PDF yoksa çok partili referansta ayırma yapılamaz** →
  "Bu referans kayıtta birden çok ses var; ayırmak için notası gerekli" (dürüst ileti; varsayım: hocanın tek parti
  kaydı bu akışta asıl durum).

**Yol B (doğrudan ses–ses):** korist ve referans perde eğrileri 20 ms karede; maliyet
`min(|Δc mod 1200|, 1200 − |Δc mod 1200|)/200` kırpılmış (oktav katlanır; oktav kararı ayrı) + başlangıç terimi +
biri sesli öbürü sessizse sabit maliyet. Motor H1 ile aynı (alt dizi, sıçrama). Genel ton farkı (§3) eğri
farkından önce düşülür. Nota başına sonuç: referansın nota bölütü (X4 A) içindeki kararlı çekirdekte korist − referans
medyan farkı.

**Yol A (nota çıkarma):** referanstan çıkan notalar (X4 A) "nota" yerine geçer; korist bu notaya göre §4 karar
ağacıyla değerlendirilir (zaman eşlemesi H1+ ile).

**Çelişki kuralı ("kaynak belirsiz", gri):** bir nota için aşağıdakilerden biri varsa o nota puanlanmaz, gri,
"Bu notada hocanın kaydından emin olamadım" (kaynak belirsiz):

1. A ve B kararı farklı sınıfta (biri "doğru", öbürü "hata" ya da ikisi farklı yönde hata) **ve** iki sapma
   kestirimi arasındaki fark > `τ_c` (öneri 35 c; dev'de seçilir);
2. A ve B'nin nota başlangıcı eşlemesi > max(120 ms, nota süresinin %30'u) ayrı;
3. referans notasının kendisi belirsiz: X4 (A) güveni < eşik ya da referans bölütünde SwiftF0 kararlı çekirdek < 3 kare.

Koruma: çelişki kuralı yalnız **gri** üretebilir, kırmızıyı yeşile ya da yeşili kırmızıya çeviremez; "kaynak
belirsiz" oranı K7'de (≤ %10) ayrıca sayılır ve raporlanır. Çelişki yoksa karar A'dan (nota düzeyinde, açıklanabilir),
miktar A ile B'nin ortalamasından.

**Nota + referans birlikte (C2-C):** notalar PDF'ten; referans önce notaya hizalanır (bugünkü referans eşleme,
`KayitAnalizi`), korist referansa hizalanır (B), bileşke eşleme korist → nota; doğrudan korist → nota (H1+) ile
karşılaştırılır, ±1 vuruştan çok ayrışan ölçüler gri. Referanstan çıkan notalar PDF'le karşılaştırılır; farklı notalar
"Notada ve kayıtta farklı" listesine (K6). Varsayılan değerlendirme kaynağı referans ses (GOREV C2), anahtarla nota.

## 3. Genel ton ve yavaş kayma (c)

### 3.1 Model

Nota başına gözlem `d_i = m_i − h_i` (cent; m_i kararlı çekirdekteki medyan perde, h_i hedef). Model
`d_i = o(t_i) + e_i + ε_i`: o(t) genel ton eğrisi, e_i gerçek hata (çoğunlukla 0, olduğunda ≥ 50 c), ε_i doğal
tonlama (σ ≈ 10–20 c).

| Aday | Kestirim | Not |
|---|---|---|
| T1 | Sabit: Huber M-kestirimi (δ = 25 c), başlangıç medyan | Sabit pes/tiz için yeterli |
| T2 | **Parçalı doğrusal, düğümler 20 sn arayla, Huber kayıp + ikinci fark cezası** (IRLS, 5–10 yineleme) | Giderek pesleşme; önerilen |
| T3 | L1 eğilim süzgeci (trend filtering) | T2'ye benzer, çözücü daha karmaşık |
| T4 | Yalnız aralık (göreli) değerlendirme | Tonu hiç kestirmez; ama mutlak perdeyi yok sayar, tek notadaki kaymayı komşulara yayar → yalnız yedek bilgi |

Model seçimi (T1 ↔ T2) dev'de BIC ile; aynı kayıtta sabit mi kayan mı sorusunu veri söyler.

### 3.2 Hataları yutmama korumaları

1. **Kaba hata dışlama:** |d_i − medyan| > 150 c olan notalar (yanlış nota, oktav) kestirime girmez.
2. **Bir-dışarıda:** i. notaya uygulanan o(t_i), i. nota (ve aynı birimdeki notalar) çıkarılarak kestirilir. Tek
   notadaki 50 c'lik hata kendi düzeltmesini çekemez.
3. **Eğim ve adım sınırı:** |o'(t)| ≤ 40 c/dk (öneri; dev'de, gerçek kayıtlardaki kaymaya bakılarak); 10 sn içinde
   > 30 c'lik basamak modelin dışında → basamak hata olarak kalır. Üç notalık yarım ses pes pasaj (örnekteki
   "Ölçü 12–14") bu yüzden kaymaya dönüşmez.
4. **Yerel destek:** bir düğümün çevresinde (±20 sn) ≥ 8 değerlendirilmiş nota yoksa o bölgede eğri komşu düğümden
   sabit uzatılır (az veriyle eğri oynamaz).
5. **Tavan:** |o| ≤ 100 c. Ötesi "farklı tonda söyleme": tam yarım ses katı aktarım `alignAnyKey`'den gelir; kalan
   kesir tonda kestirilir; arayüz "Eseri yaklaşık 1 ses pes söyledin" der (değerlendirme göreli mi mutlak mı: §11
   soru 2).
6. **Bildirim:** sonuç başında "Genel olarak ~X cent pes söyledin" ve kayma varsa çizgi grafiği; "Mutlak
   değerlendirme" anahtarı o(t) = 0 yapar.

Hedef: kayma ±10 c içinde bildirilir (K5). Doğal tonlama σ ≈ 15 c ile n nota üzerinden Huber kestiriminin standart
hatası ≈ 1,1·15/√n → 20 sn'lik düğümde ~15 nota ile ~4 c; ±10 c hedefi kuramsal olarak ulaşılabilir.

### 3.3 Y-1 ile sınır (açık tartışma)

Y-1 ("hedefte ses yoksa ölçmeme") ve sonraki kararlar (K-040 madde 2, K-043, K-045, K-047: "hedef notaya bakmaz")
**ölçme ve kare kapısı** kararlarının hedef notayı bilmemesini ister: bir karenin koristin sesi olup olmadığı ve bir
notanın perdesinin ne ölçüldüğü, o notanın ne olması gerektiğinden etkilenmemeli; yoksa hata hedefe doğru "düzeltilir"
ya da gizlenir.

Ton kestirimi tanımı gereği hedefle karşılaştırır (sapma = ölçülen − hedef). Önerilen sınır:

- **Serbest:** hedef bilgisini **düşük serbestlikli, çok notalı** bir parametreyi (sabit ton, ≥ 20 sn'lik eğri
  düğümü, tam yarım ses aktarımı) kestirmek için kullanmak; bu parametre her notaya aynı kuralla uygulanır ve
  arayüzde her zaman söylenir (gizli düzeltme yok).
- **Yasak (Y-1 kapsamında):** (a) tek bir notanın ölçümünü, kendi hedefine bakarak değiştirmek (kare seçmek, perde
  aralığı daraltmak, oktav taşımak — K-029'daki oktav ikinci görüşü bağımsız bir tahminciye dayanır, hedefe değil);
  (b) bir notaya uygulanan ton düzeltmesinde o notanın kendi sapmasını kullanmak (bu yüzden bir-dışarıda kuralı);
  (c) kapı/varlık kararında hedef perdeyi kullanmak.
- **Ölçüyle sınama:** kaymalı ve hatalı külliyat koşulunda hata yakalama (K1) kaymasız koşuldan > 0,5 puan düşükse
  kestirim hata yutuyor demektir → ayar geri alınır.

Bu sınır KARAR olarak ana oturumda yazılmalı (öneri metni: "K-05x: Kontrol'de genel ton, hedefe göre sapmalardan
bir-dışarıda, sınırlı serbestlikle kestirilir; tek notanın ölçümü hedefe bakmaz (Y-1)").

## 4. Hata türü sınıflaması (d)

### 4.1 Karar ağacı (nota başına; X5 kuralları geçerli: geçiş bölgesi dışlanır, kararlı çekirdek)

```
0. Ölçüsü güvensiz (HizalamaGuveni < eşik) ya da "kaynak belirsiz" ya da kapı kapattı → GRİ (neden kodu)
1. Notanın penceresinde (yerel çapalardan, ± min(60 ms, %25)) koristin sesli karesi var mı?
   ├─ hayır: komşu notalar da sessiz ve sessizlik ≥ 1 ölçü → "bu bölüm söylenmedi" (hata değil, kapsam dışı; yalnız
   │         kısmi kayıt sınırında doğal, ortadaysa bilgi satırı)
   │   └─ hayır, ama komşular sesli → EKSİK NOTA
   └─ evet ↓
2. Kararlı çekirdek ≥ 3 güvenilir kare mi? hayır → GRİ (DEG_YOK_KISA / PLATO, mevcut kodlar)
3. Perde: s = medyan(m) − h − o_LOO(t)
   ├─ |s − 1200k| < 150, k ≠ 0, ölçümlerin çoğunluğu (R-2) → OKTAV (yön k'nın işaretinden)
   ├─ |s| ≥ eşik_hata (Scorer toleransı; varsayılan ±40/±50 c) → PERDE PES/TİZ; miktar kovası:
   │     50–79 c "biraz", 80–149 c "yarım ses", 150–249 c "bir ses", ≥ 250 c "N yarım ses"
   └─ değilse perde doğru
4. Ritim (yalnız güçlü yerel tempo varken; çapa yoğunluğu ≥ 1 / 2 vuruş):
   Δb = gözlenen başlangıç (NotaBasi) − beklenen başlangıç (komşu çapalardan bir-dışarıda yerel tempo)
   ├─ Δb ≤ −eşik_r → ERKEN GİRİŞ;  Δb ≥ +eşik_r → GEÇ GİRİŞ  (eşik_r öneri max(80 ms, 1/8 vuruş), dev'de)
   Δs = gözlenen bitiş − beklenen bitiş (sonraki nota bağlıysa bakılmaz)
   ├─ Δs ≤ −max(150 ms, %25) ve ardından sessizlik → KISA TUTMA
   │     └─ sessizlik notanın ortasında/bağın içinde ve notada nefes/es yok → KESİK / NEFES
   └─ Δs ≥ +max(150 ms, %25) ve sonraki notanın başına taşıyor → UZUN TUTMA
5. Fazladan nota (notaya değil korist bölütlerine bakılarak): X4 (A) bölütü ≥ 80 ms, hiçbir nota penceresine
   düşmüyor (es içinde) ya da iki nota arasında ikisinden de ≥ 80 c uzak → FAZLADAN NOTA
```

Öncelik (aynı notada birden çok): OKTAV > PERDE > EKSİK > RİTİM (giriş) > TUTMA > KESİK. Listede en yüksek
öncelikli tür gösterilir; ikincisi ayrıntıda. Oktav kararında Android'de Basic Pitch ikinci görüşü (K-029) aynen.

### 4.2 Gruplama ve ileti şablonları

Ardışık (aralarında en çok 1 doğru nota) ve aynı **tür + yön + kova** olan hatalar tek satırda, ölçü aralığıyla
birleşir. Sayılar yazıyla değil rakamla; cent yalnız "Ayrıntı"da. Şablonlar (`{a}`–`{b}` ölçü; `{n}` nota sayısı):

| Tür | Tek nota | Grup |
|---|---|---|
| Perde pes/tiz | "Ölçü {a}: bir nota yarım ses pes." / "…biraz tiz." / "…bir ses pes." | "Ölçü {a}–{b}: {n} nota yarım ses pes." |
| Oktav | "Ölçü {a}: bir nota bir oktav aşağıda." | "Ölçü {a}–{b}: {n} nota bir oktav yukarıda." |
| Erken/geç giriş | "Ölçü {a}: bir vuruş erken girdin." / "…biraz geç girdin." (< ½ vuruş "biraz", ≈ 1 vuruş "bir vuruş") | "Ölçü {a}–{b}: {n} notada geç kaldın." |
| Kısa/uzun tutma | "Ölçü {a}: notayı kısa tuttun." / "…uzun tuttun, sonraki notaya taştı." | "Ölçü {a}–{b}: notaları kısa tuttun." |
| Eksik nota | "Ölçü {a}: bir nota söylenmedi." | "Ölçü {a}–{b}: {n} nota söylenmedi." |
| Fazladan nota | "Ölçü {a}: notada olmayan bir ses söyledin." | "Ölçü {a}–{b}: {n} fazladan ses." |
| Kesik/nefes | "Ölçü {a}: notanın ortasında nefes aldın." | "Ölçü {a}–{b}: cümle ortasında {n} kez kesildi." |
| Gri | "Ölçü {a}–{b}: bu bölümde ses anlaşılamadı." / "…hocanın kaydından emin olamadım." / "…eşlik yüzünden değerlendiremedim." | aynı |
| Ton (başlık) | "Genel olarak yaklaşık {x} cent pes söyledin. Notalar buna göre değerlendirildi." | — |
| Kayma (başlık) | "Kayıt boyunca giderek pesleştin (başta {x}, sonda {y} cent)." | — |
| 2. deneme | "Ölçü {a}–{b} (2. deneme): …" | — |

Kodda: çekirdek yalnız `KontrolHatasi(tur, yon, kova, olcuBas, olcuSon, notaSayisi, deneme, ayrintiCent, ayrintiMs)`
üretir; metin Android `strings_kontrol.xml`, web `M.kontrol` (NedenKodu → anahtar düzeni gibi; çoğul kuralı Türkçe'de
gerekmez). "Ölçü" numarası **notadaki yazılı ölçü numarası** (formaGoreAc'taki `label`), açılmış sıra numarası değil.

## 5. Lisans, boyut, süre (e)

Bütün adaylar kendi kodumuzdur (yayımlanmış algoritmalar: DTW, Smith–Waterman, Huber/IRLS; bilinen bir patent kısıtı
yok) → AGPL-3.0 ile uyumlu; ağ yok, 0 TL (R-1). Yeni model yok; dış bağımlılık yalnız aşağıdaki çözücü yedekleri.
Süreler 3 dk (180 sn) korist kaydı, eser ≤ 5 dk için; **tahmin**: geliştirme kabı ölçümlerinden
(`g7-x23-swiftf0.json`, `x4-aday-sure.json`, DEVIR X2 süreleri) ölçeklendi; S25+ için JVM'e yakın (ART AOT, büyük
çekirdek) ve ×1–2, Worker için Node ×1–1,5 varsayıldı. F2'de ölçülür (K9).

| Parça / aday | Lisans | APK | Web paketi | S25+ (tahmin) | Web Worker (tahmin) |
|---|---|---|---|---|---|
| Ses çözme (MediaCodec / decodeAudioData) | platform | 0 | 0 | 1–3 sn | 1–2 sn |
| Ogg ayrıştırıcı (yedek, saf Kotlin) | kendi | +~10 KB | +~10 KB | < 0,5 sn | < 0,5 sn |
| libopus wasm (yalnız Safari açamazsa) | BSD-3 (libopus) + MIT sarmalayıcı | 0 | +150–300 KB, dinamik | — | < 2 sn |
| SwiftF0 perde (var) | MIT | 0 (var) | 0 (var) | 10–20 sn (RTF 0,058 JVM; 2 iş parçacığıyla ~6–10) | ~36–55 sn (Node RTF 0,2) |
| X4 (A) NotaBasi + bölütleme (var) | kendi | 0 | 0 | 1–3 sn | 3–6 sn |
| mn04 kapı (yalnız ev/eşlik koşulunda; var) | MIT (EfficientAT mn04_as, `assets/lisans`) | 0 (var) | 0 (var) | 10–25 sn | 15–25 sn |
| H1+ DTW: kaba 12 aktarım + k aday + ince | kendi | +~30 KB | +~30 KB | 1–3 sn (rec 1800 × nota 3000 kare ≈ 5,4 M hücre, geri işaretçi 5,4 MB) | 3–8 sn |
| Null dağılımı (8 karıştırma, kaba ızgara) | kendi | 0 | 0 | < 1 sn | 1–3 sn |
| H3 Smith–Waterman (yedek) | kendi | +~10 KB | +~10 KB | < 0,2 sn | < 0,5 sn |
| A3/A4 yerel çapalar (taşınır) | kendi | ~0 | +~20 KB | < 1 sn | 1–2 sn |
| Ses–ses DTW (20 ms; 9000 × 12000 bant ±%25 → ~27 M hücre; bantsız bellek fazla) | kendi | +~15 KB | +~15 KB | 2–5 sn | 6–15 sn |
| Ton kestirimi (IRLS) | kendi | ~0 | ~0 | < 0,1 sn | < 0,1 sn |
| Sınıflama + gruplama | kendi | ~0 | ~0 | < 0,1 sn | < 0,1 sn |
| Referans hazırlığı, tek parti (SwiftF0 + X4 A; önbellekli, bir kez) | — | 0 | 0 | 10–20 sn | 40–60 sn |
| Referans hazırlığı, çok partili (Basic Pitch + X4 C + NMF; bir kez) | Apache-2.0 (Basic Pitch) / kendi | 0 (var) | **yok** (§6) | 20–60 sn (NMF süresi ölçülmedi) | — |
| Oktav ikinci görüşü (Basic Pitch, yalnız şüpheli notaların ±0,5 sn penceresi) | Apache-2.0 | 0 (var) | yok (§6) | 1–5 sn | — |

**3 dk toplam (tahmin):** nota kaynağı, temiz: S25+ ~20–35 sn, web ~45–75 sn. Ev gürültüsü (kapı): S25+ ~35–60 sn, web
~60–95 sn (**web'de 90 sn sınırda** → SwiftF0 ve mn04'ün iki Worker'a bölünmesi, ya da mn04'ün yalnız SwiftF0
"şüpheli" dediği pencerelerde koşması F4'te denenir). Referans ses: + ses–ses ~5–15 sn (hazırlık önbellekte).

## 6. Web kapsamı (f) — öneri, karar ana oturumda

K-048 web'de kayıt analizini (parti tanıma) dışarıda bıraktı; koşulu "web'e kayıt yükleme gelirse yeniden açılır".
v5 bu akışı getiriyor (C1: dosya seç + sürükle bırak).

| Yetenek | Web'e gelir mi | Gerekçe |
|---|---|---|
| Korist kaydı ↔ paketteki nota (kısmi, tekrarlı, ton, sınıflama, A/B, "Bu bölümü çalış", geçmiş) | **Gelir** | Hepsi commonMain (SwiftF0, X4 A, mn04, yeni DTW/ton/sınıflama). Web Worker'da. |
| Tek partili referans sese göre kontrol (yol A + B) | **Gelir** | Aynı commonMain parçaları; referans hazırlığı web'de ~40–60 sn, IndexedDB'de önbellek. |
| Paketle gelen hazır referans hazırlığı (Android'de ayrılmış/çıkarılmış parti) | **Gelir** | Hazırlayan Android'de yapar, pakete yazar (K-048'in "paketteki parti bilgisi" çizgisi); web yeniden hesaplamaz. Paket biçimine alan eklenir (sürüm artışı). |
| PDF/fotoğraftan nota okuma (OMR) | Gelmez | homr ONNX (jvm), onlarca MB model ve süre; web'de nota paketten gelir. İleti: "Notayı telefonda Nota Uyumu'yla hazırla ya da paket olarak aç." |
| Çok partili/piyanolu referansı ayırma (X4 C + B) | Gelmez (öneri) | `PartiVarligi` Basic Pitch'e (ORT, jvm) dayanır; `NmfAyirma` taşınabilir ama tanımasız ayırma güvenilir değil (Y-28). Paketle hazır gelirse kullanılır; gelmezse dürüst ileti. |
| Oktav ikinci görüşü (K-029) | Gelmez (bugünkü Söyle ile aynı) | Basic Pitch web'de yok. Etki: web'de oktav belirsiz notalar gri kalabilir; K1/K7 web'de ayrı raporlanır. **Alternatif (öneri, ölçülmeli):** Basic Pitch'i SwiftF0 gibi saf Kotlin'e taşımak (K-041 örneği; model 248 KB, Apache-2.0). JS'de RTF ~0,5–1 tahmini → yalnız şüpheli pencerelerde (birkaç sn) kabul edilebilir; tam kayıtta değil. ~10–15 ajan-saat. |
| "Şimdi kaydet" (yalnız kayıt) | Gelir | Mevcut mikrofon akışı; R-4 aynen (kullanıcı başlatır). |
| Paylaş ile açılış | Kısmen | Web Share Target yalnız kurulu PWA'da ve Android Chrome'da; iPhone Safari'de yok → dosya seç. |
| 3gp/AMR | Gelmez | Tarayıcı çözücüsü yok; wasm AMR (opencore-amr, Apache-2.0) eklemek mümkün ama talep düşük → dürüst ileti. |

Öneri K-048 güncellemesi: "Web'de kayıt analizi **vardır** (korist kaydının paket notasına ya da tek parti referansa
göre kontrolü, commonMain). Parti tanıma, çok partili ayırma ve OMR yalnız Android'de kalır; sonuçları pakete girer."

## 7. Önerilen seçim, yedek ve önceden kayıtlı ölçüt eşlemesi (g)

GOREV §E maddeleri burada K1–K11 olarak numaralandı (görev belgesinde numara yok; numaralama bu belgenin önerisi):

| Kimlik | GOREV §E maddesi | Hedef |
|---|---|---|
| K1 | Hata yakalama | nota kaynağı ≥ %99; referans ses ≥ %98; tür tür ayrı |
| K2 | Haksız ceza | temiz ≤ %2; ev gürültüsü ≤ %5; eşlikli prova ≤ %5 (tutmazsa o koşulda puan yok, uyarı; K-051) |
| K3 | Doğru ölçü + tür | hatanın doğru ölçüde gösterilmesi ≥ %98; hata türü doğruluğu ≥ %95 |
| K4 | Kısmi kayıt yer bulma | 15–60 sn'de doğru yer ≥ %98; bulamayınca "bulamadım" (yanlış yer ≤ %0,5 önerisi, §11) |
| K5 | Genel ton | ±20–100 c sabit ve yavaş kaymada notalar topluca kırmızı olmaz; kayma ±10 c içinde |
| K6 | Referans → nota uyumu | raporlanır (hedef yok) |
| K7 | Değerlendirilemeyen | ≤ %10, her koşul ayrı ("kaynak belirsiz" dahil) |
| K8 | Hızlı notalar | X5 ölçütleri Kontrol'de de |
| K9 | Süre | 3 dk kayıt S25+ ≤ 90 sn (hedef), web ayrı raporlanır |
| K10 | Kabul testleri ve test türleri | 8 hikâye + commonTest/Robolectric/cihaz/Playwright/fuzz + CIHAZ-KONTROL adımları |
| K11 | Gerilemez | A1, A2, X2, X3, X4, X5, E1–E4 |

**İlk seçim (S1):** H1+ (H4+H6 özellik, k aday, geri sıçrama, z/Δ/κ "bulamadım", A3/A4 yerel çapa) + yol A/B ses–ses
+ T2 ton (bir-dışarıda) + §4 karar ağacı.

**Yedek (S2):** H3 Smith–Waterman yer bulma + H1 ince hizalama (yalnız bulunan bölgede); ton T1 (sabit) + dilim
başına (30 sn) T1; referansta yalnız yol A (B yalnız çelişki işaretçisi değil, kapalı).

**Gerekçe:** S1 kodda kanıtlanmış motoru (G5–G7 gerçek kayıt ayarları) korur, eksiklerini (Basic Pitch bağımlılığı,
ikinci aday, geri sıçrama) hedefli kapatır; Android ve web aynı kodu çalıştırır. S2 nota çıkarma kalitesine
bağımlıdır ama tamamen bağımsız bir yer bulma yoludur; S1'in "bulamadım" ya da yer hatası için ikinci görüş olarak
zaten S1'in içinde kullanılır, tek başına da yedektir. Üç yöntem kuralı: S1 → S2 → (S1 özellikleri + S2 yer bulma
birleşimi) → tutmazsa gerekçeli ENGEL.

**Önceden kayıtlı eşleme (ölçüm hangi kodla, hangi koşulda, hangi eşikle):**

| Kimlik | S1'de sorumlu parça | Ayar (dev) | Ölçüm koşulu (§8.3) | Yedek devreye girer |
|---|---|---|---|---|
| K1 | §4 adım 3–5; ton LOO | eşik_hata = Scorer toleransı (değişmez), eşik_r | temiz, kısmi, ton, ev, eşlik, opus; ref-tek, ref-piyano | K1 dev'de tutmazsa: ritimde eşik_r, perdede yalnız ton modeli T1 |
| K2 | aynı + kapı + ton | aynı | temiz-doğru, ev-doğru, eşlik-doğru | — (gevşetme yok) |
| K3 | H1+ yerel çapa + §4 öncelik | `geriSicramaCezasi`, λ | hatalı bütün koşullar | ölçü yanlışı > %2 ise S2 yer bulma |
| K4 | §2.1 adım 2, §2.2 | z*, Δ*, κ* | kısmi 15/30/60, tekrarlı, negatif | S2 |
| K5 | T2 + korumalar | δ, düğüm aralığı, eğim sınırı | ton-sabit, ton-kayma, ton+hata | T1 dilimli |
| K6 | §2.3 PDF↔referans | — | ref-farklı (bilerek farklı notalı referans) | — |
| K7 | bütün gri kaynakları | — | her koşul | — |
| K8 | X5 kuralları (v4.1) | X5'ten | hızlı pasaj koşulu | — |
| K9 | bütün zincir | iş parçacığı sayısı | 3 dk sentetik × 5 (S25+, Chrome, Safari) | mn04 pencereli |
| K10 | §10 | — | — | — |
| K11 | tam ölçüm kuyruğu (mevcut) | — | v4 külliyatı | — |

## 8. Kontrol külliyatı tasarımı (F1)

### 8.1 Yeniden kullanılan betikler

| Betik | Kullanım |
|---|---|
| `scripts/kulliyat_nota.py` | Parçalar (Bach koralleri + prosedürel; SATB/SSA/TTBB, form, tempo); **dev/test parça ayrımı aynen** (test parçası dev'de hiç yok). |
| `scripts/kulliyat_ses.py` | `Sarkici` (kaynak-süzgeç sentezi, vibrato, `kayma_cent_dk`, doğal sapma), `Ortam` (RT60, SNR, mikrofon), `eslik_sentezle`, `HATA_TURLERI`, `_birimler` (Scorer birim kuralı), `_tempo_egrisi`, etiket biçimi (`notalar[].hata`, `merkez_cent`, `kayma_cent`). Yeni hata türleri buraya eklenir (aşağıda). |
| `scripts/x2_kulliyat.py` | Ev gürültüsü: konuşma, TV, uzaktan kaynak (`uzaktan`, `karistir`, `taban_gurultu`). |
| `scripts/x4_ortak.py`, `x4_ayirma.py`, `e2_parti_uret.py` | Piyanolu/tutti referans karışımları (X4 B/C senaryoları). |
| `scripts/kulliyat_uret.py` | Tohumdan yeniden üretim, `manifest.json`, iş paralelliği. |
| `scripts/kulliyat_olc.py` | Test kümesini kilometre taşında **bir kez** koşma kaydı (`kulliyat-test-kayitlari.json`), genelleme raporu. |
| `scripts/olcum_kuyrugu.py` | Üretim ve ölçüm yalnız kuyruktan (CLAUDE.md kural 6). |

Yeni: `scripts/kontrol_kulliyat.py` (üretim; yukarıdakileri içe aktarır), `scripts/kontrol_olc.py` (toplama;
`kulliyat_olc` mantığını çağırır), Kotlin `core/src/jvmTest/.../kulliyat/KulliyatKontrolTest.kt` (ürün çekirdeğini
çağırır, `<külliyat>/sonuc/kontrol/<küme>/<ad>.json` yazar), birim testleri `scripts/kontrol_kulliyat_testleri.py`.

### 8.2 Senaryolar

Her parça × hedef parti için bir "korist" (öğretmenden farklı `Sarkici`) ve bir "hoca" (referans; ayrı `Sarkici`,
hatasız, kendi rubatosu). Süre: kısmi 15/30/60 sn; tam eser ≤ 3 dk (K9 için 5 tam uzunluk kayıt ayrıca).

| Kod | Koşul | Üretim |
|---|---|---|
| KT-temiz | Hatasız ve hatalı tam kayıt | `performans()`; hatalı sürümde aşağıdaki türler |
| KT-kismi | 15/30/60 sn, rastgele başlangıç (ölçü ortası dahil, %30'u bir vuruş önce ya da sonra) | tam kaydın dilimi + 0,3–2 sn sessizlik/oda gürültüsü pay |
| KT-tekrar | (i) aynı 2–4 ölçüyü iki kez; (ii) durup 1–2 ölçü geriden yeniden başlama (0,5–3 sn sessizlik ya da kısa konuşma); (iii) formdan farklı yol (tekrarı atlama, dolabı yanlış) | performans yolunu (`calinan_sira`) değiştirerek; etikette gerçek yol |
| KT-ton-sabit | ±20, ±50, ±100 c sabit | `Sarkici` sabit ofset alanı (yeni) |
| KT-ton-kayma | doğrusal 0 → −30/−60 c (3 dk boyunca) ve eğri (ilk yarı sabit, sonra düşüş) | `kayma_cent_dk` + eğri alanı |
| KT-ton+hata | kayma + eklenmiş hatalar | birlikte (Y-1 sınaması, §3.3) |
| KT-ev | ev gürültüsü: TV, konuşma, mutfak/uğultu; SNR 10–25 dB; RT60 0,3–0,8 | `x2_kulliyat` kaynakları |
| KT-eslik | (i) kulaklıksız piyano eşliği hoparlörden; (ii) prova: öbür partiler + piyano, korist +6 dB ve 0 dB | `eslik_sentezle` + öbür partiler (`performans` arka planlı sürümü) |
| KT-sikistirma | WhatsApp benzeri: libopus 16 kbps VBR mono, 16 kHz (ffmpeg, yalnız üretimde); AAC 64 kbps m4a; AMR benzetimi: 8 kHz bant + 12 kbps opus (ffmpeg'de AMR kodlayıcı yok; gerçek 3gp cihazda CIHAZ-KONTROL'de) | ffmpeg (yerel, ağsız) |
| KT-ref-tek | hoca tek parti referansı, korist ona göre | iki `Sarkici` |
| KT-ref-piyano / KT-ref-tutti | hoca kaydı piyanolu / bütün partiler | X4 karışımları |
| KT-ref-farkli | hoca %3–5 notayı notadan farklı söyler (K6, "notada ve kayıtta farklı") | referans performansına bilerek fark |
| KT-negatif | başka eserin kaydı, konuşma, uğultu, sessizlik, alakasız şarkı (sentetik) | "bulamadım" ve E1 |
| KT-hizli | X5 hızlı pasaj parçaları (X5.1 külliyatından) | X5 üreticisi |

**Eklenen hatalar** (birbirinden en az bir birim ayrı, `_birimler` kuralıyla; mevcut `serbest()`):
perde ±50/±100/±200 c, oktav (±1200), ritim başlangıç ±100/±200 ms (bitiş sabit; sonraki nota etkilenmez), kısa tutma
(süre %50, ardından sessizlik), uzun tutma (sonraki nota başına 150 ms taşma), eksik nota (birim sessiz), fazladan nota
(iki nota arasına 150–300 ms, ±2 yarım ses), kesik/nefes (bağ/nota ortasında 100–250 ms sessizlik). Kayıt başına
~12–20 hata, türler dengeli.

**Örneklem büyüklüğü:** K1 ≥ %99'u %95 güvenle sınamak için koşul başına ≥ ~600 hata (0 kaçırmada üst sınır %0,5;
6 kaçırmada %99 sınırında). Kayıt başına ~15 hata ile **koşul başına ≥ 40 kayıt (dev) ve ≥ 40 kayıt (test)**; kısmi
kayıtta K4 için koşul başına ≥ 150 kayıt (her uzunlukta 50), negatif ≥ 100. Toplam (tahmin): dev ~1 200, test ~1 200
kısa kayıt; 22,05 kHz mono 16 bit ile ~8–10 GB → `testdata-ozel/` (git dışı); yalnız tohumlar ve manifest izlenir
(külliyat repoya girmez).

### 8.3 Etiket biçimi

Mevcut `etiket` (kulliyat_ses) genişletilir; `<parça>/ses/kontrol/<senaryo-kimliği>/`:

```json
{
  "surum": 1, "parca": "...", "parti": "B", "senaryo": "KT-kismi", "kume": "dev", "tohum": 2026123,
  "korist": "korist.wav | korist.opus | korist.m4a", "referans": "hoca.wav | null", "referans_turu": "tek|piyano|tutti|null",
  "kaynak": "nota|referans|ikisi",
  "yol": [{"kayit_bas": 0.42, "kayit_son": 12.80, "olcu_bas": 7, "vurus_bas": 1.0, "olcu_son": 11, "vurus_son": 4.0, "deneme": 1}],
  "negatif": false,
  "ton": {"sabit_cent": -50, "kayma": [[0.0, 0.0], [180.0, -60.0]]},
  "notalar": [{"i": 12, "olcu": 8, "yazili_olcu": "8", "bas": 3.11, "son": 3.52, "midi": 50, "deneme": 1,
               "hata": "perde:-100 | oktav:-1200 | ritim:+200 | kisa | uzun | eksik | kesik | null",
               "merkez_cent": -98.3, "dogal_cent": 1.7, "kayma_cent": -0.0}],
  "fazla_notalar": [{"bas": 5.20, "son": 5.42, "midi": 52, "olcu": 9}],
  "referans_farkli": [{"i": 30, "nota_midi": 55, "referans_midi": 57}],
  "ortam": {"...": "kulliyat_ses Ortam.sozluk()"}, "sikistirma": {"codec": "opus", "kbps": 16}
}
```

### 8.4 Hangi ölçüt hangi koşuldan

| Ölçüt | Pay / payda | Koşullar |
|---|---|---|
| K1 | yakalanan / eklenen hata (tür tür; doğru tür şartı yok, doğru ölçü şartı var: ±0 ölçü, yazılı numara) | nota: temiz, kısmi, tekrar, ton+hata, ev, opus; referans: ref-tek, ref-piyano, ref-tutti |
| K2 | kırmızı / hatasız değerlendirilen nota | temiz-doğru (≤ %2), ev-doğru (≤ %5), eşlik-doğru (≤ %5; tutmazsa uyarı kararı) |
| K3a | doğru ölçüde gösterilen / yakalanan hata | hatalı bütün koşullar |
| K3b | türü doğru / yakalanan hata | hatalı bütün koşullar (karışıklık matrisi raporlanır) |
| K4 | doğru yer / pozitif kısmi; "bulundu" / negatif | kısmi 15/30/60, tekrar, negatif |
| K5 | kayıt başına ortalama |ô(t) − o(t)| ≤ 10 c olan kayıt payı (öneri ≥ %95) + ton koşulunda K2 (topluca kırmızı yok) | ton-sabit, ton-kayma, ton+hata (K1 ayrıca) |
| K6 | PDF ↔ referans farklı nota bulma oranı (raporlanır) | ref-farkli |
| K7 | gri / bütün notalar, koşul başına; "kaynak belirsiz" ayrı satır | hepsi |
| K8 | X5 DoD maddeleri | hizli |
| K9 | duvar süresi 3 dk kayıt | 5 tam uzunluk kayıt; S25+ (CIHAZ-KONTROL), Chrome ve Safari (Playwright `performans.spec.ts` genişletilir) |

Gerçek kayıtlar (`testdata-ozel/` mevcut gerçek kayıtlar ve X0 saha paketleri) **ayrı raporda**; doğru verisi
yalnız hakemden geçen notalarda (K-020).

## 9. Çekirdek modülleri ve ağır iş adımları (özet; ayrıntı MIMARI "v5 Kontrol (taslak)")

commonMain, paket `com.notauyumu.core.kontrol` ve `com.notauyumu.core.hizalama`:
`hizalama/Ozellik.kt` (perde kroması, spektral kroma, nota başı kanalı), `hizalama/AltDiziDtw.kt` (ScoreAligner
motorunun taşınmışı; maliyet işlevi parametre), `hizalama/YerBulma.kt` (adaylar, z/Δ/κ, "bulamadım"),
`hizalama/SembolikHizalama.kt` (H3), `hizalama/YerelCapalar.kt` (A3/A4), `hizalama/SesSesHizalama.kt`,
`kontrol/TonKestirimi.kt`, `kontrol/KontrolDegerlendirme.kt` (Scorer + iki kanıt), `kontrol/HataSiniflama.kt`,
`kontrol/KontrolSonucu.kt` (+ JSON codec, sürüm), `kontrol/KontrolGecmisi.kt`, `ice/OggAyristirici.kt` (yedek).
jvmMain'deki `ScoreAligner` taşınan motoru çağıran ince bir sarmalayıcıya döner (referans eşleme davranışı değişmez;
K11 gerileme ölçümüyle doğrulanır).

Android ağır iş türü `KontrolTuru` ("kontrol"): adımlar `coz` → `perde` → `kapi` (yalnız gerekirse) → `kaynak`
(referans hazırlığı; önbellekte varsa atlanır) → `hizala` → `degerlendir`. Öncelik normal zincir; Söyle puanı önde
(K-047 c).

## 10. Kullanıcı hikâyeleri için kabul testi taslağı (K10)

| # | Hikâye | commonTest | Robolectric (app) | Playwright (web) | Cihaz / CIHAZ-KONTROL |
|---|---|---|---|---|---|
| 1 | Prova kaydı + hocanın PDF'i | `KontrolKabul1Test`: sentetik kayıt (5 eklenmiş hata) + nota → sonuç listesi tam bu 5 hata, doğru ölçü ve tür | `KontrolAkisTest.pdfIle`: dosya seç → "Hangi esere?" → PDF ekle (OMR sahte) → iş biter → sonuç ekranı satırları | — (web'de PDF yok; paket notasıyla `kontrol-nota.spec.ts`) | S25+: gerçek prova kaydı (telefonun kaydedicisi, m4a) + Isınma Korali PDF'i |
| 2 | WhatsApp sesli mesajı + hocanın Bas kaydı | `OggAyristiriciTest` (sentetik Ogg sayfaları), `KontrolKabul2Test`: opus sıkıştırılmış sentetik korist + tek parti referans → yol A/B uyumlu, hata listesi | `PaylasKontrolTest`: SEND `audio/ogg` Intent → "Hangi esere göre kontrol edilsin?" → referans ses ekle; `IceKulliyatTest`'e ses girişleri; `androidTest` `IceIntentTest` SEND audio | `kontrol-referans.spec.ts`: .opus sürükle-bırak (Chromium + WebKit; WebKit açamazsa wasm yolu ya da dürüst ileti) | S25+: WhatsApp'ta sesli mesajı Paylaş → Nota Uyumu |
| 3 | Piyanolu/tutti hoca kaydı, yalnız benim partim | jvmTest `KontrolKabul3Test` (X4 C + B zinciri, sentetik tutti+piyano) | `KontrolAkisTest.cokPartiliReferans`: parti seçimi önerisi | `kontrol-referans.spec.ts`: çok partili referansta dürüst ileti (paket hazır ayrılmış parti taşıyorsa kontrol yapılır) | S25+: piyanolu referansla kontrol |
| 4 | Eserin ortası | `YerBulmaTest`: 15/30/60 sn dilimler doğru başlangıç ölçüsü; negatif → `Bulunamadi`; özdeş kıtada iki seçenek | `KontrolAkisTest.bulamadim`: "başlangıç ölçüsünü seç" penceresi → seçimle yeniden hizalama | `kontrol-kismi.spec.ts`: kısmi dosya → başlıkta "Ölçü 9–16" | — |
| 5 | Hepsi biraz pes | `TonKestirimiTest`: −40 c sabit + 3 gerçek hata → bildirilen ton −40 ± 10, yalnız 3 kırmızı; kayma eğrisi; bir-dışarıda kuralı (tek notalık hata kendi düzeltmesini çekmez) | `SonucEkraniTest.genelTon`: başlık metni + "Mutlak değerlendirme" anahtarı kırmızı sayısını değiştirir | `kontrol-ton.spec.ts`: aynı | — |
| 6 | Hatalı ölçüye dokun, önce doğrusu sonra benimki | `AbDinlemePlaniTest`: hata → (doğru kaynak aralığı, korist aralığı) zaman planı | `SonucEkraniTest.abDinleme`: dokun → çalma sırası (sahte oynatıcı günlüğü: sentez/referans sonra kayıt) | `kontrol-ab.spec.ts`: AudioContext sahte, olay sırası | S25+: hataya dokunup A/B |
| 7 | Yavaşlat, döngüde çalış, yalnız o bölümü yeniden kaydet, ilerlemeyi gör | `BolumKontrolTest`: bölüme kısıtlı açık uçlu hizalama; `KontrolGecmisiTest`: önce/sonra bölüm puanı | `BuBolumuCalisTest`: "Bu bölümü çalış" → Dinle döngü %75 (WSOLA) → bölüm kaydı → önce/sonra yan yana | `kontrol-tekrar.spec.ts` | S25+: "Bu bölümü çalış" |
| 8 | Uzun kayıt ekran kapalıyken bitsin, bildirim | — | `AgirIslerTest.kontrolTuru`: adım kontrol noktası, süreç ölümünden sonra kaldığı adımdan; bildirimden sonuca gitme | — (web'de sekme açık kalmalı; Worker sürer, ileti) | `androidTest` `ArkaPlanSenaryoTest` (ekran kapalı, 3 dk kayıt) + CIHAZ-KONTROL: ekran kapalı analiz |

Ayrıca: fuzz (`IceFuzzTest`) yeni giriş yollarına (Kontrol dosya seçici, SEND audio, web bırakma); ekran görüntüleri
gerçek zincirden (sahte sonuç değil).

## 11. Açık riskler ve sorular

Riskler:

1. **Basic Pitch bağımlılığı:** bugünkü hizalama ve güven özellikleri jvm'de Basic Pitch'e bağlı; SwiftF0 perde
   kroması ile aynı başarı ölçülmedi. F2'nin ilk işi: aynı gerçek kayıtlarda (A1/A2 düzeni) iki özelliğin karşılaştırması.
2. **Web süresi:** ev gürültülü 3 dk kayıtta web ~60–95 sn tahmini; Safari daha yavaş olabilir.
3. **Ogg Opus:** Android API 26–28'de MediaExtractor ve Safari `decodeAudioData` desteği belirsiz (§1); yedekler var
   ama ek iş (~4–8 ajan-saat).
4. **Eşlikli prova (K-051):** X4 (B) özgün koşulda bozmama ancak sağlandı (+0,34 dB); eşlikli kümede haksız ceza ≤ %5
   tutmayabilir → o koşulda uyarı (K-051 bunu zaten öngörüyor).
5. **Sentetik–gerçek açığı:** sentetik korist doğal hatalarını (yanlış sözle kayma, ünsüz ağırlıklı başlangıç) tam
   taşımaz; gerçek kayıt raporu ayrı ve az örnekli.
6. **X5'e bağımlılık:** K8 ve ritim sınıflaması X5'in (v4.1) nota sınırı düzeltmesine dayanır.
7. **Ton modeli ↔ gerçek hata:** uzun (≥ 20 sn) ve tutarlı yanlış öğrenilmiş pasaj kayma olarak yutulabilir;
   eğim/adım sınırı bunu azaltır, tamamen önlemez (KT-ton+hata ile ölçülür).

Ürün sahibine sorulması gereken (yalnız bunlar karar ister):

1. **K4'te "yanlış yer" sınırı ve özdeş kıtalar:** "Bulamadığında yanlış yer yerine bulamadım" için kabul sınırı
   %0 mı (bir tane yanlış yer bile kabul değil) yoksa ≤ %0,5 mi? Kıtalı eserde müzikçe aynı iki yerden hangisi olduğu
   bilinemiyorsa "ikisinden biri" demek doğru yer sayılsın mı?
2. **Farklı tonda söyleme:** korist bütün eseri tam yarım ses ya da daha fazla kaydırmışsa (eşliksiz başlangıç
   yanlış verilmiş) notalar bu tona göre mi değerlendirilsin (başlıkta "Eseri 1 ses pes söyledin"), yoksa hepsi hata
   mı? (±100 c'ye kadar kayma görevde göreli; ötesi tanımsız.)
