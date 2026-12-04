# X5 aile 1 — NOTA DÜZEYİ (bayrak `p`): ön-kayıt

Tarih: 04.12.2026. Ölçümden ÖNCE yazıldı ve commit edildi (K-061, ANA-TALIMAT-v5 §3 (1), `docs/gorevler/X5-AILE-ORTAK.md`).

## Yöntem

Hızlı notayı komşularıyla birime katıp birim merkezini puanlamak (ürün) ya da kare kare kurallarla düzeltmek (tur 1–3)
yerine: her hızlı nota kayıttaki kendi nota başından sonraki notanın nota başına kadar olan parçaya oturtulur ve o
parçanın kararlı kısmının tamamından TEK perde kararı (bir merkez, bir güven) verilir.

1. **Ölçüm** (`SoyleSonrasiOlcum.olc`, `x5.p`): X4 (A) nota başı modeli (`NotaBasi.olasilik`, 16 kHz ses + SwiftF0 izi;
   dışarıda tutulan F1 %98,4) kayıttan nota başı olasılığını verir; tepeler `X5Sinir.tepeler` ile (eşik
   `NotaBasiAgirlik.YASLA_ESIK` = 0,7, ±3 kare). Tepe zamanları ölçümlerle AYNI eser zamanı fonksiyonuyla (a açıksa
   bükümle) eser zamanına çevrilir ve en yakın ölçüme `PitchSample.notaBasiSn` olarak işlenir. Ölçülen perde, güvenilirlik
   ve kapı kararı değişmez; yalnız zaman bilgisi eklenir.
2. **Puanlama** (`Scorer.evaluate`, `x5.p`), yazılı süresi < `SURE` olan her akor grubu için:
   - Nota başı `b0`: notanın yazılı başına en yakın tepe, pencere `[s − min(80 ms, ½·önceki süre), s + min(80 ms, ½·süre)]`
     (X4 (A) yaslama penceresi; `X5Sinir.notaPenceresi` ile aynı). Bulunamazsa → **eski davranış**.
   - Sonu `b1`: sonraki grubun yazılı başına aynı kuralla eşlenen tepe (> `b0`); yoksa yazılı son + (`b0` − `s`).
   - Kararlı kısım `[b0 + geçiş, b1)`, geçiş = min(`G`, %25·(`b1` − `b0`)) (nota başı çevresi dışlanır).
   - Kararlı kısımdaki güvenilir sesli kare sayısı ≥ `K`, güvenilir oranı ≥ `minEvaluated` (0,6) ve karelerin yarısından
     fazlası kendi medyanlarının ±50 c içinde (öz tutarlılık; hedefe bakmaz) → nota TEK birim: merkez = sapmaların
     medyanı (akort düşülmüş, en yakın akor üyesine), güven = medyana ±50 c uyumlu kare oranı; puan ürünün nota puanı
     (`notaPuani`, tolerans / kırmızı eşiği aynı). Karar verilen grup hiçbir birim kuralıyla (kısa nota, aynı perde,
     melizma) komşuya katılmaz.
   - Koşullardan biri tutmazsa (nota başı yok, kararlı kısım kısa / az kare, tutarsız) → **eski davranış** (birim kuralları;
     kısa nota komşuya katılır). Yöntem kendisi hiçbir notayı griye çevirmez (gri artmasın).
3. Yazılı (hedef) perde yalnız puanlamada sapmayı hesaplamak için kullanılır; ölçme, kare seçme, güven ve sınır
   kararlarının hiçbiri hedefe bakmaz (Y-1, Y-3, Y-4).

## YASAKLI farkı

