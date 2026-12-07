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

## D — "İnsan doğrusu" (K-082 §4; 07.12.2026)

### D.1 Açık veri kümeleri (§4.1 a)

Erişim denemesi 07.12.2026: `zenodo.org` bu ortamın ağ izin listesinde yok (vekil sunucu yanıtı 403 "no rule or network
setting allows this host"). Ağ ayarına dokunulmadı, dolanma yolu aranmadı; izin Ekrem'den istendi. Paket depoları açık:
PyPI'deki `mirdata` 1.0.0 yükleyicisinden yalnız üstveri (lisans, içerik, indirme adresi, MD5) okundu; mirdata indirmeyi de
zenodo'dan yapar, bu yüzden hiçbir küme indirilemedi. `testdata-ozel/insan-dogrusu/` altında açık küme dosyası YOK.
"Doğrulanamadı" yazan hücreler birincil kaynaktan (zenodo sayfası) okunamadı; zenodo açılınca denetlenecek.

| Küme | Lisans | İçerik (parti, şarkıcı düzeyi, eşlik) | Etiket türü / kalitesi | Boyut | İndirme adresi | Durum |
|---|---|---|---|---|---|---|
| Dagstuhl ChoirSet (DCS) v1.2.3 | CC BY 4.0 (mirdata `LICENSE_INFO`) | Amatör vokal topluluk (SATB), iki koro eseri (adları doğrulanamadı), tam koro ve dörtlü; her şarkıcı için gırtlak (LRX), el (DYN), kafa (HSM) mikrofonu + stereo oda; bir kısmında piyano eşliği (SPL/SPR) | f0 eğrileri (CREPE ve pYIN, LRX'ten; elle düzeltilmiş alt küme), nota hizası (MusicXML/MIDI ile vuruş hizası), vuruş etiketleri; f0 kalitesi yüksek (gırtlak mikrofonu, sızıntı az) | 55 dk 30 sn çok izli; zip boyutu doğrulanamadı | `https://zenodo.org/record/4618287/files/DagstuhlChoirSet_V1.2.3.zip` (MD5 82b95faa634d0c9fc05c81e0868f0217) | **İndirilemedi:** zenodo.org ağ izni yok |
| Choral Singing Dataset (CSD, UPF/MTG, Cuesta vd. 2018) | doğrulanamadı (zenodo sayfasından okunacak; ticari olmayan şartlı çıkarsa iç ölçümde kullanılır, dağıtılmaz) | 3 eser (Locus Iste, El Rossinyol, Nino Dios), SATB, her partiden 4 şarkıcı (ayrı ayrı kayıt, amatör/yarı profesyonel koro), eşliksiz | f0 (pYIN + elle düzeltme), nota (MIDI), şarkıcı başına | doğrulanamadı | zenodo (kayıt numarası doğrulanamadı; mirdata 1.0.0'da yükleyicisi yok) | **İndirilemedi:** zenodo.org ağ izni yok |
| ESMUC Choir Dataset (EsmucChoirDataset, UPF/ESMUC) | doğrulanamadı | 3 eser, SATB koro, tek tek kayıtlar (konservatuvar öğrencileri), eşliksiz | f0 (CREPE + elle düzeltme), nota | doğrulanamadı | zenodo (kayıt numarası doğrulanamadı) | **İndirilemedi:** zenodo.org ağ izni yok |
| Cantoría Dataset (UPF, 2022) | doğrulanamadı | Koro dörtlüsü, çok mikrofonlu | f0, nota | doğrulanamadı | zenodo | **İndirilemedi:** zenodo.org ağ izni yok |
| vocadito (Spotify, 2021) | CC BY 4.0 (mirdata `LICENSE_INFO`) | 40 kısa tek ses şarkı parçası, 7 dil, eğitim düzeyi değişen şarkıcılar, çeşitli mikrofonlar, eşliksiz (koro değil, solo) | kare f0 (eğitimli müzisyen), iki ayrı nota etiketi (iki etiketçi), söz | doğrulanamadı | `https://zenodo.org/record/5578807/files/vocadito.zip` (MD5 dea40fd18f14d899643c4ba221b33a46) | **İndirilemedi:** zenodo.org ağ izni yok. Koro değil ama profesyonel olmayan ses: zenodo açılırsa 2. öncelik |
| TONAS, Jingju a cappella (mirdata) | TONAS doğrulanamadı; Jingju CC BY-NC 4.0 | Flamenko / Pekin operası tek ses | f0, nota | — | zenodo | Elendi: koro dışı üslup (süslemeler bilerek "hata"), ayrıca zenodo |

Öncelik (zenodo açılınca): DCS (amatör koro, CC BY 4.0, gırtlak f0) → CSD → ESMUC → vocadito. Boyut indirmeden önce zenodo
API'sinden (`files[].size`) denetlenecek; 2 GB üstü indirilmez, raporlanır.

### D.2 Gerçek kayıtlar (§4.1 b, c) ve etiketleme yöntemi

Kullanılan: hakem etiketli 4 kayıt (`ses/`): Bisiklet Bas, Kızılcık Alto, Kızılcık Soprano, Kızılcıklar Bas (dördü de tek
parti, eşliksiz). "Doğru söylenmiş nota" = hakem dosyasında (`hakem/<kayıt>.json`) `sinif = UYUYOR`; hakem güncellemesindeki
notalar (`hakem/guncelleme-*.json`) ve `KAYIT_SAPMASI` (gerçek sapma) etiket dışı. Notanın kayıttaki yeri/süresi ürünün
hizalamasından (`cikti/x5-gercek-notalar.json`, hakem dosyasıyla sıra sıra aynı, t farkı < 1 ms denetlenir), yazılı yeri
`cikti/skor/<eser>.json`'dan. Perde SwiftF0 ile hedeften bağımsız. Betik: `scripts/insan_parametreleri.py`; önbellek
`insan-dogrusu/onbellek/` (C sınıfı, silinebilir). Tenor için etiketli kayıt yok (Kızılcık Tenor `ses-ek/`'te, hakemsiz);
eşlikli kayıtlarda hakem yok. Ekrem'in "doğru söyledim" kayıtları ve hocanın referans kayıtları gelmedi.

### D.3 İnsanlaştırılmış sentetik külliyat (§4.3, §4.4)

`insan-dogrusu-v1/` — betik `scripts/insan_korist.py` (B sınıfı, yeniden üretilir; tohum ve bölme kuralı betikte).
Ayrıntı ve sayılar aşağıda (D.4) ve `insan-dogrusu-v1/manifest.json`.

### D.4 `insan-dogrusu-v1/` (07.12.2026; 323 MB)

`python3 scripts/insan_korist.py --kayit 200 --is 2` (ağır iş kilidi altında, 3 dk 16 sn). 200 kayıt / 100 eser (50 music21 Bach
korali + 50 prosedürel; eser başına iki ayrı parti). Her kayıt: `ses/temiz.<kap>` (doğru eş), `ses/hatali.<kap>` (hata eşi),
`ses/etiket.json` (kulliyat_ses biçimi + ekler: algisal_cent, giris, vibrato, son_dusus_c, gecis_sn, unsuz_sn, hizli,
legato, melizma, baglanti; `fazla_notalar` ayrı liste), `nota.json`, `bilgi.json`. Bölme eser bazında sha1
(`bolme.json`; repoda `docs/olcumler/insan-dogrusu-v1-bolme.json`): eğitim 110 kayıt / 55 eser, dışarıda tutulan 54 / 27,
test 36 / 18. Parti: Soprano 63, Alto 61, Tenor 38, Bas 38 (prosedürel SSA/TTBB dizilişleri dengeyi bozar). Tempo
60,7–175,9 (86 kayıt ≥ 140). Ortam: telefon 86, oda 69, kuru 45; kap: wav 103, m4a 51, opus 46; eşlikli 42. 7613 nota
(hızlı < 150 ms: 164, legato giriş: 4516, melizma: 237). Hata birimi: yarım 233, tam 233, oktav 234, yanlış nota 233,
pes/tiz 246, eksik 236, fazla 190. Belirlenimci: aynı komutla yeniden üretilen kayıtlar bayt bayt aynı (denetlendi).
Parametre dosyası değişirse (`manifest.json` → `parametre_sha1`) külliyat da değişir.
