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
package com.hchen.superlyricapi.wire

import androidx.annotation.RestrictTo

/**
 * 帧编码结果超过 [Frame.MAX_SIZE]。
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class FrameTooLargeException(size: Int) : IllegalStateException("Frame exceeds MAX_SIZE: $size")
