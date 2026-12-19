# Öğrenilenler (süreç ve ortam)

Yöntem dışı, çalışma biçimine ait dersler. Ölçümle geri alınan yöntemler `YASAKLI-YONTEMLER.md`'de.

1. `./gradlew --stop` makinedeki bütün Gradle süreçlerini öldürür; koşan ölçümü de keser. Asla kullanılmaz.
2. Aynı worktree'de iki Gradle aynı anda koşmaz ("Could not write XML test results"). Ölçümler ayrı ölçüm kopyasında
   (`/home/user/g7-olcum`) ve kuyruktan çalışır.
3. Ağır ölçümler ardışık: önce başlangıç ölçümü, sonra tek tek. Alt ajanlar yalnız kod ve hızlı test çalıştırır.
4. Gönderim öncesi kancası (`.githooks/pre-push`) jvmTest + jsTest koşturur. Geçici, testdata-ozel ve yerel modelleri
   olmayan worktree'den gönderimde 2 test düşer; gönderim ana kopyadan yapılır.
5. Ortak test girdilerini (tempo etiketleri vb.) bir alt ajan değiştirmez; yeni etiketler ayrı klasöre yazılır.
6. 150 ms'den kısa notalar komşu birime katılır; kısa birim testleri az ölçümlü (seyrek sesli) notayla kurulur.
7. Her puan/yakalama sonucunun yanında değerlendirilemeyen oranı verilir; o oranı yükselterek gelen iyileşme sayılmaz.
8. Gerçek kayıtlardaki yapay hata ekleme kısa birimlere düşmeyebilir; kısa birim yakalaması ayrı ekleme ile ölçülür.
9. Raporlar Türkçe; Ekrem'e giden ara raporların satır sınırı görev belgesinde yazar (E başına ≤ 6 satır).
10. Uyum kontrolündeki iddia denetimi, ölçüm olmayan sayıyı (eşik, tanım) `<!-- olcum-disi: neden -->` ister.
11. Kap yenilenince ölçüm kopyası (`/home/user/g7-olcum`) da kaybolur; kuyruğa Gradle işi eklemeden önce yeniden kur
    (`git worktree add --detach /home/user/g7-olcum HEAD`, `local.properties` kopyası, `testdata-ozel` bağı). 03.12'de bir
    dev ölçümü ana kopyada koştu ve gönderim kancasının `jvmTest`'iyle aynı anda çalıştı (kural 2'nin ihlali).
12. **Deneme koşusu ölçüm sonucunu ezer (03.12.2026).** `KULLIYAT_DIZIN` ana külliyatı gösterirken `X2_EN_COK=2` ile
    koşulan KulliyatX2Test, 93 parçalık `sonuc/dev/x2.json`'un üzerine 2 parçalık sonucu yazdı (sayılar PROGRESS'te
    korunmuştu). Ayrıca ortam değişkeni Gradle girdisi olmadığından `--rerun` olmadan test hiç koşmayabilir. Kural:
    küçük deneme ya ayrı bir `KULLIYAT_DIZIN` kopyasında ya da `PERDE_KAYNAGI` gibi ayrı çıktı adı veren bir ayarla;
    Gradle'a her zaman `--rerun`.
