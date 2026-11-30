# Ekrem için kılavuz: eser hazırlama ve koroya gönderme

Bu kılavuz, bir eseri bir kez hazırlayıp bütün koroya tek dosyayla göndermeyi anlatır. İnternet gerekmez; hiçbir şey bir siteye yüklenmez.

## Ne lazım?

- Telefonunda Nota Uyumu (Android). İndirme: GitHub sürüm sayfasındaki `NotaUyumu.apk`.
- Eserin PDF notası (ya da sayfaların fotoğrafı).
- Varsa şefin gönderdiği çalışma sesi (ör. bas kaydı). Şart değil ama çok işe yarar.

## 1. Eseri hazırla (yaklaşık 5–10 dakika)

1. Uygulamayı aç, en üstteki **Eser hazırla** kartına dokun.
2. PDF'i seç. Uygulama notayı okur; sayfa sayısına göre birkaç dakika sürebilir. Bu sırada ekranı kapatma.
3. Eser açılınca üstte sarı bir bant çıkar: **Çalışma sesini seç**. Şefin kaydını seç.
   - Uygulama notayı kayda oturtur: tempoyu, tonu ve yanlış okunan oktavları kendisi düzeltir.
   - Kaydın yoksa **Ses yok, geç**'e dokun.
4. Düzeltme ekranı açılır. Burada notaları kontrol edersin:
   - Üstte partiler var. Parantez içindeki sayı, o partide kayıtta duyulmayan nota sayısı.
   - **Kırmızı** nota: kayıtta duyulmuyor, büyük ihtimalle yanlış okunmuş. **Yeşil**: kayıtla uyuşuyor.
   - **Sonraki kırmızı notaya git**'e dokun. Altta "Kayıtta Re4 duyuluyor — uygula" gibi bir öneri çıkarsa dokun, nota düzelir.
   - Öneri yoksa notayı kendin düzelt: **½ ses ↑ / ↓**, **Oktav ↑ / ↓**, süreyi **÷2 / ×1,5 / ×2**, **Sil**, **Sonrasına ekle**.
   - Yanlış bir şey yaptıysan sağ üstteki geri ok (**Geri al**).
   - Bitince **Kaydet**.

   - **Piyanolu eserlerde:** uygulama piyano portelerini kendisi bulur ve söylenecek partilerden ayırır. Yanlış anlarsa partiyi seç, **Bu porte piyano eşliği** (ya da tersi **Bu porte ses partisi**) düğmesine dokun.
   - Düzeltirken uygulama kapanırsa düzeltmelerin kaybolmaz: düzeltme ekranını yeniden açınca "Kaydedilmemiş düzeltmelerin geri geldi" yazar.

Uzun bir PDF'i okumaktan vazgeçersen okuma penceresindeki **Vazgeç**'e dokun; hiçbir şey kaydedilmez.

İpucu: Kırmızıların hepsini düzeltmek zorunda değilsin. Koristin söyleyeceği yerlerde (özellikle uzun notalar) doğru olması yeter.

## 2. Koro Paketi oluştur ve gönder

1. Eser sayfasında sağ üstteki **paylaş** simgesine dokun (ya da sarı banttaki **Koro Paketi olarak paylaş**).
2. Paket adını yaz (ör. "Bahar Konseri 2026").
3. Konserin diğer eserlerini de işaretle: hepsi tek dosyada gider.
4. **Çalışma sesini de ekle** açık kalsın (dosya biraz büyür, 4 dakikalık kayıt ≈ 1,5 MB).
5. **Koro Paketi oluştur** → paylaşım penceresinden **WhatsApp** → koro grubunu seç.

Dosyanın adı `.notauyumu` ile biter (WhatsApp'ta türü NOTAUYUMU yazar; eski paketler `.nuk`, onlar da açılır). Paketle birlikte gruba Android ve iPhone için adım adım açma talimatı da gider; ayrıca yazman gerekmez. Koristler açınca eser hazır hâliyle gelir; kimse notayı tekrar okutmaz.

Aynı paketi düzeltip tekrar gönderirsen, koristlerin telefonunda eser güncellenir; eski skorları kaybolmaz.

## 3. Şef MuseScore'da görmek isterse

Eser sayfası → paylaş → **Yalnızca bu eseri MusicXML olarak paylaş**. Dosyayı şefe gönder; bilgisayarda MuseScore ile açılır.

## 4. Koristlerden sonuç almak

Koristler söyledikten sonra **Sonucumu şefe gönder**'e dokunur. Gruba bir görsel kart gelir: eser, parti, yüzde, en zor 3 ölçü ve tarih. Ses kaydı gönderilmez; kayıt koristin telefonundan çıkmaz.

## Sık karşılaşılan durumlar

| Durum | Ne yapmalı |
|---|---|
| "Bu kayıt seçili notaya benzemiyor" | Yanlış eserin kaydı seçilmiş olabilir. Doğru kaydı seç. Kayıt çok gürültülüyse başka bir kayıt dene. |
| Bir partinin tamamı oktav kaymış | Kayıtla eşleştirince çoğu zaman kendiliğinden düzelir. Düzelmezse düzeltme ekranında o partinin notalarını tek tek **Oktav** ile kaydır. |
| Tempo yanlış | Kayıt eklediysen tempo kayıttan gelir. Eklemediysen eser sayfasında "Notadaki tempo" kutusundan ayarla. |
| Elle yazılmış nota | Okunmaz. Bilgisayarda MuseScore'a girip MusicXML olarak dışa aktar, uygulamada **Aç** ile aç. |
| Piyano bir ses partisi gibi listede | Düzeltme ekranında o partiyi seç, **Bu porte piyano eşliği**. |
| Uygulamada bir şey ters gitti | Kitaplığın altındaki **Açık kaynak…** satırı → **Sorun bildir** → WhatsApp'tan bana gönder. Sürüm, telefon modeli ve son hata iletileri gider; ses kaydı gitmez. |
| Şarkı sözleri gelmiyor | Şimdilik PDF'ten söz okunmuyor (bir sonraki sürümün hedefi). MusicXML'den açılan eserlerde sözler gelir. |

## iPhone kullanan koristler

Onlar uygulama yüklemez; tarayıcıdan açar: `https://iwillcodesomething.github.io/nota-uyumu/`. Paketi WhatsApp'tan "Dosyalar'a Kaydet" ile kaydedip orada **Koro Paketi aç** derler. Ayrıntı: `docs/KORISTLER-ICIN.md` (gruba yapıştırabilirsin).
