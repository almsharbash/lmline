# LM Line backend foundation

This directory contains the first runnable API service, using Fastify and PostgreSQL.

## Run locally

1. Install Node.js 20+ and PostgreSQL.
2. Create a database and apply `db/migrations/001_initial.sql`.
3. Copy `.env.example` to `.env` and set `DATABASE_URL` and a random `JWT_SECRET` (32+ bytes).
4. Run `npm install`, then `npm start`.

The API expects an upstream trusted identity provider to issue HS256 access tokens whose `sub` is the user's UUID. Do not expose the signing secret to Android. Phone OTP delivery, account recovery, refresh-token rotation, and provider integration are not implemented in this milestone.

## Implemented in this milestone

- Database schema for users, conversations, membership and text messages.
- Authenticated conversation listing/creation.
- Membership-protected message history and message submission.
- Idempotent message submission using a client-generated UUID.
- WebSocket push for newly submitted messages (single server process).

## Important limitations

This is a backend foundation, not a production-ready messenger. WebSocket fan-out is in-process and does not support multiple server replicas; event replay, durable receipts, OTP, media, push notifications, E2EE, abuse controls, and production observability remain to be implemented. TLS must be terminated by a trusted HTTPS reverse proxy in deployment. Run integration tests against PostgreSQL before connecting the Android app.
