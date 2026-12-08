# K-082 yöntem M ön-kaydı: haksız kırmızının ÖLÇER katmanındaki kaynağı (07.12.2026)

Görev: `docs/gorevler/GOREV-INSAN-DOGRUSU.md` §1, §7. Bu belge ÖLÇÜMDEN ÖNCE yazıldı ve commit edildi (adayların hiçbiri
insan külliyatında ya da gerçek kayıtta puanlanmadı). Adaylar, ölçütler ve seçim kuralı sonradan değiştirilmez; gerekirse
"Ek" başlığıyla, tarih ve gerekçeyle eklenir. Dal `k082-M`.

## 1. Teşhis (ölçüt değil; taban = yöntem P'nin taban çıktısı, planliKesin)

Araç: `K082MTest` (`K082M=teshis`; P'nin nota sonuçları + ürün kareleri + SwiftF0 adayları + Basic Pitch tepeleri + o
anda çalan öbür parti notaları), tablo `python3 -I scripts/k082_m.py teshis <dizin>`. "Sapan kare": notanın ölçülmüş,
güvenilir karesi, ölçülen perde şarkıcının gerçek perdesinden (hedef + etiketteki merkez sapması; gerçekte hedef) > 57 c.
Nota sınıfı = sapan karelerinin çoğunluk sınıfı. Sayılar eğitim (110 kayıt) doğru eşi; taban P ile bire bir aynı
(eşlikli haksız 99/885, eşliksiz 112/3056).

**Eşlikli sentetik (99 haksız nota; Soprano 35, Alto 45, Tenor 2, Bas 17):**

| Sınıf | Soprano | Alto | Tenor | **Bas** | Toplam |
|---|---:|---:|---:|---:|---:|
| eşlik sesi: alt ses (kök) | 6 | 13 | 1 | 0 | 20 |
| eşlik sesi: iç ses | 12 | 13 | 0 | 3 | 28 |
| eşlik sesi: üst ses (melodi) | 0 | 5 | 0 | 0 | 5 |
| eşlik oktavı | 3 | 2 | 1 | 6 | 12 |
| kendi oktavı / harmoniği | 1 | 3 | 0 | 3 | 7 |
| yakın (≤ 150 c) | 7 | 2 | 0 | 0 | 9 |
| diğer / sesli pay | 6 | 7 | 0 | 5 | 18 |

- Eşlikli haksızın **53/99'u (%54) eşliğin bir sesi** (en çok iç ses ve kök), 12'si eşliğin oktavı. Ölçülen perde notanın
  çoğunda baştan sona eşlikte kalıyor (96 notanın 87'si "tamamı ≥ %60"); geçiş anı sorunu değil.
- Ölçer dalı: sapan karelerin 881/1273'ü `YIN_UZAK` (kör SwiftF0 eşliğe kaydı, hedefli kanıt şarkıcıyı bulamadı), 315'i
  `YIN_KABUL`. Şarkıcının perdesinin eşliğin harmoniği olduğu (ölçülen = ortak alt temel) nota yalnız 9.
- **Kapsama:** sapan karelerde şarkıcının gerçek perdesi SwiftF0'ın 2.–3. adayında %39, Basic Pitch tepelerinde (≥ 0,2,
  ±60 c) %60, ikisinden birinde %62. Eşliksizde sırasıyla %10 / %13 / %21: eşliksiz haksız kırmızı aday seçimiyle çözülecek
  türden değil (çoğu "yakın ≤ 150 c" ve "diğer").
- Gri (eşlikli): çoğu `HEDEFLI_BELIRSIZ` (maskeleme; Bas 21/25).

