# Nota Uyumu yol haritası: V1–V7 (20.12.2026)

Başlangıç: imzalı Nota Uyumu 5.584 (main) + taslak PR #33 (deneme.585: Kontrol'de kulaklık mikrofonu, kısık yavaş
cümlede gri düzeltmesi K-132). Ekrem'in 5.584 sonrası sözü: "büyük oranda düzeldi ama hâlâ bir şeyler eksik gibi".

Yazılırken mevcut özellikler tarandı (563 metin, `ui/` ekranları) ve zaten olanlar tekrar önerilmedi: zor yerler ve
günlük çalışma planı, tempo basamağı (temiz söyleyince hızlandır), son denemeler ve gelişme, oktav affı, eşliksiz başta
akor, sonuç kartını şefe gönderme, Koro Paketi, Kontrol (herhangi bir kaydı notaya göre denetleme), cihaz kontrolü
sihirbazı, hata paketi ve onu yeniden puanlayan `SahaPaketiTest`.

**Neden V7'de duruyor:** V8 ve sonrası için aklıma gelenler (iPhone/web eşitliği, tablet düzeni, nota okuma kalitesi)
Ekrem'in kullanımında karşılığı olmayan ya da ayrı büyük projeler. Şişirmemek için V7'de durdum.

Ortak kurallar her sürümde geçerli: 0 TL, ağ ve dış API yok, her şey cihazda; doğru söyleyen koristi asla yanlış
saymamak (±25 cent); ürün yöntemi değişirse held-out ölçümden önce ön-kayıt; her sürüm kendi dalında taslak PR; main'e
birleşme ve imzalı sürüm yalnız Ekrem "birleştir" deyince; telefonda denenmeyen hiçbir şey "bitti" sayılmaz.

## Durum (22.12.2026 gecesi)

