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
 * 一行歌词，时序由发布端保证。
 *
 * @property text 行文本
 * @property start 开始时间（毫秒，不能为负）
 * @property end 结束时间（毫秒，不能早于 [start]）
 * @param words 逐字数据（按开始时间升序，空列表归一化为 null）
 * @property translation 翻译文本
 * @property phonetic 注音或副歌词文本（如罗马音）
 * @property isDuet 是否为对唱副声部行（如 Apple Music 对唱右对齐行）
 * @throws IllegalArgumentException 时间倒错或逐字乱序
 */
class Line @JvmOverloads constructor(
    val text: String,
    val start: Long,
    val end: Long,
    words: List<Word>? = null,
    val translation: String? = null,
    val phonetic: String? = null,
    val isDuet: Boolean = false,
) {
    /** 逐字数据，无逐字时为 null。 */
    val words: List<Word>? = words?.takeIf { it.isNotEmpty() }?.toList()

    init {
        require(start >= 0L) { "line start must not be negative: $start" }
        require(end >= start) { "line end ($end) must not precede start ($start)" }
        require(this.words == null || this.words.zipWithNext().all { (a, b) -> a.start <= b.start }) {
            "words must be ordered by start"
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Line) return false
        return start == other.start &&
                end == other.end &&
                isDuet == other.isDuet &&
                text == other.text &&
                words == other.words &&
                translation == other.translation &&
                phonetic == other.phonetic
    }

    override fun hashCode(): Int {
        var result = text.hashCode()
        result = 31 * result + start.hashCode()
        result = 31 * result + end.hashCode()
        result = 31 * result + (words?.hashCode() ?: 0)
        result = 31 * result + (translation?.hashCode() ?: 0)
        result = 31 * result + (phonetic?.hashCode() ?: 0)
        result = 31 * result + isDuet.hashCode()
        return result
    }

    override fun toString(): String =
        if (isDuet) "Line{$text @$start-$end duet}" else "Line{$text @$start-$end}"
}
