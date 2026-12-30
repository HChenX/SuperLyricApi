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
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** 校验公开类型白名单，新增公开类型时必须显式更新。 */
class PublicSurfaceTest {
    private val kotlinMain = File("src/main/kotlin/com/hchen/superlyricapi")

    private val kotlinPublicType = Regex(
        "(?m)^(?:data\\s+|sealed\\s+|open\\s+|abstract\\s+|fun\\s+)*" +
            "(?:class|object|interface|enum\\s+class|annotation\\s+class)\\s+(\\w+)",
    )

    private val expected = setOf(
        // 客户端入口
        "$ROOT.SuperLyric",
        "$ROOT.Publisher",
        "$ROOT.Receiver",
        "$ROOT.LyricListener",
        "$ROOT.LyricView",
        "$ROOT.SessionSnapshot",
        // 歌词模型
        "$ROOT.model.Lyric",
        "$ROOT.model.Line",
        "$ROOT.model.Word",
        "$ROOT.model.State",
        "$ROOT.model.Stop",
        "$ROOT.model.PlaybackState",
        "$ROOT.model.StopReason",
        // 线上格式（服务端 SPI）
        "$ROOT.wire.Frame",
        "$ROOT.wire.FrameTooLargeException",
        "$ROOT.wire.WireFormatException",
    )

    @Test
    fun onlyAllowlistedTypesArePublic() {
        assumeTrue(kotlinMain.isDirectory)

        val actual = kotlinMain.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                val pkg = packageOf(file)
                kotlinPublicType.findAll(file.readText()).map { "$pkg.${it.groupValues[1]}" }
            }
            .toSortedSet()

        assertEquals(expected.toSortedSet(), actual)
    }

    private fun packageOf(file: File): String {
        val parent = kotlinMain.toPath().relativize(file.toPath()).parent ?: return ROOT
        return "$ROOT.${parent.toString().replace('\\', '.').replace('/', '.')}"
    }

    private companion object {
        const val ROOT = "com.hchen.superlyricapi"
    }
}
