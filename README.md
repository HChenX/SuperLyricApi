<div align="center">
<h1>SuperLyricApi</h1>

![stars](https://img.shields.io/github/stars/HChenX/SuperLyricApi?style=flat)
![Github repo size](https://img.shields.io/github/repo-size/HChenX/SuperLyricApi)
[![GitHub release (latest by date)](https://img.shields.io/github/v/release/HChenX/SuperLyricApi)](https://github.com/HChenX/SuperLyricApi/releases)
![last commit](https://img.shields.io/github/last-commit/HChenX/SuperLyricApi?style=flat)

<p><b><a href="README-en.md">English</a> | <a href="README.md">简体中文</a></b></p>
<p>基于 Binder 的歌词传输 API</p>
</div>

---

## 简介

SuperLyricApi 通过 Binder 将音乐软件的歌词实时传给客户端：发布端调 `publish()`，接收端调 `register()`。

## 引入依赖

```groovy
// settings.gradle
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}

// build.gradle (app module)
dependencies {
    implementation 'com.github.HChenX:SuperLyricApi:5.0'
}
```

- 仅需依赖 `SuperLyricApi`；3.x 兼容产物 `SuperLyricApiLegacy` 以 `runtime` 方式自动带入，编译期不可见，不要手动引用或排除。
- 内置 `consumer-rules.pro`（固定线上枚举名、3.x Parcelable 类名与公开入口名），宿主无需额外混淆规则。编解码手写且零反射。

## 发布端

Kotlin：

```kotlin
val lines = listOf(
    Line(
        text = "你好世界",
        start = 0,
        end = 900,
        words = listOf(Word("你好", 0, 400), Word("世界", 400, 900)),
        translation = "Hello World",
        phonetic = "Ni Hao Shi Jie",
    ),
    Line(text = "对唱副声部", start = 900, end = 2000, isDuet = true),
)
val doc = Lyric("song_1001", "歌曲标题", "艺术家", "专辑", 180_000L, lines)

when (SuperLyric.publisher().publish(doc)) {
    Publisher.PublishResult.OK -> Unit
    Publisher.PublishResult.SERVICE_UNAVAILABLE -> Unit
    Publisher.PublishResult.PAYLOAD_TOO_LARGE -> Unit
    else -> Unit
}
```

Java：

```java
List<Line> lines = new ArrayList<>();
lines.add(new Line("你好世界", 0, 900,
        Arrays.asList(new Word("你好", 0, 400), new Word("世界", 400, 900)),
        "Hello World", "Ni Hao Shi Jie"));
lines.add(new Line("对唱副声部", 900, 2000, null, "Duet line", null, true));

Lyric doc = new Lyric("song_1001", "歌曲标题", "艺术家", "专辑", 180_000L, lines);

Publisher.PublishResult result = SuperLyric.publisher().publish(doc);
Publisher.PublishResult cleared = SuperLyric.publisher().clear();
```

| 字段 | 要求 | 说明 |
|---|---|---|
| `id` | 必填，非空白 | 曲目标识，接收端按此区分缓存 |
| `title` | 发布必填，非空白 | 用于显示与服务端曲目校验（模型允许空串以兼容旧通道） |
| `artist`、`album` | 必填，可空串 | 空串表示未知 |
| `duration` | 必填，>= 0 | 毫秒，0 表示未知（服务端可补齐） |
| `lines` | 必填，非空 | 按 `start` 升序、`end >= start`，允许时间区间重叠（如对唱同步行） |
| `words` | 选填 | 按 `start` 升序，空列表归一化为 null |
| `translation`、`phonetic` | 选填 | 翻译与注音/罗马音 |
| `isDuet` | 选填，默认 `false` | 是否为对唱副声部行（如 Apple Music 对唱右对齐行） |

构造器在参数非法或时序倒错时抛 `IllegalArgumentException`；`title` 由 `publish()` 校验。切歌直接再次 `publish()`，仅在需要立刻清空时调用 `clear()`。

## 接收端

Kotlin：

```kotlin
val listener = object : LyricListener {
    override fun onLyric(view: LyricView) {
        val line = view.line ?: return
        val isDuet = line.isDuet
        val position = view.positionAt()
    }

    override fun onStop(stop: Stop) {
        val reason = stop.reason
        val publisher = stop.publisher
    }
}

SuperLyric.receiver().register(listener)

when (val snapshot = SuperLyric.receiver().latest()) {
    is SessionSnapshot.Active -> snapshot.view
    is SessionSnapshot.Ended -> snapshot.stop
    SessionSnapshot.Idle, SessionSnapshot.Unavailable -> Unit
}

SuperLyric.receiver().unregister(listener)
```

Java：

```java
LyricListener listener = new LyricListener() {
    @Override
    public void onLyric(LyricView view) {
        Line line = view.getLine();
        if (line != null && line.isDuet()) { /* 右对齐对唱行 */ }
        long position = view.positionAt();
    }

    @Override
    public void onStop(Stop stop) {
        StopReason reason = stop.getReason();
        String publisher = stop.getPublisher();
    }
};

SuperLyric.receiver().register(listener);

SessionSnapshot snapshot = SuperLyric.receiver().latest();
if (snapshot instanceof SessionSnapshot.Active active) {
    LyricView current = active.getView();
}

SuperLyric.receiver().unregister(listener);
```

- 支持注册多个监听器，同一监听器重复注册不会重复投递。
- 注册时若有在播会话立即推送全量帧；会话已结束则推送停止事件。
- `latest()` 返回 `Active` / `Ended` / `Idle` / `Unavailable`；`stats()` 返回投递/丢弃统计与最近投递时刻。

### 线程、回调与进度外推

- 回调运行在 Binder 线程，且可能在 `register()` 返回前触发，不要直接操作 UI。
- 单次回调需在 500ms 内返回；连续 3 次超时会被服务端移除订阅，需重新 `register()`。
- 所有跨进程方法均标注 `@WorkerThread`；`latest()` 会让服务端重编码全量帧，不要轮询，也不要在回调内调用。
- `view.positionAt()` 基于 `capturedAtMs` 与单调时钟外推当前进度；快照时刻未知、倍速无效或处于非 `PLAYING` 态时直接返回快照值 `position`。

### 状态查询

- `isAvailable()`：仅表示本机注册了歌词服务，不代表已授权。
- `status()`：一次调用区分 `UNAVAILABLE`、`DENIED`、`LEGACY`、`V4`、`V5`。
- `serverApiVersion()`：服务端 API 版本号（4.0 为 40、5.0 为 50）；3.x、未授权或不可用时返回 0。
- `isRegistered()`：查询服务端是否仍持有订阅（4.0 服务端退回本地状态）；结合 `stats().lastDeliveryAtMs` 可识别静默断链。

## 公开 API 一览

| 类型 | 用途 |
|---|---|
| `SuperLyric` | 入口：`isAvailable()`、`status()`、`serverApiVersion()`、`publisher()`、`receiver()` |
| `Publisher` | `publish(Lyric)`、`clear()`、`PublishResult` |
| `Receiver` | `register()`、`unregister()`、`unregisterAll()`、`isRegistered()`、`latest()`、`stats()` |
| `SessionSnapshot` | `Active`、`Ended`、`Idle`、`Unavailable` |
| `LyricListener` | `onLyric(LyricView)`、`onStop(Stop)` |
| `LyricView` | 歌词文档、当前行、进度快照、倍速、播放状态、发布方、`positionAt()` |
| `Lyric`、`Line`、`Word` | 只读歌词模型 |
| `Stop`、`StopReason`、`PlaybackState` | 停止事件与播放状态 |

`wire.*`、`model.State` 及 AIDL 属于服务端 SPI（标注 `@RestrictTo`），宿主无需接触。

## 兼容性

5.0 与 4.0 共用 `FORMAT 1` 线格式；5.0 新增的 `State.capturedAtMs` 与 `Line.isDuet` 在 4.0 端按未知字段自动跳过。

| 客户端 | 服务端 | 行为 |
|---|---|---|
| 5.0 | 5.0 | 完整功能 |
| 5.0 | 4.0 | 完整功能，`capturedAtMs = 0`、`positionAt()` 退回快照值 |
| 4.0 | 5.0 | 自动跳过 5.0 新增字段（`capturedAtMs`、`isDuet`） |
| 5.0 | 3.x | 自动与 3.x 冻结模型互转 |

3.x 通道能力边界：
- `publish()`、`clear()`、`register()` 均返回 `UNCONFIRMED`，且无法判定授权（`status()` 固定为 `LEGACY`）。
- 3.x 不暴露播放态与对唱标记：`state` 为 null、`speed` 为 1（暂停时 `positionAt()` 仍会外推）、`isDuet` 不透传。
- 3.x 发布为静态快照，旧接收端自行推算进度。

## 扩展线协议（维护者）

1. 在对应 `*Codec` 中追加未使用的字段号（只增不改、不复用）。
2. 更新 `WireFixtureTest` 的 `FULL_FRAME_HEX`；`STOP_FRAME_HEX` 作为对照不应变化。
3. 新增枚举常量同步更新 `EnumNamesTest`（常量名参与线编码）。
4. 单帧上限 512KB，超限 `encode()` 抛 `FrameTooLargeException`，`publish()` 返回 `PAYLOAD_TOO_LARGE`。

## 构建与测试

```bash
./gradlew :api:check :legacy:check
./gradlew :api:assembleRelease :legacy:assembleRelease :app:assembleRelease
```

`check` 覆盖单元测试、Lint、ABI 快照、AIDL 冻结、线协议字节向量与 AAR/POM 产物断言。

## 相关项目

- [SuperLyricX](https://github.com/HChenX/SuperLyricX)
- [SuperLyric](https://github.com/HChenX/SuperLyric)
