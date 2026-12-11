# v6 hız: telefon yolunda porte bulma ve tempo süresi (K-101)

Tarih 11.12.2026, dal `k101-v6-hiz` (`k099-v6-telefon-tempo` üstüne). Amaç: K-099'un telefon yolunun
(`OmrTelefonAyari.ac()`: porte yedekleri P3 + Tesseract'sız tempo R3Y) homr modeli dışındaki süresini, **çıktıyı hiç
değiştirmeden** düşürmek. Çıktıyı değiştiren hızlandırma kapsam dışı (aşağıda yalnız öneri).

## Ölçüm yöntemi

- Döküm: `HizOlcumKulliyatTest` (HIZ_OLC=1). `OmrTelefonAyari.ac()` ile, **tek iş parçacığında**. Her sayfada doğrudan
  `preparePage` + `sayfaPorteleri` (PorteBulmaKulliyatTest ile aynı çağrı; süreli, porte ve sistem sayıları yazılır),
  sonra `OmrPipeline.oku` (boş yazı okuyucusuyla; nota özeti ve tempo işaretleri NotaOkumaKulliyatTest ile aynı tanım).
  homr okumaları NotaOkumaKulliyatTest'in önbelleğinden (`onbellek/v43-homr`, yalnız okunur; bütün koşularda önbellekte
  eksik 0), yani süre yalnız bizim kodumuz.
- Süre: **iş parçacığının CPU saati** (`ThreadMXBean`); duvar saati de yazılır. Ölçüm sırasında makinede başka bir
  ajanın 3 iş parçacıklı ölçümü koşuyordu; CPU saati bundan az etkilenir. Kontrol: makine boşken eski kod bir kez daha
  koşuldu (aşağıda), sonuç aynı.
- Aşamalar: **hazırlama** (`preparePage`: 1920 px'e boyutlama, ışık dengeleme, eğiklik), **porte** (`sayfaPorteleri`:
  bugünkü yol + P1–P3 yedekleri + sistem gruplama), **tempo** (`OmrPipeline` içindeki tempo işaretleri aşaması; yeni
  isteğe bağlı `OmrPipeline.asamaOlayi` ile). Sayfa başına = aşama toplamı / küme sayfa sayısı.
- Kümeler: dev **eğitim** yarısı (36 parça, 44 sayfa), **eğitim-bozulmuş** (72 kopya, 88 sayfa); **dış-yeni** (72 parça,
  94 sayfa) yalnız son doğrulama için birer kez. Eğitim ve eğitim-bozulmuşta önce ve sonra **3'er tekrar** (ayrı JVM),
  ortanca. Makine: bulut, 4 çekirdek, JDK 21.
- Profil: JFR örneklemesi (`-XX:StartFlightRecording`), örnekler aşama/adıma göre sınıflanır (depo dışı betik).
  Profil koşusunda döküm porteyi iki kez bulduğu için porte payı abartılıdır; asıl süreler yukarıdaki dökümden.
