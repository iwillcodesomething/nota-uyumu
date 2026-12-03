# Devir notu

Oturum bitiminde güncellenir (CLAUDE.md "Oturum bitişi"). Biçim: YOL-HARITASI Bölüm A.3. Son güncelleme: 03.12.2026 16:50 (İstanbul).

## Şu an ne yapılıyor

- Etkin görev: **v4.1 = EK3 + EK2 + Görev 7 + Ek 1** (K-036, K-038). EK3 (`docs/gorevler/GOREV-v4-EK3.md`) E3'ün yerini aldı.
- **Sıra:** **X0 → X1 → X2 (E3'ü kapsar, DoD'u daraltılmaz) → X3 (dört partinin hepsi bölünebilir: S1/S2, A1/A2,
  T1/T2, B1/B2; aynı kod, her parti için ayrı test) → X4 → E4**, sonra v4.1'in kalanı → v4.2 → v4.3. E4 dosyaları ayrı
  olduğu için ayrı alt ajanda paralel yürüyebilir.
- **Bitti (bu dalda, push edildi):** E1 (fuzz 10 000 girdi: çökme 0), E2 (kısmen; sentetik test kümesinde çok partili
  %85,0 ve ikili %87,5 hedef altı → X4(C)'de kapanacak), G7 Ek 1 §1 faktöriyel (seçim 001: yalnız kontur denetimi,
  varsayılan açık), Ek 1 §2 külliyat altyapısı, G7 §4 (puan rengi, roller, OMR sayfa sayfa, K-035 geri alma, APK bütçesi),
  hafıza sistemi (docs/hafiza/), v4 sürüm adı. Son önizleme: **v4.1.0-deneme.271** (E1 + E2; §4 henüz önizlemede değil).
