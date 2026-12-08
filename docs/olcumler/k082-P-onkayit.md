# K-082 yöntem P ön-kaydı: perde kestirim hatası kaynaklı haksız kırmızı (07.12.2026)

Görev: `docs/gorevler/GOREV-INSAN-DOGRUSU.md` §1, §6, §7. Teşhis (`docs/olcumler/insan-dogrusu-teshis.md`): gerçek 5 kayıtta
Söyle sonucundaki 57 haksız kırmızının 15'i (%26) "perde kestirim hatası" sınıfında. Bu belge ÖLÇÜMDEN ÖNCE yazıldı ve
commit edildi. Adaylar, ölçütler ve seçim kuralı sonradan değiştirilmez; değişiklik gerekirse "Ek" başlığıyla, tarih ve
gerekçeyle eklenir. Oktav kararı kapsam dışıdır (ayrı ajan); bütün kurallar oktavı katlar (±1200 c).

## 1. Alt sınıf teşhisi (kare kare; adaylardan önce)

Kaynak: teşhis dökümü (`InsanDogrusuTeshisTest`, gerçek, Kontrol kapalı) + bu yöntemin kare özellikleri
(`K082PerdeGuveniTest`, gerçek, yalnız taban). Taban teşhisle bit bit aynı: haksız 57/1268, gri 74/1342. Her notada
notanın [başlangıç, bitiş) içindeki güvenilir ürün kareleri, merkezden ≥ 57 c "sapan" kareler. İlk tutan kural:

| Alt sınıf | Kural (sapan karelerin) | Nota | Örnek |
|---|---|---:|---|
| Geçiş: komşu notaya kayış ya da aşma (SwiftF0 güveni yüksek) | yarısından çoğu notanın son (ilk) yarısında ve hepsi sonraki (önceki) notanın yönünde | 8 | J'entends #62: −73, −98, −477, −574 c, güven 0,64–0,92; sonraki nota −430 c'de, kestirici doğru izliyor |
| Düşük güven | yarısı ya da çoğu SwiftF0 güveni < 0,5 | 4 | Kızılcık Soprano #16: güven 0,54 / 0,30 / 0,39; Kızılcıklar Bas #147–148: 0,33–0,50 (YIN de aynı yönde) |
| Alt/üst harmonik (702 / 1200 / 1902 c ±80) | yarısı ya da çoğu | 1 | J'entends #132: −682, −699 c |
| İki kestirici çelişkisi (kör YIN güveni ≥ 0,75, katlanmış fark > 50 c) | yarısı ya da çoğu | 1 | Kızılcık Soprano #349 |
| Diğer (güven yüksek, kararsız perde) | — | 1 | J'entends #90 |
| Bas aralığı, hedefli dal | — | 0 | — |

Bütün doğru notaların güvenilir ürün karelerinde (22 228 kare) SwiftF0 güveni < 0,5 olan pay %6,3, YIN çelişkisi %5,0;
gerçek hata notalarında (KAYIT_SAPMASI, 301 kare) %8,0 ve %6,6.

**Sonuç:** "Perde kestirim hatası" sınıfının yarısından fazlası (8/15) kestiricinin hatası değil: kestirici kısa
(150–290 ms) notada şarkıcının bir sonraki notaya erken kayışını ya da aşmasını doğru izliyor. Bu pay A (algısal
perde, bırakma noktası) ve B (zaman penceresi) yöntemlerinin kapsamında; P ona dokunmaz. P'nin hedefi gerçek kestirim
hataları: düşük güven (4), harmonik (1), çelişki (1), yani 15 notanın en çok 6'sı (gerçek haksız kırmızının ≈ %10'u).

## 2. Yöntem (ortak çerçeve)

`PerdeGuveni.kt` (core, commonMain). Bayrak `ScoringSettings.perdeGuveni: PerdeGuveniAyar?`, varsayılan `null` = kapalı;
kapalıyken ürün bit bit aynı.

- Ölçüm sonrası (oktav adımından SONRA), her güvenilir ve kapının kapatmadığı ölçülmüş karede yalnız hedefe BAKMAYAN
  özelliklerle "şüpheli" kararı verilir (Y-1): karenin SwiftF0 güveni, aynı anda kör YIN (1024 örnek / 22 050 Hz, karenin
  kayıt anına ortalı) ve komşu ürün kareleri. Şüpheli kare `guvenilir = false` olur, perdesi korunur.
