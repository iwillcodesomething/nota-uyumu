# YENİ SÜRÜM TEMASI: v5 — KONTROL (Ekrem kararı, 04.12.2026)

> Ekrem'in 04.12.2026 talimatı; aynen kaydedildi. Kararlar: K-049 (v5 teması, yol haritası kayması), K-050 (X5 v4.1'de),
> K-051 (Kontrol'de eşlikli kayıt). Rapor Türkçe.

## 0) Önce yapılacak belge işleri

- Bu metni docs/gorevler/GOREV-v5-KONTROL.md olarak kaydet.
- KARARLAR'a yaz:
  - K-049: "Kontrol" yeni bir sürüm temasıdır: v5. v4.1'in parçası değildir. Yol haritası bir kayar: v6 nota okuma,
    v7 pedagoji, v8 koro katmanı, v9 ses, v10 platform, v11 sürüm adayı (koroya gönderim v11). YOL-HARITASI'nı buna
    göre güncelle.
  - K-050: Hızlı nota geçişleri (X5) bir hatadır, v4.1'de çözülür; v5 bu düzeltmenin üzerine kurulur.
- Önizleme etiketi v5 işleri için v5.0.0-deneme.N; sürümler v5.N. Çalışma dalı v5 için ayrı (ör. v5-kontrol), v4 dalı
  bozulmaz.
- Sıra: v4.1'i bitir (X4 C + X5 + kalanı) → v4.2 → v4.3 → v5. İstisna: v5'in araştırma/tasarım işleri (aşağıda F0) v4
  sürerken bir alt ajanda paralel yürüyebilir; ürün kodu v4.3 sonrasına.
- Değişmez kurallar aynen: ağ yok, dış API yok, 0 TL, kayıt cihazdan çıkmaz, KVKK onayı, R-3 (belirsizlik asla kırmızı
  değil), R-4 (mikrofon kendiliğinden açılmaz), telif (gerçek kayıt repoya girmez), iddia = ölçüm, ölçüt gevşetme yok,
  3 yöntem → gerekçeli ENGEL, main'e PR ile.

## A) v4.1'e eklenen hata: X5 — Hızlı nota geçişleri

Sorun (Ekrem): Hızlı geçişlerde (sekizlik/onaltılık diziler, melizma, legato kaymalı geçiş) uygulama notaları
yakalayamıyor, doğru söyleneni hatalı sayıyor ve bu hata komşu notalara taşıyor (zincirleme). Bu yüzden uygulamayla
kayıt almak pratikte zor. İpuçları: OGRENILENLER 6 (150 ms'den kısa nota komşu birime katılıyor), SOZLUK "kısa birim",
F-c kısa birimde yakalamayı %53,6'ya düşürüyor, YIN 46 ms pencere + medyan 5.

### X5.1 Teşhis (ölçüt değil)

- Hızlı pasaj külliyatı (dev/test ayrı): tempo 80–176, nota süresi 60–250 ms; diziler, ardışık sıçramalar, melizma,
  legato kayma, staccato, aynı perdede hızlı tekrar; S/A/T/B, vibratolu/vibratosuz.
- Gerçek kayıtlarda hızlı pasajlar ayrıca işaretlenip raporlanır.
- Süre dilimleri: < 100, 100–150, 150–250, > 250 ms; her dilimde haksız ceza, hata yakalama, değerlendirilemeyen.
- Zincirleme ölçüsü: hızlı notanın iki yanındaki 3'er notada haksız ceza, genel orana göre fark.
- Kök neden tablosu (kare kare karar dalı): pencere, yumuşatma, nota sınırı, hizalama kayması, kısa birim kuralı,
  oktav kararı.

### X5.2 Yöntemler (önceden kayıt; eğitim / dışarıda tutulan yarı)

- a) Nota sınırları ızgaradan değil, X4 (A) nota başı modelinden ve SwiftF0 16 ms karelerinden.
- b) Geçiş bölgesi değerlendirme dışı (ör. min(60 ms, sürenin %25'i)); nota kararlı çekirdeğinden değerlendirilir;
  çekirdek < 2–3 güvenilir kare ise gri.
- c) Zincirleme kesilir: her nota kendi penceresinde, güçlü çapalar arası yerel hizalama (A3/A4); bir notanın kayması
  komşu notanın penceresini kaydıramaz.
- d) F-c kısa birimde yeniden ele alınır; yakalamayı düşürüyorsa kapatılır ya da eşikler dev yarıda yeniden seçilir.
- e) Canlı göstergede kısa notada kırmızı yanıp sönme yok; kesin sonuç Söyle sonrası analizden.

