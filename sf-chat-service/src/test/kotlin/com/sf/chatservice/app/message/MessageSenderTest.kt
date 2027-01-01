package com.sf.chatservice.app.message

import com.sf.chatservice.app.ChatBaseTest
import com.sf.chatservice.domain.chats.api.ChatCreatedResponse
import com.sf.chatservice.domain.message.api.Message
import com.sf.chatservice.domain.message.repository.MessageRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Duration
import java.util.*

class MessageSenderTest : ChatBaseTest() {

    @Autowired
    private lateinit var messageRepository: MessageRepository

    private val timeout = Duration.ofSeconds(10)

    private fun spoofedMessage(chatId: UUID) =
        mapOf("usernameFrom" to "user2", "content" to "hello", "chatRoomId" to chatId)

    private fun createChat() = requesterUser1!!
        .route("create-chat")
        .data("chat")
        .retrieveMono(ChatCreatedResponse::class.java)
        .block(timeout)!!
        .chatId

    @Test
    fun `send-message takes the sender from the token`() {
        val message = requesterUser1!!
            .route("send-message")
            .data(spoofedMessage(createChat()))
            .retrieveMono(Message::class.java)
            .block(timeout)!!

        assertThat(message.usernameFrom).isEqualTo("user1")
    }

    @Test
    fun `chat-channel takes the sender from the token`() {
        val chatId = createChat()

        val channel = requesterUser1!!
            .route("chat-channel")
            .data(Flux.just(spoofedMessage(chatId)))
            .retrieveFlux(Message::class.java)
            .subscribe()

        val stored = Mono.defer { messageRepository.findAll().filter { it.chatRoomId == chatId }.next() }
            .repeatWhenEmpty { attempts -> attempts.delayElements(Duration.ofMillis(100)) }
            .block(timeout)!!
        channel.dispose()

        assertThat(stored.usernameFrom).isEqualTo("user1")
    }
}
