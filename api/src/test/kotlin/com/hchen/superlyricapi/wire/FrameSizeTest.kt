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
package com.hchen.superlyricapi.wire

import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.Word
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 校验真实长曲目的帧体积与上限行为。
 */
class FrameSizeTest {

    @Test
    fun aRealisticSongFitsTheLimit() {
        val lines = (0 until 120).map { index ->
            val start = index * 4_000L
            Line(
                "这是第 ${index + 1} 行歌词，带逐字与翻译",
                start,
                start + 4_000,
                (0 until 10).map { word -> Word("字$word", start + word * 300, start + word * 300 + 300) },
                "translation $index",
                "romaji $index",
            )
        }
        val lyric = Lyric("long", "长曲目", "artist", "album", 480_000L, lines)

        val size = Frame.full(lyric, null).encode().size

        assertTrue("a 120 line song must fit, was $size bytes", size <= Frame.MAX_SIZE)
    }

    @Test
    fun theLimitIsEnforcedWhileWriting() {
        val lines = (0 until 8_000).map { Line("x".repeat(80), it.toLong(), it.toLong() + 1) }
        val lyric = Lyric("big", "标题", "", "", 0L, lines)

        assertThrows(FrameTooLargeException::class.java) { Frame.full(lyric, null).encode() }
    }

    @Test
    fun writerGrowsGeometricallyWithoutQuadraticCopy() {
        val writer = WireWriter(64, Frame.MAX_SIZE)
        val startedAt = System.nanoTime()
        repeat(200_000) { writer.writeByte(it and 0xFF) }
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000

        val bytes = writer.toByteArray()
        assertTrue("200KB single-byte writes should finish fast, took $elapsedMs ms", elapsedMs < 500)
        assertTrue(bytes.size == 200_000)
    }
}
