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

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** 校验模块内部依赖与零反射约束。 */
class ArchTest {
    private val kotlinMain = File("src/main/kotlin/com/hchen/superlyricapi")

    @Test
    fun modelStaysFreeOfLegacyAndParcel() {
        assumeTrue(kotlinMain.isDirectory)
        val model = File(kotlinMain, "model")
        assertNoText(model, "com.hchen.superlyricapi.legacy", "android.os.Parcel", "android.os.Bundle")
    }

    @Test
    fun wireStaysFreeOfLegacy() {
        assumeTrue(kotlinMain.isDirectory)
        val wire = File(kotlinMain, "wire")
        assertNoText(wire, "com.hchen.superlyricapi.legacy", "com.hchen.superlyricapi.SuperLyricData")
    }

    @Test
    fun v4TransportNeverTouchesLegacy() {
        val file = File(kotlinMain, "internal/V4Transport.kt")
        assumeTrue(file.isFile)
        val source = file.readText()
        assertFalse(source.contains("ISuperLyricManager"))
        assertFalse(source.contains("SuperLyricData"))
    }

    @Test
    fun legacyInterfaceIsOnlyReferencedByLegacyTransport() {
        assumeTrue(kotlinMain.isDirectory)
        val offenders = sourceFiles(kotlinMain)
            .filter { it.name != "LegacyTransport.kt" && it.readText().contains("ISuperLyricManager") }
        assertTrue("only LegacyTransport may reference ISuperLyricManager: $offenders", offenders.isEmpty())
    }

    @Test
    fun shippedCodeDoesNotUseReflection() {
        assumeTrue(kotlinMain.isDirectory)
        val offenders = sourceFiles(kotlinMain)
            .filter { file ->
                val text = file.readText()
                text.contains("java.lang.reflect") || text.contains("Class.forName")
            }
            .map { it.name }
        assertTrue("reflection must stay out of shipped code: $offenders", offenders.isEmpty())
    }

    private fun assertNoText(dir: File, vararg needles: String) {
        for (file in sourceFiles(dir)) {
            val text = file.readText()
            for (needle in needles) {
                assertFalse("${file.name} must not reference $needle", text.contains(needle))
            }
        }
    }

    private fun sourceFiles(dir: File): List<File> =
        dir.walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "java") }.toList()
}
