# K-113 — birim içi sınırda komşu üyeye sayma payı üyenin kendi süresine göre: ön-kayıt (12.12.2026, ölçümden önce)

Bu belge yöntemin ilk ölçümünden önce commit edilir; sonradan değişen her şey "ön-kayıttan sapma" başlığıyla sonuna eklenir.

## Gerekçe (teşhis, 12.12)

`PuanlamaKabulTest` `hizli` senaryosunda (120–144 vuruş/dk) yakalama %87,5 (dev), %84,4 (held-out); genel %96,9.
Teşhis (`KABUL_SENARYO=hizli KABUL_TESHIS=1`, tohum 0–3, `KACAN` satırları): kaçan 6 yanlış notadan 5'i değerlendirilmiş
ve DOGRU (acc 1,00), ölçülen sapma −2…+23 c, oysa ±100 c söylendi. 4 tanesinde yanlış perde birimdeki komşu üyenin
perdesine eşit (ör. yazılı 61, söylenen 60, sonraki nota 60; yazılı 51, söylenen 52, sonraki 52).

Neden: birim içi sınırda bir kare, o anki üyenin yanında komşu üyeye de sayılabiliyor (`adaylar`: kare üye başından
`pay` içindeyse önceki, sonundan `pay` içindeyse sonraki üye). `pay` BİRİMİN süresinden hesaplanıyor
(`sure × 0,25`, 50–150 ms). Hızlı pasajda K-089 kısa notaları uzun notayla bir birime topladığı için birim 0,4–0,7 sn,
`pay` 100–150 ms olur; 208 ms'lik bir üyede baştan ve sondan 130 ms'lik paylar notanın bütününü kaplar. Yanlış perde
komşunun perdesiyse bütün kareler komşuya "doğru" sayılır, hata görünmez.

## Yöntem (bayrak `ScoringSettings.uyePayi`)

Yalnız birim İÇİ sınırlardaki aday genişletmesi değişir: kare `ui` üyesindeyken önceki üye, kare
`baş(ui) + payUye` öncesindeyse; sonraki üye, kare `son(ui) − payUye` sonrasındaysa aday olur;
`payUye = min(pay, max(ZAMANLAMA_EN_AZ_SN, süre(ui) × ZAMANLAMA_ORANI))` (50 ms alt sınır, %25). Birim DIŞI rubato payı
(önceki/sonraki birimin perdesi, `near(prev)`/`near(next)`), birimler, merkez ve puan formülü değişmez.

## Ölçüm

- Dev: tohum 0–1 (`KABUL_TOHUM=2`), bütün senaryolar × dört parti; held-out: tohum 10–11 (`KABUL_TOHUM_BAS=10`).
- Koşullar: `KABUL_AYAR=k113-kapali` (önce) ve `k113-acik` (sonra), aynı tohumlar.
- Raporlanan: kabul, gri, haksız kırmızı, yakalama, taşma; toplamda ve `hizli` satırında.

## Kabul ölçütü (önceden)

Açılır (varsayılan `true`) ancak dev VE held-out'ta birlikte:
1. `hizli` yakalama artar;
2. toplam kabul en çok 0,3 puan düşer ve haksız kırmızı en çok 0,3 puan artar;
3. gri artmaz (en çok +0,2 puan; iyileşme gri artışından gelmemeli);
4. toplam taşma artmaz (en çok +0,5 puan).
Tutmazsa bayrak kapalı kalır, yöntem `YASAKLI-YONTEMLER`'e yazılır.

## YASAKLI farkı

- **Y-36** (x5.c zincir kesme): birimleri bölüyordu. Burada birimler aynı; yalnız birim içinde komşuya sayma penceresi
  üyenin kendi süresine iner.

## Sonuç (12.12.2026)

| Küme | Koşul | Kabul | Gri | Yakalama | Taşma | `hizli` kabul | `hizli` yakalama |
|---|---|---|---|---|---|---|---|
| Dev (tohum 0–1) | kapalı | %98,1 | %1,6 | %96,9 | %0,8 | %98,0 | %87,5 (28/32) |
| Dev | açık | %98,0 | %1,6 | %97,4 | %0,8 | %97,7 | %90,6 (29/32) |
| Held-out (10–11) | kapalı | %97,3 | %2,4 | %96,9 | %0,8 | %96,6 | %84,4 (27/32) |
| Held-out | açık | %97,3 | %2,4 | %96,9 | %0,8 | %96,6 | %84,4 (27/32) |

Dev'de bir yanlış nota daha yakalandı (Soprano), Alto `hizli`'de 2 doğru nota haksız kırmızı oldu (%0 → %1,2). Held-out'ta
hiçbir sayı değişmedi. Ölçüt 1 (`hizli` yakalama dev VE held-out'ta artar) tutmadı: bayrak açılmadı, kod geri alındı,
YASAKLI Y-240. Teşhis satırı (`KACAN`, `KABUL_TESHIS=1`) testte kaldı.

Kök kesinleşmedi: dev teşhisinde kaçan 4 notanın 3'ünde yanlış perde birimdeki komşu üyeninkine eşitti, ama düzeltme
bunlardan yalnız birini yakaladı. Geri kalanları neyin doğru gösterdiği ölçülmedi (aday açıklamalar: legato kayışı, K-089
birim merkezinin uzun notanın karelerinden alınması). Sonraki deneme ayrı ön-kayıtla ve önce kare düzeyinde teşhisle.
