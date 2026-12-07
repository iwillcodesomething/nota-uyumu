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
