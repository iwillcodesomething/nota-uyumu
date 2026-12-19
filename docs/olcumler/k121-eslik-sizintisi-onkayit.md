# K-121 ön-kayıt: korist susarken kulaklıktan sızan eşliğin Söyle ekranında kırmızı yapması (13.12.2026)

## Sorun
K-119/K-120 sonrası koristin kendisi susarken öbür partinin sesi kulaklıktan telefon mikrofonuna çok kısık sızarsa
(rms 0,001 ≈ −60 dBFS) bile Söyle ekranında geçen notaların bir kısmı kırmızı (dev: 119'da 7/53, 401'de 5/51, 402'de
7/48, 403'te 1/52). Teşhis (dev, geçici teşhis testi; her karenin hangi daldan geldiği): rms 0,001–0,002'deki kırmızıların
hepsi hedefli kanıt dalından ([HedefliAkis] `HEDEFLI_BULDU`). YIN bu düzeyde ses bulmuyor (kapı rms 0,008); hedefli
arama hedefin ve oktavlarının harmonik bantlarında ±130 c arıyor ve hedefin bir oktav üstünün yarım ses yanındaki sızan
öbür parti notasını (ör. hedef 46, öbür parti 59 = +1300 c) koristin sesi sanıyor. rms 0,003 ve üstünde sızıntının tepeleri
YIN kapısını aşıyor, kırmızının bir kısmı YIN dalından (`YIN_UZAK`).

## Aday (tek)
Canlı renkte (`CanliNotaSayaci`, yalnız gösterim) hedefli kanıt dalından gelen kare yalnız merkezi doğru yöne katabilir:
böyle bir karenin (oktav katlanmış, akortu düşülmüş) sapması hata eşiğinin (`hataCent`) altındaysa sayılır, değilse hiç
sayılmaz (ne doğru ne yanlış). Gerekçe: hedefli arama hedefe bakarak arar; hedefin uzağında bulduğu enerji koristin mi
sızıntının mı ayıramaz. YIN dalından gelen kare (koristin sesi YIN kapısını aşıyor) eskisi gibi sayılır, yanlış nota yine
kırmızı. Ölçüm, puanlama ve sonuç ekranı değişmez (dal bilgisi `PitchSample.hedefliKanit`, varsayılan false; yalnız
canlı renk okur).

## Ölçütler (hepsi)
Dev: Bas 119/401/402/403 (söyleyiş 5/11/12/13) ve 501/502/503, Tenor 504/505 (K-120 held-out'u, artık dev).
Held-out (yeni, bir kez): **Bas 601/602/603 söyleyiş 31/32/33, Tenor 604/605 söyleyiş 34/35.**
1. Eşlik sızıntısı rms 0,001 ve 0,002 (korist susuyor): 0 kırmızı nota.
2. K-120 ölçütleri: doğru söyleyişte kırmızı ≤ %5; dört sessizlik türünde 0 kırmızı; 200 c ve ±100 c yanlış uzun notaların
   hepsi kırmızı.
3. Kısık söyleyiş (InsanSesi `sabitDb` −20): yanlış (200 c) uzun notalardan kırmızı olanların sayısı adaydan önceki
   kuraldan az değil; doğru kısık söyleyişte kırmızı ≤ %5.

Raporlanan (ölçüt değil): sızıntı rms 0,003 / 0,005 / 0,01 (YIN kapısını aşan sızıntı; kaynağı düzeyden ayırmak ayrı iş).
Tutmazsa geri alınır ve YASAKLI'ya yazılır.

## Sonuç (13.12.2026) — tutmadı, geri alındı
Dev: sızıntı rms 0,001/0,002'de kırmızı 0'a indi (ölçüt 1 ✓), ama ölçüt 2'de ±100 c yanlış normal düzeyli notalardan 70/72
kırmızı (✗) ve ölçüt 3'te kısık yanlış notalardan kırmızı 19 → 16/36 (✗). Varyant (b), yalnız oktav adayı kareleri ve
|sapma| ≥ 600 c: sızıntıda 2 kırmızı (403, 505), kısık yanlış 17/36 (✗). Held-out (601–605) harcanmadı. Y-244.
