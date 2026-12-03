"""homr kodlayıcısının MatMul ağırlıklarını 8 bite nicemler (G7 §4.5, K-031). Kullanım: homr_nicemle.py <fp32.onnx> <int8.onnx>

ONNX Runtime dinamik nicemleme (QInt8 ağırlık, etkinlikler çalışırken nicemlenir): homr'un kod çözücüsü de böyle
yayımlanır. Evrişim (Conv) katmanları fp32 kalır. Çıktı belirlenimcidir (onnx 1.23.2, onnxruntime 1.32.0); betik
çağıran SHA-256'yı doğrular.
"""
import sys

from onnxruntime.quantization import QuantType, quantize_dynamic

quantize_dynamic(sys.argv[1], sys.argv[2], op_types_to_quantize=["MatMul"], weight_type=QuantType.QInt8)
