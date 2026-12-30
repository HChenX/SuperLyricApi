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

import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import com.hchen.superlyricapi.BuildConfig
import com.hchen.superlyricapi.Publisher
import com.hchen.superlyricapi.Receiver
import com.hchen.superlyricapi.SuperLyric
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.v4.ILyricFrameListener
import com.hchen.superlyricapi.v4.ISuperLyricService
import com.hchen.superlyricapi.wire.Frame
import com.hchen.superlyricapi.wire.FrameTooLargeException
import com.hchen.superlyricapi.wire.WireFormatException

/**
 * v4/v5 服务端传输实现。所有远端 Binder 调用均在锁外执行。
 */
internal class V4Transport(private val service: ISuperLyricService) : Transport {
    private var listener: ILyricFrameListener.Stub? = null

    @Volatile
    private var warnedUnknownKind = false

    @Volatile
    private var version = 0

    override fun publish(lyric: Lyric): Int {
        val frame = try {
            Frame.full(lyric, null).encode()
        } catch (e: FrameTooLargeException) {
            Log.e(TAG, e.message ?: "Frame exceeds MAX_SIZE")
            return Publisher.PublishResult.PAYLOAD_TOO_LARGE.code
        }
        return service.publish(frame)
    }

    override fun clear(): Int {
        service.clear()
        return Publisher.PublishResult.OK.code
    }

    override fun register(sink: FrameSink): Int {
        val stub = synchronized(this) { listener ?: FrameListener(sink).also { listener = it } }
        return service.registerListener(stub)
    }

    override fun unregister() {
        val stub = synchronized(this) { listener.also { listener = null } } ?: return
        service.unregisterListener(stub)
    }

    override fun isRegistered(): Boolean {
        val stub = synchronized(this) { listener } ?: return false
        return if (queryApiVersion() >= BuildConfig.API_VERSION) service.isListenerRegistered(stub) else true
    }

    override fun latest(): Frame? = service.latest()?.let(Frame::decode)

    override fun status(): SuperLyric.ServiceStatus {
        val resolved = try {
            queryApiVersion()
        } catch (_: RemoteException) {
            BinderHub.reset()
            return SuperLyric.ServiceStatus.UNAVAILABLE
        }
        return when {
            resolved <= 0 -> SuperLyric.ServiceStatus.DENIED
            resolved >= BuildConfig.API_VERSION -> SuperLyric.ServiceStatus.V5
            else -> SuperLyric.ServiceStatus.V4
        }
    }

    override fun apiVersion(): Int = try {
        queryApiVersion()
    } catch (_: RemoteException) {
        BinderHub.reset()
        0
    }

    @Throws(RemoteException::class)
    private fun queryApiVersion(): Int {
        val cached = version
        if (cached > 0) return cached
        return service.apiVersion.also { if (it > 0) version = it }
    }

    private fun warnUnknownKind(frame: ByteArray) {
        if (warnedUnknownKind) return
        warnedUnknownKind = true
        Log.w(TAG, "Unknown frame kind: size=${frame.size}, head=${hexHead(frame)}, serverApi=${apiVersion()}")
    }

    private fun hexHead(frame: ByteArray, limit: Int = 48): String = buildString(minOf(limit, frame.size) * 2) {
        for (i in 0 until minOf(limit, frame.size)) {
            append((frame[i].toInt() and 0xFF).toString(16).padStart(2, '0'))
        }
    }

    private inner class FrameListener(private val sink: FrameSink) : ILyricFrameListener.Stub() {
        override fun onFrame(frame: ByteArray) {
            val decoded = try {
                Frame.decode(frame)
            } catch (e: WireFormatException) {
                Log.w(TAG, "Dropping malformed frame: ${e.message}")
                sink.onDrop(Receiver.DropReason.MALFORMED)
                return
            }

            if (decoded.kind == null) {
                warnUnknownKind(frame)
                sink.onDrop(Receiver.DropReason.UNKNOWN_KIND)
                return
            }
            sink.onFrame(decoded)
        }
    }

    companion object {
        private const val TAG = "SuperLyric"

        fun probe(binder: IBinder?): Transport? =
            binder?.let(ISuperLyricService.Stub::asInterface)?.let(::V4Transport)
    }
}
