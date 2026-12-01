# Gerçek eserlerle test sonuçları

Bu dosya `scripts/gercek_olcum.py` tarafından yazılır. Eserler telifli olduğu için repoda yalnızca **sayılar ve dosya adları** bulunur; PDF'ler, doğru notalar ve okunan çıktılar `testdata-ozel/` altında, git dışındadır.

**Ölçütler:** *Koro doğruluğu*: doğru notası hazırlanmış ölçülerde, her koro partisinin perde dizisi benzerliği (2·LCS/(|a|+|b|)), elle düzeltmeden önce. *Fazla ses partisi*: doğru notada karşılığı olmayan okunan ses partisi (piyano ya da bölünmüş porte); hedef 0. *Parti eşleme*: doğru partinin ölçülerinden kaçında okunan karşılığı en çok o partinin notalarına benziyor; hedef %100.

## Son ölçüm: A3: ek porte sürekliliği (2026-11-30 18:06)

| Eser | Tür | Sayfa | Doğru nota | Koro doğruluğu | Partiler | Fazla ses partisi | Eşlik partisi | Parti eşleme | Sayfa başı süre |
|---|---|---|---|---|---|---|---|---|---|
| Bisiklet_SSATB | koro | 12 | 1-16 | %99.3 | S 100, MS 97, A 100, T 100, B 100 | 0 | 0 | %98.7 | 3.4 sn |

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

## Ses envanteri

Kayıtlar `testdata-ozel/ses/` altında, git dışında. Eşleştirme dosya adına değil içeriğe göre: her kayıt bütün eserlerle (bütün partiler, yalnız sesler, tek parti ve parti çiftleri) eşlenir, en düşük maliyetli eser seçilir. *Maliyet*: 0 tam uyum; parantezde ikinci en iyi eser. *Notada olmayan ses*: kayıtta duyulup o anda notadaki hiçbir partinin açıklamadığı seslerin payı; %12 ve üstü başka bir düzenleme olabileceğini gösterir. *Ölçü yolu*: kaydın notada izlediği ölçüler (tekrarlar dâhil).

| Kayıt | Süre | Örnekleme | Eser | Maliyet (ikinci) | Tür | Partiler | Ton farkı | Ölçü yolu | Tempo (♩/dk) | Tempo değişimleri | Notada olmayan ses |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Bisiklet_Alto_C_al_s_ma.wav | 138 sn | 32000 Hz, 2 kanal | Bisiklet_SSATB | 0.118 (0.350) | tutti, bir parti öne çıkarılmış | Alto · 3. porte | aynı | 7–77 | 131 | 7–7 yavaşlama ×0.71; 14–14 hızlanma ×1.24; 30–30 fermata/duraklama ×0.60; 31–31 hızlanma ×1.38; +15 | %1 |
| Bisiklet_Bass_yeni.wav | 161 sn | 32000 Hz, 2 kanal | Bisiklet_SSATB | 0.047 (0.200) | tek parti | Bas · 5. porte | aynı | 1–75 | 119 | 1–6 yavaşlama ×0.51; 8–9 hızlanma ×1.51; 11–11 yavaşlama ×0.78; 12–12 hızlanma ×1.51; +23 | %2 |
| Bisiklet_Mezzo_C_al_s_ma.wav | 138 sn | 32000 Hz, 2 kanal | Bisiklet_SSATB | 0.143 (0.304) | tutti, bir parti öne çıkarılmış | Mezzosoprano · 2. porte | aynı | 7–77 | 127 | 7–7 fermata/duraklama ×0.53; 12–12 hızlanma ×1.36; 14–14 hızlanma ×1.25; 16–16 hızlanma ×1.22; +16 | %1 |
| Bisiklet_Soprano_C_al_s_ma.wav | 138 sn | 32000 Hz, 2 kanal | Bisiklet_SSATB | 0.136 (0.299) | tutti, bir parti öne çıkarılmış | Soprano · 1. porte | aynı | 7–77 | 127 | 7–7 yavaşlama ×0.73; 10–10 yavaşlama ×0.82; 11–11 hızlanma ×1.41; 13–14 hızlanma ×1.22; +21 | %0 |
| J_etends_le_moulin_-_Alto_Bas.m4a | 130 sn | 48000 Hz, 1 kanal | jentends_le_moulin | 0.212 (0.406) | birkaç parti | 2. porte, 3. porte | aynı | 1–6, 10–29, 57–83, 57–97 | 100 | 2–3 yavaşlama ×0.71; 5–5 yavaşlama ×0.71; 11–12 yavaşlama ×0.63; 13–13 hızlanma ×1.31; +12 | %15 |
| Jentends_le_moulin_soprano-tenor.m4a | 130 sn | 48000 Hz, 1 kanal | jentends_le_moulin | 0.247 (0.414) | tek parti | 2. porte | aynı | 9–17, 10–44, 72–90, 63–95, 32–34 | 104 | 11–11 yavaşlama ×0.69; 12–12 hızlanma ×1.27; 14–14 hızlanma ×1.59; 15–15 yavaşlama ×0.65; +20 | %19 |
| K_z_lc_k_-_Alto.m4a | 134 sn | 48000 Hz, 1 kanal | k_z_lc_klar_oldu_mu_1 | 0.217 (0.338) | tek parti | Alto · 2. porte | aynı | 1–13, 6–18, 14–18, 6–13, 6–18, 14–16, 20–23, 1 | 137 | 1–5 yavaşlama ×0.60; 8–8 hızlanma ×1.16; 12–12 hızlanma ×1.16; 6–6 hızlanma ×1.18; +5 | %8 |
| K_z_lc_k_-_Soprano.m4a | 133 sn | 48000 Hz, 1 kanal | k_z_lc_klar_oldu_mu_1 | 0.209 (0.365) | tek parti | Soprano · 1. porte | aynı | 1–4, 3–13, 6–18, 14–18, 6–13, 6–18, 14–17, 21–25, 18 | 142 | 5–6 yavaşlama ×0.72; 8–8 hızlanma ×1.15; 18–18 yavaşlama ×0.84; 8–8 hızlanma ×1.15; +4 | %3 |
| K_z_lc_klar_Bass_F_rat.mp3 | 125 sn | 48000 Hz, 2 kanal | k_z_lc_klar_oldu_mu_1 | 0.311 (0.453) | tek parti | Bas · 4. porte | aynı | 1–4, 1–3, 5–13, 6–17, 13–17, 6–13, 6–23, 4–5 | 148 | 6–6 hızlanma ×1.19; 6–6 fermata/duraklama ×0.53; 8–8 hızlanma ×1.23; 8–8 hızlanma ×1.18; +4 | %5 |
| jentends_le_moulin.mp3 | 132 sn | 44100 Hz, 2 kanal | jentends_le_moulin | 0.159 (0.342) | parti + piyano | 2. porte, 3. porte, Piyano · sağ el, Piyano · sol el | aynı | 1–95 | 95 | 5–5 yavaşlama ×0.83; 6–11 hızlanma ×1.71; 13–13 hızlanma ×1.31; 15–15 hızlanma ×1.15; +14 | %25 |

