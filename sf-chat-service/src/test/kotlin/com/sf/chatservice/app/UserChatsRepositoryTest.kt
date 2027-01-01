package com.sf.chatservice.app

import com.sf.chatservice.domain.chats.repository.InMemoryUserChatsRepository
import com.sf.chatservice.domain.chats.repository.MongoChatsRepository
import com.sf.chatservice.domain.chats.repository.UserChatsPort
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.mongodb.core.ReactiveMongoTemplate
import reactor.core.publisher.Mono
import java.util.*

class UserChatsRepositoryTest : ChatBaseTest() {

    @Autowired
    private lateinit var mongoTemplate: ReactiveMongoTemplate

    @Test
    fun `mongo repository keeps every chat of a user`() {
        assertKeepsEveryChat(MongoChatsRepository(mongoTemplate))
    }

    @Test
    fun `in memory repository keeps every chat of a user`() {
        assertKeepsEveryChat(InMemoryUserChatsRepository())
    }

    private fun assertKeepsEveryChat(repository: UserChatsPort) {
        val username = Mono.just("user-${UUID.randomUUID()}")
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()

        repository.insertUserOnChat(username, first).block()
        repository.insertUserOnChat(username, second).block()
        repository.insertUserOnChat(username, second).block()

        assertThat(repository.findUserChatRooms(username).block()).containsExactlyInAnyOrder(first, second)
        repository.clear().blockLast()
    }
}
