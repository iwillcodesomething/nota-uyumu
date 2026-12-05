# GÖREV 7: v3.0'dan ileriye: doğruluk, uyum, ürün kalitesi ve nota okumanın genişletilmesi (v3.1 → v3.3)

> **Bağlam.** Çıkış noktası: `main` = v3.0.259 (PR #11). Önceki görev belgelerindeki (`docs/GOREV*.md`) bütün kurallar geçerli:
> - 0 TL; hiçbir ağ çağrısı yok; dış API'ye bağımlılık yok,
> - telif: gerçek eser, kayıt ve görseller asla commit edilmez,
> - KVKK, AGPL ve uyum kontrolü,
> - humanizer ve TASARIM §3,
> - ölçmeden iddia yok; ölçütü gevşetme yok; iyileştirmeyen değişikliği geri al,
> - main'e force-push yok, değişiklik yalnız PR ile,
> - bana yazılan her şey Türkçe.
>
> Bu belgeyi `docs/GOREV-7.md` olarak ekle.
>
> **Teslim biçimi: üç ara sürüm.** Bu görev tek parça değil, üç kilometre taşı olarak teslim edilir. Her biri kendi PR'ı, ölçümü ve sürümüyle:
> - **v3.1, "Doğruluk ve uyum":** §2, §3, §4
> - **v3.2, "Ürün kalitesi":** §5, §6
> - **v3.3, "Nota okumanın genişletilmesi":** §7
>
> Bir kilometre taşı bitmeden sonrakine geçme. Ancak bağımsız işler (§8'deki paralel düzene göre) önceden başlayabilir. Her kilometre taşının sonunda bana en fazla 10 satırlık Türkçe ara rapor yaz.

---

## 0. Başlangıç (ilk 30 dakika, atlanamaz)

1. `scripts/skills_kur.sh` çalışsın. Skill'ler Skill aracında görünmüyorsa `SKILL.md`'leri Read ile oku ve uygula. Bu görevde özellikle şunları **gerçekten** kullan ve `docs/SKILLS.md`'ye çalıştırma kaydı düş:
   - systematic-debugging, test-driven-development, verification-before-completion, dispatching-parallel-agents,
   - humanizer, frontend-design, webapp-testing,
   - audit-accessibility, audit-performance, audit-security,
   - Kotlin/Compose/KMP skill'leri.
2. `testdata-ozel/`'i geri yükle (SHA-256 doğrulaması). Eksik dosya varsa PROGRESS.md'de sor, sentetik testlerle devam et.
3. **PROGRESS.md düzeltmesi (hata):** Otomatik DoD tablosu dosyada **iki kez** basılmış (iki `DOD-SON` işareti var). `durum_tablosu.py` yalnız bir kez ve yalnız etkin görevin tablosunu üretsin. Bunu `test_durum_tablosu.py`'ye test olarak ekle: tek `DOD-BAS`/`DOD-SON` çifti olmalı.
4. **"G7 başlangıç" ölçümü:** `tam_olcum.sh`'nin tamamı + performans + APK boyutu. Sonucu `docs/olcumler/g7-baslangic.json` olarak kaydet. Her madde bu başlangıca göre ölçülür.
5. **Limit planı:** PROGRESS.md'nin "Oturum başlangıcı" bölümü güncel olsun. Zamanlama aracı varsa limit sıfırlanmasından sonrası için "PROGRESS.md'yi oku, Görev 7'ye devam et" hatırlatıcısını kur.

---

## 1. Durum özeti (v3.0'ın dışarıdan incelemesi)

Bu tablo, repodaki ölçüm dosyaları, `docs/UYUM.md` ve `docs/ekranlar/g6/` ekran görüntülerinden çıkarıldı. **Her satırı önce kendin doğrula**, sonra ilgili bölüme göre çalış.

| Alan | Durum | Kanıt |
|---|---|---|
| D1–D6 (korist modu, parti, ilk ses, kurulum, dayanıklılık, performans) | ✓ | PROGRESS DoD, CI 77c00a5 |
| T1: arka planlı kayıtta haksız ceza | Bas %7,8 (hedef ≤ %5); Soprano %3,9 ✓, Alto %1,5 ✓ | Kalan 26 Bas cezasının 8'inde Basic Pitch de komşu yarım sesi gösteriyor; 17'si vibrato/portamento/kısa/≥ 100 c |
| T2: hata yakalama | %98,8 (hedef ≥ %99); oktav %98,3 ✓ | Kaçanlar arka planlı kayıtlarda ±100 c (−100: 4/119, +100: 3/118) |
| T7: tempo sıçraması (hizalama hatası) | 5 (hedef 0) | `testdata-ozel/hakem/tempo-sicrama.json` |
| T9: tutti tempo | %95 226,9 ms, kaçırma %3,48 | Tek parti tutuyor (%95 sınırda 150,3 ms) |
| T11: şarkı sözü | %88,1, deneysel | G5 |
| Uyum borcu | `docs/UYUM.md`'de 52 madde "kısmi" ya da "✗" | Örn. #30 THIRD_PARTY_NOTICES eksik, #31 font (OFL) bildirimi uygulamada yok, #41/#42/#50 süreç kuralları |
| Sonuç ekranı görüntüsü | Ölçüler 0/100 | Ekran görüntüsü `AppViewModel.ornekOlcumler` örnek verisinden; gerçek davranışı yansıtmıyor, belgeleri yanıltıyor |
| Sonuç ekranı | %75'te gösterge kahverengi | Renk, yeşil/sarı/kırmızı kuralıyla tutarsız |
| Sonuç ekranı (korist modu) | "Nota nota ayrıntıyı dışa aktar (CSV)" görünüyor | Geliştirici/hazırlayan aracı korist modunda |
| Çalışma ekranı | Yalnız piyano rulosu, porte görünümü yok | Koristler porte okur |
| Çalışma ekranı | Dikey alanın yaklaşık %40'ı boş | Ölçek partinin aralığına göre değil |
| Çalışma ekranı | Kullanıcının perde çizgisi köşeli basamaklar ve uzun dikey sıçramalarla çiziliyor | |
| Nota okuma belleği | 24 sayfada 553 MB | Orta seviye telefonda çökme riski |
| Tempo işaretleri (♩=, Andante, rit.) | UYUM #186 kısmi | Okunmuyor; tap tempo ve elle tempo var |
| Gerçek cihaz | S25+ OMR süresi, Tab S10+ yerleşimi, iPhone ölçülmedi | UYUM #93, #173, #179, #217 |

---

## 2. v3.1-A: kalan teknik engeller (yeni yöntemlerle)

**Kural:** Görev 5 ve 6'da denenip geri alınan yöntemleri tekrarlama:
- hedefte ses yoksa ölçmeme,
- öbür partilerin YIN'ini arka plan sayma,
- hedefli oktav doğrulaması,
- 35–150 c'de YIN'i hedefli kanıtla değiştirme,
- tepe sahibi kuralı,
- yumuşak tempo zinciri,
- tuttide parti olasılıklarını toplama,
- uzlaşmasız çapa.

Listesi `docs/KARARLAR.md`'de olmalı; yoksa ekle.

### A1: T1, Bas'ta kalan haksız ceza (%7,8 → ≤ %5)
1. **Hakemi yenile (ölçüt değil, veri düzeltmesi).** Kalan 26 cezanın 8'inde Basic Pitch de komşu yarım sesi gösteriyor. Bu, kaydı söyleyenin gerçekten tiz söylediğinin güçlü işareti. Her biri için iki bağımsız kanıt topla:
   - (a) YIN + Basic Pitch,
   - (b) spektrogram üzerinde harmonik konumlarının görsel ölçümü (cent).

   İkisi de ≥ 80 c sapma gösteriyorsa sınıfı `KAYIT_SAPMASI` olarak güncelle ve ölçümden çıkar. Değişikliği `testdata-ozel/hakem/`'de gerekçesiyle kaydet; `GERCEK-TEST-SONUCLARI`'na "hakem güncellemesi: N nota" diye yaz. **Bu adım tek başına T1'i kapatmaya yetmez; aşağıdaki iyileştirmeler de yapılmalı.**
2. **Kararlı bölge tespiti.** Her birimde f0 türevini kullanarak "kararlı plato"yu bul: türev mutlak değeri eşik altında, en az 80 ms. Merkez perdeyi yalnız platodan hesapla. Plato yoksa birim **değerlendirilemedi** sayılır (ceza değil). Değerlendirilemeyen oranı raporla; hedef ≤ %10.
3. **Vibratoya dayanıklı merkez.** Platoda 4–8 Hz'lik bir sinüs bileşenini en küçük kareler yöntemiyle uydur. Genlik > 30 c ise merkez = uydurulan ortalama; değilse kırpılmış ortalama (%20).
4. **Portamento:** Birim başında ve sonunda, hedefe monoton yaklaşan kısmı (yükselen ya da alçalan rampa) otomatik bul ve at; sabit %15 kuralının yerini alsın.
5. **Kabul:**
   - Kızılcık Bas ±25 haksız ceza ≤ %5.
   - Soprano, Alto ve Bisiklet gerilemez.
   - Hata yakalama (A2) gerilemez.
   - Değerlendirilemeyen ≤ %10.

### A2: T2, hata yakalama (%98,8 → ≥ %99)
1. **Asimetrik güvenlik ilkesi.** Bir birim yalnız güvenle doğruysa yeşil sayılsın. Ölçer belirsizliği (plato içi standart sapma ve iki tahmincinin farkı) eşikten büyükse birim "değerlendirilemedi"ye düşsün; asla "doğru" sayılmasın. Böylece belirsiz birimlerde hata kaçağı kapanır.
2. Kaçan 7 durumu (±100 c, arka planlı kayıt) tek tek incele. Her biri için hangi adımda "doğru"ya döndüğünü bul (merkez, oktav, maske, hizalama).
3. **Kabul:**
   - Hata yakalama ≥ %99 (asıl tanım).
   - Oktav hatası yakalama ≥ %98.
   - Haksız ceza (A1) gerilemez.
   - Değerlendirilemeyen ≤ %10.

### A3: T7, hizalama hatası kaynaklı tempo sıçraması (5 → 0)
1. Her biri için hizalama yolunu, kroma benzerlik matrisini ve başlangıç olasılıklarını görselleştir (yalnız `testdata-ozel/`'e).
2. **Güçlü çapalar.** Akor başlangıçları ve ölçü başı vurguları gibi yüksek güvenli noktaları bul. Bunlar arasında **yerel yeniden hizalama** yap: çapadan çapaya kısıtlı DTW, eğim 0,7–1,4.
3. Sıçramanın olduğu ölçünün iki yanındaki çapalar arasında hizalamayı **yalnız orada** yeniden hesapla. Genel hizalamayı değiştirme.
4. **Kabul:**
   - Hakeme göre hizalama hatası = 0.
   - Ölçü yolu örtüşmesi, güven ölçütleri ve Kızılcık puanları gerilemez.

### A4: T9, tutti tempo (%95 226,9 ms, kaçırma %3,48)
1. **Nota bilgili kaynak ayırma.** Notadan her parti için zaman-frekans şablonu oluştur; NMF ile, şablonları notanın beklenen perde ve zamanlarıyla başlatıp kısıtlayarak kaydı partilere ayır. Yalnız hazırlık aşamasında, cihazda ve dış API olmadan.
2. Her partinin etkinlik eğrisinden başlangıç olasılığı çıkar. Birden fazla partinin aynı anda başladığı yerlerde uzlaşma, tek partinin başladığı yerlerde o partinin kanıtı kullanılsın.
3. Süre bütçesi: 4 dakikalık kayıtta S25+ tahmini ≤ 30 sn (emülatörde ölç ve ölçekle). Bütçeyi aşıyorsa yalnız düşük güvenli bölgelerde çalıştır.
4. **Kabul:**
   - Tutti %95 ≤ 150 ms ve kaçırma ≤ %2.
   - Tek parti gerilemez.
   - `tempo_tutti_medyan` önceki kabul değerinden (20,6 ms) kötüleşmez.

### A5: Tempo doğru verisinin tamamlanması
- Bisiklet Bas'ta kayıtta yalnız 126 nota, Kızılcık Bas'ta 134 nota var. Bu kayıtlarda **kayıttaki bütün notalar** işaretlensin. Hedef 150 değil "kayıttaki notaların ≥ %95'i"; ölçüt tanımı **kayıt uzunluğuna göre** belirtilsin.
- Bu bir ölçüt gevşetmesi değil, kayıttaki nota sayısının fiziksel sınırı. Gerekçesini `KARARLAR.md`'ye yaz.

---

## 3. v3.1-B: uyum borcunun kapatılması

`docs/UYUM.md`'deki 52 açık ya da kısmi maddenin **tamamı** kapanacak ya da gerekçeli olarak "Ekrem'e bağlı" ya da "kalıcı sınır" sınıfına alınacak. Öncelik sırası:

### B1: Lisans uyumu (yasal; en önce)
1. `THIRD_PARTY_NOTICES.md`'yi **otomatik** üret: Gradle bağımlılık raporu ve npm lisans çıktısı. Kapsam: AndroidX/Compose, Material Icons, kotlinx-coroutines, exifinterface, Kotlin stdlib, ONNX Runtime, homr modelleri (AGPL), Basic Pitch modelleri (Apache-2.0, NOTICE dosyası dahil), Atkinson Hyperlegible (OFL-1.1), Verovio (CI'da), Tesseract (test/deneysel), web bağımlılıkları.
2. **Uygulama içi Hakkında/Lisanslar ekranı** (Android ve web):
   - bütün bileşenlerin lisansları,
   - OFL metni `assets`'te,
   - Apache NOTICE içerikleri,
   - AGPL kaynak kod bağlantısı (bu deponun ilgili sürüm etiketine).
3. **CI kontrolü:** Yeni bir bağımlılık eklenip bildirime yansımazsa uyum kontrolü kırmızı olsun.

### B2: Süreç kuralları (#41, #42, #50 ve benzerleri)
- `uyum_kontrol: surec` şunları denetlesin:
  - bir commit tek konu (dosya ve konu sezgisi; büyük çok konulu commit'te uyarı),
  - push'tan önce `:core:jsTest` ve `:core:jvmTest` yerelde geçmiş (hook),
  - ölçüt değiştiren commit'te "ölçüt: önce → sonra" satırı (`son.json` farkından otomatik kontrol).
- `.gitignore`'a `.claude/worktrees/`.

### B3: Belge borcu
`SKILLS.md` (#59, #61, #62), `GERCEK-TEST-SONUCLARI` ölçüm koşulu açıklamaları (#63) ve diğer kısmi belge maddeleri.

### B4: Kalanların sınıflandırılması
Gerçek cihaz gerektiren maddeler (#93, #94, #173, #179, #217) "Ekrem'e bağlı" sınıfına alınsın. §6.3'teki **cihaz kontrolü sihirbazı** bunları benim tek dokunuşla ölçebileceğim hale getirsin.

**Kabul:** `UYUM.md`'de "kısmi" ya da "✗" durumunda hiçbir madde kalmaz. Her madde ✓, "Ekrem'e bağlı" (ne yapmam gerektiği yazılı) ya da "kalıcı sınır" (gerekçeli) olur.

---

## 4. v3.1-C: doğruluk ve güvenilirlik düzeltmeleri

1. **Ekran görüntüleri gerçek veriden.** Belge ekran görüntüleri `ornekOlcumler` sentetik verisi yerine, telifsiz "Isınma Korali"nin gerçek bir sentetik **söyleyişinden** (bilinen sapmalı ses dosyası, gerçek puanlama zinciri) üretilsin. Sonuç ekranında ara değerler görünsün. `ornekOlcumler` yalnız testlerde kalsın.
2. **Gösterge rengi.** Puan göstergesi ve ölçü kutuları yeşil/sarı/kırmızı kuralına bağlansın (eşikler `PUANLAMA.md`'de). Birim ve ekran testi.
3. **Korist modunda geliştirici araçları gizlensin:** "Nota nota ayrıntıyı dışa aktar (CSV)" yalnız hazırlayan modunda. Korist ve hazırlayan modundaki bütün düğmelerin listesini çıkar, rol tablosunu `docs/ROLLER.md`'ye yaz ve testle doğrula.
4. **Nota okuma belleği.** 24 sayfada 553 MB. Sayfa sayfa işle, ara tamponları serbest bırak, ONNX oturumunu tek örnek olarak paylaş, görüntüyü modelin istediği çözünürlükten büyük tutma.
   - **Hedef:** Tepe bellek ≤ 300 MB.
   - **Test:** 2 GB RAM'li bir emülatör profilinde 24 sayfa çökmeden okunur. Düşük bellek uyarısında işlem durur, kullanıcıya açıkça söylenir ve o ana kadarki sayfalar korunur.
5. **APK boyutu.** Boyutu ölç ve neyin yer kapladığını raporla: modeller, ONNX Runtime ABI'leri, yazı tipleri.
   - ABI ayrımı (`arm64-v8a` yeterli mi? S25+ ve güncel orta seviye cihazlar arm64) ve kullanılmayan kaynakların temizliği.
   - **Hedef:** Mevcut boyuttan en az %30 küçülme ya da gerekçeli "mümkün değil".
   - Dağıtım için tek APK kalsın.

**v3.1 DoD:** §2 A1–A5, §3 B1–B4, §4 1–5; `tam_olcum.sh` yeşil; sürüm 3.1.x + 10 satırlık ara rapor.

---

## 5. v3.2-A: çalışma ekranı (ürün kalitesi)

1. **Porte görünümü (varsayılan).**
   - **Web:** OpenSheetMusicDisplay (BSD) ya da Verovio (LGPL-3.0). Seçimi lisans, boyut ve hız ölçümüyle `KARARLAR.md`'ye yaz.
   - **Android:** Verovio'nun WebAssembly sürümünü uygulamaya gömülü, çevrimdışı bir WebView içinde çalıştır (ağ yok) ya da yerel (NDK) derleme. İkisini boyut, açılış süresi ve kaydırma akıcılığıyla karşılaştır, gerekçeli seç.
   - **Ortak davranış:**
     - Partinin portesi vurgulu, diğerleri soluk (gizlenebilir).
     - Oynatma imleci ölçü ve vuruşa göre ilerler.
     - Söylenen notaların baş renkleri canlı olarak yeşil/sarı/kırmızı.
     - Sözler porte altında (MusicXML'de varsa).
     - Tekrar ve D.S. açılımı imleçle doğru takip edilir.
   - Piyano rulosu ikinci görünüm olarak kalır; tercih hatırlanır.
   - **Performans:** 60 fps kaydırma (S25+ emülatör profili); 672 ölçülük eserde ilk çizim ≤ 1 sn (görünür kısım).
2. **Piyano rulosu düzeltmeleri.**
   - Dikey ölçek: partinin aralığı ±2 yarım ses.
   - Perde çizgisi: gösterim için 50 ms medyan + üstel yumuşatma (puanlamayı etkilemez). Ses yokken çizgi kesilir. Nota değişimlerinde dikey bağlantı çizilmez.
3. **Renk açıklaması:** İlk kullanımda bir kez gösterilsin, sonra "?" düğmesinde.

## 6. v3.2-B: çalışma deneyiminin derinleşmesi

1. **İlerleme geçmişi.** Her eser ve parti için son 10 denemenin genel puanı ve ölçü puanları cihazda saklansın (veri biçimi sürümü 4, taşıma testli). Sonuç ekranında küçük bir çizgi grafik. "Geçen haftaya göre en çok gelişen ölçü" bilgisi.
2. **Kayıt kalitesi uyarısı (hazırlayan için).**
   - Referans kayıt eklenince "arka plan oranı" hesaplansın (Görev 3'te tanımlı).
   - Eşik üstündeyse hazırlayana gösterilsin: "Bu kayıtta öbür partiler de duyuluyor. Puanlar bu eserde yol gösterici olur. Her partiden kulaklıkla tek başına söylenmiş bir kayıt eklersen puanlama keskinleşir."
   - Bilgi pakete yazılsın; korist sonuç ekranında küçük bir not görünsün.
3. **Cihaz kontrolü sihirbazı (benim için, gerçek cihaz borcunu kapatır).** Ayarlar → "Cihaz kontrolü". Tek akışta ölçsün:
   - mikrofon seviyesi ve gürültü tabanı,
   - hoparlör–mikrofon gecikmesi,
   - kulaklık algılama,
   - Dinle → ses gecikmesi,
   - "Isınma Korali"nde OMR süresi ve tepe bellek (hazırlayan modunda),
   - ekran yenileme hızı ve kaydırma akıcılığı.

   Sonucu tek dosya (JSON + okunur özet) olarak paylaşsın. Ben S25+ ve Tab S10+'ta çalıştırıp dosyayı sana vereceğim. Sen de `UYUM` #93, #94, #173, #217'yi bununla kapatacaksın. Web sürümü de olsun (Mac Safari için).
4. **Tablet yerleşimi (Tab S10+).**
   - Geniş ekranda iki sütun: sol nota, sağ kontroller.
   - Bölünmüş ekran (split screen) ve yatay yönde düzgün çalışsın.
   - Compose `WindowSizeClass` ile; emülatörde tablet profili testi.

**v3.2 DoD:**
- Porte görünümü varsayılan; Android ve web; performans hedefleri tutuyor.
- Piyano rulosu düzeltmeleri, ilerleme geçmişi, kayıt kalitesi uyarısı, cihaz kontrolü sihirbazı, tablet yerleşimi tamam.
- Ekran görüntüleri (açık ve karanlık tema, telefon ve tablet) güncel.
- Humanizer ve TASARIM §3 lint'i yeşil.
- Sürüm 3.2.x + ara rapor.

---

## 7. v3.3: nota okumanın genişletilmesi

1. **Tempo işaretleri (UYUM #186).** Metronom işaretini (♩ = 72), tempo terimlerini (Andante, Allegro, Lento, Türkçe karşılıkları), rit./accel./a tempo ve fermatayı oku:
   - görüntü tabanlı arama + OCR,
   - metronom sayısı için rakam tanıma.

   Okunan tempo, kayıt yoksa varsayılan tempo olsun. Rit./fermata hizalamada ipucu olarak kullanılsın.
   - **Kabul:** Gerçek eserlerde işaret okuma ≥ %90 doğruluk; yanlış okuma oranı ≤ %5.
2. **Şarkı sözü (T11; %88,1 → ≥ %95).**
   - Porte altı söz şeridini OMR'nin porte konumlarından kırp.
   - Tesseract'ı satır modunda ve dil karışımıyla çalıştır (`tur` + `ita`/`fra`/`lat`/`eng`).
   - Türkçe heceleme kurallarıyla heceleri doğrula.
   - Hece–nota eşlemesini dinamik programlamayla yap: x konumu, tire, uzatma çizgisi, notadaki melizma işaretleri.
   - **≥ %95 olursa:**
     - hazırlayan modunda söz düzeltme ekranı (yalnız hazırlayana) ile birlikte ürüne bağla,
     - melizma birimleri PDF'ten gelen eserlerde de oluşsun.
   - **< %95 ise:** deneysel kalır (K-028 kararı).
3. **Dinamikler ve nefes işaretleri (isteğe bağlı, ölçerek).** p, f, cresc. ve nefes işaretlerini oku, porte görünümünde göster. Puanlamaya katma; yalnız gösterim. Okuma doğruluğu ≥ %90 değilse gösterme.
4. **Gerileme:** Form okuma, parti eşleme, piyano ayrımı, bağlar ve elle düzeltme yükü gerilemez.

**v3.3 DoD:** 1, 2 ve 4 (3 isteğe bağlı); `tam_olcum.sh` yeşil; sürüm 3.3.x + son rapor.

---

## 8. Paralel düzen, dosya sahipliği ve hız

En fazla 3 alt ajan, her biri kendi worktree'sinde. Başkasının dosyasına dokunma; çakışmayı ana oturum çözer.

**v3.1 sırasında:**
- **Ana oturum:** A1, A2 (`Scoring`, `Pitch*`, `Yin`, oktav kararı, merkez perde)
- **Alt ajan 1:** A3, A4, A5 (`ScoreAligner`, tempo, NMF, hakem betikleri)
- **Alt ajan 2:** B1, B2, B3, B4 (lisans üretimi, Hakkında ekranı, uyum betikleri, belgeler)
- **Alt ajan 3:** §4 (ekran görüntüsü zinciri, renk, rol tablosu, bellek, APK boyutu)

**v3.2 sırasında:**
- **Alt ajan 1:** §5.1 porte görünümü (web ve Android ayrı ayrı alt adımlar)
- **Alt ajan 2:** §5.2, §5.3, §6.4 (piyano rulosu, renk açıklaması, tablet)
- **Alt ajan 3:** §6.1, §6.2, §6.3 (geçmiş, kayıt kalitesi, cihaz sihirbazı)
- **Ana oturum:** birleştirme, ölçüm, belgeler

**v3.3 sırasında:**
- **Alt ajan 1:** §7.1 tempo işaretleri
- **Alt ajan 2:** §7.2 şarkı sözü
- **Ana oturum:** §7.3, gerileme

**Hız kuralları:**
- **Ölçüm:** Ara denemelerde hızlı alt küme + önbellek; `tam_olcum.sh` yalnız kilometre taşı birleştirmesinden önce.
- **Emülatör testleri:** Yalnız birleştirmeden önce bir kez. Ara denemelerde Robolectric ve Playwright.
- **CI'ı bekleme;** kırmızı olursa dön. PR'ı uyum ve testler yeşilse kendin birleştir.
- **3 denemede çözülmeyen sorun:** ENGEL yaz (kanıt, en iyi değer, kalan hata sınıflandırması) ve devam et. Bir kilometre taşında ENGEL kalabilir, ama o kilometre taşının ürün maddeleri (§4, §5, §6) eksik kalamaz.
- Her saat başı PROGRESS.md'de kısa durum ve kalan süre tahmini.

---

## 9. Bütün görevin Definition of Done'ı

| Kilometre taşı | Zorunlu | ENGEL olabilir (kanıtla) |
|---|---|---|
| v3.1 | B1–B4, §4.1–4.5, DoD tablosu tekilliği, A5 | A1, A2, A3, A4 (her biri yeni yöntemle denenmiş, önce → sonra ölçülmüş) |
| v3.2 | §5.1–5.3, §6.1–6.4, ekran görüntüleri, lint | Porte görünümünde 60 fps (gerekçeyle ve ölçülen değerle) |
| v3.3 | §7.4 gerileme yok | §7.1, §7.2 hedefleri (deneysel kalabilir), §7.3 |

**Her kilometre taşında:**
- `tam_olcum.sh` yeşil; gerileme kabulü yalnız gerekçeli ve benim görebileceğim şekilde `gerileme-kabul.json`'da,
- uyum kontrolü yeşil (lisans bildirimi dahil),
- imzalı APK + web yayını + Pages duman testi + Türkçe sürüm notu + Yenilikler.

---

## 10. Raporlar (bana, sade Türkçe)

**Her kilometre taşından sonra en fazla 10 satır:**
- Ne değişti (madde başına tek satır, önce → sonra sayısıyla)
- APK ve web linki
- Benim yapmam gereken bir şey varsa (ör. cihaz kontrolü sihirbazını çalıştırıp dosyayı göndermek)

**Görevin sonunda en fazla 15 satır:**
- Üç kilometre taşının özeti
- Kalan ENGEL'ler ve koriste görünen etkileri
- Koroya göndermeden önce benim yapacağım son kontrol listesi (en fazla 5 madde)
