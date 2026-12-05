#!/usr/bin/env python3
"""Görev 3 EK §1.1: PROGRESS.md'deki Definition of Done tablosunu docs/olcumler/son.json'dan üretir.

Tablo, PROGRESS.md içinde <!-- DOD-BAS --> ile <!-- DOD-SON --> arasına yazılır. Başlangıç değerleri
docs/olcumler/baslangic.json'dan ("G3-EK başlangıç"), ölçülmeyen DoD maddeleri docs/olcumler/dod-elle.json'dan
(ör. web oynatıcı, belgeler) okunur.
"""
import json, os, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OLCUM = os.path.join(KOK, "docs", "olcumler")

DOD = [
    ("1", "Form işaretleri", "≥ %95; okunamayan düzenleyiciyle düzeltilebilir"),
    ("2", "Ölçü yolu örtüşmesi", "≥ %98"),
    ("3", "Doğru söylenmiş kayıt (doğrulanmış notalar)", "≥ 95 puan"),
    ("4", "Hata yakalama (≥ 80 c, yanlış nota, oktav)", "≥ %99"),
    ("4a", "Sınır (35–80 c) sarı/kırmızı", "≥ %90"),
    ("5", "Tempo (≥ 150 başlangıç/kayıt)", "medyan ≤ 60 ms, %95 ≤ 150 ms, kaçırma ≤ %2"),
    ("6", "J'entends", "oktav katlamalı parti, fazlalık açıklanır, sıçrama 0"),
    ("7", "Hoparlör (gerçek kayıt)", "haksız ≤ %1, kaçırma ≤ %1, fark ≤ 5, kapsama ≥ %90"),
    ("8", "Hizalama güveni", "yanlış hizalının ≤ %1'i güvenilir"),
    ("9", "Web oynatıcı", "canlı + duman testi"),
    ("10", "Gerileme", "tam_olcum.sh yeşil, tablo otomatik"),
    ("11", "Belgeler", "PUANLAMA, CIHAZ-TESTI-20DK, sürüm notları, E3"),
]


# Ölçüt anahtarlarının sade adları (UYUM #96: Ekrem'e giden tabloda teknik ad yok)
ADLAR = {
    "form_isaret": "Doğru okunan işaret", "form_fazla": "Fazladan okunan işaret",
    "yol_ortusme_en_dusuk": "En düşük ölçü yolu örtüşmesi", "hata_yakalama": "Yakalanan hata",
    "sinir_gosterim": "Sarı ya da kırmızı gösterilen sınır sapması",
    "hata_yakalama_payli": "Yakalanan hata (10 cent ölçüm payıyla, ≥ 90 c)", "sinir_gosterim_payli": "Sınır sapması gösterimi (10 cent payla, 45–70 c)",
    "tempo_tek_medyan": "Tek parti, ortanca hata", "tempo_tek_p95": "Tek parti, %95 hata", "tempo_tek_kacirma": "Tek parti, kaçırma",
    "tempo_tutti_medyan": "Tutti, ortanca hata", "tempo_tutti_p95": "Tutti, %95 hata", "tempo_tutti_kacirma": "Tutti, kaçırma",
    "tempo_az_dogru_veri": "150'den az doğru başlangıcı olan kayıt",
    "tempo_dogru_veri_eksik": "Doğru başlangıcı 150'den (kısa kayıtta notalarının %95'inden) az olan kayıt",
    "hoparlor_haksiz_en_kotu": "En kötü haksız ceza", "hoparlor_kacirma_en_kotu": "En kötü hata kaçırma",
    "hoparlor_kapsama_en_dusuk": "En düşük kapsama", "hoparlor_puan_farki_en_kotu": "En büyük puan farkı",
    "hizalama_guveni_yanlis_guvenilir": "Yanlış hizalanıp güvenilir sayılan ölçü", "hizalama_guveni_kapsama": "Güvenilir sayılan ölçü",
}


KAYIT_ADLARI = {"K_z_lc_k_-_Alto.m4a": "Kızılcıklar, Alto", "K_z_lc_k_-_Soprano.m4a": "Kızılcıklar, Soprano",
                "K_z_lc_klar_Bass_F_rat.mp3": "Kızılcıklar, Bas", "Bisiklet_Bass_yeni.wav": "Bisiklet, Bas"}


