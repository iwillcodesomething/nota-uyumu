# Nota Uyumu 2

Koristler için parti çalışma uygulaması. Partini dinle, söyle, nerede kaydığını gör: uygulama perdeni söylerken gösterir, sonunda hangi ölçülerde zorlandığını söyler.

- **Android uygulaması:** eser hazırlama (PDF/fotoğraf okuma, çalışma sesiyle eşleştirme, nota düzeltme) ve çalışma. [Son sürüm](https://github.com/iwillcodesomething/nota-uyumu/releases/latest)
- **Web oynatıcı (iPhone ve diğer cihazlar):** https://iwillcodesomething.github.io/nota-uyumu/. Koro Paketi'ni açar, dinletir, söyletir, puanlar. Ana ekrana eklenir, internetsiz çalışır.
- **Koro Paketi (`.notauyumu`, eski `.nuk`):** Bir kişi eseri bir kez hazırlar, tek dosya olarak WhatsApp grubuna atar; herkes hazır hâlini açar. Biçim: [`docs/PAKET-BICIMI.md`](docs/PAKET-BICIMI.md).

Sunucu yok, maliyet yok. Ses kayıtları telefondan çıkmaz.

Kılavuzlar: [Ekrem için (eser hazırlama)](docs/EKREM-KILAVUZU.md), [Koristler için (WhatsApp'a yapıştırılabilir)](docs/KORISTLER-ICIN.md), [20 dakikalık cihaz testi](docs/CIHAZ-TESTI-20DK.md).

Bu sürüm sıfırdan yazıldı. Önceki sürümün fikri korundu; kod, arayüz ve ses motoru yeniden tasarlandı.

## Ne yapar?

- **Nota açma:** `.musicxml`, `.xml` ve sıkıştırılmış `.mxl`. Dosya yöneticisinden veya WhatsApp'tan "Birlikte aç" ile de açılabilir.
- **Parti ayrımı:** Ayrı partiler (S/A/T/B) ve tek portede iki ses (ör. "Kadınlar, üst ses" ve "Kadınlar, alt ses") ayrı ayrı seçilebilir. Sekizlik tenor anahtarı, bağlar, akorlar, şarkı sözleri, anakruz ve tempo değişimleri doğru okunur.
- **Dinle:** Kendi partin öne çıkar, diğer partiler kısık çalar; ses düzeyleri ayarlanabilir.
- **Söyle:** Kayan nota şeridinde hedef notalar ve senin perde çizgin yan yana görünür (yeşil: 35 centten az sapma, sarı: 35–80 cent, kırmızı: 80 cent ve üstü; ayrıntı [`docs/PUANLAMA.md`](docs/PUANLAMA.md)). Alttaki gösterge kaç cent pes/tiz olduğunu söyler.
- **Değerlendirme:** Genel yüzde, ölçü ölçü sonuç, genel pes/tiz eğilimi; zorlandığın ölçüleri tek dokunuşla döngüye alma; parti başına en iyi skor.
- **Çalışma ayarları:** Tempo (%40–130; çalışma sesi perdesi bozulmadan yavaşlar), dokunarak tempo verme, ölçü aralığı, tolerans (Rahat ±50 cent, Normal ±35 cent, Titiz ±20 cent), metronom, gecikme telafisi (otomatik ölçülebilir). Partiyi bir oktav aşağıda ya da yukarıda söylemek hata sayılır; istersen "Oktav farkını affet" ayarını aç (ör. bir erkek, kadın partisini çalışırken).
- **Piyanolu eserler:** Piyano porteleri kendiliğinden ayrılır; eşlik isteğe bağlı, kısık sesle çalar ve puana girmez.
- **Orijinal tempo:** Çalışma sesiyle eşleştirilmiş eserde notalar kaydın gerçek zamanlamasını (rubato, fermata) izler.
- **Örnek eser:** Uygulamayla gelen 4 sesli "Isınma Korali".

- **PDF ve fotoğraftan nota okuma:** homr'un nota okuma modeli telefonda çalışır (internet gerekmez). Telefonla çekilmiş fotoğraflarda ışık dengelenir, eğiklik düzeltilir ve kıvrık porteler düzleştirilir. Tekrar, dolap, segno, Coda, D.S., D.C. ve Fine işaretleri de okunur; eser bu sırayla çalınır ve puanlanır. Şarkı sözleri ve tempo yazıları okunmaz; elle yazılmış notalar desteklenmez.
- **Ses kaydından parti çıkarma:** Spotify'ın Basic Pitch modeliyle tek parti ya da tutti (2–4 ses) kayıtları notaya çevrilir.

Sürüm notları: [`app/src/main/assets/yenilikler.txt`](app/src/main/assets/yenilikler.txt) (uygulama içinde "Yenilikler"). Tasarım: [`docs/TASARIM.md`](docs/TASARIM.md). Ölçümler: [`docs/GERCEK-TEST-SONUCLARI.md`](docs/GERCEK-TEST-SONUCLARI.md), [`docs/PERFORMANS.md`](docs/PERFORMANS.md).

## Lisans

GNU AGPL-3.0 (bkz. `LICENSE`, `THIRD_PARTY_NOTICES.md`). Nota okuma modelleri depoya eklenmez; derlemeden önce `./scripts/homr_modelleri.sh` çalıştırılmalıdır (CI bunu otomatik yapar).

`THIRD_PARTY_NOTICES.md` ve uygulamadaki Lisanslar ekranının verisi `scripts/lisans_uret.py` ile üretilir (Gradle
bağımlılık ağacı ve `web/package-lock.json`). Yeni bir bağımlılık ekleyince `python3 scripts/lisans_uret.py --gradle`
çalıştır; bildirim güncel değilse uyum kontrolü kırmızı olur.

## Yapı

| Modül | İçerik |
| --- | --- |
| `core/` | Kotlin Multiplatform (JVM + JS). Ortak: nota modeli, YIN perde algılama, puanlama, sentezleyici, Koro Paketi biçimi, MusicXML yazıcı, nota düzeltme işlemleri. Yalnız JVM: MusicXML okuyucu, OMR (homr), Basic Pitch, nota–kayıt hizalama. |
| `app/` | Android: ses motoru (`AudioTrack` + `AudioRecord`), Jetpack Compose arayüzü, eser kitaplığı, Eser Hazırla akışı, düzeltme ekranı, paket ve sonuç kartı paylaşımı. |
| `web/` | Web oynatıcı (PWA): TypeScript + Vite, Web Audio + AudioWorklet; Kotlin/JS çekirdeğini kullanır. Playwright testleri `web/tests`. |
| `docs/` | Kararlar, paket biçimi, OMR araştırması, cihaz kontrol listesi, kılavuzlar. İlerleme: `PROGRESS.md`. |

Ses ve görüntü aynı saatten beslenir (AudioTrack oynatma kafası); mikrofon ölçümleri bu saate göre zaman damgası alır.

## Derleme

```sh
scripts/uyum_kontrol.sh               # uyum kontrolü (gönderimden önce kanca da çalıştırır)
./gradlew :core:jvmTest :core:jsTest   # çekirdek testleri (JVM ve JavaScript)
./gradlew :app:assembleDebug           # app/build/outputs/apk/debug/app-debug.apk
./gradlew :core:webCekirdek            # Kotlin/JS çekirdeğini web/src/cekirdek'e kopyalar
cd web && npm ci && npm run build && npm run test:e2e   # web oynatıcı + uçtan uca testler
```

GitHub Actions her gönderimde önce uyum kontrolünü (`scripts/uyum_kontrol.sh`: telif, gizlilik, maliyet, lisans, metin, erişilebilirlik, süreç, iddia; ayrıntı [`docs/UYUM.md`](docs/UYUM.md)) çalıştırır. Uyum kontrolü yeşil değilse APK üretilmez. Ardından çekirdek testleri (JVM ve JS), Android lint, web derlemesi ve Playwright testleri (erişilebilirlik ve güvenlik testleri dahil) çalışır.

- `main`'de web oynatıcı GitHub Pages'e yayımlanır ve yayından sonra duman testiyle denetlenir; imzalı APK GitHub sürümü olarak çıkar.
- Çalışma dallarında (`ccr-*`) imzalı APK "önizleme" sürümü olarak çıkar.
- İmza için `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` gizli anahtarları gerekir; yoksa yalnız deneme APK'sı üretilir.
- `main` korumalıdır: değişiklik yalnız PR ile ve `uyum` ile `build` kontrolleri yeşilken girer.

Gerçek eserlerle ölçüm (yerelde, `testdata-ozel/` ile): `scripts/tam_olcum.sh`. Sonuç `docs/olcumler/son.json`'a yazılır, `PROGRESS.md`'deki tablo oradan üretilir; bir ölçüt gerilerse betik hata verir.
