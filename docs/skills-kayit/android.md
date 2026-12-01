# Android: skill çalıştırma kayıtları (UYUM denetimi, 01.12.2026)

Ajan kullanım sınırına takılınca iş devralındı (son commit dad257f), ana dala b8047e1 ile birleştirildi.
Doğrulama (birleştirme sonrası): `:app:compileDebugKotlin` ve `:app:lintDebug` geçti, `:core:jvmTest` ve `:core:jsTest` geçti.
`:app:testDebugUnitTest`: ekran görüntüsü testi bu ortamda Robolectric'in Android kitaplığını indiremediği için kaldı
("Failed to fetch maven artifact"); CI'da ağ var. Diğer birim testleri geçti.

| Skill | Tarih | Commit | Bulgu | Düzeltilen | Açık kalan + gerekçe |
|---|---|---|---|---|---|
| humanizer + metin tek kaynak | 01.12.2026 | 0fd56d9, 3186af6, 158d353, ede725c, 8172ae3, dad257f | Arayüz metinlerinin çoğu Kotlin içinde; ' · ', simgeler (½ ↓ ↑ ÷ × ¢ ~), uzun çizgi, emoji, siz-hitabı, edilgen gelecek | Metinler `strings.xml`'de; simgeler sözcükle; sen-hitabı; metin kuralları birim testi | Kalıcı veri işaretleri ve özel adlar `scripts/uyum/metin-izinli.txt`'te gerekçeli |
| compose | 01.12.2026 | 1aea0d7 | Kamera adresi ve Hakkında penceresi yeniden oluşturmada kayboluyordu; Int durumlar kutulu | rememberSaveable, kutusuz durum, doğru remember anahtarı | 0 |
| compose-animations | 01.12.2026 | cadb2f6 | Süreler dağınık | Süreler tek yerde (M3 basamakları, 150 ms); AnimatedVisibility | 0 |
| compose-component-design | 01.12.2026 | d62d4b0 | Modifier kök/sıra, genişlik bileşen içinde | Modifier kökte ve önce; ayar kartı ColumnScope içerik alır | 0 |
| compose-performance | 01.12.2026 | 3b28bee | Söyleme ekranında kare sayacı bileşim evresinde okunuyordu | Çizim evresine ya da derivedStateOf'a taşındı | 0 |
| compose-state-and-effects | 01.12.2026 | 1d22103 | İleti geçmişi arayüzde tutuluyordu; ekran açık tutma etkisi anahtarsız | Görünüm modeline taşındı; etki anahtarlı | 0 |
| android-ux (M3 denetimi), kmp-boundaries | — | — | Bu turda çalıştırılamadı (ajan sınırı) | — | Açık: önceki tur kanıtı docs/TASARIM.md §6; yeni tur sırada |

Commit'ler:
```
dad257f Android: Library metinleri (ajan sınıra takıldı, devralınarak commit edildi)
8172ae3 humanizer + metin: veri katmanı (Library, PageLoader, AudioDecoder, SorunRaporu) metinleri strings.xml'e; ' · ' ayırıcıları virgül (parti uyumu, Koro Paketi kaynağı, kayıtla eser adı), 'PDF / fotoğraf' sözcükle; metin kuralları birim testi (ünlem, ' · ', simge, uzun çizgi, abartı, biz-dili, büyük harf, Kotlin'de elle metin)
ede725c humanizer + metin: görünüm modeli, ses motoru ve sonuç kartı metinleri strings.xml'e; ses motoru hata ve durumu kaynak kimliğiyle bildirir; paylaşım metnindeki emoji ve uzun çizgi kalktı, siz-hitabı (deneyin) sen oldu
158d353 humanizer + metin: söyleme, sonuç, düzeltme ekranı ve App metinleri strings.xml'e; ½ ↓ ↑ ÷ × simgeleri sözcükle, yüzde ekleri (%30'i) sayıdan bağımsız, uzun çizgi kalktı, parti adı ', uyum' ve eski ' · uyum' biçimini tanır
3186af6 humanizer + metin: eser ekranı metinleri strings.xml'e; ¢ simgesi yerine "±N cent payı", × yerine virgül, ~ ve / yerine sözcük, edilgen geleceği etken yaptı, tempo düğmelerine ekran okuyucu etiketi
0fd56d9 humanizer + metin: kitaplık ekranı metinleri strings.xml'e taşındı; sen-hitabı (koyun/çekin), yanlış düğme adı (Kayıt bağla → Kayıtla eşleştir), uzun çizgiler
1d22103 compose-state-and-effects: ileti geçmişi görünüm modelinde (arayüz etkisi yalnız gösterir ve siler), ekran açık tutma etkisi görünüme anahtarlı, sonuç ekranı bağlantı ve çizim olarak ayrıldı
3b28bee compose-performance: söyleme ekranında kare sayacı okumaları çizim evresine ya da derivedStateOf'a taşındı
d62d4b0 compose-component-design: tekrar kullanılan bileşenlerde modifier kökte ve önce, genişlik çağırandan; ayar kartı ColumnScope içerik alır; boş değer yerine isteğe bağlı değer
cadb2f6 compose-animations: hareket süreleri tek yerde (M3 basamakları, tokens.json 150 ms), ekran geçişi ve halka süreleri belirli, açılır bölümler AnimatedVisibility, ok dönüşü çizim evresinde
1aea0d7 compose: kamera fotoğrafı adresi ve Hakkında penceresi yeniden oluşturmada korunur, Int durumları kutusuz, remember anahtarı bağlam
726e0ae android-ux: M3 denetimi; köşeler tema şekillerinden, dokunma hedefleri 48 dp, seçim/onay rolleri, başlık anlamı, geniş ekranda 840 dp, lint erişilebilirlik denetimleri hata
```
