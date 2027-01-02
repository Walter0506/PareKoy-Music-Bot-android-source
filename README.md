# Parekoy Android

The Android app for Parekoy: a TeamTalk music bot. The bot itself (playback, queue, bingo,
autoplay, commands) is the same code as the PC bot, ported to Java and running inside the app; the
app is the phone side - servers, the equalizer, the player, the log and the settings.

This file is for anyone who clones the repo and wants to build it, including setting up their own
Sign in with Google and their own feedback endpoint. Nothing here is Walter's account: you make
your own, and the app is built against yours.

## Building

- JDK 17 and the Android SDK with build-tools 35.0.0 (`compileSdk 35`, `minSdk 24`).
- `./gradlew :app:assembleRelease` with `JAVA_HOME` and `ANDROID_HOME` set.
- Unit tests: `./gradlew :app:testDebugUnitTest`. They run on the computer (JUnit and Robolectric),
  no phone needed.

### The one build-time substitution

`app/src/main/java/com/parekoy/android/Extras.java` has two hashes:

```java
private static final String H_A = "REPLACED-AT-RESTORE-TIME";
private static final String H_B = "REPLACED-AT-RESTORE-TIME";
```

Those are `sha256("pk21:" + password)` for the two passwords the premium features check. They are
deliberately **not** in the repo. A build without them compiles and runs; the premium password just
never matches. If you have your own, substitute them for the length of one build and revert them
before committing - never commit real hashes.

### The Android 7 check

Every release runs one more step than the build:

```
./scripts/check-api24.sh
```

It compiles the app's own sources (core and app) against the real Android 7.0 (API 24)
`android.jar`. It is a check only: nothing it produces is ever shipped. Its purpose is that
anything newer than API 24 fails there, by name, before a release, instead of reaching a phone on
Android 7.

Code that is properly behind a `Build.VERSION` guard still shows up, because the compiler cannot
see the guard, so `scripts/api24-allow.txt` lists those uses one per line, each with the reason it
is safe and where the guard is. The list is matched on the file as well as the symbol, so the same
call in a new file still fails the check. Run it after a build: it needs the generated `R.jar` and
the dependency jars, and it installs Android 24 into the SDK by itself if it is missing.

## Sign in with Google

The app signs people in with Credential Manager and a Google ID token. Two OAuth clients are needed,
and they do different jobs:

| Client | What it is for | Where its ID goes |
| --- | --- | --- |
| **Android** | Registers *this package name* with *this signing certificate*. Google only shows the account sheet to an app whose package and certificate it recognises. | Nowhere in the code. It only has to exist in the project. |
| **Web application** | The *audience* of the ID token, and the `serverClientId` Credential Manager requires. | `FeedbackConfig.WEB_CLIENT_ID` |

**Why the Android client cannot be the token audience.** An Android client identifies an app, not a
server: Google will not issue an ID token whose audience is an Android client. Handing the Android
client ID to `setServerClientId` is the classic bug - the account sheet opens, the person picks an
account, and nothing comes back. Google's own guide says `setServerClientId` takes the **web** client
ID.

### Steps

1. <https://console.cloud.google.com> - create a project.
2. Search for **Google Auth Platform**, **Get started**: app name, support email, **External**,
   contact email, agree, **Create**.
3. **Data access**: add the scopes `.../auth/userinfo.email` and `.../auth/userinfo.profile`. Both
   are non-sensitive.
4. **Audience**: if it says **Testing**, click **Publish app**. (Testing caps you at 100 named test
   users; published with only non-sensitive scopes needs no Google review.)
5. **Clients > Create client > Android**: package name `com.parekoy.android`, and the **SHA-1** of
   the certificate you sign with. Get it with
   `keytool -list -v -keystore <your>.jks | grep SHA1` or from your built APK with
   `apksigner verify --print-certs <apk>`.
6. **Clients > Create client > Web application**: name it anything, leave the redirect URIs empty.
   Copy the client ID into `FeedbackConfig.WEB_CLIENT_ID`.
7. **APIs & Services > Library > Google Drive API > Enable.** The backup uses the
   `drive.appdata` scope, which is non-sensitive, so no verification is needed for it either - but
   the API must be on, or Drive answers 403.

If you change your signing key later, the Android client must be updated with the new SHA-1, or the
account sheet stops appearing.

## The feedback endpoint (optional)

Feedback and the co-developer list go through a Google Apps Script web app on the same Google
account. `apps-script/parekoy-feedback.gs` in this repo is that script.

