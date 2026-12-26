# Changes against upstream Proton Mail

This file lists every place where this fork (Proton Mail TAVU) differs from the original Proton
Mail for Android. Keep it complete: every change is recorded here in the same commit. In the
code, our changes are marked with `TAVU:` comments, so `git grep -n "TAVU"` finds them.

## Upstream base

| | |
|---|---|
| Upstream repository | https://github.com/ProtonMail/android-mail |
| Base tag | `7.12.14(19532)` (the release tags are not on upstream's `main`) |
| Base commit | `4ef7075456` (2026-12-08) |
| Upstream version | 7.12.14 |

Full diff against upstream: `git diff 4ef7075456 tavu`. Our branch is `tavu`; `main` stays a copy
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

- `app/build.gradle.kts`: `tavuVersion` (own counter) and `tavuUpstreamBuild` (19532).
  `versionName` = upstream version + counter (`7.12.14.1`); `versionCode` in CI =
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

## 9. One shorter "..." menu in an opened mail (since 7.12.10.4)

- Only the menu in the top bar; the "..." of the mails is hidden as long as the top bar has a menu.
- One mail: the menu also has the mail's own actions (reply, forward, print, report phishing, headers,
  HTML, light/dark mode) and leaves out the actions the toolbar already shows.
- Several mails (since 7.12.10.5; 7.12.10.4 kept the menus of the mails): the menu has the actions of
  the conversation and of all its mails, including those of the toolbar. After a tap it asks for the
  mail ("All emails" first, if the action exists for the conversation). Print and light/dark mode are
  offered only for opened mails, drafts not at all. Snooze and "customize toolbar" do not ask.
  `TavuMessageChoices`, `TavuMessageChooser`, `tavuWithMessageChoices`, `res/values*/strings_tavu.xml`
  in `mail-message/presentation`.
- The menu shows the mail and move actions (star, label, trash, ...) as a grid of icons with short
  labels (four in a row); the other actions (print, headers, customize toolbar, ...) stay rows.
- Files: `mail-message/presentation/.../ui/bottomsheet/DetailMoreActionsBottomSheetContent.kt`
  (`TavuActionGrid`), `.../model/bottomsheet/BottomSheetStates.kt` and
  `.../reducer/DetailMoreActionsBottomSheetReducer.kt` (`tavuSingleMessageId`);
  `mail-detail/presentation/.../viewmodel/ConversationDetailViewModel.kt` (`tavuWithSingleMessageActions`,
  `tavuWithoutToolbarActions`), `.../model/TavuToolbarActions.kt` (new),
  `.../model/ConversationDetailOperation.kt` (`currentTheme`: upstream always passes the dark theme
  when the menu is opened from the toolbar), `.../ui/ConversationDetailItem.kt` and
  `.../ui/ConversationDetailScreen.kt` (`showMoreActions`).

## 10. Update check

- Whenever the main screen comes to the front, the app reads the title of our GitHub release `latest`
  in the background (at most every 5 minutes). If that version is newer than the installed one, a dialog
  locks the app until that version is skipped ("Skip this version"; the next newer release shows
  the dialog again) or installed; "Open download page" keeps it open. Errors (e.g. offline) show nothing. Only the main screen is locked.
- `app/src/main/kotlin/.../tavu/update/TavuUpdateCheck.kt` (new, same file in all TAVU apps),
  `res/values*/strings_tavu_update.xml` (new), provider in `AndroidManifest.xml`.
- It needs a public repository and the release title "TAVU <version> (...)" that the CI writes. If
  the repository becomes private, the check finds nothing without any message.

## 11. Notifications for new mails without push (since 7.12.10.7)

Proton's push needs Proton's Firebase data, which we do not have (section 1). Instead the app looks
for new mails itself, in the intervals of section 13 (at least 15 minutes, the shortest interval
Android allows; later when the phone saves energy). Inbox only. The first check only remembers the
mails that are there; while the app is open nothing is shown. Mails that were read in the meantime
lose their notification (see section 13 for how fast).

