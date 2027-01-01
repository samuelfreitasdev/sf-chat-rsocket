package com.sf.chatservice.app

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean
import org.springframework.core.io.FileSystemResource

class DefaultConfigTest {

    // read from the source tree: on the test classpath the test application.yaml hides this one
    @Test
    fun `the default configuration starts the RSocket server on port 7000`() {
        val yaml = YamlPropertiesFactoryBean()
        yaml.setResources(FileSystemResource("src/main/resources/application.yaml"))

        assertThat(yaml.getObject()!!["spring.rsocket.server.port"]).isEqualTo(7000)
    }
}
