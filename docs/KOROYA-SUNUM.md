# Nota Uyumu: koroya sunum

Bu belge uygulamayı koroya tanıtacak kişi (şef ya da Ekrem) için. Kurulumun adım adım ayrıntısı ve koristlere gidecek
uzun mesaj `docs/KORISTLER-ICIN.md`'de; burada sunumun kendisi var: ne anlatılır, provada nasıl gösterilir, sık soruların
cevabı ve uygulamanın bugünkü sınırları.

## Bir paragrafta

Nota Uyumu, koristin kendi partisini evde çalışması için. Şef eseri bir kez hazırlar ve grupta `.notauyumu` dosyası
olarak paylaşır. Korist dosyaya dokunur, partisini seçer, dinler ve söyler. Telefon söylerken perdenin nerede kaydığını
gösterir; sonunda hangi ölçülerde zorlandığını söyler ve yalnız o ölçüleri tekrar çaldırır. Koro hocalarının kullandığı
±25 cent payıyla değerlendirir: vibrato, notaya yumuşak giriş ve bağlı söyleme hata sayılmaz. Her şey telefonda olur;
ses kaydı telefondan çıkmaz, internet ve hesap gerekmez, ücretsizdir.

## Gruba atılacak duyuru (kopyala, yapıştır)

```
Merhaba, bu haftadan itibaren partilerimizi evde Nota Uyumu ile çalışabiliriz.

Ne yapıyor: Eser dosyasını açıyorsun, partini seçiyorsun, dinleyip söylüyorsun. Telefon perdenin kaydığı yerleri gösteriyor, sonunda hangi ölçüde zorlandığını söyleyip yalnız orayı tekrar çaldırıyor. Ses kaydın telefonundan çıkmıyor, internet ve hesap gerekmiyor.

Android: https://github.com/iwillcodesomething/nota-uyumu/releases/latest adresinden NotaUyumu.apk'yı indirip yükle.
iPhone: Safari'de https://iwillcodesomething.github.io/nota-uyumu/ adresini aç, Paylaş > Ana Ekrana Ekle.

Sonra gruptaki .notauyumu dosyasına dokun, Birlikte aç > Nota Uyumu. Ayrıntılı kurulum aşağıdaki mesajda.

En iyi sonuç için: kulaklık tak, sessiz bir odada söyle.
```

Arkasından `docs/KORISTLER-ICIN.md`'nin ilk bölümü (yatay çizgiye kadar) ikinci mesaj olarak atılır.

## Provada 5 dakikalık gösterim

Telefon ekranını projeksiyona ya da bir tabletle göstermek yeterli. Örnek eser (Isınma Korali) uygulamada hazır gelir;
gerçek eser dosyası henüz yoksa onunla gösterilir.

1. **Aç (30 sn).** Gruptaki dosyaya dokun, *Birlikte aç* listesinden Nota Uyumu. İlk açılışta "Partin ne?" sorusu
   çıkar; bir parti seç. Kitaplığın altındaki "Üç adımda çalış" kartını göster.
2. **Dinle (1 dk).** Eseri aç, partiyi seç, *Dinle*. Tempoyu %70'e indir: ses yavaşlar ama kalınlaşmaz. *Ölçüler*
   çubuğundan bir bölüm seçilebildiğini göster.
3. **Söyle (2 dk).** Kulaklık takılıyken *Söyle*. Bir ölçüyü bilerek yarım ses pes söyle: çizgi sarıya, sonra kırmızıya
   döner, alttaki kutuda "Mi4'ten 90 cent pes" gibi yazar. Devamını doğru söyle.
4. **Sonuç (1 dk).** *Bitir ve değerlendir*. Kırmızı ölçüye dokun: *Bu ölçüyü çalış* yalnız orayı tekrar çaldırır.
   Doğru söyleyince ölçü yeşile döner.
5. **Kontrol (30 sn).** *Kontrol* sekmesi: prova kaydı ya da kendine attığın sesli mesaj seçilir, hangi ölçüde hangi
   notanın kaydığı listelenir. Yalnız kendi sesinin olduğu kayıtlarda çalıştığını söyle.

Gösterimde vurgulanacak iki cümle: "Doğal söylemeyi cezalandırmaz; vibrato ve yumuşak giriş hata değil." ve "Kaydın
telefonundan çıkmaz."

## Sık sorulanlar

- **Play Store'da yok mu?** Henüz yok; APK GitHub'dan iner. Android bir kez "bilinmeyen kaynak" izni ister; adımlar
  `docs/KORISTLER-ICIN.md`'de marka marka yazıyor.
- **iPhone'da çalışır mı?** Uygulama değil, Safari sayfası olarak çalışır; ana ekrana eklenince internetsiz de açılır.
- **Kulaklık şart mı?** Puan için evet: hoparlörden eşlik çalarken telefon kendi sesini de duyar. Kulaklık yoksa
  *Eşliksiz söyle* seçilir: başlangıç notası çalar, sonra telefon susar, puan yine verilir.
- **Kırmızı ne demek?** Notadan yarım ses ya da daha fazla sapma. Sarı biraz pes ya da tiz, gri değerlendirilemedi
  (çok kısa nota ya da arkada başka ses).
- **Ritim de değerlendiriliyor mu?** Hayır, şimdilik yalnız perde. Notaya biraz erken ya da geç girmek perde puanını
  düşürmez.
- **Şef sonuçları görür mü?** Yalnız korist isterse: *Sonucumu şefe gönder* yalnız sonuç kartını paylaşır.
- **Pil ve depolama?** 30 dakikalık çalışma emülatörde çökmeden bitti; bellek 300 MB'ın altında kaldı. Pil
  tüketimi gerçek telefonda ölçülecek (`docs/S25-DENEME.md`).

## Bugünkü sınırlar (sunumda dürüstçe söylenecek)

- Sessiz bir yer varsayılır. Yanında başka biri söylerken, ya da hoparlörden eşlik çalarken puan güvenilir değildir;
  uygulama bu durumda puan vermez ya da o notaları gri bırakır.
- Çok kısık (pp) söylenen yerlerin bir kısmı gri kalabilir; uygulama bunu yanlış saymaz, "daha gür söyle" der. Çalışırken
  rahat, orta güçte söylemek en doğru sonucu verir.
- Kontrol yalnız koristin kendi sesinin olduğu kayıtlar içindir.
- Nota okuma (PDF, fotoğraf) basılı notada iyi, elle yazılmış ya da kıvrık sayfada hatalıdır; şarkı sözleri okunmaz.
  Bu yüzden eseri şefin hazırlayıp paket olarak paylaşması önerilir.
- Değerlendirme ölçümleri sentetik insan sesiyle yapıldı (doğru söyleneni doğru sayma %97–98, yanlış notayı yakalama
  %97–98). Gerçek koristlerle ilk haftanın geri bildirimi bu sayıları doğrulamak için önemli.

## İlk hafta önerisi

1. Pazartesi: duyuru ve kurulum mesajı. Kuramayanlar provada beş dakikada kurulur.
2. Provada 5 dakikalık gösterim (yukarıda).
3. Hafta içi: her partiden bir gönüllü bir bölümü uygulamayla çalışıp *Sonucumu şefe gönder* ile paylaşır.
4. Hafta sonu: "Bu sonuç yanlış" dediğiniz yerleri toplayın. Uygulamada *Ayarlar > Geliştirici yardımı* açılınca sonuç
   ekranına *Bu sonuç yanlış* düğmesi gelir ve geliştiriciye gönderilecek dosyayı hazırlar (ses değil, ölçüm sayıları).
