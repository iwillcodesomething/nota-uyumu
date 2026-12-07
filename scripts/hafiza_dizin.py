#!/usr/bin/env python3
"""Hafıza dizinleri (Ekrem 07.12 hafıza diyeti): KARARLAR, YASAKLI-YONTEMLER ve PROGRESS için numara + tek satır.

Oturum ve alt ajan başlangıcında tam belgeler değil bu dizinler okunur; tam metin gerektiğinde grep ile.
Kullanım: python3 scripts/hafiza_dizin.py   (docs/hafiza/DIZIN-*.md dosyalarını yeniden yazar)
"""
import re
from pathlib import Path

KOK = Path(__file__).resolve().parent.parent
H = KOK / "docs" / "hafiza"
GENISLIK = 150


def kisalt(s: str) -> str:
    s = re.sub(r"\s+", " ", s.replace("**", "").replace("`", "")).strip()
    return s if len(s) <= GENISLIK else s[: GENISLIK - 1].rstrip() + "…"


def kararlar() -> list[str]:
    out = []
    for satir in (H / "KARARLAR.md").read_text(encoding="utf-8").splitlines():
        m = re.match(r"^##+ (K-\d+)\s*[—:-]?\s*(.*)$", satir)
        if m:
            out.append(f"- {m.group(1)}: {kisalt(m.group(2)) or '(başlıksız)'}")
    return out


def yasakli() -> list[str]:
    out = []
    for satir in (H / "YASAKLI-YONTEMLER.md").read_text(encoding="utf-8").splitlines():
        m = re.match(r"^\|\s*(Y-\d+)\s*\|\s*([^|]*)\|", satir)
        if m:
            out.append(f"- {m.group(1)}: {kisalt(m.group(2))}")
    return out


def progress() -> list[str]:
    out = []
    for i, satir in enumerate((KOK / "PROGRESS.md").read_text(encoding="utf-8").splitlines(), 1):
        m = re.match(r"^(#{2,3}) (.*)$", satir)
        if m:
            girinti = "  " if m.group(1) == "###" else ""
            out.append(f"{girinti}- satır {i}: {kisalt(m.group(2))}")
    return out


def yaz(ad: str, baslik: str, kaynak: str, satirlar: list[str]) -> None:
    metin = (f"# {baslik}\n\nÜretildi: `scripts/hafiza_dizin.py` ({len(satirlar)} kayıt). Tam metin: `{kaynak}` "
             f"(grep ile ilgili numara). Elle düzenlenmez; yeniden üretilir.\n\n" + "\n".join(satirlar) + "\n")
    (H / ad).write_text(metin, encoding="utf-8")


if __name__ == "__main__":
    yaz("DIZIN-KARARLAR.md", "Kararlar dizini", "docs/hafiza/KARARLAR.md", kararlar())
    yaz("DIZIN-YASAKLI.md", "Yasaklı yöntemler dizini", "docs/hafiza/YASAKLI-YONTEMLER.md", yasakli())
    yaz("DIZIN-PROGRESS.md", "PROGRESS dizini", "PROGRESS.md", progress())
    for ad in ("DIZIN-KARARLAR.md", "DIZIN-YASAKLI.md", "DIZIN-PROGRESS.md"):
        print(ad, len((H / ad).read_text(encoding="utf-8").splitlines()), "satır")