| Sürüm | Durum |
|---|---|
| V1 | Kod ve testler tamam (yerelde); telefonda denenmedi |
| V2 | Kod ve testler tamam (yerelde); telefonda denenmedi |
| V3 | Held-out ölçütleri tuttu; kod tamam (yerelde); telefonda denenmedi |
| V4 | Kod ve testler tamam (yerelde); telefonda ve WhatsApp'ta denenmedi |
| V5 | Gerçek oda kaydı bekliyor; saha tablosu hazır |
| V6 | İki aday denendi; ikincisi held-out'ta kırmızıyı %3,0 → %1,3 indirdi ama %1 ölçütü tutmadı (Y-250, Y-251); açık |
| V7 | Engelli: K-074 şartı gerçek kayıtlarla ölçülüyor, kayıtlar bu ortamda yok |
| V8 | Kod ve testler tamam (yerelde, 22.12); telefonda denenmedi |
| V9 | Kod ve çekirdek testleri tamam (yerelde, 22.12); Android yalnız CI'da derlenir; telefonda denenmedi |
| V10 | Kod ve çekirdek testleri tamam (yerelde, 23.12); telefonda denenmedi |
| V11 | Kod ve çekirdek testleri tamam (yerelde, 23.12); telefonda denenmedi |
| V12 | Kod ve çekirdek testleri tamam (yerelde, 23.12); telefonda denenmedi |
| V13 | Web'de ses ısınması (yerelde, 23.12); tür denetimi geçti, Playwright yalnız CI'da |
| V14 | Web'de akorda notanı duy (yerelde, 23.12); js testleri yeşil, Playwright yalnız CI'da |
| V15 | Web'de söyleyişini dinle (yerelde, 23.12); js testleri yeşil; tarayıcıda gerçek sesle denenmedi |
| V16 | Web'de ilk notanı bul, zor aralıklar, aralık geçmişi (yerelde, 23.12); js testleri yeşil, Playwright yalnız CI'da |
| V17 | Web'de giriş zamanlaması (yerelde, 23.12); js testleri yeşil; tarayıcıda gerçek sesle denenmedi |
| V18 | Web'de şef için sonuç dosyası (yerelde, 23.12); js testi yeşil; telefonda paylaşım denenmedi |
| V19 | Web çalışma ekranında sözler (yerelde, 23.12); js testi yeşil; ekranda bakılmadı |
| V20 | Web sonuç ekranı uçtan uca testi (V15, V18) (yerelde, 23.12); Playwright yalnız CI'da |
| V21 | Web "İlk notanı bul" penceresinde erişilebilirlik (yerelde, 23.12); axe denetimi yalnız CI'da |
| V22 | Koristler için kılavuza V8–V19 (yerelde, 23.12) |
| V23 | "İlk notanı bul"da geniş vibrato: ölçüldü, aday dev'de ölçütü tutmadı, geri alındı (Y-252) |
| V24 | "İlk notanı bul"da kayarak giriş ölçüldü: her durumda bulunuyor, gecikme ≤ 0,14 sn; değişiklik gerekmedi |
| V25 | "İlk notanı bul"da Bas zayıf temel ölçüldü: temelsiz seste de 10/10, oktav hatası yok; değişiklik gerekmedi |
| V26 | S25+ saha testi listesine V2–V12 adımları (15–23), Ekrem kılavuzuna Koro sonuçları (yalnız belge) |
| V27 | V23'teki ±100 c yanlış "Buldun"un teşhisi: sınırın 5 c dışında ölçüm payı, kural yanlılığı değil (yalnız ölçüm) |
| V28 | Android eser ekranı testi: ısınmada V2, V9, V11 düğmeleri görünür (Robolectric; yerelde derlenmedi, CI'da) |

## V1: gerçek kayıt döngüsü (saha verisi)

- **Ne ekler:** Sonuç ekranındaki "Bu sonuç yanlış" düğmesi geliştirici ayarı gerekmeden herkese görünür. Pencerede tek
  dokunuşla ne yanlış olduğu seçilir: "doğru söyledim, kırmızı çıktı", "yanlış söyledim, yeşil çıktı", "gri kaldı",
  "başka". Seçim pakete (`hata.json` → `sorun`) yazılır; `SahaPaketiTest` paketi bu yönle birlikte raporlar.
  Kitaplık dosyaları bir anda yazılır (geçici dosya + ad değiştirme; Android testindeki yarışın kök nedeni).
- **Neden:** Kalan büyük sorunların hepsi (oda konuşması, gerçek dört partili koro, Bluetooth mikrofon etkisi) gerçek
  kayıt bekliyor. Düğme gizli olduğu için kayıt gelmiyor. Koristin bir dokunuşla "burası yanlış" demesi, sentetikten
  gerçeğe geçişin tek yolu.
- **Doğrulama:** çekirdek testleri (yeni alan gidiş-dönüş, eski paket okunur); Android CI; telefonda bir paket
  hazırlayıp gönderme (Ekrem).
- **Tahmini süre:** 2 saat (tahmin).

## V2: ilk notanı bul

- **Ne ekler:** Eser ekranında "İlk notanı bul": uygulama partinin ilk notasını 2 sn çalar, sonra dinler; ekranda notanın
  adı ve kaç cent tiz/pes olduğu görünür; ±25 cent içinde 1 sn tutunca "Buldun" der. Çalma ve dinleme sırayla olduğu için
  kulaklıksız da çalışır (mikrofon çalınan sesi duymaz).
- **Neden:** Eşliksiz girişte ilk notayı tutturamamak korist için en sık sorun; şu an uygulama yalnız söyledikten sonra
  "pes kaldın" diyor. Partinin ilk notasını bulmak koro provasının başındaki işin aynısı.
- **Doğrulama:** çekirdekte durum makinesi sentetik tonlarla (doğru, 30 cent pes, oktav kayık, sessizlik, gürültü);
  doğru ses 1 sn'de "buldun" olmalı, 30 cent pes olmamalı. Telefonda Bas partisiyle bir deneme (Ekrem).
- **Tahmini süre:** 3 saat (tahmin).

## V3: giriş zamanlaması (erken/geç girdin)

- **Ne ekler:** Sonuç ekranında, susmadan sonra gelen girişlerde (cümle başları) "3. ölçüde geç girdin, yaklaşık 0,3 sn"
  gibi bir satır. Yalnız bilgi: puanı değiştirmez, nota rengini değiştirmez; emin olunmayan girişte hiçbir şey demez.
- **Neden:** Uygulama şu an yalnız perdeye bakıyor. Koroda girişler en az perde kadar önemli ve şefin en çok düzelttiği şey.
- **Doğrulama:** ön-kayıt; sentetik söyleyiş: doğal ±80 ms oynamalı doğru korist girişlerin en çok %1'inde uyarı alır,
  250 ms geç/erken girişlerin en az %90'ı yakalanır; gecikme telafisi hatası ±40 ms iken de tutmalı.
- **Tahmini süre:** 3–4 saat (tahmin).

## V4: şef özeti

- **Ne ekler:** "Sonucumu şefe gönder" sonuç kartının yanına küçük bir sonuç dosyası ekler (puan, parti, ölçü ölçü
  yüzdeler; ses yok). Şef birden çok dosyayı uygulamada açınca parti × ölçü tablosu çıkar: hangi partide hangi ölçüler
  zor, kaç kişi göndermiş. Her şey WhatsApp ile, sunucusuz.
- **Neden:** Koro katmanının en küçük, en işe yarar parçası: şef provadan önce nereye zaman ayıracağını görür.
- **Doğrulama:** çekirdekte dosya gidiş-dönüş, bozuk/yabancı dosya reddi, birleştirme hesabı; telefonda iki sonuç
  dosyasını açma (Ekrem).
- **Tahmini süre:** 3 saat (tahmin).

## V5: oda konuşması kırmızısı

- **Ne ekler:** Odada konuşma varken susan ya da doğru söyleyen koristte çıkan haksız kırmızıyı azaltır (K-124'ün −5 dB
  konuşmada held-out 60–63'te %1,2 artırdığı haksız kırmızı dahil).
- **Neden:** 5.584 sonrası açık kalan en görünür hata. Sentetik konuşma gerçek oda sesini temsil etmiyor (Y-249).
- **Doğrulama:** önce Ekrem'in V1 ile gönderdiği oda kayıtları; ön-kayıt; held-out'ta haksız kırmızı düşmeli, yakalama
  düşmemeli.
- **Tahmini süre:** kayıtlar geldikten sonra 1 gün (tahmin).

## V6: canlı rengin hızı

- **Ne ekler:** Hızlı sözlü bölümde canlı rengin geç ve yanlış yanması (K-125) için canlı ölçerin kendisini hızlandırma.
- **Neden:** K-126 kısa notayı gri bırakarak kırmızıyı %6'dan %1,8'e indirdi ama ölçer hâlâ yavaş; hızlı bölümde canlı
  renk az şey söylüyor.
- **Doğrulama:** ön-kayıt; held-out hızlı sözlü senaryoda doğru söyleyişte kırmızı ≤%1, yanlış nota yakalama aynı.
- **Tahmini süre:** 1–2 gün (tahmin).

## V7: kulaklıksız (hoparlör) mod

- **Ne ekler:** Kulaklık takmadan eşlikle söyleyip güvenilir puan alma.
- **Neden:** Herkesin her provada kulaklığı yok. Şu an hoparlör modu notaların çoğunu "değerlendirilemedi" bırakıyor.
- **Doğrulama:** K-074 şartı (A3 yerel hizalama gerilemesi giderilmeden açılmaz); gerçek cihazda yankı ölçümü.
- **Tahmini süre:** 3–5 gün (tahmin).

## V8: ses ısınması (22.12.2026'da eklendi)

- **Ne ekler:** Kitaplıkta yerleşik "Ses ısınması" eseri: beşli merdiven (1-2-3-4-5-4-3-2-1, dört kez yarım ses yukarı),
  arpej (1-3-5-8-5-3-1, üç kez) ve uzun ses (1 ve 5, dörder vuruş). Dört parti kendi rahat bölgesinde (Soprano C4–D5,
  Alto G3–A4, Tenor C3–D4, Bas G2–A3). Korist partisini seçip Söyle ile her eser gibi söyler: canlı renk, puan, tempo
  basamağı aynen.
- **Neden:** Prova ısınmayla başlar; uygulama şu an ancak eserle çalışıyor. Isınma koristin sesini ve kulağını uygulamayla
  aynı ölçekte ısıtır ve her gün açılacak kısa bir şey verir.
- **Doğrulama:** çekirdek (yapı, aralık, cümle arası nefes, doğru söyleyişte puan ≥ %99); Android kitaplık testi (görünür,
  açılır, silinmez, düzeltilmez). Telefonda Bas partisiyle bir ısınma (Ekrem).

## V9: zor aralıkları çalış (22.12.2026'da eklendi)

- **Ne ekler:** Eser ekranında "Zor aralıkları çalış (N)": partideki büyük sıçramalar (en az 5 yarım ses, arada en çok
  0,6 sn sus; en çok 8, büyükten küçüğe). Her aralıkta uygulama ilk notayı çalar, korist ikinciyi söyler; "İlk notanı bul"
  penceresinin aynı ölçütüyle (±tolerans içinde yaklaşık 1 sn) "Buldun" der. "Sonraki" ile bir sonraki aralığa geçer.
- **Neden:** Koristin en çok kaçırdığı yerler büyük sıçramalar; Söyle'de bunlar bir anda geçiyor. Aralığı tek başına
  çalışmak prova alışkanlığının aynısı. V2'nin dinleme ve karar kuralını kullanır; yeni ölçüm yöntemi yok.
- **Doğrulama:** çekirdek (`ZorAraliklarTest`: sıra, küçük aralık ve uzun sus dışarıda, aynı çift bir kez, akorda tek
  nota); Android CI. Telefonda bir eserin aralıklarıyla deneme (Ekrem).

## V10: söyleyişini dinle (23.12.2026'da eklendi)

- **Ne ekler:** Sonuç ekranında "Söyleyişini dinle": Söyle'de mikrofonun aldığı ses (zaten bellekte, hata paketi için
  tutuluyordu) koriste çalınır; baştaki ve sondaki sessizlik kırpılır, kısık kayıt duyulacak kadar (en çok 8 kat)
  yükseltilir. Yeniden basınca ya da ekrandan çıkınca durur. Ses dosyaya yazılmaz, gönderilmez.
- **Neden:** Koristin kendini dinlemesi, renklerin söylediğini kulakla doğrulamanın en kısa yolu; özellikle "doğru
  söyledim, kırmızı çıktı" anında neyin olduğunu duymak V1'in hata bildirimini de besler.
- **Doğrulama:** çekirdek (`KendiSesiTest`: kırpma, kazanç sınırı, sessiz kayıt); Android ekran testi (`KendiniDinleTest`).
  Telefonda kulaklıkla ve kulaklıksız dinleme (Ekrem).

## V11: akorda notanı duy (23.12.2026'da eklendi)

- **Ne ekler:** Eser ekranında "Akorda notanı duy (N. ölçü)": seçili aralığın ilk akorlu ölçüsünde koristin en uzun
  notası ve o anda öbür partilerin söylediği notalar sırayla çalınır: akorun tamamı, kendi notası öne çıkmış akor, yalnız
  kendi notası. Mikrofon gerekmez, ölçüm yok.
- **Neden:** Korodaki entonasyonun asıl işi kendi notanı akorun içinde duymak; uygulama şimdiye kadar yalnız tek partiyi
  ya da tam eşliği çalıyordu.
- **Doğrulama:** çekirdek (`AkordaNotaTest`: en uzun nota, o anki akor, eşlik hariç, ses sırası ve tepe sınırı).

## Sonraki fikirler (V12 ve sonrası, 23.12.2026)

- **V12 kişisel aralık geçmişi:** yapıldı (aşağıda).
- **V13 web eşitliği:** ilk adım yapıldı (aşağıda: ses ısınması). Android'in V2–V4 ve V8–V12 işleri web'de (V13–V18; V4'te yalnız koristin dosya göndermesi, şef özeti Android'de).
- **Cihazsız iş kalmadı (23.12 sabahı tarama):** 5.584 eksikler listesindeki kalan maddeler gerçek kayıt ya da telefon
  istiyor: oda konuşması (V5), gerçek koro kayıtları, hata yakalama ≥ %99 (UYUM 207), tempo hedefleri (UYUM 209), yanlış
  hizalı ölçü güveni (UYUM 212), taranmış PDF'te tempo işareti (UYUM 186). Bluetooth dar bandı 20.12'de sentetik ölçüldü
  (DURUM.md). Kayma söyleyişi için V6 üçüncü aday yalnız sentetikle denenebilir, ama aynı alanda Y-160…Y-251 arası çok
  sayıda yöntem geri alındı; başarı olasılığı düşük olduğu için başlatılmadı.
- **Bekleyenler:** V5 oda konuşması (gerçek oda kaydı ya da gelen hata paketleri), V7 kulaklıksız mod (K-074 için gerçek
  kayıtlar), V6 (kayma söyleyişini ayrıca ele alan aday ve yeni held-out kümesi 40–43).

## V12: kişisel aralık geçmişi (23.12.2026'da eklendi)

- **Ne ekler:** "Zor aralıkları çalış"ta her denemenin sonucu ("Buldun" ya da süre doldu) eser ve parti başına cihazda
  saklanır. Pencere bir dahaki açılışta zorlanılan aralıkla başlar: zorluk = (bulunamayan + 1) / (deneme + 2); hiç
  denenmemiş aralık ortada, hep bulunan sonda. Sayaç aralık başına 50'de durur.
- **Neden:** Koristin zamanı en çok zorlandığı sıçramaya gitsin; aynı listeyi her seferinde baştan dolaşmasın.
- **Doğrulama:** çekirdek (`AralikGecmisiTest`: sıra, eşitlikte sıra korunur, gidiş-dönüş, bozuk metin, sayaç sınırı);
  Android (`AralikGecmisiTest`: eser ve parti başına saklama).

## V13: web'de ses ısınması (23.12.2026'da eklendi)

- **Ne ekler:** Web kitaplığında "Ses ısınmasını aç": V8'in aynı eseri (çekirdekten, `sesIsinmasiNotasi`) bir kez kitaplığa
  eklenir ve her eser gibi açılır. iPhone kullanan koristler web'den çalışıyor; ısınma onlara da açılır.
- **Doğrulama:** `tests/ses-isinmasi.spec.ts` (Playwright, CI); yerelde TypeScript tür denetimi.

## V14: web'de akorda notanı duy (23.12.2026'da eklendi)

- **Ne ekler:** Eser sayfasında, seçili ölçü aralığının ilk akorlu ölçüsü için "Akorda notanı duy": V11'in aynı sesi
  (akor, kendi notası öne çıkmış akor, tek nota) çekirdekten (`akordaNotaSesi`) üretilir, Web Audio ile çalınır.
- **Doğrulama:** `AkordaNotaWebJsTest` (Kotlin/JS, yeşil), `tests/ses-isinmasi.spec.ts` (Playwright, CI).

## V15: web'de söyleyişini dinle (23.12.2026'da eklendi)

- **Ne ekler:** Sonuç ekranında "Söyleyişini dinle": web'in Söyle oturumunda zaten tuttuğu mikrofon sesi (Söyle sonrası
  ölçüm için, yalnız bellekte) V10'un aynı işlemiyle (`kendiSesiHazirla`: baş/son sessizlik atılır, kısık ses en çok 8 kat
  yükseltilir) çalınır. Ses hiçbir yere yazılmaz; sayfa kapanınca gider. Hoparlör modunda kayıt tutulmadığı için düğme çıkmaz.
