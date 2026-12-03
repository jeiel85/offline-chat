package io.github.jeiel85.offlinechat.network

/**
 * Pure decisions about what to do with a packet received from the local network.
 * Packets come from any device on the same Wi-Fi, so nothing in them is trusted by default.
 */
object PacketPolicy {
    const val GROUP_CHAT_ID = "group_chat"

    enum class Route { DELIVER_LOCAL, RELAY, DROP_INVALID, DROP_OWN, DROP_TTL_EXPIRED }

    /**
     * @param localIds every id that addresses this device: the persistent device id and the id
     *   peers derive from our NSD service name when they discover us.
     */
    fun route(packet: SocketPacket, localIds: Set<String>): Route {
        if (packet.type.isBlank() || packet.senderId.isBlank()) return Route.DROP_INVALID
        // Our own packet came back through a relay loop.
        if (packet.senderId in localIds) return Route.DROP_OWN
        val recipient = packet.recipientId
        // Group packets are addressed to the room, not to a device, so they are never relayed.
        if (recipient.isEmpty() || recipient in localIds || recipient == GROUP_CHAT_ID) return Route.DELIVER_LOCAL
        if (packet.ttl <= 0) return Route.DROP_TTL_EXPIRED
        return Route.RELAY
    }

    /** Chat and group packets must name a message so they cannot overwrite unrelated rows. */
    fun requiresMessageId(type: String): Boolean =
        type == "CHAT_MESSAGE" || type == "GROUP_CHAT" || type == "RECEIPT" ||
            type == "REACTION" || type == "GROUP_REACTION"

    /**
     * An incoming chat message may only be stored when its id is new. Otherwise a peer could
     * overwrite any stored message, including our own sent history in other chats, by reusing an id.
     */
    fun canStoreIncomingMessage(existingMessageExists: Boolean): Boolean = !existingMessageExists

    /** A delivery/read receipt may only change a message we sent into the chat with that sender. */
    fun canApplyReceipt(messageChatId: String?, messageIsIncoming: Boolean?, senderId: String, status: String): Boolean {
        if (messageChatId == null || messageIsIncoming == null) return false
        if (status != "DELIVERED" && status != "READ") return false
        return !messageIsIncoming && messageChatId == senderId
    }

    /** A reaction may only touch a message that belongs to the conversation it claims to be about. */
    fun canApplyReaction(messageChatId: String?, senderId: String, isGroupReaction: Boolean): Boolean {
        if (messageChatId == null) return false
        return if (isGroupReaction) messageChatId == GROUP_CHAT_ID else messageChatId == senderId
    }

    enum class KeyDecision { STORE, REJECT_BLANK, REJECT_CHANGED }

    /**
     * Trust-on-first-use for peer public keys. Identity keys are persistent on each device, so a
     * different key for a known peer id means either an impersonation attempt or a reinstalled
     * device; both require the user to delete the contact before a new key is accepted.
     */
    fun keyExchangeDecision(storedKeyPem: String?, receivedKeyPem: String): KeyDecision {
        if (receivedKeyPem.isBlank()) return KeyDecision.REJECT_BLANK
        if (!storedKeyPem.isNullOrBlank() && storedKeyPem != receivedKeyPem) return KeyDecision.REJECT_CHANGED
        return KeyDecision.STORE
    }
}
