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

/**
 * 线上字段的类型标记。
 */
internal object WireTag {
    const val NULL = 0
    const val BOOL = 1
    const val I32 = 2
    const val I64 = 3
    const val F32 = 4
    const val F64 = 5
    const val STR = 6
    const val BYTES = 7
    const val LIST = 8
    const val STRUCT = 9
    const val ENUM = 10

    /** 判断该类型是否携带长度前缀。 */
    fun isVariable(tag: Int): Boolean = when (tag) {
        STR, BYTES, LIST, STRUCT, ENUM -> true
        NULL, BOOL, I32, I64, F32, F64 -> false
        else -> throw WireFormatException("Unknown type tag $tag")
    }

    /** 定长类型占用的字节数。 */
    fun fixedSize(tag: Int): Int = when (tag) {
        NULL -> 0
        BOOL -> 1
        I32, F32 -> 4
        I64, F64 -> 8
        else -> throw WireFormatException("Not a fixed-size tag $tag")
    }
}
