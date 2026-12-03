package io.github.jeiel85.offlinechat.network

import io.github.jeiel85.offlinechat.network.PacketPolicy.KeyDecision
import io.github.jeiel85.offlinechat.network.PacketPolicy.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PacketPolicyTest {

    private val me = setOf("dev_me", "peer_12345")

    private fun packet(sender: String = "dev_other", recipient: String = "dev_me", ttl: Int = 4, type: String = "CHAT_MESSAGE") =
        SocketPacket(type = type, senderId = sender, senderName = "n", messageId = "m", recipientId = recipient, ttl = ttl)

    @Test
    fun packetForUsIsDeliveredLocallyUnderEitherId() {
        assertEquals(Route.DELIVER_LOCAL, PacketPolicy.route(packet(recipient = "dev_me"), me))
        // Peers that discovered us through NSD address us by the service-name derived id.
        assertEquals(Route.DELIVER_LOCAL, PacketPolicy.route(packet(recipient = "peer_12345"), me))
        assertEquals(Route.DELIVER_LOCAL, PacketPolicy.route(packet(recipient = ""), me))
    }

    @Test
    fun groupPacketIsDeliveredLocallyNotRelayed() {
        // Before: recipientId "group_chat" != myId, so every group message was sent to the relay
        // path and never shown, bouncing between neighbours instead.
        assertEquals(Route.DELIVER_LOCAL, PacketPolicy.route(packet(recipient = PacketPolicy.GROUP_CHAT_ID, type = "GROUP_CHAT"), me))
    }

    @Test
    fun packetForOtherDeviceIsRelayedWhileHopsRemain() {
        assertEquals(Route.RELAY, PacketPolicy.route(packet(recipient = "dev_far", ttl = 1), me))
    }

    @Test
    fun relayStopsWhenHopsAreExhausted() {
        // Before: two devices that both lacked the destination forwarded the packet to each other forever.
        assertEquals(Route.DROP_TTL_EXPIRED, PacketPolicy.route(packet(recipient = "dev_far", ttl = 0), me))
        var p = packet(recipient = "dev_far", ttl = SocketPacket.MAX_TTL)
        var hops = 0
        while (PacketPolicy.route(p, me) == Route.RELAY) {
            p = p.forwarded()
            hops++
        }
        assertEquals(SocketPacket.MAX_TTL, hops)
    }

    @Test
    fun ownPacketLoopingBackIsDropped() {
        assertEquals(Route.DROP_OWN, PacketPolicy.route(packet(sender = "dev_me", recipient = "dev_far"), me))
    }

    @Test
    fun packetWithoutSenderOrTypeIsInvalid() {
        assertEquals(Route.DROP_INVALID, PacketPolicy.route(packet(sender = ""), me))
        assertEquals(Route.DROP_INVALID, PacketPolicy.route(packet(type = ""), me))
    }

    @Test
    fun incomingMessageCannotOverwriteExistingId() {
        assertTrue(PacketPolicy.canStoreIncomingMessage(existingMessageExists = false))
        assertFalse(PacketPolicy.canStoreIncomingMessage(existingMessageExists = true))
    }

    @Test
    fun receiptOnlyAppliesToOurMessageInThatChat() {
        assertTrue(PacketPolicy.canApplyReceipt("dev_bob", false, "dev_bob", "READ"))
        assertTrue(PacketPolicy.canApplyReceipt("dev_bob", false, "dev_bob", "DELIVERED"))
        // Message sent to someone else
        assertFalse(PacketPolicy.canApplyReceipt("dev_carol", false, "dev_bob", "READ"))
        // Incoming message
        assertFalse(PacketPolicy.canApplyReceipt("dev_bob", true, "dev_bob", "READ"))
        // Unknown message
        assertFalse(PacketPolicy.canApplyReceipt(null, null, "dev_bob", "READ"))
        // Arbitrary status string
        assertFalse(PacketPolicy.canApplyReceipt("dev_bob", false, "dev_bob", "FAILED"))
    }

    @Test
    fun reactionOnlyAppliesInsideItsConversation() {
        assertTrue(PacketPolicy.canApplyReaction("dev_bob", "dev_bob", isGroupReaction = false))
        assertFalse(PacketPolicy.canApplyReaction("dev_carol", "dev_bob", isGroupReaction = false))
        assertTrue(PacketPolicy.canApplyReaction(PacketPolicy.GROUP_CHAT_ID, "dev_bob", isGroupReaction = true))
        assertFalse(PacketPolicy.canApplyReaction("dev_carol", "dev_bob", isGroupReaction = true))
        assertFalse(PacketPolicy.canApplyReaction(null, "dev_bob", isGroupReaction = false))
    }

    @Test
    fun keyExchangeIsTrustOnFirstUse() {
        assertEquals(KeyDecision.STORE, PacketPolicy.keyExchangeDecision(null, "KEY_A"))
        assertEquals(KeyDecision.STORE, PacketPolicy.keyExchangeDecision("", "KEY_A"))
        assertEquals(KeyDecision.STORE, PacketPolicy.keyExchangeDecision("KEY_A", "KEY_A"))
        assertEquals(KeyDecision.REJECT_CHANGED, PacketPolicy.keyExchangeDecision("KEY_A", "KEY_B"))
        assertEquals(KeyDecision.REJECT_BLANK, PacketPolicy.keyExchangeDecision(null, ""))
    }

    @Test
    fun messageIdRequiredForMessageScopedPackets() {
        listOf("CHAT_MESSAGE", "GROUP_CHAT", "RECEIPT", "REACTION", "GROUP_REACTION").forEach {
            assertTrue(it, PacketPolicy.requiresMessageId(it))
        }
        assertFalse(PacketPolicy.requiresMessageId("KEY_EXCHANGE"))
        assertFalse(PacketPolicy.requiresMessageId("TYPING"))
    }
}
