<p align="center">
  <img src="docs/assets/offline-mesh-hero-readme.webp" alt="Three phones connected through an encrypted local mesh relay" width="1200">
</p>

# Offline Mesh Chat

Offline Mesh Chat is an Android local-first chat prototype for secure communication when the internet is unavailable. It uses Wi-Fi local network discovery, a local TCP socket transport, Room persistence, and hybrid RSA plus AES-GCM encryption for end-to-end message payloads.

[Landing page](https://jeiel85.github.io/offline-chat/) - [Source](https://github.com/jeiel85/offline-chat)

## What Works

- Local peer discovery with Android NSD over Wi-Fi
- Local TCP socket server with peer-to-peer packet exchange
- End-to-end encrypted payloads using RSA key exchange and AES-GCM message encryption
- Local Room database for peers, encrypted payload metadata, message state, and search
- Multi-hop relay simulation that demonstrates A to B to C message forwarding
- Runtime permission flow for Wi-Fi, nearby device, location, and Bluetooth permissions
- Jetpack Compose interface for chats, local search, network status, and simulation tools

## What This Is Not

- No Gemini, Firebase AI, cloud API, or hosted backend is required
- No AI Studio runtime metadata is part of the app
- No production Play Store signing key is included

## Build

Requirements:

- JDK 17
- Android SDK with API 36 or newer

```bash
./gradlew assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Run unit-test tasks:

```bash
./gradlew testDebugUnitTest
```

## Smoke-Tested Locally

This cleanup was measured on an Android API 36 emulator:

- `./gradlew assembleDebug` completed successfully
- `./gradlew testDebugUnitTest` completed successfully, with no source tests present
- `app-debug.apk` installed successfully
- `io.github.jeiel85.offlinechat/.MainActivity` launched successfully
- Runtime permissions were granted and the main Compose screen rendered
- Logcat showed NSD startup, RSA key generation, local TCP server startup, multicast lock acquisition, and self-discovery skip with no `FATAL EXCEPTION`

## Repository Status

The project has been cleaned for a public repository:

- Package and application ID: `io.github.jeiel85.offlinechat`
- App label: `Offline Mesh Chat`
- Generated AI Studio files removed
- Unused cloud and Gemini dependencies removed
- Gradle wrapper added for reproducible builds
- GitHub Pages landing site lives in `docs/`

## Security Notes

This is a prototype. Do not treat it as audited secure messenger software. The app demonstrates local discovery, local transport, and encrypted payload handling, but production use would still need formal cryptographic review, transport hardening, permission UX review, threat modeling, and multi-device integration testing.

## License

No license has been selected yet. Add one before accepting external contributions.