**Gerçek 5 kayıt (doğru nota):** Alto 4/248, Soprano 13/347, S/T\* 12/297, **Bas ayrı: Kızılcıklar Bas 28/331 haksız,
57/388 gri; Bisiklet Bas 0/102, gri 0.** 3 kayıtta öbür partiler duyuluyor (k082-K2-sonuc etiket denetimi: J'entends
soprano-tenor çok sesli, Kızılcık Alto ve Soprano'da öbür partiler belirgin); 2 kayıtta (Bas'lar) zayıf.
- Kızılcıklar Bas haksız (28): 21'i **sınırda** (|merkez| 58–125 c; 19'u tiz; SwiftF0 güveni çoğunda 0,7–0,96;
  sapan kareleri 2 notada eşliğin üst sesinde), 6'sı büyük sapma (±220…±875 c), 1'i sesli pay. Alt harmonik / oktav
  sınıfı: **0**. Kısa nota (< 250 ms) 19/28. Bu satır ölçer adayı değil: A1 teşhisinin "kayıtta gerçek tiz söyleyiş" bulgusuyla aynı (Ekrem'in
  kulak doğrulaması açık iş).
- Kızılcıklar Bas gri (57): 41'i kısa nota (< 250 ms), 15'i kare kapısı (yabancı ses), 1 diğer. Düşük enerji sınıfı 0.
- Gerçekte sapan karelerde hedef SwiftF0 2.–3. adayında %14, Basic Pitch'te %31, birinde %39.

**Sonuç:** eşlikli kayıtta ölçerin tek perde vermesi asıl kaynak; şarkıcının perdesi çoğu zaman adaylarda var ama
birinci değil. Gerçek Bas'ın haksız ve grisi ölçerin eşliğe kaymasından değil (kısa nota, sınırda tiz, kapı); M'nin
gerçek Bas'ı düzeltmesi BEKLENMEZ, yalnız bozmaması denetlenir.

## 2. Yöntem (ortak çerçeve)

- `SwiftF0.detectAdayli(ses, sr, 3)`: `detect` ile bit bit aynı sonuç + kare başına en çok 3 aday (perde logit'lerindeki
  yerel tepeler; her tepe ürünün çözümlemesiyle, puan = tepenin softmax kütlesi).
- `CokAday.sec` (commonMain): SwiftF0'ın SESLİ dediği her kare için aday kümesi = ürünün perdesi (birinci) + puanı ≥ 0,05
  olan öbür tepeler (+ M3'te Basic Pitch tepeleri). Birinci adayın **oktav eşdeğerleri aday değildir** (oktav kararı
  K-069 / OktavKarari'nın işi; Y-37 k ve Y-30'un "gerçek oktav hatasını gizleme" dersi). Sesli bölüt başına Viterbi:
  maliyet = Σ −ln(puan) + 0,5 × min(|Δ yarım ses|, 12) komşu kareler arası (+ M2/M3: aralık önseli). Sessiz kare sessiz
  kalır (seslilik değişmez, Y-26).
- Seçilen perde [HedefliAkis.karar]'a giden kör perdenin yerine geçer (ürünün kalanı aynen: hedefli kanıt, kapı, K-069
  oktav, Scorer). Bayrak: `SoyleSonrasiOlcum.olc(cokAday = …)` (ölçüm ayarı), varsayılan `null` = kapalı, bit bit aynı
  (`CokAdayTest`). Canlı gösterge, porte, Kontrol eşlik kapısı dosyalarına dokunulmaz.

**Y-1 (hedefe bakmak yasak) ve riski:** hiçbir maliyet terimi yazılı hedefi, partinin yazılı aralığını ya da öbür
partilerin notalarını kullanmaz. Hedefe en yakın adayı seçmek yanlışı doğru gösterirdi: aday kümesinde eşlik hedef perdeyi
çalıyorsa (unison/katlama) ve şarkıcı yanlış söylüyorsa, hedefe bakan bir seçim eşliği seçip hatayı gizler. M bunu yapmaz;
ama süreklilik/aralık bile şans eseri o adayı seçebilir. Denetimler: (i) `CokAdayTest`: yarım ses pes söylenen nota
(tek kaynak) üç ayarda da yarım ses pes ölçülür; (ii) eğitim hata eşinde **yarım ses ve oktav yakalanan nota sayısı
tabandan DÜŞMEZ** (tek nota bile düşerse aday elenir); (iii) "gizlenen hata" sayısı (tabanda kırmızı, adayda kırmızı
olmayan hata notası) tür tür raporlanır.