- `Scorer.evaluate` (bayrak açıkken tek dal): birimin güvenilir kareleri ≥ 3 ve ≥ `minEvaluated` × pencere ise şüpheli
  kareler birimden çıkar; değilse şüpheli kareler eski hâliyle sayılır. Böylece P hiçbir birimi taban olduğundan daha çok
  "değerlendirilemedi" yapamaz (gri kaçış kapısı değil, R-3). Kapalıyken dal hiç çalışmaz.
- Şüpheli kare sessiz SAYILMAZ (sesli payı düşürüp kırmızı yapmaz), yalnız perde kararından çıkar.

## 3. Adaylar (en çok 3; başka varyant denenmez)

| Ad | Kural (şüpheli kare) | Hedeflediği alt sınıf |
|---|---|---|
| P1 `guven` | SwiftF0 güveni < 0,5 (ürün sesli eşiği 0,2 aynen kalır) | düşük güven |
| P2 `celiski` | kör YIN güveni ≥ 0,75 ve \|katla(ürün − YIN)\| > 50 c | iki kestirici çelişkisi |
| P3 `sicrama` | ±3 komşu üründen en az 3 güvenilir karenin perdesine göre katlanmış farkların ortancası > 150 c | alt/üst harmonik, tek kare sıçraması |

İki ya da üç aday tutarsa birleşimleri (P1 ∪ P2 …) dış yarıdan önce eğitimde AYRICA ölçülür ve aynı seçim kuralına girer
(§6 F'nin yerel karşılığı; yeni eşik yok).

## 4. Veri, bölme, kullanım sırası

- Ana küme `testdata-ozel/insan-dogrusu-v1`, bölme `docs/olcumler/insan-dogrusu-v1-bolme.json` (eser bazlı). Seçim YALNIZ
  eğitimde (110 kayıt, 55 eser; her kaydın doğru ve hata eşi). Dışarıda tutulan yarı (54 kayıt) taban + seçilen aday
  ile BİR kez. Test (36) kullanılmaz.
- Gerçek kayıtlar (teşhisteki 5 tek partili kayıt, hakem sınıfları) ayrı satır, eser bazında iki parça: G1 = Kızılcık
  (Soprano, Alto, Kızılcıklar Bas; `k_z_lc_klar_oldu_mu_1`), G2 = Bisiklet Bas + J'entends S/T\*. Seçimde kullanılmaz;
  bütün adaylar bilgi için yazılır. Not: §1 alt sınıf teşhisi bu 5 kaydın hepsine baktı (yöntem fikri örneklem içi);
  eşikler kayıtlara göre ayarlanmadı, önceden sabit.
- Zincir: Söyle sonucu ürün yolu (`SoyleSonrasiOlcum.olc` X2Ayar.URUN → `oktavla` K-069 → `Scorer.evaluate` varsayılan +
  bayrak). Kareler bir kez hesaplanıp önbelleğe yazılır (scratchpad, git dışı); adaylar aynı karelerle puanlanır.
  Test `K082PerdeGuveniTest`, tablolar `scripts/k082_perde_guveni.py`.

## 5. Ölçütler (her satır parti parti: Soprano, Alto, Tenor, **Bas ayrı**, toplam)

1. Haksız kırmızı: doğru eşin (temiz) değerlendirilen notalarında doğruluk < 0,5. Hedef ≤ %5 her partide.
2. Değerlendirilemeyen: doğru eşte gri payı; ≤ %10; tabandan artış yok (yapı gereği beklenir; ölçülür).
3. Yakalama: hata eşinde |hata| ≥ 80 c perde hataları (yarım, tam, yanlış nota, oktav, pes/tiz ≥ 80 c) kırmızı.
   Yarım ses ve oktav ayrı satır; ayrıca tam/yanlış/pes-tiz. A2 vekili = bu satır; ≥ %99 ya da tabandan gerilemez.
4. Hata notasında gri, eksik nota kırmızısı (bilgi), hızlı (< 150 ms) haksız ve gri.
5. Gerçek kayıt: doğru (hakem UYUYOR / etiketsiz) haksız kırmızı ve gri, KAYIT_SAPMASI yakalama.

## 6. Seçim kuralı (yalnız eğitim)

Uygun aday: (a) yakalama toplamı ve her partide tabandan en çok 0,5 puan aşağıda; yarım ses ve oktav yakalama en çok
0,5 puan aşağıda; (b) gri hiçbir partide tabandan 0,2 puandan çok artmaz; (c) hızlı haksız tabandan en çok 0,5 puan
yukarıda; (d) haksız kırmızı hiçbir partide tabandan 0,2 puandan çok artmaz. Uygun adaylar arasında toplam haksız
kırmızısı en düşük olan seçilir (eşitlikte en kötü parti, sonra P1 < P2 < P3). Seçilen aday toplam haksız kırmızıyı en az
1 nota düşürmüyorsa P TUTMADI: bütün adaylar YASAKLI'ya (Y-190…), bayrak kapalı kalır, dış yarıya gidilmez.

Dış yarıda karar: seçilen aday (i) toplam haksız kırmızıyı düşürür, (ii) hiçbir partide +0,3 puandan çok artırmaz,
(iii) yakalama ve yarım ses/oktav en çok −0,5 puan, (iv) gri artmaz ise TUTTU. Gerçek kayıt çelişirse gerçek kazanır:
herhangi bir gerçek partide haksız +0,5 puandan ya da gri +1 puandan çok artarsa ürüne alma önerilmez.

## 7. YASAKLI'dan farkı

- **Y-13** (plato yok / ölçer belirsiz → değerlendirilemedi) ve **Y-38** (üç kestirici oylaması, çelişkide gri): ikisi
  de iyileşmeyi gri artırarak getirdi. P hiç gri üretmez: şüpheli kare yalnız birim yine değerlendirilebiliyorsa çıkar,
  değilse eski hâliyle sayılır.
- **Y-40** (BAS_CAPRAZ: bas aralığında YIN–SwiftF0 ayrışan kare gri): gri %5 → %11. P2 aynı çelişki ölçüsünü kullanır
  ama kareyi yalnız birimden çıkarır (gri yapı gereği artmaz), bütün aralıkta ve YIN güveni ≥ 0,75 şartıyla.
- **Y-37 j** (yalnız kısa notada SwiftF0–YIN kare uyumu, uyuşan ≥ 3 kare şartı): X5 sentetik külliyatında hızlı notaya
  özeldi; P2 bütün notalarda, insanlaştırılmış ve gerçek seste, uyuşma şartı yerine çelişen kareyi düşürür.
- **Y-26** (sesli eşiği değiştirmek): P1 sesli eşiğini (0,2) değiştirmez; düşük güvenli kare sessiz sayılmaz (sesli payı
  düşmez), yalnız perde kararından çıkar.
- **Y-30** (kısa ani sıçrama bölütünü dışlama; gerçek oktav hatalarını gizledi), **Y-37 k**: P3 oktavı katlar (±1200 c
  sıçrama şüpheli değildir) ve tek karenin KOMŞU karelere göre farkına bakar; notanın tamamı yanlış perdedeyse komşular da
  oradadır, kare şüpheli olmaz (R-2 / K-018 korunur). Oktav kararına (K-069) dokunulmaz.
- **Y-42 / Y-48 / Y-51** (spektral kestirimle perde DEĞİŞTİRMEK, harmonik doğrulaması): P hiçbir karenin perdesini
  değiştirmez, yalnız çıkarır.
- **Y-1:** hiçbir kural yazılı hedefe bakmaz; birim sınırları (zaman) puanlamanın kendi birimleridir.

## Ek 1 — ölçüm düzeltmesi (07.12.2026, insan külliyatında hiçbir aday ölçülmeden önce)

Koordinatör uyarısı: `KulliyatVeri.planli` yazılı zamanı seyrek örneklenmiş `tempo_haritasi`'ndan kurduğu için
insan-dogrusu-v1'de fermata ve cümle sonlarında notayı 0,1–0,4 sn kaydırıyor (eğitimdeki 110 kaydın 76'sında en az bir
nota > 50 ms). Bu, doğru söyleyişte yapay "perde kestirim hatası" (komşu notanın kareleri) üretir. Düzeltme: yazılı zaman
etiketteki kesin plandan (`plan_bas`, `plan_son`; k082-D 6949866 `planliKesin`, ölçüm testine kopyalandı). Kayıt 40 sn'de
kesildiği için etiketi olmayan notalar söylenmemiştir, sayılmaz. `planli` ile başlatılan ilk koşu (yalnız taban, 1 kayıt,
dosya biçimi hatasıyla yarıda kaldı) "düzeltme öncesi" sayılır ve kullanılmaz. Gerçek kayıtlar etkilenmez. Adaylar,
ölçütler ve seçim kuralı değişmedi.

