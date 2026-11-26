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

import com.hchen.superlyricapi.Receiver
import com.hchen.superlyricapi.wire.Frame

/**
 * 帧接收回调。
 */
internal interface FrameSink {
    fun onFrame(frame: Frame)

    fun onDrop(reason: Receiver.DropReason)
}