## 3. Adaylar (en çok 3; başka varyant denenmez; değerler önceden sabit)

| Ad | Aday kümesi | Seçim | Hedeflediği sınıf |
|---|---|---|---|
| M1 süreklilik | SwiftF0 ilk 3 tepe | Viterbi (puan + geçiş) | kısa sapmalar (ölçer birkaç kare eşliğe kayıp dönüyor). Not: teşhisteki eşlikli notaların çoğu baştan sona eşlikte; M1'in etkisi küçük beklenir (taban karşılaştırması) |
| M2 süreklilik + kendi aralığı | M1 | M1 + aralık önseli: kaydın KENDİ sesli karelerindeki birinci adayların %10–%90 dilimi ± 3 yarım ses dışındaki her yarım ses için 1,0 | eşliğin kökü / alt sesi (şarkıcının aralığının altında kalan eşlik) |
| M3 M2 + Basic Pitch | M2 + Basic Pitch nota tepeleri (≥ 0,3), puanı olasılık × 0,5; ince perde `CokAday.incelt` (adayın ±0,6 yarım ses gecikme aralığında normalize fark, ≈ 93 ms; en küçük değer > 0,8 ise aday atılır) | M2 | şarkıcının SwiftF0 adaylarında olmadığı kareler (kapsama %39 → %62) |

## 4. Veri, bölme, kullanım sırası

- `testdata-ozel/insan-dogrusu-v1`, bölme `docs/olcumler/insan-dogrusu-v1-bolme.json` (eser bazlı). Zaman
  `KulliyatVeri.planliKesin`. Seçim YALNIZ eğitimde (110 kayıt, doğru + hata eşi). Dış yarı (54 kayıt) taban + seçilen
  aday ile BİR kez. Test (36) kullanılmaz. Eşlikli ve eşliksiz dilim her satırda ayrı.
- Gerçek 5 tek partili kayıt (hakem sınıfları): bütün adaylar bilgi için ölçülür, seçimde değil, ama VETO hakkı var (§6).
- Zincir: `SoyleSonrasiOlcum.olc` (X2Ayar.URUN, kapı mn04) → `oktavla` (K-069, Basic Pitch kanıtı) → `Scorer.evaluate`
  varsayılan. Taban aynı koşuda `cokAday = null` ile. Test `K082MTest` (`K082M=insan|gercek`), tablolar
  `scripts/k082_m.py tablo`.

## 5. Ölçütler (her satır Soprano, Alto, Tenor, **Bas ayrı**, toplam; eşlikli/eşliksiz ayrı; her hücrede gri)

1. Haksız kırmızı: doğru eşin değerlendirilen notalarında doğruluk < 0,5. DoD ≤ %5 her parti.
2. Gri (değerlendirilemeyen): DoD ≤ %10; gri artışıyla gelen iyileşme sayılmaz.
3. Yakalama (k082_a_olc ile aynı tanım): yarım, tam, oktav, yanlış nota, pes/tiz 100/200; kırmızı / değerlendirilen,
   gri ayrı. DoD ≥ %98; yarım ses ve oktav ayrı satır. A2 ≥ %99 resmi koşusu (`GercekPuanTest`) yalnız aday dışta tutarsa.
4. Hızlı (< 150 ms) haksız; hata eşinde doğru notada kırmızı (bilgi).
5. Gerçek: doğru (UYUYOR / etiketsiz) haksız ve gri, kayıt başına; KAYIT_SAPMASI yakalama.

Tabanda DoD'u tutmayan satırlar (bilinen): eşlikli haksız (%11,2), Alto haksız, sentetik Soprano grisi (%14,2), gerçek
Kızılcıklar Bas haksız ve grisi, birleşik yakalama %97,6. M'nin işi bunlardan ölçer kaynaklı olanı (eşlikli) düşürmek;
DoD'a ulaşmak ayrı yazılır.

