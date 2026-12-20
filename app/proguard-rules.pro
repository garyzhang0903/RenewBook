# 数据用 org.json 手动读写，反射很少，这里保留 Compose 与协程的默认规则即可
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn kotlinx.coroutines.**
