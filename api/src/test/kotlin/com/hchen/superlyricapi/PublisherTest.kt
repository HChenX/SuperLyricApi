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

import android.os.RemoteException
import android.os.TransactionTooLargeException
import com.hchen.superlyricapi.internal.BinderHub
import com.hchen.superlyricapi.internal.FrameSink
import com.hchen.superlyricapi.internal.Transport
import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.wire.Frame
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PublisherTest {

    private class Fake(private val failure: Exception?, private val clearCode: Int = 0) : Transport {
        var publishCalls = 0

        override fun publish(lyric: Lyric): Int {
            publishCalls++
            failure?.let { throw it }
            return 0
        }

        override fun clear(): Int {
            failure?.let { throw it }
            return clearCode
        }

        override fun register(sink: FrameSink): Int = 0

        override fun unregister() = Unit

        override fun isRegistered(): Boolean = true

        override fun latest(): Frame? = null

        override fun status(): SuperLyric.ServiceStatus = SuperLyric.ServiceStatus.V4

        override fun apiVersion(): Int = 40
    }

    private val publisher = SuperLyric.publisher()

    @Before
    fun setUp() {
        BinderHub.injectForTest(null)
    }

    @After
    fun tearDown() {
        BinderHub.injectForTest(null)
    }

    private fun lyric(title: String): Lyric = Lyric(
        "t",
        title,
        "",
        "",
        3000L,
        listOf(Line("a", 0, 1000)),
    )

    @Test
    fun clearReportsDelivery() {
        assertEquals(Publisher.PublishResult.SERVICE_UNAVAILABLE, publisher.clear())
    }

    @Test
    fun clearReportsSuccess() {
        BinderHub.injectForTest(Fake(null))

        assertEquals(Publisher.PublishResult.OK, publisher.clear())
    }

    @Test
    fun clearReportsUnconfirmedOnTheLegacyChannel() {
        BinderHub.injectForTest(Fake(null, Publisher.PublishResult.UNCONFIRMED.code))

        assertEquals(Publisher.PublishResult.UNCONFIRMED, publisher.clear())
    }

    @Test
    fun blankTitleIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { publisher.publish(lyric("")) }
        assertThrows(IllegalArgumentException::class.java) { publisher.publish(lyric("   ")) }
    }

    @Test
    fun blankTitleMessageNamesTheTrack() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            publisher.publish(lyric(""))
        }

        assertTrue("message must carry the track id", error.message?.contains("id=t") == true)
    }

    @Test
    fun emptyArtistAndAlbumPassValidation() {
        assertEquals(
            Publisher.PublishResult.SERVICE_UNAVAILABLE,
            publisher.publish(lyric("标题")),
        )
    }

    @Test
    fun oversizedPayloadIsNotReportedAsUnavailable() {
        val fake = Fake(TransactionTooLargeException())
        BinderHub.injectForTest(fake)

        assertEquals(Publisher.PublishResult.PAYLOAD_TOO_LARGE, publisher.publish(lyric("标题")))
        assertEquals(Publisher.PublishResult.PAYLOAD_TOO_LARGE, publisher.publish(lyric("标题")))
        assertEquals(2, fake.publishCalls)
    }

    @Test
    fun deadBinderIsReportedAsUnavailable() {
        BinderHub.injectForTest(Fake(RemoteException()))

        assertEquals(Publisher.PublishResult.SERVICE_UNAVAILABLE, publisher.publish(lyric("标题")))
    }
}
