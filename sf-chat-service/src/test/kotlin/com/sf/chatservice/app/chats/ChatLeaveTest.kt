package com.sf.chatservice.app.chats

import com.sf.chatservice.app.ChatBaseTest
import com.sf.chatservice.domain.chats.api.ChatCreatedResponse
import com.sf.chatservice.domain.message.api.Message
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.messaging.rsocket.RSocketRequester
import reactor.test.StepVerifier
import java.time.Duration
import java.util.*

class ChatLeaveTest : ChatBaseTest() {

    private val timeout = Duration.ofSeconds(10)

    private fun createChat(policy: String = "OPEN"): UUID = requesterUser1!!
        .route("create-chat")
        .data(policy)
        .retrieveMono(ChatCreatedResponse::class.java)
        .block(timeout)!!
        .chatId

    private fun RSocketRequester.call(route: String, data: Map<String, Any>): Boolean = route(route)
        .data(data)
        .retrieveMono(Boolean::class.java)
        .block(timeout)!!

    private fun join(chatId: UUID) = requesterUser2!!.call("join-chat", mapOf("chatId" to chatId))

    private fun RSocketRequester.send(chatId: UUID, content: String) = route("send-message")
        .data(mapOf("content" to content, "chatRoomId" to chatId))
        .retrieveMono(Message::class.java)
        .block(timeout)!!

    private fun user(chatId: UUID, username: String) = mapOf("chatId" to chatId, "username" to username)

    @Test
    fun `a member can leave`() {
        val chatId = createChat()
        join(chatId)

        requesterUser2!!.call("leave-chat", mapOf("chatId" to chatId))

        assertThatThrownBy { requesterUser2!!.send(chatId, "hello") }.hasMessageContaining("not a member")
        assertThatThrownBy { requesterUser2!!.call("leave-chat", mapOf("chatId" to chatId)) }
            .hasMessageContaining("not a member")
    }

    @Test
    fun `the owner cannot leave before transferring the chat`() {
        val chatId = createChat()
        join(chatId)
        assertThatThrownBy { requesterUser1!!.call("leave-chat", mapOf("chatId" to chatId)) }
            .hasMessageContaining("transfer")

        assertThatThrownBy { requesterUser2!!.call("transfer-ownership", user(chatId, "user2")) }
            .hasMessageContaining("owner")
        assertThatThrownBy { requesterUser1!!.call("transfer-ownership", user(chatId, "nobody")) }
            .hasMessageContaining("not a member")
        requesterUser1!!.call("transfer-ownership", user(chatId, "user2"))

        requesterUser1!!.call("leave-chat", mapOf("chatId" to chatId))
        requesterUser2!!.call("set-join-policy", mapOf("chatId" to chatId, "policy" to "INVITE"))
    }

    @Test
    fun `only the owner removes a member, who then needs a new invitation`() {
        val chatId = createChat("INVITE")
        requesterUser1!!.call("invite-to-chat", user(chatId, "user2"))
        join(chatId)
        assertThatThrownBy { requesterUser2!!.call("remove-from-chat", user(chatId, "user1")) }
            .hasMessageContaining("owner")
        assertThatThrownBy { requesterUser1!!.call("remove-from-chat", user(chatId, "user1")) }
            .hasMessageContaining("transfer")

        requesterUser1!!.call("remove-from-chat", user(chatId, "user2"))

        assertThatThrownBy { requesterUser2!!.send(chatId, "hello") }.hasMessageContaining("not a member")
        assertThatThrownBy { join(chatId) }.hasMessageContaining("invitation")
    }

    @Test
    fun `a removed member stops receiving on an open stream`() {
        val chatId = createChat()
        val other = createChat()
        join(chatId)
        requesterUser2!!.call("join-chat", mapOf("chatId" to other))

        val stream = requesterUser2!!.route("messages-stream").retrieveFlux(Message::class.java)

        StepVerifier.create(stream)
            .thenAwait(Duration.ofSeconds(1))
            .then { requesterUser1!!.send(chatId, "before") }
            .expectNextMatches { it.content == "before" }
            .then {
                requesterUser1!!.call("remove-from-chat", user(chatId, "user2"))
                requesterUser1!!.send(chatId, "after removal")
                requesterUser1!!.send(other, "still there")
            }
            .expectNextMatches { it.content == "still there" }
            .thenCancel()
            .verify(timeout)
    }
}
