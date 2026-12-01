EK GÖREV 3: Çalışma seslerini tam verimle kullan (öncelikli)

Bu mesajla birlikte yüklediğim ses dosyaları, **daha önce yüklediğim PDF'lerin çalışma sesleri.** Her ses, PDF'lerden birine ait. Elindeki atomik işi commit'le, sonra bu göreve geç. Hoparlör görevine (GOREV-2-EK §2) bu görev bittikten sonra dön; o görev de bu kayıtları kullanacak. Bu görevi `docs/GOREV-2-EK3.md` olarak repoya ekle ve maddelerini `PROGRESS.md`'deki Definition of Done'a yaz.

Telif kuralı aynen geçerli: ses dosyaları ve onlardan üretilen hiçbir ses, görüntü ya da nota commit edilmez. Repoya yalnızca sayılar ve dosya adları girer.

# 1) Envanter ve eşleştirme (tahmin değil, ölçüm)

1. Yüklenen bütün sesleri `testdata-ozel/ses/` altına kopyala. Her dosya için SHA-256, süre, örnekleme hızı ve kanal sayısını içeren bir manifest (`testdata-ozel/ses/manifest.json`) üret.
   Bulut oturumu yeniden başlarsa dosyaların nereden geri alınacağını `PROGRESS.md`'nin "Oturum başlangıcı" bölümüne yaz.
2. **Her sesi PDF'iyle eşleştir.** Önce dosya adına bak, ama asıl doğrulama içerikle olsun: OMR çıktısıyla `ScoreAligner.alignAnyKey` hizalama maliyeti. Belirsiz kalanları `PROGRESS.md`'de bana sor; bu arada işe devam et.
3. **Her ses için şunları otomatik tespit et ve kaydet:**
   - **Tür:** tek parti / birkaç parti / tutti / tutti + piyano / yalnız piyano.
   - **Hangi parti(ler):** her nota hattıyla uyum yüzdesinden (`ScoreAligner.agreement`). Örneğin "Bas partisi", "Alto 1 + Alto 2".
   - **Ton farkı:** kayıt notadan yarım ses cinsinden ne kadar yüksek veya pes.
   - **Eserin hangi bölümü:** kayıt eserin tamamını mı, yoksa ölçü X–Y aralığını mı kapsıyor; tekrarlar ve dolaplar (volta).
   - **Ortalama tempo ve tempo değişimleri.**
4. Sonucu `docs/GERCEK-TEST-SONUCLARI.md`'ye "Ses envanteri" tablosu olarak yaz. Tabloda yalnızca dosya adları ve sayılar olsun.
5. **Uygulamaya ekle:** Bu otomatik tespit uygulamada da çalışsın. Kullanıcı ses dosyası seçince uygulama "Bu kayıt Bas partisi, ölçü 1–64, notadan 1 yarım ses yüksek" gibi bir özet göstersin ve tahmin yanlışsa düzeltilebilsin.

# 2) Sesleri ölçüm düzeneğine bağla
`scripts/gercek_olcum.py`'yi genişlet. Bundan sonra her ölçüm, ses dosyası olan her eser için şunları da raporlasın:

**a) Eserin tamamında kayıtla uyum.**
Doğru nota yalnızca birkaç ölçü için hazırlandı. Kayıt ise eserin tamamını kapsıyor. Her parti için, kayıtla uyumsuz (kırmızı) nota oranını ölç. Bu oran, OMR'nin eserin tamamındaki kalitesi için ikinci bir ölçüttür.

**b) "Elle düzeltme yükü": profesyonel kullanımın asıl ölçütü.**
"Eser Hazırla" akışını başsız (headless) olarak uçtan uca çalıştır: PDF → OMR → kayıtla hizalama → öneriler. Sonra iki sayıyı say:
- kullanıcının **elle düzeltmesi gereken** nota sayısı,
- tek dokunuşla uygulanabilen öneri sayısı.

Bunu tüm notalara oranla raporla. Hedef: her eserde elle düzeltme gereken notalar **≤ %1**.

**c) Doğru notayı genişletme.**
OMR ile kaydın uyuşmadığı yerleri listele. Her birinde PDF sayfasını görsel olarak incele ve kimin haklı olduğuna karar ver:
- OMR hatalıysa iyileştirme için kaydet.
- Kayıt notadan farklıysa (şefin yorumu, farklı baskı) not al.

