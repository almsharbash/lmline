# LM Line backend foundation

This directory contains the API foundation for LM Line, using Fastify and PostgreSQL.

## Run locally

1. Install Node.js 20+ and PostgreSQL.
2. Apply the SQL migrations in `db/migrations/` in numeric order (`001_initial.sql`, `002_user_profiles.sql`, then `003_authentication.sql`).
3. Copy `.env.example` to `.env` and set `DATABASE_URL` and a random `JWT_SECRET` (32+ bytes).
4. Run `npm install`, then `npm start`.

The API now owns email/user-ID and password registration and login. It issues 15-minute HS256 access tokens and rotates opaque 30-day refresh tokens stored only as SHA-256 hashes. Keep `JWT_SECRET` private on the server; never embed it in Android. Email ownership verification, password reset/account recovery, phone OTP, rate limiting, and production abuse controls are not yet implemented.

## Implemented in this milestone

- PostgreSQL schema for accounts, profiles, conversations, membership and text messages.
- Public account endpoints: `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `POST /api/v1/auth/refresh`, and `POST /api/v1/auth/logout`.
- Passwords are stored as salted scrypt hashes; refresh tokens are rotated and stored as SHA-256 hashes.
- Authenticated profile read/update endpoints (`GET/PATCH /api/v1/me`).
- Profile field validation and ownership enforcement through the authenticated token subject.
- Authenticated conversation listing/creation, requiring existing accounts for other members.
- Membership-protected message history and message submission.
- Idempotent message submission using a client-generated UUID.
- WebSocket push for newly submitted messages (single server process).

## Important limitations

This is an evolving backend foundation, not a production-ready messenger. The profile API does not create or authenticate new accounts; email ownership verification and account recovery remain separate milestones. WebSocket fan-out is in-process and does not support multiple server replicas; event replay, durable receipts, email verification, password recovery, rate limiting, media, push notifications, E2EE, abuse controls, and production observability remain to be implemented. TLS must be terminated by a trusted HTTPS reverse proxy in deployment. Run integration tests against PostgreSQL before connecting the Android app.
