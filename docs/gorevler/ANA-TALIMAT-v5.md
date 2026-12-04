# ANA TALİMAT — v4.1 + v5 EN HIZLI BİTİŞ (Ekrem, 04.12.2026)

> Kararlar: K-060 (bu belge, önceki dağınık talimatların yerine), K-061 (X5 ENGEL kaldırıldı, üç aile paralel),
> K-062 (sıra v4.1 → v5 → v4.2 → v4.3 → v6, v5 paralel başlar), K-063 (X5 süresince alt ajan ≤ 5),
> K-064 (ölçüm hızlandırma; gerçek kayıt GitHub'a asla). Özetlemeden sonra ilk iş: bu belge + DEVIR, "SIRADAKİ 3 ADIM".

Bu metin önceki dağınık talimatların (hız, sürekli geliştirme, sıra, takvim, ölçüm hızlandırma) yerine geçer ve hepsini
kapsar. docs/gorevler/ANA-TALIMAT-v5.md olarak kaydet; kararları KARARLAR'a SIRADAKİ BOŞ K numaralarıyla işle (çakışma
olmasın). Rapor ve bütün metinler Türkçe. Soru sorma; belirsizlikte en makul yorumu seç, DEVIR'e "varsayım" yaz, devam et.

## 1. DEĞİŞMEZ KURALLAR (çelişkide bunlar kazanır)

- Uygulama ağ çağrısı yapmaz, dış API yok, 0 TL, ses kaydı cihazdan çıkmaz, KVKK açılış onayı.
- R-3: gürültü/belirsizlik asla kırmızı değil, "değerlendirilemedi". R-4: mikrofon kendiliğinden açılmaz. K-024, K-035,
  K-040, K-045 ve diğer bütün KARARLAR geçerli.
- İddia = ölçüm. Önceden kayıt (ön-kayıt) zorunlu. Seçim yalnız eğitim yarısında, karar dışarıda tutulan yarıda; test
  kümesi kilometre taşı başına bir kez. Ölçüt gevşetme yok. YASAKLI farkı yazılmadan aynı yöntem tekrar denenmez.
- Her önce/sonra satırında değerlendirilemeyen oranı; iyileşme değerlendirilemeyeni artırarak geldiyse açıkça yazılır.
- Sentetik ile gerçek kayıt çelişirse gerçek kazanır; kök neden yazılır.
- Telif: gerçek eser/kayıt repoya ve GitHub'a girmez (testdata-ozel).
- main'e doğrudan push ve force-push yok; PR ile, testler yeşilse.
- Test silinmez, atlanmaz, @Ignore edilmez, şartı gevşetilmez.
- Ölçülmemiş ya da ölçütü tutmamış değişiklik ürüne varsayılan olarak girmez; kapalı bayrakla kalır.

## 2. SIRA VE HEDEF TARİHLER

