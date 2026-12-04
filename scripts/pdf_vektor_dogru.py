"""Vektör PDF'ten (MuseScore 4 dışa aktarımı, Leland yazı tipi) doğru nota satırları.

    python3 scripts/pdf_vektor_dogru.py <pdf> <sayfalar 2-5>                      # ölçü ölçü döküm + uyarılar
    python3 scripts/pdf_vektor_dogru.py <pdf> <sayfalar> S:1-32,A:1-20+86-97,D:87-96  # testdata-ozel/dogru biçimi

Okunanlar: porte çizgileri (sistem başına birleştirilir), ölçü çizgileri, parti adları (portenin solundaki yazı),
sistem başı ölçü numarası, anahtar (sol, sol-8, fa), donanım ve değişimi, nota başı (Leland E0A2/E0A3/E0A4),
değiştirici (ölçü boyunca taşınır; bağla ölçü çizgisini geçen nota bir önceki değiştiriciyi korur), sap + kiriş +
bayrak + nokta → süre, sus işaretleri. Her nota başı bir simge (bağ devamı dahil); akorda üst ses; süs notası atlanır.
Her ölçünün süre toplamı ölçü sayısıyla karşılaştırılır (yazarken tutmayan ölçü hata verir). Taranmış PDF'te çalışmaz.
Çıktı telifli eserden türetilir: yalnız testdata-ozel/ altına yazılır.
"""
import sys, re, collections
import pymupdf

NOTEHEAD = {0xE0A2: 1, 0xE0A3: 2, 0xE0A4: 4, 0xE0A0: 0.5}
REST = {0xE4E3: 1, 0xE4E4: 2, 0xE4E5: 4, 0xE4E6: 8, 0xE4E7: 16, 0xE4E8: 32}
ACC = {0xE262: 1, 0xE260: -1, 0xE261: 0, 0xE263: 2, 0xE264: -2}
CLEF = {0xE050: 30, 0xE052: 23, 0xE062: 18, 0xE05C: 26}  # alt çizginin diyatonik numarası: G:E4, G8vb:E3, F:G2, C(alto):F3
FLAG = {0xE240: 8, 0xE241: 8, 0xE242: 16, 0xE243: 16, 0xE244: 32, 0xE245: 32}
DOT = 0xE1E7
TS = {0xE080 + i: i for i in range(10)}
STEP = "CDEFGAB"


def load(pdf, pno):
    p = pdf[pno]
    gl = []
    texts = []
    for b in p.get_text("rawdict")["blocks"]:
        for l in b.get("lines", []):
            for s in l["spans"]:
                if s["font"] == "Leland":
                    for c in s["chars"]:
                        gl.append(dict(c=ord(c["c"]), x=c["origin"][0], y=c["origin"][1], size=s["size"], bb=c["bbox"]))
                elif not s["font"].startswith("Leland"):
                    t = "".join(c["c"] for c in s["chars"])
                    texts.append(dict(t=t, bb=s["bbox"], font=s["font"]))
    H, V, STEMS, BEAMS, CURVES, LEDG = [], [], [], [], [], []
    for d in p.get_drawings():
        it = d["items"]
        if d["type"] == "s" and len(it) == 1 and it[0][0] == "l":
            a, b2 = it[0][1], it[0][2]
            w = d.get("width") or 0
            if abs(a.y - b2.y) < 0.01:
                (H if abs(b2.x - a.x) > 40 else LEDG).append((min(a.x, b2.x), max(a.x, b2.x), a.y, w))
            elif abs(a.x - b2.x) < 0.01:
                rec = (a.x, min(a.y, b2.y), max(a.y, b2.y), w)
                (STEMS if w < 0.7 else V).append(rec)
        elif d["type"] == "f" and all(i[0] == "l" for i in it):
            pts = [i[1] for i in it]
            BEAMS.append(pts)
        elif d["type"] == "f" and len(it) == 1 and it[0][0] == "re":
            r = it[0][1]
            if r.height > 15:
                V.append(((r.x0 + r.x1) / 2, r.y0, r.y1, r.width))
            else:
                BEAMS.append([pymupdf.Point(r.x0, r.y0), pymupdf.Point(r.x1, r.y0), pymupdf.Point(r.x1, r.y1), pymupdf.Point(r.x0, r.y1)])
        elif d["type"] in ("fs", "f") and any(i[0] == "c" for i in it):
            c0 = it[0]
            CURVES.append((c0[1].x, c0[1].y, c0[-1].x, c0[-1].y))
    return gl, texts, H, V, STEMS, BEAMS, CURVES


