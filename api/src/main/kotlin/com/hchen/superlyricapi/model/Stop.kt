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
 * 停止事件。
 *
 * @property id 曲目标识，未知时为 null
 * @property reason 停止原因，未知时为 null
 * @property publisher 发布方包名，未知时为 null
 */
class Stop @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP) @JvmOverloads constructor(
    val id: String?,
    val reason: StopReason?,
    val publisher: String? = null,
) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is Stop && id == other.id && reason == other.reason && publisher == other.publisher)

    override fun hashCode(): Int {
        var result = id?.hashCode() ?: 0
        result = 31 * result + (reason?.hashCode() ?: 0)
        result = 31 * result + (publisher?.hashCode() ?: 0)
        return result
    }

    override fun toString(): String = "Stop{$id, $reason, $publisher}"
}
