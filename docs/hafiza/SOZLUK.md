# Sözlük

Projede geçen terimlerin tek anlamı. Yeni terim çıkınca buraya eklenir.

| Terim | Anlamı |
|---|---|
| Parti | Koro sesi (Soprano, Alto, Tenor, Bas; SSA/TTBB alt partileri). Kodda `VoiceLine`. |
| Birim | Puanlamanın ölçtüğü en küçük parça: bir nota ya da aynı perdede bağlanmış notalar (150 ms'den kısa nota komşusuna katılır). `Scorer.birimler`. |
| Kısa birim | < 3 sesli ölçüm ya da < 120 ms birim; F-c açıkken kontur denetimiyle puanlanır. |
| Merkez perde | Birimin ölçülen temsil perdesi (ortanca); hedefe uzaklığı cent olarak. |
| Haksız ceza | Doğru söylenmiş (hakemce UYUYOR) notanın hata sayılma oranı. T1 / M-T1. |
| Hata yakalama | Kayda yapay eklenen hatanın (±100 c, ±200 c, oktav) yakalanma oranı. T2. |
| Değerlendirilemedi | Uygulamanın emin olmadığı, puan da ceza da vermediği nota; her sonucun yanında oranı verilir (hedef ≤ %10). |
| Neden kodu | Her notanın sonuç gerekçesi (`NedenKodu`: DOGRU, SINIR, HATA_PERDE, KONTUR_*, DEG_YOK_*). |
| Hakem | Üç kaynaklı doğru nota sınıflaması (PDF, OMR, kayıtta duyulan): UYUYOR, OMR_HATASI, HIZALAMA_HATASI, KAYIT_SAPMASI, DUZENLEME_FARKI, BELIRSIZ. |
| Arka planlı kayıt | Tek partinin söylendiği ama öbür partilerin de duyulduğu kayıt (ör. Kızılcık Bas). |
| Tutti | Bütün partilerin birlikte söylendiği kayıt. |
| OMR | Nota görüntüsünden notayı okuma (homr modelleri, ONNX). |
| Hizalama | Kaydı notaya zamanda eşleme (DTW + başlangıç tepeleri); çapa = sabitlenen nota zamanı. |
| YIN | Tek sesli perde ölçer; hedefli akış YIN + hedef bilgisi. |
| Basic Pitch | Çok sesli nota olasılık modeli; oktav kararı ve sınır denetimi kanıtı (K-029). |
| Koro Paketi | `.notauyumu` uzantılı zip: eser JSON + çalışma sesleri (K-004, K-016). |
| Korist modu | Varsayılan arayüz; hazırlama araçları "Eser hazırlayan benim" anahtarında (K-030). |
| Külliyat | Telifsiz, üretilmiş test verisi (Bach koralleri + prosedürel + sentetik ses); dev/test kümesi sha1 kuralıyla ayrılır, test kümesi kilometre taşı başına bir kez. |
| Ölçüm kuyruğu | Ağır ölçümlerin tek sırayla çalıştığı düzen (`scripts/olcum_kuyrugu.py`). |
| DoD | Bitti tanımı; PROGRESS'teki tablo `scripts/durum_tablosu.py` ile üretilir. |
| ENGEL | Hedefe ulaşılamayan, gerekçesi ve koriste görünen etkisi yazılmış DoD maddesi. |
| Faktör F-a / F-b / F-c | G7 Ek 1 deneyi: plato merkezi / güvenlik / kontur denetimi. Seçilen: yalnız F-c. |
| Algısal nota perdesi (K-082) | Notanın sabitlenme noktasından bırakılma noktasına kadar, vibratonun tam döngüleri üzerinden ortalama perdesi (kulak vibratolu sesin ortalamasını duyar). Kod: `AlgisalPerde.kt`; bayrak `ScoringSettings.algisalPerde` (varsayılan kapalı). |
| Sabitlenme noktası | Kayarak girişin bittiği an: eğrinin kendi seviyesinin ±35 c içinde art arda 3 kare kaldığı ilk an (uyarlamalı, hedefe bakmaz). Üst sınır min(%40, 250 ms); aşılırsa nota "kayarak söylendi" olur, oturduğu perdeyle puanlanır. |
| Nota çekirdeği | Sabitlenme → bırakılma arası kareler; < 3 kare ise gri (V1) ya da eski merkez (V2/V3). |
| Akort kayması (K-082 C) | Kaydın ya da bölümün yavaş genel sapması; nota nota kırmızı üretmemesi hedeflenir, ayrıca bildirilir. Ürün kestirimi Karar #3 (hedefe ±25 c yakın kareler, en çok 45 c). Denenen adaylar `AkortKaymasi.kt` (bayrak `ScoringSettings.akortKaymasi`, kapalı; Y-210…Y-213). "Lehte kuralı": iki kestirimden birimin ortancasını hedefe yaklaştıran kullanılır. |
