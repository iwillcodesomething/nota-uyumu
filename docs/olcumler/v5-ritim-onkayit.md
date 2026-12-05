# v5 ritim — gerçek doğal zamanlama sapması ve Kontrol külliyatı zaman modeli r2 (ön-kayıt; ölçümden ÖNCE commit)

Tarih: 05.12.2026. Dal `v5-ritim` (77087b8 + origin/v5-kontrol d2ca522). Ekrem kararı: **ritim ölçütü 100 ms DEĞİŞMEZ.**
Bu belge külliyat modelini değiştirip dev'de yeniden ölçmeden önce yazıldı; aşağıdaki "beklenen" satırları sonradan
değiştirilmez (değişirse tarihli Ek). Motor (`SembolikKontrolMotoru`, varsayılan `Ayar`) bu işte DEĞİŞMEZ; seçim yok.
Test yarısı yeniden üretilir ama KOŞULMAZ.

## 1. Gerçek kayıtlarda doğal sapma (ölçüm; `scripts/kontrol_ritim_gercek.py`, yalnız özet istatistik)

Veri: Ekrem'in 5 tek parti kaydı (Bisiklet Bass_yeni, J'entends soprano-tenor, Kızılcık Alto, Kızılcık Soprano,
Kızılcıklar Bass F.); `testdata-ozel/cikti-v41/dokum/*.json` (A3 tempo ölçümünün dökümü; git dışı). Her notada yazılı
konum `q` (çalınma sırasına açılmış dörtlük) ve doğru nota başı `dogru` (A/B/C üç bağımsız nota başı kestiriminin uzlaşması
+ elle etiket; 812 nota). "Birkaç parti" (J'entends Alto_Bas) ve tutti/piyanolu kayıtlar dışarıda.

Yöntem: her nota için kendisi hariç ±W dörtlük içindeki komşulara (solda ve sağda ≥ 2) Huber ağırlıklı doğrusal t = a + b·q
(yerel tempo eğilimi; rit./accel. ve tempo sıçraması pencere dışında kalır); sapma = gerçek − kestirim. Ayrıca motorun iki
komşulu göreli ölçümü z (önceki/sonraki notanın yazılı konuma göre ara değeri). Ağır yeni ölçüm yok (yalnız var olan döküm).

| Pencere / ölçüm | n | medyan | σ_MAD | \|sapma\| p50 | p90 | p95 | p99 | ≥ 50 ms | ≥ 100 ms |
|---|---|---|---|---|---|---|---|---|---|
| W = 3, yerel | 402 | +1,8 | 40,2 | 27,1 | 86,7 | 120,1 | 260,1 | %29,4 | %7,2 |
| **W = 4, yerel (ana)** | **527** | **+1,8** | **40,5** | **27,1** | **87,6** | **128,3** | **256,1** | **%27,9** | **%7,6** |
| W = 6, yerel | 638 | −0,9 | 42,9 | 29,0 | 96,1 | 158,7 | 297,1 | %30,1 | %9,2 |
| W = 4, iki komşulu z (motorun gördüğü) | 527 | 0,0 | 47,3 | 31,9 | 102,0 | 136,4 | 223,2 | %33,4 | %10,8 |

Kayıt başına (W = 4): σ_MAD 31,6 (J'entends S-T, n 178, p95 81) / 45,0 (Kızılcık A, n 93, p95 182) / 53,7 (Kızılcık S, n 177,
p95 118) / 40,5 (Kızılcıklar B, n 72, p95 214); Bisiklet B n = 7 (seyrek etiket). Nota süresine (sonraki notaya aralık)
göre σ_MAD: < 0,25 sn 40,5 (n 207), 0,25–0,5 34,1 (148), 0,5–1 44,3 (146), ≥ 1 sn 65,3 (26; p95 194). Tempoya göre: 70–100
bpm 31,8 (179, tek kayıt), > 130 bpm 46,9 (342) — kayıtla karışık, ayrı model kurulmadı.

**Ölçüm hatası (ayrı):** (a) Etiket: aynı notada A/B/C kestirimleri arasındaki fark p50 17,7 / p95 75,5 ms (2133 çift)
→ tek yöntem σ ≈ 18,6 ms; uzlaşma daha iyi (A3 tek parti medyan ~13 ms). σ_MAD'den karesel çıkarınca doğal σ ≈ 36–38 ms.
Kuyruğun bir kısmı etiket hatasıdır (fark p95 75 ms). (b) Uydurma: bir-dışarıda doğru, kestirim varyansını ~(1 + 1/n)
büyütür (n ≈ 6–12 komşu, ≤ %8). (c) Seçim yanlılığı: yalnız etiketlenebilen (temiz atak) notalar ölçüldü; belirsiz notalar
(%30–40) dışarıda → gerçek sapma büyük olasılıkla daha büyük. (d) Ürün hizalaması `uyg` aynı yöntemle σ_MAD 30,9, p95
102 ms verir ama tempo haritası düzgünlenmiş olduğundan sapmayı küçültür; doğal sapma için kullanılmadı.

**Sonuç (madde 4):** gerçek doğal |sapma| p95 = 128 ms (W 3: 120; motorun iki komşulu ölçümüyle 136) ≥ 100 ms; doğru
söylenmiş notaların %7,6'sı (iki komşulu: %10,8) 100 ms'yi aşıyor. 100 ms'lik tek nota hatası bu dağılımdan nota
düzeyinde ayırt edilemez (haksız ceza ≤ %2 hedefiyle 100 ms eşiği birlikte tutamaz). Ölçüt gevşetilmez; raporlanır.

## 2. Külliyat zaman modeli: r1 → r2 (`scripts/kontrol_kulliyat.py`, `ZAMAN_MODELI`)

- **r1 (eski):** şarkıcı başına A ∈ U[0, 120] ms, nota başı sapması N(0, A/2), |·| ≤ A. Benzetimle |sapma| p50 15,5 / p90 58 /
  p95 74 / p99 102 ms, ≥ 100 ms %1,2 — gerçekten **iyimser** (p95 74 ≪ 128).
- **r2 (yeni):** şarkıcı başına σ_s ∈ [25, 50] ms (eski `atak_sapma_sn`'den doğrusal eşleme; şarkıcı çekilişi aynı),
  nota başına %7 olasılıkla geniş kuyruk N(0, 4σ_s), ±300 ms kırpma; legato (bağlı önceki nota) notada 0 (r1 gibi).
  Benzetim: |sapma| p50 26 / p90 72 / p95 96 / p99 223 ms, ≥ 100 ms %4,6, σ_MAD 39; + N(0, 13) etiket gürültüsüyle p95 100,
  σ_MAD 41. Gerçekçi ama kötümser değil: çekirdek gerçekle aynı, kuyruk ölçülenin altında (etiket/uydurma payı).
- Sapma ayrı tohumlu akıştan (`rnd_tohum ^ ZAMAN_TOHUM`); r1'in çekilişi akıştan yine tüketilir → boşluk, perde doğal
  sapması, hata türü/yer çekilişleri aynı tohumdan aynı (duman 4/5 örnekte nota/perde/hata listesi bit-aynı; eşlikli
  örnekte pencere kenarındaki nota sayısı değişti). `dogruluk.json`'a `zaman_modeli {ad, sigma_ms}`, manifest'e `zaman_modeli`.
- Nota süresine bağlı büyüme (≥ 1 sn: σ 65) modellenmedi (n 26; varsayım).

## 3. Değişmeyenler

Ölçüt (ritim 100 ms, haksız ceza hedefleri), sözleşme `KontrolSonucu.kt`, motor ve `Ayar`, tohumlar (`--tohum 6060`, dev 150 /
test 100), eser havuzu, koşul/tarif dağılımı, hata ızgarası (ritim ±100/±200 ms), `KontrolKulliyatTest`/`NotaDegerlendirme`.
Eski külliyat `testdata-ozel/kontrol-r1/` altına taşınır (karşılaştırma için; git dışı).

## 4. Beklenen etki (dev 150, motor tur 4 = d2ca522, ayar aynı)

- Kâhin tavanı (`kontrol_ritim_kahin.py`, yöntem p = plan_bas'a göre, E = 100 ms): haksız %1,0 → ~%4–5; 100 ms yakalama
  15/27 (%56) → ~%50 (≈ yazı-tura); E = 120: haksız %0,1 → ~%3, 100 ms yakalama 8/27 → ~%30.
- Motor: ritim eşiği max(120, 2,5 σ̂) σ̂ ile büyür → ERKEN/GEC yakalama (tur 4: ERKEN %32, GEC %44; 100 ms 3/27 %11)
  düşer ya da aynı kalır; 200 ms yakalama (%75 / %67) düşer. Temizde ritim kaynaklı haksız ceza ve ritim bandı grisi
  (değ. yok) artar; haksız temiz %1,28 → %2'yi aşabilir. Perde/oktav/yer/ton/eşlik satırları ≈ aynı (±1 puan; zaman
  bükmesi küçük etkilenebilir).
- Tutmazsa: motor bu işte değiştirilmez; tablo ve kök neden raporlanır (100 ms ilke olarak ayrılamıyor, §1).

## Sonuç (05.12.2026, ölçümden SONRA; dev n = 150, motor d2ca522 varsayılan `Ayar`; test yarısı üretildi, koşulmadı)

Üretim: `kontrol_kulliyat.py --kume hepsi --dev 150 --test 100 --tohum 6060` (151 sn); dev 150 / test 100, koşul sayıları
ve eserler r1 ile aynı (`eserler/` bit-aynı). Dev'de hatasız notaların `zaman_sapma_ms` dağılımı: r1 |·| p50 14 / p90 55 /
p95 73 / p99 102, ≥ 100 ms %1,2 → r2 25 / 74 / 97 / 207, %4,7 (n ≈ 2150; benzetimle uyumlu). Çıktı ayrı kökte
(`testdata-ozel/kontrol-ritim-r2/sonuc/dev`); r1 külliyatı ve tur 4 sonucu `testdata-ozel/kontrol-r1/`.

**Kâhin tavanı** (`kontrol_ritim_kahin.py`, yöntem p, plan_bas'a göre): E = 100 ms haksız %1,0 → %4,2, 100 ms yakalama
15/27 (%56) → 13/26 (%50), 200 ms 23/23 → 22/23; E = 120: haksız %0,1 → %2,6, 100 ms 8/27 → 8/26. Tur 1 yöntemi (a,
iki komşu): E = 100 haksız %1,1 → %4,4, 100 ms 10/27 → 4/26. Beklenenle aynı.

| Satır (hedef) | Tur 4, külliyat r1 | Tur 4, külliyat r2 |
|---|---|---|
| Yer doğru (≥ %98) / yanlış (0) / bulamadım (= değ. yok) | %90,1 / %0,8 / %9,2 | %90,8 / %0,8 / %8,4 |
| İlgisizde doğru ret | 19/19 | 19/19 |
| Hata yakalama HEPSI (≥ %99), değ. yok | %66,2, %23,0 (n 148) | %63,0, %21,2 (n 146) |
| PERDE / OKTAV yakalama (değ. yok) | %80,6 (19,4) / %76,9 (23,1) | %81,8 (18,2) / %76,9 (23,1) |
| ERKEN / GEC yakalama (değ. yok) | %32,0 (36,0) / %44,0 (32,0) | %29,2 (25,0) / %32,0 (32,0) |
| 100 ms ritim (ERKEN+GEC), değ. yok | 3/27 %11,1, %40,7 | 2/26 %7,7, %30,8 |
| 200 ms ritim (ERKEN+GEC), değ. yok | 16/23 %69,6, %26,1 | 13/23 %56,5, %26,1 |
| Tür doğruluğu (≥ %95) / doğru ölçü (≥ %98) | %98,0 / %99,0 | %97,8 / %98,9 |
| Haksız temiz (≤ %2), değ. yok | %1,28, %3,4 | %3,50, %2,8 (ERKEN 3, GEC 2) |
| Haksız gürültü (≤ %5), değ. yok | %5,12, %6,1 | %6,60, %8,3 |
| Haksız eşlik, değ. yok | — (28/28 işaretli), %100 | — (28/28), %100 |
| Haksız HEPSI, değ. yok | %2,06, %27,1 (ERKEN+GEC 9) | %3,66, %29,1 (ERKEN+GEC 25) |
| Eşlik işareti (eşlikli / eşliksiz yanlış) | 28/28 / 0/122 | 28/28 / 0/122 |
| Ton ±10 c kayıt payı (değ. yok) | %89,3 (%9,2) | %89,3 (%8,4) |

Okuma: perde/oktav/yer/ton/eşlik satırları ±1 puan içinde (zaman modeli dışındaki çekilişler aynı). Ritim satırları
gerçekçi sapmayla kötüleşti: 100 ms yakalama %11 → %8, 200 ms %70 → %57; haksız ceza artışının çoğu ritimden (HEPSI
kırmızı ERKEN+GEC 9 → 25); haksız temiz hedefi (≤ %2) artık tutmuyor. Değerlendirilemedi oranları aynı düzeyde (kural 3:
değ. yok artışıyla gelen iyileşme yok).

**Madde 4 (kanıt):** gerçek kayıtlarda doğal |sapma| p95 128 ms (iki komşulu 136 ms), doğru notaların %7,6'sı ≥ 100 ms;
kâhin (gerçek başlangıçları ve tempo eğrisini bilen) E = 100 ms'de bile 100 ms hatalarının yarısını yakalarken doğru
notaların %4,2'sini cezalandırıyor. Tek bir notadaki 100 ms'lik kayma bu şarkıcıların doğal sapmasından nota düzeyinde
ayırt edilemez. Ölçüt (100 ms) gevşetilmedi; motor bu işte değiştirilmedi. Ekrem'e soru: ürün yüzeyi (ör. ardışık /
tekrarlayan sapma, bölüm düzeyi ritim özeti) mi, yoksa ölçütün bu kanıtla "tutmadı" kalması mı.
