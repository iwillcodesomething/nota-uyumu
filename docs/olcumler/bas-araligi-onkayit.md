# Bas aralığı perde güveni — ön-kayıt (K-065)

Tarih: 04.12.2026. Bu belge ölçümden ÖNCE yazıldı; seçim ve karar kuralı sonradan değiştirilmez.

## 1. Kapsam ve kök

Ortak kök (K-059, K-065): bas aralığında perde kestirimi güvenilmez.
- A1: Kızılcık Bas haksız ceza %7,3 (hedef ≤ %5).
- A2: kaçan 4 oktav hatasının hepsi Kızılcık Bas (aşağıda teşhis).
- X5: gerçek kayıtta Bas hızlı notada haksız %10,4.

## 2. A2 teşhisi (önbellekten yeniden kurulum, #46 ile birebir: kaçan 4/31)

`A2TeshisTest` (A2_TESHIS=1) GercekPuanTest'in aday seçimini ve perde önbelleğini kullanır; yeni ölçüm yapmaz.
Dört kaçan oktav hatası (Kızılcık Bas, +1200 c): ölçü 17 (52,50 sn Si♭2; 53,23 sn Si2/Si2), ölçü 17 (99,11 sn Si♭2),
ölçü 12 (28,93 sn Si2). Hepsinde Basic Pitch gerçek (oktav yukarı) perdeyi açıkça görüyor (0,45–0,68; yazılı perdede
0,11–0,15), mevcut oktav kararı bu yüzden düzeltme yapmıyor (doğru). Kaçış nedeni ölçer: karelerin bir kısmını YIN alt
harmonikte, bir kısmını hedefli kanıt eksik temel frekansla (oktav yukarı sesin harmonikleri hedefin çift harmonikleri)
yazılı perdede ölçüyor; puanlamanın ortancası yazılı perdeye düşüyor, oktav kareleri aykırı diye atılıyor. 99,11 sn'de
notanın çekirdeğinde hiç oktav karesi yok (YIN tamamen alt harmonikte).

Yöntem A2-kör (kodda, `OktavKarari.korOktav`, varsayılan kapalı; GercekPuanTest'te `A2_KOR_OKTAV=1`,
`A2_KOR_KARE=0|2`): yazılı perdeye bakmadan, notanın ölçümlerinin ortancası ile ondan bir/iki oktav ötedeki küme
arasında Basic Pitch'in o iki perdedeki kanıtı karar verir; öbür küme ≥ 0,3 ve ortanca kümesinin 2 katıysa bütün
kareler o oktava taşınır. Önbellekten yeniden oynatma (ölçüm değil): oktav 27/31 → 30/31 (kare eşiği 2) ve 31/31
(eşik 0, her notada sorar); dört kayıtta temiz ölçümde taşınan kare 0, doğrulanmış birimlerde değişen 0 (haksız riski 0
birim); ±100 c ve diyatonik kaçanları değişmez.

## 3. Bas yöntemi (ön-kayıt)

**BAS_CAPRAZ (iki kör kestiricinin bas aralığında çapraz doğrulaması).** Ölçülen perdesi (YIN ya da SwiftF0) bas
aralığında (< MIDI 55, Sol3) olan her karede YIN (medyan 5) ve SwiftF0 değerleri oktav katlanarak karşılaştırılır;
fark > D cent ise o kare "değerlendirilemedi" (gri) olur. Birim ancak güvenilir karesi yetersiz kalırsa gri olur
(mevcut kural, değişmez). Yazılı hedef kullanılmaz: aralık ve karar yalnız iki ölçümden. Bayrak: `BAS_CAPRAZ=<D>`
(boş = kapalı; ürün varsayılanı değişmez).

