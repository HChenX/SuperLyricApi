# SuperLyricApiLegacy 5.0 consumer rules.
#
# 类名会写入 parcel，改名会破坏 3.x 互通，宿主不要移除本文件的规则。

-keep class com.hchen.superlyricapi.SuperLyricData { *; }
-keep class com.hchen.superlyricapi.SuperLyricLine { *; }
-keep class com.hchen.superlyricapi.SuperLyricWord { *; }
