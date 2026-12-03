# Gerçek eserlerle test sonuçları

Bu dosya `scripts/gercek_olcum.py` tarafından yazılır. Eserler telifli olduğu için repoda yalnızca **sayılar ve dosya adları** bulunur; PDF'ler, doğru notalar ve okunan çıktılar `testdata-ozel/` altında, git dışındadır.

**Ölçütler:** *Koro doğruluğu*: doğru notası hazırlanmış ölçülerde, her koro partisinin perde dizisi benzerliği (2·LCS/(|a|+|b|)), elle düzeltmeden önce. *Fazla ses partisi*: doğru notada karşılığı olmayan okunan ses partisi (piyano ya da bölünmüş porte); hedef 0. *Parti eşleme*: doğru partinin ölçülerinden kaçında okunan karşılığı en çok o partinin notalarına benziyor; hiçbir partiyle tam tutmayan ölçüde (perde okuma hatası) okunan notaların en yakın olduğu parti esas alınır; hedef %100.

## Son ölçüm: UYUM #75: doğru nota kapsamı Brahms 1-32, Viva La Vida 12-43 (2026-12-01 12:06)

| Eser | Tür | Sayfa | Doğru nota | Koro doğruluğu | Partiler | Fazla ses partisi | Eşlik partisi | Parti eşleme | Sayfa başı süre |
|---|---|---|---|---|---|---|---|---|---|
| Viva-La-Vida | piyanolu | 11 | 12-43 | %99.1 | SA 99, Bar 99 | 0 | 2 | %100.0 | 38.5 sn |
| Brahms_Werke_Band_20_Breitkopf_JB_104_Op_52_filter | piyanolu | 2 | 1-32 | %98.7 | S 98, A 100, T 100, B 97 | 0 | 4 | %100.0 | 50.4 sn |
## Son ölçüm: J'entends: ölçü uzunluğu tek portenin hatasına uymaz (2026-12-01 13:33)

| Eser | Tür | Sayfa | Doğru nota | Koro doğruluğu | Partiler | Fazla ses partisi | Eşlik partisi | Parti eşleme | Sayfa başı süre |
|---|---|---|---|---|---|---|---|---|---|
| jentends_le_moulin | piyanolu | 12 | 1-20,86-97 | %100.0 | S 100, A 100, D 100 | 0 | 2 | %100.0 | 8.3 sn |
| 10.s_n_f_c_ok_sesli_koro_10 | koro | 1 | tümü | %100.0 | S 100, A 100, T 100, B 100 | 0 | 0 | %100.0 | 9.2 sn |
| Viva-La-Vida | piyanolu | 11 | 12-43 | %99.1 | SA 99, Bar 99 | 0 | 2 | %100.0 | 16.2 sn |
| Bisiklet_SSATB | koro | 12 | 1-32 | %98.9 | S 100, MS 96, A 98, T 100, B 100 | 0 | 0 | %100.0 | 5.6 sn |
| Derik_Sac__n_O_rmezler_Acapella | koro | 6 | yok | — | 4 ses partisi okundu | — | 2 | — | 9.7 sn |
| Hat_rla_Ey_Peri_-_O_zcan_So_nmez_1 | koro | 4 | yok | — | 4 ses partisi okundu | — | 0 | — | 4.8 sn |
| k_z_lc_klar_oldu_mu_1 | koro | 3 | 1-26 | %100.0 | S 100, A 100, T 100, B 100 | 0 | 0 | %100.0 | 10.5 sn |
| Brahms_Werke_Band_20_Breitkopf_JB_104_Op_52_filter | piyanolu | 2 | 1-32 | %98.7 | S 98, A 100, T 100, B 97 | 0 | 4 | %100.0 | 12.3 sn |
| Jennifer-Lucy-Cook-Time | piyanolu | 20 | yok | — | 4 ses partisi okundu | — | 2 | — | 7.8 sn |
| Ad_Astra_2_1 | piyanolu | 16 | yok | — | 4 ses partisi okundu | — | 2 | — | 11.6 sn |

## Geçmiş (önce / sonra)

| Tarih | Ölçüm | Eser | Koro doğruluğu | Fazla ses partisi | Parti eşleme |
|---|---|---|---|---|---|
| 2026-11-30 17:35 | başlangıç (v2.2.38) | jentends_le_moulin | %70.4 | 1 | %58.5 |
| 2026-11-30 17:35 | başlangıç (v2.2.38) | 10.s_n_f_c_ok_sesli_koro_10 | %100.0 | 0 | %100.0 |
| 2026-11-30 17:50 | A1: porte rolü + DP eşleme | jentends_le_moulin | %100.0 | 0 | %100.0 |
| 2026-11-30 17:50 | A1: porte rolü + DP eşleme | 10.s_n_f_c_ok_sesli_koro_10 | %100.0 | 0 | %100.0 |
| 2026-11-30 17:56 | A2: ana partiler en sık düzenden, ek porteler | jentends_le_moulin | %80.9 | 1 | %73.6 |
| 2026-11-30 17:56 | A2: ana partiler en sık düzenden, ek porteler | 10.s_n_f_c_ok_sesli_koro_10 | %100.0 | 0 | %100.0 |
| 2026-11-30 17:56 | A2: ana partiler en sık düzenden, ek porteler | Viva-La-Vida | %98.0 | 0 | %100.0 |
| 2026-11-30 18:04 | A3: ek porte sürekliliği | jentends_le_moulin | %100.0 | 0 | %100.0 |
| 2026-11-30 18:04 | A3: ek porte sürekliliği | 10.s_n_f_c_ok_sesli_koro_10 | %100.0 | 0 | %100.0 |
| 2026-11-30 18:04 | A3: ek porte sürekliliği | Viva-La-Vida | %98.0 | 0 | %100.0 |
| 2026-11-30 18:05 | A3: ek porte sürekliliği | Brahms_Werke_Band_20_Breitkopf_JB_104_Op_52_filter | %97.7 | 0 | %97.3 |
| 2026-11-30 18:06 | A3: ek porte sürekliliği | Bisiklet_SSATB | %99.3 | 0 | %98.7 |
| 2026-12-01 06:24 | G3 başlangıç | jentends_le_moulin | %100.0 | 0 | %100.0 |
| 2026-12-01 06:24 | G3 başlangıç | 10.s_n_f_c_ok_sesli_koro_10 | %100.0 | 0 | %100.0 |
| 2026-12-01 06:24 | G3 başlangıç | Viva-La-Vida | %98.0 | 0 | %100.0 |
| 2026-12-01 06:24 | G3 başlangıç | Bisiklet_SSATB | %98.9 | 0 | %98.1 |
| 2026-12-01 06:24 | G3 başlangıç | k_z_lc_klar_oldu_mu_1 | %100.0 | 0 | %100.0 |
| 2026-12-01 06:24 | G3 başlangıç | Brahms_Werke_Band_20_Breitkopf_JB_104_Op_52_filter | %97.7 | 0 | %97.3 |
| 2026-12-01 11:24 | UYUM #184: parti eşleme perde hatasını parti karışmasından ayırır | Bisiklet_SSATB | %98.9 | 0 | %100.0 |
| 2026-12-01 11:24 | UYUM #184: parti eşleme perde hatasını parti karışmasından ayırır | Brahms_Werke_Band_20_Breitkopf_JB_104_Op_52_filter | %97.7 | 0 | %100.0 |
| 2026-12-01 12:06 | UYUM #75: doğru nota kapsamı Brahms 1-32, Viva La Vida 12-43 | Viva-La-Vida | %99.1 | 0 | %100.0 |
| 2026-12-01 12:06 | UYUM #75: doğru nota kapsamı Brahms 1-32, Viva La Vida 12-43 | Brahms_Werke_Band_20_Breitkopf_JB_104_Op_52_filter | %98.7 | 0 | %100.0 |
| 2026-12-01 13:33 | J'entends: ölçü uzunluğu tek portenin hatasına uymaz | jentends_le_moulin | %100.0 | 0 | %100.0 |
| 2026-12-01 13:33 | J'entends: ölçü uzunluğu tek portenin hatasına uymaz | 10.s_n_f_c_ok_sesli_koro_10 | %100.0 | 0 | %100.0 |
| 2026-12-01 13:33 | J'entends: ölçü uzunluğu tek portenin hatasına uymaz | Viva-La-Vida | %99.1 | 0 | %100.0 |
| 2026-12-01 13:33 | J'entends: ölçü uzunluğu tek portenin hatasına uymaz | Bisiklet_SSATB | %98.9 | 0 | %100.0 |
| 2026-12-01 13:33 | J'entends: ölçü uzunluğu tek portenin hatasına uymaz | k_z_lc_klar_oldu_mu_1 | %100.0 | 0 | %100.0 |
| 2026-12-01 13:33 | J'entends: ölçü uzunluğu tek portenin hatasına uymaz | Brahms_Werke_Band_20_Breitkopf_JB_104_Op_52_filter | %98.7 | 0 | %100.0 |

## Ses envanteri

Kayıtlar `testdata-ozel/ses/` altında, git dışında. Eşleştirme dosya adına değil içeriğe göre: her kayıt bütün eserlerle (bütün partiler, yalnız sesler, tek parti ve parti çiftleri) eşlenir, en düşük maliyetli eser seçilir. *Maliyet*: 0 tam uyum; parantezde ikinci en iyi eser. *Notada olmayan ses*: kayıtta duyulup o anda notadaki hiçbir partinin açıklamadığı seslerin payı; %12 ve üstü başka bir düzenleme olabileceğini gösterir. *Ölçü yolu*: kaydın notada izlediği ölçüler (tekrarlar dâhil).

| Kayıt | Süre | Örnekleme | Eser | Maliyet (ikinci) | Tür | Partiler | Ton farkı | Ölçü yolu | Tempo (♩/dk) | Tempo değişimleri | Notada olmayan ses |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Bisiklet_Alto_C_al_s_ma.wav | 138 sn | 32000 Hz, 2 kanal | Bisiklet_SSATB | 0.118 (0.350) | tutti, bir parti öne çıkarılmış | Alto · 3. porte | aynı | 7–77 | 132 | 30–30 fermata/duraklama ×0.57; 34–41 yavaşlama ×0.83; 54–55 hızlanma ×1.35; 65–65 fermata/duraklama ×0.58; +1 | %1 |
| Bisiklet_Bass_yeni.wav | 161 sn | 32000 Hz, 2 kanal | Bisiklet_SSATB | 0.047 (0.200) | tek parti | Bas · 5. porte | aynı | 1–75 | 116 | 1–6 yavaşlama ×0.54; 8–9 hızlanma ×1.55; 15–19 hızlanma ×1.47; 27–30 hızlanma ×1.25; +7 | %2 |
| Bisiklet_Mezzo_C_al_s_ma.wav | 138 sn | 32000 Hz, 2 kanal | Bisiklet_SSATB | 0.143 (0.304) | tutti, bir parti öne çıkarılmış | Mezzosoprano · 2. porte | aynı | 7–77 | 131 | 7–7 fermata/duraklama ×0.52; 30–30 fermata/duraklama ×0.56; 31–32 hızlanma ×1.24; 34–40 yavaşlama ×0.83; +4 | %1 |
| Bisiklet_Soprano_C_al_s_ma.wav | 138 sn | 32000 Hz, 2 kanal | Bisiklet_SSATB | 0.136 (0.299) | tutti, bir parti öne çıkarılmış | Soprano · 1. porte | aynı | 7–77 | 130 | 11–13 hızlanma ×1.19; 22–22 fermata/duraklama ×0.56; 22–27 hızlanma ×1.26; 34–40 yavaşlama ×0.84 | %0 |
| J_etends_le_moulin_-_Alto_Bas.m4a | 130 sn | 48000 Hz, 1 kanal | jentends_le_moulin | 0.212 (0.406) | birkaç parti | 2. porte, 3. porte | aynı | 1–6, 10–29, 57–83, 57–97 | 97 | 2–4 yavaşlama ×0.75; 11–12 yavaşlama ×0.72; 66–68 hızlanma ×1.45; 67–68 hızlanma ×1.83; +3 | %14 |
| Jentends_le_moulin_soprano-tenor.m4a | 130 sn | 48000 Hz, 1 kanal | jentends_le_moulin | 0.247 (0.414) | tek parti | 2. porte | aynı | 9–17, 10–44, 72–90, 63–95, 32–34 | 103 | 29–40 hızlanma ×1.51; 72–74 hızlanma ×1.30; 73–74 hızlanma ×1.41; 84–90 hızlanma ×1.45; +3 | %17 |
| K_z_lc_k_-_Alto.m4a | 134 sn | 48000 Hz, 1 kanal | k_z_lc_klar_oldu_mu_1 | 0.217 (0.338) | tek parti | Alto · 2. porte | aynı | 1–13, 6–18, 14–18, 6–13, 6–18, 14–16, 20–23, 1 | 137 | 1–5 yavaşlama ×0.65; 21–1 yavaşlama ×0.63 | %7 |
| K_z_lc_k_-_Soprano.m4a | 133 sn | 48000 Hz, 1 kanal | k_z_lc_klar_oldu_mu_1 | 0.209 (0.365) | tek parti | Soprano · 1. porte | aynı | 1–4, 3–13, 6–18, 14–18, 6–13, 6–18, 14–17, 21–25, 18 | 141 | 5–6 yavaşlama ×0.77; 21–23 yavaşlama ×0.61 | %3 |
| K_z_lc_klar_Bass_F_rat.mp3 | 125 sn | 48000 Hz, 2 kanal | k_z_lc_klar_oldu_mu_1 | 0.311 (0.453) | tek parti | Bas · 4. porte | aynı | 1–4, 1–3, 5–13, 6–17, 13–17, 6–13, 6–23, 4–5 | 146 | 6–6 fermata/duraklama ×0.55; 18–4 yavaşlama ×0.70 | %5 |
| jentends_le_moulin.mp3 | 132 sn | 44100 Hz, 2 kanal | jentends_le_moulin | 0.159 (0.342) | parti + piyano | 2. porte, 3. porte, Piyano · sağ el, Piyano · sol el | aynı | 1–95 | 94 | 6–12 hızlanma ×1.59; 31–40 hızlanma ×1.62; 45–50 hızlanma ×1.56; 67–68 hızlanma ×1.75; +2 | %20 |

