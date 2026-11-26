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

import java.util.Objects

/**
 * 停止事件，发布方随事件携带。
 */
class Stop private constructor() {
    /** 曲目标识，未知时为 null。 */
    var id: String? = null
        private set

    /** 停止原因，未知时为 null。 */
    var reason: StopReason? = null
        private set

    /** 发布方包名，未知时为 null。 */
    var publisher: String? = null
        private set

    constructor(id: String?, reason: StopReason?) : this(id, reason, null)

    constructor(id: String?, reason: StopReason?, publisher: String?) : this() {
        this.id = id
        this.reason = reason
        this.publisher = publisher
    }

    override fun equals(other: Any?): Boolean =
        other is Stop && id == other.id && reason == other.reason && publisher == other.publisher

    override fun hashCode(): Int = Objects.hash(id, reason, publisher)

    override fun toString(): String = "Stop{$id, $reason, $publisher}"
}
