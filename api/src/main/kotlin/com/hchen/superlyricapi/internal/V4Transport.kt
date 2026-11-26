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
 * 4.0 服务端的传输实现。
 */
internal class V4Transport(private val service: ISuperLyricService) : Transport {
    private var listener: ILyricFrameListener.Stub? = null
    private var warnedUnknownKind = false

    @Volatile
    private var version = -1

    @Synchronized
    override fun publish(lyric: Lyric): Int {
        val frame = try {
            Frame.full(lyric, null).encode()
        } catch (e: FrameTooLargeException) {
            Log.e(TAG, "Frame too large: ${e.message}")
            return Publisher.PublishResult.PAYLOAD_TOO_LARGE.code
        }
        return service.publish(frame)
    }

    override fun clear(): Int {
        service.clear()
        return Publisher.PublishResult.OK.code
    }

    @Synchronized
    override fun register(sink: FrameSink): Int {
        val stub = listener ?: FrameListener(sink).also { listener = it }
        return service.registerListener(stub)
    }

    @Synchronized
    override fun unregister() {
        val stub = listener ?: return
        service.unregisterListener(stub)
        listener = null
    }

    @Synchronized
    override fun isRegistered(): Boolean {
        val stub = listener ?: return false
        return if (apiVersion() >= BuildConfig.API_VERSION) service.isListenerRegistered(stub) else true
    }

    override fun latest(): Frame? = service.latest()?.let(Frame::decode)

    override fun status(): SuperLyric.ServiceStatus {
        val version = apiVersion()
        return when {
            version <= 0 -> SuperLyric.ServiceStatus.DENIED
            version >= BuildConfig.API_VERSION -> SuperLyric.ServiceStatus.V5
            else -> SuperLyric.ServiceStatus.V4
        }
    }

    override fun apiVersion(): Int {
        val cached = version
        if (cached >= 0) return cached

        return try {
            service.apiVersion.also { version = it }
        } catch (_: RemoteException) {
            0
        }
    }

    /**
     * 记录未知帧类型，只记录一次。
     */
    private fun warnUnknownKind(frame: ByteArray) {
        if (warnedUnknownKind) return

        warnedUnknownKind = true
        val head = hexHead(frame)
        Log.w(TAG, "Unknown frame kind, size=${frame.size}, head=$head, serverApiVersion=${apiVersion()}")
    }

    private fun hexHead(frame: ByteArray, limit: Int = 48): String {
        val builder = StringBuilder(limit * 2)
        for (i in 0 until minOf(limit, frame.size)) {
            val value = frame[i].toInt() and 0xFF
            builder.append(value.toString(16).padStart(2, '0'))
        }
        return builder.toString()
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

        /**
         * 由 IBinder 创建实例。
         *
         * @param binder 服务端 binder，可为 null
         * @return 传输实现；binder 为空时为 null
         */
        fun probe(binder: IBinder?): Transport? {
            val service = binder?.let(ISuperLyricService.Stub::asInterface) ?: return null
            return V4Transport(service)
        }
    }
}
