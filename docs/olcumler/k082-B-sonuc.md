# K-082 yöntem B sonucu: müzikal zaman penceresi (07.12.2026)

Ön-kayıt: `docs/olcumler/k082-B-onkayit.md` (commit de4c97c; Ek 1 ölçüm düzeltmesi 13243f3: `planliKesin`). Kod: `ZamanPenceresi.kt`,
bayrak `ScoringSettings.zamanPenceresi` (varsayılan `null` = kapalı, bit bit aynı). Ölçüm: `K082BOlcumTest` (K082B=insan|gercek),
özet `scripts/k082b_ozet.py`. Dökümler scratchpad'de (git dışı).

**Karar: B tutmadı (Y-180).** Seçim kuralında (§5) uygun aday yok: haksız kırmızı her adayda düştü, ama toplam yakalama ve
A2 0,5 puan sınırını aştı, eksik nota kırmızısı düştü. Seçilen varyant olmadığı için dışarıda tutulan yarı KULLANILMADI
(yöntem başına tek hakkı korunuyor); test kümesine dokunulmadı.

## Eğitim (insan-dogrusu-v1, 110 kayıt; oran, parantezde n)

| Satır | taban | B1 | B2 | B3 | B4 |
|---|---|---|---|---|---|
| Haksız kırmızı Soprano | %4,8 | %4,3 | %4,1 | %3,9 | %4,0 |
| Haksız kırmızı Alto | **%6,3** | %4,4 | %3,9 | %4,1 | %3,8 |
| Haksız kırmızı Tenor | %1,3 | %0,9 | %0,9 | %0,9 | %0,9 |
| Haksız kırmızı Bas | **%5,1** | %3,5 | %3,5 | %3,5 | %3,5 |
| Haksız kırmızı toplam (2 962) | %5,3 | %4,0 | %3,7 | %3,7 | %3,6 |
| Gri (temiz, toplam; S / A / T / B) | %10,4 (14,6 / 7,8 / 4,5 / 9,8) | %10,4 | %10,4 | %10,5 | %10,5 |
| A2 hata (≥ 80 c) yakalama | %98,5 (329) | %97,2 | %96,2 | %97,2 | %96,2 |
| Toplam yakalama (hata + oktav) | %98,6 (433) | %97,6 | %96,9 | %97,6 | %96,9 |
| Yarım ses / oktav yakalama | %96,2 / %99,0 | %95,1 / %99,0 | %94,1 / %99,0 | %95,1 / %99,0 | %94,1 / %99,0 |
| Gri (hatalı eşte hatalı nota) | %23,9 | %26,0 | %27,0 | %27,0 | %27,3 |
| Eksik nota kırmızı / gri (135) | %31,9 / %66,7 | %27,4 / %70,4 | %25,2 / %71,9 | %25,9 / %71,1 | %23,0 / %73,3 |
| Fazla: ev sahibi kırmızı (82) / boşluktakinin notaya taşınan payı (14) | %2,4 / %64,3 | %3,7 / %70,1 | %3,7 / %68,8 | %4,9 / %68,8 | %3,7 / %68,8 |
| Hızlı (< 150 ms) haksız / gri | %0,0 / %11,6 | %0,0 / %7,0 | %0,0 / %7,0 | %0,0 / %7,0 | %0,0 / %7,0 |

## Gerçek 5 kayıt (ayrı satır; seçimde kullanılmadı)

| Satır | taban | B1 | B2 | B3 | B4 |
|---|---|---|---|---|---|
| Haksız kırmızı S / A / Bas / S/T\* | 3,9 / 1,6 / **6,9** / 4,2 | 1,5 / 0,4 / 7,2 / 3,9 | 1,2 / 0,4 / 7,7 / 3,5 | 1,2 / 0,4 / 7,4 / 3,2 | 1,2 / 0,4 / 7,7 / 3,5 |
| Haksız kırmızı toplam (1 268) | %4,5 | %3,6 | %3,6 | %3,5 | %3,6 |
| Gri toplam (Bas) | %5,5 (%12,3) | aynı | aynı | aynı | aynı |
| Gerçek hata (KAYIT_SAPMASI) kırmızı | 14/30 | 13/30 | 11/30 | 9/30 | 12/30 |
| Hızlı haksız / gri (132) | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 |

Gerçek kümede Bas kötüleşiyor ve gerçek hata kırmızısı düşüyor; gerçek ile sentetik aynı yönde: B ürüne alınmaz.

## Kök neden (eğitim, B1'de kırmızıdan çıkan 24 hatalı nota)

- 15'i gri (`DEG_YOK_ARKAPLAN`): sınır kayınca kapının güvenilmeyen geçiş kareleri notanın penceresine giriyor.
- 9'u yeşil/sarı: basamaklı melodide yarım/tam ses kaymış söyleyişte DP, notaya komşunun karelerini veriyor (komşunun kaymış
  perdesi bu notanın hedefine denk). enAzPay 0,5 ortancayı korumuyor. Örnek: bwv393 Soprano, 5 nota yarım ses pes: −85 c → −25 c.
  Hedefe bakan hizalama hatayı gizliyor (Y-1'in ruhuna aykırı).
- Eksik notadaki taban kırmızısının bir kısmı da komşu karelerinin taşmasından geliyordu; B bunları griye çeviriyor.

## Sonraki deneme için (yeni ön-kayıt gerekir)

Sınır hedefsiz bulunmalı: söylenen perde eğrisinin değişim noktaları (hedef perde kullanılmadan), ±Δ içinde yazılı sınıra
eşlenir; kare yeniden atanırken hedefe uyum ölçütü kullanılmaz. Kapının güvenilmeyen kareleri sınır kaydırmada sayılmaz.
