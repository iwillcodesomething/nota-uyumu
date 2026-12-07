# Veri envanteri (`testdata-ozel/`, git dışı; ANA-TALIMAT-v5 §6)

Son güncelleme: 05.12.2026 (K-071 sentetik form eseri; önce: veri_kur.sh eklendi). Toplam ≈ 7,8 GB; disk %68 dolu (izlenir; %85'te önbellek temizliği, gerçek kayıtlara
dokunulmaz). Kap kaybolursa Ekrem'den yalnız **A** listesi istenir; **B** `scripts/veri_kur.sh` ile yeniden üretilir
(`--kucuk` ile boş dizinde doğrulandı, aşağıda); **C** ölçümle yeniden oluşur.

## A — Yalnız Ekrem'den gelir (yeniden üretilemez; telif/kişisel, asla commit/GitHub yok)

| Yol | İçerik |
|---|---|
| `ses/` (79 MB) | 10 gerçek kayıt: Bisiklet Alto/Bass_yeni/Mezzo/Soprano (.wav), J'entends Alto_Bas / soprano-tenor (.m4a), jentends_le_moulin.mp3, Kızılcık Alto/Soprano (.m4a), Kızılcıklar Bass (.mp3); `manifest.json` |
| `ses-ek/` (18 MB) | Kızılcık Tenor (.m4a), Bisiklet İlk Demo (.wav), Bisiklet2.mscz |
| `Bisiklet_SSATB.pdf`, `jentends_le_moulin.pdf`, `k_z_lc_klar_oldu_mu_1.pdf` | Eserlerin notaları (OMR girdisi) |

## A' — Elle hazırlanan doğruluk verisi (Ekrem kayıtlarından türetilmiş; betikle kısmen yeniden kurulur)

| Yol | İçerik | Yeniden kurulum |
|---|---|---|
| `dogru/` (60 KB) | Gözle doğrulanmış doğru notalar; `tempo-etiket/` | Bisiklet ve J'entends: `scripts/pdf_vektor_dogru.py`; Kızılcıklar gözle (elle); tempo-etiket: `scripts/tempo_etiket_capa.py`; `form/` (3 JSON, 05.12.2026, K-070): üç PDF'ten yeniden üretildi — Bisiklet ve J'entends vektör PDF'te PyMuPDF glif/çizim/metin taraması (tekrar, volta, segno, coda, D.C./D.S./Fine yok; doğrusal) + sayfa PNG'leri gözle; Kızılcıklar (taranmış) sayfa ve ölçü kırpımlarıyla gözle iki tur (tekrar 1–4, 6–13, 14–18; dolap 4/5, 18/19; segno 6, Coda'ya git 16, Coda 20, D.S. 19 — D.S. yalnız segno glifiyle gösterilmiş); alt ajan, ana oturum denetimi. 4. dosya `form/sentetik_form_coda.json` gerçek eser değil: B listesindeki betik yazar (K-071) |
| `hakem/` (152 KB) | Tempo sıçrama hakemi (`tempo-sicrama.json`; Kızılcık Bas 17→18 müzikal, K-055), puan hakemi güncellemeleri | elle (ajan + Ekrem kararları); yedeklenmeli |

## B — Betikle yeniden üretilebilir (sentetik / açık kaynak)

