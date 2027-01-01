package com.sf.chatservice.domain.chats.repository

import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Repository
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.util.*
import java.util.concurrent.ConcurrentHashMap

private val logger = KotlinLogging.logger {}

@Profile("test")
@Repository
class InMemoryUserChatsRepository(
    private val userChats: ConcurrentHashMap<String, Set<UUID>> = ConcurrentHashMap<String, Set<UUID>>()
) : UserChatsPort {

    override fun insertUserOnChat(username: Mono<String>, chatId: UUID): Mono<Boolean> {
        return username
            .mapNotNull { userChats.merge(it, setOf(chatId)) { current, added -> current + added } }
            .doOnNext { logger.info { "[$it] user added to chat $chatId" } }
            .map { true }
    }

    override fun removeUserFromChat(username: Mono<String>, chatId: UUID): Mono<Boolean> {
        return username
            .doOnNext { userChats.computeIfPresent(it) { _, chats -> chats - chatId } }
            .map { true }
    }

    override fun findUserChatRooms(username: Mono<String>): Mono<Set<UUID>> {
        return username
            .mapNotNull { userChats[it] }
    }

    override fun clear(): Flux<UserChats> {
        userChats.clear()
        return Flux.empty()
    }

}