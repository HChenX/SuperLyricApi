<div align="center">
<h1>SuperLyricApi</h1>

![stars](https://img.shields.io/github/stars/HChenX/SuperLyricApi?style=flat)
![Github repo size](https://img.shields.io/github/repo-size/HChenX/SuperLyricApi)
[![GitHub release (latest by date)](https://img.shields.io/github/v/release/HChenX/SuperLyricApi)](https://github.com/HChenX/SuperLyricApi/releases)
![last commit](https://img.shields.io/github/last-commit/HChenX/SuperLyricApi?style=flat)

<p><b><a href="README-en.md">English</a> | <a href="README.md">简体中文</a></b></p>
<p>A Binder based lyrics transport API</p>
</div>

---

## Overview

SuperLyricApi moves lyrics from a music app to a client over Binder: publishers call `publish()`, receivers call `register()`.

## Dependency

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

The AAR ships its own `consumer-rules.pro`, which pins enum constant names, 3.x class names and entry names only; hosts need no extra rules.

Two artifacts are published: `SuperLyricApi` is the only entry point hosts depend on, and `SuperLyricApiLegacy` keeps the 3.x model and its AIDL. The latter arrives as a runtime dependency, is invisible to hosts at compile time and must not be referenced or excluded by hand.

## Publisher

Kotlin:

```kotlin
val lines = listOf(
    Line(
        "Hello world", 0, 900,
        listOf(Word("Hello", 0, 400), Word("world", 400, 900)),
        "你好世界",
        "Ni Hao Shi Jie",
    ),
    Line("Next line", 900, 2000),
)
val doc = Lyric("song_1001", "Title", "Artist", "Album", 180_000L, lines)

when (SuperLyric.publisher().publish(doc)) {
    Publisher.PublishResult.OK -> Unit
    Publisher.PublishResult.SERVICE_UNAVAILABLE -> Unit
    Publisher.PublishResult.PAYLOAD_TOO_LARGE -> Unit
    else -> Unit
}
```

Java:

```java
List<Line> lines = new ArrayList<>();
lines.add(new Line("Hello world", 0, 900,
        Arrays.asList(new Word("Hello", 0, 400), new Word("world", 400, 900)),
        "你好世界", "Ni Hao Shi Jie"));
lines.add(new Line("Next line", 900, 2000, null, "下一句", null));

Lyric doc = new Lyric("song_1001", "Title", "Artist", "Album", 180_000L, lines);

Publisher.PublishResult result = SuperLyric.publisher().publish(doc);
Publisher.PublishResult cleared = SuperLyric.publisher().clear();
```

| Field | Required | Notes |
|---|---|---|
| `id` | yes, not blank | track identity used for caching |
| `title` | yes, not blank | shown to the user and checked by the service |
| `artist`, `album` | yes, may be empty | empty means unknown |
| `duration` | yes, 0 means unknown | the service may fill it in |
| `lines`, each `start`/`end` | yes | lines ordered by `start`, `end` not before `start` |
| `words` | optional | ordered by `start` |
| `translation`, `phonetic` | optional | missing means none |

The constructor validates identity, duration, line order and word order and throws `IllegalArgumentException`; `publish()` validates `title`. Publish again on track change; `clear()` returns a `PublishResult` where `OK` means the request reached the service and the 3.x channel reports `UNCONFIRMED`.

## Receiver

Kotlin:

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

Java:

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

- Several receivers may be registered; registering the same listener twice does not duplicate delivery.
- If a session is playing, `register()` receives a FULL frame immediately; if the last session ended, it receives a STOP frame.
- `latest()` returns `Active`, `Ended`, `Idle` or `Unavailable` instead of overloading null.
- `stats()` reports delivered views, dropped frames and the last drop reason.
- The 3.x channel has no return value, so `register()` reports `RegisterResult.UNCONFIRMED` and `publish()` reports `PublishResult.UNCONFIRMED` there.

### Threads and callback budget

- Callbacks run on a binder thread and may fire before `register()` returns; do not touch the UI directly.
- A callback must return within 500ms; three consecutive timeouts make the service drop the subscription, so call `register()` again.
- `publish()`, `clear()`, `register()`, `unregister()`, `isAvailable()`, `status()`, `serverApiVersion()`, `isRegistered()` and `latest()` are annotated `@WorkerThread`.
- `latest()` makes the service re-encode a full frame; do not poll it and do not call it from a callback.

### Status

- `isAvailable()` only means the lyrics service is registered on this device, not that the caller is authorized.
- `status()` returns `UNAVAILABLE`, `DENIED`, `LEGACY`, `V4` or `V5`, which tells a missing service, a denied caller and a service generation apart in one call.
- `isRegistered()` asks the service whether the subscription still exists; register again when it returns false. A 4.0 service cannot answer and the local state is returned instead.
- `stats().lastDeliveryAtMs` spots a registered but silent subscription.

### Position

`position` is a snapshot taken at `capturedAtMs`; `positionAt()` extrapolates it with a monotonic clock and falls back to the snapshot when the timestamp is unknown or playback is frozen.

## API

| Type | Purpose |
|---|---|
| `SuperLyric` | entry: `isAvailable()`, `status()`, `serverApiVersion()`, `publisher()`, `receiver()` |
| `Publisher` | `publish(Lyric)`, `clear()` |
| `Receiver` | `register()`, `unregister()`, `unregisterAll()`, `isRegistered()`, `latest()`, `stats()` |
| `SessionSnapshot` | `Active`, `Ended`, `Idle`, `Unavailable` |
| `LyricListener` | `onLyric(LyricView)`, `onStop(Stop)` |
| `LyricView` | document, current line, position snapshot, speed, playback state, publisher, `positionAt()` |
| `Lyric`, `Line`, `Word` | read only lyric model |
| `Stop`, `StopReason`, `PlaybackState` | stop events and playback state |
| `ServiceStatus` | result of `status()` |
| `PublishResult`, `RegisterResult`, `UnregisterResult`, `Stats` | call results and counters, `Stats` carries the last delivery time |

Hosts only need the types above. `wire.*`, `model.State` and the AIDL interfaces are service side SPI marked `@RestrictTo`; the 3.x data classes live in the root package `com.hchen.superlyricapi` inside `SuperLyricApiLegacy`.

## Shrinking

The codec is hand written and does not use annotations or reflection, so hosts need no keep rules. The shipped rules pin three things only: enum constant names (part of the wire format), 3.x Parcelable class names (written into parcels) and public entry names, the latter via `-keepnames` so R8 may still shrink and optimize.

## Compatibility

5.0 and 4.0 share the same wire format, still `FORMAT 1`; the only difference is the snapshot time field added to `State`, which older peers skip as an unknown field.

| Client | Service | Result |
|---|---|---|
| 5.0 | 5.0 | full feature set |
| 5.0 | 4.0 | full feature set, `capturedAtMs` is 0 and `positionAt()` falls back |
| 4.0 | 5.0 | the 4.0 client skips the new field |
| 5.0 | 3.x | publishing is projected to 3.x, receiving is lifted back |

Limits of the 3.x channel:

- `publish()`, `clear()` and `register()` cannot be confirmed and return `UNCONFIRMED`.
- Publishing is a static snapshot; a 3.x subscriber does not advance with playback and extrapolates progress on its own.
- The 3.x model does not expose playback state, so `state` is null and `speed` is 1; `positionAt()` keeps advancing while paused.
- Authorization cannot be detected, so `status()` always reports `LEGACY`.

`serverApiVersion()` returns 0 for a 3.x service, an unavailable service or a denied caller; `status()` tells them apart.

### Versions

- `superlyricapi_version_code` travels with the AAR into the host manifest and decides the access level on the service side; bumping it with the major version is a protocol change.
- `serverApiVersion()` returns the service's own number (40 for 4.0, 50 for 5.0) and is not comparable with the client version code.
- `status()` maps that number to `V4` or `V5`, where `V5` means not older than the current API.

The 3.x model lives in `SuperLyricApiLegacy` and is used only by the compatibility layer and the service. It is frozen: no new features and no removed members.

## Extending fields

1. Pick an unused field number in the matching codec and add `write` and `read`; numbers only grow and are never reused.
2. Update `FULL_FRAME_HEX` in `WireFixtureTest`; `STOP_FRAME_HEX` must not change and serves as a control.
3. New enum values also need `EnumNamesTest`, because constant names are part of the protocol.
4. A frame is capped at 512KB; beyond that `encode()` throws `FrameTooLargeException` and `publish()` returns `PAYLOAD_TOO_LARGE`.

## Build and test

```bash
./gradlew :api:check :legacy:check
./gradlew :api:assembleRelease :legacy:assembleRelease :app:assembleRelease
```

`check` covers unit tests, lint, the ABI and freeze snapshots, and the artifact guards for AAR contents and POM dependencies.

## Related

- [SuperLyric](https://github.com/HChenX/SuperLyric)
