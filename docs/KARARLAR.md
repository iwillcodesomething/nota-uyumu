# Teknik kararlar

Her karar: bağlam → karar → gerekçe / ölçüm. Yeni kararlar sona eklenir.

## K-001 — homr 566 modellerinin kaynağı (30.11.2026)

- **Bağlam:** homr, 566 checkpoint'ini sürüm sayfasından kaldırdı (`encoder/decoder_pytorch_model_566-…zip` → 404). CI bu yüzden kırıldı.
- **Karar:** `scripts/homr_modelleri.sh` önce upstream'i dener; yoksa bu deponun yayımlanmış v2.2.15 APK'sından `assets/homr/*.onnx` dosyalarını çıkarır. İki yolda da `.onnx` SHA-256 değerleri (`ab4135c1…`, `c6075364…`) birebir doğrulanır.
- **Gerekçe:** Aynı dosyalar, aynı lisans (AGPL-3.0), ek maliyet ve repo yazma işlemi yok. Ölçüm: APK'dan çıkarılan iki dosyanın hash'i betikteki beklenen değerlerle eşleşti.
- **Not:** 617 modeline geçiş ayrı bir karar (bkz. `docs/OMR-ARASTIRMA.md`).

## K-002 — Çalışma dalı (30.11.2026)

- **Bağlam:** Görev `koro-v1` dalını öneriyor; bu bulut ortamı yalnızca `ccr-c625953d-t56843` dalına push izni veriyor.
- **Karar:** Çalışma `ccr-c625953d-t56843` dalında yürür; `main`'e PR ile gidilir. CI bu dalda da tetiklenir.

## K-003 — Yerel derleme ortamı (30.11.2026)

- Android SDK (platform 35, build-tools 35.0.0) `dl.google.com`'dan `/opt/android-sdk`'ya kuruldu; ağ izni için kişisel "nota-uyumu" bulut ortamı oluşturuldu.
- Maven Central geçici hız sınırı verdiğinde, derleme doğrulaması GitHub Actions'a bırakılır; sınır aşılmaya çalışılmaz.
