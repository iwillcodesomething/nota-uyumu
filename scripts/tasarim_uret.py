"""tasarim/tokens.json → web/src/tokens.css ve app/.../ui/Tokens.kt (tek kaynak). Kullanım: python scripts/tasarim_uret.py"""
import json, os
KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
t = json.load(open(os.path.join(KOK, "tasarim", "tokens.json"), encoding="utf-8"))
css_ad = lambda k: "--" + "".join("-" + c.lower() if c.isupper() else c for c in k)
def blok(r): return "\n".join(f"  {css_ad(k)}: {v};" for k, v in r.items())
yazi = t["yazi"]["olcek"]
css = ["/* Üretildi: scripts/tasarim_uret.py — elle değiştirme; tasarim/tokens.json'u düzenle. */",
       "@font-face { font-family: 'Atkinson'; src: url('/yazi/atkinson-400.woff2') format('woff2'); font-weight: 400; font-display: swap; }",
       "@font-face { font-family: 'Atkinson'; src: url('/yazi/atkinson-600.woff2') format('woff2'); font-weight: 600; font-display: swap; }",
       "@font-face { font-family: 'Atkinson'; src: url('/yazi/atkinson-700.woff2') format('woff2'); font-weight: 700; font-display: swap; }",
       ":root {", blok(t["renk"]["aydinlik"]), "  color-scheme: light dark;",
       "  --yazi: 'Atkinson', system-ui, sans-serif;"]
css += [f"  --{k}: {v[2]} {v[0]}px/{v[1]}px var(--yazi);" for k, v in yazi.items()]
css += [f"  --b{i}: {v}px;" for i, v in enumerate(t["bosluk"])]
css += [f"  --kose-denetim: {t['kose']['denetim']}px;", f"  --kose-panel: {t['kose']['panel']}px;", f"  --hareket: {t['hareket']['sure_ms']}ms;", "}",
        "@media (prefers-color-scheme: dark) {", "  :root:not([data-tema=\"aydinlik\"]) {", blok(t["renk"]["karanlik"]).replace("\n  ", "\n    ").replace("  --", "    --", 1), "  }", "}",
        ":root[data-tema=\"karanlik\"] {", blok(t["renk"]["karanlik"]), "}"]
open(os.path.join(KOK, "web", "src", "tokens.css"), "w", encoding="utf-8").write("\n".join(css) + "\n")
# Font yolu Vite'ta base './' ile: göreli
p = os.path.join(KOK, "web", "src", "tokens.css"); s = open(p, encoding="utf-8").read().replace("url('/yazi/", "url('./yazi/"); open(p, "w", encoding="utf-8").write(s)

def kcol(h): return "Color(0xFF" + h.lstrip("#").upper() + ")"
kt = ["// Üretildi: scripts/tasarim_uret.py — elle değiştirme; tasarim/tokens.json'u düzenle.", "package com.notauyumu.studio.ui", "",
      "import androidx.compose.ui.graphics.Color", "", "internal class Renkler("]
keys = list(t["renk"]["aydinlik"].keys())
kt += [f"    val {k}: Color," for k in keys] + [")", ""]
for tema in ("aydinlik", "karanlik"):
    kt += [f"internal val {tema.capitalize()}Renkler = Renkler("] + [f"    {k} = {kcol(v)}," for k, v in t["renk"][tema].items()] + [")", ""]
kt += ["internal object Olcek {"] + [f"    val {k} = intArrayOf({v[0]}, {v[1]}, {v[2]})" for k, v in yazi.items()] + [f"    const val KOSE_DENETIM = {t['kose']['denetim']}", f"    const val KOSE_PANEL = {t['kose']['panel']}", "}"]
open(os.path.join(KOK, "app", "src", "main", "java", "com", "notauyumu", "studio", "ui", "Tokens.kt"), "w", encoding="utf-8").write("\n".join(kt) + "\n")
print("tokens.css ve Tokens.kt üretildi")
