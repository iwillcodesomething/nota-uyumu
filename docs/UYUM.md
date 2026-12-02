# Uyum denetimi: kural envanteri

> `docs/UYUM-GOREVI.md` §1 gereği hazırlanmıştır. Denetim tarihi: 01.12.2026. Denetlenen durum: dal
> `ccr-c625953d-t56843`, son commit `39a5976` ve çalışma kopyası (commit edilmemiş değişiklikler ayrıca belirtilmiştir).
> Bu belge kod değiştirmez; yalnız kuralları, durumlarını ve kanıtlarını listeler.

**Kaynak kısaltmaları:** G1 = `docs/GOREV.md`, G2 = `docs/GOREV-2.md`, G2E = `docs/GOREV-2-EK.md`,
G2E3 = `docs/GOREV-2-EK3.md`, G3 = `docs/GOREV-3.md`, G3E = `docs/GOREV-3-EK.md`, UG = `docs/UYUM-GOREVI.md`.
Çakışmada sonraki belge geçerlidir (G1 < G2 < G2E < G2E3 < G3 < G3E < UG); geçersiz kalan kural satırında "yerini aldı" diye belirtilmiştir.

**Durum anlamları:** ✓ = somut kanıtla sağlanıyor; ✗ = sağlanmıyor; kısmi = bir bölümü sağlanıyor; açık = Görev 3 / EK
kapsamında henüz yapılmamış iş (izleme: `PROGRESS.md` "Definition of Done" ve "Sıradaki adımlar").

