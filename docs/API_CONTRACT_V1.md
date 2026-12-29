# LM Line API contract (v1)

Status: evolving contract. Implemented endpoints are identified below; this API is not yet deployed for public use. The Android demo must not call it until a trusted production deployment is configured.

## Protocol and conventions
- Base path: `/api/v1`; HTTPS only outside local development.
- JSON UTF-8. Timestamps are RFC 3339 UTC. IDs are opaque UUIDs.
- Authenticated requests use `Authorization: Bearer <access-token>`.
- The backend issues HS256 access tokens using `JWT_SECRET`, which must be stored only in the server environment and must never be embedded in Android.
- Access tokens are short-lived (15 minutes); refresh tokens are random, stored hashed, rotated on refresh and revocable per device session.
- Mutating message requests use a client-generated UUID (`clientMessageId`) to make retries idempotent.
- Errors use `{ "error": { "code": "...", "message": "..." } }` in the current backend; request IDs and standardized error metadata remain planned.
- Cursor pagination remains planned; current conversation/message list limits are bounded but not cursor-based.

## Authentication
| Method | Endpoint | Status | Purpose |
|---|---|---|---|
| POST | `/auth/register` | Implemented | Create an account using email, a user-chosen username, password and display name. |
| POST | `/auth/login` | Implemented | Authenticate using email or username plus password. |
| POST | `/auth/refresh` | Implemented | Rotate the refresh token and issue a new access token for the same device session. |
| POST | `/auth/logout` | Implemented | Revoke the session associated with the supplied refresh token; access tokens for that session are rejected immediately. |
| POST | `/auth/otp/request` | Planned | Request a phone verification code with rate limits and abuse checks. |
| POST | `/auth/otp/verify` | Planned | Verify code and create a device session. |
| GET | `/sessions` | Planned | List active sessions for the account. |
| DELETE | `/sessions/{sessionId}` | Planned | Revoke a selected session. |
| POST | `/auth/recovery/request` | Planned | Begin account recovery through a verified email channel. |
| POST | `/auth/recovery/complete` | Planned | Complete account recovery and revoke affected sessions. |

Email/username and password authentication is implemented in the backend. Phone verification and account recovery are not implemented. Registration requires a valid email, a username of 3-24 letters/numbers/underscores, and a password of 10-128 characters. The backend does not yet implement production-grade abuse controls, email verification, password reset, or rate limiting; these are required before public launch.

## Profile and contacts
| Method | Endpoint | Status | Purpose |
|---|---|---|---|
| GET | `/me` | Implemented | Read the authenticated user's profile. |
| PATCH | `/me` | Implemented | Update `displayName` (max 60 chars) and/or `about` (max 280 chars). Unknown fields are rejected. |
| GET | `/contacts` | Planned | List the user's permitted contacts. |
| POST | `/contacts/discovery` | Planned | Privacy-preserving contact discovery; raw address books must not be logged or retained. |
| POST | `/users/{userId}/block` | Planned | Block a user. |
| DELETE | `/users/{userId}/block` | Planned | Unblock a user. |
| POST | `/users/{userId}/report` | Planned | Submit an abuse report. |

Profile endpoints only read or update an existing account identified by the verified token subject; they do not create or authenticate new accounts.

## Conversations and messages
| Method | Endpoint | Status | Purpose |
|---|---|---|---|
| GET | `/conversations` | Implemented | List up to 100 conversations for the current user. |
| POST | `/conversations` | Implemented | Create a direct or group conversation; other members must already have accounts. |
| GET | `/conversations/{id}` | Planned | Read conversation metadata and membership. |
| PATCH | `/conversations/{id}` | Planned | Update group title, description or settings with role checks. |
| GET | `/conversations/{id}/messages?limit=...` | Implemented | Fetch a bounded recent message history (maximum 100). |
| POST | `/conversations/{id}/messages` | Implemented | Submit a text message with a client-generated UUID. |
| PATCH | `/messages/{id}` | Planned | Edit an eligible message; preserve an edit timestamp. |
| DELETE | `/messages/{id}` | Planned | Delete according to explicit delete-for-me/delete-for-everyone policy. |
| POST | `/messages/{id}/receipts` | Planned | Record delivered/read receipt. |
| POST | `/conversations/{id}/members` | Planned | Add members subject to group permissions. |
| DELETE | `/conversations/{id}/members/{userId}` | Planned | Remove a member. |

Current message fields include `id`, `conversationId`, `senderId`, `clientMessageId`, `kind`, `body` and `createdAt`. `body` is currently plaintext at the application layer; E2EE has not been implemented and must not be claimed. Duplicate `clientMessageId` values from the same sender/conversation return the original result rather than creating duplicate messages.

## Realtime channel
Authenticated WebSocket: `/api/v1/realtime`. The current server sends `message.created` events to sockets connected to the user's existing conversations, within a single server process. This is a first implementation only: event IDs/sequences, replay, dynamic subscriptions, durable acknowledgements, cross-replica fan-out and full event envelope remain planned.

## Media
| Method | Endpoint | Status | Purpose |
|---|---|---|---|
| POST | `/media/upload-intents` | Planned | Request a short-lived upload URL and media metadata constraints. |
| POST | `/media/{id}/complete` | Planned | Confirm upload and finalize metadata. |
| GET | `/media/{id}/download` | Planned | Authorize and issue a short-lived download URL. |

Uploads must enforce size/type limits, authorization, malware scanning where practical, and expiring URLs. Media encryption and key distribution must be designed with E2EE before claiming that media is end-to-end encrypted.

## Security and operational requirements
- Validate access tokens, active server-side session state, ownership, membership, and role permissions on every authenticated request.
- Rate-limit registration, login, refresh, discovery, message, upload and report endpoints.
- Never log passwords, OTPs, bearer/refresh tokens, plaintext message content, private keys or raw contact books.
- Store refresh tokens hashed; revoke on logout, rotation reuse, password/account recovery events and user-requested session revocation.
- Use database migrations, backups with restore drills, health/readiness endpoints and structured request IDs.
- E2EE is a separate security milestone. Use a reviewed protocol/library with multi-device identity, prekey, rotation, revocation and recovery design; do not treat TLS as E2EE.
- Calls, stories, backups and search require separate contracts before implementation.

## Acceptance criteria for the first real messaging milestone
1. Two separately installed devices can authenticate as distinct users.
2. User A sends a message; user B receives it over realtime and can retrieve it after restarting the app.
3. A network interruption causes safe retry without duplicate messages.
4. Unauthorized users cannot read a conversation or submit messages to it.
5. Delivery/read receipts are persisted and converge after reconnect.
6. Automated integration tests cover the above; demo/local messages are not counted as passing.
