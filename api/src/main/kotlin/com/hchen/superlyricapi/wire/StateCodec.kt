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

import com.hchen.superlyricapi.model.PlaybackState
import com.hchen.superlyricapi.model.State

/**
 * [State] 的线上编解码。
 */
internal object StateCodec : WireStruct<State> {
    private const val FIELD_COUNT = 6
    private const val ID = 1
    private const val INDEX = 2
    private const val POSITION = 3
    private const val SPEED = 4
    private const val STATE = 5
    private const val CAPTURED_AT = 6

    override fun write(writer: WireWriter, value: State) {
        writer.writeInt(FIELD_COUNT)
        writer.writeStringField(ID, value.id)
        writer.writeIntField(INDEX, value.index)
        writer.writeLongField(POSITION, value.position)
        writer.writeFloatField(SPEED, value.speed)
        writer.writeEnumField(STATE, value.state)
        writer.writeLongField(CAPTURED_AT, value.capturedAtMs)
    }

    override fun read(reader: WireReader): State {
        var id: String? = null
        var index = -1
        var position = 0L
        var speed = 1f
        var state: PlaybackState? = null
        var capturedAtMs = 0L

        reader.readStructFields { field, tag ->
            when (field) {
                ID -> id = stringOrNull(tag)
                INDEX -> index = intValue(tag)
                POSITION -> position = longValue(tag)
                SPEED -> speed = floatValue(tag)
                STATE -> state = enumValue(tag, PlaybackState.entries)
                CAPTURED_AT -> capturedAtMs = longValue(tag)
            }
        }
        return State(id, index, position, speed, state, capturedAtMs)
    }
}
