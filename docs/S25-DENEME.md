# Koro sürümü: 5 dakikalık S25+ denemesi

Otomatik testlerin cihaz dışında doğrulayamadığı şeyler: arka planda ve uygulama kapalıyken sürme, gerçek mikrofonla
izin ve sessiz kayıt iletileri, gerçek cihazda bellek. Kayıt ya da dosya göndermen gerekmez; yalnız ✔ / ✘ ve kısa not.

Hazırlık: son deneme APK'sını kur (sürümler sayfasında en üstteki `v5.0.0-deneme.*`), kulaklık yanında olsun.

| # | Şunu yap | Şunu görmelisin | Sonuç |
|---|---|---|---|
| 1 | Uygulamayı aç | Kitaplıkta eserlerin altında "Üç adımda çalış" kartı; "Anladım" deyince kapanır, uygulamayı yeniden açınca gelmez | |
| 2 | Ayarlar > Uygulamalar > Nota Uyumu > İzinler > Mikrofon: "İzin verme". Uygulamaya dön, bir eserde **Söyle** | İzin reddi iletisinde **Ayarları aç** düğmesi; basınca uygulamanın ayar sayfası açılır. Mikrofona izin ver | |
| 3 | Kulaklıkla **Söyle**, 20 sn sonra ekranı kilitle, 1 dk bekle, aç | Bildirimde "Kayıt yapılıyor"; kilit açılınca oturum sürüyor, sonunda puan geliyor | |
| 4 | Yeniden **Söyle**, 20 sn sonra son uygulamalar ekranından Nota Uyumu'nu kaydırıp kapat, bildirimden **Kaydı durdur** | Bildirime dokununca uygulama açılır ve sonuç ekranı gelir (söyleme kaybolmaz) | |
| 5 | **Kontrol** > **Kaydet**, mikrofonu parmağınla sıkıca kapatıp 5 sn bekle, durdur | "Kayıtta ses duyulmadı. Mikrofonun önü açık olsun..." iletisi; "başlangıç ölçüsü" sorusu gelmez | |
| 6 | **Kontrol** > **Kaydet**, partinden 10–15 sn söyle, durdur | Sonuç ekranı, ölçü ölçü liste | |

İsteğe bağlı (pil, 30 dk; prova sırasında yapılabilir): pili %100'e yakınken kulaklıkla 30 dk Söyle ya da Dinle,
sonra Ayarlar > Pil > Pil kullanımı > Nota Uyumu yüzdesini yaz. Hedef (M-E4.6) 30 dk arka plan Dinle'de ≤ %4.

Emülatörde aynı 30 dakikalık Söyle oturumu otomatik koşar (`UzunOturumTest`, cihaz-testi iş akışı); orada dakika dakika
bellek raporlanır. Pil yalnız cihazda ölçülebilir.
