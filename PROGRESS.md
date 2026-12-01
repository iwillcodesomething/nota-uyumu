# PROGRESS — Görev 3: tekrarlı eserler, kayıt hizalaması, kalan açıklar

> Hiç bağlamı olmayan yeni bir oturum yalnızca bu dosyayı okuyarak devam edebilmelidir.
> Görev tanımı: `docs/GOREV-3.md` (önceki görevlerin kuralları geçerli: `docs/GOREV.md`, `GOREV-2.md`, `GOREV-2-EK.md`, `GOREV-2-EK3.md`). Kararlar: `docs/KARARLAR.md`. Çalışma dalı: `ccr-c625953d-t56843`.

## Oturum başlangıcı (her yeni oturumda)

1. Skill'ler: `SessionStart` hook'u `scripts/skills_kur.sh`'i çalıştırır (`.claude/settings.json`). Hook çalışmadıysa elle çalıştır. Skill'ler `.claude/skills/` altındadır (git dışı); Skill aracında görünmüyorsa `SKILL.md`'yi Read ile okuyup uygula.
2. Gerçek test dosyaları: `testdata-ozel/` (git dışı, **asla commit edilmez**). Bulut oturumu yeniden başlarsa bu klasör boş olur; Ekrem'in yüklediği PDF'ler `/root/.claude/uploads/<oturum>/` altındadır, `testdata-ozel/<ad>.pdf` olarak kopyala (dosya adındaki `xxxxxxxx-` önekini at). Doğru notalar `testdata-ozel/dogru/*.txt` (kaybolursa `docs/GERCEK-TEST-SONUCLARI.md`'deki kapsamla yeniden yazılmalı).
2b. Gerçek ses kayıtları (Ek görev 3): `testdata-ozel/ses/` (git dışı). Oturum yeniden başlarsa `/root/.claude/uploads/31fa8276-c72a-5873-aaf7-767fae8e3ac6/` altındaki `*.wav, *.m4a, *.mp3` dosyalarını, adlarındaki `xxxxxxxx-` önekini atarak oraya kopyala. Orada da yoksa Ekrem'den yeniden yüklemesini iste. Doğrulama: `testdata-ozel/ses/manifest.json` SHA-256 (`python3 scripts/ses_envanteri.py` yeniden üretir; karşılaştırma için önce eskisini sakla).
3. Ölçüm: `python3 scripts/gercek_olcum.py --etiket "<ne değişti>" [--eser a,b]` → `docs/GERCEK-TEST-SONUCLARI.md`.
4. Yerel derleme: Android SDK `/opt/android-sdk` (yoksa `docs/KARARLAR.md` K-003), `local.properties` içinde `sdk.dir`. Kotlin/JS için `-PyerelNode`.

## Definition of Done (Görev 3)

| # | Ölçüt | Hedef | Durum |
|---|---|---|---|
| 1 | Tekrar, dolap, D.S./D.C. okuma (gerçek eserlerdeki bütün işaretler) | ≥ %95 doğru; okunamayan form düzenleyiciyle düzeltilebilir | başlamadı |
| 2 | Kayıt ölçü yolu, doğru yolla örtüşme (10 kayıt) | ≥ %98 | başlamadı |
| 3 | Doğru söylenmiş kayıtların puanı (Kızılcıklar dahil bütün kayıtlar) | ≥ 95 | başlamadı |
| 4 | Eklenen hataları yakalama | ≥ %99 | başlamadı |
| 5 | Tempo, tek parti ve tutti ayrı | medyan ≤ 60 ms, %95 ≤ 150 ms, fermata sonrası ≤ 60 ms | başlamadı |
| 6 | J'entends: parti tespiti (çift parti, oktav), "notada olmayan ses" nedeni, akla yatkın olmayan tempo uyarısı | açıklanmış ve düzeltilmiş | başlamadı |
| 7 | Hoparlör (kulaklık modu ve gerçek kayıtlar dahil): yanlışı doğru sayma | ≤ %1 her koşulda | başlamadı |
| 7a | Hoparlör: haksız ceza | ≤ %1 | başlamadı |
| 7b | Hoparlör: puan farkı | medyan ≤ 2, %95 ≤ 5 | başlamadı |
| 8 | Hizalama güveni düşük bölümler | puana katılmaz, arayüzde gösterilir | başlamadı |
| 9 | Web oynatıcı | canlı ve duman testli | başlamadı |
| 10 | Gerileme | `scripts/tam_olcum.sh` yeşil; önceki hiçbir ölçüt gerilemedi | başlamadı |
| 11 | Belgeler, 20 dakikalık cihaz test planı, sürüm | tamam | başlamadı |

## Tamamlandı (önceki görevler, özet)

- **Koro v1** (PR #4, #5; v2.2.38): Koro Paketi, Eser Hazırla, düzeltme ekranı, KMP çekirdek, web oynatıcı.
- **Görev 2 + Ek görev 1–2** (PR #6; v2.3.100): piyanolu partisyonlar (koro doğruluğu ≥ %97,7, piyano karışması 0), tempo haritası, perde bozulmadan yavaşlatma, tasarım, `.notauyumu` uzantısı, hoparlörle puanlama (`docs/HOPARLOR.md`, K-017).
- **Ek görev 3** (PR #7; v2.3.124): kayıt tanıma ve özeti, ayrı parti kayıtları, gerçek kayıtla ölçümler (`docs/GERCEK-TEST-SONUCLARI.md`). Açık kalanlar bu görevin konusu.

## Aktif iş

A: form okuma ve forma göre hizalama.

**G3 başlangıç (8fafe3e, temiz kopyada):** `docs/olcumler/g3-baslangic.json`, `g3-baslangic-hoparlor.txt`, `gercek-test-gecmisi.json` ("G3 başlangıç"). Tempo medyan 22 ms / %95 500 ms (tek parti), tutti 9/163 ms; puan Bisiklet Bas 99,0, Kızılcık 57,8–65,8; hata yakalama %48–55; hoparlör (sentetik, gerçekçi) puan verilen koşullarda hedefler tutuyor; gerçek kayıtla hoparlör geçersiz (temel 38 puan); form okuma (yalnız homr) 22/45 işaret.

## Sıradaki adımlar

2. A: Kızılcıklar doğru ölçü yolu → form okuma → yol grafiği hizalama → güven.
3. B: J'entends içerik ve parti tespiti. C: tempo. D: akort affı (#3 onaylandı), AEC, hoparlör ve puanlama.
4. E: Pages. F: `tam_olcum.sh`, ek testler. G: 20 dakikalık cihaz planı. H: belgeler, E3 raporu, yayın.

## Açık sorunlar / ENGEL

- GitHub Actions artifact'ları bu oturumdan indirilemiyor (ağ politikası); CI çıktıları günlükten okunuyor.
- Açık koro veri setleri (zenodo) indirilemiyor (403).

## EKREM'İN KARARI GEREKİYOR

1. **Gerçek dosyalarla CI (isteğe bağlı):** private repo + `OZEL_TEST_TOKEN` secret'ı; eklenmezse gerçek ölçüm yerelde.

## EKREM'İN YAPMASI GEREKENLER

1. (Pages sorunu §E'de incelenecek; ayar gerekiyorsa adımlar buraya yazılır.)
2. Gerçek cihaz testleri: `docs/CIHAZ-KONTROL.md` D1–D9 (20 dakikalık plan §G'de hazırlanacak).
