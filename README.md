# sf-chat-rsocket

A chat backend in Kotlin that talks [RSocket](https://rsocket.io) instead of plain HTTP. Messages are stored in MongoDB
and new ones are pushed to users through MongoDB change streams. Requests are authenticated with JWTs issued by Keycloak.

```mermaid
flowchart LR
    C[Client] -->|RSocket + JWT| S[sf-chat-service]
    K[Keycloak] -. issues tokens .-> C
    S -->|save messages| M[(MongoDB)]
    M -->|change stream| S
    S -. registers .-> E[Eureka service discovery]
```

## Routes

| Route | What it does |
|---|---|
| `create-chat` | creates a chat room and adds the user to it |
| `join-chat` | adds the user to an existing room |
| `get-user-chats` | lists the user's rooms |
| `send-message` | saves one message |
| `messages-stream` | streams new messages from the user's rooms |
| `chat-channel` | two-way channel: send and receive on the same stream |

The service saves the change stream resume token of each delivered message, so the next connection continues after
it. Delivery is at least once: a client that drops may receive its last message again.

## Stack

Kotlin, Java 25, Spring Boot 4 (RSocket, Security, reactive MongoDB), Eureka, Testcontainers.

## Run

```bash
docker compose up -d
```

MongoDB starts as a single-node replica set, which change streams require.

```bash
cd sf-chat-service && ./gradlew bootRun
```

Before using it:

- Create a `sf-chat` realm in Keycloak (port 8081) and check that `issuer-uri` in `application.yaml` matches the URL
  your Keycloak version exposes.

## Test

The tests start MongoDB and Keycloak with Testcontainers, so Docker must be running.

```bash
cd sf-chat-service && ./gradlew test
```
