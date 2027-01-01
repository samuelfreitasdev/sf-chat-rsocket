package com.sf.chatservice.domain.resuming

import org.bson.BsonTimestamp
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.Indexed
import org.springframework.data.mongodb.core.mapping.Document
import java.util.*

/**
 * Where a user's message stream continues from: after [resumeToken], the change stream token of the last delivered
 * message, or from [tokenTimestamp], the user's first connection, while nothing has been delivered.
 */
@Document(collection = "user_resume_tokens")
data class UserResumeTokenDocument(
    @Id val uuid: UUID,
    @Indexed(unique = true) val username: String,
    val tokenTimestamp: BsonTimestamp,
    val resumeToken: String? = null
)
