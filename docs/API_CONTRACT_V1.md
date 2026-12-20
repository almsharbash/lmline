# LM Line API contract (v1)

Status: design contract. These endpoints are not implemented or live yet. The Android demo must not call them until a backend implementing this contract is deployed.

## Protocol and conventions
- Base path: `/api/v1`; HTTPS only outside local development.
- JSON UTF-8. Timestamps are RFC 3339 UTC. IDs are opaque UUIDs.
- Authenticated requests use `Authorization: Bearer <access-token>`.
- Access tokens are short-lived; refresh tokens are rotated and revocable per device.
- Every mutating request accepts an `Idempotency-Key` to make retries safe.
- Errors use `{ "error": { "code": "...", "message": "...", "requestId": "..." } }`.
- Pagination uses opaque `nextCursor` values, never client-computed offsets.

## Authentication
| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/auth/otp/request` | Request a phone verification code; apply rate limits and abuse checks. |
| POST | `/auth/otp/verify` | Verify code and create a device session. |
| POST | `/auth/token/refresh` | Rotate refresh token and issue a new access token. |
| POST | `/auth/logout` | Revoke the current device session. |
| GET | `/sessions` | List active sessions for the account. |
| DELETE | `/sessions/{sessionId}` | Revoke a selected session. |

OTP responses must not reveal whether an arbitrary phone number already has an account. Verification attempts and requests must be throttled.

## Profile and contacts
| Method | Endpoint | Purpose |
|---|---|---|
| GET/PATCH | `/me` | Read or update the current profile. |
| GET | `/contacts` | List the user's permitted contacts. |
| POST | `/contacts/discovery` | Privacy-preserving contact discovery; raw address books must not be logged or retained. |
| POST | `/users/{userId}/block` | Block a user. |
| DELETE | `/users/{userId}/block` | Unblock a user. |
| POST | `/users/{userId}/report` | Submit an abuse report. |

## Conversations and messages
| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/conversations?cursor=...` | List conversations with cursor pagination. |
| POST | `/conversations` | Create or find a direct conversation, or create a group. |
| GET | `/conversations/{id}` | Read conversation metadata and membership. |
| PATCH | `/conversations/{id}` | Update group title, description or settings with role checks. |
| GET | `/conversations/{id}/messages?before=...` | Fetch message history. |
| POST | `/conversations/{id}/messages` | Submit a message with a client-generated UUID. |
| PATCH | `/messages/{id}` | Edit an eligible message; preserve an edit timestamp. |
| DELETE | `/messages/{id}` | Delete according to explicit delete-for-me/delete-for-everyone policy. |
| POST | `/messages/{id}/receipts` | Record delivered/read receipt. |
| POST | `/conversations/{id}/members` | Add members subject to group permissions. |
| DELETE | `/conversations/{id}/members/{userId}` | Remove a member. |

Message fields: `id`, `conversationId`, `senderId`, `clientMessageId`, `kind`, `ciphertext` (once E2EE is enabled), `createdAt`, optional `replyToId`, and server-managed edit/delete metadata. The server must enforce membership and authorization on every operation. Duplicate `clientMessageId` values from the same sender/conversation must return the original result rather than create duplicate messages.

## Realtime channel
Authenticated WebSocket: `/api/v1/realtime`. The server sends versioned events:
- `message.created`
- `message.updated`
- `message.deleted`
- `receipt.updated`
- `presence.updated`
- `typing.updated`
- `conversation.updated`

Each event includes `eventId`, `type`, `occurredAt`, and `data`. Clients acknowledge the highest contiguous event sequence they have durably processed. Reconnect must support replay from a cursor; clients deduplicate by `eventId`. Typing and presence are ephemeral and must expire automatically.

## Media
| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/media/upload-intents` | Request a short-lived upload URL and media metadata constraints. |
| POST | `/media/{id}/complete` | Confirm upload and finalize metadata. |
| GET | `/media/{id}/download` | Authorize and issue a short-lived download URL. |

Uploads must enforce size/type limits, authorization, malware scanning where practical, and expiring URLs. Media encryption and key distribution must be designed with E2EE before claiming that media is end-to-end encrypted.

## Security and operational requirements
- Validate access tokens, ownership, membership, and role permissions server-side.
- Rate-limit OTP, login, discovery, message, upload and report endpoints.
- Never log OTPs, bearer/refresh tokens, plaintext message content, private keys or raw contact books.
- Store refresh tokens hashed; revoke on logout, rotation reuse, password/account recovery events and user-requested session revocation.
- Use database migrations, backups with restore drills, health/readiness endpoints and structured request IDs.
- E2EE is a separate security milestone. Use a reviewed protocol/library with multi-device identity, prekey, rotation, revocation and recovery design; do not treat TLS as E2EE.
- Calls, stories, backups and search are intentionally not specified here yet; they require separate contracts before implementation.

## Acceptance criteria for the first real messaging milestone
1. Two separately installed devices can authenticate as distinct users.
2. User A sends a message; user B receives it over realtime and can retrieve it after restarting the app.
3. A network interruption causes safe retry without duplicate messages.
4. Unauthorized users cannot read a conversation or submit messages to it.
5. Delivery/read receipts are persisted and converge after reconnect.
6. Automated integration tests cover the above; demo/local messages are not counted as passing.