def staves_of(H):
    H = sorted(H, key=lambda h: (h[2], h[0]))
    # aynı y'deki parçaları satıra birleştir (sistem başına bir çizgi)
    ys = []
    for h in H:
        if ys and abs(ys[-1][2] - h[2]) < 0.15 and h[0] <= ys[-1][1] + 2:
            ys[-1] = (ys[-1][0], max(ys[-1][1], h[1]), ys[-1][2], h[3])
        else:
            ys.append(h)
    ys.sort(key=lambda h: (h[2], h[0]))
    st = []
    i = 0
    while i + 4 < len(ys):
        grp = ys[i:i + 5]
        d = [grp[k + 1][2] - grp[k][2] for k in range(4)]
        if max(d) - min(d) < 0.3 and 3 < d[0] < 12 and max(abs(g[0] - grp[0][0]) for g in grp) < 1:
            st.append(dict(top=grp[0][2], bot=grp[4][2], sp=sum(d) / 4, x0=grp[0][0], x1=grp[0][1]))
            i += 5
        else:
            i += 1
    return st


def beam_y(pts, x):
    """Kiriş çokgeninin x'teki orta y'si (yoksa None)."""
    xs = [p.x for p in pts]
    if not (min(xs) - 0.3 <= x <= max(xs) + 0.3):
        return None
    # üst ve alt kenar: x'e göre doğrusal
    ys = []
    for i in range(len(pts)):
        a, b = pts[i], pts[(i + 1) % len(pts)]
        if abs(b.x - a.x) > 0.5 and min(a.x, b.x) - 0.3 <= x <= max(a.x, b.x) + 0.3:
            t = (x - a.x) / (b.x - a.x)
            ys.append(a.y + t * (b.y - a.y))
    if not ys:
        return None
    return sum(ys) / len(ys)


