# K-123 ön-kayıt: canlı renkte eşlik sızıntısı, çalan eşliğin perdesiyle ayırt etme (13.12.2026)

## Neden
Ekrem (S25+, 5.562): susarken notalar kırmızıya dönüyor. K-119 sessizlik ve gürültüde düzeltti (deneme.563), ama
K-119/K-120 ölçümleri eski canlı zincirle (YIN) yapılmıştı. Uygulamanın varsayılan canlı zinciri K-087'den beri SwiftF0 +
`HedefliAkis` + `CanliKayma` (`yeniCanliGosterge` varsayılan açık). Bu zincirle ölçünce (K-120 kuralıyla, dev 9 küme):

- doğru söyleyişte kırmızı 14/450, yanlış uzun nota 72/72 kırmızı, sessizlik / oda gürültüsü / bant sınırlı gürültüde ≈ 0;
- **susarken kulaklıktan sızan öbür parti rms 0,001'de bile notaların ≈ %90'ı kırmızı** (SwiftF0 düzeyden bağımsız
  perde veriyor; düzey kapısı yok);
- 50 Hz uğultu (rms 0,02) notaların ≈ %85'i kırmızı (bu ön-kaydın kapsamı dışında; açık olarak raporlanır).

K-121/K-122 (Y-244, Y-245) sızıntıyı ölçüm dalı ve düzeyle ayırmaya çalıştı, tutmadı. Bu aday uygulamanın zaten bildiği
bilgiyi kullanır: kulaklıkta hangi öbür parti notalarının çaldığı (`AltParti.arkaPlanNotalari`, `HedefliAkis`'e verilen).

## Aday (dev'de seçildi, held-out'tan önce donduruldu)
`CanliNotaSayaci(ayar, eslik)`; `ekle(..., duzey, hamT)`. Bir kare canlı renge **sayılmaz** (sızıntı), eğer hepsi doğruysa:
1. ölçüm penceresinin RMS düzeyi (`PitchSample.duzey`, analiz hızında son 1024 örnek) < **0,005** (normal söyleyiş
   ≈ 0,07; −20 dB kısık söyleyiş çoğunlukla bunun üstünde);
2. hedefe göre oktava katlanmış sapma **±25 c toleransın dışında** (doğru söyleyiş karesi hiç atılmaz);
3. ölçülen perde, [min(t, hamT) − 0,15 sn, max(t, hamT) + 0,05 sn] içinde çalan bir eşlik notasının perde sınıfına
   (oktav fark etmez, akort düşülmüş) **±50 cent** içinde (`hamT` `CanliKayma` düşülmemiş zaman, çünkü eşlik kulaklıkta
   gerçek zamanda çalar).

Ek olarak bir notada sızıntı sayılan kare, renge giren kareden çoksa nota **gri** kalır (sızan sesin nota geçişlerindeki
kayış kareleri eşlik perdesinden uzaktır; birkaç tanesi tek başına notayı kırmızı yapıyordu). Düzey bilinmiyorsa (web;
`duzey` null) kural uygulanmaz. Puan, sonuç ekranı ve anlık nokta değişmez.

Dev yolu (sızıntı rms 0,001–0,003 kalan kırmızı nota, 9 küme toplam; kısık yanlış: 200 c yanlış uzun nota kırmızı):

| Aday | SwiftF0 sızıntı | SwiftF0 kısık yanlış | YIN sızıntı | YIN kısık yanlış |
|---|---|---|---|---|
| K-120 (kural yok) | ≈ %90 nota | 36/36 | 0 | 19/36 |
| ±50 c, tek zaman, düzey 0,010, eşik hata | 16–29 / küme | 35/36 | — | — |
| ±75 c, iki zaman, düzey 0,010, eşik hata | 13 toplam | 35/36 | 0 | 18/36 |
| + tolerans eşiği + çoğunluk gri, ±75 c | 0 | 35/36 | 0 | 18/36 |
| + tolerans eşiği + çoğunluk gri, ±50 c, 0,010 | 0 | 35/36 | 0 | 19/36 |
| **+ tolerans eşiği + çoğunluk gri, ±50 c, 0,005** | **0** | **36/36** | **0** | **19/36** |

Seçilenin dev sonucu: SwiftF0 doğru söyleyişte kırmızı 14/450, yanlış uzun nota 72/72, kısık doğru 10/450; YIN 16/450,
72/72, 5/450. Sessizlik, oda ve bant sınırlı gürültü iki zincirde 0 kırmızı; 50 Hz uğultu YIN'de 0, SwiftF0'da ≈ %85
(açık, ölçüt dışı).

Bilinen ödün (raporlanır): koristin kısık sesle (< 0,005) ve tam öbür partinin perdesinde (±50 c) yanlış söylediği kare
canlı renge sayılmaz; normal düzeyde söylenen öbür parti perdesi kırmızı kalır. Sonuç ekranı etkilenmez.

## Ölçütler (hepsi, iki canlı zincirde de: SwiftF0 varsayılan ve YIN)
Dev: Bas 119/401/402/403/501/502/503, Tenor 504/505 (öbür parti tohum 7).
Held-out (K-121/K-122 için ayrılıp harcanmamıştı; bir kez): **Bas 601/602/603 söyleyiş 31/32/33, Tenor 604/605 söyleyiş 34/35; öbür parti her kümede farklı
(tohum 71/72/73/74/75)**.
1. Eşlik sızıntısı rms 0,001, 0,002 ve 0,003 (korist susuyor): 0 kırmızı nota.
2. Doğru söyleyişte kırmızı ≤ %5; sessizlik, oda gürültüsü ve bant sınırlı gürültüde 0 kırmızı (50 Hz uğultu YIN'de
   0 kırmızı; SwiftF0'da raporlanır); 200 c ve ±100 c yanlış uzun notaların hepsi kırmızı.
3. Kısık söyleyiş (−20 dB): yanlış (200 c) uzun notalardan kırmızı olan sayısı aynı kümelerde K-120 kuralından
   (`ESLIK_KURAL=0`) az değil; doğru kısık söyleyişte kırmızı ≤ %5.

Raporlanan (ölçüt değil): sızıntı rms 0,005 / 0,01; 50 Hz uğultu. Tutmazsa geri alınır ve YASAKLI'ya yazılır.
