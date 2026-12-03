# PROGRESS — Görev 6: v3.0, koroya gönderilecek sürüm

> Hiç bağlamı olmayan yeni bir oturum yalnızca bu dosyayı okuyarak devam edebilmelidir.
> Görev tanımı: `docs/GOREV-6.md` (önceki görevlerin kuralları geçerli: `docs/GOREV*.md`). Kararlar: `docs/KARARLAR.md`. Çalışma dalı: `ccr-c625953d-t56843`. Çıkış noktası: `main` = v2.6.246 (54cde5d).
> Ek kural: uygulama hiçbir ağ çağrısı yapmaz. Önizlemeler `v3.0.0-deneme.N`; §4 tamamen sağlanınca 3.0.0. PR'ı uyum ve testler yeşilse kendin birleştir.

## Definition of Done (etkin görev: Görev 6, `docs/GOREV-6.md` §4)

Bu tablo `scripts/durum_tablosu.py` ile üretilir ve her zaman etkin görevin DoD'udur (`AKTIF`); elle düzenleme. Ölçülmeyen maddeler `docs/olcumler/dod-elle-g6.json`'dan, başlangıç `docs/olcumler/g6-baslangic.json`'dan okunur. Test: `scripts/test_durum_tablosu.py` (uyum kontrolü çalıştırır).

