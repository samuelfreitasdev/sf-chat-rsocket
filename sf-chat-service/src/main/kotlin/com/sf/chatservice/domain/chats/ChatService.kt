package com.sf.chatservice.domain.chats

import com.sf.chatservice.domain.chats.repository.ChatRoom
import com.sf.chatservice.domain.chats.repository.JoinPolicy
import com.sf.chatservice.domain.chats.repository.UserChatsPort
import org.springframework.data.mongodb.core.ReactiveMongoTemplate
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.data.mongodb.core.query.Update
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.util.*

/** Decides who takes part in each chat. */
@Service
class ChatService(
    private val userChats: UserChatsPort,
    private val mongoTemplate: ReactiveMongoTemplate
) {

    fun create(username: String, policy: JoinPolicy): Mono<UUID> {
        val room = ChatRoom(id = UUID.randomUUID(), owner = username, policy = policy)
        return mongoTemplate.insert(room)
            .then(addMember(username, room.id))
            .thenReturn(room.id)
    }

    /** True when the user is in the chat, false when the request now waits for the owner. */
    fun join(username: String, chatId: UUID): Mono<Boolean> =
        isMember(username, chatId).flatMap { member ->
            if (member) Mono.just(true) else findRoom(chatId).flatMap { room -> enter(username, room) }
        }

    fun invite(inviter: String, chatId: UUID, invited: String): Mono<Boolean> =
        requireMember(inviter, chatId)
            .then(findRoom(chatId))
            .flatMap { room ->
                if (room.policy != JoinPolicy.INVITE) denied("this chat does not take invitations")
                else update(chatId, Update().addToSet("invited", invited))
            }

    fun joinRequests(username: String, chatId: UUID): Mono<Set<String>> =
        findOwnedRoom(username, chatId).map { it.pending }

    fun decideJoinRequest(owner: String, chatId: UUID, username: String, approve: Boolean): Mono<Boolean> =
        findOwnedRoom(owner, chatId).flatMap { room ->
            if (username !in room.pending) {
                denied("no join request from $username")
            } else {
                val added = if (approve) addMember(username, chatId) else Mono.just(true)
                added.then(update(chatId, Update().pull("pending", username)))
            }
        }

    fun setPolicy(username: String, chatId: UUID, policy: JoinPolicy): Mono<Boolean> =
        findOwnedRoom(username, chatId).flatMap { update(chatId, Update().set("policy", policy)) }

    /** The owner has to transfer the chat first, so that no chat is left without one. */
    fun leave(username: String, chatId: UUID): Mono<Boolean> =
        requireMember(username, chatId)
            // chats created before the join policies have no room, and so no owner
            .then(mongoTemplate.findById(chatId, ChatRoom::class.java).map { it.owner == username }.defaultIfEmpty(false))
            .flatMap { owner ->
                if (owner) denied("transfer the chat to another member before leaving") else drop(username, chatId)
            }

    /** Also revokes an invitation or a pending request. */
    fun remove(owner: String, chatId: UUID, username: String): Mono<Boolean> =
        findOwnedRoom(owner, chatId).flatMap {
            if (username == owner) denied("transfer the chat to another member before leaving")
            else drop(username, chatId)
        }

    fun transferOwnership(owner: String, chatId: UUID, newOwner: String): Mono<Boolean> =
        findOwnedRoom(owner, chatId)
            .then(requireMember(newOwner, chatId))
            .then(update(chatId, Update().set("owner", newOwner)))

    fun requireMember(username: String, chatId: UUID): Mono<Void> =
        isMember(username, chatId).flatMap { member ->
            if (member) Mono.empty() else denied("not a member of this chat")
        }

    private fun isMember(username: String, chatId: UUID): Mono<Boolean> =
        userChats.findUserChatRooms(Mono.just(username))
            .map { chatId in it }
            .defaultIfEmpty(false)

    private fun enter(username: String, room: ChatRoom): Mono<Boolean> = when {
        room.policy == JoinPolicy.OPEN -> addMember(username, room.id)
        room.policy == JoinPolicy.APPROVAL ->
            update(room.id, Update().addToSet("pending", username)).thenReturn(false)
        username in room.invited -> addMember(username, room.id)
        else -> denied("an invitation is required to join this chat")
    }

    private fun drop(username: String, chatId: UUID): Mono<Boolean> =
        userChats.removeUserFromChat(Mono.just(username), chatId)
            .then(update(chatId, Update().pull("invited", username).pull("pending", username)))

    private fun addMember(username: String, chatId: UUID) =
        userChats.insertUserOnChat(Mono.just(username), chatId)

    private fun findRoom(chatId: UUID): Mono<ChatRoom> =
        mongoTemplate.findById(chatId, ChatRoom::class.java)
            .switchIfEmpty(denied("chat not found"))

    private fun findOwnedRoom(username: String, chatId: UUID): Mono<ChatRoom> =
        findRoom(chatId).flatMap { room ->
            if (room.owner == username) Mono.just(room) else denied("only the owner of the chat can do this")
        }

    private fun update(chatId: UUID, update: Update): Mono<Boolean> =
        mongoTemplate.updateFirst(Query.query(Criteria.where("id").`is`(chatId)), update, ChatRoom::class.java)
            .thenReturn(true)

    private fun <T : Any> denied(reason: String): Mono<T> = Mono.error(ChatAccessException(reason))
}
