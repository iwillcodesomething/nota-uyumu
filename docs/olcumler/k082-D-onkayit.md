# K-082 yöntem D ön-kaydı: canlı göstergede algısal perde + histerezis (07.12.2026)

Görev: `docs/gorevler/GOREV-INSAN-DOGRUSU.md` §6 D, §7. Teşhis: `docs/olcumler/insan-dogrusu-teshis.md` (canlı gösterge
gerçek 5 kayıtta 116,6 yanıp sönme/dk; %88'i < 100 ms; oktav %44, geçiş %37). Bu belge ölçümden ÖNCE yazıldı ve commit
edildi; ölçüm sonuçları sonradan aşağıya "Sonuç" bölümü olarak eklenir, bu bölümler değiştirilmez.

## 1. Yöntem (bayrak `ScoringSettings.canliAlgisal`, varsayılan `null` = kapalı, bit bit eski davranış)

Canlı derecenin girdisi değişmez: `HedefliAkis.karar` çıktısı (kare perdesi), `TuningTracker` ofseti, o anki hedefler.
Yeni durumlu sınıf `CanliGosterge` (core, commonMain; Android `SessionView.add` ve web `WebCore.ornekEkleG` aynı sınıfı
çağırır) her karede dereceyi şöyle verir:

1. **Bölüt:** o anki hedef kümesi (yazılı nota/akor) değişince bölüt sıfırlanır (önceki notanın kareleri taşınmaz).
2. **Sabitlenme noktası (uyarlamalı):** bölütte son 4 sesli karenin (≈ 90 ms) perde yayılımı (max − min, oktav katlanmış)
   ≤ X cent olduğu ilk an. Üst sınır min(250 ms, notanın %40'ı); aşılırsa o andan itibaren sabitlenmiş sayılır
   ("kayarak söylendi"). Sabitlenme öncesi kareler algısal pencereye girmez; bu sürede kırmızı yok (MISS → NEAR).
3. **Oktav kararı (kararlı, hedeften bağımsız):** sabitlenmeden beri son 500 ms'deki sesli karelerin ortancası R; her kare
   R'ye en yakın oktavına katlanır (m − 12·round((m − R)/12)). Yalnız azınlıkta kalan oktav sıçraması katlanır; notanın
   çoğunda süren oktav hatası R'yi taşır, katlanmaz (R-2).
4. **Algısal perde P:** sabitlenmeden beri son W ms'deki katlanmış sesli karelerin ortancası. Derece
   `Scorer.canliDerece(P, hedefler, ayar, ofset)` (eşikler aynen: ±25 c tolerans, hataCent 57,1 c; değişmez).
5. **Histerezis:** P'nin derecesi MISS olduğu kesintisiz süre ≥ H ms olunca kırmızı gösterilir; o zamana kadar NEAR.
   P eşik altına inince sayaç sıfırlanır. Sessiz/ölçümsüz kare eski davranıştaki gibi SILENT (gri) ve sayacı sıfırlamaz.

Y-1'den farkı: hedefte ses yoksa ölçmemek yok; P yalnız ölçülen karelerden kestirilir, hedef yalnız bölüt sınırı (yazılı
zaman) ve karşılaştırma için. Y-3'ten farkı: oktav adayı hedefli kanıtla (HedefliPerde) doğrulanmıyor; kendi karelerinin
çoğunluğuyla. Y-30 / Y-37 k'den farkı: onlar Söyle sonucu PUANINDA nota perdesinden bölüt dışlıyor/komşuya göre katlıyordu
ve gerçek oktav hatalarını gizledi; burada yalnız canlı RENK değişir, katlama yalnız 500 ms çoğunluğuna göre (notanın
çoğunda süren oktav hatası korunur), kesin sonuç Söyle sonrası analizden (değişmez). Gerçek oktav hatasının canlıda
gösterilmesi ayrı satırda ölçülür (aşağıda); gizlerse yöntem tutmamış sayılır. Y-52'den farkı: bas aralığında ölçüm
penceresi değil, gösterge katmanında ortanca.

## 2. Aday parametreler (12 + yedek 12)

| Parametre | Adaylar |
|---|---|
| W (algısal pencere) | 150, 200, 250 ms |
| X (sabitlenme yayılımı, 4 kare) | 50, 80 c |
| Oktav kararı | açık (O1), kapalı (O0: katlama yok, yalnız ortanca; ablasyon) |
| H (histerezis) | 200 ms (yöntem tanımı). Yedek: hiçbir aday eğitimde ölçüt (1)'i tutmazsa aynı 12 aday H = 250 ms ile |

Sabit: sabitlenme penceresi 4 kare, üst sınır min(250 ms, %40), oktav referansı 500 ms, MISS bekleme gösterimi NEAR.

## 3. Ölçüm ve veri bölmesi

Ölçüm aracı: `CanliAlgisalOlcumTest` (jvmTest, yalnız `CANLI_D=...` ile koşar; canlı taklit `InsanDogrusuTeshisTest.canli`
ile aynı: YIN 1024/512, 22 050 Hz, güven 0,75, ortanca 5, HedefliAkis, TuningTracker, gecikme 0) aynı kareleri taban ve
her adayla derecelendirip döker; `scripts/k082_d_olc.py` sayar. Yanıp sönme tanımı teşhisle aynı (`canli_bolumler`:
ardışık MISS kareleri, > 60 ms boşluk ya da başka renk keser; dakika = ilk notanın başı → son notanın sonu).

- **Sentetik (insanlaştırılmış) `testdata-ozel/insan-dogrusu-v1`** (`docs/olcumler/insan-dogrusu-v1-bolme.json`, eser
  bazında sha1): seçim yalnız **eğitim** (110 kayıt / 55 eser); **dışarıda tutulan** (54 / 27) seçilen aday + taban için
  bir kez; **test (36 / 18) koşulmaz**. Doğru söyleyiş = `temiz` eşin bütün notaları (etiketteki `hata` yalnız hatalı eşte
  uygulanmış). Gerçek hata = `hatali` eşte hatalı notalar.
- **Gerçek 5 kayıt** (`testdata-ozel/ses`, teşhisteki tek partili 5 kayıt, hakem etiketleri), ayrı satır, eser bazında
  bölme: **eğitim** = `k_z_lc_klar_oldu_mu_1` (Kızılcık Alto, Kızılcık Soprano, Kızılcıklar Bass); **dışarıda tutulan** =
  `Bisiklet_SSATB` (Bisiklet Bass_yeni) + `jentends_le_moulin` (J'entends soprano-tenor; hakemsiz, bütün notaları doğru
  sayılır, teşhisle aynı). Doğru nota = hakem `UYUYOR` ya da etiketsiz; gerçek hata = `KAYIT_SAPMASI` (ayrı satır).
- Gerçek ile sentetik çelişirse gerçek kazanır.

## 4. Ölçütler ve seçim

Satır başına (sentetik eğitim / sentetik dış / gerçek eğitim / gerçek dış ayrı):
- **Yanıp sönme/dk** (doğru söyleyiş; ayrıca ≥ 200 ms sürenler/dk). DoD ≤ 1/dk.
- **Gri oranı:** doğru notaların karelerinde SILENT payı (teşhisteki "gri/sessiz kare payı"). Tabana göre artarsa
  (> +0,1 puan) aday elenir; gri artarak gelen iyileşme sayılmaz.
- **Gerçek hata gösterme** (sentetik hatalı eş; türler ayrı: yarım ses, tam ses, oktav, yanlış nota, pes/tiz 100/200 c;
  pes/tiz 50 c ayrı satır, eşik 57 c altında olduğu için gösterilmesi beklenmez): hata notasının söylendiği ve yazılı
  olduğu aralıkta (kesişim) en az bir kırmızı kare var mı (gösterme oranı); gecikme = ilk kırmızı kare − kesişimin başı
  (ortanca, p90). Gösterme oranı ayrıca kesişimi ≥ 400 ms olan hata notalarında. Makul hedef: gecikme ortancası ≤ ~400 ms.
  Gerçek kayıtta `KAYIT_SAPMASI` notaları için aynı ölçü (az sayıda; bilgi).

**Seçim (yalnız eğitimde):** (1) sentetik eğitim VE gerçek eğitim yanıp sönme ≤ 1/dk; (2) gri tabandan > 0,1 puan
artmaz; (3) sentetik eğitimde kesişimi ≥ 400 ms olan hata notalarında (yarım+tam+oktav+yanlış+pes/tiz ≥ 100 c) gösterme
oranı ≥ %90 ve oktav hatası gösterme oranı ≥ %90. Bunları tutanlar arasında sentetik eğitim gecikme ortancası en küçük
olan; eşitlikte (±10 ms) gerçek eğitim yanıp sönmesi küçük olan; o da eşitse küçük W. (1) hiçbir adayda tutmazsa yedek
H = 250 ızgarası aynı kuralla; o da tutmazsa max(sentetik, gerçek) eğitim yanıp sönmesi en küçük aday seçilir ve DoD
"tutmadı" diye raporlanır.

**Karar (dışarıda tutulan, bir kez):** seçilen aday sentetik dış ve gerçek dışta ≤ 1/dk ise ve (2), (3) dışta da tutarsa
"tuttu"; değilse YASAKLI'ya (Y-150… aralığı) yazılır, bayrak kapalı kalır. Her iki durumda bayrak varsayılan kapalı; ürüne
alma ayrı karar (§8: ölçüm + tam gerileme).

**Gerileme:** bayrak kapalıyken bit bit eski davranış (birim testi); mevcut core testleri (`:core:jvmTest`) yeşil; A2 ve
Söyle sonucu bu değişiklikten etkilenmez (yalnız canlı renk), yine de A2 ≥ %99 iddiası mevcut testlerle denetlenir.

## 5. Sınırlar (önceden)

- Canlı taklitte cihaz gecikmesi 0; gerçek Söyle'de eser zamanı eşlikten gelir, gerçek kayıtlarda KayitAnalizi hizası
  kullanılır (teşhisle aynı varsayım; zamanlama payı iyimser).
- H = 200 ms, ~200 ms'den kısa hata notalarının canlıda kırmızı gösterilmemesi demektir (yöntem tanımı gereği). Bu notalar
  Söyle sonucunda (değişmeyen) değerlendirilir; gösterme oranı süre dilimine göre ayrıca verilir.

## EK 1 (07.12.2026, Ekrem öncelik notu; ölçümden ÖNCE, hiçbir aday henüz koşulmadı)

Ekrem: "canlıda sonuç zincirinin gerçek zamanlı karşılığı (SwiftF0 16 ms + X2 kapısı + kör oktav); canlı renk ile kesin
sonuç arasındaki çelişki oranı raporlanır; S25+'ta gecikme ve CPU ölçülür." D artık ana oturumda. §1–§5 değişmez; aşağıdakiler
eklenir. Aday kümesi = **girdi zinciri × gösterge adayı** (§2'nin 12 + yedek 12 adayı ve "anlık" = taban gösterge).

### E1.1 Girdi zincirleri (gösterge katmanının altındaki kare perdesi)

| Ad | Kare perdesi | Akış gecikmesi |
|---|---|---|
| YIN (taban) | Bugünkü canlı: YIN 1024/512, güven 0,75, ortanca 5 → `HedefliAkis` | ≈ 23 ms (yarım pencere) |
| SW | Sonuç zincirinin ölçüm adımı, kapısız: `HedefliOlcer(kaynak = SWIFTF0)` (kör girdi SwiftF0, sesli eşik X2Ayar 0,2; aynı `HedefliAkis` kuralı, aynı 23 ms ızgara) | SwiftF0 akışı 176 ms (`SwiftF0.GECIKME_MS`) |
| SWK | SW + X2 kapısının **nedensel** karşılığı: mn04 lojistik pencere puanı (1 sn pencere, 0,25 sn adım, eşik X2Ayar 2,237); kare t için yalnız bitişi ≤ t + 0,176 sn olan en son pencere (DIZI kuralı dizi sonunu beklediği için canlıda kullanılamaz; bu, PENCERE kuralının nedensel hâli). Yabancı kare gri. | 176 ms (kapı ek gecikme getirmez; eski pencere kullanılır) |

Kör oktav (K-069): ürün adımı her notada Basic Pitch'e sorar ve notanın tamamını ister; canlıda karşılığı göstergenin
hedeften bağımsız oktav kararıdır (§1.3, O1; son 500 ms çoğunluğu). O0 ablasyon olarak kalır.

### E1.2 Ek ölçüler (her satırda; eğitim/dış/gerçek ayrı, Bas ayrı)

- **Toplam gösterme gecikmesi** = girdi akış gecikmesi + (ilk kırmızı kare − hata kesişiminin başı). §4'teki gecikme buna
  çevrilir. Makul hedef: ortanca ≤ 600 ms.
- **Çelişki oranı** (Söyle sonucu = ürün zinciri: `SoyleSonrasiOlcum.olc` X2Ayar.URUN + `oktavla` Basic Pitch kör oktav +
  `Scorer.evaluate` varsayılan; kırmızı = değerlendirildi ve doğruluk < 0,5; teşhisle aynı): değerlendirilen notalarda
  (a) canlıda kırmızı (notanın yazılı aralığında ≥ 1 MISS kare) ama sonuçta kırmızı değil; (b) sonuçta kırmızı ama canlıda
  hiç kırmızı yok. Doğru söyleyişte ve hatalı eşte ayrı; çelişki = (a + b) / değerlendirilen.
- **CPU:** JVM'de kayıt saniyesi başına işlem süresi (girdi zinciri başına; bilgi). S25+ gecikme ve CPU ölçümü Ekrem'in
  cihaz adımıdır (CIHAZ-KONTROL'e yazılır); JVM sayısı telefon iddiası değildir.

### E1.3 Seçim (yalnız eğitimde; §4'ün yerine)

(1)–(3) §4'teki gibi (yanıp sönme ≤ 1/dk sentetik ve gerçek eğitimde; gri tabandan > 0,1 puan artmaz; ≥ 400 ms hata
notalarında gösterme ≥ %90, oktav ≥ %90) + (4) toplam gösterme gecikmesi ortancası ≤ 600 ms (sentetik eğitim). Tutanlar
arasında doğru söyleyişte çelişki (a) oranı en küçük olan (sentetik + gerçek eğitim toplamı); eşitlikte (±1 puan) toplam
gecikme küçük olan; o da eşitse küçük W. Yedek H = 250 ve "tutmadı" kuralı §4'teki gibi. Karar dışarıda tutulan yarıda bir
kez (seçilen girdi × aday + taban).

### E1.4 Gerçek veri

`testdata-ozel/ses`'te 10 kayıt var; yalnız 5'i tek partili (KayitAnalizi TEK_PARTI) ve hakemle eşlenebilir. Öbür 5'i çok
sesli: söylenen parti ve doğru nota bilinmediği için yanıp sönme sayılamaz. **Varsayım:** gerçek satır 5 kayıt (eğitim
3 / dış 2, §3); çok sesli 5 kayıt "değerlendirilemedi" diye ayrı yazılır.

## EK 2 (07.12.2026; EK 1 eğitim ölçümünden SONRA, EK 2 adayları ölçülmeden ÖNCE)

### E2.1 EK 1 eğitim sonucu (yalnız eğitim; dışarıda tutulan yarı koşulmadı)

§2'nin 24 adayı × 3 girdi: hiçbiri seçim ölçütü (1)'i (≤ 1/dk) tutmadı. En iyi satırlar (yanıp sönme/dk, sentetik / gerçek
eğitim): taban YIN 80,2 / 151; SW/W150-X50-O1-H200 5,2 / 3,7; SWK/W150-X50-O0-H250 2,8 / 1,5. Gösterme (≥ 400 ms hata
notası) tabanda %87–92, adaylarda YIN %76–78, SW %85, SWK %77–81 (ölçüt 3'ün %90'ı da tutmadı). Canlı–sonuç çelişkisi (a)
%56–65 → %1–5.

### E2.2 Ölçüm düzeltmesi (eğitim yarısında bulundu; yöntem değil, ölçüm aracı)

Sentetik kayıtlarda yazılı zaman çizelgesi `KulliyatVeri.planli` ile `tempo_haritasi`'ndan (her 50 noktada bir örnek)
kuruluyordu; fermata ve cümle sonlarında notayı 0,1–0,4 sn kaydırıyor (eğitim 110 kaydın 76'sında en az bir nota > 50 ms).
Şarkıcı etiketteki kesin plana (`plan_bas`, `plan_son`) göre söylediği için bu kayma doğru söyleyişte yapay "önceki nota
perdesi / > 100 c sapma" yanıp sönmesi üretiyordu (kalan yanıp sönmelerin en büyük sınıfı). Düzeltme:
`KulliyatVeri.planliKesin` (hedef partinin söylenen notaları kesin plan zamanlarıyla). Sentetik eğitim taban dahil yeniden
ölçülür; E2.1 sayıları "düzeltme öncesi" diye kalır. Gerçek kayıtlar etkilenmez.

### E2.3 Yeni adaylar (eğitimdeki kalan nedenlere göre; X50, O1 sabit)

Kalan nedenler (SW/W150-X50-O1-H200, eğitim): komşu nota perdesi (geç/erken giriş), kestiricinin nota boyu süren oktav
hatası, nota kenarı. İki ek kural, ikisi de hedeften bağımsız kestirilen P'ye uygulanır (Y-1), eşikler aynen:

- **G (geçiş payı, 150 / 300 ms):** notanın ilk G ms'sinde P önceki yazılı notanın kırmızı eşiği içindeyse (geç giriş), son
  G ms'sinde sonraki yazılı notanınki içindeyse (erken giriş) kırmızı yok (sarı). GOREV §3 "müzikal zaman penceresi"nin
  canlı karşılığı; komşu nota karesi bu notaya taşınmaz. Y-30/Y-37'den farkı: puan değil yalnız canlı renk; nota içinde G
  ms'den uzun süren yanlış perde yine kırmızı (eksik nota hatası G kadar geç gösterilir).
- **K (oktav histerezisi, 500 ms):** sapma tam oktav katıysa (oktav katlanınca eşik içinde) kırmızı 500 ms sürerse. Gerçek
  oktav hatası yine gösterilir (daha geç); oktav affı AÇILMAZ.

Izgara: W ∈ {150, 200} × H ∈ {200, 250} × G ∈ {0, 150, 300} × K ∈ {0, 500} (G0-K0 hariç; 20 aday) × 3 girdi, §2'nin 24
adayıyla birlikte. Seçim kuralı E1.3 aynen (yanıp sönme ≤ 1/dk sentetik ve gerçek eğitim; gri artmaz; ≥ 400 ms hata
notasında gösterme ≥ %90 ve oktav ≥ %90; toplam gecikme ortancası ≤ 600 ms; sonra en küçük çelişki (a)). Hiçbiri tutmazsa
E1.3'teki "tutmadı" kuralı: max(sentetik, gerçek) eğitim yanıp sönmesi en küçük, (2) ve (3)'ü tutan aday (yoksa hepsi
içinde) seçilir, dışarıda tutulan yarıda bir kez ölçülür, DoD "tutmadı" diye raporlanır; ürüne alma kararı Ekrem'e
önce → sonra tablosuyla sunulur.

## EK 3 (07.12.2026; EK 2 eğitim ölçümünden SONRA, dışarıda tutulan yarı koşulmadan ÖNCE)

### E3.1 EK 2 eğitim sonucu (düzeltilmiş zaman çizelgesi; 44 aday × 3 girdi)

Hiçbir aday seçim ölçütü (1)'i (≤ 1/dk, sentetik ve gerçek eğitim) tutmadı → **DoD eğitimde "tutmadı"**. Taban (yanıp
sönme/dk sentetik / gerçek; ≥ 400 ms hata gösterme; oktav): YIN (bugünkü ürün) 79,3 / 151; %87,5; %94,9. SW 70,3 / 149;
%92,0; %99,0. En düşük yanıp sönme: SWK/W150-H250-G300-K500 1,59 / 1,34 (Bas 2,1 / 3,9) ama gösterme %63,7, oktav %52,
gri %16,0 (YIN taban %14,1). Geçiş payı (G) ve oktav histerezisi (K) yanıp sönmeyi ≈ 2,6 → 1,6'ya indiriyor, karşılığında
hata göstermeyi %85 → %64–70'e düşürüyor.

### E3.2 Dışarıda tutulan yarıda ölçülecekler (tek koşu, iki aday önceden sabit; dışta seçim yok)

1. **Kural adayı (E1.3 "tutmadı" kuralı; (2) ve (3)'ü tutan aday yok → hepsi içinde en küçük max):**
   `SWK/W150-H250-G300-K500`. DoD kararı bu satırla verilir (beklenti: tutmaz; YASAKLI'ya yazılır).
2. **Ürün adayı (eğitimde, şu ölçütle seçildi):** hata yakalama gerilemez şartının canlı karşılığı olarak ≥ 400 ms hata
   gösterme bugünkü ürünün (YIN/taban %87,5) en çok 3 puan altında, oktav gösterme ≥ %90, gri bugünkü üründen fazla değil;
   bunları tutan 14 aday içinde max(sentetik, gerçek) eğitim yanıp sönmesi en küçük olan: **`SW/W150-X50-O0-H250`**
   (eğitim: 2,61 / 2,17 /dk, Bas 3,6 / 4,9; gösterme %84,7; oktav %96,9; yarım ses %99; toplam gecikme ortancası 518 ms;
   çelişki (a) %2,0 / %0,7; gri %5,5 / %3,1). Bu aday DoD'yi tutmuyor (≤ 1/dk değil); dış yarıda ölçülme nedeni Ekrem'e
   önce → sonra tablosu sunmak (bugünkü ürün YIN/taban → ürün adayı). Varsayılan olması ayrı karar (§8) ve Ekrem'e sorulur.

Her iki aday için dış yarıda: yanıp sönme/dk (Bas ayrı), ≥ 200 ms/dk, gri, gösterme (tür tür), toplam gecikme, çelişki,
CPU. Test kümesi koşulmaz.
