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

When a stream is cancelled, the service saves a resume timestamp so the next connection continues from there.

## Stack

Kotlin, Java 21, Spring Boot 3.4 (RSocket, Security, reactive MongoDB), Eureka, Testcontainers.

## Run

```bash
docker compose up -d
```

```bash
cd sf-chat-service && ./gradlew bootRun
```

Before using it:

- Change streams need MongoDB running as a replica set, which `docker-compose.yml` does not configure yet.
- Create a `sf-chat` realm in Keycloak (port 8081) and check that `issuer-uri` in `application.yaml` matches the URL
  your Keycloak version exposes.

## Test

The tests start MongoDB and Keycloak with Testcontainers, so Docker must be running.

```bash
cd sf-chat-service && ./gradlew test
```
