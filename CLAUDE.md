# Nota Uyumu — ajan için başlangıç

- Etkin iş: **Görev 7 + Ek 1 + EK2** (`docs/GOREV-7.md`, `docs/GOREV-7-EK1.md`, `docs/gorevler/GOREV-v4-EK2.md`).
  EK2'nin E1 → E4 maddeleri Görev 7'nin geri kalanından önce gelir.
- Durum ve devir: `PROGRESS.md` (DoD tablosu, aktif iş, oturum başlangıcı). Devir notu: `DEVIR.md`.
- Kurallar: `docs/KURALLAR.md`, kararlar `docs/KARARLAR.md`, denenip geri alınanlar `docs/YASAKLI-YONTEMLER.md`,
  ölçüt kimlikleri `docs/METRIKLER.md`.
- Raporlar Türkçe; 0 TL, ağ yok, telif (testdata-ozel asla commit edilmez), ölçmeden iddia yok, main'e doğrudan push yok.
- Ağır ölçümler yalnız kuyruktan: `python3 scripts/olcum_kuyrugu.py ekle ...` (çalıştırıcı ana oturumda).
- **Devam zamanlayıcısı (Ekrem'in kalıcı talimatı):** Bir devam zamanlayıcısı tetiklenince ilk iş, 5 saat 15 dakika
  sonrası için aynı metinle yenisini kur (`send_later`, `delay_minutes=315`); sonra işe devam et. Böylece limit dolsa da
  iş sürer.
