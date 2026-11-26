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
 * 一个逐字单元。
 */
class Word private constructor() {
    /** 逐字文本。 */
    var text: String = ""
        private set

    /** 开始时间，毫秒。 */
    var start: Long = 0L
        private set

    /** 结束时间，毫秒。 */
    var end: Long = 0L
        private set

    /**
     * @param text 逐字文本
     * @param start 开始时间，毫秒，不能为负
     * @param end 结束时间，毫秒，不能早于 [start]
     * @throws IllegalArgumentException 时间取值非法
     */
    constructor(text: String, start: Long, end: Long) : this() {
        require(start >= 0L) { "word start must not be negative, was $start" }
        require(end >= start) { "word end must not precede start, was $start-$end" }
        this.text = text
        this.start = start
        this.end = end
    }

    override fun equals(other: Any?): Boolean =
        other is Word && start == other.start && end == other.end && text == other.text

    override fun hashCode(): Int = Objects.hash(text, start, end)

    override fun toString(): String = "Word{$text @$start-$end}"
}
