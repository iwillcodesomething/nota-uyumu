# K-082 yöntem C sonucu: akort kayması (08.12.2026) — TUTMADI (ENGEL: genel pes/tiz denetimi)

Ön-kayıt: `docs/olcumler/k082-C-onkayit.md` (+ Ek 1). Kod: `AkortKaymasi.kt`, bayrak `ScoringSettings.akortKaymasi`
(varsayılan `null` = kapalı; kapalıyken bit bit aynı: `AkortKaymasiTest.bayrakKapaliykenBitBitAyni`, altın değer
değişiklikten önceki kodla üretildi). Ölçüm: `K082COlcumTest` (K082C=kare | puan), özet `scripts/k082c_ozet.py`. Ham
dökümler git dışında. Taban: iş dalı a08d77f birleşik (A/B/P/O/M bayrakları kapalı).

**Karar:** Ön-kayıttaki üç aday (C1 izleyen pencere, C2 ızgara + lehte, C3 nota düzeyi) ve Ek 1'de sonradan eklenen C2b
eğitimde §6 uygunluk kuralını geçemedi. Ortak neden ölçüt 5 (genel pes/tiz denetimi), C1 ve C3'te ayrıca gerçek Soprano'da
haksız artışı. Bu yüzden **dış yarı hiçbir aday için koşulmadı** (insanlaştırılmış dış 54 kayıt ve gerçek dış 2 kayıt bu
yöntem ailesi için harcanmadı), test kümesine dokunulmadı. Ürün davranışı değişmedi. YASAKLI: Y-210…Y-213.

**Ama ölçülen kazanç büyük ve hedefte:** gerçek Kızılcıklar Bass'ta haksız kırmızı %9,2 → %4,0–4,6 (28 → 12–14 nota), gri
aynı (%15,8), insanlaştırılmış yakalama aynı. Bu, K-082'de gerçek Bas satırını ≤ %5'e indiren ilk ölçüm. Engel, kazancın
kendisiyle aynı mekanizmadan geliyor (aşağıda "Neden"); kararı ürün sahibi vermeli.

## Eğitim: doğru söylenen notada haksız kırmızı (gri)

İnsanlaştırılmış eğitim (110 kayıt; payda değerlendirilen nota):

| Ayar | Soprano | Alto | Tenor | **Bas** | Toplam | Eşliksiz / Eşlikli |
|---|---|---|---|---|---|---|
| taban | %4,6 (66/1445; %14,2) | %6,9 (122/1780; %7,2) | %0,9 (3/347; %4,4) | **%5,4 (20/369; %8,7)** | %5,4 (211/3941; %9,8) | %3,7 / %11,2 |
| C1 İZLE W6-H5 | %4,5 (65) | %6,8 (121) | %0,9 (3) | **%5,7 (21)** | %5,3 (210) | %3,7 / %11,0 |
| C2 IZGARA W12 | %4,2 (61) | %6,3 (113) | %0,9 (3) | **%5,1 (19)** | %5,0 (196) | %3,3 / %10,7 |
| C3 NOTA W6 | %4,4 (64) | %6,7 (119) | %0,9 (3) | **%4,6 (17)** | %5,2 (203) | %3,4 / %11,1 |
| C2b W12 (Ek 1) | %4,2 (61) | %6,5 (116) | %0,9 (3) | **%5,4 (20)** | %5,1 (200) | %3,3 / %11,2 |

Gri hiçbir adayda değişmedi (adaylar yalnız kayma kestirimini değiştirir). Öbür ayarlar: C1 W6-H2 212, W12-H2/H5 208
(Tenor 3 → 4); C2 W6 197; C3 W12 202 (Tenor 3 → 4); C2b W6 199.

Gerçek eğitim (eser k_z_lc_klar_oldu_mu_1, 3 kayıt; hakem "doğru" notaları):

| Ayar | Kızılcık Soprano | Kızılcık Alto | **Kızılcıklar Bass** | Toplam |
|---|---|---|---|---|
| taban | %3,9 (13/334; %2,1) | %1,6 (4/244; %0,0) | **%9,2 (28/303; %15,8)** | %5,1 (45/881; %6,8) |
| C1 İZLE W6-H5 | **%6,0 (20)** | %1,2 (3) | **%5,3 (16)** | %4,4 (39) |
| C2 IZGARA W12 | %3,6 (12) | %1,2 (3) | **%4,0 (12)** | %3,1 (27) |
| C3 NOTA W6 | %4,2 (14) | %1,2 (3) | **%5,0 (15)** | %3,6 (32) |
| C2b W12 (Ek 1) | %3,6 (12) | %1,6 (4) | **%4,6 (14)** | %3,4 (30) |

Not: gerçek Bas tabanı burada 28/303 (K-082 M ile aynı); teşhisteki %6,9 beş kaydın iki Bas kaydının birleşimiydi.
Hakemin "gerçek hata" (KAYIT_SAPMASI) dediği 29 notada kırmızı: taban 14, C2 W12 12, C2b W12 11 (Bas 11 → 10 / 12).

