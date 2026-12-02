# GÖREV 5: Bütün teknik eksikleri kapat (v2.6)

> Önceki görev belgelerindeki bütün kurallar geçerli: 0 TL, telif, KVKK, AGPL, uyum kontrolü, humanizer ve TASARIM §3, ölçmeden iddia yok, ölçütü gevşetme yok, main'e force-push yok.
> **Kapsam: yalnız teknik eksikler.** Arayüz yeniden tasarımı ya da yeni özellik yok. Bir eksiği düzeltmek arayüzde küçük bir değişiklik gerektiriyorsa (ör. yanlış gösterge) yalnız o kadarını yap.
> Bu belgeyi `docs/GOREV-5.md` olarak ekle. Çıkış noktası: `main` = v2.5.222.

---

## 0. Önce (15 dk)
1. **PROGRESS.md'yi bu görevin DoD'u (§3) ile yeniden başlat.** Durum tablosu hâlâ Görev 3'ünkünü gösteriyor; `durum_tablosu.py` bu görevin ölçütlerini üretsin.
2. **"G5 başlangıç" ölçümü:** `tam_olcum.sh` + `g4-puanlama` ölçümlerini v2.5.222 üzerinde bir kez çalıştır. Her maddeyi bu başlangıca göre ölç.
3. **Bu belgedeki her T maddesi için** önce kanıtı yeniden üret (sayı ya da test), sonra düzelt. Eksiklik yeniden üretilemiyorsa "kapandı, kanıt: …" yaz ve geç.

---

## 1. Eksikler, kök neden hipotezi ve çözüm

### Puanlama ve perde ölçer

**T1: Arka planda öbür partiler duyulan kayıtlarda ölçer kayıyor.**
- **Kanıt:** Kızılcıklar Soprano'da ölçer titremesi std 261 cent, Bas'ta 28 cent; ±25'te haksız ceza %27,6 ve %23,4; puan 61 ve 66 (`g4-puanlama.json`).
- **Çözüm: hedef bilgili, çok perdeli tahmin.**
  - Her nota için aday perdeler: hedef ±1 yarım ses ve ±12.
  - Notadan bilinen **öbür partilerin o andaki perdelerini** maskele: harmonikleri çakışan bantlar hesaba katılmaz.
  - Kalan harmoniklerden her aday için salience hesapla (CQT ya da Basic Pitch çok perdeli çıktısı).
  - Hedef parti ile başka bir partinin aynı perdede ya da oktavda olduğu notalar "değerlendirilemedi" sayılır ve puana katılmaz.
  - Bu yöntem hem kulaklık modunda hem eşliksiz modda kullanılsın; tek ses kayıtlarda bugünkü YIN yolu ile sonucu karşılaştır. Bisiklet gerilememeli.
- **Kabul:** Kızılcıklar Soprano ve Bas'ta ölçer std ≤ 15 cent. ±25'te doğrulanmış notalarda haksız ceza ≤ %5; değerlendirilemeyen nota oranı ayrıca raporlanır ve ≤ %20. Hedef tutmazsa ENGEL yazılır; en iyi değer ve kalan hata sınıflandırması raporlanır.

