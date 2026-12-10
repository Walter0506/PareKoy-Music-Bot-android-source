Parekoy Music Bot for Android 1.9.18
Created by Walter Miles the Great.

NEW IN 1.9.18
- Guess the Song: 20-second rounds, a scoreboard, a 10-point win and no repeated songs within a session. Guesses and score replies stay in the channel or private message where the player guessed; the answer stays hidden during a round.
- Gemini: mute/unmute, saved voice selection in More options, and voice commands for song playback, radio, stopping music, uploading the current song and admin actions.
- DJ mode: local three-hour slots, genre filtering, session-wide no-repeat, encrypted recorded cues, and eight randomly selected talk-show topics per DJ. Topic parts play in order after every five completed songs; missing parts fall back to break clips. The first track starts after both the slot intro and candidate search are ready. DJ selection rejects tracks over seven minutes and long-form mixes/compilations, filters music videos and explicit uploads, and uses a hard genre gate for every slot. If no matching tracks are available, DJ stops rather than playing a different genre. Remix titles remain eligible, while long-form mixes, karaoke, and minus-one uploads are excluded. Remix titles remain eligible, while long-form mixes, karaoke, and "minus one" uploads are excluded.

WHAT'S NEW IN 1.9.8
- Type ch in TeamTalk to read the recent changes and What's New entries, newest
  first, with a pause between each. Type h for the command list only.

WHAT'S NEW IN 1.9.7
- p <song> plays the song now again, and p alone still resumes or restarts the
  current song. A message that starts with a space is not a song request.
- TalkBack now names each equalizer band by what it adjusts and its frequency,
  then reads the current gain in dB.

NEW IN 1.9.6: BACKUP AND RESTORE
More options, Backup and Restore. If the app can't use the Parekoy folder yet, tap
Allow access to the Parekoy folder first.
Backup saves everything to one file in Parekoy/backup on the phone, named with the
date and time, for example Parekoy-backup-2026-12-10_18-30-00.json: your saved
servers and their settings, the equalizer and effects, playlists, the app's
language and translation files, filter.txt, the proxy, the yt-dlp channel, the
unlocked extras, where each bot was in its queue, and the other settings. The file
stays when you uninstall Parekoy, so a fresh install can restore it.
Passwords are never saved as plain text. To include the server and channel
passwords, the proxy password, the Ahangify account, the Gemini API key,
cookies.txt and the email and Telegram settings, type a backup password before
tapping Backup: they are encrypted with it (AES-256), and you need the same
password to restore them. Without a password they are left out. The AudioVault
sign-in is never backed up: sign in again after restoring on a new install.
Restore looks in Parekoy/backup and lists the backups, newest first, with the date
and time. If there are none, it says so. Pick one and confirm: everything is put
back and applied, and bots that were running are stopped and started again. A
damaged file, a wrong password, or a backup from a newer Parekoy changes nothing.

NEW IN 1.9.5: AUDIOVAULT (MOVIES WITH AUDIO DESCRIPTION)
On the bot's phone: More options, AudioVault. Type your AudioVault (audiovault.net)
email and password and tap Sign in. The bot checks them on audiovault.net and says
if it worked. Only the site's sign-in is kept, encrypted on the phone; the password
is never saved. Sign out removes it. Then in TeamTalk:
  a <movie title>   plays the movie's audio description, for example: a Frozen
  a <number>        with several matches the bot lists the first 5; this plays one
  nn / bb           the next or previous match
It streams: playback starts right away, nothing is downloaded to the phone first.
Without the sign-in, a answers that the phone must sign in to AudioVault first.

INSTALL
1. Copy ParekoyAndroid-1.0.apk to your phone and open it. It installs over
   0.1 to 0.26 and keeps your saved servers.
2. If Android asks, allow installing apps from this source (Files or Chrome).
3. Open Parekoy Music Bot. Allow notifications, and tap "Let the bot run in the
   background" so Android doesn't stop the bot when the screen is off.
4. Tap Allow when the app asks about the Parekoy folder (see PLAYLISTS). On
   Android 11 and newer this opens Settings: turn on "Allow access to manage all
   files" for Parekoy Music Bot, then go back.

Phones: Android 7 or newer, 32-bit or 64-bit ARM. Since 0.24 the same APK installs
on both (it carries armeabi-v7a and arm64-v8a); the phone uses the one it needs.
Keep the phone plugged in and online while the bot runs.

USE
The app opens on your server list, laid out like the TeamTalk app's:
New Server at the top with More options beside it, then your saved servers,
one per row.
- New Server: fill in Name, Host, TCP and UDP port, Encrypted, Nickname,
  Username, Password, MOTD, Channel, Channel password, Volume, Gender and Bot
  admins, then tap Save. Since 1.5 each box has its name written above it and a
  short line saying what it's for. Channel starts empty, which means auto follow (see AUTO FOLLOW). Type
  / to keep the bot in the root channel, or a channel like /Music/ to keep it
  there. The details stay saved on the phone.
- More options (right of New Server) > Import/Export: Import .tt file or
  Export .tt file (see TEAMTALK .TT FILES).
- More options > Setup Equalizer: the Python version's equalizer (see
  EQUALIZER).
- More options > Import cookies.txt: the Python version's Import cookies (see
  COOKIES.TXT).
- Tap a server to start it. Its row then reads "Gokbu — Running", with the
  channel and song under it. Tap it again to stop it, like Enter or double-click
  on the Python version's list. Several servers can run at the same time; with
  two or more running, "Stop all servers" shows under the list.
- Long-press a server for Start (or Stop), Edit, Log and Delete. Delete asks
  first; a running server is stopped before it's deleted.
- At the very bottom: About (what the app is, its version, and the credit) and
  Update yt-dlp beside it (see UPDATE YT-DLP).
- The first start takes about a minute: the app unpacks yt-dlp and ffmpeg, then
  checks for a newer yt-dlp. That check happens once each time the app opens.