def sade_ad(k):
    if k.startswith("puan:"):
        return KAYIT_ADLARI.get(k[5:], k[5:].rsplit(".", 1)[0].replace("_", " "))
    return ADLAR.get(k, k)


def yukle(ad, bos):
    p = os.path.join(OLCUM, ad)
    return json.load(open(p, encoding="utf-8")) if os.path.exists(p) else bos


def bicim(m):
    if m is None:
        return "—"
    v = m["deger"]
    s = f"{v:g} {m['birim']}".replace(".", ",")
    if m.get("ga"):  # güven aralığı (UYUM #69)
        s += f" [güven aralığı {m['ga'][0]:.0f}–{m['ga'][1]:.0f}]"
    if m.get("karar") and m["karar"] != "tuttu":
        s += f" ({m['karar']})"
    return s


def tuttu(m):
    if str(m.get("karar") or "").startswith("belirsiz"):
        return False
    return m["deger"] >= m["hedef"] if m["yon"] == "en_az" else m["deger"] <= m["hedef"]


# Görev 5 (v2.6) DoD: madde → ölçüt anahtarları (son.json) ve gerekirse bu görevin hedefi (anahtar, yön, hedef).
# Ölçülmeyen maddeler docs/olcumler/dod-elle-g5.json'dan; başlangıç docs/olcumler/g5-baslangic.json'dan.
G5 = [
    ("T1", "Arka planlı kayıtta ölçer", "std ≤ 15 c; ±25 haksız ceza ≤ %5; değerlendirilemeyen ≤ %20; Bisiklet gerilemez",
     [("t1_std_en_kotu", None), ("t1_haksiz_en_kotu", None), ("t1_degerlendirilemeyen_en_kotu", None), ("t1_bisiklet_haksiz", None)]),
    ("T2", "Hata yakalama ≥ 80 c", "≥ %99", [("hata_yakalama", None)]),
    ("T3", "Ölçü puanı", "süre ağırlıklı; birim testi", []),
    ("T4", "Gösterge referansı", "tek referans; birim testi; Android = web", []),
    ("T5", "Zor yerler", "≤ 2 ölçülük döngüler, 100 alan dahil değil; birim testi", []),
    ("T6", "Tavsiye kuralı", "eşik koşullu; birim testi", []),
    ("T7", "Tempo sıçraması", "0 (bütün kayıtlar)", [("tempo_sicrama_tum", None), ("tempo_sicrama_isaretsiz", None), ("jentends_tempo_sicrama", None)]),
    ("T8", "Hizalama güveni", "CV ≤ %1, güvenilir ≥ %85", [("hizalama_guveni_cv_yanlis_guvenilir", ("en_cok", 1)), ("hizalama_guveni_cv_kapsama", ("en_az", 85)), ("hizalama_guveni_yanlis_guvenilir", None), ("hizalama_guveni_kapsama", ("en_az", 85))]),
    ("T9", "Tempo", "≥ 150 başlangıç/kayıt; medyan ≤ 60, %95 ≤ 150 ms, kaçırma ≤ %2; yanlılık raporlu",
     [(k, None) for k in ("tempo_az_dogru_veri", "tempo_tek_medyan", "tempo_tek_p95", "tempo_tek_kacirma", "tempo_tutti_medyan", "tempo_tutti_p95", "tempo_tutti_kacirma")]),
    ("T10", "Bağ çıktısı", "modelde; doğruluk ölçülmüş; gerileme yok", [("bag_dogrulugu", None)]),
    ("T11", "Şarkı sözü OCR", "eşleme ≥ %90 ise üründe, değilse deneysel + ENGEL", [("hece_esleme", None)]),
    ("T12", "WebKit testi", "kararlı (art arda 10 çalıştırmada yeşil)", []),
    ("T13", "AppViewModel", "bölünmüş; davranış testleri yeşil", []),
    ("T14", "Web kök adres", "200, duman testli", []),
    ("T15", "Belgeler", "güncel", []),
    ("T16", "Telif geçmişi", "karar notu hazır", []),
    ("—", "Gerileme", "tam_olcum.sh yeşil; önceki hiçbir ölçüt gerilemedi", []),
]

