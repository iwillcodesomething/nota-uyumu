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

Dev yolu (sızıntı rms 0,001 / 0,002 / 0,003 kırmızı nota, 9 küme toplam, 450 nota; kısık yanlış: 200 c yanlış uzun nota
kırmızı). **Düzeltme (held-out'tan sonra yazıldı):** dondurmadan önce bu tabloyu dolduran sayım komutu sızıntı satırlarını
bulamıyordu ("sızıntı rms" araması, satırlarda "sızıntısı rms"); sıfır görünen hücreler sayılmamıştı. Aşağıda aynı ölçüm
dosyalarından doğru sayım var. Seçilen aday dev'de de ölçüt 1'i tutmuyordu; hiçbir dev adayı üç ölçütü birlikte tutmadı.
Held-out sonucu (aşağıda) doğru sayımla ve bir kez alındı.

| Aday | SwiftF0 sızıntı | SwiftF0 kısık yanlış | YIN sızıntı | YIN kısık yanlış |
|---|---|---|---|---|
| K-120 (kural yok) | 406 / 405 / 408 | 36/36 | 0 / 0 / 0 | 19/36 |
| ±50 c, tek zaman, düzey 0,010, eşik hata | küme başına 16–29 | 35/36 | — | — |
| ±75 c, iki zaman, düzey 0,010, eşik hata | 4 / 3 / 4 | 35/36 | 0 / 0 / 0 | 18/36 |
| + tolerans eşiği + çoğunluk gri, ±75 c, 0,010 | 0 / 0 / 0 | 35/36 | 0 / 0 / 0 | 18/36 |
| + tolerans eşiği + çoğunluk gri, ±50 c, 0,010 | 2 / 2 / 1 | 35/36 | 0 / 0 / 0 | 19/36 |
| **+ tolerans eşiği + çoğunluk gri, ±50 c, 0,005 (donduruldu)** | **2 / 7 / 48** | **36/36** | **0 / 3 / 27** | **19/36** |

Seçilenin dev sonucu: SwiftF0 doğru söyleyişte kırmızı 14/450, yanlış uzun nota 72/72, kısık doğru 10/450; YIN 16/450,
72/72, 5/450. Sessizlik ve oda gürültüsü iki zincirde 0; bant sınırlı gürültü SwiftF0'da dört kümede birer nota (kural
kapalıyken de), 50 Hz uğultu YIN'de 0, SwiftF0'da ≈ %85 (açık, ölçüt dışı).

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

## Sonuç (held-out, bir kez; 13.12.2026)
Held-out 601–605 (254 nota; öbür parti tohum 71–75), aynı kodla kural açık ve kapalı (`ESLIK_KURAL=0`, K-120):

| | SwiftF0 K-120 | SwiftF0 K-123 | YIN K-120 | YIN K-123 |
|---|---|---|---|---|
| Sızıntı rms 0,001: kırmızı nota | 200 | **1** | 29 | **0** |
| Sızıntı rms 0,002 | 214 | **5** | 29 | **1** |
| Sızıntı rms 0,003 | 215 | **24** | 37 | **10** |
| Doğru söyleyişte kırmızı | 6/254 | 6/254 | 11/254 | 11/254 |
| Yanlış uzun nota kırmızı | 40/40 | 40/40 | 40/40 | 40/40 |
| Kısık doğru kırmızı | 10/254 | 10/254 | 5/254 | 5/254 |
| Kısık yanlış kırmızı | 20/20 | 20/20 | 14/20 | 14/20 |

- **Ölçüt 1 tutmadı** (sıfır kırmızı bekleniyordu; rms 0,003'te bir kümede 58 notadan 6'ya kadar kırmızı).
- Ölçüt 2 ve 3 tuttu: doğru, yanlış, kısık doğru ve kısık yanlış söyleyişte kural hiçbir sayıyı değiştirmedi.
- Sessizlik ve oda gürültüsü iki zincirde 0. Bant sınırlı gürültü (rms 0,02) SwiftF0'da 603 ve 605'te birer nota kırmızı,
  kural kapalıyken de aynı (dev'de de 402/502/503/504'te birer); 50 Hz uğultu SwiftF0'da notaların %53–86'sı. İkisi K-123
  ile ilgisiz, SwiftF0 canlı zincirinin açık konusu; YIN'de 0.
- Neden: dev'de tek öbür parti (tohum 7) vardı; held-out'taki öbür partiler YIN zincirinde bile sızıntı kırmızısı üretiyor
  (kural kapalı 29–37). Düzey dağılımı (pencere RMS): rms 0,003 sızıntının p90'ı 0,005, p99'u 0,009; kısık söyleyişin
  p10'u 0,005, ortancası 0,0065. Bu düzeyde sızıntı ile kısık söyleyiş düzeyle ayrılamıyor.

Karar: kural kalıyor, çünkü held-out'ta sızıntı kırmızısını SwiftF0'da %79–85'ten %0,4–9'a, YIN'de %11–15'ten %0–4'e
indiriyor ve ölçülen hiçbir zararı yok (CLAUDE.md: iyileştirmeyen değişiklik geri alınır; bu iyileştiriyor). "Sızıntıda
kırmızı olmaz" iddiası **yapılmaz**; doğru ifade "büyük ölçüde azalır". Sıfıra indirmek için yeni aday (yeni dev: bütün
mevcut kümeler, birden çok öbür parti; yeni held-out) gerekir.