- Karşılaştırma: `scripts/hiz_karsilastir.py` (`ayni`: süre dışındaki bütün alanlar; `sure`: ortancalar; `resmi`:
  K-098'in resmi NotaOkumaKulliyatTest dökümüyle nota özeti ve tempo).

## Profil (önce; eğitim-bozulmuş, JFR örnek payı, yalnız hazırlama + porte + tempo)

| Adım | Pay |
|---|---|
| porte: eğimli şerit taraması (P2/P3; 9 eğim × 24 şerit × her piksel, piksel başına yuvarlama) | %59,8 |
| hazırlama: yerel en büyük (boxMax, ±8 piksel, piksel başına 34 okuma) | %12,4 |
| hazırlama: 1920 px'e boyutlama (büyütmede piksel başına `sample` çağrısı) | %9,3 |
| porte: koyulaştırma (P1; her üs iki kez hesaplanıyordu) | %4,0 |
| tempo: "=" ve rakam şablonları / sözcük şablonları | %2,8 / %2,6 |
| hazırlama: ışık dengeleme kalanı / kutu ortalaması / eğiklik | %2,8 / %2,3 / %1,4 |
| porte: düz şerit taraması, sistem gruplama, izleme | %1,4 |

Aşama payları (CPU, sayfa başına ortancalardan; eğitim ve eğitim-bozulmuş): hazırlama ≈ %27, porte ≈ %62, tempo ≈ %11.

## Yapılan değişiklikler (hepsi davranışı korur)

1. **Şerit taraması koyu piksel dizini üstünde** (`StaffFinder.stavesInStrip`): görüntü başına bir kez koyu (< 215)
   piksellerin sütun dizini; her eğimde yalnız koyu pikseller sayılır. Sütunun kayması a = eğim·(x − xc) yarım
   tamsayının hemen yakınında değilse ya da tam yarım tamsayıysa `round(y + a) = y + round(a)` (|y| < 2^20'de
   yuvarlama hatası < 2^-32); öbür sütunlar eski yoldan satır satır (kanıt kod açıklamasında).
2. Sayfanın dizini bugünkü yol ile eğimli koyulaştırmasız deneme arasında, koyulaştırılmış sayfa ve dizini aynı üsün iki
   denemesi arasında, kâğıt düzeyi (histogram) iki üs arasında paylaşılır.
3. **boxMax** kayan en büyük (van Herk / Gil-Werman); pencere dışı 0 (değerler ≥ 0, sonuç aynı).
4. **Boyutlama**: büyütmede sütun konumları/ağırlıkları bir kez, aritmetik `sample` ile aynı sırada; küçültmede sütun
   aralıkları bir kez.
5. Işık dengeleme: `min(255, g·255/b)` ve kazanç ifadesi tablodan (aynı ifade, değer başına bir kez); kutu ortalaması ham
   dizilerle. Eğiklik kestirimi noktaları kutulanmadan. Şerit aralıkları listesiz.
6. Tempo tanıyıcı: şablon kopyaları konum başına aranmaz; şablon toplamları bir kez (aynı toplama sırası); harita dışı
   pikseller atlanır (0 eklemek toplamı değiştirmez).
7. `OmrPipeline.asamaOlayi`: isteğe bağlı aşama olayı (null iken etkisiz); telefonda süre ölçmek için de kullanılabilir.

## Sonuç: süre (sayfa başına, CPU, 3 tekrar ortancası; dış-yeni tek koşu)

| Küme | Hazırlama | Porte (P3) | Hazırlama + porte | Tempo (R3Y) | Tekrarlar (hazırlama + porte, toplam sn) |
|---|---|---|---|---|---|
| Eğitim, önce | 221 ms | 528 ms | 746 ms | 86 ms | 32,8 / 33,0 / 32,8 |
| Eğitim, sonra | **97 ms** | **52 ms** | **149 ms** | **48 ms** | 6,6 / 6,6 / 6,2 |
| Eğitim-bozulmuş, önce | 227 ms | 513 ms | 740 ms | 100 ms | 65,2 / 65,1 / 65,1 |
| Eğitim-bozulmuş, sonra | **95 ms** | **49 ms** | **143 ms** | **46 ms** | 12,4 / 12,9 / 12,6 |
| Dış-yeni, önce | 216 ms | 512 ms | 728 ms | 90 ms | 68,4 |
| Dış-yeni, sonra | **87 ms** | **44 ms** | **131 ms** | **46 ms** | 12,3 |

- Porte bulma (P3) ≈ **10 kat**, hazırlama ≈ 2,3–2,5 kat, hazırlama + porte ≈ **5 kat**, tempo ≈ 1,8–2,2 kat hızlandı.
  Duvar saati aynı tabloyu verir (ör. eğitim-bozulmuş porte 518 → 49 ms, tempo 101 → 47 ms).
- Kontrol (makine boşken eski kod, birer koşu): eğitim hazırlama + porte 733 ms, eğitim-bozulmuş 744 ms (önceki
  ortancalarla aynı).
- En yavaş parça (eğitim-bozulmuş, hazırlama + porte, sayfa başına): önce 1073 ms (bach-bwv1.6 telefon), sonra 334 ms.
- Sonra profili (eğitim-bozulmuş): boyutlama %17,8, boxMax %13,9, kutu ortalaması %12,1, koyu piksel dizini %11,8,
  eğimli tarama %7,5, ışık dengeleme kalanı %7,4, eğiklik %5,6, tempo şablonları %10,3. Kalan iş çoğunlukla 1920 px
  sayfanın piksel başına birkaç geçişi.

## Birebir aynılık kanıtı

- Karşılaştırılan: her parçanın her sayfasındaki sistem boyları listesi ve porte sayısı, nota özeti (hatların
  ölçü:midi dizisi, SHA-1), tempo işaretleri (tür, ölçü, bpm, metin) ve hata.
- Eğitim: önce 3 + sonra 3 koşu (ve ara koşular) **36/36 parça aynı**. Eğitim-bozulmuş: önce 3 + sonra 3 (ve profil
  koşusu) **72/72 aynı**. Dış-yeni: önce 1 + sonra 1 **72/72 aynı**.
- Resmi dökümle: önceki koşular K-098'in NotaOkumaKulliyatTest dökümleriyle (`R3Y+P3-yok-egitim`, eğitim-bozulmuş ve
  dış-yeni `R3Y+P3-yok-hepsi`) nota özeti ve tempoda 0 farklı; sonra dış-yeni koşusu da 0 farklı.
