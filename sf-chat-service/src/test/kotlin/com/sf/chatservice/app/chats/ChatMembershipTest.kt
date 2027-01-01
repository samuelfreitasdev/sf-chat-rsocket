package com.sf.chatservice.app.chats

import com.sf.chatservice.app.ChatBaseTest
import com.sf.chatservice.domain.chats.api.ChatCreatedResponse
import com.sf.chatservice.domain.message.api.Message
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.core.ParameterizedTypeReference
import org.springframework.messaging.rsocket.RSocketRequester
import reactor.core.publisher.Flux
import reactor.test.StepVerifier
import java.time.Duration
import java.util.*

class ChatMembershipTest : ChatBaseTest() {

    private val timeout = Duration.ofSeconds(10)

    private fun createChat(policy: String): UUID = requesterUser1!!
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

    private fun sendAsUser2(chatId: UUID) = requesterUser2!!
        .route("send-message")
        .data(mapOf("content" to "hello", "chatRoomId" to chatId))
        .retrieveMono(Message::class.java)
        .block(timeout)!!

    @Test
    fun `someone outside the chat cannot send to it`() {
        val chatId = createChat("INVITE")

        assertThatThrownBy { sendAsUser2(chatId) }.hasMessageContaining("not a member")

        val channel = requesterUser2!!
            .route("chat-channel")
            .data(Flux.just(mapOf("content" to "hello", "chatRoomId" to chatId)))
            .retrieveFlux(Message::class.java)
        StepVerifier.create(channel)
            .expectErrorMatches { it.message!!.contains("not a member") }
            .verify(timeout)
    }

    @Test
    fun `an invite only chat accepts who a member invited`() {
        val chatId = createChat("INVITE")
        assertThatThrownBy { join(chatId) }.hasMessageContaining("invitation")
        assertThatThrownBy {
            requesterUser2!!.call("invite-to-chat", mapOf("chatId" to chatId, "username" to "user2"))
        }.hasMessageContaining("not a member")

        requesterUser1!!.call("invite-to-chat", mapOf("chatId" to chatId, "username" to "user2"))

        assertThat(join(chatId)).isTrue()
        assertThat(sendAsUser2(chatId).usernameFrom).isEqualTo("user2")
    }

    @Test
    fun `an approval chat waits for the owner`() {
        val chatId = createChat("APPROVAL")

        assertThat(join(chatId)).isFalse()
        assertThatThrownBy { sendAsUser2(chatId) }.hasMessageContaining("not a member")

        val pending = requesterUser1!!
            .route("get-join-requests")
            .data(mapOf("chatId" to chatId))
            .retrieveMono(object : ParameterizedTypeReference<Set<String>>() {})
            .block(timeout)
        assertThat(pending).containsExactly("user2")

        val decision = mapOf("chatId" to chatId, "username" to "user2", "approve" to true)
        assertThatThrownBy { requesterUser2!!.call("decide-join-request", decision) }
            .hasMessageContaining("owner")
        requesterUser1!!.call("decide-join-request", decision)

        assertThat(join(chatId)).isTrue()
        assertThat(sendAsUser2(chatId).usernameFrom).isEqualTo("user2")
    }

    @Test
    fun `the owner can open a chat to anyone with its id`() {
        val chatId = createChat("INVITE")
        val open = mapOf("chatId" to chatId, "policy" to "OPEN")
        assertThatThrownBy { requesterUser2!!.call("set-join-policy", open) }.hasMessageContaining("owner")

        requesterUser1!!.call("set-join-policy", open)

        assertThat(join(chatId)).isTrue()
    }

    @Test
    fun `joining an unknown chat fails`() {
        assertThatThrownBy { join(UUID.randomUUID()) }.hasMessageContaining("chat not found")
    }
}
