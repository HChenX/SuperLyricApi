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
import android.os.SystemClock
import android.util.Log
import com.hchen.superlyricapi.LyricListener
import com.hchen.superlyricapi.LyricView
import com.hchen.superlyricapi.Receiver
import com.hchen.superlyricapi.Receiver.DropReason
import com.hchen.superlyricapi.Receiver.RegisterResult
import com.hchen.superlyricapi.Receiver.Stats
import com.hchen.superlyricapi.Receiver.UnregisterResult
import com.hchen.superlyricapi.SessionSnapshot
import com.hchen.superlyricapi.SuperLyric
import com.hchen.superlyricapi.model.Stop
import com.hchen.superlyricapi.model.StopReason
import com.hchen.superlyricapi.wire.Frame
import com.hchen.superlyricapi.wire.WireFormatException
import java.util.concurrent.CopyOnWriteArrayList

/**
 * [Receiver] 的实现。
 *
 * 生命周期操作按对象监视器串行，帧投递只取 [stateLock]，两者互不阻塞。
 */
internal object ReceiverImpl : Receiver, FrameSink {
    private const val TAG = "SuperLyric"

    private val listeners = CopyOnWriteArrayList<LyricListener>()

    /** 保护绑定状态与计数。 */
    private val stateLock = Any()

    private var bound: Transport? = null
    private var cache: LyricCache? = null
    private var delivered = 0L
    private var dropped = 0L
    private var lastDrop: DropReason? = null
    private var lastDeliveryAtMs = 0L

    @Synchronized
    override fun register(listener: LyricListener): RegisterResult {
        val transport = BinderHub.transport() ?: return RegisterResult.SERVICE_UNAVAILABLE
        val added = listeners.addIfAbsent(listener)

        val stale = synchronized(stateLock) {
            if (bound === transport) {
                null
            } else {
                val previous = bound
                bound = transport
                cache = LyricCache(transport, ::deliverView)
                delivered = 0L
                dropped = 0L
                lastDrop = null
                lastDeliveryAtMs = 0L
                previous
            }
        }
        stale?.let(::disconnect)

        val result = try {
            RegisterResult.fromCode(transport.register(this))
        } catch (e: RemoteException) {
            Log.w(TAG, "register() failed: ${e.message}")
            BinderHub.reset()
            RegisterResult.SERVICE_UNAVAILABLE
        }

        if (result != RegisterResult.OK && result != RegisterResult.UNCONFIRMED) {
            if (added) listeners.remove(listener)
            if (listeners.isEmpty()) detachAndDisconnect()
        }
        return result
    }

    @Synchronized
    override fun unregister(listener: LyricListener): UnregisterResult {
        if (!listeners.remove(listener)) return UnregisterResult.NOT_REGISTERED
        if (listeners.isNotEmpty()) return UnregisterResult.REMOVED

        val transport = detach() ?: return UnregisterResult.REMOVED
        disconnect(transport)
        return UnregisterResult.DISCONNECTED
    }

    @Synchronized
    override fun unregisterAll(): Boolean {
        listeners.clear()
        val transport = detach() ?: return false
        disconnect(transport)
        return true
    }

    override fun isRegistered(listener: LyricListener): Boolean {
        if (!listeners.contains(listener)) return false

        val transport = synchronized(stateLock) { bound } ?: return false
        return try {
            transport.isRegistered()
        } catch (e: RemoteException) {
            Log.w(TAG, "isRegistered() failed: ${e.message}")
            BinderHub.reset()
            false
        }
    }

    override fun latest(): SessionSnapshot {
        val transport = BinderHub.transport() ?: return SessionSnapshot.Unavailable
        if (transport.status() == SuperLyric.ServiceStatus.DENIED) return SessionSnapshot.Unavailable

        val frame = try {
            transport.latest()
        } catch (e: RemoteException) {
            Log.w(TAG, "latest() failed: ${e.message}")
            BinderHub.reset()
            return SessionSnapshot.Unavailable
        } catch (e: WireFormatException) {
            Log.w(TAG, "Dropping malformed latest frame: ${e.message}")
            recordDrop(DropReason.MALFORMED)
            return SessionSnapshot.Idle
        } ?: return SessionSnapshot.Idle

        val view = cacheFor(transport).resolve(frame)
        return when {
            view != null -> SessionSnapshot.Active(view)
            frame.kind == Frame.Kind.STOP -> SessionSnapshot.Ended(frame.stop ?: Stop(null, StopReason.STOPPED))
            else -> SessionSnapshot.Idle
        }
    }

    override fun stats(): Stats = synchronized(stateLock) { Stats(delivered, dropped, lastDrop, lastDeliveryAtMs) }

    override fun onFrame(frame: Frame) {
        val active = synchronized(stateLock) { cache }
        if (active == null) {
            recordDrop(DropReason.NO_SESSION)
            return
        }

        if (frame.kind == Frame.Kind.STOP) {
            val stop = frame.stop ?: Stop(null, StopReason.STOPPED, frame.publisher)
            active.clear()
            deliverStop(stop)
            return
        }

        val view = active.resolve(frame)
        if (view == null) recordDrop(DropReason.NO_SESSION) else deliverView(view)
    }

    override fun onDrop(reason: DropReason) = recordDrop(reason)

    private fun cacheFor(transport: Transport): LyricCache = synchronized(stateLock) {
        cache ?: LyricCache(transport, ::deliverView).also { cache = it }
    }

    private fun detach(): Transport? = synchronized(stateLock) {
        val current = bound
        bound = null
        cache = null
        current
    }

    private fun detachAndDisconnect() {
        val transport = detach() ?: return
        disconnect(transport)
    }

    private fun disconnect(transport: Transport) {
        try {
            transport.unregister()
        } catch (_: RemoteException) {
        }
    }

    private fun recordDrop(reason: DropReason) {
        synchronized(stateLock) {
            dropped++
            lastDrop = reason
        }
    }

    private fun deliverView(view: LyricView) {
        synchronized(stateLock) {
            delivered++
            lastDeliveryAtMs = SystemClock.elapsedRealtime()
        }
        for (listener in listeners) {
            try {
                listener.onLyric(view)
            } catch (t: Throwable) {
                Log.e(TAG, "LyricListener threw", t)
            }
        }
    }

    private fun deliverStop(stop: Stop) {
        synchronized(stateLock) {
            lastDeliveryAtMs = SystemClock.elapsedRealtime()
        }
        for (listener in listeners) {
            try {
                listener.onStop(stop)
            } catch (t: Throwable) {
                Log.e(TAG, "LyricListener threw", t)
            }
        }
    }
}
