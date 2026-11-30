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
| M0 | Denetim, PROGRESS, CI onarımı | **aktif** |
| M1 | OMR araştırması ve ölçümler (`docs/OMR-ARASTIRMA.md`) | bekliyor |
| M2 | Koro Paketi biçimi (`docs/PAKET-BICIMI.md`) + core kodlayıcı + gidiş-dönüş testi | bekliyor |
| M3 | Android: paket dışa/içe aktarma, `.nuk` intent filtresi | bekliyor |
| M4 | Android: nota düzeltme ekranı + Eser Hazırla akışı + MusicXML dışa aktarma | bekliyor |
| M5 | Android: "Sonucumu şefe gönder" kartı | bekliyor |
| M6 | core → Kotlin Multiplatform (jvm + js) | bekliyor |
| M7 | Web oynatıcı (PWA) + Playwright + GitHub Pages | bekliyor |
| M8 | Cihaz kontrol listesi, belgeler, DoD doğrulaması, son rapor | bekliyor |

## Tamamlananlar

- Repo ve dallar tarandı. `pdf-okuma` (59ac78e) zaten `main`'e birleşmiş (PR #3, 0b5d4de).
- CI kırılma nedeni bulundu: homr 566 modeli upstream'den kaldırılmış (404). `scripts/homr_modelleri.sh` artık yayımlanmış v2.2.15 APK'sından aynı dosyaları alıyor ve SHA-256 ile doğruluyor.

## Sıradaki 3 somut adım

1. CI'nin bu dalda yeşil olduğunu doğrula (`gh api repos/iwillcodesomething/nota-uyumu/actions/runs?branch=ccr-c625953d-t56843`).
2. `docs/PAKET-BICIMI.md` + `core` içinde `ScoreJson` / `KoroPaketi` kodlayıcı ve gidiş-dönüş testi.
3. Web oynatıcı iskeleti (`web/`, Vite + TS) ve KMP taşıma.

## Açık sorunlar / ENGEL

- **ENGEL (geçici):** Bu bulut oturumunda Maven Central (repo.maven.apache.org) Cloudflare hız sınırına takıldı (404 + `retry-after`). Yerel Gradle derlemesi yeni bağımlılık indiremiyor; doğrulama GitHub Actions üzerinden yapılıyor.
- Android SDK bu oturumda `/opt/android-sdk` altına kuruldu (`local.properties` git'e girmez). Yeni oturumda yeniden kurmak gerekir (bkz. `docs/KARARLAR.md` K-003).

## EKREM'İN KARARI GEREKİYOR

- (Henüz yok.)
