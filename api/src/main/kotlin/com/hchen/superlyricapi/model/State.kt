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
package com.hchen.superlyricapi.model

import androidx.annotation.RestrictTo
import java.util.Objects

/**
 * 播放状态快照，由系统生成。
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class State private constructor() {
    /** 曲目标识，未知时为 null。 */
    var id: String? = null
        private set

    /** 当前行下标，-1 表示未知。 */
    var index: Int = -1
        private set

    /** 快照时刻的播放进度，毫秒。 */
    var position: Long = 0L
        private set

    /** 播放倍速，小于等于 0 表示冻结或未知。 */
    var speed: Float = 1f
        private set

    /** 播放状态，null 表示未知。 */
    var state: PlaybackState? = null
        private set

    /** 快照时刻，取自 SystemClock.elapsedRealtime()，0 表示未知。 */
    var capturedAtMs: Long = 0L
        private set

    /**
     * @param id 曲目标识，未知时为 null
     * @param index 当前行下标，-1 表示未知
     * @param position 播放进度，毫秒
     * @param speed 播放倍速
     * @param state 播放状态
     * @param capturedAtMs 快照时刻，取自 SystemClock.elapsedRealtime()，0 表示未知
     */
    constructor(
        id: String?,
        index: Int,
        position: Long,
        speed: Float,
        state: PlaybackState?,
        capturedAtMs: Long,
    ) : this() {
        this.id = id
        this.index = index
        this.position = position
        this.speed = speed
        this.state = state
        this.capturedAtMs = capturedAtMs
    }

    override fun equals(other: Any?): Boolean {
        if (other !is State) return false
        return index == other.index && position == other.position &&
                speed.compareTo(other.speed) == 0 && id == other.id &&
                state == other.state && capturedAtMs == other.capturedAtMs
    }

    override fun hashCode(): Int = Objects.hash(id, index, position, speed, state, capturedAtMs)
}
