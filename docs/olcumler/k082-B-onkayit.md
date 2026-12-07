# K-082 yöntem B ön-kaydı: müzikal zaman penceresi (07.12.2026)

Görev: `docs/gorevler/GOREV-INSAN-DOGRUSU.md` §3 "Müzikal zaman penceresi", §6 B, §7. Teşhis:
`docs/olcumler/insan-dogrusu-teshis.md` (gerçek 5 kayıtta Söyle haksız kırmızının %30'u nota geçişi: kayarak giriş/çıkış
ve zamanlama). Bu belge ÖLÇÜMDEN ÖNCE yazıldı ve commit edildi; aşağıdaki varyantlar, ölçütler ve seçim kuralı sonradan
değiştirilmez. Değişiklik gerekirse "Ek" başlığıyla, tarih ve gerekçeyle eklenir.

## 1. Yöntem

`Scorer.evaluate` ölçümleri puanlamadan ÖNCE ölçümlerin zamanını yerel hizalamayla yazılı zamana taşır
(`ZamanPenceresi.kt`, bayrak `ScoringSettings.zamanPenceresi`, varsayılan `null` = kapalı, kapalıyken bit bit aynı).

- Notalar akor grubuna göre sıralanır; ardışık iki grup arasındaki boşluk < 30 ms ise (bitişik) tek ortak sınır, değilse
  giriş ve bitiş ayrı sınır ve aradaki sus ayrı bölüt. Her sınırın yazılı yeri w_k (eşlik/eser zamanı).
- Her sınır yalnız [w_k − Δ_k, w_k + Δ_k] içinde, 10 ms adımlı adaylardan seçilir (dinamik programlama, sınırlar sıralı).
  Δ tempoya bağlıdır: vuruş = sınırın düştüğü ölçünün süresi / vuruş sayısı.
