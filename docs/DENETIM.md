# Denetim — 30 Kasım 2026

Kapsam: `main` (0b5d4de), `pdf-okuma` (59ac78e), CI geçmişi, yayımlanmış sürümler.

## Özet

Kod tabanı sağlam ve gerçek koro verisiyle ayarlanmış. `pdf-okuma` dalı **zaten `main`'e birleştirilmiş** (PR #1, #2, #3; son birleşme 0b5d4de). `main`'in `pdf-okuma`'dan eksiği yok (`git log main..origin/pdf-okuma` boş).

CI ise 30 Kasım'dan beri **kırmızı**. Neden kodda değil: homr projesi 617 numaralı yeni modele geçip 566 model dosyalarını sürüm sayfasından kaldırmış; CI'nin model önbelleği de süresi dolunca boşalmış ve indirme 404 vermiş.

## Ne çalışıyor

| Alan | Durum | Kanıt |
|------|-------|-------|
| MusicXML okuma (`MusicXmlParser`) | Çalışıyor | `MusicXmlParserTest`, CI 21 Kasım yeşil |
| YIN perde algılama, puanlama, sentez | Çalışıyor | `AudioCoreTest` |
| Nota–kayıt hizalama (`ScoreAligner`) | Çalışıyor | `AlignLogicTest`, commit mesajlarında gerçek eser ölçümleri |
| OMR (homr 566 ONNX + `StaffFinder`) | Çalışıyor | `OmrModelTest`, Verovio koro sayfaları, emülatör testi (`UcuncuUcTest`) |
| Kayıttan nota (Basic Pitch + `VoiceTracker`) | Çalışıyor | `TranscribeLogicTest` |
| Android uygulaması | Çalışıyor | v2.2.15 imzalı APK yayımlanmış; emülatör testi 21 Kasım yeşil |
| İmzalı sürüm | Çalışıyor | `KEYSTORE_*` gizli anahtarları tanımlı (v2.2.15 ve deneme.19 imzalı) |

## Ne bozuk

1. **CI 404 (düzeltildi):** `scripts/homr_modelleri.sh` artık upstream'de dosya yoksa v2.2.15 APK'sından aynı modelleri alıyor ve hem zip hem `.onnx` SHA-256'larını doğruluyor (bkz. KARARLAR K-001).
2. **Cihaz testi iş akışı yalnızca `pdf-okuma` dalında tetikleniyor.** `main` üzerinde emülatör testi koşmuyor; elle `workflow_dispatch` gerekiyor.

## Teknik borçlar

| # | Borç | Etki | Plan |
|---|------|------|------|
| T1 | homr 566 modeli upstream'de artık yok; 617 modeli farklı sözlük kullanıyor (`tokenizer_rhythm/pitch/lift/note.json`, bizdeki `vocab.json` ise `rhythm/pitch/lift/articulation/slur`) | Model yükseltmesi kod değişikliği ister | M1'de ölç; kazanç varsa taşı |
| T2 | `MusicXmlParser` JVM DOM'una (`javax.xml`) bağlı | Kotlin/JS'e doğrudan taşınamaz | Web yalnızca paket JSON'u okur; parser `jvmMain`'de kalır (K-005) |
| T3 | Eser saklama biçimi `Library` içinde, Android `org.json` ile yazılmış | Paket biçimi ve web için ortak kodlayıcı gerekli | `core`'a platformdan bağımsız JSON kodlayıcı (M2) |
| T4 | Kitaplık özetleri `SharedPreferences` içinde tek JSON dizisi | Çok eserde yavaşlar; şimdilik yeterli | Dokunulmadı |
| T5 | Nota düzeltme arayüzü yok | OMR hataları elle düzeltilemiyor | M4 |
| T6 | Paylaşım biçimi yok, iOS desteği yok | Koroda yaygın kullanım engelli | M2–M7 |
| T7 | Sürüm etiketleri `v2.2.<run_number>`; `versionCode` sabit 220 | Play Store'a gidilirse sorun; yan yükleme için sorun değil | `SONRAKI-ADIMLAR.md` |

## Test çalıştırma notu

Bu bulut oturumunda Android SDK `dl.google.com`'dan kuruldu. Maven Central ilk denemelerde Cloudflare hız sınırına takıldı; bu yüzden ilk doğrulama GitHub Actions üzerinden yapıldı.
