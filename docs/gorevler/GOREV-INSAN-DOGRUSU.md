# GÖREV: "Doğru söyleyen insanı hatalı gösterme" (Ekrem, 06.12.2026; K-082)

Rapor ve bütün metinler Türkçe. Soru sorma; belirsizlikte makul yorumu seç, DEVIR'e "varsayım" yaz, devam et.

## 0. Sorun (Ekrem'in gerçek kullanımı)

Korist doğru söylese de insan sesi robot gibi mutlak perde ve tam zamanlama tutturamadığı için uygulama sürekli kırmızı
gösteriyor: Söyle'nin canlı göstergesinde, Söyle sonucunda ve Kontrol'de. Bu, uygulamanın asıl amacını boşa çıkarıyor ve
şu an EN ÖNEMLİ ürün sorunu. v5.0 da buna bağlı: Kontrol aynı çekirdeği kullanıyor.

## 1. Karar ve değişmezler

- ±25 cent tolerans DEĞİŞMEZ; kırmızı eşiği (hataCent) DEĞİŞMEZ. Değişen, toleransın NEYE uygulandığı: anlık kareye
  değil, notanın KULAĞA GELEN (algısal) perdesine ve müzikal zamanına.
- Hata yakalama ölçütleri aynen: A2 ≥ %99; gerçek hatalar (yarım ses, tam ses, oktav, yanlış nota, belirgin pes/tiz)
  yakalanmaya devam eder. "Doğruyu doğru saymak" "yanlışı doğru saymak" pahasına olmaz.
- Y-1: hedef notaya bakarak "ses yoksa ölçme" yok; algısal perde hedeften bağımsız kestirilir, sonra hedefle karşılaştırılır.
- R-3: belirsizlik gri, asla kırmızı. Ama gri bir kaçış kapısı değildir: değerlendirilemeyen ≤ %10.
- İddia = ölçüm; ön-kayıt; eğitim/dışarıda tutulan yarı (ESER bazında bölme, aynı eser iki yarıda olmaz); test kümesi bir kez.
- Gerçek ses ile sentetik çelişirse GERÇEK kazanır.
- Ağ yok (uygulama), telif: gerçek kayıtlar ve indirilen veri kümeleri testdata-ozel'de, REPOYA ve GitHub'a girmez.

## 2. Repo teşhisi (moderatör; doğrula)

- Sentetik korist robot gibi: OrnekSoyleyis vibratosu 5,5 Hz ±15 c (insanda ±50–100 c); kayarak giriş yok ya da çok az;
  akort kayması yok; zamanlama neredeyse kusursuz. Haksız ceza ölçümleri bu yüzden iyimser (X5'te sentetik gerçeğe göre
  ~25 kat iyimserdi; Kızılcık Bas gerçek kayıtta +25 → +50 c akort kayması görüldü).
- Scoring'de insan sesine yönelik ayarlar var ama VARSAYILAN KAPALI: vibratoOrtalama = false, portamentoPay = 0.
- Kırmızı eşiği ~57 c (25 × 80/35); kayarak giriş, vibrato tepesi, komşu nota kareleri ve canlı göstergenin anlık kararı
  bu eşiği kolayca aşar.

## 3. Tanımlar (MIMARI'ye ve SOZLUK'e yaz)

- **Algısal nota perdesi:** notanın SABİTLENME noktasından bırakılma noktasına kadar, vibratonun tam döngüleri üzerinden
  ağırlıklı ortalama perde (kulak vibratolu sesin ortalamasını duyar).
- **Sabitlenme noktası:** kayarak girişin bittiği an; sabit yüzdeyle değil, perde eğrisinin eğimi/kararlılığıyla uyarlamalı
  bulunur (üst sınır: notanın %40'ı ya da 250 ms; aşarsa nota "kayarak söylendi" olarak ayrıca değerlendirilir, kırmızı
  ancak oturduğu perde de yanlışsa).
