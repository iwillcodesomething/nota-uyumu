# Yol haritası (özet)

Ayrıntılı görev belgeleri `docs/GOREV-*.md` ve `docs/gorevler/`. Sürüm çizgisi: Görev 7 + Ek 1 + EK2 = **v4** (K-036); önizleme `v4.1.0-deneme.N`, sürüm `v4.N` (main = v3.0.259).
Hafıza sistemi (Bölüm A): `docs/hafiza/`.

- **Şimdi — koro sürümü (12.12.2026, K-106…K-111):** üniversite korosu, S25+. Bitti tanımı ve durumu `docs/DURUM.md`;
  zincir PR #15 → #21 sırayla birleşir, imzalı sürüm main birleşmesinden sonra. Aşağıdaki v4/v5 satırları tarihçedir.

- **Şimdi — EK2 (gerçek kullanım sorunları):** E1 alakasız dosyada çökme → E2 tek parti algılama → E3 gürültüye
  dayanıklı puanlama → E4 arka planda çalışma. E1'in fuzz işi daha sonraki dayanıklılık işinden öne alındı.
- **v4.1 (Görev 7 §2–4):** A1/A2 (faktöriyel deney), A3–A5, uyum borcu (B1–B4, kapandı), §4 doğruluk ve güvenilirlik, Ek 1
  (test külliyatı, ölçüm kuyruğu, uyum sınıflandırması).
- **v4.2 (Görev 7 §5–6):** porte görünümü, piyano rulosu, ilerleme geçmişi, kayıt kalitesi uyarısı, cihaz kontrolü sihirbazı,
  tablet; Ek 1 §6 tanı paketi.
- **v4.3 (Görev 7 §7):** tempo işaretleri, şarkı sözü.
- **Hoparlör modu (K-024 kapalı; K-074 şartı):** açılmadan önce bb52834 (A3 yerel yeniden hizalama) kaynaklı gerileme
  giderilir: kaçırma en kötü %13,3 (önce %12,0), kapsama en düşük %54,7 (önce %67,2); yerel hizalamanın tempo kazancı
  korunarak.
- **v4.1'e eklenen hata — X5 (K-050):** hızlı nota geçişleri (kısa nota, zincirleme haksız ceza); v4.1 DoD'unda.

## Sonraki sürümler (K-049; sıra K-062, 04.12.2026)

| Sürüm | Tema | Görev belgesi |
|---|---|---|
| **v5** | **Kontrol:** koristin herhangi bir kaydı (dosya, WhatsApp sesli mesajı, prova kaydı) nota/PDF'e ya da hocanın referans sesine göre; hata listesi, A/B dinleme, "Bu bölümü çalış" | `docs/gorevler/GOREV-v5-KONTROL.md` |
| v6 | Nota okuma | — |
| v7 | Pedagoji (ilk parça K-091, 11.12.2026) | `docs/gorevler/GOREV-v7-PEDAGOJI.md` |
| v8 | Koro katmanı (koro geneli, şef paneli) | — |
| v9 | Ses | — |
| v10 | Platform | — |
| v11 | Sürüm adayı; koroya gönderim | — |

v5 önizlemeleri `v5.0.0-deneme.N`, sürümler `v5.N`, dal `v5-kontrol`. **Sıra (K-062): v4.1 → v5 Kontrol → v4.2 → v4.3 →
v6 …; v5 v4.1'i beklemez, paralel.** Hedefler: X5 5 Aralık; v4.N 5–6 Aralık; Kontrol Android ilk önizleme 6 Aralık,
tamamı 6 akşamı–7 Aralık; Kontrol web 8 Aralık; sonra v4.2, v4.3. Ana talimat: `docs/gorevler/ANA-TALIMAT-v5.md`.

## Bölüm D: bütçeler

- APK boyutu: izlenir; sürümler arasında +10 MB'tan büyük artış gerekçe ister (K-035). Ayrı korist APK'sı yok; modeller
  32 bit.
- OMR belleği: 24 sayfada toplam işlem belleği artışı ≤ 300 MB.
- Soğuk açılış ≤ 2 sn; Dinle → ses ≤ 300 ms (soğuk ilk basış ≤ 1 sn).
