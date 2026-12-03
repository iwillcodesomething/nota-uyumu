# Tasarım ve metin

Bu belge Görev 2 / 0.6 D işinin kaydıdır: önceki arayüzde bulunan "yapay zekâ işi" izleri, yeni görsel kimlik,
metinlerin yeniden yazımı ve kullanılabilirlik ile erişilebilirlik denetimi. Kullanılan skill'ler:
`frontend-design` (görsel kimlik), `humanizer` (metin; Türkçeye uyarlandı), `audit-ux` ve `audit-accessibility`
(denetim), `android-ux` ve `compose-component-design` (Android uygulaması). Kanıtlar: `docs/SKILLS.md`.

Bütün ekran görüntülerinde yalnızca telifsiz örnek eser **Isınma Korali** kullanıldı.

## 1. Önceki arayüzdeki "yapay zekâ işi" izleri

Önceki ekranlar (`docs/ekranlar/once/`) telefon boyutunda (390×844) çekilip tek tek incelendi. Bulunan izler:

| # | İz | Nerede | Neden sorun |
|---|---|---|---|
| 1 | Neredeyse siyah zemin üstünde kehribar (amber) vurgu; tek tema | Her ekran | Hazır "karanlık uygulama" şablonu görünümü. Prova salonunun aydınlık ortamında okunması zor; sistemin aydınlık ayarını yok sayıyor |
| 2 | Başlıkta serif, gövdede sistem yazısı karışımı | Eser ve kitaplık başlıkları | "Dergi havası" kalıbı. İki yazı ailesi uyumsuz; serif küçük boyda telefonda bulanık |
| 3 | Kart içinde kart: her bölüm yuvarlak köşeli, çerçeveli kutu; partiler parlayan çerçeveli büyük kartlar | Eser ekranı | Görsel gürültü. Seçili parti yalnızca renkle ayrılıyor |
| 4 | BÜYÜK HARFLİ, aralıklı bölüm etiketleri ("PARTİNİ SEÇ", "ÇALIŞMA", "SES") | Eser ve kitaplık | Şablon kalıbı; Türkçede büyük harf İ/I ayrımını da zorlaştırıyor |
| 5 | Orta nokta ayırıcılar (" · ") ve "♩ = 72" simgesi | Eser bilgisi, parti satırı, tempo | Simge dizisi okunmuyor; ♩ yazı tipinde yok, ayrık bir kutu ya da kayık glif olarak çıkıyor |
| 6 | Düğme içinde oynat simgesi ("▶ Dinle"), sağ üstte çöp kutusu | Eser ekranı | Simge süsü; silme gibi geri alınamaz bir eylem en görünür köşede |
| 7 | Ünlemli ve abartılı övgü: "Harika", "Bu parti için yeni en iyi skorun!" | Sonuç ekranı | Koriste bilgi vermiyor; her sonuçta aynı coşku güveni azaltıyor |
| 8 | Eşit ağırlıkta iki dolu birincil düğme, içeriği örten bildirim | Eser ekranı | Hangi eylemin asıl olduğu belli değil; bildirim ölçü seçimini kapatıyor |
| 9 | Genel ve eğitici sınıf adları: "Çok iyi", "Gelişiyor", "Biraz daha çalışalım" | Sonuç | Karne dili; ne yapılacağını söylemiyor |
| 10 | Uzun, noktalı virgüllü gizlilik paragrafı ("hiçbir sunucuya gönderilmez… Paylaştığın tek şey…") | Kitaplık | Aynı şeyi üç kez söylüyor |
| 11 | Piyano tuşu çizgili nota şeridi (siyah tuşlar koyu şerit) | Söyleme ekranı | Yazılımcı aracı görünümü; korist porte görmeye alışkın |
| 12 | Yüzdeler halka grafikle, renkler tek başına anlam taşıyor | Sonuç | Renk körü kullanıcı için ayrım yok; sayı küçük |

## 2. Yeni görsel kimlik

Tek kaynak: `tasarim/tokens.json`. `scripts/tasarim_uret.py` bu dosyadan web için `web/src/tokens.css`,
Android için `app/.../ui/Tokens.kt` üretir; iki platformda renk, yazı ölçeği ve boşluk birebir aynıdır.