- Birim: `StaffFinderHizDenklikTest` (boyutlama, ışık dengeleme, eğiklik; eski hâllerle rastgele ve kenar durumlu
  görüntülerde birebir), omr testleri (OmrLogicTest, PorteGeometriTest, TempoRakamTaniciTest, OmrTelefonAyariTest,
  TempoIsaretOkuyucuTest, FormOkumaTest vb., 28 sınıf / 84 test) ve bütün `:core:jvmTest` (180 sınıf / 711 test, 11
  atlanan) yeşil. Test beklentisi değişmedi. (JS testleri ve Android derlemesi koşulmadı; değişiklik yalnız jvmMain.)

## Açık kalanlar

- **Telefonda süre ölçülmedi.** ART'ta JIT davranışı farklı; algoritmik değişiklikler (koyu piksel dizini, kayan en
  büyük, tekrarın kalkması) taşınır, küçük döngü iyileştirmelerinin payı değişebilir. `OmrPipeline.asamaOlayi`
  uygulamada aşama sürelerini kaydetmek için kullanılabilir.
- Bellek: koyu piksel dizini görüntü başına 4 bayt × koyu piksel (eğitim-bozulmuş/dış-yenide ortalama ≈ %10–12 koyu,
  ≈ 2 MB; en kötü sayfa %31,6, ≈ 6,6 MB), sayfa porte bulma sırasında geçici. Telefonda bellek tepesi ölçülmedi.

## Önerilen (çıktıyı değiştirebilir; bu işin kapsamı dışında, ölçülmedi)

- Bugünkü yol sayfayı tutarlı bulduğunda (bütün sistemler aynı boy, şeritlerde porte sayısı aynı) yedekleri atlamak:
  temiz/taramalı sayfada porte süresi bugünkü yola iner; yedek daha çok porte bulsa da seçilmez.
- Eğim kümesini daraltmak (9 → 5) ya da γ = 2'yi γ = 3 başarısızsa denemek; ilk "daha çok ve makul" denemede durmak.
- Tempo: bulanık şablon kopyalarını (σ = 1,0 / 1,8) yalnız σ = 0 bir eşiğe yakınsa denemek.
- Hazırlama: 1920 px yerine daha küçük çalışma çözünürlüğünde porte arama (homr girdisini etkiler; ayrı ölçüm gerekir).

## K-102 birleşim denetimi (11.12.2026)

k100 (S2) ve k101 (hız) `k102-v6-birlesik` dalında birleşti. `NotaOkumaKulliyatTest` eğitim-bozulmuş kümede
(`KULLIYAT_KUME=egitim-bozuk`, `NOTA_YARI=hepsi`, `NOTA_PORTE=S2`, `NOTA_TEMPO=R3Y`) bir kez koşuldu ve K-100'ün aynı
ayarlı dökümüyle karşılaştırıldı: 72 parçanın 72'sinde nota özeti, tempo işaretleri, ölçüler, nota akışı ölçütleri
(`omr`) ve hata alanı birebir aynı (fark 0). Koşu süresi (homr önbellekli, aynı makine, tek koşu) 35,5 sn → 13,1 sn.
