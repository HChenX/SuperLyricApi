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

import androidx.annotation.WorkerThread
import com.hchen.superlyricapi.internal.BinderHub
import com.hchen.superlyricapi.internal.PublisherImpl
import com.hchen.superlyricapi.internal.ReceiverImpl

/**
 * API 入口，提供发布端与接收端句柄。
 */
object SuperLyric {
    /**
     * 本机是否注册了歌词服务。
     *
     * 只判断服务是否在线，授权与版本见 [status]。
     *
     * @return 服务在线时为 true
     */
    @JvmStatic
    @WorkerThread
    fun isAvailable(): Boolean = BinderHub.transport() != null

    /**
     * 查询服务端状态。
     *
     * 4.0 服务端会阻塞在 binder 上，3.x 直接返回 [ServiceStatus.LEGACY]。
     *
     * @return 服务端状态
     */
    @JvmStatic
    @WorkerThread
    fun status(): ServiceStatus = BinderHub.transport()?.status() ?: ServiceStatus.UNAVAILABLE

    /**
     * 查询服务端实现的 API 版本，会阻塞在 binder 上。
     *
     * 3.x 服务端、未授权与服务不可用都返回 0，区分职责交给 [status]。
     *
     * @return 版本号，未知时为 0
     */
    @JvmStatic
    @WorkerThread
    fun serverApiVersion(): Int = BinderHub.transport()?.apiVersion() ?: 0

    @JvmStatic
    fun publisher(): Publisher = PublisherImpl

    @JvmStatic
    fun receiver(): Receiver = ReceiverImpl

    /** 服务端状态。 */
    enum class ServiceStatus {
        /** 本机没有歌词服务 */
        UNAVAILABLE,

        /** 服务在线但调用方未获授权 */
        DENIED,

        /** 3.x 服务端，无法判定授权 */
        LEGACY,

        /** 4.0 服务端 */
        V4,

        /** 不低于当前 API 版本的服务端 */
        V5,
    }
}
