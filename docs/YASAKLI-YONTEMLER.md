# Denenip geri alınan yöntemler (tekrarlanmaz)

Burada ölçümle denenmiş ve iyileştirmediği için geri alınmış yöntemler durur. Aynı yöntemi yeniden denemek isteyen,
önce buradaki farkını yazar (GOREV-7 §2, GOREV-v4-EK2 §0.2). Kaynak: commit mesajları ve GERCEK-TEST-SONUCLARI.

| # | Yöntem | Ne zaman | Ölçüm (önce → sonra) | Neden geri alındı |
|---|---|---|---|---|
| Y-1 | Hedefte (hedefli kanıtta) ses yoksa ölçmeme (YIN'e düşmeden boş) | G5 T1 | canlı gösterge yanlış söyleyişte boş; e2e 3 hata | ürün davranışını bozdu |
| Y-2 | Öbür partilerin o anki perdesindeki YIN ölçümünü arka plan sayma | G5 T1 | Soprano haksız ceza %7,5 → %10,0 | iyileştirmedi |
| Y-3 | Oktav adayını hedefli kanıtla (HedefliPerde) doğrulama | G5 T1 | oktav yakalama %98,3 → %95,7 | gerileme |
| Y-4 | 35–150 c'de YIN'i hedefli kanıtla değiştirme | G6 T1 | Bas %8,5; belirsizlik Alto 5 → 96 c, Bas 10 → 112 c | gerileme |
| Y-5 | "Tepe sahibi" kuralı (refineOnsets) | G6 T7 | hata yakalama %98,8 → %98,6, payla %99,1 → %98,8 | kapalı (tepeSahibi=false) |
| Y-6 | Yumuşak tempo çapa zinciri | G6 T7 | Kızılcık Bas haksız %9,9 → %12,8 | kapalı (capaCeza=0) |
| Y-7 | Tuttide partilerin başlangıç olasılıklarını toplama | G6 T9 | %95 214 ms, kaçırma %4,02 | iyileştirmedi |
| Y-8 | Uzlaşma yoksa çapa kurmama | G6 T9 | %95 229 ms, kaçırma %4,62 | iyileştirmedi |
| Y-9 | Aynı perdeli birleştirmeyi yalnız legato/bağla sınırlama | G5 T10 | Bisiklet %0 → %1,0, Soprano %6,4 → %11,0 | gerileme (K-026) |
| Y-10 | Kare düzeyinde kısıtlı DTW (yerel hizalama, deneme 1) | G7 A3 | tek parti %95 150,3 → 152,2 ms | gerçek değişimleri sildi |
| Y-11 | Aday tepeler arasında kısıtlı zincir (yerel hizalama, deneme 2) | G7 A3 | tek parti %95 → 162,0 ms | gerileme |

Anahtar sözcükler (arama için): oktav, hedefli, YIN, tepe, arka plan, hoparlör (K-024: puanlama kapalı), AEC (K-017:
yankı silici bağlanmadı), gürültü (bu tabloya EK2 E3'te eklenecek).