# Görev 6 (v3.0) DoD (docs/GOREV-6.md §4). Hedef farklıysa (anahtar, (yön, hedef)).
G6 = [
    ("T1", "Arka planlı kayıt", "±25 haksız ceza ≤ %5; belirsizlik ≤ 15 c; Bisiklet gerilemez",
     [("t1_haksiz_en_kotu", None), ("t1_std_kucuk_en_kotu", None), ("t1_bisiklet_haksiz", None)]),
    ("T2", "Hata yakalama", "≥ %99; oktav hatası yakalama ≥ %98", [("hata_yakalama", None), ("oktav_yakalama", None)]),
    ("T7", "Tempo sıçraması", "Hizalama hatası sınıfında 0; müzikal değişimler ayrı raporlu",
     [("tempo_sicrama_hizalama_hatasi", None)]),
    ("T9", "Tempo", "≥ 150 başlangıç/kayıt; tek parti ve tutti: medyan ≤ 60, %95 ≤ 150 ms, kaçırma ≤ %2",
     [(k, None) for k in ("tempo_az_dogru_veri", "tempo_tek_medyan", "tempo_tek_p95", "tempo_tek_kacirma", "tempo_tutti_medyan", "tempo_tutti_p95", "tempo_tutti_kacirma")]),
    ("T11", "Şarkı sözü", "Deneysel; doğruluk raporlu", [("hece_esleme", None)]),
    ("D1", "Korist modu", "Varsayılan; hazırlayan araçları gizli; Android ve web", []),
    ("D2", "Parti hatırlama", "İlk açılışta sorulur, her eserde seçili", []),
    ("D3", "İlk ses", "Paketle yeni kurulumda ≤ 3 dokunuş (test)", []),
    ("D4", "Kurulum ve güncelleme", "Rehber hazır; v2.6 → v3 güncellemesinde veri korunur (test)", []),
    ("D5", "Dayanıklılık", "Hata yakalayıcı + 7 hata senaryosu testi; uygulama ayakta kalır", []),
    ("D6", "Performans", "Soğuk açılış ≤ 2 sn, Dinle → ses ≤ 300 ms", []),
    ("—tablo", "Durum tablosu", "Etkin görevin DoD'u otomatik", []),
    ("—gerileme", "Gerileme", "tam_olcum.sh yeşil; hiçbir ölçüt gerilemedi", []),
    ("—surum", "Sürüm", "Hepsi ✓ ya da gerekçeli ENGEL ise 3.0.0: imzalı APK + web + Türkçe sürüm notu", []),
]

