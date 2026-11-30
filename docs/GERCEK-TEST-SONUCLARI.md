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
