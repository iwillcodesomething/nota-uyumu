# K-082 yöntem A ön-kaydı: notanın algısal perdesiyle değerlendirme (07.12.2026)

Görev: `docs/gorevler/GOREV-INSAN-DOGRUSU.md` §3, §6 A, §7. Teşhis: `docs/olcumler/insan-dogrusu-teshis.md`.
Bu belge **ölçümden önce** commit edildi. Seçim yalnız eğitim kümesinde yapılır; dışarıda tutulan küme seçilen varyant
için bir kez koşar; test kümesine dokunulmaz.

## 1. Yöntem (kod: `core/src/commonMain/kotlin/com/notauyumu/core/AlgisalPerde.kt`)

Bayrak: `ScoringSettings.algisalPerde: AlgisalAyar?` (varsayılan **null = kapalı**, bit bit eski yol; birim testi
`AlgisalPerdeTest`). Kontrol aynı çekirdeği `SembolikKontrolMotoru.Ayar.algisalPerde` ile okur (varsayılan null).

Yalnız **tek perdeli birime** (akorsuz; bütün notaları aynı perdede: tek nota, bağ, aynı perdeli legato) uygulanır. Farklı
perdeli birim (kısa nota zinciri, melizma) ve kısa birim (kontur yolu) eski yolla kalır.

1. Pencere notanın yazılı başından yazılı sonuna (sabit `min(120 ms, %20)` / `min(40 ms, %10)` payı yok). Rubato payı
   kuralı (komşu notanın perdesindeki kareler) değişmez; o B yönteminin işi.
2. **Hedeften bağımsız (Y-1):** eğri yalnız kendi kararlılığıyla işlenir. Seviye = notanın ikinci yarısındaki karelerin
   ortancası. Hedef yalnız en sonda, merkez sapma olarak okunurken (ürünün akort ofsetiyle) girer.
