# Proton Mail TAVU

Personal fork of ProtonMail/android-mail. The `prod` flavor has the application ID suffix `.tavu`,
so it installs next to the original Proton Mail. Our branch is `tavu`; `main` mirrors upstream.

## Changes against upstream

`TAVU_CHANGES.md` lists every difference from upstream. Update it in the same commit as every
change. Mark our code changes in upstream files with `TAVU:` comments.

## Staying close to upstream

Do not let this fork drift away. When working on this app, check now and then (not on a schedule)
whether upstream has a newer release tag than our base
(`gh api repos/ProtonMail/android-mail/tags --jq '.[].name'`). If so, tell the user and offer to
merge it; then reset `tavuVersion` to 1, update `tavuUpstreamBuild` and `TAVU_CHANGES.md`.

## Versioning

- `versionName` in `app-configuration.properties` is upstream's; it changes only with a merge.
- `tavuVersion` in `app/build.gradle.kts` is our counter: raise it by 1 with every push to `tavu`
  that changes the app.
- Proton's API and the user agent get only the upstream version (`UPSTREAM_VERSION_NAME`).

## Builds

`.github/workflows/build.yml` builds `prodRelease` (push to `tavu`, pull requests, manual). Builds
of `tavu` are signed with the repository secrets `ANDROID_KEYSTORE_B64`,
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` and fail without them.
There is no Android SDK on the local machine; only CI can compile.

## Git

The working copy may belong to another Windows account: pass
`-c safe.directory=C:/Users/talip/source/repos/android-mail`. `git-lfs` is not installed; the LFS
filters are switched off in this clone (only snapshot test images use LFS). Never push to
`upstream`.