**T2: Hata yakalama %98,5 (≥ 80 c, ±25).**
- Kaçan 8 durumu (546'da) tek tek sınıflandır: birim birleştirme bir hatayı yutuyor mu, merkez perde aykırı değer atımı mı, ölçer, hizalama?
- **Kabul:** ≥ %99 (asıl tanımla; 10 cent pay yalnız bilgi sütunu).

**T3: Ölçü puanları 0 ya da 100 çıkıyor.**
- Sonuç ekranı görüntüsünde ölçüler yalnız 0 veya 100. Ekran görüntüsü örnek bir oturumdan mı, gerçek davranış mı? Gerçek bir oturumla doğrula.
- Ölçü puanı, o ölçüdeki puanlama birimlerinin **süre ağırlıklı** ortalaması olmalı. Kısmi ve sarı notalar ara değer üretmeli.
- **Kabul:** Birim testi. Bir ölçüde 1 kırmızı + 3 yeşil nota varsa ölçü puanı 0 ile 100 arasında, süre ağırlıklı.

**T4: Canlı göstergede tutarsız referans.**
- Görüntüde "Hedef Mi5 · Sen Fa5 · +60 cent". Cent Mi5'e göre hesaplanıyor, nota adı ise en yakın notadan geliyor.
- Gösterilen nota adı ile cent aynı referansa bağlansın: hedefe göre sapma ("Mi5'ten 60 cent tiz"). En yakın nota hedeften farklıysa ayrıca "(Fa5'e yakın)".
- **Kabul:** Birim testi; Android ve web aynı fonksiyonu kullanır (KMP).

**T5: "Zor yerleri çalış" önerisi 100 alan ölçüleri kapsıyor.**
- Görüntüde 3 ve 6'yı (0 puan) kapsayan öneri 4 ve 5'i (100 puan) de içine alıyor.
- **Algoritma:** Eşiğin altındaki ölçüleri en fazla 2 ölçülük döngülere grupla, en düşük puanlılardan başla, en fazla 3 öneri ver.
- **Kabul:** Birim testi.

**T6: Tavsiye metni toleransla çelişiyor.**
- ±25 içinde kalan 15 centlik bir eğilim için "Sesi biraz gevşet" deniyor.
- Tavsiye yalnız eğilim ≥ 15 cent **ve** sarı ya da kırmızı nota oranı ≥ %30 olduğunda verilsin. Metin bilgi versin: "Notaların çoğunda biraz tiz kalıyorsun."
- **Kabul:** Birim testi.

### Hizalama ve tempo

**T7: J'entends'te tempo sıçramaları sıfırlanmadı (3–7 kaldı).**
- **Kök neden (Görev 3'te ölçülmüştü):** Kaydın başında ve sonunda notada olmayan bölümler var (giriş, kuyruk). Bunlar serbest sıçramayla rastgele ölçülere bağlanıyor.
- **Çözüm:** Hizalama grafiğine "notada yok" durumları ekle: başta ve sonda ekleme (insertion) durumları, bölüm sınırlarında cezalı "kayıt notadan sapıyor" durumu. Bu durumlara düşen kayıt bölümü hiçbir ölçüye bağlanmaz ve güvensiz sayılır.
- **Kabul:** Bütün kayıtlarda ardışık ölçüler arası > ×1,4 sıçrama = 0. Ölçü yolu örtüşmesi ve Bisiklet gerilemez.

**T8: Hizalama güveni hedefin sınırında.**
- **Kanıt:** Çapraz doğrulamada %1,07 (hedef ≤ %1). Gerçekte yanlış hizalanmış 13 ölçünün 5'i "güvenilir" sayılıyor. Güvenilir ölçü oranı %74,2.
- **Çözüm:**
  - Özellik ekle: yerel f0-nota uyumu, T7'deki "notada yok" olasılığı, komşu ölçü tutarlılığı.
  - Etiketli veriyi büyüt: §T9'daki doğru veriden ve hakemden yeni etiketler.
  - Eşiği çapraz doğrulamayla seç.
- **Kabul:** Çapraz doğrulamada ≤ %1 ve güvenilir ölçü oranı ≥ %85.

**T9: Tempo için doğru veri yetersiz ve seçim yanlılığı var.**
- **Kanıt:** 9 kayıtta 150'den az güvenilir başlangıç. Yalnız "perdesi baskın" notalar ölçülüyor. %95 hata 198/315 ms, kaçırma %3,5/%5,4.
- **Çözüm:**
  - GOREV-3-EK §1.2'deki **f0 değişimi ile başlangıç** yöntemini (legato geçişler için) gerçekten ekle; bugün yalnız enerji temelli iki yöntem var.
  - Üç yöntemin uyuşmadığı notalardan her kayıtta rastgele 30 tanesini spektrogram, f0 ve nota görseliyle **kendin** karara bağla ve etiketle.
  - "Perde baskınlığı" filtresiyle elenen notaların oranını raporla. Elenen notalardan bir örneklem de görsel olarak doğrulanıp ölçüme girsin; yanlılık ölçülsün.
- **Kabul:** Her kayıtta ≥ 150 başlangıç. Tek parti ve tutti için medyan ≤ 60 ms, %95 ≤ 150 ms, kaçırma ≤ %2; güven aralığı hedefin içinde. Tutmazsa kalan hataların sınıflandırmasıyla ENGEL.

### Nota okuma (OMR)

**T10: homr'un bağ çıktısı (`out_slurs`) kullanılmıyor.**
- Puanlama aynı perdeli ardışık notaları birleştiriyor, ama bağ bilgisi yok. Bu yüzden notada iki ayrı atak olarak yazılmış aynı perdeli notalar da birleşiyor; nota şeridi ve MusicXML dışa aktarımında bağ görünmüyor.
- **Çözüm:** Çıktının sözlüğünü bul, bağları modele ekle. Puanlamada "aynı perdeli ardışık = birleştir" kuralını yalnız bağ/legato kanıtı varsa uygula.
- **Kabul:** Gerçek eserlerde bağ doğruluğu ölçülür (hakemle). Puanlama ölçütleri (T1–T2, Bisiklet) gerilemez.

**T11: PDF'ten şarkı sözü okunmuyor; bu yüzden melizma birimleri oluşmuyor.**
- **Çözüm:**
  - Portelerin altındaki söz şeridini OCR ile oku (Tesseract `tur` + `ita`/`fra`/`lat`).
  - Heceleri tire ve boşluklarla ayır, notaların x konumlarına eşle.
  - Melizma çizgilerini (uzatma çizgisi) bul.
- **Kabul:** Gerçek eserlerde hece–nota eşleme doğruluğu ölçülür (doğru veri: hazırlanmış ölçülerde elle). ≥ %90 ise ürüne bağlanır; değilse deneysel bayrak + ENGEL.

### Testler, altyapı, süreç

**T12: Kararsız WebKit testi** (`oynatici.spec.ts`, deneysel hoparlör). Kök nedeni bul (benzetilmiş odanın yankı süresi, zamanlama) ve testi deterministik yap ya da deneysel modun testini ayrı, zorunlu olmayan bir işe taşı.

**T13: `AppViewModel.kt` 1.099 satır.**
- Önce karakterizasyon testleriyle mevcut davranışı sabitle.
- Sonra ekran başına durum sınıflarına ve ViewModel'lere böl. Davranış değişmesin. Bu işi diğer T maddeleriyle **aynı anda yapma**: en sona bırak.

**T14: Web kök adresi.** `https://iwillcodesomething.github.io/nota-uyumu/` dışarıdan bir denemede hata, `/index.html` başarı verdi. Kök adresin 200 döndüğünü duman testiyle doğrula (son eğik çizgi yönlendirmesi, `404.html`). Kök adres hatalıysa düzelt.

**T15: Belgeler eski.**
- `CIHAZ-TESTI-20DK.md`'ye Eşliksiz söyle, KVKK onayı ve "Kayıttaki tempo, %100" adımlarını ekle.
- `PROGRESS.md`, `GERCEK-TEST-SONUCLARI.md` ve `UYUM.md`'yi bu görevin sonuçlarıyla güncelle.

**T16: Git geçmişindeki telif riski (Ekrem kararı gerekiyor).**
- Kaynağı belgesiz gerçek nota fotoğrafı (`fotograf.jpg`) depodan çıkarıldı, ama geçmişte duruyor; repo herkese açık.
- Geçmişten silmek için tek seferlik bir geçmiş yeniden yazımı gerekir: kural seti geçici olarak kapatılır, `git filter-repo` çalıştırılır, force-push yapılır, kural seti yeniden açılır.
- Bunu **yapma**. Adımları, riskleri (açık PR'lar, çatallar, eski etiketler) ve süreyi PROGRESS.md'de "EKREM'İN KARARI GEREKİYOR"a yaz. Onay gelirse uygula.

---

## 2. Kapsam dışı (önceki kararlar)
- Hoparlörle puanlama (K-024: deneysel bayrakta kalır)
- iPhone'da PDF okuma (Ekrem: "çalışan tekerleğe çomak sokmayalım")
- Arayüz yeniden tasarımı

## 3. Definition of Done (v2.6)

| # | Ölçüt | Hedef |
|---|---|---|
| T1 | Arka planlı kayıtta ölçer | std ≤ 15 c; ±25 haksız ceza ≤ %5; değerlendirilemeyen ≤ %20; Bisiklet gerilemez |
| T2 | Hata yakalama ≥ 80 c | ≥ %99 |
| T3 | Ölçü puanı | Süre ağırlıklı; birim testi |
| T4 | Gösterge referansı | Tek referans; birim testi; Android = web |
| T5 | Zor yerler | ≤ 2 ölçülük döngüler, 100 alan dahil değil; birim testi |
| T6 | Tavsiye kuralı | Eşik koşullu; birim testi |
| T7 | Tempo sıçraması | 0 (bütün kayıtlar) |
| T8 | Hizalama güveni | CV ≤ %1, güvenilir ≥ %85 |
| T9 | Tempo | ≥ 150 başlangıç/kayıt; medyan ≤ 60, %95 ≤ 150 ms, kaçırma ≤ %2; yanlılık raporlu |
| T10 | Bağ çıktısı | Modelde; doğruluk ölçülmüş; gerileme yok |
| T11 | Şarkı sözü OCR | Eşleme ≥ %90 ise üründe, değilse deneysel + ENGEL |
| T12 | WebKit testi | Kararlı (art arda 10 çalıştırmada yeşil) |
| T13 | AppViewModel | Bölünmüş; davranış testleri yeşil |
| T14 | Web kök adres | 200, duman testli |
| T15 | Belgeler | Güncel |
| T16 | Telif geçmişi | Karar notu hazır (uygulama Ekrem onayına bağlı) |
| — | Gerileme | `tam_olcum.sh` yeşil; önceki hiçbir ölçüt gerilemedi |

## 4. Paralel düzen ve hız
En fazla 3 alt ajan, dosya sahipliğine uy:
- **Ana oturum:** T1, T2 (perde ölçer, `Scoring`, `Pitch*`, `Yin`)
- **Alt ajan A:** T7, T8, T9 (`ScoreAligner`, güven, tempo doğru veri betikleri)
- **Alt ajan B:** T3, T4, T5, T6, T12, T14 (sonuç ve gösterge mantığı KMP'de, web testleri, Pages)
- **Alt ajan C:** T10, T11 (OMR: `HomrModel`, `OmrScoreBuilder`, OCR)
- **Sonra, tek başına:** T13, T15, T16 notu

Ara denemelerde hızlı alt küme ve önbellek kullan; tam ölçümü ve emülatör testini birleştirmeden önce bir kez çalıştır. CI'ı bekleme. PR'ı uyum ve testler yeşilse kendin birleştir. Limit hatırlatıcısını kur. Bir sorun 3 denemede çözülmezse ENGEL yaz, kanıtla ve devam et.

## 5. Son rapor (Ekrem'e, en fazla 12 satır, sade Türkçe)
- Her T maddesi için tek satır: çözüldü (önce → sonra sayısı) ya da ENGEL (neden)
- APK ve web linkleri
- T16 için vermem gereken karar