## Kayıtla ölçümler (Ek görev 3 §2)

**a) Eserin tamamında kayıtla uyum.** Partinin bulunduğu kayıtlarda duyulmayan (düzeltme ekranında kırmızı) nota oranı; doğru notası olmayan ölçüler dâhil, kaydın kapsadığı bütün notalar. Partinin yalnız başka partilerin çalışma kaydında arkada duyulduğu durumlarda (ör. Bisiklet tenor) oran yüksek çıkar; bu OMR hatası değildir. Kızılcıklar'da kırmızı notaların hepsi sayfada tek tek incelendi: nota sayfayla aynı, kayıtta farklı söylenmiş ya da zayıf duyuluyor (OMR hatası yok). Bisiklet 17–32'de kırmızı işaretlenen iki nota gerçek OMR hatasıydı (31. ölçü MS ve A: bağla uzayan natürel nota diyezli okundu).

| Eser | Kayıt sayısı | Parti: duyulmayan oran (kapsanan nota) |
|---|---|---|
| Bisiklet_SSATB | 4 | Soprano, 1. porte %3.2 (125), Mezzosoprano, 2. porte %2.6 (114), Alto, 3. porte %3.3 (122), Tenor, 4. porte %23.7 (207), Bas, 5. porte %0.8 (128) |
| jentends_le_moulin | 3 | Solo, 1. porte %50.0 (22), 2. porte %7.8 (296), 3. porte %6.5 (322) |
| k_z_lc_klar_oldu_mu_1 | 3 | Soprano, 1. porte %21.3 (150), Alto, 2. porte %12.8 (94), Bas, 4. porte %18.1 (155) |

**b) Elle düzeltme yükü.** "Eser Hazırla" akışı başsız: PDF → OMR → kayıtla eşleme → öneriler. Doğru notanın kapsadığı ölçülerde okunan her nota doğru notayla karşılaştırılır. *Tek dokunuş*: uygulamanın önerisi doğru perde; *otomatik*: kayıt bütün partiyi oktav kaydırarak düzeltti; *elle*: öneri yok/yanlış, eksik ya da fazla nota. Hedef: elle ≤ %1.

| Eser | Doğru nota ölçüleri | Nota | Doğru okunan | Tek dokunuş | Otomatik | Elle | Elle oranı |
|---|---|---|---|---|---|---|---|
| Bisiklet_SSATB | 1-32 | 316 | 313 | 0 | 0 | 3 | %0.95 |
| jentends_le_moulin | 1-20,86-97 | 202 | 202 | 0 | 0 | 0 | %0.00 |
| k_z_lc_klar_oldu_mu_1 | 1-26 | 517 | 517 | 0 | 0 | 0 | %0.00 |

## Tempo haritası gerçek kayıtta (Ek görev 3 §3, DoD 4)

Doğru cevap iki bağımsız yöntemle bulundu ve yalnız ikisinin uyuştuğu anlar sayıldı: spektral akı tepesi ve perde izinde sessizlikten sonra başlayan ses (50 ms içinde). Bağlı (legato) perde geçişleri, kayarak girişler ve vibrato başlangıcı belirsiz kıldığı için doğru cevaba alınmadı. Bölümler tempo haritasından seçildi: düz tempolu 8 ölçü, yavaşlama/hızlanma bölümü, fermata/duraklama ve sonrası; *tüm*: kaydın tamamı. Hata: her doğru başlangıca en yakın nota başlangıcı (en çok 500 ms). Bölüm görüntüleri (spektrogram + işaretler) `testdata-ozel/cikti/tempo/` altında gözle incelendi. Hedef: medyan ≤ 60 ms, %95 ≤ 150 ms.

| Bölüm | Grup | Başlangıç | Medyan | %95 | 50 ms içinde |
|---|---|---|---|---|---|
| degisim | hepsi | 17 | 60 ms | 500 ms | %47 |
| degisim | tek/birkaç parti | 12 | 251 ms | 500 ms | %25 |
| degisim | tek/birkaç parti, aynı düzenleme | 10 | 106 ms | 500 ms | %30 |
| degisim | tutti/piyanolu | 5 | 2 ms | 4 ms | %100 |
| degisim | tutti/piyanolu, aynı düzenleme | 4 | 1 ms | 2 ms | %100 |
| duz | hepsi | 37 | 19 ms | 251 ms | %65 |
| duz | tek/birkaç parti | 21 | 13 ms | 251 ms | %76 |
| duz | tek/birkaç parti, aynı düzenleme | 13 | 12 ms | 71 ms | %69 |
| duz | tutti/piyanolu | 16 | 28 ms | 160 ms | %50 |
| duz | tutti/piyanolu, aynı düzenleme | 13 | 60 ms | 160 ms | %38 |
| fermata | hepsi | 4 | 17 ms | 43 ms | %75 |
| fermata | tek/birkaç parti | 2 | 17 ms | 17 ms | %50 |
| fermata | tek/birkaç parti, aynı düzenleme | 0 | — | — | — |
| fermata | tutti/piyanolu | 2 | 0 ms | 0 ms | %100 |
| fermata | tutti/piyanolu, aynı düzenleme | 2 | 0 ms | 0 ms | %100 |
| fermata sonrası | hepsi | 1 | 17 ms | 17 ms | %100 |
| tum | hepsi | 368 | 22 ms | 500 ms | %68 |
| tum | tek/birkaç parti | 262 | 29 ms | 500 ms | %63 |
| tum | tek/birkaç parti, aynı düzenleme | 123 | 35 ms | 500 ms | %58 |
| tum | tutti/piyanolu | 106 | 9 ms | 163 ms | %80 |
| tum | tutti/piyanolu, aynı düzenleme | 69 | 17 ms | 216 ms | %74 |

| Kayıt | Grup | Bölüm (ölçü) | Başlangıç | Medyan | %95 | 50 ms içinde |
|---|---|---|---|---|---|---|
| Bisiklet_Alto_C_al_s_ma.wav | tutti/piyanolu | duz (21–28) | 8 | 73 ms | 160 ms | %25 |
| Bisiklet_Alto_C_al_s_ma.wav | tutti/piyanolu | degisim (33–36) | 1 | 1 ms | 1 ms | %100 |
| Bisiklet_Alto_C_al_s_ma.wav | tutti/piyanolu | fermata (29–32) | 0 | — | — | — |
| Bisiklet_Alto_C_al_s_ma.wav | tutti/piyanolu | tum (7–77) | 24 | 28 ms | 216 ms | %58 |
| Bisiklet_Bass_yeni.wav | tek/birkaç parti | duz (66–73) | 1 | 3 ms | 3 ms | %100 |
| Bisiklet_Bass_yeni.wav | tek/birkaç parti | degisim (1–4) | 1 | 12 ms | 12 ms | %100 |
| Bisiklet_Bass_yeni.wav | tek/birkaç parti | tum (1–75) | 9 | 12 ms | 431 ms | %56 |
| Bisiklet_Mezzo_C_al_s_ma.wav | tutti/piyanolu | duz (57–64) | 3 | 3 ms | 3 ms | %67 |
| Bisiklet_Mezzo_C_al_s_ma.wav | tutti/piyanolu | degisim (30–33) | 3 | 2 ms | 2 ms | %100 |
| Bisiklet_Mezzo_C_al_s_ma.wav | tutti/piyanolu | fermata (29–32) | 0 | — | — | — |
| Bisiklet_Mezzo_C_al_s_ma.wav | tutti/piyanolu | tum (7–77) | 23 | 8 ms | 89 ms | %83 |
| Bisiklet_Soprano_C_al_s_ma.wav | tutti/piyanolu | duz (42–49) | 2 | 6 ms | 6 ms | %50 |
| Bisiklet_Soprano_C_al_s_ma.wav | tutti/piyanolu | degisim (10–13) | 0 | — | — | — |
| Bisiklet_Soprano_C_al_s_ma.wav | tutti/piyanolu | fermata (21–24) | 2 | 0 ms | 0 ms | %100 |
| Bisiklet_Soprano_C_al_s_ma.wav | tutti/piyanolu | tum (7–77) | 22 | 13 ms | 56 ms | %82 |
| J_etends_le_moulin_-_Alto_Bas.m4a (farklı düzenleme) | tek/birkaç parti | duz (81–61) | 6 | 6 ms | 27 ms | %83 |
| J_etends_le_moulin_-_Alto_Bas.m4a (farklı düzenleme) | tek/birkaç parti | degisim (1–4) | 2 | 500 ms | 500 ms | %0 |
| J_etends_le_moulin_-_Alto_Bas.m4a (farklı düzenleme) | tek/birkaç parti | fermata (94–97) | 1 | 500 ms | 500 ms | %0 |
| J_etends_le_moulin_-_Alto_Bas.m4a (farklı düzenleme) | tek/birkaç parti | tum (1–97) | 63 | 29 ms | 500 ms | %63 |
| Jentends_le_moulin_soprano-tenor.m4a (farklı düzenleme) | tek/birkaç parti | duz (75–82) | 2 | 19 ms | 19 ms | %100 |
| Jentends_le_moulin_soprano-tenor.m4a (farklı düzenleme) | tek/birkaç parti | degisim (28–31) | 0 | — | — | — |
| Jentends_le_moulin_soprano-tenor.m4a (farklı düzenleme) | tek/birkaç parti | fermata (94–33) | 1 | 17 ms | 17 ms | %100 |
| Jentends_le_moulin_soprano-tenor.m4a (farklı düzenleme) | tek/birkaç parti | tum (9–34) | 76 | 19 ms | 500 ms | %70 |
| K_z_lc_k_-_Alto.m4a | tek/birkaç parti | duz (13–15) | 3 | 12 ms | 12 ms | %67 |
| K_z_lc_k_-_Alto.m4a | tek/birkaç parti | degisim (1–4) | 4 | 500 ms | 500 ms | %0 |
| K_z_lc_k_-_Alto.m4a | tek/birkaç parti | tum (1–1) | 50 | 45 ms | 500 ms | %50 |
| K_z_lc_k_-_Soprano.m4a | tek/birkaç parti | duz (17–6) | 9 | 13 ms | 64 ms | %67 |
| K_z_lc_k_-_Soprano.m4a | tek/birkaç parti | degisim (4–7) | 5 | 60 ms | 106 ms | %40 |
| K_z_lc_k_-_Soprano.m4a | tek/birkaç parti | tum (1–18) | 58 | 27 ms | 244 ms | %64 |
| K_z_lc_klar_Bass_F_rat.mp3 | tek/birkaç parti | duz (7–6) | 0 | — | — | — |
| K_z_lc_klar_Bass_F_rat.mp3 | tek/birkaç parti | degisim (17–20) | 0 | — | — | — |
| K_z_lc_klar_Bass_F_rat.mp3 | tek/birkaç parti | fermata (17–8) | 0 | — | — | — |
| K_z_lc_klar_Bass_F_rat.mp3 | tek/birkaç parti | tum (1–5) | 6 | 35 ms | 139 ms | %67 |
| jentends_le_moulin.mp3 (farklı düzenleme) | tutti/piyanolu | duz (17–24) | 3 | 6 ms | 6 ms | %100 |
| jentends_le_moulin.mp3 (farklı düzenleme) | tutti/piyanolu | degisim (5–8) | 1 | 6 ms | 6 ms | %100 |
| jentends_le_moulin.mp3 (farklı düzenleme) | tutti/piyanolu | tum (1–95) | 37 | 7 ms | 72 ms | %92 |