Sıra: v4.1 → v5 Kontrol → v4.2 → v4.3 → v6 … (YOL-HARITASI'nı güncelle). v5, v4.1'in bitmesini BEKLEMEZ; şimdi paralel
başlar.

Hedefler:
- X5 hızlı notalar: 5 Aralık
- v4.1 sürümü (v4.N): 5–6 Aralık
- Kontrol Android ilk önizleme: 6 Aralık
- Kontrol Android tamamı (v5 DoD ölçülmüş): 6 Aralık akşamı – 7 Aralık
- Kontrol web: 8 Aralık
- Sonra v4.2 → v4.3

Her 6 saatte bir DEVIR'in en üstüne: "Hedeflere yetişiyor mu: evet/hayır, hangi madde gecikiyor, neden, yeni tarih".
Gecikme kalite gevşetilerek kapatılmaz.

## 3. X5 — HIZLI NOTALAR: ENGEL KALDIRILDI (en kritik iş)

Ekrem kararı: X5'in gerekçeli ENGEL'i kaldırıldı. Gerekçe: hızlı notada doğru söyleneni hatalı sayma Ekrem'in asıl
gerçek kullanım şikâyeti; bayraklar kapalı olduğu için ürün değişmedi; Kontrol aynı çekirdeği miras alır. Önceki üç tur
aynı yaklaşım ailesinin (kare düzeyi düzeltmeler) varyasyonlarıydı; farklı aileler denenmedi.

X5'i PARALEL çöz: üç yaklaşım ailesini sırayla değil AYNI ANDA, üç ayrı alt ajanda (worktree, Opus, high) dene. Her alt
ajan kendi ailesini ön-kayıtla, eğitim/dışarıda tutulan yarıyla ölçer; ana oturum sonuçları karşılaştırıp kazananı seçer.
Bu sürede v5 arayüz ve külliyat işleri Sonnet alt ajanlarda sürer (en fazla 3 alt ajan kuralı X5 için geçici olarak 5'e
çıkar). Üç aile:
 (1) NOTA DÜZEYİ: X4 (A) nota başı modeliyle (F1 %98,4) nota sınırları; notanın kararlı kısmının tamamından tek perde
     kararı; geçiş bölgesi dışlanır.
 (2) ÖĞRENİLMİŞ KARAR: notanın tamamı + komşu bağlamıyla (komşu notalar, yazılı aralığın yönü) küçük sınıflandırıcı:
     doğru / hatalı / değerlendirilemez. Hedefte ses yoksa ölçmeme yasak (Y-1); bağlam hedefsiz kullanılır.
 (3) KANIT BİRLEŞİMİ: hızlı pasajda SwiftF0 + YIN + Basic Pitch; kanıtlar çelişirse gri.
Her aile için YASAKLI farkı önceden yazılır; Ekrem'in gerçek kayıtlarındaki hızlı pasajlar ayrı rapor (şu an gerçekte
hızlı notada haksız ceza %4,9, Bas %10,4).
Ölçütler aynen: < 150 ms notada haksız ceza ≤ %5; hızlı notada yakalama ≥ %95; değerlendirilemeyen ≤ %10; komşu 3 notada
haksız ceza genelden en fazla 1 puan fazla; A1, A2 (≥ %99), X2–X4 gerilemez.
Kazanan yöntem hem Söyle hem Kontrol çekirdeğine girer. Üç aile de tutmazsa yeni gerekçeli ENGEL; her ailenin dışarıda
tutulan yarıdaki sayılarıyla. X5 bitince alt ajan sayısı yeniden en fazla 3.

## 4. v5 KONTROL — PLAN (ayrıntı: GOREV-v5-KONTROL.md)

Amaç: Korist herhangi bir kaydını (ses kaydedici, WhatsApp sesli mesajı, prova kaydı) verir; nota/PDF ya da hocanın
referans sesine göre ölçü ölçü nerede, neyi, ne kadar yanlış söylediğini görür; o yeri dinler; yalnız o bölümü tekrar
çalışıp yeniden kontrol eder.

Yeniden kullanılacak parçalar (yeniden yazma YOK): X4 (A) nota çıkarma, X4 (B) parti ayırma, X4 (C) parti tanıma (tepe
kanıtı kapalı haliyle), X2 kapısı, A3/A4 yerel hizalama, referans eşleme, OMR, E4 ağır işler, X0 hata paketi, X1
silme/Geri al.
Yeni olanlar: alt dizi hizalama (kısmi kayıtta yer bulma), genel ton ve yavaş kayma, hata türü sınıflaması, Kontrol
arayüzü, tekrar çalış, geçmiş.

Paralel dağılım (v5 kendi dalında: v5-kontrol):
- ANA OTURUM (Opus, high): X5 koordinasyonu + v5 çekirdek F2 (giriş ve format çözme E1 kurallarıyla, alt dizi hizalama,
  genel ton, hata türleri). Çekirdek arayüzünü İLK İŞ olarak sabitle ve MIMARI'ye yaz, ki arayüz işi beklemesin.
- ALT AJAN A (Sonnet; ana model inceler): Android Kontrol sekmesi (F3) BUGÜN sahte veriyle: dosya seç, "Paylaş → Nota
  Uyumu" ile açılış (WhatsApp, ses kaydedici), kaynak seçimi (kitaplık / PDF / referans ses), sonuç ekranı (porte
  yeşil/kırmızı/gri, ölçü ölçü hata listesi, hataya dokunup A/B dinleme, özet, gri yer nedeni).