## Eğitim: hata yakalama (insanlaştırılmış hata eşi; gri)

| Satır | taban | C1 W6-H5 | C2 W12 | C3 W6 | C2b W12 |
|---|---|---|---|---|---|
| Birleşik (yarım, tam, oktav, yanlış nota, pes/tiz 100/200) | %97,6 (613/628; %25,0) | 613 | 613 | 613 | 613 |
| Bas birleşik | %97,0 (64/66; %35,3) | 64 | 64 | 64 | 64 |
| A2 (≥ 80 c, oktav dışı) | %97,1 (477/491; %26,5) | 477 | 477 | 477 | 477 |
| Yarım ses | %95,8 (160/167; %5,6) | 160 | 160 | **159** | 160 |
| Oktav | %99,3 (136/137; %18,9) | 136 | 136 | 136 | 136 |
| Pes/tiz 50 c kırmızı payı (bilgi) | 22/41 | 19 | 14 | 14 | 14 |

Yakalama C2 W12 ve C2b W12'de tabanla nota nota aynı. C2 W6 ve C2b W6 bir Bas yarım ses hatasını kaçırdı (159/167).
Mutlak DoD: yakalama ≥ %98 ve A2 ≥ %99 **tabanda da tutmuyor** (%97,6 / %97,1), Soprano grisi %14,2 > %10; bunlar C'nin
kapsamı dışında (ölçer ve gri kuralları).

## Zorunlu denetim: "bütün parçayı yarım ses pes söyleyen yine kırmızı mı?"

Doğru eşin kareleri toptan kaydırıldı (ölçüm zincirinden sonra; ses yeniden üretilmedi). Kırmızı payı / yeşil payı:

| Küme, kaydırma | taban | C1 W6-H5 | C2 W12 | C3 W6 | C2b W12 |
|---|---|---|---|---|---|
| İnsanlaştırılmış −100 c | %93,6 / %1,1 | **%88,8** / %2,4 | %93,4 / %1,2 | %92,5 / %1,7 | %93,5 / %1,2 |
| İnsanlaştırılmış +100 c | %98,1 / %0,8 | %97,3 / %0,9 | %97,4 / %1,2 | %98,1 / %0,8 | %97,5 / %1,2 |
| İnsanlaştırılmış Bas −100 c | %95,1 / %0,8 | %94,3 | %94,9 | %95,1 | %95,1 / %0,8 |
| Gerçek −100 c | %74,1 / %4,8 | **%8,7 / %36,2** | **%51,3** / %9,5 | **%63,5 / %17,5** | %73,4 / **%6,8** |
| Gerçek +100 c | %97,0 / %1,1 | %95,8 | %94,4 | %97,0 / %1,1 | **%94,1** / %1,4 |
| Gerçek Kızılcıklar Bass −100 c | %47,9 / %10,6 | %10,9 | %47,9 / %11,6 | %25,1 / %43,6 | %45,9 / **%16,8** |
| Eşlikli −50 c yeşil | %45,6 | %51,0 | %52,1 | %44,7 | %45,6 (aday kapalı) |

Şart (ön-kayıt §3.5): ±100 c'de kırmızı tabandan en çok 1 puan düşük, yeşil en çok 0,5 puan yüksek.

- **C1 ve C3 açıkça kalıyor:** yarım ses pes kaydırılmış gerçek kayıtta notaların %36 / %18'i yeşil. Bunlar gerçekten
  "pes söyleyeni doğru sayıyor".
- **C2 kalıyor:** düşüşün tamamı Kızılcık Alto'dan (kırmızı 210 → 9 / 244); ızgara "önceki değere en yakın dal" kuralıyla
  −45 c dalına oturuyor.