### X5 DoD

- < 150 ms notada haksız ceza ≤ %5 (< 100 ms ayrıca raporlu).
- Hızlı notada hata yakalama (±100/±200 c, oktav; hata kısa birime düşecek biçimde eklenir) ≥ %95.
- Hızlı nota değerlendirilemeyen ≤ %10.
- Zincirleme: komşu 3 notada haksız ceza, genelden en fazla 1 puan yüksek.
- Gerilemez: A1, A2 (≥ %99), X2, X3, X4, temiz kümede haksız ceza.
- Android + web aynı çekirdek. Bitince v4.1 önizlemesi.

## B) v5 — Kontrol: vizyon

Bugün uygulama yalnız "uygulamanın içinde canlı söyle" ile çalışıyor. v5 ile korist HERHANGİ bir kaydıyla çalışabilir:
provada, evde, telefonun ses kaydedicisiyle ya da WhatsApp sesli mesajıyla aldığı kaydı verir; karşılaştırma kaynağını
seçer (nota/PDF ya da hocanın referans sesi); uygulama nerede, neyi, ne kadar yanlış söylediğini gösterir, o yeri
dinletir ve yalnız o bölümü tekrar çalıştırıp yeniden kontrol eder. Uygulama "canlı söyleme aracı"ndan "her kayıtla
çalışan kişisel koç"a dönüşür.

Kullanıcı hikâyeleri (her biri bir kabul testi olacak):

1. Prova sonrası telefonla aldığım kaydı açıp hocanın PDF'ine göre hatalarımı görmek istiyorum.
2. Hocanın gruba attığı Bas kaydına göre, WhatsApp'tan attığım kendi sesli mesajımı kontrol etmek istiyorum.
3. Hocanın kaydı piyanolu/tutti; yalnız benim partime göre kontrol istiyorum.
4. Eserin yalnız ortasını kaydettim; uygulama yerini kendisi bulsun.
5. Eşliksiz söyledim ve hepsi biraz pes; her nota kırmızı olmasın, genel pesliği ayrıca söylesin.
6. Hatalı ölçüye dokunup önce doğrusunu, sonra benimkini duymak istiyorum.
7. Hatalı bölümü yavaşlatıp döngüde çalışıp, yalnız o bölümü yeniden kaydedip ilerlememi görmek istiyorum.
8. Uzun kaydın analizi ekran kapalıyken bitsin, bildirim gelsin.

Kapsam dışı (v5'te yok): koro geneli/şef paneli (v8), puanın başka cihaza gönderilmesi, bulut, ağ üzerinden paylaşım.

## C) v5 — İşlevler

### C1. Giriş: korist kaydı

- Dosyadan seç: m4a/aac, mp3, wav, ogg, opus (WhatsApp), flac, 3gp.
- Android "Paylaş → Nota Uyumu" ile doğrudan açılış (WhatsApp, ses kaydedici, dosya yöneticisi); açılınca "Hangi esere
  göre kontrol edilsin?" sorusu (kitaplıktan seç / PDF ekle / referans ses ekle).
- Web: dosya seç + sürükle bırak.
- Sekmede "Şimdi kaydet": yalnız kayıt, canlı gösterge yok, eşlik isteğe bağlı (kulaklıkla).
- Dosya uygulama alanına kopyalanır, cihazdan çıkmaz; KVKK onayı kapsamında; silme X1 kurallarıyla (onay + Geri al +
  çöp).
- E1: bozuk/alakasız/çok uzun/sessiz dosyada çökme yok, Türkçe ileti; fuzz testine yeni giriş yolları eklenir.

### C2. Karşılaştırma kaynağı

- A) Nota: kitaplıktaki eser ya da yeni PDF/fotoğraf (OMR zinciri, E4 ağır iş). Parti seçimi, alt partiler dahil
  (S1/S2…, X3).
