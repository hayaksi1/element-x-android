/*
 * Copyright (c) 2025 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.test.pinned

import io.element.android.features.messages.api.pinned.PinnedEventsTimelineProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakePinnedEventsTimelineProvider(
    displayablePinnedEventsCount: Int? = null,
) : PinnedEventsTimelineProvider {
    val pinnedEventsCount = MutableStateFlow(displayablePinnedEventsCount)

    override fun displayablePinnedEventsCount(): Flow<Int?> = pinnedEventsCount
}
