# SuperLyricApi 5.0 consumer rules.
#
# 线上编解码不再依赖注解与反射，下面几条是唯一的运行时约定。

# 枚举常量名直接写入帧，改名会破坏协议。
-keepclassmembers enum com.hchen.superlyricapi.** { *; }

# 3.x Parcelable 的类名写入 parcel，两端必须一致。
-keep class com.hchen.superlyricapi.SuperLyricData { *; }
-keep class com.hchen.superlyricapi.SuperLyricLine { *; }
-keep class com.hchen.superlyricapi.SuperLyricWord { *; }

# 公开入口保持名称，便于宿主定位异常栈。
-keep class com.hchen.superlyricapi.SuperLyric { public *; }
-keep interface com.hchen.superlyricapi.Publisher { *; }
-keep interface com.hchen.superlyricapi.Receiver { *; }
-keep interface com.hchen.superlyricapi.LyricListener { *; }

# 隐藏 API 由平台提供，编译期只有桩类。
-dontwarn android.os.ServiceManager