- **Nota çekirdeği:** sabitlenme → bırakılma arası; çekirdek < 2–3 güvenilir kare ise gri.
- **Müzikal zaman penceresi:** notanın yazılı yeri ± Δ, Δ tempoya göre (ör. max(120 ms, 1/8 vuruş)), yerel hizalamayla
  aranır; geç/erken giriş komşu notanın karelerini bu notaya TAŞIMAZ.
- **Akort kayması:** tüm kaydın ya da bölümün yavaş genel sapması; nota nota kırmızı üretmez, ayrıca bildirilir.

## 4. Veri: "insan doğrusu" külliyatı

### 4.1 Gerçek insan sesi (öncelik)
a) Açık, notalı ya da f0 etiketli koro/şarkı veri kümeleri: Dagstuhl ChoirSet (CC BY 4.0), Choral Singing Dataset (UPF),
   ESMUC Choir Dataset ve lisansı uygun benzerleri. Her biri için: lisans, içerik (parti, şarkıcı düzeyi, eşlik), etiket
   kalitesi, boyut. Profesyonel olmayan/koro şarkıcısı içerenler öncelikli. İndirilemiyorsa nedenini yaz, sonraki adaya geç.
b) Ekrem'in "doğru söyledim" dediği kendi kayıtları (gelirse) ve hocanın referans kayıtları (eğitimli ses; ayrı satır).
c) Etiket: notayla hizalanmış, "doğru söylenmiş" kabul edilen notalar; şüpheli notalar (gerçekten pes/tiz) etiket dışı ya
   da "gerçek hata" olarak ayrı. Etiketleme yöntemi ve kaynağı VERI-ENVANTERI'ne.

### 4.2 İnsan parametrelerinin ölçümü (4.1'den, uydurma yok)
Vibrato hızı ve genliği (parti parti), kayarak giriş süresi ve derinliği (alttan/üstten), nota sonu düşüşü, akort kayması
(eşlikli/eşliksiz), zamanlama sapması dağılımı (giriş, bitiş), ünsüzle başlayan hecelerde ünlü gecikmesi, nefes boşlukları,
legato/melizma geçişleri, bas aralığında perde kararsızlığı. Tablo: ortanca, p90, p95.

### 4.3 İnsanlaştırılmış sentetik korist
OrnekSoyleyis yerine yeni üreteç; eski üreteç bayt bayt korunur. 4.2'deki dağılımlardan örnekleme; dört parti; tempo
60–176; hızlı pasaj, legato, melizma; telefon mikrofonu, oda yankısı, m4a/opus. Doğru eşi + eklenen hata eşi (yarım ses,
tam ses, oktav, yanlış nota, pes/tiz 50/100/200 c, eksik/fazla nota).

### 4.4 Bölmeler
Eser bazında eğitim / dışarıda tutulan / test (test bir kez). Gerçek kümeler ayrı satır.

## 5. Teşhis (önce; 2–3 saat; ölçüt değil)

- Mevcut motorla insan doğrusu kümesinde (gerçek + insanlaştırılmış) her kırmızı notayı NEDENE ata: kayarak giriş, vibrato
  tepesi, akort kayması, zamanlama/hizalama (komşu nota kareleri), oktav kararı, ünsüz/sessiz kare, perde kestirim hatası
  (YIN/SwiftF0), kısa nota, bas aralığı. Parti parti (Bas ayrı), tempo ve nota süresi dilimleri.
- Canlı gösterge: doğru söyleyişte dakikadaki kırmızı yanıp sönme sayısı ve nedenleri.
- Tabloyu DEVIR'e ve Ekrem'e 5 satır sade özetle.

## 6. Yöntemler

Ön-kayıt ölçümden önce; AYNI ANDA alt ajanlarda; ağır iş kilidi aynen.

- **A) Algısal perde:** sabitlenme noktası (uyarlamalı) + vibrato döngüsü ortalaması + çekirdek; vibratoOrtalama ve
  portamentoPay bu çerçevede yeniden ölçülür ya da yerini alır.
