# PROGRESS — Görev 2: profesyonel kullanıma hazırlık

> Hiç bağlamı olmayan yeni bir oturum yalnızca bu dosyayı okuyarak devam edebilmelidir.
> Görev tanımı: `docs/GOREV-2.md` (önceki görev: `docs/GOREV.md`; kuralları geçerli). Kararlar: `docs/KARARLAR.md`.

## Oturum başlangıcı (her yeni oturumda)

1. Skill'ler: `SessionStart` hook'u `scripts/skills_kur.sh`'i çalıştırır (`.claude/settings.json`). Hook çalışmadıysa elle çalıştır. Skill'ler `.claude/skills/` altındadır (git dışı); Skill aracında görünmüyorsa `SKILL.md`'yi Read ile okuyup uygula.
2. Gerçek test dosyaları: `testdata-ozel/` (git dışı, **asla commit edilmez**). Bulut oturumu yeniden başlarsa bu klasör boş olur; Ekrem'in yüklediği PDF'ler `/root/.claude/uploads/<oturum>/` altındadır, `testdata-ozel/<ad>.pdf` olarak kopyala (dosya adındaki `xxxxxxxx-` önekini at). Doğru notalar `testdata-ozel/dogru/*.txt` (kaybolursa `docs/GERCEK-TEST-SONUCLARI.md`'deki kapsamla yeniden yazılmalı).
3. Ölçüm: `python3 scripts/gercek_olcum.py --etiket "<ne değişti>" [--eser a,b]` → `docs/GERCEK-TEST-SONUCLARI.md`.
4. Yerel derleme: Android SDK `/opt/android-sdk` (yoksa `docs/KARARLAR.md` K-003), `local.properties` içinde `sdk.dir`. Kotlin/JS için `-PyerelNode`.

## Definition of Done (Görev 2)

| # | Ölçüt | Hedef | Durum |
|---|---|---|---|
| 1 | Koro partisi nota doğruluğu (gerçek dosyalar, elle düzeltmeden önce) | koro ≥ %97, piyanolu ≥ %92; J'entends önce/sonra | başlangıç: koro (Kırlara Doğru) %100; J'entends %70,4 |
| 2 | Piyano portesinin ses partisi sanılması | 0 | başlangıç: J'entends'te piyano ses partisi sayılıyor |
| 3 | Parti eşleme | %100 | başlangıç: J'entends %58,5 |
| 4 | Tempo haritası nota başlangıç hatası | medyan ≤ 60 ms, %95 ≤ 150 ms | ölçülmedi — **çalışma sesi verilmedi** (aşağıda) |
| 5 | Orijinal tempo modu + perde bozulmadan %50–100 yavaşlatma | Android + web, testli | yapılmadı |
| 6 | Model kaynağı kalıcı ayrı sürümde | CI ondan alıyor | yapılmadı |
| 7 | Testler: core JVM+JS, Playwright Chromium+WebKit, emülatör uçtan uca; CI yeşil | | Chromium var; WebKit ve emülatör senaryosu yok |
| 8 | Yayın: imzalı APK + canlı web + Türkçe sürüm notları | | APK var; web Pages ayarını bekliyor |
| 9a | Skill'ler kurulu, kanıtlı | | **kuruldu** (24 skill, `scripts/skills_kur.sh`, hook); kanıtlar yazılıyor |
| 9b | Tasarım ve metin: yapay zekâ izleri giderildi, öncesi/sonrası | | yapılmadı |
| 9 | Belgeler | | yapılmadı |

## Koro v1 (tamamlandı) — özet

PR #4 ve #5 ile `main`'e girdi; v2.2.38 imzalı APK yayımlandı. Koro Paketi (`.nuk`), Android'de Eser Hazırla akışı ve nota düzeltme ekranı, sonuç kartı, Kotlin Multiplatform çekirdek (jvm + js), web oynatıcı (PWA, Chromium'da 12/12 e2e), OMR araştırması (`docs/OMR-ARASTIRMA.md`). Açık kalan: GitHub Pages ayarı (Ekrem) ve gerçek cihaz denemesi. Ayrıntı: git geçmişi ve `docs/`.

## Aktif iş

- İş paketi A (piyanolu eserlerde parti eşleme). Kök neden bulundu: `OmrScoreBuilder.assignParts` porteyi sistem içindeki sırasıyla partiye bağlıyor; piyano tespiti yalnızca 5+ porteli sistemlerde. J'entends'te 11–12. sayfada solo porte eklenince (5 porte) S→A, A→piyano kayıyor; piyano sağ eli her yerde "ses partisi" sayılıyor.

## Sıradaki 3 adım

1. Porte rolü sınıflandırıcısı (söz şeridi, küme/köşeli parantez, akor yoğunluğu, ses aralığı) + sistemler arası tutarlı eşleme; J'entends ve diğer piyanolu eserlerde ölç.
2. C1: homr 566 modellerini kalıcı bir GitHub sürümüne yükle (`homr-modelleri-566`), betiği oraya geçir.
3. D: ekran görüntüleriyle tasarım denetimi (`docs/TASARIM.md`).

## Açık sorunlar / ENGEL

- **ENGEL (tempo, DoD 4):** Ekrem bu oturuma yalnızca PDF verdi; **çalışma sesi (kayıt) yok**. Tempo haritasının gerçek kayıtlarla ölçümü yapılamaz. Sentetik kayıtlarla (bilinen zamanlamalı, rubato ve fermatalı sentez) geliştirilip ölçülecek.
- GitHub Actions artifact'ları bu oturumdan indirilemiyor (ağ politikası); CI çıktıları günlükten okunuyor.

## EKREM'İN KARARI GEREKİYOR

1. **Çalışma sesleri:** Tempo hedefini (DoD 4) gerçek kayıtla ölçebilmem için en az 2 eserin çalışma sesini (ör. J'entends ve bir a cappella eser; mp3/m4a) bu oturuma yükle. Bunlar da `testdata-ozel/`'e girer, commit edilmez.
2. **Gerçek dosyalarla CI (isteğe bağlı):** İstersen ayrı bir **private** repo aç, test PDF'lerini oraya koy ve okuma token'ını bu repoya `OZEL_TEST_TOKEN` adıyla secret olarak ekle. Eklemezsen gerçek dosyalarla ölçüm yerelde yapılır, CI sentetik testlerle devam eder.

## EKREM'İN YAPMASI GEREKENLER (karar değil, tek tıklık ayar)

1. **GitHub Pages:** depo → Settings → Pages → Source: **GitHub Actions**. Sonra Actions → son "Test ve APK" (main) → Re-run all jobs. Adres: https://iwillcodesomething.github.io/nota-uyumu/