- B) Referans ses:
  - Tek parti: X4 (A) ile notaya çevrilir.
  - Çok partili/piyanolu: X4 (C) partileri tanır, korist partisini seçer, X4 (B) ayırır, sonra notaya çevrilir.
  - İkinci kanıt: ses–ses doğrudan perde eğrisi hizalaması. İki kanıt çelişirse o yer gri, "kaynak belirsiz".
- C) İkisi birlikte: notalar PDF'ten, tempo/form (tekrar, dolap, D.S.) referans sesten.
- Referanstan çıkan notalar PDF'le birlikte verildiyse uyumsuz yerler "notada ve kayıtta farklı" diye ayrıca gösterilir
  (hoca kayıtta notadan farklı söylemiş olabilir; korist hangisine göre değerlendirileceğini seçer, varsayılan: referans
  ses).

### C3. Hizalama

- Kısmi kayıt: eserin herhangi bir yerinden başlayıp biten kayıt; yer kendiliğinden bulunur (alt dizi hizalama).
- Farklı tempo, rubato, durup yeniden başlama, aynı yeri iki kez söyleme, tekrar/dolap farkı.
- Bulamazsa tahmin etmez: "Kaydın eserde nereye denk geldiğini bulamadım, başlangıç ölçüsünü seç."
- Genel ton: sabit pes/tiz söyleme topluca kırmızı yapılmaz; sonuç başında "Genel olarak ~X cent pes söyledin"; notalar
  bu kaymaya göre değerlendirilir. Yavaş kayma (giderek pesleşme) grafikle gösterilir. "Mutlak değerlendirme"
  anahtarıyla kapatılabilir.
- Eşlikli/prova kaydı: X2 kapısı + X4 (B) ile koristin sesi ayrılır. K-024 canlı Söyle içindir; Kontrol'de eşlikli kayıt
  yalnız aşağıdaki haksız ceza ölçütü eşlikli kümede tutarsa puanlanır, tutmazsa puan yerine "eşlik nedeniyle sonuç
  güvenilir değil" uyarısı (KARAR olarak yaz).

### C4. Sonuç ekranı

- Porte görünümü: yeşil / kırmızı / gri; kırmızıda yön ve miktar (pes/tiz; cent ya da "yarım ses").
- Ölçü ölçü sade Türkçe hata listesi; türler: perde (pes/tiz), oktav, ritim (erken/geç giriş, kısa/uzun tutma), eksik
  nota, fazladan nota, kesik/nefes yeri. Örnek: "Ölçü 12–14: 3 nota yarım ses pes." "Ölçü 20: bir vuruş erken girdin."
- Hataya dokun → önce doğrusu (referans ses ya da nota sentezi), sonra koristin kaydı (A/B); tekrar dinle.
- Özet: doğru nota oranı, en çok hata yapılan 3 bölüm, genel ton, ritim sapması.
- Gri yerlerde kısa ve dürüst neden ("bu bölümde ses anlaşılamadı").
- "Bu sonuç yanlış" (X0) Kontrol sonuçlarında da çalışır.

### C5. Tekrar çalış

- Bir ya da birkaç hatalı bölüm seç → "Bu bölümü çalış": Dinle'de döngü, hız (%60/%75/%100, WSOLA), yalnız kendi partin
  ya da partin önde karışım.
- Ardından yalnız o bölümü Söyle'yle ya da yeni kayıtla kontrol et; önce/sonra yan yana.
- Geçmiş: aynı eser için her kontrol cihazda saklanır; bölüm bazında ilerleme; tek tek silinebilir (X1).

### C6. Arka plan ve platform

- Analiz E4 ağır işi: ekran kapalıyken / uygulama kapatılınca sürer, kaldığı adımdan devam eder, bitince bildirim. Söyle
  puanı kuyrukta önde kalır (K-047 c).
- Android ve web (iPhone/Mac) aynı çekirdek; web'de analiz Web Worker'da. Web'de bir yetenek yoksa (ör. çok partili
  tanıma) gerekçesi KARAR ve arayüzde dürüst ileti.
- Modeller APK içinde, ağ yok; APK boyutu yalnız izlenir (K-035). Doğruluğu ölçümle artıran model eklenebilir (EK3).