3. **Sabitlenme noktası (uyarlamalı):** 3 karelik kayan ortancanın art arda 3 karede (48 ms) seviyenin ±35 c içinde kaldığı
   ilk an. Üst sınır min(notanın %40'ı, 250 ms). Aşılırsa nota "kayarak söylendi" sayılır ve çekirdek üst sınırdan başlar.
   Böylece kırmızı ancak **oturduğu perde** de yanlışsa çıkar.
4. **Bırakılma noktası:** aynı ölçüt sondan. En çok min(%25, 150 ms) kırpılır (nota sonu düşüşü, sonraki notaya erken geçiş).
5. **Nota çekirdeği** = sabitlenme → bırakılma. Çekirdek ortancasından > 100 c uzak kareler atılır (kısa oktav/harmonik
   sıçraması; ürünün `AYKIRI_CENT`'i). Bütün nota kaymışsa ortanca da kayar, gerçek hata korunur. Çekirdekte < 3 kare
   kalırsa V1'de gri, V2/V3'te eski merkez kullanılır.
6. **Merkez:** vibratonun tam döngüleri üzerinden ortalama (ortanca yukarı kesişmeleri arası, periyot 3,5–9 Hz, en uzun
   tutarlı dizi). Tam döngü yoksa %10 kırpılmış ortalama alınır (V3'te çekirdek ortancası).

`vibratoOrtalama` (ölü ayar, hiçbir yerde okunmuyor) ve `portamentoPay` (teşhiste sabit oran kötüleştirdi) bu çerçevede
**yerini alır**: algısal birimde pencere uyarlamalıdır, `portamentoPay` uygulanmaz. Bu iki ayara dokunulmadı.

### Eşiklerin gerekçesi (gerçek ses parametreleri, `docs/olcumler/insan-parametreleri.md`; ölçümden önce sabit)

- ±35 c kararlılık bandı: vibrato ±11,9 c ortanca (p95 ±19 c), bas titremesi p95 18 c ve nota başı tonlama sapması p90
  21 c bandın içinde kalır. Alttan kayarak giriş (ortanca 103 c, p5 44 c) bandın dışında kalır.
- Sabitlenme üst sınırı min(%40, 250 ms): kayarak giriş süresi alttan ortanca 96 ms (p95 146 ms), üstten p95 160 ms.
  Sabitlenme/sesli süre ortalaması 0,10. Gerçek girişlerin p95'i sınırın içinde kalır. Daha uzunu "kayarak söylendi"
  sayılır (§3 tanımı). Kayarak girişli nota payı 0,27, %63'ü alttan.
- Bırakılma sınırı min(%25, 150 ms): nota sonu düşüşü p5 −36 c (son 80 ms), erken bırakma ortanca −19 ms (p5 −235 ms).
  Kırpma bandın dışındaki uçla sınırlıdır.
- 3 kare (48 ms) ve çekirdek ≥ 3 kare: §3 "çekirdek < 2–3 güvenilir kare ise gri" ve ürünün `CEKIRDEK_EN_AZ`'ı.

## 2. Aday varyantlar (en çok 3)

| Ad | Çekirdek < 3 kare | Merkez | Bırakılma |
|---|---|---|---|
| **V1** | gri (değerlendirilemedi) | tam döngü ortalaması | uyarlamalı |
| **V2** | eski merkez (gri yok) | tam döngü ortalaması | uyarlamalı |
| **V3** | eski merkez (gri yok) | çekirdek ortancası | uyarlamalı |

Taban: ürün varsayılanı (`ScoringSettings()`, `algisalPerde = null`). Ölçüm yolu Söyle sonucu ürün yoludur:
`SoyleSonrasiOlcum.olc` (X2 ürün: SwiftF0 + kapı) → `oktavla` (Basic Pitch kör oktav) → `Scorer.evaluate`. Aynı kareler
her varyantla puanlanır. Ölçüm testi `K082AOlcumTest` (`K082A=egitim|disarida|gercek`), tablolar `scripts/k082_a_olc.py`.

## 3. Veri ve bölme

- **İnsanlaştırılmış külliyat** `testdata-ozel/insan-dogrusu-v1` (K-082 §4.3; üreteç `scripts/insan_korist.py`,
  parametreler gerçek 4 kayıttan). Eser bazlı sha1 bölmesi: `docs/olcumler/insan-dogrusu-v1-bolme.json`. Eğitim 110 kayıt
  (55 eser), dışarıda tutulan 54 kayıt (27 eser), test 36 kayıt (18 eser). Aynı eser iki kümede yoktur. Her kayıtta doğru
  eş (`temiz`) ve hata eşi (`hatali`) vardır.
- **Seçim yalnız eğitimde.** Dışarıda tutulan küme seçilen varyant ve taban için **bir kez** koşar. Test kümesi bu işte
  koşmaz.
- **Gerçek 5 kayıt** (teşhisle aynı seçim: tek partili, hakemli 4 + hakemsiz S/T\*) ayrı satırdır. Taban ve üç varyant
  raporlanır ama seçime girmez. Sentetik titreme gerçeğin yaklaşık yarısıdır ve Tenor için gerçek kayıt yoktur. Bu yüzden
  **gerçek ile sentetik çelişirse gerçek kazanır** (§5).

## 4. Ölçüler (her satırda değerlendirilemeyen oranı yanında)

- **Haksız kırmızı:** doğru eşte etiketli notalardan değerlendirilenler içinde doğruluk < 0,5 olanların payı. Parti parti
  (S, A, T, B) ve toplam. Gerçekte doğru nüfus hakemin `UYUYOR` dediği ya da etiketlemediği notalardır (teşhisle aynı).
- **Değerlendirilemeyen (gri):** etiketli notalarda `evaluated = false` payı. Parti parti, doğru ve hata eşinde ayrı.
- **Hata yakalama:** hata eşinde hatalı notalardan değerlendirilenler içinde kırmızı (doğruluk < 0,5) payı. Satırlar
  ayrıdır: yarım ses (±100), tam ses (±200), oktav, yanlış nota, pes/tiz 100/200 c. Bunların birleşimi "yakalama"dır.
  Pes/tiz 50 c ayrı satırdır (bilgi). 50 c kırmızı eşiğinin (57 c) altında kaldığı için yeşil olmayan payı raporlanır,
  kırmızı beklenmez. Eksik nota bilgi satırıdır.
- **Hızlı nota (< 150 ms):** haksız, yakalama ve gri ayrı satır.
- **A2 (gerçek, `GercekPuanTest`):** `ALGISAL=<seçilen>` ve taban. Hata yakalama ≥ %99, oktav ≥ %98 gerilemez. Zaman
  yetmezse "koşulmadı" diye yazılır ve ürüne alma önerisi bu koşula bağlanır.

## 5. Seçim ve karar kuralı

**Eğitimde uygunluk** (hepsi gerekir):
1. Gri her partide ≤ %10. Toplam gri tabandan en çok +0,5 puan (doğru ve hata eşinde ayrı). Gri artarak gelen iyileşme sayılmaz.
2. Yakalama gerilemez: birleşik yakalama ≥ taban − 0,5 puan. Oktav ve yarım ses satırlarında her biri ≥ taban − 1 puan.
3. Hızlı nota haksız kırmızısı tabandan kötü değildir.

**Uygunlar içinde seçim:** toplam haksız kırmızısı en düşük olan seçilir. Fark ≤ 0,1 puan ise grisi düşük olan, o da
eşitse sıra V3 > V2 > V1 (basit olan). Haksız kırmızısı tabandan düşük olan uygun varyant yoksa yöntem dışarıya gitmeden
**TUTMADI** sayılır.

**Dışarıda tutulan kümede TUTTU** için hepsi gerekir: toplam haksız kırmızı tabandan düşük, hiçbir partide +0,5 puandan
çok kötüleşme yok ve 1–3 numaralı koşullar dışta da sağlanıyor.

**Gerçek 5 kayıtta** seçilen varyantın toplam haksız kırmızısı tabandan kötüyse ya da bir partide +1 puandan çok
kötüleşiyorsa yöntem **TUTMADI** sayılır (gerçek kazanır). Gerçek hata notalarında (`KAYIT_SAPMASI`) kırmızı sayısı da
raporlanır.

DoD satırları (§7: her partide ≤ %5, gri ≤ %10, yakalama ≥ %98, A2 ≥ %99) ayrıca raporlanır. Tutması ürüne alma demek
değildir (ayrı karar, §8).

## 6. YASAKLI'dan farkı

- **Y-12 (F-a plato/vibrato merkezi)** ve **Y-14 (A1 v1–v2):** sabit eğim eşiğiyle (400 c/sn) en uzun platoyu arıyor,
  4–8 Hz sinüs uyduruyor ve belirsizlikte gri veriyordu (F-b). A plato aramaz. Notanın kendi seviyesine göre bandın
  içine giriş anını (sabitlenme) ve çıkışını arar, bunlar üst sınırlıdır. Sinüs uydurmaz, tam döngü ortalaması alır.
  Gri yalnız çekirdek < 3 karede verilir (V1), V2/V3'te hiç gri yoktur. Pencere notanın yazılı başından başlar, ürünün
  sabit payı uygulanmaz. Y-12/Y-14 gerçek kayıtta değil, eski hedefli ölçerle (HedefliOlcer) ölçülmüştü. A, Söyle'nin
  bugünkü SwiftF0 + kapı + kör oktav yolunda ve insanlaştırılmış külliyatta ölçülür.
- **portamentoPay (teşhis, 07.12):** notanın sabit oranı kırpılıyordu (0,2 → %4,7; 0,3 → %6,2). A'da kırpma oranı
  sabit değildir. Kayış yoksa hiç kare atılmaz, kısa notada pencere daralmaz.
- **Y-30 (kısa ani sıçrama bölütünü dışlama, ≥ 300 c, ≤ 1 sn):** oktav hatalarını gizledi. A yalnız çekirdek
  ortancasından > 100 c uzak tek tek kareleri atar, bu ürünün `merkezPerde` kuralıyla aynıdır. Bütün nota kaymışsa
  ortanca da kayar.
- **Y-39 (nota düzeyi medyan + nota başı tepesi, hızlı nota):** A nota başını X4 tepesinden değil, perde eğrisinin
  kararlılığından bulur. Kısa birim (kontur yolu) A'nın kapsamı dışında kalır.
- **Y-52 (bas uzun pencere):** kestiriciyi değiştiriyordu. A kestiriciye dokunmaz, yalnız kareleri seçer ve ortalar.

## 7. Sınırlar ve varsayımlar

- Sentetik külliyatın zamanlaması plan zamanıdır (eşlikle Söyle). Gerçek kayıtlarda zaman `KayitAnalizi` hizasıdır
  (teşhis varsayımı 1).
- Kontrol çekirdeği bağlandı (bayrak kapalı). Kontrol ölçümü gerçek kayıtta eşlik algısı yüzünden %100 gri olduğu için
  (teşhis) bu ön-kayıtta ölçüt değildir. Zaman kalırsa bilgi satırı olarak eklenir.
- Başarısız varyantlar `YASAKLI-YONTEMLER.md`'ye Y-160…Y-169 aralığından yazılır.

## Ek 1 (ölçümden önce, 07.12.2026; tek kayıtlık duman koşusundan sonra, seçim sonucu görülmeden)

- Duman koşusu (eğitimden 1 kayıt, eşlikli) gösterdi: eşlikli kayıtlarda ürün ölçeri kimi notada eşliğin perdesini
  ölçüyor (yüzlerce cent). Bu A'nın kapsamı dışında. Tablolara **Eşliksiz / Eşlikli** sütunları bilgi olarak eklendi.
  Seçim ve karar kuralı (§5) değişmedi, toplam üzerinden işler.
- Kontrol bilgi satırı: `K082A_KONTROL=1` ile ürün Kontrol motoru taban ve `algisalPerde = V<seçilen>` olarak koşar.
  Yalnız seçilen varyantla ve süre yeterse koşar. Ölçüt değildir.

## Ek 2 — ölçüm düzeltmesi (07.12.2026, eğitim sonucu görülmeden)

- `KulliyatVeri.planli` yazılı zamanı 50 noktada bir örneklenmiş `tempo_haritasi`'ndan kuruyor. Fermata ve cümle
  sonlarında notayı 0,1–0,4 sn kaydırıyor (eğitimde 110 kaydın 76'sında). Bu, doğru söyleyişte yapay geçiş hatası
  üretiyor. Sentetik ölçüm artık `KulliyatVeri.planliKesin` kullanıyor (K-082 D, 6949866): hedef partinin notaları
  etiketteki kesin `plan_bas`/`plan_son` zamanını alıyor ve i. etiket i. notaya eşleniyor.
- `planli` ile başlamış eğitim koşusu (≈ 30 kayıt) **düzeltme öncesi** sayılıp durduruldu. Sonuçları tabloya girmedi
  ve okunmadı (yalnız tek kayıtlık duman koşusu Ek 1'de görüldü). Eğitim baştan koşar. Gerçek kayıtlar etkilenmez.

## Ek 3 — eğitim sonucu (V1–V3) ve yeni aday V4 (07.12.2026; V4 ölçülmeden önce yazıldı)

**Eğitim (110 kayıt, `planliKesin`), doğru eş, haksız kırmızı ve gri.** Taban %5,35 (211/3941; gri %9,8). V1 %4,46
(gri %11,2, +1,42 puan). V2 %4,96 (gri %10,5, +0,66). V3 %4,88 (gri %10,5, +0,66). Yakalama taban %97,6, V1 %97,7,
V2/V3 %97,6. Oktav ve yarım ses en çok −0,05 puan. Hızlı nota aynı.
**§5'e göre üçü de UYGUN DEĞİL:** gri artışı +0,5 puan sınırını aşıyor (V1 +1,42, V2/V3 +0,66). Soprano grisi tabanda
da %14,2. Bu yüzden "her partide ≤ %10" koşulunu hiçbir yöntem tek başına sağlayamaz. Bu koşul DoD satırı olarak
raporlanır, seçim yalnız "gri artışı ≤ +0,5 puan" koşuluyla yapılır (açıklama, kural gevşetme değil).
**Teşhis (eğitimde, taban ↔ V2, doğru eş):** (a) Gri artışının tamamı `DEG_YOK_ARKAPLAN`'dan geliyor (36 nota griye
geçti, 7'si çıktı). Pencere notanın başına genişleyince güvenilmeyen kare oranı (kapı) yükseliyor. (b) V2'de 34 kırmızı
düzeldi, 30 yeni kırmızı çıktı. Yenilerin çoğunda merkez yüzlerce/binlerce cent (−592, +1912, −1500, +1397): ikinci
yarının ortancası, ölçerin sıçradığı (eşlikli kayıtta eşliğin perdesi, oktav kayması) karelere oturmuş. Ürünün bütün
pencere ortancası bunu çoğunlukla engelliyordu.

**V4 (4. ve son aday):** V2 + (i) seviye = bütün pencerenin ortancası (ürün `merkezPerde` gibi çoğunluk; hedef yok),
(ii) güvenilir kare oranı (değerlendirilemedi kararı) eski sabit paylı pencerede denetlenir, yani algısal pencere gri
üretmez. Eşikler değişmedi. Seçim kuralı §5 ve yukarıdaki açıklamayla aynı. V4 eğitimde uygunsa ve haksızı V1–V3'ün
uygun olanlarından düşükse seçilir, dışarıya yalnız o gider. Uygun değilse yöntem A TUTMADI: V1–V4 YASAKLI'ya yazılır.
Not: V4, V1–V3'ün eğitim sonucu görüldükten sonra eklendi. Dış küme bu sonradan eklemenin denetimidir.

## Ek 4 — sonuç (V4 eğitim + gerçek)

V4'ün eğitimdeki haksız kırmızısı %5,35'te kaldı (211 → 211), gri de değişmedi. §5'e göre V4 uygun değil, çünkü
haksız kırmızı tabandan düşük değil. Gerçek kümede %4,5'ten %4,7'ye çıktı. **Yöntem A TUTMADI.** Dışarıda tutulan
küme harcanmadı. Ayrıntı `docs/olcumler/k082-A-sonuc.md`'de, YASAKLI'da Y-160…Y-162.
