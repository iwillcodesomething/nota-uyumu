# v5 F2 tur 2 — KontrolMotoru ön-kaydı (ölçümden ÖNCE commit edilir)

Tarih: 04.12.2026. Dal `v5-f2-tur2` (taban c6ee382, v5-kontrol). Tur 1: `docs/olcumler/v5-f2-onkayit.md` (+ Ek 1).
Bu belge motorun tur 2 değişikliklerinin dev koşusundan önce yazıldı; aday ızgaraları ve seçim kuralları sonradan
değiştirilmez (değişirse tarihli Ek, eski satır silinmez). **Seçim yalnız dev (150) yarısında; test yarısına dokunulmaz.**
Ölçüt tanımları tur 1 §2 ile aynı (`KontrolKulliyatTest` + `NotaDegerlendirme`); her satırda değerlendirilemedi oranı
verilir, değerlendirilemedi artışıyla gelen iyileşme ayrıca belirtilir (kural 3).

## 0. Tur 1 dev sonucu (taban; c6ee382, n = 150)

Yer doğru %90,1 / yanlış %3,8 / bulamadım %6,1 (ilgisiz doğru ret 19/19); hata yakalama %70,3 (değ. yok %18,9); tür
%96,2; haksız ceza temiz %3,07 (değ. yok %9,3) / gürültü %9,17 (%4,8) / eşlik %9,09 (%84,2); ton ±10 c %91,6.

## 1. Kâhin analizi (ritim; motor yok, yalnız külliyat doğruluğu, dev)

Gerçek başlangıçlar (`kayit_bas`) ve yazılı zamanlar (form açılmış) ile, hatasız + etkilenmemiş 1868 nota, ERKEN/GEC 100 ms
27, 200 ms 23 hata (`scripts/kontrol_ritim_kahin.py`; ölçüt değil, tasarım sorusu):

| Yöntem (kâhin başlangıçlarla) | E = 80 ms: haksız / 100 ms / 200 ms | E = 100 ms | E = 120 ms |
|---|---|---|---|
| a) iki komşu + yerel tempo (tur 1 motoru) | %2,5 / 15/27 / 21/23 | %1,1 / 10/27 / 21/23 | %0,6 / 7/27 / 20/23 |
| b) sol/sağ 3 komşuya Theil–Sen, dış kestirim | %6,1 / 10/27 / 19/23 | %3,4 / 6/27 / 19/23 | %2,0 / 5/27 / 19/23 |
| c) iki komşu tarafı 2–3 komşu ortancası | %3,1 / 15/27 / 20/23 | %1,4 / 11/27 / 20/23 | %0,9 / 7/27 / 20/23 |
| p) tempo eğrisi BİLİNİYOR (plan_bas; üst sınır) | %3,2 / 20/27 / 23/23 | %1,0 / 15/27 / 23/23 | %0,1 / 8/27 / 23/23 |

