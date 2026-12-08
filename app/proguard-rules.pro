# ONNX Runtime yerel kod üzerinden yansıma ile sınıflara erişir.
-keep class ai.onnxruntime.** { *; }

# Görev 7 §5.1 (K-083): porte WebView köprüsü; JavaScript'ten adıyla çağrılan yöntemler küçültmede korunur
-keepattributes JavascriptInterface
-keepclassmembers class com.notauyumu.studio.ui.PorteKoprusu {
    @android.webkit.JavascriptInterface <methods>;
}