## Puanlama gerçek kayıtlarla (Ek görev 3 §5)

Tek partili ve notada olmayan ses içermeyen kayıtlar, uygulamanın puanlama zinciriyle (perde izleyici → puanlayıcı) "korist söylüyormuş gibi" puanlandı. Hata enjeksiyonu: kaydın kendisinde notaların bölgesel olarak perde kaydırılması (süre korunarak). Hedef: doğru kayıt ≥ 95 puan; hatalı notaların ≥ %99'u yanlış sayılsın. ±50 cent tolerans (±35) sınırındadır; oktav, ürünün kuralı gereği affedilir (af kapalıyken ayrıca verildi). *Orijinal tempo*: kayıt perdesi korunarak yavaşlatılıp nota aynı oranla ölçeklendiğinde puan.

| Kayıt | Parti | Puan | Nota | Ceza alan notaların nedeni | %70 tempoda | %50 tempoda | Yakalanan: +100 / −100 / +300 | ±50 | Oktav (af kapalı) |
|---|---|---|---|---|---|---|---|---|---|
| Bisiklet_Bass_yeni.wav | Bas · 5. porte | 99.0 | 126 | diğer 1, vibrato 1 | 99.1 | 99.1 | 40/40 / 40/40 / 40/40 | 12/40, 11/40 | 0/40 (39/40) |
| K_z_lc_k_-_Alto.m4a | Alto · 2. porte | 65.8 | 300 | kısa/ünsüz 3, diğer 6, kayıt notadan farklı 27, akort kayması 3, portamento 10, vibrato 16 | 74.3 | 77.9 | 11/40 / 19/40 / 14/40 | 4/40, 7/40 | 0/40 (16/40) |
| K_z_lc_k_-_Soprano.m4a | Soprano · 1. porte | 57.8 | 392 | kısa/ünsüz 15, diğer 11, kayıt notadan farklı 40, akort kayması 3, portamento 8, vibrato 32 | 58.4 | 57.7 | 10/40 / 15/40 / 12/40 | 8/40, 4/40 | 1/40 (19/40) |
| K_z_lc_klar_Bass_F_rat.mp3 | Bas · 4. porte | 58.2 | 380 | kısa/ünsüz 16, diğer 3, kayıt notadan farklı 50, akort kayması 8, portamento 17, vibrato 18 | 67.8 | 68.2 | 16/40 / 14/40 / 10/40 | 8/40, 7/40 | 1/40 (18/40) |

**Kızılcık kayıtları puanlamanın değil hizalamanın sınırını gösteriyor.** Kayıtlar kıtaları dolaplar ve D.S. ile çok kez tekrarlıyor; kaydın notaya zaman eşlemesi yer yer kayıyor (ses envanterindeki ölçü yolu). Kanıt: zaten doğru sayılan notalar bir yarım ses kaydırıldığında bile yalnız %25–48'i yanlış sayılıyor; kaydırılan ses bölgesi puanlanan notayla örtüşmüyor. Sesler temiz (enerjinin %88–94'ü sesin bölgesinde, arka plan yok). Temiz hizalanan Bisiklet Bas kaydında iki hedef de tutuyor.

## Hoparlör deneyi gerçek kayıtlarla (Ek görev 3 §6)

Korist: gerçek parti kaydı (Kızılcık Alto ya da Soprano) ve hata eklenmiş kopyası (+100, −100, +300 cent). Hoparlörden çalan: öbür partilerin gerçek kayıtları, koristin zaman eksenine gerilmiş. Telefon, oda ve kalibrasyon sentetik deneydekiyle aynı. Karşılaştırma: aynı söyleyişin kulaklıkla kararı.

| Korist | Koşul | Haksız ceza | Yanlışı doğru sayma (hoparlör kaynaklı) | Kapsama | Puan farkı | Ürün puan veriyor |
|---|---|---|---|---|---|---|
| K_z_lc_k_-_Alto.m4a | sessiz oda, hoparlör kısık | %58 (31) | %3 (%4) | %41 | 7.0 | evet |
| K_z_lc_k_-_Alto.m4a | oda, hoparlör orta | %100 (27) | %0 (%0) | %39 | 22.1 | evet |
| K_z_lc_k_-_Alto.m4a | oda, hoparlör yüksek | %100 (27) | %0 (%0) | %39 | 22.2 | evet |
| K_z_lc_k_-_Alto.m4a | yankılı salon, orta | %100 (27) | %0 (%0) | %39 | 22.1 | evet |
| K_z_lc_k_-_Alto.m4a | yankılı salon, yüksek | %100 (27) | %0 (%0) | %39 | 22.2 | hayır (2.9) |
| K_z_lc_k_-_Alto.m4a | gürültülü oda | %100 (27) | %0 (%0) | %39 | 22.1 | hayır (2.9) |
| K_z_lc_k_-_Soprano.m4a | sessiz oda, hoparlör kısık | %45 (85) | %30 (%10) | %67 | 7.0 | evet |
| K_z_lc_k_-_Soprano.m4a | oda, hoparlör orta | %68 (78) | %18 (%0) | %62 | 24.8 | evet |
| K_z_lc_k_-_Soprano.m4a | oda, hoparlör yüksek | %92 (76) | %6 (%0) | %60 | 39.1 | evet |
| K_z_lc_k_-_Soprano.m4a | yankılı salon, orta | %73 (78) | %18 (%0) | %62 | 29.2 | evet |
| K_z_lc_k_-_Soprano.m4a | yankılı salon, yüksek | %93 (75) | %0 (%0) | %59 | 39.1 | hayır (2.9) |
| K_z_lc_k_-_Soprano.m4a | gürültülü oda | %78 (78) | %16 (%0) | %62 | 32.0 | hayır (2.9) |