- Kare maliyeti (hedefe bakan ama yalnız ZAMAN için): güvenilir sesli kare, nota bölütünde min(1, |sapma − akort| / 150 c)
  (akor: en yakın üye; akort = ±6 sn'deki hedefe ±50 c yakın karelerin ortancası, ±45 c sınırlı); sus bölütünde 0,5;
  sessiz ya da güvenilmeyen kare her yerde 0 (bilgi yok; Y-1: ses yoksa ölçmeme YOK, sessiz kare yine o notaya düşer).
- Düzenleme: sınır başına λ·|a_k − w_k| / Δ_k, λ = 1 (eşitlikte yazılı yer).
- Her nota bölütü hizalı hâlde en az `enAzPay` × yazılı süre uzunlukta kalır (sus bölütü ≥ 10 ms). Böylece hiçbir notanın
  karelerinin tamamı komşuya taşınamaz: yanlış söylenen nota kendi karelerinin en az yarısını tutar ve kırmızı kalır.
- Sonra kareler parça parça doğrusal eşlemeyle hizalı sınırlardan yazılı sınırlara taşınır (ilk sınırdan önce ve son
  sınırdan sonra sabit öteleme) ve ürün puanlaması DEĞİŞMEDEN koşar (tolerans ±25 c, hataCent, merkez perde, kontur,
  rubato payı, X5 bayrakları aynen). Erken/geç giriş komşu notanın karelerini bu notaya taşımaz; zamanlama sapması perde
  kırmızısı üretmez. Zamanlama hatası ayrı bir ritim kararıdır (Kontrol, K/F2), bu bayrak onu değiştirmez.

## 2. Adaylar (en çok 4; başka varyant denenmez)

| Ad | Δ | enAzPay | Gerekçe |
|---|---|---|---|
| B1 | max(120 ms, vuruş/8) | 0,5 | görev belgesindeki örnek (harfiyen) |
| B2 | max(220 ms, vuruş/8) | 0,5 | gerçek seste \|giriş\| p95 217 ms |
| B3 | clamp(vuruş/2 = sekizlik nota, 120, 350 ms) | 0,5 | tempoya bağlı; Bas p95 366 ms |
| B4 | max(220 ms, vuruş/8) | 0,34 | B2'nin hizalama varyantı (komşuya daha çok kare verilebilir) |

## 3. Veri, bölme, kullanım sırası

- Ana küme: `testdata-ozel/insan-dogrusu-v1` (200 kayıt; bölme `docs/olcumler/insan-dogrusu-v1-bolme.json`, eser bazlı).
  Eğitim (110 kayıt) yalnız seçim için. Dışarıda tutulan (54 kayıt) yalnız taban + seçilen varyantla, BİR kez. Test (36)
  kullanılmaz.
- Gerçek 5 kayıt (teşhisteki tek partili kayıtlar, hakem sınıfları) ayrı satır; taban + seçilen varyant (bilgi için öbür
  adaylar da yazılabilir, seçimde kullanılmaz). Gerçek ile sentetik çelişirse gerçek kazanır: seçilen varyant gerçek
  kümede haksız kırmızıyı herhangi bir partide 0,5 puandan fazla artırırsa ya da gri'yi 1 puandan fazla artırırsa ürüne
  alınma önerilmez.
- Ölçüm zinciri: Söyle sonucu ürün yolu (`SoyleSonrasiOlcum.olc` X2Ayar.URUN + `oktavla` + `Scorer.evaluate`, varsayılan
  ayar), insan külliyatında eser zamanı `KulliyatVeri.planli` (tempo haritası = eşliğin zamanı; şarkıcının sapması üstünde).
  Kareler bir kez hesaplanıp önbelleğe yazılır (scratchpad, git dışı); varyantlar aynı karelerle puanlanır.

## 4. Ölçütler (her satır parti parti: Soprano, Alto, Tenor, Bas; toplam)

1. Haksız kırmızı: temiz eşte hatasız notada (değerlendirilen) doğruluk < 0,5. Hedef ≤ %5 her partide.
2. Yakalama (hatalı eş): hata türü yarım/tam/yanlış nota/pes-tiz (|temiz merkez + kayma| ≥ 80 c) ve oktav → kırmızı.
   Oktav ve yarım ses ayrı satır. A2 (hata ≥ 80 c yakalama) ≥ %99 ya da tabandan gerilemez (en çok −0,5 puan).
3. Eksik nota (söylenmeyen, hatalı eş): kırmızı oranı ve gri oranı ayrı; taban altına inmez.
4. Fazla nota (hatalı eş, yazılıda olmayan): (a) ev sahibi notalı türde ev sahibi notanın kırmızı oranı; (b) boşluktaki
   fazla notanın karelerinden hizalamadan sonra bir nota penceresine taşınan pay (taban: yazılı zamanda o pay). Artmamalı.
5. Hızlı nota (< 150 ms) ayrı satır: haksız kırmızı, yakalama, gri; gerilemez.
6. Değerlendirilemeyen (gri): temiz eşte hatasız notalarda; her satırda; ≤ %10; tabana göre +1 puandan fazla artış
   kabul edilmez. Gri artarak gelen iyileşme sayılmaz.

## 5. Seçim kuralı (yalnız eğitim yarısı)

Uygun aday: (2) toplam yakalama ve A2 tabandan en çok 0,5 puan aşağıda, oktav yakalama gerilemez (−0,5); (3) eksik
kırmızı tabandan aşağı değil; (4) fazla ölçütleri tabandan kötü değil (+1 puan pay); (5) hızlı haksız ve hızlı yakalama
tabandan en çok 0,5 puan kötü; (6) gri her partide ≤ %10 ve tabandan en çok +1 puan. Uygun adaylar arasında en kötü
partinin haksız kırmızısı en düşük olan seçilir; fark < 0,2 puan ise toplam haksız kırmızı, o da eşitse küçük Δ. Hiçbir
aday tabandan iyi değilse (en kötü parti haksız kırmızısı düşmüyorsa) B tutmadı: YASAKLI'ya (Y-180…) yazılır, bayrak
kodda kapalı kalır.

## 6. YASAKLI'dan farkı

- Y-10 / Y-11 (G7 A3, kare düzeyinde kısıtlı DTW / aday tepe zinciri): nota BAŞLANGIÇ zamanını ölçmek için (ritim ölçütü)
  serbest yol arandı ve gerçek değişimleri sildi. Burada amaç zaman ölçmek değil, perde puanlamasında kareyi doğru notaya
  vermek; her sınır ±Δ ile sınırlı, her nota en az yarısını tutar, karar perdeyle yine ürün kuralından.
- Y-6 (yumuşak tempo çapa zinciri) eser–kayıt hizalamasıydı (KayitAnalizi); burada eser zamanı bilinir, yalnız sınır
  yerel kayar.
- Y-36 (X5 c zincir kesme kuralları) ve X5 (i) kalıntı: kareyi DIŞLAYAN kurallardı (haksızla birlikte yakalamayı da
  düşürdü). B kare dışlamaz; kareyi komşu notaya yeniden atar, gri üretmez.
- Y-1: hizalama sessiz kareyi atmaz, hedef "ses yok" diye ölçmeyi bırakmaz; sessiz kare maliyetsizdir ve hangi bölüte
  düşerse orada ürün kuralıyla sayılır.

## Ek 1 — ölçüm düzeltmesi (07.12.2026, eğitim ölçümünden önce)

Koordinatör uyarısı (K-082 D, commit 6949866): `KulliyatVeri.planli` yazılı zamanı 50 noktada bir örneklenmiş
`tempo_haritasi`'ndan kurduğu için fermata ve cümle sonlarında notayı 0,1–0,4 sn kaydırıyor (eğitimde 110 kaydın 76'sı).
Bu, doğru söyleyişte yapay zamanlama hatası üretir ve B'yi doğrudan etkiler. İnsan külliyatı ölçümünde eser zamanı
`KulliyatVeri.planliKesin` (etiketteki kesin `plan_bas`/`plan_son`) ile kurulur. `planli` ile yalnız 2 kayıtlık bir duman
koşusu yapılmıştı (boru hattı denemesi; "düzeltme öncesi", seçimde kullanılmaz, raporlanmaz). Adaylar, ölçütler ve seçim
kuralı değişmedi. Gerçek kayıtlar etkilenmez.

