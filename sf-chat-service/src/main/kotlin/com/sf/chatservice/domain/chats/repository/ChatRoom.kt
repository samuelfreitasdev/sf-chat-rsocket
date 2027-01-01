package com.sf.chatservice.domain.chats.repository

import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document
import java.util.*

/** Who may join a chat. The owner chooses it per chat. */
enum class JoinPolicy {
    /** Anyone who has the chat id. */
    OPEN,

    /** Who a member invited. */
    INVITE,

    /** Who the owner approved. */
    APPROVAL
}

@Document(collection = "chat_rooms")
data class ChatRoom(
    @Id val id: UUID,
    val owner: String,
    val policy: JoinPolicy,
    val invited: Set<String> = emptySet(),
    val pending: Set<String> = emptySet()
)
