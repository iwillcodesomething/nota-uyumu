# K-128 ön-kayıt: Söyle ekranında sessizken elektrik uğultusunun canlı kırmızı yapması (15.12.2026)

## Neden
Ekrem (13–14.12): "ben hiçbi şey söylemesem bile kırmızıya dönüyo"; "tamamen sessizdi ... yine de durduk yere böyle hata
veriyor". Sentetik ölçümde SwiftF0 canlı zinciri sus + 50/60 Hz uğultuda notaların yarıdan fazlasını kırmızı yapıyor
(dev 266–295/450). K-127 yalnız düzlüğe bakıyordu ve held-out'ta vibratosuz uzun doğru notayı da attı (Y-247).

SwiftF0 uğultunun perdesini şebeke frekansının kendisi olarak veriyor (50 Hz → midi 31,35; 60 Hz → 34,51). Şebeke
frekansının katları (50/100/150/200, 60/120/180/240 Hz) eşit düzende notalardan 35–50 c uzaktır.

## Aday (dev'de seçildi, held-out'tan önce donduruldu)
`CanliNotaSayaci.ekle`: art arda 50 sesli karenin (≈ 1,16 sn) perde aralığı ≤ 12 c **ve** aralığın ortası 50 ya da 60 Hz'in
1.–4. katına ≤ 15 c ise koşu uğultu sayılır; koşunun önceki kareleri renkten geri alınır, koşu sürdükçe kare eklenmez
(nota gri kalır). K-127'den tek fark şebeke koşulu.

Bilinen ödün: doğru notadan 20–35 c tiz/pes ve 1,16 sn boyunca 12 c içinde düz söylenen ses, şebeke katına düşerse gri
kalır. Sentetik "+20 c tiz düz söyleyiş" senaryosunda hiç kare atılmadı.

Held-out kümesinin K-127 sonucuna bakıldıktan sonra tasarlandığı için held-out 701–705 kullanılmaz; yeni küme 801–805.

Dev (9 parti: 119, 401–403, 501–505; `duragan_ton`):

| Senaryo | Kural kapalı kırmızı / gri | Aday kırmızı / gri |
|---|---|---|
| Sus + uğultu 50 Hz 0,02 / 0,005 | 295 / 110, 292 / 113 | 0 / 450, 0 / 450 |
| Sus + uğultu 60 Hz 0,02 / 0,005 | 267 / 118, 266 / 118 | 0 / 450, 0 / 450 |
| Doğru (vibratolu) | 0 / 17 | 0 / 17 |
| Doğru + uğultu 50 Hz 0,005 | 0 / 20 | 0 / 19 |
| Kısık −20 dB | 0 / 12 | 0 / 12 |
| Doğru vibratosuz | 0 / 15 | 0 / 15 |
| Kısık vibratosuz −20 dB | 0 / 15 | 0 / 15 |
| Doğru vibratosuz +20 c | 0 / 14 | 0 / 14 |
| Uzun yanlış, vibratolu / vibratosuz | 70/72, 72/72 | 70/72, 72/72 |

Doğru söyleyişte hiçbir kare atılmadı (doğru + uğultuda 4/10284).

## Ölçütler (held-out, bir kez; gevşetilmez)
Held-out: `K128_KUME=heldout` (801–805, ikisi tenor), aday ve `K127_CENT=0 K128_SEBEKE=0`.

1. Sus + uğultu (50/60 Hz, 0,02/0,005): kırmızı ≤ notaların %1'i (her senaryo).
2. Doğru söyleyiş (vibratolu, vibratosuz, kısık, kısık vibratosuz, doğru + uğultu, vibratosuz +20 c): kırmızı kural
   kapalıdan fazla değil, gri artışı ≤ notaların %1'i (her senaryo).
3. Uzun yanlış notalar (vibratolu ve vibratosuz): yakalama kural kapalıyla aynı.
4. `CanliNotaSayaciTest` bütün testleri yeşil (K-119, K-120, K-123, K-126 ölçütleri).

Biri tutmazsa aday geri alınır ve YASAKLI-YONTEMLER'e yazılır. İddia sentetik ölçümle sınırlı: gerçek uğultunun
harmonik yapısı ve telefonun gürültü bastırması farklı olabilir; telefonda ayrıca denenmeli.

## Sonuç (held-out, 15.12.2026; dört ölçüt tuttu)

| Senaryo (801–805, 246 nota) | Kural kapalı kırmızı / gri | Aday kırmızı / gri | Ölçüt |
|---|---|---|---|
| Sus + uğultu 50 Hz 0,02 / 0,005 | 156 / 71, 156 / 71 | 0 / 246, 0 / 246 | 1 tuttu |
| Sus + uğultu 60 Hz 0,02 / 0,005 | 136 / 59, 136 / 59 | 0 / 246, 0 / 246 | 1 tuttu |
| Doğru, kısık, doğru + uğultu | 0 / 7, 0 / 7, 0 / 6 | aynı (atılan kare 0) | 2 tuttu |
| Vibratosuz, kısık vibratosuz, vibratosuz +20 c | 0 / 8, 0 / 9, 0 / 9 | aynı (atılan kare 0) | 2 tuttu |
| Uzun yanlış, vibratolu / vibratosuz | 39/40, 40/40 | 39/40, 40/40 | 3 tuttu |
| `CanliNotaSayaciTest` | – | 21/21 yeşil | 4 tuttu |

Aday üründe kaldı (K-128). Held-out 801–805 harcandı.

Ölçüt dışı gözlem (dev, `ses_yokken_kirmizi_yok`, rapor): kulaklıkta öbür parti çalarken (hedefli ölçer eşlik notalarını da
arıyor) aynı uğultuda kırmızı parti başına 0–7 kaldı (toplam 19/450). Bu senaryo ön-kayıtta yoktu; sıradaki iş.
