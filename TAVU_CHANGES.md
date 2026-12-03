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

## 6. Search bar at the top of the mail list, like Gmail (since 7.12.10.2)

- `mail-mailbox/presentation/.../mailbox/MailboxTopAppBar.kt`: `TavuSearchBar` instead of the folder
  name; tap opens the search (the same screen as upstream's search button). The folder name stays at
  the end of the bar, tap on it scrolls to the top (upstream: tap on the title). While selecting
  mails the title is as upstream ("3 selected"). New `Actions.onSearchClick`, test tag
  `TavuSearchBar`. The hint reuses upstream's translated "Search" string.
- `.../mailbox/MailboxFabToolbarMorph.kt`: upstream's search button at the bottom (`SearchFab`,
  `onSearchClick`, `SearchFabSpacing`) is removed.
- `.../mailbox/MailboxScreen.kt`: passes the search action to the top bar instead.

## 7. Toolbar at the top of an opened mail, like Gmail (since 7.12.10.2)

- `mail-detail/presentation/.../ui/DetailScreenTopBar.kt`: `TavuToolbar` shows the actions of
  upstream's floating bottom toolbar (as customized by the user) at the end of the top bar. There is
  no room next to it for upstream's star, message count and (on scrolling) subject; they appear only
  while there are no actions (loading, offline, outbox).
- `.../ui/ConversationDetailScreen.kt`: the floating toolbar at the bottom and its snackbar distance
  are removed; toolbar and callbacks go to the top bar state.
- `.../model/ConversationTopBarState.kt`: `toolbar`, `toolbarActions`.
  `.../ui/PagedConversationDetailScreen.kt`: passes them to the top bar.

## 8. Tooltips for the toolbar icons (since 7.12.10.3)

- `mail-common/presentation/.../ui/TavuActionTooltip.kt` (new): a long press on a toolbar icon shows
  the action's name (upstream's translated description, e.g. "Move to trash").
- Used in `mail-detail/presentation/.../ui/DetailScreenTopBar.kt` (`TavuToolbar`) and in
  `mail-common/presentation/.../ui/FloatingBottomToolbar.kt` (`FloatingToolbarActionIcons`, the
  toolbar shown while mails are selected in the list).
