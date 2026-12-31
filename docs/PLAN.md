# Project plan

## Current direction

The repository already contains the Android care-tracking, timer, timeline, backup, optional web-sync, and APK update features described in older plans. There is no approved upcoming feature roadmap recorded in the current repository, so this document does not carry forward the old v1 completion phases or its Supabase/Nuxt portal proposal as active work.

## Planning priorities

1. **Keep documentation aligned with implementation.** Update the architecture and progress pages when app behavior, API contracts, build configuration, or release operations change.
2. **Track external dependencies clearly.** The custom backend is outside this repository. Backend deployments and contract changes need a separately maintained source of truth before they can become actionable Android work.
3. **Set the next product roadmap explicitly.** Decide whether the project should invest next in Android capabilities, the external backend, or a web portal, and record the chosen scope and acceptance criteria here before implementation begins.

## Current release process

For a stable APK release, add user-facing notes for the version to `CHANGELOG.md` in this directory, then push a valid `v<major>.<minor>.<patch>` tag. The GitHub Actions workflow validates release configuration, builds and signs the APK, and publishes it with the matching changelog section. See [architecture and release configuration](ARCH.md#build-and-release).

## Revisit when

Update this plan when a product decision establishes the next feature set, when the backend contract becomes available in a maintained specification, or when release/build requirements change. Avoid treating an unimplemented idea as scheduled work until its owner and acceptance criteria are clear.