- ALT AJAN B (Sonnet; ana model inceler): Kontrol külliyatı (F1): sentetik korist kayıtları + eklenen hatalar (perde
  ±50/±100/±200 c, oktav, ritim ±100/±200 ms, eksik/fazladan nota), kısmi kayıtlar (15–60 sn), sabit ve yavaş ton kayması,
  ev gürültüsü, eşlikli prova; dev/test ayrı; ölçüm betikleri.
- ALT AJAN C: önce ölçüm hızlandırma (bölüm 5), sonra tekrar çalış + geçmiş (F5), sonra web Kontrol (F4).
X5'in kazanan yöntemini çekirdeğe ana oturum birleştirir.

v5 DoD (aynen):
- Hata yakalama: nota kaynağıyla ≥ %99, referans sesle ≥ %98 (tür tür ayrı).
- Haksız ceza: temiz ≤ %2; ev gürültüsü ≤ %5; eşlikli prova ≤ %5 (tutmazsa o koşulda puan yok, "eşlik nedeniyle
  güvenilir değil").
- Hatanın doğru ölçüde gösterilmesi ≥ %98; hata türü ≥ %95.
- Kısmi kayıtta doğru yer ≥ %98; bulamazsa "bulamadım", yanlış yer yok.
- Genel ton: notalar topluca kırmızı olmaz; kayma ±10 cent içinde.
- Değerlendirilemeyen ≤ %10 (her koşul ayrı). X5 ölçütleri Kontrol'de de tutar.
- 3 dk kayıt S25+ sınıfında süre ölçülür (hedef ≤ 90 sn).
- Sekiz kullanıcı hikâyesinin hepsi kabul testinden geçer.
- Gerilemez: v4'ün bütün ölçütleri.

## 5. ÖLÇÜM HIZLANDIRMA (sonuç değişmez, süre kısalır)

Teşhis: son 23 saatte 47 ölçüm, toplam 15,8 saat, kuyruk tek sıralı; eşik denemeleri (#29, #31, #39, #41; ~3,3 saat)
aynı hesabı baştan yaptı.
a) Ara sonuç önbelleği (SwiftF0, YIN, mn04 logitleri, nota başı olasılıkları, NMF/ayırma, OMR sayfaları); anahtar = girdi
   özeti + model/kod sürümü + ayar. Kilit: önbellekli ve önbelleksiz çıktı bit bit aynı (OnbellekEsitlikTest + her tam
   ölçümde rastgele 3 parça denetimi). Önbellek için disk sınırı koy (eski sürümlerin girdileri silinir); disk dolarsa
   ölçüm yarıda kalmasın.
b) Eşik/kural taraması tek geçişte, bütün aday ızgarası tek koşuda.
c) Sentetik ölçümler GitHub Actions matrix'te paralel (açık repo, standart koşucular ücretsiz). Kilit: aynı ölçüm bir kez
   hem yerelde hem CI'da; birebir aynı değilse CI ölçümü kullanılmaz. Gerçek kayıtlar ASLA GitHub'a gitmez.
d) Yerelde doğruluk ölçümleri eşzamanlı; süre/hız ölçümleri yalnız makine boşken.
e) CI: Gradle/bağımlılık önbelleği, işler paralel; ağ kaynaklı tutarsızlık (Maven 429) ağ katmanında kökten çözülür; test
   sayısı önce/sonra aynı.
Bitince önce/sonra tablosu: tam X2 ölçümü süresi, eşik taraması süresi, günlük ölçüm kapasitesi, birebir aynılık kanıtı.

## 6. TEK UZUN OTURUM (yeni oturum açılmayacak)

Ekrem bu oturumda devam edecek; testdata-ozel (gerçek kayıtlar, notalar, külliyat, ~5 GB) yalnız bu kapta var.
- Bağlam dolduğunda konuşma özetlenip devam edilir. Özetlemede bilgi kaybolmasın diye kalıcı bilgi her zaman DOSYADA
  olsun: DEVIR, PROGRESS, KARARLAR, OGRENILENLER ve bu ANA TALİMAT. Önemli bir karar ya da ölçüm sonucu yalnız konuşmada
  kalmaz; aynı anda dosyaya yazılır.
