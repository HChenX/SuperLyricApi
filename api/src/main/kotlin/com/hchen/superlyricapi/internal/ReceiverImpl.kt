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
import com.hchen.superlyricapi.wire.Frame
import com.hchen.superlyricapi.wire.WireFormatException
import java.util.concurrent.CopyOnWriteArrayList

/**
 * [Receiver] 实现。所有 Binder 调用与监听器回调均在 [stateLock] 之外执行。
 */
internal object ReceiverImpl : Receiver, FrameSink {
    private const val TAG = "SuperLyric"

    private val listeners = CopyOnWriteArrayList<LyricListener>()
    private val stateLock = Any()

    private var bound: Transport? = null
    private var cache: LyricCache? = null
    private var delivered = 0L
    private var dropped = 0L
    private var lastDrop: DropReason? = null
    private var lastDeliveryAtMs = 0L

    override fun register(listener: LyricListener): RegisterResult {
        val transport = BinderHub.transport() ?: return RegisterResult.SERVICE_UNAVAILABLE

        val added: Boolean
        val stale: Transport?
        synchronized(stateLock) {
            added = listeners.addIfAbsent(listener)
            stale = if (bound === transport) {
                null
            } else {
                val previous = bound
                bound = transport
                cache = LyricCache(transport, ::deliverView, ::recordDrop)
                delivered = 0L
                dropped = 0L
                lastDrop = null
                lastDeliveryAtMs = 0L
                previous
            }
        }
        stale?.let(::disconnect)

        val result = try {
            registerResultOf(transport.register(this))
        } catch (e: RemoteException) {
            Log.w(TAG, "register() failed: ${e.message}")
            BinderHub.reset()
            RegisterResult.SERVICE_UNAVAILABLE
        }

        if (result != RegisterResult.OK && result != RegisterResult.UNCONFIRMED) {
            val toDisconnect = synchronized(stateLock) {
                if (added) listeners.remove(listener)
                if (listeners.isEmpty() && bound === transport) detachLocked() else null
            }
            if (result != RegisterResult.SERVICE_UNAVAILABLE) {
                toDisconnect?.let(::disconnect)
            }
            return result
        }

        // 注册期间若所有监听器已被注销，立即在锁外撤销服务端订阅
        val orphaned = synchronized(stateLock) {
            if (listeners.isEmpty()) {
                if (bound === transport) detachLocked()
                transport
            } else {
                null
            }
        }
        orphaned?.let(::disconnect)
        return result
    }

    override fun unregister(listener: LyricListener): UnregisterResult {
        val toDisconnect = synchronized(stateLock) {
            if (!listeners.remove(listener)) return UnregisterResult.NOT_REGISTERED
            if (listeners.isNotEmpty()) return UnregisterResult.REMOVED
            detachLocked()
        } ?: return UnregisterResult.REMOVED

        disconnect(toDisconnect)
        return UnregisterResult.DISCONNECTED
    }

    override fun unregisterAll(): Boolean {
        val toDisconnect = synchronized(stateLock) {
            listeners.clear()
            detachLocked()
        } ?: return false

        disconnect(toDisconnect)
        return true
    }

    override fun isRegistered(listener: LyricListener): Boolean {
        val transport = synchronized(stateLock) {
            if (!listeners.contains(listener)) return false
            bound
        } ?: return false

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
        val status = transport.status()
        if (status == SuperLyric.ServiceStatus.DENIED || status == SuperLyric.ServiceStatus.UNAVAILABLE) {
            return SessionSnapshot.Unavailable
        }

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

        if (frame.kind == Frame.Kind.STOP) {
            cacheFor(transport).clear()
            return frame.stop?.let(SessionSnapshot::Ended) ?: SessionSnapshot.Idle
        }

        val view = cacheFor(transport).resolve(frame)
        return view?.let(SessionSnapshot::Active) ?: SessionSnapshot.Idle
    }

    override fun stats(): Stats = synchronized(stateLock) { Stats(delivered, dropped, lastDrop, lastDeliveryAtMs) }

    override fun onFrame(frame: Frame) {
        val active = synchronized(stateLock) { cache }
        if (active == null) {
            recordDrop(DropReason.NO_SESSION)
            return
        }

        if (frame.kind == Frame.Kind.STOP) {
            val stop = frame.stop ?: return
            active.clear()
            deliverStop(stop)
            return
        }

        active.resolve(frame)?.let(::deliverView)
    }

    override fun onDrop(reason: DropReason) = recordDrop(reason)

    private fun cacheFor(transport: Transport): LyricCache = synchronized(stateLock) {
        cache?.takeIf { it.transport === transport }
            ?: LyricCache(transport, ::deliverView, ::recordDrop).also { cache = it }
    }

    private fun detachLocked(): Transport? {
        val current = bound
        bound = null
        cache = null
        return current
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

    private fun registerResultOf(code: Int): RegisterResult =
        RegisterResult.entries.firstOrNull { it.code == code } ?: RegisterResult.REJECTED
}
