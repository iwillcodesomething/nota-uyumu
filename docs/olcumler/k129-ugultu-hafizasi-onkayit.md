# K-129 ön-kayıt: Uğultu kısa boşluklarla bölündüğünde canlı kırmızı (15.12.2026)

## Neden
K-128 eşliksiz ölçümde (kulaklıkta öbür parti yok) uğultu kırmızısını sıfırladı. Uygulamadaki gerçek durumda kulaklıkta
öbür partiler çalar ve hedefli ölçer eşlik notalarını da arar. Bu durumda (dev, `ses_yokken_kirmizi_yok` ve
`duragan_ton` eşlikli) aynı uğultuda kırmızı parti başına 0–7 kaldı: toplam 14–19/450.

Kare dökümü: uğultu birkaç karelik sessiz/güvenilmez boşluklarla bölünüyor; boşluktan sonra yeni koşu 50 kareyi
(≈ 1,16 sn) dolduramadan bitince kareleri renge sayılıyor. Dökümler üzerinde benzetim: hafızasız kalan uğultu karesi
parti başına 0–123, hafızalı 0–1.

## Aday (dev'de seçildi, held-out'tan önce donduruldu)
K-128'e ek: koşu uğultu sayıldığında perdesi (pencere ortası) ve zamanı hatırlanır. Son uğultu karesinden sonraki 5 sn
içinde perdesi o uğultuya ≤ 12 c olan ölçüm, pencere dolmasını beklemeden uğultu sayılır (renge eklenmez); her böyle
ölçüm süreyi yeniler. Başka bir şey değişmez.

Bilinen ödün: uğultudan sonraki 5 sn içinde uğultunun perdesine 12 c yakın söylenen ses gri kalır (şebeke katı notalardan
35–50 c uzak; bas aralığı 50/60 Hz'in kendisinin çok üstünde).

Dev (9 parti: 119, 401–403, 501–505; `duragan_ton`; karşılaştırma K-128 ürün hâli):

| Senaryo | Eşlikli K-128 | Eşlikli aday | Eşliksiz K-128 | Eşliksiz aday |
|---|---|---|---|---|
| Sus + uğultu 50 Hz 0,02 | 19/450 | 0/450 | 0/450 | 0/450 |
| Sus + uğultu 50 Hz 0,005 | 17/450 | 0/450 | 0/450 | 0/450 |
| Sus + uğultu 60 Hz 0,02 | 14/450 | 0/450 | 0/450 | 0/450 |
| Sus + uğultu 60 Hz 0,005 | 15/450 | 0/450 | 0/450 | 0/450 |
| Doğru söyleyiş, 6 senaryo (kırmızı / gri) | 0 / 11–16 | aynı | 0 / 12–19 | aynı |
| Uzun yanlış, vibratolu / vibratosuz | 70/72, 72/72 | aynı | aynı | aynı |

Doğru + uğultuda atılan kare 4 → 7 (/10249); gri değişmedi.

## Ölçütler (held-out, bir kez; gevşetilmez)
Held-out: `K129_KUME=heldout` (901–905, ikisi tenor); eşlikli (`K129_ESLIK=1`) ve eşliksiz; aday ve `K129_HAFIZA=0`.

1. Eşlikli sus + uğultu (50/60 Hz, 0,02/0,005): kırmızı ≤ notaların %1'i (her senaryo).
2. Eşliksiz sus + uğultu: kırmızı ≤ notaların %1'i (her senaryo).
3. Doğru söyleyiş (6 senaryo, eşlikli ve eşliksiz): kırmızı hafızasızdan fazla değil, gri artışı ≤ notaların %1'i.
4. Uzun yanlış notalar: yakalama hafızasızla aynı.
5. `CanliNotaSayaciTest` bütün testleri yeşil.

Biri tutmazsa aday geri alınır ve YASAKLI-YONTEMLER'e yazılır. İddia sentetik ölçümle sınırlı.

## Sonuç (held-out, 15.12.2026)

| Senaryo (901–905, 245 nota) | Eşlikli hafızasız | Eşlikli aday | Eşliksiz hafızasız | Eşliksiz aday | Ölçüt |
|---|---|---|---|---|---|
| Sus + uğultu 50 Hz 0,02 / 0,005 | 8, 8 | 0, 0 | 0, 0 | 0, 0 | 1, 2 tuttu |
| Sus + uğultu 60 Hz 0,02 / 0,005 | 8, 7 | 0, 0 | 0, 0 | 0, 0 | 1, 2 tuttu |
| Doğru söyleyiş, 6 senaryo (kırmızı / gri) | 0 / 10–14 | aynı | 0 / 11–13 | aynı | 3 tuttu |
| Uzun yanlış, vibratolu / vibratosuz | 39/40, 39/40 | aynı | aynı | aynı | 4 tuttu |
| `CanliNotaSayaciTest` | – | – | – | 21/21 yeşil | 5 tuttu |

Aday üründe kaldı (K-129). Held-out 901–905 harcandı.
