# X5 aile 2 — ÖĞRENİLMİŞ KARAR (bayrak `q`): ön-kayıt (04.12.2026, ölçümden önce)

Çerçeve: `docs/gorevler/X5-AILE-ORTAK.md`, ANA-TALIMAT-v5 §3 (2). Bu belge ilk ölçümden önce commit edilir; sonradan
değişen her şey "ön-kayıttan sapma" başlığıyla bu dosyanın sonuna eklenir.

## Yöntem

Hızlı notanın (yazılı/çalınan süresi < 250 ms; tek sesli akor grubu) kararı Scorer'ın birim merkezi yerine küçük bir
öğrenilmiş sınıflandırıcıdan gelir. Yavaş notalar (≥ 250 ms) Scorer'da olduğu gibi kalır. Kod: `core/src/commonMain/
kotlin/com/notauyumu/core/X5Ogrenilmis.kt` (özellik + ileri geçiş, saf Kotlin, commonMain) ve üretilen
`X5OgrenilmisAgirlik.kt` (ağırlıklar sabit olarak; kaynak JSON `scripts/x5q_model.json`). Eğitim: `scripts/x5q_ogren.py`
(numpy). Özellik dökümü: `X5QOzellikTest` (jvmTest; ürünle AYNI `X5Ogrenilmis.ozellikler` fonksiyonu).

**Girdi kareleri:** Scorer'a verilen ölçümler (Söyle sonrası zincir: SwiftF0 + X2 kapısı + oktav kararı); yalnız güvenilir
(kapıdan geçmiş, R-5) kareler. Notanın penceresi yazılı (çalınan) başından sonuna; (a) açıksa ölçüm zamanı zaten nota
başlarına bükülmüştür. Hiçbir kare hedefe göre seçilmez, atılmaz, taşınmaz; ölçüm katmanı değişmez (Y-1).

**Özellikler (nota i, hızlı):**
- Notanın kendi kare dağılımı (hedefsiz, notanın kendi ortancasına göre): sesli kare sayısı (log), sesli oran,
  güvenilir oran (kapı/güven vekili; `PitchSample` SwiftF0 güvenini taşımaz, sesli = SwiftF0 güveni ≥ eşik), çeyrekler
  arası yayılım, MAD, kararlı kare oranı (ortancadan ≤ 30 c), ilk %25 ile orta %50 farkı, son %25 ile orta %50 farkı,
  önceki / sonraki notanın ÖLÇÜLEN merkezine ≤ 50 c kare oranı (kalıntı / erken geçiş).
- Tek hedefli özellik: d_i = ölçülen merkez (sesli karelerin ortancası) − yazılı perde (cent, ±1500 kırpılmış); aynı farkın
  komşulardaki değerleri d_{i±1}, d_{i±2} ve genel ton kayması T_i = ortanca(d_j, j ∈ i±4, j ≠ i). Modele d_i − T_i, |d_i − T_i|,
  T_i, d_{i±1} − T_i, d_{i±2} − T_i girer (türetilmiş; başka hedefli özellik yok).
- Hedefsiz komşu bağlamı: ölçülen aralıklar (m_i − m_{i−1}, m_{i+1} − m_i; m = ölçülen merkez, cent), yazılı aralığın YÖNÜ ve
  büyüklüğü (w_i − w_{i−1}, w_{i+1} − w_i; yazılı mutlak perde girmez), aralık hatası (ölçülen − yazılı aralık), yön uyuşması,
  komşu var/yok maskeleri, notanın süresi.

**Çıktı:** p = P(hatalı). Karar: p ≥ t_hi → hatalı (kırmızı, `HATA_PERDE`; |d_i − T_i| > 600 c ise `HATA_OKTAV`),
p ≤ t_lo → doğru, arası → değerlendirilemez (gri, `DEG_YOK_BELIRSIZ`). Penceresinde hiç güvenilir sesli kare olmayan hızlı
nota modele girmez, gri (ölçüm yok; kapı kapattıysa R-5 gereği zaten puanlanamaz).

**Model adayları (k-katlı çapraz doğrulamayla seçilir):** lojistik regresyon (L2 ∈ {1e-4, 1e-3, 1e-2}); tek gizli katmanlı MLP
(gizli ∈ {8, 16}, tanh, L2 ∈ {1e-4, 1e-3}; Adam, erken durdurma yok, sabit 400 dönem, 3 tohum ortalaması). Ölçüt: parça
gruplu 5-katlı çapraz doğrulamada log-kayıp; eşit (±%2) ise küçük model.

## Eğitim verisi ve ayrım

- YALNIZ dev çift yarı (`X5_YARI=cift`, 10 parça; parça kimliği SHA-1 paritesi) etiketleri: eklenen hata = hatalı,
  değişmemiş (temiz sürümün bütün notaları ve hatalı sürümün hatasız notaları) = doğru.
- Ek eğitim parçaları: aynı üretici (`scripts/x5_kulliyat.py` `parca_uret` + `performans`) ile `testdata-ozel/x5/egitim-q/`,
  kimlik öneki `x5q-`, tohum 700000+ (dev/test tohumları 5050+ ile çakışmaz; kimlikler dev tek ve test kimlikleriyle
  ayrık — betik denetler). Sayı: 120 parça.
- Dev TEK yarı ve test kümesi eğitimde, özellik seçiminde ve eşik seçiminde KULLANILMAZ. Tek yarı: seçim bittikten sonra
  BİR kez `X5TeshisTest`. Test kümesine dokunulmaz.

## Serbest parametreler ve aralıkları (yalnız eğitim tarafında seçilir)

1. Ölçüm bayrakları (özellikleri değiştirir): {yok, f, a+f}.
2. Yavaş not puanlaması (yalnız yavaş notaları ve zincirlemeyi etkiler): {yok, c, c+h}.
3. Model ailesi ve L2 / gizli birim (yukarıda).
4. Eşikler t_lo ≤ t_hi, ızgara 0,02–0,98 adım 0,02 (tek geçişte, döküm üzerinde Python'da; X5TeshisTest ölçütleriyle
   birebir aynı sayım).

## Karar kuralı (eşik seçimi; eğitim tarafı OOF tahminleriyle)

Eğitim tarafı = dev çift ∪ egitim-q; tahminler parça gruplu 5-katlı çapraz doğrulamanın dışarıda kalan katından (OOF).
Kısıtlar: hızlı haksız ≤ %4,0 ve < 100 ms haksız ≤ %4,0 (ölçüt %5'e pay), hızlı değ. yok (hatasız ve hatalı sürüm ayrı)
≤ %8,0, komşu 3 notada haksız − genel ≤ 0,8 puan, genel haksız ≤ taban + 0,3 puan. Bunları sağlayanlar içinde hızlı hata
yakalaması en yüksek olan; eşitlikte değ. yok en düşük. Aynı seçim yalnız dev çift OOF'unda da raporlanır. Ölçüm ve yavaş
puanlama bayrakları da aynı ölçüte göre seçilir (en yüksek yakalama, kısıtlar içinde).

Son karar (tek yarı, bir kez): X5-AILE-ORTAK ölçütlerinin hepsi (< 150 ms haksız ≤ %5, < 100 ms ayrıca; hızlı yakalama
≥ %95; hızlı değ. yok ≤ %10; komşu 3 notada haksız genelden ≤ 1 puan fazla; genel haksız tabandan gerilemez; A1, A2, X2–X4
gerilemez — bunların gerçek kayıt / tam ölçüm denetimi ana oturumda). Değ. yok artırarak gelen iyileşme sayılmaz. Tutmazsa
bayrak kapalı kalır, yöntem YASAKLI'ya.

## YASAKLI farkı

- **Y-1** (hedefte ses yoksa ölçmeme): ölçüm katmanı hiç değişmez; özellikler hedefsiz SwiftF0 karelerinden. Yazılı perde
  yalnız ölçüm SONRASI tek fark özelliğinde (d_i) ve komşu değerlerinde; hiçbir kare hedefe göre atılmaz.
- **Y-3 / Y-4** (hedefli kanıtla oktav / 35–150 c düzeltme): hedefli kanıt kullanılmaz; oktav kararı ürün zincirinde olduğu
  gibi; sınıflandırıcı perdeyi değiştirmez, yalnız notanın sınıfını verir.
- **Y-13** (plato yok / ölçer belirsiz → gri, elle kural): gri bant elle kural değil öğrenilmiş olasılık bandı; genişliği
  değ. yok ≤ %8 kısıtıyla eğitim tarafında seçilir ve her satırda değ. yok raporlanır.
- **Y-36** (c'nin haksızını puanlama kurallarıyla düşürme: kalıntı bekleme, sesli kare eşikleri, kararlı kanıt): eşikli elle
  kurallar yerine aynı bilgiler (kalıntı oranı, sesli oran, yayılım) birlikte öğrenilmiş ağırlıklarla; karar nota düzeyinde
  komşu bağlamıyla (komşuların ölçülen perdeleri ve ton kayması) verilir — kare sınıfları tek başına ayırt etmiyordu (Y-36),
  bağlam ekler.
- **Y-37** (ölçüm katmanında YIN uyumu, komşuya göre katlama): ölçülen perde değişmez, katlama yapılmaz; oktav bilgisini
  model d_i − T_i ile görür.

## Ön-kayıt eki 1 (04.12.2026, yine ölçümden önce; ana oturum bilgisi #59)

Ana oturum: gerçek 4 kayıtta a,b,c,d,f,g,h hızlı yakalamayı %20 → %99,2'ye çıkarıyor ama hızlı haksızı %4,9 → %10,5'e
(< 100 ms %0 → %30) çıkarıyor; gerçekte bağlayıcı kısıt HAKSIZ CEZA, sentetik iyimser. Buna göre:

- **Bozulmalı ek eğitim kümesi** `testdata-ozel/x5/egitim-qz` (120 parça, kimlik `x5qz-`, tohum 800000+; aynı üretici +
  `scripts/x5q_egitim_kulliyat.py --zor`): her notaya önceki perdeden kayarak giriş (olasılık 0,8; hızlıda sürenin
  %25–55'i), yankılı oda (RT60 0,8–2,0 sn, DRR −6…2 dB), MP3 (48–128 kbit/sn). Yalnız sentetik; gerçek kayıtla eğitim yok.
  Eğitim tarafı = dev çift ∪ egitim-q ∪ egitim-qz.
- **Eşik kuralı (haksıza ağırlık; önceki kuralın yerine):** OOF'ta kısıtlar: temiz taraf (dev çift ∪ egitim-q) hızlı haksız
  ≤ %3,0 ve < 100 ms haksız ≤ %3,0; bozulmalı taraf (egitim-qz) hızlı haksız ≤ %5,0 ve < 100 ms ≤ %5,0; değ. yok temiz ≤ %8,
  bozulmalı ≤ %10; komşu 3 notada haksız − genel ≤ 0,8 puan; genel haksız ≤ taban + 0,3 puan. Bunlar içinde temiz taraf
  hızlı yakalaması en yüksek olan; eşitlikte haksız (iki tarafın toplamı) en düşük. Hiçbir aday kısıtları sağlamazsa
  haksız kısıtı korunur, yakalama kısıtı düşer: "tutmadı" yazılır, eşik gevşetilmez.
- Model seçimi log-kaybı yine üç kümenin birleşik OOF'unda; ayrıca küme küme raporlanır.

## Ön-kayıttan sapma 1 (04.12.2026; yalnız eğitim tarafı OOF'a bakılarak, dev TEK yarı ölçülmeden ÖNCE)

- **Özelliksiz hızlı nota:** penceresinde güvenilir sesli kare olmayan hızlı nota (temiz tarafta hızlıların %7–12'si;
  çoğu staccato) ön-kayıtta gri idi; bu tek başına değ. yok ≤ %8 kısıtını bozuyor (f ile temiz OOF %11,6). Değişiklik:
  böyle notada Scorer'ın kendi sonucu kalır (Scorer'da da sonuç yoksa gri). Yakalama bu notalarda tabanla aynı.
- **Kısıtlar sağlanmazsa seçim kuralının açıklaması:** "haksız kısıtı korunur" = hızlı ve < 100 ms haksız ile değ. yok
  (hatasız ve hatalı sürüm) kısıtları korunur, zincirleme ve genel haksız kısıtları düşer; en yüksek yakalama seçilir.
  Paylı sınırlarla (temiz haksız ≤ %3, değ. yok ≤ %8) aday yoksa ölçütün kendi sınırları (iki tarafta haksız ≤ %5,
  değ. yok ≤ %10). Bu durumda sonuç "tutmadı" yazılır.
- **eqz-m0 dökümü** (ölçüm bayraksız, bozulmalı küme) yerine yalnız f ve a+f karşılaştırıldı: m0'da özelliksiz hızlı nota
  %16–17 (kapı), değ. yok ölçütünü baştan bozuyor.

## Sonuç (04.12.2026; ayrıntı `docs/olcumler/x5-aile-2-sonuc.json`)

**Seçim (eğitim tarafı: dev çift 10 + egitim-q 120 + egitim-qz 120 parça; parça gruplu 5 kat × 3 tohum):** ölçüm a+f
(f'den az farkla daha yüksek yakalama), yavaş puanlama "yok" (c ve c+h ile özelliksiz notalarda Scorer'ın haksızı ölçütü
bozuyor, aday yok), model mlp8 (L2 1e-4; log-kayıp 0,110; lojistik 0,206, mlp16 0,110 → küçük olan), eşik t_lo 0,26 /
t_hi 0,28. Paylı kısıtları sağlayan aday yok; ölçüt sınırlarıyla (sapma 1) seçildi → baştan "tutmadı".

| OOF (eşik 0,26/0,28) | hızlı haksız | < 100 ms | değ. yok | yakalama (değ. yok) | genel haksız |
|---|---|---|---|---|---|
| dev çift | %0,9 | %2,8 | %5,3 | %75,8 (%11,7) | %0,8 |
| egitim-q | %1,8 | %3,3 | %8,2 | %79,9 (%9,0) | %1,3 |
| egitim-qz (bozulmalı) | %3,8 | %5,0 | %4,2 | %61,4 (%4,6) | %2,6 |

**Dev TEK yarı (30 parça, bir kez, `X5_YONTEM=a,f,q`) — taban (`X5_YONTEM=`) ile:** hızlı haksız %0,3 → %1,5;
< 100 ms %0 → %2,3, 100–150 ms %0 → %2,0; hızlı değ. yok %14,0 → %12,1 (hatalıda %12,6 → %9,0); hızlı yakalama
%14,1 → %79,9; genel haksız %0,16 → %0,98; komşu yavaş − genel −0,16 → −0,98 puan; hatalı hızlının komşusu hatalı/hatasız
%1,9/%0,1 → %1,3/%0,9. **Tutmadı:** yakalama < %95, değ. yok > %10, genel haksız tabandan geriledi. Bayrak q kapalı kalır.

Kök (OOF çözümlemesi): doğru söylenen hızlı notaların %6,8'inde ölçülen merkez ton kaymasından > 100 c uzak (SwiftF0 +
kısa pencere; oktav dahil), eklenen hataların %6,3'ünde < 60 c görünüyor. Bu notalar özellikle sınıflandırıcının girdisinde
ayırt edilemiyor; haksızı %3'ün altında tutunca yakalama ~%80'de kalıyor. Sınır ölçüm katmanında (Y-36, Y-37 ile aynı yön).