- Log (in a server's long-press menu) shows what that bot is doing, plus the
  app's own lines such as yt-dlp updates and where playlists are saved.
  Copy log puts it on the clipboard.
- Back (the button or the back gesture) asks "Are you sure you want to exit
  Parekoy Music Bot?" with Yes, No and Minimize (see EXIT).

EXIT
- Yes stops every running bot cleanly (logs out and disconnects from TeamTalk,
  stops the always-loaded yt-dlp and the background notification), then closes
  the app completely.
- No closes the question and leaves everything as it was. Back again, or a tap
  outside the question, does the same.
- Minimize sends the app to the background. Running servers keep playing, and
  the notification stays.
- TalkBack reads the question when it opens; the buttons are read as Yes, No
  and Minimize, in that order.

ADMINS, STATUS, LOCK AND RESTART (as in the Python Parekoy Music Bot 3.3)
- Bot admins box (in New Server / Edit): usernames or nicknames separated by
  commas, e.g. "elle, Tester". Like the Python bot, a person is an admin when
  their TeamTalk username or nickname is exactly one of these. Only admins can
  use st, lock, unlock and rs; everyone else gets "Access denied." If the box
  is empty, nobody can use them. Changes take effect the next time the server
  starts.
- st <text> sets the bot's TeamTalk status, e.g. "st Chill vibes here", and
  saves it for that server. st alone clears it: with nothing playing the bot
  then has no status at all (0.1 to 0.6 showed "Ready").
  While a song or station plays, the status is its title; when playback stops,
  it goes back to your st text, or to nothing. As in Python, setting st while
  a song plays shows your text right away, until the next song starts.
  As in Python, the bot's gender is added after the status: " (Man)" or
  " (Woman)"; Neutral adds nothing.
- np replies with what's playing (what st did in 0.1 to 0.6).
- lock locks the bot to admins only: everyone else gets "Bot is locked. Only
  admins can use it." for every command except h and cr. lock again unlocks it
  ("Bot unlocked - everyone can use."), as in Python; unlock also unlocks it.
  The lock is not saved: starting the server again starts it unlocked.
- rs restarts the bot, as in Python: it asks how long to wait (1 = 10 seconds,
  2 = 15, 3 = 20, 4 = 25, 5 = 30 seconds, 6 = 1 minute, 0 = cancel), then the
  reason (0 cancels). It replies "Restart scheduled in 10 seconds. Reason: ..."
  and broadcasts "The bot will restart in 10 seconds. Reason: ..." to the whole
  server every 10 seconds (the bot's account needs the broadcast right; without
  it the countdown still runs and the Log says the broadcast was refused).
  Then it pauses the music, disconnects, waits 5 seconds and connects again.
  Only that server restarts: the app, other servers and the queue stay.
  Different from Python (where rs stops the music): when the bot is back in
  the channel, the song, radio station or link goes on from where it paused.
  See RESTART (rs).

TALKBACK
- Focus moves New Server, your servers, then About and Update yt-dlp.
- Each server row is read as one item, e.g. "Gokbu, Running. In /Music/ on
  gokbu.example.net — Ezra Band - Walang Iba" or "Gokbu, Stopped. gokbu.example.net,
  port 1666", and TalkBack says "double-tap to start" or "double-tap to stop".
- Double-tap and hold opens the long-press menu.
- Start or Stop, Edit, Log and Delete are also in TalkBack's actions menu on
  each server row.

UPDATE YT-DLP
YouTube changes often, and an old yt-dlp stops finding songs. Update yt-dlp gets
the newest yt-dlp release from GitHub, so you don't need a new APK.
- It shows the installed version, then "already up to date", or "Updated yt-dlp
  from X to Y". Without internet it says so and nothing changes.
- The new file is checked against the release's checksum and run once before it
  replaces the old one, so a failed download leaves the old yt-dlp working.
- Running servers switch to the new yt-dlp from their next song: the app
  restarts the bot's always-loaded yt-dlp. You don't need to restart anything.
- Since 1.9.1 you can pick the update channel. Stable (the default) gets the
  tested releases, every few weeks. Nightly gets yt-dlp's newest fixes every
  day: use it when YouTube songs stop playing (for example 403 Forbidden) and
  Stable has no fix yet. The installed version shows which channel it is from.

COMMANDS (private or channel message to the bot)
 <song>    (a space, then the song name) play now
q <song>   add to the end of the queue (q alone shows it)
pn <song>  play next: puts the song (or a playlist link) at the top of the queue
p          resume if paused, or start the song that's playing again
x          pause or resume (pause works too; see PAUSE)
u <link>   play any link (see PLAY A LINK)
n          next song         b         back to the song before
nn         next search result bb       back one search result
s          stop this song: it leaves the queue and the next one plays
           (after x, the next song loads paused until x, like Python)
ss         stop and empty the queue (as in Python; stop_all works too)
ytm        YouTube Music mode (see YOUTUBE MUSIC)
yt         back to regular YouTube
pq         play the queue    pq <n>    play song n of the queue
qd <n>     remove song n     m 2/3/4   play once / repeat one / repeat all
sh         shuffle on/off    xf <sec>  crossfade and blend time (10 by default, 0 = off)
v <0-250>  volume (saved)    np        what's playing
gl         get the link of what's playing
un         autoplay on/off   cr        credits
rf <name>  FM radio station  dl        upload the song as an MP3
fw         follow you        fw <name> follow someone else
fw off     stop following    h         help
il <song>  play from Bilibili.tv (bili works too)
ap <song>  play from Aparat and Aparat Music (aparat works too; see APARAT)
ah <song>  play full songs from Ahangify (ahangify works too; see AHANGIFY)
gm         voice chat with Gemini in this channel (gemini works too; see GEMINI)
gm stop    end the Gemini voice chat
gm mute    mute Gemini; gm unmute resumes listening
gm voice   list Gemini voices; gm voice <name> picks one
gs         Guess the Song (20-second rounds; first to 10 wins)
dj         start/show the device-local DJ schedule; dj stop ends it
pl         list playlists    pl <number> play a playlist
ad         add the song that's playing to a playlist
pln <name> new playlist      del       remove a song from a playlist
glp        send a playlist's .json file to the channel
dlp        download a playlist as a zip of MP3s or MP4s into the channel
wp         download a Wattpad story as TXT or EPUB (see WATTPAD)
ly <title> get lyrics as a TXT file (ly alone: your last song request; see LYRICS)
ai <text>  ask the AI (see AI)
2 to 10    request that many songs at once (see MULTI-SONG REQUESTS)
ded        dedicate a song (ded <name> works too; see DEDICATIONS)
j <sec>    jump to that point  + / -   skip ahead / back 15 s (+30, -30)
t          position and length ct       title of the song that's playing
oras or c  say the time now (see TIME ANNOUNCEMENTS)
pm <name> <message>  private message, kept for later if they're offline
lc         lock your channel  ulc       unlock it
tl <name>  hand your channel lock to someone (see CHANNEL TOOLS)
Admins only (see ADMINS, STATUS, LOCK AND RESTART):
st <text>  set the status     st        clear the status
lock       lock to admins (lock again to unlock)
unlock     unlock             rs        restart the bot
qq         quit: the bot stops and the app closes (quit, qt, exit too; see QUIT)
jail <name> <minutes> [reason]       put someone in jail (see JAIL)
unjail <name> [reason]               let someone out early
jailtime <name> <+/-minutes> <reason> add or take away jail time
jailed     who's in jail and how long is left
br         bring people to your channel (bring, rb, rootmove; see MOVING PEOPLE)
rv         move you to where the people are (see MOVING PEOPLE)
k <off/1/5/30/60>  say the time every so often (k alone shows it)
tm         list the voice packs; tm <n> or tm1, tm2... picks one; tmm = Time
gltt       upload a .tt file for this server and your account

PAUSE (x) - new in 0.16, as in Python
x pauses the song and replies "Paused."; the bot's status becomes "⏸" and the
title. x again replies "Resumed." and the song goes on from where it stopped,
including the few seconds TeamTalk had queued when you paused. p on its own
also resumes ("Playback resumed."); while a song is playing, p on its own
starts it again from the beginning ("Restarted current track."). With nothing
playing, both reply "Nothing is playing yet." A new song (p, n, b, pq, u, rf
and so on) or s ends the pause, so a new song never starts silent. A pause
stays through rs and through a lost connection.

QUIT (qq) - new in 0.24, as in Python
qq is for admins only (quit, qt, exit and global_qt do the same). Anyone else
gets the usual "⛔ Access denied." The bot replies "Bot stopping." where the
command came from (Python's reply starts with a wave emoji, which TeamTalk
can't show, so it's left out like other emoji), logs out and disconnects. Two
seconds later the whole app closes, the same as Python ending its program:
every other server stops too, and the bot does not reconnect. Open the app
again to start the servers.

EMPTY CHANNEL PAUSE - new in 0.23, as in Python
When nobody else is in the bot's channel, the bot pauses the song (the status
shows "⏸" and the title). It checks every 3 seconds, starting 5 seconds after
the app connects. Everyone except the bot itself counts, other bots too, as in
Python. When someone comes into the channel, the song goes on from where it
paused. A song you paused yourself with x stays paused when people come back.
A new song starts playing as usual, and if the channel is still empty it
pauses again within 3 seconds.

