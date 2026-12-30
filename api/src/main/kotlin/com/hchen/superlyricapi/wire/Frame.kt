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

import androidx.annotation.RestrictTo
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.State
import com.hchen.superlyricapi.model.Stop

/**
 * 线上单帧数据（帧头为 MAGIC + FORMAT，后接结构体，单帧上限 [MAX_SIZE]）。
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class Frame private constructor(
    val kind: Kind?,
    val doc: Lyric?,
    val state: State?,
    val stop: Stop?,
    /** 发布方包名，由服务端填写；STOP 帧与 [Stop.publisher] 保持一致。 */
    val publisher: String?,
) {
    enum class Kind {
        /** 全量歌词文档，可附带当前状态 */
        FULL,

        /** 播放状态变化 */
        STATE,

        /** 停止事件 */
        STOP,
    }

    /**
     * 编码为线上字节。
     *
     * @throws FrameTooLargeException 编码结果超过 [MAX_SIZE]
     */
    fun encode(): ByteArray {
        val writer = WireWriter(1024, MAX_SIZE)
        writer.writeInt(MAGIC)
        writer.writeInt(FORMAT)
        FrameCodec.write(writer, this)
        return writer.toByteArray()
    }

    override fun toString(): String =
        "Frame{$kind, publisher=$publisher, doc=${doc?.id}, state=${state?.index}}"

    companion object {
        /**
         * 单帧最大字节数（入站与出站一致）。
         *
         * Binder 单次事务上限约 1MB 且帧会逐订阅者复制，因此上限取 512KB。
         */
        const val MAX_SIZE: Int = 512 * 1024

        private const val MAGIC = 0x534C5904
        private const val FORMAT = 1
        private const val HEADER_SIZE = 8

        @JvmStatic
        @JvmOverloads
        fun full(doc: Lyric, state: State?, publisher: String? = null): Frame =
            Frame(Kind.FULL, doc, state, null, publisher)

        @JvmStatic
        @JvmOverloads
        fun state(state: State, publisher: String? = null): Frame =
            Frame(Kind.STATE, null, state, null, publisher)

        @JvmStatic
        fun stop(stop: Stop): Frame =
            Frame(Kind.STOP, null, null, stop, stop.publisher)

        /**
         * 解析帧字节并校验类型与载荷一致。
         *
         * @throws WireFormatException 帧头不匹配、数据损坏、缺载荷或缺帧类型
         */
        @JvmStatic
        fun decode(data: ByteArray): Frame {
            if (data.size > MAX_SIZE) throw WireFormatException("Frame exceeds MAX_SIZE: ${data.size}")
            if (data.size < HEADER_SIZE) throw WireFormatException("Frame too short: ${data.size}")

            val reader = WireReader(data)
            val magic = reader.readInt()
            if (magic != MAGIC) throw WireFormatException("Bad magic: 0x${magic.toUInt().toString(16)}")

            val format = reader.readInt()
            if (format != FORMAT) throw WireFormatException("Unsupported format $format, expected $FORMAT")

            val frame = try {
                FrameCodec.read(reader)
            } catch (e: WireFormatException) {
                throw e
            } catch (e: RuntimeException) {
                throw WireFormatException("Malformed frame: ${e.message}", e)
            }

            // 已知类型缺载荷是错误；kind 为 null 只表示枚举名未知，交由调用方跳过
            when (frame.kind) {
                Kind.FULL -> if (frame.doc == null) throw WireFormatException("FULL frame without doc")
                Kind.STATE -> if (frame.state == null) throw WireFormatException("STATE frame without state")
                Kind.STOP -> if (frame.stop == null) throw WireFormatException("STOP frame without stop")
                null -> Unit
            }
            return frame
        }

        @JvmSynthetic
        internal fun of(kind: Kind?, doc: Lyric?, state: State?, stop: Stop?, publisher: String?): Frame =
            Frame(kind, doc, state, stop, publisher)
    }
}