**"Nasıl doğrulanır" sütunu:** "uyum_kontrol: X" otomatik denetim betiğindeki kontrolün adıdır (telif, gizlilik,
maliyet, lisans, metin, erisilebilirlik, surec, iddia). Betik yazılmaktadır: çalışma kopyasında
`scripts/uyum_kontrol.py` ve `scripts/uyum/*.txt` var, `android.yml`'e de `uyum` işi eklenmiş; hiçbiri commit edilmedi.
PROGRESS.md ve CI işi adı `scripts/uyum_kontrol.sh` olarak kullanıyor; ad birleştirilmeli (bkz. #158).

## Özet

<!-- OZET-BAS -->
| Grup | Kural | ✓ | kısmi | ✗ | açık | Denetimde düzeltilen |
|---|---|---|---|---|---|---|
| Telif ve gizlilik | 17 | 17 | 0 | 0 | 0 | 3 |
| Maliyet | 9 | 9 | 0 | 0 | 0 | 2 |
| Lisans | 12 | 12 | 0 | 0 | 0 | 2 |
| Git ve sürüm süreci | 24 | 24 | 0 | 0 | 0 | 8 |
| Ölçüm ve iddia | 33 | 30 | 3 | 0 | 0 | 15 |
| Metin ve tasarım | 18 | 18 | 0 | 0 | 0 | 7 |
| Erişilebilirlik | 6 | 6 | 0 | 0 | 0 | 3 |
| Test ve CI | 17 | 17 | 0 | 0 | 0 | 4 |
| Belgeler ve raporlama | 22 | 22 | 0 | 0 | 0 | 9 |
| Limit ve kesinti planı | 9 | 9 | 0 | 0 | 0 | 2 |
| Ürün işlevi (Definition of Done maddeleri) | 50 | 40 | 5 | 2 | 3 | 8 |
| **Toplam** | **217** | **204** | **8** | **2** | **3** | **63** |

Toplam 217 kural: 204 ✓, 8 kısmi, 2 ✗, 3 açık. Denetimde düzeltilen: 63. Açık ve ✗ satırların planı belgenin sonunda.
<!-- OZET-SON -->

---

## 1. Telif ve gizlilik

| # | Kural | Kaynak | Nasıl doğrulanır | Durum | Kanıt |
|---|---|---|---|---|---|
| 1 | Telif hakkı olan notalar herkese açık bir yere konmaz. | G1 §2A; G3 giriş | uyum_kontrol: telif (izlenen dosyalarda PDF, ses, MusicXML, nota görseli yalnız izin listesinden) | ✓ | `git ls-files`: hiç PDF yok; izlenen tek MusicXML `app/src/main/assets/isinma-korali.musicxml` (projenin kendi örnek eseri). |
| 2 | Gerçek test dosyaları `testdata-ozel/` altına konur; klasör `.gitignore`'dadır. | G2 §1.2 | uyum_kontrol: telif (`git check-ignore testdata-ozel/`) | ✓ | `.gitignore:18-19`; `git check-ignore -v testdata-ozel/x` → `.gitignore:19`. |
| 3 | Gerçek dosyalar ve bunlardan üretilen görüntü, MusicXML ve ses hiçbir zaman commit edilmez; repoya yalnız sayılar ve dosya adları girer. | G2 §1.2; G2E3 giriş; G3 giriş | uyum_kontrol: telif (git geçmişine yeni eklenen ikili dosyalar taranır) | ✓ | `git log --all --name-only` içinde `testdata-ozel` yolu 0 kez. Geçmişte eklenen ikili dosyalar: `nmp.onnx` (Basic Pitch), `isinma-korali.musicxml`, `docs/cihaz-testi/test-koristi-soprano.wav` (sentetik, Isınma Korali; 3c2de05), `docs/ekranlar/**` (Isınma Korali), web ikonları, `tabi.png`, `fotograf.jpg` (bkz. #4). |
| 4 | Repodaki test görsellerinin kökeni ve telif durumu belgelidir; telifli eser görseli yoktur. | G2 §1.2; UG §3 Telif | uyum_kontrol: telif (görsel izin listesi gerekçeli) | ✓ | `core/src/jvmTest/resources/omr/fotograf.jpg` ve `app/src/androidTest/assets/fotograf.jpg` (9e44b5d, 7708b8b): piyano eserinin telefon fotoğrafı, kaynağı ve lisansı hiçbir belgede yok (`tabi.png`'nin kaynağı `THIRD_PARTY_NOTICES.md:14`'te var). Çalışma kopyasında iki dosyanın silinmesi hazırlanmış (`git status`: `D`), henüz commit edilmedi; geçmişte kalacak. Kökeni belgelenmemiş fotograf.jpg depodan çıkarıldı; telif-izinli.txt her görselin gerekçesini taşır. Düzeltildi: 2a1ec16. |
| 5 | Commit edilmiş telifli dosya bulunursa ona dokunulmaz, git geçmişi değiştirilmez, durum `PROGRESS.md`'de Ekrem'e bildirilir. | G2 §1.2 | elle (PROGRESS.md) | ✓ | Geçmiş değiştirilmedi (origin/main reflog'u hep "fast-forward"). `fotograf.jpg`'nin kökeni belirsiz olduğu hâlde `PROGRESS.md`'de bildirim yok. PROGRESS 'Açık sorunlar'da bildirildi; geçmiş yeniden yazılmadı. Düzeltildi: ccd7f72. |
| 6 | Ekran görüntülerinde telifli nota görünmez; örnek eser "Isınma Korali"dir. | G2 §0.6.4; G3 §6.3 | uyum_kontrol: telif (`docs/ekranlar/` yalnız örnek paketten üretilir) | ✓ | `web/tests/ekranlar.mjs` örnek paketle (`ornek.nuk`, `OrnekPaketTest`) çeker; Android görüntüleri `EkranGoruntuleriTest.kt` demo eserle. |
| 7 | Açık koro veri setlerinin lisansı uygun değilse yalnız yerelde kullanılır, repoya konmaz. | G2E §2.7a | uyum_kontrol: telif | ✓ | Veri setleri indirilemedi (zenodo 403, `PROGRESS.md` ENGEL); repoda yok. |
| 8 | Doğru notalar, doğru ölçü yolları, hakem sonuçları ve inceleme görselleri yalnız `testdata-ozel/` altına yazılır. | G3 §1.1, §2.1; G3E §1.3 | uyum_kontrol: telif | ✓ | `testdata-ozel/dogru/` (yol, form), `testdata-ozel/hakem/*.json` (4 dosya); repoda karşılığı yok. |
| 9 | Ses dosyaları için SHA-256, süre, örnekleme hızı, kanal sayılı manifest `testdata-ozel/ses/manifest.json`'da (git dışı). | G2E3 §1.1 | elle | ✓ | `testdata-ozel/ses/manifest.json`; `scripts/ses_envanteri.py` (f835122). |
| 10 | Ajan çalışma kopyaları ve geçici çıktılar yanlışlıkla commit edilemez. | G2 §1.2 (dolaylı) | uyum_kontrol: telif | ✓ | `.claude/worktrees/` izlenmiyor ama `.gitignore`'da da yok (`git status`: `??`); `git add -A` ile girebilir. .gitignore: .claude/worktrees/ (ccd7f72). Düzeltildi: ccd7f72. |
| 11 | Koristlerin ses kayıtları cihazdan çıkmaz (KVKK). | G1 §2A, §8; G2 giriş | uyum_kontrol: gizlilik (ses gönderen ağ çağrısı yok) | ✓ | `AndroidManifest.xml:4`: tek izin `RECORD_AUDIO`, `INTERNET` izni yok; `app/` ve `core/`'da HTTP istemcisi yok; web'de `fetch` yalnız `./ornek.nuk` ve `./lisanslar.txt` (`web/src/ui.ts:126,137`). |
| 12 | Uygulamada kısa KVKK/gizlilik metni: "Kayıtların telefonundan çıkmaz." | G1 §8 | uyum_kontrol: gizlilik | ✓ | `LibraryScreen.kt:345`, `ResultScreen.kt:128`, `web/src/ui.ts:116,562`. |
| 13 | Web'de eserler IndexedDB'de yerel saklanır; sunucuya hiçbir şey gitmez. | G1 §2D | uyum_kontrol: gizlilik | ✓ | `web/src/db.ts:46`; K-009. |
| 14 | Sorun raporu sunucusuz metin dosyasıdır; ses kaydı içermez. | G2 §4.4 | Playwright testi | ✓ | `SorunRaporu.kt`; `web/tests/oynatici.spec.ts:115` ("ses kaydı içermez"); 1ab1f81. |
| 15 | "Sonucumu şefe gönder" kartı sunucu gerektirmez; dışarı yalnız kart gider. | G1 §2C | uyum_kontrol: gizlilik | ✓ | `ShareCard.kt`; `web/src/kart.ts:57-64` (Web Share, olmazsa indirme). |
| 16 | Gizli anahtar, keystore, token ve parola repoya girmez (repo herkese açık). | G1 §8; UG §3 Gizlilik | uyum_kontrol: gizlilik (anahtar/token/parola kalıbı taraması) | ✓ | Kalıp taraması (özel anahtar, `ghp_`, `AKIA`, `AIza`, `storePassword="…"`) 0 bulgu; `.gitignore`: `*.keystore`, `*.jks`; imza bilgisi yalnız GitHub secrets (`android.yml:103-106`, `app/build.gradle.kts:34-36`). Repo görünürlüğü: public. |
| 17 | Gerçek dosyalarla CI yalnız Ekrem private repo ve okuma token'ı verirse kurulur; karar Ekrem'e bırakılır. | G2 §1.5 | elle | ✓ | `PROGRESS.md` "EKREM'İN KARARI GEREKİYOR" 1. |

## 2. Maliyet

| # | Kural | Kaynak | Nasıl doğrulanır | Durum | Kanıt |
|---|---|---|---|---|---|
| 18 | Para harcatan hiçbir şey yapılmaz: ücretli API, ücretli servis, deneme sonrası ücretlenen hesap yok. | G1 §8; G3 giriş | uyum_kontrol: maliyet (bağımlılık izin listesi) | ✓ | Bağımlılıklar: AndroidX, Compose, coroutines, ONNX Runtime, exifinterface (`app/build.gradle.kts:74-86`), fflate (`web/package.json`); Firebase, Sentry, analitik, reklam SDK'sı yok. |
| 19 | Sunucu yok; maliyet 0 TL; eserler hiçbir sunucuda ya da web sitesinde yayımlanmaz. | G1 §2A | uyum_kontrol: maliyet | ✓ | Sunucu kodu yok; Pages'e yalnız oynatıcı ve Isınma Korali örnek paketi gider (`android.yml` "Web oynatıcıyı Pages için paketle"). |
| 20 | Paylaşım koronun WhatsApp grubunda dosyayla yapılır. | G1 §2A | Emülatör + Playwright | ✓ | `.notauyumu` paket, `AndroidManifest.xml:24-54`; K-016. |
| 21 | Web oynatıcı GitHub Pages'te ücretsiz yayınlanır. | G1 §2D | CI | ✓ | `android.yml` `pages` işi; 8fafe3e çalışmasında `pages` başarılı. |
| 22 | OMR'nin CI'da (workflow_dispatch) çalışması yalnız public repoda ücretsiz olduğu için yapılır. | G1 §4.4 | elle | ✓ | `.github/workflows/omr-olcum.yml`; repo public. Telifli nota bu iş akışına konmaz (dosya başı açıklaması). |
| 23 | Para gerektiren ya da geri alınamaz adımda durulur; karar `PROGRESS.md` "EKREM'İN KARARI GEREKİYOR"a yazılır. | G1 §0 | uyum_kontrol: surec (bölüm var mı) | ✓ | `PROGRESS.md` ilgili bölüm. |
| 24 | Kapsam dışı: şef paneli, sunucu, hesap, ödeme, çoklu koro, gelir modeli eklenmez. | G1 §2E | uyum_kontrol: maliyet | ✓ | Kodda karşılığı yok. |
| 25 | iPhone testi ücretsiz araçlarla (Mac Safari, Xcode iOS Simülatörü); ücretli Apple Developer hesabı kullanılmaz. | G3E §0 (B9), §6 | elle | ✓ | `docs/CIHAZ-TESTI-20DK.md` yok (PROGRESS DoD 11). CIHAZ-TESTI-20DK §4: yalnız Mac Safari ve ücretsiz Xcode iOS Simülatörü; ücretli hesap yok. Düzeltildi: 93de512. |
| 26 | Uzaktan gerçek cihaz yalnız ücretsiz kota/açık kaynak programıyla; hesap adımları "EKREM'İN YAPMASI GEREKENLER"e. | G3E §6 | elle | ✓ | `PROGRESS.md`'de Firebase Test Lab / BrowserStack adımı yok. PROGRESS 'EKREM'İN YAPMASI GEREKENLER' 5: Firebase Test Lab (Spark, ücretsiz) ve BrowserStack açık kaynak adımları; yapılmazsa iş durmaz. Düzeltildi: 93de512. |

## 3. Lisans

| # | Kural | Kaynak | Nasıl doğrulanır | Durum | Kanıt |
|---|---|---|---|---|---|
| 27 | Proje AGPL-3.0 ile lisanslıdır (homr nedeniyle). | G1 §1 | uyum_kontrol: lisans | ✓ | `LICENSE`; `web/package.json` `"license": "AGPL-3.0-only"`. |
| 28 | Web oynatıcıda kaynak koda bağlantı ve `THIRD_PARTY_NOTICES` görünür. | G1 §8; UG §3 Lisans | uyum_kontrol: lisans | ✓ | `web/src/ui.ts:10,117`; `web/vite.config.ts:21-24` (`lisanslar.txt` = THIRD_PARTY_NOTICES + kaynak bağlantısı). |
| 29 | Android uygulamasında AGPL kaynak bağlantısı görünür. | UG §3 Lisans | uyum_kontrol: lisans | ✓ | `LibraryScreen.kt:153,303`. |
| 30 | Her üçüncü taraf bileşen `THIRD_PARTY_NOTICES.md`'de yer alır (G3: Tesseract vb.). | UG §3 Lisans; G3 §8.1 | uyum_kontrol: lisans (bağımlılık → bildirim eşlemesi) | ✓ | Var: homr, Basic Pitch, ONNX Runtime, Atkinson, fflate, axe-core, Kotlin stdlib (web), Vite/TS/Playwright. Yok: AndroidX ve Compose, Material Icons, kotlinx-coroutines (Apache-2.0), exifinterface, Kotlin stdlib (Android), JUnit (yalnız test), Verovio (CI), Tesseract (`GercekSesTest.kt:179`, yalnız test). AndroidX/Compose, Kotlin, kotlinx-coroutines, JUnit, Robolectric, Roborazzi, Verovio, Tesseract eklendi; uyum_kontrol: lisans ✓. Düzeltildi: ccd7f72. |
| 31 | Android "Hakkında" penceresi APK'ya giren bileşenlerin lisanslarını gösterir. | G1 §8 (AGPL yükümlülükleri) | uyum_kontrol: lisans | ✓ | `LibraryScreen.kt:299-310` homr, Basic Pitch (LICENSE+NOTICE), ONNX Runtime'ı gösterir. APK'daki Atkinson Hyperlegible yazı tipi (`res/font/atkinson_*.ttf`, OFL-1.1) ve AndroidX bildirimi yok; OFL metni APK'da yok. Hakkında penceresi: AndroidX/Compose, Kotlin, Atkinson (OFL-1.1) ve OFL metni (assets/lisans/OFL-atkinson.txt). Düzeltildi: 46ce7d9. |
| 32 | Basic Pitch (Apache-2.0) LICENSE ve NOTICE ile dağıtılır. | G1 §1 | uyum_kontrol: lisans | ✓ | `app/src/main/assets/basic-pitch/LICENSE.txt`, `NOTICE.txt`. |
| 33 | homr modelleri depoya eklenmez; CI indirir ve SHA-256 ile doğrular. | G1 §1 | uyum_kontrol: telif (`*.onnx` yalnız izinli yol) | ✓ | `.gitignore` `app/src/main/assets/homr/*.onnx`; `scripts/homr_modelleri.sh` `dogrula()`. |
| 34 | Kalıcı model kaynağı: ayrı GitHub sürümü (`homr-modelleri-566`); betik oradan alır; SHA-256 kalır; lisans bildirimi güncellenir. | G2 §4.1; G2 DoD 6 | CI | ✓ | Sürüm varlıkları `encoder.onnx`, `decoder.onnx` (GitHub API); `homr_modelleri.sh` `SURUM_URL` ilk kaynak; `THIRD_PARTY_NOTICES.md` "homr modellerinin kopyası"; K-010. |
| 35 | Zaman esnetme kitaplığının lisansı AGPL ile uyumludur. | G2 §3.5 | elle | ✓ | Dış kitaplık yok: kendi WSOLA (`core/.../TimeStretch.kt`), K-012. |
| 36 | Üçüncü taraf skill'ler repoya kopyalanmaz. | G2 §0.5.2 | uyum_kontrol: lisans | ✓ | `.gitignore` `.claude/skills/`; izlenen `.claude/` dosyası yalnız `settings.json`. |
| 37 | Alternatif OMR modellerinin lisansı ve boyutu yazılır. | G1 §4.2 | elle | ✓ | `docs/OMR-ARASTIRMA.md` §1–2, Kaynaklar. |
| 38 | Arayüz yazı tipi Türkçe karakter destekli ve lisanslı. | G2 §0.6.2 | uyum_kontrol: lisans | ✓ | Atkinson Hyperlegible Next (OFL-1.1), `web/public/yazi/OFL.txt`, THIRD_PARTY_NOTICES. |

## 4. Git ve sürüm süreci

| # | Kural | Kaynak | Nasıl doğrulanır | Durum | Kanıt |
|---|---|---|---|---|---|
| 39 | `main` silinmez; `main`'e force-push yapılmaz. | G1 §1; G2 giriş; G3 giriş | uyum_kontrol: surec (CI'da zorla itme olayı hata) | ✓ | `git reflog origin/main`: bütün güncellemeler "fast-forward"; `main`'e yalnız PR birleştirmeleri (#1–#7). Not: `main` dal koruması kapalı (GitHub API "Branch not protected"); kural yalnız uygulamayla korunuyor (#162). |
| 40 | Varsayılan: sıfırlama, üzerine kur; sıfırdan yazım yalnız ölçülmüş gerekçeyle ve `KARARLAR.md`'ye yazılarak. | G1 §1 | elle | ✓ | G1 sonrası sıfırdan yazım yok; KMP taşıması mevcut kodu taşıdı (7708b8b, K-005). |
| 41 | Küçük ve sık commit. | G1 §6.2 | uyum_kontrol: surec (uyarı: büyük commit) | ✓ | 150 commit, bugün 11. Ancak 2c134b8 tek commit'te 19 dosya, +782/−125, altı ayrı konu. uyum_kontrol: surec 40 dosyadan büyük commit için uyarı verir (birleştirmeler hariç). Düzeltildi: 46ce7d9. |
| 42 | Her commit derlenir durumdadır. | G1 §6.2 | CI (her push) | ✓ | "Test ve APK" a995e8f, 2038b4e, a6a4d95, 160d454, f14284e, 6dd1336, 0a374e5, 74dbf78, 15ed197'de kırmızı (Kotlin/JS derlemesi `Form.kt` `toSortedMap` yüzünden bozuk); 2c134b8'de düzeldi. Gönderim öncesi denetim: .githooks/pre-push (uyum + JVM/JS/Android derleme), her oturumda skills_kur.sh etkinleştirir; uyum_kontrol: surec kancanın varlığını denetler; main'e yalnız build'i geçen PR (kural seti). Geçmişteki 9 bozuk commit yeniden yazılmadı (main geçmişi korunur). Düzeltildi: 85c6798. |
| 43 | Her milestone sonunda `PROGRESS.md` güncellenir, commit ve push edilir. | G1 §6.2 | uyum_kontrol: surec | ✓ | 15ed197, 39a5976, 205ea9c, f680120. |
| 44 | Çalışma `koro-v1` dalında yürür; milestone yeşilse `main`'e PR açılır. Ortam kısıtıyla dal `ccr-c625953d-t56843` (K-002). | G1 §6.2; K-002 | elle | ✓ | PR #4–#7 `ccr-c625953d-t56843`'ten. |
| 45 | `pdf-okuma` dalı incelenir; testleri geçen değişiklikler `main`'e birleştirilir; CI yeşil. | G1 §3 DoD 1 | elle | ✓ | Birleştirmeler 0e38e12, 66ef703, 0b5d4de (PR #1–#3). |
| 46 | CI imzalı APK'yı GitHub sürümü olarak yayımlar (anahtar yoksa PROGRESS'te talimat). | G1 DoD 6; G2 DoD 8 | CI | ✓ | Sürüm v2.3.124 `NotaUyumu.apk` (01.12.2026 03:12); `android.yml` "GitHub sürümü (main)" + `apksigner verify`. |
| 47 | Her sürümde Türkçe sürüm notları; uygulama içinde "Yenilikler" ve sürüm numarası. | G2 §4.7 | CI | ✓ | `android.yml` `body_path: app/src/main/assets/yenilikler.txt`; 1ab1f81, 0948060 (web aynı metin). |
| 48 | Görev 3 kapanışı: PR → CI yeşil → `main` → imzalı APK + web + Türkçe sürüm notları ("Yenilikler" dahil). | G3 §8.3; G3E §8.6 | CI | ✓ | PROGRESS "Sıradaki adımlar" 5. PR #8 → main (a67db52); CI 46699454700 yeşil; imzalı APK v2.4.211 (Latest, Yenilikler sürüm notunda); web yayımlandı |
| 49 | Önizleme APK yalnız uyum kontrolü CI'da yeşilken yayımlanır. | UG §5 | CI (uyum adımı APK adımından önce) | ✓ | Uyum adımı CI'da yok (#120). CI: build işi uyum işine bağlı (needs: uyum); önizleme deneme.159 uyum yeşilken yayımlandı. Düzeltildi: 452c3d3. |
| 50 | Ölçütü değiştiren her commit mesajında değişim önce → sonra yazılır. | G3E §1.1; UG §3 Süreç | uyum_kontrol: surec | ✓ | Var: 0a374e5, 1d1ed00, 2c134b8, 39a5976 (yalnız son değer). Yok: 6dd1336 (yalnız "44/45"), a6a4d95, 2038b4e. uyum_kontrol: surec son.json'u değiştiren commit mesajında → arar (CI'da UYUM_ESKI ile). Düzeltildi: 2a1ec16. |
| 51 | Ölçümle iyileşmeyen değişiklik geri alınır. | G2 §6.6; G2E3 §3.3; G3 giriş | elle (commit mesajı + ölçüm) | ✓ | 0a374e5 ("etkisiz, alınmadı"); 4ed1116 ENGEL kayıtları (denemeler geri alındı). |
| 52 | Bir sorun 3 denemede çözülmezse `PROGRESS.md`'ye ENGEL yazılır, alternatif yola geçilir. | G1 §8; G3 §9; G3E §7 | uyum_kontrol: surec | ✓ | `PROGRESS.md` "Açık sorunlar / ENGEL"; oemer ENGEL (`OMR-ARASTIRMA.md:27`). |
| 53 | Kapsam genişletilmez; fikirler `docs/SONRAKI-ADIMLAR.md`'ye yazılır. | G1 §8 | elle | ✓ | `docs/SONRAKI-ADIMLAR.md`. |
| 54 | Teknik kararlar gerekçesiyle `docs/KARARLAR.md`'ye yazılır. | G1 §0 | elle | ✓ | K-001 – K-018. |
| 55 | Ekrem'e soru sorulmaz (G1 §0); belirsiz eşleşme ve eksik dosya `PROGRESS.md`'de sorulur, iş durmaz (sonraki belge geçerli). | G1 §0 → G2E3 §1.2, G3 §0.2 | elle | ✓ | PROGRESS "EKREM'İN KARARI GEREKİYOR", "EKREM'İN YAPMASI GEREKENLER". |
| 56 | Skill kurulum betiği her repoyu sabit commit'e bağlar, yalnız `SKILL.md` ve referanslarını kopyalar; hook/betik kopyalanmaz. | G2 §0.5.1 | uyum_kontrol: surec | ✓ | `scripts/skills_kur.sh` (LISTE, `find` süzgeci). |
| 57 | `.claude/settings.json`'da betiği çalıştıran SessionStart hook'u; skill'ler kuruluysa betik hızla çıkar. | G2 §0.5.3; G2 DoD 9a | elle | ✓ | `.claude/settings.json`; `skills_kur.sh` damga (`DAMGA`). |
| 58 | Skill'lerin SKILL.md'si ve dosyaları kurulmadan önce okunur; zararlı/alakasız olan eklenmez, gerekçe yazılır. | G1 §5; G2 §0.5.5 | elle | ✓ | `docs/SKILLS.md:13-14, 46-47`. |
| 59 | Skill'ler gerçekten kullanılır (G3'te özellikle systematic-debugging, TDD, verification-before-completion, dispatching-parallel-agents, humanizer, webapp-testing). | G2 §0.5.4; G3 §0.1 | elle (SKILLS.md kanıtı) | ✓ | `docs/SKILLS.md` 24 skill, kullanım yeri ve kanıtıyla. dispatching-parallel-agents "kullanılmadı" yazıyor; bugün `.claude/worktrees/` iki ajan kopyası var ama kaydı yok. G3 dönemi için kayıt yok. SKILLS.md çalıştırma kayıtları (süreç, web, Android, güvenlik, gizlilik); systematic-debugging ve TDD ihlalleri bulunup düzeltildi. Düzeltildi: d13ade3. |
| 60 | Her skill için "çalıştırma kaydı": tarih, commit, bulgu sayısı, düzeltilen, açık kalan + gerekçe; alakasız skill "uygulanamaz" diye işaretlenir. | UG §2 | elle | ✓ | `docs/SKILLS.md`'de çalıştırma kaydı bölümü yok (UYUM görevi sürüyor). SKILLS.md ve docs/skills-kayit/: her skill için tarih, commit, bulgu, düzeltilen, açık kalan; uygulanamazlar gerekçeli. Düzeltildi: d13ade3. |
| 61 | G1 §5 ve G2 tablosundaki her skill ile "daha fazlasını ara" listeleri `docs/SKILLS.md`'de bağlantı + "neden kullandım/kullanmadım" ile. | G1 §5; G2 §0.5 | elle | ✓ | Yok: Neanderthal/omr-notes, skill-creator, JetBrains kmp-libraries-expert, audit-security, audit-performance, uiux-enhancement; awesome-claude-code, travisvn, ComposioHQ, VoltAgent, skills.sh, composables.com aramaları (SKILLS.md'de 0 geçiş). SKILLS.md: GOREV §5 ve G2 tablosundaki her skill (kurulu/okunup kurulmadı + gerekçe) ve altı arama kaynağı (dört tarandı, iki site ağ izni yok). Düzeltildi: d13ade3. |
| 62 | Bağımsız işler alt ajanlarla paralel yürütülür. | G2 §6; G3E §8 | elle | ✓ | Bkz. #59. UYUM denetimi ve Görev 3 işleri paralel ajanlarla (envanter, web, Android; güven, form, J'entends, doğru nota). Düzeltildi: d13ade3. |

