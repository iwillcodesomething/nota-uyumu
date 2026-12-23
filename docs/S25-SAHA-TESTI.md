# S25+ saha testi (imzalı sürümden önce)

Yayındaki 5.562 ile son deneme sürümü arasındaki değişikliklerin gerçek cihazda denenmesi. Otomatik testler bunların
hiçbirini doğrulayamaz: gerçek mikrofon, gerçek kulaklık, gerçek oda. Kayıt göndermen gerekmez; ✔ / ✘ ve kısa not yeter.
Fark ve riskler: [SURUM-HAZIRLIK.md](SURUM-HAZIRLIK.md).

Hazırlık: son deneme APK'sını kur (sürümler sayfasında en üstteki `v5.0.0-deneme.*`, 5.562'nin üzerine, kaldırmadan).
Bluetooth kulaklık (gürültü önlemeli olanın da) yanında olsun; varsa kablolu/USB-C kulaklık da. Partin: Bas.

| # | Şunu yap | Şunu görmelisin | Sonuç |
|---|---|---|---|
| 1 | Kurulumdan sonra uygulamayı aç | Kitaplık ve kayıtlar duruyor; Ayarlar'da sürüm numarası yeni | |
| 2 | Bluetooth kulaklık bağlıyken bir eserde **Söyle** | Üst satırda "Mikrofon: Bluetooth kulaklık" | |
| 3 | Aynı oturumda eşlik çalarken hiç ses çıkarma (gürültü önleme açık, sonra kapalı) | Hiçbir nota kırmızı değil; gri kalabilir | |
| 4 | Sen susarken odada konuş, bardak tıkırdat, televizyon açık olsun | Notalar kırmızıya dönmüyor | |
| 5 | Partini normal söyle | Doğru notalar yeşil; bilerek yanlış söylediğin uzun nota kırmızı | |
| 6 | Eşliği dinle | Eşlik telefon görüşmesi gibi dar bantlı duyulur (bilinen bedel). Bas notaları sonuç ekranında doğru oktavda mı? | |
| 7 | Sonuç ekranında notalar söylediğin yerle hizalı mı (renkler bir iki nota kaymış görünmüyor) | Hizalı | |
| 8 | Ayarlar > "Kulaklık mikrofonunu kullan" kapalı, yeniden **Söyle** | Üst satırda "Mikrofon: telefon"; eşlik yine tam kalitede | |
| 9 | Kablolu/USB-C kulaklıkla **Söyle** (varsa) | "Mikrofon: kulaklık"; 3–5 aynı sonuç | |
| 10 | Telefonu kol mesafesinde tutup partini kısık söyle | Doğru notalar gri değil, yeşil | |
| 11 | Hızlı sözlü bir bölüm söyle | Yetişemediğin kısa notalar kırmızı değil gri; sonuç ekranında puansız nota az | |
| 12 | Hoparlörle (kulaklıksız) **Söyle** | Eskisi gibi çalışıyor; mikrofon satırı yok | |
| 13 | 10 dakikalık bir eseri baştan sona söyle | Ekran takılmıyor, porte akıcı; telefon ısınmıyor | |
| 14 | Söylerken kulaklığı çıkar / Bluetooth'u kapat | Oturum durur ve nedenini söyler; uygulama çökmez | |

Yol haritası V2–V12 (deneme.602 ve sonrası; yaklaşık 15 dk):

| # | Şunu yap | Şunu görmelisin | Sonuç |
|---|---|---|---|
| 15 | Kitaplıkta **Ses ısınması**'nı aç, Bas'ı seç, bir kez **Söyle** | Merdiven, arpej ve uzun sesler; Bas aralığında; puan çıkar | |
| 16 | Eser ekranında **İlk notanı bul** | Nota çalar, sonra "Şimdi söyle"; notayı bir saniye tutunca "Buldun". Kulaklıksız da çalışır | |
| 17 | Aynı pencerede bilerek biraz pes söyle | "… cent pes, biraz yükselt"; "Buldun" demez | |
| 18 | **Zor aralıkları çalış**, bir aralığı dene, **Sonraki** | İlk nota çalar, ikinciyi bulunca "Aralığı tuttun"; Sonraki diğer aralığa geçer | |
| 19 | Pencereyi kapatıp yeniden aç | Kaçırdığın aralık listenin başında | |
| 20 | **Akorda notanı duy** | Akor, sonra notan öne çıkmış akor, sonra notan tek başına | |
| 21 | Söyledikten sonra sonuç ekranında **Söyleyişini dinle** | Kendi sesin, baştaki ve sondaki sessizlik kırpılmış; yeniden basınca durur | |
| 22 | Bir girişi bilerek geç söyle | Sonuç ekranında "… ölçüde geç girdin (yaklaşık … sn)" | |
| 23 | **Şef için sonuç dosyası gönder**, dosyayı kendine WhatsApp'la at, dosyaya dokun, Nota Uyumu ile aç | Kitaplıkta "Koro sonuçları (1)"; açınca partin ve zor ölçüler | |

İsteğe bağlı (pil, 30 dk): pil %100'e yakınken Bluetooth kulaklıkla 30 dk Söyle, sonra Ayarlar > Pil > Pil kullanımı >
Nota Uyumu yüzdesini yaz.
