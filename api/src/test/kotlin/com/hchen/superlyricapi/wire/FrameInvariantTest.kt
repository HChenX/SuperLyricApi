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

import com.hchen.superlyricapi.model.Stop
import com.hchen.superlyricapi.model.StopReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * 校验 decode 对 kind 与载荷的约束，以及未知字段的跳过。
 */
class FrameInvariantTest {

    private fun frame(count: Int, fields: WireWriter.() -> Unit): ByteArray {
        val writer = WireWriter()
        writer.writeInt(0x534C5904)
        writer.writeInt(1)
        writer.writeInt(count)
        writer.fields()
        return writer.toByteArray()
    }

    @Test
    fun fullFrameWithoutDocumentIsRejected() {
        val bytes = frame(1) { writeEnumField(1, Frame.Kind.FULL) }

        assertThrows(WireFormatException::class.java) { Frame.decode(bytes) }
    }

    @Test
    fun stateFrameWithoutStateIsRejected() {
        val bytes = frame(1) { writeEnumField(1, Frame.Kind.STATE) }

        assertThrows(WireFormatException::class.java) { Frame.decode(bytes) }
    }

    @Test
    fun stopFrameWithoutStopIsRejected() {
        val bytes = frame(1) { writeEnumField(1, Frame.Kind.STOP) }

        assertThrows(WireFormatException::class.java) { Frame.decode(bytes) }
    }

    @Test
    fun typeMismatchIsRejected() {
        val bytes = frame(2) {
            writeEnumField(1, Frame.Kind.FULL)
            writeStringField(2, "not a struct")
        }

        assertThrows(WireFormatException::class.java) { Frame.decode(bytes) }
    }

    @Test
    fun unknownFieldIsSkipped() {
        val bytes = frame(3) {
            writeEnumField(1, Frame.Kind.STOP)
            writeStructField(4, Stop("t", StopReason.CLEARED), StopCodec)
            writeIntField(99, 7)
        }

        val decoded = Frame.decode(bytes)

        assertEquals(Frame.Kind.STOP, decoded.kind)
        assertEquals(StopReason.CLEARED, decoded.stop?.reason)
    }

    @Test
    fun oversizedFrameIsRejectedOnDecode() {
        val bytes = ByteArray(Frame.MAX_SIZE + 1)

        assertThrows(WireFormatException::class.java) { Frame.decode(bytes) }
    }

    @Test
    fun frameWithoutKindIsRejected() {
        val bytes = frame(0) { }

        assertThrows(WireFormatException::class.java) { Frame.decode(bytes) }
    }

}
