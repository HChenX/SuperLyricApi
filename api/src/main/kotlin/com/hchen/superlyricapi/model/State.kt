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

/**
 * 播放状态快照，由服务端生成。
 *
 * @property id 曲目标识，未知时为 null
 * @property index 当前行下标，-1 表示未知
 * @property position 快照时刻的播放进度（毫秒）
 * @property speed 播放倍速，<= 0 表示冻结或未知
 * @property state 播放状态，null 表示未知
 * @property capturedAtMs 快照时刻（SystemClock.elapsedRealtime()），0 表示未知
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class State(
    val id: String?,
    val index: Int,
    val position: Long,
    val speed: Float,
    val state: PlaybackState?,
    val capturedAtMs: Long,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is State) return false
        return index == other.index &&
                position == other.position &&
                speed.compareTo(other.speed) == 0 &&
                capturedAtMs == other.capturedAtMs &&
                id == other.id &&
                state == other.state
    }

    override fun hashCode(): Int {
        var result = id?.hashCode() ?: 0
        result = 31 * result + index
        result = 31 * result + position.hashCode()
        result = 31 * result + speed.hashCode()
        result = 31 * result + (state?.hashCode() ?: 0)
        result = 31 * result + capturedAtMs.hashCode()
        return result
    }

    override fun toString(): String =
        "State{$id #$index pos=$position speed=$speed state=$state @$capturedAtMs}"
}
