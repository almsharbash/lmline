# LM Line — Product and engineering scope

## Product goal
A polished, native Android messaging product with WhatsApp-level interaction coverage and an independent LM Line identity. This document is a delivery contract, not a claim that the features below already exist.

## Core product areas
- Account creation, phone-number verification, session management, account recovery and multi-device sessions.
- Contacts and discovery, one-to-one chats, group chats, admin roles, invite links and group settings.
- Reliable messaging: delivery states, read receipts, typing/presence, replies, forwards, reactions, edits, deletes, pinned messages, starred messages, search and archive.
- Media: camera/gallery, documents, audio, voice notes, video, contact/location sharing, upload progress and retry.
- Status/stories with audience controls, expiry, replies and privacy settings.
- Voice and video calls, call history, permissions, network adaptation and missed-call notifications.
- Notifications, mute/custom tones, per-chat settings, accessibility, Arabic RTL and additional locales.
- Privacy and security controls: block/report, visibility settings, app lock, device/session management, encrypted transport, and end-to-end encryption.
- Settings, backup/restore, storage management, data export, themes, wallpapers and chat customization.

## Architecture direction
- Android client: Kotlin, Jetpack Compose, lifecycle-aware state, repository/data layers, Room for local cache and WorkManager for resilient background work.
- Backend: a separately deployable service with authenticated APIs, persistent relational storage, object storage for media, and a realtime delivery channel. Keep interfaces provider-neutral so infrastructure can be moved without rewriting the app.
- Push: Firebase Cloud Messaging where available, with server-side notification dispatch.
- Calls: WebRTC with signaling and STUN/TURN infrastructure; TURN bandwidth and production scale may create costs.
- Security: TLS in transit, secure token storage, rate limits and abuse controls. End-to-end encryption must use a reviewed protocol/library and a carefully designed multi-device key lifecycle; do not invent cryptography.
- Operations: migrations, backups, monitoring, health checks, audit events, CI builds and release signing.

## Delivery gates
1. Buildable Android baseline and automated CI.
2. Real account and session flow against a deployed backend.
3. Persistent one-to-one and group messaging tested across two independent devices.
4. Media delivery, notifications and offline/retry behavior.
5. Privacy controls and reviewed end-to-end encryption.
6. Voice/video calling and operational hardening.
7. Release candidate, regression tests, signed APK/AAB and installation/update verification.

## Truthfulness rule
A screen or button is not a working feature until its end-to-end behavior is implemented and tested. Demo content must be clearly labeled. Never claim encryption, delivery, backup, calls or account verification unless the actual implementation has passed its tests.
