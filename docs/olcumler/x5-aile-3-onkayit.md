# X5 aile 3 — KANIT BİRLEŞİMİ (bayrak `r`): ön-kayıt

04.12.2026, ölçümden ÖNCE commit edilir (X5-AILE-ORTAK §1, ANA-TALIMAT-v5 §3 (3)).

## Yöntem

Hızlı pasaj = yazılı süresi < 250 ms olan notalar ve her birinin ±1 komşusu (parti notaları başlangıca göre sıralı).
Pasajdaki her nota için üç bağımsız, **hedefsiz** kestirici notanın çekirdek bölgesinden NOTA DÜZEYİ tek perde verir:

- Çekirdek: [başlangıç + min(60 ms, sürenin %25'i), bitiş] (eser zamanı; (b) ile aynı geçiş kuralı). Zaman eşlemesi ürün
  zinciriyle aynı (yazılı zaman; `a` de açıksa X4 (A) nota başı bükümü, `X5Sinir`).
- **SwiftF0** (ürün zinciri modeli, X2 sesli eşiği 0,2): çekirdekteki sesli kareler, X2 kapısının yabancı dediği kareler
  dışarıda; ≥ 2 kare → medyan. Hedefli karar (HedefliPerde) KULLANILMAZ: ham SwiftF0 izi.
- **YIN** (hedefsiz, `YinDetector`): analiz hızında 1024 örneklik pencere (22 050 Hz'de 46 ms), adım 128 örnek, pencere
  ortası çekirdekte, güven > 0,75 (PitchTracker ile aynı), kapı kareleri dışarıda; ≥ 4 kare → medyan. Medyan süzgeç yok.
  Yalnız pasaj pencerelerinde hesaplanır.
- **Basic Pitch** (nota olasılıkları, `nmp.onnx`; ürünün oktav kanıtıyla aynı sağlayıcı `(t0, t1) → NotaKaniti`):
  çekirdekteki karelerde her yarım sesin ortalama nota olasılığı; MIDI 33–89 (insan sesi aralığı, hedeften bağımsız)
  içinde en büyüğü; ortalaması ≥ B ise o yarım ses. Yalnız pasaj bölgelerinde çalıştırılır (bölge başına bir çağrı).
- Sapma d = (perde − yazılı) · 100 − akort kayması (Scorer'ın kuralıyla aynı: ±6 sn, hedefe ≤ akortKabul ölçümlerin
  medyanı; ölçülen perde hedefe çekilmez, yalnız başvuru kayar).

**Karar (oylama):** en az iki kestirici |d| ≤ E → DOĞRU (yeşil, doğruluk 1); değilse en az iki kestirici |d| > E ve
birbirine ≤ E uzak (aynı yanlış perde) → HATALI (kırmızı, doğruluk 0; |d| ≥ 1000 c ise oktav kodu); değilse GRİ
(değerlendirilemedi, DEG_YOK_BELIRSIZ). Kanıtı olmayan kestirici oy vermez (iki kestiricide uyuşma yine yeter; tek kanıt
gri). Pasaj dışındaki notalar ürün puanlamasıyla aynen kalır. Ölçü ve genel puan nota sonuçlarından yeniden toplanır.

## YASAKLI farkı

- **Y-1** (hedefte ses yoksa ölçmeme): hiçbir kestirici hedefe bakmaz; arama aralığı sabit insan sesi aralığı. Gri yalnız
  kanıtlar çelişince ya da < 2 kanıt varken; "hedefte ses yok" diye gri yok.
- **Y-3 / Y-4** (hedefli kanıtla doğrulama / değiştirme): HedefliPerde kullanılmaz; üç kestirici de kör. Yazılı perde
  yalnız son karşılaştırmada (puanlamanın zaten yaptığı) kullanılır.
- **Y-13** (plato yok / ölçer belirsiz → gri): orada tek ölçerin iç belirsizliği griydi ve değ. yok arttı. Burada gri
  yalnız bağımsız kestiricilerin çelişmesinde; değ. yok ≤ %10 SEÇİM KISITI (aşan ayar seçilemez); değ. yok artırarak
  gelen iyileşme sayılmaz.
- **Y-36** (kare düzeyi puanlama kuralları, kalıntı bekleme): kare kuralı yok; nota düzeyinde tek karar.
- **Y-37** (j: SwiftF0–YIN KARE uyumu, uyuşmayan kare dışlanır): burada (1) NOTA düzeyi oylama (kare değil), (2) üçüncü,
  farklı türde (öğrenilmiş, polifonik) kestirici Basic Pitch, (3) çelişkide gri (j'de eski davranışa dönülüyordu),
  (4) hızlı nota birim merkezine katılmaz: pasaj notasının kararı doğrudan oydan.

## Serbest parametreler (yalnız dev ÇİFT yarıda seçilir; ızgara tek koşuda)

- E (oy eşiği, cent) ∈ {40, 50, 60}
- B (Basic Pitch kanıt eşiği) ∈ {0,20, 0,35}
- zaman ∈ {yazılı (`r`), X4 (A) bükümü (`a,r`)} (iki koşu)

Sabit (seçilmez): pasaj ±1 komşu, 250 ms, çekirdek kuralı, kare alt sınırları (SwiftF0 2, YIN 4), YIN penceresi.

## Seçim kuralı (ana oturum notu: gerçekte bağlayıcı kısıt haksız ceza)

Çift yarıda hızlı nota değ. yok (hatasız sürüm) ≤ %10 olan ayarlar arasından hızlı haksız ceza en düşük olan; 0,3 puan
içinde eşitse hata yakalaması yüksek olan; o da eşitse değ. yok düşük olan. Hiçbir ayar ≤ %10 değilse değ. yok en düşük
olan seçilir ve "tutmadı" yazılır.

## Karar

Seçilen ayar dev TEK yarıda BİR kez, taban (`X5_YONTEM=` boş) ile yan yana. Ölçütler aynen: < 150 ms haksız ≤ %5
(< 100 ms ayrıca), hızlı yakalama ≥ %95, hızlı değ. yok ≤ %10, komşu 3 notada haksız genelden ≤ 1 puan fazla, genel
haksız tabandan gerilemez. Tutarsa ana oturuma gerçek kayıt denetimi komutu verilir (gerçek kazanır); tutmazsa bayrak
kapalı kalır ve YASAKLI'ya yazılır. Ek rapor: kestiricilerin tek başına nota düzeyi doğrulukları, kanıt oranları ve ikili
uyuşmazlık oranları.

---

## Sonuç (ön-kayıttan SONRA eklendi; veri `x5-aile-3-sonuc.json`)

**Çift yarı ızgarası (10 parça, 685 hızlı nota):** hızlı değ. yok bütün 12 ayarda %31,5–38,1 (kısıt ≤ %10 hiçbirinde
tutmadı). r: E40–60 × B0,20 → haksız %5,1, değ. yok %31,5–31,8, yakalama %94,2; B0,35 → haksız %3,2–3,3, değ. yok
%37,1–37,5, yakalama %96,7. a,r: haksız %2,8–5,6, değ. yok %32,4–38,1. Kural gereği değ. yok en düşük olan seçildi:
**r, E60, B0,20** (değ. yok %31,5) → "tutmadı".

**Tek yarı kararı (30 parça; taban = X5_YONTEM boş):**

| Ölçüt | Taban | r (E60 B0,20) | Hedef | Durum |
|---|---|---|---|---|
| hızlı haksız (değ. yok) | %0,3 (%14,0) | %5,6 (%30,7) | — | gerileme |
| < 100 ms haksız (değ. yok) | %0,0 (%14,0) | %15,7 (%51,1) | ≤ %5 | tutmadı |
| 100–150 ms haksız (değ. yok) | %0,0 (%13,0) | %6,4 (%32,2) | ≤ %5 | tutmadı |
| hızlı yakalama (değ. yok) | %14,1 (%12,6) | %98,2 (%26,9) | ≥ %95 | sayılmaz: değ. yok arttı |
| hızlı değ. yok | %14,0 | %30,7 | ≤ %10 | tutmadı |
| genel haksız (değ. yok) | %0,2 (%13,9) | %3,4 (%24,2) | gerilemez | tutmadı |
| komşu tüm − genel | +0,0 | +0,0 | ≤ 1 puan | tuttu (genel zaten %3,4) |
| hatalı hızlının komşusu hatalı / hatasız | %1,9 / %0,1 | %3,8 / %3,8 | — | — |

**Kestiriciler tek başına (tek yarı, hızlı nota, E60):** kanıt oranı / doğru perde (hatasız) / doğru perde (hatalı):
SwiftF0 %80,5 / %91,2 / %87,9; YIN %65,4 / %76,2 / %73,0; Basic Pitch %87,2 / %85,5 / %84,8. İkili uyuşmazlık
(hatasız): SwiftF0–YIN %23,7, SwiftF0–BP %15,8, YIN–BP %23,9. Oy (hatasız): doğru %65,4, hatalı %3,9, gri %30,7.

Kök: hızlı notada üç kestiricinin her biri tek başına %9–24 yanılıyor ve kanıt bulamıyor (%13–35); uyuşmazlık %16–24.
Çelişki gri olunca değ. yok üç katına çıkıyor; iki kestiricinin AYNI yanlış perdede uyuşması (%3,9) haksızı tabanın
(%0,3) 18 katına çıkarıyor (hatalar bağımsız değil). Bayrak r kapalı kalır.
