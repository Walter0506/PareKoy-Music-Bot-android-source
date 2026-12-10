0.8 test logs (Linux, against the test TeamTalk server on 127.0.0.1:10333)
ua.*   u: usage, YouTube video, radio stream, .pls, .mp3 file, a page with no audio,
       a host that doesn't exist, a YouTube playlist link saved as new (rename and ok)
ub.*   v saved to a server profile, playlist link "Add to existing" (all duplicates
       skipped), p with a video+list link "Play all now", q, n, channel link, rs
ud.*   next run from the same profile (starts at the saved volume), then the TeamTalk
       server was stopped and started again; the bot reconnected at the same volume
ue.*   h, .m3u radio link, www. link, playlist question cancelled
reg8.* the 0.7 command run again (p q n un v rf dl fw il gl pl glp st h cr)
rs8.*  the 0.7 rs run again
TEST-*.xml, screen-tests.log  17 screen tests (Robolectric), including the new
       volumeFromVIsKeptByTheEditForm
