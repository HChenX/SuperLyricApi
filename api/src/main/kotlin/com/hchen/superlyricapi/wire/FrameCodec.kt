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

import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.State
import com.hchen.superlyricapi.model.Stop

/**
 * [Frame] 的线上编解码。
 */
internal object FrameCodec : WireStruct<Frame> {
    private const val FIELD_COUNT = 5
    private const val KIND = 1
    private const val DOC = 2
    private const val STATE = 3
    private const val STOP = 4
    private const val PUBLISHER = 5

    override fun write(writer: WireWriter, value: Frame) {
        writer.writeInt(FIELD_COUNT)
        writer.writeEnumField(KIND, value.kind)
        writer.writeStructField(DOC, value.doc, LyricCodec)
        writer.writeStructField(STATE, value.state, StateCodec)
        writer.writeStructField(STOP, value.stop, StopCodec)
        writer.writeStringField(PUBLISHER, value.publisher)
    }

    override fun read(reader: WireReader): Frame {
        var kind: Frame.Kind? = null
        var hasKind = false
        var doc: Lyric? = null
        var state: State? = null
        var stop: Stop? = null
        var publisher: String? = null

        reader.readStructFields { field, tag ->
            when (field) {
                KIND -> {
                    kind = enumValue(tag, Frame.Kind.entries)
                    hasKind = true
                }
                DOC -> doc = structOrNull(tag, LyricCodec)
                STATE -> state = structOrNull(tag, StateCodec)
                STOP -> stop = structOrNull(tag, StopCodec)
                PUBLISHER -> publisher = stringOrNull(tag)
            }
        }
        // 缺 KIND 是格式错误，kind 为 null 只表示枚举名未知
        if (!hasKind) throw WireFormatException("Frame without kind")
        return Frame.of(kind, doc, state, stop, publisher)
    }
}
