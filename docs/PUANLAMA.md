# Puanlama sözleşmesi

> Görev 3 EK §1.4. Bu belge ürünün bir notayı nasıl değerlendirdiğini tanımlar. Testler ona bağlıdır: `GercekPuanTest` (gerçek kayıtlar), `CommonCoreTest`, `AudioCoreTest`. Kod: `core/.../Scoring.kt` (`ScoringSettings`, `Scorer.notaPuani`).

## Bir nota nasıl değerlendirilir (v2.5, Görev 4)

1. **Puanlama birimi.** Notalar tek tek değil, birim olarak puanlanır. Bir birim şunları bir arada tutar:
   - aralıksız ardışık aynı perdeli notalar (bağ ve legato zinciri; OMR bağı okuyamasa da, ölçü çizgisini aşanlar dâhil),
   - 150 ms'den kısa notalar (tek başına güvenilir ölçülemez; komşusuyla birleşir),
   - söz varsa aynı heceye düşen notalar (melizma).
   Birimdeki bütün notalar aynı sonucu (aynı rengi) alır. Kod: `Scorer.birimler`.
2. Birimin başındaki kısa atak payı (birimin %20'si, en çok 120 ms) ve sonundaki 40 ms değerlendirilmez.
3. **Merkez perde.** Kalan süredeki ölçümlerden baştaki ve sondaki geçişler (portamento: birimin ortancasından 50 centten uzak ölçümler) atılır. Aradaki aykırı ölçümler (ortancadan 100 centten uzak; ölçerin kısa oktav ya da harmonik sıçramaları) de atılır. Kalanların uçlardan %10 kırpılmış ortalaması birimin merkez perdesidir: vibrato ortalanır. Birim bu tek değerle puanlanır; kare kare isabet oranı kullanılmaz. Birimin tamamı bir oktav kaymışsa ortanca da oradadır, oktav hatası yine yakalanır (K-018).
4. Şarkıcının genel akort kayması (son ±6 saniyede) düşülür. Kayma yalnız tolerans içindeki ölçümlerden hesaplanır ve en çok ±45 cent olabilir (Karar #3).
5. Zamanlama (rubato) payı birimin uzunluğuyla orantılıdır: sürenin %25'i, en az 50 ms, en çok 150 ms. Bu payda önceki ya da sonraki birimin perdesinde kalan ölçümler sayılmaz.
6. Birimin en az %60'ı sesliyse sessiz anlar (ünsüz, nefes) hata sayılmaz. Daha azı sesliyse eksik kısım puanı orantılı düşürür.

## Sapma sınıfları

Tolerans koro hocalarının standardına göre varsayılan **±25 cent**; ayarlardan "Rahat (±40)" seçilebilir. Kırmızı eşiği toleransla ölçeklenir (tolerans × 80/35), ama hiçbir ayarda 80 centi aşmaz.

| Sapma (merkez perde, akort kayması düşülmüş) | ±25 (Normal, varsayılan) | ±40 (Rahat) | Nota puanı |
|---|---|---|---|
| Doğru (yeşil) | ≤ 25 cent | ≤ 40 cent | 1 |
| Sınır (sarı, "biraz pes/tiz") | 25–57 cent | 40–80 cent | 1'den 0,5'e doğrusal |
| Hata (kırmızı) | ≥ 57 cent | ≥ 80 cent | 0 |
| Oktav farkı | varsayılan hata (K-018); "Oktav farkını affet" açıksa doğru | aynı | 0 (affet açıksa 1) |

- **80 cent ve üstü hiçbir ayarda yeşil gösterilmez** (tolerans, oktav affı ve akort kayması ayarlarının bütün birleşimlerinde; test: `PuanlamaBirimTest.seksenCentVeUstuHicbirAyardaYesilDegil`, canlı gösterge dâhil).
- **Yanlış sayılma:** nota puanı < 0,5. **Tam doğru (yeşil):** nota puanı 1.
- Canlı gösterge aynı eşikleri kullanır (`Scorer.grade`).
- Eser puanı, değerlendirilen birimlerin süreyle ağırlıklı ortalamasıdır (× 100).

## Renk kuralı (sonuç ekranı; G7 §4.2)

Genel puan göstergesi ve ölçü kutuları aynı kuralla renklenir. Kural çekirdekte tek fonksiyondur (`PuanRengi.of`, `core/.../PuanRengi.kt`); Android (`Palette.puan`, paylaşım kartı) ve web (`puanRengi`, `ui.ts`, `kart.ts`) onu çağırır. Karar ekranda yazan yuvarlanmış yüzdeye göre verilir, böylece sayı ile renk çelişmez.

| Ekrandaki puan | Renk | Gerekçe |
|---|---|---|
| %85 ve üstü | yeşil | "Zor yer" eşiği (`Sonuc.ZOR_ESIK` = 0,85): yeşil ölçü çalışma önerisine girmez |
| %50–84 | sarı | Ölçüdeki notaların çoğu sınırda (nota puanı 0,5–1) ya da bir kısmı yanlış |
| %50'nin altı | kırmızı | Bir notanın yanlış sayıldığı puan (< 0,5) |

- Renk değerleri `tasarim/tokens.json`'da: yeşil `dogru`, sarı `sari` (aydınlık `#B58900`, karanlık `#E2B45C`), kırmızı `uzak`. Eski "yakın" tonu (`#9A5F06`) beyaz zeminde kahverengi görünüyordu (%75'te gösterge kahverengiydi); o ton yalnız sarı **yazı** için kalır (4,5:1).
- Sarı grafik rengi zeminde 3:1'i sağlar (WCAG 1.4.11). Ölçü kutusunda renk zeminde (%22 ton) ve 4 dp alt çizgide; sayı her renkte metin renginde yazılır (renk tek başına anlam taşımaz).
- Testler: `PuanRengiTest` (eşikler, %75 sarı, yuvarlama), Android `SonucEkraniTest` (gösterge ve kutuların rengi, çizilen piksellerde sarı var kahverengi yok), web `sonuc-renk.spec.ts` (sayı ile renk tutarlı, gösterge çubuğu token rengi).
- Canlı göstergenin nota renkleri (doğru/sınır/hata) yukarıdaki cent eşikleriyle verilir; sınır sınıfı da aynı sarı grafik rengini kullanır.

## Puan verilmeyen durumlar

- Hoparlörle puanlama kapalı (K-024). Kulaklık yoksa "Eşliksiz söyle": başlangıç notasından sonra uygulama susar, mikrofon yalnız koristi duyar ve normal puanlanır. Eski hoparlör modu yalnız deneysel bayrakla açılır (`docs/HOPARLOR.md`).
- Hizalama güveni düşük ölçüler puana katılmaz ve nota şeridinde gri görünür: "Kayıt burada notaya tam oturmadı" (GOREV-3-EK §2.1, DoD 8). Güven, kayıtla hazırlanan eserde ölçü başına hesaplanır (`align.HizalamaGuveni`, eşik `OlcuGuveni.ESIK` = 0,88; ölçüm `docs/olcumler/guven.json`). Sonuçta "değerlendirilen ölçü oranı" yazar (`PerformanceReport.degerlendirilenOlcuOrani`). Çalışılan aralıktaki bir bölümün (iki form sıçraması arası) yarısından çoğu güvensizse uygulama kaydı ve formu kontrol etmeyi önerir. Hoparlör oranı (`evaluatedRatio`) bundan ayrıdır: güvensiz ölçüler puanın gösterilmesini engellemez.
- Notanın %40'ından fazlası güvenle değerlendirilemiyorsa (hoparlör sesi baskın) nota "değerlendirilemedi" sayılır.

## Gerçek kayıtla doğrulama nasıl yapılır

- **Referans:** parti kayıtları "doğru söylenmiş" sayılmadan önce nota nota hakemden geçer (`Hakem`, EK §1.3). Hakem kayıtta yazılı perdenin harmonik enerjisine bakar ve perde ölçerden bağımsızdır. Puan yalnız kaydın notaya uyduğu doğrulanmış notalarda hesaplanır. Kaydı söyleyenin farklı söylediği notalar (`KAYIT_SAPMASI`) ölçümden çıkarılır ve sayıları raporlanır.
- **Hata ekleme:** doğrulanmış ve doğru sayılan notalara kaydın kendisinde bölgesel perde kaydırma uygulanır (süre korunur). Türler: ±40, ±60 cent (sınır); ±100, ±200, ±300 cent ve diyatonik yanlış nota (hata); ±1200 cent (oktav).

## Ölçüm belirsizliği ve hata yakalama ölçütü (karar verildi, Görev 4 §0.1)

Ölçer, tutulan bir notanın merkez perdesini temiz kayıtta yaklaşık 2 centlik belirsizlikle bulur (Bisiklet Bas, ±100 centlik kaydırmada ölçülen merkezin beklenenden farkının standart sapması 1,8–2,1 c; hedef ≤ 5 c). Öbür partilerin de duyulduğu alıştırma kayıtlarında belirsizlik büyür (Kızılcıklar Alto 11 c), çünkü ölçer arka plandaki seslere kayabilir.

**Görev 5 (v2.6, K-025):** perde kararı YIN ile hedefi bilen ölçerin birleşimidir. YIN'in ölçümü hedefe ya da oktavına 150 centten yakınsa kullanılır; değilse o anki notanın harmonik bantlarında, öbür partilerin harmonikleri dışarıda bırakılarak kanıt aranır. Hedef başka bir partiyle aynı perdede olduğu için karar verilemeyen an "değerlendirilemedi" sayılır ve puana katılmaz. Arka planlı kayıtlarda haksız ceza Soprano %27,6 → %7,5, Bas %23,4 → %9,4 (GERCEK-TEST-SONUCLARI, Görev 5 T1–T2).

Hata yakalama ölçütü için **10 centlik ölçüm payı kabul edildi** (Ekrem, 01.12.2026): DoD'a esas olan, 90 cent ve üstü hataların yakalanma oranıdır; sınır için 45–70 cent. Ürünün eşikleri bundan etkilenmez ve 80 cent ve üstü hiçbir ayarda yeşil gösterilmez. Harfiyen tanım (80 cent ve üstü) da her ölçümde ayrıca raporlanır.

Hata ekleme testinde hata, notanın birimine (bağ, legato, melizma) uygulanır; birim tek nota sayılır. Kayıtta öbür partiler de duyulduğu için, birimin herhangi bir notasında aynı anda aynı perdeyi söyleyen başka parti varsa o birim kullanılmaz.
