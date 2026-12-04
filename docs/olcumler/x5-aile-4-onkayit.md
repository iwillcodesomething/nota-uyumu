# X5 aile 4 — ÖLÇÜM KATMANI (bayrak `s`): ön-kayıt (04.12.2026, ölçümden önce)

Çerçeve: `docs/gorevler/X5-AILE-ORTAK.md`. Bu belge ilk ölçümden önce commit edilir; sonradan değişen her şey
"ön-kayıttan sapma" başlığıyla sonuna eklenir.

## Gerekçe

Üç karar katmanı ailesi (Y-38 r, Y-39 p, Y-41 q) tek yarıda tutmadı. Aile 2'nin OOF çözümlemesi: doğru söylenen hızlı
notaların %6,8'inde ölçülen merkez ton kaymasından > 100 c uzak, eklenen hataların %6,3'ü < 60 c görünüyor. Kök: hızlı
notada SwiftF0'ın kare kare perdesi (16 ms kareler, kısa bağlam). Bu aile karar katmanına değil ölçüme dokunur.

## Yöntem (s)

Hızlı notada (yazılı/çalınan süresi < 250 ms ve akor grubunda tek; `X5Ogrenilmis.hizliMi` ile aynı tanım) perde kare
kare değil, notanın kararlı penceresindeki TÜM sesten TEK spektral kestirimle bulunur. Kod
`core/src/commonMain/kotlin/com/notauyumu/core/X5Spektral.kt`; `SoyleSonrasiOlcum.olc` içinde `if (x5.s)` dalı
(HedefliOlcer'den sonra, oktav kararından önce).

- **Pencere:** notanın eser zamanındaki yazılı penceresi [baş, son) ((a) açıksa nota başı bükümüyle hizalanmış zaman;
  ölçümlerle aynı örnek → eser zamanı eşlemesi tersine çevrilir). Başından G·süre dışlanır (portamento/geçiş; sentetik
  legato geçişi sürenin %35–55'i). Kalan parça < 30 ms ise nota değişmez.
- **Kestirici (hedefsiz; yazılı perdeye hiç bakmaz):**
  - `SHS`: Hann pencereli parçanın genlik spektrumu (sıfır dolgulu FFT), aday f0 55–1100 Hz, 10 c adım:
    S(f0) = Σ_{h=1..10} 0,84^(h−1) · A(h·f0) (Hermes alt harmonik toplamı); en büyük S, parabolik inceltme.
  - `ACF`: bütün parçanın tek normalize fark fonksiyonu (YIN biçimi, tek pencere = bütün parça; kare kare değil),
    eşik 0,15 altındaki ilk çukur (yoksa en küçük), parabolik inceltme.
  - Kestirim yoksa (sessiz parça, ACF çukuru > 0,5, SHS'de enerji yok) nota değişmez.
- **Uygulama:** notanın penceresindeki güvenilir ve sesli (midi ≠ null) her karenin perdesi tek kestirimle değiştirilir.
  Sessiz, güvenilmez ve kapının kapattığı karelere dokunulmaz (kapı kararı ve R-5 aynı; ölçülebilen nota kümesi değişmez,
  değerlendirilemeyen ölçüm katmanında artamaz). Yavaş notalar (≥ 250 ms) değişmez. Oktav kararı (Basic Pitch) sonra
  her zamanki gibi.

## YASAKLI farkı

- **Y-1 / Y-3 / Y-4:** kestirim hedefsiz; yazılı perde ne aday aralığında ne seçimde kullanılır. Hiçbir kare hedefe göre
  atılmaz; yalnız sesli güvenilir karenin perdesi notanın kendi sesinden gelen tek değerle değişir.
- **Y-37** (j: SwiftF0–YIN KARE uyumu; k: komşuya göre ±1200/±1902 c katlama): kare kare iki kestirici uyumu ya da katlama
  yok; tek kestirici, notanın bütün kararlı penceresi (tek FFT / tek fark fonksiyonu).
- **Y-38** (r: SwiftF0 + YIN + Basic Pitch nota düzeyi oylaması): oylama yok; tek kestirim, SwiftF0'ın yerine geçer.
- **Y-39** (p: kare medyanı ile nota düzeyi tek perde): kare perdelerinin medyanı değil; kareler hiç kullanılmaz, perde
  ham sesin bütün pencereden spektrumundan / otokorelasyonundan.
- **Y-12** (plato/vibrato merkezi): plato aranmaz; vibrato ortalaması spektral kestirimde kendiliğinden.
- **Y-13** (belirsizde gri): kestirim yoksa nota eskisi gibi; hiçbir nota bu yüzden griye dönmez.

## Aşama 1 — teşhis (seçim değil; yalnız dev ÇİFT yarı)

Komut: yeni `X5STeshisTest` (jvmTest; ürünle aynı `urun` zinciri: SoyleSonrasiOlcum + X2 kapısı + Basic Pitch oktav
kararı; X5TeshisTest ile aynı parça ve yarı seçimi). Ölçüm bayrakları a,f (aile 2'nin seçtiği ölçüm) ve ayrıca bayraksız.
Her nota: d = güvenilir sesli karelerin ortancası − yazılı perde (cent), T = ortanca(d_j, j ∈ i±4, j ≠ i) (aile 2 ile aynı
tanım, `X5Ogrenilmis`), r = d − T.

- **M1:** doğru hızlı notalarda (temiz sürümün tüm hızlı notaları + hatalı sürümün hatasız hızlı notaları) |r| > 100 c oranı.
- **M2:** eklenen hatalı hızlı notalarda |r| < 60 c oranı.
- Her satırda: ölçülemeyen hızlı nota oranı (d yok), n.
- Varyantlar (4): kestirici {SHS, ACF} × G {0,25; 0,50}. Taban = s kapalı (aynı a,f ölçümü).

**Eşik (durma kuralı):** en iyi varyantta (M1 + M2 toplamı en küçük) M1 ve M2'nin İKİSİ de tabanın en çok yarısına inmeli
ve ölçülemeyen hızlı nota oranı artmamalı. Tutmazsa dur: tek yarıya gidilmez, puanlama ölçülmez, raporlanır.

## Aşama 2 — seçim (yalnız eşik tutarsa; dev ÇİFT yarı, X5TeshisTest)

Adaylar: aşama 1'in seçtiği varyantla `s`, `a,f,s`, `a,f,q,s` (q ağırlıkları s'siz ölçümle eğitildi; yeniden eğitilmez),
`a,b,c,d,f,h,i,s`. Ölçütler X5-AILE-ORTAK'taki gibi (< 150 ms haksız ≤ %5, < 100 ms ayrıca; hızlı yakalama ≥ %95; hızlı
değ. yok ≤ %10 (hatasız ve hatalı ayrı); komşu 3 notada haksız genelden ≤ 1 puan; genel haksız tabandan (`X5_YONTEM=`)
gerilemez). Kural: ölçütlerin hepsini sağlayanlar içinde hızlı yakalaması en yüksek; yoksa haksız ve değ. yok kısıtlarını
sağlayanlar içinde en yüksek yakalama ("tutmadı" yazılır); o da yoksa en düşük hızlı haksız.

## Aşama 3 — karar (dev TEK yarı, BİR kez)

Seçilen aday ve taban (`X5_YONTEM=`) dev tek yarıda bir kez. Ölçütlerin hepsi tutarsa gerçek kayıt denetimi için komut
ana oturuma verilir (GERCEK_SES=1 burada koşturulmaz); tutmazsa bayrak `s` kapalı kalır, YASAKLI önerisi rapora.
Değerlendirilemeyeni artırarak gelen iyileşme sayılmaz. Test kümesine dokunulmaz.

## Sonuç — aşama 1 teşhisi (04.12.2026; dev ÇİFT yarı, 10 parça; `X5STeshisTest`)

Ürün dalı denetimi: 12 kayıtta `SoyleSonrasiOlcum.olc(x5 = a,f,s)` teşhisteki `uygula` ile bit-aynı (fark 0).
Oranlar ölçülen notalar içinde; ölçülemeyen hızlı nota (d yok) her varyantta aynı (yapı gereği): a,f doğru %9,8 /
hata %13,6; bayraksız %17,9 / %18,4.

| ölçüm a,f | M1 doğru \|r\|>100 (n=1143) | bunun oktavı (> 600 c; aşağı) | M2 hata \|r\|<60 (n=89) |
|---|---|---|---|
| taban (s kapalı) | %6,0 | %1,8 (%0,3) | %12,4 |
| SHS G25 | %32,1 | %23,8 (%5,2) | %10,1 |
| SHS G50 | %30,8 | %23,4 (%5,4) | %9,0 |
| ACF G25 | %27,1 | %23,5 (%16,5) | %5,6 |
| ACF G50 | %22,0 | %18,5 (%12,2) | %5,6 |

Bayraksız ölçümde aynı yön: taban M1 %7,9 / M2 %9,5; en iyi ACF G50 M1 %25,5 / M2 %7,1.

**Eşik tutmadı → durduldu** (tek yarıya gidilmedi, puanlama ölçülmedi). M2 en çok %12,4 → %5,6'ya iniyor (yarıya
yakın, yarı değil); M1 her varyantta 4–5 kat kötüleşiyor. Kök: hedefsiz tek kestirim oktavda kararsız — SHS çoğunlukla
bir oktav YUKARI (tenor/bas zayıf temel: Bas %39, Tenor %33 oktav), ACF çoğunlukla bir oktav AŞAĞI; oktav kararı (Basic
Pitch) bunları düzeltmiyor. Oktav dışı kalan M1 (M1 − oktav): taban %4,2, ACF G50 %3,5, SHS G25 %8,3 — yarım ton
düzeyinde bile belirgin kazanç yok. Ürün tabanı kare düzeyinde hedefli akış + oktav kararıyla oktavı tutuyor; bütün
pencereden tek kestirim bu bilgiyi kaybediyor. Bayrak `s` kapalı kalır (kod ve birim testleri kapalı bayrakta).