- **B) Zaman penceresi:** nota başına tempoya bağlı ±Δ yerel hizalama; zamanlama perde kırmızısı üretmez; komşu nota
  karesi taşınmaz (X5 hızlı nota ve zincirleme bulgularıyla birlikte).
- **C) Akort kayması:** yavaş kayma kestirimi (mevcut A1 akort ızgarası ile birlikte), notalar kaymaya göre değerlendirilir;
  kayma ayrıca raporlanır. Eşlikli Söyle'de kayma sınırlı (eşliğe göre mutlak perde önemli): sınırı ölçerek belirle,
  ön-kayda yaz.
- **D) Canlı gösterge:** anlık kare yerine kısa süreli algısal perde (ör. 150–250 ms kayan pencere); kırmızı yalnız sapma
  ≥ 200 ms sürerse (histerezis); kayarak girişte ve sabitlenme öncesinde kırmızı yok; kesin sonuç Söyle sonrası analizden.
- **E) Bas aralığı:** A1 ve X5 Bas bulguları bu çerçevede yeniden; bas aralığında perde kestirimi güveni düşükse gri.
- **F) Birleşim:** tutan yöntemlerin birleşimi ayrıca ölçülür.

Her yöntem: YASAKLI farkı önceden yazılır; eğitim yarısında seçilir, dışarıda tutulan yarıda karar; gerçek kümede ayrı satır.

## 7. Ölçütler (DoD; insan doğrusu kümesi ana satır)

- Haksız kırmızı nota ≤ %5, HER PARTİDE ayrı (Bas dahil); gerçek insan kümesinde de.
- Canlı göstergede doğru söyleyişte kırmızı yanıp sönme ≤ 1/dakika.
- Hata yakalama (insanlaştırılmış + eklenen hata) ≥ %98; A2 ≥ %99 gerilemez; oktav ve yarım ses hatası ayrı satır.
- Değerlendirilemeyen ≤ %10 (her parti).
- Hızlı nota (< 150 ms) satırı ayrıca (X5 ölçütleri).
- Söyle ve Kontrol aynı çekirdek; Android + web; v4/v5 bütün ölçütleri gerilemez (tam_olcum.sh).
- Önce/sonra her satırda; değerlendirilemeyen artarak iyileşme olmaz.

## 8. Ürüne alma

- Tutan yöntem önce kapalı bayrakla, ölçüm + tam gerileme yeşilse varsayılan. Söyle canlı gösterge, Söyle sonucu ve
  Kontrol aynı anda güncellenir.
- Arayüzde yeni ekran yok; yalnız davranış: daha az haksız kırmızı, akort kayması varsa sonuçta tek satırlık bilgi.
- Cihaz testleri: CIHAZ-KONTROL'e S25+ adımları: "bildiğin bir eseri normal söyleyişinle söyle; doğru söylediğin yerler
  kırmızı olmamalı; bilerek yarım ses pes söyle, kırmızı olmalı."

## 9. Sıra, paralellik, takvim

- Bu iş şu an BÜTÜN işlerin önünde. v4.2/v4.3 alt ajanlarda sürebilir; ağır iş kilidi aynen (en fazla 2 ağır iş).
- Sıra: (1) veri kümesi araştırması + indirme ve insan parametreleri ölçümü (alt ajan) ∥ teşhis tablosu (ana oturum),
  (2) A–E paralel, (3) birleşim + tam ölçüm, (4) önizleme.
- Her ölçülen iyileşme önizleme olur; Ekrem'e 6 satırlık sade özet + S25+ adımları.
- Takvim: gerçek sürelere göre iyimser/kötümser; turu bitirme; limit durdurursa açılınca kaldığın yerden.

## 10. Rapor (her kilometre taşında, DEVIR'in en üstünde)

- Önce → sonra tablosu (haksız kırmızı her parti, canlı yanıp sönme, yakalama, değerlendirilemeyen), gerçek ve sentetik ayrı.
- Ne denendi, ne tuttu, ne YASAKLI'ya girdi.
- Ekrem'den tek satırlık istek varsa (ör. "doğru söylediğin 2–3 kayıt").