- Şu an çalışan alt ajan yok; ölçüm kuyruğu boş ve çalıştırıcı durduruldu. Yeni iş başlatılmadı (Ekrem'in talimatı).

## Açık hipotezler

- X2: alakasız sesler YIN'in arka plan perdesine kilitlenmesinden ve ses etkinliği tespitinin gevşekliğinden puana giriyor
  (doğrulanmadı; X2.1 teşhisi zorunlu, kare kare yol tablosu PROGRESS'e).
- Kızılcık Bas haksız ceza (%7,0) ve değerlendirilemeyen (%10,6) büyük ölçüde arka plandaki öbür partilerden; X2'nin
  kişisel ses imzası ve X4'ün nota bilgili ayırması bunu düşürebilir. E2'nin T1'e etkisi 0 çıktı (önce = sonra %7,0).
- Kontur denetimi kısa birimde haksız cezayı düşürüyor (11/14 → 4/13) ama **yakalamayı da düşürüyor**: kısa birime eklenen
  ±100/±200 hataların F-c kapalıyken 4/4'ü, F-c açıkken 28'in yalnız 15'i (%53,6) yakalandı (kuyruk #12). Hedef ≥ %95;
  kontur eşikleri (50/80 c) ve komşu seçimi yeniden ele alınmalı, gerekirse F-c YASAKLI'ya.

## Sıradaki 3 adım

1. **X0** (en fazla 2 saat): sonuç ekranına "Bu sonuç yanlış" (hazırlayan modu / geliştirici yardımı), yerel hata paketi
   (açık onayla ham kayıt, analiz, eser/parti, ayarlar, sürüm, not), `scripts/hata_paketi_ac.sh` → `testdata-ozel/saha/`.
2. **X1** (1 saat): her kaydın kendi silme düğmesi, ayrı adlı toplu silme, onay + 10 sn Geri al, ilerleme verisi korunur;
   Android ve web testleri (tek, toplu, geri alma, süreç ölümü). X0 + X1 → önizleme `v4.1.0-deneme.N` + 6 satır rapor.
3. **X2** (10–14 saat): önce X2.1 teşhis, sonra X2.2 ses imzası, X2.3 sağlam perde (RMVPE/FCPE/CREPE/SwiftF0/PESTO vs YIN),
   X2.4 E3 maddeleri, X2.5 külliyat. E4'ü aynı anda ayrı alt ajanda başlat.

## Takvim (İstanbul saati; kullanım limiti duraklamaları dahil, günde bir ~5 sa 15 dk duraklama varsayıldı)

| İş | Ajan saati | Başlangıç | Tahmini bitiş |
|---|---|---|---|
| X0 + X1 (iki alt ajan paralel) | 2–3 | yeni oturum açılınca | +3 sa → önizleme |
| E4 (ayrı alt ajan, paralel) | 4–5 | X0/X1 ile birlikte | X2 sürerken biter |
| X2 (E3 dahil) | 10–14 | X1'den sonra | 4 Aralık akşamı – 5 Aralık sabahı |
| X3 (dört parti; (a)(b) X2 ile paralel, (c) X4'ü bekler) | 8–10 | X2 ortasında | 5 Aralık |
| X4 (A, B, C) | 12–18 | X2'den sonra | 6 Aralık akşamı |
| v4.1'in kalanı (A3–A5 yamaları, A1/A2 yeniden ölçüm, test kümesi bir kez, tam ölçüm, PR, v4.N) | 6–8 | X4'ten sonra | 7 Aralık |
| v4.2 (Görev 7 §5–6) | 16–20 | | 8–9 Aralık |
| v4.3 (Görev 7 §7) | 8–10 | | 10 Aralık |

## Dikkat

- **Birleştirilmemiş iş:** G7 A3–A5 alt ajanının 5 commit'i (yerel hizalama, nota bilgili NMF, hece çukuru, K-031)
  `docs/hafiza/devir-yamalari/g7-a3-a5/*.patch` olarak saklandı (dal yalnız eski kapta vardı). Uygulama:
  `git am docs/hafiza/devir-yamalari/g7-a3-a5/*.patch`; GercekPuanTest.kt ve olcum_topla.py'de çakışma beklenir. Ölçümleri
  yeniden koşulacak.
- **Yeniden koşulacak ölçümler:** kuyruk #13 külliyat üretimi başarısız (`kulliyat_uret.py`: `TypeError: cannot unpack
  non-iterable NoneType` bir işçide; music21 seyrek çekimi ya da bir parça üreticisi None döndürüyor) → #14 dev ölçümü
  bu yüzden geçersiz. #7 OMR 24 sayfa bellek ölçümü makine meşgulken alındı (süre geçersiz; bellek sayısı tek sürece ait).
- OMR belleği 544 MB (hedef ≤ 300 MB) **gerekçeli ENGEL olarak kabul** (K-038). Kızılcık Bas haksız ceza ve hata
  yakalama X2 ve X4'ten sonra yeniden ölçülür; ENGEL ancak o zaman yazılır.
- Ölçümler `SKOR_DIZIN=skor-g3j` ister (eski `cikti/skor` önbelleği bozuk eşleme verir).
- `./gradlew --stop` asla; ağır ölçüm yalnız kuyruktan (`python3 scripts/olcum_kuyrugu.py calistir` ana kopyadan, tek).
  Kuyruk PROGRESS.md'deki bloğu her işte yazar; commit'e dahil et.
- Gönderim ana kopyadan (pre-push kancası jvmTest + jsTest; geçici worktree'de homr modelleri olmadığından 2 test düşer).
- testdata-ozel asla commit edilmez; test kümesi kilometre taşı başına bir kez (`kulliyat_olc.py --kume test`).
- Model eklenebilir (K-037): lisans (AGPL uyumu), cihazda süre ve bellek ölçülüp yazılır; model APK içinde gelir.

## Ekrem'den beklenen

- deneme.271'i telefonda deneme (E1: alakasız dosya; E2: bas kaydı) ve X0 çıkınca "Bu sonuç yanlış" paketlerini
  WhatsApp/Drive ile gönderme (testdata-ozel/saha/'ya konur, commit edilmez).
- Varsa Tenor 1 / Tenor 2 (ya da S1/S2, A1/A2, B1/B2) ayrı kayıtları (X3 için).
- Bekleyen karar yok.
