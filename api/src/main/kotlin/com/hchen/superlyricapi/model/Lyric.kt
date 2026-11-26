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
 * lines 必须按 start 升序；duration 为 0 表示未知，由服务端补齐。
 * title、artist、album 为空串时表示未知，发布时要求 title 非空白。
 */
class Lyric private constructor() {
    /** 曲目标识。 */
    var id: String = ""
        private set

    /** 歌曲标题，空串表示未知。 */
    var title: String = ""
        private set

    /** 艺术家，空串表示未知。 */
    var artist: String = ""
        private set

    /** 专辑，空串表示未知。 */
    var album: String = ""
        private set

    /** 总时长，毫秒，0 表示未知。 */
    var duration: Long = 0L
        private set

    /** 歌词行，按开始时间升序。 */
    var lines: List<Line> = emptyList()
        private set

    /**
     * @param id 曲目标识，不能为空白
     * @param title 歌曲标题，空串表示未知
     * @param artist 艺术家，空串表示未知
     * @param album 专辑，空串表示未知
     * @param duration 总时长，毫秒，不能为负
     * @param lines 歌词行，不能为空且按 start 升序
     * @throws IllegalArgumentException 必填项缺失、取值非法或行序倒错
     */
    constructor(
        id: String,
        title: String,
        artist: String,
        album: String,
        duration: Long,
        lines: List<Line>,
    ) : this() {
        require(id.isNotBlank()) { "lyricId is required and must not be blank" }
        require(duration >= 0L) { "duration must not be negative, was $duration" }
        require(lines.isNotEmpty()) { "lines must not be empty" }
        require(lines.zipWithNext().all { (first, second) -> first.start <= second.start }) {
            "lines must be ordered by start"
        }
        this.id = id
        this.title = title
        this.artist = artist
        this.album = album
        this.duration = duration
        this.lines = lines.toList()
    }

    val lineCount: Int
        get() = lines.size

    /**
     * 计算指定播放进度对应的行下标。
     *
     * @param positionMs 播放进度，毫秒
     * @return 行下标，早于首行起始时间时为 -1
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

    override fun toString(): String = "Lyric{$id / $title ($lineCount lines)}"
}
