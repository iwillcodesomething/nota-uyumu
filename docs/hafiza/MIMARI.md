# Mimari

- **core/** (Kotlin Multiplatform; K-005): ortak çekirdek.
  - `commonMain`: puanlama (`Scoring.kt`: birimler, merkez perde, neden kodları, kontur), perde ölçümü (`Yin.kt`,
    `HedefliOlcer.kt`, `PitchTracker.kt`), oktav kararı (`OktavKarari.kt`), oturum sesi (`ZamanliSes.kt`), yavaşlatma
    (`TimeStretch.kt`, WSOLA), form (`Form.kt`, `FormDuzenleyici.kt`), sentez, paket biçimi (`paket/`), eşliksiz söyleme,
    gecikme ölçümü, parti tercihi.
  - `jvmMain` (Android + testler): MusicXML okuma, OMR (`omr/`, homr ONNX), hizalama ve kayıt analizi (`align/`:
    `ScoreAligner`, `KayitAnalizi` parti varlığı), çözümleme (`transcribe/`: Basic Pitch, `OktavKanitlayici`).
  - `jsMain/web`: web için dışa açılan çekirdek (`WebCore.kt`).
  - `jvmTest`: gerçek kayıt ölçümleri (`GercekPuanTest`, hakem `Hakem.kt`), külliyat testleri (`kulliyat/`).
- **app/** (Android, Compose): `ui/` ekranlar ve `AppViewModel`, `audio/` (kayıt, AAC), `data/` (kitaplık).
- **web/** (TypeScript + Vite, çerçevesiz; K-007): `ui.ts`, `metinler.ts`, `mic-worklet.js`, elle yazılmış service worker
  (K-009); Playwright testleri `web/tests/`.
- **scripts/**: ölçüm (`tam_olcum.sh`, `olcum_topla.py`, `olcum_kuyrugu.py`, `faktoriyel.py`, `kulliyat_*.py`),
  durum tablosu, uyum kontrolü, lisans üretimi.
- **Veri:** `testdata-ozel/` (telifli, asla commit edilmez), `docs/olcumler/` (ölçüm sonuçları JSON).
- **Hafıza:** `docs/hafiza/` (bu klasör); durum `PROGRESS.md`.
