<div align="center">
<h1>SuperLyricApi</h1>

![stars](https://img.shields.io/github/stars/HChenX/SuperLyricApi?style=flat)
![Github repo size](https://img.shields.io/github/repo-size/HChenX/SuperLyricApi)
[![GitHub release (latest by date)](https://img.shields.io/github/v/release/HChenX/SuperLyricApi)](https://github.com/HChenX/SuperLyricApi/releases)
![last commit](https://img.shields.io/github/last-commit/HChenX/SuperLyricApi?style=flat)

<p><b><a href="README-en.md">English</a> | <a href="README.md">简体中文</a></b></p>
<p>A Binder-based lyrics transport API</p>
</div>

---

## Overview

SuperLyricApi delivers lyrics from music apps to clients over Binder: publishers call `publish()`, receivers call `register()`.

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

- Depend only on `SuperLyricApi`. The 3.x compatibility artifact `SuperLyricApiLegacy` is pulled in at `runtime` scope, invisible at compile time; do not reference or exclude it manually.
- Ships its own `consumer-rules.pro` (pinning wire enum names, 3.x Parcelable class names, and entry names). The codec is hand-written with zero reflection, so hosts need no extra keep rules.

## Publisher

Kotlin:

```kotlin
val lines = listOf(
    Line(
        text = "Hello world",
        start = 0,
        end = 900,
        words = listOf(Word("Hello", 0, 400), Word("world", 400, 900)),
        translation = "你好世界",
        phonetic = "Ni Hao Shi Jie",
    ),
    Line(text = "Duet vocal line", start = 900, end = 2000, isDuet = true),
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
lines.add(new Line("Duet vocal line", 900, 2000, null, "对唱副声部", null, true));

Lyric doc = new Lyric("song_1001", "Title", "Artist", "Album", 180_000L, lines);

Publisher.PublishResult result = SuperLyric.publisher().publish(doc);
Publisher.PublishResult cleared = SuperLyric.publisher().clear();
```

| Field | Required | Notes |
|---|---|---|
| `id` | yes, not blank | track identity used for receiver caching |
| `title` | required on publish, not blank | shown to users and checked by the service (model allows empty for legacy compatibility) |
| `artist`, `album` | yes, may be empty | empty means unknown |
| `duration` | yes, >= 0 | milliseconds; 0 means unknown (service may fill it in) |
| `lines` | yes, non-empty | ordered by `start` with `end >= start`; overlapping intervals are allowed (e.g. simultaneous duet lines) |
| `words` | optional | ordered by `start`; empty list normalizes to null |
| `translation`, `phonetic` | optional | translation and phonetic/romanization |
| `isDuet` | optional, default `false` | whether this line belongs to the secondary duet vocal (e.g. right-aligned Apple Music duet lines) |

Constructors throw `IllegalArgumentException` on invalid values or ordering; `publish()` validates `title`. Call `publish()` again on track change, and call `clear()` only when you need to clear immediately.

## Receiver

Kotlin:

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

Java:

```java
LyricListener listener = new LyricListener() {
    @Override
    public void onLyric(LyricView view) {
        Line line = view.getLine();
        if (line != null && line.isDuet()) { /* right-aligned duet line */ }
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

- Multiple listeners are supported; registering the same listener twice does not duplicate delivery.
- `register()` immediately receives a full frame if a session is playing, or a stop event if the last session ended.
- `latest()` returns `Active`, `Ended`, `Idle`, or `Unavailable`; `stats()` exposes delivery/drop counts and the last delivery timestamp.

### Threading, callbacks, and position extrapolation

- Callbacks run on a Binder thread and may fire before `register()` returns; do not touch UI directly.
- Each callback must return within 500ms; three consecutive timeouts cause the service to drop the subscription (re-call `register()`).
- All IPC methods are annotated `@WorkerThread`. `latest()` re-encodes a full frame on the service; do not poll it or call it from a callback.
- `view.positionAt()` extrapolates playback position using `capturedAtMs` and the monotonic clock, falling back to `position` when the timestamp is unknown, speed is invalid, or state is not `PLAYING`.

### Status

- `isAvailable()`: whether the lyrics service is registered on this device (does not imply authorization).
- `status()`: distinguishes `UNAVAILABLE`, `DENIED`, `LEGACY`, `V4`, and `V5` in one call.
- `serverApiVersion()`: service API version (40 for 4.0, 50 for 5.0); returns 0 for 3.x, denied, or unavailable.
- `isRegistered()`: asks the service whether the subscription is still active (4.0 falls back to local state); pair with `stats().lastDeliveryAtMs` to detect silent drops.

## Public API

| Type | Purpose |
|---|---|
| `SuperLyric` | entry: `isAvailable()`, `status()`, `serverApiVersion()`, `publisher()`, `receiver()` |
| `Publisher` | `publish(Lyric)`, `clear()`, `PublishResult` |
| `Receiver` | `register()`, `unregister()`, `unregisterAll()`, `isRegistered()`, `latest()`, `stats()` |
| `SessionSnapshot` | `Active`, `Ended`, `Idle`, `Unavailable` |
| `LyricListener` | `onLyric(LyricView)`, `onStop(Stop)` |
| `LyricView` | lyric document, current line, position snapshot, speed, playback state, publisher, `positionAt()` |
| `Lyric`, `Line`, `Word` | read-only lyric model |
| `Stop`, `StopReason`, `PlaybackState` | stop events and playback state |

`wire.*`, `model.State`, and the AIDL interfaces are service-side SPI marked `@RestrictTo`.

## Compatibility

5.0 and 4.0 share `FORMAT 1`; fields added in 5.0 (`State.capturedAtMs` and `Line.isDuet`) are skipped as unknown fields by 4.0 peers.

| Client | Service | Behavior |
|---|---|---|
| 5.0 | 5.0 | full feature set |
| 5.0 | 4.0 | full feature set; `capturedAtMs = 0`, `positionAt()` returns snapshot |
| 4.0 | 5.0 | skips 5.0 fields (`capturedAtMs`, `isDuet`) |
| 5.0 | 3.x | automatically projects/lifts via the frozen 3.x model |

Limits of the 3.x channel:
- `publish()`, `clear()`, and `register()` return `UNCONFIRMED`, and authorization cannot be queried (`status()` is always `LEGACY`).
- Playback state and duet flags are not exposed: `state` is null, `speed` is 1 (`positionAt()` still advances while paused), and `isDuet` is not projected.
- Publishing sends a static snapshot; legacy receivers extrapolate progress on their own.

## Extending wire fields (maintainers)

1. Append an unused field ID in the matching `*Codec` (never modify or reuse IDs).
2. Update `FULL_FRAME_HEX` in `WireFixtureTest`; `STOP_FRAME_HEX` must remain unchanged.
3. Update `EnumNamesTest` when adding enum values (names are part of the wire protocol).
4. Frames are capped at 512KB; exceeding it throws `FrameTooLargeException` from `encode()` and returns `PAYLOAD_TOO_LARGE` from `publish()`.

## Build and test

```bash
./gradlew :api:check :legacy:check
./gradlew :api:assembleRelease :legacy:assembleRelease :app:assembleRelease
```

`check` runs unit tests, lint, ABI and AIDL freeze snapshots, wire byte fixtures, and AAR/POM artifact guards.

## Related

- [SuperLyricX](https://github.com/HChenX/SuperLyricX)
- [SuperLyric](https://github.com/HChenX/SuperLyric)
