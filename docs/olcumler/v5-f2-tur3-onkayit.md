# v5 F2 tur 3 — Kontrol eşlik algısı ön-kaydı (ölçümden ÖNCE commit edilir)

Tarih: 04.12.2026. Dal `v5-f2-tur3` (taban faed227, v5-kontrol). Tur 1: `v5-f2-onkayit.md`, tur 2: `v5-f2-tur2-onkayit.md`.
Kapsam YALNIZ EŞLİK (K-051); ritim ve yer tanımlarına dokunulmaz (ritim ölçütü Ekrem kararı bekliyor). Bu belge motorun
tur 3 dev koşusundan önce yazıldı; aday ızgarası ve seçim kuralı sonradan değiştirilmez (değişirse tarihli Ek, eski satır
silinmez). **Seçim yalnız dev (150) yarısında; test yarısına dokunulmaz.** Ölçüt tanımları tur 1 §2 ile aynı; her satırda
değerlendirilemedi oranı verilir.

## 0. Tur 2 dev sonucu (taban; faed227, n = 150; bu dalda yeniden koşuldu, aynı)

Eşlik haksız %11,8 (değ. yok %83,7; 417 nota, 8 kırmızı: OKTAV 4, GEC 4); HEPSI haksız %2,45 (%25,7); temiz %0,70 (%11,5);
gürültü %5,12 (%6,1); yer doğru %90,1 / yanlış %0,8 / bulamadım %9,2; hata yakalama HEPSI %65,5 (%23,6).
İşaretlenmeyen ve yeri bulunan eşlikli kayıtlar: kd-0011, kd-0063, kd-0079, kd-0111 (eşlik puanı 0,055–0,134); kırmızıların
hepsi bunlarda (eşliğe kilitli oktav, 400–600 ms "geç").

## 1. Keşif (dev, Python ön çalışması; ölçüm değil, yöntem seçimi için)

Tur 1–2 algısı (`EslikAlgisi`: sesli karelerde f0 harmonikleri ±%3 dışındaki belirgin tepe enerjisinin payı, kayıt
ortalaması; eşik 0,14): eşlikli 28 kaydın 20'si ≥ 0,14, en küçüğü 0,055; eşliksiz 122 kaydın üst ucu 0,163 (2 kayıt ≥ 0,14).
Kök neden (kare düzeyinde bakıldı): (a) ±%3 tolerans, 70 ms pencerede vibratonun (±30–65 c) yaydığı üst harmonikleri yabancı
sayıyor; (b) kaydın KENDİ önceki notasının yankı kuyruğu (rt60 ≤ 0,9 sn) nota geçişlerinde yabancı tepe üretiyor; (c) enerji
payı ortalaması bu geçiş karelerine duyarlı. Eşlikte ise yabancı tepeler sürekli ve birden çok (başka partiler / piyano
harmonik dizisi).

Keşifte bakılan çeşitler (dev; "eşliksizde ≤ 2 işaret eşiğinde işaretlenen eşlikli kayıt"): ±70 c tolerans + ortanca 26/28;
±100 c + kare payı 28/28 ama eşliksizle aralık dar (0,154 / 0,159); **kendi son 0,3 sn perdelerinin harmoniklerini de "kendi"
saymak + "≥ 2 yabancı tepeli kare payı"** 28/28, eşlikli en küçük 0,102, eşliksiz üst üç 0,059 / 0,064 / 0,077 (her 2. kare).
Son çeşit seçildi (aşağıda); ızgara ve kural bu keşiften SONRA, motor koşusundan ÖNCE sabitlendi.

## 2. Yöntem (tur 3 `EslikAlgisi.puan`; hedefe bakmaz)

- Sesli karelerde (SwiftF0 f0'ı olan, her 2. kare) 70 ms Hann penceresi (2^k örnek), 80–4000 Hz.
- Belirgin tepe: yerel tepe, ±20 kutunun ortancasından ≥ 12 dB yüksek, karenin en yükseğinden ≤ 40 dB aşağı (tur 1 ile aynı).
- "Kendi" tepe: kaydın şimdiki f0'ının ya da son 0,3 sn'deki sesli karelerinin perdelerinin (çeyrek ses ızgarasına
  yuvarlanmış) bir harmoniğine ±70 c (en az 1,5 kutu) yakın. Değilse yabancı.
- Kare çok perdeli: yabancı tepe sayısı ≥ 2. **Puan = çok perdeli kare payı.** Puan ≥ eşik → `eslikNedeniyleGuvenilmez`
  (tur 1 gibi: notalar gri ESLIK, hata listesi boş; yer ve ton bilgi olarak kalır).
- Ek (varsayım): eşlik algılanan kayıtta yer bulunamadığında da `eslikNedeniyleGuvenilmez` işaretlenir (bulunamadı yanıtı
  aynı; kullanıcı başlangıç ölçüsünü seçse de sonuç eşlik uyarısıyla gelecek). Yer ve nota ölçütlerini değiştirmez.

**Y-44'ten farkı:** Y-44 partinin YAZILI perde aralığıyla kayıt bölütlerini süzüp yer aramasının girdisini değiştirdi (nota
bilgisi kullanır, hizalamayı etkiler; yanlış yer ve eşlik haksızı arttı). Burada nota bilgisi hiç kullanılmaz, yer/hizalama/
ölçüm yolu değişmez; yalnız kaydın kendi spektrumu ve kendi f0'ı ile "kayıtta aynı anda başka perde var mı" sorusu. **Y-1/Y-3
farkı:** yazılı hedef nota ne ölçüme ne algıya girer; kaydın kendi geçmiş perdeleri yalnız yankıyı ayırmak için.

