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
        for (type in listOf(SuperLyricData::class.java, SuperLyricLine::class.java, SuperLyricWord::class.java)) {
            val creator = type.getField("CREATOR")
            assertTrue("$type#CREATOR must be public static final", Modifier.isPublic(creator.modifiers))
            assertTrue("$type#CREATOR must be static", Modifier.isStatic(creator.modifiers))
            assertTrue(Parcelable.Creator::class.java.isAssignableFrom(creator.type))
        }
    }

    @Test
    fun parcelFieldOrderIsFrozen() {
        val fields = SuperLyricData::class.java.declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) }
            .map { it.name }

        assertEquals(
            listOf(
                "title", "artist", "album", "lyric", "secondary", "translation",
                "mediaMetadata", "playbackState", "base64Icon", "extra", "allLyrics",
                "currentLyricIndex", "duration", "position", "lyricId",
            ),
            fields,
        )
    }

    @Test
    fun legacySurfaceStaysComplete() {
        assertMembers(
            SuperLyricData::class.java,
            listOf(
                "getPlayedLyrics", "getUpcomingLyrics", "getLyricAt", "getAllLyricsList",
                "getAllLyricsCount", "isFullPayload", "isDeltaPayload", "isStopPayload",
                "getBase64Icon", "setBase64Icon", "getExtra", "setExtra",
                "hasExtra", "hasBase64Icon", "equals", "hashCode", "toString",
            ),
        )
        assertMembers(
            SuperLyricLine::class.java,
            listOf("getDelay", "getTranslationLine", "getSecondaryLine", "equals", "hashCode", "toString"),
        )
        assertMembers(
            SuperLyricWord::class.java,
            listOf("getDelay", "equals", "hashCode", "toString"),
        )
    }

    private fun assertMembers(type: Class<*>, names: List<String>) {
        val declared = type.declaredMethods.map { it.name }.toSet()
        val missing = names.filterNot { it in declared }

        assertTrue("$type is missing legacy members: $missing", missing.isEmpty())
    }
}
