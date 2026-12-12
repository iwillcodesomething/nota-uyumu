# K-114 — birimde ikinci uzun nota her zaman yeni birim: ön-kayıt (12.12.2026, ölçümden önce)

Bu belge yöntemin ilk ölçümünden önce commit edilir; sonradan değişen her şey "ön-kayıttan sapma" başlığıyla sonuna eklenir.

## Teşhis (kare düzeyi, 12.12)

Keşif kümesi: `hizli` senaryosu, tohum 20–35 (dev 0–1 ve held-out 10–11 dışında; yöntem seçimi bu kümeye bakarak).
`KABUL_TESHIS=1`: 256 yanlış notadan 46'sı kaçtı (%82); 41'i DOGRU, 4'ü SINIR, 1'i gri. 46'nın 45'i çok üyeli birimde.

`KABUL_KARE=1` (yeni teşhis, tohum 20–23, 10 kaçan) birimi ve her karenin seçilen hedefe sapmasını basar:

- **6/10**: yanlış söylenen uzun (≥ 150 ms) nota, birimde DOĞRU söylenen ikinci bir uzun notayla birlikte. Birimin
  merkezi (K-089: uzun üyelerin kareleri) doğru notanın kareleriyle ortancada ~0 c çıkıyor, birim yeşil, yanlış nota
  da yeşil. Örnekler: Alto t=22 `62*(250) 63(125) 62(1000)`, Alto t=23 `73*(625) 74(104) 74(417)`,
  Tenor t=20 `67*(500) 66(125) 66(500)`, Soprano t=23 `64*(208) 60 61 61(208) 60 60`.
- K-089 (`zincirSinirli`) bunu önlemek için vardı ama iki yoldan delik: (a) ikinci uzun nota kendinden önceki KISA notayla
  aynı perdedeyse "aynı perde" kuralıyla katılıyor (`ikinciUzun` yalnız kısa nota kuralını kesiyor); (b) ikinci uzun
  nota birimdeki ilk uzunla AYNI perdedeyse (araya farklı perdeli kısa nota girse de) hiç kesilmiyor.
- 1/10: tek uzun üye, birim içi pay sorunu (Y-240'ın konusu; bu denemede dokunulmuyor). 2/10 SINIR (ölçülen 36–56 c,
  ölçüm katmanı). 1/10 gri.

## Yöntem (bayrak `ScoringSettings.uzunAyri`)

`Scorer.birimler`'de `zincirSinirli` açıkken: gelen grup uzunsa (≥ `KISA_NOTA_SN`), birimde zaten uzun bir grup varsa ve
birimde gelen grubun perdesinden farklı perdeli herhangi bir grup varsa, gelen grup YENİ birim başlatır; "aynı perde" ve
"kısa nota" kuralları bunu aşamaz. Saf aynı perdeli zincir (bağ, legato tekrar; arada farklı perde yok) eskisi gibi
birleşir. Melizma kuralı (söz varken aynı hece) değişmez. Merkez, pay, puan formülü, K-107 değişmez.

## Ölçüm

- Dev: tohum 0–1 (`KABUL_TOHUM=2`), bütün senaryolar × dört parti; held-out: tohum 10–11 (`KABUL_TOHUM_BAS=10`).
- Koşullar: `KABUL_AYAR=k114-kapali` ve `k114-acik`, aynı tohumlar. Ek bilgi (ölçüt değil): keşif kümesi `hizli` 20–35.
- Raporlanan: kabul, gri, haksız kırmızı, yakalama, taşma; toplamda ve `hizli` satırında.

## Kabul ölçütü (önceden; K-113 ile aynı)

Açılır (varsayılan `true`) ancak dev VE held-out'ta birlikte:
1. `hizli` yakalama artar;
2. toplam kabul en çok 0,3 puan düşer ve haksız kırmızı en çok 0,3 puan artar;
3. gri artmaz (en çok +0,2 puan);
4. toplam taşma artmaz (en çok +0,5 puan).
Ayrıca core birim testleri (`:core:jvmTest`) yeşil kalır. Tutmazsa bayrak kapalı kalır, kod geri alınır, YASAKLI'ya yazılır.

## YASAKLI farkı

- **Y-36** (x5.c zincir kesme): her notayı kendi birimine bölüyordu; kısa notalar tek başına ölçülemeyip haksız kırmızı
  üretiyordu. Burada kısa notalar uzun notaya katılmaya devam eder; yalnız İKİ uzun nota aynı birimde kalmaz.
- **Y-240** (üye payı): birim içi aday penceresi; burada birim sınırı değişiyor, pay değil.

## Sonuç (12.12.2026)

| Küme | Koşul | Kabul | Gri | Yakalama | Taşma | `hizli` kabul | `hizli` yakalama |
|---|---|---|---|---|---|---|---|
| Dev (tohum 0–1) | kapalı | %98,1 | %1,6 | %96,9 | %0,8 | %98,0 | %87,5 (28/32) |
| Dev | açık | %98,1 | %1,6 | %97,9 | %0,8 | %98,0 | %93,8 (30/32) |
| Held-out (10–11) | kapalı | %97,3 | %2,4 | %96,9 | %0,8 | %96,6 | %84,4 (27/32) |
| Held-out | açık | %97,3 | %2,4 | %98,4 | %0,8 | %96,6 | %93,8 (30/32) |

Satır satır karşılaştırma (`puanlama-kabul.md` tabloları): yalnız `hizli` yakalama sütunu değişti (dev Tenor ve Bas
%87,5 → %100; held-out Alto, Tenor, Bas %87,5 → %100). Hiçbir satırda kabul, gri, haksız kırmızı ya da taşma değişmedi.
Dört ölçüt de dev VE held-out'ta tuttu: bayrak varsayılan açık. `PuanlamaKabulTest` gerileme tabanı yakalama
0,958 → 0,969 (ölçülen %97,9, aynı 1 puan pay; kabul ve taşma tabanı aynı).

Kalan `hizli` kaçakları (Soprano 2/8 dev ve held-out): teşhisteki tek uzun üyeli birimde pay sorunu (Y-240'ın konusu)
ve ölçülen sapmanın 36–56 c'de kaldığı SINIR notalar (ölçüm katmanı). Bunlara bu denemede dokunulmadı.