13. **Kuyruk çalıştırıcısı arka plan süre sınırında ölür (03.12.2026).** Ajanın arka plan komutları en çok 2 saat yaşar;
    çalıştırıcı bu sınırda öldürüldü, #8 (SwiftF0 puan) yarım kaldı ve yeniden eklendi (#9). SwiftF0'lı külliyat ölçümleri
    YIN'in yaklaşık 4 katı sürer (X2: 22,8 → 90,4 dk). Kural: çalıştırıcı `setsid nohup python3 scripts/olcum_kuyrugu.py
    calistir --bekleme-yok >> /tmp/kuyruk-calistir.log 2>&1 < /dev/null &` ile bağımsız başlatılır; bitişi ayrı bir
    bekleme döngüsü izler.

- **testdata-ozel bir önbellektir, kaynak değil (04.12.2026):** 6,1 GB (külliyat 5,4 GB). GitHub'a konmaz: kural 2 (telif;
  gerçek kayıt/PDF de bu klasörde) ve boyut (100 MB dosya sınırı; LFS kotası 1 GB, ücretli = R-1/0 TL'ye aykırı). Sentetik
  kısım betiklerden sabit tohumla bayt bayt yeniden üretilir; yeni kapta bedeli yalnız süre (~1–2 sa üretim + yarım ölçümler).
  Bu yüzden uzun ölçüm zinciri sürerken oturumu yeni sohbete devretmek verimsizdir; aynı oturumda kalınır (bağlam özetlenir).
- **JS IrLinkageError gönderimi durdurabilir (04.12.2026):** birleşmeden sonra eski Kotlin/JS ara çıktıları "No constructor
  found" verdi; `core/build/classes/kotlin/js`, `core/build/kotlin/compile*KotlinJs`, `build/js/packages/nota-uyumu-core-test`
  silinip `:core:jsTest` yeniden koşunca geçti. Kod hatası sanma; önce bu temizliği dene.
- (04.12.2026) Kuyruk çalıştırıcısı `--bekleme-yok` ile kuyruk boşalınca çıkar. Bir iş düşüp yerine yenisi eklenmeden
  önce kuyruk boş kalırsa çalıştırıcı kapanır ve sonradan eklenen işler boşta bekler (#46–#48, ~40 dk). İş ekledikten sonra
  `pgrep -af "olcum_kuyrugu.py calistir"` ile çalıştırıcıyı denetle, yoksa yeniden başlat.
- (04.12.2026) Web testlerinin sahte mikrofonu yalın sinüs çalıyordu; X2 kapısı (mn04) bunu insan sesi saymıyor ve
  %21–84 kapatıyor → puan yok, eser ekranına dönüş (CI 326, 33 kırmızı + 7 oynak). Sınama sesi kapıyla uyumlu olmalı:
  `sahteMikrofon` artık sentetik ünlü (20 harmonik, biçimleyici zarfı) çalıyor; `'konusma'` ve `'sinus'` seçenekleri var.
  Elle koşturulan `web/tests/ekranlar.mjs` ve `erisilebilirlik.mjs` hâlâ sinüs kullanıyor (CI dışı; güncellenecek).
- (04.12) Alt ajan X4 (C) tur 3'te ~9 dk'lık dev ölçümlerini kuyruk dışında kendisi koşturdu (kural 6 ihlali). Sayılar
  resmî kayıt için kuyrukta yeniden ölçülür (#55). Alt ajan görev metnine "ölçüm komutunu döndür, koşturma" açıkça
  yazılmalı; ajan raporunda kuyruk dışı ölçüm varsa ana oturum o sayıları kuyruk sonucu gelene dek ölçüt saymaz.
- (04.12) Robolectric SDK jar'ları Gradle bağımlılığı + `robolectric.offline` ile kapta da koşuyor (önce Maven 429).
  Aynı modülün iki sürümü tek Gradle yapılandırmasında çakışır (yalnız yenisi iner): her SDK ayrı yapılandırma.
- (04.12) Ortak bir fonksiyonun imzası değişince (ör. `Scorer.evaluate`'e parametre) yerel jsTest bayat derlemeyle
  IrLinkageError verir ve pre-push düşer; ikinci kez görüldü. Çare: JS derleme klasörlerini sil (`core/build/classes/kotlin/js`,
  `core/build/compileSync/js`, `build/js/packages/nota-uyumu-core-test`, `core/build/kotlin/compile*KotlinJs`). Kod hatası değil.
- (04.12) Ek worktree'lerde (g7-olcum*, v5-kontrol) `app/src/main/assets/homr/` (git dışı OMR modelleri) yok; `OmrModelTest` kalır ve hem gönderim kancasını hem tam ölçümü (#61) düşürür. Yeni worktree açınca: `ln -s /home/user/nota-uyumu/app/src/main/assets/homr <wt>/app/src/main/assets/homr`.
- (04.12) Ölçüm hızlandırma (v5 §5): üç katman. (a) `OLCUM_ONBELLEK=1` (varsayılan kapalı) SwiftF0, Basic Pitch ve perde izini
  girdi sha256 + kod sürümü (`Onbellek.ASAMA_YOLLARI`: `swiftf0`, `basicpitch`, `cekirdek`) + ayarla `testdata-ozel/onbellek`'e
  yazar; kodlayıcılar ham bit (ActivationStore 8 bite nicemler, bit-aynı değildir, bu yüzden kullanılmadı); `OlcumOnbellekTest`
  bit-aynılığı kilitler. Disk sınırında önce eski sürümler silinir, sığmazsa yazılmaz, disk dolu hatası ölçümü düşürmez.
  Eski `PERDE_ONBELLEK` önbelleği kod sürümü anahtarı taşımaz (kod değişince bayatlar); `OLCUM_ONBELLEK=1` açıkken o yol atlanır.
  Hız kazancı ölçülmedi; ilk koşu (soğuk) aynı süredir, kazanç eşik/kural taramasının tekrar koşularında gelir.
  (b) X5TeshisTest (r) ızgarası zaten tek geçişli: kanıtlar (SwiftF0, YIN, Basic Pitch) kayıt başına bir kez, ızgara yalnız
  `X5Kanit.uygula`. Ürün zincirinin içine kanca eklendi (05.12, Ekrem onaylı madde 1): SwiftF0 `PerdeKestirici`
  (`SoyleSonrasiOlcum.olc/zincir/kapi`'da `swiftF0 =`, varsayılan `PerdeKestirici.SWIFTF0`) ve oktav kanıtlayıcının Basic
  Pitch'i `BasicPitchCalistirici` (`OktavKanitlayici(..., calistirici =)`, varsayılan `BasicPitch.run`) enjeksiyon noktası;
  ürün değişmedi (`UrunKestiriciDenklikTest`: arayüz öncesi altın özet + eski kanıt gövdesiyle bit-aynı). Ölçüm testleri
  (GercekPuanTest, X5TeshisTest, Kulliyat{Puan,X2}Test) `OlcumOnbellek.varsayilan.perdeKestirici` / `basicPitchCalistirici`
  verir; yeni aşama `oktavkanit` (dilim sha256), SwiftF0 mevcut `swiftf0` aşamasını paylaşır. Kazanç çekirdek değişince
  gelir (`cekirdek` perde izi bayatlar, SwiftF0 ve dilim etkinlikleri kalır) ve GercekPuanTest'in hakem güncellemesinde.
  Hız kazancı henüz ölçülmedi: `scripts/onbellek_hiz_olcumu.sh` kuyruktan koşunca buraya yazılacak. (c) `sentetik-olcum.yml`
  yalnız `veri_kur.sh --kucuk` ile sıfırdan üretilen duman külliyatını koşar; resmî ölçüm değildir.
- (04.12) `veri_kur.sh --kucuk` ile üretilen alt küme tam kümeyle dosya dosya kıyaslanabilir ama `bilgi.json` ve külliyat
  `manifest.json` alt küme sayılarına bağlıdır (ses/gravür seçimi karışık sıradaki indekse bakar); kıyasta bunları ayır.
- (06.12) `set -euo pipefail` altındaki betikte `x+="$(find yok-dizin ... | wc -l)"` sessizce çıkış 1 verir (atamanın
  durumu komut yerine koymanın durumudur; pipefail find'ın hatasını taşır). #88 önbellek ölçümünde 45 dk'lık koşu süre
  satırı yazılmadan kayboldu, trap geçici kökü sildi. Sayım ve bilgi amaçlı alt kabuklar `{ ... || true; }` ile korunur;
  ağır ölçüm betiğine kuyruğa koymadan önce eksik girdi/dizin hâlini kısa bir kuru koşuyla dene.
- (06.12) e2, OMR ve tempo külliyat ölçümleri aynı commit'te iki CI koşusu arasında bile farklı çıktı (OMR bağ bulma
  %75,0 / %73,6; tempo tutti p95 618,9 / 617,5; e2 kanıt sayıları ±1). x2, puan, x3c, x5 bit bit aynı. Bu üç ölçütte
  küçük farkları iddia etmeden önce aynı commit'i iki kez koşup gürültü bandını ölç (docs/olcumler/hizlandirma.md).
- (07.12) `KulliyatVeri.planli` tempo haritasını 50 noktada örnekler; fermata ve rit. olan eserlerde nota zamanları
  etiketten 0,1–0,4 sn kayar. Kare düzeyinde (canlı gösterge, zaman penceresi) ölçümlerde bu kayma "haksız kırmızı"
  gibi görünür; K-082 D eğitim yarısında böyle bulundu. Kare/nota zamanına duyarlı her ölçüm `planliKesin(score, etiket)`
  kullanır; eski `planli` yalnız nota düzeyi puan ölçümlerinde kalır (k082-D-onkayit EK 2).
- (07.12) Alt ajan worktree'lerinde `testdata-ozel`, `app/src/main/assets/homr` ve `local.properties` yoktur (git dışı);
  ölçüm ya da `:app` derlemesi gerekiyorsa ana kopyaya simge bağ kur (`scripts/worktree_kur.sh`). Etiket dosyaları yalnız
  söylenen notaları kapsar (40 sn kesim): etiket i ↔ nota i eşlenir, uzunluk eşitliği beklenmez.
- (07.12) 5 saatlik hız sınırı ve kapsayıcı yeniden başlatması alt ajanları düşürür ama worktree ve scratch dosyaları
  kalır; ajanlar `SendMessage` ile kaldığı yerden sürdürülür, yeniden başlatılmaz. Devam zamanlayıcıları yeniden
  başlatmada kaybolabilir: oturum başında `list_triggers` ile doğrula.
- (07.12) `agir_is.sh` kilidi rastgele sıralıdır; 4–5 alt ajan ölçüm koşarken ana oturumun push'u (pre-push testleri)
  15+ dk bekleyebilir. Push'u arka planda başlat, beklerken belge işi yap; önizleme zamanlaması buna göre planlanır.
- (12.12) Yalnız PR koşularında düşen "kararsız" test bir yarıştı: ses bağlamının `statechange` olayı geç işlenince durum
  bayrağı çoktan değişmişti. Olay işleyicisi bayrağa değil, olayın gerçekten bizim isteğimizden mi geldiğine bakmalı;
  yarışı testte belirlenimci üretmek için yavaş adım (burada `resume()`) yapay geciktirilir.
- (13.12) Canlı renk testleri uygulamanın varsayılan zincirini değil eski YIN zincirini taklit ediyordu; asıl sorun
  (SwiftF0 sızıntıyı düzeyden bağımsız ölçüyor) bu yüzden iki tur görünmedi. Ölçüm zinciri, ürünün o anki varsayılan
  ayarlarından (`prefs`, `SessionView`) okunarak kurulmalı. Aynı turda: dev'de tek "öbür parti" vardı ve kural ona göre
  ayarlandı; held-out'taki başka öbür partiler tutmadı. Dev'de karıştırıcı kaynağın (öbür parti, gürültü) da birden çok
  örneği olmalı.
- (13.12) Ön-kayıt tablosunu dolduran grep, test çıktısındaki satır metniyle eşleşmiyordu ("sızıntı rms" / "sızıntısı rms");
  eşleşme olmayınca sıfır sandım ve yanlış adayı dondurdum. Sayım, eşleşen satır sayısını da yazdırmalı (beklenen küme ×
  düzey sayısı); boş sonuç "sıfır" değil "bulunamadı"dır.
- (14.12) Kapının eğitim külliyatı (yalnız ünlüyle söyleyen sentetik korist) üründeki gerçek söyleyişi kapsamıyordu: sözlü
  hızlı söyleyiş, külliyatın "konuşma" sınıfına (kısa ünsüzlü heceler) benziyor. Bir sınıflandırıcıyı ürüne koyarken
  olumsuz sınıfa benzeyen olumlu durumlar (söz, ünsüz, hızlı hece) ayrıca ölçülmeli.
- (14.12) Kare geri getirmek, puanlayıcının genel zaman kayması kestirimini değiştirip başka yerdeki karelerin
  değerlendirilmesini de değiştirir; "konuşmayı kırmızı yapmadı" ölçütü sonuçtan çok mekanizmayla (konuşma bölgesinde
  geri gelen kare) ölçülmeli. Yanlış söylenen nota kendi penceresine sayılırsa kendi geri gelişini engelliyordu.
- (14.12) Canlı renk testleri yalnız 92 vuruş/dk ölçüyordu; 150 vuruş/dk sözlü söyleyişte canlı ölçer 100 ms notada çoğu
  zaman hedefe oturmuyor. Renk kuralıyla kapatılamadı (Y-246); her yeni ölçüm ortamı en hızlı gerçek parçayı da içermeli.
- (14.12) "Ölçer yetişemiyor" sorununda ölçeri düzeltmeden önce üst sınırı ölçmek işe yaradı: sonuç ekranı puanlayıcısı
  aynı karelerle 0 kırmızı veriyordu, demek ki bilgi karelerde var ama 100 ms notada güvenilir karar için yetmiyor. Karar
  verilemeyen yerde gri göstermek, yanlış karar veren karmaşık kuraldan (Y-246) daha iyi tuttu.
- (15.12) "İnsan sesi uzun süre düz kalmaz" varsayımı sentetik vibratosuz söyleyişte bile kırıldı (K-127, Y-247): 53 kare
  12 c içinde kaldı. Gürültüyü sesten ayırırken düzlük gibi ikisinde de görülebilen bir özellik yerine gürültünün kendine
  özgü bir izini (uğultuda şebeke frekansı katı) koşul yapmak held-out'ta tuttu (K-128).

