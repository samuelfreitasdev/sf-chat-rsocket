# sf-chat-rsocket

[![CI](https://github.com/samuelfreitasdev/sf-chat-rsocket/actions/workflows/ci.yml/badge.svg)](https://github.com/samuelfreitasdev/sf-chat-rsocket/actions/workflows/ci.yml)

> **Proof of concept.** This project explores RSocket, MongoDB change streams and Keycloak together. It is not ready
> for production: see [Known limitations](#known-limitations).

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

Kotlin, Java 25, Spring Boot 4 (RSocket, Security, reactive MongoDB), Eureka, Testcontainers.

## Run

You need Docker and JDK 25.

1. Start MongoDB, Keycloak and the service discovery:

   ```bash
   docker compose up -d
   ```

   MongoDB starts as a single-node replica set, which change streams require.

2. In the Keycloak console (<http://localhost:8081>, `admin` / `admin`, local development only) create:
   - a realm named `sf-chat`;
   - a client `sf-chat-cli` with *Direct access grants* enabled and client authentication off;
   - a user with username, first name, last name, email and a non-temporary password.

3. Start the chat service:

   ```bash
   cd sf-chat-service
   SPRING_RSOCKET_SERVER_PORT=7000 \
   SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUERURI=http://localhost:8081/realms/sf-chat \
   ./gradlew bootRun
   ```

   Both variables are needed with the current `application.yaml`: it sets no RSocket port, and its issuer URL uses the
   old `/auth` path.

4. Get a token:

   ```bash
   curl -s http://localhost:8081/realms/sf-chat/protocol/openid-connect/token \
     -d grant_type=password -d client_id=sf-chat-cli -d username=YOUR_USER -d password=YOUR_PASSWORD
   ```

## Calling the routes

Connect over TCP to port 7000. Send the `access_token` as authentication metadata with the MIME type
`message/x.rsocket.authentication.bearer.v0`, and use the route name as routing metadata. Payloads are JSON.

| Route | Interaction | Request | Response |
|---|---|---|---|
| `create-chat` | request/response | any string | `{"chatId": "<uuid>"}` |
| `join-chat` | request/response | `{"chatId": "<uuid>"}` | `true` |
| `get-user-chats` | request/response | none | `["<uuid>"]` |
| `send-message` | request/response | message | stored message |
| `messages-stream` | request/stream | none | stream of messages |
| `chat-channel` | channel | stream of messages | stream of messages |

A message is `{"usernameFrom": "<you>", "content": "hello", "chatRoomId": "<uuid>"}`. A stored message also has `time`.

## Test

The tests start MongoDB and Keycloak with Testcontainers, so Docker must be running.

```bash
cd sf-chat-service && ./gradlew test
```

## Known limitations

- There is no authorization per chat: any authenticated user can join any chat and send to it
  ([#16](https://github.com/samuelfreitasdev/sf-chat-rsocket/issues/16)).
- The sender name is taken from the request ([#15](https://github.com/samuelfreitasdev/sf-chat-rsocket/issues/15)).
- The Keycloak realm is created by hand ([#20](https://github.com/samuelfreitasdev/sf-chat-rsocket/issues/20)).
- The compose file uses development credentials and no TLS.

See the [open issues](https://github.com/samuelfreitasdev/sf-chat-rsocket/issues) for the rest.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) and [SECURITY.md](SECURITY.md).
