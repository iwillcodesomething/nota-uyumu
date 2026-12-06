# v4.3 envanteri: nota okumanın genişletilmesi (GOREV-7 §7, eski adıyla v3.3)

Başlangıç: 06.12.2026 21:00 (İstanbul), dal `v43-nota-okuma` (4ec7668'den), worktree `.claude/worktrees/v43`.
Bu belge aynı zamanda ilerleme günlüğüdür: limit durdurursa en alttaki "İlerleme" bölümünden devam edilir.

## 1. Kodda bugün ne var

### §7.1 Tempo işaretleri (UYUM #186: "planlandı (G7 §7.1)")

| Yol | Ne yapıyor | Sınır |
|---|---|---|
| `core/src/jvmMain/.../PdfTempo.kt` | PDF **metin katmanından** ilk sayfadaki tek tempo işareti (♩/q = N, Andante…) | Taranmış PDF ve fotoğrafta metin yok → null. Yalnız ilk sayfa, yalnız ilk işaret; ölçü konumu yok. |
| `app/.../arkaplan/IsTurleri.kt:180` | OMR ağır işinde `PdfTempo.oku` sonucu eserin varsayılan temposu | Ürüne bağlı tek yol bu. |
| `core/src/jvmMain/.../MusicXmlParser.kt` `TempoIsaretleri` | MusicXML'de sayılı/sözlü tempo, rit./rall., a tempo, fermata → tempo haritası | Yalnız MusicXML girdisinde. Sözlük: 14 İtalyanca + 5 Türkçe terim. |
| `core/src/jvmMain/.../omr/OmrScoreBuilder.kt` | OMR eseri tek tempo (`DEFAULT_BPM`) ile kurulur | Görüntüden tempo işareti okunmuyor. |
| `core/src/jvmMain/.../omr/FormIsaretBulucu.kt` | Sistem üstü bantta simge + isteğe bağlı OCR (`MetinOkuyucu`) ile D.S./Fine/Coda | Altyapı tempo için yeniden kullanılabilir (bant, ölçü sınırları, sözcük kutusu → ölçü). |
| `core/src/jvmTest/.../kulliyat/KulliyatOmrTest.kt` | Külliyatta `omr_tempo_isareti`: her yazılı işaretin ölçüsünde okunan tempo ±%10 | Bugün yalnız varsayılan tempo tesadüfen tutunca doğru. |

Kararlar: K-019 (telefonda yazı okuma yok; Tesseract4Android ≈ 20–30 MB), R-1 (ağ yok). Görüntüden tempo okuma
telefona Tesseract ile girecekse K-019'un yeniden değerlendirilmesi gerekir (Ekrem kararı).

### §7.2 Şarkı sözü (T11, K-028 deneysel)

| Yol | Ne yapıyor |
|---|---|
| `core/src/jvmMain/.../omr/SozOkuyucu.kt` (G5) | (1) porte altı şeridi düzleştirip kırpar, (2) bileşenlerden satır ve hece kutuları, tire/uzatma çizgisi, (3) her hece **ayrı** OCR (`HeceOkuyucu`), birleşik grup için `turkceHecele`, (4) hece–nota eşleme: eşit sayıda sırayla, değilse konum maliyetli DP (`esle`). Bağ içi notalar hece almaz. |
| `core/src/jvmMain/.../omr/OmrPipeline.kt` `sozleriOku` | `soz` verilirse her porte için `SozOkuyucu.heceler` + `esle`; sonuç `Note.lyric` |
| `core/src/jvmTest/.../SozOlcumTest.kt` | Gerçek eser sayfalarında homr (önbellekli) + `TesseractHece` (tek sözcük kipi, psm 8/10, `tur`) |
| `scripts/soz_olcum.py` | Doğru hece dosyasıyla karşılaştırma: eşleme doğruluğu, metin tam, hizalanan nota |

Yani GOREV-7 §7.2'nin dört adımının ilk biçimleri G5'te zaten var: şerit kırpma, Türkçe heceleme, DP eşleme.
Yeni olan yalnız "Tesseract satır modu + dil karışımı"; diğer üçü bu oturumda **farklı** biçimlerle denenir
(fark ön-kayıtta yazılı).

### §7.3 Dinamikler (isteğe bağlı)

Kodda okuma yok. `SozOkuyucu.HECE_DEGIL` p/f/mf/sfz'yi söz şeridinden yalnız **eler**. homr dinamik vermiyor.

### §7.4 Gerileme ölçütleri (OMR)

`KulliyatOmrTest` (dev/test) ve `OmrModelTest`/`OmrBagOlcumTest`/`FormOkumaTest` (gerçek eserler). Elle düzeltme yükü:
`docs/olcumler/` altında form okuma (`form-okuma.json`, testdata-ozel/cikti) ve EK2 E1 elle düzeltme sayımı.

## 2. Ölçüm betikleri, külliyat ve bugünkü sayılar

### Gerçek eserler (testdata-ozel; telifli, commit edilmez)

| Veri | Durum (06.12.2026) |
|---|---|
| `Bisiklet_SSATB.pdf`, `k_z_lc_klar_oldu_mu_1.pdf`, `jentends_le_moulin.pdf` + `cikti/sayfalar/*` | var |
| `10.s_n_f_c_ok_sesli_koro_10` (Kırlara Doğru) PDF ve sayfaları | **yok** (kap yenilenince kayboldu; uploads'ta da yok) |
| `dogru/soz/*.txt` (gözle yazılmış söz doğrusu; %88,1'in dayanağı) | **yok** (A' listesi, yedeklenmemiş) |
| `docs/olcumler/tempo-isaretleri.json` | gözle doğrulanmış tempo işaretleri: Bisiklet 5 (fermata, ♩=135, ♩=110 ×2, ♩=135), Kızılcıklar 3 (rit., fermata, A tempo), J'entends 0 |

Sonuç: G5'in **%88,1** sayısı (`docs/olcumler/g5-t11-soz.json`: Kızılcıklar %94,8, Kırlara Doğru %86,9, Bisiklet %79,3;
metin tam %62,8, hizalanan nota %90,7 → değerlendirilemedi %9,3) bugün **yeniden üretilemez**. Gerçek eserde söz
ölçümü için doğrunun yeniden gözle yazılması gerekir (Ekrem'e bağlı ya da ajan gözüyle; bkz. §5).

### Külliyat (testdata-ozel/kulliyat; telifsiz, betikle üretilir, GOREV-7-EK1 §2)

| Küme | Gravürlü parça | Tempo işareti (sayılı / sözlü+sayılı) | rit./a tempo | Fermata | Sözlü parça |
|---|---|---|---|---|---|
| dev | 72 (Bach 48, prosedürel 24; temiz 18, tarama 21, telefon 17, düşük 16) | 48 / 31 | 10 | 297 | 67 |
| test | 47 (Bach 26, prosedürel 21) | 26 / 33 | 9 | 159 | 44 |

Bach sözleri Almanca (heceli, tireli, melizmalı); prosedürel parçaların sözleri Türkçe hece havuzundan
(`kulliyat_nota.HECELER`), her partide. Doğru: `parca.musicxml` / `nota.json` (`Note.lyric`), `bilgi.json`
(`tempolar`, `yorum`, `fermatalar`).

Bugünkü külliyat OMR sayıları (`kulliyat/sonuc/<küme>/omr.json`, son koşu):

| Ölçüt | dev | test |
|---|---|---|
| Nota doğruluğu | %80,3 | %78,9 |
| Parti eşleme | %84,7 | %74,5 |
| Piyano ayrımı | %91,7 | %85,1 |
| Form (formlu) | %59,5 | %47,8 |
| Bağ aynı / bulma | %99,2 / %73,6 | %98,8 / %45,9 |
| **Tempo işareti (±%10)** | **%30,1** (n=73) | **%26,4** (n=53) |
| Okunamayan parça (değerlendirilemedi) | %8,3 | %8,5 |
| Bellek tepe | 235,9 MB | 242,9 MB |

Not: tempo işareti %30'u okuma değil; varsayılan tempo tesadüfen ±%10 içine düşüyor.

### Tesseract (yerel ölçüm aracı; apt, 06.12.2026)

| Dil verisi | Kaynak | Lisans | Boyut |
|---|---|---|---|
| tur | tesseract-lang 4.1.0 (tessdata_fast) | Apache-2.0 | 4,55 MB |
| eng | aynı | Apache-2.0 | 4,11 MB |
| ita | aynı | Apache-2.0 | 2,70 MB |
| lat | aynı | Apache-2.0 | 3,19 MB |
| fra | aynı | Apache-2.0 | 1,13 MB |
| Motor | tesseract 5.3.4 (Apache-2.0); Android: Tesseract4Android (Apache-2.0), K-019'a göre ≈ 20–30 MB | | |

APK'ya bu oturumda hiçbir şey eklenmedi; uyum_kontrol "apk" etkilenmez. Telefona bağlama K-019 + Ekrem kararı ister.

## 3. Ölçütler (ön-kayıt `v43-onkayit.md`)

- Tempo işareti okuma ≥ %90, yanlış okuma ≤ %5 (her ikisi dev eğitim, dev dış ve test'te ayrı); değerlendirilemedi ayrıca.
- Söz hece–nota eşleme ≥ %95; değerlendirilemedi ayrıca. < %95 → deneysel kalır (K-028).
- Gerileme (§7.4): form, parti eşleme, piyano ayrımı, bağ, elle düzeltme yükü: dev'de önce = sonra (OMR nota
  akışına dokunulmadığı sürece birebir aynı olmalı).

## 4. İlerleme (günlük)

- 21:00 worktree, Tesseract kurulumu, envanter.
- 21:20 Kod (e9cdddf): `TempoIsaretOkuyucu` (T1/T2), `SozOkuyucu` S1–S3 bayrakları, `NotaOkumaKulliyatTest` (döküm),
  `scripts/v43_olc.py` (puan). Tanı (yalnız eğitim yarısı, tam sayfa OCR, yöntem değil): 40 sayılı işaretin 24'ünde sayı
  okunuyor; bant kırpma ve büyütmeyle artması bekleniyor.
- 21:25 Eğitim koşusu başladı: T0:yok, T1:S0, T2:S1 (`kulliyat/sonuc/dev/v43/`). Devam komutu:
  `scripts/agir_is.sh` altında `NOTA_OKUMA=1 KULLIYAT=1 KULLIYAT_KUME=dev NOTA_YARI=egitim NOTA_TEMPO=.. NOTA_SOZ=.. ./gradlew -q :core:jvmTest --tests '*NotaOkumaKulliyatTest*' --rerun`,
  puan: `python3 scripts/v43_olc.py <döküm> [--taban T0-yok-egitim.json]`.
- 21:45–22:20 Eğitim sonuçları (dev eğitim, 36 parça, 2 okunamayan; tempo değerlendirilemedi %6,38, söz %13,14 hepsinde aynı):

  | Yöntem | Tempo okuma / yanlış | Söz eşleme | Karar |
  |---|---|---|---|
  | T0:yok | (taban) | – | – |
  | T1:S0 | %75,0 / %2,27 | S0 (kırılım: kapalı porte %29,6) | T1 kalır |
  | T2:S1 | %75,0 / %2,27 (T1 ile aynı) | S1 %60,49 | T2 geri (Y-140), S1 kalır |
  | T3:S2 | %70,45 / %2,27 | S2 %58,56 | T3 geri (Y-141), S2 geri (Y-142) |
  | T1:S3 (S1 üstüne) | – | %60,49 (S1 ile aynı) | S3 geri (Y-143) |
  | T1:S1+S4 | – | %61,36 | S4 kalır |
  | T1:S1+S4+S5 | – | %61,76 | S5 kalır |
  | T4:yok | %75,0 / %2,27 (T1 ile aynı) | – | T4 geri (Y-144) |

  Nota akışı gerilemesi: hiçbir koşuda yok. Seçilen: T1 + S1+S4+S5. Hedefler (tempo ≥ %90, söz ≥ %95) eğitimde tutmuyor.
- 22:45–23:00 Dış yarı (dev dış, 36 parça, 4 okunamayan; her yöntem bir kez, ayar yok). Değerlendirilemedi: tempo %11,9, söz %23,18 (hepsinde aynı):

  | Yöntem | Tempo okuma / yanlış | Söz eşleme |
  |---|---|---|
  | T0:yok | %0 / %0 (eski ölçü ±%10: %28,2) | – |
  | T1:S0 | %56,76 / %0 (eski ölçü %53,9) | %71,50 |
  | T2:S1 | %56,76 / %0 | %70,94 |
  | T3:S2 | %51,35 / %0 | %65,13 |
  | T4:S3 | %56,76 / %0 | %70,94 |
  | T1:S1+S4 | – | %70,87 |
  | T1:S1+S4+S5 (seçilen) | – | %68,28 |

  Sonuç: tempo T1 dışta da tabanın açık üstünde (%0 → %56,8, yanlış %0) ama hedefin (%90) çok altında; eğitim–dış farkı
  büyük (%75,0 / %56,8). Söz seçimi dışa **genellenmedi**: S1+S4+S5 dışta S0'dan 3,2 puan düşük (eğitimde 1,3 puan
  yüksekti). Örneklem küçük (36 parça, ~1400 hece); dışa göre ayar yapılmadı. İki ölçüt de hedefin altında → K-028
  gereği deneysel; bayraklar varsayılan kapalı, ürün yolu değişmedi. **test kümesi koşulmadı** (tek atımlık;
  koordinatör/Ekrem kararı: hedef tutmadan kilometre taşı kapatılsın mı).
