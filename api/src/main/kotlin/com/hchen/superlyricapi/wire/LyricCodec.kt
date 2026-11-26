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

import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric

/**
 * [Lyric] 的线上编解码。
 */
internal object LyricCodec : WireStruct<Lyric> {
    private const val FIELD_COUNT = 6
    private const val ID = 1
    private const val TITLE = 2
    private const val ARTIST = 3
    private const val ALBUM = 4
    private const val DURATION = 5
    private const val LINES = 6

    override fun write(writer: WireWriter, value: Lyric) {
        writer.writeInt(FIELD_COUNT)
        writer.writeStringField(ID, value.id)
        writer.writeStringField(TITLE, value.title)
        writer.writeStringField(ARTIST, value.artist)
        writer.writeStringField(ALBUM, value.album)
        writer.writeLongField(DURATION, value.duration)
        writer.writeStructListField(LINES, value.lines, LineCodec)
    }

    override fun read(reader: WireReader): Lyric {
        var id = ""
        var title = ""
        var artist = ""
        var album = ""
        var duration = 0L
        var lines: List<Line> = emptyList()

        reader.readStructFields { field, tag ->
            when (field) {
                ID -> id = stringValue(tag)
                TITLE -> title = stringValue(tag)
                ARTIST -> artist = stringValue(tag)
                ALBUM -> album = stringValue(tag)
                DURATION -> duration = longValue(tag)
                LINES -> lines = structListOrNull(tag, LineCodec) ?: emptyList()
            }
        }
        return Lyric(id, title, artist, album, duration, lines)
    }
}