# v4.1 (Görev 7 + Ek 1 + EK2; K-036) DoD: docs/gorevler/GOREV-v4-EK2.md, docs/GOREV-7.md §2–4, docs/GOREV-7-EK1.md.
V41 = [
    ("E1", "Alakasız dosyada çökme yok (M-E1)", "Fuzz 10 000 girdi: çökme 0, asılı 0, yarım veri 0", []),
    ("E2", "Tek parti algılama (M-E2)", "Tek parti ≥ %99 (her parti ≥ %98); harmonikten sahte parti ≤ %1; T1 kötüleşmez", []),
    ("X0", "Yanlış sonucu bildirme (EK3 X0)", "Bu sonuç yanlış düğmesi + yerel hata paketi + hata_paketi_ac.sh", []),
    ("X1", "Tek kayıt silme (EK3 X1)", "Diğer kayıtlar etkilenmez; Geri al çalışır; veri kaybı 0", []),
    ("X2", "Dış ve alakasız sesler (EK3 X2, E3 dahil; M-X2)", "Konuşma, TV, bağırma (K-045): korist susarken puanlanan yabancı kare ≤ %1; bağırmadan kırmızı ≤ %1; gürültüde hata yakalama ≥ %98; korist kalan ≥ %90 ve değerlendirilemeyen nota ≤ %10", []),
    ("X3", "Alt partiler S1/S2, A1/A2, T1/T2, B1/B2 (EK3 X3)", "Akordan alt parti ≥ %98; kayıttan ≥ %95; öneri ≥ %95; eski paket açılır", []),
    ("X4", "Sesten çıkarma (EK3 X4; M-X4)", "Nota çıkarma ≥ %98; parti ayırma SDR ≥ 8 dB; çok partili tanıma ≥ %98", []),
    ("X5", "Hızlı nota geçişleri (K-050; GOREV-v5-KONTROL §A)", "< 150 ms notada haksız ceza ≤ %5; hızlı notada hata yakalama ≥ %95; değerlendirilemeyen ≤ %10; komşu 3 notada haksız ceza genelden ≤ 1 puan fazla; A1, A2, X2–X4 gerilemez", []),
    ("E4", "Arka planda çalışma (M-E4, R-4)", "Çalma ve kayıt uygulama arka plandayken sürer; kendiliğinden mikrofon yok", []),
    ("A1", "Arka planlı kayıt (T1)", "Haksız ceza ≤ %5; değerlendirilemeyen ≤ %10; Bisiklet gerilemez",
     [("t1_haksiz_en_kotu", None), ("t1_degerlendirilemeyen_en_kotu", None), ("t1_bisiklet_haksiz", None)]),
    ("A2", "Hata yakalama (T2)", "≥ %99; oktav ≥ %98", [("hata_yakalama", None), ("oktav_yakalama", None)]),
    ("A3", "Tempo (yerel hizalama)", "Tek parti ve tutti: %95 ≤ 150 ms, kaçırma ≤ %2",
     [(k, None) for k in ("tempo_tek_p95", "tempo_tek_kacirma", "tempo_tutti_p95", "tempo_tutti_kacirma")]),
    ("A4", "Tempo sıçraması", "Hizalama hatası sınıfında 0", [("tempo_sicrama_hizalama_hatasi", None)]),
    ("A5", "Tempo doğru verisi", "≥ 150 başlangıç/kayıt", [("tempo_az_dogru_veri", None)]),
    ("B", "Uyum borcu (B1–B4)", "UYUM açık madde yok; uyum_kontrol yeşil", []),
    ("C", "Doğruluk ve güvenilirlik (§4 1–5)", "OMR belleği 24 sayfada ≤ 300 MB artış; doğruluk farkı 0", []),
    ("K1", "Faktöriyel deney (Ek 1 §1)", "8 kombinasyon + hakem satırı; kısa birim ve neden kodları raporlu", []),
    ("K2", "Test külliyatı (Ek 1 §2)", "Dev/test ayrımı; test kümesi kilometre taşı başına bir kez", []),
    ("H", "Hafıza sistemi", "docs/hafiza/; DEVIR A.3 biçiminde; H7 testi geçti", []),
    ("—gerileme", "Gerileme", "tam_olcum.sh yeşil; hiçbir ölçüt gerilemedi", []),
    ("—surum", "Sürüm", "Hepsi ✓ ya da gerekçeli ENGEL ise v4.N: imzalı APK + web + Türkçe sürüm notu", []),
]

# v5 — Kontrol (K-049; docs/gorevler/GOREV-v5-KONTROL.md §E). v4.3'ten sonra etkin görev olur; o zamana dek PROGRESS'te
# docs/PROGRESS-v5.md'de elle durumlarla (dod-elle-v5.json) gösterilir.
V5 = [
    ("K1", "Hata yakalama (tür tür)", "Nota kaynağıyla ≥ %99; referans ses kaynağıyla ≥ %98", []),
    ("K2", "Haksız ceza", "Temiz ≤ %2; ev gürültüsü ≤ %5; eşlikli prova ≤ %5 (tutmazsa puan yok, uyarı; K-051)", []),
    ("K3", "Hatanın yeri ve türü", "Doğru ölçüde gösterme ≥ %98; hata türü doğruluğu ≥ %95", []),
    ("K4", "Kısmi kayıtta yer bulma (15–60 sn)", "≥ %98; bulamazsa yanlış yer yerine \"bulamadım\"", []),
    ("K5", "Genel ton", "±20–100 c sabit ve yavaş kaymada notalar topluca kırmızı olmaz; kayma ±10 c içinde bildirilir", []),
    ("K6", "Referans ses → nota uyumu", "PDF'e göre raporlanır", []),
    ("K7", "Değerlendirilemeyen", "≤ %10 (her koşul ayrı)", []),
    ("K8", "Hızlı notalar", "X5 ölçütleri Kontrol'de de tutar", []),
    ("K9", "Süre", "3 dk kayıt S25+ sınıfında raporlu (hedef ≤ 90 sn); web ayrı", []),
    ("K10", "Kullanıcı hikâyeleri", "8 hikâyenin 8'i kabul testiyle geçer", []),
    ("K11", "Testler", "commonTest, Robolectric, cihaz, Playwright; fuzz yeni giriş yolları; CIHAZ-KONTROL S25+ adımları", []),
    ("—gerileme", "Gerileme", "v4'ün bütün ölçütleri (A1, A2, X2–X5, E1–E4) gerilemez", []),
    ("—surum", "Sürüm", "Hepsi ✓ ya da gerekçeli ENGEL ise v5.0: imzalı APK + web + Türkçe sürüm notu", []),
]

