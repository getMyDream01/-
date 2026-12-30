# ── 自家代码整体保留：包不大，序列化/Composable/反射入口都不裁 ──────────────
-keep class com.king.novels.** { *; }
-keepclassmembers class com.king.novels.** { *; }

# ── kotlinx.serialization：保留序列化类与其生成的 Serializer ────────────────
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keepclassmembers class com.king.novels.** {
    @kotlinx.serialization.Serializable <methods>;
    @kotlinx.serialization.Serializable <fields>;
}

# ── Compose 编译器生成的代码 ──────────────────────────────────────────────
-keep class androidx.compose.** { *; }

# ── Android 组件 ──────────────────────────────────────────────────────────
-keep class * extends android.app.Activity { *; }
-keep class * extends android.app.Application { *; }
-keep class * extends android.content.ContentProvider { *; }

# 保留 R 类（资源 id 引用）
-keep class com.king.novels.R { *; }
-keep class com.king.novels.R$* { *; }
