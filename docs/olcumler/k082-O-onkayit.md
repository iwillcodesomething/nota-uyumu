# K-082 O ön-kayıt: Söyle sonucunda oktav kararı kaynaklı haksız kırmızı (07.12.2026)

Ölçümden ÖNCE yazıldı. Dal `k082-O`. Kapsam yalnız Söyle SONUCU (`SoyleSonrasiOlcum.olc` → `oktavla` → `Scorer.evaluate`);
canlı gösterge (ana oturum), algısal perde (A), zaman penceresi (B) ve oktav dışı kestirim hatası (P) başka ajanlarda.

## 1. Teşhis (seçimden önce; ölçüt değil)

Kaynak: §5 teşhisinin gerçek kayıt dökümleri (`insan-dogrusu-teshis.md`, kod `4602743`; karar kareleri + kör SwiftF0).
"Oktav kararı" sınıfı = doğru nüfusta kırmızı ve |merkez| ≥ 600 c: 10 nota (Soprano 4, Alto 1, Bas 1, S/T\* 4).
Kare kare incelendi:

| Alt sınıf | Kim | Notanın neresi | Nota (kayıt, t) | Sayı |
|---|---|---|---|---:|
| a) Kör oktav adımı (K-069) doğru ölçümü taşıyor: kör SwiftF0 baştan sona hedefte (güven 1,0), karar kareleri +1 200 c | **OktavKarari** | tamamı | Kızılcık Soprano 106,25 + 106,47 (tek birim, 0,22 + 1,79 sn) | 2 |
| b) Kestirici notanın sönen ikinci yarısında bir oktav aşağı atlıyor (alt harmonik; güven 0,8 → 0,4–0,6) | **kestirici** | ikinci yarı | Kızılcık Soprano 130,81 | 1 |
| c) Koristin bıraktığı nota kuyruğunda kestirici düşük güvenle (0,2–0,6) oktav OLMAYAN uzak perde veriyor (−1 440…−1 880, −2 060, −870 c); bu kareler pencerede çoğunluk oluyor | **kestirici** (sesli eşiği 0,2) | kuyruk | Kızılcık Alto 61,69; Kızılcık Soprano 59,48; Kızılcıklar Bass 117,47 (birim, hakemin BELIRSIZ dediği iki notayla birlikte) | 3 |
| d) Yüksek güvenle (0,8–0,9) hedeften +800 c: oktav değil, başka perde (kayıtta ikinci ses ya da gerçekten farklı söyleyiş; hakemsiz kayıt) | ne kestirici ne OktavKarari | tamamı | J'entends soprano-tenor 112,44–112,91 (4 nota, tek birim) | 4 |

Parti parti: Soprano a 2, b 1, c 1; Alto c 1; **Bas** c 1 (ayrı); S/T\* d 4. Tenor yok.
Sonuç: "oktav" sınıfının yalnız 2/10'u OktavKarari'nın kendi hatası, 1/10'u gerçek kestirici oktav atlaması; 3/10 düşük güvenli
kuyruk karesi, 4/10 oktavla ilgisiz (d; bu işte HEDEFLENMEZ, düzeltilirse gerçek sapma gizlenir). İnsanlaştırılmış sentetik
külliyatın alt sınıf tablosu aşağıdaki ilk koşuda (taban dökümü, aynı koşu) çıkar ve sonuç belgesine yazılır.