## 6. Seçim kuralı (yalnız eğitim)

Uygun aday: (a) toplam haksız kırmızı en az 3 nota düşer; hiçbir partide (Bas dahil) ve eşlikli/eşliksiz dilimin hiçbirinde
+0,2 puandan çok artmaz; (b) gri hiçbir partide +0,2 puandan çok artmaz ve toplam gri artmaz; (c) yarım ses ve oktav
yakalanan nota sayısı düşmez, birleşik yakalama en çok −0,3 puan; (d) hızlı haksız en çok +0,5 puan; (e) gerçek 5 kayıtta
hiçbir partide (Bas kayıtları ayrı) haksız +0,5 puandan ya da gri +1 puandan çok artmaz, KAYIT_SAPMASI yakalama düşmez
(gerçek kazanır). Uygun adaylar arasında toplam haksız kırmızısı en düşük olan seçilir (eşitlikte M1 < M2 < M3, basit
olan). Uygun aday yoksa M TUTMADI: adaylar YASAKLI'ya (Y-230…), bayrak kapalı, dış yarıya gidilmez.

Dış yarıda (bir kez): seçilen aday (i) toplam haksızı düşürür, (ii) hiçbir partide/dilimde +0,3 puandan çok artırmaz,
(iii) yarım ses ve oktav yakalanan sayısı düşmez, birleşik yakalama en çok −0,3, (iv) gri artmaz ise TUTTU. Tutarsa A2
resmi koşusu önerilir (bayrak `GercekPuanTest`'e bağlanmadan ürüne alınmaz).

## 7. A / P / O / K'dan ve YASAKLI'dan farkı

- **A (Y-160…162)** notanın içinde hangi karelerin sayılacağını değiştirdi; **B (Y-180)** nota sınırını hedefe göre
  hizaladı; **P (Y-190…192)** şüpheli kareyi çıkardı; **O (Y-200, Y-201)** oktav kararını değiştirdi. Hiçbiri karenin
  perdesini başka bir kaynaktan seçmedi; P'nin dersi "eşlikteki kare yüksek güvenli ve YIN ile uyumlu, kare güveni
  ayırmıyor". M kareyi çıkarmaz, eşlikteki kareyi ŞARKICININ adayıyla değiştirmeye çalışır; güven değil, iz sürekliliği
  ve kaydın kendi aralığı.
- **Y-170…174 / Y-220…222 (K, K2)** Kontrol'ün kayıt düzeyi eşlik ALGISI (bayrak/kapı); M Söyle ölçerinde kare düzeyi
  perde SEÇİMİ, eşlik kapısına dokunmaz.
- **Y-2** (öbür partilerin o anki perdesindeki ölçümü arka plan sayma) ve **Y-22** (nota bilgili ayırma): yazılı öbür
  partileri kullanıyordu; M yazılı hiçbir şey kullanmaz.
- **Y-44** (Kontrol yerinde partinin YAZILI aralığıyla süzme): M2 kaydın kendi ölçülen aralığını, süzgeç değil maliyet
  olarak kullanır.
- **Y-38** (üç kestirici oylaması, çelişkide gri) ve **Y-40** (YIN–SwiftF0 ayrışmasında gri): gri üretiyordu; M gri
  üretmez, seslilik değişmez.
- **Y-42 / Y-48** (tek hedefsiz spektral kestirimle perdeyi değiştirmek; oktavda kararsız) ve **Y-37 k / Y-30**
  (komşulara göre oktav katlama; gerçek oktav hatalarını gizledi): M oktav eşdeğeri adayı hiç düşünmez; perde değişimi
  yalnız oktav dışı adaylar arasında.
- **Y-51…53** (bas aralığında temel doğrulama, uzun pencere, kör oktav genişletme): gerçek Bas'ın kökü bu teşhiste ölçer
  değil (§1); M Bas'a özel kural içermez.
- **Y-1:** hiçbir kural hedefe bakmaz (§2).
