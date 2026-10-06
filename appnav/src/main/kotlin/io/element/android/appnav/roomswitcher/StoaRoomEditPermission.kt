/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import io.element.android.features.roomdetailsedit.api.roomDetailsEditPermissions
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.api.room.powerlevels.use

/**
 * Whether the current user can rename, retopic or re-avatar this room — the gate for offering the
 * long-press edit action on the rail/sidebar. False when the room's power levels deny all three.
 */
suspend fun JoinedRoom.canEditStoaRoom(): Boolean =
    roomPermissions().use(default = false) { perms ->
        perms.roomDetailsEditPermissions().hasAny
    }
