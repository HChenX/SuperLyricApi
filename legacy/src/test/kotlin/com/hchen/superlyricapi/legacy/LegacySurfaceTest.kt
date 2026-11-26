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
 * 冻结模块内的源文件与公开类型清单。
 */
class LegacySurfaceTest {
    private val javaDir = File("src/main/java/com/hchen/superlyricapi")
    private val aidlDir = File("src/main/aidl/com/hchen/superlyricapi")

    @Test
    fun onlyFrozenFilesExist() {
        assertEquals(
            setOf("SuperLyricData.java", "SuperLyricLine.java", "SuperLyricWord.java"),
            javaDir.listFiles { file -> file.isFile && file.name.endsWith(".java") }!!.map { it.name }.toSet(),
        )
        assertEquals(
            setOf("ISuperLyricManager.aidl", "ISuperLyricReceiver.aidl", "SuperLyricData.aidl"),
            aidlDir.listFiles { file -> file.isFile && file.name.endsWith(".aidl") }!!.map { it.name }.toSet(),
        )
    }

    @Test
    fun onlyFrozenTypesAreDeclared() {
        val pattern = Regex("(?m)^public\\s+(?:final\\s+)?(?:class|interface|enum)\\s+(\\w+)")
        val types = javaDir.listFiles { file -> file.isFile && file.name.endsWith(".java") }!!
            .flatMap { file -> pattern.findAll(file.readText(Charsets.UTF_8)).map { it.groupValues[1] }.toList() }
            .toSet()

        assertEquals(setOf("SuperLyricData", "SuperLyricLine", "SuperLyricWord"), types)
    }
}
