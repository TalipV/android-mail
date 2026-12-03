# Changes against upstream Proton Mail

This file lists every place where this fork (Proton Mail TAVU) differs from the original Proton
Mail for Android. Keep it complete: every change is recorded here in the same commit. In the
code, our changes are marked with `TAVU:` comments, so `git grep -n "TAVU"` finds them.

## Upstream base

| | |
|---|---|
| Upstream repository | https://github.com/ProtonMail/android-mail |
| Base tag | `7.12.10(19348)` (the release tags are not on upstream's `main`) |
| Base commit | `255c2c22f5` (2026-11-24) |
| Upstream version | 7.12.10 |

Full diff against upstream: `git diff 255c2c22f5 tavu`. Our branch is `tavu`; `main` stays a copy
of upstream's `main`.

## 1. Own app identity (installs next to the original app)

- `app/build.gradle.kts`, flavor `prod`: `applicationIdSuffix = ".tavu"`, so the package is
  `ch.protonmail.android.tavu`. The `namespace` is unchanged.
- `app/src/main/res/values/strings.xml`: `app_name` is "Proton Mail TAVU".
- `mail-settings/presentation/.../appicon/AppIconManager.kt`: launcher alias prefix of `prod` is
  the new package (the aliases in the manifest are named after `${applicationId}`).
- `config/google-services/dummy-google-services.json`: dummy entry for the new package; without it
  the google-services plugin stops the build. Known consequence: no Firebase push.

## 2. Versioning

- `app/build.gradle.kts`: `tavuVersion` (own counter) and `tavuUpstreamBuild` (19348).
  `versionName` = upstream version + counter (`7.12.10.1`); `versionCode` in CI =
  `tavuUpstreamBuild * 1000 + run number`; new BuildConfig field `UPSTREAM_VERSION_NAME`.
- `app/src/main/kotlin/ch/protonmail/android/di/ApplicationModule.kt`: `AppBuildInfo` (API app
  version, user agent) gets the upstream version. Upstream's `+apk` suffix for installs from
  outside the Play Store is unchanged.

## 3. Release signing

- `app/build.gradle.kts`: signing config `tavuRelease` from the environment variables
  `TAVU_KEYSTORE_FILE`, `TAVU_KEYSTORE_PASSWORD`, `TAVU_KEY_ALIAS`, `TAVU_KEY_PASSWORD`; without
  them `release` uses the debug keystore as upstream does.

## 4. New files

- `.github/workflows/build.yml`: builds `prodRelease` (without the Sentry uploads, which need
  Proton's account); `tavu` refreshes the prerelease `latest`.
- `CLAUDE.md`, `TAVU_CHANGES.md`.

## 5. No Sentry uploads (crash reports)

- `.github/workflows/build.yml` skips `:app:uploadSentryProguardMappingsProdRelease` and
  `:app:uploadSentryNativeSymbolsForProdRelease`. They upload data that makes crash reports
  readable to Proton's Sentry account, which we do not have; with them the build fails ("An
  organization ID or slug is required"). Wanted by Talip: crash reports to Proton do not matter.
- The app itself is unchanged by this. Without `SENTRY_DSN_MAIL` / `SENTRY_DSN_ACCOUNT` at build time
  (we set neither) Sentry is effectively off in forks, see upstream's README.
- Consequence for us: release code is obfuscated, so to read a crash log of our own app we need the
  `mapping.txt` of exactly that build. CI does not keep it yet.
