# Yol haritası (özet)

Ayrıntılı görev belgeleri `docs/GOREV-*.md` ve `docs/gorevler/`. Sürüm çizgisi: Görev 7 + Ek 1 + EK2 = **v4** (K-036); önizleme `v4.1.0-deneme.N`, sürüm `v4.N` (main = v3.0.259).
Hafıza sistemi (Bölüm A): `docs/hafiza/`.

- **Şimdi — EK2 (gerçek kullanım sorunları):** E1 alakasız dosyada çökme → E2 tek parti algılama → E3 gürültüye
  dayanıklı puanlama → E4 arka planda çalışma. E1'in fuzz işi daha sonraki dayanıklılık işinden öne alındı.
- **v4.1 (Görev 7 §2–4):** A1/A2 (faktöriyel deney), A3–A5, uyum borcu (B1–B4, kapandı), §4 doğruluk ve güvenilirlik, Ek 1
  (test külliyatı, ölçüm kuyruğu, uyum sınıflandırması).
- **v4.2 (Görev 7 §5–6):** porte görünümü, piyano rulosu, ilerleme geçmişi, kayıt kalitesi uyarısı, cihaz kontrolü sihirbazı,
  tablet; Ek 1 §6 tanı paketi.
- **v4.3 (Görev 7 §7):** tempo işaretleri, şarkı sözü.

## Bölüm D: bütçeler

- APK boyutu: izlenir; sürümler arasında +10 MB'tan büyük artış gerekçe ister (K-035). Ayrı korist APK'sı yok; modeller
  32 bit.
- OMR belleği: 24 sayfada toplam işlem belleği artışı ≤ 300 MB.
- Soğuk açılış ≤ 2 sn; Dinle → ses ≤ 300 ms (soğuk ilk basış ≤ 1 sn).
