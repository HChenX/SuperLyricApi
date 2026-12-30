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
@file:Suppress("CheckResult")

package com.hchen.superlyricapi

import com.hchen.superlyricapi.internal.BinderHub
import com.hchen.superlyricapi.internal.FrameSink
import com.hchen.superlyricapi.internal.ReceiverImpl
import com.hchen.superlyricapi.internal.Transport
import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.PlaybackState
import com.hchen.superlyricapi.model.State
import com.hchen.superlyricapi.model.Stop
import com.hchen.superlyricapi.model.StopReason
import com.hchen.superlyricapi.wire.Frame
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class ReceiverTest {

    private class Fake : Transport {
        var sink: FrameSink? = null
        var registerCode = 0
        var registerCalls = 0
        var unregisterCalls = 0
        var latestCalls = 0
        var registered = true
        var latestFrame: Frame? = null
        var serviceStatus = SuperLyric.ServiceStatus.V4
        var onRegister: ((FrameSink) -> Unit)? = null

        override fun publish(lyric: Lyric): Int = 0

        override fun clear(): Int = 0

        override fun register(sink: FrameSink): Int {
            registerCalls++
            if (registerCode != 0) return registerCode

            this.sink = sink
            onRegister?.invoke(sink)
            return 0
        }

        override fun unregister() {
            unregisterCalls++
            sink = null
        }

        override fun isRegistered(): Boolean = registered

        override fun latest(): Frame? {
            latestCalls++
            return latestFrame
        }

        override fun status(): SuperLyric.ServiceStatus = serviceStatus

        override fun apiVersion(): Int = 40

        fun emit(frame: Frame) {
            sink?.onFrame(frame)
        }

        fun drop(reason: Receiver.DropReason) {
            sink?.onDrop(reason)
        }
    }

    private class Recording : LyricListener {
        val views = ArrayList<LyricView>()
        val stops = ArrayList<Stop>()

        override fun onLyric(view: LyricView) {
            views += view
        }

        override fun onStop(stop: Stop) {
            stops += stop
        }
    }

    private val fake = Fake()
    private val receiver = SuperLyric.receiver()

    @Before
    fun setUp() {
        ReceiverImpl.unregisterAll()
        BinderHub.injectForTest(fake)
    }

    @After
    fun tearDown() {
        ReceiverImpl.unregisterAll()
        BinderHub.injectForTest(null)
    }

    private fun lyric(): Lyric = Lyric(
        "t",
        "标题",
        "artist",
        "",
        3000L,
        listOf(Line("a", 0, 1000), Line("b", 1000, 2000)),
    )

    private fun fullFrame(publisher: String? = "com.example.music"): Frame =
        Frame.full(lyric(), State("t", 1, 1500L, 1f, PlaybackState.PLAYING, 0L), publisher)

    @Test
    fun multipleListenersReceiveTheSameView() {
        val first = Recording()
        val second = Recording()

        assertEquals(Receiver.RegisterResult.OK, receiver.register(first))
        assertEquals(Receiver.RegisterResult.OK, receiver.register(second))

        fake.emit(fullFrame())

        assertEquals(1, first.views.size)
        assertEquals(1, second.views.size)
        assertEquals("b", first.views[0].line?.text)
        assertEquals("com.example.music", first.views[0].publisher)
    }

    @Test
    fun unregisterRemovesOnlyOneListener() {
        val first = Recording()
        val second = Recording()
        receiver.register(first)
        receiver.register(second)

        assertEquals(Receiver.UnregisterResult.REMOVED, receiver.unregister(first))
        assertFalse(receiver.isRegistered(first))
        assertTrue(receiver.isRegistered(second))

        fake.emit(fullFrame())

        assertTrue(first.views.isEmpty())
        assertEquals(1, second.views.size)
    }

    @Test
    fun unregisterLastListenerDisconnects() {
        val listener = Recording()
        receiver.register(listener)

        assertEquals(Receiver.UnregisterResult.DISCONNECTED, receiver.unregister(listener))
        assertEquals(1, fake.unregisterCalls)
    }

    @Test
    fun unregisterUnknownListenerIsReported() {
        assertEquals(Receiver.UnregisterResult.NOT_REGISTERED, receiver.unregister(Recording()))
    }

    @Test
    fun latestReturnsActiveSnapshot() {
        fake.latestFrame = fullFrame()

        val snapshot = receiver.latest()

        assertTrue(snapshot is SessionSnapshot.Active)
        assertEquals("b", (snapshot as SessionSnapshot.Active).view.line?.text)
    }

    @Test
    fun latestReturnsEndedSnapshot() {
        fake.latestFrame = Frame.stop(Stop("t", StopReason.CLEARED, "com.example.music"))

        val snapshot = receiver.latest()

        assertTrue(snapshot is SessionSnapshot.Ended)
        assertEquals(StopReason.CLEARED, (snapshot as SessionSnapshot.Ended).stop.reason)
    }

    @Test
    fun latestReturnsIdleWithoutSession() {
        fake.latestFrame = null

        assertEquals(SessionSnapshot.Idle, receiver.latest())
    }

    @Test
    fun latestReturnsUnavailableWithoutService() {
        BinderHub.injectForTest(null)

        assertEquals(SessionSnapshot.Unavailable, receiver.latest())
    }

    @Test
    fun latestReturnsUnavailableWhenDenied() {
        fake.serviceStatus = SuperLyric.ServiceStatus.DENIED

        assertEquals(SessionSnapshot.Unavailable, receiver.latest())
        assertEquals("a denied caller must not query the service", 0, fake.latestCalls)
    }

    @Test
    fun registerRearmsTheExistingSubscription() {
        val listener = Recording()
        receiver.register(listener)
        receiver.register(listener)

        assertEquals(2, fake.registerCalls)
        assertEquals(0, fake.unregisterCalls)

        fake.emit(fullFrame())
        assertEquals(1, listener.views.size)
    }

    @Test
    fun rejectedRegistrationIsReportedAndNotKept() {
        fake.registerCode = 3
        val listener = Recording()

        assertEquals(Receiver.RegisterResult.REJECTED_QUOTA, receiver.register(listener))
        assertFalse("a rejected listener must not stay registered", receiver.isRegistered(listener))
    }

    @Test
    fun unconfirmedRegistrationIsKept() {
        fake.registerCode = 4
        val listener = Recording()

        assertEquals(Receiver.RegisterResult.UNCONFIRMED, receiver.register(listener))
        assertTrue(receiver.isRegistered(listener))
    }

    @Test
    fun isRegisteredFollowsTheServer() {
        val listener = Recording()
        receiver.register(listener)
        assertTrue(receiver.isRegistered(listener))

        fake.registered = false
        assertFalse("the server answer wins", receiver.isRegistered(listener))
    }

    @Test
    fun statsCountDeliveriesAndDrops() {
        val listener = Recording()
        receiver.register(listener)

        assertEquals(Receiver.Stats(0, 0, null, 0), receiver.stats())

        fake.emit(fullFrame())
        fake.drop(Receiver.DropReason.MALFORMED)

        assertEquals(Receiver.Stats(1, 1, Receiver.DropReason.MALFORMED, 0), receiver.stats())
    }

    @Test
    fun stopFrameClearsTheSession() {
        val listener = Recording()
        receiver.register(listener)
        fake.emit(fullFrame())

        fake.emit(Frame.stop(Stop("t", StopReason.CLEARED, "com.example.music")))

        assertEquals(1, listener.stops.size)
        assertEquals(1, listener.views.size)
        assertNull(receiver.stats().lastDrop)
    }

    @Test
    fun isAvailableFollowsTheTransport() {
        assertTrue(SuperLyric.isAvailable())

        BinderHub.injectForTest(null)
        assertFalse(SuperLyric.isAvailable())
    }

    @Test
    fun statusComesFromTheTransport() {
        assertEquals(SuperLyric.ServiceStatus.V4, SuperLyric.status())

        fake.serviceStatus = SuperLyric.ServiceStatus.LEGACY
        assertEquals(SuperLyric.ServiceStatus.LEGACY, SuperLyric.status())

        BinderHub.injectForTest(null)
        assertEquals(SuperLyric.ServiceStatus.UNAVAILABLE, SuperLyric.status())
    }

    @Test
    fun serverApiVersionComesFromTheTransport() {
        assertEquals(40, SuperLyric.serverApiVersion())
    }

    @Test
    fun syncCallbackUnregisterFromAnotherThreadDoesNotDeadlock() {
        val listener = Recording()
        val unregDone = CountDownLatch(1)
        fake.onRegister = { sink ->
            val t = thread {
                receiver.unregister(listener)
                unregDone.countDown()
            }
            assertTrue("unregister deadlocked while register was in flight", unregDone.await(2, TimeUnit.SECONDS))
            t.join(1000)
            sink.onFrame(fullFrame())
        }

        assertEquals(Receiver.RegisterResult.OK, receiver.register(listener))
        assertFalse(receiver.isRegistered(listener))
        assertTrue(fake.unregisterCalls >= 1)
    }

    @Test
    fun latestRefreshesCacheWhenTransportChanges() {
        val oldTransport = Fake().apply { latestFrame = fullFrame() }
        BinderHub.injectForTest(oldTransport)
        assertTrue(receiver.latest() is SessionSnapshot.Active)

        val newTransport = Fake().apply {
            latestFrame = Frame.state(State("new-track", 0, 0L, 1f, PlaybackState.PLAYING, 0L))
        }
        BinderHub.injectForTest(newTransport)
        assertEquals(SessionSnapshot.Idle, receiver.latest())
        // 触发的自愈应该请求 newTransport，而非已废弃的 oldTransport
        Thread.sleep(100)
        assertEquals(1, oldTransport.latestCalls)
        assertTrue(newTransport.latestCalls >= 2)
    }
}
