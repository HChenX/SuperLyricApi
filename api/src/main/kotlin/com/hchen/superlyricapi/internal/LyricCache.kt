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
import android.util.Log
import com.hchen.superlyricapi.LyricView
import com.hchen.superlyricapi.Receiver
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.PlaybackState
import com.hchen.superlyricapi.model.State
import com.hchen.superlyricapi.wire.Frame
import com.hchen.superlyricapi.wire.WireFormatException

/**
 * 合并 FULL 与 STATE 帧；缓存未命中时交给 [Background] 异步补拉，[resolve] 自身不发起 Binder 调用。
 */
internal class LyricCache(
    val transport: Transport,
    private val deliver: (LyricView) -> Unit = {},
    private val onDrop: (Receiver.DropReason) -> Unit = {},
) {
    var doc: Lyric? = null
        private set

    private var index = -1
    private var position = 0L
    private var speed = 1f
    private var state: PlaybackState? = null
    private var publisher: String? = null
    private var capturedAtMs = 0L
    private var healing = false
    private var version = 0L

    fun resolve(frame: Frame): LyricView? = synchronized(this) {
        when (frame.kind) {
            null -> return null
            Frame.Kind.STOP -> {
                clearLocked()
                return null
            }

            Frame.Kind.FULL -> {
                publisher = frame.publisher ?: publisher
                acceptFull(frame)
            }

            Frame.Kind.STATE -> {
                val snapshot = frame.state ?: return null
                if (!matches(snapshot)) {
                    scheduleHeal(snapshot)
                    return null
                }
                publisher = frame.publisher ?: publisher
                apply(snapshot)
            }
        }
        version++
        build()
    }

    fun clear() {
        synchronized(this) {
            clearLocked()
        }
    }

    private fun clearLocked() {
        doc = null
        index = -1
        position = 0L
        speed = 1f
        state = null
        publisher = null
        capturedAtMs = 0L
        version++
    }

    private fun acceptFull(frame: Frame) {
        frame.doc?.let {
            doc = it
            index = -1
            position = 0L
        }

        val snapshot = frame.state
        if (snapshot != null) {
            apply(snapshot)
        } else {
            doc?.let { index = it.indexAt(position) }
        }
    }

    private fun matches(snapshot: State): Boolean {
        val current = doc ?: return false
        val id = snapshot.id ?: return true
        return id == current.id
    }

    private fun scheduleHeal(snapshot: State) {
        if (healing) return

        healing = true
        val expected = version
        Background.execute { heal(snapshot, expected) }
    }

    /** 补拉完整文档；期间若有新帧落地则放弃本次结果。 */
    private fun heal(snapshot: State, expected: Long) {
        var dropReason = Receiver.DropReason.NO_SESSION
        val remote = try {
            transport.latest()
        } catch (e: RemoteException) {
            Log.w(TAG, "Self-heal failed: ${e.message}")
            null
        } catch (e: WireFormatException) {
            Log.w(TAG, "Self-heal failed: ${e.message}")
            dropReason = Receiver.DropReason.MALFORMED
            null
        }

        var failed = false
        val view = synchronized(this) {
            healing = false
            if (version != expected) return@synchronized null

            val remoteDoc = remote?.doc
            if (remoteDoc != null && (snapshot.id == null || snapshot.id == remoteDoc.id)) {
                doc = remoteDoc
                publisher = remote.publisher ?: publisher
                apply(remote.state ?: snapshot)
                version++
                build()
            } else {
                failed = true
                null
            }
        }
        if (view != null) deliver(view) else if (failed) onDrop(dropReason)
    }

    private fun apply(snapshot: State) {
        position = snapshot.position.coerceAtLeast(0L)
        speed = snapshot.speed
        state = snapshot.state
        capturedAtMs = snapshot.capturedAtMs

        val current = doc
        var next = snapshot.index
        if (next < 0 && current != null) {
            next = current.indexAt(position)
        }
        if (current != null && next >= current.lineCount) {
            next = current.lineCount - 1
        }
        index = next
    }

    private fun build(): LyricView? {
        val current = doc ?: return null
        return LyricView(current, index, position, speed, state, publisher, capturedAtMs)
    }

    private companion object {
        const val TAG = "SuperLyric"
    }
}
