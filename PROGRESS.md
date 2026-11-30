# PROGRESS — Koro v1

> Bu dosya, hiç bağlamı olmayan yeni bir oturumun kaldığı yerden devam edebilmesi için yazılır.
> Görev tanımı: `docs/GOREV.md` (Ekrem'in verdiği prompt). Kararlar: `docs/KARARLAR.md`. Denetim: `docs/DENETIM.md`.

## Çalışma dalı

- Bu ortamda yalnızca **`ccr-c625953d-t56843`** dalına push yetkisi var (prompt `koro-v1` diyordu; bkz. KARARLAR K-002).
- `main`'e doğrudan push yapılmaz, force-push yapılmaz. Milestone'lar PR ile birleştirilir.
- CI (`.github/workflows/android.yml`) bu dalda da çalışır.

## Definition of Done (v1) — durum 30.11.2026, 12:15 UTC

- [x] 1. `pdf-okuma` incelendi ve `main`'de (PR #1–#3); CI onarıldı; `main` CI yeşil (PR #4 birleşmesi, çalışma "Test ve APK" success).
- [ ] 2. Ekrem S25+'ta 10 dk içinde paket üretiyor — **kod hazır ve derleniyor; gerçek cihazda denenmedi** (`docs/CIHAZ-KONTROL.md` A bölümü).
- [ ] 3. Android korist akışı (WhatsApp'tan aç, dinle, söyle, kart paylaş) — **kod hazır; gerçek cihazda denenmedi** (B bölümü).
- [ ] 4. iPhone Safari web oynatıcı — **kod hazır, Chromium'da masaüstü + telefon görünümünde 12/12 test geçiyor; Pages açılmadığı için canlı değil, iPhone'da denenmedi** (C bölümü).
- [x] 5. Testler: core JVM + JS (`:core:jvmTest`, `:core:jsTest`); Playwright e2e (paket açma, dinleme, sahte mikrofonla doğru/yanlış söyleyiş ve puan, sonuç kartı, çevrimdışı); paket gidiş-dönüş (`PaketTest`, `CommonCoreTest`, `OrnekPaketTest`, e2e).
- [ ] 6. Yayın: imzalı APK ✔ (https://github.com/iwillcodesomething/nota-uyumu/releases/tag/v2.2.38); web oynatıcı ✘ — **Ekrem'in Pages ayarını açması gerekiyor** (aşağıda).
- [x] 7. Belgeler: `docs/EKREM-KILAVUZU.md`, `docs/KORISTLER-ICIN.md`, `README.md`.

Kalan maddelerin hepsi bu oturumun yapamayacağı işlere bağlı: depo ayarı (Pages) ve gerçek cihaz denemesi.

## Milestone'lar

| # | Milestone | Durum |
|---|-----------|-------|
| M0 | Denetim, PROGRESS, CI onarımı | ✔ (CI'de çekirdek + APK yeşil) |
| M1 | OMR araştırması ve ölçümler (`docs/OMR-ARASTIRMA.md`) | ✔ (oemer: 3 denemede çalışmadı → ENGEL) |
| M2 | Koro Paketi biçimi + core kodlayıcı + gidiş-dönüş testi | ✔ (`PaketTest`, `CommonCoreTest`) |
| M3 | Android: paket dışa/içe aktarma, `.nuk` intent filtresi | ✔ kod + CI derlemesi; cihazda denenmedi |
| M4 | Android: düzeltme ekranı + Eser Hazırla + MusicXML dışa aktarma | ✔ kod + CI derlemesi; cihazda denenmedi |
| M5 | Android: "Sonucumu şefe gönder" kartı | ✔ kod + CI derlemesi |
| M6 | core → KMP (jvm + js) | ✔ JVM ve JS testleri CI'de geçti |
| M7 | Web oynatıcı + Playwright + Pages | ✔ 12/12 e2e CI'de yeşil; Pages Ekrem'in ayarını bekliyor |
| M8 | Cihaz listesi, belgeler, DoD, son rapor | ✔ DoD doğrulandı; kalanlar Ekrem'e bağlı |

## Tamamlananlar

- Repo ve dallar tarandı. `pdf-okuma` zaten `main`'e birleşmiş (PR #3).
- CI onarımı: homr 566 modelleri upstream'den kalkınca yayımlanmış APK'dan SHA-256 doğrulamasıyla alınıyor.
- Paket biçimi (`core/src/commonMain/.../paket`), MusicXML yazıcı, nota düzeltme işlemleri (`edit/ScoreEditor`), kayıt desteği (`ScoreAligner.noteHints`, `ActivationStore`).
- Android: `Library.importPackage/exportPackage/exportMusicXml/saveEdited`, `AacEncoder`, `EditScreen`, `ShareCard`, Eser Hazırla bandı, paylaşım penceresi, manifest filtreleri, gizlilik notu.
- KMP: `core` → commonMain/jvmMain/jsMain; web cephesi `WebCore.kt`; ortak testler.
- Web: `web/` (Vite + TS), IndexedDB, fflate, AudioWorklet mikrofon, sonuç kartı, el yazımı service worker, manifest + simgeler, Playwright testleri.
- Belgeler: KARARLAR, PAKET-BICIMI, DENETIM, CIHAZ-KONTROL, SKILLS, SONRAKI-ADIMLAR, EKREM-KILAVUZU, KORISTLER-ICIN, README.

## Sıradaki 3 somut adım

1. ✔ PR #4 birleşti, v2.2.38 yayımlandı. Pages ayarı açılınca: Actions → son "Test ve APK" (main) → Re-run all jobs; adresi doğrula.
2. Ekrem Pages'i açınca `https://iwillcodesomething.github.io/nota-uyumu/` adresini doğrula (CI'deki `pages` işini yeniden çalıştır).
3. Ekrem'in cihaz kontrol listesi (`docs/CIHAZ-KONTROL.md`) sonuçlarına göre düzeltmeler.

## Açık sorunlar / ENGEL

- **ENGEL (geçici):** Bu bulut oturumunda Maven Central (repo.maven.apache.org) Cloudflare hız sınırına takıldı (404 + `retry-after`). Yerel Gradle derlemesi yeni bağımlılık indiremiyor; doğrulama GitHub Actions üzerinden yapılıyor.
- **ENGEL (oemer):** oemer güncel onnxruntime, eski onnxruntime ve Keras 3 ile çalışmadı (3 deneme, `docs/OMR-ARASTIRMA.md` §1). Ölçüm dışı; v1 kararını etkilemiyor.
- **ENGEL:** GitHub Actions artifact'ları (`*.blob.core.windows.net`) bu oturumdan indirilemiyor (ağ politikası). CI çıktıları günlükten okunuyor.
- Android SDK bu oturumda `/opt/android-sdk` altına kuruldu (`local.properties` git'e girmez). Yeni oturumda yeniden kurmak gerekir (bkz. `docs/KARARLAR.md` K-003).

## EKREM'İN YAPMASI GEREKENLER (karar değil, tek tıklık ayar)

1. **GitHub Pages'i aç:** GitHub'da depo → **Settings** → soldan **Pages** → "Build and deployment" altında **Source: GitHub Actions** seç. (Bu oturum bu ayarı değiştiremiyor; API yolu kapalı.) Sonra **Actions** → son "Test ve APK" çalışması → **Re-run all jobs**. Adres: https://iwillcodesomething.github.io/nota-uyumu/
2. Cihaz kontrol listesini (`docs/CIHAZ-KONTROL.md`) S25+ ve bir iPhone'da doldur.

## EKREM'İN KARARI GEREKİYOR

- (Yok.)