# Etkin görev: PROGRESS.md'nin başındaki tablo (<!-- DOD-BAS --> … <!-- DOD-SON -->) bunun DoD'udur. Kapanan görevler
# docs/olcumler/gorev-ozetleri.json'a tek satır özet olarak yazılır ve "Tamamlandı" bölümüne iner (<!-- ESKI-BAS -->).
AKTIF = {"ad": "v4.1 (Görev 7 + Ek 1 + EK2)", "liste": V41, "baslangic": "g7-baslangic.json", "baslangic_adi": "v3.0.259", "elle": "dod-elle-v41.json"}

ADLAR.update({
    "t1_std_en_kotu": "Ölçer titremesi, arka planlı kayıtta en kötü", "t1_haksiz_en_kotu": "Haksız ceza ±25, arka planlı kayıtta en kötü",
    "t1_degerlendirilemeyen_en_kotu": "Değerlendirilemeyen nota, en kötü", "t1_bisiklet_haksiz": "Haksız ceza ±25, Bisiklet",
    "tempo_sicrama_tum": "Tempo sıçraması (bütün kayıtlar)", "jentends_tempo_sicrama": "Tempo sıçraması (J'entends)",
    "hizalama_guveni_cv_yanlis_guvenilir": "Yanlış hizalanıp güvenilir (çapraz doğrulama)", "hizalama_guveni_cv_kapsama": "Güvenilir ölçü (çapraz doğrulama)",
    "tempo_sicrama_isaretsiz": "Tempo sıçraması (notada tempo işareti olmayan ölçüler)", "bag_dogrulugu": "Bağ doğruluğu", "hece_esleme": "Hece–nota eşleme",
    "t1_std_kucuk_en_kotu": "Ölçer belirsizliği (±40/±60 c), arka planlı kayıtta en kötü", "oktav_yakalama": "Oktav hatası yakalama",
    "tempo_sicrama_hizalama_hatasi": "Tempo sıçraması (hakeme göre hizalama hatası)",
})


def tablo_g5(son, bas, elle, liste=None, bas_adi="v2.5.222"):
    satir = [f"| # | Ölçüt | Hedef | Başlangıç ({bas_adi}) | Son | Durum |", "|---|---|---|---|---|---|"]
    for no, ad, hedef, anahtarlar in (liste or G5):
        ms = []
        for k, ozel in anahtarlar:
            m = son["olcutler"].get(k)
            if m is None:
                continue
            if ozel:
                m = dict(m, yon=ozel[0], hedef=ozel[1])
            ms.append((k, m))
        el = elle.get(no)
        if ms:
            son_s = "; ".join(f"{sade_ad(k)}: {bicim(m)}" for k, m in ms)
            bas_s = "; ".join(f"{sade_ad(k)}: {bicim(bas.get('olcutler', {}).get(k))}" for k, _ in ms)
            durum = "✓" if all(tuttu(m) for _, m in ms) else "✗"
            if el:
                durum += " " + el
        else:
            bas_s = "—"; son_s = el or "açık"; durum = "✓" if son_s.startswith("✓") else ("ENGEL" if son_s.startswith("ENGEL") else "açık")
        satir.append(f"| {'—' if no.startswith('—') else no} | {ad} | {hedef} | {bas_s} | {son_s} | {durum} |")
    return "\n".join(satir) + f"\n\n_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i {son.get('commit')} ({son.get('tarih', '')})._\n"


