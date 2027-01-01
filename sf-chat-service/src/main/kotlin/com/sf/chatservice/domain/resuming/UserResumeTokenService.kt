package com.sf.chatservice.domain.resuming

import io.github.oshai.kotlinlogging.KotlinLogging
import org.bson.BsonDocument
import org.bson.BsonTimestamp
import org.bson.BsonValue
import org.springframework.data.mongodb.core.ReactiveMongoTemplate
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.data.mongodb.core.query.Update
import org.springframework.stereotype.Component
import reactor.core.publisher.Mono
import java.time.Clock
import java.util.*

private val logger = KotlinLogging.logger {}

@Component
class UserResumeTokenService(
    private val userResumeTokenRepository: UserResumeTokenRepository,
    private val mongoTemplate: ReactiveMongoTemplate,
    private val clock: Clock
) {

    /** The stored resume point of the user. The first call stores the current time as the starting point. */
    fun getResumePointFor(username: String): Mono<UserResumeTokenDocument> =
        upsert(username, newDocumentDefaults())
            .then(Mono.defer { userResumeTokenRepository.findByUsername(username) })

    fun saveResumeToken(username: String, resumeToken: BsonValue): Mono<Void> =
        upsert(username, newDocumentDefaults().set("resumeToken", (resumeToken as BsonDocument).toJson()))
            .then()
            .onErrorResume { error ->
                logger.error(error) { "User $username resume token not saved" }
                Mono.empty()
            }

    fun deleteTokenFor(usernameMono: Mono<String>): Mono<Boolean> {
        return usernameMono
            .flatMap(userResumeTokenRepository::deleteByUsername)
            .map { true }
            .doOnSuccess { logger.info { "User $it resume token deleted" } }
    }

    private fun newDocumentDefaults() = Update()
        .setOnInsert("_id", UUID.randomUUID())
        .setOnInsert("tokenTimestamp", BsonTimestamp(clock.instant().epochSecond.toInt(), 0))

    private fun upsert(username: String, update: Update) = mongoTemplate.upsert(
        Query.query(Criteria.where("username").`is`(username)),
        update,
        UserResumeTokenDocument::class.java
    )
}
