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

/**
 * [Stop] 的线上编解码。
 */
internal object StopCodec : WireStruct<Stop> {
    private const val FIELD_COUNT = 3
    private const val ID = 1
    private const val REASON = 2
    private const val PUBLISHER = 3

    override fun write(writer: WireWriter, value: Stop) {
        writer.writeInt(FIELD_COUNT)
        writer.writeStringField(ID, value.id)
        writer.writeEnumField(REASON, value.reason)
        writer.writeStringField(PUBLISHER, value.publisher)
    }

    override fun read(reader: WireReader): Stop {
        var id: String? = null
        var reason: StopReason? = null
        var publisher: String? = null

        reader.readStructFields { field, tag ->
            when (field) {
                ID -> id = stringOrNull(tag)
                REASON -> reason = enumValue(tag, StopReason.entries)
                PUBLISHER -> publisher = stringOrNull(tag)
            }
        }
        return Stop(id, reason, publisher)
    }
}