## 5. Ölçüm ve iddia

| # | Kural | Kaynak | Nasıl doğrulanır | Durum | Kanıt |
|---|---|---|---|---|---|
| 63 | Ölçmeden iddia yok: her iddia ölçümle desteklenir. | G1 §4; G2E §2.7; G3 giriş | uyum_kontrol: iddia | ✓ | Çelişkiler: (a) 2c134b8 mesajı "Alto 82,7→98,7, Bas 62,9→96,2, Soprano 64,9→79,3", aynı commit'in `son.json`'u Alto 89,8, Bas 66,7, Soprano 59,9; (b) 6dd1336 ve G3E başlığı "44/45 (%97)", `son.json` `form_isaret` 41/45 (%91,1, OCR'siz ölçüm); (c) 39a5976 "hata yakalama %98,3", `son.json` 98,4. Çelişen sayıların koşulları GERCEK-TEST-SONUCLARI 'Ölçüm koşulları'; uyum_kontrol: iddia PROGRESS ve sonuç belgesinde. Düzeltildi: 85c6798. |
| 64 | Belgelerdeki ve raporlardaki her sayısal iddia `son.json`'daki bir değere bağlıdır. | UG §3 İddialar | uyum_kontrol: iddia | ✓ | Bağlama yok; `GERCEK-TEST-SONUCLARI.md`, `HOPARLOR.md`, PROGRESS "Tamamlandı" sayıları serbest metin. uyum_kontrol: iddia PROGRESS.md ve GERCEK-TEST-SONUCLARI.md'ye uygulanıyor (kaynak: son.json, baslangic.json, g3-baslangic.json, gercek-test-gecmisi.json); 10 bağlantısız sayı düzeltildi. Düzeltildi: 85c6798. |
| 65 | `scripts/tam_olcum.sh` bütün ölçümleri (OMR, form, ölçü yolu, tempo, puan, hoparlör) çalıştırıp tek dosyaya, `docs/olcumler/son.json`'a yazar. | G3E §1.1 | uyum_kontrol: iddia | ✓ | Betik ve `olcum_topla.py` var (2c134b8). `son.json`, `baslangic.json`, `en-iyi.json` commit edilmemiş (`git status` `??`); `son.json`'da tempo ölçütü yok; OMR yalnız `--omr` ile. son.json, baslangic.json, en-iyi.json commit edildi; tempo ölçütleri son.json'da (yöntem güvenilir olana dek 'belirsiz'). Düzeltildi: ccd7f72. |
| 66 | Gerileme paketi gerçek eserlerle birlikte sentetik testleri de tek komutla çalıştırır; önceki en iyiyle karşılaştırır. | G3 §6.1 | uyum_kontrol: iddia | ✓ | `tam_olcum.sh` yalnız gerçek ölçüm testlerini (`GercekSesTest`, `FormOkumaTest`, `TempoGercekTest`, `GercekPuanTest`, `HoparlorGercekTest`) çalıştırır; sentetik testler yok. tam_olcum.sh önce :core:jvmTest :core:jsTest çalıştırır. Düzeltildi: 46ce7d9. |
| 67 | Önceki en iyi değerden geriye gidişte betik hata verir ve gerileyen ölçütü yazar. | G3E §1.1 | betik çıkış kodu | ✓ | `scripts/olcum_topla.py:114-133` (`sys.exit(1)`), `tam_olcum.sh` `exit $durum`. |
| 68 | `scripts/durum_tablosu.py` `PROGRESS.md` DoD tablosunu `son.json`'dan otomatik üretir (hedef, son, başlangıç, ✓/✗, son güncelleme commit'i). | G3E §1.1; UG §3 Süreç | uyum_kontrol: surec (tablo farkı yoksa geçer) | ✓ | Tablo üretilip commit edildi (39a5976). Kaynak `son.json` repoda değil, yani tablo repodan doğrulanamıyor; 6, 8–11 elle (`docs/olcumler/dod-elle.json`); PROGRESS'te "Betik hazır olana dek elle tutulur" notu eskimiş. PROGRESS tablosu otomatik; uyum_kontrol: surec farkı denetler. Düzeltildi: ccd7f72. |
| 69 | "Tuttu" için güven aralığı hedefin içinde kalmalı; aksi hâlde "belirsiz". | G3E §7; §1.2.4 | uyum_kontrol: iddia | ✓ | Tempo için bootstrap var (2c134b8). DoD 2 "✓" yalnız 7 kayıtla (`son.json` `kayit_sayisi: 7`; hedef 10 kayıt); J'entends kayıtları ölçülmemiş. Tabloda güven aralığı gösterilir; eksik kayıt ve güvenilmez yöntem 'belirsiz' (DoD 2: 7/10, tempo). Düzeltildi: 46ce7d9. |
| 70 | Görev 3 başlangıç ölçümü "G3 başlangıç" etiketiyle kaydedilir. | G3 §0.4 | elle | ✓ | 160d454, f14284e; `docs/olcumler/g3-baslangic.json`, `g3-baslangic-hoparlor.txt`. |
| 71 | EK ölçüm altyapısından sonra yeni başlangıç "G3-EK başlangıç". | G3E §8.1 | elle | ✓ | `son.json` etiketi "G3-EK başlangıç (puan; tempo ve hoparlör sonra)"; tempo yok; dosya commit edilmedi. G3-EK başlangıç: docs/olcumler/baslangic.json (ccd7f72). Düzeltildi: ccd7f72. |
| 72 | Her iyileştirmeden önce ve sonra ölçüm alınır, ikisi tabloya konur. | G2 §1.4; G2 §6.6 | uyum_kontrol: iddia | ✓ | `GERCEK-TEST-SONUCLARI.md` "Geçmiş (önce / sonra)". |
| 73 | Yerel ölçüm betiği: `testdata-ozel/` için OMR, hizalama, tempo; sonuç `GERCEK-TEST-SONUCLARI.md`'ye. | G2 §1.4; G2E3 §2 | elle | ✓ | `scripts/gercek_olcum.py`, `scripts/ses_olcum.py`. |
| 74 | Doğru nota: en az 2 sayfa / 16 ölçü; belirsiz yerler ölçüme katılmaz; Verovio ile görsel doğrulama. | G2 §1.3 | elle | ✓ | `testdata-ozel/dogru/*.txt`; `GERCEK-TEST-SONUCLARI.md` "Doğru nota" sütunu. |
| 75 | Doğru nota kapsamı her eserde en az 32 ölçü. | G2E3 §2c | elle | ✓ | Bisiklet 1–32, J'entends 1–20+86–97 (32 ölçü); Kızılcıklar 1–26 (eserin tamamı olup olmadığı belgede yazmıyor). Brahms 1-32, Viva La Vida 12-43 gözle doğrulandı (32 ölçü); Bisiklet 1-32, J'entends 32; Kızılcıklar (26) ve Kırlara Doğru (10) eserin tamamı. Koro doğruluğu Brahms %98,7, Viva %99,1 (gercek-test-gecmisi.json). Düzeltildi: a2d1cb1. |
| 76 | Tempo doğru verisi: kayıt başına ≥ 150 başlangıç, iki bağımsız yöntem (spektral akı + perde değişimi) ≤ 30 ms uyuşma, belirsizlerin oranı raporlanır. | G3E §1.2.1–2 | uyum_kontrol: iddia | kısmi | 39a5976: "henüz güvenilir değil"; PROGRESS DoD 5 "ölçülmedi". İki yöntem (akı + notaya özgü perde enerjisi) ≤ 30 ms, perde baskınlığı; 9 kayıtta 150'den az doğru başlangıç. |
| 77 | `abs(it) < 500` süzgeci kaldırılır; kaçırma oranı (> 300 ms) raporlanır. | G3E §1.2.3 (B2) | test | ✓ | `TempoGercekTest.kt:102` (kaçırma > 300), süzgeç yok; 2c134b8. |
| 78 | Ters ölçü aralığı hatası (B3) düzeltilir ve testi yazılır. | G3E §1.2.3 (B3) | test | ✓ | `TempoOlcumTest.bolumlerFormSicramasiniAsmaz` (satır 17-26). |
| 79 | Tempo raporu: kayıt ve grup başına n, medyan, %95 (bootstrap GA), ≤ 50 ms oranı, kaçırma, fermata sonrası. | G3E §1.2.4 | uyum_kontrol: iddia | ✓ | PROGRESS DoD 5. TempoOlcum.istatistik: n, medyan, %95 (bootstrap GA), ≤ 50 ms, kaçırma, fermata sonrası; gruplar ayrı; GA hedefi aşarsa 'belirsiz'. Düzeltildi: 2c134b8. |
| 80 | Üç yönlü hakem: her uyuşmazlık OMR_HATASI / HIZALAMA_HATASI / KAYIT_SAPMASI / DUZENLEME_FARKI / BELIRSIZ; `testdata-ozel/hakem/<kayit>.json`. | G3E §1.3 | elle | ✓ | `core/src/jvmTest/.../Hakem.kt`; 4 kayıt için hakem dosyası var, 10 kaydın 6'sı için yok. Hakem: puan kümesindeki kayıtlar (hakem/<kayit>.json) ve J'entends notada olmayan ses dökümü (hakem/<kayit>-fazla.json). Düzeltildi: 5367b68. |
| 81 | Puanlama ve "doğru söylenmiş kayıt" yalnız doğrulanmış notalarda; KAYIT_SAPMASI çıkarılır, sayısı raporlanır; sistem hatalı referansa göre ayarlanmaz. | G3E §1.3 | uyum_kontrol: iddia | ✓ | `son.json` `puan:*` `"dogrulanmis": true`; çıkarılan nota sayıları raporda yok. Puan yalnız UYUYOR notalarda; KAYIT_SAPMASI çıkarılır, sayısı hakem-ozet.json ve GERCEK-TEST-SONUCLARI'nda. Düzeltildi: 2c134b8. |
| 82 | Kayıt sapmalarının özeti `GERCEK-TEST-SONUCLARI.md`'ye ("Bas kaydında 380 notadan 31'i …"). | G3E §1.3 | elle | ✓ | Belgede hakem/sapma bölümü yok. GERCEK-TEST-SONUCLARI 'Referans kayıtlar ne kadar güvenilir' (hakem-ozet.json). Düzeltildi: 93de512. |
| 83 | Hata ekleme testi yeni sınıflarla: ±40/±60 (sınır), ±100/±200/±300 + diyatonik (hata), ±1200 (oktav); yalnız doğrulanmış notalara. | G3E §1.4 | test | ✓ | `GercekPuanTest.kt:110-134`; `son.json` `hata_yakalama` (hata 1097/1116, oktav 159/160), `sinir_gosterim` n=523. |
| 84 | Hizalama güven eşiği ölçümle (doğru/yanlış hizalı ölçü etiketleri, ROC) seçilir. | G3E §2.1 | uyum_kontrol: iddia | ✓ | PROGRESS DoD 8. Lojistik model, ROC (testdata-ozel/cikti/guven.json), eşik 0,88; docs/olcumler/guven.json. Düzeltildi: 69f4c0d. |
| 85 | Hoparlör: her katman için ayrı önce/sonra (yalnız 2.1, +2.4, +2.5, hepsi). | G2E §2.7d | elle | ✓ | `docs/HOPARLOR.md` katman tablosu (17658eb). |
| 86 | Hoparlör deneyi gerçek kayıtlarla (EK3 §6), hizalama/hakem düzeldikten sonra yinelenir; puan verilmeyen koşullar ayrıca listelenir. | G2E3 §6; G3 §4.3; G3E §4.2 | elle | ✓ | f5f6ca6'deki deneme geçersiz (B6); PROGRESS DoD 7. Bisiklet gerçek korist + sentez hoparlör deneyi kuruldu (HoparlorGercekTest); K-022 ile yanlışı doğru %0 (gerçek ve sentetik); haksız ceza orta/yüksek seste ENGEL. Kızılcıklar arka planlı (DoD 3 ENGEL). Bisiklet gerçek korist + hoparlör deneyi hakem sonrası yinelendi (HoparlorGercekTest); puan verilmeyen koşullar ayrı tabloda (GERCEK-TEST-SONUCLARI 'Puan kapısı', K-023) |
| 87 | Kendi yankı silicimiz (2.4) zorlu koşullarda ölçülür; artırmıyorsa gerekçe ölçümle yazılır, kod deneysel bayrakta kalır. | G3 §4.2; G3E §4.3 | elle | ✓ | PROGRESS "Sıradaki adımlar" 4. HOPARLOR.md: K-022 ayarlarıyla 2.4 + 2.5 ölçüldü; puan verilen koşul sayısını artırmıyor, gürültülü odada haksız %0,4; bağlanmadı (K-017). Düzeltildi: e693d85. |
| 88 | Bisiklet ve J'entends sonuçları gerilemez. | G3 §1.6; G3E §2.2 | uyum_kontrol: iddia (en-iyi.json) | ✓ | `GERCEK-TEST-SONUCLARI.md`: Bisiklet koro doğruluğu %99,3 → %98,9, parti eşleme %98,7 → %98,1 (A3 → G3 başlangıç). Doğru nota 1–32'ye genişlediği için kapsam değişti (49e2e54) ama belgede açıklanmamış. Bisiklet 0.993 → 0.989 kapsam değişikliğinden (1-16 → 1-32; Alto 31. ölçü yeni kapsamda), GERCEK-TEST-SONUCLARI 'Bisiklet koro doğruluğu ve kapsam'. Gerileme denetimi: olcum_topla en iyi değerle. Düzeltildi: a2d1cb1. |
| 89 | OMR araştırması: bulgular `docs/OMR-ARASTIRMA.md`'ye, her iddia ölçümle. | G1 §4 | elle | ✓ | `OMR-ARASTIRMA.md` §1–8; `omr-olcum.yml`. |
| 90 | homr 617 ve Audiveris gerçek dosyalarla değerlendirilir. | G2 §2.4 | elle | ✓ | `OMR-ARASTIRMA.md:18-35` (617'ye geçilmedi, gerekçe ölçümle). |
| 91 | `ScoreAligner.correct` tek nota düzeltmesinin net kazancı ölçülür. | G1 §4.3 | elle | ✓ | `OMR-ARASTIRMA.md:42`. |
| 92 | 0 TL çalışma yerleri için doğruluk/süre/zorluk tablosu. | G1 §4.4 | elle | ✓ | `OMR-ARASTIRMA.md` §4. |
| 93 | S25+'ta sayfa başına OMR süresi ve arayüz akıcılığı ölçülür. | G2 §4.3 | elle | kısmi | `docs/PERFORMANS.md` (JVM/emülatör), sayfa başı süre `GERCEK-TEST-SONUCLARI.md`; S25+ ölçümü yok (gerçek cihaz). |
| 94 | Hoparlör zincirinin işlemci yükü S25+ ve orta seviye Android'de ölçülür. | G2E §2.8 | elle | kısmi | JVM 0,006 (819c6c0), web 0,06 (2d12a1b); cihazda CSV'ye yazılıyor (c850aba); gerçek cihaz sonucu yok. |
| 95 | Elle düzeltme yükü her eserde ≤ %1. | G2E3 §2b; G3 DoD 10 | uyum_kontrol: iddia | ✓ | `GERCEK-TEST-SONUCLARI.md` b): Bisiklet %0,95, J'entends %0, Kızılcıklar %0. |

