"""homr kodlayıcısını küçültür (G7 §4.5, Ek 1 §3, K-034). Kullanım: homr_nicemle.py <fp32.onnx> <çıktı.onnx> [fp16|int8]

- fp16 (varsayılan): ağırlıklar 16 bit kayan noktada saklanır, girdi ve çıktı 32 bit kalır (onnxconverter-common,
  keep_io_types). ONNX Runtime CPU'da hesap 32 bit yapılır; yalnız ağırlıkların yuvarlanması fark eder.
- int8: MatMul ağırlıkları 8 bit (ONNX Runtime dinamik nicemleme). Ek 1 §3 kabul korumasını geçmedi (10. sınıf eserinde
  Soprano'da bir nota kayboldu: koro doğruluğu −0,5, parti eşleme −5 puan); yalnız ölçüm için kalır.
Çıktı belirlenimcidir (sürümler homr_modelleri.sh'te sabit); çağıran SHA-256'yı doğrular.
"""
import sys

import onnx

kip = sys.argv[3] if len(sys.argv) > 3 else "fp16"
if kip == "int8":
    from onnxruntime.quantization import QuantType, quantize_dynamic
    quantize_dynamic(sys.argv[1], sys.argv[2], op_types_to_quantize=["MatMul"], weight_type=QuantType.QInt8)
else:
    from onnxconverter_common import float16
    onnx.save(float16.convert_float_to_float16(onnx.load(sys.argv[1]), keep_io_types=True), sys.argv[2])
