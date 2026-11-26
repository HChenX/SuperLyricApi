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
package com.hchen.superlyricapi

import com.hchen.superlyricapi.model.Stop

/**
 * 最近一次会话的快照，由 [Receiver.latest] 返回。
 */
sealed interface SessionSnapshot {
    /** 会话在播，[view] 是推送时刻的状态。 */
    data class Active(val view: LyricView) : SessionSnapshot

    /** 会话已结束。 */
    data class Ended(val stop: Stop) : SessionSnapshot

    /** 服务可用但没有任何会话。 */
    data object Idle : SessionSnapshot

    /** 服务不可用或调用方未获授权。 */
    data object Unavailable : SessionSnapshot
}
