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
package com.hchen.superlyricapi.model

/**
 * 一首歌的歌词文档。
 *
 * [lines] 必须非空且按 [Line.start] 升序（允许时间区间重叠，如对唱同步行）。
 * [title]、[artist]、[album] 允许空串表示未知，但发布时要求 [title] 非空白。
 *
 * @property id 曲目标识（不能为空白）
 * @property title 歌曲标题（空串表示未知）
 * @property artist 艺术家（空串表示未知）
 * @property album 专辑（空串表示未知）
 * @property duration 总时长（毫秒，0 表示未知，不能为负）
 * @param lines 歌词行（不能为空且按 start 升序）
 * @throws IllegalArgumentException 必填项缺失、取值非法或行序倒错
 */
class Lyric(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    lines: List<Line>,
) {
    /** 歌词行，按开始时间升序。 */
    val lines: List<Line> = lines.toList()

    val lineCount: Int
        get() = lines.size

    init {
        require(id.isNotBlank()) { "id must not be blank" }
        require(duration >= 0L) { "duration must not be negative: $duration" }
        require(this.lines.isNotEmpty()) { "lines must not be empty" }
        require(this.lines.zipWithNext().all { (a, b) -> a.start <= b.start }) {
            "lines must be ordered by start"
        }
    }

    /**
     * 计算指定播放进度对应的最后一个已开始行下标。
     *
     * @param positionMs 播放进度（毫秒）
     * @return 行下标；早于首行起始时间时为 -1
     */
    fun indexAt(positionMs: Long): Int {
        var low = 0
        var high = lines.size - 1
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].start <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Lyric) return false
        return duration == other.duration &&
                id == other.id &&
                title == other.title &&
                artist == other.artist &&
                album == other.album &&
                lines == other.lines
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + artist.hashCode()
        result = 31 * result + album.hashCode()
        result = 31 * result + duration.hashCode()
        result = 31 * result + lines.hashCode()
        return result
    }

    override fun toString(): String = "Lyric{$id / $title ($lineCount lines)}"
}