## D) v5 — Aşamalar (her aşama sonunda önizleme)

- F0 Araştırma ve tasarım (v4 sürerken paralel olabilir): alt dizi hizalama adayları, ses–ses hizalama, genel ton/kayma
  kestirimi, hata türü sınıflaması; lisans/boyut/hız tablosu; ekran akışı taslağı (MIMARI'ye). Kontrol külliyatı
  tasarımı.
- F1 Kontrol külliyatı: sentetik korist kayıtları + eklenen hatalar (perde ±50/±100/±200 c, oktav, ritim ±100/±200 ms,
  eksik/fazla nota), kısmi kayıtlar, sabit ve yavaş ton kayması, ev gürültüsü, eşlikli prova; dev/test ayrı. Gerçek
  kayıtlarla ayrı rapor.
- F2 Çekirdek: giriş + hizalama + değerlendirme + hata sınıflaması (commonMain, Android/web aynı).
- F3 Android Kontrol sekmesi + Paylaş ile açılış + sonuç ekranı.
- F4 Web Kontrol sekmesi.
- F5 Tekrar çalış + geçmiş + A/B dinleme.
- F6 Tam ölçüm, test kümesi bir kez, CIHAZ-KONTROL, sürüm v5.0.

## E) v5 DoD (dışarıda tutulan küme; test kümesi bir kez)

**K-081 (06.12.2026):** kapsam eşliksiz ve kulaklıklı kayıt; referans hoparlördeyken kayıt (K-076) kapsam dışı ve
bu DoD'a girmez. Aşağıdaki ölçütler aynen geçerli.


- Hata yakalama: nota kaynağıyla ≥ %99; referans ses kaynağıyla ≥ %98 (tür tür ayrı).
- Haksız ceza: temiz ≤ %2; ev gürültüsü ≤ %5; eşlikli prova ≤ %5 (tutmazsa o koşulda puan yok, uyarı).
- Hatanın doğru ölçüde gösterilmesi ≥ %98; hata türü doğruluğu ≥ %95.
- Kısmi kayıtta (15–60 sn) doğru yer bulma ≥ %98; bulamadığında yanlış yer yerine "bulamadım".
- Genel ton (±20–100 cent sabit, yavaş kayma): notalar topluca kırmızı olmaz; kayma ±10 cent içinde bildirilir.
- Referans ses → nota uyumu (PDF'e göre) raporlanır.
- Değerlendirilemeyen ≤ %10 (her koşul ayrı).
- Hızlı notalar: X5 ölçütleri Kontrol'de de tutar.
- Süre: 3 dk kayıt S25+ sınıfında ölçülür, raporlanır (hedef ≤ 90 sn); web ayrı.
- Kullanıcı hikâyelerinin 8'i de kabul testiyle geçer.
- Testler: commonTest, Robolectric, cihaz testleri, Playwright; fuzz yeni giriş yolları; ekran görüntüleri gerçek
  zincirden; CIHAZ-KONTROL'e S25+ adımları (WhatsApp sesli mesajı paylaşıp açma, PDF'e göre, referans sese göre,
  piyanolu referansla, hataya dokunup A/B, "Bu bölümü çalış", ekran kapalı analiz).
- Gerilemez: v4'ün bütün ölçütleri (A1, A2, X2, X3, X4, X5, E1–E4).

## F) Çalışma düzeni

- En fazla 3 alt ajan; çekirdek değişiklikleri tek elden birleştirilir. Ölçüm kuyruğu boş kalmasın.
- Her kilometre taşında commit + push; DEVIR + PROGRESS (v5 DoD tablosu durum_tablosu.py ile) güncel.
- Arayüz ayrıntıları Ekrem'e sorulmaz; makul olanı yap, DEVIR'e "varsayım" yaz. Ekrem teknik eksik ister; gereksiz
  özellik ve küçültme istemez.
- Her önizlemede Ekrem'e 6 satırlık teknik terimsiz özet ve S25+'ta adım adım ne deneyeceği.
- Takvim: X5 ve v5 aşamaları için gerçekçi süre ver; v4 bitişini ve v5 aşamalarını DEVIR takviminde güncelle.
