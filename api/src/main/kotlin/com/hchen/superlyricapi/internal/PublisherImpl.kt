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
import android.os.TransactionTooLargeException
import com.hchen.superlyricapi.Publisher
import com.hchen.superlyricapi.Publisher.PublishResult
import com.hchen.superlyricapi.model.Lyric

internal object PublisherImpl : Publisher {

    override fun publish(lyric: Lyric): PublishResult {
        require(lyric.title.isNotBlank()) { "title must not be blank (id=${lyric.id})" }

        val transport = BinderHub.transport() ?: return PublishResult.SERVICE_UNAVAILABLE
        return try {
            publishResultOf(transport.publish(lyric))
        } catch (_: TransactionTooLargeException) {
            PublishResult.PAYLOAD_TOO_LARGE
        } catch (_: RemoteException) {
            BinderHub.reset()
            PublishResult.SERVICE_UNAVAILABLE
        }
    }

    override fun clear(): PublishResult {
        val transport = BinderHub.transport() ?: return PublishResult.SERVICE_UNAVAILABLE
        return try {
            publishResultOf(transport.clear())
        } catch (_: RemoteException) {
            BinderHub.reset()
            PublishResult.SERVICE_UNAVAILABLE
        }
    }

    private fun publishResultOf(code: Int): PublishResult =
        PublishResult.entries.firstOrNull { it.code == code } ?: PublishResult.REJECTED
}
