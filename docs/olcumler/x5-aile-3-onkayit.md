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
