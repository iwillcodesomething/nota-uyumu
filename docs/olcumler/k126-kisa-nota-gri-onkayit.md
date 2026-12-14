# K-126 ön-kayıt: Söyle ekranında çok kısa notada canlı kırmızı yerine gri (14.12.2026)

## Neden
K-125 (Y-246): hızlı sözlü söyleyişte (120/150 vuruş/dk) canlı renk doğru söyleyişin dev'de %6,6'sını, held-out'ta %9,6'sını
kırmızı yapıyor. Kırmızıların çoğu 100–125 ms notalar; kare dökümünde canlı ölçerin perdesi bu notalarda hedefe hiç
oturmuyor. Koro sürümünün ilk kuralı: doğru söyleyen koristi yanlış göstermemek.

Üst sınır deneyi (dev): aynı canlı karelerle sonuç ekranı puanlayıcısı doğru söyleyişte kırmızı 0/227 veriyor ama kısa
yanlış notaların yalnız 13/24'ünü yakalıyor (puanlayıcı çok kısa notayı birim içinde değerlendiriyor;
`PuanlamaKabulTest` yanlış notaları yalnız ≥ 0,2 sn notalardan seçer).

## Aday (dev'de seçildi, held-out'tan önce donduruldu)
`CanliNotaSayaci.oran`: yazılı süresi < 0,20 sn olan notada canlı renk kırmızı çıkarsa nota gri gösterilir. Başka hiçbir
şey değişmez (≥ 0,20 sn notalar, yeşil/sarı, puan, sonuç ekranı).

Bilinen ödün (tasarım gereği): 0,20 sn'den kısa yanlış söylenen nota canlı renkte kırmızı olmaz; sonuç ekranı ve anlık
nokta etkilenmez.

Dev (tohum 0–3, `hizli_sozlu_soyleyis`):

| Ölçüm | Kural kapalı | Aday |
|---|---|---|
| Doğru söyleyişte kırmızı | 15/227 | 4/227 |
| Doğru söyleyişte gri | 28/227 | 39/227 |
| Kısa 200 c yanlış kırmızı (hepsi) | 21/24 | 16/24 |
| Yanlış nota ≥ 0,2 sn kırmızı | 16/16 | 16/16 |
| Komşu kırmızı | 4/48 | 1/48 |

Denenen öbür yollar (dev): K-125 kuralı (held-out'ta tutmadı, Y-246); sonuç ekranı puanlayıcısıyla birleştirme (kırmızı 0,
yakalama 13/24, gri 43).

## Ölçütler (held-out, bir kez; gevşetilmez)
Held-out: `HIZLI_KUME=heldout2` (tohum 20–23), aday ve `K126_KURAL=0`.

1. Doğru söyleyişte kırmızı ≤ notaların %5'i ve kural kapalıdan az.
2. ≥ 0,2 sn yanlış notada yakalama kural kapalıyla aynı.
3. Komşu kırmızı ≤ kural kapalı.
4. Gri artışı ≤ notaların %8'i.
5. `CanliNotaSayaciTest` bütün testleri yeşil (K-119, K-120, K-123 ölçütleri).

Biri tutmazsa aday geri alınır ve YASAKLI-YONTEMLER'e yazılır. İddia sentetik ölçümle sınırlı.

## Sonuç (held-out, 14.12.2026; beş ölçüt tuttu)

| Ölçüm | Kural kapalı | Aday | Ölçüt |
|---|---|---|---|
| Doğru söyleyişte kırmızı | 13/217 (%6,0) | 4/217 (%1,8) | 1 tuttu |
| Yanlış nota ≥ 0,2 sn kırmızı | 13/15 | 13/15 | 2 tuttu |
| Komşu kırmızı | 8/48 | 3/48 | 3 tuttu |
| Doğru söyleyişte gri | 27/217 | 36/217 (+%4,1) | 4 tuttu |
| Kısa 200 c yanlış kırmızı (hepsi) | 19/24 | 13/24 | ödün (bilinen) |
| `CanliNotaSayaciTest` | – | 20/20 yeşil | 5 tuttu |

Aday üründe kaldı (K-126). Held-out 20–23 harcandı; sonraki hızlı söyleyiş adayı için yeni küme gerekir.
`hizli_sozlu_soyleyis` artık doğru söyleyişte kırmızıyı ≤ %5 ile denetliyor (yeni beklenti, K-126).
