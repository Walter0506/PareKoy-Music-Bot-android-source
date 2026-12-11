# Parekoy 1.9.31 - R8 keep rules.
#
# Written from a survey of the tree before minification was turned on. Every rule below
# answers one place where a name, not just code, is load-bearing: the JNI boundary, a
# library that ships no rules of its own, a resource found through a class's own package
# path, and a reflective read of R.string field names.

# Keep what crash reports need, and the attributes libraries expect.
-keepattributes SourceFile,LineNumberTable
-keepattributes Annotation,Signature,InnerClasses,EnclosingMethod

# ---------------------------------------------------------------------------
# JNI: dk.bearware
# ---------------------------------------------------------------------------
# dk.bearware.TeamTalkBase declares 144 native methods and dk.bearware.PlatformHelper
# 2 more. libTeamTalk5-jni.so resolves them by exact Java name, and calls back into
# these classes. Renaming either side breaks the TeamTalk connection, and the failure
# is an UnsatisfiedLinkError at login, not a build error.
-keep class dk.bearware.** { *; }

# BotManager.java:119 probes for this class by name (Class.forName) at startup to decide
# whether the TeamTalk library is usable. Covered by the rule above, repeated because the
# probe is a string literal that no static analysis links back to the class.
-keep class dk.bearware.TeamTalk5 { *; }

# ---------------------------------------------------------------------------
# youtubedl-android
# ---------------------------------------------------------------------------
# io.github.junkfood02.youtubedl-android 0.18.1 ships no consumer ProGuard rules in any
# of its three AARs (library, common, ffmpeg). It runs Python and ffmpeg through JNI and
# uses Kotlin companion objects, and Parekoy calls YoutubeDL and FFmpeg directly at init
# (BotManager.java:481). Without its own rules, keeping the package is the safe choice.
-keep class com.yausername.** { *; }

# ---------------------------------------------------------------------------
# A resource found through the class's own package path
# ---------------------------------------------------------------------------
# YtWorker.java:274 does YtWorker.class.getResourceAsStream("ytworker.py"). A relative
# name resolves against the class's own package, so renaming or moving YtWorker makes the
# lookup return null and yt-dlp never starts. The resource itself stays at
# com/parekoy/bot/ytworker.py, because R8 does not rename resources.
# I18n.java:413 uses an absolute path ("/com/parekoy/bot/i18n/"), so it is safe as is.
-keep class com.parekoy.bot.YtWorker { *; }

# ---------------------------------------------------------------------------
# R.string field names read reflectively
# ---------------------------------------------------------------------------
# Lang.englishStrings() (Lang.java:77) iterates R.string.class.getFields() and uses each
# field's name as the key written into the language template file. If R8 renames those
# fields, every key changes and translations stop matching.
-keep class com.parekoy.android.R$string { public static final int *; }
-keepclassmembers class com.parekoy.android.R$string { public static <fields>; }

# ---------------------------------------------------------------------------
# Manifest components
# ---------------------------------------------------------------------------
# AGP already keeps what the manifest names, but spelling them out means a later manifest
# edit cannot quietly lose the keep. -keepnames keeps the class name and still lets R8
# rename members.
-keepnames class com.parekoy.android.ParekoyApp
-keepnames class com.parekoy.android.MainActivity
-keepnames class com.parekoy.android.ServerEditActivity
-keepnames class com.parekoy.android.LogActivity
-keepnames class com.parekoy.android.EqualizerActivity
-keepnames class com.parekoy.android.ListenActivity
-keepnames class com.parekoy.android.MergeActivity
-keepnames class com.parekoy.android.ServerViewActivity
-keepnames class com.parekoy.android.BotService
-keepnames class com.parekoy.android.ProxyActivity
-keepnames class com.parekoy.android.GeminiKeyActivity
-keepnames class com.parekoy.android.AhangifyActivity
-keepnames class com.parekoy.android.AudioVaultActivity
-keepnames class com.parekoy.android.BackupActivity
-keepnames class com.parekoy.android.AppUpdater$InstallResult

# ---------------------------------------------------------------------------
# Apache Commons Compress
# ---------------------------------------------------------------------------
# youtubedl-android unpacks its python and ffmpeg payload with this library on first
# run, and ExtraFieldUtils resolves ZipExtraField implementations by class name at
# runtime (newInstance(String, Class[], Object[])). R8 renamed the whole package to
# q0.*, so that lookup threw a ClassNotFoundException whose message was the obfuscated
# name, and 2.0 could not unpack yt-dlp or ffmpeg on a fresh install at all.
-keep class org.apache.commons.compress.** { *; }
# Its optional XZ/7z/brotli/zstd codecs reference classes that are not on the classpath. They
# were invisible while R8 deleted the package; now that it is kept, R8 must be told they are
# genuinely absent. Nothing loads them: the unpack only uses plain ZIP.
-dontwarn org.tukaani.xz.**
-dontwarn org.brotli.**
-dontwarn com.github.luben.zstd.**

# ---------------------------------------------------------------------------
# Optional dependencies
# ---------------------------------------------------------------------------
-dontwarn dk.bearware.**
-dontwarn com.yausername.**
