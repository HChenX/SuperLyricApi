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
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.PlaybackState
import com.hchen.superlyricapi.model.State
import com.hchen.superlyricapi.wire.Frame
import com.hchen.superlyricapi.wire.WireFormatException

/**
 * 合并 FULL 与 STATE 帧；缓存未命中时交给 [Background] 补拉，[resolve] 自身不发起 binder 调用。
 */
internal class LyricCache(
    private val transport: Transport,
    private val deliver: (LyricView) -> Unit,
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

    fun resolve(frame: Frame?): LyricView? {
        val source = frame ?: return null
        synchronized(this) {
            when (source.kind) {
                null -> return null
                Frame.Kind.STOP -> {
                    clear()
                    return null
                }

                Frame.Kind.FULL -> {
                    publisher = source.publisher ?: publisher
                    acceptFull(source)
                }

                Frame.Kind.STATE -> {
                    val snapshot = source.state ?: return null
                    if (!matches(snapshot)) {
                        scheduleHeal(snapshot)
                        return null
                    }
                    publisher = source.publisher ?: publisher
                    apply(snapshot)
                }
            }
            version++
            return build()
        }
    }

    fun clear() {
        synchronized(this) {
            doc = null
            index = -1
            position = 0L
            speed = 1f
            state = null
            publisher = null
            capturedAtMs = 0L
            version++
        }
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
        // 帧未携带 id 时按当前曲目处理
        val id = snapshot.id ?: return true
        return id == current.id
    }

    /**
     * 安排一次补拉，同一时刻只允许一个任务。
     */
    private fun scheduleHeal(snapshot: State) {
        if (healing) return

        healing = true
        val expected = version
        Background.execute { heal(snapshot, expected) }
    }

    /**
     * 补拉完整文档；期间若有新帧落地则丢弃本次结果。
     */
    private fun heal(snapshot: State, expected: Long) {
        val remote = try {
            transport.latest()
        } catch (e: RemoteException) {
            Log.w(TAG, "Self-heal failed: ${e.message}")
            null
        } catch (e: WireFormatException) {
            Log.w(TAG, "Self-heal failed: ${e.message}")
            null
        }

        val view = synchronized(this) {
            healing = false
            if (version != expected) return@synchronized null

            val remoteDoc = remote?.doc
            if (remote != null && remoteDoc != null
                && (snapshot.id == null || snapshot.id == remoteDoc.id)
            ) {
                doc = remoteDoc
                publisher = remote.publisher ?: publisher
                apply(snapshot)
                version++
                build()
            } else {
                null
            }
        }
        view?.let(deliver)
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
        return LyricView.create(current, index, position, speed, state, publisher, capturedAtMs)
    }

    private companion object {
        const val TAG = "SuperLyric"
    }
}
