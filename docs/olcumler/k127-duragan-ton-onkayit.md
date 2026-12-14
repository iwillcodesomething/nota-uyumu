# K-127 ön-kayıt: Söyle ekranında sessizken durağan uğultunun canlı kırmızı yapması (14.12.2026)

## Neden
Ekrem (13–14.12): "ben hiçbi şey söylemesem bile kırmızıya dönüyo"; "tamamen sessizdi sadece ben söyledim kulaklıkla ama
yine de durduk yere böyle hata veriyor". K-123 kulaklık sızıntısını büyük ölçüde çözdü; kalan bir kaynak sabit perdeli
uğultu (şebeke 50/60 Hz ve harmonikleri, fan, kulaklık gürültü önleme tıslaması). Sentetik ölçümde SwiftF0 zinciri
sus + 50 Hz uğultuda (rms 0,02) notaların yarıdan fazlasını kırmızı yapıyor; YIN zinciri yapmıyordu.

İnsan sesi uzun süre tamamen düz kalmaz: vibratosuz söyleyişte bile perde birkaç cent oynar. Uğultu ise saniyelerce
aynı perdede durur.

## Aday (dev'de seçildi, held-out'tan önce donduruldu)
`CanliNotaSayaci.ekle`: art arda 50 sesli karenin (≈ 1,16 sn) perde aralığı ≤ 12 cent ise bu koşu durağan ton sayılır;
koşunun daha önce eklenmiş kareleri geri alınır ve koşu sürdükçe kare eklenmez (nota gri kalır). Sessiz ya da güvenilmez
bir kare koşuyu bitirir. Başka hiçbir şey değişmez (sonuç ekranı, puan, ≥ 12 c oynayan ses).

Bilinen ödün (tasarım gereği): makine gibi 1,16 sn boyunca 12 cent içinde kalan gerçek ses de gri kalır. Sentetik
vibratosuz söyleyişte en dar pencere 13,5 c (dev ızgara taraması); uğultuda en geniş pencere 11,9 c.

Dev (9 parti: 119, 401–403, 501–505; `duragan_ton`):

| Senaryo | Kural kapalı kırmızı / gri | Aday kırmızı / gri |
|---|---|---|
| Sus + uğultu 50 Hz 0,02 | 295/450 / 110 | 0/450 / 450 |
| Sus + uğultu 50 Hz 0,005 | 292/450 / 113 | 0/450 / 450 |
| Sus + uğultu 60 Hz 0,02 | 267/450 / 118 | 0/450 / 450 |
| Sus + uğultu 60 Hz 0,005 | 266/450 / 118 | 0/450 / 450 |
| Doğru (vibratolu) | 0/450 / 17 | 0/450 / 17 |
| Doğru + uğultu 50 Hz 0,005 | 0/450 / 20 | 0/450 / 19 |
| Kısık −20 dB | 0/450 / 12 | 0/450 / 12 |
| Doğru vibratosuz | 0/450 / 15 | 0/450 / 15 |
| Kısık vibratosuz −20 dB | 0/450 / 15 | 0/450 / 15 |
| Uzun yanlış (200/100 c), vibratolu | 70/72 | 70/72 |
| Uzun yanlış, vibratosuz | 72/72 | 72/72 |

Doğru söyleyişte hiçbir şarkı karesi atılmadı (doğru + uğultuda 4/10284 kare).

## Ölçütler (held-out, bir kez; gevşetilmez)
Held-out: `K127_KUME=heldout` (tohum 701–705, ikisi vibratosuz), aday ve `K127_CENT=0`.

1. Sus + uğultu (50/60 Hz, 0,02/0,005): kırmızı ≤ notaların %1'i (her senaryo).
2. Doğru söyleyiş (vibratolu, vibratosuz, kısık, kısık vibratosuz, doğru + uğultu): kırmızı kural kapalıdan fazla değil,
   gri artışı ≤ notaların %1'i (her senaryo).
3. Uzun yanlış notalar (vibratolu ve vibratosuz): yakalama kural kapalıyla aynı.
4. `CanliNotaSayaciTest` bütün testleri yeşil (K-119, K-120, K-123, K-126 ölçütleri).

Biri tutmazsa aday geri alınır ve YASAKLI-YONTEMLER'e yazılır. İddia sentetik ölçümle sınırlı; gerçek uğultu ve
gürültü önleme tıslaması telefonda ayrıca denenmeli.

## Sonuç (held-out, 14.12.2026; ölçüt 2 tutmadı, aday geri alındı)

| Senaryo (5 parti, 243 nota) | Kural kapalı kırmızı / gri | Aday kırmızı / gri | Ölçüt |
|---|---|---|---|
| Sus + uğultu 50 Hz 0,02 / 0,005 | 160 / 48, 160 / 48 | 0 / 243, 0 / 243 | 1 tuttu |
| Sus + uğultu 60 Hz 0,02 / 0,005 | 167 / 54, 167 / 54 | 0 / 243, 0 / 243 | 1 tuttu |
| Doğru, kısık, doğru + uğultu | 0 / 8, 0 / 9, 0 / 10 | aynı | 2 tuttu |
| Doğru vibratosuz | 0 / 10 | 0 / 11 | 2 tuttu |
| Kısık vibratosuz −20 dB | 0 / 9 | **1** / 9 | **2 tutmadı** |
| Uzun yanlış (vibratolu, vibratosuz) | 40/40, 40/40 | 40/40, 40/40 | 3 tuttu |

Kök: parti 703'te vibratosuz söylenen uzun bir notanın 53 karesi (≈ 1,2 sn) 12 c içinde kaldı ve durağan sayıldı;
kareler geri alınınca notanın kalan birkaç karesi (geçiş) kırmızı yaptı. Yalnız düzlüğe bakan kural insan sesini uğultudan
güvenle ayırmıyor. Kod geri alındı, Y-247. Held-out 701–705 harcandı.