<!-- DOD-BAS -->
| # | Ölçüt | Hedef | Başlangıç (v2.6.246) | Son | Durum |
|---|---|---|---|---|---|
| T1 | Arka planlı kayıt | ±25 haksız ceza ≤ %5; belirsizlik ≤ 15 c; Bisiklet gerilemez | Haksız ceza ±25, arka planlı kayıtta en kötü: 9,4 %; Ölçer belirsizliği (±40/±60 c), arka planlı kayıtta en kötü: 192,1 c; Haksız ceza ±25, Bisiklet: 0 % | Haksız ceza ±25, arka planlı kayıtta en kötü: 7,8 %; Ölçer belirsizliği (±40/±60 c), arka planlı kayıtta en kötü: 10,6 c; Haksız ceza ±25, Bisiklet: 0 % | ✗ ENGEL (haksız ceza): Bas %9,4 → %7,8 (hedef ≤ %5); Soprano %7,5 → %3,9 ✓, Alto %2,2 → %1,5 ✓, Bisiklet %0 ✓; belirsizlik (±40/±60) 192 → 10,6 c ✓. Üç deneme: (1) Basic Pitch oktav kararı (K-029) tutuldu; (2) YIN'i 35–150 c'de hedefli kanıtla değiştirme geri alındı (Bas %8,5, belirsizlik 112 c); (3) sınır denetimi tutuldu (Bas %8,2 → %7,8). Kalan 26 Bas cezasının 8'inde Basic Pitch de komşu yarım sesi gösteriyor (şarkıcı tiz), 17'si vibrato/portamento/kısa/≥ 100 c. Koriste görünen etki: kısmen değerlendirilen oturumda "puan yol göstericidir" notu |
| T2 | Hata yakalama | ≥ %99; oktav hatası yakalama ≥ %98 | Yakalanan hata: 98,8 %; Oktav hatası yakalama: 98,3 % | Yakalanan hata: 98,8 %; Oktav hatası yakalama: 98,3 % | ✗ ENGEL (asıl tanım): hata yakalama %98,8 (hedef ≥ %99; ±10 c payla %99,1); oktav hatası yakalama %98,3 ✓. A'nın tepe sahibi kuralı %98,6'ya düşürdüğü için kapatıldı. Kaçanlar arka planlı kayıtlarda ±100 c (−100: 4/119, +100: 3/118) |
| T7 | Tempo sıçraması | Hizalama hatası sınıfında 0; müzikal değişimler ayrı raporlu | Tempo sıçraması (hakeme göre hizalama hatası): — | Tempo sıçraması (hakeme göre hizalama hatası): 5 sıçrama | ✗ ENGEL: hakem sınıflaması (testdata-ozel/hakem/tempo-sicrama.json): 20 sıçramanın 5'i hizalama hatası, 12'si müzikal değişim (rit./fermata), 3'ü notada olmayan bölüm. A'nın tepe sahibi kuralı 5 → 4 yapıyordu ama hata yakalamayı geriletti, kapatıldı; yumuşak tempo zinciri Kızılcık puanını geriletti, kapalı |
| T9 | Tempo | ≥ 150 başlangıç/kayıt; tek parti ve tutti: medyan ≤ 60, %95 ≤ 150 ms, kaçırma ≤ %2 | 150'den az doğru başlangıcı olan kayıt: 4 kayıt; Tek parti, ortanca hata: 24,2 ms [güven aralığı 22–27] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, %95 hata: 150,3 ms [güven aralığı 125–172] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 1,27 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, ortanca hata: 12,6 ms [güven aralığı 11–15] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 211,4 ms [güven aralığı 170–280] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 3,59 % (belirsiz: doğru veri yöntemi henüz güvenilir değil) | 150'den az doğru başlangıcı olan kayıt: 2 kayıt; Tek parti, ortanca hata: 24,2 ms [güven aralığı 22–27] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, %95 hata: 150,3 ms [güven aralığı 125–172] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 1,27 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, ortanca hata: 20,6 ms [güven aralığı 18–22] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 226,9 ms [güven aralığı 196–259] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 3,48 % (belirsiz: doğru veri yöntemi henüz güvenilir değil) | ✗ ENGEL (kısmen): 150'den az doğru başlangıçlı kayıt 4 → 2 (Bisiklet Bas'ta kayıtta yalnız 126 nota var; Kızılcık Bas 134); tek parti ortanca 23,7 ms ✓, kaçırma %1,27 ✓, %95 150,3 ms (sınırda); tutti %95 226,9 ms, kaçırma %3,48; tuttide iki yöntem (parti olasılıklarını toplama, uzlaşmasız çapa yok) geriletti, geri alındı |
| T11 | Şarkı sözü | Deneysel; doğruluk raporlu | — | ✓ deneysel, ürüne bağlı değil (K-028); doğruluk raporlu: hece–nota eşleme %88,1 (G5, g5-t11-soz.json); bu görevde doğruluk çalışmasına vakit kalmadı | ✓ |
| D1 | Korist modu | Varsayılan; hazırlayan araçları gizli; Android ve web | — | ✓ korist modu varsayılan, hazırlama araçları Ayarlar → "Eser hazırlayan benim" (K-030); Android KoristDavranisTest 4/4 (Robolectric), web ilk-acilis.spec.ts ve Ayarlar ekranı testleri (Playwright masaüstü, telefon, iPhone/WebKit CI'da yeşil) | ✓ |
| D2 | Parti hatırlama | İlk açılışta sorulur, her eserde seçili | — | ✓ "Partin ne?" ilk açılışta; eşleme kuralı çekirdekte tek fonksiyon (PartiTercihi.esle, Android ve web aynı kod); PartiTercihiTest 8/8, KoristDavranisTest, ilk-acilis.spec.ts | ✓ |
| D3 | İlk ses | Paketle yeni kurulumda ≤ 3 dokunuş (test) | — | ✓ paketle açılan yeni kurulumda ilk sese 2 dokunuş (parti, Dinle): Android emülatör IlkSesTest (CI 77c00a5), web ilk-acilis.spec.ts (paylaşım hedefi ve dosya ilişkilendirmesi, KVKK onayı parti seçimiyle aynı dokunuş) | ✓ |
| D4 | Kurulum ve güncelleme | Rehber hazır; v2.6 → v3 güncellemesinde veri korunur (test) | — | ✓ KORISTLER-ICIN.md ve uygulama içi Yardım (Samsung, Xiaomi, Pixel; görsel yerleri işaretli); v2.6.246 → v3 üstten kurulum emülatörde: eser, en iyi sonuç (0,83), ayarlar ve son parti korundu (GuncellemeTest + guncelleme_testi.sh, CI 77c00a5); VeriTasimaTest 5/5; web taşıma testi | ✓ |
| D5 | Dayanıklılık | Hata yakalayıcı + 7 hata senaryosu testi; uygulama ayakta kalır | — | ✓ hata yakalayıcı + 7 senaryo (çökme ve sonraki açılışta soru, yarım/bozuk paket, desteklenmeyen dosya, dolu depolama, mikrofon reddi, kulaklık çıkması, arama): Android DayaniklilikTest 9/9, web dayaniklilik.spec.ts 9 test (masaüstü, telefon, iPhone); veri biçimi sürümü 3 | ✓ |
| D6 | Performans | Soğuk açılış ≤ 2 sn, Dinle → ses ≤ 300 ms | — | ✓ emülatör (CI 77c00a5): soğuk açılış ortanca 423 ms (≤ 2000); uzun eser (672 ölçü) Dinle → ses: eser ekranından 2 sn sonra ilk basış 42 ms (≤ 300), soğuk ilk basış 1736 → 158 ms (≤ 1000); örnek eser 46 ms; web uzun eser 157 ms. Hazırlık eser ekranında arka planda, hazır değilse "Hazırlanıyor" | ✓ |
| — | Durum tablosu | Etkin görevin DoD'u otomatik | — | ✓ durum_tablosu.py etkin görevin (AKTIF) DoD'unu üretir; eski görevler Tamamlandı bölümünde özet; test_durum_tablosu.py uyum kontrolünde | ✓ |
| — | Gerileme | tam_olcum.sh yeşil; hiçbir ölçüt gerilemedi | — | ✓ tam_olcum.sh: tek gerileme tempo_tutti_medyan 12,6 → 20,6 ms, nedeni veri genişlemesi (A 56b6d89 çapraz doğrulama, n 920 → 1416), gerileme-kabul.json'da; A'nın tepe sahibi kuralının hata yakalama gerilemesi kabul edilmedi, kural kapatıldı | ✓ |
| — | Sürüm | Hepsi ✓ ya da gerekçeli ENGEL ise 3.0.0: imzalı APK + web + Türkçe sürüm notu | — | ✓ 3.0.0: D1–D6 ✓, T1/T2/T7/T9 gerekçeli ENGEL; ENGEL'in koriste görünen etkisi üründe ("puan yol göstericidir" notu) | ✓ |

_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i 999f3fc (2026-12-03)._
<!-- DOD-SON -->

## İş dağılımı (§3)

- Ana oturum: T1/T2 (`Scoring`, `Pitch*`, `Yin`, `HedefliOlcer`, Basic Pitch ile oktav kararı).
- Alt ajan A (worktree): T7, T9 (`ScoreAligner`, tempo, hakem betikleri), sonra T11.
- Alt ajan B (worktree): D1, D2, D3 (Android `ui/`, web arayüzü).
- Alt ajan C (worktree): D4, D5, D6 (yardım, belgeler, hata yakalama, veri taşıma, performans).

## Aktif iş

- Görev 6 kapanışı: tam ölçüm yeşil (gerekçeli tek gerileme: tutti ortanca, veri genişlemesi), emülatör D3/D4/D6 yeşil (CI 46976418833), PR → main → v3.0.0.

## Ölçüm kuyruğu (GOREV-7 EK1 §5)

Ağır işler (tam ölçüm, faktöriyel deney, test kümesi, emülatör, performans) yalnız kuyruktan çalışır. Alt ajan ekler:
`python3 scripts/olcum_kuyrugu.py ekle --ad "..." --tur faktoriyel --komut "..." --dizin .`; ana oturum tek
çalıştırıcıyı açar: `python3 scripts/olcum_kuyrugu.py calistir`. `scripts/tam_olcum.sh` kuyruk dışından çağrılınca
kendini kuyruğa ekler. Aşağıdaki blok çalıştırıcı her iş başlayıp bittiğinde yenilenir; elle düzenleme.

<!-- KUYRUK-BAS -->
_Kuyruk henüz çalışmadı._
<!-- KUYRUK-SON -->

## Görev 6 ENGEL listesi

- **T1:** Kızılcıklar Bas haksız ceza %7,8 (hedef ≤ %5); Soprano ve Alto tuttu. Koriste görünen etki: kısmen değerlendirilen oturumda "puan yol göstericidir" notu.
- **T2:** hata yakalama %98,8 (hedef ≥ %99; payla %99,1); oktav %98,3 ✓.
- **T7:** 5 hizalama hatası sıçraması (12 müzikal, 3 notada yok ayrı raporlu).
- **T9:** tutti %95 226,9 ms, kaçırma %3,48; 2 kayıtta 150'den az doğru başlangıç.

## Oturum başlangıcı (her yeni oturumda)

1. Skill'ler: `SessionStart` hook'u `scripts/skills_kur.sh`'i çalıştırır (`.claude/settings.json`). Hook çalışmadıysa elle çalıştır. Skill'ler `.claude/skills/` altındadır (git dışı); Skill aracında görünmüyorsa `SKILL.md`'yi Read ile okuyup uygula.
2. Gerçek test dosyaları: `testdata-ozel/` (git dışı, **asla commit edilmez**). Bulut oturumu yeniden başlarsa bu klasör boş olur; Ekrem'in yüklediği PDF'ler `/root/.claude/uploads/<oturum>/` altındadır, `testdata-ozel/<ad>.pdf` olarak kopyala (dosya adındaki `xxxxxxxx-` önekini at). Doğru notalar `testdata-ozel/dogru/*.txt` (kaybolursa `docs/GERCEK-TEST-SONUCLARI.md`'deki kapsamla yeniden yazılmalı).
2b. Gerçek ses kayıtları (Ek görev 3): `testdata-ozel/ses/` (git dışı). Oturum yeniden başlarsa `/root/.claude/uploads/31fa8276-c72a-5873-aaf7-767fae8e3ac6/` altındaki `*.wav, *.m4a, *.mp3` dosyalarını, adlarındaki `xxxxxxxx-` önekini atarak oraya kopyala. Orada da yoksa Ekrem'den yeniden yüklemesini iste. Doğrulama: `testdata-ozel/ses/manifest.json` SHA-256 (`python3 scripts/ses_envanteri.py` yeniden üretir; karşılaştırma için önce eskisini sakla).
3. Ölçüm: `python3 scripts/gercek_olcum.py --etiket "<ne değişti>" [--eser a,b]` → `docs/GERCEK-TEST-SONUCLARI.md`.
4. Yerel derleme: Android SDK `/opt/android-sdk` (yoksa `docs/KARARLAR.md` K-003), `local.properties` içinde `sdk.dir`. Kotlin/JS için `-PyerelNode`.

## Açık sorunlar / ENGEL

- Görev 5'ten devreden ENGEL'ler bu görevin T1, T2, T7, T9, T11 maddeleridir (yukarıdaki tablo).
- GitHub Actions artifact'ları bu oturumdan indirilemiyor (ağ politikası); CI çıktıları günlükten okunuyor.

## EKREM'İN KARARI GEREKİYOR

- (şu an yok) T11 kararı verildi (02.12.2026): şarkı sözü okuma deneysel kalır, uygulamaya bağlanmaz; doğruluk ≥ %95 olursa yeniden değerlendirilir.

## EKREM'İN YAPMASI GEREKENLER

1. Pages: kod tarafında ayar gerekmiyor (son yayın başarılı). Sayfa yine açılmazsa: Settings → Pages → Build and deployment → Source: "GitHub Actions" seçili olmalı.
2. Gerçek cihaz testleri: `docs/CIHAZ-KONTROL.md` D1–D9 (20 dakikalık plan §G'de hazırlanacak).
3. ~~`main` dalını koru~~ Yapıldı (01.12.2026): "main koruması" kural seti etkin; silme ve zorla itme yasak, `uyum` ve `build` kontrolleri ve PR zorunlu (GitHub API ile doğrulandı).
4. **20 dakikalık cihaz testi:** `docs/CIHAZ-TESTI-20DK.md` (S25+, Tab S10+, iki cihazlı hoparlör, Mac Safari ve iOS Simülatörü). Doldurup bana gönder.
5. **Uzaktan gerçek cihaz (isteğe bağlı; yapmazsan iş durmaz):**
   - Firebase Test Lab: console.firebase.google.com → Google hesabınla gir → **Proje ekle** (ad: nota-uyumu, Analytics'i kapat) → soldan **Test Lab** → **İlk testini çalıştır** → **Robo** → sürüm sayfasındaki APK'yı yükle → cihaz olarak bir Samsung seç → **Başlat**. Ücretsiz Spark planı kredi kartı istemez; günlük sınırlı sayıda gerçek cihaz testi verir. Sonuç sayfasının bağlantısını bana gönder.
   - BrowserStack açık kaynak programı: browserstack.com/open-source → **Apply** → GitHub hesabınla başvur, depo adresini yaz (github.com/iwillcodesomething/nota-uyumu). Onaylanırsa gerçek iPhone'da web oynatıcıyı deneyebiliriz.
6. **Kızılcıklar için arka plansız tek parti kaydı (isteğe bağlı, DoD 3 için):** her partiden birinin kulaklıkla, yalnız kendi partisini söylediği kayıt (telefonla, sessiz oda). Gönderirsen DoD 3'ü onlarla ölçerim.

## Tamamlandı (kapanan görevler, özet)

Kapanan görevlerin tabloları git geçmişinde; özetler `docs/olcumler/gorev-ozetleri.json`'dan üretilir.

<!-- ESKI-BAS -->
- **Koro v1 (PR #4, #5; v2.2.38):** Koro Paketi, Eser Hazırla, düzeltme ekranı, KMP çekirdek, web oynatıcı.
- **Görev 2 + Ek görev 1–2 (PR #6; v2.3.100):** piyanolu partisyonlar (koro doğruluğu ≥ %97,7, piyano karışması 0), tempo haritası, perde bozulmadan yavaşlatma, tasarım, `.notauyumu` uzantısı, hoparlörle puanlama (K-017).
- **Ek görev 3 (PR #7; v2.3.124):** kayıt tanıma ve özeti, ayrı parti kayıtları, gerçek kayıtla ölçümler (`docs/GERCEK-TEST-SONUCLARI.md`).
- **Görev 3 + EK (PR #8; v2.4.211):** 12 DoD maddesinden 4'ü ✓ (form işaretleri, ölçü yolu, sınır gösterimi, hizalama güveni); kalanlar Görev 4–5'e devredildi. Son tablo: `git show 54cde5d:PROGRESS.md` (Görev 3 ölçüm tablosu).
- **Görev 4 (PR #9; v2.5.222):** ±25 cent, birim düzeyinde merkez perde, Eşliksiz söyle (K-024), kayıttaki tempo %100, web KVKK onayı. Bisiklet haksız ceza %0; Kızılcıklar ENGEL (arka plan). Son tablo: `git show 54cde5d:PROGRESS.md`.
- **Görev 5 (PR #10; v2.6.246):** 16 maddeden 11'i ✓ (T3–T6, T8, T10, T12–T16), 5 ENGEL: T1 (haksız ceza Soprano %27,6 → %7,5, Bas %23,4 → %9,4), T2 (%98,8), T7 (93 → 20 sıçrama), T9 (kısmen), T11 (%88,1). Geçmiş temizlendi (T16). Son tablo: `git show 54cde5d:PROGRESS.md`.
<!-- ESKI-SON -->