- **C2b sınırda kalıyor:** insanlaştırılmışta şartı tutuyor (−100 c: kırmızı −0,1, yeşil +0,1 puan; +100 c: kırmızı
  −0,6, yeşil +0,5 puan, sınırda). Gerçekte −100 c'de
  kırmızı −0,7 puan (tutar) ama yeşil +2,0 puan (42 → 60 nota; 19'u Bas), +100 c'de kırmızı −3,0 puan (855 → 829).
- Birim testleri (sentetik, tam −100 / +100 c söyleyiş): dört adayda da 80/80 nota kırmızı
  (`butunParcadaYarimSesPesKirmiziKalir`, `anaDalIzgarasiToptanYarimSesKaymayaDegismez`). Yani "kusursuz yarım ses pes"
  hiçbir adayda affedilmiyor; sorun şarkıcının kendi sapması kaydırmaya eklendiğinde çıkıyor.
- Tabanın kendisi de gerçek Bas'ta zayıf: yarım ses pes kaydırılmış Bas kaydında tabanda bile yalnız %47,9 kırmızı
  (şarkıcı zaten +40…+50 c tiz; −100 c kaydırma ≈ −55 c eder).

## Neden (kazanç ile engel aynı mekanizma)

Şarkıcının ızgarası g kadar tizse (Bas'ta +25 → +45 c), lehte kuralıyla bir nota yazılı perdeye göre (−57, 57 + g) c
aralığında kırmızı olmaz. Kızılcıklar Bass'taki haksız kırmızıların çoğu (M teşhisi: 21/28'i 58–125 c tiz, kısa nota) bu
aralığın üst ucuna düşüyor; kazanç buradan. Aynı kural, yazılıya göre 60–100 c tiz ama şarkıcının ızgarasına yakın bir
YANLIŞ notayı da kırmızıdan çıkarır: kaydırma denetiminde görünen budur (±100 c kaydırılınca, baştan ızgaranın öbür
yanında söylenmiş notalar hedef + g yakınına düşüyor). İnsanlaştırılmış kümede bu maliyet görünmüyor, çünkü üretecin
kayması küçük (≤ 30 c) ve eklenen hatalar yazılıya göre ±100 c katları. Gerçekle sentetik çelişiyor: gerçek kazanır.

Ayırt edilemeyen: Bas'taki 58–125 c tiz kısa notalar "kaymış ama doğru" mu, "gerçekten tiz" mi? Hakem doğru diyor; hakem
de aynı ölçümlerden türetildi. Bu, kulakla doğrulanmadan çözülmez.

## Ne tuttu / ne tutmadı

| Aday | (a) haksız ≤ taban | (b) gri | (c) yakalama | (d) genel pes/tiz | Sonuç |
|---|---|---|---|---|---|
| C1 İZLE (4 ayar) | ✗ gerçek Soprano 13 → 20; Bas ya da Tenor +1 | ✓ | W12'de yarım −0,6 puan | ✗ (gerçek −65 puan) | Y-210 |
| C2 IZGARA + lehte (2 ayar) | ✓ | ✓ | ✓ (W12) | ✗ (gerçek Alto dal hatası; eşlikli −50 c yeşil +6,4 puan) | Y-211 |
| C3 NOTA (2 ayar) | ✗ gerçek Soprano 13 → 14 / 15 | ✓ | ✗ yarım −0,6 puan | ✗ (gerçek −10,7 puan) | Y-212 |
| C2b ana dal, yalnız eşliksiz (Ek 1) | ✓ | ✓ | ✓ (W12) | insanlaştırılmış ✓; gerçek ✗ (yeşil +2,0, +100 c kırmızı −3,0 puan) | Y-213 |

Kestirilen kayma (C2b W12, gerçek eğitim): Kızılcıklar Bass baş 10 sn +20 c → son 10 sn +40 c (en çok +45, sınır);
Soprano +25 → +19 c; Alto ilk 10 sn'de ana değer −41 c, son 10 sn'de +25 c (ızgara bu kayıtta kararsız; lehte kuralı
zararı önledi, kazanç da yok: 4 → 4).

## ENGEL ve karar önerisi

Ölçüt gevşetilmedi: C ürüne alınmıyor, bayrak kapalı. Karar verilmesi gereken tek şey şu:

> Eşliksiz söyleyişte, şarkıcının kendi akort ızgarasına (en çok 45 c) uyan ama yazılı perdeye göre 60–100 c sapan nota
> kırmızı olsun mu?

- "Evet, kırmızı olsun" ise C2b de kalıcı olarak YASAKLI'dadır ve gerçek Bas'ın %9,2'si akort yoluyla inmez.
- "Hayır, eşliksizde göreli perde esastır" ise ölçüt 5 gerçek kayıt için yeniden tanımlanmalı (ör. kaydırma, kaydın kendi
  ortanca sapması düşülerek) ve C2b W12 dış yarıda BİR kez koşulmalı (dış yarı bu aday için korunuyor).

Ekrem'den: Kızılcıklar Bass'ta tabanda kırmızı olup C2b'de kırmızı olmayan 14 notayı (liste git dışı dökümde) dinleyip
"doğru / tiz" demesi bu kararı veriye bağlar. Bu 14 nota tabanda 58–76 c tiz ölçülüyor (hepsi < 400 ms), C2b'de 22–56 c:
hiçbiri yeşile dönmüyor, hepsi kırmızıdan SARIYA (sınır) geçiyor; yeni kırmızı yok.

## Sınırlar

- Gerçek eğitim yarısı yansız değil (Y-49 aynı kayıtlarda ölçüldü; C2b gerçek eğitim teşhisinden türedi).
- Kaydırma denetimi ölçüm sonrası karelere uygulanır; ölçerin kaydırılmış seste farklı davranması görünmez.
- Eşlikli sınır (20 c) yalnız üretecin varsayımına dayanıyor; etiketli gerçek eşlikli kayıt yok. C2b eşliklide kapalı.
- Kontur (kısa birim) kararı C2'de birim birim seçilen kaymayla komşularına göre yapılır; ayrı ölçülmedi.
- Söyle'de "eşlik çalıyor mu" bilgisinin bayrağa bağlanması yapılmadı (ürüne alma yok).