Gözlem: külliyatta şarkıcı başına doğal atak sapması bağımsız N(0, A/2), |·| ≤ A, A ∈ [0, 120] ms; eklenen ritim hatası
100/200 ms bunun üstüne biner. Tempo eğrisi tam bilinse bile (p) 100 ms eşikte hatasızların %1,0'ı eşiği aşar ve 100 ms
hatalarının yalnız %56'sı yakalanır; %99 yakalama + ≤ %1 haksız aynı anda **ilke olarak imkânsız** (iki dağılım örtüşüyor).
Bu bir külliyat tasarımı gözlemidir; ölçüt gevşetilmez, "ritim 100 ms" satırı tutmayacak diye raporlanır. Göreli
zamanlamanın sınırı: (a) zaten iki taraflı ve yerel tempolu; çok komşulu doğru uydurma (b, c) iyileştirmiyor (fermata ve
rit. sıçramaları tek taraflı uydurmayı bozuyor). Motorun tur 1 haksız ritminin çoğu (temizde 7 notanın 7'si) başlangıç
ölçümü doğru, doğal sapması 65–117 ms olan şarkıcılarda.

## 2. Değişiklikler (hepsi `SembolikKontrolMotoru.Ayar`'da; kapalı varsayılanla tur 1 ile aynı sonuç)

R. **Ritim:** iki komşulu göreli ölçüm aynı. (R1) Kaydın kendi zamanlama yayılımı σ̂ = 1,4826 × ortanca|z| (kaydın bütün
ritmi ölçülen notaları; hedefe bakmaz); eşik T = max(E_r, c × σ̂). (R2) Belirsizlik bandı B: |z| ≥ T + B → ERKEN/GEC;
T − B ≤ |z| < T + B → gri (OLCULEMEDI). (R3) |z| ≥ tavan → gri (ölçülen başlangıç başka notanın olabilir).
E. **Eşlik:** (E1) yer aramasına yalnız partinin yazılı perde aralığının ± b yarım ses içindeki kayıt bölütleri girer (ölçüm
değişmez; en az 4 bölüt kalmazsa süzgeç yok). (E2) oktav bandı dışında |s| ≥ 1200 + 150 c → gri (şarkıcı hatası değil
çıkarım/eşlik kilidi). Eşlik algı eşiği 0,14 aynı (tur 1 kuralı). NMF ayırma (`NmfAyirma`) jvmMain'de ve eser zamanlamasına
bağlı; commonMain motorda (web aynı kod) kullanılmaz.
Y. **Yer:** (Y1) kesik son nota: bölgenin son notasının bölütü kaydın son k saniyesine uzanıyorsa yer aralığına girmez.
(Y2) bitiş çapası: ikinci geçişte iyi eşleşmelerin bitişleri (ardından bitişik, farklı perdeli nota) de bükme çapası; DP
yeniden. (Y3) özdeş bölüm: ikinci (örtüşmeyen) eşleşme puanı ≥ o × birinci VE yazılı ölçüleri birincininkilerle yarıdan az
örtüşüyorsa Bulunamadi. (Y4) kısa kayıt: bölüt sayısı < n ise Bulunamadi.

## 3. Aday ızgarası ve seçim kuralı (dev; tek tek, aşağıdaki sırayla, önceki seçilmiş değerle)

1. **Yer** (sırayla Y1 → Y2 → Y3 → Y4 → E1): Y1 k ∈ {0, 0,08, 0,15, 0,3}; Y2 {kapalı, açık}; Y3 o ∈ {kapalı, 0,75, 0,80,
   0,85}; Y4 n ∈ {0, 6, 8}; E1 b ∈ {kapalı, 3, 5}. Kural: önce yanlış yer (yeri olan + ilgisiz) en az; sonra doğru yer en
   çok; sonra hata yakalama (HEPSI) en çok; eşitlikte kapalı / en küçük değişiklik.
2. **E2** {kapalı, açık}: eşlik ve HEPSI haksız cezası düşüyor VE hata yakalama (HEPSI) düşmüyorsa açık.
3. **Ritim** E_r ∈ {80, 100, 120} ms × c ∈ {0; 2; 2,5; 3} × B ∈ {0, 20} ms (tavan kapalı): temizde ERKEN/GEC kaynaklı haksız
   ≤ %1 VE gürültüde ≤ %2,5 (Ek 1 kuralı) sağlayanlar arasında ERKEN+GEC yakalaması en yüksek; eşitlikte değ. yok en az.
   Hiçbiri sağlamazsa iki koşulun ritim haksız toplamı en küçük olan ve "tutmadı".
4. **R3** tavan ∈ {kapalı, 300 ms}: seçilen ritimle; haksız (HEPSI) düşüyor VE ERKEN/GEC yakalama düşmüyorsa 300.
5. Sonda seçilmiş ayarla bir tam dev koşusu; tablo tur 1 → tur 2, her satırda değ. yok.

## Ek 1 (04.12.2026, Y3'ün ilk dev koşusundan SONRA; nedenle)

Y3'ün ilk uygulamasında "başka yazılı ölçüler" ölçü KÜMELERİNİN örtüşmesiyle (< yarı) sınanıyordu; kd-0023'te (tekrarlı
form, gerçek çalınma 11–20 = yazılı 11, 12, 5…12; bulunan 3–12) iki aday aynı yazılı ölçüleri büyük ölçüde paylaştığı
için (%89) özdeş sayılmadı ve hiçbir aday değişmedi. Ön-kaydın niyeti ("tekrarla aynı ölçüler değil") ölçütün kendi
"aynı yer" tanımıyla (KontrolKulliyatTest.yerDogruMu: baş ve son yazılı ölçü ±1) uygulandı: iki adayın baş VE son yazılı
ölçüsü ±1 içinde değilse özdeş. Izgara (0,75 / 0,80 / 0,85) ve seçim kuralı aynı; seçim bu düzeltilmiş uygulamayla yapıldı.

## Sonuç (dev, n = 150; her satırda değerlendirilemedi; c6ee382 → tur 2 seçilmiş ayar)

Seçimler (§3 kuralıyla): Y1 k = 0,08 (0,08/0,15/0,3 eşit, en küçük); Y2 açık (yer eşit, yakalama %70,3 → %71,6);
Y3 o = 0,80 (0,75 ile yanlış eşit %0,8, doğru %88,5'e karşı %90,1); Y4 kapalı (6 eşit, 8 doğru %85,5); E1 kapalı (±3/±5:
yanlış %0,8 → %1,5); E2 açık (haksız %4,2 → %4,0, eşlik %13,0 → %11,8, yakalama aynı); ritim E_r 120 ms, c 2,5, B 20 ms
(koşulu sağlayan iki adaydan ERKEN+GEC yakalaması yüksek olan: %38 / %34); R3 tavan kapalı (300 ms: haksız %2,4 → %2,1 ama
ERKEN/GEC yakalama %38 → %36, kural gereği kapalı).

| Satır (hedef) | Tur 1 | Tur 2 |
|---|---|---|
| Yer doğru (≥ %98) / yanlış (0) / bulamadım | %90,1 / %3,8 / %6,1 | %90,1 / %0,8 (1: kd-0135) / %9,2 |
| İlgisizde doğru ret | 19/19 | 19/19 |
| Hata yakalama HEPSI (≥ %99), değ. yok | %70,3, %18,9 | %65,5, %23,6 |
| PERDE / OKTAV yakalama (değ. yok) | %82,1 (17,9) / %76,9 (23,1) | %80,6 (19,4) / %76,9 (23,1) |
| ERKEN / GEC yakalama (değ. yok) | %40,0 (32,0) / %60,0 (12,0) | %32,0 (40,0) / %44,0 (28,0) |
| 100 ms ritim hatası (ERKEN+GEC, n = 27) | %33,3 | %14,8 |
| Doğru ölçü (≥ %98) / tür (≥ %95) | %98,1 / %96,2 | %99,0 / %96,9 |
| Haksız temiz (≤ %2), değ. yok | %3,07, %9,3 | %0,70, %11,5 |
| Haksız gürültü (≤ %5), değ. yok | %9,17, %4,8 | %5,10, %6,1 |
| Haksız eşlik (≤ %5), değ. yok | %9,09, %84,2 | %11,8, %83,7 |
| Haksız HEPSI, değ. yok | %4,16, %22,9 | %2,38, %25,7 |
| Ton ±10 c kayıt payı (değ. yok) | %91,6 (%6,1) | %89,3 (%9,2; düşüş yalnız bulamadım artışından) |

Değerlendirilemedi artışıyla gelen kısım (kural 3): haksız ceza düşüşünün bir bölümü ritim bandının griye çevirmesinden
(temizde değ. yok +2,2, gürültüde +1,3 puan); yanlış yer düşüşü bulamadım artışıyla (+3,1 puan) geldi; hata yakalama
düştü (ritim eşiği 120 ms + bant: 100 ms hataları kâhin sınırının da altında).

Tutmayanlar ve kök neden: (1) ritim yakalama — §1 kâhin analizi: külliyatta doğal sapma ≤ 120 ms ile 100 ms hata örtüşüyor,
ilke olarak ayrılamaz (külliyat tasarımı; ölçüt gevşetilmedi). (2) eşlik — işaretlenmeyen 4 eşlikli kayıtta (algı puanı
0,05–0,13; eşliksizlerin üst ucu 0,16) eşliğe kilitlenmiş oktav (4) ve büyük başlangıç kayması (4, 392–673 ms); algı
puanı iki grubu ayırmıyor; NMF ayırma commonMain'de yok. Y2 eşlikte haksızı %9,1 → %13,0 artırdı (yer/yakalama kuralı
seçti). (3) yer — 6 eşlikli kayıtta çıkarım dağınık (kapsama < 0,6), kd-0135'te 13,6 sn'lik fermatalı nota ve ardından
AYNI perdeli yazılı nota (bitiş çapası yalnız farklı perdede); özdeş kuralı 3 doğru kaydı (kd-0008/0064/0101) bulamadıma çevirdi.
