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

    /**
     * 接收端示例，阻塞调用放在后台线程。
     */
    fun receiverDemo() {
        val worker = Executors.newSingleThreadExecutor()
        worker.execute {
            SuperLyric.receiver().register(object : LyricListener {
                override fun onLyric(view: LyricView) {
                    val line = view.line ?: return
                    line.words?.forEach { word -> word.text }

                    val position = view.positionAt()
                    val stats = SuperLyric.receiver().stats()
                }

                override fun onStop(stop: Stop) {
                    val reason = stop.reason
                    val publisher = stop.publisher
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

    /**
     * 发布端示例，阻塞调用放在后台线程。
     */
    fun publisherDemo() {
        val worker = Executors.newSingleThreadExecutor()
        worker.execute {
            when (SuperLyric.status()) {
                SuperLyric.ServiceStatus.V5, SuperLyric.ServiceStatus.V4 -> Unit
                SuperLyric.ServiceStatus.LEGACY -> Unit
                SuperLyric.ServiceStatus.DENIED, SuperLyric.ServiceStatus.UNAVAILABLE -> return@execute
            }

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
                Publisher.PublishResult.UNCONFIRMED -> Unit
                else -> Unit
            }

            val cleared = SuperLyric.publisher().clear()
        }
        worker.shutdown()
    }
}
