package com.sf.chatservice.domain.message

import com.sf.chatservice.common.JwtUtil
import com.sf.chatservice.domain.chats.ChatService
import com.sf.chatservice.domain.chats.repository.UserChatsPort
import com.sf.chatservice.domain.message.api.InputMessage
import com.sf.chatservice.domain.message.api.Message
import com.sf.chatservice.domain.message.repository.MessageRepository
import com.sf.chatservice.domain.message.service.NewMessageWatcher
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.messaging.handler.annotation.MessageMapping
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.stereotype.Controller
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Clock

private val logger = KotlinLogging.logger {}

@Controller
class MessageController(
    private val clock: Clock,
    private val userChatsPort: UserChatsPort,
    private val chatService: ChatService,
    private val messageRepository: MessageRepository,
    private val messageWatcher: NewMessageWatcher
) {

    @MessageMapping("chat-channel")
    fun handleMessage(
        incomingMessages: Flux<InputMessage>,
        @AuthenticationPrincipal jwtMono: Mono<Jwt>
    ): Flux<Message> {
        val userNameMono = jwtMono.map(JwtUtil::extractUserName)
        val messages = userNameMono.flatMapMany { username ->
            incomingMessages.concatMap { message ->
                chatService.requireMember(username, message.chatRoomId)
                    .then(Mono.fromSupplier { message.toMessageDocument(username, clock) })
            }
        }

        val saveFailures = messageRepository.saveAll(messages)
            .then(Mono.empty<Message>())

        val userChats = userChatsPort.findUserChatRooms(userNameMono)
        val newMessages = messageWatcher.newMessagesForChats(userChats, userNameMono)
            .doOnNext { logger.info { "New messages for user $it" } }

        // merged so that a failure to store ends the channel with an error the sender receives
        return Flux.merge(saveFailures, newMessages)
            .doOnError { logger.error(it) { "Error in chat channel" } }
    }

    @MessageMapping("send-message")
    fun handle(inputMessage: InputMessage, @AuthenticationPrincipal jwtMono: Mono<Jwt>): Mono<Message> {
        return jwtMono.map(JwtUtil::extractUserName)
            .flatMap { username ->
                chatService.requireMember(username, inputMessage.chatRoomId)
                    .then(Mono.fromSupplier { inputMessage.toMessageDocument(username, clock) })
            }
            .flatMap(messageRepository::save)
            .map(Message::from)
    }

    @MessageMapping("messages-stream")
    fun messagesStream(@AuthenticationPrincipal jwtMono: Mono<Jwt>): Flux<Message> {
        val userNameMono = jwtMono.map(JwtUtil::extractUserName)
        val userChats = userChatsPort.findUserChatRooms(userNameMono)

        return messageWatcher.newMessagesForChats(userChats, userNameMono)
            .doOnNext { logger.info { "New messages for user $it" } }
            .doOnError { logger.error(it) { "Error while fetching messages for user $it" } }
    }

}