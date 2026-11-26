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

import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * 校验取值层面的类型与长度约束。
 */
class WireValueTest {

    @Test
    fun negativeStringLengthIsRejected() {
        val reader = WireReader(byteArrayOf(-1, -1, -1, -1))

        assertThrows(WireFormatException::class.java) { reader.stringValue(WireTag.STR) }
    }

    @Test
    fun typeMismatchIsRejected() {
        val writer = WireWriter()
        writer.writeString("x")
        val reader = WireReader(writer.toByteArray())

        assertThrows(WireFormatException::class.java) { reader.stringValue(WireTag.I64) }
    }

    @Test
    fun truncatedPayloadIsRejected() {
        val reader = WireReader(byteArrayOf(0, 0))

        assertThrows(WireFormatException::class.java) { reader.readInt() }
    }

    @Test
    fun unknownTagIsRejected() {
        val writer = WireWriter()
        writer.writeInt(1)
        writer.writeInt(1)
        writer.writeByte(11)
        val reader = WireReader(writer.toByteArray())

        assertThrows(WireFormatException::class.java) {
            reader.readStructFields { _, _ -> }
        }
    }
}
