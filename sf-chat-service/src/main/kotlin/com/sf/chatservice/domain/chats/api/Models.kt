package com.sf.chatservice.domain.chats.api

import com.sf.chatservice.domain.chats.repository.JoinPolicy
import java.util.*

// API DATA CLASSES

data class ChatCreatedResponse(val chatId: UUID)
data class ChatRequest(val chatId: UUID)
data class JoinChatRequest(val chatId: UUID)
data class InviteRequest(val chatId: UUID, val username: String)
data class JoinDecisionRequest(val chatId: UUID, val username: String, val approve: Boolean)
data class MemberRequest(val chatId: UUID, val username: String)
data class JoinPolicyRequest(val chatId: UUID, val policy: JoinPolicy)
