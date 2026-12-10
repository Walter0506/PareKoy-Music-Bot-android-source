# Parekoy 1.9.6: Backup and Restore

versionCode 196, versionName 1.9.6, same signing key (signing/debug.keystore, SHA-256 43:6B:BB:34...15:EF).

## What's new
- More options, last item: **Backup and Restore** (`BackupActivity`). Strings in `strings.xml` (`backup_restore`, `br_*`, `h_br_password`), so they are in template.txt and translatable like every app string.
- `Backup.java` does the work. A backup is one JSON file, `Parekoy/backup/Parekoy-backup-YYYY-MM-DD_HH-mm-ss.json`, in shared storage (the same Parekoy folder as the playlists), so it survives an uninstall. It needs the same file access as the playlists (`Storage.hasAccess`); the screen has an Allow access button.
- Format: `{"format":"parekoy-backup","formatVersion":1,"created","appVersion","appVersionCode","prefs":{file:{key:{t,v}}},"files":{"playlist/x.json":base64,"language/..","root/filter.txt","resume/.."},"secrets":{AES-256-GCM block}|"secretsLeftOut":[..]}`. A newer formatVersion is refused with a message (`br_too_new`). Bump `FORMAT_VERSION` only for a change older apps can't read; new keys can be added without a bump.
- Settings files backed up: `parekoy` (servers, equalizer `global_settings`, language, yt-dlp channel), `parekoy_proxy`, `parekoy_ui` (extras), `background` (not `running`/`restores`), `MainActivity`. Not: `ytdlp_version`, crash/exit logs, `parekoy_audiovault` (never), `parekoy_gemini` (its keystore key is lost on uninstall; the key itself goes in secrets).
- Secrets (only with a backup password, PBKDF2WithHmacSHA1 60,000 rounds + AES-256-GCM): server and channel passwords, proxy password, Ahangify account, Gemini API key, cookies.txt, global_settings.json (Gmail app password, SMTP, Telegram). Without a password they are left out, and a restore keeps the passwords this phone already has for the same server ids.
- Restore checks the whole file and the password before stopping bots or writing anything; then stops running bots, restores, applies (equalizer, proxy, Ahangify, Gemini, language) and starts the bots that were running again. File names in a backup are checked (no `/`, `..`). A language change recreates the screens.
- Help: `ParekoyBot.helpText()` and en.txt have a "New in 1.9.6" line; README-android.txt has a section.

## Tests
`Backup196Test` (12): round trip into a wiped app (as after an uninstall), no passwords in plain text, no-password backup, wrong password changes nothing, empty folder, corrupt and non-backup files, damaged values refused before writing, newer format refused, newest first, unsafe names, no file access, the screen end to end, the menu item, help text. Whole suite: 173 + run, 0 failures, 4 skipped (need PK21_PW_A/B).

`i18n/extract_192.py`: `getInstance` added to TECH (algorithm names aren't shown to users).