Böylece doğru nota kapsamını her eserde **en az 32 ölçüye** çıkar.

# 3) Tempo hedefi (DoD 4): gerçek kayıtla ölçüm
1. Her kayıttan en az 3 bölüm seç: biri düz tempolu, biri yavaşlama/hızlanma (rit./accel.) içeren, biri fermata ya da tempo değişimi içeren. Bu bölümlerde nota başlangıçlarını işaretle ("doğru cevap").
   - Spektrogramı ve başlangıç (onset) eğrisini görsel olarak incele.
   - İki bağımsız yöntemle çapraz doğrula. Emin olunamayan anları ölçüme katma.
2. Tempo haritasının hatasını ölç: medyan, %95, fermata sonrası kayma. Ölçümü tek partili ve tutti/piyanolu kayıtlar için ayrı ayrı raporla.
3. Hedef tutmazsa iyileştir. Her değişiklikten sonra yeniden ölç; ölçümle iyileşmeyen değişikliği geri al.
4. "Orijinal tempo" modunu bu kayıtlarla uçtan uca test et, %50, %70 ve %100 tempoda. Kayan nota şeridi, sentezlenen partiler ve puanlama kayıtla senkron kalmalı.

# 4) Partilerin ayrı kayıtları varsa: çok kanallı paket
Ayrı parti kayıtları olan eserlerde:
- **Her kaydı kendi partisine ayrı ayrı hizala.** Bu, önceki raporda v1.1 için önerilmişti; şimdi yap.
- **Paket biçimine her partinin kendi kaydını ekle.** Biçim geriye uyumlu kalsın.
- **Dinleme modu:** koristin kendi partisi gerçek kayıttan çalsın, diğer partiler kendi kayıtlarından ve ayrı ses düzeyleriyle.
- **Hoparlörlü söyleme modu:** koristin kendi kaydı hariç diğer partilerin gerçek kayıtları çalsın. Bu, hoparlör görevinin "kendi partini çalma" katmanıyla birebir uyumlu.
- **Tempo haritası:** bütün kayıtlar ortak bir zaman eksenine otursun.

# 5) Puanlamayı gerçek kayıtlarla doğrula
Parti kayıtları, doğru söylenmiş referans sayılır. Önce kayıtların gerçekten doğru söylenmiş olduğunu (insan sesi, yanlış nota yok) doğrula; şüpheli olanı ayır.

**Haksız ceza testi:** Her kaydı "korist söylüyormuş gibi" puanlamadan geçir.
- Hedef: doğru kayıt **≥ 95 puan**.
- Haksız ceza alan notaları listele ve nedenini sınıflandır: vibrato, portamento, ünsüz, akort kayması, OMR hatası.

**Yanlışı doğru sayma testi:** Aynı kayıtlara kasıtlı hatalar ekle: ±50 cent, yarım ses, yanlış nota, oktav (bölgesel perde kaydırma).
- Hedef: hatalı söylenen notaların **≥ %99**'u yanlış sayılsın.

Önce/sonra sonuçlarını `GERCEK-TEST-SONUCLARI.md`'ye yaz.

# 6) Hoparlör görevine aktarım
Hoparlör deneylerinde (GOREV-2-EK §2.7) bu gerçek kayıtları da kullan:
- **Hoparlörden çalan ses:** gerçek tutti, piyano ve diğer partilerin kayıtları.
- **"Korist":** gerçek parti kaydı ve onun hata eklenmiş kopyaları.

Böylece sentetik testin yanında gerçek müzik içeriğiyle de ölçüm yapılır.

# 7) Bitince rapor
Bana teknik terim kullanmadan şunları yaz:
- Her eser için kaydın neyle eşleştiği.
- Her eserde kaç notayı elle düzeltmem gerektiği.
- Tempo takibinin gerçek kayıtta ne kadar isabetli olduğu, örneğin "notaların yüzde kaçı 1/20 saniyeden daha az sapmayla yakalandı".
- Doğru söylenmiş kayıtların kaç puan aldığı.
- Neyin henüz tutmadığı.
