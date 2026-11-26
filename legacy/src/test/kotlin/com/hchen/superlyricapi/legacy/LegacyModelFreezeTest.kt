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
@file:Suppress("DEPRECATION")

package com.hchen.superlyricapi.legacy

import android.os.Parcelable
import com.hchen.superlyricapi.SuperLyricData
import com.hchen.superlyricapi.SuperLyricLine
import com.hchen.superlyricapi.SuperLyricWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

/**
 * 冻结 3.x 数据模型的类名、字段顺序与公开表面。
 */
class LegacyModelFreezeTest {

    @Test
    fun classNamesStayOnTheWire() {
        assertEquals("com.hchen.superlyricapi.SuperLyricData", SuperLyricData::class.java.name)
        assertEquals("com.hchen.superlyricapi.SuperLyricLine", SuperLyricLine::class.java.name)
        assertEquals("com.hchen.superlyricapi.SuperLyricWord", SuperLyricWord::class.java.name)
    }

    @Test
    fun creatorsStayReflectable() {
        for (type in TYPES) {
            val creator = type.getField("CREATOR")
            assertTrue("$type#CREATOR must be public static final", Modifier.isPublic(creator.modifiers))
            assertTrue("$type#CREATOR must be static", Modifier.isStatic(creator.modifiers))
            assertTrue(Parcelable.Creator::class.java.isAssignableFrom(creator.type))
        }
    }

    @Test
    fun parcelFieldOrderIsFrozen() {
        assertEquals(
            listOf(
                "title", "artist", "album", "lyric", "secondary", "translation",
                "mediaMetadata", "playbackState", "base64Icon", "extra", "allLyrics",
                "currentLyricIndex", "duration", "position", "lyricId",
            ),
            instanceFields(SuperLyricData::class.java),
        )
        assertEquals(
            listOf("text", "words", "startTime", "endTime", "delay", "translation", "secondary"),
            instanceFields(SuperLyricLine::class.java),
        )
        assertEquals(
            listOf("word", "delay", "startTime", "endTime"),
            instanceFields(SuperLyricWord::class.java),
        )
    }

    @Test
    fun surfaceMatchesTheSnapshot() {
        val snapshot = loadSnapshot()
        val actual = TYPES.flatMap(::describe).sorted()

        if (snapshot != actual) {
            File("build/legacy-surface-actual.txt").writeText(actual.joinToString("\n", postfix = "\n"))
        }
        assertEquals("surface changed, update legacy-surface.txt deliberately", snapshot, actual)
    }

    private fun instanceFields(type: Class<*>): List<String> =
        type.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }.map { it.name }

    private fun describe(type: Class<*>): List<String> {
        val members = ArrayList<String>()
        type.declaredConstructors.forEach { members += "<init>(${it.parameterTypes.joinToString(",") { p -> p.name }})" }
        type.declaredMethods.forEach { members += "${it.name}(${it.parameterTypes.joinToString(",") { p -> p.name }})" }
        type.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }.forEach { members += "field ${it.name}" }
        return members.map { "${type.simpleName}#$it" }
    }

    private fun loadSnapshot(): List<String> {
        val stream = javaClass.getResourceAsStream("/legacy-surface.txt")
            ?: error("legacy-surface.txt is missing from the test resources")
        return stream.bufferedReader(Charsets.UTF_8).readLines().map { it.trim() }.filter { it.isNotEmpty() }
    }

    private companion object {
        val TYPES = listOf(SuperLyricData::class.java, SuperLyricLine::class.java, SuperLyricWord::class.java)
    }
}