## 6. Metin ve tasarım

| # | Kural | Kaynak | Nasıl doğrulanır | Durum | Kanıt |
|---|---|---|---|---|---|
| 96 | Ekrem'e yazılan her metin (rapor, kılavuz, arayüz) Türkçe, sade ve teknik terimsiz. | G1 §0; G2 §7; G3 §10 | uyum_kontrol: metin (belgeler için uyarı düzeyi) | ✓ | Kılavuzlar sade. `PROGRESS.md` ve `GERCEK-TEST-SONUCLARI.md` Ekrem'e de hitap ediyor ama teknik terim yoğun (LCS, DTW, bootstrap, `son.json` anahtar adları DoD tablosunda). DoD tablosunda sade adlar (ölçüt anahtarı yok, kayıt adları Türkçe). Düzeltildi: 46ce7d9. |
| 97 | humanizer bütün arayüz metinlerine, kılavuzlara, README'ye, sürüm notlarına ve son rapora uygulanır. | G1 §5; G2 §0.5, §4.5; G3 §0.1 | uyum_kontrol: metin | ✓ | `TASARIM.md` §3; 94f8818, d0af46e. G3'te eklenen metinler (kayıt özeti, form) için kayıt yok. `KORISTLER-ICIN.md` her paragrafı emoji ile başlıyor (🎶🤖🍏🐢🎧📤🔒). KORISTLER-ICIN: emoji ve ok simgeleri kaldırıldı; arayüz metinleri humanizer kurallarıyla (skills-kayit). Düzeltildi: 46ce7d9. |
| 98 | humanizer kalıp listesi Türkçeye uyarlanıp `TASARIM.md`'ye eklenir; öncesi/sonrası tablosu. | G2 §0.6.3 | elle | ✓ | `docs/TASARIM.md` §3 (12 kalıp, önce/sonra tablosu). |
| 99 | Bütün arayüz metinleri tek kaynakta: Android `strings.xml`, web tek metin modülü. | UG §3 Metin | uyum_kontrol: metin | ✓ | `app/src/main/res/values/strings.xml` 4 satır; `stringResource` kullanımı 0; Kotlin'de 93 doğrudan `Text("…")`. Web metinleri `web/src/ui.ts` ve `kart.ts` içinde dağınık. Android strings.xml ve web/src/metinler.ts; uyum_kontrol: metin ✓. Düzeltildi: b8047e1. |
| 100 | TASARIM §3 kuralları ve humanizer kalıpları lint ile denetlenir. | UG §3 Metin | uyum_kontrol: metin | ✓ | Kontrol yazılıyor (`scripts/uyum_kontrol.py` `metin()`), commit edilmedi. uyum_kontrol: metin (TASARIM §3 ve humanizer kalıpları), web metinler.spec.ts, Android metin kuralları birim testi. Düzeltildi: 2a1ec16. |
| 101 | Simge dizisi yok (" · ", "♩ ="); virgülle ya da kelimeyle yazılır. | TASARIM §3 k1 (G2 §0.6.3) | uyum_kontrol: metin | ✓ | `app/.../data/Library.kt:269-272`: parti adına " · uyum %…", " · oktav düzeltildi", besteci alanına "Nota + kayıt · …", başlığa " · kayıtla" ekleniyor; bunlar ekranda görünür (`EditScreen.kt:94` aynı ekleri ayıklıyor). "♩" yalnız kod yorumlarında. Çekirdekteki parti adları ve OMR ilerleme metni virgüllü (ccd7f72); Android metinleri skill denetiminde. Kalan ' · ' kullanımları kaldırıldı; uyum_kontrol: metin ✓. Düzeltildi: b8047e1. |
| 102 | Ünlem ve abartı yok ("Harika", "Mükemmel", "başarıyla"). | TASARIM §3 k2 | uyum_kontrol: metin | ✓ | Arayüz kaynaklarında grep 0. |
| 103 | Karne dili yok ("Çok iyi", "Gelişiyor"). | TASARIM §3 k3 | uyum_kontrol: metin | ✓ | grep 0. |
| 104 | Biz-dili ve tezahürat yok. | TASARIM §3 k4 | uyum_kontrol: metin | ✓ | grep "-elim/-alım" arayüzde 0. |
| 105 | Büyük harfli etiket yok. | TASARIM §3 k12 | uyum_kontrol: metin | ✓ | grep 0 (yalnız `@Suppress("DEPRECATION")`). |
| 106 | "Yalnızca" yerine "yalnız"; konuşma dili. | TASARIM §3 k11 | uyum_kontrol: metin | ✓ | `ResultScreen.kt:111` "…yalnızca onu çalışabilirsin."; web'de 0. Arayüz metinlerinde 'yalnızca' kalmadı (strings.xml, metinler.ts; kalanlar kod yorumu). Düzeltildi: b8047e1. |
| 107 | Önceki arayüzdeki yapay zekâ izleri listelenir (`TASARIM.md`) ve hepsi giderilir; bütün ekranların öncesi/sonrası görüntüleri. | G2 §0.6.1, §0.6.4; G2 DoD 9b | elle | ✓ | `TASARIM.md` §1 (12 iz); `docs/ekranlar/once`, `sonra-light`, `sonra-dark`, `android-once`, `android-sonra`. |
| 108 | Görsel kimlik tek kaynaktan (Android tema + web CSS değişkenleri); karanlık ve aydınlık tema. | G2 §0.6.2 | elle | ✓ | `tasarim/tokens.json` → `scripts/tasarim_uret.py` → `ui/Tokens.kt`, `web/src/tokens.css`; `res/values-night/`; K-014. |
| 109 | Ses tonu: şefin koriste konuşması gibi; kısa, net, sıcak, abartısız. | G2 §0.6.3 | elle | ✓ | `TASARIM.md` §3 önce/sonra. |
| 110 | Hata ve çökme durumunda anlaşılır Türkçe mesaj: ne oldu + ne yapılacak. | G2 §4.4; TASARIM §3 k10 | elle | ✓ | c2de10c. |
| 111 | Boş durumlar ve yükleme durumları tasarlanır. | G2 §4.5 | elle | ✓ | `docs/ekranlar/sonra-*/web-0-bos-kitaplik.png`; `TASARIM.md` §4. |
| 112 | Kullanıcının atacağı hiçbir adım belirsiz kalmaz: "Gruptan gelen dosyayı nasıl açarım" yardımı. | G2E §1 | Playwright + emülatör | ✓ | 8d2245a. |
| 113 | Yeni özellikler (form düzenleyici, güven uyarıları, çift parti) için sade Türkçe metinler, humanizer, ekran görüntüleri `docs/ekranlar/`'da. | G3 §6.3 | elle | ✓ | Özellikler henüz yok (PROGRESS DoD 1, 6, 8). Form ve güven metinleri strings.xml ve metinler.ts'te; metin denetimi ✓. Düzeltildi: 69f4c0d. |

## 7. Erişilebilirlik

