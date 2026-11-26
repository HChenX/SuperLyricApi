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

## 概述

SuperLyricApi 用 Binder 把音乐软件的歌词送到客户端：发布端只调用 `publish()`，接收端只调用 `register()`。

## 添加依赖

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

AAR 自带 `consumer-rules.pro`，宿主不需要额外规则。

工程发布两个产物：`SuperLyricApi` 是宿主唯一需要依赖的入口；`SuperLyricApiLegacy` 保存 3.x 数据模型与对应 AIDL，由 `SuperLyricApi` 以 runtime 依赖带入，宿主编译期看不到，也不要手动引用或排除。

## 发布端

Kotlin：

```kotlin
val lines = listOf(
    Line(
        "你好世界", 0, 900,
        listOf(Word("你好", 0, 400), Word("世界", 400, 900)),
        "Hello World",
        "Ni Hao Shi Jie",
    ),
    Line("下一句歌词", 900, 2000),
)
val doc = Lyric("song_1001", "歌曲标题", "艺术家名称", "专辑名称", 180_000L, lines)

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
lines.add(new Line("下一句歌词", 900, 2000, null, "Next Line", null));

Lyric doc = new Lyric("song_1001", "歌曲标题", "艺术家名称", "专辑名称", 180_000L, lines);

Publisher.PublishResult result = SuperLyric.publisher().publish(doc);
boolean cleared = SuperLyric.publisher().clear();
```

| 字段 | 要求 | 说明 |
|---|---|---|
| `id` | 必填，不能为空白 | 曲目标识，接收端按此区分缓存 |
| `title` | 必填，不能为空白 | 用于显示与服务端曲目校验 |
| `artist`、`album` | 必填参数，可传空串 | 空串表示未知 |
| `duration` | 必填，0 表示未知 | 服务端可补齐 |
| `lines`，每行 `start`、`end` | 必填 | 行按 `start` 升序，`end` 不早于 `start` |
| `words` | 选填 | 按 `start` 升序 |
| `translation`、`phonetic` | 选填 | 缺省时按无翻译处理 |

构造器校验曲目标识、时长、行序与逐字顺序，取值非法时抛 `IllegalArgumentException`；`title` 由 `publish()` 校验。切歌时直接再次 `publish()`，系统会处理旧数据；`clear()` 返回是否已送达服务端。

## 接收端

Kotlin：

```kotlin
val listener = object : LyricListener {
    override fun onLyric(view: LyricView) {
        val line = view.line ?: return
        val position = view.positionAt()
        val stats = SuperLyric.receiver().stats()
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

- 支持注册多个不同的接收器，同一监听器重复注册不会重复投递。
- 注册时若有在播会话，服务端立即推送一次 FULL；会话已结束则推送一次 STOP。
- `latest()` 返回 `Active`、`Ended`、`Idle` 或 `Unavailable`，不再用 null 兼表多种含义。
- `stats()` 给出投递数、丢弃数与最近一次丢弃原因。
- 3.x 通道没有返回值，此时 `register()` 返回 `RegisterResult.UNCONFIRMED`。

### 线程与回调预算

- 回调在 binder 线程执行，可能在 `register()` 返回之前触发，不要直接操作 UI。
- 单次回调必须在 500ms 内返回；连续 3 次超时会被服务端移除订阅，之后需要重新 `register()`。
- `publish()`、`clear()`、`isAvailable()`、`serverApiVersion()`、`latest()` 标了 `@WorkerThread`。
- `latest()` 会让服务端重新编码一份全量帧，不要轮询，也不要在回调里调用。

### 进度推算

`position` 是 `capturedAtMs` 时刻的快照，`positionAt()` 用单调时钟外推；快照时刻未知或已暂停时直接返回快照值。

## API

| 类型 | 说明 |
|---|---|
| `SuperLyric` | 入口：`isAvailable()`、`serverApiVersion()`、`publisher()`、`receiver()` |
| `Publisher` | `publish(Lyric)`、`clear()` |
| `Receiver` | `register()`、`unregister()`、`unregisterAll()`、`isRegistered()`、`latest()`、`stats()` |
| `SessionSnapshot` | `Active`、`Ended`、`Idle`、`Unavailable` |
| `LyricListener` | `onLyric(LyricView)`、`onStop(Stop)` |
| `LyricView` | 歌词文档、当前行、进度快照、倍速、播放状态、发布方、`positionAt()` |
| `Lyric`、`Line`、`Word` | 只读歌词模型 |
| `Stop`、`StopReason`、`PlaybackState` | 停止事件与播放状态 |
| `PublishResult`、`RegisterResult`、`UnregisterResult`、`Stats` | 调用结果与统计 |

宿主只需要上表类型。`wire.*`、`model.State`、`legacy.*` 与服务端 AIDL 属于服务端 SPI，标有 `@RestrictTo`。

## 混淆

编解码是手写的，不依赖注解或反射，宿主无需添加 keep 规则。AAR 自带的规则只固定三件事：枚举常量名（参与帧编码）、3.x Parcelable 类名（写入 parcel）与公开入口名。

## 兼容性

5.0 与 4.0 线上格式互通，帧头仍为 `FORMAT 1`；唯一差异是 `State` 追加了快照时刻字段，旧端按未知字段跳过。

| 客户端 | 服务端 | 结果 |
|---|---|---|
| 5.0 | 5.0 | 完整功能 |
| 5.0 | 4.0 | 完整功能，`capturedAtMs` 为 0，`positionAt()` 退回快照值 |
| 4.0 | 5.0 | 4.0 端忽略新增字段 |
| 5.0 | 3.x | 发布转换为 3.x 格式，接收转换回 4.0 模型，`RegisterResult` 为 `UNCONFIRMED` |

`serverApiVersion()` 返回 0 表示 3.x 服务端、服务不可用或调用方未授权。

3.x 数据模型位于 `SuperLyricApiLegacy`，只由兼容层与服务端使用，属于冻结代码：不新增能力，也不删除旧成员。

## 扩展字段

1. 在对应 codec 中选一个未使用的字段号，补上 `write` 与 `read`；字段号只增、不改、不复用。
2. 更新 `WireFixtureTest` 的 `FULL_FRAME_HEX`；`STOP_FRAME_HEX` 不应变化，可作对照。
3. 新增枚举值需要同步更新 `EnumNamesTest`，常量名属于协议。
4. 单帧上限 512KB，超限时 `encode()` 抛 `FrameTooLargeException`，`publish()` 返回 `PAYLOAD_TOO_LARGE`。

## 构建与测试

```bash
./gradlew :api:test
./gradlew :api:assembleRelease :app:assembleRelease
```

CI 覆盖单测、lint、混淆构建与 ABI 快照。

## 相关项目

- [SuperLyric](https://github.com/HChenX/SuperLyric)