- **Doğrulama:** `KendiSesiWebJsTest` (Kotlin/JS, yeşil). Uçtan uca test yok: sahte mikrofonla Söyle oturumu sonucu
  bu ortamda koşturulamıyor; tarayıcıda gerçek sesle denenmedi.

## V16: web'de ilk notanı bul, zor aralıklar ve aralık geçmişi (23.12.2026'da eklendi)

- **Ne ekler:** Eser sayfasında "İlk notanı bul" (V2) ve "Zor aralıkları çalış (n)" (V9). Pencere önce notayı çalar, sonra
  dinler (çalarken gelen mikrofon blokları atılır; kulaklık gerekmez). Karar Android'in aynı çekirdek kodu
  (`IlkNotaDinleyici` → `IlkNotaBulucu`, perde `PerdeBulucu`). Her aralığın sonucu cihazda aralık geçmişine (V12, kv
  deposunda `aralik|eser|parti`) yazılır; en çok kaçırılan aralık listede başa geçer. Ses bellekte işlenir, yazılmaz.
- **Doğrulama:** `IlkNotaWebJsTest` (Kotlin/JS, 5 test, yeşil: doğru ses bulunur, 30 cent pes bulunmaz, geçmiş sırayı
  değiştirir). `tests/ilk-nota.spec.ts` (Playwright, CI; sahte mikrofonlu "Buldun" yalnız masaüstü Chromium'da). Gerçek
  sesle tarayıcıda denenmedi.

## V17: web'de giriş zamanlaması (23.12.2026'da eklendi)

- **Ne ekler:** Web sonuç ekranında V3'ün satırı: "3. ölçüde geç girdin (yaklaşık 0,3 sn)", girişlerin çoğu kaymışsa
  gecikme ayarına yönlendirme. Yalnız bilgi; puanı ve renkleri değiştirmez. Eşliksiz söylemede hesaplanmaz (Android gibi).
  Karar Android'in aynı çekirdek kodu (`Calisma.girisOzeti` → `GirisZamanlamasi.analiz`).
- **Doğrulama:** `GirisOzetiWebJsTest` (Kotlin/JS, yeşil: zamanında söyleyene uyarı yok, 0,3 sn geç giriş bulunur).

## V18: web'de şef için sonuç dosyası (23.12.2026'da eklendi)

- **Ne ekler:** Web sonuç ekranında "Şef için sonuç dosyası gönder": V4'ün aynı dosyası (`nota-uyumu-sonuc`, `.nusonuc`;
  ses ve kişi adı yok) çekirdekte (`Calisma.sonucDosyasi`) üretilir, paylaşım sayfasıyla gönderilir; tarayıcı bu dosyayı
  paylaşamıyorsa indirilir. iPhone'daki koristin sonucu da şefin Android'deki koro özetine girer. Şef özetinin kendisi
  Android'de kalır.