Yasaklı yöntemlerden farkı:
- Y-1 / Y-3 / Y-4: hedefte (hedefli kanıtta) sese bakar; BAS_CAPRAZ hedef perdeye hiç bakmaz.
- Y-2: öbür partilerin notadaki perdesini kullanır; burada nota kullanılmaz.
- Y-12 / Y-14: birim merkezini plato/vibrato kuralıyla değiştirir; burada merkez hesabı aynı, yalnız kare güveni.
- Y-13: birim düzeyinde "plato yok ya da belirsiz → değ. yok" (bütün aralıklar); burada kare düzeyinde, yalnız bas
  aralığında ve yalnız iki bağımsız kestirici çeliştiğinde. Değ. yok artışı kabul ölçütünde sınırlı (aşağıda).
- Y-36: puanlama kuralı (kalıntı, sesli kare sayısı); burada ölçüm katmanı.
- Y-37 j: kısa notada "uyuşan ≥ 3 kare" şartı (hızlı notalar, bütün aralık); burada her süre, yalnız bas aralığı,
  çelişen kare gri (uyuşma şartı yok). Y-37 k: komşu perdeye göre katlama; burada katlama yok.

## 4. Seçim (eğitim yarısı) ve karar (dışarıda tutulan yarı)

- Aday D: 50, 80, 120 cent. Seçim yalnız çift yarıda: X5 dev (`X5_YARI=cift`, ürün zinciri) ve külliyat dev
  (`KULLIYAT_YARI=cift`, YIN zinciri). Her biri BAS_CAPRAZ kapalı ve üç D ile.
- Seçim kuralı: Bas haksız cezası en düşük D; şu şartlarla: Bas değ. yok artışı ≤ 1 puan, Bas hata yakalama düşmez,
  Soprano/Alto/Tenor haksız ≤ +0,5 puan ve değ. yok ≤ +1 puan. Şartı sağlayan D yoksa yöntem tutmadı (YASAKLI'ya).
- Karar: seçilen D tek yarıda (`X5_YARI=tek`, `KULLIYAT_YARI=tek`) BİR kez; aynı şartlar ve Bas haksız düşmeli.
  Tutarsa gerçek kayıt ölçümü (A1, A2, X5 Bas) kuyruktan; gerçek kayıtta kabul: A1 Bas haksız düşer, A2 gerilemez,
  değ. yok ≤ %10 ve iyileşme değ. yok artışından gelmez.

## 5. Sonuç (çift yarı, 04.12.2026) — BAS_CAPRAZ tutmadı

Külliyat dev çift yarı (YIN zinciri, 47 parça); haksız % / değ. yok % / yakalama % / hatalı notada değ. yok %:

| Parti | kapalı | D = 50 | D = 80 | D = 120 |
|---|---|---|---|---|
| Bas | 1,14 / 5,05 / 98,96 / 28,11 | 1,03 / 12,09 / 98,91 / 31,34 | 1,02 / 11,37 / 98,91 / 31,34 | 1,02 / 11,37 / 98,91 / 31,34 |
| Tenor | 0,76 / 5,71 / 100 / 22,58 | 1,16 / 7,86 / 100 / 22,58 | 0,78 / 7,86 / 100 / 22,58 | aynı (D = 80) |
| Alto | 0,26 / 1,52 / 98,41 / 19,47 | değişmez | değişmez | değişmez |
| Soprano | 0,00 / 3,03 / 96,77 / 19,82 | değişmez | değişmez | değişmez |

X5 dev çift yarı (ürün zinciri, 10 parça; kapalı satırı aynı gün 12:07 koşusundan): Bas 1,85 / 6,90 / 58,82 / 10,53
→ D = 50: 1,94 / 11,21 / 58,82 / 10,53; Tenor değ. yok 7,50 → 10,38, yakalama 39,19 → 38,57.

Her D'de Bas değ. yok +6,3 puandan fazla arttı (şart ≤ +1), haksız ancak 0,1 puan düştü; D = 80 ile 120 aynı:
çelişkiler oktav dışı büyük farklar (> 120 c; artış birkaç parçada toplu, ör. bwv274 Bas %2,7 → %32,4). Kural gereği
tek yarı koşulmadı; bayrak kodda kapalı kalır, YASAKLI'ya yazılmalı (ana oturum). X5 D = 80/120 koşusu durduruldu.
