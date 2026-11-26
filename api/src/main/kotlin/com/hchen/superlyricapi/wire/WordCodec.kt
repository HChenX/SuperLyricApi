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

/**
 * [Word] 的线上编解码。
 */
internal object WordCodec : WireStruct<Word> {
    private const val FIELD_COUNT = 3
    private const val TEXT = 1
    private const val START = 2
    private const val END = 3

    override fun write(writer: WireWriter, value: Word) {
        writer.writeInt(FIELD_COUNT)
        writer.writeStringField(TEXT, value.text)
        writer.writeLongField(START, value.start)
        writer.writeLongField(END, value.end)
    }

    override fun read(reader: WireReader): Word {
        var text = ""
        var start = 0L
        var end = 0L

        reader.readStructFields { id, tag ->
            when (id) {
                TEXT -> text = stringValue(tag)
                START -> start = longValue(tag)
                END -> end = longValue(tag)
            }
        }
        return Word(text, start, end)
    }
}
