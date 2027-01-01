package com.sf.chatservice.app

import com.sf.chatservice.keycloak.KeycloakBootstrapHelper
import dasniko.testcontainers.keycloak.KeycloakContainer
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.springframework.test.context.DynamicPropertyRegistrar
import org.springframework.test.context.DynamicPropertyRegistry
import org.testcontainers.mongodb.MongoDBContainer


/**
 * The containers start once per test JVM and are shared by every Spring context; Testcontainers removes them when the
 * JVM exits. Starting them per test class was most of the test time.
 */
@TestConfiguration(proxyBeanMethods = false)
class ContainersConfig {

    @Bean
    fun keycloakRegistrar(keycloak: KeycloakContainer): DynamicPropertyRegistrar {
        val uri = "${keycloak.authServerUrl}/realms/${KeycloakBootstrapHelper.DEFAULT_REALM_NAME}"
        return DynamicPropertyRegistrar { registry: DynamicPropertyRegistry ->
            registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri") { uri }
        }
    }

    // no destroy method: closing one context must not stop a container the others use
    @Bean(destroyMethod = "")
    fun keycloak(): KeycloakContainer = SharedContainers.keycloak

    @Bean
    fun keycloakBootstrapHelper(): KeycloakBootstrapHelper = SharedContainers.keycloakHelper

    @Bean(destroyMethod = "")
    @ServiceConnection
    fun mongodb(): MongoDBContainer = SharedContainers.mongodb

    private object SharedContainers {
        private const val KEYCLOAK_IMAGE = "quay.io/keycloak/keycloak:26.8.4"
        private const val MONGODB_IMAGE = "mongo:9.0.9"

        val keycloak: KeycloakContainer by lazy { KeycloakContainer(KEYCLOAK_IMAGE).apply { start() } }

        // creates the realm and the client, so it must also happen only once
        val keycloakHelper: KeycloakBootstrapHelper by lazy { KeycloakBootstrapHelper(keycloak) }

        val mongodb: MongoDBContainer by lazy {
            MongoDBContainer(MONGODB_IMAGE).withReplicaSet().apply { start() }
        }
    }

}
