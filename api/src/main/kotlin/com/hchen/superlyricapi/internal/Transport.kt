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
package com.hchen.superlyricapi.internal

import android.os.RemoteException
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.wire.Frame

/**
 * 传输层接口，屏蔽 4.0 与 3.x 两代服务端。
 */
internal interface Transport {
    @Throws(RemoteException::class)
    fun publish(lyric: Lyric): Int

    @Throws(RemoteException::class)
    fun clear()

    /**
     * 注册帧接收器，重复调用只会刷新服务端登记。
     *
     * @return Receiver.RegisterResult 的整数值
     */
    @Throws(RemoteException::class)
    fun register(sink: FrameSink): Int

    @Throws(RemoteException::class)
    fun unregister()

    @Throws(RemoteException::class)
    fun latest(): Frame?

    /** 服务端可用且调用方已获授权。 */
    fun available(): Boolean

    /** 服务端 API 版本；3.x 返回 0。 */
    fun apiVersion(): Int
}
