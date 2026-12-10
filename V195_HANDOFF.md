# Parekoy 1.9.5 handoff: AudioVault ("a <movie title>")

The user asked for "Audiobolt" (audiobolt.net). The site with audio-described movies and TV plus a
login is **AudioVault, https://audiovault.net** (free, email + password, MP3 description tracks).

## What changed
- `core/.../AudioVault.java` (new): sign in with the site's own Laravel form (GET /login for `_token`
  and cookies, POST /login with email, password, remember=on; a wrong password redirects to /login
  with "These credentials do not match our records."). Keeps only the cookies, never the password.
  Search: GET /movies?search= (open to everyone), words joined with `%` so "spider man no way home"
  finds "Spider-Man No Way Home"; a year at the end is dropped if nothing matches; best match first,
  other-language descriptions last. Play: `resolve()` checks /download/<id> with HEAD (no audio
  downloaded) and gives ffmpeg the link with `-headers "Cookie: ..."`, so it **streams**: playback
  starts at once, nothing is saved to the phone. Expired sign-in, 404, 429 and ZIP files say why.
- `ParekoyBot.java`: `a <title>` / `audiovault <title>`; several matches list the first 5,
  `a <number>` plays one, nn/bb step through all. Not signed in: "AudioVault isn't signed in. Sign in
  first on the bot's phone ...". Also plays audiovault.net/download links in p/q. Help text, "New in
  1.9.5", KNOWN_CMDS, en.txt lines. VERSION 1.9.5. `a` clashed with nothing (only the `dl` playlist
  format question accepts a bare "a", which is answered before commands, as before).
- App: More options has "AudioVault" (8th item, before Gemini API key) -> `AudioVaultActivity`:
  labelled Email and Password boxes (password hidden), Sign in / Sign out, live-region status for
  TalkBack. `AudioVaultStore` keeps the email and the cookies encrypted with an Android Keystore
  AES-GCM key. ProxyStore.apply loads it at start. The sign-in is one per bot (the phone's
  account), like Ahangify: TeamTalk users don't send passwords in chat.
- Tests: `AudioVault195Test` (8, with a local copy of the site from saved real pages and a real MP3
  streamed through ffmpeg with the cookies), Access15Test.audioVaultScreen, menu/version tests
  updated. `MiniHttp` is a tiny test HTTP server. 161 tests, 0 failed, 4 skipped (as before).
- versionCode 195, versionName 1.9.5, same signing key.

## Checked live on audiovault.net
Search (frozen: 15 results, Frozen (2013) first), a wrong password (refused with the site's message),
and an old session (sent to /login, reported as run out). **Not checked:** a real successful sign-in
and a real download, because there is no AudioVault account to test with.