def page_events(pdf, pno):
    gl, texts, H, V, STEMS, BEAMS, CURVES = load(pdf, pno)
    st = staves_of(H)
    if not st:
        return []
    norm = collections.Counter(round(g["size"], 1) for g in gl if g["c"] in NOTEHEAD).most_common(1)[0][0]
    # sistemler: ardışık porteler başlangıç çizgisiyle bağlıysa aynı sistem
    systems = []
    for i, s in enumerate(st):
        if systems:
            prev = st[i - 1]
            bag = any(abs(v[0] - s["x0"]) < 1.5 and v[1] <= prev["bot"] + 1 and v[2] >= s["top"] - 1 for v in V)
            if bag and abs(prev["x0"] - s["x0"]) < 1:
                systems[-1].append(s)
                continue
        systems.append([s])
    # sistemin ortasından başlayan tek porte (gizli boş porte, ör. üst ses): alttaki sisteme katılır
    i = 0
    while i < len(systems) - 1:
        if len(systems[i]) == 1 and systems[i][0]["x0"] > systems[i + 1][0]["x0"] + 10:
            systems[i + 1].insert(0, systems[i][0])
            del systems[i]
            continue
        i += 1
    for sy in systems:
        x0 = min(s["x0"] for s in sy)
        for s in sy:
            s["sx0"] = x0
    # parti adları
    for sy in systems:
        for s in sy:
            s["ad"] = None
            mid = (s["top"] + s["bot"]) / 2
            best = None
            for t in texts:
                x0, y0, x1, y1 = t["bb"]
                if x1 < s["x0"] - 0.5 and "Italic" not in t["font"] and "Bold" not in t["font"]:
                    dy = abs((y0 + y1) / 2 - mid)
                    if dy < 3 * s["sp"] and (best is None or dy < best[0]):
                        best = (dy, t["t"].strip())
            if best:
                s["ad"] = best[1]
        # ölçü numarası (sistem başı)
        sy[0]["no"] = None
        for t in texts:
            x0, y0, x1, y1 = t["bb"]
            for s in sy:
                if "Italic" in t["font"] and re.fullmatch(r"\d+", t["t"].strip()) and abs(x0 - s["x0"]) < 6 and s["top"] - 20 < y1 < s["top"] + 1:
                    sy[0]["no"] = int(t["t"])
    # her portenin barları
    for sy in systems:
        xs = []
        for v in V:
            for s in sy:
                if v[1] <= s["top"] + 0.6 and v[2] >= s["bot"] - 0.6 and v[0] > s["x0"] + 5:
                    xs.append(v[0])
        xs = sorted(set(round(x, 1) for x in xs))
        bars = []
        for x in xs:
            if bars and x - bars[-1] < 4:
                bars[-1] = x
            else:
                bars.append(x)
        for s in sy:
            s["bars"] = bars

    def staff_of(y):
        best = None
        for si, s in enumerate(st):
            d = 0 if s["top"] <= y <= s["bot"] else min(abs(y - s["top"]), abs(y - s["bot"]))
            if best is None or d < best[0]:
                best = (d, si)
        return best[1]

    per = collections.defaultdict(list)
    for g in gl:
        si = staff_of(g["y"])
        per[si].append(g)
    out = []
    for sy in systems:
        for s in sy:
            si = st.index(s)
            sp = s["sp"]
            gs = sorted(per[si], key=lambda g: g["x"])
            pos = lambda y, _b=s["bot"], _sp=sp: round((_b - y) / (_sp / 2))
            heads = [g for g in gs if g["c"] in NOTEHEAD]
            accs = [g for g in gs if g["c"] in ACC]
            # anahtarlar, donanımlar, ölçü sayısı
            clefs = [(g["x"], CLEF[g["c"]]) for g in gs if g["c"] in CLEF]
            def clef_at(x, clefs=clefs):
                c = None
                for cx, cv in clefs:
                    if cx <= x + 0.1:
                        c = cv
                return c
            note_acc = set()
            # anahtarın hemen ardındaki değiştirici dizisi her zaman donanımdır
            kesin_don = set()
            for cx, _ in clefs:
                son = cx + 1.5 * sp
                for a in sorted(accs, key=lambda a: a["x"]):
                    if a["x"] > cx and a["x"] - son < 2.2 * sp:
                        kesin_don.add(id(a))
                        son = a["x"]
            for a in accs:
                if id(a) in kesin_don:
                    continue
                for h in heads:
                    if 0 < h["x"] - a["x"] < 5 * sp and abs(h["y"] - a["y"]) < 0.3 * sp:
                        note_acc.add(id(a))
                        break
            keyacc = [a for a in accs if id(a) not in note_acc]
            for h in heads:
                c = [a for a in accs if id(a) in note_acc and 0 < h["x"] - a["x"] < 5 * sp and abs(h["y"] - a["y"]) < 0.3 * sp]
                if c:
                    h["acc"] = ACC[max(c, key=lambda a: a["x"])["c"]]
                # bağ (gelen): sonu bu nota başının solunda biten eğri
                h["tie_in"] = any(-2.2 * sp < cv[2] - h["x"] < 0.8 * sp and abs(cv[3] - h["y"]) < 1.6 * sp and cv[2] > cv[0] + sp for cv in CURVES)
            # donanım grupları
            keys = []
            for a in keyacc:
                c = clef_at(a["x"])
                d = c + pos(a["y"])
                if keys and a["x"] - keys[-1][1] < 2.5 * sp:
                    keys[-1][2][d % 7] = ACC[a["c"]]
                    keys[-1][1] = a["x"]
                else:
                    keys.append([a["x"], a["x"], {d % 7: ACC[a["c"]]}])
            def key_at(x, keys=keys):
                k = {}
                for kx, _, kv in keys:
                    if kx <= x:
                        k = {a: b for a, b in kv.items() if b != 0}
                return k
            tsg = [g for g in gs if g["c"] in TS]
            tss = []
            for g in tsg:
                mid = (s["top"] + s["bot"]) / 2
                if g["y"] < mid + 0.1:
                    tss.append([g["x"], TS[g["c"]], None])
            for g in tsg:
                if g["y"] > mid + 0.1:
                    for t in tss:
                        if abs(t[0] - g["x"]) < 3:
                            t[2] = TS[g["c"]]
            # olaylar
            ev = []
            used = set()
            heads_n = [h for h in heads if abs(h["size"] - norm) < 0.5]
            graces = [h for h in heads if abs(h["size"] - norm) >= 0.5]
            heads_n.sort(key=lambda h: (h["x"], h["y"]))
            groups = []
            for h in heads_n:
                for gp in groups:
                    if any(abs(h["x"] - o["x"]) < 0.8 or (abs(h["x"] - o["x"]) < 1.6 * sp and abs(h["y"] - o["y"]) < 0.6 * sp) for o in gp):
                        gp.append(h)
                        break
                else:
                    groups.append([h])
            for gp in groups:
                x = min(h["x"] for h in gp)
                ev.append(dict(k="N", x=x, heads=gp))
            for g in gs:
                if g["c"] in REST and abs(g["size"] - norm) < 0.5:
                    ev.append(dict(k="R", x=g["x"], val=REST[g["c"]], g=g))
            ev.sort(key=lambda e: e["x"])
            dots = [g for g in gs if g["c"] == DOT]
            flags = [g for g in gs if g["c"] in FLAG]
            for e in ev:
                if e["k"] == "R":
                    g = e["g"]
                    e["dot"] = any(0 < d["x"] - g["x"] < 3 * sp and abs(d["y"] - g["y"]) < 1.2 * sp for d in dots)
                    e["dur"] = e["val"]
                    continue
                gp = e["heads"]
                base = NOTEHEAD[gp[0]["c"]]
                w = gp[0]["bb"][2] - gp[0]["bb"][0]
                ys = [h["y"] for h in gp]
                dur = base
                e["dot"] = any(0 < d["x"] - (h["x"] + w) < 2 * sp and abs(d["y"] - h["y"]) < 0.8 * sp for d in dots for h in gp)
                if base == 4:
                    # sap
                    xs = sorted(set([h["x"] for h in gp] + [h["x"] + w for h in gp]))
                    cand = [v for v in STEMS if any(abs(v[0] - xx) < 0.8 for xx in xs) and v[1] - 1 <= max(ys) and v[2] + 1 >= min(ys)]
                    n = 0
                    if cand:
                        v = max(cand, key=lambda v: v[2] - v[1])
                        up = abs(v[1] - min(ys)) > abs(v[2] - max(ys))
                        end = v[1] if up else v[2]
                        cnt = 0
                        for bpts in BEAMS:
                            by = beam_y(bpts, v[0])
                            if by is None:
                                continue
                            if up and end - 1.0 <= by <= end + 2.6 * sp:
                                cnt += 1
                            if not up and end - 2.6 * sp <= by <= end + 1.0:
                                cnt += 1
                        fl = [FLAG[f["c"]] for f in flags if abs(f["x"] - v[0]) < 1.5]
                        if fl:
                            dur = max(fl)
                        elif cnt:
                            dur = 4 * 2 ** cnt
                        e["stem"] = v
                    else:
                        e["nostem"] = True
                e["dur"] = dur
            # ölçülere böl
            bars = s["bars"]
            bounds = [s["sx0"]] + bars
            for e in ev:
                mi = None
                for i in range(len(bounds) - 1):
                    if bounds[i] < e["x"] < bounds[i + 1]:
                        mi = i
                e["m"] = mi
            out.append(dict(staff=s, system=sy, ev=ev, clef_at=clef_at, key_at=key_at, pos=pos, tss=tss, graces=graces, page=pno + 1, curves=CURVES, anahtarsiz=not clefs))
    # anahtarı basılmamış porte (sistem ortasında başlayan): sol anahtarı, donanım sistemdeki ilk anahtarlı porteden
    for it in out:
        if it["anahtarsiz"]:
            komsu = next(o for o in out if o["system"] is it["system"] and not o["anahtarsiz"])
            it["clef_at"] = lambda x: 30
            it["key_at"] = lambda x, k=komsu["key_at"]: k(x)
            it["uyari"] = "anahtar/donanım basılmamış; sol anahtarı ve komşu portenin donanımı varsayıldı"
    return out


