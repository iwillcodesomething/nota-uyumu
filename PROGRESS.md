# PROGRESS — Koro v1

> Bu dosya, hiç bağlamı olmayan yeni bir oturumun kaldığı yerden devam edebilmesi için yazılır.
> Görev tanımı: `docs/GOREV.md` (Ekrem'in verdiği prompt). Kararlar: `docs/KARARLAR.md`. Denetim: `docs/DENETIM.md`.

## Çalışma dalı

- Bu ortamda yalnızca **`ccr-c625953d-t56843`** dalına push yetkisi var (prompt `koro-v1` diyordu; bkz. KARARLAR K-002).
- `main`'e doğrudan push yapılmaz, force-push yapılmaz. Milestone'lar PR ile birleştirilir.
- CI (`.github/workflows/android.yml`) bu dalda da çalışır.

## Definition of Done (v1)

- [ ] 1. `pdf-okuma` incelendi ve `main`'e birleşti; CI yeşil. *(Birleşme PR #3 ile yapılmıştı; CI homr modeli 404 yüzünden kırmızıydı → düzeltildi, yeşil doğrulaması bekleniyor.)*
- [ ] 2. Ekrem S25+'ta PDF + parti seslerinden 10 dk içinde doğrulanmış Koro Paketi üretebiliyor; düzeltme ekranı çalışıyor; MusicXML dışa aktarılıyor.
- [ ] 3. Android'de korist paketi WhatsApp'tan açıyor, dinliyor, söylüyor, puan alıyor, sonuç kartını paylaşıyor.
- [ ] 4. iPhone Safari'de web oynatıcı: aç, dinle, söyle, puan, zor ölçüler, sonuç kartı; çevrimdışı; ana ekrana eklenebiliyor.
- [ ] 5. Testler: core JVM + web hedefi; Playwright e2e (paket açma, dinleme, sahte mikrofonla söyleme ve puan); paket gidiş-dönüş testi.
- [ ] 6. Yayın: CI imzalı APK'yı GitHub sürümü yapıyor (ya da Ekrem'e talimat); web oynatıcı GitHub Pages'te HTTPS.
- [ ] 7. Belgeler: `docs/EKREM-KILAVUZU.md`, `docs/KORISTLER-ICIN.md`, `README.md`.

## Milestone'lar

| # | Milestone | Durum |
|---|-----------|-------|
| M0 | Denetim, PROGRESS, CI onarımı | ✔ (CI'de çekirdek + APK yeşil) |
| M1 | OMR araştırması ve ölçümler (`docs/OMR-ARASTIRMA.md`) | **aktif**: `omr-olcum.yml` koşuyor |
| M2 | Koro Paketi biçimi + core kodlayıcı + gidiş-dönüş testi | ✔ (`PaketTest`, `CommonCoreTest`) |
| M3 | Android: paket dışa/içe aktarma, `.nuk` intent filtresi | ✔ kod + CI derlemesi; cihazda denenmedi |
| M4 | Android: düzeltme ekranı + Eser Hazırla + MusicXML dışa aktarma | ✔ kod + CI derlemesi; cihazda denenmedi |
| M5 | Android: "Sonucumu şefe gönder" kartı | ✔ kod + CI derlemesi |
| M6 | core → KMP (jvm + js) | ✔ JVM ve JS testleri CI'de geçti |
| M7 | Web oynatıcı + Playwright + Pages | **aktif**: TS derleme hatası (Kotlin/JS tanımlarında metotlar görünmüyor) |
| M8 | Cihaz listesi, belgeler, DoD, son rapor | belgeler yazıldı; DoD doğrulaması bekliyor |

## Tamamlananlar

- Repo ve dallar tarandı. `pdf-okuma` zaten `main`'e birleşmiş (PR #3).
- CI onarımı: homr 566 modelleri upstream'den kalkınca yayımlanmış APK'dan SHA-256 doğrulamasıyla alınıyor.
- Paket biçimi (`core/src/commonMain/.../paket`), MusicXML yazıcı, nota düzeltme işlemleri (`edit/ScoreEditor`), kayıt desteği (`ScoreAligner.noteHints`, `ActivationStore`).
- Android: `Library.importPackage/exportPackage/exportMusicXml/saveEdited`, `AacEncoder`, `EditScreen`, `ShareCard`, Eser Hazırla bandı, paylaşım penceresi, manifest filtreleri, gizlilik notu.
- KMP: `core` → commonMain/jvmMain/jsMain; web cephesi `WebCore.kt`; ortak testler.
- Web: `web/` (Vite + TS), IndexedDB, fflate, AudioWorklet mikrofon, sonuç kartı, el yazımı service worker, manifest + simgeler, Playwright testleri.
- Belgeler: KARARLAR, PAKET-BICIMI, DENETIM, CIHAZ-KONTROL, SKILLS, SONRAKI-ADIMLAR, EKREM-KILAVUZU, KORISTLER-ICIN, README.

## Sıradaki 3 somut adım

1. Web TS hatasını çöz (CI günlüğündeki `src/cekirdek/*.d.mts` çıktısına bak), Playwright testlerini CI'de yeşile çek.
2. `omr-olcum.yml` sonuçlarıyla `docs/OMR-ARASTIRMA.md`'yi yaz.
3. `main`'e PR aç, CI yeşilse birleştir; GitHub Pages'i "GitHub Actions" kaynağıyla etkinleştir; Pages adresini doğrula.

## Açık sorunlar / ENGEL

- **ENGEL (geçici):** Bu bulut oturumunda Maven Central (repo.maven.apache.org) Cloudflare hız sınırına takıldı (404 + `retry-after`). Yerel Gradle derlemesi yeni bağımlılık indiremiyor; doğrulama GitHub Actions üzerinden yapılıyor.
- **ENGEL:** GitHub Actions artifact'ları (`*.blob.core.windows.net`) bu oturumdan indirilemiyor (ağ politikası). CI çıktıları günlükten okunuyor.
- Android SDK bu oturumda `/opt/android-sdk` altına kuruldu (`local.properties` git'e girmez). Yeni oturumda yeniden kurmak gerekir (bkz. `docs/KARARLAR.md` K-003).

## EKREM'İN KARARI GEREKİYOR

- (Henüz yok.)
