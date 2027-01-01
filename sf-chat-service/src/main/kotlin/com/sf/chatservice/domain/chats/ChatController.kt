package com.sf.chatservice.domain.chats

import com.sf.chatservice.common.JwtUtil
import com.sf.chatservice.domain.chats.api.ChatCreatedResponse
import com.sf.chatservice.domain.chats.api.ChatRequest
import com.sf.chatservice.domain.chats.api.InviteRequest
import com.sf.chatservice.domain.chats.api.JoinChatRequest
import com.sf.chatservice.domain.chats.api.JoinDecisionRequest
import com.sf.chatservice.domain.chats.api.JoinPolicyRequest
import com.sf.chatservice.domain.chats.api.MemberRequest
import com.sf.chatservice.domain.chats.repository.JoinPolicy
import com.sf.chatservice.domain.chats.repository.UserChatsPort
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.messaging.handler.annotation.MessageMapping
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.stereotype.Controller
import reactor.core.publisher.Mono
import java.util.*

private val logger = KotlinLogging.logger {}

@Controller
class ChatController(
    private val chatService: ChatService,
    private val userChatsRepository: UserChatsPort
) {

    @MessageMapping("create-chat")
    fun createChat(policy: String?, @AuthenticationPrincipal jwtMono: Mono<Jwt>): Mono<ChatCreatedResponse> {
        logger.info { "Creating new chat" }
        // any other payload, which earlier clients send, means the most restrictive default
        val joinPolicy = JoinPolicy.entries.find { it.name == policy?.trim('"') } ?: JoinPolicy.INVITE

        return jwtUsername(jwtMono)
            .flatMap { chatService.create(it, joinPolicy) }
            .map { ChatCreatedResponse(it) }
    }

    @MessageMapping("join-chat")
    fun joinChat(request: JoinChatRequest, @AuthenticationPrincipal jwtMono: Mono<Jwt>): Mono<Boolean> =
        jwtUsername(jwtMono).flatMap { chatService.join(it, request.chatId) }

    @MessageMapping("invite-to-chat")
    fun invite(request: InviteRequest, @AuthenticationPrincipal jwtMono: Mono<Jwt>): Mono<Boolean> =
        jwtUsername(jwtMono).flatMap { chatService.invite(it, request.chatId, request.username) }

    @MessageMapping("get-join-requests")
    fun joinRequests(request: ChatRequest, @AuthenticationPrincipal jwtMono: Mono<Jwt>): Mono<Set<String>> =
        jwtUsername(jwtMono).flatMap { chatService.joinRequests(it, request.chatId) }

    @MessageMapping("decide-join-request")
    fun decideJoinRequest(request: JoinDecisionRequest, @AuthenticationPrincipal jwtMono: Mono<Jwt>): Mono<Boolean> =
        jwtUsername(jwtMono)
            .flatMap { chatService.decideJoinRequest(it, request.chatId, request.username, request.approve) }

    @MessageMapping("set-join-policy")
    fun setJoinPolicy(request: JoinPolicyRequest, @AuthenticationPrincipal jwtMono: Mono<Jwt>): Mono<Boolean> =
        jwtUsername(jwtMono).flatMap { chatService.setPolicy(it, request.chatId, request.policy) }

    @MessageMapping("leave-chat")
    fun leave(request: ChatRequest, @AuthenticationPrincipal jwtMono: Mono<Jwt>): Mono<Boolean> =
        jwtUsername(jwtMono).flatMap { chatService.leave(it, request.chatId) }

    @MessageMapping("remove-from-chat")
    fun remove(request: MemberRequest, @AuthenticationPrincipal jwtMono: Mono<Jwt>): Mono<Boolean> =
        jwtUsername(jwtMono).flatMap { chatService.remove(it, request.chatId, request.username) }

    @MessageMapping("transfer-ownership")
    fun transferOwnership(request: MemberRequest, @AuthenticationPrincipal jwtMono: Mono<Jwt>): Mono<Boolean> =
        jwtUsername(jwtMono).flatMap { chatService.transferOwnership(it, request.chatId, request.username) }

    @MessageMapping("get-user-chats")
    fun getUserChats(@AuthenticationPrincipal jwtMono: Mono<Jwt>): Mono<Set<UUID>> {
        val username = jwtUsername(jwtMono)
        return userChatsRepository.findUserChatRooms(username)
    }

    private fun jwtUsername(jwtMono: Mono<Jwt>) = jwtMono
        .map(JwtUtil::extractUserName)
}