- **Doğrulama:** `SonucDosyasiWebJsTest` (Kotlin/JS, yeşil: dosya Android'in okuyucusu `KoroSonucu.oku` ile okunur).

## V19: web çalışma ekranında sözler (23.12.2026'da eklendi)

- **Ne ekler:** Web'in kayan notalarında her notanın altında hecesi (Android çalışma ekranında zaten var); çalan notanın
  hecesi koyu, diğerleri soluk. Koristler eseri sözleriyle söylüyor; yalnız perde adı yetmiyor.
- **Doğrulama:** `SozlerWebJsTest` (Kotlin/JS, yeşil: sözler notalarla aynı sırada, sözsüz notada boş). Çizim ekranda
  gözle bakılmadı (yerelde tarayıcı yok).

## V20: web sonuç ekranı uçtan uca testi (23.12.2026'da eklendi)

- **Ne ekler:** `tests/sonuc-v20.spec.ts`: sahte mikrofonla zamanında söylenen oturumdan sonra "Söyleyişini dinle" çalar ve
  durur; "Şef için sonuç dosyası" indirilir, dosya Android'in beklediği biçimdedir (`nota-uyumu-sonuc`, sürüm 1, ölçüler,
  ses alanı yok). Ürün kodu değişmedi.
- **Neden:** V15 ve V18 yalnız çekirdek testleriyle doğrulanmıştı; arayüz bağlantısı sınanmıyordu.
- **Doğrulama:** yerelde tarayıcı yok; CI'da koşar (yalnız masaüstü Chromium).

