# Lmline — Android

Lmline is a native Android messenger built with Kotlin and Jetpack Compose, with an Arabic RTL-ready interface and a distinct blue visual identity.

## Implemented foundations

### Android app
- Native Compose conversation list and conversation screen.
- Local Room-backed conversations, contacts and messages.
- Conversation wallpaper with a bundled default and gallery selection.
- Local attachment opening and local audio recording/playback.
- On-device message translation using ML Kit.
- Authentication API client for email/username + password registration and login.
- Android Keystore-backed encrypted access/refresh token storage.
- Auth session manager for login, registration, refresh-token rotation and logout.

### Backend
- Fastify + PostgreSQL API foundation.
- Email/username and password registration/login.
- Short-lived access tokens and rotating, revocable refresh-token sessions.
- Authenticated profile, conversation and text-message endpoints.
- Initial WebSocket delivery for message-created events in a single server process.

## Important status and limitations

The authentication and messaging backend is implemented in the repository but is **not deployed to a public HTTPS endpoint**. The Android app therefore must not pretend that online registration, login or message delivery is active. The Android authentication transport and secure session components exist, but a production API URL and a real account UI/integration are still required.

The current local conversations and messages remain device-local; they are not synchronized with other users. Local audio recording/playback is not network voice messaging. Status, calls, media upload, push notifications, email ownership verification, password recovery, phone OTP, rate limiting, end-to-end encryption, multi-instance realtime fan-out and production abuse/operations controls are not complete.

No paid hosting or cloud service should be activated without explicit approval.

## Build

Open the repository in Android Studio and run the `:app` configuration with JDK 17 and Android SDK 35. The Android CI workflow runs unit tests, builds a debug APK and uploads it as a workflow artifact.
