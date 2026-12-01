# Sonraki adımlar (v1 kapsamı dışında kalan fikirler)

Sıra, koroya katkısına göredir.

1. **Şarkı sözü okuma (v1.1):** PDF'ten Türkçe sözleri Tesseract `tur` ile okuyup notalara bağlamak. Araştırma notları `docs/OMR-ARASTIRMA.md` §5.
2. **Parti başına ayrı çalışma sesi:** Şef her ses grubuna ayrı kayıt gönderiyorsa, her kaydı ayrı hizalayıp korist kendi partisinin kaydıyla eş zamanlı çalışabilsin. Paket biçimi buna hazır (`sesler[].parti`).
3. **Perdeyi koruyarak kaydı yavaşlatma:** Çalışma sesi şimdilik yalnız %100 tempoda çalıyor. Web'de SoundTouchJS / rubberband-wasm, Android'de `PlaybackParams` ile %70–90 tempoda kayıt.
4. **Nota görünümü:** Düzeltme ve çalışma ekranında gerçek nota yazısı (OpenSheetMusicDisplay ya da Verovio). Paketteki MusicXML bunun için zaten var.
5. **homr 617 modeline geçiş:** Ölçümde kazanç çıkarsa (bkz. `docs/OMR-ARASTIRMA.md`), Kotlin çözücüsünü yeni sözlüklere uyarlamak.
6. **Çoklu OMR seçimi:** homr ve Audiveris çıktılarından ölçü bazında, çalışma sesine en çok uyanı seçmek (Ekrem'in bilgisayarında).
7. **Play Store / versionCode:** Sürüm kodunu CI çalışma numarasından üretmek; imza anahtarıyla Play Store'a yükleme.
8. **Şef paneli ve sunucu:** v1'de kasıtlı olarak yok (maliyet 0 TL, KVKK).
9. **Web'de nota hazırlama:** Basic Pitch'in tarayıcı sürümü (`@spotify/basic-pitch`) ile iPhone'dan da kayıt eşleştirme.
10. **Android tasarım artıkları (android-ux "Kısmi"):** ekranlardaki satır içi köşe yarıçaplarını `MaterialTheme.shapes`'e taşımak; doğru/yakın/uzak ve porte renklerini `CompositionLocal` ile vermek; tablette içerik genişliğini ~640 dp ile sınırlamak.
11. **Kayan portenin ekran okuyucu karşılığı:** canvas yerine (ya da yanında) "şu an: Mi5, hedefin 60 cent üstündesin" gibi seyrek, kısa canlı bölge duyurusu.
