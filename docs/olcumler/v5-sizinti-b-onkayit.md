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

## 7. Sonuç (05.12.2026; ölçümden sonra eklendi, yukarısı değişmedi)

Vekil ölçüm: `python3 -I scripts/sizinti_b_olc.py --speex … --webrtc … --n 12 --is 3` (dev eserleri, telifsiz sentetik
12 örnek: 5 referans türü × 3 hoparlör, kodek m4a/opus/wav, rt60 0,38–0,86, düzey −2…+10,6 dB; hizalama bilinir; 16 kHz).
Izgara 24 n'den 12'ye indirildi (makine yükü; seçim kuralı değişmedi).

| Aday (yapılandırma) | Lisans | Boyut | Hız (3 dk) | ERLE medyan / p10 | ΔSDR medyan / en kötü |
|---|---|---|---|---|---|
| Speex MDF, L 0,25 s, 2 geçiş, +10 ms (Kotlin portu) | BSD-3 (Valin/Xiph) | Kotlin .class 24 KB (gzip 12 KB); C .so 39 KB (x86-64 strip) | JVM 4,0 sn (16 kHz) / 5,3 sn (22,05); C 0,7 sn; S25+ ≈ 6–8 sn (tahmin) | 17,5 / 14,4 dB | +0,3 / −7,6 dB |
| aynı, 1 geçiş (nedensel) | | | | 13,6 / 11,6 | 0,0 / −6,2 |
| aynı, zaman ters (geri) | | | | 6,7 / 5,0 | +0,3 / −5,8 |
| aynı, L 0,5 s | | | | 17,1 / 14,4 | −0,3 / −8,8 |
| aynı, 22,05 kHz, L 0,5 s | | | | 17,3 / 14,4 | −1,0 / −6,6 |
| Speex MDF + preprocess kalan yankı bastırma (C; port yok) | BSD-3 | C .so 64 KB | C 0,9 sn | 20,6 / 17,1 | +0,6 / −6,6 |
| WebRTC AEC3, 2 geçiş, +10 ms (C++) | BSD-3 + abseil Apache-2.0 | 1,09 MB (x86-64 strip, APM + abseil) | C 3,0 sn | 31,7 / 25,5 | −7,9 / −14,7 |

Korist korunum koşulu (§5: ΔSDR medyanı > 0 VE en kötü ≥ −1 dB) hiçbir yapılandırmada tutmadı. Kötüleşme korist baskınken
(düzey +9…+11 dB) ve referansta koristin partisi varken (hoca sesi ya da piyano koristin partisini çalıyor): uyarlamalı
süzgeç ilintili korist bileşenini de "yankı" sayıp siliyor (o002 partili_hoca −7,6; o004/o009 yalnız_piyano −4,1). Partisi
olmayan referansta (diger_partiler_piyano) +5,2 / −0,5. AEC3 sızıntıyı en çok bastırıyor ama koristi de bastırıyor (ΔSDR
−8 dB medyan): ses görüşmesi için tasarlanmış doğrusal olmayan bastırıcı. İleri+geri birleşimi fayda vermedi.

Duman (`kontrol-refustu/duman`, 10 örnek; `KontrolRefustuTest`, `KONTROL_SIZINTI=1`, hizalama KÂHİN, Speex L 0,25 s):

| Satır | M-RU.1 yer | M-RU.2 susarken puanlanan (yeşil) | M-RU.3 haksız | M-RU.4 yakalama | M-RU.5 gri | M-RU.6 güvenilmez |
|---|---|---|---|---|---|---|
| ANA, taban (sızıntı çıkarma yok) | %50,0 (değ. yok %50,0) | — | — (%100) | %0,0 (%100) n=8 | %100 | %100 |
| ANA, sızıntı çıkarma | %83,3 (%16,7) | — | — (%100) | %0,0 (%100) n=8 | %100 | %100 |
| susar, sızıntı çıkarma | — | %0,0, yeşil 0 (değ. yok %100: yer bulunamadı) | — | — | — | %50 |
| ANA, sızıntı çıkarma + eşlik kapısı kapalı (yalnız tanı, ürün yapılandırması değil) | %83,3 (%16,7) | — | %0,0 (%24,0) | %50,0 (%25,0) n=8 | %24,0 | %0,0 |

Bulgu: çıkarma yeri iyileştiriyor (%50 → %83) ama kalan sızıntı eşlik kapısını (EslikAlgisi 0,08) hâlâ tetikliyor; 7/10
kayıt "güvenilir değil", referans üstü notaların hepsi gri. Kapı kapalıyken bile yakalama %50 (≥ %98 hedefinin çok altı).
Zorunlu M-RU.4 duman'da tutmadı; vekil korunum koşulu dev sentetikte tutmadı → bayrak varsayılan KAPALI, YASAKLI Y-58.
Dev ölçümü (kuyruk) yalnız kayıt için: §8.

## 8. Dev ölçüm komutu (kuyruk; bu ajan koşmadı)

```
python3 scripts/olcum_kuyrugu.py ekle --ad v5-sizinti-b-dev --tur tam_olcum --butce-dk 90 \
  --komut "KONTROL_REFUSTU=1 KONTROL_REFUSTU_KUME=dev KONTROL_SIZINTI=1 SIZINTI_L=0.25 ./gradlew --max-workers=1 -Dorg.gradle.jvmargs=-Xmx2g :core:jvmTest --tests '*KontrolRefustuTest*' --rerun"
```
Çıktı `testdata-ozel/kontrol-refustu/sonuc/dev-sizinti/refustu.{md,json}`; taban `sonuc/dev` ile karşılaştırılır.
