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
    tablo = "\n".join(satir) + f"\n\n_Üretildi: `scripts/durum_tablosu.py`, ölçüm commit'i {son.get('commit')} ({son.get('tarih', '')})._\n"
    if "--yazdir" in sys.argv:  # uyum_kontrol: yalnız üret, dosyaya yazma
        print(tablo.strip())
        return
    p = os.path.join(KOK, "PROGRESS.md")
    s = open(p, encoding="utf-8").read()
    a = s.index("<!-- DOD-BAS -->") + len("<!-- DOD-BAS -->")
    b = s.index("<!-- DOD-SON -->")
    s = s[:a] + "\n" + tablo.strip() + "\n" + s[b:]
    open(p, "w", encoding="utf-8").write(s)
    print(tablo)


if __name__ == "__main__":
    main()
