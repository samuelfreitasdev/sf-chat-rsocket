package com.sf.chatservice.app

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles

@SpringBootTest
@ActiveProfiles("test")
@Import(ContainersConfig::class)
class SfChatServiceApplicationTests {

    @Test
    fun contextLoads() {
    }

}
