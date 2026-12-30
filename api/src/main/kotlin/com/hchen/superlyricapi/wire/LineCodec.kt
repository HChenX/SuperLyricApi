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
import com.hchen.superlyricapi.model.Word

internal object LineCodec : WireStruct<Line> {
    private const val FIELD_COUNT = 7
    private const val TEXT = 1
    private const val START = 2
    private const val END = 3
    private const val WORDS = 4
    private const val TRANSLATION = 5
    private const val PHONETIC = 6
    private const val IS_DUET = 7

    override fun write(writer: WireWriter, value: Line) {
        writer.writeInt(FIELD_COUNT)
        writer.writeStringField(TEXT, value.text)
        writer.writeLongField(START, value.start)
        writer.writeLongField(END, value.end)
        writer.writeStructListField(WORDS, value.words, WordCodec)
        writer.writeStringField(TRANSLATION, value.translation)
        writer.writeStringField(PHONETIC, value.phonetic)
        writer.writeBoolField(IS_DUET, value.isDuet)
    }

    override fun read(reader: WireReader): Line {
        var text = ""
        var start = 0L
        var end = 0L
        var words: List<Word>? = null
        var translation: String? = null
        var phonetic: String? = null
        var isDuet = false

        reader.readStructFields { field, tag ->
            when (field) {
                TEXT -> text = stringValue(tag)
                START -> start = longValue(tag)
                END -> end = longValue(tag)
                WORDS -> words = structListOrNull(tag, WordCodec)
                TRANSLATION -> translation = stringOrNull(tag)
                PHONETIC -> phonetic = stringOrNull(tag)
                IS_DUET -> isDuet = boolValue(tag)
            }
        }
        return Line(text, start, end, words, translation, phonetic, isDuet)
    }
}
