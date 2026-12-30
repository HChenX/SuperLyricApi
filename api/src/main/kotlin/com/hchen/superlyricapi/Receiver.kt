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

/**
 * 歌词接收接口，同一进程可注册多个监听器。
 */
interface Receiver {
    /**
     * 注册监听器，重复调用只刷新服务端登记。
     *
     * 注册时若有在播会话，服务端立即推送一次全量帧；会话已结束则推送停止事件。
     */
    @CheckResult
    @WorkerThread
    fun register(listener: LyricListener): RegisterResult

    /** 移除指定监听器，移空后断开连接。 */
    @CheckResult
    @WorkerThread
    fun unregister(listener: LyricListener): UnregisterResult

    /** 移除全部监听器并断开连接，返回本地是否原本处于已连接状态。 */
    @CheckResult
    @WorkerThread
    fun unregisterAll(): Boolean

    /**
     * 查询服务端是否仍持有订阅，false 表示已移除或被服务端回收（需重新 [register]）。
     *
     * 4.0 服务端不支持该查询，返回本地状态。
     */
    @WorkerThread
    fun isRegistered(listener: LyricListener): Boolean

    /** 主动拉取最近一次会话状态。不要轮询，也不要在回调里调用。 */
    @WorkerThread
    fun latest(): SessionSnapshot

    /** 当前进程自上次绑定以来的投递统计。 */
    fun stats(): Stats

    /** 注册结果，未知码按 [REJECTED] 处理。 */
    enum class RegisterResult(
        @get:RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
        val code: Int,
    ) {
        OK(0),

        /** 服务端未安装或不可达 */
        SERVICE_UNAVAILABLE(1),

        /** 服务端拒绝（未细分原因） */
        REJECTED(2),

        /** 超出监听器配额 */
        REJECTED_QUOTA(3),

        /** 3.x 通道无返回值，无法确认服务端是否接纳 */
        UNCONFIRMED(4),
    }

    /** 注销结果。 */
    enum class UnregisterResult {
        /** 该监听器未注册 */
        NOT_REGISTERED,

        /** 已移除，仍有其它监听器在接收 */
        REMOVED,

        /** 已移除且连接已断开 */
        DISCONNECTED,
    }

    /** 帧被丢弃的原因。 */
    enum class DropReason {
        /** 帧无法解析或违反模型约束 */
        MALFORMED,

        /** 帧类型本端不认识 */
        UNKNOWN_KIND,

        /** 缓存中没有对应歌词文档 */
        NO_SESSION,
    }

    /**
     * 投递统计，切换绑定时清零。
     *
     * @property delivered 已投递的视图数量
     * @property dropped 已丢弃的帧数量
     * @property lastDrop 最近一次丢弃原因
     * @property lastDeliveryAtMs 最近一次投递时刻（SystemClock.elapsedRealtime()），0 表示尚未投递
     */
    class Stats @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP) internal constructor(
        val delivered: Long,
        val dropped: Long,
        val lastDrop: DropReason?,
        val lastDeliveryAtMs: Long,
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Stats) return false
            return delivered == other.delivered &&
                    dropped == other.dropped &&
                    lastDrop == other.lastDrop &&
                    lastDeliveryAtMs == other.lastDeliveryAtMs
        }

        override fun hashCode(): Int {
            var result = delivered.hashCode()
            result = 31 * result + dropped.hashCode()
            result = 31 * result + (lastDrop?.hashCode() ?: 0)
            result = 31 * result + lastDeliveryAtMs.hashCode()
            return result
        }

        override fun toString(): String =
            "Stats{delivered=$delivered, dropped=$dropped, lastDrop=$lastDrop, lastDeliveryAtMs=$lastDeliveryAtMs}"
    }
}
