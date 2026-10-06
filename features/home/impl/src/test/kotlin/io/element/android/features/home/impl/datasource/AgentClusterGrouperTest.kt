/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import com.google.common.truth.Truth.assertThat
import io.element.android.features.home.api.model.LatestEvent
import io.element.android.features.home.api.model.RoomSummaryDisplayType
import io.element.android.features.home.impl.components.unreadIndicatorCount
import io.element.android.features.home.impl.model.aRoomListRoomSummary
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.user.MatrixUser
import org.junit.Test

class AgentClusterGrouperTest {
    private val deckard = UserId("@deckard:home.arpa")

    private fun cluster(
        userId: UserId = deckard,
        dmRoomId: RoomId = RoomId("!dm:home.arpa"),
        memberRoomIds: Set<RoomId>,
        identity: MatrixUser? = MatrixUser(userId, displayName = "Deckard"),
    ) = AgentCluster(userId = userId, dmRoomId = dmRoomId, memberRoomIds = memberRoomIds, identity = identity)

    private fun dmRoom(id: String, name: String? = null, content: CharSequence? = "hello") = aRoomListRoomSummary(
        id = id,
        name = name ?: id,
        isDm = true,
        joinedMembersCount = 2,
        displayType = RoomSummaryDisplayType.ROOM,
        latestEvent = LatestEvent.Synced(content),
    )

    @Test
    fun `six room cluster collapses into one entry whose roomId is the most recent member`() {
        val rooms = listOf(
            dmRoom("!topic1:home.arpa", "ToE"),
            dmRoom("!topic2:home.arpa", "Drafts"),
            dmRoom("!topic3:home.arpa", "Reading"),
        )
        val grouped = groupAgentClusters(rooms, listOf(cluster(memberRoomIds = rooms.map { it.roomId }.toSet())))
        assertThat(grouped.summaries).hasSize(1)
        val entry = grouped.summaries.single()
        assertThat(entry.displayType).isEqualTo(RoomSummaryDisplayType.AGENT_GROUP)
        assertThat(entry.roomId).isEqualTo(rooms.first().roomId)
    }

    @Test
    fun `entry name is the counterpart display name not the room name`() {
        val rooms = listOf(dmRoom("!topic1:home.arpa", "ToE"), dmRoom("!topic2:home.arpa", "Drafts"))
        val grouped = groupAgentClusters(rooms, listOf(cluster(memberRoomIds = rooms.map { it.roomId }.toSet())))
        assertThat(grouped.summaries.single().name).isEqualTo("Deckard")
    }

    @Test
    fun `identity fallback uses the room name when identity is null`() {
        val rooms = listOf(dmRoom("!topic1:home.arpa", "ToE"), dmRoom("!topic2:home.arpa", "Drafts"))
        val grouped = groupAgentClusters(
            rooms,
            listOf(cluster(memberRoomIds = rooms.map { it.roomId }.toSet(), identity = null)),
        )
        assertThat(grouped.summaries.single().name).isEqualTo("ToE")
    }

    @Test
    fun `human one room dm stays a normal row`() {
        val room = dmRoom("!humandm:home.arpa", "Alice")
        val grouped = groupAgentClusters(listOf(room), listOf(cluster(memberRoomIds = setOf(room.roomId))))
        assertThat(grouped.summaries).hasSize(1)
        assertThat(grouped.summaries.single().displayType).isEqualTo(RoomSummaryDisplayType.ROOM)
    }

    @Test
    fun `ghost m direct member does not create a one room cluster`() {
        val live = dmRoom("!live:home.arpa", "ToE")
        val ghost = RoomId("!ghost:home.arpa")
        val grouped = groupAgentClusters(listOf(live), listOf(cluster(memberRoomIds = setOf(live.roomId, ghost))))
        assertThat(grouped.summaries.single().displayType).isEqualTo(RoomSummaryDisplayType.ROOM)
    }

    @Test
    fun `three member room under a bot key renders as a normal row`() {
        val threeMember = aRoomListRoomSummary(
            id = "!topic:home.arpa",
            name = "ToE",
            isDm = true,
            joinedMembersCount = 3,
            displayType = RoomSummaryDisplayType.ROOM,
            latestEvent = LatestEvent.Synced("hello"),
        )
        val twoMember = dmRoom("!topic2:home.arpa", "Drafts")
        val grouped = groupAgentClusters(
            listOf(threeMember, twoMember),
            listOf(cluster(memberRoomIds = setOf(threeMember.roomId, twoMember.roomId))),
        )
        // only the 2-member room is a valid member -> a single visible member -> no group entry.
        assertThat(grouped.summaries).hasSize(2)
        assertThat(grouped.summaries.map { it.displayType }).doesNotContain(RoomSummaryDisplayType.AGENT_GROUP)
    }

    @Test
    fun `two bots produce two entries`() {
        val aRooms = listOf(dmRoom("!a1:home.arpa", "A1"), dmRoom("!a2:home.arpa", "A2"))
        val bRooms = listOf(dmRoom("!b1:home.arpa", "B1"), dmRoom("!b2:home.arpa", "B2"))
        val clusters = listOf(
            cluster(memberRoomIds = aRooms.map { it.roomId }.toSet()),
            cluster(
                userId = UserId("@bea:home.arpa"),
                memberRoomIds = bRooms.map { it.roomId }.toSet(),
                identity = MatrixUser(UserId("@bea:home.arpa"), displayName = "Bea"),
            ),
        )
        val grouped = groupAgentClusters(aRooms + bRooms, clusters)
        assertThat(grouped.summaries).hasSize(2)
        assertThat(grouped.summaries.map { it.id })
            .containsExactly("agent-group:@deckard:home.arpa", "agent-group:@bea:home.arpa")
    }

