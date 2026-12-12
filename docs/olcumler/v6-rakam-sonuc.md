# v6 sonuç: yazı okuyucusuz rakam tanıma ile tempo işareti, ikinci parça (K-095; ön-kayıt `v6-rakam-onkayit.md`)

Tarih 11.12.2026, dal `k095-v6-rakam-tanima`. Ölçüm: `NotaOkumaKulliyatTest` (NOTA_TEMPO=R1…R3 birleşik, R1Y…R3Y
Tesseract'sız; söz yok) + `scripts/v43_olc.py --taban T0`. Külliyat, çizim ve homr önbelleği K-094 ile aynı.

## Karar

- **Birleşik yol (T7 Tesseract okuması + kendi rakam tanıyıcı): hedef TUTTU.** Seçilen R3: eğitim %95,56 / %0, dış
  %91,89 / %2,70 (≥ %90 ve ≤ %5, iki yarıda ayrı). İlk kez iki yarıda da hedefin üstünde.
- **Tesseract'sız yol (yalnız kendi tanıyıcı; telefon için gereken): hedef TUTMADI → ENGEL (dar).** R3Y eğitim
  %95,56 / %0, dış %89,19 / %2,70: dışta 1 işaret eksik (33/37; 34 gerekirdi). 3 yöntem kullanıldı.
- Bayraklar (`TempoIsaretOkuyucu.rakamTanici`, `sozcukSablon`, `TempoRakamTanici.bulanikSigma`) varsayılan kapalı;
  `IsTurleri` / uygulama bağlaması değişmedi. Telefona bağlama Ekrem kararı; Tesseract'sız yol hedefi tutmadığı için
  bu işte önerilmiyor.

## Sayılar (M-T)

| Yöntem | Eğitim birleşik | Eğitim Tesseract'sız | Dış birleşik | Dış Tesseract'sız |
|---|---|---|---|---|
| T7 (taban, K-094) | %88,89 / %0 (40/45) | – | %81,08 / %2,70 (30/37) | – |
| R1 rakam şablonları | %93,33 / %0 (42/45) | %68,89 / %0 (31/45) | %91,89 / %0 (34/37) | %83,78 / %0 (31/37) |
| R2 = R1 + sözcük şablonları | %93,33 / %0 (42/45) | %84,44 / %0 (38/45) | %91,89 / %0 (34/37) | %89,19 / %0 (33/37) |
| R3 = R2 + bulanık kopyalar | **%95,56 / %0** (43/45) | **%95,56 / %0** (43/45) | **%91,89 / %2,70** (34/37; 1 uydurma) | **%89,19 / %2,70** (33/37; 1 uydurma) |

Biçim: okuma / yanlış. Değerlendirilemedi: eğitim %4,26 (2/47), dış %11,90 (5/42), bütün koşularda aynı (okunamayan
parça 2 / 4, K-094 ile aynı). Kalma şartı (eğitim): R1, R2, R3 her biri tuttu.

Bilgi (hedef değil), Tesseract'sız yolda yalnız sayılı işaretler: R1Y/R2Y eğitim %81,58 (31/38), dış %88,57 (31/35);
R3Y eğitim %94,74 (36/38) / %0, dış %88,57 (31/35) / %2,86. T7 aynı alt kümede eğitim %86,84, dış %80,00 / %2,86.

**Gerileme:** nota özeti (bütün hatların [ölçü, midi] dizisi) her koşuda T0 ile aynı, iki yarıda da (`v43_olc.py
--taban`, farklı parça 0) → nota doğruluğu, parti, bağ ve form değişmedi. Test kümesi koşulmadı. Bir koşu (36 parça,
homr önbellekli) R1Y–R3Y 8–9 sn; tanıyıcı Tesseract çağırmaz.

## Tanıyıcı (özet)

`TempoRakamTanici` (saf Kotlin, yalnız `kotlin.math`; ağ ve yeni bağımlılık yok): bant u = 14 px'e ölçeklenir,
yerel kâğıt düzeyine göre mürekkep haritası, bağlı bileşenlerden yazı satırı adayları; satırda "=" şablonu, sağında
eş aralıklı 2–3 rakam (Pearson benzerliği), solunda ♩ ve bitişik sözcük (ölçü ataması için işaretin başı); R2'de
"rit." / "rall." / "a tempo" sözcük şablonları; R3'te rakam, "=" ve ♩ şablonlarının Gauss bulanık kopyaları
(σ 0 / 1 / 1,8). Şablonlar (`TempoSablonlari.kt`, 15 işaret + 3 aralık) `scripts/v6_rakam_sablon.py` ile Verovio'nun
külliyatla aynı yolla çizdiği el yapımı bir MusicXML'den üretildi; külliyat görüntülerinden ve test kümesinden hiçbir
şey alınmadı.

## Kalan kaçaklar

- Eğitim (R3, 2): bwv197.5 (540 px sayfa, bant yanlış sisteme düşüyor; K-094 sınıf A), pro-02137 ölçü 1 (OMR yanlış
  üst porte; sınıf E). İkisi de bant/porte bulma, tanıyıcı değil.
- Dış (R3Y, 4; yalnız tek koşunun çıktısından, dışta tanı koşusu yapılmadı): bach-bwv339 ve pro-02067 (telefon
  fotoğrafı; okuma yok), pro-02152 (düşük çözünürlük; okuma yok), pro-02119 ("Andante ♩=71" doğru okundu ama ölçü 3'e
  yerleşti → 1 kaçak + 1 uydurma). Son kaçağı R2Y doğru yerleştirmişti: R3'te ♩ eşiği rakam eşiğine bağlı (0,65)
  olduğu için ♩ bulunamayınca işaretin başı "Andante"ya uzamadı. Birleşik R3'te aynı yerleştirme hatası tek yanlış.

## Sınırlar ve açık işler

- Şablonlar külliyatın tek metin yazı tipinden (librsvg'nin seçtiği serif) ve tek ♩ çiziminden (`svg_duzelt`'in
  DejaVu Sans karşılığı). Gerçek basılı notalarda başka yazı tipleriyle genelleme ölçülmedi; ürüne bağlamadan önce
  gerçek sayfalarla (NOTA_GERCEK) sınanmalı.
- Tesseract'sız yolu hedefe taşımak için sonraki deneme farkı: (1) işaretin başını ♩ eşiğinden bağımsız bulmak (dış
  uydurmanın kökü; R2 bu işareti doğru yerleştiriyordu), (2) telefon fotoğrafı ve düşük çözünürlükte hiç okuma
  çıkmayan 3 işaretin eğitimdeki benzerleriyle tanısı (dışta tanı yapılmadı; olası kök: telefonda yazının eğimi/makası,
  şablonlar düz), (3) bant/porte bulma (bwv197.5, pro-02137). Ölçek araması
  eğitim dökümünde sahte okumayı artırdı (Y-147).
- Sözlü terimler ("Andante" …) Tesseract'sız yolda okunmuyor; M-T'de sayılı işaretin parçası oldukları için hedefi
  etkilemiyorlar, ama sözlü-yalnız işaretli eserlerde gerekir.
