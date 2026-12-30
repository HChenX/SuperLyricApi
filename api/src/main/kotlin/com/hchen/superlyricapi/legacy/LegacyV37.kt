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

import android.os.SystemClock
import com.hchen.superlyricapi.SuperLyricData
import com.hchen.superlyricapi.SuperLyricLine
import com.hchen.superlyricapi.SuperLyricWord
import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.State
import com.hchen.superlyricapi.model.Stop
import com.hchen.superlyricapi.model.StopReason
import com.hchen.superlyricapi.model.Word
import com.hchen.superlyricapi.wire.Frame

/**
 * v4/v5 模型与 3.x 数据模型互转。
 */
internal object LegacyV37 {

    /** 转为 3.x 数据（当前行取首行、进度为 0，不含对唱标记）。 */
    fun project(lyric: Lyric): SuperLyricData {
        val projected = Array(lyric.lines.size) { index ->
            val line = lyric.lines[index]
            SuperLyricLine(
                line.text,
                projectWords(line.words),
                line.translation,
                line.phonetic,
                line.start,
                line.end,
            )
        }
        return SuperLyricData()
            .setTitle(lyric.title)
            .setArtist(lyric.artist)
            .setAlbum(lyric.album)
            .setLyricId(lyric.id)
            .setDuration(lyric.duration)
            .setAllLyrics(projected)
            .setCurrentLyricIndex(0)
            .setPosition(0L)
            .setLyric(projected.firstOrNull())
    }

    /** 转为线上帧；3.x 不暴露播放态，因此 state 为 null、speed 为 1。 */
    fun lift(data: SuperLyricData?, publisher: String? = null): Frame? {
        if (data == null) return null

        val capturedAtMs = SystemClock.elapsedRealtime()
        if (data.hasAllLyrics()) {
            val doc = toLyric(data) ?: return null
            val position = data.position.coerceAtLeast(0L)
            val index = if (data.hasCurrentLyricIndex()) data.currentLyricIndex else doc.indexAt(position)
            return Frame.full(
                doc,
                State(doc.id, index, position, 1f, null, capturedAtMs),
                publisher,
            )
        }

        if (data.hasCurrentLyricIndex() || data.hasLyric() || data.hasPosition()) {
            return Frame.state(
                State(
                    idOf(data),
                    data.currentLyricIndex,
                    data.position.coerceAtLeast(0L),
                    1f,
                    null,
                    capturedAtMs,
                ),
                publisher,
            )
        }
        return Frame.stop(Stop(idOf(data), StopReason.STOPPED, publisher))
    }

    @Suppress("UNCHECKED_CAST")
    private fun toLyric(data: SuperLyricData): Lyric? {
        val raw = (data.allLyrics ?: return null) as Array<SuperLyricLine?>
        val lines = raw.filterNotNull()
            .map { source ->
                val start = source.startTime.coerceAtLeast(0L)
                Line(
                    source.text,
                    start,
                    source.endTime.coerceAtLeast(start),
                    liftWords(source.words),
                    source.translation,
                    source.secondary,
                )
            }
            .sortedBy { it.start }
        if (lines.isEmpty()) return null

        return try {
            Lyric(
                idOf(data),
                data.title ?: "",
                data.artist ?: "",
                data.album ?: "",
                data.duration.coerceAtLeast(0L),
                lines,
            )
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun projectWords(words: List<Word>?): Array<SuperLyricWord>? =
        words?.takeIf { it.isNotEmpty() }?.map { SuperLyricWord(it.text, it.start, it.end) }?.toTypedArray()

    private fun liftWords(words: Array<SuperLyricWord>?): List<Word>? =
        words?.filterNotNull()
            ?.map { word ->
                val start = word.startTime.coerceAtLeast(0L)
                Word(word.word, start, word.endTime.coerceAtLeast(start))
            }
            ?.sortedBy { it.start }
            ?.takeIf { it.isNotEmpty() }

    private fun idOf(data: SuperLyricData): String =
        data.lyricId?.takeIf { it.isNotBlank() } ?: metaKey(data.title, data.artist)

    private fun metaKey(title: String?, artist: String?): String =
        "${title.orEmpty().trim()}##${artist.orEmpty().trim()}"
}
