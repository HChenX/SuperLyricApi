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

package com.hchen.superlyricapi.internal

import com.hchen.superlyricapi.ISuperLyricManager
import com.hchen.superlyricapi.ISuperLyricReceiver
import com.hchen.superlyricapi.Publisher
import com.hchen.superlyricapi.Receiver
import com.hchen.superlyricapi.SuperLyric
import com.hchen.superlyricapi.SuperLyricData
import com.hchen.superlyricapi.legacy.LegacyV37
import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.wire.Frame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyTransportTest {

    private class FakeManager : ISuperLyricManager.Stub() {
        var publisherRegistered = false
        var registerPublisherCalls = 0
        var sentLyric: SuperLyricData? = null
        var sentStop: SuperLyricData? = null
        var receiver: ISuperLyricReceiver? = null
        var receiverRegistered = true
        var registerCalls = 0
        var unregisterCalls = 0

        override fun registerPublisher() {
            registerPublisherCalls++
        }

        override fun unregisterPublisher() = Unit

        override fun isPublisherRegistered(): Boolean = publisherRegistered

        override fun sendLyric(data: SuperLyricData?) {
            sentLyric = data
        }

        override fun sendStop(data: SuperLyricData?) {
            sentStop = data
        }

        override fun registerReceiver(receiver: ISuperLyricReceiver?) {
            this.receiver = receiver
            registerCalls++
        }

        override fun unregisterReceiver(receiver: ISuperLyricReceiver?) {
            this.receiver = null
            unregisterCalls++
        }

        override fun isReceiverRegistered(receiver: ISuperLyricReceiver?): Boolean = receiverRegistered

        override fun setSystemPlayStateListenerEnabled(enabled: Boolean) = Unit

        override fun getLatestLyric(): SuperLyricData? = null

        override fun getServerApiVersion(): Int = 37
    }

    private class Sink : FrameSink {
        val frames = ArrayList<Frame>()
        val drops = ArrayList<Receiver.DropReason>()

        override fun onFrame(frame: Frame) {
            frames += frame
        }

        override fun onDrop(reason: Receiver.DropReason) {
            drops += reason
        }
    }

    private val manager = FakeManager()
    private val transport = LegacyTransport(manager)
    private val sink = Sink()

    private fun lyric(): Lyric = Lyric(
        "song",
        "标题",
        "artist",
        "",
        2000L,
        listOf(Line("a", 0, 1000), Line("b", 1000, 2000)),
    )

    @Test
    fun publishRegistersThePublisherOnce() {
        assertEquals(Publisher.PublishResult.UNCONFIRMED.code, transport.publish(lyric()))
        assertEquals(Publisher.PublishResult.UNCONFIRMED.code, transport.publish(lyric()))

        assertEquals(1, manager.registerPublisherCalls)
        assertEquals("标题", manager.sentLyric?.title)
        assertEquals(2, manager.sentLyric?.allLyrics?.size)
    }

    @Test
    fun publishSkipsRegistrationWhenTheServerAlreadyKnowsUs() {
        manager.publisherRegistered = true

        transport.publish(lyric())

        assertEquals(0, manager.registerPublisherCalls)
    }

    @Test
    fun clearSendsAnEmptyStop() {
        assertEquals(Publisher.PublishResult.UNCONFIRMED.code, transport.clear())

        assertEquals(0, manager.sentStop?.allLyrics?.size ?: 0)
    }

    @Test
    fun registerReusesOneStub() {
        assertEquals(Receiver.RegisterResult.UNCONFIRMED.code, transport.register(sink))
        val first = manager.receiver
        transport.register(sink)

        assertEquals(2, manager.registerCalls)
        assertSame(first, manager.receiver)
    }

    @Test
    fun lyricCallbackProducesAFullFrame() {
        transport.register(sink)
        manager.receiver!!.onLyric("com.example.music", LegacyV37.project(lyric()))

        val frame = sink.frames.single()
        assertEquals(Frame.Kind.FULL, frame.kind)
        assertEquals("com.example.music", frame.publisher)
        assertEquals(2, frame.doc?.lineCount)
        assertTrue(sink.drops.isEmpty())
    }

    @Test
    fun missingPayloadIsReportedAsMalformed() {
        transport.register(sink)
        manager.receiver!!.onLyric("com.example.music", null)

        assertEquals(listOf(Receiver.DropReason.MALFORMED), sink.drops)
        assertTrue(sink.frames.isEmpty())
    }

    @Test
    fun stopCallbackProducesAStopFrame() {
        transport.register(sink)
        manager.receiver!!.onStop("com.example.music", null)

        val frame = sink.frames.single()
        assertEquals(Frame.Kind.STOP, frame.kind)
        assertEquals("com.example.music", frame.stop?.publisher)
    }

    @Test
    fun unregisterReleasesTheStubOnce() {
        transport.register(sink)
        transport.unregister()
        transport.unregister()

        assertEquals(1, manager.unregisterCalls)
        assertNull(manager.receiver)
        assertFalse(transport.isRegistered())
    }

    @Test
    fun isRegisteredFollowsTheManager() {
        assertFalse(transport.isRegistered())

        transport.register(sink)
        assertTrue(transport.isRegistered())

        manager.receiverRegistered = false
        assertFalse(transport.isRegistered())
    }

    @Test
    fun statusIsLegacy() {
        assertEquals(SuperLyric.ServiceStatus.LEGACY, transport.status())
    }

    @Test
    fun latestLiftsWithoutPublisher() {
        assertNull(transport.latest())
    }
}
