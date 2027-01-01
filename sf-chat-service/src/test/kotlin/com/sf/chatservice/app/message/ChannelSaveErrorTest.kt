package com.sf.chatservice.app.message

import com.sf.chatservice.app.ChatBaseTest
import com.sf.chatservice.domain.chats.api.ChatCreatedResponse
import com.sf.chatservice.domain.message.api.Message
import com.sf.chatservice.domain.message.repository.MessageRepository
import com.sf.chatservice.domain.message.repository.model.MessageDocument
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.`when`
import org.reactivestreams.Publisher
import org.springframework.test.context.bean.override.mockito.MockitoBean
import reactor.core.publisher.Flux
import reactor.test.StepVerifier
import java.time.Duration

class ChannelSaveErrorTest : ChatBaseTest() {

    @MockitoBean
    private lateinit var messageRepository: MessageRepository

    @Test
    fun `chat-channel tells the sender when a message is not stored`() {
        `when`(messageRepository.saveAll(any<Publisher<MessageDocument>>()))
            .thenAnswer {
                Flux.from(it.getArgument<Publisher<MessageDocument>>(0))
                    .flatMap { Flux.error<MessageDocument>(IllegalStateException("message not stored")) }
            }

        val chatId = requesterUser1!!
            .route("create-chat")
            .data("chat")
            .retrieveMono(ChatCreatedResponse::class.java)
            .block(Duration.ofSeconds(20))!!
            .chatId

        val channel = requesterUser1!!
            .route("chat-channel")
            .data(Flux.just(mapOf("content" to "hello", "chatRoomId" to chatId)))
            .retrieveFlux(Message::class.java)

        StepVerifier.create(channel)
            .expectErrorMatches { it.message == "message not stored" }
            .verify(Duration.ofSeconds(20))
    }
}
