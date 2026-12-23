# V6b ön-kayıt: canlı renkte nota sınırını söylenen perdenin değişim noktasına çekmek

Tarih: 22.12.2026. Bu belge held-out ölçümünden önce yazıldı; ölçütler sonradan gevşetilmez.

## Darboğaz ölçümü (V6'nın ikinci denemesi neden renk kuralı değil)

Plan, canlı algılayıcının kendisini hızlandırmaktı. Önce ölçüldü (geçici tanı testi, depoya alınmadı): canlı zincir
(`CanliSwiftGirdi`, SwiftF0 akışı) 2,000 sn'de C3 → D3 değişen basamak tonunda değişimi tam 2,000 sn'deki tek karede
gösteriyor (önceki kare 47,99, değişim karesi 48,94, sonraki 49,95); toplu SwiftF0 ile aynı zaman. Algılayıcı hızlı ve
zaman damgası doğru: hızlandıracak bir gecikme yok.

Kalan kırmızıların (`CanliNotaSayaciTest.hizli_sozlu_soyleyis`, dev tohum 0–3: 4/227) teşhisi (`K125_TANI`): korist
notadan nota ~50–80 ms erken ya da geç geçiyor; `CanliKayma` yalnız genel kaymayı düşüyor. Sonraki notanın perdesi bu
notanın son karelerine düşüyor (ya da tersi) ve merkez perdeyi kaydırıyor. Sorun ölçer değil, karenin hangi yazılı notaya
sayıldığı.

## Aday (dev'de seçildi, held-out'tan önce donduruldu)

`CanliNotaSayaci.DEGISIM`: bitişik iki notanın (arada sus yok) yazılı sınırı, ±Δ içinde **söylenen perdenin değiştiği
ana** çekilir; değişim noktası hedefe bakmadan bulunur (Y-180'in dersi: hedefe bakan hizalama yanlışı gizliyor):

- art arda iki sesli ölçümün ortalaması önceki ikisinden en az 60 c (oktav katlanmış) uzak ve yeni iki ölçüm kendi
  aralarında 40 c içinde, ya da sessizlikten sonra sesli iki ölçüm başlıyor (ünsüz, nefes);
- en büyük sıçrama seçilir (sessizlikten başlama en büyük), eşitse sınıra en yakını;
- Δ = min(0,08 sn, 0,5 × iki notadan kısasının süresi); aday yoksa yazılı sınır;
- değişim noktasına çekilen başlangıçtan 0,03 sn atılır (yazılı başta K-120'nin 0,10 sn'si aynen);
- komşuluk ham zamana göre (`CanliKayma` kestirimi değişince gösterge zamanı geri sıçrayabiliyor);
- yeterli sesli ölçüm yoksa eski kural. Sonuç ekranı, puan, anlık nokta değişmez; yalnız geçen notanın canlı rengi.

Yanlış nota gizlenmez: yanlış söylenen notanın kenarlarında da perde değişir, kareleri yine o notaya sayılır. Korist bir
önceki notada kalırsa değişim noktası yoktur ve yazılı sınır kullanılır.

Dev (tohum 0–3), iki ayar denendi: Δ oranı 0,35 → kırmızı 4 → 2/227; 0,5 → 0/227. Gri 39/227 aynı, kısa yanlış
yakalama 16/24 (≥ 0,2 sn: 16/16) aynı, komşu kırmızı 1/48 aynı. Seçilen: 0,5.

### Dev gerileme denetimi (sınıfın bütünü, held-out'tan önce)

Kural kapalı ve açık (oran 0,5): bütün testler geçti. Toplam satırlarında kırmızı ve yakalama birebir aynı (K120 doğru
0/450, uzun yanlış 72/72; K127/K128/K129 yanlış 72/72 ve 70/72; uğultu 450/450 gri; K123 sızıntı toplamı 33), K125
kırmızı 4 → 0/227; gri yalnız azaldı: K127 doğru 17 → 7, kısık −20 dB 12 → 7, kısık vibratosuz 15 → 7, vibratosuz 15 → 5,
vibratosuz +20 c 14 → 5, doğru + uğultu 19 → 8 (450 notada).

## Ölçütler

Held-out: `HIZLI_KUME=heldout3`, tohum 30–33, bir kez; kural kapalı (`V6B=0`) ve açık (`V6B=1`) aynı tohumlarda.

1. Doğru söyleyişte kırmızı (açık) ≤ %1 ve ≤ kapalı.
2. ≥ 0,2 sn yanlış nota yakalama (açık) ≥ kapalı; bütün kısa yanlış yakalama (açık) ≥ kapalı − 1.
3. Gri artışı (açık − kapalı) ≤ 2 yüzde puanı (doğru söyleyişin notalarına göre).
4. Komşu kırmızı (açık) ≤ kapalı.
5. Gerileme yok (K-119…K-132): `CanliNotaSayaciTest` sınıfının bütün testleri kural açıkken geçer; sınıfın yazdığı her
   **toplam** satırında (K120, K123, K127/K128/K129, K125 dev) açık ile kapalı karşılaştırılır, **toplamlar ve açık pay**:
   doğru söyleyişte kırmızı açık ≤ kapalı; yanlış nota yakalama açık ≥ kapalı − 1; gri açık ≤ kapalı + 1 yüzde puanı (o
   satırın notalarına göre). Satır düzeyinde (tek tohum) değişim ölçüt değildir (Y-250'nin dersi).

Ölçütlerden biri tutmazsa kural kapalı kalır ve YASAKLI-YONTEMLER'e yazılır.

## Sonuç (22.12.2026, held-out 30–33, bir kez)

| | kapalı | açık |
|---|---|---|
| Doğru söyleyişte kırmızı | 7/231 (%3,0) | 3/231 (%1,3) |
| Gri | 36/231 | 39/231 (+1,3 puan) |
| ≥ 0,2 sn yanlış yakalama | 15/15 | 15/15 |
| Bütün kısa yanlış yakalama | 15/24 | 15/24 |
| Komşu kırmızı | 1/48 | 0/48 |

Ölçüt 1 tutmadı (%1,3 > %1); 2, 3, 4 ve dev'de 5 tuttu. Kural ürüne girmedi, kod geri alındı (Y-251). Kırmızıyı yarıdan
fazla azaltıyor ve yanlışı gizlemiyor; kalan kırmızılar notaya hiç oturmayan kayma (glissando) söyleyişlerinde. Yeniden
denenecekse yeni bir held-out kümesi (40–43) ve kayma söyleyişini ayrıca ele alan bir aday gerekir.