**Fikir: "nota kâğıdı ve dolma kalem."** Zemin kâğıt beyazı, vurgu tek bir koyu mavi (dolma kalem mürekkebi),
doğru/yakın/uzak için yeşil, hardal ve kiremit. Ekranın tek cesur öğesi söyleme sırasındaki **kayan porte**;
geri kalan her şey sakin.

| Karar | Uygulama | Gerekçe |
|---|---|---|
| Aydınlık ve karanlık tema | Sistem ayarını izler (web: `prefers-color-scheme`; Android: `isSystemInDarkTheme`) | Prova salonu aydınlık, akşam evde çalışma karanlık |
| Tek vurgu rengi | Aydınlık `#2A55B8`, karanlık `#8FB0F7` | Birincil eylem ve seçim tek renkle anlaşılır |
| Yazı tipi | Atkinson Hyperlegible Next (SIL OFL 1.1), yalnız Türkçe karakter alt kümesi | Az gören okurlar için tasarlandı; 1/l/I ve 0/O ayrımı net. Uzaktan, nota sehpasından okunur |
| Sıfırın çizgili olması | Bilerek korundu | Yüzde ve ölçü numaralarında 0 ile O/Ö karışmaz ("%100", "10. ölçü") |
| Ölçek | başlık 28/34, alt başlık 20/26, gövde 16/24, küçük 14/20, sayı 44/48 | Gövde 16 px altına inmez (`android-ux`: gövde ≥ 16sp) |
| Liste, kart değil | Partiler ince çizgiyle ayrılmış satırlar, radyo işaretiyle | Kart içinde kart kalktı; seçim renk + işaret + kalın yazıyla (renge bağlı değil) |
| Cümle düzeni başlıklar | "Partin", "Çalışma", "Ses" | Büyük harf kalıbı kalktı |
| Ekran başına tek birincil eylem | Eser ekranında "Söyle", sonuçta "Tekrar söyle"; alt çubukta, başparmak bölgesinde | Von Restorff ve Fitts yasası |
| Silme alta, yazıyla | "Eseri bu cihazdan sil", onay sorar | Geri alınamaz eylem göze batmaz |
| Kayan porte | Her Do'da etiketli, her Sol'da ince referans çizgisi | Korist portede düşünür; tuş şeridi kalktı |
| Sonuç karoları | Yüzde sayıyla yazılı, zemin renk tonu %10 | Renk tek başına anlam taşımaz; kontrast 4,5:1'in üstünde |

### Ekran görüntüleri

| Ekran | Önce | Sonra (aydınlık) | Sonra (karanlık) |
|---|---|---|---|
| Web, kitaplık | `ekranlar/once/web-1-kitaplik.png` | `ekranlar/sonra-light/web-1-kitaplik.png` | `ekranlar/sonra-dark/web-1-kitaplik.png` |
| Web, eser | `ekranlar/once/web-2-eser.png` | `ekranlar/sonra-light/web-2-eser.png` | `ekranlar/sonra-dark/web-2-eser.png` |
| Web, söyleme | `ekranlar/once/web-3-calisma.png` | `ekranlar/sonra-light/web-3-calisma.png` | `ekranlar/sonra-dark/web-3-calisma.png` |
| Web, sonuç | `ekranlar/once/web-4-sonuc.png` | `ekranlar/sonra-light/web-4-sonuc.png` | `ekranlar/sonra-dark/web-4-sonuc.png` |
| Android, kitaplık | `ekranlar/android-once/android-1-kitaplik.png` | `ekranlar/android-sonra/android-1-kitaplik.png` | `ekranlar/android-sonra/android-karanlik-1-kitaplik.png` |
| Android, eser | `ekranlar/android-once/android-2-eser.png` | `ekranlar/android-sonra/android-2-eser.png` | `ekranlar/android-sonra/android-karanlik-2-eser.png` |
| Android, söyleme | `ekranlar/android-once/android-3-calisma.png` | `ekranlar/android-sonra/android-3-calisma.png` | `ekranlar/android-sonra/android-karanlik-3-calisma.png` |
| Android, sonuç | `ekranlar/android-once/android-4-sonuc.png` | `ekranlar/android-sonra/android-4-sonuc.png` | `ekranlar/android-sonra/android-karanlik-4-sonuc.png` |

