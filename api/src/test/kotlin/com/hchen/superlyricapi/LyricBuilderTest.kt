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

import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.PlaybackState
import com.hchen.superlyricapi.model.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricBuilderTest {

    private val lines = listOf(Line("a", 0, 1000))

    @Test
    fun blankIdIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            Lyric("", "标题", "", "", 1000L, lines)
        }
    }

    @Test
    fun negativeDurationIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            Lyric("id", "标题", "", "", -1L, lines)
        }
    }

    @Test
    fun unknownDurationIsAllowed() {
        assertEquals(0L, Lyric("id", "标题", "", "", 0L, lines).duration)
    }

    @Test
    fun emptyLinesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            Lyric("id", "标题", "", "", 1000L, emptyList())
        }
    }

    @Test
    fun blankTitleIsAllowedByModel() {
        assertEquals("", Lyric("id", "", "", "", 1000L, lines).title)
    }

    @Test
    fun emptyArtistAndAlbumAreAllowed() {
        val lyric = Lyric("id", "标题", "", "", 1000L, lines)

        assertEquals("", lyric.artist)
        assertEquals("", lyric.album)
        assertEquals(1, lyric.lineCount)
    }

    @Test
    fun linesOutOfOrderAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            Lyric("id", "标题", "", "", 2000L, listOf(Line("b", 1000, 2000), Line("a", 0, 1000)))
        }
    }

    @Test
    fun negativeLineStartIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { Line("a", -1L, 1000L) }
    }

    @Test
    fun lineEndBeforeStartIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { Line("a", 1000L, 500L) }
    }

    @Test
    fun wordsOutOfOrderAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            Line("ab", 0, 1000, listOf(Word("b", 500, 1000), Word("a", 0, 400)), null, null)
        }
    }

    @Test
    fun wordEndBeforeStartIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { Word("a", 500L, 100L) }
    }

    @Test
    fun indexAtPicksTheLastLineThatStarted() {
        val lyric = Lyric(
            "id",
            "标题",
            "",
            "",
            5000L,
            listOf(Line("a", 0, 1000), Line("b", 1000, 2500), Line("c", 2500, 5000)),
        )

        assertEquals(-1, lyric.indexAt(-1L))
        assertEquals(0, lyric.indexAt(0L))
        assertEquals(0, lyric.indexAt(999L))
        assertEquals(1, lyric.indexAt(1000L))
        assertEquals(2, lyric.indexAt(4999L))
    }

    @Test
    fun viewSlicesAroundTheCurrentLine() {
        val lyric = Lyric(
            "id",
            "标题",
            "",
            "",
            3000L,
            listOf(Line("a", 0, 1000), Line("b", 1000, 2000), Line("c", 2000, 3000)),
        )

        val view = LyricView.create(lyric, 1, 1500L, 1f, PlaybackState.PLAYING, null, 0L)

        assertEquals("b", view.line?.text)
        assertEquals(1, view.played.size)
        assertEquals("a", view.played[0].text)
        assertEquals(1, view.upcoming.size)
        assertEquals("c", view.upcoming[0].text)
    }

    @Test
    fun viewListsEveryLineBeforeTheFirstOne() {
        val lyric = Lyric("id", "标题", "", "", 3000L, listOf(Line("a", 1000, 2000), Line("b", 2000, 3000)))
        val view = LyricView.create(lyric, -1, 0L, 1f, null, null, 0L)

        assertNull(view.line)
        assertTrue(view.played.isEmpty())
        assertEquals(listOf("a", "b"), view.upcoming.map { it.text })
    }

    @Test
    fun positionAtExtrapolatesFromTheSnapshot() {
        val view = LyricView.create(
            Lyric("id", "标题", "", "", 3000L, lines),
            0,
            1500L,
            2f,
            PlaybackState.PLAYING,
            null,
            10_000L,
        )

        assertEquals(2500L, view.positionAt(10_500L))
    }

    @Test
    fun positionAtFallsBackWhenSnapshotTimeIsUnknown() {
        val view = LyricView.create(
            Lyric("id", "标题", "", "", 3000L, lines),
            0,
            1500L,
            2f,
            PlaybackState.PLAYING,
            null,
            0L,
        )

        assertEquals(1500L, view.positionAt(20_000L))
    }

    @Test
    fun positionAtFallsBackWhenFrozen() {
        val view = LyricView.create(
            Lyric("id", "标题", "", "", 3000L, lines),
            0,
            1500L,
            0f,
            PlaybackState.PAUSED,
            null,
            10_000L,
        )

        assertEquals(1500L, view.positionAt(20_000L))
    }
}
