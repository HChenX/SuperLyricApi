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

import android.annotation.SuppressLint
import android.os.IBinder
import android.os.RemoteException
import android.os.ServiceManager
import android.util.Log

/**
 * 服务定位与缓存。Binder 死亡后清空缓存，下次调用重新探测。
 */
@SuppressLint("SoonBlockedPrivateApi", "DiscouragedPrivateApi", "PrivateApi")
internal object BinderHub {
    private const val TAG = "SuperLyric"
    private const val SERVICE_V4 = "super_lyric.v4"
    private const val SERVICE_LEGACY = "super_lyric"

    @Volatile
    private var cached: Transport? = null

    @Volatile
    private var injected: Transport? = null

    fun transport(): Transport? {
        injected?.let { return it }
        cached?.let { return it }

        return synchronized(this) {
            cached ?: probe().also { cached = it }
        }
    }

    fun reset() {
        synchronized(this) {
            cached = null
        }
    }

    fun injectForTest(transport: Transport?) {
        injected = transport
        synchronized(this) {
            cached = null
        }
    }

    private fun probe(): Transport? {
        probeService(SERVICE_V4) { binder ->
            V4Transport.probe(binder)?.takeIf { watch(binder, it) }
        }?.let { return it }

        probeService(SERVICE_LEGACY) { binder ->
            LegacyTransport.probe(binder)?.takeIf { watch(binder, it) }?.also {
                Log.i(TAG, "Using legacy 3.x service")
            }
        }?.let { return it }

        return null
    }

    private inline fun probeService(name: String, create: (IBinder) -> Transport?): Transport? = try {
        ServiceManager.getService(name)?.let(create)
    } catch (t: Throwable) {
        Log.w(TAG, "Probe failed for $name: ${t.message}")
        null
    }

    private fun watch(binder: IBinder, transport: Transport): Boolean = try {
        binder.linkToDeath({
            synchronized(this) {
                if (cached === transport) cached = null
            }
        }, 0)
        true
    } catch (_: RemoteException) {
        false
    }
}