Not: teşhis dökümünde dış yarı kayıtlarının (Bisiklet Bass: 0 nota; J'entends: d sınıfı 4 nota) oktav notaları da görüldü; sayıları
teşhis belgesinde zaten yayımlıydı. Aday tasarımı yalnız eğitim eserindeki (Kızılcık) a, b, c alt sınıflarına dayanır.

## 2. Adaylar (en çok 3; hepsi `OktavAyar` bayrağı arkasında, VARSAYILAN KAPALI; hedef perdeye bakmaz, Y-1)

- **O1 — kör adımı sıkılaştırma (`k<n>`):** kör oktav adımı kareleri yalnız ölçümlerin KENDİSİ iki oktava bölünmüşse
  (ortancadan bir/iki oktav ötede ≥ n kare) taşır; bölünme yoksa Basic Pitch'e sorulmaz. Ürün bugün n = 0 (her notada sorar).
  Izgara: n ∈ {2, 3}. Hedef: alt sınıf a.
- **O2 — nota içi güven ağırlıklı çoğunluk (`c<R>` / `c<R>g<G>`):** notanın yazılı ZAMAN aralığındaki sesli, güvenilir
  karelerin SwiftF0 güveniyle ağırlıklı ortancası çoğunluk merkezidir; ondan ≥ 600 c uzak kareler azınlıktır. Azınlığın toplam
  güveni ≤ R × çoğunluğun toplam güveni ise (ve G verilmişse azınlığın ortalama güveni ≤ G) azınlık karelerinin perdesi silinir
  ("ses yok"; gri değil). Oktav adımından önce. Izgara: R ∈ {0,5; 1,0} × G ∈ {yok; 0,7}. Hedef: alt sınıf b ve c. Notanın
  tamamı başka oktavdaysa tek küme vardır, hiçbir kare silinmez (R-2).
- **O3 — kanıt çelişkisinde gri (`g2`):** ölçümler bölünmemişken (< 2 kare öbür oktavda) Basic Pitch öbür oktavı ≥ 0,3 ve
  2 kat güçlü görüyorsa kareler taşınmaz, nota değerlendirilemedi olur; bölünmüşse bugünkü gibi taşınır. Hedef: alt sınıf a,
  O1'in gerçek oktav hatası kaçırdığı durumda yeşil yerine gri.
- **Başvuru satırı (aday değil):** `korkapali` (kör adım kapalı, K-069 öncesi).
- **Birleşim (F; tutan adayların birleşimi, ayrı satır):** `k2+c50`, `k2+c100`, `k2+c50g70`, `k2+c100g70`, `g2+c100`.

## 3. YASAKLI farkı

- **Y-3** (oktav adayını hedefli kanıtla doğrulama; yakalama %98,3 → %95,7): adayların hiçbiri hedefli kanıt kullanmaz, yazılı perdeye bakmaz.
- **Y-30** (bağlamdan ≥ 300 c uzak, ≥ 5 dB yüksek kısa sıçrama bölütünü dışlamak; gerçek oktav hatasını gizledi): O2 bağlamı
  (komşu notaları) kullanmaz, notanın kendi içindeki çoğunluğa bakar; silinen küme yüksek düzeyli değil DÜŞÜK güvenli azınlıktır;
  bütün nota oktav kaymışsa (Y-30'da gizlenen durum) tek küme vardır ve dokunulmaz.
- **Y-37 k** (komşu ölçülen perdelere göre ±1 200/±1 902 c katlama; gerçek oktav hatalarını da katladı): hiçbir aday kare
  katlamaz; O1/O3 bugünkü taşımayı azaltır, O2 siler.
- **Y-40** (bas aralığında YIN–SwiftF0 ayrışmasında gri; gri 60 kat arttı): O3 ikinci kestirici ayrışmasına değil, kör adımın
  BUGÜN taşıdığı notaların bölünmemiş olanlarına gri verir; gri artışının üst sınırı bugün taşınan nota sayısıdır. Ölçülür.
- **Y-51 / Y-52 / Y-53** (bas temel doğrulaması, uzun pencere, kör adımın ±19/±1 yarım sese genişletilmesi): adaylar kör
  adımı genişletmez, daraltır; bas'a özel kural yok.
- **Y-38, Y-42, Y-48** (kestirici oylaması, spektral yeniden kestirim): yeni kestirici ya da oy yok.
- **Y-71, Y-81** (oktav sapmasında/tutarsızlığında gri; gerçek oktav hatası gri oldu): O3 aynı riski taşır (gerçek oktav hatası,
  ölçüm tek oktavda, Basic Pitch öbür oktavda → gri). Ön-kayıtlı ölçüt: oktav yakalama düşerse O3 elenir.
- **K-069** (kör adım kare eşiği 0): O1 aynı parametreyi değiştirir. Fark: K-069 #65 ölçümü eski YIN zincirindeydi
  (GercekPuanTest varsayılanı); ürünün Söyle sonrası zinciri SwiftF0 ve burada o zincir, insan doğrusu verisiyle ölçülür.

## 4. Veri, bölme, ölçüm

- **Sentetik:** `testdata-ozel/insan-dogrusu-v1` (bölme `insan-dogrusu-v1-bolme.json`). Seçim yalnız `egitim` (110 kayıt);
  `disarida` (54 kayıt) seçilen yöntemler için BİR kez; `test`'e dokunulmaz. Nota zamanı `KulliyatVeri.planliKesin`
  (i. etiket = i. nota; 40 sn'den sonraki notalar sayılmaz). Doğru eş `temiz` (haksız kırmızı, gri), hatalı eş `hatali`
  (yakalama: etiketin `hata` alanı; `oktav:*`, `yarim:*` ayrı satır, ayrıca yarım + tam + oktav + yanlış nota toplamı).
- **Gerçek:** `testdata-ozel/ses` tek partili 5 kayıt, eser bazında: eğitim = Kızılcık (Alto, Soprano, Kızılcıklar Bass);
  dış = Bisiklet Bass_yeni + J'entends soprano-tenor. Doğru nüfus = hakem `UYUYOR` ya da etiketsiz (teşhisle aynı).
  Yakalama: GercekPuanTest'in WSOLA kaydırması, tabanda yeşil ve hakemce doğru ≥ 0,25 sn notalardan tohumlu en çok 40'ına
  oktav (midi ≥ 60: −1 200, değilse +1 200) ve ±100 c; 8'li gruplar, bütün zincir yeniden koşar.
- **Zincir:** ürünle aynı (X2Ayar.URUN, varsayılan `ScoringSettings`); ölçüm ve Basic Pitch kayıt başına bir kez, varyantlar
  aynı ölçümün üstünde. Test `K082OktavTest`, tablolar `scripts/k082_oktav.py`. Dökümler scratchpad'de (commit edilmez).
- **Tanımlar:** haksız kırmızı = değerlendirilen doğru notada doğruluk < 0,5 (payda değerlendirilen doğru nota);
  değerlendirilemeyen (gri) = değerlendirilmeyen / bütün doğru nota; oktav sınıfı = haksız kırmızı ve |merkez| ≥ 600 c;
  yakalama = değerlendirilen hatalı notada doğruluk < 0,5; hatalı notada gri ayrıca.

## 5. Seçim kuralı (eğitim yarısı + gerçek eğitim; sırayla)

1. **R-2:** oktav yakalama ve yarım ses yakalama (yakalanan nota SAYISI ve oranı) sentetik eğitimde VE gerçek eğitimde
   tabandan düşmez. Düşüren varyant elenir.
2. **R-3:** doğru notada gri hiçbir partide (Bas ayrı) tabandan 0,2 puandan çok artmaz ve hatalı notada gri artmaz.
3. Haksız kırmızı hiçbir partide tabandan artmaz (sentetik ve gerçek ayrı ayrı).
4. Kalanlar arasında: gerçek eğitimde oktav sınıfı haksız kırmızı en az olan; eşitlikte sentetik eğitimde toplam haksız kırmızı
   en az olan; eşitlikte daha az bileşenli ve daha sıkı olan (O1'de büyük n, O2'de küçük R ve G'li).
5. Her aileden (O1, O2, O3) en çok bir ayar ve tutan ailelerin bir birleşimi dış yarıya gider.

## 6. Dış yarı ölçütü (yöntem başına bir kez; sentetik `disarida` + gerçek dış)

Tutar = hepsi birden: (i) haksız kırmızı hiçbir partide artmaz (Bas ayrı), (ii) oktav ve yarım ses yakalama düşmez,
(iii) gri hiçbir satırda 0,2 puandan çok artmaz, (iv) oktav sınıfı haksız kırmızı sentetik dışta ya da gerçek dışta azalır,
öbüründe artmaz. Gerçek ile sentetik çelişirse gerçek kazanır.

**Bilinen güç sınırı (önceden):** gerçek dış yarıda oktav sınıfı yalnız d alt sınıfıdır (4 nota; hedeflenmiyor), a–c örnekleri
yalnız eğitim eserindedir. Dışta (iv) sağlanmazsa ama (i)–(iii) sağlanırsa sonuç "zararsız, kazanç yalnız örneklem içinde
(gerçek eğitim) gösterildi" diye yazılır; yöntem TUTTU sayılmaz, bayrak kapalı kalır, daha çok gerçek kayıt istenir.

**DoD satırları (raporda):** haksız kırmızı her partide ≤ %5 (Bas ayrı); oktav ve yarım ses yakalama ayrı satır, gerilemez;
gri her satırda, ≤ %10. A2 ≥ %99'un resmi ölçümü (GercekPuanTest, kuyruk) bu işte koşulmaz: bayrak kapalıyken ürün ve A2 bit
bit aynıdır; varsayılan yapılmadan önce GercekPuanTest bayrak açık koşulmalıdır (ürüne alma şartı).

## 7. Başarısızlık

Tutmayan her aday `YASAKLI-YONTEMLER.md`'ye Y-200…Y-209 aralığından numarayla yazılır; kod kapalı bayrakta kalır.
