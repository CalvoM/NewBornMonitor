# Project progress

This is a snapshot of the repository’s current implementation, not a claim that every listed feature is present in a published APK. The latest repository tag at the time of this documentation update is `v1.1.2` (2026-12-30); check the [changelog](CHANGELOG.md) for the changes documented for that release.

## Implemented in the Android repository

- Multiple child profiles and active-child switching.
- Local Room storage for feeding, sleep, diaper-change, and milestone records; a combined activity timeline.
- Feeding and sleep stopwatch/countdown sessions backed by a foreground service, with notifications, completion handling, persisted session state, and home-screen widgets.
- Milestone photos and diaper notes, with record editing and deletion flows.
- Local database export/restore and Google Drive backup/restore, including optional scheduled Drive backup.
- Optional custom-API sync for child/activity records, family membership, invitations, child sharing, image uploads, and conflict review.
- Warm light and dark themes; tagged APK release workflow and in-app GitHub release update prompts.

## Boundaries and dependencies

- Room remains the local source of truth; web sync is optional and configured by the API URL embedded at build time.
- The custom backend service and any web portal are not part of this repository. The SQL file under `supabase/migrations/` is a schema draft, not a complete backend deployment.
- Google Drive backup needs the app’s Google sign-in and Drive API configuration. Web sync needs a reachable compatible API and its authentication, family, sync, conflict, and upload endpoints.
- A feature being implemented in the current source does not establish that it was included in the latest release. Use the release history for version-specific claims.

## Verification

The repository contains unit tests for timer state, backup scheduling, formatters, Drive client behavior, diaper records, and GitHub release checking, plus an Android instrumentation example. This documentation update did not run a build or test suite.
