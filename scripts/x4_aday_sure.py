#!/usr/bin/env python3
"""EK3 X4.1: aday perde/nota modellerinin CPU süresi ve belleği (4 dakikalık ses, tek iş parçacığı) ve ONNX'e
çevrilebilirlik denemesi. Her aday ayrı bir alt süreçte koşar; tepe bellek (VmHWM) o sürecindir.

Ses: külliyatın dev kümesinden sıralı temiz.wav'lar uç uca eklenerek 240 sn (telifsiz sentetik). Sonuç JSON'a yazılır.

  <venv>/bin/python scripts/x4_aday_sure.py --kok /home/user/nota-uyumu/testdata-ozel/kulliyat --cikti sure.json \
      [--adaylar basicpitch,swiftf0,fcpe,crepe_tiny,crepe_full,pesto] [--onnx <dizin>]

--onnx verilirse torch modelleri torch.onnx.export ile o dizine çevrilmeye çalışılır (yalnız deneme; dosyalar
commit edilmez), başarılıysa ONNX Runtime'da (tek iş parçacığı) aynı ses için süre ve en büyük fark ölçülür.
crepe_full gerçek zamandan yavaş olduğu için 30 sn'lik baştan ölçülüp 240 sn'ye doğrusal ölçeklenir (raporda belirtilir).
"""
import argparse
import json
import os
import subprocess
import sys
import time

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x4_ortak as xo  # noqa: E402

BURADA = os.path.dirname(os.path.abspath(__file__))
SURE_SN = 240.0


def ses_hazirla(kok, hedef):
    d = os.path.join(kok, "dev")
    parca = []
    toplam = 0
    for p in sorted(os.listdir(d)):
        w = os.path.join(d, p, "ses", "temiz.wav")
        if not os.path.isfile(w):
            continue
        x, sr = xo.wav_oku(w)
        x16 = xo.yeniden_ornekle(x, sr, 16000)
        parca.append(x16)
        toplam += len(x16)
        if toplam >= SURE_SN * 16000:
            break
    x16 = np.concatenate(parca)[: int(SURE_SN * 16000)]
    np.save(hedef, x16)
    return hedef


def vmhwm_mb():
    with open("/proc/self/status") as f:
        for s in f:
            if s.startswith("VmHWM:"):
                return int(s.split()[1]) / 1024.0
    return float("nan")


def vmrss_mb():
    with open("/proc/self/status") as f:
        for s in f:
            if s.startswith("VmRSS:"):
                return int(s.split()[1]) / 1024.0
    return float("nan")


def cocuk(aday, ses_yolu, onnx_dizin):
    """Alt süreç: tek adayı ölçer, JSON satırı basar."""
    x16 = np.load(ses_yolu)
    sure = len(x16) / 16000.0
    olcek = 1.0
    if aday == "crepe_full":
        x16 = x16[: 30 * 16000]
        olcek = sure / 30.0
    sonuc = {"aday": aday, "ses_sn": sure, "olcek": olcek}
    import x4_nota_olc as no
    if aday != "basicpitch" and aday != "swiftf0":
        no._torch_tek()
    rss0 = vmrss_mb()
    t_yuk = time.process_time()
    if aday == "basicpitch":
        m = no.BasicPitchOrt()
        x = xo.yeniden_ornekle(x16, 16000, xo.BP_SR)
        f = lambda: m.calistir(x)  # noqa: E731
    else:
        m = no.Kaynak(aday)
        f = lambda: m.calistir(x16)  # noqa: E731
    sonuc["yukleme_cpu_sn"] = time.process_time() - t_yuk
    t0, w0 = time.process_time(), time.time()
    cikti = f()
    sonuc["cpu_sn"] = (time.process_time() - t0) * olcek
    sonuc["duvar_sn"] = (time.time() - w0) * olcek
    sonuc["rtf"] = sonuc["cpu_sn"] / sure
    sonuc["rss_once_mb"] = rss0
    sonuc["tepe_mb"] = vmhwm_mb()
    if aday in ("fcpe", "crepe_tiny", "crepe_full", "pesto"):
        import torch
        net = {"fcpe": lambda: m.m.model if hasattr(m.m, "model") else m.m}.get(aday)
        sonuc["parametre"] = None
        try:
            if aday == "fcpe":
                mod = m.m
            elif aday.startswith("crepe"):
                import torchcrepe
                torchcrepe.load.model("cpu", aday.split("_")[1])
                mod = torchcrepe.infer.model
            else:
                import pesto
                mod = pesto.load_model("mir-1k_g7", step_size=10.0)
            sonuc["parametre"] = int(sum(p.numel() for p in mod.parameters()))
        except Exception as e:  # noqa: BLE001
            sonuc["parametre_hata"] = repr(e)[:200]
        if onnx_dizin:
            sonuc["onnx"] = onnx_dene(aday, mod, x16, onnx_dizin)
    print("SONUC " + json.dumps(sonuc))


