"""EK3 X2 (K-043 b): SiniflandiriciKapi altın test verisi. Kodla üretilen sentetik sinyal (telif yok) özgün EfficientAT
torch ön işlemesinden (models/preprocess.py AugmentMelSTFT, eval) ve özgün torch modelinden (mn04_as_mAP_432.pt) geçirilir;
Kotlin tarafı (jvmTest `SiniflandiriciKapiTest`) aynı sinyalle log-mel ve ONNX Runtime logitlerini bunlarla karşılaştırır.
Ayrıca `YenidenOrnekleyici`'nin numpy aktarımının (x2_kapi_egit.py; lojistik katman onunla eğitilir) birkaç çıktısı yazılır.

Kullanım (torch + torchaudio olan ayrı sanal ortamda; EfficientAT kaynağı ve ağırlığı GitHub'dan, x2_siniflandirici_fizibilite.py
başlığındaki gibi):
  python -I scripts/x2_kapi_altin.py <EfficientAT kaynak dizini> <mn04_as_mAP_432.pt> core/src/jvmTest/resources/siniflandirici/altin.json
"""
import json, os, sys
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x2_kapi_egit as k


def main():
    src, pt, cikti = (os.path.abspath(v) for v in sys.argv[1:4])
    sys.path.insert(0, src)
    os.chdir(src)  # EfficientAT helpers/utils.py sınıf listesini göreli yoldan okur
    import torch
    from models.mn.model import get_model
    from models.preprocess import AugmentMelSTFT
    m = get_model(width_mult=0.4, pretrained_name=None, head_type='mlp')
    m.load_state_dict(torch.load(pt, map_location='cpu', weights_only=True)); m.eval()
    mel = AugmentMelSTFT(n_mels=128, sr=32000, win_length=800, hopsize=320); mel.eval()
    a = k.sentetik(80000, 32000)  # 2,5 sn, 32 kHz
    with torch.no_grad():
        s = mel(torch.from_numpy(a[None]))[0].numpy()  # [128, T]
        T = s.shape[1]
        girisler = [(0, T), (0, 100), (100, 200)]
        logit = [m(torch.from_numpy(s[None, None, :, b:e].copy()))[0][0].numpy() for b, e in girisler]
    print('numpy log-mel / torch |Δ|', float(np.abs(k.eat_logmel(a) - s).max()))
    kareler = sorted(set([0, 1, 2, T - 3, T - 2, T - 1] + list(range(0, T, 7))))
    g = k.sentetik(22050, 22050)
    y = k.yeniden_ornekle(g, 22050, 32000)
    yi = sorted(set([0, 1, 2, 17, 18, 19, 1000, 12345, len(y) - 20] + list(range(0, len(y), 997)) + list(range(len(y) - 19, len(y)))))
    json.dump({
        '_aciklama': 'scripts/x2_kapi_altin.py üretir. sinyal: x2_kapi_egit.sentetik(80000, 32000); mel: EfficientAT AugmentMelSTFT '
                     '(eval) çıktısının seçili kareleri [kare][128]; logit: özgün torch mn04_as, mel kare aralıkları için.',
        'n': 80000, 'sr': 32000, 'T': T,
        'mel_kareler': kareler, 'mel': [[round(float(v), 7) for v in s[:, j]] for j in kareler],
        'logit_araliklar': girisler, 'logit': [[round(float(v), 6) for v in l] for l in logit],
        'yeniden_ornekleme': {'giris': 'sentetik(22050, 22050)', 'n_cikis': len(y), 'indis': yi,
                              'deger': [round(float(y[i]), 9) for i in yi]},
    }, open(cikti, 'w'))
    print('yazıldı', cikti, 'T', T)


if __name__ == '__main__':
    main()
