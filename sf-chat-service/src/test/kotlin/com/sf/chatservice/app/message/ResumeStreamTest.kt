package com.sf.chatservice.app.message

import com.sf.chatservice.app.ChatBaseTest
import com.sf.chatservice.domain.message.repository.MessageRepository
import com.sf.chatservice.domain.message.repository.model.MessageDocument
import com.sf.chatservice.domain.message.service.NewMessageWatcher
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import reactor.core.publisher.Mono
import reactor.test.StepVerifier
import java.time.Duration
import java.time.Instant
import java.util.*

class ResumeStreamTest : ChatBaseTest() {

    @Autowired
    private lateinit var watcher: NewMessageWatcher

    @Autowired
    private lateinit var messageRepository: MessageRepository

    private lateinit var chatId: UUID
    private val pause = Duration.ofSeconds(1)
    private val timeout = Duration.ofSeconds(20)

    @BeforeEach
    fun newChat() {
        chatId = UUID.randomUUID()
    }

    private fun stream(username: String) =
        watcher.newMessagesForChats(Mono.just(setOf(chatId)), Mono.just(username))

    private fun send(content: String) {
        messageRepository.save(MessageDocument("sender", content, chatId, Instant.now())).block()
    }

    @Test
    fun `resumes after the last delivered message even without a cancel`() {
        val username = "reader-${UUID.randomUUID()}"

        // requests a single message and never cancels, like a client that stopped abruptly
        val stalled = StepVerifier.create(stream(username), 1)
            .thenAwait(pause)
            .then { send("first") }
            .expectNextMatches { it.content == "first" }
            .thenAwait(pause)
            .then {
                send("second")
                Thread.sleep(pause.toMillis()) // the resume point must not depend on the current second
                StepVerifier.create(stream(username))
                    .expectNextMatches { it.content == "second" }
                    .thenCancel()
                    .verify(timeout)
            }
            .thenCancel()

        stalled.verify(timeout)
    }

    @Test
    fun `does not repeat a delivered message after a quick reconnect`() {
        val username = "reader-${UUID.randomUUID()}"

        StepVerifier.create(stream(username))
            .thenAwait(pause)
            .then { send("delivered") }
            .expectNextMatches { it.content == "delivered" }
            .thenCancel()
            .verify(timeout)
        Thread.sleep(200) // the token is saved in the background after a cancel

        StepVerifier.create(stream(username))
            .thenAwait(pause)
            .then { send("next") }
            .expectNextMatches { it.content == "next" }
            .thenCancel()
            .verify(timeout)
    }

    @Test
    fun `delivers what was sent while the user was away`() {
        val username = "reader-${UUID.randomUUID()}"

        StepVerifier.create(stream(username))
            .thenAwait(pause)
            .thenCancel()
            .verify(timeout)

        send("while away")

        StepVerifier.create(stream(username))
            .expectNextMatches { it.content == "while away" }
            .thenCancel()
            .verify(timeout)
    }
}
