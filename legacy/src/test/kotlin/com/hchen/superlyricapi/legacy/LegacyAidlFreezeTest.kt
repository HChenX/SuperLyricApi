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
package com.hchen.superlyricapi.legacy

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * 冻结 3.x AIDL 的方法签名与顺序，顺序决定 binder 事务号。
 */
class LegacyAidlFreezeTest {

    @Test
    fun managerContractIsFrozen() {
        assertEquals(
            listOf(
                "void registerPublisher();",
                "void unregisterPublisher();",
                "boolean isPublisherRegistered();",
                "void sendLyric(in SuperLyricData data);",
                "void sendStop(in SuperLyricData data);",
                "void registerReceiver(in ISuperLyricReceiver receiver);",
                "void unregisterReceiver(in ISuperLyricReceiver receiver);",
                "boolean isReceiverRegistered(in ISuperLyricReceiver receiver);",
                "void setSystemPlayStateListenerEnabled(in boolean enabled);",
                "SuperLyricData getLatestLyric();",
                "int getServerApiVersion();",
            ),
            methodLines("src/main/aidl/com/hchen/superlyricapi/ISuperLyricManager.aidl"),
        )
    }

    @Test
    fun receiverContractIsFrozen() {
        assertEquals(
            listOf(
                "void onLyric(in String publisher, in SuperLyricData data);",
                "void onStop(in String publisher, in SuperLyricData data);",
            ),
            methodLines("src/main/aidl/com/hchen/superlyricapi/ISuperLyricReceiver.aidl"),
        )
    }

    private fun methodLines(path: String): List<String> = File(path).readLines()
        .map(String::trim)
        .filter { line -> line.endsWith(";") }
        .filterNot { line -> line.startsWith("package") || line.startsWith("import") || line.startsWith("//") }
}
