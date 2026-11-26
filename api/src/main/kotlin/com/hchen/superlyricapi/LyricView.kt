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

import android.os.SystemClock
import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.PlaybackState

/**
 * 某一时刻的歌词状态。
 *
 * [position] 是 [capturedAtMs] 时刻的快照，连续推进用 [positionAt] 推算。
 */
class LyricView private constructor(
    val lyric: Lyric,
    val index: Int,
    val position: Long,
    val speed: Float,
    val state: PlaybackState?,
    val publisher: String?,
    val capturedAtMs: Long,
) {
    /** 当前行，可能为 null。 */
    val line: Line?
        get() = lyric.lines.getOrNull(index)

    /** 已播放的行，不含当前行。 */
    val played: List<Line>
        get() = if (index <= 0) emptyList() else lyric.lines.subList(0, index.coerceAtMost(lyric.lineCount)).toList()

    /** 尚未播放的行，不含当前行。 */
    val upcoming: List<Line>
        get() = when {
            index + 1 <= 0 -> lyric.lines
            index + 1 >= lyric.lineCount -> emptyList()
            else -> lyric.lines.subList(index + 1, lyric.lineCount).toList()
        }

    /**
     * 按单调时钟推算当前进度。
     *
     * @param elapsedRealtimeMs 目标时刻，取自 SystemClock.elapsedRealtime()
     * @return 推算后的进度；快照时刻未知或已冻结时返回 [position]
     */
    @JvmOverloads
    fun positionAt(elapsedRealtimeMs: Long = SystemClock.elapsedRealtime()): Long {
        if (capturedAtMs <= 0L || speed <= 0f) return position

        val elapsed = elapsedRealtimeMs - capturedAtMs
        return if (elapsed <= 0L) position else position + (elapsed.toDouble() * speed).toLong()
    }

    override fun toString(): String =
        "LyricView{${lyric.id} #$index ${line?.text ?: "-"} from=$publisher}"

    internal companion object {
        /** 由接收端构造视图。 */
        @JvmSynthetic
        internal fun create(
            lyric: Lyric,
            index: Int,
            position: Long,
            speed: Float,
            state: PlaybackState?,
            publisher: String?,
            capturedAtMs: Long,
        ): LyricView = LyricView(lyric, index, position, speed, state, publisher, capturedAtMs)
    }
}
