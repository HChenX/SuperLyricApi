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
 * SuperLyricApi 使用示例。
 *
 * @author 焕晨HChen
 */
public class SuperLyricDemo {
    /**
     * 接收端示例，阻塞调用放在后台线程。
     */
    public static void receiverDemo() {
        var worker = Executors.newSingleThreadExecutor();
        worker.execute(() -> {
            SuperLyric.receiver().register(new LyricListener() {
                @Override
                public void onLyric(LyricView view) {
                    Lyric doc = view.getLyric();
                    Line line = view.getLine();
                    if (line != null) {
                        List<Word> words = line.getWords();
                    }

                    // 快照之后用单调时钟外推进度
                    long now = view.positionAt();
                    Receiver.Stats stats = SuperLyric.receiver().stats();
                }

                @Override
                public void onStop(Stop stop) {
                    // 原因：STOPPED / ERROR / PROCESS_DIED / CLEARED，暂停不触发
                }
            });

            // 冷启动时主动获取：Active、Ended、Idle、Unavailable
            SessionSnapshot snapshot = SuperLyric.receiver().latest();
            if (snapshot instanceof SessionSnapshot.Active active) {
                LyricView current = active.getView();
            }

            SuperLyric.receiver().unregisterAll();
        });
        worker.shutdown();
    }

    /**
     * 发布端示例，阻塞调用放在后台线程。
     */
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
            lines.add(new Line("下一句歌词", 900, 2000, null, "Next Line", null));

            Lyric doc = new Lyric("song_1001", "歌曲标题", "艺术家名称", "专辑名称", 180_000L, lines);

            Publisher.PublishResult result = SuperLyric.publisher().publish(doc);
            if (result != Publisher.PublishResult.OK) {
                // SERVICE_UNAVAILABLE、PAYLOAD_TOO_LARGE、REJECTED_*、UNCONFIRMED
            }

            // 切歌时再次调用 publish；仅在需要立即清除时调用 clear()
            Publisher.PublishResult cleared = SuperLyric.publisher().clear();
        });
        worker.shutdown();
    }
}