def ad_kisa(a):
    if a is None:
        return None
    a = a.strip().rstrip(".")
    m = {"Soprano": "S", "Mezzosoprano": "MS", "Alto": "A", "Tenor": "T", "Bass": "B", "Bas": "B"}
    return m.get(a, a)


def build(pdfpath, pages, bas=1):
    pdf = pymupdf.open(pdfpath)
    parts = collections.OrderedDict()  # ad -> {olcu: [ev]}
    meta = {}
    olcu = bas
    ts = None
    for pno in pages:
        stv = page_events(pdf, pno - 1)
        systems = []
        for item in stv:
            if not systems or systems[-1][0]["system"] is not item["system"]:
                systems.append([])
            systems[-1].append(item)
        for sy in systems:
            no = sy[0]["system"][0].get("no")
            if no is not None and no != olcu:
                print(f"# uyarı: sayfa {pno} sistem başı ölçü {no}, sayılan {olcu}", file=sys.stderr)
                olcu = no
            nm = len(sy[0]["staff"]["bars"])
            onceki = None
            for k, item in enumerate(sy):
                item["ilk"] = olcu
                ad = ad_kisa(item["staff"]["ad"])
                if ad is None:
                    # adsız porte: sistemin en üstündeyse üst ses (D), değilse önceki portenin ikinci satırı (piyano sol el)
                    ad = "D" if k == 0 else (onceki + "2")
                onceki = ad
                for tsx in item["tss"]:
                    ts = (tsx[1], tsx[2])
                for mi in range(nm):
                    evs = [e for e in item["ev"] if e["m"] == mi]
                    parts.setdefault(ad, collections.OrderedDict())[olcu + mi] = (evs, item, ts)
            olcu += nm
    return parts


