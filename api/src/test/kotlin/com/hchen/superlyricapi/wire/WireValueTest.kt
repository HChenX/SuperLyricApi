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

import com.hchen.superlyricapi.model.Word
import org.junit.Assert.assertEquals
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

    @Test
    fun fieldOverrunningItsLengthIsRejected() {
        val writer = WireWriter()
        writer.writeInt(1)
        writer.writeInt(1)
        writer.writeByte(WireTag.STR)
        writer.writeInt(2)
        writer.writeString("abc")
        val reader = WireReader(writer.toByteArray())

        assertThrows(WireFormatException::class.java) {
            reader.readStructFields { _, tag -> stringValue(tag) }
        }
    }

    @Test
    fun fieldPaddingIsSkipped() {
        val writer = WireWriter()
        writer.writeInt(2)
        writer.writeInt(1)
        writer.writeByte(WireTag.STR)
        writer.writeInt(8)
        writer.writeString("abc")
        writer.writeRaw(byteArrayOf(0))
        writer.writeIntField(2, 7)
        val reader = WireReader(writer.toByteArray())

        var text = ""
        var number = 0
        reader.readStructFields { id, tag ->
            when (id) {
                1 -> text = stringValue(tag)
                2 -> number = intValue(tag)
            }
        }

        assertEquals("abc", text)
        assertEquals(7, number)
    }

    @Test
    fun listElementOverrunningItsLengthIsRejected() {
        val writer = WireWriter()
        writer.writeInt(1)
        writer.writeInt(1)
        writer.writeByte(WireTag.LIST)
        writer.writeInt(9)
        writer.writeInt(1)
        writer.writeByte(WireTag.STRUCT)
        writer.writeInt(1)
        WordCodec.write(writer, Word("a", 0, 1))
        val reader = WireReader(writer.toByteArray())

        assertThrows(WireFormatException::class.java) {
            reader.readStructFields { _, tag -> structListOrNull(tag, WordCodec) }
        }
    }

    @Test
    fun invalidBoolValueIsRejected() {
        val reader = WireReader(byteArrayOf(2))

        assertThrows(WireFormatException::class.java) { reader.boolValue(WireTag.BOOL) }
    }

    @Test
    fun lineWithoutDuetFieldDefaultsToFalse() {
        val writer = WireWriter()
        writer.writeInt(3)
        writer.writeStringField(1, "v4 line")
        writer.writeLongField(2, 100L)
        writer.writeLongField(3, 900L)

        val line = LineCodec.read(WireReader(writer.toByteArray()))

        assertEquals("v4 line", line.text)
        assertEquals(false, line.isDuet)
    }
}