## Sonuç (07.12.2026): P TUTMADI

Eğitim (110 kayıt, planliKesin; `K082PerdeGuveniTest`, birim testi `PerdeGuveniTest` yeşil). Hücre: oran (sayı).

| Satır | Taban | P1 güven | P2 çelişki | P3 sıçrama |
|---|---|---|---|---|
| Haksız kırmızı, toplam | %5,4 (211/3941) | %5,5 (216) | %5,5 (217) | %5,5 (218) |
| Haksız: Soprano / Alto / Tenor / **Bas** | 4,6 / 6,9 / 0,9 / **5,4** | 5,0 / 7,1 / 0,6 / **4,4** | 4,9 / 7,0 / 0,9 / **5,2** | 4,8 / 7,0 / 0,9 / **5,4** |
| Gri, toplam (Bas) | %9,8 (Bas 8,7) | %9,9 (9,4) | %9,7 (8,9) | %9,6 (8,7) |
| Yakalama ≥ 80 c | %73,2 (613/837) | %72,6 | %73,4 | %73,2 |
| yarım ses / oktav | 90,4 / 80,5 | 89,3 / 79,9 | 90,4 / 80,5 | 90,4 / 80,5 |
| Hızlı haksız / gri | 1,7 / 8,0 | aynı | aynı | aynı |

