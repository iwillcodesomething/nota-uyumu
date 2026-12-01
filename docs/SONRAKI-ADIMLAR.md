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

## Ek görev 3'ten

- **OMR: bağla uzayan notada değiştirme işareti.** Bisiklet 31. ölçüde MS ve A, önceki ölçüdeki natürel notadan bağla uzuyor; OMR donanımdaki diyezi uyguluyor (F♮ yerine F♯, C♮ yerine C♯). homr bağ simgesi vermiyor; "ölçünün ilk notası, önceki ölçünün son notasıyla aynı basamakta ve yazılı işaret yok" kuralı bağsız yinelemede yanlış ateşler. Bağ algılama (görüntüde ölçü çizgisini aşan yay) eklenirse bu kural güvenle uygulanabilir. Kayıt bu iki notayı işaretledi ama öneri üretmedi (uzun notada destek zayıf).
- **Öne çıkarılmış parti eşiği** (`KayitAnalizi.VURGU` = 1,5): gerçek kayıtlarda 1,57–1,61, eşit sesli sentetik tuttide 1,46. Aralık dar; daha çok çalışma kaydıyla ayarlanmalı.
- **Farklı düzenleme eşiği** (`KayitAnalizi.FARKLI_DUZENLEME` = %12): J'entends kayıtları %15–25, öbürleri %1–8. Daha çok örnekle ayarlanmalı.
- **Tekrarlı kayıtta hizalama (Ek görev 3 §3, §5, §6):** Kızılcık kayıtları kıtaları dolaplar ve D.S. ile çok kez tekrarlıyor; hizalama her ölçü sonundan her ölçü başına sıçramaya izin verdiği için yol yer yer kayıyor (puanlama 58–66, tempo %95 500 ms). Öneri: OMR'den tekrar çizgisi, dolap, D.S./Coda işaretlerini okuyup sıçramaları yalnız bu noktalarla sınırlamak; homr bu simgeleri vermiyorsa ölçü çizgisi görüntüsünden (kalın çizgi + iki nokta) bulmak.
- **Gerçek kayıtla hoparlör deneyi:** iyi hizalanan ayrı parti kayıtlarıyla (ör. Bisiklet'in her partisi tek başına) yinelenmeli; elimizdeki Bisiklet kayıtlarının üçü öne çıkarılmış karışım (koristin kendi partisi de içinde).