| Yol | Betik | Not |
|---|---|---|
| `kulliyat/` (5,4 GB; dev/test/duman, `kaynak/music21`) | `scripts/kulliyat_uret.py` | music21 Bach koralleri sabit commit'ten seyrek klon (yalnız hazırlıkta ağ; uygulama ağ kullanmaz) |
| `e2/` (1,4 GB) | E2 parti tanıma külliyatı (E2PartiTest girdileri; `scripts/kulliyat_testleri.py` / E2 betikleri) | dev/test ayrık |
| `x3c/` (330 MB) | `scripts/x3c_kulliyat.py` | |
| `x5/` (204 MB; dev 40 / test 30) | `scripts/x5_kulliyat.py` | parça kimliği özetiyle ayrık |
| `kontrol/` (v5 F1; duman ≈ 5 örnek ≈ 5 MB, tam külliyat ≈ 250 örnek ≈ 1–2 GB; `eserler/`, `dev/`, `test/`, `duman/`, `sonuc/`) | `scripts/kontrol_kulliyat.py` (`--kume hepsi --dev 150 --test 100`; yerel music21 Bach'ı `kulliyat/kaynak` ister) | eser kimliği özetiyle dev/test ayrık; ölçüm: `KontrolKulliyatTest` (`KONTROL_KULLIYAT=1`) → `kontrol/sonuc/<küme>/kontrol.json` |
| `kontrol-refustu/` (K-076; duman 10 örnek ≈ 16 MB, dev 200 / test 120; `eserler/`, `dev/`, `test/`, `duman/`, `sonuc/`) | `scripts/kontrol_refustu_kulliyat.py` (`--kume hepsi --dev 200 --test 120`; `kontrol_kulliyat` havuzu, ffmpeg yerel aac/libopus; düzey aralığı `--duzey-min/--duzey-max`, GEÇİCİ −6…+12 dB) | eser SHA-1 ile dev/test ayrık (`kontrol/` ile aynı kural); ölçüm: `KontrolRefustuTest` (`KONTROL_REFUSTU=1`) → `kontrol-refustu/sonuc/<küme>/refustu.{json,md}` |
| `x2kapi/` (72 KB), kulliyat içi X2 parçaları | `scripts/x2_kulliyat.py` | kapı ağırlıkları ayrıca repoda |
| `x4_nb_model_*.json` | X4 (A) nota başı eğitimi (çift 47) | ağırlıklar repoda (`NotaBasiAgirlik.kt`) |
| `cikti/sayfalar/sentetik_form_coda/sayfa-01.png` (46 KB) + `dogru/form/sentetik_form_coda.json` | `scripts/form_sentetik_uret.py` (`veri_kur.sh` adımı `form`) | **Telifsiz, betikle üretilir** (K-071): kendi 16 ölçülük tek sesli bestemiz (tohum 71), Verovio; tekrar 4, segno 5, To Coda 8, D.S. 12, Coda 13; yalnız "To Coda" ⊕ simgesi mürekkep lekesiyle bilerek okunamaz (FormDuzeltmeTest `toplamEksik ≥ 1`). Gerçek eserlerin yanında aynı düzende durur (testler yalnız `testdata-ozel`'den okur). Deterministik (sha256 b15c87c3…) |
| `modeller/` (54 MB) | wespeaker ONNX (Y-21 araştırması; ürün kullanmıyor) | açık kaynak indirme |

### `scripts/veri_kur.sh` (B listesi tek komut; doğrulandı 04.12.2026)

`scripts/veri_kur.sh [HEDEF] [--kucuk] [--sadece a,kulliyat,x2,e2,x3c,x5] [--bach-dizin D]`. Adımlar idempotent (tam modda hedef
sayıları, `--kucuk`'te `.veri_kur/*.tamam`); A listesi eksikse sonda "Ekrem'den yeniden yükle" listesi ve çıkış kodu 3.
Kapsam dışı: `x2kapi/`, `x4_nb_model_*.json` (eğitim çıktıları; ağırlıklar repoda), `modeller/` (elle indirme), `dogru/`, `hakem/` (A').
Doğrulama: boş scratchpad dizininde `--kucuk` (kulliyat 6 prosedürel + 3 Bach, x2 2 parça, e2 2+1, x3c 1, x5 2; 3 dk 6 sn, 165 MB):
mevcut `testdata-ozel` ile ortak 160 dosyanın 152'si sha256 bit-aynı (bütün .wav, nota.json, parca.musicxml, etiket); 8 fark
beklenen: `bilgi.json` (gravür/ses alt kümesi seçimi `--pro/--ses/--gravur` sayısına bağlı) ve 2 `x2.json` (mevcut dosyalar
eski SURUM 1 kalıntısı, betik SURUM 2; K-045). Tam üretim (5 GB, 1–2 sa) koşulmadı. Duman dosya sayıları tam kümenin ön ekidir
(x5, e2, x3c: ilk N parça aynı tohumdan).

## C — Ölçüm çıktısı / önbellek (silinebilir, yeniden oluşur)

`onbellek/` (99 MB; `OLCUM_ONBELLEK=1` ile `swiftf0`, `basicpitch`, `cekirdek` aşamaları da buraya yazılır, sınır `OLCUM_ONBELLEK_GB`, varsayılan 8), `x4_nb_onbellek/` (34 MB), `cikti*/` (≈ 100 MB), `kuyruk/` (kuyruk durumu ve günlükleri; silinmez,
kuyruk geçmişi PROGRESS'e de yazılır).

## Kap kaybolursa Ekrem'e

"Şunları yeniden yükleyin: `ses/` altındaki 10 kayıt, `ses-ek/` altındaki 3 dosya, 3 PDF. Kızılcıklar doğru notalarını
(dogru/) yeniden gözle doğrulamam gerekecek." Geri kalanı betikle.
