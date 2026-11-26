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
package com.hchen.superlyricapi.wire

import com.hchen.superlyricapi.model.PlaybackState
import com.hchen.superlyricapi.model.StopReason
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 固定线上枚举的常量名，改名会破坏协议。
 */
class EnumNamesTest {

    @Test
    fun frameKindNamesAreStable() {
        assertEquals(listOf("FULL", "STATE", "STOP"), Frame.Kind.entries.map { it.name })
    }

    @Test
    fun playbackStateNamesAreStable() {
        assertEquals(
            listOf("PLAYING", "PAUSED", "BUFFERING", "STOPPED", "ERROR"),
            PlaybackState.entries.map { it.name },
        )
    }

    @Test
    fun stopReasonNamesAreStable() {
        assertEquals(
            listOf("STOPPED", "ERROR", "PROCESS_DIED", "CLEARED"),
            StopReason.entries.map { it.name },
        )
    }
}