## V21: web "İlk notanı bul" penceresinde erişilebilirlik (23.12.2026'da eklendi)

- **Ne ekler:** İlerleme çubuğuna ad ("Notayı tutma süresi"; ekran okuyucu adsız çubuğu okuyamıyordu), pencereye açıklama
  bağlantısı, çalarken `aria-busy`. `tests/ilk-nota.spec.ts`'e pencere için axe-core denetimi (ciddi ve kritik ihlal yok).
- **Doğrulama:** tür denetimi ve uyum_kontrol yerelde; axe denetimi CI'da.

## V22: koristler için kılavuz (23.12.2026)

`docs/KORISTLER-ICIN.md`'ye (gruba atılan mesaj) ses ısınması, ilk notanı bul, zor aralıklar, akorda notanı duy,
söyleyişini dinle, giriş satırı ve şef dosyası eklendi. Özelliklerle aynı dalda; birlikte birleşir.

## V23: "İlk notanı bul"da geniş vibrato (23.12.2026)

Ölçüm: doğru söyleyen ±80 c vibratoda 51/60, ±100 c'ta 40/60 "Buldun" alıyor (±70 c'a kadar 60/60). Vibrato yumuşatma
adayı doğruyu 60/60'a çıkardı ama ±100 c'ta 30 c yanlış sesi sıfırlamadı; ön-kayıt ölçütü dev'de tutmadı, geri alındı
(Y-252; docs/olcumler/v23-ilk-nota-vibrato-onkayit.md). Sınır belgelendi.