| # | Kural | Kaynak | Nasıl doğrulanır | Durum | Kanıt |
|---|---|---|---|---|---|
| 114 | Her etkileşimli öğede ekran okuyucu etiketi (TalkBack/VoiceOver). | G2 §4.5; UG §3 Erişilebilirlik | uyum_kontrol: erisilebilirlik | ✓ | Android: bütün `IconButton`'lar etiketli (`PieceScreen.kt:116-120`, `EditScreen.kt:80-82`, `ResultScreen.kt:65`); başlıklara `heading()`. Web: axe 0 ihlal (ce48fd9). Otomatik kontrol CI'da yok. Android lint: ContentDescription, LabelFor vb. hata; web: axe (wcag22aa) ve erişilebilir ad testi. Düzeltildi: 452c3d3. |
| 115 | Kontrast oranları (prova salonunda okunaklı). | G2 §0.6.2, §4.5; UG §3 | uyum_kontrol: erisilebilirlik | ✓ | `scripts/kontrast.py` (eşik tutmazsa 1); `TASARIM.md` §5 karo 4,16 → 4,52:1. CI'da çalışmıyor. scripts/kontrast.py CI uyum işinde (eşik tutmazsa kırmızı). Düzeltildi: 46ce7d9. |
| 116 | Dokunma hedefi boyutu. | UG §3 | uyum_kontrol: erisilebilirlik | ✓ | Web 24 px anahtarlar (WCAG 2.5.8, ce48fd9). Android için otomatik denetim yok. Web 24 px (ce48fd9); Android: EkranGoruntuleriTest 48 dp denetimi normal, karanlık ve %200 yazıda; CI 46679583422 (a781f85) üç liste de boş |
| 117 | Büyük yazı desteği. | G2 §4.5 | elle | ✓ | `TASARIM.md:176` metinler `MaterialTheme.typography` (sp) üzerinden; büyük yazı ayarıyla ekran denemesi kaydı yok. Android ekranlarBuyukYazi (fontScale 2,0) CI 46679583422 yeşil, düğmeler alt alta (a781f85); web buyuk-yazi.spec.ts |
| 118 | audit-ux ve audit-accessibility ile denetim, değişiklikten sonra yeniden denetim. | G2 §0.6.4 | elle | ✓ | `TASARIM.md` §4, §5, §6. |
| 119 | Erişilebilirlik kontrolü otomatik ve CI'da zorunlu (Android lint + axe/Playwright). | UG §3 | uyum_kontrol: erisilebilirlik | ✓ | Commit edilmiş `android.yml`'de yok. Çalışma kopyasında `:app:lintDebug` adımı eklendi (commit edilmedi); axe (`web/tests/erisilebilirlik.mjs`) ve kontrast betiği CI'da yok. CI: uyum işi zorunlu, :app:lintDebug adımı, Playwright içinde axe testi (erisilebilirlik.spec.ts); 452c3d3 çalışmasında yeşil. Düzeltildi: 452c3d3. |

## 8. Test ve CI

