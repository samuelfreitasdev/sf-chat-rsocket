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
| `create-chat` | creates a chat room, owned by the user |
| `join-chat` | joins a room, or asks to, following its join policy |
| `invite-to-chat` | a member invites someone to an invite only room |
| `get-join-requests` | the owner lists who waits for approval |
| `decide-join-request` | the owner approves or refuses a request |
| `set-join-policy` | the owner changes who may join |
| `leave-chat` | leaves a room |
| `remove-from-chat` | the owner removes a member or revokes an invitation |
| `transfer-ownership` | the owner hands the room to another member |
| `get-user-chats` | lists the user's rooms |
| `send-message` | saves one message |
| `messages-stream` | streams new messages from the user's rooms |
| `chat-channel` | two-way channel: send and receive on the same stream |

The service saves the change stream resume token of each delivered message, so the next connection continues after
it. Delivery is at least once: a client that drops may receive its last message again.

## Who may join a chat

The owner chooses a policy per chat, on creation or later with `set-join-policy`:

| Policy | Who gets in |
|---|---|
| `INVITE` (default) | who a member invited |
| `APPROVAL` | who the owner approved; `join-chat` answers `false` while the request waits |
| `OPEN` | anyone who has the chat id |

Only members can send to a chat or receive its messages. A member can leave; the owner has to transfer the chat first.
A removed member needs a new invitation or approval, but can join an `OPEN` chat again. Chats created before the join policies keep their members but
accept nobody new.

## Stack

Kotlin, Java 25, Spring Boot 4 (RSocket, Security, reactive MongoDB), Eureka, Testcontainers.

## Run

You need Docker and JDK 25.

1. Start MongoDB, Keycloak and the service discovery:

   ```bash
   docker compose up -d
   ```

   MongoDB starts as a single-node replica set, which change streams require.

2. Keycloak imports the `sf-chat` realm with the public client `sf-chat-cli`. In its console
   (<http://localhost:8081>, `admin` / `admin`, local development only) add a user to that realm with username, first
   name, last name, email and a non-temporary password.

3. Start the chat service:

   ```bash
   cd sf-chat-service
   SPRING_RSOCKET_SERVER_PORT=7000 ./gradlew bootRun
   ```

   The variable is needed because `application.yaml` sets no RSocket port.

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
| `create-chat` | request/response | `INVITE`, `APPROVAL` or `OPEN` | `{"chatId": "<uuid>"}` |
| `join-chat` | request/response | `{"chatId": "<uuid>"}` | `true`, or `false` while waiting for approval |
| `invite-to-chat` | request/response | `{"chatId": "<uuid>", "username": "<name>"}` | `true` |
| `get-join-requests` | request/response | `{"chatId": "<uuid>"}` | `["<name>"]` |
| `decide-join-request` | request/response | `{"chatId": "<uuid>", "username": "<name>", "approve": true}` | `true` |
| `set-join-policy` | request/response | `{"chatId": "<uuid>", "policy": "OPEN"}` | `true` |
| `leave-chat` | request/response | `{"chatId": "<uuid>"}` | `true` |
| `remove-from-chat` | request/response | `{"chatId": "<uuid>", "username": "<name>"}` | `true` |
| `transfer-ownership` | request/response | `{"chatId": "<uuid>", "username": "<name>"}` | `true` |
| `get-user-chats` | request/response | none | `["<uuid>"]` |
| `send-message` | request/response | message | stored message |
| `messages-stream` | request/stream | none | stream of messages |
| `chat-channel` | channel | stream of messages | stream of messages |

A message is `{"content": "hello", "chatRoomId": "<uuid>"}`. A stored message also has `time` and `usernameFrom`, taken from the
token.

## Test

The tests start MongoDB and Keycloak with Testcontainers, so Docker must be running.

```bash
cd sf-chat-service && ./gradlew test
```

## Known limitations

- There is no ban list: someone removed from an `OPEN` chat can join it again.
- The compose file uses development credentials and no TLS.

See the [open issues](https://github.com/samuelfreitasdev/sf-chat-rsocket/issues) for the rest.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) and [SECURITY.md](SECURITY.md).