- `mail-notifications/.../tavu/` (new): `TavuMailCheckWorker.kt`, `TavuMailCheck.kt`,
  `TavuNotificationAction.kt` (archive, trash, mark as read). The notifications are Proton's own
  (`ProcessNewMessagePushNotification`).
- `mail-common/data/.../TavuLocalMessageId.kt` (new): we know only the local id of a mail; it travels in
  place of the server id. Unpacked in `CreateRustMessageAccessor.kt` (tap on the notification) and
  `PushNotificationActionsBroadcastReceiver.kt` (buttons).
- `BackgroundExecutionInitializer.kt`: starts the regular check.

## 12. Setting for screenshots and the app preview (since 7.12.10.9)

- Settings, "App": "Allow screenshots and app preview" ("Bildschirmfotos und App-Vorschau zulassen").
  It switches upstream's stored setting "Prevent taking screenshots" (default: allowed), which
  `SecureActivityLifecycleCallbacks` already applied, but which no screen led to any more. Sign-in,
  adding an account, two-factor and the PIN lock stay protected either way (upstream).
- The preview in the recent apps follows the same setting (Android 13+). Upstream switched it off for
  every release build in `MainActivity.disableRecentAppsScreenshotPreview`; the callbacks set it again
  on every resume.
- `mail-settings/presentation/.../appsettings/tavu/TavuScreenshotsSettingItem.kt` (new, with its view
  model), `appsettings/AppSettingsScreen.kt`, `app/.../callbacks/SecureActivityLifecycleCallbacks.kt`,
  strings `res/values*/strings_tavu_settings.xml` (new).

## 13. Notifications go away at once; check intervals in the settings (since 7.12.10.10)

- A notification goes away as soon as its mail is read, archived, moved out of the inbox or deleted,
  in this app or on another device. `TavuNotifiedMails` remembers the mails our notifications show
  (shared preferences `tavu_mail_check`, `notified_<user>`) and asks the local database for their
  state: every 2 seconds while the app is open (`TavuMailCheck.watchWhileOpen`, started in
  `BackgroundExecutionInitializer.kt`), once more when the app goes to the background, and after every
  check. Changes from another device count once the app has received them.
