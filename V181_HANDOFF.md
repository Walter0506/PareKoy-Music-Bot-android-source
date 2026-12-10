Parekoy Android 1.8.1 (181) handoff
- Gemini idle crash: Player.mixGeminiIdle read the 16-bit stereo idle block with Dsp.split (float, 8 bytes/frame) -> AIOOBE at 7680. Now Dsp.splitS16; idle loop builds a block once and resends it unchanged when TeamTalk is full; try/catch per mixer and around the loop (logs "Audio: skipped one piece..."). GeminiLive.pcmOf keeps odd bytes across chunks. GeminiVoice skips empty chunks, caps frames. insertAudio refuses short blocks.
- Ahangify: url from signed-in /app-api/tracks/details (player's), X-JS-APP-VERSION header (refreshed from /appAssets/js/app.js on 418), 404 on file -> refetch details -> save only if no url. Fallback skips same-file copies, message says "tried N copies". ahangify_debug.log (masked) in Parekoy folder.
- Tests: GeminiIdle181Test, Ahangify181Test; linuxtest/t181 (ahmock181.py, e2e.txt).
- Mic/native crash checks: already in 1.8 (MicReader permission gate, no TT sound input; CrashLog tombstone + signal + session log lines).