YOUTUBE MUSIC (ytm, yt) - new in 0.17, as in Python
ytm replies "Search provider switched to YouTube Music - searches and autoplay
now play official Topic songs only." and the bot remembers it for this server
(it's saved with the server, like the volume). yt switches back to regular
YouTube. Anyone can switch, as in Python.
- Searches (p, q, and n and b in the results) go to YouTube Music's Songs
  search, the same catalog the YouTube Music app shows, and only official
  "Topic" songs (the album versions) are kept. The title shows as
  "Artist - Song". If YouTube Music has no official song for your words, the
  bot says so instead of playing a YouTube video.
- Autoplay picks from YouTube Music's radio for the song that's playing, and
  plays only the Topic version of each pick. It still skips songs that already
  played and the last 6 artists.
- Links (p <link>, u <link>), radio and Bilibili are not changed by ytm.
- The sound: a Topic song plays from the same YouTube servers the YouTube Music
  app uses, in the best audio YouTube gives without a signed-in account: Opus
  format 251, about 120-140 kbps (measured on four songs: 120, 133, 135 and
  137 kbps). Premium's higher quality would need a signed-in Premium account,
  which the app doesn't have.

MOVING PEOPLE (br, rv) - new in 0.16, admins only, as in Python
You have to be in a channel. The bot looks at every other channel with people
in it (not counting you or the bot).
- br (or bring, rb, rootmove): if the people are all in one channel, they're
  moved to your channel at once. If they're in more than one, the bot lists
  each channel with who's in it, by number, and a last number, "Move ALL of
  them to you". Reply with a number.
- rv: you go to the people. One channel: you're moved there at once. More: the
  bot lists the channels and you reply with the number of the one to go to.
  rv doesn't pick the busiest channel by itself.
- Anything that isn't one of the numbers cancels the menu.
- The bot's account needs the right to move users on the server.

AUTOPLAY (un)
un turns autoplay on, un again turns it off ("un on" and "un off" work too).
When it's on and the queue runs out, the bot keeps playing YouTube's own
suggestions: the Mix YouTube makes for the song that's playing, like the Python
bot. It doesn't repeat songs it has played (see NO REPEATS). The setting is
saved for each server.

Different artists (new in 0.15, not in Python): the Python bot takes a random
song from the first half of the Mix. YouTube's Mix for a song often starts
with more songs by the same artist, and each pick's Mix starts with that
artist's songs again, so autoplay could get stuck on one artist (in a test,
Linkin Park's Numb led to 13 Metallica songs out of 15). Now:
- The next song must be by an artist who isn't one of the last 6 that played.
- Every artist in the Mix has the same chance, however many of their songs
  are in it; then one of their songs is picked at random.
- The bot looks at the first 50 songs of the Mix instead of 25.
- When the Mix has no other artist left, it uses the Mixes of the last few
  songs, then the Mix of another artist's song from that Mix. Only when none of
  those has anything new does it pick like Python, and a search by the song's
  title is the last resort when there's no Mix at all.
The artist comes from the channel (Topic and VEVO channels count as the
artist) or from an "Artist - Song" title. A lyric channel's "Song - Artist"
title counts for both names, so that artist is still skipped.

QUEUE (as in the Python Parekoy Music Bot 3.3)
- The queue includes the song that's playing. After p, the first song you
  queue is number 2, and the bot tells you in a private message: Okay, <you>,
  your requested song "..." is on number 2. Please wait.
- q doesn't start the music when nothing is playing. pq plays the queue, and
  pq <number> plays that song.
- p plays at once and empties the queue. It keeps the first five search
  results: nn plays the next one, bb goes back one. nn also empties the queue.
- n plays the next song in the queue, like s. With nothing left in the queue,
  autoplay picks a song when it's on (un); otherwise the music stops. With
  repeat one on (m 3), n still moves on to the next song.
- b goes back to the song that played before, and n then comes back to the
  song you were on, like the back and next buttons of a music player. b twice
  goes back two songs. With nothing playing, b plays the last song again.
  The bot remembers the last 50 songs.
- pn <song or link> (play next) puts the song at the top of the queue, so it
  plays right after the song that's playing. q puts it at the end. A playlist
  link goes in as a block, in its own order. The newest pn plays first. With
  nothing playing, pn plays the song now. With shuffle on, songs added with pn
  still play first.
- qd <number> removes a song. The song that's playing can't be removed.
- m 2 plays each song once (the default), m 3 repeats the song, m 4 repeats
  the whole queue. sh turns shuffle on or off.
- s stops the music and keeps the queue.
- u <link> keeps the queue: when the link's song ends, the queue comes back and
  the song it cut off goes on from where it stopped.
- When a queued song is about to start, whoever queued it gets a private
  message: "Your requested song "..." is coming up next!" (with a note sign in
  front; the TeamTalk Android library can't send the Python bot's emoji).
- Only songs a person queued one by one with q get that message. Songs from a
  playlist (pl <number>, or q with a YouTube playlist link) don't, as in Python:
  pl answers "Playlist loaded" once, and each song just starts.
- There's no limit on the queue, as in Python.
- Kept from Python on purpose: pq abc answers "Usage: qd <number>"; m alone
  shows play once as "1"; qd alone answers "Use 'q <song>' to add to queue.";
  after a u link, p doesn't stop the old queue from coming back when the
  link's song ends.

NO REPEATS
Like the Python bot, autoplay remembers every YouTube video it played for as
long as the server runs (0.8 kept only the last 300). It also skips another
upload of a song that already played, such as the lyric video, the audio
upload or the Topic track of a song you just heard, by matching song names the
way the Python bot's DJ master list does. Python's plain autoplay only matches
the video, which is why the same song could come back a few songs later.

CROSSFADE (xf)
As in Python, songs overlap for 10 seconds by default: the next song loads 10
seconds before the fade, the old song fades out while the new one fades in
(the fade-in is never longer than 10 seconds), and they share one TeamTalk
stream, so there's no gap. xf <seconds> changes it, xf 0 turns it off, and xf
alone shows it. It's saved for each server. Radio and other live streams
never crossfade.
- As in Python, the queue moves on when the next song starts loading: q shows
  the next song as playing while the old one finishes.
- s during the fade stops both songs. p, pq or u during the fade cuts it and
  plays the new song at once.
- If the next song can't be opened for the fade, it keeps its place and starts
  normally when the song playing ends. If it fails again, the queue moves on
  to the song after it, once.
- A song that's still loading when the old one ends starts when it's ready,
  without a fade. Songs and streams with no known length start normally.
- u <link> during the fade: after the link, the queue comes back with the song
  that was fading in, from the start.
- If the server connection drops during a song or a fade, the bot pauses and
  goes on from where it was when it's back in the channel.

PLAY A LINK (u)
u <link> plays a link, as in the Python bot ("Usage: u <url>" without one):
- YouTube videos, Bilibili.tv videos, radio stations and other streams
  (http/https, .m3u and .pls), audio files (for example .mp3), and the other
  sites yt-dlp knows. Radio streams play live and reconnect when they drop,
  like rf. YouTube live streams play too, from a video link, a youtube.com/live/
  link or a channel's /live link (for example youtube.com/@ABSCBNEntertainment/live);
  see YOUTUBE LIVE. A link with no audio gets "Could not play ...: no audio found at
  that link"; a site that can't be reached gets "can't open that link".
- A YouTube playlist link (playlist?list=..., or a video with &list=...) asks:
    1 - Play all now (add to queue): the queue is replaced by the playlist
        and its first song plays.
    2 - Add to an existing playlist: pick one of your saved playlists by
        number. Songs already in it are skipped.
    3 - Save as new playlist: the playlist's own title is suggested. Reply ok
        to keep it, or type another name.
    0 - Cancel
  Your next message is the answer. The saved playlist is a normal .json file in
  the Parekoy/playlist folder, so pl, glp and dlp work with it.
- A YouTube channel link (@name, /channel/, /c/, /user/) queues the channel's
  videos, newest first, and plays the first one.
- p with a link does the same as u, as in the Python bot.
- Up to 1000 songs are read from one playlist or channel.

VOLUME (v)
v <0-250> sets the volume and saves it in the server's Volume box, as the
Python bot does. The bot keeps it after rs, after a dropped connection, after
Stop and Start, and after closing and reopening the app.

TEAMTALK .TT FILES (More options > Import/Export)
.tt is the TeamTalk server file: host, TCP and UDP port, encrypted, username,
password, nickname, status message, channel, channel password and gender.
- Import .tt file: pick the file on the phone (any file shows, since Android
  doesn't know the .tt type). Every server in it becomes a saved server, as in
  the Python bot's Import. A server you already have (same host, TCP port and
  username) is skipped, and the message says which. Files made by the TeamTalk
  app and by the Python bot's Export both work.
- Export .tt file: choose "All servers in one file" (what the Python bot's
  Export does) or one server, then choose where to save it. The file uses the
  TeamTalk app's own layout. Opening a .tt file in TeamTalk on a PC uses only
  the first server in it, so pick one server for that. The TeamTalk Android
  app's import reads every server in a file.
- An empty Channel box (auto follow) is exported without a channel, so TeamTalk
  doesn't join one; a .tt file without a channel imports with auto follow on.
- Volume, crossfade, autoplay and bot admins are Parekoy settings, so they
  aren't in the file. Imported servers start with the usual defaults.
- The file holds the server password in plain text, as TeamTalk's own files do.

COOKIES.TXT (More options > Import cookies.txt) - new in 0.26, as in Python
- Export cookies.txt (Netscape format) on your computer with a cookies.txt
  browser extension while signed in, copy it to the phone, then pick it here.
  It replaces the one imported before.
- The app keeps it in its own private storage: not in the Parekoy folder, not
  in .tt exports, not in the log, and not in Android backups.
- Like Python, YouTube lookups try with the cookies first and then without
  them. It helps with members-only and age-checked videos, and TikTok live,
  only where that account itself has access. It is used from the next song.
- These cookies give access to your account. Don't share the file.

EQUALIZER (More options > Setup Equalizer)
The same equalizer screen as the Python version (Parekoy 3.3), with the same
presets and texts. 1.6 re-tuned the sound behind it (see WHAT'S NEW IN 1.6). Every change plays at once on every running server, and the
settings are one set for all servers, like Python's global_settings.json.
- Preset: Custom, Flat, Small Room, Big Room, Concert Hall, Home Theater,
  Outdoor, TV, In-Car, Studio, Cinema, Bass Boost, Treble Boost, Vocal,
  Electronic, Rock. The room presets (Small Room, Big Room, Concert Hall, Home
  Theater, Outdoor, TV, In-Car, Cinema) add their own room sound (echoes and
  stereo width), as in Python. Switching presets never changes your Custom
  levels.
- The ten bands: 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz and
  16kHz, from -24 to +12 dB. 1.6: 62Hz to 8kHz are smooth bell curves a little
  wider than an octave, 31Hz is a low shelf (all the deep bass) and 16kHz a
  high shelf (the "air"). They can only be moved with
  Custom; with another preset they show that preset's levels and are dimmed.
- Reset All (Custom only): every band back to 0 dB. The room and Dolby Atmos
  stay as they are, as in Python.
- Edit Room... (Custom only): Reverb Amount (0% = no room, the default) and
  Room Width (50% default).
- Enable Dolby Atmos, then Edit...: Enhancement Strength, Spatial Intensity
  and Reverb Amount (50% each by default). It's an Atmos-style effect, not
  real Dolby Atmos (see WHAT'S NEW IN 1.6 for what it does).
- Close saves. The settings are also saved when you leave the screen another
  way, and they come back after rs, after stopping and starting a server, and
  after closing and opening the app.
- TalkBack reads each slider with its name and value, e.g. "31Hz, 3 dB,
  slider". Swipe up or down while it has focus to move it: 1 dB on the bands,
  5% on the room and Atmos sliders.
- There are no chat commands for it, as in Python.
- Like Python, each song gets the equalizer before the volume, so both songs
  of a crossfade, radio, u links and playlists all play with it.
- Flat, Studio, or Custom with every band at 0 and no room or Atmos, plays the
  sound untouched.

WATTPAD (wp)
Copied from the Python 3.3 bot's wp command. Type wp in a private message or
in the channel, then answer each question in the same place. Type cancel at
any question to stop.
1. "Paste your Wattpad story link:" - a link with wattpad.com/story/ or
   wattpad.com/v/ in it. Anything else gets "Invalid Wattpad link."
2. "Format: 1. TXT  2. EPUB" - 1 or txt makes a .txt file. 2, epub or pdf makes
   an EPUB file (.epub), like the Python bot, whose choice 2 also makes an EPUB
   (Python's menu calls it PDF; since 0.16 the app says EPUB).
3. EPUB only: "Include images? 1. Yes  2. No" (yes, y, e, 1 / no, n, h, 2).
4. "Deliver via: 1. Email  2. Telegram  3. Upload to Channel"
   - 1 asks "Enter your email address:" and emails the file.
   - 2 asks "Enter your Telegram username:". Like the Python bot, it takes only
     a numeric Telegram chat ID (the user must have started the bot's Telegram
     bot first). Anything else gets "Invalid Telegram username."
   - 3 answers "Processing Wattpad story...", then uploads the file to the
     bot's channel: "Uploading <file>..." and "Done! Uploading '<file>'." The
     file is removed from the channel after 3 minutes, as in Python.
The file is named after the story title, like the Python bot (for example
adventure-time-1.epub). Errors from Wattpad come back as "Error: ...".

Email and Telegram use the Python bot's settings, read from global_settings.json
in the Parekoy folder (next to the playlist folder). You can copy the PC bot's
global_settings.json there, or make one with these keys:
  {"gmail_sender": "yourbot@gmail.com", "gmail_app_password": "your app password",
   "smtp_host": "smtp.gmail.com", "smtp_port": 465,
   "telegram_bot_token": "123456:ABC..."}
Port 587 uses STARTTLS, any other port uses SSL, as in Python. Without these
keys, wp says the same "not configured" message as the Python bot.

RESTART (rs)
rs asks for the delay and the reason exactly as in Python (see ADMINS, STATUS,
LOCK AND RESTART). What happens to the music is different from Python:
- The song only pauses. When the bot is back on that server and in its
  channel, the same song goes on from where it stopped. The queue, m, sh,
  autoplay, crossfade, volume and equalizer stay as they were.
- TeamTalk holds about 3 seconds of audio before listeners hear it. That part
  would be lost when the bot disconnects, so the bot sends it again when it's
  back, and listeners don't miss anything.
- A song that was still loading keeps loading. A crossfade that was under way
  goes on and finishes after the restart.
- Radio (rf, or a radio link played with u) connects to the stream again and
  goes on live.
- Closing the app or pressing Stop still ends the music, as in Python: only
  rs (and a dropped connection) pause and resume.

LYRICS (ly)
Copied from the Python 3.3 bot's ly command (lyrics works too). It searches
Genius, then Musixmatch, then Lyrics.ovh, like Python.
- ly <title> searches that song. "Song by Artist" or "Artist - Song" works
  best. ly alone uses your last song request; with none it replies "No recent song
  to search lyrics for. Use 'ly <song title>' to search for a specific song."
- The bot answers "Searching lyrics...", then "Lyrics not found." or which
  site has them. If more than one site has them, it asks "Which source would
  you like to get the lyrics from?" with a numbered list.
- Then it asks "How would you like to receive it? 1. Upload to channel
  2. Email 3. Telegram".
  - 1 uploads "<Song> - Lyrics.txt" to the bot's channel and removes it after
    3 minutes, as in Python.
  - 2 asks "Enter your email address:" and emails the TXT file.
  - 3 asks "Enter your Telegram username:". As in Python (and wp), it takes
    only a numeric Telegram chat ID; anything else gets "Invalid Telegram
    username."
- A wrong answer asks the same question again. cancel stops it at any
  question ("Cancelled.").
- The TXT file has the title, a line of = signs, then the lyrics, as in Python.
- Email and Telegram use the same global_settings.json as wp (see WATTPAD).
- As in Python, Genius lyrics sometimes start with a line of page text (for
  example "30 ContributorsTranslationsEnglish"); the Python bot keeps it too.
- Genius and Musixmatch block some networks (error 403); Lyrics.ovh is then
  the only site that answers.

AI (ai)
Copied from the Python 3.3 bot's ai command: ai <question> asks Google Gemini
through the same free address the Python bot uses, with no API key. The bot
says "Thinking...", then the answer, split into several messages when it's
long, the same way as Python. ai alone replies "Usage: ai <question>".
- No answer: "I couldn't find an answer." An error: "AI error: ...".
- Like Python, it waits 20 seconds for an answer and tries 3 times, 2 seconds
  apart. The free address often takes 20 to 47 seconds to answer, so, like
  the Python bot, ai often ends with "AI error: The read operation timed
  out" after about a minute. Asking again usually works.

YOUTUBE LIVE
- p or u with a YouTube live link plays the live stream. A channel's /live link
  plays what that channel has live now (Python treats it as a channel list).
- Search words that ask for a live stream play one that's live right now: the
  word "live", "livestream" or "24/7" in p, q or a multi-song request (for
  example p kapamilya online live). The bot uses YouTube's own Live filter and
  takes a stream whose title or channel has at least half of your other words.
  If none fits, the normal search plays, so "p queen bohemian rhapsody live"
  still plays the Live Aid recording. This works in YouTube Music mode too.
  Python takes the first normal result, which for "kapamilya online live" is a
  7-second clip.
- A live stream can't jump or skip (j, +, -), and t shows the time as (Live).
- If a live stream drops, the bot gets a fresh link and plays on, up to 10 times
  in a row. When YouTube says the stream has ended, the next song plays.
- Fixed in 0.23: on the phone every YouTube live stream failed with "Error
  opening input files: Invalid data found when processing input". YouTube
  sends live audio as AAC in files named .ts, and the phone's ffmpeg (7.1.1)
  refuses a file whose contents don't match its name. The bot now tells
  ffmpeg to accept them (-f hls -extension_picky 0) for live playlists only.

JAIL (copied from the Python bot)
Put a file named filter.txt in the Parekoy folder, next to the playlist
folder: one banned word or phrase per line. Lines starting with # and empty
lines are skipped, and case doesn't matter. The bot reads it each time it logs
in to a server (start, rs or a reconnect), and again within about 5 seconds
whenever the file is added, changed or removed, so an edit works without a
restart. The Python bot's file name, filtermessages.txt, works there too. With
no filter.txt, nobody is jailed or kicked, as in Python. The app never makes
this file for you.
- Several words on one line, split by commas, count as separate words, as in
  Python: "badword, other bad" bans "badword" and "other bad".
- The name can have any capitals (Filter.txt) or a doubled extension
  (filter.txt.txt, which a PC that hides extensions makes easily). The file may
  also be inside the playlist folder. UTF-8 (with or without a BOM), Notepad's
  "Unicode" (UTF-16) and Windows line endings all work.
- The app must be allowed to use the Parekoy folder ("Allow access to manage
  all files" on Android 11 and newer). Until it is, the bot uses a private
  folder inside the app and can't see your filter.txt.
- filter (bot admins) says how many banned words were loaded and from which
  file, or why none were (no file, or no file access). filter reload reads the
  file again now. The log screen shows the same line ("Filter: ...") each time
  the file is loaded.
- A banned word anywhere in a channel message or a private message to the bot
  sends that person to jail. The bot announces it in their channel, sends them
  a private message, and doesn't run the message as a command.
- First time: 5 minutes. Second time: 10 minutes. Third time: kicked from the
  server, and kicked again each time they log back in until the bot restarts.
- The jail is a channel named "jail". If the server has one (any case), the bot
  uses it and never deletes it. Otherwise the bot makes /jail and deletes it
  when the last person is out. If it can't make the channel, it kicks instead.
- Someone who leaves the jail is put back. Logging out and back in doesn't help.
- When the time is up, they go back to the channel they were in.
- Someone who isn't jailed and goes into the jail is sent back.
- A username or nickname with a banned word is kicked when they log in or join
  a channel, with a warning. As in Python, changing the nickname alone isn't
  checked until their next log in or channel join.
- Someone who logs back in while jailed, or is kicked, gets the message once,
  even though logging in and joining a channel both check them.
- Other Parekoy Android bots are never jailed for their messages.
- Bot admins can jail people by hand (the Python bot does this from its Server
  Browser, which the app doesn't have): jail <name> <minutes> [reason],
  unjail <name> [reason], jailtime <name> <+/-minutes> <reason> (the reason is
  needed, as in Python), and jailed. <name> is a nickname or username.
- The bot needs to be an admin on the server to make the channel, move people
  and kick.
- Different from Python: emoji like the lock sign are left out of TeamTalk
  messages, as elsewhere in the app; a person the bot just put in the jail
  doesn't also get the "still serving jail time" message (Python sends both).

FOLDER LAYOUT (on the phone)
Parekoy/
  playlist/      your playlists (.json)
  filter.txt     banned words for the jail (optional; see JAIL)
  Bot Clock/     time voice packs (optional; see TIME ANNOUNCEMENTS)
    Time/        pack 0 (tm or tmm)
    Time 1/      pack 1 (tm1), Time 2/ is tm2, and so on
Nothing for these is bundled in the app: with no Bot Clock folder, oras says
there's no voice pack, and with no filter.txt nobody is jailed.

MULTI-SONG REQUESTS (2 to 10) - new in 0.18, as in Python
Type a number from 2 to 10 (2 Double, 3 Triple, 4 Quad ...). Choose "Just me"
or a shared playlist where everyone in the channel takes turns: say "skip" to
pass your turn, or wait 2 minutes and your turn passes. The host can cancel
with 0, and only one shared playlist runs at a time. Before it goes in you can
confirm, or change a song with c1, c2 and so on. You choose a broadcast or a
channel message for the announcement (a channel message if the server doesn't
allow broadcasts). With nothing playing, the first song starts at once;
otherwise the songs go next, in order.

DEDICATIONS (ded) - new in 0.18, as in Python
ded (or ded <name>) asks who the song is for, the song and your message. The
"Song Dedication" message is sent the moment the song starts, crossfade too.

MOVING AROUND IN A SONG (j, +, -, t, ct) - new in 0.18, as in Python
j <seconds> jumps (j 90 = 1:30), + and - skip 15 seconds (or +30, -30), t says
where the song is and how long it is, ct says the title. A paused song stays
paused after a jump. Different from Python: jumps refuse live radio, j past the
end lands 1 second before it and says where, and an unknown command replies
"Unknown command. Type h for help." (Python says nothing).

TIME ANNOUNCEMENTS (oras, c, k, tm) - new in 0.19, as in Python
Put voice packs in Parekoy/Bot Clock: "Time" is pack 0, "Time 1" is pack 1 and
so on, with the same file layouts as the Python bot (hrsXX.mp3 / minXX.mp3,
or the Hour, Minute and voice folder layouts). oras or c says the time now.
k 1, k 5, k 30 or k 60 says it every 1, 5, 30 or 60 minutes (k off stops it,
k alone shows it); other numbers get the usage line, as in Python. tm lists
the packs, tm <n> or tm1, tm2... picks one, and tmm goes back to Time. k and
the pack are saved for each server. k and tm are for admins, as in Python.
The time is spoken over the music, and since 0.23 the music stays at full
volume (0.19 to 0.22 turned it down to 15%); with nothing playing, or while
paused, it plays on its own.

CHANNEL TOOLS (pm, lc, ulc, tl, gltt) - new in 0.19, as in Python
- pm <name> <message> sends a private message from the bot ("Message from
  <you>:"). If nobody by that name is online, it's kept and delivered when they
  log in or join a channel. Kept messages are lost if the app closes, as in
  Python.
- lc locks your channel (not the root channel). Anyone who walks in is sent
  back to where they were, and you get "<name> wants to join your locked
  channel" and answer 1/Y to allow or 2/N to deny. People you allowed can come
  and go after that. If you leave the channel, the lock goes away.
- ulc unlocks it (you or an admin). tl <name> hands the lock to someone in the
  channel, together with any request still waiting.
- gltt (admins) makes a .tt file for this server with your account and uploads
  it to the bot's channel (an older copy is replaced).
- Different from Python: while a join request waits, the owner's other
  commands still work (only 1/Y/2/N answer it). "re" (private channels) is
  not in the app.

WHAT'S NEW IN 1.9.4
- This version changed song requests to a message starting with a space. In
  1.9.7 that special form is removed; use p <song> to play a song now.
- Signing: app/build.gradle signs every build (debug and release) with
  signing/debug.keystore and reads the passwords from
  signing/keystore-passwords.txt, never with the computer's own
  ~/.android/debug.keystore. A build from any computer has SHA-256
  436bbb34a14a586da77fae4e66f795570c296ad92432ab302170eec330b915ef, the same
  key as 1.0 to 1.9.3, so it installs over the app. The build stops if the
  keystore is missing.
- build.bat (Windows) and build.sh (Linux/macOS): the first run sets up Java 17,
  the Android SDK and Gradle in ./tools without admin; later runs only build.
  The APK's key is checked with apksigner and the APK is copied to ./output.
  See BUILD-README.txt. A Gradle wrapper (gradlew, gradlew.bat) was added.
- Bots stopping after about an hour or in the background (OPPO, realme C30s,
  TECNO, signal 9 with no warning): while bots play, a watchdog alarm is moved
  ahead every 4 minutes. If the phone kills the app without a word, the alarm
  is left behind and brings the bots back within 12 minutes, even when the
  phone dozes (setAndAllowWhileIdle). It also puts the notification and the
  foreground state back if the phone dropped them. A normal stop cancels it.
  As before, Android 12 and later allow this only with battery optimization
  off. No new setting.
- Android 10 update failing with a different key: the updater now says plainly
  that the Parekoy on the phone came from another copy with another key, and
  how to move to the real one without losing servers (export the .tt file,
  uninstall, install from GitHub, import). The key is not changed.
- Slow replies (some Samsung phones): a command that holds up the bot for 1.5
  seconds or more is written in the Log with its name and time, so a copied
  Log shows which command was slow.
- "Bots running: not known" in the exit notes: the run's first note is now
  saved at once (it could be lost when Android closed the app in its first
  second), and a run with no note says why.
- The OK, Cancel, Yes and No buttons on the Merge Server, Listen, Server View,
  updater and other dialogs were Android's or fixed English: they now come
  from the language files like every other text.

WHAT'S NEW IN 1.9.3
- Phones with little memory: a realme C30s (Android 12 Go) running six bots
  was closed by Android for low memory after about 12 minutes, and the bots
  came back by themselves, again and again. The app itself used only 57 MB;
  the memory went to the music decoder (one ffmpeg for each playing song),
  whose loudness leveling alone took about 50 MB per song. On phones with
  Android Go, or with 3 GB of RAM or less, Parekoy now levels songs in a
  lighter way (about 12 MB per song), uses ffmpeg's lighter resampler, looks
  up two songs at a time instead of three, and gives memory back when Android
  asks. Every other phone keeps the same sound as 1.9.2. There is no setting:
  the app finds this by itself.
- On a phone with 4 GB of RAM or less, the app says when it opens: "You have
  a 3 GB RAM phone. Run up to 5 bots at the same time..." (the numbers are the
  phone's). It shows once for each version of the app. Starting more bots
  than that gives a short note; the bot still starts. Suggested bots: 2 GB: 3,
  3 GB: 5, 4 GB: 4 (6 on Android Go, which uses the lighter leveling).
- Fixed: on Android 15 (seen on a TECNO), the app crashed right after an
  update from inside the app ("Unable to instantiate receiver ...
  AppUpdater$InstallResult").
- Fixed: the line "Earlier, Parekoy was closed at" sometimes said "Bots
  running: not known" when Android had closed Parekoy more than once since it
  was last opened. Each closed run now has its own count. The Phone line also
  says the phone's RAM and whether the low-memory mode is on.
- 32-bit phones (armeabi-v7a): the 32-bit ffmpeg, yt-dlp and TeamTalk were
  checked; they play a whole song.

WHAT'S NEW IN 1.9.2
- Translations now cover the whole app. Every screen, button, dialog, toast,
  notification and TalkBack label goes through the language file, and so do
  the Log screen's lines, the Merge Server screen, and the Update yt-dlp
  messages ("Checking GitHub for the newest yt-dlp", "yt-dlp is already up to
  date (version ..., Nightly channel)"), which stayed English in 1.9.1. A log
  you copy stays in English, so it can be read by anyone you send it to.
  template.txt has about 580 new lines; the lines of 1.9.1 keep their names,
  so a translation you made still works and only the new lines show English.
- en.txt: the language folder now also has en.txt, every English text of the
  app (the same lines as template.txt). Parekoy writes it again after each
  update. An en.txt you made yourself is never written over.
- When the phone closes Parekoy and the bot comes back, it goes back to the
  channel it was in, then plays the same song from where it stopped (1.9.1
  brought back only the song).
- The Log now says why and when the phone closed Parekoy. The next time the
  app starts, it writes a line that starts with "Earlier, Parekoy was closed
  at", with Android's reason (low memory, too much battery use, killed,
  frozen in the background...), how long the app had been running, how many
  bots were playing, and the phone and its battery setting. On Android 10 and
  older, or when the phone keeps no record, it says when Parekoy was last seen
  running. This helps with phones (an OPPO) that closed the bot after about an
  hour. See RUNNING IN THE BACKGROUND.
- Faster replies on some phones (seen on Samsung): after the yt-dlp update
  when the app opened, yt-dlp ran at low priority for the rest of the session,
  so song lookups were slow. It now runs at normal priority. The log is now
  written to storage in the background, so writing it no longer holds up the
  bot's replies.

RUNNING IN THE BACKGROUND (OPPO, SAMSUNG, XIAOMI)
Some phones close apps to save battery even when they show a notification.
More options, Let the bot run in the background shows the steps for your
phone. In short:
- Oppo, realme and OnePlus (ColorOS): Settings, Apps, Parekoy: turn on Allow
  auto launch (or Auto-start) and Allow background activity, and set Battery
  to Don't optimize (on newer phones: Battery usage, then allow foreground and
  background activity). In Settings, Battery, More settings, turn off Sleep
  standby optimization and Optimize battery use; otherwise the phone can close
  Parekoy after about an hour with the screen off. Lock Parekoy in the recent
  apps screen.
- Samsung: Settings, Apps, Parekoy, Battery: Unrestricted. In Settings,
  Battery, Background usage limits: Parekoy must not be under Sleeping apps or
  Deep sleeping apps; add it to Never sleeping apps, and turn off Put unused
  apps to sleep. Power saving slows the phone and the bot's replies, so leave
  it off while the bot runs.
- Xiaomi, Redmi and POCO: Settings, Apps, Parekoy: turn on Autostart, set
  Battery saver to No restrictions, and in Other permissions allow Start in
  background. Turn off Ultra battery saver while the bot runs. Lock Parekoy in
  the recent apps screen.
- On every phone: keep it plugged in, leave the Parekoy notification on, and
  don't swipe Parekoy away from the recent apps.
- Memory: if the line says "low memory", run fewer bots at the same time. On a
  phone with 4 GB or less, the app says how many when it opens.
- If it still happens, open the Log after the app starts again and look for
  "Earlier, Parekoy was closed at": it says Android's reason and how long the
  app had run. Copy the log and send it to the developer.

WHAT'S NEW IN 1.9.1
- Languages are now files you add. English is built in, and no other
  language comes with the app any more. The Parekoy folder has a language
  folder with template.txt (every text of the app and the bot, in English)
  and a README. Copy template.txt, rename the copy after the language (fa.txt,
  es.txt, fil.txt), translate the text after each = sign, and set
  language.direction to rtl for Persian, Arabic, Urdu or Hebrew. Then pick it
  in More options, Language (the app's screens) and in Edit server, Bot
  language, or with cl (the bot's messages). A line that's missing, or whose
  placeholders don't match the English, stays English. The app no longer
  follows the phone's language.
- New commands, admin only, saved for the server:
  cm on / cm off (cm alone switches): the bot answers song requests and other
    commands sent by private message in the channel instead (queued notes,
    now playing, search results). Errors, help and admin replies stay private.
  cn <name>: changes the bot's nickname now; cn alone goes back to Parekoy.
  bm <message>: sends a broadcast message to the whole server (the bot's
    account needs the broadcast right on the server).
  setmotd <text>: sets the welcome message; setmotd off turns it off;
    setmotd alone shows it.
  cl: lists the languages; cl <number or name> picks one for the bot.
- Edit server has two new boxes: Status message (the same as st) and Send
  replies to the channel (the same as cm).
- Update yt-dlp can use the Nightly channel (see UPDATE YT-DLP).
- Filo: videos that started with an error or no sound now play. Filo keeps
  some videos under an older upload's address; the bot now asks the video's
  own page for the stream Filo's player uses, then its MP4.
- Fixed: ffmpeg, the music decoder, crashed on some songs as they ended
  (Assertion best_input >= 0 failed). The music kept going, but it filled the
  crash reports. A crash report now also has the ffmpeg command and its last
  output.
- Updates come from GitHub releases, and the download's percent is spoken
  (see UPDATES).

WHAT'S NEW IN 1.9
- fl <search words or Filo link> searches and plays Filo videos (ifilo.net);
  nn and bb go through the results.
- ffmpeg no longer crashes each time a song ends or stops (seen on some
  Samsung phones).

WHAT'S NEW IN 1.8.1
- Fixed: the app could close ("keeps stopping") a few seconds after a Gemini
  voice chat (gm) started while no music was playing. The bot was reading
  Gemini's voice wrongly in the part that plays sound with no song on. Gemini
  now works with no music, with music, and over the Bot Clock voice, on mono
  and stereo channels. If that part of the sound ever hits a bad piece again,
  the bot skips that piece and keeps going instead of closing.
- Ahangify: songs that failed with "Ahangify has no file for this song (it
  answered 404 when asked to prepare it)" should now play. The bot now gets
  the song's file the same way Ahangify's own player does, with your account,
  and only asks Ahangify to prepare a song when it really has no file yet.
- Ahangify: when one copy of a song can't play, the bot tries up to 3 copies
  with the same name, skips copies that turn out to be the same file, and the
  final message says how many copies it tried.
- New ahangify_debug.log in the Parekoy folder: one line for each request the
  bot sends to Ahangify (what it asked, Ahangify's answer and how long it
  took). Passwords, cookies and links that could sign someone in are hidden.
  If an Ahangify song still won't play, send this file to the bot's owner.

WHAT'S NEW IN 1.8
- New: gm (or gemini) starts a voice chat with Gemini, Google's AI, in the
  bot's channel. Everyone in the channel can talk to it and hear its answers.
  gm stop ends it. The owner adds a Gemini API key in More options first. See
  GEMINI.
- Crash reports: each crash is reported once, and the report says which
  version actually crashed and when ("Crashed in"), not the version that
  wrote the report. A crash from before an update or a reinstall no longer
  shows up as a crash of the new version. Updating the app or force-stopping
  it is never reported as a crash.
- Faster opening: the app no longer waits for the yt-dlp update check before
  it shows up, and it checks for crash reports in the background.

WHAT'S NEW IN 1.7
- Aparat videos: ap now searches aparat.com videos, like a YouTube search,
  and plays their sound. Before, ap mixed in Aparat Music songs first, so
  videos hardly ever came up. Aparat Music songs have their own command now:
  apm (or aparatmusic). See APARAT.
- Ahangify: songs that ah found but couldn't play ("that song isn't on
  Ahangify any more") now play. The bot was asking Ahangify for the song's
  file the wrong way, and Ahangify answered "not found". It now asks the same
  way Ahangify's own website does, prepares songs Ahangify hasn't saved yet,
  and tries another copy of the song if one copy fails. When a song really
  can't play, the message says the real reason. See AHANGIFY.

WHAT'S NEW IN 1.6.1
- Fixed the static (crackle, "garalgal") that 1.6 added to the music on every
  preset, every volume and every song. TeamTalk often says "full, try again"
  when the bot sends sound; in 1.6 every retry ran the sound through the new
  limiter again, so each piece of sound started with a small jump, about 25
  clicks a second, heard as static. Now each piece is processed once and the
  same sound is sent again. The 1.6 sound improvements stay.
- Safety net: if a phone is too slow for the full sound path, the bot switches
  by itself to a lighter one (a simpler converter and peak limiter) instead of
  crackling. It writes that in parekoy_audio.log.
- Sound log: parekoy_audio.log in the Parekoy folder gets one line every 10
  seconds while music plays: the song, the sound format received, the
  converter in use, how hard the phone is working, how full TeamTalk's queue
  is, gaps, peaks and clipping. If the sound is ever wrong, send this file. It
  keeps about the last 500 KB (older lines move to parekoy_audio.old.log).

WHAT'S NEW IN 1.6
Better sound, above all with the equalizer on.
- Cleaner sound: the whole sound path now works in high precision and only
  becomes normal 16-bit sound at the very end, with dither (smooth, no grit
  in quiet parts). Songs are converted to TeamTalk's 48 kHz with SoX's
  high-quality converter (the app's ffmpeg has it built in).
- New peak limiter: it looks 3 ms ahead and catches peaks before they
  happen, including the peaks between samples that cause crackle after
  TeamTalk's Opus. Ceiling -1 dB (true peak). Before, loud songs at high
  volume were flattened against the ceiling thousands of times per song,
  which sounds like crunch; that's gone.
- Volume above about 55 bends gently instead of climbing hard: v100 is now
  about +9 dB instead of +15 dB, so v70 to v100 stay loud but don't drive the
  sound into distortion. v55 and below are unchanged.
- Every preset re-tuned: Small Room, Big Room, Concert Hall, Home Theater,
  Outdoor, TV, In-Car, Studio, Cinema, Bass Boost, Treble Boost, Vocal,
  Electronic and Rock. No more boosting the muddy 250 Hz zone, no harsh peaks
  at 2-4 kHz, softer highs (no fizz), and the deepest rumble below 28 Hz is
  cut on bass presets so the bass is tight and punchy.
- Every preset (and Custom) is automatically kept about as loud as Flat, so
  switching presets doesn't just make it louder, and the limiter isn't pushed.
- Room presets sound like a space instead of a metallic echo: the echoes are
  darker, have no bass, and are slightly different left and right.
- Dolby Atmos is now an Atmos-style effect done properly (it's not real Dolby
  Atmos): wider stereo, but only above 160 Hz, so the bass and the voice stay
  in the centre and nothing is lost on one phone speaker; a light sense of
  space; a tight, full low end with a little extra bass you can hear on small
  speakers; open, smooth highs; and a light two-band compressor for punch.
  If the bot's channel is set to mono, it skips the widening.
- Unchanged: instant volume (1.4), the blend and crossfade (1.5.1) and the
  watchdog.

WHAT'S NEW IN 1.5.1
- Fixed: with a short crossfade (xf 0 to 3), asking for a new song could leave
  up to 3 seconds of silence before it. Now the song playing always keeps going
  until the new one has sound, and the fade lasts your full crossfade time.
- Fixed: if a new song was slow to arrive or stopped in the middle of the fade,
  the old song could fade into silence or stay half as loud. Now it keeps
  playing, and if the new song stops sending for 8 seconds it's dropped: the
  old song comes back to full volume, the bot says the new song couldn't keep
  playing, and t and Now Playing show the old song again.
- Fixed: a new song shorter than the crossfade no longer leaves the music
  stuck at low volume; the queue simply moves on when it ends.
- Songs that start with a moment of silence now fade in on their music, so a
  short fade doesn't leave a gap.
- t shows the right time during a fade, instead of 00:00 / 00:00.

WHAT'S NEW IN 1.5
- No more silence when you ask for something new. Before, p stopped the song
  that was playing and there was silence while the new song was looked up. Now
  the song playing keeps going at full volume until the new song is ready, then
  it fades out while the new one fades in. The new song comes in as soon as
  YouTube answers.
- This works for everything that starts a new song or station: p, u, ap
  (Aparat), ah (Ahangify), il (Bilibili), YouTube Music searches, links,
  playlist links, YouTube Live, rf (radio), nn and bb (search results and radio
  stations), n, b and s.
- The fade uses your crossfade setting (xf). With xf 0 it's a quick
  0.3-second fade, so the music still never stops dead.
- If the new song can't be found or won't play, the song playing just keeps
  going and the bot tells you what went wrong.
- If you ask for two songs quickly, the last one you asked for plays. The one
  in between is skipped.
- q and pn still only add to the queue. x (pause) and ss (stop all) still stop
  right away. With nothing playing, or when paused, a new song starts at once
  like before.
- Easier to see for low-vision users: every box on the New Server and Edit
  server screens, Proxy, Ahangify account and the password boxes now has its
  name written above it, and it stays there while you type. Where it helps,
  there's a short line under the name, like "TCP port, usually 10333".
  Check boxes say On or Off. Text is dark on white, buttons are bigger and
  easier to tap, and long screens scroll, so nothing is cut off even with the
  phone's biggest font. TalkBack reads the same names.
- The server list shows each server's status in words on its own line:
  Running, Stopped, Connecting..., Reconnecting... or Stopping..., with a
  symbol and colour too. The top of the list says how many servers are
  running, for example "1 of 3 servers running".
- The update check works now. Android blocked the plain-http update address
  in 1.4.

WHAT'S NEW IN 1.4
- New ah <search words or link> (or ahangify): plays full songs from Ahangify.
  It needs a free Ahangify account, added once on the phone (see AHANGIFY).
  nn and bb go through the results; Ahangify links work with q and pn too.
  Without an account, ah says so instead of playing 30-second previews.
- New Proxy setting for places where YouTube is blocked, like Iran (see PROXY).
- Volume changes are heard right away. Before, v took about 3 seconds to be
  heard, because the music already sent to TeamTalk played out at the old
  volume first.
- MOTD: each server can have a welcome message, like in the Python bot (see
  MOTD).
- The music notes are gone from the bot's messages, like "Now Playing".
- The first Start after opening the app logs in right away. yt-dlp and ffmpeg
  now get ready in the background as soon as the app opens; a song asked for
  before they're ready waits a moment instead of failing.
- Updates: the app tells you when a new version is out, shows what's new, and
  asks Yes or No (see UPDATES).

AHANGIFY
- ah <words> searches Ahangify and plays the first song in full. nn plays the
  next result, bb the one before. ah <link> plays an ahangify.com/songs/...
  link, and q <link> and pn <link> queue it.
- Ahangify is free, but full songs need an account. On the phone, open More
  options, Ahangify account, enter the Ahangify username (or email) and
  password, and tap Sign in. The app keeps you signed in, and signs in again
  by itself if Ahangify signs you out. Sign out removes the login from the
  phone.
- Ahangify often has several copies of the same song. If the copy ah picked
  can't be played, the bot tries the next copy with the same name by itself
  (up to 3), and says so.
- When a song still can't play, the bot says why: the account needs signing
  in again, Ahangify couldn't be reached, Ahangify has no file for that copy,
  it only plays in Iran, or Ahangify took too long to prepare it. If it tried
  other copies, the message says how many.
- ahangify_debug.log in the Parekoy folder lists each request the bot sent to
  Ahangify and what Ahangify answered, with passwords, cookies and sign-in
  links hidden. Send it to the bot's owner when an Ahangify song won't play.
- Accounts made with Telegram, Google or Apple have no password at first. Set
  one in your profile on ahangify.com, or sign in on ahangify.com in a browser,
  export cookies.txt, import it in More options, Import cookies.txt, and tap
  Use cookies.txt on the Ahangify account screen.

PROXY
- For listeners where YouTube is blocked. Open More options, Proxy, turn on
  "Use a proxy for YouTube", choose HTTP or SOCKS5, and enter the host, port,
  and username and password if your proxy needs them. Your proxy provider
  gives you these. Tap Test proxy to check that YouTube answers through it,
  then Save.
- Only YouTube goes through the proxy: searches, song lookups and the music
  itself. TeamTalk, radio, Aparat and Ahangify go straight out as before.
- It's one setting for the whole app (all servers), kept on the phone.

GEMINI (VOICE CHAT)
- Gemini mute silences Gemini and restores normal music volume while Gemini keeps listening; Gemini unmute resumes interaction. Other Gemini commands are ignored while muted, except unmute and stop.
- gm voice lists the available Live API voices; gm voice <name> selects one for the next connection. Voice preference is stored on this phone.
- Type gm (or gemini) and talk: Gemini, Google's AI, hears everyone in the
  bot's channel and answers out loud in the channel, in the language you speak
  (Tagalog, English, Persian and more). When a new person starts talking,
  Gemini is told their name, so it can answer people by name. If two people
  talk at once, Gemini hears them together, like one microphone in a room.
- While the chat is on, the music plays quieter, and goes lower still while
  Gemini talks. It comes back up smoothly when the chat ends.
- gm stop (or gemini stop) ends the chat; anyone in the channel can type it.
  It also ends after 2 minutes with nobody talking and Gemini quiet, or when
  everyone else has left the channel. Only one chat runs at a time per bot.
- Long chats carry on by themselves when Google moves the chat to a new
  connection (about every 10 minutes).
- The bot's owner needs a Google AI (Gemini) API key. Get one free at
  aistudio.google.com (sign in with Google, then Get API key). In the app,
  open More options, Gemini API key, paste it, and tap Save. It's kept on the
  phone (encrypted where the phone supports it), shown hidden, and never sent
  to the channel or written in the logs. One key for all servers.
- A free key works, but Google limits how much it can be used. When the limit
  is used up, the bot says "Gemini's free limit is used up for now, try again
  later", ends the chat and brings the music back. Google may charge for use
  beyond the free allowance if billing is turned on for the key.
- Google doesn't offer Gemini in some countries (Iran, for example). There it
  only works with a VPN on the phone, and without one the bot says Google
  refused the chat.

MOTD
- In the server's settings (tap Edit), the MOTD box is a welcome message.
  When someone comes into the bot's channel, the bot says in the channel:
  "Welcome <their name>, <your MOTD>".
- Each person is welcomed once while the bot runs (by username, or nickname
  if they have none). Leave the box empty to turn it off.
- Like the Python bot: people whose name is on the jail's filter aren't
  welcomed.

UPDATES
- When the app opens, it checks for a new version. If there is one, it shows
  what's new and asks Yes or No. Yes downloads it, checks that it's the real
  Parekoy signed with the same key, and opens Android's installer. Your
  servers and settings stay. No asks again the next time the app opens.
- The first time, Android asks you to allow "Install unknown apps" for
  Parekoy. The app explains and opens that setting for you.
- More options, Check for updates checks right away.
- If there's no internet or the update site is down, nothing is shown and the
  bot works as usual.
- Since 1.9.1 updates come from Parekoy's GitHub releases
  (github.com/Walter0506/PareKoy-Music-Bot.apk). Until a release is there, the
  app says it's up to date.
- While an update downloads, the percent shows on screen and in the
  notification, and your screen reader (TalkBack, Jieshuo) says it every 10
  percent, then "Download complete" before Android's installer opens. With no
  screen reader on, the phone's text-to-speech says it.

WHAT'S NEW IN 1.3
- New ap <search words or link> (or aparat): plays from Aparat, Iran's video
  site, and Aparat Music, its music site. Persian or English words both work.
  Songs from Aparat Music come first, then Aparat videos. nn and bb go through
  the results. ap with an Aparat or Aparat Music link plays that link, and the
  links also work with q, pn, p and u.
- YouTube starts faster: a YouTube link now starts in about half a second, and
  a search in a little over a second (about twice as fast as 1.2). The bot
  remembers the songs it looked up for a while, so b, n and replays start
  right away.

APARAT
- ap <words> searches Aparat videos, like a YouTube search, and plays the
  sound of the first video. nn plays the next result, bb the one before.
  (aparat works too.)
- apm <words> searches Aparat Music songs instead and plays the first one;
  nn and bb go through the rest. (aparatmusic works too.)
- ap <link> or apm <link> plays an aparat.com/v/... video or an
  aparatmusic.com/tracks/... song. q <link> and pn <link> put them in the
  queue like other links.
- Aparat's servers are in Iran, so outside Iran a song can take a few seconds
  to start.

WHAT'S NEW IN 1.2
- n now plays the next song in the queue (like s). The next search result
  moved to nn.
- b now goes back to the song that played before; n comes back. The previous
  search result moved to bb.
- While radio plays, nn and bb change station (before 1.2 that was n and b).
- New pn <song or link>: play next, at the top of the queue (see QUEUE).

WHAT'S NEW IN 0.26
- More options > Import cookies.txt (see COOKIES.TXT).
- s after x: the next song loads but stays paused until x, like Python.

WHAT'S NEW IN 0.21
- Small fixes. The bot's commands are the same as in 0.20.

WHAT'S NEW IN 0.20
- The jail's filter.txt: comma lists, any capitals, filter.txt.txt, UTF-16,
  loaded again when it changes, and the filter command for admins (see JAIL).
- YouTube live streams from a link or a search like "kapamilya online live"
  (see YOUTUBE LIVE).

WHAT'S NEW IN 0.19
- Time announcements: oras / c, k, tm, tmm (see TIME ANNOUNCEMENTS).
- Channel tools: pm (with offline messages), lc, ulc, tl, gltt (see CHANNEL
  TOOLS).

WHAT'S NEW IN 0.18
- 2 to 10 song requests and ded dedications (see MULTI-SONG REQUESTS).
- j, +, -, t, ct (see MOVING AROUND IN A SONG).

WHAT'S NEW IN 0.17
- ss stops and empties the queue.
- ytm / yt: YouTube Music mode (see YOUTUBE MUSIC).

WHAT'S NEW IN 0.16
- x pause, p resume (see PAUSE).
- br and rv for admins (see MOVING PEOPLE).
- wp asks "1. TXT 2. EPUB".

WHAT'S NEW IN 0.15
- Autoplay picks YouTube's suggestions by different artists instead of
  staying on one artist (see AUTOPLAY).
- Jail and filter.txt, copied from the Python bot (see JAIL).

WHAT'S NEW IN 0.14
- ly / lyrics: get lyrics as a TXT file by upload, email or Telegram, copied
  from the Python bot (see LYRICS).
- ai <question>: ask the AI, copied from the Python bot (see AI).
- rs now pauses the song and goes on from where it stopped once the bot is
  back (see RESTART (rs)).

WHAT'S NEW IN 0.13
- wp: download a Wattpad story as TXT or EPUB, sent by email, Telegram or
  uploaded to the channel, copied from the Python bot (see WATTPAD).

WHAT'S NEW IN 0.12
- More options > Setup Equalizer, copied from the Python version (see
  EQUALIZER).

WHAT'S NEW IN 0.11
- More options beside New Server, with Import/Export for TeamTalk .tt files:
  see TEAMTALK .TT FILES.
- Playlists no longer send private messages as their songs start, matching
  the Python bot. q with a YouTube playlist link used to send "coming up next"
  for every song in it; now only songs queued one by one with q do. pl
  <number> answers only "Playlist loaded", without a "Now Playing" after it.

WHAT'S NEW IN 0.10
- Crossfade between songs, as in the Python bot, with the new xf command: see
  CROSSFADE.
- After the server connection drops and comes back, the song goes on from
  where it paused. Before, TeamTalk skipped ahead by about as long as the drop
  lasted.

WHAT'S NEW IN 0.9
- The queue works like the Python bot: see QUEUE. New commands pq, qd, m, sh
  and b. n now plays the next search result, as in Python.
- No repeats: see NO REPEATS.
- Songs still followed each other without a crossfade, as in 0.8.

WHAT'S NEW IN 0.8
- u <link> plays any link, and YouTube playlist and channel links. See PLAY A
  LINK.
- v is saved for each server. See VOLUME. The New Server and Edit box is now
  called Volume.

WHAT'S NEW IN 0.7
- st is the status command now, as in the Python bot: st <text> sets the bot's
  status, st alone clears it, and with nothing playing there is no status
  (no more "Ready"). What's playing moved to np.
- lock, unlock and rs (restart), as in the Python bot, for the admins in the new
  Bot admins box. See ADMINS, STATUS, LOCK AND RESTART.
- Back asks before exiting, with Yes, No and Minimize. See EXIT.

WHAT'S NEW IN 0.6
- New main screen: the server list first, like TeamTalk and the Python version.
  Tap a server to start or stop it, long-press for Start/Stop, Edit, Log and
  Delete. See USE.
- About and Update yt-dlp at the very bottom. The credit shows only in About.
- Update yt-dlp button (see UPDATE YT-DLP).
- Works with TalkBack: spoken labels with the running state, custom actions,
  and a logical focus order (see TALKBACK).
- Bot commands are the same as 0.5.

WHAT'S NEW IN 0.5
- Auto follow works on the phone now. In 0.1 to 0.4 the app filled the Channel
  box with / by itself, and when the box was empty it still handed / to the bot
  when you pressed Start. / means "stay in the root channel", so auto follow
  never came on. Now an empty box stays empty. A server saved by 0.4 with / in
  the Channel box gets an empty box, because that / was the app's default, not
  something you typed. Type / again if you want the bot to stay in the root.
- Auto follow reacts within about a second when people move, and moves right
  after Start. The Log says why it moved or stayed (see AUTO FOLLOW).
- gl: replies with the link of what's playing (see GET LINK).

WHAT'S NEW IN 0.4
- Auto follow: with the Channel box empty, the bot goes to the channel with the
  most people, as in the Python Parekoy Music Bot 3.3 (see AUTO FOLLOW).
- il: plays from Bilibili.tv (see BILIBILI).
- Playlists: pl, ad, pln, del, glp and dlp, saved as .json files in the
  Parekoy/playlist folder on the phone, in the same format as the Python bot
  (see PLAYLISTS).

WHAT'S NEW IN 0.3
- rf: FM radio stations, as in the Python Parekoy Music Bot 3.3 (see RADIO).
- dl: uploads the song that's playing to the channel's files as an MP3 (see
  UPLOAD AS MP3).
- fw: the bot follows you, or someone you name, from channel to channel (see
  FOLLOW).

WHAT'S NEW IN 0.2
- Songs start faster. yt-dlp now stays loaded while a bot runs, instead of
  starting again for every song, and asks YouTube for a link that plays right
  away (no JavaScript puzzle to solve, no "403" refusals and retries).
- The next song in the queue, and autoplay's next pick, are looked up while the
  current song plays, so they start as soon as it ends.
- Queue fixes: n now stops the current song at once and starts the next one; a
  queued song that fails says so and the bot moves on; whoever queued a song is
  told when it starts.

RADIO (rf)
rf wish 107.5 looks the station up on Radio Browser, the same way the Python
Parekoy Music Bot 3.3 does: Philippine and FM stations come first. It checks
up to 10 of the stations found and plays the first one that really sends audio,
then replies "Now Playing Radio: <station> (Result 2/14)". rf alone asks which
station. Like the Python bot, rf clears the queue. While a station plays, nn goes
to the next station in the list that plays and bb to the one before; if you've
queued a song with q since, nn plays that song instead. n plays the next song in
the queue; with nothing queued, the station keeps playing. b goes back to the
song that played before the radio. When the station sends song titles, np shows
"song | station". If the stream drops, the bot reconnects by itself (up to 10
times in a row) and stops only if the station stays down.

UPLOAD AS MP3 (dl)
dl turns the song that's playing into a 128 kbps MP3 and uploads it to the
channel the bot is in, like the Python bot: "Downloading audio...", then
"Uploaded: <name>.mp3 (128kbps MP3)". The file is removed from the channel again
after 5 minutes. The bot's account needs the right to upload files, and the
channel needs disk space for files; otherwise the bot says why the upload failed.
Radio and live streams can't be downloaded.

FOLLOW (fw)
fw makes the bot follow you: whenever you move to another channel, it joins
you there. fw <name> follows someone else (part of a nickname or username works
if only one person matches). fw off, or fw again for the same person, stops it.
If the person logs out, the bot stops following and tells you. If someone moves
the bot away, it comes back within a second. A channel with a password works
when the bot's account can move users, or when it's the channel password saved
for the server; otherwise the bot tells you once that it couldn't get in and
waits for the person's next move.

AUTO FOLLOW (Channel box empty)
Like the Python bot, a server with an empty Channel box has auto follow on. About
every 3 seconds the bot looks at where people are and moves to the channel with
the most. Like Python, everyone but the bot itself counts, other bots too, and a
tie keeps the channel it's in. When nobody is in any channel but the root, it
goes to the root channel. It never moves to a channel with nobody in it. If
someone moves the bot, it stays in that channel while people are there; when the
channel has been empty for 20 seconds it goes back to where the people are. fw
comes first: while the bot follows someone, auto follow waits, and when following
stops the bot stays with the people where it is. A Channel box with a channel in
it (or /) turns auto follow off.

The bot looks again within about a second when someone joins, leaves or moves.
Right after Start it joins the root channel, then goes straight to the people.
The Log shows lines starting with "Auto-follow:":
- "Auto follow: ON" or "OFF" when the bot starts, and why.
- People per channel, and why the bot moved or stayed. A line is only written
  when something changed.
- A WARNING when the bot's account can't see users in other channels (it lacks
  the server's "see all users" right). Then auto follow can't find anyone
  outside the bot's channel; give the account that right on the server.
- When a channel refused the bot (a password, or no rights), and when it will try
  that channel again. Put the password in the Channel password box if needed.

GET LINK (gl)
gl replies with the link of what's playing, like the Python bot: the YouTube
page for a song (also autoplay and playlist songs), the station's
stream address for rf radio, or the Bilibili.tv page for il. When nothing is
playing it replies "No URL available. Nothing is playing right now." (The Python
bot puts a link emoji in front; TeamTalk's Android library can't send that
emoji, so the reply is the link alone.)

BILIBILI (il)
il <song> searches Bilibili.tv and plays the first result, like the Python bot;
nn plays the next result and bb the one before. il <bilibili.tv link> plays that video. bili <song>
works the same. il alone replies "Usage: bili <search term or url>".

PLAYLISTS
The app makes a Parekoy folder with a playlist folder inside the first time it
opens. With file access allowed, it's Parekoy/playlist in the phone's main
storage (Internal storage in a file manager, /storage/emulated/0/Parekoy/playlist).
Until access is allowed, playlists go to the app's own folder,
Android/data/com.parekoy.android/files/Parekoy/playlist, and move to the shared
folder once you allow it. The Log (long-press a server) shows which folder is in use.
Access needed: "All files access" on Android 11 and newer (Settings > Apps >
Parekoy Music Bot > "Allow access to manage all files"); the Storage permission
on Android 7 to 10.
Each playlist is one <name>.json file in the Python bot's format, so you can copy
files between the PC bot's playlists folder and the phone either way:
  {"name": "Chill", "items": [{"title": "...",
   "url": "https://www.youtube.com/watch?v=...", "source": "YouTube",
   "added_by": 3, "timestamp": 1793680000.0}]}
- pl lists the playlists, pl <number> clears the queue and plays that playlist.
- ad adds the song that's playing. With one playlist it goes straight in; with
  more, the bot asks which (0 makes a new one); with none, it asks for a name.
  A song already in the playlist isn't added twice.
- pln <name> makes an empty playlist (pln alone asks for the name). Names keep
  only letters, numbers, spaces, - and _.
- del asks which playlist, then which song to remove.
- glp uploads the playlist's .json file to the channel (with one playlist it
  sends that one; with more, it asks which).
- dlp asks which playlist, then Audio (MP3 128 kbps) or Video (MP4), shows the
  estimated size and asks you to confirm. It downloads every song, uploads one
  zip to the channel and removes it again after 45 minutes, like the Python bot.
  Reply 0 at any step to cancel.
After pl, ad, pln, del, glp, dlp or a playlist link asks a question, your next message is the
answer, as in the Python bot.

BUILD FROM SOURCE
Needs JDK 17 or newer, the Android SDK (platform 35) and Gradle 8.9 or newer:
  gradle assembleRelease
The APK lands in app/build/outputs/apk/release/.
Screen tests (Robolectric, on the computer): gradle :app:testReleaseUnitTest
core/ is the bot itself and also runs on desktop Linux (see linuxtest/).
app/ is the Android app around it.

Signing key: signing/debug.keystore (passwords in signing/keystore-passwords.txt). Include the signing folder in every source zip.
