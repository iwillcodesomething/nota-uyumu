# K-119 ön-kayıt: Söyle ekranında geçen notanın canlı rengi (13.12.2026)

## Sorun
S25+ bildirimi (Nota Uyumu 5.562, gürültü önlemeli kulaklık): koristin hiç ses çıkarmadığı notalar Söyle ekranında
kırmızıya dönüyor. Kök neden ölçüldü: canlı renk sayacı (`SessionView.noteStats`, web `notaIsabetiEkle`) sessiz kareyi
paydaya katıyordu. Sentetik ölçüm (Bas, 53 nota, uygulamanın canlı zinciri): sessizlik, oda gürültüsü, bant sınırlı
kulaklık mikrofonu gürültüsü ve 50 Hz uğultuda eski kuralla 53/53 nota kırmızı. Sonuç ekranı aynı notaları gri gösterir
(DEG_YOK_KISA); canlı renk onunla çelişiyor.

Aynı ölçümde ikinci bir çelişki görüldü: doğru söyleyişte (vibrato 55 cent, InsanSesi varsayılanı) canlı renkte 53 notanın
6'sı kırmızı (%11), çünkü renk "karelerin kaçı ±25 cent içinde" oranından; sonuç ekranı ise notanın merkez perdesinden karar
verir (vibratolu ama doğru merkezli nota doğru).

## Aday (tek)
`CanliNotaSayaci` (çekirdek, Android ve web aynı sınıf), yalnız gösterim:
1. Notaya yalnız sesli ve güvenilir kareler sayılır; 3'ten az sesli kare varsa nota gri (null).
2. Renk, sonuç ekranının nota puanıyla: sesli karelerin hedefe göre (akort kayması düşülmüş) sapmalarından
   `Scorer.merkezPerde`, puan `notaPuani`'nın perde kısmı (±tolerans içi 1,0; hata eşiğinde 0). Ses oranı çarpanı yok
   (sessiz kısım ne doğru ne yanlış).

Puanlama ve sonuç ekranı değişmez.

## Ölçütler (hepsi; dev: Bas tohum 119, söyleyiş tohumu 5; held-out: Bas tohum 401/402/403, söyleyiş tohumu 11/12/13)
1. Sessizlik, oda gürültüsü (rms 0,003), bant sınırlı gürültü (rms 0,02), 50 Hz uğultu (rms 0,02): **0 kırmızı nota**.
2. Doğru söyleyiş (vibrato 55 cent): kırmızı nota ≤ %5.
3. 200 cent yanlış söylenen uzun notaların (≥ 0,6 sn, ilk 4) hepsi kırmızı.

Eşlik sızıntısı (koristin kendisi susarken öbür parti mikrofona sızıyor) ölçülür ve raporlanır; ölçüt değildir (sızan ses
gerçekten perdeli bir ses; canlıda kaynağını ayırmak ayrı iş).

Tutmazsa geri alınır, YASAKLI'ya yazılır. Madde 1 tek başına (sessiz kare sayılmaz) ölçütü ayrıca karşılıyorsa o kısım kalır.

## Sonuç (13.12.2026)
Dev (Bas 119, söyleyiş 5), uygulamanın canlı zinciriyle (`CanliNotaSayaciTest`):

| Senaryo | Eski kural kırmızı | Madde 1 kırmızı | Madde 1+2 kırmızı |
|---|---|---|---|
| Sessizlik / oda gürültüsü / bant sınırlı gürültü / 50 Hz uğultu | 53/53 (her biri) | 0/53 | 0/53 |
| Doğru söyleyiş | 6/53 (%11,3) | 6/53 | 3/53 (%5,7) |
| 200 cent yanlış uzun nota | 4/4 | 4/4 | 4/4 |

- Madde 2 (merkez sapmadan renk) ölçüt 2'yi (≤ %5) dev'de tutmadı (%5,7): geri alındı, Y-243. Held-out madde 2 için
  harcanmadı.
- Madde 1 (sessiz ve güvenilmez kare sayılmaz) ölçüt 1 ve 3'ü karşılıyor; kaldı. Held-out (Bas 401/402/403, söyleyiş
  11/12/13) madde 1 ile: dört sessizlik türünde 0 kırmızı (51, 48, 52 nota), yanlış uzun notalar 12/12 kırmızı.
- Ölçüt dışı, raporlanan: doğru söyleyişte canlı kırmızı held-out'ta 7/51, 8/48, 17/52 (eski kuralla 7, 11, 18). Canlı
  renk kare oranından verildiği için vibratolu doğru söyleyişi sert değerlendiriyor; sonuç ekranı (merkez perde) bunu
  doğru sayar. Sonraki aday (yeni held-out tohumlarıyla).
- Ölçüt dışı, raporlanan: koristin kendisi susarken öbür partinin mikrofona sızması. Dev'de rms 0,001 (≈ −60 dBFS) sızıntıda
  bile 7/53 nota kırmızı (eski 53/53); rms 0,01'de 31/53. YIN düzey kapısının (rms 0,008) altındaki ses hedefli ölçerde
  (HedefliAkis, YIN sesi bulmayınca hedefin harmonik bantlarında kanıt arar) perde veriyor. Sonraki aday.