- Settings, "App": "Check for new mail on Wi-Fi" and "... on mobile data" ("Neue Mails prüfen im
  WLAN" / "mit mobilen Daten"): 5 (since 7.12.10.11), 15, 30 minutes, 1, 2, 4 hours or never;
  default 15 minutes. Two periodic works, `tavu_mail_check_wifi` (unmetered network) and
  `tavu_mail_check_mobile` (metered network); the single work `tavu_mail_check` of earlier versions
  is cancelled. A Wi-Fi hotspot that Android counts as metered uses the mobile interval.
- 5 minutes is below Android's shortest periodic work (15 minutes). Then every check plans the next
  single check itself (`..._chain`, `TavuMailCheck.planNext`); the periodic work stays at 15 minutes
  as a fallback in case that chain breaks off. While the phone saves energy (Doze), Android runs the
  checks later. A mutex in `TavuMailCheckWorker` keeps two checks from running at the same time.
- The interval dialog is Proton's `ProtonAlertDialog`; the plain Material dialog had no background in
  Proton's theme (fixed in 7.12.10.11).
- `mail-notifications/.../tavu/`: `TavuNotifiedMails.kt`, `TavuNotificationIds.kt` (new),
  `TavuMailCheck.kt`, `TavuMailCheckWorker.kt`; `mail-notifications/build.gradle.kts`
  (lifecycle-process); `mail-settings/presentation/.../appsettings/tavu/TavuMailCheckSettingItem.kt`
  (new), `appsettings/AppSettingsScreen.kt`, strings `res/values*/strings_tavu_settings.xml`.

## 14. "Reply" as a word and "Forward" in the mail header (since 7.12.10.12)

- In an opened mail the header shows "Reply" (or "Reply all" with several recipients) as a word
  instead of the arrow icon, and a "Forward" icon button next to it. The texts are upstream's
  translated `action_reply`, `action_reply_all`, `action_forward`.
- `mail-detail/presentation/.../ui/header/MessageDetailHeaderActions.kt` (`TavuTextActionButton`,
  the icon reply buttons are gone), `.../header/MessageDetailHeader.kt` (`Actions.tavuOnForward`),
  `.../ui/ConversationDetailItem.kt` (passes `actions.onForward`).

## 15. "From" before "To", only with several addresses; default sender (since 7.12.14.2)

- The composer shows "From" above "To". With only one sender address the row is hidden.
- The address list behind "From" has a star per address: the starred address is the default
  sender of new mails (stored per account on the device, `TavuDefaultSender`). Replies and
  forwards keep the address Proton chooses. Tapping the star again removes the default.
- `mail-composer/presentation/.../tavu/TavuDefaultSender.kt` (new),
  `.../viewmodel/ComposerViewModel.kt` (`tavuSenderCount`, `tavuDefaultSenderEmail`,
  `tavuApplySenderDefaults()`, `tavuToggleDefaultSender()`, new constructor parameter, so the
  upstream unit tests of the view model no longer compile; CI does not run them),
  `.../ui/form/ComposerForm.kt` (order, `tavuShowSender`), `.../ui/ComposerScreen.kt`,
  `.../ui/ChangeSenderBottomSheetContent.kt` (star, hint), `res/values*/strings_tavu.xml`.

## 16. Mark as read on archive and trash; trash button of the notifications (since 7.12.14.3)

- Settings, "App": "Mark as read on archive and trash" (default off). Every way to the archive or the
  trash marks the mails as read first: swipe, toolbar, opened mail, "Move to", "Label as" with
  archiving, notification buttons. "Undo" moves the mails back, but they stay read. Deleting for good
  is unchanged.
- Settings, "App": "Trash button in notifications" (default on). Applies to new notifications.
- `mail-common/domain/.../TavuMailSettings.kt` (new, shared preferences `tavu_mail_settings`),
  `mail-label/data/.../local/TavuMarkReadOnMove.kt` (new), used in `RustMessageDataSourceImpl.kt` and
  `RustConversationDataSourceImpl.kt` (move, label with archiving; new constructor parameter, unit
  tests adapted), `mail-notifications/.../tavu/TavuNotificationAction.kt`,
  `.../domain/usecase/ProcessNewMessagePushNotification.kt`,
  `mail-settings/presentation/.../appsettings/tavu/TavuMailActionsSettingItem.kt` (new),
  `appsettings/AppSettingsScreen.kt`, strings `res/values*/strings_tavu_settings.xml`.

## 17. Long press on the trash button deletes for good (since 7.12.14.4)

- In an opened mail, a long press on the trash icon in the toolbar asks whether to delete permanently,
  without the trash. The dialog names the number of mails. A tap still moves to the trash. This icon
  therefore has no tooltip (section 8). In the trash and in spam upstream's delete icon is shown instead.
- Scope: all mails shown in the opened conversation, wherever they are (as with the tap); a single mail
  if it was opened alone. They are deleted by message ID, because upstream's `DeleteConversations` only
  deletes the mails in the currently selected folder and ignores errors of the Rust library.
- `mail-detail/presentation`: `DetailScreenTopBar.kt` (`TavuTrashButton`), `ConversationDetailScreen.kt`,
  `ConversationDetailViewModel.kt` (`tavuRequestDeleteForever`, `tavuDeleteForever`),
  `ConversationDetailOperation.kt`, `ConversationDeleteState.kt`, `ConversationDeleteDialogReducer.kt`
  (and its test), strings `res/values*/strings_tavu.xml` (new); `mail-common/presentation`:
  `BottomActionBar.kt` (`onTavuTrashLongClick`).
