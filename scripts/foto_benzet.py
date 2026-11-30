"""Temiz bir nota görüntüsünden telefon fotoğrafına benzeyen bir sürüm üretir: hafif eğiklik, perspektif,
eşit olmayan ışık, bulanıklık, gürültü ve JPEG sıkıştırması. Kullanım: python foto_benzet.py <girdi.png> <cikti.jpg> [tohum]"""
import sys, random
from PIL import Image, ImageFilter, ImageEnhance
import numpy as np

src, dst = sys.argv[1], sys.argv[2]
rnd = random.Random(int(sys.argv[3]) if len(sys.argv) > 3 else 7)
im = Image.open(src).convert("L")
w, h = im.size
im = im.rotate(rnd.uniform(-2.5, 2.5), resample=Image.BICUBIC, expand=True, fillcolor=235)
w, h = im.size
d = 0.03
coeffs_src = [(0, 0), (w, 0), (w, h), (0, h)]
coeffs_dst = [(rnd.uniform(0, d) * w, rnd.uniform(0, d) * h), (w - rnd.uniform(0, d) * w, rnd.uniform(0, d) * h),
              (w - rnd.uniform(0, d) * w, h - rnd.uniform(0, d) * h), (rnd.uniform(0, d) * w, h - rnd.uniform(0, d) * h)]
def find_coeffs(pa, pb):
    A = []
    for p1, p2 in zip(pa, pb):
        A.append([p1[0], p1[1], 1, 0, 0, 0, -p2[0] * p1[0], -p2[0] * p1[1]])
        A.append([0, 0, 0, p1[0], p1[1], 1, -p2[1] * p1[0], -p2[1] * p1[1]])
    A = np.array(A, dtype=float); B = np.array(pb, dtype=float).reshape(8)
    return np.linalg.solve(A, B)
im = im.transform((w, h), Image.PERSPECTIVE, find_coeffs(coeffs_dst, coeffs_src), Image.BICUBIC, fillcolor=235)
a = np.asarray(im).astype(np.float32)
yy, xx = np.mgrid[0:h, 0:w]
light = 0.75 + 0.25 * (xx / w) + 0.1 * np.sin(yy / h * 3.1)
a = a * light + np.random.default_rng(rnd.randint(0, 9999)).normal(0, 9, a.shape)
im = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(1.1))
im = ImageEnhance.Contrast(im).enhance(0.8)
im.save(dst, quality=72)
