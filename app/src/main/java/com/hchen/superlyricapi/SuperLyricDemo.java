/*
 * This file is part of SuperLyricApi.
 *
 * SuperLyricApi is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 2.1 of the License, or
 * (at your option) any later version.
 *
 * Copyright (C) 2025–2026 HChenX
 */
package com.hchen.superlyricapi;

import com.hchen.superlyricapi.model.Line;
import com.hchen.superlyricapi.model.Lyric;
import com.hchen.superlyricapi.model.Stop;
import com.hchen.superlyricapi.model.Word;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * Java 用法示例。
 */
public class SuperLyricDemo {

    public static void receiverDemo() {
        var worker = Executors.newSingleThreadExecutor();
        worker.execute(() -> {
            SuperLyric.receiver().register(new LyricListener() {
                @Override
                public void onLyric(LyricView view) {
                    Line line = view.getLine();
                    if (line != null) {
                        boolean duet = line.isDuet();
                        List<Word> words = line.getWords();
                    }

                    long now = view.positionAt();
                    Receiver.Stats stats = SuperLyric.receiver().stats();
                }

                @Override
                public void onStop(Stop stop) {
                    StopReasonPlaceholder.consume(stop);
                }
            });

            SessionSnapshot snapshot = SuperLyric.receiver().latest();
            if (snapshot instanceof SessionSnapshot.Active active) {
                LyricView current = active.getView();
            }

            SuperLyric.receiver().unregisterAll();
        });
        worker.shutdown();
    }

    public static void publisherDemo() {
        var worker = Executors.newSingleThreadExecutor();
        worker.execute(() -> {
            SuperLyric.ServiceStatus status = SuperLyric.status();
            if (status == SuperLyric.ServiceStatus.DENIED
                || status == SuperLyric.ServiceStatus.UNAVAILABLE) {
                return;
            }

            List<Line> lines = new ArrayList<>();
            lines.add(new Line("你好世界", 0, 900,
                Arrays.asList(new Word("你好", 0, 400), new Word("世界", 400, 900)),
                "Hello World",
                "Ni Hao Shi Jie"));
            lines.add(new Line("对唱副声部", 900, 2000, null, "Duet line", null, true));

            Lyric doc = new Lyric("song_1001", "歌曲标题", "艺术家名称", "专辑名称", 180_000L, lines);

            Publisher.PublishResult result = SuperLyric.publisher().publish(doc);
            if (result != Publisher.PublishResult.OK) {
                // SERVICE_UNAVAILABLE、PAYLOAD_TOO_LARGE、REJECTED_*、UNCONFIRMED
            }

            Publisher.PublishResult cleared = SuperLyric.publisher().clear();
        });
        worker.shutdown();
    }

    private static final class StopReasonPlaceholder {
        static void consume(Stop stop) {
            stop.getReason();
            stop.getPublisher();
        }
    }
}