def tablo_aktif(son):
    """Etkin görevin DoD tablosu (PROGRESS.md başı; uyum_kontrol bununla karşılaştırır)."""
    return tablo_g5(son, yukle(AKTIF["baslangic"], {}), yukle(AKTIF["elle"], {}), AKTIF["liste"], AKTIF["baslangic_adi"])


def ozetler():
    """Kapanan görevlerin donmuş tek satırlık özetleri ("Tamamlandı" bölümü)."""
    return "\n".join(f"- **{o['gorev']}:** {o['ozet']}" for o in yukle("gorev-ozetleri.json", []))


def yerlestir(s, bas, son_, icerik):
    if bas not in s:
        return s
    # Görev 7 §0.3: blok birden çok kez basılmışsa yalnız ilki kalır (fazlası işaretleriyle silinir)
    while s.count(bas) > 1:
        i = s.index(bas, s.index(bas) + len(bas)); j = s.index(son_, i) + len(son_)
        s = s[:i].rstrip("\n") + "\n" + s[j:].lstrip("\n")
    a = s.index(bas) + len(bas); b = s.index(son_)
    return s[:a] + "\n" + icerik.strip() + "\n" + s[b:]


def main():
    son = yukle("son.json", {"olcutler": {}, "commit": "?"})
    bas = yukle("baslangic.json", {"olcutler": {}})
    elle = yukle("dod-elle.json", {})
    satir = ["| # | Ölçüt | Hedef | Başlangıç | Son | Durum |", "|---|---|---|---|---|---|"]
    for no, ad, hedef in DOD:
        ms = {k: m for k, m in son["olcutler"].items() if m.get("dod") == no}
        if ms:
            son_s = "; ".join(f"{sade_ad(k)}: {bicim(m)}" for k, m in ms.items())
            bas_s = "; ".join(f"{sade_ad(k)}: {bicim(bas['olcutler'].get(k))}" for k in ms)
            durum = "✓" if all(tuttu(m) for m in ms.values()) else "✗"
            if no in elle:
                durum += " " + elle[no]
        else:
            bas_s = "—"; son_s = elle.get(no, "ölçülmedi"); durum = "✓" if son_s.startswith("✓") else "✗"
        satir.append(f"| {no} | {ad} | {hedef} | {bas_s} | {son_s} | {durum} |")
    tablo_g3 = "\n".join(satir) + f"\n\n_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i {son.get('commit')} ({son.get('tarih', '')})._\n"
    g5 = tablo_g5(son, yukle("g5-baslangic.json", {}), yukle("dod-elle-g5.json", {}))
    aktif = tablo_aktif(son)
    if "--yazdir-g5" in sys.argv:
        print(g5.strip())
        return
    if "--yazdir-g3" in sys.argv:
        print(tablo_g3.strip())
        return
    if "--yazdir" in sys.argv:  # uyum_kontrol: etkin görevin tablosu, yalnız üret, dosyaya yazma
        print(aktif.strip())
        return
    p = os.path.join(KOK, "PROGRESS.md")
    s = open(p, encoding="utf-8").read()
    s = yerlestir(s, "<!-- DOD-BAS -->", "<!-- DOD-SON -->", aktif)
    s = yerlestir(s, "<!-- ESKI-BAS -->", "<!-- ESKI-SON -->", ozetler())
    open(p, "w", encoding="utf-8").write(s)
    v5 = tablo_g5(son, {}, yukle("dod-elle-v5.json", {}), V5, "v4.1")
    with open(os.path.join(KOK, "docs", "PROGRESS-v5.md"), "w", encoding="utf-8") as f:
        f.write("# v5 — Kontrol: Definition of Done\n\nK-049; görev `docs/gorevler/GOREV-v5-KONTROL.md` §E. v4.3'ten sonra etkin görev "
                "olur. Elle durumlar `docs/olcumler/dod-elle-v5.json`. Bu dosya `scripts/durum_tablosu.py` ile üretilir.\n\n" + v5)
    print(aktif)


if __name__ == "__main__":
    main()
