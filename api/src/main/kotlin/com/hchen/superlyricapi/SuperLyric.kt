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
     * 服务是否可用且调用方已获授权。
     *
     * 首次调用会探测 binder 并查询一次服务端版本，之后读缓存。
     *
     * @return 可用时为 true
     */
    @JvmStatic
    @WorkerThread
    fun isAvailable(): Boolean = BinderHub.transport()?.available() == true

    /**
     * 查询服务端实现的 API 版本，会阻塞在 binder 上。
     *
     * @return v4 服务端返回的版本号；3.x 服务端、未授权或服务不可用时为 0
     */
    @JvmStatic
    @WorkerThread
    fun serverApiVersion(): Int = BinderHub.transport()?.apiVersion() ?: 0

    @JvmStatic
    fun publisher(): Publisher = PublisherImpl

    @JvmStatic
    fun receiver(): Receiver = ReceiverImpl
}