**Bu deney geçerli bir ölçüm sayılmaz.** Kulaklıklı temel ölçümde bile korist 38–39 puan alıyor, doğru söylenen notaların yalnız %55–57'si doğru sayılıyor: Kızılcık'taki hizalama sorunu hem koristin hem hoparlörden çalan gerilmiş kayıtların zamanını bozuyor; hedefi bilen değerlendirici yanlış anda yanlış perdeleri dışlıyor. Gerçek kayıtla hoparlör ölçümü, iyi hizalanan ayrı parti kayıtlarıyla (ör. Bisiklet'in her partisinin tek başına kaydı) yinelenmeli. Ürünün hoparlör kararları sentetik deneye dayanıyor (`docs/HOPARLOR.md`).

## Bisiklet koro doğruluğu ve kapsam (UYUM #88)

Bisiklet'in koro doğruluğu 30.11'de 0.993, 01.12'de 0.989 görünüyor. Bu bir gerileme değil, ölçülen kapsamın değişmesi: doğru nota 1–16. ölçülerden 1–32. ölçülere genişletildi ("G3 başlangıç"). Okunan notalarda hatalı kalan iki ölçü:
- Mezzosoprano 7. ölçü (Mi4 yerine Fa♯4): iki kapsamda da var; parti değeri 0.966 → 0.964.
- Alto 31. ölçü (Do4 yerine Do♯4): yalnız yeni kapsamda; Alto 1.0 → 0.981.
Brahms (1–20 → 1–32) ve Viva La Vida (12–22 → 12–43) genişletildiğinde koro doğruluğu yükseldi: Brahms 0.977 → 0.987, Viva La Vida 0.98 → 0.991 (gercek-test-gecmisi.json, "UYUM #75").

## Karar #3: akort kayması affı ±60 → ±35 cent, önce/sonra (UYUM #213)

Aynı kayıtlar, aynı hakem, yalnız akort penceresi farklı (kulaklık modu; `AKORT_KABUL=60` ve `35`).

| Ölçüt | ±60 (önce) | ±35 (sonra, Karar #3) |
|---|---|---|
| Doğru kayıt puanı (doğrulanmış notalar): Bisiklet Bas | 99,5 | 99,5 |
| Kızılcıklar Alto | 89,9 | 89,8 |
| Kızılcıklar Soprano | 60,1 | 59,9 |
| Kızılcıklar Bas | 68,0 | 66,7 |
| Hata (≥ 80 cent) kırmızı yakalanan | 1097/1117 (%98,2) | 1097/1116 (%98,3) |
| Oktav kırmızı yakalanan | 158/160 (%98,8) | 159/160 (%99,4) |
| Sınır (35–80 cent) sarı ya da kırmızı | 500/547 (%91,4) | 484/523 (%92,5) |

Yorum: dar pencere sınırdaki sapmaları daha iyi gösteriyor ve oktav yakalamayı artırıyor. Doğru kayıtlarda puan en çok 1,3 puan (Kızılcıklar Bas) düştü. GOREV-3'ün "doğru kayıtta düşüş ≤ 1" hedefini yalnız bu kayıt 0,3 puan aşıyor. Bu kaydın düşük puanı zaten ölçerin arka plandaki seslere kaymasından geliyor (K-020). Karar #3 Ekrem tarafından onaylandığı için ±35 kalıyor. Hoparlör modunda önce/sonra ölçümü gerçek kayıtla hoparlör deneyi yeniden kurulunca (EK §4.2) eklenecek.

## Referans kayıtlar ne kadar güvenilir (hakem, UYUM #82)

Hakem, kayıttaki her notayı yazılı nota ile karşılaştırır (K-020). Puan yalnız "uyuyor" notalarda hesaplanır; kaydı söyleyenin farklı söylediği notalar ölçümden çıkarılır.

| Kayıt | Nota | Uyuyor | Kaydı söyleyen farklı söylemiş | Hizalama kaymış | Okuma hatası | Belirsiz |
|---|---|---|---|---|---|---|
| Bisiklet, Bas | 126 | 123 | 0 | 2 | 0 | 1 |
| Kızılcıklar, Alto | 300 | 268 | 15 | 16 | 0 | 1 |
| Kızılcıklar, Soprano | 397 | 366 | 10 | 15 | 0 | 6 |
| Kızılcıklar, Bas | 410 | 359 | 15 | 26 | 0 | 10 |

Örnek: Kızılcıklar Bas kaydında 410 notadan 15'i notadan farklı söylenmiş. Okuma hatası (OMR) hiç yok; Kızılcıklar'ın doğru notası sayfadan gözle doğrulandı. "Hizalama kaymış" notalar güven puanının gri gösterdiği ölçülerde toplanıyor.

## Hoparlörle puanlama, gerçek korist sesiyle (EK §4.2, Bisiklet; devam ediyor)

Kurulum: korist gerçek Bisiklet Bas kaydı (arka plansız, hakemle doğrulanmış notalar); hoparlör öbür dört partiyi notadan sentezler (uygulamanın hoparlör modu), kaydın zamanlamasıyla. Oda, yankı ve gürültü modeli sentetik deneyle aynı. Notaların yaklaşık %40'ına ±100 ya da +300 cent hata eklenir; kulaklıkla aynı kararla karşılaştırılır.

Bulgu (systematic-debugging): haksız ceza alan notalarda ölçülen perde doğru (sapma −6 … +20 cent), ama değerlendirici karelerin çoğunu "ses yok" sayıyor. Nedeni sayaçla bulundu: harmonik kanıt eşiği (tabana göre 15 dB) ve alt harmonik bütünlüğü (%75) sentetik korist sesine göre seçilmişti; gerçek bas sesinin alt harmonikleri zayıf.

| Ayar | Sessiz oda, kısık | Oda, orta | Oda, yüksek | Yankılı salon, orta | Yanlışı doğru sayma |
|---|---|---|---|---|---|
| 15 dB, %75 (ürün) | haksız %16,7 | %28,6 | %59,4 | %42,9 | %0 |
| 10 dB, %50 | %2,7 | %14,3 | %38,9 | %13,9 | %0 |

Not sayısı koşul başına 35–37 (bir nota yaklaşık 3 puan). Hedef (haksız ≤ %1) hiçbir koşulda henüz tutmuyor; ayar sentetik deneyde gerilemezse ürüne alınacak, kalan fark yüksek seste yankı tahmininin fazla temkinli olmasından.

### Sonuç (K-022)

| Ayar | Koşul | Haksız ceza | Yanlışı doğru sayma | Puan farkı |
|---|---|---|---|---|
| Ürün (10 dB, %50, hoparlörde sert eğri), gerçek ses | sessiz oda, kısık | %2,7 | %0 | 1,4 |
| aynı | oda, orta | %14,3 | %0 | 7,9 |
| aynı | oda, yüksek | %38,9 | %0 | 17,7 |
| aynı | yankılı salon, orta | %13,9 | %0 | 9,6 |
| Ürün, sentetik deney (6 koşul) | hepsi | %0 | %0 | %95 ≤ 4,3 |

Yanlışı doğru sayma hedefi (≤ %1) gerçek sesle ve sentetik deneyde bütün koşullarda tutuyor. Haksız ceza hedefi gerçek sesle tutmuyor (ENGEL, K-022).

## Puan kapısı: korist/yankı oranı (K-023, UYUM #196)

Aynı deney (gerçek Bisiklet Bas sesi, öbür partiler hoparlörden), oturum boyunca ölçülen korist/yankı oranı ve ürün kararı:

| Koşul | Haksız ceza | Korist/yankı (dB) | Puan gösteriliyor |
|---|---|---|---|
| Sessiz oda, telefon kısık | %2,7 | +4,7 | evet |
| Oda, telefon orta | %14,3 | −2,2 | hayır |
| Oda, telefon yüksek | %38,9 | −4,3 | hayır |
| Yankılı salon, orta | %13,9 | −1,8 | hayır |
| Yankılı salon, yüksek | %59,4 | −4,8 | hayır (kalibrasyon da) |
| Gürültülü oda | %14,3 | −2,2 | hayır (kalibrasyon da) |

Sentetik deneyde (4 parti × 6 koşul) oran: sessiz +1,1…+5,3, orta −1,0…−2,9, yüksek −3,3…−4,6. Eşik 0 dB. Puan verilen koşullarda: haksız ceza en kötü %38,9 → %2,7, puan farkı 17,7 → 1,4, kapsama %89,1 → %92,2, yanlışı doğru %0 (değişmedi). Haksız ceza hedefi (≤ %1) sessiz odada da tutmuyor (%2,7, 37 notada 1); DoD 7 ENGEL olarak kalıyor.

## Nota üzerindeki tempo işaretleri (UYUM #186)

MusicXML'de okunanlar: sayılı tempo (♩ = N, önceden de), sözlü tempo (Largo … Presto, Ağır/Orta/Hızlı; sayılı tempo varsa o geçerli), rit./rall./allarg. (işaretli ölçü ve sonrakinde tempo %25 düşer; a tempo ya da Tempo I eski tempoya döner), fermata (nota iki kat uzar). Test: `MusicXmlParserTest` (3 yeni test).

PDF'ten paket üretirken nota tanıma motoru yazıyı okumaz; bu yüzden 10 PDF'in hepsinde tempo varsayılan 90 kalıyordu. Yeni: PDF'in metin katmanından ilk sayfadaki tempo (`PdfTempo`, bağımlılıksız; Identity-H/ToUnicode, nesne akışı, form nesnesi). Özel 10 PDF'te:

| PDF türü | Sayı | Okunan |
|---|---|---|
| Metin katmanı olan | 3 | 3'ünde tempo bulundu: 112, 138, 90 (doğru veride tempo yazan ikisiyle aynı: 112, 90) |
| Taranmış (yalnız görüntü) | 7 | yok (telefonda görüntüden yazı okunmaz, K-019); tap tempo ya da elle |

rit. ve fermata PDF'ten okunmuyor (tanıma motoru bu işaretleri vermiyor). Test: `PdfTempoTest` (4 test, elle kurulmuş telifsiz PDF'ler), `PdfTempoGercekTest` (özel PDF'ler, GERCEK_SES=1).

## Orijinal tempo kipi: %100, %70, %50 (UYUM #201)

Kayıt perdesi korunarak yavaşlatılır, nota aynı oranla ölçeklenir (kayan şerit, sentez ve puanlama aynı zaman haritasını kullanır). Doğrulanmış notalarda puan:

| Kayıt | %100 | %70 | %50 |
|---|---|---|---|
| Bisiklet, Bas | 99,5 | 99,5 | 99,6 |
| Kızılcıklar, Alto | 89,8 | 88,6 | 90,1 |
| Kızılcıklar, Soprano | 60,8 | 55,4 | 53,7 |
| Kızılcıklar, Bas | 66,7 | 75,3 | 71,9 |

Arka plansız kayıtta (Bisiklet Bas) puan üç hızda da aynı: zaman haritası doğru çalışıyor. Kızılcıklar kayıtlarında 5–9 puanlık oynama arka plandaki öbür partilerden (DoD 3 ENGEL): yavaşlatınca perde ölçerin kaydığı ses değişiyor.

## Kızılcıklar kalan cezaları için önlemler (EK §3.3, UYUM #216)

Her önlem ayrı ayrı, doğrulanmış notalarda (Scoring.kt deney ayarları, varsayılan kapalı):

| Önlem | Bisiklet Bas | Kızılcıklar Alto | Soprano | Bas | Hata yakalama (≥ 80 c) | Değerlendirilen nota (Alto / Soprano / Bas) |
|---|---|---|---|---|---|---|
| Yok | 99,5 | 89,8 | 60,8 | 66,7 | %98,9 | 268 / 366 / 359 |
| Vibrato: ortalama sapma | 97,1 | 71,5 | 45,8 | 56,6 | %96,8 | aynı |
| Portamento: baş ve son %15 dışarıda | 99,5 | 89,3 | 61,2 | 66,7 | %98,3 | aynı |
| Ünsüz/kısa: sesli kısım < 120 ms ise değerlendirilmez | 99,7 | 93,3 | 69,9 | 87,2 | %98,6 | 185 / 160 / 156 | <!-- olcum-disi: 120 ms bir ayar değeri, ölçüm değil -->

Hiçbiri uygulanmadı. Vibrato ve portamento puanı artırmıyor, hata yakalamayı düşürüyor. Ünsüz önlemi puanı yükseltiyor ama notaların yarıdan fazlasını değerlendirme dışı bırakarak: ölçerin arka plandaki seslere kaydığı notaları gizliyor (DoD 3 ENGEL'in nedeni), ve hata yakalamayı %98,9'dan %98,6'ya düşürüyor. Kural: yakalamayı düşüren önlem uygulanmaz.

## "Kızılcıklar çok yavaş, kayıt da yavaş çalıyor" (Görev 4 B, DoD 5)

Ekrem'in akışı (PDF, Eser hazırla, bas kaydı ekle, Dinle) JVM'de uygulamanın kullandığı çekirdek fonksiyonlarla yeniden üretildi: `KayitHiziGercekTest` (GERCEK_SES=1, SKOR_DIZIN=skor-g3j; sonuç `testdata-ozel/cikti/kayit-hizi.json`). Sentetik eşi repoda: `ParcaKaydiTempoTest`.

**Ölçülen:** Kızılcıklar notasında tempo işareti yok, uygulama 90 vuruş/dk varsayıyor. Bas kaydı ise ortalama 146,5 vuruş/dk: notanın açılmış hâli 90'da 156 sn, kayıt 124,5 sn. Bisiklet'te de aynı durum: nota 90, bas kaydı 116,4 vuruş/dk.

**Kök neden:** "Parti kaydı ekle" kaydı ölçü ölçü notanın zaman eksenine geriyordu (perdesi korunarak). Tempo işareti olmayan eserde bu eksen 90 vuruş/dk olduğu için kayıt yavaşlatılıyordu: Kızılcıklar bas ×0,68, Bisiklet bas ×0,81 hızda. Şerit ve sentez de 90'da gidiyordu. Ekrem'in tarifi (bas kaydı eklendi, kayıt da yavaş) bu yola uyuyor.

Aynı ölçümde çıkan, hızı ve süreyi bozan üç hata daha:
- PDF ya da fotoğraftan okunan eser eski biçimle saklanıyordu ve formu (tekrarlar, D.S.) düşüyordu. Kızılcıklar 52 yerine 26 ölçü çalıyordu; parti kaydının 26 ölçüsünden 23'ü eşleşiyor, kaydın 124 sn'sinin 47 sn'si kullanılıyordu.
- D.C./D.S. dönüşünde tekrar başı işareti yoksa tekrar bir önceki bölümden alınıyordu; "dönüşte tekrarlar alınır" yorumu bu yüzden tekrarsızla aynı çıkıyordu. Kızılcıklar kaydı dönüşte tekrarları alıyor.
- Yavaşlatma oranı (`tempoPercent`) bütün eserler için tek, kalıcı bir ayardı. Başka bir eserde %70'e çekilen hız, kayıtlı eseri de %70 açıyordu.

Elenen olasılıklar: "Kayıtla eşleştir" yolu (Eser hazırla 2. adım) doğru zamanlıyor, kayıt 1:1 çalıyor (aşağıdaki tablo). Örnekleme hızı uyuşmazlığı yok: mp3 (48 kHz) ve wav (32 kHz) kayıtlar 22,05 kHz'e çevriliyor, oynatıcı kaydı eser zamanı çarpı kaydın kendi örnekleme hızıyla okuyor (JVM'de ffmpeg ile ölçüldü; cihazdaki MediaCodec çözücüsü bu ölçüme girmiyor, kod çıkış biçimi değişince örnekleme hızını yeniden okuyor). OMR'nin ölçü süreleri kayıtlı eserde artık çalma süresini belirlemiyor: eser kaydın ölçü sınırlarını izliyor.

**Düzeltme:**
- Notaya göre zamanlanmış eserde ilk parti kaydı ortak ekseni kurar: eser kaydın zamanını (tempo haritası) izler, kayıt gerilmeden kendi hızında çalar. D.S./D.C. sonrası tekrar yorumunu kullanıcı seçmediyse kaydınki alınır. Sonraki parti kayıtları bu eksene oturtulur. Parti kayıtları kaldırılınca eser notanın zamanına döner.
- Okunan eser formuyla saklanır; D.C./D.S. dönüşünde tekrar, dönülen yerden alınır.
- Kayıtlı eser (kayıtla eşleştirilmiş ya da parti kaydı olan) her açılışta kayıttaki tempoda, %100 açılır. Eser ekranında "Kayıttaki tempo, %100" yazar (web'de eser ve çalışma ekranında da). Kayıtla eşleştirilmiş eserin temposu kayıttaki ortalama tempodur.

**%100'de çalma süresi ve kayıt süresi** (çalma: uygulamanın eseri ilk ölçünün başından son kayıtlı ölçünün sonuna çaldığı süre; kayıt: dosyanın süresi; hedef oran 0,99–1,01):

| Yol | Eser | Önce | Sonra |
|---|---|---|---|
| Parti kaydı ekle | Kızılcıklar, Bas | kayıt ×0,677 hızda; 26 ölçüden 23'ü eşleşiyor | 124,40 / 124,48 sn, oran 0,999; kayıt ×1,000 |
| Parti kaydı ekle | Bisiklet, Bas | kayıt ×0,810 hızda; 198,96 / 159,98 sn, oran 1,244 | 160,81 / 161,11 sn, oran 0,998; kayıt ×1,000 |
| Kayıtla eşleştir | Kızılcıklar, Bas | 119,52 / 124,48 sn, oran 0,960 (form düşmüş) | 125,60 / 124,48 sn, oran 1,009 |
| Kayıtla eşleştir | Bisiklet, Bas | 162,08 / 161,11 sn, oran 1,006 | aynı |

Bisiklet bas kaydı 102 ölçünün 75'ini söylüyor; kalan ölçüleri uygulama kayıtsız, sentezle çalar. Sentetik denemede (Isınma Korali bas partisi 1,6 kat hızlı) önce gerilmiş kayıt asıl kaydın 1,475 katı sürüyordu, sonra oran 1,000; şeritteki nota başları kayıttakilerle medyanda 6 ms farklı.

Emülatörde "Dinle"nin gerçek zamanlı ölçümü: `UcuncuUcTest.t18_dinleKayitHizindaCalar` (eser zamanı duvar saatiyle aynı hızda, çalma süresi kayıt süresine eşit, ikisi de ±%1). Yerelde emülatör yok; test derleniyor, CI'da çalıştırılacak.

## Görev 4 A: ±25 cent, nota (birim) düzeyinde merkez perde, bölme (01.12.2026)

Kızılcıklar (3 kayıt) ve Bisiklet Bas, hakemin doğruladığı notalarda (`GercekPuanTest`, `TOL=25` ve `TOL=40`, OMR önbelleği `skor-g3j`). Önce: v2.4.211 puanlaması (kare kare değil ama nota nota, sabit 120 ms atak ve 150 ms rubato payı, aynı perdeli ardışık notalar ayrı). <!-- olcum-disi: parametre değerleri --> Sonra: puanlama birimleri, geçişler ve aykırı ölçümler atılmış merkez perde, oranlı zamanlama payı.

| Kayıt | Puan ±25 | Puan ±40 | Haksız ceza ±25 | Haksız ceza ±40 | Yeşil dışı ±25 | Bölünmüş nota |
|---|---|---|---|---|---|---|
| Bisiklet Bas (temiz) | 99,3 → 99,9 | 99,5 → 100 | %1,6 → %0,0 | %1,6 → %0,0 | %11,4 → %1,6 | 73 → 0 |
| Kızılcıklar Alto | 85,5 → 92,0 | 90,2 → 95,1 | %11,2 → %3,4 | %7,8 → %2,6 | %38,8 → %25,7 | 182 → 0 |
| Kızılcıklar Soprano | 57,0 → 61,1 | 61,1 → 64,1 | %35,8 → %27,6 | %32,8 → %26,8 | %67,2 → %65,3 | 154 → 0 |
| Kızılcıklar Bas | 57,0 → 65,6 | 67,4 → 76,0 | %37,0 → %23,4 | %29,2 → %17,8 | %69,4 → %61,3 | 174 → 0 |

- Aynı perdeli ardışık nota çiftleri: Bisiklet 73 (36'sı ölçü çizgisini aşıyor, yani OMR'nin kaybettiği bağ adayı), Kızılcıklar 182, 154, 175. Hepsi artık tek birim. OMR modeli bağ bilgisini tahmin ediyor (`out_slurs`) ama `HomrModel` bu çıktıyı kullanmıyor; görüntüden bağ doğrulaması yapılmadı, puanlama aynı perdeli ardışık notaları zaten birleştirdiği için gerekmedi.
- Hata yakalama (yeni ölçüt: hata birime eklenir): ±25'te 80 c ve üstü %98,5 (538/546), 10 c ölçüm payıyla (≥ 90 c) %99,0 (509/514); ±40'ta %97,8 ve %98,7. Bisiklet'te bütün hata türleri %100. Kaçanlar Kızılcıklar'da: arka plandaki partiler kayıtta doğru perdeyi tutuyor.
- Ölçer belirsizliği (±100 c kaydırmada ölçülen merkezin beklenenden farkı, std): Bisiklet 1,8–2,1 c (hedef ≤ 5 c), Kızılcıklar Alto 11 c, Bas 24–28 c, Soprano 235–261 c (ölçer arka plandaki partilere kayıyor).
- Ara denemeler: (1) aykırı ölçüm atılmadan: Bisiklet haksız ceza %2,4 (ölçü 63'teki üç Re3 tek birim; ortadaki notada ölçer bir oktav aşağı kaydı ve birimin ortalamasını çekti). (2) Hata ekleme birimi kullanılırken arka plan kuralı yalnız ilk notaya bakıyordu: hata yakalama %96,9; kural birimin bütün notalarına uygulanınca düzeldi.
- Kızılcıklar'da haksız ceza ≤ %2 tutmuyor (ENGEL, PROGRESS): Görev 3'teki neden (arka plandaki öbür partiler, arka plan oranı 0,28–0,48) sürüyor. Temiz kayıtta (Bisiklet) şart tutuyor.

## Görev 5 T10: homr'un bağ çıktısı (02.12.2026)

Doğru veri: sayfa görüntülerinde gözle işaretlenmiş bağ eğrileri (`testdata-ozel/dogru/bag/`, git dışı): Kızılcıklar 1–26, Kırlara Doğru 1–10, Bisiklet 1–16. Okunan ve doğru nota başları perde dizisiyle hizalanır, ardışık her çift için "bağlı mı" karşılaştırılır (`scripts/bag_olcum.py`, kaynak `docs/olcumler/g5-t10-bag.json`). Önce: `HomrModel` bağ çıktısını atıyordu, bağ bilgisi yoktu.

| | Doğru bağlı çift | Bulunan | Yanlış bulunan |
|---|---|---|---|
| Bağ (aynı perde) | 89 | 89 | 0 |
| Legato (farklı perde) | 54 | 52 | 0 |
| Toplam | 143 | 141 (%98,6) | 0 (kesinlik %100) |

- Kızılcıklar 97/99, Kırlara Doğru 10/10, Bisiklet 34/34. Kaçan iki legato Kızılcıklar'da.
- Hizalanan 761 ardışık çiftin %99,7'si doğru sınıflandı.
- Puanlama için önemli olan aynı perdeli ardışık çiftler (327): bugünkü kural ("aralıksız aynı perde = birleştir") bunların yalnız %27,2'sinde doğru (89 gerçek bağ); bağ bilgisiyle %100.
- Puanlama birimleri (`BagBirimTest`, `skor-g3j` ile `skor-g5c`): 12 ses hattında 1330 birimin hiçbiri değişmedi (nota sayısı 2111 → 1908, bağlar birleşti). Bugünkü kuralla puan değişmez. Gerçek kayıtla hizalama ve puan (`GercekPuanTest`) bu alt görevde çalıştırılmadı: test ortak `testdata-ozel/hakem/` dosyalarını yazıyor.
- Koro doğruluğu ölçümü bağları birleştirmeden okur; nota başları önceki okumayla altı eserde birebir aynı.

## Görev 5 T11: PDF'ten şarkı sözü, hece–nota eşleme (02.12.2026, DENEYSEL)

Doğru veri: ilk kıta, sayfada gözle (`testdata-ozel/dogru/soz/`). Yöntem `docs/OMR-ARASTIRMA.md` §11; OCR Tesseract `tur` (yalnız yerelde). Eşleme OCR'ın metin hatasından ayrı ölçülür: okunan heceler doğru hecelerle sırayla hizalanır, hece doğru notaya verildiyse doğru sayılır; melizma notasında hece yoksa doğru (`scripts/soz_olcum.py`, kaynak `docs/olcumler/g5-t11-soz.json`).

| Eser | Rol | Hece–nota eşleme |
|---|---|---|
| Kızılcıklar | ayarlama | %94,8 |
| Kırlara Doğru | ayarlama | %86,9 |
| Bisiklet | ayrı sınama | %79,3 |
| Toplam | | %88,1 (hedef ≥ %90) |

- Ayarlama kümesinde %91,8, ayrı sınamada %79,3. Toplam hedefin altında: **ENGEL**, özellik deneysel kalır (uygulama OCR yapmaz, K-019).
- Heceli notalarda eşleme %89,8, melizma notalarında %76. Hecenin metni tam doğru okunan pay %62,8 (tek harfli heceler: "e" çoğu kez "C" okunuyor).
- Kalan hata sınıfları: (1) "Aa", "Oo", "Uu" gibi vokalizler Türkçe hecelemeyle ikiye bölünüyor (Bisiklet); (2) birkaç portede yanlış söz satırı seçiliyor (Bisiklet Alto, son ölçüdeki "Uu" yerine sonraki satır); (3) ölçü çizgisi yanlış bulununca bir hece eksik ya da fazla olduğunda eşleme bir nota kayıyor (Kırlara Doğru Bas); (4) bağ eğrisi olmadan kirişle gösterilen melizma (Kırlara Doğru Bas, ölçü 6).

## Görev 5 A: hizalama ve tempo (T7, T8, T9; 02.12.2026)

Sayıların kaynağı: `docs/olcumler/g5-a.json` (önce: v2.5.222, `g5-baslangic.json` ile aynı önbellekler) ve `docs/olcumler/guven.json`.

**T7, tempo sıçraması (> ×1,4, ardışık ölçüler).** Ölçüt bütün kayıtlara genişletildi (`olcum_topla.py`: `tempo_sicrama_tum`, `tempo_sicrama_isaretsiz`). Önce bütün kayıtlarda 93 sıçrama vardı, yalnız J'entends'te 14. Bisiklet Bas tek başına 29 sıçrama veriyordu. Kök nedenler ve değişiklikler:
- Bağlı ya da aynı perdeli notanın içine düşen ölçü sınırı kayıtta gözlenmiyor. DTW bu sınırı rastgele yere koyuyordu (kroma iki yanda aynı), ölçü süresi de ×2 / ×0,5 sıçrıyordu. Artık iki gözlenen nota başlangıcı (çapa) arasında her şey müzik zamanında doğrusal yerleşiyor. Aynı perdeli devam notasında çapa için daha güçlü başlangıç gerekiyor. Çapalar yalnız kaydın eşlendiği partilerin notalarından alınıyor.
- Hizalama grafiğine üç "notada yok" durumu eklendi: kaydın başı, kaydın sonu ve bölüm sınırında cezalı sapma. Bu durumlara düşen kayıt bölümü hiçbir ölçüye bağlanmıyor (`Alignment.notadaYok`). Durumun maliyeti kaydın kendi eşleşme kalitesine göre ayarlanıyor. Sıçrama cezası 8'den 20'ye çıktı. J'entends soprano-tenor yolu "7–17, 9–56, …, 55–57" iken "1–96" oldu.
- Kaydın son ölçüsünün sonu gözlenmediği için o ölçünün temposu sıçrama sayılmıyor.
- Bisiklet Bas kaydında tenor partisi de "var" sayılıyordu. Var sayılan partinin gücü artık en güçlü partininkinin en az 0,45 katı olmalı.

Sonuç: bütün kayıtlarda 93 → 20 sıçrama, J'entends 14 → 8. Notada gözle doğrulanmış tempo işaretli ölçüler (`docs/olcumler/tempo-isaretleri.json`: Bisiklet 7. ölçüde fermata, 8, 32, 42, 67'de tempo değişimi; Kızılcıklar 22 rit., 23 fermata, 24 a tempo) dışarıda bırakılınca 80 → 16. Ölçü yolu örtüşmesi gerilemedi: en düşük %98,5 → %98,5 (Kızılcık Soprano %98,5 → %100). **ENGEL (0 tutmadı):** kalan 16 sıçramanın çoğu kayıttaki gerçek tempo esnekliği. Örnekler: J'entends'in başı ve sonu, Bisiklet Bas'ın son bölümü (73→74 ×0,43). OMR rit./fermata işaretlerini okumadığı için bunlar işaretsiz kalıyor. Kalanların bir kısmı da gözlenemeyen sınırın iki komşu nota arasında yanlış yere düşmesi (J'entends Alto-Bas 27→28 ×0,61).

**T8, hizalama güveni.** T7'den sonra doğru ölçü yolu olan 10 kayıtta gerçek yanlış hizalanmış ölçü kalmadı (önce 13). Eğitim verisi yine yapay bozmalardan geliyor (3.355 yanlış, 728 doğru ölçü). Üç yeni özellik eklendi: yerel f0-nota uyumu, "notada yok" bölümüne yakınlık ve komşu ölçü tutarlılığı. Kayıt dışarıda çapraz doğrulamada yalnız komşu ölçü tutarlılığı iyileştirdi; öbür ikisinin ağırlığı 0 (deneme tablosu `g5-a.json`). Eşik hedefi iç çapraz doğrulamayla seçildi: hedef doğrudan %1 alınınca örneklem dışında %1'i aşıyordu, seçilen hedef %0,8. Sonuç (önce → sonra): çapraz doğrulamada yanlış hizalanıp güvenilir sayılan %1,07 → %0,86; çapraz doğrulamada güvenilir ölçü %80,7 → %88,9; uygulamanın modeliyle (eşik 0,88 → 0,815) %0,52 → %0,80 ve %74,2 → %89,4. T9'un doğru verisinden ve hakemden yeni etiket üretilmedi: T7'den sonra bu kayıtlarda yanlış hizalanmış ölçü yok, yeni etiketler yalnız doğru sınıfını büyütürdü.

**T9, tempo doğru verisi.** Üçüncü yöntem eklendi: perde (f0) geçişi. Önceki notanın perdesinden bu notanın perdesine geçilen an ya da sessizlikten sonra perdenin belirdiği an aday oluyor. Spektral akı, perdeye özgü enerji yükselişi ve perde geçişinden ikisinin 30 ms içinde uyuştuğu an kabul ediliyor (önce akı ve enerji yükselişi şarttı). Uyuşmayan notalardan her kayıtta sabit tohumla 30 tane, perde baskınlığıyla elenenlerden 10 tane seçildi. Bunlar spektrogram, f0, perde gücü ve nota görseliyle tek tek karara bağlandı (`testdata-ozel/dogru/tempo-etiket/`, git dışı). Toplam 285 nota incelendi, 163'ü belirsiz kaldı. Bisiklet çalışma kayıtlarında (piyano + koro) uyuşmazlıkların çoğu, piyanonun örttüğü aynı perdeli tekrar notalar. Bunlar görselden de karara bağlanamıyor: Soprano'da 12 notadan 11'i belirsiz kaldı. Bisiklet Alto ve Mezzo çalışma kayıtları bu yüzden incelenmedi.

| Grup | n | Medyan | %95 | Kaçırma |
|---|---|---|---|---|
| Tek parti, önce | 565 | 31,6 ms | 197,9 ms | %3,54 |
| Tek parti, sonra | 1098 | 24,2 ms [22,1–26,9] | 150,3 ms [123,7–172,2] | %1,28 |
| Tutti/piyanolu, önce | 627 | 9,6 ms | 314,6 ms | %5,42 |
| Tutti/piyanolu, sonra | 920 | 12,6 ms [10,5–14,4] | 211,4 ms [176,7–280,2] | %3,59 |

- 150'den az başlangıçlı kayıt 9 → 4 (Bisiklet Bas 71, Mezzo 106, Alto 131; Kızılcık Bas 130).
- Perde baskınlığıyla elenen notaların oranı kayda göre %2,4 (Bisiklet Bas) ile %36,6 (Bisiklet Mezzo) arasında. Elenip görselle doğrulanan 40 notada hata medyanı 19,3 ms, otomatik kabul edilenlerde 19,4 ms. Ölçülebilir bir yanlılık yok; ama n küçük, %95 güven aralığı geniş.
- **ENGEL:** tek partide medyan ve kaçırma hedefin içinde, %95 güven aralığı hedefin iki yanına taşıyor ("belirsiz"). Tuttide %95 ve kaçırma tutmuyor. Kalan büyük hatalar (> 150 ms) şöyle dağılıyor: Bisiklet çalışma karışımlarında 42 (piyano + koro, aynı perdeli tekrarlar), J'entends tutti+piyanoda 34, Kızılcık Bas'ta 15 (arka planda öbür partiler), J'entends Alto-Bas'ta 17 (iki parti aynı anda). Tek seslerde ve temiz kayıtlarda (J'entends soprano-tenor, Kızılcık Alto ve Soprano) %95 103,5–117,4 ms.

**Puanlama kontrolü (±25).** Bisiklet Bas 99,9 → 99,9 puan, Kızılcık Soprano 61,1 → 61,9 puan, Kızılcık Bas 65,6 → 65,4 puan. Hata yakalama %98,7 → %99,2. Kızılcık Alto 92,0 → 89,6 puan: hizalama düzelince hakem 6 notayı daha doğruladı (269 → 275). Ceza alan notaların 6'sında ölçer arka plandaki partiye kayıyor (T1 konusu). Bütün notalarda puan, eski hizalama ayarlarıyla 82,9, yenileriyle 88,8.

## Görev 5 T1–T2: hedefi bilen perde ölçer (02.12.2026, ölçüm 2344673)

Ölçer: YIN + hedefli kanıt (`HedefliAkis`, K-025); uygulamayla aynı kod. Doğrulanmış notalar, ±25 cent.

| Kayıt | Haksız ceza (önce → sonra) | Değerlendirilemeyen | Belirsizlik ±40/±60 c | Belirsizlik ±100 c |
|---|---|---|---|---|
| Bisiklet Bas | %0 → %0 | %0 | 2,2 c | 1,6 c |
| Kızılcıklar Alto | %3,4 → %2,2 | %0 | 4,8 c | 8,4 c |
| Kızılcıklar Soprano | %27,6 → %7,5 | %2,7 | 192 c | 285 c |
| Kızılcıklar Bas | %23,4 → %9,4 | %7,8 | 11,5 c | 170 c |

- Önce: v2.5.222 (kör YIN). ±40 toleransla haksız ceza: Soprano %6,6, Bas %4,1.
- Soprano ve Bas'taki büyük belirsizlik birkaç birimden geliyor: kaydırılmış seste YIN bir ya da iki oktav altını ölçüyor ve oktav kabulü (gerçek oktav hatasını yakalamak için gerekli; oktav yakalama %98,3) bunu geçiriyor. Birimlerin çoğu küçük sapmayla ölçülüyor (Bas ±40/±60'ta 11,5 c).
- Denenip geri alınanlar: hedefte ses yoksa ölçüm yok (yanlış söyleyişte canlı gösterge boş, e2e 3 hata); öbür partilerin perdesindeki YIN'i arka plan sayma (Soprano haksız %7,5 → %10,0); oktav adayını hedefli kanıtla doğrulama (oktav yakalama %98,3 → %95,7).
- Hata yakalama (≥ 80 c): %98,7 → %98,8; ±10 c ölçüm payıyla %99,1. Bisiklet %100. Kaçanlar arka planlı kayıtlarda kısa birimler ve geç girişler.
- Kulaklıklı ve eşliksiz kullanımda mikrofon yalnız koristi duyar; bu ölçümler arka planlı alıştırma kayıtlarının en kötü durumudur.

## Görev 6 A: tempo sıçraması ve tempo doğru verisi (T7, T9; 02.12.2026)

Sayıların kaynağı: `docs/olcumler/g6-a.json`. Önce: G5 sonu (54cde5d), aynı önbellekler (`skor-g3j`, etkinlikler).

**T7, hakem.** G5 sonundaki 20 sıçramanın her biri iki kanıtla incelendi. Birincisi doğru başlangıçlardan ölçü temposu: TempoGercekTest'in bağımsız bulduğu nota başlangıçları müzik zamanına karşı doğruyla uyduruldu. İkincisi görsel: perde-zaman spektrogramının üstüne kayıt zamanındaki notalar, ölçü sınırları ve doğru başlangıçlar çizildi (`TempoSicramaGorselTest`). Sınıflama `testdata-ozel/hakem/tempo-sicrama.json`'da (git dışı).

| Sınıf | G5 sonu | Sonra |
|---|---|---|
| Hizalama hatası | 5 | 3 |
| Gerçek müzikal değişim | 12 | 12 |
| Notada olmayan bölüm | 3 | 3 |
| Toplam | 20 | 18 |

- Gerçek müzikal değişim: notada işaretli 4 yer (Bisiklet 7. ölçü fermata, Kızılcıklar 23 fermata / 24 a tempo) ve kayıtta açıkça duyulan değişimler. Örnekler: Bisiklet Bas'ın son yavaşlaması (doğru başlangıçlarla oran 0,56), J'entends piyanolu kaydın 39→40'ı (1,63) ve 74→75'i (0,70), Kızılcık Soprano'nun 22'deki rit. öncesi yavaşlaması (0,64), J'entends soprano-tenor kaydında 95. ölçünün uzatılması.
- Notada olmayan bölüm: kaydın eşlendiği partilerin o ölçülerde notası yok (J'entends Alto-Bas girişi ve araları, Kızılcık Alto girişi). Ölçü sınırı orada gözlenemiyor.
- Yeni ölçüt `tempo_sicrama_hizalama_hatasi` (G6-T7, hedef 0) yalnız hakemin "hizalama hatası" dediği sıçramaları sayar. Hakemin görmediği yeni bir sıçrama da hizalama hatası sayılır. Öbür iki sınıf `tempo_sicrama_muzikal` ve `tempo_sicrama_notada_yok` anahtarlarıyla ayrı raporlanır.

**T7, düzeltmeler** (çapa seçimi, `ScoreAligner.refineOnsets`):
1. Tepe sahibi: başka bir notanın (aynı perde ya da bir oktav pes) beklenen başlangıcına daha yakın tepe çapa olmaz. 5 → 4.
2. Oktav sızıntısı: bir oktav pesteki perdede de aynı karede tepe varsa ve notada o perdede yakında başka bir nota başlıyorsa, tepe onundur. J'entends piyanolu kayıtta 4. ölçü başındaki B3'ün çapası yarım vuruş önceki B2'nin başlangıcına oturuyordu (3→4, oran 0,60; doğru veriyle 1,00). 4 → 3.
3. Yumuşak tempo zinciri (denendi, varsayılan kapalı): çapa, önceki iki çapanın tempo doğrusundan 50 ms artı aralığın %25'i kadar cezasız sapar; fazlası cezalı. J'entends Alto-Bas 27→28'i düzeltti (3 → 2) ama amatör söyleyişte doğru çapaları da düşürdü: Kızılcık Bas haksız ceza %9,9 → %12,8, puan 79,6 → 77,2; Kızılcık Alto başlangıç %95'i 117 → 136 ms. Daha geniş izinle (0,25 sn + %50) kazanç da kayboldu. `ScoreAligner.capaCeza = 0` ile kapalı; kod ve ölçüm duruyor.

Formu bilinmeyen eserde baş ve son "ekleme" durumları ile bölüm sınırında cezalı sapma G5'te eklenmişti; kalan sıçramaların hiçbiri onlarla ilgili çıkmadı.

Değişmemesi gereken ölçütler (önce → sonra): ölçü yolu örtüşmesi en düşük %98,5 → %98,5. Hizalama güveni: yanlış-güvenilir %0,80 → %0,81, kapsama %89,4 → %89,6; çapraz doğrulamada yanlış-güvenilir %0,86 → %0,86, kapsama %88,9 → %88,3. Doğrulanmış notalarda puan: Bisiklet Bas 100,0 → 100,0, Kızılcık Alto 94,9 → 95,0, Soprano 87,9 → 87,6, Bas 79,8 → 79,6. Haksız ceza (±25): Bisiklet %0 → %0, Kızılcık Alto %2,2 → %1,8, Soprano %7,5 → %8,4, Bas %9,4 → %9,9 (tolerans 0,5 sınırında). Kayıt hızı ±%1 içinde.

**ENGEL (T7, hizalama hatası 0):** 3 kaldı. J'entends Alto-Bas 27→28: 28. ölçünün ilk iki çapası bir önceki sekizliğin başlangıcına oturuyor, ölçü sınırı 0,3 sn erken; düzelten yumuşak zincir puanı gerilettiği için kapalı. Kızılcık Bas 17→18 ve 20→21: kayıtta öbür partiler arka planda, bu ölçülerde doğru başlangıç 1–2 nota. Görselde 17. ölçünün Bb2'si 142 çeyrek/dk civarında, ardından gelen B2'ler kısa söyleniyor; sıçramanın bir kısmı söyleyiş olabilir ama doğrulanamadı, bu yüzden hizalama hatası sayıldı. 20. ölçünün başı doğru veriye göre 216 ms erken.

**T9, doğru veri.** Bisiklet'in Alto, Mezzo ve Soprano çalışma kayıtları aynı icranın farklı karışımları: süreleri aynı (137,89 sn), zarf korelasyonunda kayma 0 ms. Bir notanın doğru başlangıcı birden çok karışımda bulunduysa karşılaştırılıyor. 50 ms içinde uyuşursa ortancası alınıyor, uyuşmazsa nota hepsinden çıkarılıyor. Yalnız bir karışımda bulunan doğru başlangıç öbürlerine de yazılıyor. Ortak 43 notada fark ortancası 11 ms, %95'i 43 ms; 20 nota çelişkili çıktı ve atıldı. Doğru başlangıç sayısı: Alto 132 → 294, Mezzo 106 → 294, Soprano 152 → 295. 150'den az doğru başlangıcı olan kayıt 4 → 2.

| Grup | n | Ortanca | %95 | Kaçırma |
|---|---|---|---|---|
| Tek parti, G5 sonu | 1098 | 24,2 ms [22,1–26,6] | 150,3 ms [124,9–172,2] | %1,27 |
| Tek parti, sonra | 1101 | 23,7 ms [21,8–25,9] | 155,3 ms [130,9–178,4] | %1,27 |
| Tutti, G5 sonu | 920 | 12,6 ms [10,6–14,6] | 211,4 ms [170,3–280,2] | %3,59 |
| Tutti, sonra (aynı veri yöntemi) | 923 | 12,6 ms [10,8–14,4] | 219,0 ms [174,8–280,2] | %3,68 |
| Tutti, sonra (çapraz doğrulanmış veri) | 1416 | 20,7 ms [18,0–22,5] | 228,2 ms [196,1–264,3] | %3,53 |

- Tek parti %95'teki 150,3 → 155,3 ms artış tolerans (10 ms) ve güven aralığı içinde; tepe kurallarından geliyor.
- Tuttide başlangıç için iki yeni yöntem denendi, ikisi de geri alındı. (1) Aynı anda başlayan partilerin başlangıç olasılıklarını toplayıp toplamın tepesini almak: tutti %95 214,0 ms, kaçırma %4,02. (2) Partilerin düzeltmeleri 80 ms'den çok ayrışırsa o anda çapa kurmamak: tutti %95 229,2 ms, kaçırma %4,62. Yumuşak tempo zinciri tek partide %95'i 139,2 ms'ye indirdi, tuttiyi değiştirmedi (210,6 ms); T7'deki puan gerilemesi yüzünden kapalı.
- **ENGEL (T9):** tek partide ortanca ve kaçırma hedefin içinde, %95'in güven aralığı 150'nin iki yanında (belirsiz). Tuttide %95 ve kaçırma tutmuyor. Büyük hatalar (> 150 ms, d3 ölçümü) Bisiklet çalışma karışımlarında 33–44, J'entends piyanolu kayıtta 36, Kızılcık Bas'ta 17. Kalan 2 kayıttan Bisiklet Bas'ta yalnız 126 nota var, 150 başlangıç bu kayıtta olanaksız. Kızılcık Bas'ta 410 notadan 134'ü doğrulanabildi (arka planda öbür partiler).

**T11** bu görevde yapılmadı (görev belgesinde "vakit kalırsa").

## Görev 6 T1/T2: oktav kararı Basic Pitch'e (02.12.2026)

Ölçer: YIN + hedefli kanıt (K-025) + oktav kararı ve sınır denetimi (K-029, `OktavKarari`). Doğrulanmış notalar, ±25 cent.

| Kayıt | Haksız ceza (G6 başı → son) | Belirsizlik ±40/±60 c (G6 başı → son) |
|---|---|---|
| Bisiklet Bas | %0 → %0 | 2,2 → 2,2 c |
| Kızılcıklar Alto | %2,2 → %1,5 | 4,8 → 5,2 c |
| Kızılcıklar Soprano | %7,5 → %3,9 | 192 → 10,4 c |
| Kızılcıklar Bas | %9,4 → %7,8 | 11,5 → 10,6 c |

- Hata yakalama (≥ 80 c) %98,8 → %98,8; ±10 c payla %99,1; oktav hatası yakalama %98,3.
- Kaynak ayrıştırması: alt ajan A'nın "tepe sahibi" kuralı (refineOnsets) açıkken hata yakalama %98,6, payla %98,8, haksız ceza en kötü %7,5 idi; kural kapatıldı.
- Kalan 26 Bas cezası: 8'inde Basic Pitch de komşu yarım sesi gösteriyor (şarkıcı gerçekten tiz/pes, hakem bunları doğru sayıyor), 1'inde kanıt zayıf, 17'si sınır penceresi dışında (vibrato, portamento, kısa nota, ≥ 100 c). Görüntü kayıttan türediği için repoya girmez; sayısal kanıt `OKTAV_TANI=1` ile üretilir.
- Süre (masaüstü JVM, bütün deneyler): Basic Pitch yalnız şüpheli notalarda çalışır; Bisiklet 128 not, 4–7 sn. Android'de süre sorun raporuna yazılır (`basic_pitch_ms`); S25+ ölçümü Ekrem'in cihaz testinde.

## Görev 7 Ek 1 §1: faktöriyel deney (F-a, F-b, F-c; 03.12.2026, kuyruk #5)

Geliştirme kümesi: 4 gerçek kayıt (Bisiklet Bas, Kızılcık Alto/Soprano/Bas). Test kümesi (külliyat) ayrı raporlanacak.
F-a: plato/vibrato merkezi; F-b: güvenlik (belirsiz birimi değerlendirmeme); F-c: kısa birimde kontur denetimi.
Kısıtlar: haksız ≤ %5, hata yakalama ≥ %99, oktav ≥ %98, değerlendirilemeyen ≤ %10. Hakem güncellemesi kapalı.

| Kombinasyon (a b c) | Haksız en kötü % | Hata yakalama % | Oktav % | Değ. yok en kötü % | Hata eklenen notada değ. yok % | Kısa birim haksız |
|---|---|---|---|---|---|---|
| 000 | 7,83 | 98,82 | 98,32 | 10,51 | 1,33 | 11 / 14 |
| 001 | **7,53** | 98,82 | 98,32 | 10,51 | 1,33 | 4 / 13 |
| 010 | 7,62 | 99,01 | 98,23 | 11,59 | 3,57 | 11 / 14 |
| 011 | 7,32 | 99,01 | 98,23 | 11,59 | 3,57 | 4 / 13 |
| 100 | 9,34 | 98,82 | 98,32 | 10,51 | 1,33 | 12 / 14 |
| 101 | 8,73 | 98,82 | 98,32 | 10,51 | 1,33 | 4 / 13 |
| 110 | 9,15 | 98,91 | 98,23 | 11,59 | 3,57 | 12 / 14 |
| 111 | 8,54 | 98,91 | 98,23 | 11,59 | 3,57 | 4 / 13 |

Ana etkiler (yüzde puan, açık − kapalı ortalaması): F-a haksız +1,36 (zararlı); F-b hata yakalama +0,14 ama
değerlendirilemeyen +1,08 ve hata eklenen notada değerlendirilemeyen +2,24 (değerlendirilemeyeni artırarak elde
edildiği için kabul edilmez); F-c haksız −0,46, öbür ölçütlerde maliyeti yok. Etkileşimler ≤ 0,16 puan (ihmal edilebilir).

Seçim: hiçbir kombinasyon bütün kısıtları sağlamıyor; kural gereği kısıt ihlali toplamı en küçük olan **001** (yalnız F-c)
seçildi ve ENGEL olarak işaretlendi. Engel: Kızılcık Bas haksız %7,53 ve değerlendirilemeyen %10,51 (arka plan, EK2 E2/E4 işi).
Kayıt başına 001: Bisiklet 0 / değ. yok 0; Alto 1,10 / 0,73; Soprano 2,51 / 3,23; Kızılcık Bas 7,53 / 10,51.

Kısa birimler (< 3 ölçüm ya da < 120 ms; eski ortanca yöntemi = F-c kapalı): 000'da 14 doğrulanmış kısa birimin 11'i <!-- olcum-disi: kısa birim tanımı (eşik), ölçüm değil -->
haksız cezalı; F-c ile 13'ün 4'ü. Gerçek kayıtlardaki hata eklemesi kısa birime hiç düşmediği için (0 birim) kısa birimde
yakalama ayrı bir hata ekleme deneyiyle ölçülüyor (kuyruk #12; sonuç gelince buraya eklenecek).

Neden kodları (001, 4 kayıt, doğrulanmış notalar): DOGRU 734, SINIR 307, HATA_PERDE 31, KONTUR_DOGRU 7, KONTUR_HATA 4,
KONTUR_SINIR 2, DEG_YOK_ARKAPLAN 52, DEG_YOK_KISA 1. Değerlendirilemeyenlerin %98'i arka plan kaynaklı.

### Hakem güncellemesi (ayrı satır, 001 üzerinde)

Kural: ceza alan, hakemce UYUYOR notada ölçer ≥ 80 c sapıyor, Basic Pitch komşu yarım sesi hedeften güçlü görüyor ve
spektrumdaki harmonik konumları da aynı yönde ≥ 80 c sapma gösteriyorsa nota KAYIT_SAPMASI sayılır, ölçümden çıkar.
Sonuç: 4 kayıtta toplam **2 nota** (yalnız Kızılcık Bas). Üç örnek istenmişti; kural yalnız iki nota buldu:

| Zaman (sn) | Yazılı | Ölçer sapması | Basic Pitch hedef / komşu | Harmonik sapma | Değerlendirme |
|---|---|---|---|---|---|
| 56,72 | Sol3 | +84 c | 0,25 / 0,41 | +80 c | Güçlü kanıt: iki kaynak uyumlu |
| 121,34 | Do♯3 | +225 c | 0,19 / 0,19 | +90 c | Zayıf: Basic Pitch farkı çok küçük, ölçer ile harmonik büyüklükte uyuşmuyor |

Katkı: Kızılcık Bas haksız %7,53 → %6,97; öbür ölçütler değişmedi (hata 98,82, oktav 98,32, hata eklenen notada
değ. yok 1,33). İkinci nota zayıf olduğundan güncelleme ölçüte katılmadı; A1 sonuçları hakem güncellemesi olmadan verildi.

## EK2 E2: tek parti kaydının "tek parti değil" sanılması (03.12.2026)

**Yeniden üretim.** Telifsiz sentetik küme (`scripts/e2_parti_uret.py`, testdata-ozel/e2, repoya girmez): SATB parçalar
(Bach koralleri ve prosedürel), her parça için S, A, T, B tek başına parlak ve koyu tınıyla, en alçak bas (en alçak nota
E2), tutti ve dört ikili (T+B, S+A, A+T, S+B). Dev 12 parça (188 kayıt), test 8 parça (128 kayıt); ayrım külliyattaki
SHA-1 kuralıyla. Ölçüm `E2PartiTest` (`E2=1 E2_KUME=dev|test E2_GERCEK=1`). Gerçek kayıtlarda iki belirti çıktı:

- Bisiklet Bas (yalnız bas): eski kayıt özeti penceresi Tenor'u "kayıtta duyulan %56" yazıp varsayılan seçili getiriyordu
  (uyum ≥ %50 kuralı). Tenorun özgü notalarının 60/130'unda kayıtta tenor perdesinde etkinlik var, ama yalnız 5'inde kendi
  başlangıcı (onset) var: bağımsız söylenmiş ses değil.
- Kızılcık Bas: eski kural hiçbir partiyi var saymıyor (parti listesi boş); parti kaydı yolunda "Bu kayıt tek bir parti
  değil" iletisi buradan. Kök neden eşleme: bu dalda kayıt notaya 5 yarım ses kaymış oturuyor (maliyet 0,43), basın özgü
  notalarının yalnız 2/48'i bulunuyor. Yeni karar reddetmez, sorar.

Sentetik sesde Basic Pitch bas harmoniklerini zaten büyük ölçüde bastırıyor: eski kuralla da yalnız harmonikten doğan sahte
parti 0/450 (dev). Sentetik kümedeki asıl eski kusur çok partili kayıtları tek parti sanmak.

**Yöntem** (`PartiVarligi`): partiye özgü notalar (o anda başka partinin aynı perdesi ya da ×2..×6, ×8 harmoniği olmayan),
kayıttan harmonik farkındalığı (alçak bir sesin tam katı, kendi onset'i yok, zarfı alçak sesi izliyor → katkı yok), parti
başına bağımsız bulunma oranı, onset ve enerji payı. Karar: baskın pay ≥ %90 ve öbürlerinde iz yok → tek parti; arada
kalırsa sor; ≥ 2 parti var → çok partili. Eşikler dev kümesinde ızgara aramasıyla (`docs/olcumler/g7-e2-parti.json`).

| Ölçüt | Hedef | Dev önce | Dev sonra | Test önce | Test sonra |
|---|---|---|---|---|---|
| M-E2.1 tek parti → tek parti | ≥ %99 | %98,3 | %100,0 | %96,2 | %98,7 |
| M-E2.1 Bas (en alçak dahil) | ≥ %98 | %95,7 | %100,0 | %90,0 | %96,7 |
| M-E2.1 en alçak bas (E2) | | %95,5 | %100,0 | %78,6 | %92,9 |
| M-E2.2 doğru parti | ≥ %99 | %98,3 | %100,0 | %96,2 | %100,0 |
| M-E2.3 tutti/ikili → çok partili | ≥ %98 | %61,7 | %96,7 | %62,5 | %85,0 |
| M-E2.4 ikilide iki parti de | ≥ %95 | %64,6 | %95,8 | %46,9 | %87,5 |
| M-E2.5 sahte parti (olmayan parti var sayılan) | ≤ %1 | %0,0 | %0,0 | %0,0 | %0,0 |

S, A, T tek başına iki kümede de önce ve sonra %100. Sonra sütununda kesinleşmeyen kayıtlar sorulur (reddedilmez): test
tek parti %1,3 (1/78, en alçak parlak bas), çok partili %7,5 (3/40). Gerçek kayıtlar: kesin tek parti 3/4 → 3/4
(Kızılcık Bas artık "sor"), doğru parti 3/4 → 4/4, çok partili 4/4 → 4/4, özet penceresinde sahte parti 1/13 → 0/13.

**Hedefe ulaşmayanlar (test):** M-E2.3 ve M-E2.4. Kalan hatalar sentetik karışımlarda Basic Pitch'in bir partiyi hiç
duymadığı (ör. T+B'de tenorun özgü 5 notasından 0'ı) ya da üst partinin notalarının neredeyse hepsinin alttakinin harmoniği
olduğu (S+B'de sopranonun özgü notası 1–2) kayıtlar; özgü nota yöntemi burada kanıt bulamıyor. M-E2.1 Bas %96,7: tek hata
en alçak parlak bas (özgü 12 notanın 2'si bulundu), uygulama burada sorar. M-E2.6 (T1 bas haksız ceza) ağır ölçüm,
kuyrukta.

## Ölçüm koşulları (UYUM #63)

Bu dosyadaki ve commit mesajlarındaki sayılar hep aynı koşulda ölçülmedi. Aynı ölçüt iki yerde farklı görünüyorsa
bağlayıcı olan `docs/olcumler/son.json`'daki değerdir; ölçüm koşulları şunlar:

- **Nerede:** bütün gerçek ölçümler geliştirme sunucusunda, JVM'de (`scripts/tam_olcum.sh`: önce `:core:jvmTest` ve
  `:core:jsTest`, sonra gerçek kayıt testleri). Telefon değil. "Sayfa başı süre" sütunu bu makinenin o anki yüküne
  bağlıdır; aynı eser iki ölçümde çok farklı süre verebilir (yukarıda Viva La Vida 38,5 sn ve 16,2 sn). Telefondaki süre
  UYUM #93'te, cihaz kontrolü sihirbazıyla ölçülecek.
- **Veri:** `testdata-ozel/` (git dışı) altındaki 10 PDF ve ses kayıtları; SHA-256 listesi `testdata-ozel/ses/manifest.json`.
  Doğru nota kapsamı her eserin satırında ("Doğru nota" sütunu).
- **Puan:** yalnız hakemin doğruladığı (UYUYOR) notalarda; KAYIT_SAPMASI sayılan notalar çıkarılır, sayısı
  "Referans kayıtlar ne kadar güvenilir" bölümünde. Tolerans Görev 4'ten beri ±25 cent (önce ±35).
- **Form okuma:** yerelde Tesseract açık (OCR'li). CI'da Tesseract yok; CI'daki form testleri yalnız sentetiktir.
- **Tempo:** doğru başlangıç iki bağımsız yöntemin (spektral akı ve notaya özgü perde enerjisi) 30 ms içinde uyuştuğu
  anlardır. Yöntem henüz güvenilir sayılmadığı için tempo satırları DoD tablosunda "belirsiz" etiketiyle durur.
- **Hoparlör:** sentetik oda deneyi (`HoparlorDeneyi`) ile gerçek korist sesiyle yapılan deney (`HoparlorGercekTest`)
  ayrı satırlarda; ikisinin sayıları karşılaştırılmaz.

Çelişen eski sayıların koşulu:

| Commit | Mesajdaki sayı | son.json | Neden farklı |
|---|---|---|---|
| 2c134b8 | Kızılcık Alto 82,7 → 98,7, Bas 62,9 → 96,2, Soprano 64,9 → 79,3 puan <!-- olcum-disi: commit mesajındaki eski sayılar --> | Alto 89,8, Bas 66,7, Soprano 59,9 (`puan:*`, ccd7f72) | Mesajdaki puanlar doğrulama eşiği düzeltilmeden, hakemin henüz ayıklamadığı notalarla ölçüldü (verification-before-completion kaydı, `docs/SKILLS.md`). |
| 6dd1336 | form işaretleri 44/45 (%97) <!-- olcum-disi: commit mesajındaki yuvarlanmış sayı --> | önce 41/45 (%91,1), ccd7f72'den beri 44/45 (%97,8) (`form_isaret`) <!-- olcum-disi: eski son.json değeri --> | Mesajdaki değer OCR açıkken ölçüldü; o sırada son.json'daki eski değer OCR'siz ölçümdü. OCR açık ölçüm son.json'a ccd7f72'de girdi. |
| 39a5976 | hata yakalama %98,3 <!-- olcum-disi: commit mesajındaki sayı --> | %98,4 (`hata_yakalama`, G3-EK başlangıç) <!-- olcum-disi: eski son.json değeri --> | Mesaj değeri "sınıfa göre" diye nitelenmiş; son.json başka bir toplama ile hesaplanmış. Fark 0,1 puan; bağlayıcı değer son.json'dakidir. |

Bundan sonra commit mesajındaki sayı son.json'dan kopyalanır; son.json'u değiştiren commit'te sayılı "önce → sonra"
yoksa uyum kontrolü kırmızı olur (`uyum_kontrol: surec`, GOREV-7 B2).

## Görev 7 A3–A5: yerel hizalama, nota bilgili ayırma, tempo doğru verisi (03.12.2026)

Sayıların kaynağı: `docs/olcumler/g7-a.json`. Önce: v3.0 (fe71d07), aynı önbellekler (`skor-g3j`, etkinlikler). Gerçek kayıt ölçümlerinin bir kısmı ana oturumun ölçüm sırası yüzünden yarıda kaldı; aşağıda hangisinin ölçüldüğü ayrıca yazılı.

**A3, hizalama hatası kaynaklı sıçrama (hedef 0).** Beş sıçramanın her biri için başlangıç olasılıkları, kayıt zamanı–çeyrek düzleminde aday ve seçilen çapalar ve kroma benzerlik matrisi üstünde genel DTW yolu çizildi (`SicramaYerelGorselTest`, görseller yalnız `testdata-ozel/`). Kök nedenler: J'entends piyanolu 3→4'te ölçü başının çapası oktav sızıntısına, yanındaki çapa bir önceki notanın başlangıcına oturuyor; Alto-Bas 27→28'de 28. ölçü başının çapası 0,15–0,30 sn erken; Kızılcık Bas 17→18 ve 20→21'de ölçü sınırı aynı perdeli tutulan notanın içinde, kayıtta gözlenmiyor. J'entends piyanolu 73→74'te doğru başlangıçlarla ölçü başları uygulamanınkiyle 20 ms içinde aynı; oran ölçü başlarından 1,41 (hakemin doğru çizgi uydurması 1,32 veriyordu).

Yöntem: sıçrayan iki ölçünün iki yanındaki güçlü çapalar (akor başlangıcı ya da ölçü başı, en çok 2 ölçü öte) arasında, yalnız orada, kısıtlı DTW: ardışık iki başlangıç arasındaki tempo iki çapanın ortalamasının 0,7–1,4 katı (`ScoreAligner.yerelYenidenHizala`). Genel hizalama değişmez; sıçrama kalkmazsa eski çapalar kalır.

| Deneme | Hizalama hatası | Tek parti %95 / kaçırma | Karar |
|---|---|---|---|
| Önce | 5 | 150,3 ms / %1,27 | |
| 1: kare düzeyinde kısıtlı DTW | 0 | 152,2 ms / %1,75 | geri alındı: gerçek değişimleri de siliyor (Bisiklet Bas 7→8 fermata) |
| 2: aday tepeler, eski çapaya ödül | 2 | 162,0 ms / %1,74 | geri alındı: Kızılcık Soprano > 300 ms 3 → 8 |
| 3: güçlü ve sızıntısız çapalar (tepe ≥ 0,75) zorunlu, 60 ms titreme payı | 4 | 150,3 ms / %1,27 | tutuldu |

Deneme 3'te tutti: n 1407 → 1406, ortanca 20,6 → 20,3 ms, %95 226,9 → 226,5 ms, kaçırma %3,48 → %3,41. Kalkan sıçramalar: J'entends piyanolu 73→74 (hizalama), 39→40 (müzikal) ve Alto-Bas 85→86 (notada yok); bu kayıtta > 300 ms hata 14 → 13. Puanlama kayıtlarında (Bisiklet Bas, Kızılcıklar) yerel hizalama hiçbir sıçramada kabul edilmedi, çapalar aynı kaldı: puan, haksız ceza ve hata yakalama değişmez. Ölçü yolu örtüşmesi ve hizalama güveni ölçümü sırada. <!-- olcum-disi: ara deneme, kaynak docs/olcumler/g7-a.json; son.json tam ölçümle güncellenecek -->

**ENGEL (A3):** 4 kaldı. J'entends piyanolu 3→4 ve Alto-Bas 27→28'de yanlış çapalar güçlü tepeli (0,84 ve 0,85); onları düşürmek başka notanın tepesini tanımayı, yani Görev 6'da geri alınan tepe sahibi kuralını gerektiriyor. Kızılcık Bas 17→18 ve 20→21'de ölçü başına 1–3 doğru başlangıç var; kısıtlı zincir sıçramayı kaldıracak kanıt bulamıyor.

**A4, nota bilgili kaynak ayırma.** `NmfAyirma`: notadaki her (parti, perde) için harmonik tarak şablonu; etkinlik yalnız o partinin notalarının beklenen zamanının ±0,4 sn çevresinde (çarpımsal güncellemede sıfır sıfır kalır), KL ıraksaması, 30 yineleme, ünsüz ve gürültü için düz bir bileşen. Her notanın başlangıcı kendi bileşeninin en büyük artışı. İkinci inceltme (`ScoreAligner.nmfIncelt`): aynı anda başlayan partilerde düzeltmeler 80 ms içinde kümelenir, güçleri toplamı en büyük kümenin ortancası çapa olur (grup düşmez); tek partide o partinin kanıtı. Sentetik test: aynı perdeyi farklı zamanlarda söyleyen iki parti ayrı bulunuyor (±30 ms). Gerçek kayıtta tutti ölçümü ve süre (4 dk kayıt için JVM süresi, cihaz ölçeği) sırada: `NMF=1`.

**A5, tempo doğru verisi.** Ölçüt `tempo_dogru_veri_eksik` (K-031): gereken = en çok 150, kısa kayıtta başlangıcı olan notaların %95'i. Bisiklet Bas'ın 55 eksik notası tek tek notayla karşılaştırıldı: 20'si bağ devamı (homr bağı okumuyor; kayıtta atak yok), 35'i başlangıcı olan nota. Aynı perdenin tekrarı için dördüncü yöntem eklendi: hece çukuru (perdenin harmoniklerinde enerji çukuru ve yüksek bantta ünsüz) ile spektral akının 30 ms içinde uyuşması (`scripts/hece_cukuru.py`). Doğrulama: doğru başlangıcı bilinen 117 aynı perdeli notada ortanca 0 ms, %95 88 ms, %88,9'u 50 ms içinde. Yeni doğru başlangıç: Bisiklet Bas 3, Kızılcık Bas 2 (etiketler `testdata-ozel/cikti-g7a/a5/yeni/`).

**ENGEL (A5):** beklenen Bisiklet Bas 74/106 (gereken 101), Kızılcık Bas 132/410 (gereken 150). Kalan notalar legato hece tekrarları ve arka planlı kayıtta öbür partilerin örttüğü notalar; dört yöntemin hiçbiri tek aday vermiyor, görselden de karara bağlanamıyor (G5'te bu notaların çoğu zaten belirsiz kalmıştı).
