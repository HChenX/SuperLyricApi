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

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** 冻结 v4 AIDL 接口的方法声明顺序（事务号随顺序分配）。 */
class V4AidlFreezeTest {
    private val serviceAidl = File("src/main/aidl/com/hchen/superlyricapi/v4/ISuperLyricService.aidl")
    private val listenerAidl = File("src/main/aidl/com/hchen/superlyricapi/v4/ILyricFrameListener.aidl")

    @Test
    fun serviceContractOnlyAppends() {
        assertEquals(
            listOf(
                "int publish(in byte[] frame);",
                "void clear();",
                "int registerListener(in ILyricFrameListener listener);",
                "void unregisterListener(in ILyricFrameListener listener);",
                "byte[] latest();",
                "int getApiVersion();",
                "boolean isListenerRegistered(in ILyricFrameListener listener);",
            ),
            methodLines(serviceAidl),
        )
    }

    @Test
    fun listenerContractIsFrozen() {
        assertEquals(listOf("void onFrame(in byte[] frame);"), methodLines(listenerAidl))
    }

    private fun methodLines(file: File): List<String> = file.readLines()
        .map { it.trim() }
        .filter { it.endsWith(";") && !it.startsWith("package") && !it.startsWith("import") && !it.startsWith("//") }
}
