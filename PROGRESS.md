# PROGRESS — Görev 3: tekrarlı eserler, kayıt hizalaması, kalan açıklar

> Hiç bağlamı olmayan yeni bir oturum yalnızca bu dosyayı okuyarak devam edebilmelidir.
> Görev tanımı: `docs/GOREV-3.md` + `docs/GOREV-3-EK.md` (çakışmada EK geçerli; çalışma sırası EK §8) (önceki görevlerin kuralları geçerli: `docs/GOREV.md`, `GOREV-2.md`, `GOREV-2-EK.md`, `GOREV-2-EK3.md`). Kararlar: `docs/KARARLAR.md`. Çalışma dalı: `ccr-c625953d-t56843`.

## Oturum başlangıcı (her yeni oturumda)

1. Skill'ler: `SessionStart` hook'u `scripts/skills_kur.sh`'i çalıştırır (`.claude/settings.json`). Hook çalışmadıysa elle çalıştır. Skill'ler `.claude/skills/` altındadır (git dışı); Skill aracında görünmüyorsa `SKILL.md`'yi Read ile okuyup uygula.
2. Gerçek test dosyaları: `testdata-ozel/` (git dışı, **asla commit edilmez**). Bulut oturumu yeniden başlarsa bu klasör boş olur; Ekrem'in yüklediği PDF'ler `/root/.claude/uploads/<oturum>/` altındadır, `testdata-ozel/<ad>.pdf` olarak kopyala (dosya adındaki `xxxxxxxx-` önekini at). Doğru notalar `testdata-ozel/dogru/*.txt` (kaybolursa `docs/GERCEK-TEST-SONUCLARI.md`'deki kapsamla yeniden yazılmalı).
2b. Gerçek ses kayıtları (Ek görev 3): `testdata-ozel/ses/` (git dışı). Oturum yeniden başlarsa `/root/.claude/uploads/31fa8276-c72a-5873-aaf7-767fae8e3ac6/` altındaki `*.wav, *.m4a, *.mp3` dosyalarını, adlarındaki `xxxxxxxx-` önekini atarak oraya kopyala. Orada da yoksa Ekrem'den yeniden yüklemesini iste. Doğrulama: `testdata-ozel/ses/manifest.json` SHA-256 (`python3 scripts/ses_envanteri.py` yeniden üretir; karşılaştırma için önce eskisini sakla).
3. Ölçüm: `python3 scripts/gercek_olcum.py --etiket "<ne değişti>" [--eser a,b]` → `docs/GERCEK-TEST-SONUCLARI.md`.
4. Yerel derleme: Android SDK `/opt/android-sdk` (yoksa `docs/KARARLAR.md` K-003), `local.properties` içinde `sdk.dir`. Kotlin/JS için `-PyerelNode`.

## Definition of Done (Görev 3 + EK, `docs/GOREV-3-EK.md` §7)

> Bu tablo `scripts/durum_tablosu.py` ile `docs/olcumler/son.json`'dan üretilecek (EK §1.1). Betik hazır olana dek elle tutulur.

| # | Ölçüt | Hedef | Başlangıç (G3) | Son | Durum |
|---|---|---|---|---|---|
| 1 | Form işaretleri | ≥ %95; okunamayan düzenleyiciyle düzeltilebilir | 22/45 (%49) | 44/45 (%97), fazla 0 | ölçüt ✓, düzenleyici yok |
| 2 | Ölçü yolu örtüşmesi (10 kayıt) | ≥ %98 | — | Bisiklet 4/4 %100; Kızılcık %100 / 98,5 / 98,5; J'entends ölçülmedi | kısmi |
| 3 | Doğru söylenmiş kayıt (yalnız §1.3 doğrulanmış notalar) | ≥ 95 | Kızılcık 57,8–65,8 | Alto 79,9, Soprano 62,7, Bas 59,8 (doğrulama yapılmadan) | ✗; §1.3 hakem bekleniyor |
| 4 | Hata yakalama (≥ 80 c, yanlış nota, oktav varsayılan) | ≥ %99 | %48–55 (eski tanım) | ±100: %97,5–98,3; +300: %100; oktav: affediliyor | ✗; §1.4 yeni tanım |
| 4a | Sınır (35–80 c) sarı/kırmızı | ≥ %90 | — | — | başlamadı |
| 5 | Tempo (≥ 150 başlangıç/kayıt) | medyan ≤ 60, %95 ≤ 150, kaçırma ≤ %2, fermata ≤ 60 | n = 0–9/bölüm (geçersiz) | — | ✗; §1.2 doğru veri yok |
| 6 | J'entends | oktav katlamalı çok parti tanınır, fazlalık açıklanır, sıçrama 0 | — | — | başlamadı |
| 7 | Hoparlör (gerçek kayıt, puan verilen koşul) | haksız ≤ %1, kaçırma ≤ %1, fark ≤ 2/5, kapsama ≥ %90 | geçersiz (kapsama %39–67) | — | başlamadı |
| 8 | Hizalama güveni | yanlış hizalı ölçünün ≤ %1'i güvenilir; güvensiz gri ve puan dışı | — | — | başlamadı |
| 9 | Web oynatıcı | canlı + CI duman testi | 404 bildirildi | 8fafe3e yayını başarılı (deploy günlüğü); duman testi eklendi (74dbf78), main'de çalışacak | kısmi |
| 10 | Gerileme | `tam_olcum.sh` yeşil, tablo otomatik | — | — | başlamadı |
| 11 | Belgeler | PUANLAMA, CIHAZ-TESTI-20DK, sürüm notları, E3 raporu | — | — | başlamadı |

## Tamamlandı (önceki görevler, özet)

- **Koro v1** (PR #4, #5; v2.2.38): Koro Paketi, Eser Hazırla, düzeltme ekranı, KMP çekirdek, web oynatıcı.
- **Görev 2 + Ek görev 1–2** (PR #6; v2.3.100): piyanolu partisyonlar (koro doğruluğu ≥ %97,7, piyano karışması 0), tempo haritası, perde bozulmadan yavaşlatma, tasarım, `.notauyumu` uzantısı, hoparlörle puanlama (`docs/HOPARLOR.md`, K-017).
- **Ek görev 3** (PR #7; v2.3.124): kayıt tanıma ve özeti, ayrı parti kayıtları, gerçek kayıtla ölçümler (`docs/GERCEK-TEST-SONUCLARI.md`). Açık kalanlar bu görevin konusu.

## Aktif iş

EK §1: ölçüm altyapısı (tam_olcum.sh → son.json → durum_tablosu.py; tempo doğru verisi; üç yönlü hakem; PUANLAMA.md).

**Bulgular (0a374e5):** Kızılcık Soprano kaydında bas partisi arka planda duyuluyor (Si4'te 497 Hz yanında Mi3 165 Hz harmonikleri); perde izleyici ortak alt temele (1/3 frekans) kilitleniyor. İzleyici adım/süzgeç ve "beklenen perde adayı" denendi: etkisi ≤ 2 puan, alınmadı. Rubato payındaki ölçümler artık paydadan çıkıyor (küçük iyileşme). `testdata-ozel/cikti/ses-analiz.json` son çalıştırmada yalnız Kızılcık kayıtlarıyla yazıldı: tam GercekSesTest yeniden koşulmalı.

## Sıradaki adımlar (EK §8)

1. §1 ölçüm altyapısı → "G3-EK başlangıç" ölçümü.
2. §3 Kızılcıklar + §2.1 güven puanı.
3. §2.2–2.4 tempo akla yatkınlığı, J'entends.
4. §4 puanlama (Karar #3, oktav varsayılanı hata) ve hoparlör.
5. §6 cihaz planı (S25+, Tab S10+, Mac Safari + iOS Simülatörü), belgeler, PR → main → APK + web → son rapor.

## Açık sorunlar / ENGEL

- GitHub Actions artifact'ları bu oturumdan indirilemiyor (ağ politikası); CI çıktıları günlükten okunuyor.
- Açık koro veri setleri (zenodo) indirilemiyor (403).

## EKREM'İN KARARI GEREKİYOR

1. **Gerçek dosyalarla CI (isteğe bağlı):** private repo + `OZEL_TEST_TOKEN` secret'ı; eklenmezse gerçek ölçüm yerelde.

## EKREM'İN YAPMASI GEREKENLER

1. Pages: kod tarafında ayar gerekmiyor (son yayın başarılı). Sayfa yine açılmazsa: Settings → Pages → Build and deployment → Source: "GitHub Actions" seçili olmalı.
2. Gerçek cihaz testleri: `docs/CIHAZ-KONTROL.md` D1–D9 (20 dakikalık plan §G'de hazırlanacak).
