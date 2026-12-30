package com.parekoy.android;

/**
 * 2.20.0: where feedback goes, and which Google project the sign-in belongs to.
 *
 * Both values come from Walter's own Google account:
 *  - CLIENT_ID is the Android OAuth client ID from the Google Cloud project (it ends in
 *    .apps.googleusercontent.com). Google hands it out for this package name and the release
 *    signing certificate's SHA-1; it is not a secret.
 *  - SCRIPT_URL is the Apps Script web app that receives the feedback and emails it to the
 *    co-developers (it ends in /exec). It is not a secret either, but it is the only address the
 *    app posts to, so nothing else can be reached from here.
 *
 * While either one is empty the screens still open and say plainly that it is not set up yet;
 * the queue still works, so nothing a person writes is lost.
 */
final class FeedbackConfig {
    private FeedbackConfig() { }

    /** The Android OAuth client ID (paste it here and rebuild). */
    static final String CLIENT_ID = "";

    /** The Apps Script web app URL (paste it here and rebuild). */
    static final String SCRIPT_URL = "";

    /** True when the app can actually sign someone in. */
    static boolean canSignIn() { return !CLIENT_ID.trim().isEmpty(); }

    /** True when the app can actually deliver feedback. */
    static boolean canSend() { return !SCRIPT_URL.trim().isEmpty(); }
}
