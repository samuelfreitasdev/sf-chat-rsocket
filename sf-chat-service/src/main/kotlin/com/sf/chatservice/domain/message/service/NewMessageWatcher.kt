package com.sf.chatservice.domain.message.service

import com.mongodb.client.model.changestream.OperationType
import com.sf.chatservice.domain.message.api.Message
import com.sf.chatservice.domain.message.repository.model.MessageDocument
import com.sf.chatservice.domain.resuming.UserResumeTokenService
import io.github.oshai.kotlinlogging.KotlinLogging
import org.bson.BsonDocument
import org.bson.BsonValue
import org.springframework.data.mongodb.core.ChangeStreamEvent
import org.springframework.data.mongodb.core.ReactiveMongoTemplate
import org.springframework.stereotype.Component
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.util.*
import java.util.concurrent.atomic.AtomicReference

private val logger = KotlinLogging.logger {}

@Component
class NewMessageWatcher(
    private val resumeTokenService: UserResumeTokenService, private val reactiveMongoTemplate: ReactiveMongoTemplate
) {

    fun newMessagesForChats(chats: Mono<Set<UUID>>, usernameMono: Mono<String>): Flux<Message> {
        return usernameMono.flatMapMany { username ->
            val lastDelivered = AtomicReference<BsonValue>()

            changeStream(username, chats)
                // the token is saved after its message is handed over, so a failure repeats it instead of losing it
                .concatMap { event ->
                    Mono.just(Message.from(event.body!!))
                        .doOnNext { lastDelivered.set(event.resumeToken) }
                        .concatWith(resumeTokenService.saveResumeToken(username, event.resumeToken!!).then(Mono.empty()))
                }
                // a cancel can arrive before the save above has started
                .doOnCancel {
                    lastDelivered.get()?.let { resumeTokenService.saveResumeToken(username, it).subscribe() }
                }
        }
    }

    private fun changeStream(username: String, chats: Mono<Set<UUID>>): Flux<ChangeStreamEvent<MessageDocument>> {
        return resumeTokenService.getResumePointFor(username)
            .flatMapMany { point ->
                val stream = reactiveMongoTemplate
                    .changeStream(MessageDocument::class.java)
                    .watchCollection("messages")

                val resumed = point.resumeToken
                    ?.let { stream.resumeAfter(BsonDocument.parse(it)) }
                    ?: stream.resumeAt(point.tokenTimestamp)

                resumed.listen()
            }
            .filter { it.operationType == OperationType.INSERT }
            .filter { event -> event.body?.isNotFromUser(username) == true }
            .filterWhen { event -> chats.map { it.contains(event.body!!.chatRoomId) } }
            .doOnNext { logger.info { "New message for $username: ${it.body}" } }
    }

}
