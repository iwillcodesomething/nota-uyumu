# Nota Uyumu — ajan için başlangıç

Koro çalışma uygulaması (Android Compose + web TS/Vite + ortak Kotlin çekirdeği). Ekrem ürün sahibidir; raporlar Türkçe.

## Etkin görev

- **KORO SÜRÜMÜ (12.12.2026, K-106…K-111):** Bitti tanımı ve durumu `docs/DURUM.md`, analiz `docs/DURUM-ANALIZI.md`.
  Kabul düzeneği `PuanlamaKabulTest` her PR'da; S25+ denemesi `docs/S25-DENEME.md`.
- **EN ÖNCE (K-082): "Doğru söyleyen insanı hatalı gösterme"**: `docs/gorevler/GOREV-INSAN-DOGRUSU.md`. Bütün işlerin
  önünde; v5.0 buna bağlı. v4.2/v4.3 alt ajanlarda sürebilir.
- **v4.1 = EK3 + EK2 + Görev 7 + Ek 1 + X5 hızlı notalar** (K-036, K-038, K-050): `docs/gorevler/GOREV-v4-EK3.md`, `docs/gorevler/GOREV-v4-EK2.md`,
  `docs/GOREV-7.md`, `docs/GOREV-7-EK1.md`. E1, E2 bitti; E3, EK3 X2'nin parçası.
- **Sıra:** X0 → X1 → X2 (E3 dahil) → X3 (dört partinin hepsi bölünebilir) → X4 → E4 (paralel olabilir), sonra Görev 7'nin kalanı.
- Sürüm adları (K-078): önizleme `v5.0.0-deneme.N` (bütün deneme dalları), sürüm `v4.N` (main; v4.416 olduğu gibi).
- **Sonraki tema v5 — Kontrol** (K-049): `docs/gorevler/GOREV-v5-KONTROL.md`; v5-kontrol iş dalına birleşti (tek dal).
  Sıra v4.1 → v4.2 → v4.3 → v5; yalnız F0 araştırması paralel.
- Durum: `PROGRESS.md` (DoD tablosu `scripts/durum_tablosu.py` üretir). Devir: `docs/hafiza/DEVIR.md`.

## Hafıza (`docs/hafiza/`)

| Belge | İçerik |
|---|---|
| `KURALLAR.md` | Kalıcı ürün ilkeleri (R-1…) |
| `KARARLAR.md` | Kararlar (K-001…); yeni karar buraya, numarayla |
| `YASAKLI-YONTEMLER.md` | Ölçümle denenip geri alınanlar (Y-1…); tekrar denemeden önce farkı yaz |
| `METRIKLER.md` | Ölçüt kimlikleri ve hedefleri (M-…) |
| `SOZLUK.md` | Terimler |
| `OGRENILENLER.md` | Süreç ve ortam dersleri |
| `MIMARI.md` | Modüller ve dosyaların yeri |
| `DEVIR.md` | Son özet, karar bekleyenler, açık işler, dikkat, takvim (kısa; eskiler `arsiv/`) |
| `DIZIN-*.md` | KARARLAR, YASAKLI, PROGRESS için numara + tek satır (`scripts/hafiza_dizin.py` üretir) |

## Kritik kurallar

1. 0 TL; uygulama hiçbir ağ çağrısı yapmaz, dış API yok (R-1).
2. Telif: gerçek eser/kayıt/görüntü ve `testdata-ozel/` asla commit edilmez.
3. Ölçmeden iddia yok; ölçüt gevşetilmez; iyileştirmeyen değişiklik geri alınır ve YASAKLI-YONTEMLER'e yazılır.
   Her puan/yakalama sonucunun yanında "değerlendirilemedi" oranı verilir; o oranı yükselterek gelen iyileşme sayılmaz.
4. Birim test beklentisi değişirse commit mesajında hangi test ve neden; test gevşetilerek geçirilmez.
5. main'e doğrudan push yok; değişiklik PR ile (uyum + testler yeşilse kendin birleştir). Dal: `ccr-c625953d-t56843`.
6. Ağır ölçümler yalnız kuyruktan: `python3 scripts/olcum_kuyrugu.py ekle ...` (çalıştırıcı ana oturumda, tek).
   `./gradlew --stop` asla; aynı worktree'de iki Gradle aynı anda koşmaz.
7. Alt ajan aynı anda en fazla 2 (Ekrem 07.12, limit tasarrufu); alt ajanlar yalnız kod ve hızlı test çalıştırır.
   Birleşmiş dallar ve worktree'leri silinir. Uzun çıktı ve ölçüm tabloları bağlama dökülmez (dosyaya yazılır).
8. Commit'te model kimliği yok; Co-Authored-By ve Claude-Session satırları eklenir.

## Oturum başlangıcı (protokol)

1. YALNIZ bu dosya + `docs/hafiza/DEVIR.md`'nin üstü (özet, açık işler) + etkin görev dosyası okunur (alt ajanlar da).
   Geri kalanı ihtiyaç hâlinde ilgili bölüm: önce `docs/hafiza/DIZIN-KARARLAR.md`, `DIZIN-YASAKLI.md`,
   `DIZIN-PROGRESS.md` (numara + tek satır), tam metin grep ile. Eski devirler `docs/hafiza/arsiv/`.
2. `python3 scripts/olcum_kuyrugu.py durum` ile kuyruğu gör.
3. Yeni bir yönteme başlamadan `DIZIN-YASAKLI.md`'de ara; ilgili satırın tam metnini grep'le oku.
4. Ortam: `testdata-ozel/` boşsa PROGRESS "Oturum başlangıcı" adımlarıyla geri yükle; skill'ler `scripts/skills_kur.sh`.
5. Çalışan alt ajan ya da kuyruk işi varsa önce onların sonucunu al; aynı işi ikinci kez başlatma.

## Oturum bitişi (protokol)

1. `docs/hafiza/DEVIR.md` kısa kalır: yalnız son "EKREM İÇİN ÖZET", karar bekleyenler, açık işler, dikkat, takvim.
   Eski özetler `docs/hafiza/arsiv/`'e taşınır.
2. Yeni karar → `KARARLAR.md`; geri alınan yöntem → `YASAKLI-YONTEMLER.md`; süreç dersi → `OGRENILENLER.md`;
   yeni terim → `SOZLUK.md`.
3. `python3 scripts/durum_tablosu.py` ile PROGRESS tablosunu, `python3 scripts/hafiza_dizin.py` ile dizinleri yenile; `dod-elle-v41.json`'daki durumları güncelle.
4. `python3 scripts/uyum_kontrol.py` yeşil; commit ve ana kopyadan push (pre-push kancası testleri koşturur).
5. Ekrem'e Türkçe, görev belgesinin satır sınırına uyan rapor.

## Devam zamanlayıcısı (Ekrem'in kalıcı talimatı)

Bir devam zamanlayıcısı tetiklenince ilk iş, 5 saat 15 dakika sonrası için aynı metinle yenisini kur (`send_later`,
`delay_minutes=315`); sonra işe devam et. Böylece limit dolsa da iş sürer.