Seçim kuralı (§6): üç aday da toplam haksız kırmızıyı ARTIRDI ve Soprano'da +0,2 puan sınırını aştı (P1 +0,4, P2 +0,3,
P3 +0,3); P1 yakalamayı da düşürdü (−0,6; Tenor −2,1). Uygun aday yok, dış yarıya ve teste gidilmedi.

Kök neden (dönen notalar): kare çıkarınca kalan çoğunluk bazen yanlış perdede kalıyor. Örnek: bwv29.8 Alto #47 taban
+20 c doğru → P1/P2 ile −1406 c (oktav altı kareler yüksek güvenli ve YIN de aynı yerde; düşük güvenli/çelişen kareler
asıl DOĞRU kareler). Ayrıca çıkarılan kareler akort ofsetini kaydırıyor (bwv29.8 #20: +44 → +74 c). Kestirici
hataları ile doğru kareler aynı güven/çelişki sınıflarında; kare düzeyinde güven şüpheli kareyi ayırmıyor.

Gerçek kayıt (bilgi; seçimde kullanılmadı): haksız %4,5 (57/1268) → P1 %4,9, P2 %4,3 (54; ama Alto 1,6 → 2,9),
P3 %4,4; gri %5,5 → %5,4; KAYIT_SAPMASI yakalama 14/30 → P2 16/30, öbürleri aynı. Bas 6,9 → 7,1 / 5,9 / 5,9.
Gerçekteki küçük P2 kazancı sentetikte tersine dönüyor ve bir partide (Alto) bozuyor; ürüne alma önerilmez.
Bayrak `ScoringSettings.perdeGuveni` kodda varsayılan kapalı kalır (bit bit aynı). YASAKLI Y-190, Y-191, Y-192.

Eşlik dilimi (eğitim, doğru eş; bilgi): taban haksız eşlikli %11,2 (99/885, gri %7,2), eşliksiz %3,7 (112/3056, gri
%10,5). Adaylar iki dilimde de düşürmüyor (eşlikli P1/P2/P3 %11,6 / %11,5 / %11,7; eşliksiz %3,7 / %3,8 / %3,7). Kare
güveni ve kör YIN, ölçerin eşliğin perdesine kaymasını ayırt etmiyor: eşlikteki kare de yüksek güvenli ve YIN ile
uyumlu. Kalan sorun ölçer katmanında (koordinatörün A bulgusuyla aynı); ayrı ön-kayıtlı iş olmalı.
