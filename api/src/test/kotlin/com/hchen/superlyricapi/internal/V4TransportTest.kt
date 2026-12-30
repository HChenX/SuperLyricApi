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
package com.hchen.superlyricapi.internal

import android.os.RemoteException
import com.hchen.superlyricapi.Publisher
import com.hchen.superlyricapi.Receiver
import com.hchen.superlyricapi.SuperLyric
import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.State
import com.hchen.superlyricapi.v4.ILyricFrameListener
import com.hchen.superlyricapi.v4.ISuperLyricService
import com.hchen.superlyricapi.wire.Frame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class V4TransportTest {

    private class FakeService(var version: Int) : ISuperLyricService.Stub() {
        var published: ByteArray? = null
        var listener: ILyricFrameListener? = null
        var registerCalls = 0
        var unregisterCalls = 0
        var registered = true
        var latestFrame: ByteArray? = null
        var failOnApiVersion = false
        var failOnUnregister = false

        override fun publish(frame: ByteArray?): Int {
            published = frame
            return Publisher.PublishResult.OK.code
        }

        override fun clear() = Unit

        override fun registerListener(listener: ILyricFrameListener?): Int {
            this.listener = listener
            registerCalls++
            return 0
        }

        override fun unregisterListener(listener: ILyricFrameListener?) {
            if (failOnUnregister) throw RemoteException("dead")
            this.listener = null
            unregisterCalls++
        }

        override fun latest(): ByteArray? = latestFrame

        override fun getApiVersion(): Int {
            if (failOnApiVersion) throw RemoteException("dead")
            return version
        }

        override fun isListenerRegistered(listener: ILyricFrameListener?): Boolean = registered
    }

    private class Sink : FrameSink {
        val frames = ArrayList<Frame>()

        override fun onFrame(frame: Frame) {
            frames += frame
        }

        override fun onDrop(reason: Receiver.DropReason) = Unit
    }

    private fun lyric(): Lyric = Lyric(
        "song",
        "标题",
        "artist",
        "",
        2000L,
        listOf(Line("a", 0, 1000), Line("b", 1000, 2000)),
    )

    @Test
    fun statusReportsDeniedWithoutAVersion() {
        val transport = V4Transport(FakeService(0))

        assertEquals(SuperLyric.ServiceStatus.DENIED, transport.status())
    }

    @Test
    fun statusReportsOlderAndCurrentServers() {
        assertEquals(SuperLyric.ServiceStatus.V4, V4Transport(FakeService(40)).status())
        assertEquals(SuperLyric.ServiceStatus.V5, V4Transport(FakeService(50)).status())
    }

    @Test
    fun publishSendsTheEncodedFrame() {
        val service = FakeService(50)
        val transport = V4Transport(service)

        assertEquals(Publisher.PublishResult.OK.code, transport.publish(lyric()))
        assertEquals(Frame.Kind.FULL, Frame.decode(service.published!!).kind)
    }

    @Test
    fun oversizedLyricIsRejectedBeforeTheCall() {
        val service = FakeService(50)
        val transport = V4Transport(service)
        val lines = (0 until 8_000).map { Line("x".repeat(80), it.toLong(), it.toLong() + 1) }
        val huge = Lyric("big", "标题", "", "", 0L, lines)

        assertEquals(Publisher.PublishResult.PAYLOAD_TOO_LARGE.code, transport.publish(huge))
        assertNull(service.published)
    }

    @Test
    fun registerAndUnregisterUseOneStub() {
        val service = FakeService(50)
        val transport = V4Transport(service)
        val sink = Sink()

        assertEquals(0, transport.register(sink))
        val first = service.listener
        transport.register(sink)

        assertEquals(2, service.registerCalls)
        assertSame(first, service.listener)

        transport.unregister()
        assertEquals(1, service.unregisterCalls)
        assertNull(service.listener)
    }

    @Test
    fun isRegisteredAsksTheServerOnCurrentVersions() {
        val service = FakeService(50)
        val transport = V4Transport(service)
        transport.register(Sink())
        assertTrue(transport.isRegistered())

        service.registered = false
        assertFalse(transport.isRegistered())
    }

    @Test
    fun isRegisteredFallsBackToLocalStateOnOlderServers() {
        val service = FakeService(40)
        val transport = V4Transport(service)
        assertFalse("no stub yet", transport.isRegistered())

        transport.register(Sink())
        service.registered = false
        assertTrue("a 4.0 service cannot answer", transport.isRegistered())
    }

    @Test
    fun latestDecodesFrames() {
        val service = FakeService(50)
        service.latestFrame = Frame.state(State("song", 1, 1200L, 1f, null, 0L)).encode()

        assertEquals(Frame.Kind.STATE, V4Transport(service).latest()?.kind)
    }

    @Test
    fun deniedVersionIsNotPermanentlyCached() {
        val service = FakeService(0)
        val transport = V4Transport(service)

        assertEquals(SuperLyric.ServiceStatus.DENIED, transport.status())
        assertEquals(0, transport.apiVersion())

        service.version = 50
        assertEquals(SuperLyric.ServiceStatus.V5, transport.status())
        assertEquals(50, transport.apiVersion())
    }

    @Test
    fun deadServiceDuringStatusReportsUnavailableInsteadOfDenied() {
        val service = FakeService(50).apply { failOnApiVersion = true }
        val transport = V4Transport(service)

        assertEquals(SuperLyric.ServiceStatus.UNAVAILABLE, transport.status())
    }

    @Test
    fun unregisterClearsLocalStubEvenWhenRemoteFails() {
        val service = FakeService(50)
        val transport = V4Transport(service)
        transport.register(Sink())
        service.failOnUnregister = true

        try {
            transport.unregister()
        } catch (_: RemoteException) {
        }

        assertFalse(transport.isRegistered())
    }
}