1. <https://script.google.com> - **New project**, paste the script, save.
2. **Project Settings > Script properties**:
   - `RECIPIENTS` - the addresses that get the feedback, comma separated.
   - `CLIENT_ID` - the **web** client ID from step 6 above (the ID token's audience).
   - `ADMIN_SECRET` - the admin code the app makes on the phone (More options > Co-developers >
     Make the admin code > Copy). It never travels through a chat or a commit.
   - `SHEET_ID` is filled in by the script itself the first time it runs.
3. **Deploy > New deployment > Web app**: execute as **Me**, who has access **Anyone**. Copy the URL
   that ends in `/exec` into `FeedbackConfig.SCRIPT_URL`.

Without the script the app still signs in and still works; feedback waits in the phone's queue and
the backup still goes to Drive. The Co-developers screen and the feedback list need the script.


## Notices (optional)

The same script can publish one notice that every signed-in user sees the next time they open the
app. It needs nothing beyond the properties above.

- **Publishing** is done from the app, not from here: More options > Co-developers > "Send a notice
  to everyone" (owner only), with a confirmation that names it as a broadcast. Under the hood that is
  the script's `announce` action, which takes `secret` (the admin code) and `text`, and stores the
  notice in the `NOTICE` script property with an id and a timestamp. Only one notice is live at a
  time; a new one replaces it.
- **Reading** is the `notice` action, which needs no authentication - a broadcast is meant to be
  readable. It returns the stored notice as JSON (`id`, `when`, `text`), or an empty body when there
  is none.
- **In the app**, the notice is fetched once per launch after sign-in and shown only if its id is new
  to that phone; the id of the last one shown is kept in the app's preferences. Offline, nothing is
  fetched and nothing is queued.
- **In a server's channel**, the bot writes the notice itself (2.20.12), once for each notice: only
  on servers that are connected at the time and where "Post notices in this channel" is switched on
  on the server's own screen (`ServerProfile.noticeToChannel`, off by default). The id of the last
  notice each server was given is kept in the app's preferences, so a restart, a reconnect or a
  second launch never repeats one; a server that was away gets the live notice the next time it is
  connected and the app fetches it.
- An app version that predates `notice` ignores the action entirely, so publishing one does not
  affect older builds.

## The schedule (playlist blocks)

More options > Schedule holds the blocks: each one has a start time, an end time and a playlist, and
is either a playlist link or a JSON playlist uploaded in the app (which is copied into the playlist
folder like any other). The blocks live in `Parekoy/schedule.json` (`com.parekoy.bot.Blocks`), so the
times survive the app being closed or restarted and every running bot reads the same file.

A bot checks the schedule every twenty seconds. At a block's start time it takes over: the song on
now finishes first, then the block plays its playlist in order from where the last run stopped. At
the end time it starts no more of its songs; whatever is left waits for the next start time, and
once the playlist is used up the run after that starts at the top. A link block's tracks are fetched
once, the first time it runs, and kept in the schedule file so the leftovers always count against
the same list. Requests made during a block still play next: the block never puts its songs in the
queue, so it cannot swallow one.

In the channel, `sched` lists the blocks with their times, playlist and how many songs are left, and
`sched off` clears the schedule (admins only).

## Saved servers

`ServerStore` keeps the list in the `parekoy` settings file under `servers`, and writes it with
`commit()` so it is on disk before the call returns. A second copy lives in its own settings file
(`parekoy_servers`/`copy`), used only when the main list is missing or damaged - never when the owner
deleted every server, because that saves `[]` to both. It is a separate file on purpose: a backup
carries every key of `parekoy`, so a copy there would have put the server passwords into a backup as
plain text. A restore from a backup that carries no servers is refused while the phone has some.

## The automatic backup

The app backs up to the signed-in person's own Drive by itself, into `drive.appdata`, one file per
Google account (`DriveApi.NAME`). The rules live in `AutoBackup.java`:

- at most one automatic backup every five minutes (`AutoBackup.EVERY_MS`); a change starts the
  clock and everything after it in that window rides along;
- one more whenever the app goes to the background;
- one catch-up a few seconds after launch, if anything has changed since the last one;
- never while signed out, never with a screen blocked, and no dialog or notification when it fails:
  offline the change stays pending and the Backup and Restore screen says "Waiting to back up."

"Something has changed" is a fingerprint of everything a backup carries - the settings files, the
playlists, the language files, the filters, `cookies.txt` and the mail settings - so no store has to
announce anything.

The Drive scope is asked for once, right after the sign-in gate on the first run
(`SignInActivity.askDrive`). After that the token is asked for quietly; if Google ever wants a
decision the automatic backup gives up and leaves it to the next manual **Back up now**, rather than
a consent sheet appearing on its own.

## What is not in the repo

- The release signing key and its passwords.
- The real premium gate hashes (see above).
- Any client secret: the Android and web client IDs are public identifiers, and the app keeps no
  secret at all.

## Layout

- `app/` - the Android app: screens, the service, the player, storage.
- `core/` - the bot itself, ported from the PC bot: commands, bingo, autoplay, the i18n text.
- `i18n/` - the tool that checks no user-visible English is hard-coded (it runs as a unit test).
