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

/** 结构体字段数上限。 */
private const val MAX_FIELDS = 4096

/** 列表元素数上限。 */
private const val MAX_ELEMENTS = 1 shl 20

/** 可编解码的线上结构体。 */
internal interface WireStruct<T> {
    fun write(writer: WireWriter, value: T)

    fun read(reader: WireReader): T
}

/** 读取结构体的全部字段，未知字段按长度跳过。 */
internal inline fun WireReader.readStructFields(readField: WireReader.(id: Int, tag: Int) -> Unit) {
    val count = readInt()
    if (count !in 0..MAX_FIELDS) throw WireFormatException("Bad field count: $count")

    repeat(count) {
        val id = readInt()
        val tag = readByte()
        val fieldSize = if (WireTag.isVariable(tag)) readInt() else WireTag.fixedSize(tag)
        if (fieldSize < 0 || fieldSize > remaining) {
            throw WireFormatException("Illegal field length $fieldSize for field $id")
        }

        val end = position + fieldSize
        readField(id, tag)
        if (position > end) throw WireFormatException("Field $id overruns its length")
        position = end
    }
}

/** 写入一个字段，变长类型自动回填长度。 */
internal inline fun WireWriter.writeField(id: Int, tag: Int, write: WireWriter.() -> Unit) {
    writeInt(id)
    writeByte(tag)
    if (!WireTag.isVariable(tag)) {
        write()
        return
    }

    val lengthAt = position
    writeInt(0)
    val start = position
    write()
    patchInt(lengthAt, position - start)
}

internal fun WireWriter.writeBoolField(id: Int, value: Boolean) {
    writeField(id, WireTag.BOOL) { writeBool(value) }
}

internal fun WireWriter.writeStringField(id: Int, value: String?) {
    if (value == null) writeField(id, WireTag.NULL) {} else writeField(id, WireTag.STR) { writeString(value) }
}

internal fun WireWriter.writeIntField(id: Int, value: Int) {
    writeField(id, WireTag.I32) { writeInt(value) }
}

internal fun WireWriter.writeLongField(id: Int, value: Long) {
    writeField(id, WireTag.I64) { writeLong(value) }
}

internal fun WireWriter.writeFloatField(id: Int, value: Float) {
    writeField(id, WireTag.F32) { writeFloat(value) }
}

internal fun WireWriter.writeEnumField(id: Int, value: Enum<*>?) {
    if (value == null) writeField(id, WireTag.NULL) {} else writeField(id, WireTag.ENUM) { writeString(value.name) }
}

internal fun <T> WireWriter.writeStructField(id: Int, value: T?, codec: WireStruct<T>) {
    if (value == null) writeField(id, WireTag.NULL) {} else writeField(id, WireTag.STRUCT) { codec.write(this, value) }
}

internal fun <T> WireWriter.writeStructListField(id: Int, values: List<T>?, codec: WireStruct<T>) {
    if (values == null) {
        writeField(id, WireTag.NULL) {}
        return
    }

    writeField(id, WireTag.LIST) {
        writeInt(values.size)
        for (value in values) {
            writeByte(WireTag.STRUCT)
            val lengthAt = position
            writeInt(0)
            val start = position
            codec.write(this, value)
            patchInt(lengthAt, position - start)
        }
    }
}

/** 校验字段类型与声明一致。 */
internal fun WireReader.requireTag(tag: Int, expected: Int) {
    if (tag != expected) throw WireFormatException("Field type $tag does not match $expected at $position")
}

internal fun WireReader.boolValue(tag: Int): Boolean {
    requireTag(tag, WireTag.BOOL)
    return readBool()
}

internal fun WireReader.stringValue(tag: Int): String {
    requireTag(tag, WireTag.STR)
    return readString()
}

internal fun WireReader.intValue(tag: Int): Int {
    requireTag(tag, WireTag.I32)
    return readInt()
}

internal fun WireReader.longValue(tag: Int): Long {
    requireTag(tag, WireTag.I64)
    return readLong()
}

internal fun WireReader.floatValue(tag: Int): Float {
    requireTag(tag, WireTag.F32)
    return readFloat()
}

internal fun WireReader.stringOrNull(tag: Int): String? = if (tag == WireTag.NULL) null else stringValue(tag)

internal fun <T : Enum<T>> WireReader.enumValue(tag: Int, entries: List<T>): T? {
    if (tag == WireTag.NULL) return null

    requireTag(tag, WireTag.ENUM)
    val name = readString()
    return entries.firstOrNull { it.name == name }
}

internal fun <T> WireReader.structOrNull(tag: Int, codec: WireStruct<T>): T? {
    if (tag == WireTag.NULL) return null

    requireTag(tag, WireTag.STRUCT)
    return codec.read(this)
}

internal fun <T> WireReader.structListOrNull(tag: Int, codec: WireStruct<T>): List<T>? {
    if (tag == WireTag.NULL) return null

    requireTag(tag, WireTag.LIST)
    val count = readInt()
    if (count !in 0..MAX_ELEMENTS) throw WireFormatException("Bad list size: $count")

    val values = ArrayList<T>(minOf(count, 64))
    repeat(count) {
        val elementTag = readByte()
        requireTag(elementTag, WireTag.STRUCT)
        val length = readInt()
        if (length < 0 || length > remaining) throw WireFormatException("Illegal element length: $length")

        val end = position + length
        values += codec.read(this)
        if (position > end) throw WireFormatException("List element overruns its length")
        position = end
    }
    return values
}
