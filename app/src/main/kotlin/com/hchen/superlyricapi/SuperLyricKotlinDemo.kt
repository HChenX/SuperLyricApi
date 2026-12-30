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
package com.hchen.superlyricapi

import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.Stop
import com.hchen.superlyricapi.model.Word
import java.util.concurrent.Executors

/**
 * Kotlin 用法示例。
 */
object SuperLyricKotlinDemo {

    fun receiverDemo() {
        val worker = Executors.newSingleThreadExecutor()
        worker.execute {
            SuperLyric.receiver().register(object : LyricListener {
                override fun onLyric(view: LyricView) {
                    val line = view.line ?: return
                    line.isDuet
                    line.words?.forEach { it.text }

                    view.positionAt()
                    SuperLyric.receiver().stats()
                }

                override fun onStop(stop: Stop) {
                    stop.reason
                    stop.publisher
                }
            })

            when (val snapshot = SuperLyric.receiver().latest()) {
                is SessionSnapshot.Active -> snapshot.view.line
                is SessionSnapshot.Ended -> snapshot.stop.reason
                SessionSnapshot.Idle, SessionSnapshot.Unavailable -> Unit
            }

            SuperLyric.receiver().unregisterAll()
        }
        worker.shutdown()
    }

    fun publisherDemo() {
        val worker = Executors.newSingleThreadExecutor()
        worker.execute {
            when (SuperLyric.status()) {
                SuperLyric.ServiceStatus.V5,
                SuperLyric.ServiceStatus.V4,
                SuperLyric.ServiceStatus.LEGACY,
                -> Unit
                SuperLyric.ServiceStatus.DENIED,
                SuperLyric.ServiceStatus.UNAVAILABLE,
                -> return@execute
            }

            val lines = listOf(
                Line(
                    text = "你好世界",
                    start = 0,
                    end = 900,
                    words = listOf(Word("你好", 0, 400), Word("世界", 400, 900)),
                    translation = "Hello World",
                    phonetic = "Ni Hao Shi Jie",
                ),
                Line(
                    text = "对唱副声部",
                    start = 900,
                    end = 2000,
                    isDuet = true,
                ),
            )
            val doc = Lyric("song_1001", "歌曲标题", "艺术家名称", "专辑名称", 180_000L, lines)

            when (SuperLyric.publisher().publish(doc)) {
                Publisher.PublishResult.OK,
                Publisher.PublishResult.UNCONFIRMED,
                -> Unit
                else -> Unit
            }

            SuperLyric.publisher().clear()
        }
        worker.shutdown()
    }
}
