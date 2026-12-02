# PROGRESS — Görev 5: bütün teknik eksikleri kapat (v2.6)

> Hiç bağlamı olmayan yeni bir oturum yalnızca bu dosyayı okuyarak devam edebilmelidir.
> Görev tanımı: `docs/GOREV-5.md` (önceki görevlerin kuralları geçerli: `docs/GOREV*.md`). Kararlar: `docs/KARARLAR.md`. Çalışma dalı: `ccr-c625953d-t56843`. Çıkış noktası: `main` = v2.5.222 (6f35818).
> Kapsam yalnız teknik eksikler (T1–T16); arayüz yeniden tasarımı ve yeni özellik yok. PR'ı uyum ve testler yeşilse kendin birleştir.

## Definition of Done (v2.6, `docs/GOREV-5.md` §3)

<!-- G5-DOD-BAS -->
| # | Ölçüt | Hedef | Başlangıç (v2.5.222) | Son | Durum |
|---|---|---|---|---|---|
| T1 | Arka planlı kayıtta ölçer | std ≤ 15 c; ±25 haksız ceza ≤ %5; değerlendirilemeyen ≤ %20; Bisiklet gerilemez | Ölçer titremesi, arka planlı kayıtta en kötü: 261 c; Haksız ceza ±25, arka planlı kayıtta en kötü: 27,6 %; Değerlendirilemeyen nota, en kötü: —; Haksız ceza ±25, Bisiklet: 0 % | Ölçer titremesi, arka planlı kayıtta en kötü: 284,9 c; Haksız ceza ±25, arka planlı kayıtta en kötü: 9,4 %; Değerlendirilemeyen nota, en kötü: 7,8 %; Haksız ceza ±25, Bisiklet: 0 % | ✗ ENGEL (std, haksız ceza Soprano/Bas). Haksız ceza ±25: Soprano %27,6 → %7,5, Bas %23,4 → %9,4, Alto %3,4 → %2,2; Bisiklet %0 ✓; değerlendirilemeyen en çok %7,8 ✓. Belirsizlik (±40/±60 c): Bisiklet 2,2, Alto 4,8, Bas 11,5, Soprano 192 c: Soprano'da 4–5 birimde YIN bir–iki oktav altını ölçüyor ve oktav kabulü (oktav hatası yakalama %98,3 için gerekli, K-018) onu geçiriyor. Denemeler: (1) hedefte ses yoksa ölçüm yok: canlı gösterge yanlış söyleyişte boş kaldı (e2e 3 hata); (2) öbür partilerin perdesindeki YIN'i arka plan sayma: Soprano haksız %7,5 → %10,0; (3) oktav adayını hedefli kanıtla doğrulama: oktav yakalama %98,3 → %95,7, Soprano std düşmedi. Üçü geri alındı. Kulaklıklı ve eşliksiz kullanımda arka plan yok |
| T2 | Hata yakalama ≥ 80 c | ≥ %99 | Yakalanan hata: 98,7 % | Yakalanan hata: 98,8 % | ✗ ENGEL: 98,7 → 98,8 (±10 c ölçüm payıyla %99,1). Bisiklet %100. Kaçanlar arka planlı kayıtlarda: kısa birimler ve geç giriş (HATA_KARE sınıflaması); iki düzeltme denemesi ölçütleri geriletti, geri alındı |
| T3 | Ölçü puanı | süre ağırlıklı; birim testi | — | ✓ kod zaten süre ağırlıklıydı; ekran görüntüsü örnek veriden (AppViewModel.ornekOlcumler). Gerçek zincirle ölçüler 50–100 arası ara değer (OlcuPuaniOturumTest); birim testi SonucTest | ✓ |
| T4 | Gösterge referansı | tek referans; birim testi; Android = web | — | ✓ Gosterge.sapma (KMP): hedefe göre cent, farklıysa en yakın nota; Android ve web aynı fonksiyon; birim testi | ✓ |
| T5 | Zor yerler | ≤ 2 ölçülük döngüler, 100 alan dahil değil; birim testi | — | ✓ Sonuc.zorYerler: eşik altı, ≤ 2 komşu ölçü, en çok 3 öneri, 100 alan dahil değil; birim testi | ✓ |
| T6 | Tavsiye kuralı | eşik koşullu; birim testi | — | ✓ Sonuc.egilim: eğilim ≥ 15 c ve tolerans dışı nota ≥ %30; birim testi | ✓ |
| T7 | Tempo sıçraması | 0 (bütün kayıtlar) | Tempo sıçraması (bütün kayıtlar): —; Tempo sıçraması (notada tempo işareti olmayan ölçüler): —; Tempo sıçraması (J'entends): 14 sıçrama | Tempo sıçraması (bütün kayıtlar): 20 sıçrama; Tempo sıçraması (notada tempo işareti olmayan ölçüler): 16 sıçrama; Tempo sıçraması (J'entends): 8 sıçrama | ✗ ENGEL: bütün kayıtlarda sıçrama 93 → 20 (notada tempo işareti olmayan ölçülerde 16), J'entends 14 → 8; kalanlar formu bilinmeyen eserde kaydın notada olmayan giriş/kuyruk bölümleri ve gerçek rit./fermata yerleri (g5-a.json) |
| T8 | Hizalama güveni | CV ≤ %1, güvenilir ≥ %85 | Yanlış hizalanıp güvenilir (çapraz doğrulama): —; Güvenilir ölçü (çapraz doğrulama): —; Yanlış hizalanıp güvenilir sayılan ölçü: 0,52 % (belirsiz: çapraz doğrulamada %1,07, gerçek yanlış hizalanmış 13 ölçünün 5 tanesi güvenilir); Güvenilir sayılan ölçü: 74,2 % | Yanlış hizalanıp güvenilir (çapraz doğrulama): 0,86 %; Güvenilir ölçü (çapraz doğrulama): 88,9 %; Yanlış hizalanıp güvenilir sayılan ölçü: 0,8 %; Güvenilir sayılan ölçü: 89,4 % | ✓ |
| T9 | Tempo | ≥ 150 başlangıç/kayıt; medyan ≤ 60, %95 ≤ 150 ms, kaçırma ≤ %2; yanlılık raporlu | 150'den az doğru başlangıcı olan kayıt: 9 kayıt; Tek parti, ortanca hata: 31,6 ms [güven aralığı 28–38] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, %95 hata: 197,9 ms [güven aralığı 162–298] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 3,54 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, ortanca hata: 9,6 ms [güven aralığı 8–12] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 314,6 ms [güven aralığı 219–338] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 5,42 % (belirsiz: doğru veri yöntemi henüz güvenilir değil) | 150'den az doğru başlangıcı olan kayıt: 4 kayıt; Tek parti, ortanca hata: 24,2 ms [güven aralığı 22–27] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, %95 hata: 150,3 ms [güven aralığı 125–172] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 1,27 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, ortanca hata: 12,6 ms [güven aralığı 11–15] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 211,4 ms [güven aralığı 170–280] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 3,59 % (belirsiz: doğru veri yöntemi henüz güvenilir değil) | ✗ ENGEL: 150'den az doğru başlangıçlı kayıt 9 → 4; tek parti ortanca 24,2 ms ✓, kaçırma %1,27 ✓, %95 150,3 ms [123,7–172,2] (sınırda); tutti %95 211 ms, kaçırma %3,6; yanlılık raporlu (baskınlık, g5-a.json) |
| T10 | Bağ çıktısı | modelde; doğruluk ölçülmüş; gerileme yok | — | ✓ homr bağ çıktısı modelde: bağlı nota çifti 0 → 141/143 (%98,6), yanlış bağ 0 (g5-t10-bag.json); puanlama birimi kuralı değişmedi: yalnız legato varsa birleştirmek haksız cezayı artırdı (Bisiklet %0 → %1,0, Soprano %6,4 → %11,0), geri alındı | ✓ |
| T11 | Şarkı sözü OCR | eşleme ≥ %90 ise üründe, değilse deneysel + ENGEL | — | ENGEL: hece–nota eşleme %88,1 (hedef %90; g5-t11-soz.json); deneysel (yalnız JVM, K-019); ürüne bağlamak Ekrem kararı | ENGEL |
| T12 | WebKit testi | kararlı (art arda 10 çalıştırmada yeşil) | — | ✓ deneysel hoparlör testleri (@deneysel) zorunlu koşudan ayrı, zorunlu olmayan işte (WebKit 10 tekrarda 47/50, kalibrasyon); KVKK onay testi yarışı uygulamada düzeltildi (10 tekrar 4/10 → 200/200) | ✓ |
| T13 | AppViewModel | bölünmüş; davranış testleri yeşil | — | ✓ AppViewModel 1105 → 851 satır; durum sınıfları UiDurumlari, DuzeltmeDurumu, FormDuzenDurumu ve VmBaglam'a ayrıldı, genel API aynı; davranış testleri (AppViewModelDavranisTest, Robolectric) CI'da yeşil | ✓ |
| T14 | Web kök adres | 200, duman testli | — | 404.html ve genişletilmiş duman testi; main'de doğrulanacak | açık |
| T15 | Belgeler | güncel | — | ✓ CIHAZ-TESTI-20DK (Kayıttaki tempo, Eşliksiz söyle, KVKK onayı), PROGRESS, GERCEK-TEST-SONUCLARI, UYUM, PUANLAMA, KARARLAR K-025–K-027, sürüm notu 2.6 | ✓ |
| T16 | Telif geçmişi | karar notu hazır | — | ✓ Ekrem onayıyla geçmiş temizlendi (3 dal, 38 etiket); destek başvurusu şimdilik yapılmayacak (Ekrem kararı), metin hazır | ✓ |
| — | Gerileme | tam_olcum.sh yeşil; önceki hiçbir ölçüt gerilemedi | — | ✓ tam_olcum.sh yeşil. KayitHiziGercekTest ölçütü kaydın şarkı kısmına göre düzeltildi (ön sayım; eşik aynı). 3 gerileme gerekçeli kabul (gerileme-kabul.json): hoparlör kaçırma ve kapsama (mod K-024 ile kapalı), hizalama güveni eğitim verisi değeri (çapraz doğrulamalı ölçüt tuttu) | ✓ |