## Ek 2 — B′: hedefsiz sınır (07.12.2026, ölçümden önce)

B (Y-180) tutmadı: sınırı HEDEF perdeye göre maliyetle seçtiği için yarım ses kaymış basamaklı dizide notaya komşunun
karelerini verdi (hata yeşile döndü) ve sınır kayınca kapının güvenilmeyen kareleri notaya girdi (hata griye düştü).
B′ aynı çerçeveyi (kareleri hizalı sınırlardan yazılı sınırlara parça parça doğrusal taşıyıp ürün puanlamasını değiştirmeden
koşmak) korur, yalnız SINIRIN NASIL BULUNDUĞU değişir:

- **Hedef perdeye hiç bakılmaz.** Nota–nota sınırı söylenen perde eğrisinin değiştiği yerdir: pencere içindeki her kare
  zamanı τ için, τ'dan önceki ve sonraki L = 60 ms'deki güvenilir sesli karelerin (her yanda en az 2) perde ortancaları
  arasındaki fark |sıçrama|; en büyük sıçrama ≥ D = 50 c ise sınır oraya taşınır, yoksa yazılı yerde kalır. Hangi
  notanın hangi perdede olduğu, sıçramanın yönü ve hedefe uyum kullanılmaz.
- Sus–nota (giriş) ve nota–sus (bitiş) sınırı yalnız seslilik geçişinden: girişte önündeki L içinde sesli kare yok,
  arkasındaki L içinde en az 3 sesli kare olan ilk zaman; bitişte tersi (son zaman). Bulunamazsa yazılı yer.
- **Kapının güvenilmeyen kareleri (`guvenilir = false`) sınır aramasında hiç sayılmaz** (ne sesli ne sessiz).
- Sınır yalnız yazılı yerin ±Δ içinde ve ayrıca her iki yandaki notanın yazılı süresinin en çok %25'i kadar kayabilir
  (her nota hizalı hâlde en az yazılı süresinin %50'sini tutar; komşu sınırın penceresine taşmaz). Sıralama bozulursa
  (sus ≤ 10 ms) o sınır yazılı yerde kalır.

Adaylar (en çok 2):

| Ad | Δ | D | Gerekçe |
|---|---|---|---|
| B′1 | max(120 ms, vuruş/8) | 50 c | B1'in penceresi |
| B′2 | max(220 ms, vuruş/8) | 50 c | gerçek p95 giriş 217 ms (B2'nin penceresi) |

Seçim kuralı §5 ile aynı: yakalama ve A2 tabandan en çok 0,5 puan düşer; oktav −0,5; eksik nota kırmızısı düşmez; fazla
ölçütleri +1 puan payla kötüleşmez; hızlı nota satırları en çok 0,5 puan kötüleşir; gri her partide ≤ %10 ve en çok
+1 puan (gri artışıyla gelen iyileşme sayılmaz). Uygun adaylardan en kötü partinin haksız kırmızısı en düşük olan seçilir.
Ayrıca denetlenir (rapora yazılır): bwv393 Soprano'nun art arda yarım ses pes notaları kırmızı kalıyor mu; gerçek Bas
haksız kırmızısı %6,9'un altına iniyor mu; gerçek hata (KAYIT_SAPMASI) kırmızısı 14/30'dan düşmüyor mu. Gerçek kümede Bas
kötüleşir ya da gerçek hata kırmızısı düşerse ürüne alma önerilmez. Bir aday geçerse dışarıda tutulan yarı BİR kez
(taban + seçilen); geçmezse Y-181 ve sonuç belgesine "B için gerekçeli ENGEL". Bayrak aynı alan
(`ScoringSettings.zamanPenceresi`, `Ayar.hedefsiz = true`); varsayılan kapalı.
