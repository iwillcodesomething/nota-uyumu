# Roller: korist ve hazırlayan

> Görev 7 §4.3. Karar: K-030 (korist modu varsayılan; hazırlama araçları Ayarlar → "Eser hazırlayan benim" anahtarında).
> Bu tablo testlerin topladığı düğme listesinden yazıldı ve testle doğrulanır:
> - Android: `app/src/test/.../RollerTest.kt` (Robolectric; her ekranın tıklanabilir öğelerini toplar, `app/build/roller/android-<mod>.txt`),
>   `SonucEkraniTest.koristModundaCsvYok` / `hazirlayanModundaCsvVar`.
> - Web: `web/tests/roller.spec.ts` (Playwright, masaüstü ve telefon; `web/test-results/roller-web-<proje>.txt`).

Web oynatıcıda yalnız korist rolü vardır: eser hazırlama araçları web'de hiç yoktur, "Eser hazırlayan benim" anahtarı da yoktur.

## Yalnız hazırlayanın gördüğü düğmeler (korist modunda yok)

| Ekran | Düğme | Ne yapar | Android | Web |
|---|---|---|---|---|
| Kitaplık | Eser hazırla | 4 adımlı hazırlama (PDF/fotoğraf, çalışma sesi, kontrol, paket) | hazırlayan | yok |
| Kitaplık | Fotoğraf çek, Galeriden | Nota fotoğrafından okuma (homr) | hazırlayan | yok |
| Kitaplık | Ses kaydından parti çıkar | Kayıttan eser (Basic Pitch) | hazırlayan | yok |
| Eser | Notayı düzelt | Düzeltme ekranı (yalnız kullanıcının eklediği eserde) | hazırlayan | yok |
| Eser | Paylaş | Koro Paketi hazırlayıp gönderme | hazırlayan | yok |
| Eser | Kayıtla eşleştir | Referans kaydı ekleme ve hizalama | hazırlayan | yok |
| Eser | Formu düzelt (Tekrarlar ve dönüşler satırı) | Form düzenleme ekranı | hazırlayan | yok |
| Eser | Parti kaydı ekle, "Bas kaydını kaldır" (her kaydın kendi düğmesi), "Bu eserin bütün kayıtlarını kaldır (4 kayıt)" (iki ve daha çok kayıtta) | Ayrı parti kayıtları (Ek görev 3 §4); silme onay sorar, 10 sn geri alınabilir (EK3 X1) | hazırlayan | yok |
| Eser | "Tenor partisini ikiye böl" (bölünebilir her parti için), "Bölmeyi kaldır" | Alt partiler (EK3 X3, K-040): akorlardan, notadaki seslerden ya da aynı notalar; parti kaydı yüklerken "Tenor 1 mi, Tenor 2 mi?" önerisi | hazırlayan | yok |
| Sonuç | Nota nota ayrıntıyı dışa aktar (CSV) | Nota başına ölçüm dökümü (geliştirici ve hazırlayan aracı) | hazırlayan (G7 §4.3; önce korist modunda da görünüyordu) | yok |
| Sonuç | Bu sonuç yanlış | Hata paketi (EK3 X0; docs/HATA-PAKETI.md). Ayarlar → "Geliştirici yardımı" açıkken korist modunda da görünür | hazırlayan ya da geliştirici yardımı | yalnız geliştirici yardımı |
| Ayarlar | Yardım kartı (hazırlama adımları) | Hazırlama rehberi | hazırlayan | yok |
| Düzeltme, Form ekranları | bütün düğmeler | Yalnız yukarıdaki düğmelerle açılır | hazırlayan | yok |

Gruptan gelen PDF ya da fotoğraf korist modunda okunmaz; uygulama Ayarlar'da "Eser hazırlayan benim"i açmayı söyler (`korist_pdf_uyari`).

## Herkesin gördüğü düğmeler (korist ve hazırlayan)

| Ekran | Android | Web |
|---|---|---|
| Kitaplık | Ayarlar, eser satırları (açar), Gizlilik, Gruptan gelen eseri aç | Ayarlar, Örnek eseri aç (boş kitaplıkta), eser satırları, Gizlilik, Gruptan gelen eseri aç |
| Eser | Geri, Eseri sil (kullanıcının eklediği eserde), parti seçimi, tolerans (Rahat / Normal), Metronom, Oktav farkını affet, Gelişmiş ayarlar, Dinle, Söyle | Eserlere dön, parti seçimi, Tempoyu dokunarak ver, Normal ±25 / Rahat ±40, Eseri bu cihazdan sil, Dinle, Söyle |
| Söyle sorusu | Kulaklık tak, Eşliksiz söyle, Başla, Vazgeç | aynı |
| Söyleme | Geri, Bitir ve değerlendir | Durdur ve geri dön, Bitir |
| Sonuç | Geri, ölçü kutuları (o ölçüyü çalış), Zor yerleri çalış, Sonucumu şefe gönder, Tekrar söyle | Esere dön, ölçü kutuları, Zor yeri çalış, Sonucumu şefe gönder, Tekrar söyle |
| Ayarlar | Geri, partin (Soprano 1 … Bas 2, Bilmiyorum), Eser hazırlayan benim (anahtar), Geliştirici yardımı (anahtar), Gruptan gelen dosyayı nasıl açarım?, Kurulum, güncelleme ve yardım, Lisanslar, yenilikler, sorun bildir | Eserlere dön, partin, Geliştirici yardımı (anahtar), Gizlilik onayını geri al, Kaynak kodu, lisanslar, Yenilikler, sorun bildir |

Pencereler (silme onayı, silmeden sonra 10 sn "Geri al", çökme sonrası soru, Yenilikler, KVKK onayı) iki rolde de aynıdır.
