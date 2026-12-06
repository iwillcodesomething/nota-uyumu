# K-076 tur 8a — C3'te susar yeşili (rd-0178) teşhisi ve "yeşil kanıtı" varyantı (not; ön-kayıt commit edilmeden durduruldu)

Dal `v5-refustu-tur8a` (taban 766126e). Amaç: tur 6'da C3 (`KONTROL_REFUSTU_TUTUS=0.2 KONTROL_REFUSTU_YER_KURALI=1
KONTROL_REFUSTU_YER_PAY=1.0`) susar rd-0178'de (partili_hoca) 2 YEŞİL verdi (Y-92); kök nedeni bulmak ve C3'ün kazancını
koruyup susarda yeşili 0 yapan bir varyant geliştirmek. Ölçüt seçimi tur 6 ön-kaydı §4 ile aynı olacaktı (susar "yeşil 0").

## K-081 ile durduruldu (06.12.2026)

Ekrem kararı K-081: referans hoparlördeyken alınan kayıt kapsam dışı, K-076 kapandı. Bu tur ön-kayıt aşamasına gelmeden
durdu: **seçim ölçümü yapılmadı, hiçbir varyant seçilmedi, dış yarı ve test kümesi kullanılmadı.** Aşağıdakiler yalnız
eğitim yarısında (dev eğitim) teşhis bulgularıdır.

### Kök neden: rd-0178'deki iki yeşil nota (teşhis `RefustuSusarTeshisTest`, e3, ürün hizası)

Kayıt: Alto korist susuyor; referansta hoca Soprano 1, Soprano 2 ve **Alto** (koristin partisi) söylüyor; bluetooth hoparlör
(doyma 1,268). T ve C3'te GCC parçaları aynı (11,014–20,007 ve 23,537–55,516 sn); fark yalnız referans → nota eşlemesinde
(benzerlik T 0,762, C3 0,794; T'de son ölçülerde öngörülen kayıt zamanı gerçekten 1,7–2,8 sn kayık, C3'te ≤ 0,27 sn).

| Yazılı nota (indeks, ölçü, midi) | Gerçek çalınış (sn) | Motor penceresi (sn) | T kararı | C3 kararı | Kalıntı oranı ölçülen perdede (dB) T / C3 | C3 Σ\|E\|² / Σβρ\|Ŷ\|² / gürültü |
|---|---|---|---|---|---|---|
| (1, 1, 60) | 12,984 | 13,010–13,512 | yazılı (2,2,62)'ye eşlendi, −205 c → KIRMIZI | DOGRU (−5 c) → **YEŞİL** | 9,69 / 8,97 | 479 / 53,8 / 0,19 |
| (1, 9, 60) | 30,690 | 30,670–31,336 | +205 c → KIRMIZI | DOGRU (+5 c) → **YEŞİL** | 11,84 / 7,22 | 426 / 68,0 / 0,25 |

Bulgular:
1. Yeşil olan ses koristin değil, hocanın Alto sesinin temizlemeden sonra kalan kısmı (korist susuyor; perde hocanınki).
2. Bu kalıntının oranı iki yolda da eşik (3 dB) üstünde (7–12 dB): kalıntı kestirimi (ρ, güçlü sızıntı hücrelerinin %25
   niceliği) bu notalarda kalanı ~8–9 dB küçük kestiriyor. Yazılı perdedeki oran da T ile C3'te yakın (8,3 / 7,6 ve 7,1 / 6,3):
   **tutuş kalıntı oranını kayda değer düşürmüyor**; Y-92'deki "tutuş oranı düşürüyor" varsayımı doğrulanmadı.
3. T'de aynı sızıntı notaları zaten puanlanıyordu ama KIRMIZI: T'de yer ölçü 2'den başladığı için 60 perdeli bölüt yazılı 62'ye
   eşlendi (−205 c) ve bu, genel tonu ~−200 c'ye çekip ikinci notayı da +205 c kırmızı yaptı. T'nin "yeşil 0"ı bu hatalı
   eşleşmeden geliyor (T'de de susar puanlanan %4,2). C3 yeri ve eşlemeyi düzeltince aynı sızıntı notaları doğru perdeye
   eşlenip yeşil oldu. Yani kök neden C3'te değil, kalıntı yolunun partili referansta koristin perdesindeki kalıntıyı küçük
   kestirmesinde; C3 bunu görünür kılıyor.

### Yeşil eşiği dağılımı (C3, dev eğitim, ANA; teşhis, seçim değil)

C3'te 981 yeşil notanın 979'u ANA, 2'si susar (yukarıdaki). Yalnız oran eşiğini yükseltmek ayırmıyor: ANA yeşillerinden oran
< 10 dB olan 123, < 8 dB olan 69 nota var; susar yeşilleri 7,2 ve 9,0 dB. Eşik 10 dB'ye çıkarılsa ~123 ANA notası griye döner
(ANA gri C3 %18,0 → ~%27, T %25,9'u aşar) → tek başına oran eşiği aday değil.

### Geliştirilen (ölçülmedi) varyant: "yeşil kanıtı" (`KONTROL_KALINTI_YESIL_Q=<q>`)

`KalintiTemizleyici.Ayar.yesilQuantil` (varsayılan null = kapalı): ρ'nun ayrıca yüksek bir niceliği (aynı histogram,
dışlama ve doldurma) kestirilir; motor DOGRU kararı yalnız bu kötümser kalıntıya göre de oran ≥ eşikse verir, değilse gri
(ESLIK); kırmızı kararlar değişmez; bu griler kayıt düzeyi "güvenilir değil" sayımına girmez. Aday değer q = 0,9 olacaktı.
Teşhis koşusu (rd-0178'de etkisi ve ANA yeşillerinde kötümser oran dağılımı) K-081 geldiğinde kilit kuyruğunda bekliyordu;
sonucu yok. Bayrak kapalıyken motor bit bit aynı: `RefustuEsitlikTest` (altınlar değişmeden) ve `KalintiTemizleyiciTest`
geçti.

Not: Bu yöntem ölçülmediği için YASAKLI'ya yazılmadı (K-081 toplu işlenir).
