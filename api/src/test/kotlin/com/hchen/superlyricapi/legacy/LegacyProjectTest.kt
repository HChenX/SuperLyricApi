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

import com.hchen.superlyricapi.SuperLyricData
import com.hchen.superlyricapi.SuperLyricLine
import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.StopReason
import com.hchen.superlyricapi.model.Word
import com.hchen.superlyricapi.wire.Frame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LegacyProjectTest {

    private fun sample(): Lyric = Lyric(
        "song-1",
        "Title",
        "Artist",
        "Album",
        2000L,
        listOf(
            Line("first", 0, 900),
            Line("second", 900, 2000, listOf(Word("sec", 900, 1000)), "翻译", "romaji"),
        ),
    )

    @Test
    fun projectFillsTheLegacyContract() {
        val data = LegacyV37.project(sample())

        assertEquals("song-1", data.lyricId)
        assertEquals(2000L, data.duration)
        assertEquals(2, data.allLyrics?.size)
        // 旧接收端只认单行通道，必须填
        assertNotNull(data.lyric)
        assertEquals("first", data.lyric?.text)
        // 旧端 played/upcoming 依赖这个下标
        assertEquals(0, data.currentLyricIndex)
        assertEquals("romaji", data.allLyrics!![1].secondary)
        assertEquals("翻译", data.allLyrics!![1].translation)
    }

    @Test
    fun liftRebuildsTheDocument() {
        val frame = LegacyV37.lift(LegacyV37.project(sample()))!!

        assertEquals(Frame.Kind.FULL, frame.kind)
        assertEquals(2, frame.doc?.lineCount)
        assertEquals("Artist", frame.doc?.artist)
        assertEquals(1, frame.doc?.lines?.get(1)?.words?.size)
        assertEquals("romaji", frame.doc?.lines?.get(1)?.phonetic)
    }

    @Test
    fun liftMapsDeltasToState() {
        val delta = SuperLyricData()
            .setLyricId("song-1")
            .setCurrentLyricIndex(1)
            .setPosition(1500L)

        val frame = LegacyV37.lift(delta)!!

        assertEquals(Frame.Kind.STATE, frame.kind)
        assertEquals(1, frame.state?.index)
        assertEquals(1500L, frame.state?.position)
    }

    @Test
    fun liftMapsAnEmptyPayloadToStop() {
        val frame = LegacyV37.lift(SuperLyricData())!!

        assertEquals(Frame.Kind.STOP, frame.kind)
        assertEquals(StopReason.STOPPED, frame.stop?.reason)
    }

    @Test
    fun liftWithoutTitleYieldsEmptyString() {
        val data = LegacyV37.project(sample()).setTitle(null)

        val frame = LegacyV37.lift(data)!!

        assertEquals("", frame.doc?.title)
    }

    @Test
    fun liftSortsAndClampsLegacyLines() {
        val data = SuperLyricData()
            .setLyricId("t")
            .setTitle("T")
            .setDuration(2000L)
            .setAllLyrics(
                arrayOf(
                    SuperLyricLine("b", 1000L, 900L),
                    SuperLyricLine("a", 0L, 500L),
                ),
            )

        val frame = LegacyV37.lift(data)!!
        val lines = frame.doc!!.lines

        assertEquals(listOf("a", "b"), lines.map { it.text })
        assertEquals(1000L, lines[1].end)
    }

    @Test
    fun liftIgnoresNull() {
        assertNull(LegacyV37.lift(null))
    }

    @Test
    fun liftFallsBackToMetaKeyWhenLyricIdIsBlank() {
        val data = LegacyV37.project(sample()).setLyricId("   ")

        val frame = LegacyV37.lift(data)

        assertNotNull(frame)
        assertEquals("Title##Artist", frame?.doc?.id)
    }
}