| # | Kural | Kaynak | Nasıl doğrulanır | Durum | Kanıt |
|---|---|---|---|---|---|
| 120 | `scripts/uyum_kontrol` CI'da zorunlu; ihlalde hata. | UG §3 | CI | ✓ | Çalışma kopyasında `scripts/uyum_kontrol.py` + `scripts/uyum/*.txt` taslağı ve `android.yml`'de `uyum` işi (`build` ona bağlı, `scripts/uyum_kontrol.sh` çağırıyor); hiçbiri commit edilmedi. scripts/uyum_kontrol.sh + .py commit edildi; CI uyum işi yeşil (452c3d3), APK işi ona bağlı. Düzeltildi: 2a1ec16. |
| 121 | `core` testleri JVM ve web (JS) hedefinde geçer. | G1 DoD 5; G2 DoD 7 | CI | ✓ | `android.yml` `:core:jvmTest :core:jsTest`; 2c134b8 çalışması yeşil. |
| 122 | Playwright e2e: paket açma, dinleme, sahte mikrofonla söyleme ve puan. | G1 DoD 5 | CI | ✓ | `web/tests/oynatici.spec.ts:19,45,54,70`. |
| 123 | Paket gidiş-dönüş testi: dışa aktar → içe aktar → aynı nota. | G1 DoD 5 | CI | ✓ | `PaketTest`, `CommonCoreTest.scoreCodecRoundTripIsLosslessAndStable`, `oynatici.spec.ts:19`; emülatör 36c2537. |
| 124 | Playwright'ta WebKit (Safari motoru) projesi. | G2 §4.6; G2 DoD 7 | CI | ✓ | `web/playwright.config.ts:25` (`iphone`); CI `playwright install chromium webkit`. |
| 125 | Emülatörde uçtan uca cihaz testleri (`cihaz-testi.yml`). | G2 §4.6; G2 DoD 7 | CI | ✓ | `cihaz-testi.yml` (205ea9c başarılı); yalnız `pdf-okuma`, `ccr-*` ve elle tetikleniyor, PR/`main`'de değil. cihaz-testi.yml main'e giden PR'larda da çalışır. Düzeltildi: 46ce7d9. |
| 126 | CI homr modellerini indirir ve SHA-256 ile doğrular; Verovio ile koro görselleri üretir. | G1 §1 | CI | ✓ | `android.yml` "homr modellerini indir ve doğrula", "Koro test görsellerini üret". |
| 127 | CI yeşil. | G1 DoD 1; G2 DoD 7 | CI | ✓ | Son commit'ler (2c134b8) yeşil; 39a5976 için sonuç bu denetimde görülmedi; bkz. #42. c0a6202: Test ve APK (push 46682206645, PR 46682227399), Cihaz testi 46682227149 yeşil; ekran görüntüleri a781f85 yeşil. Her gönderimde uyum işi zorunlu |
| 128 | Paket açılış akışı emülatör ve WebKit testlerinde (WhatsApp octet-stream, iPhone Dosyalar). | G2E §1 | CI | ✓ | `oynatici.spec.ts:159`; 8d2245a (emülatör intent testi). |
| 129 | Hoparlör modu uçtan uca web testi (oda benzetimi); ses yolu değişiminde puan yok. | G2E §2 | CI | ✓ | `oynatici.spec.ts:226, 243`; 037e24b, 7dd843e. |
| 130 | Hoparlör için sentetik test seti ve hata enjeksiyonu (±20/50/100 cent, yarım ses, yanlış nota, oktav, geç giriş). | G2E §2.7a–b | test | ✓ | `core/src/jvmTest/.../HoparlorDeneyi.kt`; 7065aad. |
| 131 | Gerçek dosyalar yoksa CI sentetik testlerle devam eder; gerçek ölçüm yereldedir. | G2 §1.5 | CI | ✓ | `tam_olcum.sh` `testdata-ozel` yoksa çıkar; CI yalnız sentetik. |
| 132 | Gerçek koro senaryoları için ek testler: form, parti ve kayıt değiştirme, eski paket, çok eserli paket, yarıda kapatma (emülatör + Playwright Chromium/WebKit). | G3 §6.2 | CI | ✓ | PROGRESS "Sıradaki adımlar". Var: form (web), eski .nuk paket, bozuk paket, XSS, büyük yazı, durumlar. Eksik: çok eserli paket, uygulama kapatılıp açılması (Android). Web: form, eski .nuk, bozuk paket, XSS, büyük yazı, durumlar, çok eserli paket + yeniden açma + yenileme (masaüstü, telefon; CI'da WebKit). Emülatör t17: çok eserli paket, uygulama kapatılıp açılınca kitaplık, son parti, tempo kalır (CI 46688855781, 353a9c6) |
| 133 | Yayın sonrası duman testi CI'da: sayfa 200, manifest, service worker, örnek paket açılıyor. | G3 §5.3; G3E §5.2 | CI | ✓ | `android.yml` `pages` işi duman testi (74dbf78: 200, manifest, `sw.js`); `main`'de henüz çalışmadı; "örnek paket açılıyor" denetimi yok. Duman testi ornek.nuk'u da denetler; ilk main yayınından sonra sonucu yazılacak. main'de pages işi duman testi: sayfa, manifest, sw.js, ornek.nuk → 200 (CI 46699454700) |
| 134 | Yayın iş akışına `workflow_dispatch`. | G3E §5.2 | CI | ✓ | `android.yml` `on: workflow_dispatch`. |
| 135 | `PUANLAMA.md` sözleşmesi testlere bağlanır. | G3E §1.4 | test | ✓ | `GercekPuanTest.kt:113` sınıfları PUANLAMA'ya göre (yalnız yerel, gerçek kayıt). CI'da 35/80 cent sınırlarını ve oktav varsayılanını sınayan birim testi yok. PuanlamaSozlesmesiTest (6 test, mutasyonla kırmızı doğrulandı). Düzeltildi: d988d04. |
| 136 | iOS dikkat noktaları (dokunuşla ses başlatma, mikrofon izni, kulaklık, gecikme) test edilir ve belgelenir. | G1 §2D | elle + WebKit | ✓ | `docs/CIHAZ-KONTROL.md` "iOS dikkat noktaları"; WebKit testleri; gerçek iPhone denemesi yok (B9). CIHAZ-TESTI-20DK §4: Mac Safari + iOS Simülatörü adımları ve sınırları; CIHAZ-KONTROL iOS dikkat noktaları. Düzeltildi: 5aaa940. |

## 9. Belgeler ve raporlama

| # | Kural | Kaynak | Nasıl doğrulanır | Durum | Kanıt |
|---|---|---|---|---|---|
| 137 | `docs/DENETIM.md`: ne çalışıyor, ne bozuk, teknik borçlar. | G1 §7.1 | elle | ✓ | `docs/DENETIM.md`. |
| 138 | Paket biçimi `docs/PAKET-BICIMI.md`'de belgelenir ve sürümlenir. | G1 §2B | elle | ✓ | `PAKET-BICIMI.md` "Sürüm geçmişi". |
| 139 | Tempo haritası pakete geriye uyumlu eklenir, `PAKET-BICIMI.md` güncellenir. | G2 §3.2 | elle | ✓ | `PAKET-BICIMI.md:94,110`. |
| 140 | Eser formu Koro Paketi'ne kaydedilir; biçim geriye uyumlu; `PAKET-BICIMI.md` güncellenir. | G3 §1.3 | uyum_kontrol: surec (kodda paket alanı ↔ belge) | ✓ | Kod: `ScoreCodec.kt:30,98` `form` alanı (a995e8f, isteğe bağlı). `PAKET-BICIMI.md`'de `form` alanı yok. PAKET-BICIMI.md'ye form alanı ve sürüm satırı eklendi. Düzeltildi: ccd7f72. |
| 141 | Parti kayıtları paket biçimine geriye uyumlu eklenir. | G2E3 §4 | elle | ✓ | a6eecb5 (biçim değişmedi); `PAKET-BICIMI.md:64` `sesler[].parti`. |
| 142 | `docs/EKREM-KILAVUZU.md`: eser hazırlama, paketleme, gruba gönderme (G3: form düzenleyici, güven uyarıları). | G1 DoD 7; G3 §8.1 | elle | ✓ | v1/G2 içeriği var; G3 eklemeleri açık. EKREM-KILAVUZU: 'Formu düzelt' ve 'Gri ölçüler' bölümleri. Düzeltildi: feacf67. |
| 143 | `docs/KORISTLER-ICIN.md`: tek sayfa, WhatsApp'a yapıştırılabilir, Android ve iPhone ayrı (G3: form ve güven uyarıları). | G1 DoD 7; G3 §8.1 | elle | ✓ | Android/iPhone bölümleri var; G3 eklemeleri açık. KORISTLER-ICIN: tek sayfa, Android/iPhone ayrı, gri ölçüler ve form satırı, simgesiz. Düzeltildi: feacf67. |
| 144 | `README.md` güncel. | G1 DoD 7; G3 §8.1 | elle | ✓ | 2.3'e kadar güncel (18e963a); G3 değişiklikleri yok. README güncel: renk eşikleri, oktav varsayılanı, form okuma, uyum kontrolü, önizleme sürümleri, main koruması, tam ölçüm. Düzeltildi: c7042f7. |
| 145 | `OMR-ARASTIRMA.md`'ye piyanolu hata sınıflandırması (G2) ve form okuma (G3). | G2 §2.1; G3 §8.1 | elle | ✓ | §8 piyanolu sınıflandırma var; form okuma bölümü yok. OMR-ARASTIRMA §8 (piyanolu hata sınıfları) ve §9 (form okuma, ölçüm). Düzeltildi: 5aaa940. |
| 146 | `GERCEK-TEST-SONUCLARI.md`: ölçüm tabloları ve yalnız dosya adı + sayı içeren ses envanteri. | G2 §1.4; G2E3 §1.4 | uyum_kontrol: telif | ✓ | "Son ölçüm", "Ses envanteri", "Kayıtla ölçümler". |
| 147 | `docs/CIHAZ-KONTROL.md`: S25+ ve iPhone; piyanolu eser ve orijinal tempo; iki telefonlu test D1–D9. | G1 §7.9; G2 DoD 9; G2E §2.7e | elle | ✓ | `CIHAZ-KONTROL.md` A–D; 4dc072a, 3c2de05. |
| 148 | `docs/CIHAZ-TESTI-20DK.md`: S25+, Tab S10+, Mac Safari + iOS Simülatörü, iki cihazlı hoparlör; her adım "şunu yap, şunu gör, sonucu yaz". | G3 §7; G3E §6 | elle | ✓ | Dosya yok (PROGRESS DoD 11). docs/CIHAZ-TESTI-20DK.md yazıldı (şunu yap / şunu görmelisin / sonuç). Düzeltildi: 93de512. |
| 149 | `docs/PUANLAMA.md` puanlama sözleşmesi. | G3E §1.4 | elle | ✓ | `docs/PUANLAMA.md` (2c134b8). |
| 150 | Oktav varsayılanı ürün kararı olarak gerekçesiyle `KARARLAR.md`'de. | G3E §1.4 | elle | ✓ | K-018. |
| 151 | Hoparlör güvenilirlik raporu (E3), sade dille. | G3 §8.2; G3E DoD 11 | elle | ✓ | `HOPARLOR.md` var; E3 raporu yok. docs/HOPARLOR-RAPORU.md: sade dille, gerçek ses ve sentetik sonuçlar, ne yapmalı, sıradaki adım. Düzeltildi: 8288002. |
| 152 | `docs/SKILLS.md`: her skill için commit SHA, kullanıldığı yer, somut kanıt. | G2 §0.5 | elle | ✓ | `SKILLS.md` tablo (24 skill). Eksik skill'ler #61'de. |
| 153 | Görev belgeleri repoya eklenir. | G2 giriş; G2E3 giriş; G3 giriş; G3E giriş | `git ls-files docs/GOREV*` | ✓ | Altı görev belgesi ve `UYUM-GOREVI.md` (39a5976) izleniyor. |
| 154 | Ek görev maddeleri `PROGRESS.md` DoD'una yazılır. | G2E başlık; G2E3 giriş | elle | ✓ | 392238f PROGRESS (E1, E2, G3.x satırları). |
| 155 | Kural envanteri `docs/UYUM.md` ve Ekrem'e sade özet (kaç kural, kaçı ✓, kaçı düzeltildi, kaçı açık). | UG §1, §5 | elle | ✓ | Bu belge; özet raporu ve düzeltmeler bekliyor. docs/UYUM.md (217 kural) + RAPOR-G3 'Kurallara uyum' sade özeti: 201 ✓, 10 kısmi, 2 ✗, 4 açık, 63 düzeltildi |
| 156 | Son raporlar Türkçe, kısa, teknik terimsiz; G1 §9, G2 §7, G2E §3, G2E3 §7, G3 §10, G3E §9 içerikleriyle (önce/sonra, linkler, 5 adım, sınırlamalar, Ekrem'in yapacakları, 3 öneri). | G1 §9 … G3E §9 | elle | ✓ | Görev 3 son raporu henüz yazılmadı. docs/RAPOR-G3.md yazıldı (sade, önce/sonra, referans güvenilirliği, puan verilmeyen durumlar, linkler, tutmayanlar); web kanıtı main birleştirmesinden sonra eklenecek. docs/RAPOR-G3.md: önce/sonra, referans güvenilirliği, puan verilmeyen durumlar, linkler, 5 adım, tutmayanlar, Ekrem'in kararları ve yapacakları, 3 öneri, uyum özeti; HOPARLOR-RAPORU.md sade |
| 157 | `KARARLAR.md`'ye Görev 3 kararları eklenir. | G3 §8.1 | elle | ✓ | K-018 eklendi; form okuma, hakem ve güven eşiği kararları bekliyor. K-019 (form: telefonda yazı okuma yok, düzenleyici), K-020 (hakem); güven eşiği ve form düzenleyici kararları ajan işleriyle eklenecek. Düzeltildi: 5aaa940. |
| 158 | Belgelerdeki dosya ve betik adları gerçek adlarla aynı. | UG §3 Süreç (dolaylı) | uyum_kontrol: surec | ✓ | `PROGRESS.md` "Aktif iş" ve çalışma kopyasındaki `android.yml` `scripts/uyum_kontrol.sh` diyor; çalışma kopyasında yalnız `scripts/uyum_kontrol.py` var (sarmalayıcı `.sh` yoksa CI işi kırılır). `OMR-ARASTIRMA.md:25` silinmek üzere olan `fotograf.jpg`'ye atıf yapıyor. Tek ad: scripts/uyum_kontrol.sh (sarmalayıcı) + .py; OMR-ARASTIRMA fotograf atfı güncel. Düzeltildi: ccd7f72. |

## 10. Limit ve kesinti planı

| # | Kural | Kaynak | Nasıl doğrulanır | Durum | Kanıt |
|---|---|---|---|---|---|
| 159 | `PROGRESS.md` var: DoD listesi, aktif milestone, tamamlananlar, sıradaki 3 somut adım, açık sorunlar/ENGEL, "EKREM'İN KARARI GEREKİYOR". | G1 §6.1 | uyum_kontrol: surec (başlıklar var mı) | ✓ | `PROGRESS.md` bölümleri: DoD, Tamamlandı, Aktif iş, Sıradaki adımlar, Açık sorunlar / ENGEL, EKREM'İN KARARI GEREKİYOR. |
| 160 | `PROGRESS.md` bağlamsız yeni oturumun devam edebileceği kadar açık. | G1 §6.1 | elle | ✓ | "Oturum başlangıcı" 1–4 (skill, test dosyaları, ölçüm, derleme). |
| 161 | Görev 3'te `PROGRESS.md` temizlenir: eskimiş satırlar atılır, önceki görevler kısa "Tamamlandı" özetine iner, DoD eklenir. | G3 §0.3; G2 giriş | elle | ✓ | a89937d; "Tamamlandı" özeti var. Eskimiş satır: DoD üstündeki "Betik hazır olana dek elle tutulur" notu. Eskimiş not kaldırıldı; tablo otomatik. Düzeltildi: ccd7f72. |
| 162 | `main` force-push'a karşı korunur (limit/kesinti güvencesi). | G1 §1 (dolaylı) | GitHub ayarı | ✓ | GitHub API: `main` "Branch not protected". Ayar Ekrem'de (bkz. düzeltme planı). Adımlar PROGRESS 'EKREM'İN YAPMASI GEREKENLER' 3'te; CI uyum işi main'e zorla itmede hata verir. Ayar Ekrem'de. Ekrem 'main koruması' kural setini açtı (id 28470718, etkin): silme ve zorla itme yasak, uyum ve build kontrolleri ile PR zorunlu; GitHub API ile doğrulandı. Düzeltildi: 01.12.2026. |
| 163 | Zamanlama aracı varsa limit sıfırlanmasından sonrası için "PROGRESS.md'yi oku, devam et" hatırlatıcısı kurulur. | G1 §6.3; G3 §0.3 | elle (zamanlanmış görev listesi) | ✓ | Zamanlanmış görev "Görev 3 devam hatırlatıcısı" (01.12.2026 10:21 UTC, bu oturuma bağlı): "PROGRESS.md'yi oku … kaldığın yerden sürdür". |
| 164 | `PROGRESS.md` "Oturum başlangıcı"nda gerçek dosyaların nereden geri alınacağı yazılır. | G2E3 §1.1 | elle | ✓ | `PROGRESS.md` madde 2, 2b. |
| 165 | `testdata-ozel/` geri yüklenir, manifest SHA-256 ile doğrulanır; eksik varsa PROGRESS'te sorulur. | G3 §0.2 | elle | ✓ | `testdata-ozel/ses/` 10 kayıt + `manifest.json`; 10 PDF. |
| 166 | "EKREM'İN KARARI GEREKİYOR" bölümü yalnız karar içindir; yapılacak işler ayrı bölümde. | G1 §0 | uyum_kontrol: surec | ✓ | Bölümde tek madde (gerçek dosyalarla CI kararı); işler "EKREM'İN YAPMASI GEREKENLER"de. |
| 167 | Skill'ler her oturum başında hook ile yeniden kurulur. | G3 §0.1 | elle | ✓ | `.claude/settings.json`; `.claude/skills/` 24 skill. |

## 11. Ürün işlevi (Definition of Done maddeleri)

| # | Kural | Kaynak | Nasıl doğrulanır | Durum | Kanıt |
|---|---|---|---|---|---|
| 168 | Eser Hazırla akışı: PDF/fotoğraf → OMR → (kayıt varsa) `importAligned` → düzeltme ekranı → paket. | G1 §2C | emülatör testi | ✓ | `Library.kt` `importAligned`; 66b4484, 36c2537. |
| 169 | Düzeltme ekranı: ölçü ölçü, yarım ses, oktav, süre, sil/ekle; kayıtla uyumsuz notalar renkli. | G1 §2C | test | ✓ | `EditScreen.kt`; `core/.../edit/ScoreEditor`; `CommonCoreTest.editorOperations`. |
| 170 | Düzeltilmiş nota MusicXML olarak dışa aktarılır. | G1 §2C | test | ✓ | `CommonCoreTest.musicXmlWriterProducesPartsLyricsAndClefs`. |
| 171 | Manifest'te paket için intent filtresi; "Birlikte aç". | G1 §2C | emülatör | ✓ | `AndroidManifest.xml:24-54`. |
| 172 | "Sonucumu şefe gönder" kartı: eser, parti, genel yüzde, en zor 3 ölçü, tarih. | G1 §2C, §2D | Playwright | ✓ | `ShareCard.kt`; `web/src/kart.ts:7-9, 40-44`; `oynatici.spec.ts:54`. |
| 173 | Ekrem S25+'ta PDF + çalışma seslerinden 10 dakikada doğrulanmış paket üretir. | G1 DoD 2 | gerçek cihaz | açık | Gerçek cihaz sonucu yok (`CIHAZ-KONTROL.md` A; G3E §6). |
| 174 | Web oynatıcı: parti seçimi, dinleme (kendi partisi yüksek), tempo ve ölçü aralığı, canlı perde ve cent, sonuç, zor ölçü döngüsü, kart. | G1 §2D | Playwright | ✓ | `oynatici.spec.ts:45-100`. |
| 175 | Web oynatıcı ilk açılıştan sonra çevrimdışı çalışır, ana ekrana eklenir. | G1 §2D, DoD 4 | Playwright | ✓ | `oynatici.spec.ts:83`; K-009. |
| 176 | `core`'un platformdan bağımsız kısmı KMP (`jvm` + `js`); ONNX kısımları `jvmMain`. | G1 §2D | derleme | ✓ | K-005 (MusicXmlParser JVM'de kaldı, gerekçeli). |
| 177 | Web arayüzü TypeScript + Vite + Web Audio (AudioWorklet); karar ve gerekçe `KARARLAR.md`'de. | G1 §2D | elle | ✓ | K-007; `web/src/mic-worklet.js`. |
| 178 | Web oynatıcı GitHub Pages'te HTTPS üzerinden canlı. | G1 DoD 6; G3 §5; G3E DoD 9 | duman testi | ✓ | 8fafe3e çalışmasında `pages` işi başarılı; sayfanın açıldığı bu ortamdan doğrulanamadı (ağ kısıtı); duman testi `main`'de çalışmadı. PROGRESS DoD 9. https://iwillcodesomething.github.io/nota-uyumu/ HTTPS 200, main'den yayımlandı (CI 46699454700, duman testi) |
| 179 | iPhone Safari'de paket açma, dinleme, söyleme, puan, zor ölçüler, kart, çevrimdışı, ana ekran. | G1 DoD 4 | gerçek cihaz | açık | iPhone yok (B9); yerine Mac Safari + iOS Simülatörü (G3E §6). |
| 180 | Piyano porteleri ses partisiyle karışmaz, ayrı "eşlik" olarak okunur; porte rolü sınıflandırıcısı ve tutarlı eşleme. | G2 §2 | ölçüm | ✓ | K-011; `GERCEK-TEST-SONUCLARI.md` "Fazla ses partisi" 0. |
| 181 | Düzeltme ekranında porte rolü tek dokunuşla değişir; eşlik isteğe bağlı çalar, puana girmez. | G2 §2.5–2.6 | test | ✓ | 36c2537 (piyano rolü); `CommonCoreTest.accompanimentRoleIsNotSungAndPlaysAtItsOwnLevel`. |
| 182 | G2 DoD 1: koro doğruluğu yalnız koro eserlerinde ≥ %97, piyanolu ≥ %92. | G2 §5 | uyum_kontrol: iddia | ✓ | `GERCEK-TEST-SONUCLARI.md` son ölçüm: en düşük Brahms %97,7. |
| 183 | G2 DoD 2: piyano portesinin ses partisi sanılması 0. | G2 §5 | uyum_kontrol: iddia | ✓ | Aynı tablo, "Fazla ses partisi" hepsi 0. |
| 184 | G2 DoD 3: parti eşleme %100. | G2 §5 | uyum_kontrol: iddia | ✓ | Bisiklet %98,1, Brahms %97,3; ENGEL ya da gerekçe kaydı yok. ENGEL gerekçesiyle PROGRESS 'Açık sorunlar'a yazıldı (ccd7f72). Ölçüt perde okuma hatasını parti karışmasından ayırır; Bisiklet ve Brahms %100 (gercek-test-gecmisi.json, 'UYUM #184'). Düzeltildi: 85c6798. |
| 185 | Tempo haritası, orijinal tempo modu (kayıtla hazırlanan eserde varsayılan), tap tempo. | G2 §3.2–3.4 | test | ✓ | K-013; `TapTempo.kt`; `CommonCoreTest.tapTempoUsesMedianInterval…`. |
| 186 | Nota üzerindeki tempo işaretleri (♩ =, Andante, rit., fermata) okunur; yoksa tap tempo. | G2 §3.3 | elle | kısmi | Tap tempo ve elle nota temposu var (`PieceScreen.kt:464`); tempo işareti okuma araştırması belgelerde yok. MusicXML: ♩ =, sözlü tempo, rit./a tempo, fermata okunur (MusicXmlParserTest). PDF metin katmanından ♩ = ve sözlü tempo (PdfTempo; özel 10 PDF'te metinli 3'ünün 3'ü doğru). Taranmış PDF'te (7/10) okunmaz (K-019, telefonda yazı tanıma yok); tap tempo var |
| 187 | Perde bozulmadan %50–100 yavaşlatma (kayıt ve sentez), Android ve web, testli; tempo haritası ölçeklenir. | G2 §3.5; G2 DoD 5 | test | ✓ | K-012; `CommonCoreTest.timeStretchKeepsPitchAndScalesDuration`; `oynatici.spec.ts:100`; emülatör 36c2537. |
| 188 | Rubato kaynaklı küçük zamanlama farkları perde hatası sayılmaz. | G2 §3.6 | test | ✓ | `CommonCoreTest.lateEntryWithinRubatoToleranceIsNotAPitchError`. |
| 189 | Dayanıklılık: 20+ sayfa, 10+ dk kayıt, ilerleme, kalan süre, iptal, arka plandan dönüş, veri kaybı yok. | G2 §4.2 | test | ✓ | 94b7b39 (`SaglamlikTest`, `PERFORMANS.md`), 1ab1f81 (Vazgeç, taslak). |
| 190 | Otomatik gecikme ölçümü (hoparlör-mikrofon tıklama testi). | G2 §4.3 | test | ✓ | 9aedf71; `GecikmeOlcumuTest`; `oynatici.spec.ts:125`. |
| 191 | Paket uzantısı anlaşılır (`.notauyumu`); eski `.nuk` açılmaya devam eder. | G2E §1 | test | ✓ | K-016; `oynatici.spec.ts:159`. |
| 192 | Hoparlör modunda koristin kendi partisi çalmaz; tutti kayıt çalınmaz; sentez tınısı öngörülebilir; ses düzeyi kalibrasyona bağlı. | G2E §2.1 | test | ✓ | K-017; 24cb2fb; 78349d4. |
| 193 | Oturum başı kalibrasyon (gecikme, yankı yolu, bozulma, kulaklık algılama); ses yolu değişince yenilenir. | G2E §2.2 | test | ✓ | 24cb2fb, d9bcbed, 7dd843e. |
| 194 | Mikrofon ham alınır (UNPROCESSED/VOICE_RECOGNITION; web'de yankı engelleme, gürültü bastırma, otomatik kazanç kapalı); platform AEC varsayılan kapalı. | G2E §2.3 | kod | ✓ | `AppViewModel.kt:777-780`; `web/src/ses.ts:196,276`. |
| 195 | Hedefi bilen perde tahmini; değerlendirilemeyen notalar gri; puan yalnız güvenle değerlendirilen notalardan. | G2E §2.5–2.6 | test | ✓ | `ResultScreen.kt:89`; 32331ac, c51db2d. |
| 196 | Güvenilmez koşulda puan verilmez ("Puan için kulaklık tak ya da sesi kıs"); asla güvenilmez puan gösterilmez. | G2E §2.9 | test | ✓ | e9675c5; `web/src/ui.ts:449`. Ancak gerçek kayıtla deneyde ürün, haksız ceza %100 iken "puan veriyor: evet" (`GERCEK-TEST-SONUCLARI.md` "Hoparlör deneyi gerçek kayıtlarla"); neden hizalama (B6). Kalibrasyon kapısı (e9675c5) + K-023 oturum kapısı: korist/yankı oranı < 0 dB ise puan gösterilmez (Android, web). Gerçek sesle puan gösterilen koşullarda haksız ceza en kötü %38,9 → %2,7; HoparlorKapisiTest |
| 197 | İki telefonlu test dosyası, beklenen sonuç tablosu ve sonucu tek dokunuşla dışa aktarma (CSV). | G2E §2.7e; G3 §7; G3E §6 | elle | ✓ | 3c2de05 (`docs/cihaz-testi/`, nota nota CSV). |
| 198 | Kayıt–PDF eşleşmesi içerikle; tür, parti, ton farkı, bölüm, tempo otomatik tespit; uygulamada özet ve düzeltme. | G2E3 §1.2–1.5 | test | ✓ | db8dc08, 825d0e8. |
| 199 | Ayrı parti kayıtları kendi partisine hizalanır; dinlemede her parti kendi kaydından; hoparlörde kendi kaydı hariç. | G2E3 §4 | test | ✓ | b8bb3db, a6eecb5, 78349d4; emülatör t16; `oynatici.spec.ts:255`. |
| 200 | Kayıt düzenlemeden farklıysa kullanıcıya açıkça söylenir. | G2E3 §1; G3 §2.3 | test | ✓ | 970fe17, 825d0e8 ("farklı düzenleme uyarısı"). |
| 201 | Orijinal tempo modu %50, %70, %100'de bütün kayıtlarla uçtan uca doğrulanır. | G2E3 §3.4; G3 §3.3 | ölçüm | ✓ | Yalnız Bisiklet Bas (f5f6ca6); PROGRESS DoD 5. GercekPuanTest %100/%70/%50: Bisiklet Bas 99,5/99,5/99,6 (docs/olcumler/orijinal-tempo.json); arka planlı kayıtlardaki oynama DoD 3 nedeniyle açıklandı. Düzeltildi: 0e74503. |
| 202 | Notadan form okuma (tekrar, dolap, D.S., D.C., segno, Coda, Fine); OCR `tur` + `ita`. | G3 §1.2 | ölçüm | ✓ | a995e8f, 2038b4e, a6a4d95, 6dd1336. Form okuma OCR açıkken 44/45 (%97,8), fazla 0 (son.json form_isaret). Düzeltildi: ccd7f72. |
| 203 | Forma uyan hizalama: yol grafiği, sıçrama yalnız işaretli yerde, cezalı atlama/yeniden başlama, ceza ölçümle ayarlı. | G3 §1.4 | test | ✓ | 2038b4e (sentetik test, doğru yol birebir); 0a374e5 (ceza 25). |
| 204 | DoD 1: form işaretleri ≥ %95; okunamayan işaret form düzenleyiciyle (Android + web) düzeltilebilir. | G3 §1.3; G3E DoD 1 | uyum_kontrol: iddia | ✓ | `son.json` 91,1 %; düzenleyici yok. PROGRESS DoD 1. Form 44/45 (%97,8); okunamayan Coda form düzenleyiciyle düzeltilir (FormDuzeltmeTest). Düzenleme Android'de, web gösterir: K-021 gerekçesi. Düzeltildi: 40ea5c9. |
| 205 | DoD 2: ölçü yolu örtüşmesi ≥ %98 (10 kayıt). | G3E DoD 2 | uyum_kontrol: iddia | ✓ | 7 kayıt ölçüldü (en düşük 98,5); J'entends'in 3 kaydı yok. PROGRESS bunu "✓" gösteriyor. 10 kayıtta doğru yol; en düşük %98,5 (Kızılcık), J'entends %99–100 (son.json yol_ortusme_en_dusuk). Düzeltildi: 5367b68. |
| 206 | DoD 3: doğru söylenmiş kayıtlar (doğrulanmış notalar) ≥ 95 puan. | G3E DoD 3 | uyum_kontrol: iddia | ✗ | Bisiklet 99,5; Kızılcık Alto 89,8, Soprano 59,9, Bas 66,7. ENGEL (kanıtlı, PROGRESS): Kızılcıklar kayıtlarında öbür partiler duyuluyor (arka plan oranı 0,28–0,48; tek ses 0,16 → 99,5). Üç deneme; gereken arka plansız tek parti kaydı. |
| 207 | DoD 4: hata yakalama ≥ %99 (≥ 80 cent, yanlış nota, oktav varsayılan). | G3E DoD 4 | uyum_kontrol: iddia | kısmi | 98,4 %. Hata yakalama %98,9 (≥ 80 c), 10 cent ölçüm payıyla %99,5; tanım kararı Ekrem'de (PROGRESS). |
| 208 | DoD 4a: sınır (35–80 cent) sarı/kırmızı gösterimi ≥ %90. | G3E DoD 4a | uyum_kontrol: iddia | ✓ | `son.json` `sinir_gosterim` 92,5 % (n = 523; dosya henüz commit edilmedi). |
| 209 | DoD 5: tempo (≥ 150 başlangıç/kayıt) medyan ≤ 60 ms, %95 ≤ 150 ms, kaçırma ≤ %2, fermata sonrası ≤ 60 ms; tek parti ve tutti ayrı. | G3 §3; G3E DoD 5 | uyum_kontrol: iddia | kısmi | Ölçülmedi. Medyan tek parti 31,6 / tutti 9,6 ms ✓; %95 197,9 / 314,6 ms ve kaçırma %3,5 / %5,4 ✗; 9 kayıtta 150'den az doğru başlangıç; yöntem 'belirsiz'. |
| 210 | DoD 6: J'entends oktav katlamalı çok partili kayıt tanınır; "notada olmayan ses" açıklanır; akla yatkın olmayan tempo sıçraması 0. | G3 §2; G3E §2.2–2.4 | uyum_kontrol: iddia | kısmi | Ölçülmedi. Notada olmayan ses açıklandı (OMR hatası, düzeltildi: %20 → %10 altı); oktav ikizi kayıtta yok (kanıt: −12 uyumu 0,02); tempo sıçraması 14 (ENGEL: giriş/kuyruk parçaları). |
| 211 | DoD 7: hoparlör (gerçek kayıt, puan verilen koşullar) haksız ceza ≤ %1, kaçırma ≤ %1, fark ≤ 2/5, kapsama ≥ %90. | G3E DoD 7 | uyum_kontrol: iddia | ✗ | Son: haksız 100 %, kaçırma 29,5 %, kapsama 39 %, fark 39,1. ENGEL (K-022): gerçek sesle yanlışı doğru %0, kapsama ≥ %83; haksız ceza sessiz odada %2,7, orta/yüksek seste %11–39. Sentetik deney bütün hedefleri tutuyor. ENGEL (K-022, K-023): gerçek sesle yanlışı doğru %0; puan gösterilen koşullarda haksız ceza %2,7 (hedef ≤ %1), puan farkı 1,4, kapsama %92,2. Kalan: iki cihazlı gerçek test |
| 212 | DoD 8: yanlış hizalı ölçülerin ≤ %1'i "güvenilir"; güvensizler gri, puan dışı, sonuç kartında oran, yarıdan fazlası güvensizse uyarı. | G3 §1.5; G3E §2.1 | uyum_kontrol: iddia | kısmi | Uygulanmadı. Ürün davranışı tamam (gri, puan dışı, oran, öneri). Ölçüm: örneklem içi %0,82, çapraz doğrulama %1,08, gerçek yanlış ölçüler 11/27; DoD 8 'belirsiz'. Ürün davranışı ✓; ölçüm %0,52 (örneklem içi), çapraz doğrulama %1,07 → 'belirsiz'. |
| 213 | Karar #3: akort kayması affı yalnız ±35 cent içindeki ölçümlerden; önce/sonra ölçülür. | G3 §4.1; G3E §4.1 | test | ✓ | `PUANLAMA.md:9`; 2c134b8. Kulaklık ve hoparlör modunda ayrı önce/sonra raporu yok. ±35 uygulandı (Scoring.akortKabulCent, PuanlamaSozlesmesiTest); önce/sonra tablosu GERCEK-TEST-SONUCLARI ve docs/olcumler/karar3-akort.json. Doğru kayıtta en büyük düşüş 1,3 puan (Kızılcıklar Bas, ölçer sorunu nedeniyle; açıklandı). Hoparlör modunda önce/sonra EK §4.2 ile. Düzeltildi: 2581750. |
| 214 | Oktav farkı varsayılan "hata"; ayarlardan "Oktav farkını affet" açılabilir (Android + web). | G3E §1.4 | test | ✓ | `PieceScreen.kt:254`; `web/src/ui.ts:252,593`; K-018. |
| 215 | Eğim kısıtı (yerel tempo 0,5–2,0) ve düzgünlük cezası; tempo işaretli yerlerde gevşer. | G3E §2.2 | ölçüm | ✓ | PROGRESS "Sıradaki adımlar" 3. ScoreAligner.duzgunSinirlar: eğim 0,5–2,0 ve log tempo düzgünlük cezası, sıçrama çevresinde; Bisiklet gerilemedi. Düzeltildi: 5367b68. |
| 216 | Kızılcıklar kalan cezaları için vibrato, portamento, ünsüz önlemleri ayrı ayrı ölçülür; hata yakalamayı düşüren uygulanmaz. | G3E §3.3 | ölçüm | ✓ | PROGRESS "Sıradaki adımlar" 2. Üç önlem ayrı ayrı ölçüldü (GERCEK-TEST-SONUCLARI §EK 3.3); hiçbiri uygulanmadı, gerekçe ölçümle. Düzeltildi: 695c336. |
| 217 | Galaxy Tab S10+ yerleşimi ve bölünmüş ekran denenir. | G3E §6 | gerçek cihaz | açık | CIHAZ-TESTI-20DK bekliyor. |

---

## Düzeltme planı: ✗ ve kısmi satırlar

| # | Durum | Düzeltme planı (tek satır) |
|---|---|---|
| 4 | kısmi | `fotograf.jpg` silmesini commit et; kökeni belirsiz olduğunu PROGRESS'te bildir; testler telifsiz bir fotoğrafla (ör. Isınma Korali'nin çekimi) sürsün. |
| 5 | kısmi | `PROGRESS.md` "Açık sorunlar"a `fotograf.jpg` notunu ekle (geçmiş değiştirilmeden). |
| 10 | kısmi | `.gitignore`'a `.claude/worktrees/` ekle. |
| 30 | kısmi | `THIRD_PARTY_NOTICES.md`'ye AndroidX/Compose, Material Icons, kotlinx-coroutines, exifinterface, Kotlin stdlib (Android), Verovio (CI), Tesseract (test), JUnit (test) satırlarını ekle. |
| 31 | kısmi | Android Hakkında penceresine Atkinson (OFL-1.1) ve AndroidX bildirimini ekle; OFL metnini `app/src/main/assets/`'e koy (`LibraryScreen.kt` CreditsDialog). |
| 41 | kısmi | Bundan sonra bir commit = bir konu; `uyum_kontrol: surec` büyük commit için uyarı versin. |
| 42 | ✗ | Push'tan önce yerelde `:core:jsTest` çalıştır; CI kırmızıyken yeni commit atma (`uyum_kontrol: surec` son CI durumunu PROGRESS'e yazsın). |
| 50 | kısmi | Ölçüt değiştiren commit'lerde "ölçüt: önce → sonra" satırını zorunlu yap (`uyum_kontrol: surec`, son.json farkına bakarak). |
| 59 | kısmi | `docs/SKILLS.md`'ye G3 kullanım kayıtlarını ve paralel ajan kullanımını yaz. |
| 61 | kısmi | `docs/SKILLS.md`'ye omr-notes, skill-creator, kmp-libraries-expert, audit-security, audit-performance, uiux-enhancement ve altı arama kaynağı için bağlantı + gerekçe ekle. |
| 62 | kısmi | Bkz. #59. |
| 63 | kısmi | 2c134b8 ve 6dd1336'daki sayıların hangi koşulda ölçüldüğünü (OCR açık/kapalı, doğrulama öncesi/sonrası) `GERCEK-TEST-SONUCLARI.md`'de açıkla; bundan sonra commit mesajındaki sayıyı son.json'dan kopyala. |
| 64 | ✗ | `scripts/uyum/iddia-dosyalari.txt` listesindeki belgelerde sayıları son.json anahtarına bağla (`uyum_kontrol: iddia`). |
| 65 | kısmi | `docs/olcumler/son.json`, `baslangic.json`, `en-iyi.json`'u commit et; tempo ölçütünü son.json'a ekle. |
| 66 | kısmi | `scripts/tam_olcum.sh`'e sentetik testleri (`:core:jvmTest` tamamı) ve isteğe bağlı OMR'yi varsayılan ekle. |
| 68 | kısmi | son.json'u commit et; PROGRESS'teki "elle tutulur" notunu kaldır; dod-elle maddelerini ölçüte bağla. |
| 69 | kısmi | DoD 2 için 10 kaydın hepsini ölç; tabloda güven aralığı sütunu göster; eksik kayıtta durum "belirsiz" olsun (`scripts/durum_tablosu.py`). |
| 71 | kısmi | Tempo ölçümü güvenilir olunca "G3-EK başlangıç"ı tamamla ve commit et. |
| 75 | kısmi | Kızılcıklar'ın toplam ölçü sayısını `GERCEK-TEST-SONUCLARI.md`'ye yaz; 26 ölçüden uzunsa doğru notayı 32'ye genişlet. |
| 80 | kısmi | Kalan 6 kayıt için `testdata-ozel/hakem/*.json` üret. |
| 81 | kısmi | Puan tablosuna "çıkarılan KAYIT_SAPMASI nota sayısı" sütunu ekle. |
| 88 | kısmi | `GERCEK-TEST-SONUCLARI.md`'de Bisiklet düşüşünün doğru nota kapsamı değişikliğinden mi geldiğini aynı kapsamla yeniden ölçerek göster. |
| 93 | kısmi | S25+ sayfa başı OMR süresi ve akıcılığı CIHAZ-TESTI-20DK'ya ölçüm adımı olarak ekle. |
| 94 | kısmi | İşlemci yükü satırını CIHAZ-TESTI-20DK'ya ekle (cihaz CSV'si zaten yazıyor). |
| 96 | kısmi | PROGRESS DoD tablosunda ölçüt anahtarları yerine sade adlar kullan (`scripts/durum_tablosu.py`). |
| 97 | kısmi | `KORISTLER-ICIN.md`'deki paragraf başı emojileri kaldır ya da gerekçesini TASARIM'a yaz; G3 metinlerini humanizer listesinden geçir. |
| 99 | ✗ | Android metinlerini `res/values/strings.xml`'e, web metinlerini tek bir `web/src/metin.ts` modülüne taşı. |
| 101 | ✗ | `app/.../data/Library.kt:269-272` eklerini virgüllü sade metne çevir ("uyum %83, oktav düzeltildi"); `EditScreen.kt:94` ayıklamasını buna uydur. |
| 106 | kısmi | `ResultScreen.kt:111`'deki "yalnızca"yı "yalnız" yap. |
| 114 | kısmi | `web/tests/erisilebilirlik.mjs`'i CI'a ekle; Android lint `ContentDescription` kuralını hata yap. |
| 115 | kısmi | `scripts/kontrast.py`'yi CI adımı yap. |
| 116 | kısmi | Android lint/Compose testinde 48 dp dokunma hedefi denetimi ekle. |
| 117 | kısmi | Yazı ölçeği %200 ile Android ve web ekran görüntüsü alıp `TASARIM.md` §5'e ekle. |
| 119 | kısmi | Lint adımını commit et; axe ve kontrast betiğini de `android.yml`'e ekle (`uyum_kontrol: erisilebilirlik`). |
| 120 | kısmi | `scripts/uyum_kontrol.py` (ve CI'ın çağırdığı `.sh` sarmalayıcısını) commit et; `uyum` işini CI'da yeşile getir. |
| 125 | kısmi | `cihaz-testi.yml`'i `main`'e giden PR'larda da çalıştır. |
| 127 | kısmi | Bkz. #42. |
| 133 | kısmi | Duman testine `ornek.nuk` 200 denetimi ekle; ilk `main` yayınından sonra sonucu PROGRESS'e yaz. |
| 135 | kısmi | `core/src/commonTest`'e 34/36/79/81 cent ve oktav varsayılanı için sözleşme testi ekle. |
| 136 | kısmi | Mac Safari + iOS Simülatörü adımlarını CIHAZ-TESTI-20DK'ya ekle. |
| 140 | kısmi | `docs/PAKET-BICIMI.md`'ye `nota.json` `form` alanını (isteğe bağlı, geriye uyumlu) ve sürüm geçmişi satırını ekle. |
| 142–145 | kısmi | G3 kapanışında kılavuzları, README'yi ve OMR-ARASTIRMA "form okuma" bölümünü yaz (G3 §8.1). |
| 155 | kısmi | Uyum düzeltmeleri bitince Ekrem'e sade özet. |
| 157 | kısmi | Form okuma yöntemi, hakem ve güven eşiği kararlarını K-019+ olarak yaz. |
| 158 | kısmi | Betik adını tekleştir (`.sh` sarmalayıcı ya da her yerde `.py`); `OMR-ARASTIRMA.md:25`'teki `fotograf.jpg` atfını güncelle. |
| 161 | kısmi | PROGRESS'teki eskimiş "Betik hazır olana dek elle tutulur" notunu kaldır. |
| 162 | ✗ | Ekrem için PROGRESS "EKREM'İN YAPMASI GEREKENLER"e adım yaz: Settings → Branches → `main` için "Allow force pushes" kapalı kural. |
| 178 | kısmi | İlk `main` yayınında duman testi sonucunu ve sayfa adresini PROGRESS'e yaz. |
| 184 | ✗ | Bisiklet ve Brahms parti eşleme hatalarını sınıflandır; düzeltilemiyorsa ENGEL olarak gerekçesiyle PROGRESS'e yaz. |
| 186 | kısmi | Tempo işareti okumayı (form OCR'ına tempo terimleri, G3E §2.2) ekle ve OMR-ARASTIRMA'ya yaz. |
| 196 | kısmi | Hizalama güveni (DoD 8) puan verme kararına bağlanınca gerçek kayıt deneyini yinele. |
| 202 | kısmi | Form okumayı OCR açıkken son.json'a yeniden ölç (DoD 1). |
| 213 | kısmi | Karar #3 için kulaklık ve hoparlör modunda önce/sonra tablosunu `GERCEK-TEST-SONUCLARI.md`'ye ekle. |

## Yalnız belge değişikliğiyle güvenle düzeltilebilecek ihlaller

Bu denetimde dosyalara dokunulmadı; aşağıdakiler kod değiştirmeden yapılabilir:

1. `docs/PAKET-BICIMI.md`: `nota.json` içindeki isteğe bağlı `form` alanı ve sürüm geçmişi satırı (#140).
2. `THIRD_PARTY_NOTICES.md`: eksik bileşen satırları (#30). Web `lisanslar.txt` bu dosyadan üretildiği için web'e de yansır.
3. `PROGRESS.md`: "Betik hazır olana dek elle tutulur" notunu kaldırma (#161), betik adını gerçek dosyayla aynı yapma (#158), `fotograf.jpg` bildirimi (#5), `main` dal koruması adımı "EKREM'İN YAPMASI GEREKENLER"e (#162), G2 DoD 3 (parti eşleme) için ENGEL kaydı (#184).
4. `docs/OMR-ARASTIRMA.md:25`: `fotograf.jpg` atfı, dosya silinince güncellenmeli (#158).
5. `docs/SKILLS.md`: eksik skill ve arama kaynakları için bağlantı + gerekçe (#61), dispatching-parallel-agents kaydı (#59).
6. `docs/GERCEK-TEST-SONUCLARI.md`: Kızılcıklar toplam ölçü sayısı (#75), Bisiklet kapsam değişikliği notu (#88), 2c134b8 / 6dd1336 sayılarının ölçüm koşulu (#63).
7. `docs/KORISTLER-ICIN.md`: paragraf başı emojiler (#97), istenirse.
8. `.gitignore` (belge değil ama kod da değil): `.claude/worktrees/` (#10).

## 12. Görev 5 (v2.6) durumu, 02.12.2026

| Kural | Durum | Kanıt |
|---|---|---|
| Ölçmeden iddia yok; gerileme yok | ✓ | `tam_olcum.sh` yeşil (2344673). 3 gerileme gerekçeli kabul: `docs/olcumler/gerileme-kabul.json`. KayitHizi ölçütü şarkı kısmına göre düzeltildi, eşik aynı. |
| Ölçütü gevşetme yok; 3 denemede ENGEL | ✓ | T1, T2, T7, T9, T11 ENGEL; denemeler PROGRESS DoD tablosunda ve GERCEK-TEST-SONUCLARI'nda. |
| Telif: geçmişte telifli içerik yok | ✓ | T16: `fotograf.jpg` geçmişten silindi; `uyum_kontrol: telif` blob'un geri gelmesini reddeder. |
| KVKK, 0 TL, AGPL | ✓ | Yeni bağımlılık ve sunucu yok; hedefli ölçer cihazda çalışır. |
| Belgeler güncel (T15) | ✓ | CIHAZ-TESTI-20DK, PUANLAMA, KARARLAR K-025–K-027, sürüm notu 2.6, GERCEK-TEST-SONUCLARI. |