**Görev 7 §4.1 (güncel görüntüler: `ekranlar/g7/android/`, `ekranlar/g7/web-light/`, `ekranlar/g7/web-dark/`):** söyleme ve sonuç
ekranları artık uydurma ölçümlerden değil, Isınma Korali'nin bilinen sapmalı sentetik söyleyişinden üretilir
(`core/.../OrnekSoyleyis.kt`: birim sırasıyla 13'te 10. birim eksik, 9'da 4. +40 cent, 9'da 7. +90 cent). Ses uygulamanın
gerçek zincirinden geçer (Android: `HedefliOlcer` = PitchTracker + HedefliAkis, sonra `AppViewModel.stopSession` →
`Scorer`; web: sahte mikrofon aynı planla osilatör çalar, tarayıcıdaki zincir ölçer). Bas partisi iki platformda aynı
sonucu verir: genel %89, ölçüler 100, 100, 88, 100, 50, 100, 100, 77. Örnek veri yalnız testlerde (`app/src/test/.../OrnekVeri.kt`).

Nasıl üretilir: web için `web/tests/ekranlar.mjs` (Playwright, 390×844, `RENK=light|dark`); Android için
`.github/workflows/ekranlar.yml` (Robolectric + Roborazzi, Pixel 7 boyutu 412×915 dp). İş akışı "önce" sürümünü
yeniden tasarımdan önceki arayüzle (commit 6ea9d8d) aynı test ve aynı örnek eserle çeker.

## 3. Metinler: humanizer, Türkçeye uyarlanmış

`humanizer` skill'i İngilizce yapay zekâ yazısı kalıplarını listeler. Türkçede karşılığı olan kalıplar ve
uyguladığım kural:

| # | Kalıp | Kural |
|---|---|---|
| 1 | Simge dizisi ("A · B · C", "♩ =") | Virgülle yaz, simgeyi kelimeyle değiştir ("72 vuruş/dk") |
| 2 | Ünlem ve abartı ("Harika!", "yeni en iyi skorun!") | Olanı söyle, ünlem yok ("Bu partideki en iyi sonucun.") |
| 3 | Karne dili ("Çok iyi", "Gelişiyor") | Ne olduğunu ya da ne yapılacağını söyle ("Temiz söyledin.", "Bu bölüme biraz daha zaman ver.") |
| 4 | Biz-dili ve tezahürat ("çalışalım") | Kullanıcıya doğrudan, tekil seslen |
| 5 | Ad-ağır yapı ("Değerlendirme için … söylemelisin") | Fiil kullan, -meli yerine emir ("Değerlendirmek için biraz daha uzun söyle.") |
| 6 | Edilgen ve dolaylı anlatım ("gönderilir", "hiçbir sunucuya gönderilmez") | Etken ve somut ("Şefe yalnız sonuç kartı gider") |
| 7 | Aynı şeyi üç kez söyleme | Bir kez söyle |
| 8 | Üçlü slogan ("seç, söyle; gör") | Ürünün gerçekte ne yaptığını söyle ("nerede kaydığını gör") |
| 9 | Etiket + açıklama ikilemesi ("Gizlilik: …") | Etiketi at, cümle kendini anlatsın |
| 10 | Belirsiz hata ("Eser açılamadı.") | Ne oldu + ne yapmalı ("Eseri silip paketi yeniden açmayı dene.") |
| 11 | "yalnızca" sıklığı, resmî ton | Konuşma dili: "yalnız", "telefonunda kalır" |
| 12 | Büyük harfli etiketler ("HEDEF", "SEN") | Cümle düzeni ("Hedef", "Sen") |

### Önce / sonra (seçme; tam liste commit 94f8818 ve d0af46e farkında)

| Yer | Önce | Sonra |
|---|---|---|
| Kitaplık alt başlığı | Partini seç, söyle; perdeni anında gör. | Partini dinle, söyle, nerede kaydığını gör. |
| Kitaplık eylemi (Android) | Aç  ·  Koro Paketi, PDF ya da MusicXML | Koro Paketi, PDF ya da MusicXML aç |
| Paket nasıl açılır (web) | WhatsApp'ta paket dosyasına dokun → sağ üstteki paylaş simgesi → Dosyalar'a Kaydet… | WhatsApp'ta pakete dokun, sağ üstteki paylaş simgesinden Dosyalar'a Kaydet'i seç. Sonra burada Koro Paketi aç'a dokunup dosyayı bul. |
| Gizlilik | Gizlilik: Ses kayıtların telefonundan çıkmaz. Söylediklerin yalnızca bu telefonda değerlendirilir; hiçbir sunucuya gönderilmez. Paylaştığın tek şey, kendi seçtiğin sonuç kartı ve paketlerdir. | Kaydın telefonundan çıkmaz. Söylediğin yalnız bu telefonda değerlendirilir. Dışarıya yalnız senin paylaştığın sonuç kartı ve paketler gider. |
| Lisans satırı | Nota okuma: homr (AGPL-3.0) · Ses çözümleme: Basic Pitch © Spotify (Apache-2.0)  ·  Lisanslar ve kaynak kodu | Açık kaynak (GNU AGPL-3.0). Nota okuma homr, ses çözümleme Basic Pitch. Lisanslar ve kaynak kodu |
| Eser bilgisi | Nota Uyumu · 8 ölçü · ♩ = 72 · 0:27 | Nota Uyumu, 8 ölçü, 72 vuruş/dk, 0:27 |
| Bölüm etiketi | PARTİNİ SEÇ | Partin |
| Parti satırı | Sol4 – Fa5 · 15 nota | Sol4 – Fa5, 15 nota |
| Tempo | %100 · ♩ = 72 | %100, 72 vuruş/dk |
| Notadaki tempo | Notadaki tempo  ♩ = | Notadaki tempo (vuruş/dk) |
| Dokunarak tempo | Tempoyu vuruşlara dokunarak ver / Vuruşlara dokun · ♩ = 84 | Tempoyu dokunarak ver / Dokunmaya devam et: 84 vuruş/dk |
| Hoparlör notu | Hoparlör: kendi partin kapalı · kulaklık takarsan eşlik eder | Hoparlörde kendi partin çalmaz. Kulaklık takarsan o da çalar. |
| Kulaklık ipucu | Kablolu kulaklıkla çalışırsan uygulama yalnızca seni duyar; sonuçlar çok daha doğru olur. | Kablolu kulaklıkla mikrofon yalnız seni duyar; ölçüm daha doğru olur. |
| Söyleme ekranı | HEDEF / SEN; Partini dinle, sonra "Söyle" ile dene. | Hedef / Sen; Önce dinle, sonra Söyle'ye bas. |
| Sonuç hükmü ≥ %90 | Harika | Temiz söyledin. |
| Sonuç hükmü ≥ %75 | Çok iyi | İyi gidiyor. |
| Sonuç hükmü ≥ %55 | Gelişiyor | Yerine oturuyor. |
| Sonuç hükmü < %55 | Biraz daha çalışalım | Bu bölüme biraz daha zaman ver. |
| Rekor | Bu parti için yeni en iyi skorun! | Bu partideki en iyi sonucun. |
| Perde eğilimi | Genel eğilim: ~19 cent tiz | Notaların çoğunda biraz tiz kalıyorsun, ortalama 19 cent. (Yalnız eğilim ≥ 15 cent ve sarı ya da kırmızı nota oranı ≥ %30 olduğunda; tavsiye değil, bilgi.) |
| Zor yer düğmesi | Zorlandığın yeri çalış: 3–6 | Zor yerleri çalış: 3–6. ölçüler |
| Kısa kayıt | Değerlendirme için biraz daha uzun söylemelisin. | Değerlendirmek için biraz daha uzun söyle. |
| Paylaşım notu | Yalnızca sonuç kartı gönderilir; ses kaydın telefonundan çıkmaz. | Şefe yalnız sonuç kartı gider; ses kaydın telefonunda kalır. |
| Sonuç kartı | NOTA UYUMU / EN ZOR ÖLÇÜLER / Ölçü 3 / Perde eğilimi dengeli | Nota Uyumu / En çok zorlandığın ölçüler / 3. ölçü / Perde dengede |
| Hazırlama adımı | Eser hazırla · adım 2 / 4 | Eser hazırla, 2. adım (4 adımdan) |
| Düzeltme ekranı nota | Sol4  ·  1 vuruş  ·  ölçü 5 | Sol4, 1 vuruş, 5. ölçü |
| Ses kaydı eseri | Ses kaydı · tutti | Ses kaydından, bütün koro |
| Hata: paket | Paket açılamadı; dosya bozuk olabilir. | Paket açılamadı. Dosya bozuk olabilir; şeften yeniden göndermesini iste. |
| Hata: eser | Eser açılamadı. | Eser açılamadı. Eseri silip paketi yeniden açmayı dene. |
| Hata: ses | Ses çalma sırasında hata oluştu. | Ses kesildi. Yeniden başlat; sürerse telefonu yeniden başlat. |
| Hata: mikrofon (web) | (tarayıcının İngilizce iletisi) | Mikrofon izni verilmedi. Tarayıcının adres çubuğundaki kilit simgesinden mikrofona izin ver, sonra yeniden dene. |

## 4. Kullanılabilirlik denetimi (audit-ux)

**Bağlam (adım 0).** Kullanıcı: amatör koro korisi, çoğu nota okumaz, provadan önce ya da sonra telefonda kısa
sürelerle çalışır; şef WhatsApp grubuna paket atar. Başarı anı: kendi partisini öbür partilerle birlikte söyleyip
nerede kaydığını görmek. Güven: ses kaydı (KVKK). Alternatif: şefin attığı ses kaydını dinleyip ezberlemek.

| Sezgisel | Bulgu (önce) | Önem | Durum |
|---|---|---|---|
| H1 Sistem durumu | Hazırlama adımı "adım 2 / 4" ile gösteriliyor; söyleme sırasında ilerleme çubuğu ve geri sayım var | — | Doğru; metin sadeleşti |
| H2 Gerçek dünya | "♩ =" simgesi, piyano tuşu şeridi | P1 | Düzeltildi: "vuruş/dk", kayan porte |
| H3 Kontrol | Silme onay soruyor; düzeltme ekranında geri al ve çıkarken onay var | — | Doğru |
| H4 Tutarlılık | Web "▶ Dinle", Android "Dinle"; hüküm metinleri iki yerde farklı | P2 | Düzeltildi: iki platformda aynı fiiller ve metinler |
| H5 Hata önleme | Silme en görünür köşede | P1 | Düzeltildi: sayfa sonunda yazılı düğme |
| H8 Sadelik | İki dolu birincil düğme, kart içinde kart | P1 | Düzeltildi: tek birincil eylem, satır listesi |
| H9 Hata iletisi | "Eser açılamadı." gibi kurtarma yolu vermeyen iletiler; web'de mikrofon izni reddinde tarayıcının İngilizce iletisi | P1 | Düzeltildi: her ileti ne yapılacağını söyler |
| H10 Yardım | "Paket nasıl açılır" iPhone ve Android için ayrı | — | Doğru |
| Fitts | Birincil eylem başparmak bölgesinde (alt çubuk), hedefler ≥ 48 px | — | Doğru |
| Tepe-son | Sonuç ekranı abartılı övgüyle bitiyordu | P2 | Düzeltildi: sonuç sayıyla, öneriyle biter |

Bu denetimde web araştırma adımları (firecrawl) atlandı; bu ortamda o araç yok. Ölçütler skill'in kendi
listesinden alındı.

## 5. Erişilebilirlik denetimi (audit-accessibility, WCAG 2.2 AA)

Araç: `web/tests/erisilebilirlik.mjs` (axe-core 4.10.3 + skill'in elle denetim adımları: başlık sırası, dil,
etiket, 24 px hedef, Tab sırası, odak görünürlüğü ve örtülmesi), her iki temada, 5 ekran.
Kontrast: `scripts/kontrast.py` (token çiftleri, eşik tutmazsa 1 ile çıkar).

| Ölçüt | Önce | Sonra |
|---|---|---|
| axe-core ihlali (5 ekran × 2 tema) | 8 (heading-order ×2, page-has-heading-one ×6; hepsi "moderate") | 0 |
| 1.3.1 Başlık sırası | Kitaplıkta h1 → h3; eser, söyleme, sonuç ekranlarında h1 yok | Her ekranda tek h1, atlama yok |
| 2.4.11 Odak örtülmesi | Tolerans düğmeleri ve "Eseri bu cihazdan sil" Tab ile odaklanınca sabit alt çubuğun altında kalıyordu (3/3 örtülü) | `scroll-padding-bottom: 104px`; örtülen yok |
| 2.4.7 Odak görünürlüğü | Gizli dosya seçici odaklanınca görünür halka yok | Halka onu açan düğmede (3 px) |
| 2.5.8 Hedef boyutu | Üç anahtar 22×22 px | 24×24 px (satırın tamamı da tıklanır) |
| 4.1.2 Ad, rol | Sonuçta `div` üstünde `aria-label` (aria-prohibited-attr) | Görünmez metinle okunan paragraf |
| 1.4.3 Kontrast, ölçü karoları (aydınlık) | 4,16–4,27:1 (eşik 4,5) | 4,52–4,69:1 |
| 1.4.3 Diğer token çiftleri | — | En düşük 5,17:1 (aydınlık, doğru/yüzey) |
| 3.1.1 Sayfa dili | tr | tr |

Android: simgeli düğmelerin tamamında içerik açıklaması var ("Geri", "Paylaş", "Sil", "Notayı düzelt");
sonuç karolarına "Bu ölçüyü çalış" tıklama etiketi eklendi; karo zemini aynı %10 tonla 4,5:1'i geçiyor.

Bilinen sınır: kayan porte bir `canvas`; ekran okuyucu yalnız etiketini okur. Söylenen ve hedef nota adı
canvas'ın üstündeki "Hedef / Sen" kutusunda metin olarak da yazılıdır.

## 6. Android M3 denetimi (android-ux)

| # | Başlık | Puan | Not |
|---|---|---|---|
| 1 | Renk token'ları | Geçer | Bütün renkler `Palette` → `Tokens.kt` (üretilmiş) üzerinden; `colorScheme` rolleri token'lardan dolu. Sabit renk yalnız üretilmiş `Tokens.kt`'de |
| 2 | Tipografi | Geçer | Bütün metin `MaterialTheme.typography`; satır içi yazı boyutu yalnız canvas etiketlerinde (porte ve düzeltme ekranı) |
| 3 | Şekil | Kısmi | Tema şekilleri token'lardan (10/14 dp); ekranlarda hâlâ satır içi `RoundedCornerShape` var (30 yer) |
| 4 | Yükselti ve yüzey | Geçer | Gölge yok; katmanlar ton farkıyla (zemin < yüzey < yüzey2) |
| 5 | Bileşenler | Geçer | Yalnız M3; `material.icons` simge paketi M3 ile ortak |
| 6 | Yerleşim | Kısmi | 8 dp ızgara; geniş ekranda içerik genişliği sınırlanmıyor (tablet hedef değil) |
| 7 | Gezinme | Geçer | Tek yığın, her ekranda etiketli geri düğmesi |
| 8 | Hareket | Geçer | Yeni animasyon yok |
| 9 | Erişilebilirlik | Geçer | Simgeli düğmelerde açıklama; bölüm başlıklarında `heading()`; parti satırları `Role.RadioButton` ile seçilebilir grup; hedefler ≥ 48 dp; kontrast §5 |
| 10 | Tema tutarlılığı | Kısmi | Tek `MaterialTheme`, aydınlık ve karanlık ikisi de ekran görüntüsüyle sınandı; özel renk rolleri `CompositionLocal` yerine genel nesnede |

"Kısmi" kalan üç madde `docs/SONRAKI-ADIMLAR.md`'ye yazıldı; hiçbiri kullanıcıyı engellemiyor.