Denenmeyenler (gerekçe): `NmfAyirma`'yı commonMain'e taşımak — ayırma eser zamanlamasına bağlı (önce hizalama ister) ve
X4 (B) ürün davranışına dokunmadan taşımak bu turun kapsamını aşıyor; çok perdeli kareden parti aralığına göre perde seçmek —
parti aralıkları çakışıyor (Alto/Tenor), yazılı aralık kullanmak Y-44 türü risk. Ölçüt "işaretli" koluyla karşılanabiliyorsa
bunlar F2 sonrasına kalır.

## 3. Aday ızgarası ve seçim kuralı (dev)

- Eşik ∈ {0,06; 0,08; 0,10; 0,12; 0,15} (yöntem parametreleri §2'de sabit).
- Kural: eşliksiz kayıtlarda (dev, eşlik koşulu dışındaki 122 kayıt, ilgisiz dahil) yanlış işaret ≤ %2 olan adaylar
  arasında işaretlenen eşlikli kayıt sayısı en çok olanlar; bunların ortadaki (çift sayıda ise küçüğü). Hiçbiri sağlamazsa
  algı tur 2'deki gibi kalır ve "tutmadı" yazılır.
- Kabul (tam dev koşusu, seçilmiş eşikle): eşlikli kayıtta haksız ≤ %5 (işaretlenmeyenlerde) YA DA kayıt işaretli;
  eşliksiz yanlış işaret ≤ %2; temiz / gürültü haksız, yer, hata yakalama tur 2'ye göre gerilemez. Tutmazsa değişiklik geri
  alınır ve YASAKLI'ya (Y-47'den) yazılır.
- Keşif beklentisi (doğrulanacak, ölçüm değil): 0,06'da eşliksizde 2 işaret, 0,08 / 0,10'da 0; üçünde 28/28 → 0,08.

## Sonuç (dev, n = 150; her satırda değerlendirilemedi; faed227 → tur 3)

Seçim (§3 kuralı, algı puanı tam dev koşusundan): 0,06 → eşliksizde 2 yanlış işaret (%1,6), 28/28; 0,08 → 0, 28/28;
0,10 → 0, 28/28; 0,12 / 0,15 → 0, 27/28. En çok işaretleyen üç adayın ortadaki **0,08**. Eşlikli en küçük puan 0,102;
eşliksiz üst üç 0,059 / 0,064 / 0,077 (Python ön çalışmasıyla aynı).

| Satır (hedef) | Tur 2 | Tur 3 |
|---|---|---|
| Eşlik işareti: eşlikli işaretli / eşliksiz yanlış işaret (≤ %2) | 20/28 / 2/122 (%1,6) | 28/28 / 0/122 (%0) |
| Haksız eşlik (≤ %5 ya da işaretli), değ. yok | %11,8, %83,7 | — (hepsi işaretli: puan yok, K-051 uyarısı), %100 |
| Haksız temiz (≤ %2), değ. yok | %0,70, %11,5 | %1,28, %3,4 |
| Haksız gürültü (≤ %5), değ. yok | %5,12, %6,1 | %5,12, %6,1 (aynı) |
| Haksız HEPSI, değ. yok | %2,45, %25,7 | %2,06, %27,1 |
| Yer doğru / yanlış / bulamadım; ilgisiz ret | %90,1 / %0,8 / %9,2; 19/19 | aynı |
| Hata yakalama HEPSI, değ. yok | %65,5, %23,6 | %66,2, %23,0 |
| Tür doğruluğu / doğru ölçü | %96,9 / %99,0 | %98,0 / %99,0 |
| Ton ±10 c kayıt payı (değ. yok) | %89,3 (%9,2) | aynı |

Değerlendirilemedi ile gelen (kural 3): eşlik satırındaki "kırmızı yok" tümüyle işaretten (değ. yok %83,7 → %100); bu
ölçütün "işaretli" koludur, haksız ceza iyileşmesi sayılmaz. Temizde haksız %0,70 → %1,28 artışı tek kayıttan (kd-0089):
tur 2'de yanlışlıkla eşlik işaretli olduğu için gri sayılıyordu (26 nota), şimdi değerlendiriliyor (24 doğru, 2 kırmızı);
öbür temiz kayıtlarda nota durumları aynı. Değ. yok %11,5 → %3,4; ölçüt (≤ %2) tutuyor. Yakalama artışı da yanlış işaretin
kalkmasından (kd-0052).

Karar: kabul. Eşlikli kayıtta ölçüt "işaretli" koluyla tutuyor; eşliksizde yanlış işaret 0; öbür satırlar gerilemedi
(temizdeki artış yanlış işaretin kalkmasıyla değ. yok düşüşünden). Eşlikte hedef partiyi yakalama (ayırma) yapılmadı: eşlikli
kayıt bugün puanlanmıyor (K-051 uyarısı). Risk: eşik payı dar (0,077 ↔ 0,102); test yarısı F6'da bir kez.
