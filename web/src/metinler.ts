// Web oynatıcının bütün arayüz metinleri (tek kaynak; docs/UYUM-GOREVI.md §3 "Metin").
// Kurallar docs/TASARIM.md §3: sade Türkçe, tekil "sen" dili, ünlem yok, " · " yok, "♩" yok, büyük harfli etiket yok.
// tests/metinler.spec.ts bu dosyayı bu kurallara göre denetler. Kotlin çekirdeğinden gelen iletiler (paket
// doğrulama, hoparlör durumu, perde eğilimi) core/ içindedir; Android ile ortak oldukları için orada kalır.
//
// Bu modül DOM'a dokunmaz: hem tarayıcıda hem vite.config.ts ve testlerde (Node) içe aktarılır.

/** Sayının okunuşunun son kelimesi (0–100 ve üstü için yeterli; ek seçimi yalnız son kelimeye bağlı). */
function sonKelime(n: number): string {
  const birler = ['sıfır', 'bir', 'iki', 'üç', 'dört', 'beş', 'altı', 'yedi', 'sekiz', 'dokuz']
  const onlar = ['', 'on', 'yirmi', 'otuz', 'kırk', 'elli', 'altmış', 'yetmiş', 'seksen', 'doksan']
  n = Math.abs(Math.round(n))
  if (n === 0) return 'sıfır'
  if (n % 1000 === 0) return 'bin'
  if (n % 100 === 0) return 'yüz'
  if (n % 10 !== 0) return birler[n % 10]
  return onlar[(n % 100) / 10]
}

const KALIN = 'aıou'
function sonUnlu(s: string): string {
  for (let i = s.length - 1; i >= 0; i--) if ('aeıioöuü'.includes(s[i])) return s[i]
  return 'e'
}

/** "%40'ı", "%6'sı", "%85'i": yüzde + iyelik eki (notaların yüzde kırkı). */
export function yuzdeIyelik(n: number): string {
  const k = sonKelime(n), u = sonUnlu(k)
  const dort = KALIN.includes(u) ? (u === 'a' || u === 'ı' ? 'ı' : 'u') : (u === 'e' || u === 'i' ? 'i' : 'ü')
  const unluyleBiter = 'aeıioöuü'.includes(k[k.length - 1])
  return `%${n}'${unluyleBiter ? 's' : ''}${dort}`
}

/** "%40'ında", "%6'sında": yüzde + iyelik + bulunma eki (notaların yüzde kırkında). */
export function yuzdeIyelikBulunma(n: number): string {
  const i = yuzdeIyelik(n)
  return i + ('ıu'.includes(i[i.length - 1]) ? 'nda' : 'nde')
}

/** "%50'den", "%40'tan", "%3'ten": yüzde + ayrılma eki. */
export function yuzdeAyrilma(n: number): string {
  const k = sonKelime(n), u = sonUnlu(k)
  const sert = 'fstkçşhp'.includes(k[k.length - 1])
  return `%${n}'${sert ? 't' : 'd'}${KALIN.includes(u) ? 'an' : 'en'}`
}

/** "3. ölçü", "3–6. ölçüler" */
export const olcuAdi = (etiket: string) => `${etiket}. ölçü`
/** K-104: aralığın adı (yarım ses); Android strings.xml aralik_* ile aynı. */
export const aralikAdi = (y: number) =>
  ({ 5: 'tam dörtlü', 6: 'triton', 7: 'tam beşli', 8: 'küçük altılı', 9: 'büyük altılı', 10: 'küçük yedili', 11: 'büyük yedili', 12: 'oktav' } as Record<number, string>)[y] ?? 'oktavdan geniş'
export const olcuAraligi = (ilk: string, son: string) => (ilk === son ? olcuAdi(ilk) : `${ilk}–${son}. ölçüler`)

