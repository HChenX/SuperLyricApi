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
import androidx.annotation.RestrictTo
import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.PlaybackState
import java.util.Collections

/**
 * 某一时刻的歌词状态。
 *
 * [position] 是 [capturedAtMs] 时刻的快照，连续推进用 [positionAt] 外推。
 */
class LyricView @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP) internal constructor(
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
        get() = if (index <= 0) {
            emptyList()
        } else {
            Collections.unmodifiableList(lyric.lines.subList(0, index.coerceAtMost(lyric.lineCount)))
        }

    /** 尚未播放的行，不含当前行。 */
    val upcoming: List<Line>
        get() = when {
            index + 1 <= 0 -> Collections.unmodifiableList(lyric.lines)
            index + 1 >= lyric.lineCount -> emptyList()
            else -> Collections.unmodifiableList(lyric.lines.subList(index + 1, lyric.lineCount))
        }

    /**
     * 按单调时钟外推当前进度。
     *
     * 快照时刻未知、倍速无效或处于非播放态时直接返回 [position]。
     *
     * @param elapsedRealtimeMs 目标时刻（SystemClock.elapsedRealtime()）
     */
    @JvmOverloads
    fun positionAt(elapsedRealtimeMs: Long = SystemClock.elapsedRealtime()): Long {
        if (capturedAtMs <= 0L || !speed.isFinite() || speed <= 0f) return position
        if (state != null && state != PlaybackState.PLAYING) return position

        val elapsed = elapsedRealtimeMs - capturedAtMs
        return if (elapsed <= 0L) position else position + (elapsed.toDouble() * speed).toLong()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LyricView) return false
        return index == other.index &&
                position == other.position &&
                speed.compareTo(other.speed) == 0 &&
                capturedAtMs == other.capturedAtMs &&
                state == other.state &&
                publisher == other.publisher &&
                lyric == other.lyric
    }

    override fun hashCode(): Int {
        var result = lyric.hashCode()
        result = 31 * result + index
        result = 31 * result + position.hashCode()
        result = 31 * result + speed.hashCode()
        result = 31 * result + (state?.hashCode() ?: 0)
        result = 31 * result + (publisher?.hashCode() ?: 0)
        result = 31 * result + capturedAtMs.hashCode()
        return result
    }

    override fun toString(): String =
        "LyricView{${lyric.id} #$index ${line?.text ?: "-"} from=$publisher}"
}
