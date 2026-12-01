# Puanlama sözleşmesi

> Görev 3 EK §1.4. Bu belge ürünün bir notayı nasıl değerlendirdiğini tanımlar. Testler ona bağlıdır: `GercekPuanTest` (gerçek kayıtlar), `CommonCoreTest`, `AudioCoreTest`. Kod: `core/.../Scoring.kt` (`ScoringSettings`, `Scorer.notaPuani`).

## Bir nota nasıl değerlendirilir

1. Notanın başındaki kısa atak payı (notanın %20'si, en çok 120 ms) ve sonundaki 40 ms değerlendirilmez.
2. Kalan sürede mikrofonun ölçtüğü perdelerin **medyanı** alınır. Vibratonun uçları ceza getirmez, çünkü kulak da vibratolu sesi orta perdesinde duyar.
3. Şarkıcının genel akort kayması (son ±6 saniyede) düşülür. Kayma yalnız tolerans içindeki (±35 cent) ölçümlerden hesaplanır ve en çok ±45 cent olabilir (Karar #3).
4. Rubato payı: notanın ilk ve son 150 ms'sinde önceki ya da sonraki notanın perdesinde kalan ölçümler sayılmaz. Bu ölçümler ne doğru ne yanlış sayılır.
5. Notanın en az %60'ı sesliyse sessiz anlar (ünsüz, nefes) hata sayılmaz. Daha azı sesliyse eksik kısım puanı orantılı düşürür.

## Sapma sınıfları

| Sapma (medyan, akort kayması düşülmüş) | Sınıf | Ürün davranışı | Nota puanı | Hedef |
|---|---|---|---|---|
| ≤ 35 cent | Doğru | yeşil | 1 | haksız ceza ≤ %1 |
| 35–80 cent | Sınır | sarı, "biraz pes/tiz" | 1'den 0,5'e doğrusal | ayrıca raporlanır; sarı ya da kırmızı gösterilme oranı ≥ %90 |
| ≥ 80 cent, yanlış nota | Hata | kırmızı | 0 | ≥ %99 yakalanır |
| Oktav farkı | Oktav | varsayılan: hata, "bir oktav aşağıda söyledin" (K-018). "Oktav farkını affet" açıksa doğru sayılır | 0 (affet açıksa 1) | varsayılan ayarda ≥ %99 yakalanır |

- **Yanlış sayılma:** nota puanı < 0,5. **Tam doğru (yeşil):** nota puanı 1. Sınırdaki bir nota yanlış sayılmaz ama tam puan da almaz.
- Canlı gösterge aynı eşikleri kullanır: `Scorer.grade` (≤ 35 yeşil, < 80 sarı, ≥ 80 kırmızı).
- Eser puanı, değerlendirilen notaların süreyle ağırlıklı ortalamasıdır (× 100).

## Puan verilmeyen durumlar

- Hoparlörle çalışmada kalibrasyon gürültülü oda ya da "yüksek ses + yankılı salon" bulursa o oturumda puan verilmez (K-017, `docs/HOPARLOR.md`).
- Hizalama güveni düşük ölçüler puana katılmaz ve nota şeridinde gri görünür: "Kayıt burada notaya tam oturmadı" (GOREV-3-EK §2.1, DoD 8). Güven, kayıtla hazırlanan eserde ölçü başına hesaplanır (`align.HizalamaGuveni`, eşik `OlcuGuveni.ESIK` = 0,88; ölçüm `docs/olcumler/guven.json`). Sonuçta "değerlendirilen ölçü oranı" yazar (`PerformanceReport.degerlendirilenOlcuOrani`). Çalışılan aralıktaki bir bölümün (iki form sıçraması arası) yarısından çoğu güvensizse uygulama kaydı ve formu kontrol etmeyi önerir. Hoparlör oranı (`evaluatedRatio`) bundan ayrıdır: güvensiz ölçüler puanın gösterilmesini engellemez.
- Notanın %40'ından fazlası güvenle değerlendirilemiyorsa (hoparlör sesi baskın) nota "değerlendirilemedi" sayılır.

## Gerçek kayıtla doğrulama nasıl yapılır

- **Referans:** parti kayıtları "doğru söylenmiş" sayılmadan önce nota nota hakemden geçer (`Hakem`, EK §1.3). Hakem kayıtta yazılı perdenin harmonik enerjisine bakar ve perde ölçerden bağımsızdır. Puan yalnız kaydın notaya uyduğu doğrulanmış notalarda hesaplanır. Kaydı söyleyenin farklı söylediği notalar (`KAYIT_SAPMASI`) ölçümden çıkarılır ve sayıları raporlanır.
- **Hata ekleme:** doğrulanmış ve doğru sayılan notalara kaydın kendisinde bölgesel perde kaydırma uygulanır (süre korunur). Türler: ±40, ±60 cent (sınır); ±100, ±200, ±300 cent ve diyatonik yanlış nota (hata); ±1200 cent (oktav).

## Ölçüm belirsizliği ve hata yakalama ölçütü (karar bekliyor)

Ölçer bir notanın sapmasını yaklaşık ±10 cent belirsizlikle bulur (gerçek kayıtlarda, aynı nota hata eklenmeden ve eklendikten sonra ölçülerek görüldü; kaydırma aracının kendisi 1 centten iyi doğrulandı: `KaydirmaDogrulukTest`). Bu yüzden 80 centlik çizginin hemen üstündeki notaların bir kısmı sarı görünür. Ürünün eşikleri değişmez. Hata yakalama ölçütünün iki tanımı da raporlanır:

- 80 cent ve üstü (sözleşmenin harfiyen tanımı),
- 90 cent ve üstü (10 centlik ölçüm payıyla; sınır için 45–70 cent).

Hangisinin DoD'a esas olacağı Ekrem'in kararıdır (PROGRESS, "EKREM'İN KARARI GEREKİYOR"). Hata ekleme testinde, kayıtta öbür partiler de duyulduğu için notada aynı anda aynı perdeyi söyleyen başka parti olan notalar kullanılmaz: arka plandaki ses doğru perdeyi kayıtta tutar ve eklenen hata ölçülemez.