- Özetlemeden sonra ilk iş: ANA-TALIMAT-v5.md ve DEVIR'i yeniden oku, "SIRADAKİ 3 ADIM"dan devam et.
- Bağlamı şişirme: uzun günlük, test çıktısı, büyük dosya bağlama dökülmez; dosyaya yazılır, özeti okunur.
- VERİ GÜVENCESİ: docs/hafiza/VERI-ENVANTERI.md oluştur ve güncel tut: testdata-ozel'de ne var, hangisi betikle yeniden
  üretilebilir (sentetik külliyat, önbellek), hangisi yalnız Ekrem'den gelir (gerçek kayıtlar, PDF'ler). Yeniden
  üretilebilenler için tek komutluk yeniden kurulum betiği (scripts/veri_kur.sh) yaz ve bir kez boş dizinde çalıştırıp aynı
  sonucu verdiğini doğrula. Kap kaybolursa Ekrem'e yalnız "şu dosyaları yeniden yükle" listesi kalsın.
- Disk: kullanılan alanı izle; %85'i geçerse önbelleğin eski girdilerini temizle, ölçüm çıktılarını sıkıştır; gerçek
  kayıtlara dokunma.

## 7. BOŞTA KALMA YOK / SÜREKLİ ÇALIŞMA

- Son 23 saatte 5,5 saat boşluk oldu (en büyüğü 2 saat: rapor yazılıp tur bitirildi). İş varken turu BİTİRME. Rapor yazmak
  işi bitirmek değildir; rapordan sonra sıradaki işe geç.
- Ölçümleri arka planda bekle; beklerken başka işe geç. Alt ajanlar ve ölçüm kuyruğu her an dolu.
- Kullanım limiti duraklamasından sonra kaldığın yerden devam et.
- İş seçimi önceliği: (a) CI kırmızısı / önizlemeyi bozan hata, (b) "Bu sonuç yanlış" paketleri ve Ekrem'in gerçek
  kullanım sorunları, (c) X5, (d) v5 kritik yolu, (e) v4.1 kalan DoD, (f) gerileme denetimi, (g) sıradaki sürüm,
  (h) açık ENGEL'lere yeni yöntemle dönüş.
- Limiti verimli kullan: mekanik işler (arayüz kodu, test yazımı, belge, CI) Sonnet alt ajanlarda; algoritma tasarımı,
  ölçüm yorumu ve birleştirme öncesi inceleme Opus'ta.

## 8. KENDİ KENDİNİ DENETLEME (her birleştirmeden önce)

- DoD ölçütü gerçekten tuttu mu; değerlendirilemeyen artarak mı?
- Sentetik ile gerçek çelişiyor mu?
- tam_olcum.sh: hiçbir ölçüt geriledi mi?
- Alt ajanın kodunu ana model satır satır inceledi mi?
- Arayüz metinleri Türkçe ve teknik terimsiz mi?
Şüphe varsa birleştirme; düzelt, yeniden ölç.

## 9. ÖNİZLEME, SÜRÜM VE EKREM'E GÖRÜNÜRLÜK

- Önizleme şartı: CI yeşil + o parçanın DoD ölçümü yapılmış + gerileme yok. Ölçülen her parça beklemeden önizleme olur
  (v4.1.0-deneme.N, v5.0.0-deneme.N).
- Önizleme notunun başında Ekrem için: 6 satır teknik terimsiz özet (önce → sonra), S25+'ta en fazla 5 adım ne denesin,
  gerçek sürelere göre düzeltilmiş iyimser/kötümser tarihler.
- Sürüm: DoD'un hepsi ✓ ya da gerekçeli ENGEL → PR → testler yeşil → birleştir → imzalı APK + web + Türkçe sürüm notu.
- DEVIR'in en üstünde her zaman güncel "EKREM İÇİN ÖZET" (≤ 10 satır).
- Ekrem Kontrol için hata yerleri notlu sesli mesajlar ya da hızlı pasaj kayıtları yüklerse hemen gerçek kayıt raporu
  çıkar.

## 10. NE ZAMAN DURULUR

Yalnız şu durumlarda o iş bekletilir (diğer işler sürer) ve DEVIR'in en üstüne "EKREM'İN KARARI GEREKİYOR" başlığıyla tek
satır soru + önerin yazılır: geri alınamaz işlem; değişmez kurala dokunan değişiklik; ürün davranışını kökten değiştiren
tasarım seçimi. Bunun dışında durma.
