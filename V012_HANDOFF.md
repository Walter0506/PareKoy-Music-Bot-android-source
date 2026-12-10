# 0.12 handoff (Setup Equalizer) - DONE
Built, tested on Linux, delivered: ~/apkshare/ParekoyAndroid-0.12.apk (versionCode 12, same cert as 0.11),
~/apkshare/ParekoyAndroid-0.12-source.zip. Test summary: linuxtest/results12/TESTS-0.12.txt.
Screen tests: 32/32 (EqualizerScreenTest added, MainScreenTest more-options updated). eqcompare: 42 settings,
all within 0.12 dB except Flat/Studio (0.48 dB, limiter skipped on purpose). batch12.sh + cmpreg12.sh vs 0.11:
only site/timing differences. xf1eq: 0 gaps, 95.4 s. Fixed: TalkBack swipe on band sliders moved 2 dB, now 1 dB.
