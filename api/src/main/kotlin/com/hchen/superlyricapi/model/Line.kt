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

import java.util.Objects

/**
 * 一行歌词，时序由发布端保证。
 */
class Line private constructor() {
    /** 行文本。 */
    var text: String = ""
        private set

    /** 行开始时间，毫秒。 */
    var start: Long = 0L
        private set

    /** 行结束时间，毫秒。 */
    var end: Long = 0L
        private set

    /** 逐字数据，没有逐字时为 null。 */
    var words: List<Word>? = null
        private set

    /** 翻译文本。 */
    var translation: String? = null
        private set

    /** 注音或副歌词文本，例如罗马音。 */
    var phonetic: String? = null
        private set

    constructor(text: String, start: Long, end: Long) : this(text, start, end, null, null, null)

    /**
     * @param text 行文本
     * @param start 开始时间，毫秒，不能为负
     * @param end 结束时间，毫秒，不能早于 [start]
     * @param words 逐字数据，按开始时间升序
     * @param translation 翻译文本
     * @param phonetic 注音文本
     * @throws IllegalArgumentException 时间倒错或逐字乱序
     */
    constructor(
        text: String,
        start: Long,
        end: Long,
        words: List<Word>?,
        translation: String?,
        phonetic: String?,
    ) : this() {
        require(start >= 0L) { "line start must not be negative, was $start" }
        require(end >= start) { "line end must not precede start, was $start-$end" }
        require(words == null || words.zipWithNext().all { (first, second) -> first.start <= second.start }) {
            "words must be ordered by start"
        }
        this.text = text
        this.start = start
        this.end = end
        this.words = words?.takeIf { it.isNotEmpty() }?.toList()
        this.translation = translation
        this.phonetic = phonetic
    }

    override fun equals(other: Any?): Boolean {
        if (other !is Line) return false
        return start == other.start && end == other.end &&
                text == other.text && words == other.words &&
                translation == other.translation && phonetic == other.phonetic
    }

    override fun hashCode(): Int = Objects.hash(text, start, end, words, translation, phonetic)

    override fun toString(): String = "Line{$text @$start-$end}"
}
