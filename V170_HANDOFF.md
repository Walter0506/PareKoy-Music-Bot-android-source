# 1.7 (versionCode 170), Nov 12 2026

- ap/aparat: Aparat videos only (Aparat.searchVideosOnly). apm/aparatmusic: Aparat Music only (searchMusicOnly).
- Ahangify play fix: GET /app-api/tracks/{id}/file now sends ?url=<track url> like ahangify.com's app.js;
  1.6.1 left it out and mapped the 404 to "isn't on Ahangify any more". Also: POST /tracks/{id}/file + details
  polling for tracks with no url, POST/GET /app-api/audios/{id} for number ids (type _audio), honest errors
  (couldn't be reached, Iran only, no file, sign in again), checkFile on the signed link, and ParekoyBot.ahOtherCopy
  tries up to 3 other copies with the same name.
- NOT verified against the real ahangify.com with an account (none available here). Unauthenticated, every /file
  call is 401, so the ?url= cause comes from reading app.js. Mock: linuxtest/t17/ahmock17.py (real search data).
- Tests: linuxtest/t17/e2e (ah, ap, apm, nn/bb, link, h) and t17/live17 (clicks 76.9/s vs 1.6.1 75.3/s). 78/78 screen tests.
- Build needs JAVA_HOME=/home/sprite/android/jdk-21.0.13+9 (gradle fails on Java 25).
- APK https://gofile.io/d/8BO6IA1I, source https://gofile.io/d/U0ePUYY5, version.json in /home/sprite/apk17.