def onnx_dene(aday, mod, x16, dizin):
    """Çekirdek ağı ONNX'e çevirmeyi dener. Girdi: modelin kendi ön işlemesinin ağ girdisi (CREPE: 1024 örneklik
    çerçeveler; FCPE: mel; PESTO: CQT). Ön işleme (mel/CQT) ağın dışında kalır; aktarımda ayrıca yazılmalı."""
    import torch
    _FcpeSar, _PestoSar = _sarmalayicilar()
    os.makedirs(dizin, exist_ok=True)
    yol = os.path.join(dizin, aday + ".onnx")
    o = {"yol": yol}
    try:
        mod.eval()
        if aday.startswith("crepe"):
            ornek = torch.randn(64, 1024)
            ag = mod
        elif aday == "fcpe":
            ag = mod.model if hasattr(mod, "model") else mod
            # FCPE ağı mel [B, T, 128] alır (cf_naive_mel_pe)
            n_mel = getattr(getattr(mod, "args", None), "mel", None)
            n_mel = getattr(n_mel, "num_mels", 128) if n_mel is not None else 128
            ornek = torch.randn(1, 400, n_mel)
            ag = _FcpeSar(ag)
        else:
            ag = mod
            ornek = torch.randn(1, 1, 16000)
            ag = _PestoSar(mod)
        t0 = time.time()
        with torch.no_grad():
            torch.onnx.export(ag, (ornek,), yol, opset_version=17, input_names=["x"], output_names=["y"],
                              dynamic_axes={"x": {0: "b"} if aday.startswith("crepe") else {1: "t"}}, dynamo=False)
        o["sure_sn"] = round(time.time() - t0, 1)
        o["boyut_mb"] = round(os.path.getsize(yol) / 1e6, 2)
        import onnx
        g = onnx.load(yol)
        o["op_turleri"] = sorted({n.op_type for n in g.graph.node})
        import onnxruntime as ort
        so = ort.SessionOptions(); so.intra_op_num_threads = 1; so.inter_op_num_threads = 1
        s = ort.InferenceSession(yol, so, providers=["CPUExecutionProvider"])
        with torch.no_grad():
            beklenen = ag(ornek)
        beklenen = beklenen[0] if isinstance(beklenen, (tuple, list)) else beklenen
        y = s.run(None, {"x": ornek.numpy()})[0]
        o["en_buyuk_fark"] = float(np.max(np.abs(y - beklenen.numpy())))
        o["basari"] = True
    except Exception as e:  # noqa: BLE001
        o["basari"] = False
        o["hata"] = repr(e)[:300]
    return o


def _sarmalayicilar():
    """torch sarmalayıcıları yalnız ONNX denemesinde tanımlanır (ORT adaylarının süreci torch yüklemesin: bellek)."""
    import torch as _t

    class _FcpeSar(_t.nn.Module):
        def __init__(self, ag):
            super().__init__(); self.ag = ag

        def forward(self, mel):
            return self.ag(mel, infer=True, return_hz_f0=False) if "infer" in self.ag.forward.__code__.co_varnames else self.ag(mel)

    class _PestoSar(_t.nn.Module):
        def __init__(self, m):
            super().__init__(); self.m = m

        def forward(self, x):
            r = self.m(x[0], sr=16000, return_activations=False)
            return r[0] if isinstance(r, (tuple, list)) else r
    return _FcpeSar, _PestoSar


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--kok", required=False, default=None)
    ap.add_argument("--adaylar", default="basicpitch,swiftf0,fcpe,crepe_tiny,crepe_full,pesto")
    ap.add_argument("--onnx", default=None)
    ap.add_argument("--ses", default=None, help="hazır 16 kHz .npy (verilmezse külliyattan kurulur)")
    ap.add_argument("--cikti", default=None)
    ap.add_argument("--_cocuk", default=None, help=argparse.SUPPRESS)
    a = ap.parse_args(argv)
    if a._cocuk:
        cocuk(a._cocuk, a.ses, a.onnx)
        return
    if not a.ses:
        import tempfile
        d = a.onnx or tempfile.mkdtemp(prefix="x4_sure_")
        os.makedirs(d, exist_ok=True)
        a.ses = ses_hazirla(a.kok, os.path.join(d, "x4_4dk_16k.npy"))
    ses = a.ses
    sonuclar = []
    for ad in a.adaylar.split(","):
        komut = [sys.executable, os.path.abspath(__file__), "--_cocuk", ad, "--ses", ses] + (["--onnx", a.onnx] if a.onnx else [])
        env = dict(os.environ, OMP_NUM_THREADS="1", MKL_NUM_THREADS="1", OPENBLAS_NUM_THREADS="1")
        r = subprocess.run(komut, capture_output=True, text=True, env=env)
        satir = [s for s in r.stdout.splitlines() if s.startswith("SONUC ")]
        if satir:
            o = json.loads(satir[-1][6:])
        else:
            o = {"aday": ad, "hata": (r.stderr or r.stdout)[-600:]}
        print(json.dumps(o, ensure_ascii=False), flush=True)
        sonuclar.append(o)
    if a.cikti:
        json.dump(sonuclar, open(a.cikti, "w", encoding="utf-8"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