def spell(diat, alt):
    o = diat // 7
    st = STEP[diat % 7]
    return f"{st}{ {0: '', 1: '#', -1: 'b', 2: '##', -2: 'bb'}[alt]}{o}".replace(" ", "")


def render(parts):
    lines = {}
    for ad, ms in parts.items():
        prev_last = None
        toks_all = {}
        for m in sorted(ms):
            evs, item, ts = ms[m]
            pos = item["pos"]
            state = {}
            seen = set()
            toks, tot, uyar = [], 0.0, []
            for e in evs:
                d = e["dur"]
                q = 4.0 / d * (1.5 if e.get("dot") else 1)
                ds = f"{int(d)}{'.' if e.get('dot') else ''}"
                if e["k"] == "R":
                    if d == 1 and not any(x["k"] == "N" for x in evs) and ts:
                        q = ts[0] * 4.0 / ts[1]
                    tot += q
                    toks.append(f"r/{ds}")
                    continue
                tot += q
                if e.get("nostem"):
                    uyar.append("sapsız siyah nota")
                key = item["key_at"](e["x"])
                names = []
                for h in e["heads"]:
                    diat = item["clef_at"](h["x"]) + pos(h["y"])
                    if h.get("acc") is not None:
                        alt = h["acc"]
                        state[diat] = alt
                    elif diat in state:
                        alt = state[diat]
                    elif diat not in seen and prev_last and prev_last[0] == diat and h["tie_in"]:
                        alt = prev_last[1]
                        state[diat] = alt
                        if alt != key.get(diat % 7, 0):
                            uyar.append(f"bağla taşınan değiştirici {spell(diat, alt)}")
                    else:
                        alt = key.get(diat % 7, 0)
                    seen.add(diat)
                    names.append((diat, alt, h["tie_in"]))
                names.sort(reverse=True)
                if len(names) > 1:
                    uyar.append("akor " + "+".join(spell(n[0], n[1]) for n in names))
                toks.append(f"{'~' if names[0][2] and prev_last and prev_last[0] == names[0][0] else ''}{spell(names[0][0], names[0][1])}/{ds}")
                prev_last = names[0][:2]
            ng = sum(1 for g in item["graces"] if item_m(item, g) == m)
            if ng:
                uyar.append(f"süs notası {ng} (atlandı)")
            toks_all[m] = (toks, tot, ts, uyar, item["page"])
        lines[ad] = toks_all
    return lines


def item_m(item, g):
    s = item["staff"]
    bounds = [s["sx0"]] + s["bars"]
    for i in range(len(bounds) - 1):
        if bounds[i] < g["x"] < bounds[i + 1]:
            return item["ilk"] + i
    return None


def yaz(L, spec):
    """spec: 'S:1-32,A:1-20+86-97' → doğru nota satırları (ilk ölçüsü 1 olmayan bölüm 'S@86:' ile başlar)."""
    out = []
    for parca in spec.split(","):
        ad, ar = parca.split(":")
        for r in ar.split("+"):
            m0, m1 = map(int, r.split("-"))
            olc, notlar = [], []
            for m in range(m0, m1 + 1):
                toks, tot, ts, uyar, pg = L[ad][m]
                bek = ts[0] * 4.0 / ts[1]
                if abs(tot - bek) > 1e-6:
                    raise SystemExit(f"{ad} {m}: süre toplamı {tot} ≠ {bek}")
                if toks == ["r/1"] and ts != (4, 4):
                    toks = [{(2, 4): "r/2", (3, 4): "r/2.", (6, 8): "r/2."}[ts]]
                olc.append(" ".join(t.lstrip("~") for t in toks))
                notlar += [f"{m}: {u}" for u in uyar]
            out.append(f"{ad if m0 == 1 else f'{ad}@{m0}'}: " + " | ".join(olc))
            if notlar:
                out.append(f"# {ad} {m0}-{m1}: " + "; ".join(notlar))
    return out


if __name__ == "__main__":
    pdf = sys.argv[1]
    a, b = map(int, sys.argv[2].split("-"))
    L = render(build(pdf, range(a, b + 1)))
    if len(sys.argv) > 3:
        print("\n".join(yaz(L, sys.argv[3])))
    else:
        for ad, ms in L.items():
            print(ad)
            for m, (toks, tot, ts, uyar, pg) in ms.items():
                beklenen = ts[0] * 4.0 / ts[1] if ts else None
                fark = "" if beklenen is None or abs(tot - beklenen) < 1e-6 else " !=" + format(beklenen, "g")
                print(f"  {m:3d} s{pg} [{tot:g}{fark}] {' '.join(toks)}  {'; '.join(uyar)}")