| Y | Neydi | p'nin farkı |
|---|---|---|
| Y-24 / Y-25 / Y-27 / Y-29 | X4 (A) nota başı modelinin kendisini değiştirmek (lojistik/32 birim/L2, Basic Pitch onset'i, bağlam/ağırlık/eşik, 2. aşama sınıflandırıcı) | Model ve eşik olduğu gibi (seçilmiş X4 (A) modeli, F1 %98,4); yeniden eğitim, ek onset kaynağı ya da eşik ayarı yok. Model yalnız nota SINIRI için kullanılır. |
| Y-12 | Plato/vibrato merkezi (F-a): bütün birimlerde merkez platodan + vibrato uydurması | Merkez düz medyan; plato/vibrato uydurması yok; yalnız hızlı notalarda; birim değil nota başından nota başına parça. |
| Y-36 | Kare düzeyi kalıntı kuralları (önceki notanın perdesindeki kareyi 30–120 ms dışlama, sesli kare azsa gri/katma, kırmızı için kararlı kanıt) | Hiçbir kare perdesine göre (önceki / komşu notanın perdesine yakınlık) dışlanmaz; dışlama yalnız ölçülen nota başından geçen zamana göre; karar kare düzeyi değil nota düzeyi (tek medyan + öz tutarlılık); kararsızlıkta gri değil eski davranış. |
| Y-37 | SwiftF0–YIN kare uyumu, komşu perdesine göre oktav katlama | Tek kestirici (ürün zincirinin perde kaynağı); katlama yok; komşu notanın perdesi hiç kullanılmaz. |
| Y-1 / Y-3 / Y-4 | Hedefe bakarak ölçmeme / doğrulama / değiştirme | Ölçüm aynen; sınır sesten, güven öz tutarlılıktan. |
| X5 (a), (b) | (a) çapalarla genel zaman bükümü, (b) yazılı başa göre geçiş dışlama; puanlama yine kare/birim düzeyi | p her notayı kendi ölçülen nota başından sonrakinin başına kadar alır ve notayı birimden ayırıp tek karar verir. |

## Serbest parametreler (yalnız dev ÇİFT yarıda seçilir)

| Parametre | Aralık |
|---|---|
| `SURE` (nota düzeyi karar verilen yazılı süre üst sınırı) | 0,15 / 0,25 sn |
| `G` (nota başından sonra dışlanan geçiş üst sınırı) | 0,02 / 0,04 / 0,06 sn |
| `K` (kararlı kısımda en az güvenilir sesli kare) | 2 / 3 |
| Bayrak birleşimi | `p` / `p,f` / `p,a` / `p,a,f` (f: ifade düzeyinde kapı, gri için; a: SwiftF0 16 ms ızgarası + büküm) |

Sabit (seçilmez): tepe eşiği 0,7; arama penceresi min(80 ms, ½ süre); uyum ±50 c, çoğunluk; güvenilir oran 0,6.
Toplam 48 yapılandırma; p parametre ızgarası bir koşuda (ölçüm parametreden bağımsız), bayrak birleşimi başına bir koşu.

## Seçim kuralı (çift yarı)

**Güncelleme (04.12, ölçümden önce; ana oturum bilgisi #59):** gerçek kayıtta a,b,c,d,f,g,h hızlı yakalamayı %20 → %99,2
çıkarıyor ama doğru hızlı notada haksız cezayı %4,9 → %10,5'e (< 100 ms %0 → %30; genel %4,2 → %8,6) çıkarıyor; sentetik
haksızı çok iyimser gösteriyor (%5,1). Gerçekte bağlayıcı kısıt HAKSIZ CEZA olduğundan seçim haksızı önceliklendirir:

1. Önce haksız ölçütleri (1, 4, 5) çift yarıda tutan yapılandırmalar; bunlar içinde bütün ölçütleri tutan varsa onlardan,
   yoksa hepsinden: hızlı (< 250 ms) haksız cezası en düşük olan; eşitlikte (≤ 0,2 puan fark) < 150 ms haksız düşük,
   sonra hızlı yakalama yüksek, sonra hızlı değ. yok düşük.
2. Haksız ölçütlerini tutan yoksa: hızlı haksız + genel haksız artışı en düşük olan.

Seçimden sonra dev TEK yarıda BİR kez seçilen yapılandırma ve taban (`X5_YONTEM=` boş) koşulur. Gerçek kayıt denetimi
(haksızın asıl ölçüldüğü yer) için kuyruk komutu ana oturuma verilir.

## Ölçütler ve karar kuralı (tek yarı; aynen, gevşetilmez)

1. < 150 ms notada haksız ceza ≤ %5; < 100 ms ayrıca ≤ %5.
2. Hızlı (< 250 ms) notada hata yakalama ≥ %95.
3. Hızlı nota değerlendirilemeyen (temiz) ≤ %10 (hatalı sürümdeki değ. yok da raporlanır).
4. Zincirleme: hızlı notanın 3'er komşusunda haksız ceza − genel ≤ 1 puan; hatalı hızlı notanın komşusunda
   hatalı − hatasız sürüm ≤ 1 puan.
5. Genel (temiz) haksız ceza tabandan (aynı yarıdaki taban koşusu) yüksek değil.
6. A1, A2 (≥ %99), X2–X4 gerilemez: burada ölçülmez (ağır); bayrak kapalı kaldığı için ürün değişmez; gerçek kayıt
   denetimi komutu ana oturuma verilir.

Her satırda değ. yok yazılır; değ. yok artarak gelen iyileşme sayılmaz. 1–5 tek yarıda tutarsa yöntem ana oturuma
"aday" olarak önerilir (bayrak yine kapalı; gerçek kayıt + A1/A2 denetimi ana oturumda). Tutmazsa "tutmadı", bayrak
kapalı, YASAKLI'ya yazılmak üzere sayılarıyla raporlanır.

## Ek 1 (04.12, çift yarı A sonuçlarından SONRA, B ölçülmeden önce)

**Çift yarı, ön-kayıtlı yöntem (A: karar verilen nota birimden ayrılır), 48 yapılandırma:** hiçbiri tutmadı. Hızlı yakalama
en çok %71,3 (a,f,p s250 g40 k2; taban %18,1), hızlı haksız %0,9–2,4 (taban %0,2), genel haksız %0,7–1,8 (taban %0,2 →
ölçüt 5 ✗), < 150 ms haksız %1,1–3,1; hatalı hızlının komşusu hatalı/hatasız %1,9–3,6 / %1,1–1,9 (taban %2,6 / %0,4; taban
da ölçüt 4'ü tutmuyor). f'siz birleşimlerde hızlı değ. yok %14,0 → %16,4–18,1: yöntem kendisi notayı griye çevirmese de
karar verilen notayı birimden ayırınca, kararsız kalan komşu hızlı nota yalnız kalıyor ve kapı kareleri birimin
çoğunluğu olunca gri oluyor ("gri artmasın" ✗).

**B (ek varyant, `pAyir=false`, "üstüne yaz"):** birimler eskisi gibi kurulur ve puanlanır; yalnız nota düzeyi karar
verilen hızlı notanın sonucu o kararla değişir. Böylece kararsız notalar ve birim komşuları bit bit tabanla aynı kalır
(gri artamaz). Gerekçe: ön-kayıttaki "karar yoksa eski davranış" ilkesinin daha sıkı uygulaması; A'nın gri artışı
gözlendikten sonra eklendi (sonradan eklendiği için açıkça yazılıyor). Izgara: `p`, `p,f` × SURE × G × K (24 + 24). Seçim
kuralı ve tek yarı kuralı aynı (tek yarıda yine bir kez). Ayrıca teşhis sayacı (karar / nota başı yok / parça boş /
güvenilir az / kare az / tutarsız) eklendi; puanı değiştirmez.

## Ek 2: çift yarı seçimi (04.12, tek yarıdan ÖNCE)

B (`u`) çift yarı: hiçbir yapılandırma tutmadı. Hızlı yakalama `p` %40,5–57,5, `p,f` %42,7–59,3 (A'dan düşük: kararsız
notalar tabanın birim yolunda kalıyor); hızlı değ. yok `p` %12,3–13,1 (taban %14,0), `p,f` %6,0–6,3; genel haksız %0,5–1,0
(taban %0,2, ölçüt 5 hepsinde ✗). Karar sayacı (temiz+hatalı, s250): hızlı grupların ~%37'sinde X4 (A) nota başı
(≥ 0,7) pencerede yok, ~%7–14'ünde güvenilir oran az (kapı), ~%1 kare az, ~%1 tutarsız → karar ~%48–54.

Haksız ölçütlerini (1, 4, 5) tutan yapılandırma yok (5 her birinde ✗) → seçim kuralı 2: hızlı haksız + genel haksız artışı
en düşük olan: **`p`, SURE 0,15, G 0,04, K 3, B** (hızlı haksız %0,7, genel %0,5; G 0,06 bit bit aynı, küçük olan alındı).
Bu değerler `X5Yontem` varsayılanı yapıldı (`X5_YONTEM=p`). Tek yarıda bir kez bu ve taban koşulur.

## Sonuç: dev TEK yarı (dışarıda tutulan, 30 parça; bir kez; `docs/olcumler/x5-aile-1-sonuc.json`)

| Satır (hızlı = < 250 ms) | Taban | p (s150 g40 k3 B) | Ölçüt |
|---|---|---|---|
| < 150 ms haksız (n) | %0,0 (965) | %1,3 (987) | ≤ %5 ✓ |
| < 100 ms haksız | %0,0 | %2,1 | ≤ %5 ✓ |
| hızlı haksız (değ. yok) | %0,3 (%14,0) | %1,1 (%12,8) | bilgi |
| hızlı yakalama (değ. yok) | %14,1 (%12,6) | %42,1 (%11,6) | ≥ %95 ✗ |
| hızlı değ. yok (temiz) | %14,0 | %12,8 | ≤ %10 ✗ |
| genel haksız (değ. yok) | %0,2 (%13,9) | %0,7 (%13,1) | tabandan yüksek değil ✗ |
| komşu tüm − genel | 0,0 puan | 0,0 puan | ≤ 1 ✓ |
| hatalı hızlının komşusu hatalı / hatasız | %1,9 / %0,1 | %2,1 / %0,6 | fark ≤ 1 ✗ (1,5 puan; tabanda 1,8) |

Karar sayacı (tek, temiz+hatalı): karar 782, nota başı yok 1046, güvenilir az 278, kare az 110, tutarsız 12 → hızlı
(< 150 ms) grupların yalnız %35'inde nota düzeyi karar verildi. **Tutmadı** (2, 3, 4, 5). Bayrak kapalı kalır
(`X5Ayar.URUN` değişmedi). Kök: (1) X4 (A) nota başı (≥ 0,7) hızlı notaların ~%47'sinde notanın ±min(80 ms, ½ süre)
penceresinde yok (model 10 ms kare/±12 bağlamla uzun-kısa nota sınırına eğitildi; hızlı legato/dizi geçişinde tepe zayıf);
(2) karar verilen notalarda bile doğru notada haksız artıyor (genel %0,2 → %0,7): SwiftF0 hızlı notada yanlış perde
veriyor (tur 2–3 kökü) ve medyan bunu tek karara taşıyor. Değ. yok azalması (%14,0 → %12,8) gerçek, ama yakalama
artışı yetersiz.
