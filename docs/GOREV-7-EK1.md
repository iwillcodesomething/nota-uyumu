# GÖREV 7 – EK 1: Rota düzeltmesi, genelleme güvencesi ve saha hazırlığı

> Bu ek `docs/GOREV-7.md`'nin üzerine gelir; çakıştığı yerde bu belge geçerlidir. Repoya `docs/GOREV-7-EK1.md` olarak ekle, maddelerini PROGRESS.md'deki DoD'a işle. Görev 7'nin kilometre taşı düzeni (v3.1 → v3.2 → v3.3) aynen sürer; bu ek v3.1'in içine ve sonrasına yerleşir.
> Önceki bütün kurallar geçerli: 0 TL, ağ çağrısı yok, dış API yok, telif, KVKK, AGPL, uyum kontrolü, humanizer/TASARIM §3, ölçmeden iddia yok, ölçütü gevşetme yok, iyileştirmeyeni geri al, main'e force-push yok, PR ile birleştirme. **Bana yazılan bütün raporlar Türkçe** olmalı; son raporlarının bir kısmı İngilizceydi.

---

## 0. Dışarıdan inceleme bulguları (dal `ccr-c625953d-t56843`, `393cc9f`)

| # | Bulgu | Kanıt | Sonuç |
|---|---|---|---|
| F1 | B1–B4 tamam görünüyor: lisans bildirimi otomatik, Android ve web Lisanslar ekranı var, UYUM'da "kısmi/✗" kalmadı (204 ✓, 7 Ekrem'e bağlı, 6 kalıcı sınır). | `docs/UYUM.md` | İyi. Ancak bkz. F2. |
| F2 | **Kalıcı sınır sınıflandırması bazı maddelerde erken.** #186 (tempo işaretleri) "kalıcı sınır", oysa Görev 7 §7.1 tam bunu yapacak. #207 (hata yakalama ≥ %99) "kalıcı sınır", oysa A2 bugün %99,0'a ulaştı. #206 "Ekrem'e bağlı", oysa kısmen teknik bir ENGEL. | UYUM.md 285, 306, 305 | Sınıflandırma listeyi kapatmak için kullanılmamalı (§4). |
| F3 | **APK 133,9 MB.** Koristlerin mobil veriyle indirmesi için ağır. | `g7-baslangic.json` → `ek.apk_bayt` | §3: boyut planı. |
| F4 | **Bütün ayarlar 4 eser ve 10 kayıt üzerinde yapılıyor.** Aşırı uyum (overfitting) riski yüksek: her eşik bu kayıtlara göre seçiliyor, ama hiçbir sonuç bu kayıtların dışında doğrulanmıyor. | Ölçüm betikleri | §2: ayrı tutulan test kümesi. Bu ekin en önemli maddesi. |
| F5 | **A1/A2 sonuçlarının kaynağı belirsiz.** Hata yakalama %99,0, reddedilen A1 sürümüyle aynı koşuda ölçüldü. Kısa birimler (18 notanın 15'i cezalı) Bas haksız cezasının yaklaşık yarısı. Bas'ta değerlendirilemeyen oranı başlangıçta da %10,5. | Son A1 raporu | §1: faktöriyel deney tasarımı. |
| F6 | **Ağır ölçümler aynı işlemciyi paylaşınca 44+ dakika sürdü.** Sonuçlar gecikiyor; zaman ölçümleri bozuluyor. | Ajan günlüğü | §5: ölçüm kuyruğu. |

---

## 1. A1/A2: deney tasarımıyla karar (tahmin değil)

### 1.1 Faktöriyel deney
Değişiklikleri tek tek değil, bir **faktöriyel deney** olarak ölç. Bütün kombinasyonları aynı veride çalıştır:

| Faktör | Düzeyler |
|---|---|
| F-a: Merkez perde | (0) eski kırpılmış ortalama · (1) plato + vibrato uydurması |
| F-b: Değerlendirilebilirlik (A2) | (0) eski · (1) asimetrik güvenlik (belirsizse "değerlendirilemedi") |
| F-c: Kısa birim | (0) eski ortanca · (1) kontur denetimi (§1.2) |
| F-d: Hakem güncellemesi | (0) kapalı · (1) açık (yalnız raporlama; karar ölçütü değil) |

- F-d dışındaki 2×2×2 = 8 kombinasyonu ölç. F-d'yi yalnız en iyi kombinasyonda ayrı satır olarak raporla.
- **Her kombinasyonda şunları ver:**
  - haksız ceza (Bas, Soprano, Alto, Bisiklet; ±25),
  - hata yakalama (asıl tanım),
  - oktav yakalama,
  - değerlendirilemeyen oran (genel ve hata eklenmiş birimlerde ayrı),
  - kısa birimlerin ayrı sonuçları.
- **Ana etkileri ve etkileşimleri tablo halinde göster:** Hangi faktör neyi kazandırıyor ya da kaybettiriyor? Sonucu `docs/olcumler/g7-a-faktoriyel.json` ve `GERCEK-TEST-SONUCLARI`'na yaz.
- **Seçim kuralı:** Bütün kısıtları (haksız ceza ≤ %5 her parti, hata yakalama ≥ %99, oktav ≥ %98, değerlendirilemeyen ≤ %10) sağlayan kombinasyonlardan en düşük haksız cezalı olanı seç. Hiçbiri sağlamıyorsa kısıt ihlali toplamı en küçük olanı seç ve ENGEL yaz. **Seçim §2'deki ayrı test kümesinde de doğrulanmalı.**

### 1.2 Kısa birimler için kontur denetimi (F-c)
- **Tanım:** Ölçüm noktası < 3 **ya da** süre < 120 ms olan birim.
- **Gerekçe:** Kısa sürede perde algısı da kabadır (algılanabilen en küçük fark kısa notalarda büyür). Koro pratiğinde geçiş notası ±25 kesinliğiyle değerlendirilmez.
- **Yöntem:**
  - Bir önceki ve bir sonraki değerlendirilmiş birime göre melodik aralığı hesapla: söylenen merkez farkı − yazılı aralık.
  - Yön doğru **ve** aralık sapması ≤ 50 cent ise doğru.
  - Yön ters **ya da** sapma ≥ 80 cent ise hata.
  - Arada kalırsa sarı.
  - Komşular değerlendirilemiyorsa birim de değerlendirilemedi.
- **Hata yakalama koruması:** Kısa birime eklenen yarım ses ve yanlış nota hataları kontur denetimiyle de yakalanmalı. Kısa birimlerde yakalama oranını ayrıca raporla (bugün 9'da 7, %77,8).
- **Arayüz:** Kısa birim, piyano rulosunda ve porte görünümünde normal renklendirilir. Hazırlayan CSV'sinde "kontur" etiketiyle ayrılır.

### 1.3 Değerlendirilemeyen oranının kök nedeni (başlangıç sürümünde de)
- Sayacı başlangıç sürümü (v3.0.259) için de çalıştır: plato yok, büyük artık sapma, tahminciler ayrışıyor, hizalama güvensiz, arka plan maskesi, kısa birim.
- Bas'ta %10,5'in dağılımını çıkar. Hedefin (≤ %10) bu kayıt için fiziksel olarak mümkün olup olmadığını kanıtla göster: arka plan oranı ve kaydın kendisi.
- Mümkün değilse hedefi değiştirme. ENGEL yaz ve koriste görünen etkisini ("bu eserde notaların bir kısmı değerlendirilemedi") ürüne yansıt.

### 1.4 Açıklanabilir puanlama: neden kodları
- Her birim için puanlama sonucu bir **neden kodu** taşısın:
  - `DOGRU`, `SINIR`, `HATA_PERDE`, `HATA_OKTAV`, `KONTUR_DOGRU`, `KONTUR_HATA`,
  - `DEG_YOK_KISA`, `DEG_YOK_PLATO`, `DEG_YOK_BELIRSIZ`, `DEG_YOK_AYRISMA`, `DEG_YOK_HIZALAMA`, `DEG_YOK_ARKAPLAN`.
- Kodlar KMP çekirdekte tek bir enum'da, Android ve web aynı.
- **Korist arayüzünde** yalnız sade bir açıklama görünsün (Türkçe, humanizer'dan geçmiş): gri notaya dokununca örneğin "Bu nota çok kısaydı, değerlendirmedim" ya da "Bu kısımda kayıt notaya tam oturmadı".
- **Hazırlayan CSV'sinde** kodun kendisi görünsün.
- Bütün ölçüm raporlarında kod dağılımı tablosu yer alsın. Hangi nedenin büyüdüğü her denemede görünür olsun.

---

## 2. Genelleme güvencesi: ayrı tutulan test kümesi (F4, en önemli madde)

### 2.1 Neden
Şimdiye kadarki bütün eşikler ve kurallar aynı 4 eser ve 10 kayıt üzerinde seçildi. Koroya gidecek gerçek eserler ve gerçek sesler bunlardan farklı. Ayarların başka verilerde de çalıştığını kanıtlamadan "hedef tuttu" demek yanıltıcıdır.

### 2.2 Telifsiz, büyük, yeniden üretilebilir bir külliyat kur (ağ: yalnız GitHub)
1. **Nota kaynağı:** music21'in GitHub'daki corpus'undaki **Bach koralleri** (kamu malı; music21 deposunun lisansını ve corpus dosyalarının lisans notlarını kontrol et ve `THIRD_PARTY_NOTICES`'a yaz). SATB, 4 porte. En az 100 koral.
   - Ayrıca prosedürel üretim: ses yürütme kurallarına uyan, tekrar/dolap/D.S. içeren, piyano eşlikli ve eşliksiz rastgele SATB/SSA/TTBB parçalar. Uzun ve kısa notalar, bağlar, melizmalar, farklı tempolar ve tempo işaretleri.
2. **Gravür çeşitliliği (OMR için):** Verovio ile farklı sayfa düzenleri, yazı tipleri (Leipzig, Bravura, Petaluma, Gootville), porte boyutları, sistem başına porte sayıları.
   - Bozulma benzetimi: taranmış sayfa (bulanıklık, gürültü, kontrast, JPEG), telefon fotoğrafı (perspektif, eğim, gölge, eğrilik), düşük çözünürlük.
3. **Sentetik şarkı sesi (puanlama ve tempo için, dış API yok):**
   - Formant tabanlı ya da kaynak-filtre modeliyle bir ses sentezleyici: ünlü formantları; ses aralığına göre bas, tenor, alto, soprano tını farkları.
   - Gerçekçi bozulmalar:
     - vibrato (4,5–7 Hz, genlik 15–80 c, değişken),
     - portamento (40–200 ms),
     - nota başı gecikme ve erkenlik (±0–120 ms),
     - akort kayması (0–30 c/dk),
     - nefes ve ünsüz gürültüsü,
     - kısa melizmalar.
   - Ortam: oda yankısı (RT60 0,2–1,2 s), gürültü (SNR 10–40 dB), mikrofon renklendirmesi (telefon mikrofonu filtre eğrileri).
   - "Arka planlı referans kaydı" senaryosu: öbür partilerin sentetik seslerini −20 ile −3 dB arasında karıştır.
4. **Hata ekleme:** Görev 3–6'daki sınıflar (±40/60 sınır; ±100/200/300, yanlış nota; ±1200 oktav; kısa birimlerde aralık hatası).
5. **Tekrarlanabilirlik:** Her şey tohum (seed) ile deterministik. Külliyatın kendisi repoya girmez; tohumdan ve betikten yeniden üretilir: `scripts/kulliyat_uret.py`. Yalnız küçük bir duman alt kümesi (5 parça) test verisi olarak commit edilebilir (telifsiz olduğu için).

### 2.3 Ayrım kuralı
- Külliyatı ve gerçek veriyi şu kümelere ayır:
  - **dev** (ayar burada yapılır): gerçek 4 eser + külliyatın %60'ı,
  - **test** (ayrı tutulan): külliyatın %40'ı.
- **Test kümesi yalnız kilometre taşı birleştirmesinden önce bir kez çalıştırılır.** Sonucuna bakılarak ayar yapılmaz. Bunu ölçüm betiğinde zorla: test kümesi çalıştırıldığında commit ve sonuç kaydedilir; aynı kilometre taşında ikinci kez çalıştırma uyarı verir ve gerekçe ister.
- **Raporlama:** Her ölçüt için dev ve test değerleri yan yana; ayrıca "genelleme açığı" (test − dev).
- **Kabul kuralı:** Bir ölçüt yalnız **hem dev'de hem test'te** hedefi tutuyorsa ✓. Genelleme açığı 2 puandan büyükse (yüzde ölçütlerde) ya da %20'den büyükse (ms ölçütlerinde) aşırı uyum olarak raporlanır. Kural basitleştirilir ya da gerekçesi yazılır.

### 2.4 Kapsam
Test kümesi şu ölçütleri kapsar:
- OMR: nota doğruluğu, parti eşleme, piyano ayrımı, form işaretleri, bağlar, tempo işaretleri,
- hizalama: ölçü yolu, güven,
- tempo: medyan, %95, kaçırma,
- puanlama: haksız ceza, hata yakalama, oktav, kontur, değerlendirilemeyen,
- performans: OMR süresi ve bellek.

Sentetik ses gerçek sesin yerini tutmaz. Bu yüzden gerçek kayıt ölçümleri ayrı bir "gerçek" sütununda sürer; test kümesi bir **ek güvencedir**.

---

## 3. APK boyutu: 133,9 MB → hedef ≤ 60 MB (F3)

1. **Boyut dökümü.** `apkanalyzer` ya da zip listesiyle neyin ne kadar yer kapladığını tabloya dök: ONNX Runtime yerel kütüphaneleri (ABI başına), homr modelleri, Basic Pitch modeli, yazı tipleri, dex, kaynaklar.
2. **ABI ayrımı.** Dağıtım `arm64-v8a` ile sınırlansın: güncel bütün Android telefonlar ve S25+, Tab S10+ arm64. x86/x86_64 yalnız emülatör testleri için ayrı bir test derlemesinde kalsın. 32-bit ARM (armeabi-v7a) gerekliliğini Android sürüm hedefinle (minSdk) gerekçelendir.
3. **ONNX Runtime küçültme.** Yalnız modellerin kullandığı operatörlerle **minimal derleme** (ORT minimal build + `.ort` biçimi) mümkün mü ölç. CI'da derlenebiliyorsa (kaynak GitHub'da) uygula. Derleme süresi ve CI maliyeti 0 TL içinde kalmalı.
4. **Model niceleme.** homr ve Basic Pitch için fp16 ve dinamik int8 dene.
   - **Kabul koruması:** OMR nota doğruluğu (dev + test) en fazla 0,3 puan, parti eşleme 0, Basic Pitch tabanlı oktav kararı ve hata yakalama 0,1 puan gerileyebilir.
   - Daha fazla gerilerse o model için nicelemeyi geri al.
5. **`noCompress onnx`.** Bellekten doğrudan eşleme (mmap) için sıkıştırma kapalı. Boyut ile açılış ve bellek arasındaki ödünleşimi ölç ve kararı yaz.
6. **R8 tam mod, kullanılmayan kaynakların atılması,** yazı tipi alt kümeleme (Türkçe + gerekli simgeler).
7. **Sonuç:** Önce ve sonra boyut tablosu. Hedef ≤ 60 MB. Tutmazsa ≤ 90 MB ve gerekçesi. Kurulum sonrası disk kullanımı ve açılış süresi gerilemesin.

---

## 4. Uyum sınıflandırmasının denetimi (F2)

1. **Yeni durum ekle: "planlandı (Görev N §x)".** Etkin bir görevde ele alınan madde "kalıcı sınır" olamaz.
2. #186 → planlandı (G7 §7.1). #207 → A1/A2 sonucu ne çıkarsa (✓ ya da ENGEL). #206'yı teknik kısım (ENGEL, G7 A1) ve Ekrem kısmı (arka plansız parti kaydı) olarak ikiye böl. Diğer 6 kalıcı sınır ve 7 "Ekrem'e bağlı" maddeyi de aynı ölçütle yeniden gözden geçir.
3. **Kural (uyum_kontrol):** "Kalıcı sınır" satırında, etkin görev belgesinde aynı konuya giren bir madde varsa kontrol hata versin.
4. "Ekrem'e bağlı" satırlarının her birinde **tam olarak ne yapmam gerektiği** ve tahmini süresi yazsın. Hepsi tek bir listede (`docs/EKREM-YAPILACAKLAR.md`), en kolaydan en zora sıralı.

---

## 5. Ölçüm altyapısı: kuyruk, belirlenimcilik, hız (F6)

1. **Ölçüm kuyruğu:** `scripts/olcum_kuyrugu.py`. Ağır işler (tam ölçüm, faktöriyel deney, test kümesi, emülatör, performans) tek kuyrukta, **sırayla** çalışsın. Alt ajanlar ağır iş başlatmasın, kuyruğa eklesin. Kuyruk durumu PROGRESS.md'de görünsün.
2. **Performans ölçümleri yalnız kuyrukta ve makine boşken** çalışsın. Diğer işler sürerken ölçülen süre ve bellek değerleri geçersiz sayılsın ve öyle işaretlensin.
3. **Önbellek:** OMR çıktıları, hizalama yolları, perde eğrileri ve Basic Pitch olasılıkları girdi özeti (SHA) + kod sürümü anahtarıyla önbelleğe alınsın. Faktöriyel deneyde yalnız değişen aşama yeniden hesaplansın.
4. **Belirlenimcilik:** Aynı girdi ve aynı kodla iki koşu birebir aynı sayıyı versin. CI'da bir koşu iki kez çalıştırılıp karşılaştırılsın (küçük alt kümede).
5. **Süre bütçesi:**
   - faktöriyel deney (8 kombinasyon) ≤ 40 dk (önbellekle),
   - tam ölçüm ≤ 30 dk,
   - test kümesi ≤ 30 dk.

   Aşılıyorsa nerede zaman gittiğini raporla.

---

## 6. Saha hazırlığı: gerçek dünyadaki sorunları yakalamak

1. **Tanı paketi (korist ve hazırlayan için).** Sonuç ekranında ve Sorun bildir'de "Tanı paketini paylaş" seçeneği. İçinde:
   - sürüm, cihaz modeli, Android/tarayıcı sürümü,
   - eser kimliği (eser içeriği değil, SHA),
   - parti, ayarlar,
   - birim birim neden kodları ve merkez perdeler,
   - hizalama güveni, tempo haritası özeti,
   - gecikme kalibrasyonu,
   - son hata günlüğü.

   **Ses kaydı varsayılan olarak yok.** Kullanıcı ayrı ve açık bir onay kutusuyla isterse yalnız o oturumun kaydı eklenir. Onay metni KVKK'ya uygun, açık ve tek cümle. Paket cihazda üretilir, kullanıcı kendisi paylaşır (WhatsApp/e-posta). Ağ çağrısı yok.
2. **Tanı paketini yeniden oynatma.** `scripts/tani_oynat.py` gelen paketi masaüstünde yeniden puanlayıp sorunu yeniden üretsin. Ses varsa gerçek, yoksa neden kodları ve merkez perdelerle. Bu, sahadan gelen her sorunun test külliyatına eklenebilmesini sağlar.
3. **Saha geri bildirimi akışı (belge):** `docs/SAHA.md`: bir korist sorun yaşarsa ne yapar, ben ne yaparım, ajan ne yapar. Uçtan uca 5 adım.

---

## 7. Sıralama ve kilometre taşı bağlantısı

**v3.1'e girenler:**
- §1 (faktöriyel deney, kontur, neden kodları, değerlendirilemeyen kök nedeni),
- §2'nin altyapısı (külliyat üretimi, dev/test ayrımı, ilk test kümesi koşusu),
- §3 (APK boyutu),
- §4 (uyum sınıflandırması),
- §5 (ölçüm kuyruğu).

**v3.2'ye girenler:** §6 (tanı paketi ve yeniden oynatma). Görev 7'nin v3.2 maddeleriyle birlikte.

**Her kilometre taşında test kümesi bir kez çalıştırılır;** dev ve test sonuçları yan yana raporlanır.

**Paralel düzen (en fazla 3 alt ajan, dosya sahipliği):**
- **Ana oturum:** §1 (`Scoring`, `Pitch*`, `Yin`, neden kodları)
- **Alt ajan 1:** §2 (külliyat üretimi, sentetik ses, Verovio bozulma zinciri, dev/test betikleri) → `scripts/kulliyat*`, `core/src/jvmTest/.../kulliyat`
- **Alt ajan 2:** §3 (Gradle, ABI, ORT, niceleme, R8) → `app/build.gradle.kts`, `scripts/apk*`, model dönüştürme betikleri
- **Alt ajan 3:** §4 + §5 (UYUM, uyum_kontrol, ölçüm kuyruğu, önbellek, belirlenimcilik)

Ağır ölçümler yalnız kuyruktan.

---

## 8. Definition of Done (bu ek için)

| # | Ölçüt | Hedef |
|---|---|---|
| E1 | Faktöriyel deney | 8 kombinasyon ölçülmüş; ana etki/etkileşim tablosu; seçim kuralıyla seçilmiş kombinasyon dev **ve** test'te raporlu |
| E2 | Kontur denetimi | Kısa birimler ayrı raporlu; kısa birimlerde hata yakalama ≥ %95; haksız cezaya katkısı ölçülmüş |
| E3 | Neden kodları | KMP'de tek enum; Android ve web; korist açıklaması; CSV; her raporda dağılım tablosu |
| E4 | Değerlendirilemeyen kök neden | Başlangıç ve son sürüm için dağılım; Bas'ta hedefin fizibilitesi kanıtla |
| E5 | Test külliyatı | ≥ 100 koral + prosedürel parçalar; gravür bozulmaları; sentetik ses + ortam; deterministik üretim; dev/test ayrımı zorlanıyor |
| E6 | Genelleme | Her ölçütte dev ve test yan yana; ✓ yalnız ikisinde de tutuyorsa; aşırı uyum işaretleri raporlu |
| E7 | APK boyutu | ≤ 60 MB (ya da ≤ 90 MB + gerekçe); niceleme korumaları geçti; açılış/bellek gerilemedi |
| E8 | Uyum sınıflandırması | "Planlandı" durumu; kalıcı sınır kontrolü; `EKREM-YAPILACAKLAR.md` sıralı ve süreli |
| E9 | Ölçüm kuyruğu | Ağır işler sırayla; performans yalnız boş makinede; önbellek; belirlenimcilik testi; süre bütçeleri raporlu |
| E10 | Tanı paketi | Sesiz varsayılan + açık onaylı ses; yeniden oynatma betiği; `SAHA.md` (v3.2) |

## 9. Raporlar
- **Faktöriyel deney bitince:** en fazla 8 satırlık ara rapor (Türkçe). Hangi faktör ne kazandırdı, seçilen kombinasyon, dev/test sonuçları.
- **v3.1 sonunda:** Görev 7'deki 10 satırlık rapora ek olarak 3 satır. Test kümesinde genelleme durumu, APK boyutu önce → sonra, `EKREM-YAPILACAKLAR.md`'nin ilk üç maddesi.
