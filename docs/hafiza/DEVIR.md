# Devir notu

Oturum bitiminde güncellenir (CLAUDE.md "Oturum bitişi"). Biçim: YOL-HARITASI Bölüm A.3. Son güncelleme: 03.12.2026.

## Şu an ne yapılıyor

- Etkin görev: **v4.1 = EK2 + Görev 7 + Ek 1** (K-036). Sıra: EK2 **E1 → E2 → E3 → E4**, sonra Görev 7'nin kalanı.
- E1 (alakasız dosyada çökme): güvenli içe aktarma alt ajanda bitmek üzere; 10 000 girdilik fuzz kuyrukta (#15).
- E2 (tek parti kaydının çok partili sanılması): alt ajanda; harmonik farkındalığı + nota bilgili varlık ölçüsü + sormalı karar.
- Görev 7 Ek 1 §1 faktöriyel deney bitti: seçilen 001 (yalnız kontur denetimi, varsayılan açık; `g7-ana` dalında).
- Ölçüm kuyruğu: OMR belleği fp32 (#6–#11), kısa birim yakalama (#12), külliyat üretimi + dev (#13, #14), E1 fuzz (#15).

## Açık hipotezler

- E2: bas sesinin 2.–4. harmonikleri tenor/alto/soprano aralığına düşüp parti varlığı sayılıyor (doğrulanmadı).
- A1: Kızılcık Bas'taki kalan haksız ceza ve %10,5 değerlendirilemeyen çoğunlukla arka plandaki öbür partilerden;
  E2'nin harmonik farkındalığı burada da etkili olabilir (ölçülmedi).
- Kısa birimlerde kontur denetimi hata yakalamayı korur (ölçüm #12 bekleniyor).

## Sıradaki 3 adım

1. E1 fuzz (#15) sonucunu al, E1 dalını `g7-ana`'ya birleştir.
2. E2 alt ajanının sonucunu birleştir; E1 + E2 ile önizleme `v4.1.0-deneme.N` çıkar; Ekrem'e 6 satırlık Türkçe rapor.
3. E3'e geç (gürültüye dayanıklı puanlama, R-3); YASAKLI-YONTEMLER'e "gürültü" kayıtlarını ekle.

## Dikkat

- `./gradlew --stop` asla. Aynı worktree'de iki Gradle aynı anda koşmaz; ağır ölçümler yalnız kuyruktan.
- Gönderim ana kopyadan (pre-push kancası jvmTest + jsTest koşturur; geçici worktree'de 2 test düşer).
- testdata-ozel asla commit edilmez; test kümesi kilometre taşı başına bir kez (`kulliyat_olc.py --kume test`).
- Kuyruk çalıştırıcısı şu an eski bir ajan kopyasındaki betikle koşuyor; işler bitince ana kopyadan yeniden başlat.
- Sürüm adları: önizleme `v4.1.0-deneme.N`, sürüm `v4.N` (K-036); uygulama `versionName` sürümde 4.x'e çekilecek.

## Ekrem'den beklenen

- E2 için, varsa sorunlu bas kaydının kendisi (testdata-ozel'e konur, commit edilmez).
- Önizleme APK'sı çıkınca E1/E2'nin cihazda denenmesi.
- Bekleyen karar yok.
