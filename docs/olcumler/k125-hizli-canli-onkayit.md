# K-125 ön-kayıt: Söyle ekranında hızlı sözlü geçişlerde doğru söyleyişin kırmızı olması (14.12.2026)

## Neden
Ekrem (S25+, deneme.565/567, 150 vuruş/dk sözlü parça): hızlı notalarda "robotik söyleme beklentisi çok azalmış ama hâlâ
yetişemeyebiliyorum, tam doğru söylesem de". Canlı renk testleri (K-119/K-120/K-123) yalnız 92 vuruş/dk ve sözsüz ezgiyle
ölçülmüştü.

Tanı (dev, uygulamanın canlı zinciri SwiftF0 + `HedefliAkis` + `CanliKayma`, 120/150 vuruş/dk, kısa nota oranı 0,75,
nota başlarında ünsüz): doğru söyleyişte 227 notanın 15'i (%6,6) kırmızı. Kırmızı notaların hepsi 100–250 ms. Kare
dökümünde notanın iki ucu komşu notaların perdesiyle dolu (ölçer penceresi 46 ms, insan geçişi 40–90 ms, zamanlama
sapması); ilk 100 ms atıldıktan sonra kalan kareler ya çok az ya da bir sonraki notanın perdesi. Ortanca bu yüzden doğru
söyleyişi kırmızı yapıyor. Bazı 100 ms notalarda ölçülen perde hedefe hiç oturmuyor (ölçüm notaya yetişemiyor).

## Aday (dev'de seçildi, held-out'tan önce donduruldu)
Yalnız yazılı süresi < 0,30 sn olan notada (`CanliNotaSayaci.oran`):
1. Notanın yazılı süresi içinde (sona 50 ms pay) hedefe ±tolerans (25 c) içinde, aralarında ≤ 35 ms ve ≤ 50 c olan en az
   2 ardışık sesli kare varsa nota yeşil.
2. Yoksa eski kural; eski kural kırmızı diyorsa, aynı pencerede yanlış perdede (hata eşiği − pay ve üstü) oturmuş en az 2
   ardışık kare yoksa nota gri (kırmızı değil: ölçüm notaya yetişemedi, yanlış söylendiğine kanıt yok).

Uzun notalar (≥ 0,30 sn) değişmez. Puan ve sonuç ekranı değişmez (yalnız canlı renk).

Dev (kural kapalı → aday):

| Ölçüm | Kural kapalı | Aday |
|---|---|---|
| Hızlı sözlü doğru söyleyişte kırmızı | 15/227 | 4/227 |
| Hızlı sözlü doğru söyleyişte gri | 28/227 | 35/227 |
| Kısa notada 200 c yanlış kırmızı | 21/24 | 20/24 |
| Yanlış notanın komşusu kırmızı | 4/48 | 3/48 |
| K-120 doğru söyleyiş kırmızı (92 vuruş/dk, 9 küme) | 14/450 | 1/450 |
| K-120 yanlış uzun nota kırmızı | 72/72 | 72/72 |
| Kısık doğru söyleyiş kırmızı / kısık yanlış uzun | 10/450, 36/36 | 1/450, 36/36 |
| K-123 sızıntı kırmızı (rms ≤ 0,003) | 57 | 54 |

Ara aday (3 ardışık kare yeşil, kırmızı kuralı yok): kırmızı 15 → 13; yetmedi.

## Ölçütler (held-out, bir kez; gevşetilmez)
Held-out: `CanliNotaSayaciTest.hizli_sozlu_soyleyis` `HIZLI_KUME=heldout` (tohum 10–13), aday ve `K125_KURAL=0`.

1. Hızlı sözlü doğru söyleyişte kırmızı ≤ notaların %5'i ve kural kapalıdan az.
2. Kısa notada 200 c yanlış yakalama ≥ kural kapalı − 1 nota ve ≥ %75.
3. Yanlış notanın komşusu kırmızı ≤ kural kapalı.
4. Gri artışı ≤ notaların %5'i.
5. `CanliNotaSayaciTest` bütün testleri yeşil (K-119, K-120, K-123 ölçütleri).

Biri tutmazsa aday geri alınır ve YASAKLI-YONTEMLER'e yazılır. İddia sentetik ölçümle sınırlı; gerçek kayıtta doğrulanmadı.

## Sonuç (held-out, 14.12.2026, bir kez): tutmadı, geri alındı (Y-246)

| Ölçüm (tohum 10–13) | Kural kapalı | Aday | Ölçüt |
|---|---|---|---|
| Doğru söyleyişte kırmızı | 20/209 (%9,6) | 13/209 (%6,2) | ≤ %5 ✗ |
| Kısa 200 c yanlış kırmızı | 17/22 | 16/22 (%72,7) | ≥ 16 ve ≥ %75 ✗ |
| Komşu kırmızı | 6/44 | 2/44 | ≤ 6 ✓ |
| Gri | 18/209 | 22/209 | artış ≤ %5 ✓ |

Aday iyileştiriyordu ama ön-kayıtta "biri tutmazsa geri alınır" dendi; kod geri alındı. Held-out 10–13 harcandı; sonraki
aday için 20–23 kullanılır. Ölçüm testi (`hizli_sozlu_soyleyis`, ölçüt değil, rapor) kalıyor; kural kapalıyken bugünkü
ürünün durumunu gösterir: hızlı sözlü doğru söyleyişte canlı kırmızı dev %6,6, held-out %9,6. Tanıya göre (çıkarım)
kalan kırmızıların çoğunda canlı ölçerin perdesi 100 ms'lik notada hedefe hiç oturmuyor; sıradaki iş canlı ölçerin hızlı
geçişteki gecikmesi ve yumuşatması, renk kuralı değil. Puan (Söyle sonrası) bu senaryoda ayrıca ölçüldü: `sozlu` kabul
%97,6 (K-124 ile).
