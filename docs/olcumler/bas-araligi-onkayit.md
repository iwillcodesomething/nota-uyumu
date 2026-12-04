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