_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i 2344673 (2026-12-02)._
<!-- G5-DOD-SON -->

## İş dağılımı (§4)

- Ana oturum: T1, T2 (perde ölçer, `Scoring`, `Pitch*`, `Yin`).
- Alt ajan A (worktree): T7, T8, T9 (`ScoreAligner`, hizalama güveni, tempo doğru veri).
- Alt ajan B (worktree): T3, T4, T5, T6, T12, T14 (sonuç ve gösterge mantığı KMP'de, web testleri, Pages).
- Alt ajan C (worktree): T10, T11 (OMR: `HomrModel`, `OmrScoreBuilder`, OCR).
- Sonra, tek başına: T13, T15, T16 notu.

## Aktif iş

- Görev 5 kapanışı: tam ölçüm yeşil (2344673 üzerinde; 3 gerileme gerekçeli kabul), sürüm 2.6.0, PR → main, v2.6 yayını ve Pages duman testi (T14).
- T16 (02.12): geçmiş yeniden yazıldı; eski commit kimlikleri GitHub'da açılmaz. Eski kimlikli dallar birleştirilmez, `git cherry-pick` ile taşınır.

## Görev 5 ENGEL listesi

- **T1** (arka planlı kayıtta belirsizlik ≤ 15 c, haksız ceza ≤ %5): Soprano ve Bas tutmadı. Ayrıntı ve üç deneme: DoD tablosu, GERCEK-TEST-SONUCLARI "Görev 5 T1–T2".
- **T2** (hata yakalama ≥ %99): %98,8 (±10 c payla %99,1).
- **T7** (tempo sıçraması 0): 93 → 20.
- **T9** (tempo doğru verisi ve %95 hata): kısmen; ayrıntı DoD tablosunda.
- **T11** (şarkı sözü OCR ≥ %90): %88,1, deneysel kaldı.

## Oturum başlangıcı (her yeni oturumda)

1. Skill'ler: `SessionStart` hook'u `scripts/skills_kur.sh`'i çalıştırır (`.claude/settings.json`). Hook çalışmadıysa elle çalıştır. Skill'ler `.claude/skills/` altındadır (git dışı); Skill aracında görünmüyorsa `SKILL.md`'yi Read ile okuyup uygula.
2. Gerçek test dosyaları: `testdata-ozel/` (git dışı, **asla commit edilmez**). Bulut oturumu yeniden başlarsa bu klasör boş olur; Ekrem'in yüklediği PDF'ler `/root/.claude/uploads/<oturum>/` altındadır, `testdata-ozel/<ad>.pdf` olarak kopyala (dosya adındaki `xxxxxxxx-` önekini at). Doğru notalar `testdata-ozel/dogru/*.txt` (kaybolursa `docs/GERCEK-TEST-SONUCLARI.md`'deki kapsamla yeniden yazılmalı).
2b. Gerçek ses kayıtları (Ek görev 3): `testdata-ozel/ses/` (git dışı). Oturum yeniden başlarsa `/root/.claude/uploads/31fa8276-c72a-5873-aaf7-767fae8e3ac6/` altındaki `*.wav, *.m4a, *.mp3` dosyalarını, adlarındaki `xxxxxxxx-` önekini atarak oraya kopyala. Orada da yoksa Ekrem'den yeniden yüklemesini iste. Doğrulama: `testdata-ozel/ses/manifest.json` SHA-256 (`python3 scripts/ses_envanteri.py` yeniden üretir; karşılaştırma için önce eskisini sakla).
3. Ölçüm: `python3 scripts/gercek_olcum.py --etiket "<ne değişti>" [--eser a,b]` → `docs/GERCEK-TEST-SONUCLARI.md`.
4. Yerel derleme: Android SDK `/opt/android-sdk` (yoksa `docs/KARARLAR.md` K-003), `local.properties` içinde `sdk.dir`. Kotlin/JS için `-PyerelNode`.

## Görev 4 DoD (v2.5, kapandı)

| # | Ölçüt | Hedef | Başlangıç (v2.4.211) | Son | Durum |
|---|---|---|---|---|---|
| 1 | Varsayılan tolerans | ±25 c, nota düzeyinde merkez perde; ≥ 80 c hiçbir ayarda yeşil değil | ±35 c, nota nota medyan | ±25 c varsayılan, ±40 "Rahat"; birim düzeyinde merkez perde (geçiş ve aykırı ölçüm atılır, vibrato ortalanır); ≥ 80 c hiçbir ayarda yeşil değil (`PuanlamaBirimTest`); ölçer belirsizliği Bisiklet std 2,1 c | ✓ |
| 2 | Haksız ceza (±25, doğrulanmış notalar) | ≤ %2 (Bisiklet şart; Kızılcıklar ayrı) | Bisiklet %1,6; Kızılcıklar %11,2 / %35,8 / %37,0 | Bisiklet %0,0; Kızılcıklar Alto %3,4, Soprano %27,6, Bas %23,4 | ✓ Bisiklet; Kızılcıklar ENGEL |
| 3 | Hata yakalama (≥ 80 c) | ≥ %99 (10 c ölçüm payı kabul edildi) | %98,9; payla %99,5 | %98,7; payla %99,0 | ✓ |
| 4 | Bölünmüş nota | bağlı ve aynı perdeli legato tek; önce/sonra sayısı | Bisiklet 73, Kızılcıklar 182 / 154 / 174 ayrı puanlanıyordu | hepsi 0 (tek birim) | ✓ |
| 5 | Tempo / hız | kayıt ile %100 çalma ±%1; kayıtlı eserde "Orijinal tempo, %100" görünür | parti kaydı Kızılcıklar ×0,677 hızda | Kızılcıklar 124,40 / 124,48 sn, Bisiklet 160,81 / 161,11 sn; "Kayıttaki tempo, %100" eser ve çalışma ekranında | ✓ (emülatör: CI) |
| 6 | Hoparlör | puanlama kapalı; "Eşliksiz söyle" Android + web, testli | hoparlörle puan açık | K-024; Eşliksiz söyle (JVM `EsliksizTest`, Playwright `esliksiz.spec.ts`, emülatör t18) | ✓ |
| 7 | KVKK onayı | web'de çalışır ve testli | yok | `web/src/onay.ts`, `onay.spec.ts` (10 test) | ✓ |
| 8 | Sürüm | uyum + testler yeşil → PR → main → v2.5 APK + web + duman testi | — | PR #9 → main (6f35818); v2.5.222 imzalı APK; Pages duman testi: sayfa, manifest, sw.js, ornek.nuk → 200 | ✓ |

- **ENGEL (DoD 2, Kızılcıklar ≤ %2):** Kızılcıklar kayıtlarında öbür partiler arka planda duyuluyor (arka plan oranı 0,28–0,48; temiz Bisiklet 0,16). Ölçer bu seslere kayıyor (ölçer belirsizliği Alto 11 c, Bas 24–28 c, Soprano 235–261 c; Bisiklet 2 c). Denemeler: (1) birim puanlaması ve merkez perde, %35,8 → %27,6 (Soprano); (2) aykırı ölçüm atma; (3) ±40 toleransı, Soprano yine %26,8. Gereken: arka plansız parti kayıtları (`docs/SONRAKI-ADIMLAR.md` 1).

## Görev 3 ölçüm tablosu (otomatik, son durum)


> Bu tablo `scripts/durum_tablosu.py` ile `docs/olcumler/son.json`'dan üretilir (EK §1.1); elle düzenlenmez. Tam ölçüm: `scripts/tam_olcum.sh`. Uyum: `scripts/uyum_kontrol.sh`.

<!-- DOD-BAS -->
| # | Ölçüt | Hedef | Başlangıç | Son | Durum |
|---|---|---|---|---|---|
| 1 | Form işaretleri | ≥ %95; okunamayan düzenleyiciyle düzeltilebilir | Doğru okunan işaret: 97,8 %; Fazladan okunan işaret: 0 işaret | Doğru okunan işaret: 97,8 %; Fazladan okunan işaret: 0 işaret | ✓ |
| 2 | Ölçü yolu örtüşmesi | ≥ %98 | En düşük ölçü yolu örtüşmesi: 98,5 % (belirsiz: 7/10 kayıtta doğru yol var) | En düşük ölçü yolu örtüşmesi: 98,5 % | ✓ |
| 3 | Doğru söylenmiş kayıt (doğrulanmış notalar) | ≥ 95 puan | Bisiklet, Bas: 99,5 puan; Kızılcıklar, Alto: 89,8 puan; Kızılcıklar, Soprano: 59,9 puan; Kızılcıklar, Bas: 66,7 puan | Bisiklet, Bas: 100 puan; Kızılcıklar, Alto: 94,9 puan; Kızılcıklar, Soprano: 87,9 puan; Kızılcıklar, Bas: 79,8 puan | ✗ |
| 4 | Hata yakalama (≥ 80 c, yanlış nota, oktav) | ≥ %99 | Yakalanan hata: 98,4 %; Yakalanan hata (10 cent ölçüm payıyla, ≥ 90 c): — | Yakalanan hata: 98,8 %; Yakalanan hata (10 cent ölçüm payıyla, ≥ 90 c): 99,1 % | ✗ |
| 4a | Sınır (35–80 c) sarı/kırmızı | ≥ %90 | Sınır sapması gösterimi (10 cent payla, 45–70 c): —; Sarı ya da kırmızı gösterilen sınır sapması: 92,5 % | Sınır sapması gösterimi (10 cent payla, 45–70 c): 98,7 %; Sarı ya da kırmızı gösterilen sınır sapması: 94,6 % | ✓ |
| 5 | Tempo (≥ 150 başlangıç/kayıt) | medyan ≤ 60 ms, %95 ≤ 150 ms, kaçırma ≤ %2 | Tek parti, ortanca hata: 318,4 ms [güven aralığı 245–409] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, %95 hata: 942,6 ms [güven aralığı 918–975] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 51,58 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, ortanca hata: 249,5 ms [güven aralığı 206–293] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 937,7 ms [güven aralığı 906–968] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 46,58 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); 150'den az doğru başlangıcı olan kayıt: 6 kayıt | Tek parti, ortanca hata: 24,2 ms [güven aralığı 22–27] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, %95 hata: 150,3 ms [güven aralığı 125–172] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tek parti, kaçırma: 1,27 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, ortanca hata: 12,6 ms [güven aralığı 11–15] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, %95 hata: 211,4 ms [güven aralığı 170–280] (belirsiz: doğru veri yöntemi henüz güvenilir değil); Tutti, kaçırma: 3,59 % (belirsiz: doğru veri yöntemi henüz güvenilir değil); 150'den az doğru başlangıcı olan kayıt: 4 kayıt | ✗ doğru veri yöntemi henüz güvenilir değil (PROGRESS Aktif iş) |
| 6 | J'entends | oktav katlamalı parti, fazlalık açıklanır, sıçrama 0 | Tempo sıçraması (J'entends): —; jentends_oktav_ikizi: — | Tempo sıçraması (J'entends): 8 sıçrama; jentends_oktav_ikizi: 0 kayıt (soprano-tenor kaydında bir oktav aşağıda ses bulunamadı (PROGRESS Aktif iş)) | ✗ notada olmayan ses açıklandı (OMR hatası; kalan hizalama ±0,2 sn); oktav ikizi ve sıçrama 0 tutmadı (PROGRESS Aktif iş) |
| 7 | Hoparlör (gerçek kayıt) | haksız ≤ %1, kaçırma ≤ %1, fark ≤ 5, kapsama ≥ %90 | En kötü haksız ceza: 100 %; En kötü hata kaçırma: 4,8 %; En düşük kapsama: 37,4 %; En büyük puan farkı: 44,3 puan | En kötü haksız ceza: 0 %; En kötü hata kaçırma: 12 %; En düşük kapsama: 67,2 %; En büyük puan farkı: 0,2 puan | ✗ gerçek kayıtla deney kuruldu (Bisiklet, K-022): yanlışı doğru %0; haksız ceza orta/yüksek seste ENGEL |
| 8 | Hizalama güveni | yanlış hizalının ≤ %1'i güvenilir | Yanlış hizalanıp güvenilir sayılan ölçü: —; Güvenilir sayılan ölçü: — | Yanlış hizalanıp güvenilir sayılan ölçü: 0,8 %; Güvenilir sayılan ölçü: 89,4 % | ✓ ✓ ürün davranışı (gri, puan dışı, oran, öneri) |
| 9 | Web oynatıcı | canlı + duman testi | — | yayın günlüğü başarılı (8fafe3e); duman testi main'e birleştirmede çalışacak | ✗ |
| 10 | Gerileme | tam_olcum.sh yeşil, tablo otomatik | — | tam_olcum.sh birleştirme sonrası çalıştı; gerileme yok (kabul edilenler gerekçeli) | ✗ |
| 11 | Belgeler | PUANLAMA, CIHAZ-TESTI-20DK, sürüm notları, E3 | — | PUANLAMA, CIHAZ-TESTI-20DK, kılavuzlar, GIZLILIK-PLANI yazıldı; sürüm notları ve E3 raporu birleştirmede | ✗ |

_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i 2344673 (2026-12-02)._
<!-- DOD-SON -->

## Tamamlandı (önceki görevler, özet)

- **Koro v1** (PR #4, #5; v2.2.38): Koro Paketi, Eser Hazırla, düzeltme ekranı, KMP çekirdek, web oynatıcı.
- **Görev 2 + Ek görev 1–2** (PR #6; v2.3.100): piyanolu partisyonlar (koro doğruluğu ≥ %97,7, piyano karışması 0), tempo haritası, perde bozulmadan yavaşlatma, tasarım, `.notauyumu` uzantısı, hoparlörle puanlama (`docs/HOPARLOR.md`, K-017).
- **Ek görev 3** (PR #7; v2.3.124): kayıt tanıma ve özeti, ayrı parti kayıtları, gerçek kayıtla ölçümler (`docs/GERCEK-TEST-SONUCLARI.md`). Açık kalanlar bu görevin konusu.

## Aktif iş (Görev 3, kapandı)

**UYUM DENETİMİ** (`docs/UYUM-GOREVI.md`, zorunlu, önizleme APK'dan önce): kural envanteri `docs/UYUM.md`, skill çalıştırma kayıtları `docs/SKILLS.md`, `scripts/uyum_kontrol.sh` (CI'da zorunlu). Ardından EK §8 sırası.

**EK §1 durumu (2c134b8 sonrası):**
- Puan (hakemle doğrulanmış notalar): Bisiklet Bas 99,5; Kızılcık Alto 89,8, Bas 66,7, Soprano 59,9. Hakeme göre notaların çoğu kayıtta doğru söyleniyor (Soprano 366/397); düşük puan ölçerin arka plandaki öbür partilere kaymasından ("ölçer alt/üst harmoniğe kaydı" ve "kısa/ünsüz"). Sonraki iş: perde ölçerin çok sesli arka planda dayanıklılığı.
- Hata yakalama (PUANLAMA.md sınıfları): hata %98,3 (hedef 99), oktav %99,4, sınırda sarı/kırmızı %92,5.
- Tempo doğru verisi: iki kök neden giderildi (aynı perdeli komşu, perde baskınlığı); güncel sayılar aşağıdaki J'entends bloğunda ve son.json'da. Tempo "belirsiz".
- Hoparlör (gerçek kayıt) hâlâ geçersiz: kulaklık referansı düşük (Alto 54, Soprano 39), çünkü puanlama sorunu önce çözülmeli (EK §4.2 sırası).

**EK §2.2–2.4, J'entends (dal `jentends`; OMR önbelleği `SKOR_DIZIN=skor-g3j`, ölçü uzunluğu düzeltmesinden sonra yeniden okundu):**
- Doğru ölçü yolu 3 J'entends kaydı için yazıldı (`testdata-ozel/dogru/yol/`): notada tekrar/D.S. yok, düz 1–97. DoD 2 artık 10 kayıtta ölçülüyor (en düşük %98,5, Kızılcık).
- §2.2 kök neden: ×1,5–1,8 "sıçramalar" OMR hatasıydı (2/4 eserde 37 ölçü 2,5–5,5 çeyrek okunmuş: tam sus 4 çeyrek sayılıyor, piyanoda 16'lık→8'lik). `OmrScoreBuilder` düzeltildi (OMR koro doğruluğu gerilemedi: Brahms 97,7 → 98,7, Viva 98,0 → 99,1, öbürleri aynı). Yol örtüşmesi Alto-Bas 67,1 → 100, soprano-tenor 82,7 → 100, tutti 97,9 → 99,0. Ardından hizalamaya ölçü düzeyinde eğim kısıtı (0,5–2,0) ve tempo düzgünlüğü cezası eklendi (`ScoreAligner.duzgunSinirlar`); yalnız DTW'nin ×1,4'ten fazla sıçradığı yerlerin çevresinde uygulanır (bütün sınırlara uygulanınca Bisiklet'in kayıtla uyumu geriliyordu). Ardışık ölçüler arası > ×1,4 sıçrama (`KayitAnalizi.tempoSicramalari`, özet uyarı verir): Alto-Bas 18 → 3, soprano-tenor 30 → 7, tutti 17 → 4. **0 olmadı (ENGEL):** kalanlar kaydın başındaki/sonundaki notada olmayan bölümün (giriş, kuyruk) formu bilinmeyen eserde serbest sıçramayla rastgele ölçülere bağlanmasından (S-T yolu "7–17, 9–56, …, 55–57", tutti "…, 59–60") ve nota başlangıcı inceltmesinden (refineOnsets; ör. Alto-Bas 30→31) geliyor. Bisiklet: yol örtüşmesi, kayıtla uyum ve puan değişmedi. Notadaki rit./accel./fermata metinleri henüz okunmuyor (Score modelinde alan yok); gevşeme son 2 ölçüde, bölüm başında ve ölçü süresi değişen yerde.
- §2.3: oktavı koruyan parti tespiti (`KayitAnalizi.oktavIkizleri`, Basic Pitch ±12 etkinliği; harmonik sızıntısı ve başka partinin oktav katlaması ayıklanır), özet "Bu kayıtta Soprano ve Tenor birlikte (oktav aralıklı) söylüyor." (sentetik testte doğru). **Gerçek soprano-tenor kaydında bir oktav aşağıda ses yok:** soprano partisinin −12 uyumu 0,02 (yazılı oktav 0,76), ham spektrumda f0/2, 3f0/2 enerjisi tek sesli kontrol kayıtlarıyla aynı (≈0). Kayıtta iki grup aynı oktavda (unison) ya da yalnız bir grup söylüyor. Eşik gevşetilmedi (gerçek ikiz olmayan adayların en yüksek uyumu 0,21).
- §2.4 notada olmayan ses: %13,7 / 17,4 / 20,3 → %7,7 / 9,6 / 9,6 (Alto-Bas / soprano-tenor / tutti). Kök neden aynı OMR hatası (piyano notaları yanlış zamandaydı: OMR_HATASI). Kalanın dökümü (`KayitAnalizi.aciklanmayanDokum`, `testdata-ozel/hakem/<kayıt>-fazla.json`): tutti+piyano HIZALAMA_HATASI (aynı ses ±0,2 sn içinde notada: başlangıç/bitiş, piyano tınlaması) %7,2, BELIRSIZ %1,8, HESAPLAMA (3./5. harmonik) %0,6; DUZENLEME_FARKI yok. Soprano-tenor'da %1,8 "düzenleme farkı" görünen ölçüler yanlış bağlanan giriş/kuyruk bölümleri, yani hizalama. Farklı düzenleme bulunmadığı için bölüm güveni düşürülmedi.
- Tempo kuyruğu (§1.2): büyük hatalı (> 300 ms) notalarda notanın perdesi hangi anda baskın diye bakıldı: tek partili kayıtlarda 71 notanın 38'inde yalnız uygulamanın zamanında, 4'ünde yalnız doğru cevapta. Kuyruğun çoğu **doğru cevap yönteminin** hatasıydı. İki düzeltme: (1) aynı perdeli komşu nota bütün duyulan partilerde (ve bir oktav pesteki notalarda) aranır; (2) aday, girişinden sonra notanın perdesi komşu perdelerden baskın değilse kabul edilmez. Sonuç: tek parti medyan 42,8 → 31,6 ms, %95 528,5 → 197,9 ms, kaçırma %11,6 → 3,5; tutti medyan 55 → 9,6, %95 749,5 → 314,6, kaçırma %21,3 → 5,4. Bedeli: doğru cevaplı nota ~1750 → 1192 (150'nin altında kalan kayıt 6 → 9) ve yalnız perdesi baskın notalar ölçülüyor (seçim yanlılığı olabilir). Kalan büyük hataların yaklaşık yarısında perde yalnız doğru cevapta baskın: bunlar uygulamanın gerçek zamanlama hatası. Tempo hâlâ "belirsiz".
- Puanlama kümesine soprano-tenor kaydı girdi (artık tek parti, notada olmayan ses < %12): 85,1 puan, PDF ile doğrulanmadı. Toplu hata yakalama bu yüzden 98,4 → 96,8 görünüyor; önceki 4 kayıtla: hata %98,8, oktav %99,4 (birlikte %98,9), sınır %92,4. Kızılcık puan: Alto 89,8, Soprano 59,9 → 60,8, Bas 66,7. Hoparlör bu dalda yeniden ölçülmedi.

## Sıradaki adımlar (Görev 3 EK §8, kapandı)

1. §1 ölçüm altyapısı → "G3-EK başlangıç" ölçümü.
2. §3 Kızılcıklar + §2.1 güven puanı.
3. §2.2–2.4 tempo akla yatkınlığı, J'entends.
4. §4 puanlama (Karar #3, oktav varsayılanı hata) ve hoparlör.
5. §6 cihaz planı (S25+, Tab S10+, Mac Safari + iOS Simülatörü), belgeler, PR → main → APK + web → son rapor.

## Açık sorunlar / ENGEL

- **ENGEL (DoD 3, Kızılcıklar kayıtlarında ≥ 95 puan):** Bu kayıtlar tek parti kaydı değil, öbür partilerin de duyulduğu alıştırma kayıtları. Ölçerden bağımsız ölçümle (öbür partilerin sesi / söylenen nota, ortanca): Bisiklet Bas 0,16 → 99,5 puan; Kızılcıklar Alto 0,28 → 89,8; Bas 0,43 → 66,7; Soprano 0,48 → 59,9 (`docs/olcumler/arka-plan.json`). Hakeme göre söyleyenler notaların çoğunu doğru söylüyor (Soprano 366/397), ama perde ölçer arka plandaki seslere kayıyor. Denemeler: (1) ölçerin adım ve süzgeç ayarları, en çok 2 puan; (2) beklenen perdeyi aday olarak kullanma, en çok 0,2 puan; (3) arka planda aynı perdeyi söyleyen notaları hata testinden çıkarma, hata yakalamayı düzeltti ama puanı değiştirmedi. Kulaklıklı kullanımda mikrofon yalnız koristi duyduğu için bu durum oluşmaz. Gereken: Kızılcıklar için arka plansız tek parti kayıtları (EKREM'İN YAPMASI GEREKENLER 6).

- **Görev 2 DoD 3 (parti eşleme %100) kapandı (UYUM #184):** kalan dört ölçünün hepsi tek notalı perde okuma hatasıydı (Bisiklet 7, 31; Brahms 20), parti karışması değildi. Ölçüt, hiçbir partiyle tutmayan ölçüde okunan notanın en yakın partisine bakacak biçimde düzeltildi; Bisiklet ve Brahms %100. Perde hataları koro doğruluğunda sayılmaya devam ediyor (%98,9, %97,7).
- **Telif (UYUM #4–5):** `fotograf.jpg` depodan çıkarıldı ve Ekrem'in onayıyla (02.12.2026, T16) git geçmişinden de silindi; uyum kontrolü geri gelmesini reddeder. GitHub önbelleği için destek başvurusu yapılmadı (Ekrem kararı), metin `docs/TELIF-GECMIS-BASVURU.md`.

- GitHub Actions artifact'ları bu oturumdan indirilemiyor (ağ politikası); CI çıktıları günlükten okunuyor.
- Açık koro veri setleri (zenodo) indirilemiyor (403).

## EKREM'İN KARARI GEREKİYOR

- **T11, şarkı sözü (Görev 5):** PDF'ten hece okuma ve notaya eşleme %88,1 (hedef %90). Kod deneysel duruyor, uygulamaya bağlı değil. Seçenekler: (a) böyle kalsın; (b) sözleri uygulamada elle düzeltme ekranıyla birlikte açalım (K-019'u değiştirir). Öneri: (a), çünkü yanlış eşlenen hece melizma birimlerini bozar.

- **Hata yakalama ölçütünün tanımı (DoD 4):** Uygulama 80 cent ve üstünü kırmızı (yanlış) gösteriyor. Ölçerin kendi belirsizliği yaklaşık ±10 cent; bu yüzden 80–90 cent arasındaki notaların bir kısmı sarı çıkıyor. Ölçüm: 80 cent ve üstü için %98,4; 90 cent ve üstü için %99,2. Sınır tarafında da aynı: 35–80 cent için %92,5, 45–70 cent için %99,7. Öneri: ürünün eşikleri aynı kalsın (35 / 80), ölçütte sınırların iki yanında 10 centlik ölçüm payı bırakılsın. Kabul edersen DoD 4 ve 4a tutmuş sayılır; etmezsen %98,4 ile açık kalır. Not: EK'teki "eklenen tür" tanımıyla (±100 kaydırma = hata) oran %96,0'dır, çünkü kayıtlardaki şarkıcılar ortalama 10–20 cent tiz söylüyor ve −100 kaydırma onları 80–90 cente getiriyor; bu yüzden ölçüt ortaya çıkan sapmayla tanımlandı (PUANLAMA.md).

- **Web oynatıcı ve KVKK (docs/GIZLILIK-PLANI.md G1):** Sayfayı açanın IP adresi GitHub Pages (ABD) kayıtlarına düşüyor; gizlilik metnine bu yazıldı. Bunun KVKK'da açık rıza gerektiren bir "yurt dışına aktarım" sayılıp sayılmadığını bir hukukçuya sormak isteyebilirsin. Gerekirse seçenek: web oynatıcıyı Türkiye'de ücretsiz bir barındırmaya taşımak (0 TL kuralıyla seçenek az) ya da ilk açılışta tek cümlelik onay.

1. **Gerçek dosyalarla CI (isteğe bağlı):** private repo + `OZEL_TEST_TOKEN` secret'ı; eklenmezse gerçek ölçüm yerelde.

## EKREM'İN YAPMASI GEREKENLER

1. Pages: kod tarafında ayar gerekmiyor (son yayın başarılı). Sayfa yine açılmazsa: Settings → Pages → Build and deployment → Source: "GitHub Actions" seçili olmalı.
2. Gerçek cihaz testleri: `docs/CIHAZ-KONTROL.md` D1–D9 (20 dakikalık plan §G'de hazırlanacak).
3. ~~`main` dalını koru~~ Yapıldı (01.12.2026): "main koruması" kural seti etkin; silme ve zorla itme yasak, `uyum` ve `build` kontrolleri ve PR zorunlu (GitHub API ile doğrulandı).
4. **20 dakikalık cihaz testi:** `docs/CIHAZ-TESTI-20DK.md` (S25+, Tab S10+, iki cihazlı hoparlör, Mac Safari ve iOS Simülatörü). Doldurup bana gönder.
5. **Uzaktan gerçek cihaz (isteğe bağlı; yapmazsan iş durmaz):**
   - Firebase Test Lab: console.firebase.google.com → Google hesabınla gir → **Proje ekle** (ad: nota-uyumu, Analytics'i kapat) → soldan **Test Lab** → **İlk testini çalıştır** → **Robo** → sürüm sayfasındaki APK'yı yükle → cihaz olarak bir Samsung seç → **Başlat**. Ücretsiz Spark planı kredi kartı istemez; günlük sınırlı sayıda gerçek cihaz testi verir. Sonuç sayfasının bağlantısını bana gönder.
   - BrowserStack açık kaynak programı: browserstack.com/open-source → **Apply** → GitHub hesabınla başvur, depo adresini yaz (github.com/iwillcodesomething/nota-uyumu). Onaylanırsa gerçek iPhone'da web oynatıcıyı deneyebiliriz.
6. **Kızılcıklar için arka plansız tek parti kaydı (isteğe bağlı, DoD 3 için):** her partiden birinin kulaklıkla, yalnız kendi partisini söylediği kayıt (telefonla, sessiz oda). Gönderirsen DoD 3'ü onlarla ölçerim.

