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
 * 逐字单元。
 *
 * @property text 逐字文本
 * @property start 开始时间（毫秒，不能为负）
 * @property end 结束时间（毫秒，不能早于 [start]）
 * @throws IllegalArgumentException 时间取值非法
 */
class Word(
    val text: String,
    val start: Long,
    val end: Long,
) {
    init {
        require(start >= 0L) { "word start must not be negative: $start" }
        require(end >= start) { "word end ($end) must not precede start ($start)" }
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is Word && start == other.start && end == other.end && text == other.text)

    override fun hashCode(): Int {
        var result = text.hashCode()
        result = 31 * result + start.hashCode()
        result = 31 * result + end.hashCode()
        return result
    }

    override fun toString(): String = "Word{$text @$start-$end}"
}
