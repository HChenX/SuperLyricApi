# SuperLyricApi 5.0 consumer rules.
#
# 线上编解码不依赖注解与反射，下面几条是唯一的运行时约定。

# 枚举常量名直接写入帧，改名会破坏协议。
-keepclassmembers enum com.hchen.superlyricapi.** { *; }

# 公开入口只保留名称，允许裁剪与优化。
-keepnames class com.hchen.superlyricapi.SuperLyric { public *; }
-keepnames interface com.hchen.superlyricapi.Publisher { *; }
-keepnames interface com.hchen.superlyricapi.Receiver { *; }
-keepnames interface com.hchen.superlyricapi.LyricListener { *; }

# 隐藏 API 由平台提供，编译期只有桩类。
-dontwarn android.os.ServiceManager
