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
package com.hchen.superlyricapi

import androidx.annotation.CheckResult
import androidx.annotation.RestrictTo
import androidx.annotation.WorkerThread
import com.hchen.superlyricapi.model.Lyric

/**
 * 歌词发布接口，首次 [publish] 即完成登记。
 */
interface Publisher {
    /**
     * 发布一整首歌词，切歌时再次调用。
     *
     * @throws IllegalArgumentException [Lyric.title] 为空白
     */
    @CheckResult
    @WorkerThread
    fun publish(lyric: Lyric): PublishResult

    /**
     * 清除已发布的歌词。切歌与停止通常由系统处理。
     */
    @CheckResult
    @WorkerThread
    fun clear(): PublishResult

    /** 发布结果，未知码按 [REJECTED] 处理。 */
    enum class PublishResult(
        @get:RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
        val code: Int,
    ) {
        OK(0),

        /** 服务端未安装或不可达 */
        SERVICE_UNAVAILABLE(1),

        /** 帧超过单帧上限 */
        PAYLOAD_TOO_LARGE(2),

        /** 服务端拒绝（未细分原因） */
        REJECTED(3),

        /** 标题或时长与当前播放会话不一致 */
        REJECTED_TRACK_MISMATCH(4),

        /** 帧无法解析或缺少必要字段 */
        REJECTED_MALFORMED(5),

        /** 调用方未获授权 */
        REJECTED_NOT_REGISTERED(6),

        /** 超出发布方配额 */
        REJECTED_QUOTA(7),

        /** 3.x 通道无返回值，无法确认服务端是否接纳 */
        UNCONFIRMED(8),
    }
}
