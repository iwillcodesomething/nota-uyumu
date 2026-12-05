# v5 referans üstü — sızıntı çıkarma (b): hazır açık lisanslı yankı giderici, ÖN-KAYIT EKİ (K-076 m.3(b), 05.12.2026)

Ana ön-kayıt `v5-refustu-onkayit.md`'ye ektir; ölçütleri ondan alır, gevşetmez. Bu belge ölçümden ÖNCE commit edilir.
Seçim (aday, parametre) yalnız `dev`; `test` kilometre taşında bir kez. Her satırda değ. yok oranı verilir.

## 1. Adaylar ve kaynak (R-1: ürün ağ çağrısı yapmaz; kaynak yalnız paket yöneticisinden, geliştirme anında)

| Aday | Kaynak (paket yöneticisi) | Lisans | Ürün uygunluğu |
|---|---|---|---|
| S: SpeexDSP `mdf.c` (AUMDF yankı giderici) ± `preprocess.c` (kalan yankı bastırma) | crates.io `aec-rs-sys` 1.0.0 (içinde speexdsp kaynağı) | BSD-3 (Xiph, J.-M. Valin; dosya başlıkları) | uygun (BSD; NOTICE satırı) |
| W: WebRTC AEC3 (`EchoCanceller3`, `AudioProcessing`) | PyPI `aec_audio_processing` 1.0.1 sdist (içinde PulseAudio `webrtc-audio-processing`) | BSD-3 (WebRTC) + PATENTS; bağımlılık abseil-cpp Apache-2.0 | yalnız ölçüm üst referansı: abseil Apache-2.0 (BSD/MIT değil) → ürüne girmesi Ekrem kararı |

PyPI `pyaec` (aec-rs ikilisi; içerik S ile aynı algoritma) ve `speexdsp` (yalnız sarmalayıcı, sistem kitaplığı ister) kullanılmaz.
GitHub'dan kaynak çekilmez.

## 2. Entegrasyon yolları (değerlendirilecek)

- Android: (i) NDK/JNI ile C/C++ kaynağı (`externalNativeBuild`, arm64-v8a + armeabi-v7a .so); (ii) saf Kotlin portu.
- Web: (i) WASM (emscripten); (ii) Kotlin/JS (ortak çekirdek).
- Tercih: `commonMain` saf Kotlin portu (tek kod, iki platform, ağ yok). W (≈ 30 bin satır C++ + abseil) için port gerçekçi
  değil → yalnız JNI/WASM; S (`mdf.c` ≈ 1 300 satır) port edilebilir.
- Motor bayrağı `SembolikKontrolMotoru.Ayar.sizintiCikarma` (varsayılan KAPALI/null); bayraksızken motor bit bit aynı.

## 3. Çevrimdışı, iki geçişli kullanım (nedensel olmayan)

Girdi: hizalanmış referans (başka ajanın `ReferansHizalama`'sı; bu deneyde hizalama bilinir: kâhin parçaları + saat kayması
uygulanmış çalınan sinyal). Geçiş 1: süzgeç dosyanın tamamında ısınır (çıktı atılır). Geçiş 2: ısınmış durumla yeniden
çalıştırılır, çıktı bu geçişten. İsteğe bağlı: mikrofon 10 ms geciktirilir (hizalama hatasına nedensel olmayan pay).
İleri+geri (zaman ters) geçiş yalnız ölçülür: oda tepkisi ters zamanda nedensel olmadığından beklenti düşük.

## 4. Sentetik test sinyali (telifsiz; `scripts/sizinti_b_olc.py`; commit edilmez çıktı `testdata-ozel/kontrol-refustu/sizinti-b/`)

Eserler `kontrol_kulliyat.havuz` dev yarısı (SHA-1 kümesi). Örnek başına: korist (`kulliyat_ses.sentezle`, oda tepkisi) +
referans (5 tür, `kontrol_refustu_kulliyat` ile aynı tarif: hoca sesi + piyano) → saat kayması ±(0,01–0,1) % → hoparlör
{telefon, bluetooth, dizüstü} bant + tanh doyma → oda (rt60 0,2–0,9; ayrı konum) → toplam + gürültü (SNR 28–40) → mikrofon
modeli → sıkıştırma {m4a/aac 64–128, opus 24–32, wav}; referans dosyası %30 opus. Korist/sızıntı düzeyi −6…+12 dB.
Bileşenler ayrı tutulur (korist hedefi = mikrofon modelinden geçmiş korist). Sayı: dev 24 (yöntem × parametre ızgarası
için), örnekleme hızı 16 kHz (AEC3 22,05 kHz desteklemez; ikisi de 16 kHz'de karşılaştırılır; S ayrıca 22,05 kHz).

## 5. Ölçütler

Zorunlu (ana ön-kayıt): **M-RU.2** (korist susarken puanlanan nota ≤ %1, yeşil = 0) ve **M-RU.4** (hata yakalama ≥ %98;
koristin partisi referanstayken ayrıca ≥ %98). Bunlar motor + külliyat (`kontrol-refustu`) ile ölçülür; dev ölçümü yalnız
kuyruktan (`olcum_kuyrugu.py`); duman burada.

Ara vekil (yalnız aday/parametre seçimi, dev sentetik):
- **ERLE** (dB) = 10·log10(P(mikrofondaki sızıntı) / P(çıktı)), korist susarken (yalnız sızıntı + gürültü), referansın etkin
  olduğu kareler; medyan ve 10. yüzdelik.
- **SDR** (ölçek değişmez, dB): çıktı ↔ korist hedefi, karışımda; ayrıca ΔSDR = SDR(çıktı) − SDR(giriş). Korist korunumu
  koşulu: ΔSDR medyanı > 0 ve en kötü örnekte SDR(çıktı) ≥ SDR(giriş) − 1 dB.
- Hız: 3 dk 16 kHz (ve 22,05 kHz) kayıt, JVM (Kotlin port) ve yerel C; S25+ tahmini = JVM × 1,5 (tahmin, ölçüm değil).
- APK boyutu: arm64 .so (strip, `-O2`) ya da Kotlin sınıf boyutu (dex öncesi .class toplamı).

Seçim kuralı (önceden): lisansı ürüne uygun adaylar içinde korist korunum koşulunu sağlayan, ERLE medyanı en yüksek
yapılandırma. W'nin ERLE'si S'yi ≥ 6 dB geçerse "üst referans farkı" olarak raporlanır, lisans kararı Ekrem'e yazılır.
Ürüne açma (bayrak varsayılan AÇIK) yalnız M-RU.2 ve M-RU.4 dev'de tutarsa (M-RU.3/5 gerilemeden); tutmazsa bayrak kapalı
kalır ve YASAKLI'ya (Y-58'den) yazılır.

## 6. Önceki deneme farkı (Y-17, K-017)

Y-17: PBFDAF yankı silici CANLI hoparlör puanlamasında, sentez tınısı + hedefi bilen perdenin üstüne; iyileştirmedi. Fark:
burada (1) sızıntı korist düzeyinde ya da üstünde (−6…+12 dB) ve içinde koristin partisi var — çıkarmadan motor kaydı
tümüyle gri sayıyor (teşhis §4); (2) çevrimdışı iki geçiş (ısınmış süzgeç, nedensel olmayan pay); (3) hazır, ölçülmüş
AEC'ler (Speex AUMDF + kalan yankı bastırma, AEC3), kendi yazımımız değil.