    @Test
    fun `tap target follows the most recent member across list updates`() {
        val a = dmRoom("!topicA:home.arpa", "topic-A")
        val b = dmRoom("!topicB:home.arpa", "topic-B")
        val cluster = cluster(memberRoomIds = setOf(a.roomId, b.roomId))
        val first = groupAgentClusters(listOf(a, b), listOf(cluster)).summaries.single()
        assertThat(first.roomId).isEqualTo(a.roomId)
        assertThat(first.latestEvent.content().toString()).startsWith("topic-A")
        val second = groupAgentClusters(listOf(b, a), listOf(cluster)).summaries.single()
        assertThat(second.roomId).isEqualTo(b.roomId)
        assertThat(second.latestEvent.content().toString()).startsWith("topic-B")
    }

    @Test
    fun `subtitle names the source room and does not re-author the sender under the agent name`() {
        val a = dmRoom("!topicA:home.arpa", "topic-A", content = "hello from the topic")
        val b = dmRoom("!topicB:home.arpa", "topic-B")
        val entry = groupAgentClusters(
            listOf(a, b),
            listOf(cluster(memberRoomIds = setOf(a.roomId, b.roomId))),
        ).summaries.single()
        val subtitle = entry.latestEvent.content().toString()
        assertThat(entry.name).isEqualTo("Deckard")
        assertThat(subtitle).startsWith("topic-A: ")
        assertThat(subtitle).contains("hello from the topic")
    }

    @Test
    fun `badges sum across visible members`() {
        val a = aRoomListRoomSummary(
            id = "!topicA:home.arpa",
            name = "topic-A",
            isDm = true,
            joinedMembersCount = 2,
            latestEvent = LatestEvent.Synced("x"),
            numberOfUnreadMessages = 2,
            numberOfUnreadMentions = 1,
            numberOfUnreadNotifications = 1,
        )
        val b = aRoomListRoomSummary(
            id = "!topicB:home.arpa",
            name = "topic-B",
            isDm = true,
            joinedMembersCount = 2,
            latestEvent = LatestEvent.Synced("y"),
            numberOfUnreadMessages = 3,
            numberOfUnreadMentions = 0,
            numberOfUnreadNotifications = 2,
        )
        val entry = groupAgentClusters(
            listOf(a, b),
            listOf(cluster(memberRoomIds = setOf(a.roomId, b.roomId))),
        ).summaries.single()
        assertThat(entry.numberOfUnreadMessages).isEqualTo(5)
        assertThat(entry.numberOfUnreadMentions).isEqualTo(1)
        assertThat(entry.numberOfUnreadNotifications).isEqualTo(3)
    }

    @Test
    fun `group badge is the summed notification count across members`() {
        val a = aRoomListRoomSummary(
            id = "!topicA:home.arpa",
            name = "topic-A",
            isDm = true,
            joinedMembersCount = 2,
            latestEvent = LatestEvent.Synced("x"),
            numberOfUnreadMessages = 2,
            numberOfUnreadNotifications = 2,
        )
        val b = aRoomListRoomSummary(
            id = "!topicB:home.arpa",
            name = "topic-B",
            isDm = true,
            joinedMembersCount = 2,
            latestEvent = LatestEvent.Synced("y"),
            numberOfUnreadMessages = 3,
            numberOfUnreadNotifications = 3,
        )
        val entry = groupAgentClusters(
            listOf(a, b),
            listOf(cluster(memberRoomIds = setOf(a.roomId, b.roomId))),
        ).summaries.single()
        assertThat(entry.numberOfUnreadNotifications).isEqualTo(5)
        // The rendered badge count follows numberOfUnreadNotifications for a non-muted entry.
        assertThat(entry.unreadIndicatorCount(showUnreadCount = true, showAllActivity = false)).isEqualTo(5)
    }

    @Test
    fun `all read cluster shows no badge`() {
        val a = dmRoom("!topicA:home.arpa", "topic-A")
        val b = dmRoom("!topicB:home.arpa", "topic-B")
        val entry = groupAgentClusters(
            listOf(a, b),
            listOf(cluster(memberRoomIds = setOf(a.roomId, b.roomId))),
        ).summaries.single()
        assertThat(entry.numberOfUnreadNotifications).isEqualTo(0)
        assertThat(entry.numberOfUnreadMessages).isEqualTo(0)
        assertThat(entry.hasNewContent).isFalse()
        assertThat(entry.unreadIndicatorCount(showUnreadCount = true, showAllActivity = false)).isNull()
    }

    @Test
    fun `displayToRaw mapping translates the visible range for pagination`() {
        val a1 = dmRoom("!a1:home.arpa", "A1")
        val x = dmRoom("!x:home.arpa", "X")
        val a2 = dmRoom("!a2:home.arpa", "A2")
        val grouped = groupAgentClusters(
            listOf(a1, x, a2),
            listOf(cluster(memberRoomIds = setOf(a1.roomId, a2.roomId))),
        )
        // display [entry, X]: entry absorbs raw 0 and 2 (interleaved X at raw 1).
        assertThat(grouped.summaries).hasSize(2)
        assertThat(grouped.rawIndexRange(0..0)).isEqualTo(0..2)
        assertThat(grouped.rawIndexRange(1..1)).isEqualTo(1..1)
        assertThat(grouped.rawIndexRange(0..1)).isEqualTo(0..1)
    }

    @Test
    fun `AGENT_GROUP ordinal is last so contentType recycling is stable`() {
        assertThat(RoomSummaryDisplayType.AGENT_GROUP.ordinal).isEqualTo(RoomSummaryDisplayType.entries.size - 1)
    }
}
