# K-120 ön-kayıt: doğru söyleyişte Söyle ekranının canlı kırmızısı (13.12.2026)

## Sorun
K-119 sonrası (deneme.563) Söyle ekranında geçen notanın canlı rengi (`CanliNotaSayaci`) doğru söyleyişte notaların
%11–33'ünü kırmızı gösteriyor (Bas, uygulamanın canlı zinciri; K-119 sonucu). Sonuç ekranı aynı notaları doğru sayıyor.
Teşhis (dev, `K120` geçici teşhis testi; Bas 119/401/402/403, söyleyiş 5/11/12/13, 204 nota): kırmızıların üç kaynağı var.
1. **Canlı ölçerin oktav hatası:** bas sesinde YIN (1024/512, 22,05 kHz) doğru söylenen notayı tam bir oktav tiz ölçüyor
   (401'de dört uzun notanın bütün kareleri +1200 c). Sonuç ekranı bunu Söyle sonrası oktav kararıyla (Basic Pitch) düzeltir;
   canlı renk düzeltemez.
2. **Vibrato:** renk "karelerin kaçı ±25 c içinde" oranından; 55 c vibratoda karelerin çoğu bu bandın dışında.
3. **Nota girişi:** ölçüm ortancası (5 kare ≈ 46 ms gecikme) ve geçiş (portamento) yüzünden kısa notanın ilk kareleri
   önceki notanın perdesinde.

## Aday ailesi (dev'de denendi) ve seçilen aday
Dev'de denenen kurallar (hepsi yalnız sesli ve güvenilir kare; K-119 madde 1 aynen), doğru söyleyişte kırmızı / 204:
R0 bugünkü 38 (%18,6); R1 oktav katlanmış kare oranı 20; R2 oktav katlanmış merkez 9; **R3 oktav katlanmış merkez,
notanın ilk 100 ms'si hariç 4 (%2,0)**; R4 kırmızı olmayan kare oranı (katlanmış) 10; R5 R4 + ilk 100 ms hariç 4;
R6 R4 + ilk 2 kare hariç 4; R7 R5 ama katlamasız 23. Hepsinde 200 c ve ±100 c yanlış uzun notalar 16/16 + 16/16 kırmızı,
sessizlikte 0 kırmızı.

Seçilen: **R3**, çünkü renk ölçeği sonuç ekranının nota puanıyla aynı (R4/R5'te 45 c sapan nota canlıda yeşil, sonuçta sarı
olurdu). Tanım: notanın güvenilir sesli karelerinin hedefe göre sapması (akort kayması düşülmüş), **en yakın oktava
katlanır**; yazılı başından itibaren ilk 100 ms'deki kareler atılır (kalan < 3 ise hepsi kullanılır); `Scorer.merkezPerde`
ile merkez; renk oranı nota puanının perde kısmı (±tolerans içi 1,0; tolerans–hata eşiği arası 1,0 → 0,5; hata eşiği ve
ötesi 0). 3'ten az sesli kare: gri (K-119).

**Bilinen ödün (ölçüt değil, raporlanır):** koristin gerçekten bir oktav yanlış söylediği nota canlıda kırmızı olmaz;
oktav kararı sonuç ekranındadır (Basic Pitch). Anlık nokta rengi (`CanliGosterge`) değişmez; oktav hatasını yine anında
gösterir. Puanlama ve sonuç ekranı değişmez.

## Ölçütler (hepsi)
Dev: Bas 119/401/402/403, söyleyiş 5/11/12/13 (yukarıda). Held-out (yeni, bir kez): **Bas 501/502/503 söyleyiş 21/22/23,
Tenor 504/505 (aralık 48–62, tını 1,0) söyleyiş 24/25.**
1. Doğru söyleyiş (vibrato 55 c, InsanSesi varsayılanı): kırmızı nota toplamda ≤ %5.
2. Sessizlik, oda gürültüsü (rms 0,003), bant sınırlı gürültü (rms 0,02), 50 Hz uğultu (rms 0,02): 0 kırmızı nota.
3. 200 c yanlış (uzun notaların ilk 4'ü) ve ±100 c yanlış (sonraki 4) söylenen uzun notaların hepsi kırmızı.

Tutmazsa geri alınır ve YASAKLI'ya yazılır.

## Sonuç (13.12.2026) — kabul
Held-out (501–505, bir kez harcandı), `CanliNotaSayaciTest`:
1. Doğru söyleyişte kırmızı **12/246 = %4,9** (5.562 kuralı 75/246 = %30,5). Tek tek: 501 3/54, 502 2/50, 503 2/57,
   504 (Tenor) 1/43, 505 (Tenor) 4/42. Ölçüt tuttu; pay ince.
2. Dört sessizlik türünde 0 kırmızı.
3. 200 c ve ±100 c yanlış uzun notalar 40/40 kırmızı.

Ek ölçüm (dokuz kümenin hepsi, artık dev): doğru söyleyişte kırmızı 16/450 (%3,6), yanlış uzun nota 72/72 kırmızı;
−20 dB kısık doğru söyleyişte kırmızı 5/450. Açık kalan: susarken eşlik sızıntısı (rms 0,001'de küme başına 1–9 kırmızı
nota); K-121 ve K-122 adayları tutmadı (Y-244, Y-245).
