# NewBorn Monitor

NewBorn Monitor is an offline-first Android app for parents and caregivers to keep a shared record of a child’s daily care. It stores records on the device and can optionally sync them to a web backend for family sharing.

## What the app does

- Keeps profiles for multiple children and lets caregivers switch between them.
- Records feeding, sleep, diaper changes, milestones, and photos, with a combined activity timeline.
- Runs feeding and sleep stopwatch or countdown sessions in a foreground service, with home-screen widgets.
- Supports local database backup and restore, Google Drive backup and restore, and optional web sync with family and child sharing.
- Offers dark mode and checks GitHub Releases for APK updates.

Room is the app’s local source of truth. Cloud sync is optional and separate from device and Google Drive backups. The web backend is a custom API configured when the APK is built; this repository contains its Android client and a SQL schema draft, but not the backend service or a web portal.

## Build

The project uses Android Gradle Plugin and JDK 17. Open it in Android Studio or build a debug APK from the repository root:

```sh
./gradlew assembleDebug
```

Debug builds use `http://10.0.2.2:8000` for the Android emulator by default. To use another development backend, pass `-PWEB_API_BASE_URL=<url>`. Release builds require an HTTPS `WEB_API_BASE_URL` and signing configuration; see [release and configuration notes](docs/ARCH.md#build-and-release).

## Documentation

- [Architecture and operating notes](docs/ARCH.md) — app structure, data, sync, backups, and releases.
- [Project progress](docs/PROGRESS.md) — what is implemented in this repository and known boundaries.
- [Plan](docs/PLAN.md) — current roadmap status and next planning inputs.
- [Changelog](docs/CHANGELOG.md) — user-facing release notes and release-note editing guidance.

For a fast orientation, read this page and the opening sections of [Architecture](docs/ARCH.md). The detailed references are available when you need implementation or operational context.
