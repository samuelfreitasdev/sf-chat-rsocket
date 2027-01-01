package com.sf.chatservice.domain.chats

/** The message reaches the RSocket client as the error of its request. */
class ChatAccessException(message: String) : RuntimeException(message)
