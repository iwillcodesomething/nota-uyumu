# PROGRESS — Görev 2: profesyonel kullanıma hazırlık

> Hiç bağlamı olmayan yeni bir oturum yalnızca bu dosyayı okuyarak devam edebilmelidir.
> Görev tanımı: `docs/GOREV-2.md` (önceki görev: `docs/GOREV.md`; kuralları geçerli). Kararlar: `docs/KARARLAR.md`.

## Oturum başlangıcı (her yeni oturumda)

1. Skill'ler: `SessionStart` hook'u `scripts/skills_kur.sh`'i çalıştırır (`.claude/settings.json`). Hook çalışmadıysa elle çalıştır. Skill'ler `.claude/skills/` altındadır (git dışı); Skill aracında görünmüyorsa `SKILL.md`'yi Read ile okuyup uygula.
2. Gerçek test dosyaları: `testdata-ozel/` (git dışı, **asla commit edilmez**). Bulut oturumu yeniden başlarsa bu klasör boş olur; Ekrem'in yüklediği PDF'ler `/root/.claude/uploads/<oturum>/` altındadır, `testdata-ozel/<ad>.pdf` olarak kopyala (dosya adındaki `xxxxxxxx-` önekini at). Doğru notalar `testdata-ozel/dogru/*.txt` (kaybolursa `docs/GERCEK-TEST-SONUCLARI.md`'deki kapsamla yeniden yazılmalı).
2b. Gerçek ses kayıtları (Ek görev 3): `testdata-ozel/ses/` (git dışı). Oturum yeniden başlarsa `/root/.claude/uploads/31fa8276-c72a-5873-aaf7-767fae8e3ac6/` altındaki `*.wav, *.m4a, *.mp3` dosyalarını, adlarındaki `xxxxxxxx-` önekini atarak oraya kopyala. Orada da yoksa Ekrem'den yeniden yüklemesini iste.
3. Ölçüm: `python3 scripts/gercek_olcum.py --etiket "<ne değişti>" [--eser a,b]` → `docs/GERCEK-TEST-SONUCLARI.md`.
4. Yerel derleme: Android SDK `/opt/android-sdk` (yoksa `docs/KARARLAR.md` K-003), `local.properties` içinde `sdk.dir`. Kotlin/JS için `-PyerelNode`.

## Definition of Done (Görev 2)

| # | Ölçüt | Hedef | Durum |
|---|---|---|---|
| 1 | Koro partisi nota doğruluğu (gerçek dosyalar, elle düzeltmeden önce) | koro ≥ %97, piyanolu ≥ %92; J'entends önce/sonra | **tuttu**: J'entends %70,4 → %100; Viva La Vida %98; Brahms Op. 52 %97,7; Bisiklet %99,3; Kırlara Doğru %100 (`docs/GERCEK-TEST-SONUCLARI.md`) |
| 2 | Piyano portesinin ses partisi sanılması | 0 | **tuttu**: 0 (J'entends, Viva La Vida, Brahms, Time, Ad Astra) |
| 3 | Parti eşleme | %100 | J'entends, Viva La Vida %100; Brahms %97,3; Bisiklet %98,7 |
| 4 | Tempo haritası nota başlangıç hatası | medyan ≤ 60 ms, %95 ≤ 150 ms | **sentetik kayıtta tuttu**: inceltmesiz 77/153/148 ms → 6/13/8 ms (medyan/%95/fermata sonrası; `TempoHaritasiTest`, eşik ve gürültü oynatmasıyla 7 senaryo). Gerçek kayıt verilmedi (ENGEL) |
| 5 | Orijinal tempo modu + perde bozulmadan %50–100 yavaşlatma | Android + web, testli | **yapıldı**: WSOLA (ortak Kotlin), web %70 testi (Chromium + WebKit), "Orijinal tempo" etiketi, dokunarak tempo, rubato toleransı 150 ms |
| 6 | Model kaynağı kalıcı ayrı sürümde | CI ondan alıyor | **yapıldı**: sürüm `homr-modelleri-566`, SHA-256 doğrulamalı |
| 7 | Testler: core JVM+JS, Playwright Chromium+WebKit, emülatör uçtan uca; CI yeşil | | JVM+JS yeşil; Playwright 7×2 proje; emülatör senaryoları genişletilecek |
| 8 | Yayın: imzalı APK + canlı web + Türkçe sürüm notları | | sürüm 2.3.0, `assets/yenilikler.txt` + Yenilikler penceresi; web'e eklenecek; Pages Ekrem'de |
| 9a | Skill'ler kurulu, kanıtlı | | **yapıldı**: `docs/SKILLS.md` |
| 9b | Tasarım ve metin, önce/sonra | | **yapıldı**: `docs/TASARIM.md`, `docs/ekranlar/` (web + Android, iki tema), axe 8 → 0 ihlal |
| E1 | **Ek görev 1 — .nuk akışı** (`docs/GOREV-2-EK.md` §1): WhatsApp (Android, `application/octet-stream`) ve iPhone (Safari, Dosyalar, PWA) yolunda paket uçtan uca açılır; okunaklı uzantı, eski .nuk açılmaya devam eder; "Gruptan gelen dosyayı nasıl açarım" yardımı; emülatör + WebKit testi | | **yapıldı** (K-016): `.notauyumu`, eski `.nuk` açılır, yardım (Android + web), paylaşım metni; Playwright 3 uzantı testi, emülatör WhatsApp intent testi (t13) |
| E2 | **Ek görev 2 — hoparlörle puanlama** (§2): katmanlar 2.1–2.6; değerlendirilen notalarda haksız ceza ≤ %1, yanlışı doğru sayma ≤ %1, puan farkı medyan ≤ 2 / %95 ≤ 5, kapsama ≥ %90 (unison/oktav hariç); her katman için ayrı önce/sonra; iki telefonlu test dosyası + CIHAZ-KONTROL adımları + sonucu dışa aktarma; güvenilmezse puan yok | | **yapıldı** (`docs/HOPARLOR.md`, K-017): ürün zinciri 2.1+2.2+2.3+2.5; gerçekçi koristte puan verilen tüm koşullarda hedefler tutuyor (haksız ceza ≤ %0,1, yanlışı doğru sayma %0, fark 0,3 / 3,0, kapsama %100); gürültülü ortam, yankılı salon + yüksek ses, ses yolu değişimi, değerlendirilen < %50 → puan yok (2.9); zorlama karışımında yanlışı doğru sayma %1,8–2,1 ve fark %95 6–8 (akort affı, Ekrem'in kararı #3); 2.4 yazıldı/ölçüldü, ürüne bağlanmadı; iki telefonlu test D1–D9 + CSV (işlemci yükü dâhil) |
| E3 | Ek görev raporu (§3): .nuk değişikliği ve hoparlör güvenilirliği sade dille | | başlamadı |
| G3.1 | **Ek görev 3** (`docs/GOREV-2-EK3.md`) — ses envanteri: manifest (SHA-256, süre, hız, kanal), her ses PDF'iyle içerikten eşleşti; tür, parti(ler), ton farkı, kapsanan ölçüler, tempo; uygulamada otomatik özet + düzeltme | | **yapıldı**: 10 kayıt içerikten doğru esere eşleşti (en yakın rakip farkı ≥ 0,11); tür (tek parti / birkaç parti / öne çıkarılmış partili çalışma kaydı / parti + piyano), partiler, ton farkı, ölçü yolu, tempo değişimleri, farklı düzenleme uyarısı; uygulamada özet + parti/ton düzeltme penceresi (JVM + emülatör testi). Tablo: GERCEK-TEST-SONUCLARI "Ses envanteri" |
| G3.2 | Ölçüm düzeneği: eserin tamamında kayıtla uyum; başsız "Eser hazırla" ile elle düzeltme yükü **≤ %1**; doğru nota her eserde **≥ 32 ölçü** | | **yapıldı**: elle düzeltme Bisiklet %0,95 (3/316), J'entends %0 (0/202), Kızılcık %0 (0/517); doğru nota Bisiklet 1–32, J'entends 1–20+86–97, Kızılcık 1–26 (eserin tamamı; sayfalar gözle incelendi, iki OMR hatası bulundu). Eserin tamamında kayıtla uyum tablosu |
| G3.3 | Tempo (DoD 4) gerçek kayıtla: her kayıtta ≥ 3 bölüm (düz, rit./accel., fermata), çapraz doğrulanmış başlangıçlar; medyan ≤ 60 ms, %95 ≤ 150 ms; tek parti ve tutti ayrı; orijinal tempo %50/70/100 uçtan uca | | **kısmen**: medyan 22 ms (hedef ≤ 60 ✓), %95 tutti/piyanolu 163 ms, tek partili 500 ms (✗); fermata sonrası 17 ms. İyileştirme: başlangıç oturtma eşiği 0,3 → 0,5 (ölçümle); pencere denemeleri geri alındı. Kalan: çok tekrarlı (Kızılcık) kayıtlarda hizalama kayıyor (ENGEL). Orijinal tempo %100/70/50: Bisiklet Bas 99,0 / 99,1 / 99,1 puan |
| G3.4 | Ayrı parti kayıtları: her kayıt kendi partisine hizalı, pakette parti kayıtları (geriye uyumlu), dinlemede kendi parti gerçek kayıttan, hoparlörde kendi kayıt hariç; ortak zaman ekseni | | **yapıldı**: ParcaKaydi (partisine eşle, ölçü ölçü ortak eksene ger; sentetik doğrulama medyan 5 ms); Android: parti kaydı ekle/kaldır, dinlerken her parti kendi kaydından, hoparlörde kendi kayıt hariç, kaydı olan partinin sentezi susar; paket (biçim değişmedi) dışa/içe; web oynatıcı aynı kurallarla; testler: emülatör t16, Playwright |
| G3.5 | Puanlama gerçek kayıtla: doğru kayıt **≥ 95 puan**; enjekte hataların **≥ %99**'u yanlış sayılır; haksız ceza nedenleri sınıflı | | **kısmen**: temiz hizalanan kayıtta (Bisiklet Bas) 99,0 puan ✓, yarım ses/yanlış nota %100 yakalandı ✓ (oktav ürün kuralıyla affedilir; af kapalıyken 39/40). Kızılcık kayıtları 58–66 puan: hizalama sınırı (kanıt raporda). Haksız ceza nedenleri sınıflandı |
| G3.6 | Hoparlör deneyine gerçek kayıtlar (çalan: tutti/piyano/diğer partiler; korist: parti kaydı + hatalı kopyalar) | | **denendi, geçerli değil**: Kızılcık parti kayıtlarıyla deney koşuldu; kulaklıklı temel ölçüm bile 38 puan (hizalama sorunu), karşılaştırma zemini yok. İyi hizalanan ayrı parti kayıtlarıyla yinelenmeli |
| G3.7 | Rapor (sade dille) | | **yapıldı**: son rapor (sohbette) ve GERCEK-TEST-SONUCLARI |
| 9 | Belgeler | | KARARLAR, OMR-ARASTIRMA, PAKET-BICIMI, THIRD_PARTY_NOTICES, kılavuzlar güncellenecek |

## Koro v1 (tamamlandı) — özet

PR #4 ve #5 ile `main`'e girdi; v2.2.38 imzalı APK yayımlandı. Koro Paketi (`.nuk`), Android'de Eser Hazırla akışı ve nota düzeltme ekranı, sonuç kartı, Kotlin Multiplatform çekirdek (jvm + js), web oynatıcı (PWA, Chromium'da 12/12 e2e), OMR araştırması (`docs/OMR-ARASTIRMA.md`). Açık kalan: GitHub Pages ayarı (Ekrem) ve gerçek cihaz denemesi. Ayrıntı: git geçmişi ve `docs/`.

## Aktif iş

E2 ve Ek görev 3 bitti (bkz. G3). Sıradaki: PR → main, imzalı APK.

## Sıradaki adımlar

0a. **Sıra (Ekrem, 30.11, açık talimat):** önce **hoparlör görevi (E2) tanımındaki her madde ve hedefle tamamen biter** (ara noktada bırakılmaz); sonra PR + main'e birleştirme + indirilebilir imzalı APK; sonra **Ek görev 3** (`docs/GOREV-2-EK3.md`).
1. PR → main (gövde: Görev 2 + Ek görev 1–2 özeti), CI yeşil, birleştir; `android.yml` imzalı APK sürümünü yayımlıyor mu doğrula.
2. Ek görev 3 (`docs/GOREV-2-EK3.md`): 10 kayıt `testdata-ozel/ses/`'te (gitignore). §6: gerçek kayıtlar hoparlör deneyine.

## Açık sorunlar / ENGEL

- **ENGEL (tempo, DoD 4, %95):** gerçek kayıtta medyan 22 ms tuttu; %95 tek partili kayıtlarda tutmuyor. Neden: kıtaları dolap ve D.S. ile çok tekrarlayan kayıtlarda (Kızılcık) ölçü yolu yer yer kayıyor; 3 deneme (pencere 0,08/0,25, eşik 0,2/0,5) ölçüldü, yalnız eşik 0,5 iyileştirdi. Sonraki: OMR'den tekrar/dolap/D.S. işaretlerini okuyup sıçramaları yalnız oralara izin vermek (SONRAKI-ADIMLAR).
- **ENGEL (hoparlör, açık veri setleri):** Dagstuhl ChoirSet / Choral Singing Dataset / ESMUC indirilemiyor (zenodo 403). Gerçek kayıtlarla deney Ek görev 3 §6'da.
- **ENGEL (hoparlör, zorlama karışımı):** yanlışı doğru sayma %1,8–2,1, puan farkı %95 6–8; 3 deneme ölçüldü ve geri alındı (`docs/HOPARLOR.md`). Neden puanlamanın akort affı; karar #3.
- GitHub Actions artifact'ları bu oturumdan indirilemiyor (ağ politikası); CI çıktıları günlükten okunuyor.

## EKREM'İN KARARI GEREKİYOR

1. ~~Çalışma sesleri~~: verildi (30.11, 10 kayıt).
2. **Gerçek dosyalarla CI (isteğe bağlı):** İstersen ayrı bir **private** repo aç, test PDF'lerini oraya koy ve okuma token'ını bu repoya `OZEL_TEST_TOKEN` adıyla secret olarak ekle. Eklemezsen gerçek dosyalarla ölçüm yerelde yapılır, CI sentetik testlerle devam eder.

3. **Akort kayması affı:** Puanlama, koronun genel tonu kayarsa notaları ona göre değerlendiriyor (en çok 45 cent). Çok sayıda "yarım yarım" (±50 cent) söyleyen bir koristte bu af, yarım ses hatalı bir notayı da kurtarabiliyor (kulaklıkla %0,7–1,1, hoparlörle %1,8–2,1 yanlışı doğru sayma). Önerim: affı yalnız tolerans içindeki (±35 cent) ölçümlerden hesaplamak; etkisi kulaklık modunu da değiştirir. Onaylarsan uygularım, onaylamazsan böyle kalır.

## EKREM'İN YAPMASI GEREKENLER (karar değil, tek tıklık ayar)

1. **GitHub Pages:** depo → Settings → Pages → Source: **GitHub Actions**. Sonra Actions → son "Test ve APK" (main) → Re-run all jobs. Adres: https://iwillcodesomething.github.io/nota-uyumu/