## Kayıtla ölçümler (Ek görev 3 §2)

**a) Eserin tamamında kayıtla uyum.** Partinin bulunduğu kayıtlarda duyulmayan (düzeltme ekranında kırmızı) nota oranı; doğru notası olmayan ölçüler dâhil, kaydın kapsadığı bütün notalar. Partinin yalnız başka partilerin çalışma kaydında arkada duyulduğu durumlarda (ör. Bisiklet tenor) oran yüksek çıkar; bu OMR hatası değildir. Kızılcıklar'da kırmızı notaların hepsi sayfada tek tek incelendi: nota sayfayla aynı, kayıtta farklı söylenmiş ya da zayıf duyuluyor (OMR hatası yok). Bisiklet 17–32'de kırmızı işaretlenen iki nota gerçek OMR hatasıydı (31. ölçü MS ve A: bağla uzayan natürel nota diyezli okundu).

| Eser | Kayıt sayısı | Parti: duyulmayan oran (kapsanan nota) |
|---|---|---|
| Bisiklet_SSATB | 4 | Soprano · 1. porte %3.2 (125), Mezzosoprano · 2. porte %2.6 (114), Alto · 3. porte %3.3 (122), Tenor · 4. porte %22.7 (207), Bas · 5. porte %0.8 (128) |
| jentends_le_moulin | 3 | 2. porte %9.1 (296), 3. porte %12.1 (322) |
| k_z_lc_klar_oldu_mu_1 | 3 | Soprano · 1. porte %19.1 (136), Alto · 2. porte %5.6 (90), Bas · 4. porte %19.0 (142) |

**b) Elle düzeltme yükü.** "Eser Hazırla" akışı başsız: PDF → OMR → kayıtla eşleme → öneriler. Doğru notanın kapsadığı ölçülerde okunan her nota doğru notayla karşılaştırılır. *Tek dokunuş*: uygulamanın önerisi doğru perde; *otomatik*: kayıt bütün partiyi oktav kaydırarak düzeltti; *elle*: öneri yok/yanlış, eksik ya da fazla nota. Hedef: elle ≤ %1.

| Eser | Doğru nota ölçüleri | Nota | Doğru okunan | Tek dokunuş | Otomatik | Elle | Elle oranı |
|---|---|---|---|---|---|---|---|
| Bisiklet_SSATB | 1-32 | 316 | 313 | 0 | 0 | 3 | %0.95 |
| jentends_le_moulin | 1-20,86-97 | 202 | 202 | 0 | 0 | 0 | %0.00 |
| k_z_lc_klar_oldu_mu_1 | 1-26 | 517 | 517 | 0 | 0 | 0 | %0.00 |
