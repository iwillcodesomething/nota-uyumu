# UYUM DENETİMİ (zorunlu; önizleme APK'dan önce bitir, sonra her PR'da tekrarla)

> Ekrem'in 01.12.2026 talimatı (Görev 3 EK sırasında). Önceki bütün kurallar geçerli.

Amaç: GOREV.md, GOREV-2.md, GOREV-2-EK.md, GOREV-2-EK3.md, GOREV-3.md ve GOREV-3-EK.md'deki BÜTÜN kurallara ve kurulu skill'lerin talimatlarına eksiksiz uyulduğunu kanıtlamak. "İlkelerini uyguladım" kabul edilmez; her madde için kanıt ya da otomatik kontrol gerekir.

1) Kural envanteri: Bu altı belgeyi baştan sona oku ve içlerindeki her kuralı/zorunluluğu tek tek çıkar → docs/UYUM.md tablosu: # | kural | kaynak (belge §) | nasıl doğrulanır | durum (✓/✗/kısmi) | kanıt (dosya, test, commit, ölçüm). Kuralları gruplandır: telif ve gizlilik, maliyet, lisans, git/sürüm süreci, ölçüm ve iddia, metin ve tasarım, erişilebilirlik, test ve CI, belgeler ve raporlama, limit/kesinti planı.

2) Skill'lerin gerçekten uygulanması: Kurulu her skill için (humanizer, frontend-design, webapp-testing, superpowers çekirdek skill'leri, Kotlin/Compose/Android skill'leri, audit-ux, audit-accessibility, enhance-pwa, sounds-on-the-web, omr-notes ve diğerleri):
   - SKILL.md'yi ve referans dosyalarını Read ile baştan oku,
   - kendi kontrol listesini/iş akışını bu dalın güncel haline adım adım uygula,
   - bulduklarını ve düzelttiklerini docs/SKILLS.md'ye skill başına "çalıştırma kaydı" olarak yaz (tarih, commit, bulgu sayısı, düzeltilen, açık kalan + gerekçe).
   - Alakasız olan skill'i "uygulanamaz" diye gerekçesiyle işaretle; sessizce atlama.

3) Otomatik uyum kontrolleri (scripts/uyum_kontrol.sh, CI'da zorunlu, ihlalde hata):
   - Telif: testdata-ozel/ dışında PDF, ses, gerçek eser görseli, MusicXML yok; git geçmişine yeni eklenen ikili dosyalar taranır.
   - Gizlilik: repoda anahtar, keystore, token, parola kalıbı yok; ses kaydı gönderen ağ çağrısı yok.
   - Maliyet: ücretli servis/SDK bağımlılığı yok (izin listesi dışı bağımlılık eklenince uyarı).
   - Lisans: her üçüncü taraf bileşen THIRD_PARTY_NOTICES'ta; AGPL kaynak linki web ve uygulamada görünür.
   - Metin: bütün arayüz metinleri tek kaynakta (Android strings.xml, web tek metin modülü). TASARIM.md §3 kuralları ve humanizer kalıpları lint ile kontrol edilir (ünlem, " · ", "♩", büyük harfli etiket, "başarıyla", "Harika/Mükemmel", karne dili, biz-dili, aynı şeyin tekrarı vb.).
   - Erişilebilirlik: her etkileşimli öğede etiket, kontrast oranları, dokunma hedefi boyutu (Android lint + axe/Playwright).
   - Süreç: PROGRESS.md'deki DoD tablosu son.json ile tutarlı (durum_tablosu.py farkı yoksa geçer); main'e force-push yok; her ölçüt değiştiren commit mesajında önce→sonra var.
   - İddialar: belgelerde/raporlarda geçen her sayısal iddia son.json'daki bir değere bağlı (bağlantısız sayı lint hatası).

4) Geriye dönük düzeltme: Denetimde çıkan her ihlali düzelt. Düzeltemediğin varsa docs/UYUM.md'de ✗ olarak, nedeni ve planıyla bırak; bunu son rapora da yaz.

5) Kanıt ve rapor: docs/UYUM.md'nin özetini bana sade Türkçeyle ver: kaç kural, kaçı ✓, kaçı düzeltildi, kaçı açık ve neden. Önizleme APK'yı ancak uyum kontrolü CI'da yeşilken yayımla.