export const M = {
  uygulama: {
    ad: 'Nota Uyumu',
    aciklama: "Koro partini çalış: Koro Paketi'ni aç, partini dinle, söyle, nerede kaydığını gör.",
    sayfaAciklamasi: "Koro partini çalış: Koro Paketi'ni aç, partini dinle, söyle, nerede kaydığını gör. Kaydın telefonundan çıkmaz.",
    lisansBasligi: (kaynak: string) => `Nota Uyumu, GNU AGPL-3.0\nKaynak kodu: ${kaynak}\n\n`,
  },
  genel: {
    beklenmeyenHata: 'Beklenmeyen bir hata oldu. Sayfayı yenileyip yeniden dene.',
    kapat: 'Kapat',
    kapali: 'Kapalı',
    hazirlaniyor: 'Hazırlanıyor…',
    yeniSurum: 'Yeni sürüm hazır. Bir sonraki açılışta ya da sayfayı yenileyince gelir.',
    depolamaYok: 'Bu tarayıcı eserleri saklayamıyor. Özel pencere açıksa normal pencerede dene.',
  },
  kitaplik: {
    altBaslik: 'Partini dinle, söyle, nerede kaydığını gör.',
    paketAc: 'Gruptan gelen eseri aç',
    dosyaSecEtiketi: 'Koro Paketi dosyası seç',
    dosyaIpucu: 'Gruptaki, adı .notauyumu (eski paketlerde .nuk) ile biten dosyayı seç.',
    eserlerin: 'Eserlerin',
    /** K-106 (v7 P6): eserler arası tek çalışma önerisi */
    /** K-108 (B): ilk kullanımda üç adımlık kısa tanıtım (kitaplıkta, "Anladım" ile bir kez kapanır). */
    tanitimBaslik: 'Üç adımda çalış',
    tanitimAdimlar: ['Eserini aç ve partini seç.', 'Partini önce dinle, sonra kulaklıkla söyle.',
      `Sonuçta kırmızı ölçüye dokun, yalnız orayı yeniden çalış. Kendi kaydını Kontrol'den de puanlatabilirsin.`],
    tanitimAnladim: 'Anladım',
    gunlukBaslik: 'Bugünün çalışması',
    gunlukDugme: (eser: string, aralik: string, tempo: number) => `${eser}: ${aralik}, tempo %${tempo}`,
    gunlukNot: (ortalama: number) => `Son denemelerinde en çok burada zorlandın (ortalama %${ortalama}). Dokununca eser bu ölçülerle ve bu tempoyla açılır.`,
    bosOrnekli: 'Gruptan gelen eser dosyası yoksa örnek eserle dene.',
    bos: 'Henüz eser yok.',
    ornekAc: 'Örnek eseri aç',
    ornekYok: 'Örnek eser açılamadı. İnternete bağlanınca yeniden dene.',
    isinmaBaslik: 'Ses ısınması',
    isinmaAlt: 'Merdiven, arpej ve uzun ses; partini seç',
    isinmaEkle: 'Ses ısınmasını aç',
    nasilAcarim: 'Gruptan gelen dosyayı nasıl açarım?',
    adimlarIos: [
      `WhatsApp'ta adı .notauyumu (ya da .nuk) ile biten dosyaya dokun. "Önizleme yok" görmen normal.`,
      `Sağ üstteki paylaş simgesine dokun, listeden <b>Dosyalar'a Kaydet</b>'i seç, <b>Kaydet</b> de.`,
      `Bu sayfaya dön, <b>Gruptan gelen eseri aç</b>'a dokun. Açılan pencerede <b>Göz At</b>'a geç, dosyayı İndirilenler ya da iPhone'umda altında bul ve dokun.`,
    ],
    adimlarAndroid: [
      `WhatsApp'ta adı .notauyumu (ya da .nuk) ile biten dosyayı indir.`,
      `Bu sayfada <b>Gruptan gelen eseri aç</b>'a dokun, İndirilenler'den ya da WhatsApp klasöründen dosyayı seç.`,
      `Telefonunda Nota Uyumu uygulaması yüklüyse dosyaya dokunup doğrudan "Nota Uyumu ile aç" da diyebilirsin.`,
    ],
    anaEkranIos: `Safari'de paylaş simgesinden Ana Ekrana Ekle'yi seç.`,
    anaEkranDiger: `Tarayıcı menüsünden Ana ekrana ekle'yi seç.`,
    anaEkranSonra: 'Bir kez açtıktan sonra internet olmadan da çalışır.',
    anaEkranaEkle: 'Ana ekrana ekle',
    anaEkranaEkleNot: 'Ana ekrandan açınca internet olmadan da çalışır.',
    gizlilik: 'Kaydın telefonundan çıkmaz. Söylediğin yalnız bu cihazda değerlendirilir, eserler de yalnız burada saklanır. Bu sayfa GitHub\'da barınıyor: sayfayı açtığında GitHub bağlantı bilgilerini (IP adresi gibi) kendi kayıtlarında tutar. Söylediğin ve kayıtların GitHub\'a gitmez. Sekme arka plana geçince ya da ekran kilitlenince kayıt durur; mikrofon arka planda açık kalmaz.',
    acikKaynak: 'Açık kaynak, GNU AGPL-3.0.',
    kaynakKodu: 'Kaynak kodu',
    lisanslar: 'lisanslar',
    surum: (s: string) => `Sürüm ${s}.`,
    yenilikler: 'Yenilikler',
    sorunBildir: 'sorun bildir',
    /** Görev 6 D1: kitaplıkta tek satır gizlilik notu ve bağlantısı */
    gizlilikKisa: 'Kaydın telefonundan çıkmaz.',
    gizlilikBag: 'Gizlilik',
    ayarlar: 'Ayarlar',
    /** Görev 6 D3: ilk açılış rehberi (boş kitaplık). Görseller kendi örnek eserimizle çizilir. */
    rehberBaslik: 'Eserini aç',
    rehberMetin: 'Koro grubundan gelen eser dosyasını iki adımda açarsın.',
    rehberAdim1Ios: `Gruptaki eser dosyasına dokun, paylaş simgesinden Dosyalar'a Kaydet'i seç.`,
    rehberAdim1Android: 'Gruptaki eser dosyasına dokun, telefonuna indir.',
    rehberAdim2: 'Buraya dön, Gruptan gelen eseri aç düğmesine dokun ve dosyayı seç.',
    rehberGrup: 'Koro grubu',
    rehberDosya: 'Isınma Korali.notauyumu',
    rehberDosyaAlt: 'Koro Paketi, 18 KB',
    rehberSef: 'Şef',
    rehberMesaj: 'Bu haftanın eseri.',
  },
  /** Görev 6 D2: partiyi hatırlama */
  partiSecimi: {
    soru: 'Partin ne?',
    aciklama: "Her eser bu partiyle açılır. Sonra Ayarlar'dan değiştirebilirsin.",
    ayarAciklama: 'Her eser bu partiyle açılır. Eserde başka bir partiyi seçersen o eser onunla açılır.',
    onayNotu: 'Partine dokununca bu bilgilendirmeyi okumuş ve onaylamış olursun.',
    adlar: { S1: 'Soprano 1', S2: 'Soprano 2', A1: 'Alto 1', A2: 'Alto 2', T1: 'Tenor 1', T2: 'Tenor 2', B1: 'Bas 1', B2: 'Bas 2' } as Record<string, string>,
    bilmiyorum: 'Bilmiyorum',
    bilmiyorumNot: 'Her eser ilk partiyle açılır; eserde istediğin partiyi seçersin.',
    yokBaslik: 'Hangi partiyi çalışacaksın?',
    yok: (ad: string) => `Bu eserde ${ad} partisi yok. Çalışacağın partiyi seç; bu eser bir dahaki sefere onunla açılır.`,
    kaydedildi: (ad: string) => `Partin ${ad} olarak kaydedildi.`,
  },
  /** EK3 X3: alt partiler (Android: res/values/strings_altparti.xml). Korist bir kez seçime yönlendirilir. */
  altParti: {
    secimBaslik: (ad: string) => `${ad} ikiye bölünmüş`,
    secimMetni: (ad: string) => `Bu eserde ${ad} 1 ve ${ad} 2 ayrı notalar söylüyor. Sen hangisindesin? Seçimin sonraki eserlerde de geçerli; Ayarlar'dan değiştirebilirsin.`,
  },
  /** Görev 7 §6.3: cihaz kontrolü sihirbazı (Android ile aynı adımlar; web'de nota okuma yok). */
  cihaz: {
    baslik: 'Cihaz kontrolü',
    ayarAciklama: 'Mikrofon, gecikme, kulaklık ve ekranı adım adım ölçer; sonucu bir rapor olarak paylaşabilirsin. Ses kaydı saklanmaz.',
    adimSayaci: (i: number, n: number) => `Adım ${i} / ${n}`,
    /** Tarayıcı adı tanınmazsa rapor satırındaki ad; adım özetinde rapor satırlarının başlangıçları (çekirdek rapor metniyle aynı). */
    tarayici: 'Tarayıcı',
    adimOnek: { sesli: ['Mikrofon'], gecikme: ['Hoparlör'], cikis: ['Kulaklık'], dinle: ['Dinle'], ekran: ['Ekran', 'Kaydırma'] } as Record<string, string[]>,
    basla: 'Başla', olc: 'Ölç', sonraki: 'Sonraki', atla: 'Bu adımı atla', atlandi: 'kullanıcı atladı',
    olculuyor: 'Ölçülüyor…', yapilamadi: (n: string) => `Önceki adım yapılamadı: ${n}`, kayitAlindi: 'Kayıt alındı.',
    paylas: 'Raporu paylaş', bitir: 'Bitir', panoya: 'Özet panoya kopyalandı.', satir: (i: number) => `Satır ${i}`,
    bipDuyulmadi: 'bipler duyulmadı', cikisYok: 'tarayıcı ses çıkışlarını listelemiyor', dinleYok: 'tarayıcı çalma gecikmesini bildirmiyor',
    izinYok: 'mikrofon izni verilmedi',
    adimlar: {
      giris: { baslik: 'Cihazını adım adım kontrol et', aciklama: 'Birkaç kısa ölçüm yapılır: ortamın gürültüsü, sesinin seviyesi, hoparlör ile mikrofon arasındaki gecikme, ses çıkışları ve ekranın akıcılığı. Her adımı atlayabilirsin. Ölçümler yalnız bu cihazda kalır; raporu sen paylaşmadıkça hiçbir yere gitmez.' },
      sessiz: { baslik: 'Sessizlik', aciklama: 'Ölç\'e bas ve iki saniye hiç ses çıkarma. Ortamın gürültüsü ölçülür.' },
      sesli: { baslik: 'Bir nota söyle', aciklama: 'Ölç\'e bas ve iki saniye rahat bir sesle "aaa" diye söyle. Sesinle gürültü arasındaki fark ölçülür.' },
      gecikme: { baslik: 'Hoparlör ve mikrofon gecikmesi', aciklama: 'Kulaklığı çıkar, sesi aç ve Ölç\'e bas. Sekiz kısa bip çalınır ve mikrofonla dinlenir; yaklaşık on saniye sürer.' },
      cikis: { baslik: 'Ses çıkışları', aciklama: 'Kulaklıkla çalışacaksan şimdi tak, sonra Ölç\'e bas. Tarayıcının gösterdiği ses çıkışları listelenir.' },
      dinle: { baslik: 'Dinle gecikmesi', aciklama: 'Ölç\'e bas. Tarayıcının bildirdiği çalma gecikmesi okunur (ses duyulmaz).' },
      ekran: { baslik: 'Ekran akıcılığı', aciklama: 'Aşağıdaki liste üç saniye kendiliğinden kayar; ekrana dokunma.' },
      rapor: { baslik: 'Rapor hazır', aciklama: 'Raporu grubun sorumlusuyla ya da geliştiriciyle paylaşabilirsin. Paylaşılan dosya yalnız aşağıdaki sayıları içerir.' },
    },
  },
  ayarlar: {
    baslik: 'Ayarlar',
    geri: 'Eserlere dön',
    partin: 'Partin',
    yardim: 'Yardım',
    gizlilik: 'Gizlilik',
    hakkinda: 'Hakkında',
    // EK3 X0
    gelistirici: 'Geliştirici yardımı',
    gelistiriciAciklama: 'Sonuç ekranına "Bu sonuç yanlış" düğmesini ekler. Uygulama yanlış puan verdiğinde geliştiriciye kendin gönderebileceğin bir dosya hazırlar. Açıkken söylediğin ses, dosyaya eklemeyi seçersen diye yalnız bu sekmede tutulur; sekmeyi kapatınca silinir.',
  },
  /** EK3 X0: "Bu sonuç yanlış" hata dosyası (src/hata-paketi.ts) */
  hata: {
    dugme: 'Bu sonuç yanlış',
    baslik: 'Bu sonuç yanlış mı?',
    aciklama: 'Bu söyleyişin ölçümleri bir dosyada toplanır. Dosyayı geliştiriciye WhatsApp ya da Drive ile sen gönderirsin.',
    not: 'Kısa not (isteğe bağlı)',
    notOrnek: 'Örneğin: burada doğru söyledim, arkada TV vardı',
    kayitEkle: 'Ham kaydı ekle',
    kvkk: 'Ses kaydın yalnız bu cihazda dosyaya eklenir; uygulama onu hiçbir yere göndermez. Dosyayı kime göndereceğine sen karar verirsin. İşaretlemezsen dosyada ses olmaz, yalnız ölçümler olur.',
    hazirla: 'Dosyayı hazırla',
    vazgec: 'Vazgeç',
    paylasimMetni: (eser: string) => `Nota Uyumu hata dosyası: ${eser}`,
    indirildi: 'Hata dosyası indirildi. Geliştiriciye WhatsApp ya da Drive ile gönderebilirsin.',
    hazirlanamadi: 'Hata dosyası hazırlanamadı.',
  },
  // KVKK bilgilendirmesi (docs/GOREV-4.md §0.1); başlık, gövde ve düğme metni Ekrem'in onayladığı biçimde
  onay: {
    baslik: 'Başlamadan önce',
    govde: "Bu sayfa GitHub'ın sunucularında barındırılıyor. Sayfayı açtığında IP adresin GitHub'ın yurt dışındaki sunucularında kayda geçebilir. Ses kayıtların ve nota dosyaların telefonundan çıkmaz.",
    dugme: 'Anladım, devam et',
    gizlilikOku: 'Gizlilik metnini oku',
    gizlilikBasligi: 'Gizlilik',
    gizlilikEk: 'Onayın yalnız bu tarayıcıda saklanır. Geri almak istersen Ayarlar\'daki "Gizlilik onayını geri al" bağlantısına dokun. Sonra paket açmak ya da çalışmak istediğinde yeniden sorulur.',
    geriAl: 'Gizlilik onayını geri al',
    geriAlindi: 'Onayın geri alındı. Paket açmak ya da çalışmak istediğinde yeniden sorulur.',
  },
  /** GOREV-7 B1: Lisanslar penceresi (src/lisanslar.ts); bileşen adları ve açıklamaları app/src/main/assets/lisans/bilesenler.json'dan */
  lisanslar: {
    baslik: 'Lisanslar',
    giris: 'Nota Uyumu açık kaynak, GNU AGPL-3.0 ile lisanslı. Bu sürümün kaynak kodu:',
    kaynakBag: (etiket: string) => `Kaynak kodu, ${etiket}`,
    agplMetni: 'GNU AGPL-3.0 metni',
    grupWeb: 'Bu oynatıcıda',
    grupUygulama: 'Android uygulamasında',
    grupGelistirme: 'Yalnız geliştirme ve testte',
    gelistirmeNot: 'Bunlar oynatıcıya ve uygulamaya girmez, yalnız derlemede ve testte kullanılır.',
    ozet: (ad: string, lisans: string) => `${ad}, ${lisans}`,
    paketSayisi: (n: number) => `${n} paket`,
    projeSayfasi: (ad: string) => `${ad} proje sayfası`,
    lisansMetni: 'Lisans metni',
    notice: 'Telif bildirimi',
    yuklenemedi: 'Lisans metni yüklenemedi. Sayfayı yenileyip yeniden dene.',
  },
  rapor: {
    baslik: 'Sorun raporu',
    paylasimBasligi: 'Nota Uyumu sorun raporu',
    ilkSatir: 'Nota Uyumu sorun raporu (web)',
    tarih: (t: string) => `Tarih: ${t}`,
    surum: (s: string) => `Sürüm: ${s}`,
    tarayici: (s: string) => `Tarayıcı: ${s}`,
    ekran: (ekran: string, w: number, h: number, eser: number, anaEkran: boolean) =>
      `Ekran: ${ekran}, ${w}×${h}, kitaplıkta ${eser} eser, ${anaEkran ? 'ana ekrandan' : 'tarayıcıdan'}`,
    sonIletiler: 'Son iletiler:',
    yok: '(yok)',
    neYapiyordun: 'Ne yapıyordun? (buraya bir iki cümle yaz)',
    hata: (m: string) => `Hata: ${m}`,
    sesGirmez: 'Ses kaydın bu rapora girmez.',
    paylas: 'Paylaş',
    panoya: `Rapor panoya kopyalandı. WhatsApp'a yapıştırabilirsin.`,
    hataGunlugu: 'Hata günlüğü:',
  },
  /** GOREV-6 D5: önceki açılışta yakalanmamış hata olduysa bir kez sorulur. */
  cokme: {
    baslik: 'Uygulama kapandı',
    soru: 'Uygulama beklenmedik şekilde kapandı. Hata raporunu paylaşmak ister misin?',
    aciklama: 'Rapor bu telefonda hazırlanır ve yalnız sen gönderirsen gider. Ses kaydın ve notaların rapora girmez.',
    paylas: 'Raporu paylaş',
    simdiDegil: 'Şimdi değil',
  },
  /** GOREV-6 D5: çalışma sırasında dışarıdan gelen kesintiler. */
  // EK2 E4: platform sınırı (docs/PLATFORM-SINIRLARI.md): iOS'ta tarayıcı arka planda mikrofonu kapatır
  arkaPlan: {
    iosEkranAcik: "iPhone'da kayıt sırasında ekranı açık tut. Ekran kilitlenirse ya da başka uygulamaya geçersen kayıt durur.",
  },
  kesinti: {
    kulaklik: "Kulaklık çıkınca çalma durdu. Kulaklığı takıp yeniden başlat ya da Eşliksiz söyle'yi seç.",
    arama: 'Arama ya da başka bir uygulama sesi aldığı için çalışma durdu. Yeniden başlatabilirsin.',
    gizlendi: 'Uygulamadan çıkıldığı için çalışma durdu. Yeniden başlatabilirsin.',
  },
  paket: {
    acildi: (baslik: string, sayi: number) => (sayi === 1 ? `${baslik} açıldı.` : `${baslik} açıldı: ${sayi} eser.`),
    aciliyor: 'Paket açılıyor…',
    acilamadi: 'Paket açılamadı. Dosya bozuk olabilir; şeften yeniden göndermesini iste.',
    yerYok: 'Telefonda yer kalmadı. Kullanmadığın eserleri sil, sonra paketi yeniden aç.',
    paketDegil: 'Bu dosya bir Koro Paketi değil. Gruptaki, adı .notauyumu (eski paketlerde .nuk) ile biten dosyayı seç.',
    cokBuyuk: 'Paket çok büyük (300 MB üstü). Şeften daha küçük bir paket iste.',
    eksikInmis: 'Paket açılamadı. Dosya eksik inmiş olabilir; WhatsApp\'tan yeniden indir.',
    manifestYok: 'Bu dosya bir Koro Paketi değil (paket.json yok).',
    notaEksik: (baslik: string) => `Pakette "${baslik}" notası eksik. Şeften paketi yeniden göndermesini iste.`,
  },
  // EK2 E1: güvenli içe aktarma ret iletileri (kod → metin; Android karşılığı res/values/strings_ice.xml). Web yalnız
  // koro paketi açar. Teknik ayrıntı iletide değil, "Ayrıntılar" altında.
  ice: {
    turler: {
      PDF: 'bir PDF dosyası', PNG: 'bir fotoğraf', JPEG: 'bir fotoğraf', HEIC: 'bir fotoğraf', GIF: 'bir görsel', WEBP: 'bir görsel',
      WAV: 'bir ses kaydı', MP3: 'bir ses kaydı', M4A: 'bir ses kaydı', OGG: 'bir ses kaydı', FLAC: 'bir ses kaydı',
      MP4_VIDEO: 'bir video', APK: 'bir uygulama kurulum dosyası (APK)', BELGE: 'bir belge (Word, Excel ya da benzeri)',
      ZIP: 'başka bir uygulamanın ZIP arşivi', MXL: 'bir MusicXML nota dosyası', MUSICXML: 'bir MusicXML nota dosyası',
      XML: 'bir web sayfası ya da XML dosyası', JSON: 'bir metin dosyası', METIN: 'bir metin dosyası',
    } as Record<string, string>,
    turBilinmiyor: 'tanınmayan bir dosya',
    oneriEserHazirla: 'Notayı eklemek için Android uygulamasındaki Eser hazırla\'yı kullan.',
    oneriPaket: 'Gruptaki, adı .notauyumu ile biten dosyayı seç.',
    yanlisTur: (tur: string) => {
      const ad = M.ice.turler[tur] ?? M.ice.turBilinmiyor
      const sayfa = tur === 'PDF' || tur === 'PNG' || tur === 'JPEG' || tur === 'HEIC' || tur === 'GIF' || tur === 'WEBP'
      return `Bu bir Koro Paketi değil, ${ad}. ${sayfa ? M.ice.oneriEserHazirla : M.ice.oneriPaket}`
    },
    kodlar: {
      BOS_DOSYA: 'Bu dosya boş (0 bayt), büyük ihtimalle tam inmemiş. Yeniden indirip tekrar dene.',
      COK_BUYUK: 'Bu dosya çok büyük; burada en çok 500 MB açılır. Doğru dosyayı seçtiğine bak.',
      ZIP_BOZUK: 'Paket bozuk, açılamıyor. Paketi gönderen kişiden yeniden göndermesini iste.',
      ZIP_KESIK: 'Paket açılamadı. Dosya eksik inmiş olabilir; WhatsApp\'tan yeniden indir, sonra yeniden aç.',
      ZIP_YOL_ASIMI: 'Bu paket güvenli olmadığı için açılmadı: içindeki dosyalar klasör dışına yazılmak istiyor. Paketi gönderen kişiye haber ver.',
      ZIP_BOMBASI: 'Bu paket açılınca yüzlerce kat büyüyor; güvenli olmadığı için açılmadı. Paketi gönderen kişiye haber ver.',
      ZIP_COK_DOSYA: 'Bu arşivde binlerce dosya var, Koro Paketine benzemiyor. Gruptaki, adı .notauyumu ile biten dosyayı seç.',
      PAKET_DEGIL: 'Bu bir Koro Paketi değil, başka bir uygulamanın ZIP arşivi. Gruptaki, adı .notauyumu ile biten dosyayı seç.',
      MANIFEST_BOZUK: 'Paketin bilgi dosyası bozuk, paket açılamıyor. Paketi gönderen kişiden yeniden göndermesini iste.',
      SURUM_YENI: 'Bu paket Nota Uyumu\'nun daha yeni bir sürümüyle hazırlanmış. Sayfayı yenile, sonra paketi yeniden aç.',
      PAKETTE_ESER_YOK: 'Bu pakette söylenebilecek eser yok. Paketi gönderen kişiden doğru paketi istemeyi dene.',
      NOTA_BOZUK: 'Paketteki nota okunamadı, paket açılmadı. Paketi gönderen kişiden yeniden göndermesini iste.',
      SES_BOZUK: 'Paketteki ses kaydı çözülemedi. Paketi gönderen kişiden yeniden göndermesini iste.',
      DEPOLAMA_DOLU: 'Telefonda yer kalmadı. Kullanmadığın eserleri sil, sonra paketi yeniden aç.',
      OKUNAMADI: 'Dosya okunamadı. Dosyayı yeniden indirip tekrar dene.',
      BEKLENMEYEN: 'Dosya açılırken beklenmeyen bir sorun çıktı; sayfa çalışmaya devam ediyor. Kitaplığın altındaki sorun bildir bağlantısıyla ayrıntıları gönderebilirsin.',
    } as Record<string, string>,
    ayrintilar: 'Ayrıntılar',
  },
  eser: {
    akordaNota: (olcu: string) => `Akorda notanı duy (${olcu}. ölçü)`,
    akorDurdur: 'Akoru durdur',
    bulunamadi: 'Eser bu cihazda yok. Paketi yeniden aç.',
    geri: 'Eserlere dön',
    olcuSayisi: (n: number) => `${n} ölçü`,
    vurusDk: (n: number) => `${n} vuruş/dk`,
    partin: 'Partin',
    parti: 'Parti',
    enIyi: 'en iyi',
    partiAltSatiri: (aralik: string, nota: number) => `${aralik}, ${nota} nota`,
    calisma: 'Çalışma',
    tempo: 'Tempo',
    tempoKayittaki: (t: number) => `Kayıttaki tempo, %${t}`,
    tempoDegeri: (t: number, bpm: number | null) => `%${t}${bpm !== null ? `, ${bpm} vuruş/dk` : ''}`,
    kayittanNot: 'Notalar ve puanlama çalışma sesinin zamanlamasını izler, yavaşlamalar ve duraklamalar dâhil.',
    dokunTempo: 'Tempoyu dokunarak ver',
    dokunDevam: (n: number) => `Dokunmaya devam et (${n})`,
    dokunSonuc: (bpm: number, t: number) => `${bpm} vuruş/dk, tempo %${t}`,
    olculer: 'Ölçüler',
    olculerHepsi: (ilk: string, son: string) => `hepsi, ${ilk}–${son}`,
    olculerAralik: (ilk: string, son: string) => `${ilk}–${son}`,
    ilkOlcu: 'İlk ölçü',
    sonOlcu: 'Son ölçü',
    titizlik: 'Ne kadar titiz?',
    toleranslar: [[25, 'Normal'], [40, 'Rahat']] as Array<[number, string]>,
    tolerans: (ad: string, cent: number) => `${ad}, ±${cent} cent`,
    ses: 'Ses',
    kendiPartin: 'Kendi partin',
    digerPartiler: 'Diğer partiler',
    piyano: 'Piyano eşliği',
    calismaSesi: 'Çalışma sesi',
    calismaSesiHiz: (t: number) => `, %${t} hızda, perdesi korunur`,
    duzey: (g: number) => `%${Math.round(g * 100)}`,
    metronom: 'Metronom',
    oktav: 'Oktav farkını affet (ör. erkek, kadın partisini çalışırken)',
    kulaklik: 'Kulaklık takılı',
    kulaklikNot: 'Kulaklık yoksa söylerken kendi partin çalmaz; mikrofon yalnız seni duysun. Kablolu kulaklıkla ölçüm daha doğru olur.',
    kulaklikIpucu: 'Kulaklıkla bütün partiler çalar. Kulaklık yoksa eşliksiz söylersin: başlangıç notasından sonra uygulama susar.',
    gecikmeAyari: 'Gecikme ayarı',
    gecikme: 'Gecikme',
    ms: (n: number) => `${n} ms`,
    gecikmeOlcNot: `Kulaklığı çıkar, telefonu sessiz bir odada bırak ve Gecikmeyi ölç'e dokun. Birkaç saniye kısa bipler çalar, mikrofon onları ne kadar geç duyduğunu ölçer.`,
    gecikmeOlc: 'Gecikmeyi ölç',
    dinliyor: 'Dinliyor…',
    gecikmeElleNot: 'Çizgin notalardan hep sonra geliyorsa artır, önce geliyorsa azalt. Bluetooth kulaklıkta çoğu zaman 250–350 ms uyar.',
    gecikmeOlculemedi: 'Ölçülemedi: bipler net duyulmadı. Kulaklığı çıkar, sesi aç, sessiz bir yerde yeniden dene.',
    gecikmeOlculdu: (ms: number) => `Gecikme ${ms} ms ölçüldü ve ayarlandı.`,
    gecikmeIzin: 'Ölçüm için mikrofon izni gerekli. Adres çubuğundaki kilit simgesinden mikrofona izin ver.',
    sil: 'Eseri bu cihazdan sil',
    silOnay: (baslik: string) => `${baslik} bu cihazdan silinsin mi? En iyi sonuçların silinmez; eseri yeniden eklersen yerinde olur. Sildikten sonra 10 saniye içinde geri alabilirsin.`,
    silindi: 'Eser silindi.',
    geriAl: 'Geri al',
    geriAlindi: 'Eser geri alındı.',
    dinle: 'Dinle',
    soyle: 'Söyle',
  },
  /** Eserin formu (tekrarlar ve dönüşler). Web'de yalnız gösterilir; düzeltme Android'de yapılır (KARARLAR K-021). */
  form: {
    baslik: 'Tekrarlar ve dönüşler',
    calmaSirasi: 'Çalınma sırası',
    senDuzelttin: 'Şefin bu formu elle düzeltti.',
    aciklama: 'Dinlerken ve söylerken ölçüler bu sırayla gelir. Bir yanlışlık görürsen şefine söyle; şef Android uygulamasında düzeltip paketi yeniden gönderir.',
    // Çekirdekteki Form.metin bu kalıplarla kurar (%1$s, %2$s yer tutucu)
    sablon: {
      tekrarYok: 'Tekrar yok',
      kez: '%1$s → %2$s kez',
      dolap: 'dolap %1$s: %2$s',
      ds: 'D.S. (%1$s)',
      dc: 'D.C. (%1$s)',
      alCoda: ' al Coda (%1$s → %2$s)',
      alFine: ' al Fine (%1$s)',
      donusteTekrarli: 'dönüşte tekrarlar alınır',
      ayirici: '; ',
    },
  },
  /** Söyle'ye basınca sorulur (K-024): tarayıcı kulaklığı güvenilir algılayamaz. */
  soyleSoru: {
    baslik: 'Kulaklık takılı mı?',
    metin: 'Uygulama hoparlörden çalarken mikrofon onu da duyar ve puan anlamsız olur. Kulaklık tak ya da eşliksiz söyle: başlangıç notası çalar, sonra uygulama susar. Tempoyu ekrandaki vuruştan izlersin.',
    akor: 'Başlangıçta akoru da çal',
    kulaklikTak: 'Kulaklık tak',
    esliksiz: 'Eşliksiz söyle',
    bekle: `Kulaklığı tak, sonra Başla'ya bas.`,
    basla: 'Başla',
    vazgec: 'Vazgeç',
  },
  calisma: {
    geri: 'Durdur ve geri dön',
    dinliyorsun: 'Dinliyorsun',
    soyluyorsun: 'Söylüyorsun',
    tempo: (metin: string) => `, ${metin}`,
    porte: 'Kayan porte: hedef notalar ve senin sesin',
    /** Görev 7 §5.1: görünüm seçimi (porte varsayılan, piyano rulosu ikinci görünüm). */
    gorunum: 'Görünüm',
    gorunumPorte: 'Porte',
    gorunumRulo: 'Piyano rulosu',
    digerleriniGizle: 'Öbür partileri gizle',
    porteGorunumu: (parti: string) => `Nota: ${parti} partisi vurgulu, imleç çalınan yerde`,
    /** EK3 X2: Söyle sonrası kayıttan ölçüm sürerken (ilerleme göstergesi ve ekran okuyucu metni). */
    inceleniyor: 'Söylediğin inceleniyor, biraz bekle…',
    kendiOnde: 'Kendi partin önde çalıyor.',
    esliksizDurum: 'Eşliksiz: başlangıç notasından sonra ses yok. Tempo ekrandaki vuruşta.',
    vurusGostergesi: 'Tempo vuruşu',
    vurus: (sira: number, sayi: number) => `Vuruş ${sira} / ${sayi}`,
    hoparlorAyar: 'Hoparlör modu: ses ayarlanıyor… Kısa bir tarama sesi duyacaksın.',
    hoparlorDurum: (durum: string) => `Hoparlör modu: ${durum}. Kendi partin çalmaz.`,
    durdur: 'Durdur',
    bitir: 'Bitir',
    olcu: (etiket: string) => olcuAdi(etiket),
    sesBaslamadi: 'Ses başlatılamadı. Sayfayı yenileyip yeniden dene.',
    eslikAcilamadi: 'Çalışma sesi bu tarayıcıda açılamadı; yerine notalardan üretilen ses çalacak.',
    esnetiliyor: (t: number) => `Çalışma sesi %${t} hıza ayarlanıyor…`,
    mikIzinYok: 'Mikrofon izni verilmedi. Tarayıcının adres çubuğundaki kilit simgesinden mikrofona izin ver, sonra yeniden dene.',
    mikYok: 'Mikrofon bulunamadı. Kulaklığın mikrofonunu tak ya da telefonun kendi mikrofonunu dene.',
    mikDesteklenmiyor: 'Bu tarayıcı mikrofonu desteklemiyor. Telefonda Chrome ya da Safari ile aç.',
    baslatilamadi: 'Başlatılamadı. Sayfayı yenileyip yeniden dene.',
    gizlendi: 'Başka uygulamaya geçtiğin için söyleme durdu, mikrofon kapandı.',
    puanYok: 'Bu ortamda güvenilir puan verilemedi. Puan için kulaklık tak ya da sesi kıs.',
    puanYankiBaskin: 'Telefonun sesi senin sesinden yüksek geldi, puan verilmedi. Telefonun sesini kıs ya da kulaklık tak.',
    kisaKayit: 'Değerlendirmek için biraz daha uzun söyle.',
    sesYoluDegisti: 'Ses yolu değişti: puan için baştan başlat (ses yeniden ayarlanır)',
    oturmadi: 'Kayıt burada notaya tam oturmadı',
    // GOREV-5 T4: cent ve nota adı aynı referansa (hedefe) bağlı; ekli adlar çekirdekten gelir ("Mi5'ten", "Fa5'e")
    canliTiz: (hedeften: string, cent: number) => `${hedeften} ${cent} cent tiz`,
    canliPes: (hedeften: string, cent: number) => `${hedeften} ${cent} cent pes`,
    canliTam: (hedef: string) => `Tam ${hedef}`,
    canliYakin: (yakina: string) => ` (${yakina} yakın)`,
  },
  /** Görev 7 §5.3: renk açıklaması (Android strings.xml renk_* ile aynı metin). */
  renkler: {
    baslik: 'Renklerin anlamı',
    yesil: 'Yeşil: perde yerinde.',
    sari: 'Sarı: biraz pes ya da tiz.',
    kirmizi: 'Kırmızı: perde kaçtı.',
    gri: 'Gri: bu kısım değerlendirilemedi.',
    cubuk: 'Çubuklar söyleyeceğin notalar, renkli çizgi senin sesin.',
    anladim: 'Anladım',
  },
  /** V16 (Android V2, V9, V12): "İlk notanı bul" ve "Zor aralıkları çalış". */
  ilkNota: {
    dugme: 'İlk notanı bul',
    baslik: (ad: string) => `İlk notan: ${ad}`,
    caliyor: 'Notayı dinle.',
    soyle: 'Şimdi söyle ya da mırıldan, sesini tut.',
    icinde: 'Tam üstünde, tut.',
    pes: (c: number) => `${c} cent pes, biraz yükselt.`,
    tiz: (c: number) => `${c} cent tiz, biraz alçalt.`,
    oktavPes: 'Bir oktav pes söylüyorsun.',
    oktavTiz: 'Bir oktav tiz söylüyorsun.',
    buldun: 'Buldun. Bu notayla başlayabilirsin.',
    sureDoldu: 'Bu sefer bulunamadı. Notayı bir daha dinle.',
    mikrofonYok: 'Mikrofon açılamadı. Mikrofon iznini kontrol et.',
    aciklama: (c: number) => `Sesini ±${c} cent içinde yaklaşık bir saniye tutunca "Buldun" der. Kulaklık gerekmez: uygulama önce çalar, sonra dinler.`,
    tekrar: 'Tekrar dinle',
    sonraki: 'Sonraki',
    ilerleme: 'Notayı tutma süresi',
    zorDugme: (n: number) => `Zor aralıkları çalış (${n})`,
    zorBaslik: (i: number, n: number, a: string, b: string, olcu: string) => `Aralık ${i}/${n}: ${a} → ${b} (${olcu}. ölçü)`,
    zorCaliyor: (a: string, b: string) => `${a} çalıyor. Sonra ${b} notasını söyle.`,
    zorBuldun: 'Buldun. Aralığı tuttun.',
  },
  sonuc: {
    sefDosyasi: 'Şef için sonuç dosyası gönder',
    sefDosyasiMetni: (eser: string, parti: string) => `${eser}, ${parti}: Nota Uyumu sonuç dosyası. Şef dosyaya dokunup Nota Uyumu ile açınca koro özetine eklenir.`,
    sefDosyasiIndirildi: 'Sonuç dosyası indirildi. WhatsApp ile şefe belge olarak gönderebilirsin.',
    girisGec: (olcu: string, sn: string) => `${olcu}. ölçüde geç girdin (yaklaşık ${sn} sn).`,
    girisErken: (olcu: string, sn: string) => `${olcu}. ölçüde erken girdin (yaklaşık ${sn} sn).`,
    girisGecBolum: (olcu: string, sn: string) => `${olcu}. bölümde geç girdin (yaklaşık ${sn} sn).`,
    girisErkenBolum: (olcu: string, sn: string) => `${olcu}. bölümde erken girdin (yaklaşık ${sn} sn).`,
    girisDaha: (n: number) => `Zamanlaması kayan ${n} giriş daha var.`,
    girisGenelGec: (sn: string) => `Girişlerinin çoğu yaklaşık ${sn} sn geç. Kulaklık gecikmesi yanlış ölçülmüş de olabilir: Gecikme ayarı bölümünde Gecikmeyi ölç'e bas.`,
    girisGenelErken: (sn: string) => `Girişlerinin çoğu yaklaşık ${sn} sn erken. Kulaklık gecikmesi yanlış ölçülmüş de olabilir: Gecikme ayarı bölümünde Gecikmeyi ölç'e bas.`,
    kendiniDinle: 'Söyleyişini dinle',
    kendiniDinleDurdur: 'Dinlemeyi durdur',
    kendiSesiYok: 'Kayıtta dinlenecek ses yok.',
    geri: 'Esere dön',
    genel: 'Genel sonuç: ',
    hukum: (a: number) => (a >= 0.9 ? 'Temiz söyledin.' : a >= 0.75 ? 'İyi gidiyor.' : a >= 0.55 ? 'Yerine oturuyor.' : 'Bu bölüme biraz daha zaman ver.'),
    temizOlcu: (toplam: number, temiz: number) => `${toplam} ölçünün ${temiz} tanesinde perde yerindeydi.`,
    enIyi: 'Bu partideki en iyi sonucun.',
    // Görev 7 §6.1: ilerleme geçmişi (Android strings.xml gecmis_* ile aynı metin)
    /** Görev 7 §6.2: paketteki parti kaydında öbür partiler duyuluyor (Android kayit_kalitesi_notu ile aynı). */
    kayitKalitesi: 'Bu eserin çalışma kaydında öbür partiler de duyuluyor; puanlar yol gösterici.',
    gecmisBaslik: 'Son denemelerin',
    gecmisAciklama: (n: number, ...yuzdeler: number[]) => `Son ${n} denemenin genel sonucu, eskiden yeniye: ${yuzdeler.map((y) => `%${y}`).join(', ')}.`,
    gecmisGelisme: (bolum: boolean, etiket: string, once: number, sonra: number) =>
      `Geçen haftaya göre en çok gelişen ${bolum ? 'bölüm' : 'ölçü'} ${etiket}: yüzde ${once} iken şimdi yüzde ${sonra}.`,
    puanVerilmedi: (oran: number) => `Notaların yalnız ${yuzdeIyelik(oran)} hoparlör yüzünden güvenle değerlendirilebildi; puan verilmedi. Puan için kulaklık tak.`,
    /** EK3 X2: Söyle sonrası kapı notaların çoğunu kapattı (Android strings.xml kapi_puan_yok ile aynı metin). */
    puanVerilmediKapi: 'Arka planda konuşma ya da başka bir ses vardı; puan verilmedi. Bu bölümü sessiz bir yerde yeniden söyle.',
    /** Görev 7 Ek 1 §1.4: değerlendirilemeyen notaların nedenleri (Android strings.xml neden_* ile aynı metin). */
    nedenOzet: (n: Array<[string, number]>) => 'Değerlendirmediğim notalar: ' + n.map(([k, s]) =>
      k === 'kisa' ? `${s} nota çok kısaydı` : k === 'belirsiz' ? `${s} notada perdeni güvenle ölçemedim`
        : k === 'hizalama' ? `${s} notada kayıt notaya tam oturmadı` : `${s} notada sesin net ayırt edilemedi`).join(', ') + '.',
    /** K-115: gri notalar tek kutuda (Android gri_puan_tabani / puan_tabani / sessiz_yer_onerisi ile aynı metin). */
    kismen: (disarida: number, icerde: number) =>
      `Notaların %${disarida} kadarı değerlendirilemedi (gri). Puan, değerlendirilen %${icerde} kadarından hesaplandı.`,
    puanTabani: (icerde: number) => `Puan, değerlendirilen %${icerde} kadarından hesaplandı.`,
    sessizYer: 'Biraz daha gür söylersen ya da sessiz bir yerde çalışırsan daha doğru sonuç alırsın.',
    olcuOrani: (oran: number) => `Değerlendirilen ölçü oranı %${oran}. Kayıt öbür ölçülerde notaya tam oturmadı; o ölçüler gri ve puana katılmadı.`,
    kayitKontrol: 'Bir bölümün yarısından çoğunda kayıt notaya oturmadı. Kaydın bu esere ait olduğunu ve formun (tekrarlar, dolaplar, D.S.) doğru okunduğunu kontrol et.',
    azDuyuldu: (oran: number) => `Mikrofon seni notaların yalnız ${yuzdeIyelikBulunma(oran)} duydu. Telefonu biraz yaklaştır ya da daha gür söyle.`,
    olculer: 'Ölçüler',
    olcuEtiketi: (etiket: string, yuzde: number) => `${olcuAdi(etiket)}: yüzde ${yuzde}. Yalnız bu ölçüyü çalış`,
    olcuIpucu: 'Bir ölçüye dokun, yalnız onu çalış.',
    // GOREV-5 T5: en fazla 3 döngü, her biri en fazla 2 ölçü
    zorBaslik: 'Zor yerleri çalış',
    zorYer: (aralik: string) => `Zor yeri çalış: ${aralik}`,
    /** K-093 (v7 P3): zor yerin türü (Android strings.xml zor_yer_ipucu_* ile aynı metin). */
    zorIpucu: (aralik: string, tur: 'pes' | 'tiz' | 'sessiz' | 'atlama', cent: number, yarimSes = 0) => tur === 'sessiz'
      ? `${aralik}: notaların çoğunda sesin duyulmadı. Girişleri ve nefes yerlerini kontrol et.`
      : tur === 'atlama'
        ? `${aralik}: sapan notaların çoğu geniş bir atlamadan sonra geliyor (en genişi ${aralikAdi(yarimSes)}). Atlamanın iki notasını önce ayrı ayrı, yavaşça söylemek önerilir.`
        : `${aralik}: notaların çoğu ${tur} kaldı (ortanca ${cent} cent).`,
    // K-091 (v7): oturumlar arası çalışma planı (Android strings.xml calisma_plani_* ile aynı metin)
    planBaslik: 'Birkaç denemedir zorlandığın yerler',
    planDugme: (aralik: string, tempo: number | null) => (tempo == null ? aralik : `${aralik}, tempo %${tempo}`),
    planNot: (deneme: number, zayif: number, tempo: number | null) => `Son ${deneme} denemenin ${zayif} tanesinde burada zorlandın.` +
      (tempo == null ? '' : ` Önce yavaş tempoda oturtmak için tempo %${tempo} önerilir.`),
    /** K-105 (v7 P5): Android calisma_plani_once_dinle_* ile aynı metin. */
    planOnceDinleNot: (ortalama: number) => `Bu ölçülerde ortalaman %${ortalama}. Söylemeden önce partini burada bir kez dinlemek önerilir.`,
    planOnceDinle: 'Önce dinle',
    planHizlandir: 'Bu tempoda son iki denemeni temiz söyledin. Bir basamak hızlandırmak önerilir.',
    planHizlandirDugme: (tempo: number) => `Tempo %${tempo} ile çalış`,
    planOturan: (bolum: boolean, etiket: string, once: number, simdi: number) =>
      `${etiket}. ${bolum ? 'bölüm' : 'ölçü'} artık oturdu: önceki denemelerde yüzde ${once} iken son iki denemede yüzde ${simdi}.`,
    // GOREV-5 T6: tavsiye yalnız eğilim en az 15 cent ve notaların en az %30'u sarı ya da kırmızıysa (karar çekirdekte)
    egilimTiz: (cent: number) => `Notaların çoğunda biraz tiz kalıyorsun, ortalama ${cent} cent.`,
    egilimPes: (cent: number) => `Notaların çoğunda biraz pes kalıyorsun, ortalama ${cent} cent.`,
    egilimTizCok: (cent: number) => `Notaların çoğunda tiz kalıyorsun, ortalama ${cent} cent.`,
    egilimPesCok: (cent: number) => `Notaların çoğunda pes kalıyorsun, ortalama ${cent} cent.`,
    egilimDengede: 'Perden dengede; ne pes ne tiz.',
    gonder: 'Sonucumu şefe gönder',
    gonderNot: 'Şefe yalnız sonuç kartı gider; ses kaydın telefonunda kalır.',
    tekrar: 'Tekrar söyle',
    paylasimMetni: (eser: string, parti: string, yuzde: number, zor: string[]) =>
      `${eser}, ${parti}: %${yuzde}` + (zor.length ? `. Zorlandığım ölçüler: ${zor.join(', ')}` : ''),
    kartIndirildi: `Sonuç kartı indirildi. WhatsApp'tan gönderebilirsin.`,
  },
  /**
   * v5 F4: Kontrol (kaydı esere göre denetleme). Android strings_kontrol.xml ile aynı cümleler (teknik terim yok: cent yerine
   * "yarım ses", "biraz pes"); yalnız cihaz sözcüğü ("telefon" yerine "cihaz") ve web'e özgü satırlar farklıdır.
   */
  kontrol: {
    sekmeCalis: 'Çalış',
    sekmeKontrol: 'Kontrol',
    sekmeler: 'Bölümler',
    baslik: 'Kaydını kontrol et',
    aciklama: 'Bir kaydı esere göre dinletip hangi ölçüde hangi notanın pes ya da tiz olduğunu gör. Şimdilik yalnız perde değerlendirilir, ritim değil. Kaydın cihazından çıkmaz.',
    // K-081: kapsam notu (kayıt seçmeden önce)
    kapsamNotu: 'Kontrol yalnız kendi sesinin olduğu kayıtlarda çalışır. Referansı kulaklıktan dinleyerek kaydet; hoparlörden çalan eşlik ya da başka sesler varsa sonuç verilemez.',
    dosyadanSec: 'Dosyadan seç',
    dosyaEtiketi: 'Kontrol edilecek ses dosyası',
    simdiKaydet: 'Şimdi kaydet',
    kaydiBitir: 'Kaydı bitir',
    kayitSuruyor: (sure: string) => `Kayıt sürüyor: ${sure}`,
    kayitAcilamadi: 'Kayıt başlatılamadı. Mikrofon izni verilmemiş ya da başka bir uygulamada açık olabilir.',
    kayitYok: 'Bu tarayıcı kayıt yapamıyor. Bir ses dosyası seçebilirsin.',
    kayitKisa: 'Kayıt çok kısa. En az iki saniye söyle.',
    /** K-109: kayıtta ses yok (Android kontrol_kayit_sessiz ile aynı). */
    kayitSessiz: 'Kayıtta ses duyulmadı. Mikrofonun önü açık olsun, telefonu yakına koyup yeniden kaydet ya da başka bir kayıt seç.',
    sesAcilamadi: 'Bu ses dosyası açılamadı. Başka bir dosya ya da biçim dene.',
    esersiz: 'Kontrol için önce bir eser gerekir. Notayı telefonda hazırla ya da paket olarak aç.',
    kitapligaGit: 'Kitaplığa git',
    eserEtiketi: 'Hangi esere göre kontrol edilsin?',
    partiEtiketi: 'Hangi partiyi söyledin?',
    // web'de ekran kapalı analiz ve bildirim yok (tarayıcı sınırı; Android'de ağır iş sürer ve bildirim gelir)
    sekmeKapatma: 'Analiz sürerken bu sekme açık kalmalı. Ekran kilitlenirse ya da başka bir uygulamaya geçersen tarayıcı analizi durdurabilir; bitince bildirim de gelmez.',
    analiz: 'Kayıt kontrol ediliyor',
    analizHata: 'Kayıt kontrol edilemedi. Sayfayı yenileyip yeniden dene.',
    gecmis: 'Geçmiş',
    gecmisBos: 'Henüz kontrol yok. Bir kayıt seç ya da şimdi kaydet.',
    gecmisBaslik: (eser: string, tarih: string) => `${eser}, ${tarih}`,
    gecmisOzet: (bas: number, son: number, yuzde: number) => `Ölçü ${bas}–${son}, notaların %${yuzde} doğru`,
    gecmisOzetYok: (bas: number, son: number) => `Ölçü ${bas}–${son}, doğru oranı hesaplanamadı`,
    gecmisOzetEslik: (bas: number, son: number) => `Ölçü ${bas}–${son}, eşlik nedeniyle puan yok`,
    gecmisAc: (eser: string) => `${eser} kontrol sonucunu aç`,
    kaydiSil: 'Kaydı sil',
    silBaslik: 'Bu kontrol silinsin mi?',
    silMetni: 'Ses kaydı ve sonuç bu cihazdan kaldırılır. 10 saniye içinde geri alabilirsin.',
    silindi: 'Kontrol silindi',
    geriAlindi: 'Kontrol geri geldi',
    vazgec: 'Vazgeç',
    // yer sorusu
    soruBaslik: 'Başlangıç ölçüsünü seç',
    soruMetni: 'Kaydın eserde nerede başladığını bulamadım. Söylemeye başladığın ölçünün numarasını yaz.',
    soruAlan: 'Başlangıç ölçüsü',
    soruTamam: 'Yeniden kontrol et',
    soruGecersiz: (en: number) => `1 ile ${en} arasında bir ölçü numarası yaz.`,
    // sonuç
    sonucBaslik: 'Kontrol sonucu',
    geri: 'Kontrole dön',
    ozetDogru: (yuzde: number) => `Notaların %${yuzde} doğru`,
    ozetDegerlendirilemeyen: (yuzde: number) => `%${yuzde} değerlendirilemedi`,
    ozetYok: 'Değerlendirilecek yeterli nota yok.',
    ozetBolum: (parti: string, bas: number, son: number) => `${parti} partisi, ölçü ${bas}–${son}`,
    tonDogru: 'Genel olarak perden doğru söyledin.',
    tonPes: (miktar: string) => `Genel olarak ${miktar} pes söyledin. Notalar bu kayma düzeltilerek değerlendirildi.`,
    tonTiz: (miktar: string) => `Genel olarak ${miktar} tiz söyledin. Notalar bu kayma düzeltilerek değerlendirildi.`,
    // hikâye 5: "Mutlak değerlendirme" anahtarı ve yavaş kayma grafiği
    mutlak: 'Mutlak değerlendirme',
    mutlakAciklama: 'Açıkken genel pesliğin ya da tizliğin düzeltilmez; her nota yazılı perdesine göre değerlendirilir.',
    tonPesMutlak: (miktar: string) => `Genel olarak ${miktar} pes söyledin. Mutlak değerlendirme açık: notalar bu kayma düzeltilmeden değerlendirildi.`,
    tonTizMutlak: (miktar: string) => `Genel olarak ${miktar} tiz söyledin. Mutlak değerlendirme açık: notalar bu kayma düzeltilmeden değerlendirildi.`,
    kaymaBaslik: 'Kayıt boyunca ton',
    kaymaDogru: 'perden doğru',
    kaymaOzet: (bas: string, son: string, ek: string) => `Başta ${bas}, sonda ${son}. ${ek}`,
    kaymaPeslesti: 'Kayıt ilerledikçe giderek pesleştin.',
    kaymaTizlesti: 'Kayıt ilerledikçe giderek tizleştin.',
    kaymaSabit: 'Ton kayıt boyunca aşağı yukarı aynı kaldı.',
    kaymaGrafik: (ozet: string) => `Ton grafiği. Noktalar notaların, çizgi genel tonun yazılı perdeden sapması. ${ozet}`,
    kaymaRenkler: 'Orta çizgi yazılı perde; üstü tiz, altı pes.',
    // K-081: eşlik kapısı kayıtta eşlik algıladı: puan ve renkli nota yerine bu ileti
    eslikIleti: 'Bu kayıtta eşlik ya da başka sesler duyuluyor; sonuç verilemez. Kontrol yalnız kendi sesinin olduğu kayıtlarda çalışır. Referansı kulaklıktan dinleyerek yeniden kaydet.',
    hatalarBaslik: 'Ölçü ölçü',
    hataYok: 'Bu bölümde hata görünmüyor.',
    porteBaslik: 'Notalar',
    porteAciklama: (dogru: number, hatali: number, gri: number) => `Notalar: ${dogru} doğru, ${hatali} hatalı, ${gri} değerlendirilemedi`,
    porteRenkler: 'Yeşil doğru, kırmızı hatalı, gri değerlendirilemedi.',
    porteGriAciklama: 'Eşlik nedeniyle bütün notalar gri',
    // hikâye 6: hataya dokun, önce doğrusu sonra kaydın (A/B); Android strings_kontrol.xml kontrol_ab_* ile aynı
    abIpucu: 'Bir satıra dokun: önce doğrusunu, sonra kendi kaydını dinle.',
    abDinle: (metin: string) => `${metin}. Dinle: önce doğrusu, sonra senin kaydın`,
    abBaslik: 'Doğrusu ve senin kaydın',
    abHazirlaniyor: 'Ses hazırlanıyor',
    abDogrusu: 'Önce doğrusu çalıyor',
    abSenin: 'Şimdi senin kaydın çalıyor',
    abTekrar: 'Tekrar dinle',
    abDurdur: 'Durdur',
    abOlmadi: 'Ses çalınamadı.',
    abKayitYok: 'Bu notada senin kaydından dinlenecek bir yer yok. Yalnız doğrusu çalıyor.',
    abSesYok: 'Bu kontrolün ses kaydı bu cihazda saklanmamış. Yalnız doğrusu çalıyor.',
    // hata satırları (teknik terimsiz)
    hPerde: (olcu: number, sira: number, miktar: string, yon: string) => `Ölçü ${olcu}: ${sira}. nota ${miktar} ${yon}`,
    hOktav: (olcu: number, sira: number, yon: string) => `Ölçü ${olcu}: ${sira}. nota bir oktav ${yon}`,
    // K-072 bölüm ritim uyarısı (birkaç notalık bölüm; kırmızı değil, turuncu); olcu "12" ya da "12–14"
    hErken: (olcu: string, sn: string) => `Ölçü ${olcu}: bu girişe erken başladın (bölümde ortalama ${sn} sn önde)`,
    hGec: (olcu: string, sn: string) => `Ölçü ${olcu}: bu girişe geç başladın (bölümde ortalama ${sn} sn geride)`,
    hAcele: (olcu: string, sn: string) => `Ölçü ${olcu}: acele ediyorsun, tempo hızlanıyor (bölümde ortalama ${sn} sn önde)`,
    hSurukleme: (olcu: string, sn: string) => `Ölçü ${olcu}: sürüklüyorsun, tempo yavaşlıyor (bölümde ortalama ${sn} sn geride)`,
    hEksik: (olcu: number, sira: number) => `Ölçü ${olcu}: ${sira}. nota söylenmemiş`,
    hFazla: (olcu: number) => `Ölçü ${olcu}: fazladan bir nota söylenmiş`,
    birlesik: (ana: string, ek: string) => `${ana} + ${ek}`,
    ekPerde: (miktar: string, yon: string) => `${miktar} ${yon}`,
    ekOktav: (yon: string) => `bir oktav ${yon}`,
    ekEksik: 'söylenmemiş',
    ekFazla: 'fazladan nota',
    ekFazlaCok: (n: number) => `${n} fazladan nota`,
    ekErken: 'erken giriş',
    ekGec: 'geç giriş',
    ekAcele: 'acele',
    ekSurukleme: 'sürükleme',
    ekGri: (neden: string) => `değerlendirilemedi (${neden})`,
    hGri: (olcu: number, sira: number, neden: string) => `Ölçü ${olcu}: ${sira}. nota değerlendirilemedi (${neden})`,
    miktarBiraz: 'biraz',
    miktarYarim: 'yarım ses',
    miktarTam: (n: number) => `${n} ses`,
    miktarBucuk: (n: number) => `${n} buçuk ses`,
    yonPes: 'pes',
    yonTiz: 'tiz',
    griGurultu: 'ortam sesi',
    griEslik: 'eşlik',
    griSessiz: 'ses duyulmadı',
    griKisa: 'çok kısa nota',
    griOlculemedi: 'ölçülemedi',
    griBelirsiz: 'kaynak belirsiz',
    // önce/sonra ve geçmiş
    onceSonraBaslik: 'Önceki kontrole göre',
    onceBaslik: (tarih: string) => `Önce (${tarih})`,
    simdiBaslik: 'Şimdi',
    hucreDogru: (yuzde: number) => `%${yuzde} doğru`,
    hucreDogruYok: 'doğru oranı hesaplanamadı',
    hucreGri: (yuzde: number) => `%${yuzde} değerlendirilemedi`,
    hucreHata: (n: number) => `${n} hata`,
    zamanBaslik: 'Bu eserin kontrolleri',
    zamanSatir: (tarih: string, bas: number, son: number, dogru: number, gri: number) => `${tarih}, ölçü ${bas}–${son}: %${dogru} doğru, %${gri} değerlendirilemedi`,
    zamanSatirYok: (tarih: string, bas: number, son: number, gri: number) => `${tarih}, ölçü ${bas}–${son}: doğru oranı hesaplanamadı, %${gri} değerlendirilemedi`,
    zamanGrafik: 'Zaman içinde doğru oranı (yeşil) ve değerlendirilemeyen oranı (gri)',
    // bu bölümü çalış, rozet
    calisBolum: 'Bu bölümü çalış',
    calisAralik: (bas: number, son: number) => (bas === son ? `Ölçü ${bas}` : `Ölçü ${bas}–${son}`),
    calisIpucu: 'Çalışmak istediğin hatalı satırları işaretle; işaretlemezsen en çok hata olan bölüm açılır.',
    sec: 'Çalışmak için işaretle',
    // eser sayfasından Kontrol (Android kontrol_eser_kontrol, kontrol_bolum_*, kontrol_hedef_* ile aynı)
    eserKontrol: 'Kaydımı kontrol et',
    bolumBanner: (parti: string, aralik: string) => `Kontrol sonucundan çalışıyorsun: ${parti} partisi, ${aralik}`,
    bolumYeniden: 'Bu bölümü yeniden kontrol et',
    bolumKapat: 'Kapat',
    hedefBaslik: (eser: string, parti: string) => `Hazır: ${eser}, ${parti} partisi`,
    hedefBolum: (aralik: string) => `${aralik} için bir kayıt seç ya da şimdi kaydet. Eser ve parti sorulmaz.`,
    hedefGenel: 'Bir kayıt seç ya da şimdi kaydet. Eser ve parti sorulmaz.',
    rozet: (yuzde: number, tarih: string) => `Son kontrol: %${yuzde} doğru, ${tarih}`,
    rozetYok: (tarih: string) => `Son kontrol: ${tarih}`,
  },
  kart: {
    ust: 'Nota Uyumu',
    dogruPerdede: 'doğru perdede',
    zorOlculer: 'En çok zorlandığım ölçüler',
    zorYok: 'Zorlandığım ölçü yok',
    egilimPes: (c: number) => `Genelde ${c} cent pes`,
    egilimTiz: (c: number) => `Genelde ${c} cent tiz`,
    egilimDengede: 'Perde dengede',
    olcuOrani: (oran: number) => `Değerlendirilen ölçü oranı %${oran}`,
    cizilemedi: 'Sonuç kartı çizilemedi. Sayfayı yenileyip yeniden dene.',
  },
  ses: {
    olculemedi: (asama: string, kod: string) => `Gecikme ölçülemedi. Sayfayı yenileyip yeniden dene. (Ayrıntı: ${asama}, ${kod})`,
  },
} as const
